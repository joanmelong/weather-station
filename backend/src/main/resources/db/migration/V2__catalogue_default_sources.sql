INSERT INTO weather_source(code, name, source_type, provider, attribution, enabled)
VALUES ('open-meteo', 'Open-Meteo', 'EXTERNAL', 'Open-Meteo', 'Open-Meteo weather API', TRUE),
       ('simulator', 'Générateur de démonstration', 'SIMULATED', 'Weather Station', 'Données synthétiques générées localement', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO source_parameter(source_id, parameter_id, accepted_unit)
SELECT s.id, p.id, units.unit FROM weather_source s
CROSS JOIN (VALUES ('AIR_TEMPERATURE', '°C'), ('RELATIVE_HUMIDITY', '%'), ('AIR_PRESSURE', 'hPa')) AS units(code, unit)
JOIN parameter p ON p.code = units.code
WHERE s.code IN ('open-meteo', 'simulator')
ON CONFLICT DO NOTHING;
