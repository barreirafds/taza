package app.taza.domain;

import app.taza.common.CreatedEntity;
import app.taza.domain.Enums.BillingInterval;
import app.taza.domain.Enums.BillingProvider;
import app.taza.domain.Enums.CheckoutSessionStatus;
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
@Table(name = "billing_checkout_sessions")
public class BillingCheckoutSessionEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingInterval billingInterval;

    @Column(length = 120)
    private String stripeSessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CheckoutSessionStatus status;

    private Instant completedAt;
}
