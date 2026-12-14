package edu.weatherstation.source.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParameterJpaRepository extends JpaRepository<ParameterEntity, UUID> {
    Optional<ParameterEntity> findByCode(String code);
    List<ParameterEntity> findAllByEnabledTrueOrderByNameAsc();
}
