package edu.weatherstation.source.application;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.weatherstation.source.domain.WeatherSource;
import edu.weatherstation.source.infrastructure.persistence.WeatherSourceJpaRepository;

@Service
public class WeatherSourceFactory {
    private final WeatherSourceJpaRepository catalog;
    private final Map<String, WeatherSource> providers;

    public WeatherSourceFactory(WeatherSourceJpaRepository catalog, Map<String, WeatherSource> providers) {
        this.catalog = catalog; this.providers = providers;
    }

    @Transactional(readOnly = true)
    public WeatherSource forEnabledSource(String sourceCode) {
        var source = catalog.findByCode(sourceCode).orElseThrow(() -> new IllegalArgumentException("Source inconnue: " + sourceCode));
        if (!source.isEnabled()) throw new IllegalStateException("Source désactivée: " + sourceCode);
        String providerBean = switch (sourceCode) {
            case "open-meteo" -> "openMeteoAdapter";
            case "simulator" -> "simulated";
            default -> throw new IllegalArgumentException("Aucun adaptateur déclaré pour la source: " + sourceCode);
        };
        var provider = providers.get(providerBean);
        if (provider == null) throw new IllegalStateException("L’adaptateur de source n’est pas activé: " + sourceCode);
        return provider;
    }
}
