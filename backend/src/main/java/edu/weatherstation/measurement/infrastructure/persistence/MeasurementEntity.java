package edu.weatherstation.measurement.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "measurement")
public class MeasurementEntity {
    @Id
    private UUID id;
    @Column(name = "source_id", nullable = false)
    private UUID sourceId;
    @Column(name = "parameter_id", nullable = false)
    private UUID parameterId;
    @Column(name = "source_observation_id")
    private String sourceObservationId;
    @Column(name = "data_kind", nullable = false)
    private String dataKind;
    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal value;
    @Column(name = "canonical_unit", nullable = false)
    private String canonicalUnit;
    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;
    @Column(nullable = false)
    private String quality;

    protected MeasurementEntity() {}
    public UUID getId() { return id; }
    public UUID getSourceId() { return sourceId; }
    public UUID getParameterId() { return parameterId; }
    public String getSourceObservationId() { return sourceObservationId; }
    public String getDataKind() { return dataKind; }
    public BigDecimal getValue() { return value; }
    public String getCanonicalUnit() { return canonicalUnit; }
    public Instant getObservedAt() { return observedAt; }
    public String getQuality() { return quality; }
}
