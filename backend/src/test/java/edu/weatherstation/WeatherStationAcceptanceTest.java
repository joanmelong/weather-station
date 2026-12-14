package edu.weatherstation;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import edu.weatherstation.security.application.UserAccountService;
import edu.weatherstation.security.domain.UserRole;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WeatherStationAcceptanceTest {
    @LocalServerPort
    private int port;

    @Autowired
    private UserAccountService users;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient transport = HttpClient.newHttpClient();

    @Test
    void restSoapPostgisRealtimeReplayAndExportsWorkTogether() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String adminName = "qa-admin-" + suffix;
        String adminPassword = "QA-admin-" + UUID.randomUUID() + "!";
        users.create(adminName, adminPassword, UserRole.ADMIN);
        ApiClient admin = new ApiClient(adminName, adminPassword);
        assertThat(asMap(admin.get("/api/v1/session")).get("roles").toString()).contains("ADMIN");

        assertThat(call(null, "GET", "/api/v1/status", null, null).status()).isEqualTo(401);
        assertThat(call(null, "GET", "/openapi.yaml", null, null).text()).contains("/api/v1/measurements/export");
        assertThat(call(null, "GET", "/soap/weatherStation.wsdl", null, null).text())
                .contains("GetMeasurements", "RecordObservation");
        assertThat(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname='postgis')", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class)).isGreaterThanOrEqualTo(4);

        String subscriberName = "qa-sub-" + suffix;
        String subscriberPassword = "QA-subscriber-" + UUID.randomUUID() + "!";
        assertThat(admin.post("/api/v1/security/users",
                Map.of("username", subscriberName, "password", subscriberPassword, "role", "SUBSCRIBER"))
                .status()).isEqualTo(201);
        ApiClient subscriber = new ApiClient(subscriberName, subscriberPassword);

        Instant observedAt = Instant.now().minusSeconds(5);
        Map<String, Object> firstObservation = observation("qa-rest-" + suffix, observedAt, 21.5);
        assertThat(subscriber.post("/api/v1/measurements", firstObservation).status()).isEqualTo(403);

        ApiResult firstResponse = admin.post("/api/v1/measurements", firstObservation);
        assertThat(firstResponse.status()).as(firstResponse.text()).isEqualTo(201);
        String firstMeasurement = asMap(firstResponse).get("measurementId").toString();
        assertThat(jdbc.queryForObject("SELECT ST_SRID(location) FROM measurement WHERE id=?", Integer.class,
                UUID.fromString(firstMeasurement))).isEqualTo(4326);
        assertThat(jdbc.queryForObject("SELECT ST_X(location) FROM measurement WHERE id=?", Double.class,
                UUID.fromString(firstMeasurement))).isEqualTo(-3.7);

        ApiResult duplicate = admin.post("/api/v1/measurements", firstObservation);
        assertThat(duplicate.status()).isEqualTo(200);
        assertThat(asMap(duplicate).get("measurementId").toString()).isEqualTo(firstMeasurement);
        assertThat(asMap(duplicate).get("duplicate")).isEqualTo(true);
        UUID firstEvent = eventFor(UUID.fromString(firstMeasurement));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE aggregate_id=?", Integer.class,
                UUID.fromString(firstMeasurement))).isEqualTo(1);

        Map<String, Object> invalidRestObservation = new java.util.HashMap<>(firstObservation);
        invalidRestObservation.put("sourceId", "unknown-" + suffix);
        assertThat(admin.post("/api/v1/measurements", invalidRestObservation).status()).isEqualTo(400);

        String from = observedAt.minusSeconds(1).toString();
        String filter = "source=simulator&parameter=AIR_TEMPERATURE&dataKind=SIMULATED&quality=VALID&from=" + from;
        ApiResult history = admin.get("/api/v1/measurements?" + filter);
        assertThat(history.status()).as(history.text()).isEqualTo(200);
        assertThat(asMap(history).get("content").toString()).contains(firstMeasurement);

        ApiResult csv = admin.get("/api/v1/measurements/export?format=csv&" + filter);
        assertThat(csv.status()).isEqualTo(200);
        assertThat(csv.header("content-type")).isEqualTo("text/csv");
        assertThat(csv.header("content-disposition")).contains(".csv");
        assertThat(csv.text()).startsWith("\uFEFF\"measurement_id\"").contains(firstMeasurement);

        ApiResult xls = admin.get("/api/v1/measurements/export?format=xls&" + filter);
        assertThat(xls.status()).isEqualTo(200);
        assertThat(xls.header("content-type")).isEqualTo("application/vnd.ms-excel");
        try (var workbook = new HSSFWorkbook(new java.io.ByteArrayInputStream(xls.body()))) {
            assertThat(workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).isEqualTo("Measurement ID");
            assertThat(workbook.getSheetAt(0).getLastRowNum()).isGreaterThanOrEqualTo(1);
        }
        assertThat(admin.get("/api/v1/measurements/export?format=pdf").status()).isEqualTo(400);
        assertThat(admin.get("/api/v1/measurements/export?format=csv&limit=5001").status()).isEqualTo(400);
        ApiResult emptyCsv = admin.get("/api/v1/measurements/export?format=csv&source=simulator&parameter=NOT_A_PARAMETER");
        assertThat(emptyCsv.text()).startsWith("\uFEFF\"measurement_id\"").doesNotContain("qa-rest-" + suffix);

        String soapObservationId = "qa-soap-" + suffix;
        String soapRecord = soapEnvelope("""
                <w:RecordObservationRequest>
                  <w:sourceId>simulator</w:sourceId><w:sourceObservationId>%s</w:sourceObservationId>
                  <w:parameterCode>AIR_TEMPERATURE</w:parameterCode><w:value>22.25</w:value><w:unit>°C</w:unit>
                  <w:observedAt>%s</w:observedAt><w:quality>VALID</w:quality><w:dataKind>OBSERVATION</w:dataKind>
                  <w:provider>WSI-QA</w:provider>
                </w:RecordObservationRequest>
                """.formatted(soapObservationId, observedAt.plusSeconds(1)));
        assertThat(soapPost(null, soapRecord).status()).isEqualTo(401);
        ApiResult forbiddenSoapWrite = soapPost(subscriber, soapRecord);
        assertThat(forbiddenSoapWrite.status()).isEqualTo(500);
        assertThat(forbiddenSoapWrite.text()).contains("FORBIDDEN");
        assertThat(soapPost(admin, soapRecord).text()).contains("<w:duplicate>false</w:duplicate>");
        assertThat(soapPost(admin, soapRecord).text()).contains("<w:duplicate>true</w:duplicate>");
        String invalidSoapRecord = soapRecord.replace("<w:sourceId>simulator</w:sourceId>",
                "<w:sourceId>unknown-" + suffix + "</w:sourceId>");
        ApiResult invalidSoap = soapPost(admin, invalidSoapRecord);
        assertThat(invalidSoap.status()).isEqualTo(500);
        assertThat(invalidSoap.text()).contains("INVALID_REQUEST");
        ApiResult soapRead = soapPost(subscriber, soapEnvelope("""
                <w:GetMeasurementsRequest><w:source>simulator</w:source><w:parameter>AIR_TEMPERATURE</w:parameter>
                  <w:from>%s</w:from><w:page>0</w:page><w:size>50</w:size>
                </w:GetMeasurementsRequest>
                """.formatted(observedAt.minusSeconds(1))));
        assertThat(soapRead.status()).isEqualTo(200);
        assertThat(soapRead.text()).contains("GetMeasurementsResponse", "22.25", "WSI-QA", "AIR_TEMPERATURE");

        Map<String, Object> secondResponseBody = asMap(admin.post("/api/v1/measurements",
                observation("qa-replay-" + suffix, observedAt.plusSeconds(2), 23.0)));
        String secondMeasurement = secondResponseBody.get("measurementId").toString();

        ApiResult registration = subscriber.post("/api/v1/devices", Map.of("name", "QA browser " + suffix.substring(0, 8)));
        assertThat(registration.status()).isEqualTo(201);
        Map device = (Map) asMap(registration).get("device");
        String deviceId = device.get("id").toString();
        String externalId = device.get("externalId").toString();
        String activationToken = asMap(registration).get("activationToken").toString();
        assertThat(device.get("globalSubscription")).isEqualTo(true);
        assertThat(call(null, "POST", "/api/v1/devices/activate",
                Map.of("externalId", externalId, "activationToken", activationToken), "application/json").status()).isEqualTo(200);

        ApiResult ticket = subscriber.post("/api/v1/realtime/tickets", Map.of("deviceId", deviceId));
        assertThat(ticket.status()).isEqualTo(201);
        RecordingListener listener = new RecordingListener();
        WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .subprotocols("weather-station.v1", "ticket." + asMap(ticket).get("token"))
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/notifications"), listener)
                .get(10, TimeUnit.SECONDS);
        try {
            assertThat(listener.take(frame -> frame.contains("\"type\":\"connected\""))).isNotNull();
            socket.sendText("{\"type\":\"resume\",\"lastEventId\":\"" + firstEvent + "\"}", true).join();
            assertThat(listener.take(frame -> frame.contains("\"type\":\"measurement.created\"")
                    && frame.contains(secondMeasurement))).contains(secondMeasurement);
            assertThat(listener.take(frame -> frame.contains("\"type\":\"resume.completed\""))).isNotNull();

            Map<String, Object> liveResponse = asMap(admin.post("/api/v1/measurements",
                    observation("qa-live-" + suffix, observedAt.plusSeconds(3), 24.0)));
            String liveMeasurement = liveResponse.get("measurementId").toString();
            assertThat(listener.take(frame -> frame.contains("\"type\":\"measurement.created\"")
                    && frame.contains(liveMeasurement))).contains(liveMeasurement);

            UUID secondEvent = eventFor(UUID.fromString(secondMeasurement));
            ApiResult replay = subscriber.get("/api/v1/realtime/events?deviceId=" + deviceId + "&after=" + secondEvent);
            assertThat(replay.status()).isEqualTo(200);
            assertThat(asMap(replay).get("events").toString()).contains(liveMeasurement);
        } finally {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "test complete").join();
        }
    }

    private Map<String, Object> observation(String id, Instant observedAt, double value) {
        return Map.ofEntries(Map.entry("sourceId", "simulator"), Map.entry("sourceObservationId", id),
                Map.entry("parameterCode", "AIR_TEMPERATURE"), Map.entry("value", value), Map.entry("unit", "°C"),
                Map.entry("observedAt", observedAt.toString()), Map.entry("latitude", 40.4),
                Map.entry("longitude", -3.7), Map.entry("quality", "VALID"),
                Map.entry("dataKind", "SIMULATED"), Map.entry("provider", "WSI-QA"));
    }

    private UUID eventFor(UUID measurementId) {
        return jdbc.queryForObject("SELECT id FROM outbox_event WHERE aggregate_id=?", UUID.class, measurementId);
    }

    private ApiResult soapPost(ApiClient client, String xml) throws Exception {
        return call(client, "POST", "/soap", xml, "text/xml; charset=UTF-8");
    }

    private Map<String, Object> asMap(ApiResult response) throws java.io.IOException {
        return objectMapper.readValue(response.body(), Map.class);
    }

    private ApiResult call(ApiClient client, String method, String path, Object body, String contentType) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(url(path))).header("Accept", "*/*");
        if (client != null) {
            String credentials = client.username() + ":" + client.password();
            builder.header("Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
        }
        HttpRequest.BodyPublisher publisher;
        if (body == null) {
            publisher = HttpRequest.BodyPublishers.noBody();
        } else {
            String payload = body instanceof String string ? string : objectMapper.writeValueAsString(body);
            builder.header("Content-Type", contentType);
            if (contentType != null && contentType.startsWith("text/xml")) builder.header("SOAPAction", "\"\"");
            publisher = HttpRequest.BodyPublishers.ofString(payload);
        }
        HttpResponse<byte[]> response = transport.send(builder.method(method, publisher).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        return new ApiResult(response.statusCode(), response.headers().map(), response.body());
    }

    private final class ApiClient {
        private final String username;
        private final String password;
        private ApiClient(String username, String password) { this.username = username; this.password = password; }
        private String username() { return username; }
        private String password() { return password; }
        private ApiResult get(String path) throws Exception { return call(this, "GET", path, null, null); }
        private ApiResult post(String path, Object body) throws Exception { return call(this, "POST", path, body, "application/json"); }
    }

    private record ApiResult(int status, Map<String, List<String>> headers, byte[] body) {
        private String text() { return new String(body, StandardCharsets.UTF_8); }
        private String header(String name) {
            return headers.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(name))
                    .flatMap(entry -> entry.getValue().stream()).findFirst().orElse("");
        }
    }

    private static String soapEnvelope(String payload) {
        return "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "xmlns:w=\"https://weatherstation.edu/soap/v1\"><soap:Body>" + payload
                + "</soap:Body></soap:Envelope>";
    }

    private String url(String path) { return "http://127.0.0.1:" + port + path; }

    private static final class RecordingListener implements WebSocket.Listener {
        private final LinkedBlockingQueue<String> frames = new LinkedBlockingQueue<>();

        @Override public void onOpen(WebSocket webSocket) { webSocket.request(1); }

        @Override
        public CompletableFuture<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (last) frames.offer(data.toString());
            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        String take(Predicate<String> predicate) throws InterruptedException {
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (System.nanoTime() < deadline) {
                String frame = frames.poll(250, TimeUnit.MILLISECONDS);
                if (frame != null && predicate.test(frame)) return frame;
            }
            return null;
        }
    }
}
