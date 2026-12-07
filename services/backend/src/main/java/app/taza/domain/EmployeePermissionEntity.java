package app.taza.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "employee_permissions")
public class EmployeePermissionEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID membershipId;

    @Column(nullable = false, length = 80)
    private String permissionKey;

    @Column(nullable = false)
    private boolean allowed;

    @PrePersist
    public void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }
}
