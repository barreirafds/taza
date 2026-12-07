package app.taza.domain;

import app.taza.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "customers")
public class CustomerEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(length = 120)
    private String firstName;

    @Column(length = 120)
    private String lastName;

    @Column(length = 320)
    private String email;

    @Column(length = 40)
    private String phone;

    @Column(nullable = false, unique = true, length = 80)
    private String publicCode;

    @Column(nullable = false)
    private boolean anonymized;

    @Column(nullable = false)
    private Instant enrolledAt;
}
