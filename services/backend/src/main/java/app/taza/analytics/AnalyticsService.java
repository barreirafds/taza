package app.taza.analytics;

import app.taza.billing.EntitlementService;
import app.taza.domain.BusinessEntity;
import app.taza.repo.BusinessRepository;
import app.taza.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

    private final EntityManager entityManager;
    private final EntitlementService entitlements;
    private final BusinessRepository businesses;

    public AnalyticsService(EntityManager entityManager, EntitlementService entitlements, BusinessRepository businesses) {
        this.entityManager = entityManager;
        this.entitlements = entitlements;
        this.businesses = businesses;
    }

    @Transactional(readOnly = true)
    public Overview overview(Instant from, Instant to) {
        UUID businessId = TenantContext.require().businessId();
        BusinessEntity business = businesses.findById(businessId).orElseThrow();
        Instant start = from == null ? Instant.now().minus(30, ChronoUnit.DAYS) : from;
        Instant end = to == null ? Instant.now() : to;
        long enrolled = count("select count(*) from customers where business_id = :business and anonymized = false", businessId, null, null);
        long newCustomers = count("select count(*) from customers where business_id = :business and anonymized = false and enrolled_at >= :from and enrolled_at < :to", businessId, start, end);
        long visits = count("select count(*) from purchases where business_id = :business and purchased_at >= :from and purchased_at < :to", businessId, start, end);
        long stamps = count("select coalesce(sum(stamps_delta),0) from loyalty_transactions where business_id = :business and transaction_type = 'STAMP_EARNED' and created_at >= :from and created_at < :to", businessId, start, end);
        long rewardsEarned = count("select count(*) from loyalty_transactions where business_id = :business and transaction_type = 'REWARD_EARNED' and created_at >= :from and created_at < :to", businessId, start, end);
        long rewardsRedeemed = count("select count(*) from loyalty_transactions where business_id = :business and transaction_type = 'REWARD_REDEEMED' and created_at >= :from and created_at < :to", businessId, start, end);
        long activeCustomers = count("select count(distinct customer_id) from purchases where business_id = :business and purchased_at >= :from and purchased_at < :to", businessId, start, end);
        long returning = count("select count(*) from (select customer_id from purchases where business_id = :business and purchased_at >= :from and purchased_at < :to group by customer_id having count(*) >= 2) s", businessId, start, end);
        long revenue = count("select coalesce(sum(amount_minor),0) from purchases where business_id = :business and purchased_at >= :from and purchased_at < :to", businessId, start, end);
        double returningRate = activeCustomers == 0 ? 0 : (double) returning / activeCustomers;
        double averageVisits = activeCustomers == 0 ? 0 : (double) visits / activeCustomers;
        List<SeriesPoint> series = null;
        if (entitlements.decide(businessId, "analytics.advanced").allowed()) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    select to_char(date_trunc('day', created_at), 'YYYY-MM-DD'), count(*)
                    from loyalty_transactions
                    where business_id = :business and transaction_type = 'STAMP_EARNED' and created_at >= :from and created_at < :to
                    group by 1 order by 1
                    """)
                    .setParameter("business", businessId)
                    .setParameter("from", start)
                    .setParameter("to", end)
                    .getResultList();
            series = rows.stream().map(row -> new SeriesPoint(String.valueOf(row[0]), ((Number) row[1]).longValue())).toList();
        }
        return new Overview(start, end, business.getCurrency(), enrolled, activeCustomers, newCustomers, visits, stamps, rewardsEarned, rewardsRedeemed, returningRate, averageVisits, revenue, null,
                "Recorded revenue is the sum of purchase amounts entered by staff. TAZA does not estimate incremental revenue caused by the program.", series);
    }

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportTransactions(Instant from, Instant to) {
        UUID businessId = TenantContext.require().businessId();
        entitlements.requireFeature(businessId, "analytics.export");
        Instant start = from == null ? Instant.now().minus(30, ChronoUnit.DAYS) : from;
        Instant end = to == null ? Instant.now() : to;
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                select id, card_id, transaction_type, stamps_delta, stamp_balance_after, created_at, coalesce(note, '')
                from loyalty_transactions
                where business_id = :business and created_at >= :from and created_at < :to
                order by created_at
                """)
                .setParameter("business", businessId)
                .setParameter("from", start)
                .setParameter("to", end)
                .getResultList();
        StringBuilder csv = new StringBuilder("id,card_id,type,stamps_delta,balance_after,created_at,note\n");
        for (Object[] row : rows) {
            csv.append(row[0]).append(',').append(row[1]).append(',').append(row[2]).append(',').append(row[3]).append(',').append(row[4]).append(',').append(row[5]).append(',').append('"').append(String.valueOf(row[6]).replace("\"", "\"\"")).append('"').append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=taza-transactions.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private long count(String sql, UUID businessId, Instant from, Instant to) {
        var query = entityManager.createNativeQuery(sql).setParameter("business", businessId);
        if (from != null) {
            query.setParameter("from", from);
            query.setParameter("to", to);
        }
        return ((Number) query.getSingleResult()).longValue();
    }

    public record SeriesPoint(String day, long stamps) {}
    public record Overview(Instant from, Instant to, String currency, long enrolledCustomers, long activeCustomers, long newCustomers, long visits, long stampsIssued, long rewardsEarned, long rewardsRedeemed, double returningCustomerRate, double averageVisitsPerCustomer, long recordedRevenueMinor, Long estimatedIncrementalRevenueMinor, String estimatedIncrementalRevenueNote, List<SeriesPoint> series) {}
}
