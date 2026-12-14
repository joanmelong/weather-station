package edu.weatherstation.shared.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import edu.weatherstation.application.facade.WeatherStationFacade;
import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.history.application.MeasurementPage;
import edu.weatherstation.history.application.MeasurementView;
import edu.weatherstation.history.application.SourceFreshness;
import edu.weatherstation.measurement.application.IngestionResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class WeatherApiController {
    private final WeatherStationFacade facade;
    public WeatherApiController(WeatherStationFacade facade) { this.facade = facade; }

    @GetMapping("/sources") public List<WeatherStationFacade.SourceView> sources() { return facade.listSources(); }
    @GetMapping("/sources/{code}/status") public SourceFreshness sourceStatus(@PathVariable String code) { return facade.sourceStatus(code); }
    @GetMapping("/parameters") public List<WeatherStationFacade.ParameterView> parameters() { return facade.listParameters(); }
    @GetMapping("/status") public List<SourceFreshness> currentStatus() { return facade.currentStatus(); }
    @GetMapping("/measurements/latest") public List<MeasurementView> latest(@RequestParam(required = false) String source) {
        return facade.latestMeasurements(source);
    }
    @GetMapping("/measurements/{id}") public MeasurementView get(@PathVariable UUID id) { return facade.getMeasurement(id); }

    @GetMapping("/measurements")
    public MeasurementPage search(@RequestParam(required = false) String source,
            @RequestParam(required = false) String parameter, @RequestParam(required = false) String dataKind,
            @RequestParam(required = false) String quality, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size, @RequestParam(defaultValue = "observedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction, @RequestParam(required = false) Double minLatitude,
            @RequestParam(required = false) Double minLongitude, @RequestParam(required = false) Double maxLatitude,
            @RequestParam(required = false) Double maxLongitude) {
        return facade.searchMeasurements(new WeatherQuery(source, parameter, dataKind, quality, from, to, page, size,
                sortBy, direction, minLatitude, minLongitude, maxLatitude, maxLongitude));
    }

    @PostMapping("/measurements")
    public ResponseEntity<IngestionResult> ingest(@Valid @RequestBody ObservationRequest request) {
        IngestionResult result = facade.ingest(request.toDomain());
        return ResponseEntity.status(result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
    }
}
