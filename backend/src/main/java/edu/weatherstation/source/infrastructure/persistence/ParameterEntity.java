package edu.weatherstation.source.infrastructure.persistence;

import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "parameter")
public class ParameterEntity {
    @Id private UUID id;
    @Column(nullable = false, unique = true, length = 80) private String code;
    @Column(nullable = false, length = 160) private String name;
    @Column(name = "canonical_unit", nullable = false, length = 32) private String canonicalUnit;
    @Column(columnDefinition = "text") private String description;
    @Column(nullable = false) private boolean enabled;
    protected ParameterEntity() {}
    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getCanonicalUnit() { return canonicalUnit; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
}
