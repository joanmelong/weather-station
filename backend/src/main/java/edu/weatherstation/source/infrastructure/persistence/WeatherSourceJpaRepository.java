package edu.weatherstation.source.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WeatherSourceJpaRepository extends JpaRepository<WeatherSourceEntity, UUID> {
    Optional<WeatherSourceEntity> findByCode(String code);
    List<WeatherSourceEntity> findAllByOrderByNameAsc();
}
