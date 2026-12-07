package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.Audience;
import app.taza.domain.Enums.CampaignStatus;
import app.taza.domain.Enums.CampaignType;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "campaigns")
public class CampaignEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    private UUID programId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private CampaignType campaignType;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CampaignStatus status;

    private Instant startsAt;
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Audience audience;

    private Integer usageLimit;

    @Column(nullable = false)
    private int timesApplied;
}
