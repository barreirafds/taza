package app.taza.domain;

import app.taza.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "reward_redemptions")
public class RewardRedemptionEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false, unique = true)
    private UUID rewardId;

    private UUID locationId;

    @Column(nullable = false)
    private UUID redeemedByUserId;

    @Column(nullable = false, length = 120)
    private String idempotencyKey;
}
