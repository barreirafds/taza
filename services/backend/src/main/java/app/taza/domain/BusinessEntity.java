package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.BusinessStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "businesses")
public class BusinessEntity extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(length = 200)
    private String legalName;

    @Column(nullable = false, length = 80)
    private String timezone;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 2)
    private String country;

    @Column(columnDefinition = "text")
    private String logoUrl;

    @Column(length = 7)
    private String brandColor;

    @Column(length = 320)
    private String supportEmail;

    @Column(length = 320)
    private String billingEmail;

    @Column(length = 40)
    private String taxId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BusinessStatus status;

    @Column(length = 80)
    private String stripeCustomerId;

    @Column(nullable = false)
    private boolean limitsResolutionRequired;
}
