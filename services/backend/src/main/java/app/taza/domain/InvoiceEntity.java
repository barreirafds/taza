package app.taza.domain;

import app.taza.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "invoices")
public class InvoiceEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false, unique = true, length = 80)
    private String stripeInvoiceId;

    @Column(nullable = false, length = 40)
    private String status;

    @Column(nullable = false)
    private long amountDueMinor;

    @Column(nullable = false)
    private long amountPaidMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String hostedInvoiceUrl;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String invoicePdf;

    private Instant periodStart;
    private Instant periodEnd;
}
