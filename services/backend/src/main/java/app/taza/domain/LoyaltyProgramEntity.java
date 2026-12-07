package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.Enums.ProgramType;
import app.taza.domain.Enums.ResetBehavior;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "loyalty_programs")
public class LoyaltyProgramEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    private UUID locationId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 80)
    private String publicSlug;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String description;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String terms;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProgramType programType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProgramStatus status;

    @Column(nullable = false, length = 200)
    private String rewardName;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String rewardDescription;

    @Column(nullable = false)
    private int stampsRequired;

    @Column(nullable = false)
    private long minPurchaseAmountMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    private Integer maxStampsPerDay;

    private Integer rewardExpiresDays;

    private Instant programExpiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ResetBehavior resetBehavior;

    @Column(nullable = false)
    private int welcomeStamps;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String designJson;
}
