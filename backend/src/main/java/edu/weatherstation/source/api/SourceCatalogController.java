package edu.weatherstation.source.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import edu.weatherstation.source.application.SourceCatalogService;
import edu.weatherstation.source.infrastructure.persistence.WeatherSourceEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/sources")
public class SourceCatalogController {
    private final SourceCatalogService catalog;
    public SourceCatalogController(SourceCatalogService catalog) { this.catalog = catalog; }

    @GetMapping public List<WeatherSourceEntity> list() { return catalog.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WeatherSourceEntity create(@Valid @RequestBody CreateSource request) {
        return catalog.create(request.code(), request.name(), request.type(), request.provider(), request.attribution());
    }

    @PatchMapping("/{id}/enabled")
    public WeatherSourceEntity setEnabled(@PathVariable UUID id, @RequestBody EnabledRequest request) {
        return catalog.setEnabled(id, request.enabled());
    }

    public record CreateSource(@NotBlank String code, @NotBlank String name, @NotBlank String type, String provider, String attribution) {}
    public record EnabledRequest(boolean enabled) {}
}
