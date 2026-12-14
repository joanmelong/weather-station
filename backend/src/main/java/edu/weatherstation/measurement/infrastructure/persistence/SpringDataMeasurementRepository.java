package edu.weatherstation.measurement.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataMeasurementRepository extends JpaRepository<MeasurementEntity, UUID> {
    List<MeasurementEntity> findBySourceIdAndObservedAtBetweenOrderByObservedAtAsc(UUID sourceId, Instant from, Instant to);
    boolean existsBySourceIdAndSourceObservationId(UUID sourceId, String sourceObservationId);
}
