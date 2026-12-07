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
@Table(name = "support_cases")
public class SupportCaseEntity extends BaseEntity {
    private UUID businessId;
    private UUID openedByUserId;

    @Column(nullable = false, length = 200)
    private String subject;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SupportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportPriority priority;
}
