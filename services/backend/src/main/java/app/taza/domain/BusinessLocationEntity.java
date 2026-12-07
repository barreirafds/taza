package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.LocationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "business_locations")
public class BusinessLocationEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 300)
    private String addressLine;

    @Column(length = 120)
    private String city;

    @Column(length = 30)
    private String postalCode;

    @Column(length = 2)
    private String country;

    @Column(nullable = false, length = 80)
    private String timezone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LocationStatus status;
}
