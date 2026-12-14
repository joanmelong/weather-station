package edu.weatherstation.source.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.source.infrastructure.persistence.WeatherSourceEntity;
import edu.weatherstation.source.infrastructure.persistence.WeatherSourceJpaRepository;

@Service
@Transactional
public class SourceCatalogService {
    private final WeatherSourceJpaRepository sources;

    public SourceCatalogService(WeatherSourceJpaRepository sources) { this.sources = sources; }

    @Transactional(readOnly = true)
    public List<WeatherSourceEntity> list() { return sources.findAllByOrderByNameAsc(); }

    public WeatherSourceEntity create(String code, String name, String type, String provider, String attribution) {
        if (sources.findByCode(code).isPresent()) throw new IllegalArgumentException("Source code already exists: " + code);
        return sources.save(new WeatherSourceEntity(code, name, type, provider, attribution));
    }

    public WeatherSourceEntity setEnabled(UUID id, boolean enabled) {
        var source = sources.findById(id).orElseThrow(() -> new IllegalArgumentException("Unknown source: " + id));
        source.setEnabled(enabled);
        return source;
    }
}
