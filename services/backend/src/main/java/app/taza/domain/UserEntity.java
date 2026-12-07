package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.AccountStatus;
import app.taza.domain.Enums.PlatformRole;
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
@Table(name = "users")
public class UserEntity extends BaseEntity {

    @Column(nullable = false, unique = true, length = 320)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 200)
    private String fullName;

    @Column(length = 40)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private PlatformRole platformRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountStatus status;
}
