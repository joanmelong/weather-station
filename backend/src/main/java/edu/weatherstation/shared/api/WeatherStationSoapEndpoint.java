package edu.weatherstation.shared.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;

import edu.weatherstation.application.facade.WeatherStationFacade;
import edu.weatherstation.application.query.WeatherQuery;
import edu.weatherstation.history.application.MeasurementPage;
import edu.weatherstation.history.application.MeasurementView;
import edu.weatherstation.measurement.application.IngestionResult;
import edu.weatherstation.shared.domain.DataQuality;
import edu.weatherstation.shared.domain.WeatherObservation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

@Endpoint
public class WeatherStationSoapEndpoint {
    private static final String NS = WeatherStationSoapConfiguration.NAMESPACE;
    private final WeatherStationFacade facade;

    public WeatherStationSoapEndpoint(WeatherStationFacade facade) { this.facade = facade; }

    @PayloadRoot(namespace = NS, localPart = "GetMeasurementsRequest")
    @ResponsePayload
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR','SUBSCRIBER','API_CLIENT')")
    public Source getMeasurements(@RequestPayload Element request) {
        String source = text(request, "source");
        String parameter = text(request, "parameter");
        Instant from = instant(text(request, "from"));
        Instant to = instant(text(request, "to"));
        int page = integer(text(request, "page"), 0);
        int size = integer(text(request, "size"), 50);
        MeasurementPage measurements = facade.searchMeasurements(new WeatherQuery(source, parameter, null, null, from, to,
                page, size, "observedAt", "desc", null, null, null, null));
        Document document = newDocument();
        Element root = root(document, "GetMeasurementsResponse");
        append(document, root, "totalElements", measurements.totalElements());
        append(document, root, "page", measurements.page());
        append(document, root, "size", measurements.size());
        for (MeasurementView value : measurements.content()) appendMeasurement(document, root, "measurement", value);
        return new DOMSource(document);
    }

    @PayloadRoot(namespace = NS, localPart = "RecordObservationRequest")
    @ResponsePayload
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR','API_CLIENT')")
    public Source recordObservation(@RequestPayload Element request) {
        WeatherObservation observation = new WeatherObservation(text(request, "sourceId"),
                text(request, "sourceObservationId"), text(request, "parameterCode"),
                new BigDecimal(required(request, "value")), required(request, "unit"),
                Instant.parse(required(request, "observedAt")), decimal(request, "latitude"), decimal(request, "longitude"),
                DataQuality.valueOf(required(request, "quality")), required(request, "dataKind"), text(request, "provider"));
        IngestionResult result = facade.ingest(observation);
        Document document = newDocument();
        Element root = root(document, "RecordObservationResponse");
        append(document, root, "measurementId", result.measurementId());
        append(document, root, "duplicate", result.duplicate());
        return new DOMSource(document);
    }

    private static void appendMeasurement(Document document, Element parent, String elementName, MeasurementView value) {
        Element measurement = child(document, parent, elementName);
        append(document, measurement, "id", value.id());
        append(document, measurement, "sourceCode", value.sourceCode());
        append(document, measurement, "parameterCode", value.parameterCode());
        append(document, measurement, "value", value.value());
        append(document, measurement, "unit", value.unit());
        append(document, measurement, "observedAt", value.observedAt());
        append(document, measurement, "dataKind", value.dataKind());
        append(document, measurement, "quality", value.quality());
        appendNullable(document, measurement, "provider", value.provider());
        appendNullable(document, measurement, "latitude", value.latitude());
        appendNullable(document, measurement, "longitude", value.longitude());
    }

    private static Document newDocument() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().newDocument();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create SOAP response", exception);
        }
    }

    private static Element root(Document document, String name) {
        Element root = document.createElementNS(NS, "w:" + name);
        root.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:w", NS);
        root.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:xsi", "http://www.w3.org/2001/XMLSchema-instance");
        document.appendChild(root);
        return root;
    }

    private static Element child(Document document, Element parent, String name) {
        Element element = document.createElementNS(NS, "w:" + name);
        parent.appendChild(element);
        return element;
    }

    private static void append(Document document, Element parent, String name, Object value) {
        child(document, parent, name).setTextContent(String.valueOf(value));
    }

    private static void appendNullable(Document document, Element parent, String name, Object value) {
        Element element = child(document, parent, name);
        if (value == null) element.setAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "xsi:nil", "true");
        else element.setTextContent(String.valueOf(value));
    }

    private static String text(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS(NS, name);
        if (nodes.getLength() == 0) return null;
        return nodes.item(0).getTextContent().trim();
    }

    private static String required(Element parent, String name) {
        String value = text(parent, name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
        return value;
    }

    private static Instant instant(String value) { return value == null || value.isBlank() ? null : Instant.parse(value); }
    private static int integer(String value, int fallback) { return value == null || value.isBlank() ? fallback : Integer.parseInt(value); }
    private static Double decimal(Element parent, String name) {
        String value = text(parent, name);
        return value == null || value.isBlank() ? null : Double.valueOf(value);
    }
}
