package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.RewardStatus;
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
@Table(name = "rewards")
public class RewardEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private UUID cardId;

    @Column(nullable = false)
    private UUID programId;

    @Column(nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RewardStatus status;

    @Column(nullable = false, length = 200)
    private String rewardName;

    private UUID earningTransactionId;

    @Column(nullable = false)
    private Instant earnedAt;

    private Instant expiresAt;
}
