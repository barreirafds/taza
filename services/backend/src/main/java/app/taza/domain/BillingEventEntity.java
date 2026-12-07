package app.taza.domain;

import app.taza.common.CreatedEntity;
import app.taza.domain.Enums.BillingEventStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "billing_events")
public class BillingEventEntity extends CreatedEntity {

    @Column(nullable = false, unique = true, length = 120)
    private String stripeEventId;

    @Column(nullable = false, length = 120)
    private String eventType;

    private Instant providerCreatedAt;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BillingEventStatus status;

    @Column(nullable = false)
    private int attemptCount;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String errorMessage;

    private Instant processedAt;
}
