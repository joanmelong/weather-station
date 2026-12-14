package edu.weatherstation.source.infrastructure.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Table;

@Entity
@Table(name = "weather_source")
public class WeatherSourceEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable = false, unique = true, length = 80) private String code;
    @Column(nullable = false, length = 160) private String name;
    @Column(name = "source_type", nullable = false, length = 24) private String sourceType;
    @Column(length = 160) private String provider;
    @Column(columnDefinition = "text") private String attribution;
    @Column(nullable = false) private boolean enabled = true;

    protected WeatherSourceEntity() {}
    public WeatherSourceEntity(String code, String name, String sourceType, String provider, String attribution) {
        this.code = code; this.name = name; this.sourceType = sourceType;
        this.provider = provider; this.attribution = attribution;
    }
    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getSourceType() { return sourceType; }
    public String getProvider() { return provider; }
    public String getAttribution() { return attribution; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
