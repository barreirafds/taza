package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.BillingInterval;
import app.taza.domain.Enums.SubscriptionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "subscriptions")
public class SubscriptionEntity extends BaseEntity {

    @Column(nullable = false, unique = true)
    private UUID businessId;

    @Column(nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private SubscriptionStatus status;

    @Column(length = 40)
    private String providerStatus;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private BillingInterval billingInterval;

    @Column(length = 80)
    private String stripeCustomerId;

    @Column(length = 80)
    private String stripeSubscriptionId;

    @Column(length = 80)
    private String stripePriceId;

    @Column(length = 80)
    private String stripeScheduleId;

    private Instant trialStartedAt;
    private Instant trialEnd;
    private Instant activatedAt;
    private Instant currentPeriodStart;
    private Instant currentPeriodEnd;

    @Column(nullable = false)
    private boolean cancelAtPeriodEnd;

    private Instant canceledAt;

    @Column(nullable = false)
    private boolean renewalPaymentOutstanding;

    private UUID pendingPlanId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private BillingInterval pendingInterval;

    private Instant providerUpdatedAt;

    private UUID manualOverridePlanId;
    private Instant manualOverrideUntil;

    @Column(length = 400)
    private String manualOverrideReason;

    private UUID manualOverrideActor;
}
