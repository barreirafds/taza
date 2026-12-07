package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.CardStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "loyalty_cards")
public class LoyaltyCardEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private UUID customerId;

    @Column(nullable = false)
    private UUID programId;

    @Column(nullable = false)
    private int stampBalance;

    @Column(nullable = false)
    private int lifetimeStamps;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CardStatus status;

    @Version
    @Column(nullable = false)
    private long version;
}
