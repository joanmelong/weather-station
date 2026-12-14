package edu.weatherstation.shared.api;

import java.util.Properties;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.Ordered;
import org.springframework.ws.wsdl.WsdlDefinition;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;
import org.springframework.ws.soap.server.endpoint.SoapFaultMappingExceptionResolver;

@Configuration(proxyBeanMethods = false)
public class WeatherStationSoapConfiguration {
    public static final String NAMESPACE = "https://weatherstation.edu/soap/v1";

    @Bean
    XsdSchema weatherStationSchema() {
        return new SimpleXsdSchema(new ClassPathResource("soap/weather-station.xsd"));
    }

    @Bean
    WsdlDefinition weatherStation(XsdSchema weatherStationSchema) {
        var definition = new DefaultWsdl11Definition();
        definition.setPortTypeName("WeatherStationPort");
        definition.setServiceName("WeatherStationService");
        definition.setLocationUri("/soap");
        definition.setTargetNamespace(NAMESPACE);
        definition.setSchema(weatherStationSchema);
        definition.setCreateSoap11Binding(true);
        definition.setCreateSoap12Binding(true);
        return definition;
    }

    @Bean
    SoapFaultMappingExceptionResolver soapFaultMappingExceptionResolver() {
        var resolver = new SoapFaultMappingExceptionResolver();
        var mappings = new Properties();
        mappings.setProperty("IllegalArgumentException", "CLIENT,INVALID_REQUEST");
        mappings.setProperty("NoSuchElementException", "CLIENT,NOT_FOUND");
        mappings.setProperty("AccessDeniedException", "CLIENT,FORBIDDEN");
        resolver.setExceptionMappings(mappings);
        var fallback = new org.springframework.ws.soap.server.endpoint.SoapFaultDefinition();
        fallback.setFaultCode(org.springframework.ws.soap.server.endpoint.SoapFaultDefinition.SERVER);
        fallback.setFaultStringOrReason("INTERNAL_ERROR");
        resolver.setDefaultFault(fallback);
        resolver.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return resolver;
    }
}
