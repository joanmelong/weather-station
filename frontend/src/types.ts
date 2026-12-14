export type Role = 'ADMIN' | 'OPERATOR' | 'SUBSCRIBER' | 'API_CLIENT';

export interface Credentials {
  username: string;
  password: string;
}

export interface SessionView {
  username: string;
  roles: Role[];
}

export interface WeatherSource {
  code: string;
  name: string;
  type: string;
  provider: string | null;
  attribution: string | null;
  enabled: boolean;
}

export interface WeatherParameter {
  code: string;
  name: string;
  canonicalUnit: string;
  description: string | null;
  enabled: boolean;
}

export interface SourceFreshness {
  sourceCode: string;
  enabled: boolean;
  state: 'NO_DATA' | 'FRESH' | 'STALE' | string;
  latestMeasurementAt: string | null;
  staleAfterSeconds: number;
}

export interface Measurement {
  id: string;
  sourceCode: string;
  parameterCode: string;
  value: number | string;
  unit: string;
  observedAt: string;
  dataKind: 'OBSERVATION' | 'FORECAST' | 'SIMULATED' | string;
  quality: 'VALID' | 'SUSPECT' | 'INVALID' | 'UNKNOWN' | string;
  provider: string | null;
  latitude: number | null;
  longitude: number | null;
}

export interface MeasurementPage {
  content: Measurement[];
  totalElements: number;
  page: number;
  size: number;
  totalPages: number;
}

export interface Station {
  id: string;
  label: string;
  sourceCode: string;
  latitude: number | null;
  longitude: number | null;
  measurements: Measurement[];
}

export interface DeviceView {
  id: string;
  externalId: string;
  name: string;
  status: string;
  createdAt: string;
  activatedAt: string | null;
  revokedAt: string | null;
  globalSubscription: boolean;
}

export interface DeviceRegistration {
  device: DeviceView;
  activationToken: string;
}

export interface WebSocketConnectionTicket {
  token: string;
  endpoint: string;
  subprotocols: string[];
  expiresAt: string;
}

export interface OutboxStatus {
  pending: number;
  failed: number;
  oldestPendingAt: string | null;
}

export interface ApiErrorBody {
  code?: string;
  message?: string;
}
