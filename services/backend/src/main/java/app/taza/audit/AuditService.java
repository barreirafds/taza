package app.taza.audit;

import app.taza.common.Json;
import app.taza.domain.AuditLogEntity;
import app.taza.repo.AuditLogRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditLogRepository auditLogs;

    public AuditService(AuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    public void record(UUID businessId, UUID actorUserId, String action, String entityType, String entityId, Map<String, ?> metadata) {
        AuditLogEntity log = new AuditLogEntity();
        log.setBusinessId(businessId);
        log.setActorUserId(actorUserId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setMetadataJson(metadata == null || metadata.isEmpty() ? null : Json.write(metadata));
        auditLogs.save(log);
    }
}
