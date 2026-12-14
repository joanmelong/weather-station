CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE weather_source (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(80) NOT NULL UNIQUE,
    name            VARCHAR(160) NOT NULL,
    source_type     VARCHAR(24) NOT NULL CHECK (source_type IN ('SIMULATED', 'EXTERNAL', 'MANUAL')),
    provider        VARCHAR(160),
    attribution     TEXT,
    location        geometry(Point, 4326),
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_weather_source_location ON weather_source USING GIST (location);

CREATE TABLE parameter (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(80) NOT NULL UNIQUE,
    name            VARCHAR(160) NOT NULL,
    canonical_unit  VARCHAR(32) NOT NULL,
    description     TEXT,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE source_parameter (
    source_id       UUID NOT NULL REFERENCES weather_source(id) ON DELETE RESTRICT,
    parameter_id    UUID NOT NULL REFERENCES parameter(id) ON DELETE RESTRICT,
    accepted_unit   VARCHAR(32) NOT NULL,
    PRIMARY KEY (source_id, parameter_id, accepted_unit)
);

CREATE TABLE measurement (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id             UUID NOT NULL REFERENCES weather_source(id) ON DELETE RESTRICT,
    parameter_id          UUID NOT NULL REFERENCES parameter(id) ON DELETE RESTRICT,
    source_observation_id VARCHAR(255),
    data_kind             VARCHAR(24) NOT NULL CHECK (data_kind IN ('SIMULATED', 'OBSERVATION', 'FORECAST')),
    value                 NUMERIC(20, 8) NOT NULL,
    canonical_unit        VARCHAR(32) NOT NULL,
    observed_at           TIMESTAMPTZ NOT NULL,
    location              geometry(Point, 4326),
    quality               VARCHAR(24) NOT NULL CHECK (quality IN ('VALID', 'SUSPECT', 'INVALID', 'UNKNOWN')),
    provenance            JSONB NOT NULL DEFAULT '{}'::jsonb,
    ingested_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_measurement_longitude CHECK (location IS NULL OR (ST_X(location) BETWEEN -180 AND 180)),
    CONSTRAINT ck_measurement_latitude CHECK (location IS NULL OR (ST_Y(location) BETWEEN -90 AND 90))
);
CREATE UNIQUE INDEX uq_measurement_source_observation
    ON measurement (source_id, source_observation_id) WHERE source_observation_id IS NOT NULL;
CREATE INDEX ix_measurement_history ON measurement (source_id, parameter_id, observed_at DESC, id);
CREATE INDEX ix_measurement_observed_at ON measurement (observed_at DESC);
CREATE INDEX ix_measurement_location ON measurement USING GIST (location);

CREATE TABLE app_user (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username        VARCHAR(120) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(24) NOT NULL CHECK (role IN ('ADMIN', 'OPERATOR', 'SUBSCRIBER', 'API_CLIENT')),
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE device (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id        UUID REFERENCES app_user(id) ON DELETE RESTRICT,
    external_id     VARCHAR(180) NOT NULL UNIQUE,
    name            VARCHAR(160) NOT NULL,
    status          VARCHAR(24) NOT NULL CHECK (status IN ('PENDING', 'ACTIVE', 'REVOKED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at      TIMESTAMPTZ
);

CREATE TABLE subscription (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id       UUID NOT NULL REFERENCES device(id) ON DELETE RESTRICT,
    parameter_id    UUID REFERENCES parameter(id) ON DELETE RESTRICT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_subscription_device_parameter UNIQUE (device_id, parameter_id)
);
CREATE UNIQUE INDEX uq_subscription_device_global ON subscription(device_id) WHERE parameter_id IS NULL;

CREATE TABLE ingestion_state (
    source_id       UUID PRIMARY KEY REFERENCES weather_source(id) ON DELETE RESTRICT,
    last_attempt_at TIMESTAMPTZ,
    last_success_at TIMESTAMPTZ,
    last_error      TEXT,
    cursor          JSONB NOT NULL DEFAULT '{}'::jsonb
);

CREATE TABLE outbox_event (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type  VARCHAR(80) NOT NULL,
    aggregate_id    UUID NOT NULL,
    event_type      VARCHAR(120) NOT NULL,
    payload         JSONB NOT NULL,
    occurred_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at    TIMESTAMPTZ,
    attempts        INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0)
);
CREATE INDEX ix_outbox_pending ON outbox_event (occurred_at, id) WHERE published_at IS NULL;

INSERT INTO parameter (code, name, canonical_unit, description) VALUES
    ('AIR_TEMPERATURE', 'Température de l’air', '°C', 'Température de l’air à proximité de la station.'),
    ('AIR_PRESSURE', 'Pression atmosphérique', 'hPa', 'Pression atmosphérique.'),
    ('RELATIVE_HUMIDITY', 'Humidité relative', '%', 'Humidité relative de l’air.');
