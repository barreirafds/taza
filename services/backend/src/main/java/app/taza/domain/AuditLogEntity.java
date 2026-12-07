package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.common.CreatedEntity;
import app.taza.domain.Enums.OutboxStatus;
import app.taza.domain.Enums.ReferralStatus;
import app.taza.domain.Enums.SupportPriority;
import app.taza.domain.Enums.SupportStatus;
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
@Table(name = "audit_logs")
public class AuditLogEntity extends CreatedEntity {
    private UUID businessId;
    private UUID actorUserId;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(nullable = false, length = 80)
    private String entityType;

    @Column(length = 80)
    private String entityId;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String metadataJson;
}
