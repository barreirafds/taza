package app.taza.domain;

import app.taza.common.CreatedEntity;
import app.taza.domain.Enums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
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
@Table(name = "loyalty_transactions")
public class LoyaltyTransactionEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private UUID cardId;

    private UUID purchaseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TransactionType transactionType;

    @Column(nullable = false)
    private int stampsDelta;

    @Column(nullable = false)
    private int stampBalanceAfter;

    private Long amountMinor;

    @Column(nullable = false, length = 120)
    private String idempotencyKey;

    private UUID actorUserId;

    @Column(length = 400)
    private String note;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String metadataJson;
}
