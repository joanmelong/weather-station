package edu.weatherstation.export.api;

import java.time.Instant;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.weatherstation.export.application.MeasurementExportService;

@RestController
@RequestMapping("/api/v1/measurements")
public class MeasurementExportController {
    private final MeasurementExportService exports;

    public MeasurementExportController(MeasurementExportService exports) { this.exports = exports; }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam String format, @RequestParam(required = false) String source,
            @RequestParam(required = false) String parameter, @RequestParam(required = false) String dataKind,
            @RequestParam(required = false) String quality, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "1000") int limit,
            @RequestParam(defaultValue = "observedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(required = false) Double minLatitude, @RequestParam(required = false) Double minLongitude,
            @RequestParam(required = false) Double maxLatitude, @RequestParam(required = false) Double maxLongitude) {
        var document = exports.export(format, source, parameter, dataKind, quality, from, to, limit, sortBy,
                direction, minLatitude, minLongitude, maxLatitude, maxLongitude);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(document.filename()).build().toString())
                .body(document.content());
    }
}
