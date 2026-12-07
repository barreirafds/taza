package app.taza.domain;

import app.taza.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlanEntity extends BaseEntity {

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 80)
    private String name;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private long monthlyPriceMinor;

    @Column(nullable = false)
    private long yearlyPriceMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int trialDays;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private int sortOrder;
}
