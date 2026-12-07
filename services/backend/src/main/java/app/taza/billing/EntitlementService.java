package app.taza.billing;

import app.taza.common.ApiException;
import app.taza.domain.Enums.ImplementationStatus;
import app.taza.domain.FeatureCatalogEntity;
import app.taza.domain.PlanFeatureEntity;
import app.taza.domain.PlanLimitEntity;
import app.taza.domain.SubscriptionEntity;
import app.taza.domain.SubscriptionPlanEntity;
import app.taza.repo.FeatureCatalogRepository;
import app.taza.repo.PlanFeatureRepository;
import app.taza.repo.PlanLimitRepository;
import app.taza.repo.SubscriptionPlanRepository;
import app.taza.repo.SubscriptionRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class EntitlementService {

    private final SubscriptionRepository subscriptions;
    private final SubscriptionPlanRepository plans;
    private final PlanFeatureRepository planFeatures;
    private final PlanLimitRepository planLimits;
    private final FeatureCatalogRepository catalog;
    private final Clock clock;

    public EntitlementService(
            SubscriptionRepository subscriptions,
            SubscriptionPlanRepository plans,
            PlanFeatureRepository planFeatures,
            PlanLimitRepository planLimits,
            FeatureCatalogRepository catalog,
            Clock clock) {
        this.subscriptions = subscriptions;
        this.plans = plans;
        this.planFeatures = planFeatures;
        this.planLimits = planLimits;
        this.catalog = catalog;
        this.clock = clock;
    }

    public UUID effectivePlanId(UUID businessId) {
        SubscriptionEntity subscription = subscriptions.findByBusinessId(businessId).orElse(null);
        if (subscription == null) {
            return null;
        }
        if (subscription.getManualOverrideUntil() != null
                && subscription.getManualOverridePlanId() != null
                && subscription.getManualOverrideUntil().isAfter(clock.instant())) {
            return subscription.getManualOverridePlanId();
        }
        return subscription.getPlanId();
    }

    public FeatureDecision decide(UUID businessId, String featureKey) {
        FeatureCatalogEntity feature = catalog.findById(featureKey).orElse(null);
        if (feature == null) {
            return new FeatureDecision(featureKey, false, false, "UNKNOWN", null, "Unknown feature.");
        }
        UUID planId = effectivePlanId(businessId);
        boolean commercial = false;
        if (planId != null) {
            commercial = planFeatures.findByIdPlanId(planId).stream()
                    .anyMatch(item -> item.getId().getFeatureKey().equals(featureKey) && item.isEnabled());
        }
        boolean implemented = feature.getImplementationStatus() == ImplementationStatus.AVAILABLE;
        String requiredPlan = smallestPlanWith(featureKey);
        if (!commercial) {
            return new FeatureDecision(featureKey, false, implemented, "PLAN", requiredPlan, "This feature is not included in the current plan.");
        }
        if (!implemented) {
            return new FeatureDecision(featureKey, false, false, "NOT_IMPLEMENTED", requiredPlan, "This feature is on the plan and is not available in the product yet.");
        }
        return new FeatureDecision(featureKey, true, true, "ALLOWED", requiredPlan, "Available.");
    }

    public void requireFeature(UUID businessId, String featureKey) {
        FeatureDecision decision = decide(businessId, featureKey);
        if (!decision.allowed()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FEATURE_UNAVAILABLE", decision.message(), Map.of(
                    "feature", featureKey,
                    "reason", decision.reason(),
                    "requiredPlan", decision.requiredPlan() == null ? "" : decision.requiredPlan()));
        }
    }

    public int limit(UUID businessId, String limitKey) {
        UUID planId = effectivePlanId(businessId);
        if (planId == null) {
            return 0;
        }
        return planLimits.findByIdPlanIdAndIdLimitKey(planId, limitKey).map(PlanLimitEntity::getLimitValue).orElse(0);
    }

    public List<FeatureDecision> all(UUID businessId) {
        return catalog.findAll().stream()
                .sorted(Comparator.comparing(FeatureCatalogEntity::getFeatureKey))
                .map(feature -> decide(businessId, feature.getFeatureKey()))
                .toList();
    }

    public Map<String, Integer> limits(UUID businessId) {
        UUID planId = effectivePlanId(businessId);
        Map<String, Integer> values = new LinkedHashMap<>();
        if (planId == null) {
            return values;
        }
        for (PlanLimitEntity limit : planLimits.findByIdPlanId(planId)) {
            values.put(limit.getId().getLimitKey(), limit.getLimitValue());
        }
        return values;
    }

    private String smallestPlanWith(String featureKey) {
        List<SubscriptionPlanEntity> ordered = new ArrayList<>(plans.findByActiveTrueOrderBySortOrderAsc());
        for (SubscriptionPlanEntity plan : ordered) {
            boolean enabled = planFeatures.findByIdPlanId(plan.getId()).stream()
                    .anyMatch(item -> item.getId().getFeatureKey().equals(featureKey) && item.isEnabled());
            if (enabled) {
                return plan.getCode();
            }
        }
        return null;
    }

    public record FeatureDecision(
            String feature,
            boolean allowed,
            boolean implemented,
            String reason,
            String requiredPlan,
            String message) {}
}
