import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import { ApiError, apiRequest, exportMeasurements, toMeasurementQuery } from './api';
import WeatherMap from './components/WeatherMap';
import type {
  Credentials,
  DeviceRegistration,
  Measurement,
  MeasurementPage,
  OutboxStatus,
  Role,
  SessionView,
  SourceFreshness,
  Station,
  WeatherParameter,
  WeatherSource,
  WebSocketConnectionTicket,
} from './types';

type PageId = 'weather' | 'stations' | 'map' | 'settings';

const navigation: { id: PageId; label: string; icon: string }[] = [
  { id: 'weather', label: 'Météo', icon: '☁' },
  { id: 'stations', label: 'Stations', icon: '☷' },
  { id: 'map', label: 'Carte', icon: '◈' },
  { id: 'settings', label: 'Réglages', icon: '⚙' },
];

function localDateTime(date: Date): string {
  const offset = date.getTimezoneOffset() * 60_000;
  return new Date(date.getTime() - offset).toISOString().slice(0, 16);
}

function toIso(value: string): string | undefined {
  return value ? new Date(value).toISOString() : undefined;
}

function roleLabel(role: Role): string {
  return ({ ADMIN: 'Administrateur', OPERATOR: 'Opérateur', SUBSCRIBER: 'Abonné', API_CLIENT: 'Client API' })[role];
}

function formatDate(value: string | null | undefined, options: Intl.DateTimeFormatOptions = {}): string {
  if (!value) return '—';
  return new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short', ...options }).format(new Date(value));
}

function parameterLabel(code: string, parameters: WeatherParameter[]): string {
  return parameters.find((item) => item.code === code)?.name || code.replaceAll('_', ' ').toLowerCase();
}

function freshnessLabel(state: string): string {
  if (state === 'FRESH') return 'À jour';
  if (state === 'STALE') return 'En retard';
  if (state === 'NO_DATA') return 'Aucune mesure';
  return state;
}

function makeStations(measurements: Measurement[], sources: WeatherSource[]): Station[] {
  const byKey = new Map<string, Station>();
  for (const source of sources) {
    byKey.set(`${source.code}:unlocated`, {
      id: `${source.code}:unlocated`, label: source.name, sourceCode: source.code,
      latitude: null, longitude: null, measurements: [],
    });
  }
  for (const measurement of measurements) {
    const hasCoordinates = measurement.latitude !== null && measurement.longitude !== null;
    const latitude = hasCoordinates ? Math.round(measurement.latitude! * 100) / 100 : null;
    const longitude = hasCoordinates ? Math.round(measurement.longitude! * 100) / 100 : null;
    const key = `${measurement.sourceCode}:${latitude ?? 'unlocated'}:${longitude ?? ''}`;
    if (!byKey.has(key)) {
      const label = hasCoordinates
        ? `${measurement.sourceCode} · ${latitude!.toFixed(2)}, ${longitude!.toFixed(2)}`
        : measurement.sourceCode;
      byKey.set(key, { id: key, label, sourceCode: measurement.sourceCode, latitude, longitude, measurements: [] });
    }
    byKey.get(key)!.measurements.push(measurement);
  }
  return [...byKey.values()].sort((left, right) => left.label.localeCompare(right.label, 'fr'));
}

function currentValue(measurements: Measurement[], code: string): Measurement | undefined {
  return measurements.find((item) => item.parameterCode === code);
}

function displayTemperature(measurement: Measurement | undefined, unit: 'C' | 'F'): string {
  if (!measurement) return '—';
  const celsius = Number(measurement.value);
  const value = unit === 'F' && measurement.unit.toLowerCase().includes('c') ? celsius * 9 / 5 + 32 : celsius;
  return `${Math.round(value)}°${unit}`;
}

function LoginView({ onLogin }: { onLogin: (username: string, password: string) => Promise<void> }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError('');
    setBusy(true);
    try {
      await onLogin(username.trim(), password);
      setPassword('');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Connexion impossible.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="login-shell">
      <section className="login-art" aria-hidden="true">
        <div className="umbrella-illustration">☂</div>
        <div className="login-art-orbit orbit-one" />
        <div className="login-art-orbit orbit-two" />
        <div className="login-art-caption"><span>WEATHER STATION</span><small>Les données météo, au même endroit.</small></div>
      </section>
      <section className="login-panel">
        <div className="brand brand-login"><span className="brand-mark">◔</span><span>Weather Station</span></div>
        <div className="login-copy"><span className="eyebrow">VOTRE CONSOLE MÉTÉO</span><h1>Bienvenue</h1><p>Connectez-vous pour consulter les stations et l’historique des mesures.</p></div>
        <form onSubmit={submit} className="login-form">
          <label>Identifiant<input autoComplete="username" value={username} onChange={(event) => setUsername(event.target.value)} required /></label>
          <label>Mot de passe<input type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} required /></label>
          {error && <p className="form-error" role="alert">{error}</p>}
          <button className="button button-primary button-wide" disabled={busy}>{busy ? 'Connexion…' : 'Se connecter'}<span>→</span></button>
        </form>
        <p className="login-footnote">Authentification Basic · Les identifiants restent en mémoire pendant cette session.</p>
      </section>
    </main>
  );
}

function App() {
  const [credentials, setCredentials] = useState<Credentials | null>(null);
  const [session, setSession] = useState<SessionView | null>(null);
  const [activePage, setActivePage] = useState<PageId>('weather');
  const [sources, setSources] = useState<WeatherSource[]>([]);
  const [parameters, setParameters] = useState<WeatherParameter[]>([]);
  const [statuses, setStatuses] = useState<SourceFreshness[]>([]);
  const [latest, setLatest] = useState<Measurement[]>([]);
  const [history, setHistory] = useState<Measurement[]>([]);
  const [forecasts, setForecasts] = useState<Measurement[]>([]);
  const [outbox, setOutbox] = useState<OutboxStatus | null>(null);
  const [selectedSource, setSelectedSource] = useState('');
  const [selectedParameter, setSelectedParameter] = useState('');
  const [search, setSearch] = useState('');
  const [filterFrom, setFilterFrom] = useState(() => localDateTime(new Date(Date.now() - 24 * 60 * 60 * 1000)));
  const [filterTo, setFilterTo] = useState(() => localDateTime(new Date()));
  const [temperatureUnit, setTemperatureUnit] = useState<'C' | 'F'>(() => localStorage.getItem('weatherStation.temperatureUnit') === 'F' ? 'F' : 'C');
  const [refreshSeconds, setRefreshSeconds] = useState(() => Number(localStorage.getItem('weatherStation.refreshSeconds') || 60));
  const [liveEnabled, setLiveEnabled] = useState(false);
  const [liveStatus, setLiveStatus] = useState('Notifications désactivées');
  const [liveCount, setLiveCount] = useState(0);
  const [loadedAt, setLoadedAt] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [operationError, setOperationError] = useState('');
  const [operationMessage, setOperationMessage] = useState('');
  const [createdUsername, setCreatedUsername] = useState('');
  const [creatingUser, setCreatingUser] = useState(false);

  const roles = session?.roles ?? [];
  const isAdmin = roles.includes('ADMIN');
  const canOperate = isAdmin || roles.includes('OPERATOR');
  const canSubscribe = roles.some((role) => ['ADMIN', 'OPERATOR', 'SUBSCRIBER'].includes(role));

  const stations = useMemo(() => makeStations(history, sources), [history, sources]);
  const selectedLatest = useMemo(() => {
    if (!selectedSource) return latest;
    const byParameter = new Map<string, Measurement>();
    history.filter((measurement) => measurement.sourceCode === selectedSource).forEach((measurement) => {
      const current = byParameter.get(measurement.parameterCode);
      if (!current || measurement.observedAt > current.observedAt) byParameter.set(measurement.parameterCode, measurement);
    });
    return [...byParameter.values()];
  }, [history, latest, selectedSource]);
  const filteredStations = useMemo(() => stations.filter((station) => {
    const query = search.toLocaleLowerCase('fr');
    const matchesSearch = !query || `${station.label} ${station.sourceCode}`.toLocaleLowerCase('fr').includes(query);
    return matchesSearch && (!selectedSource || station.sourceCode === selectedSource);
  }), [stations, search, selectedSource]);

  const loadDashboard = useCallback(async (auth: Credentials) => {
    setLoading(true);
    setLoadError('');
    try {
      const [sourceRows, parameterRows, statusRows, latestRows, historyPage, forecastPage] = await Promise.all([
        apiRequest<WeatherSource[]>('/api/v1/sources', auth),
        apiRequest<WeatherParameter[]>('/api/v1/parameters', auth),
        apiRequest<SourceFreshness[]>('/api/v1/status', auth),
        apiRequest<Measurement[]>('/api/v1/measurements/latest', auth),
        apiRequest<MeasurementPage>(`/api/v1/measurements${toMeasurementQuery({ size: 200 })}`, auth),
        apiRequest<MeasurementPage>(`/api/v1/measurements${toMeasurementQuery({ dataKind: 'FORECAST', size: 200 })}`, auth),
      ]);
      setSources(sourceRows);
      setParameters(parameterRows);
      setStatuses(statusRows);
      setLatest(latestRows);
      setHistory(historyPage.content);
      setForecasts(forecastPage.content);
      setLoadedAt(new Date().toISOString());

      if (auth && (roles.includes('ADMIN') || roles.includes('OPERATOR'))) {
        apiRequest<OutboxStatus>('/api/v1/realtime/outbox-status', auth).then(setOutbox).catch(() => setOutbox(null));
      } else {
        setOutbox(null);
      }
    } catch (failure) {
      const message = failure instanceof Error ? failure.message : 'Chargement des données impossible.';
      setLoadError(message);
      if (failure instanceof ApiError && failure.status === 401) {
        setCredentials(null);
        setSession(null);
      }
    } finally {
      setLoading(false);
    }
  }, [roles]);

  async function login(username: string, password: string) {
    const nextCredentials = { username, password };
    const current = await apiRequest<SessionView>('/api/v1/session', nextCredentials);
    setSession(current);
    setCredentials(nextCredentials);
    setActivePage('weather');
  }

  useEffect(() => {
    if (!credentials) return;
    void loadDashboard(credentials);
    const timer = window.setInterval(() => void loadDashboard(credentials), refreshSeconds * 1000);
    return () => window.clearInterval(timer);
  }, [credentials, loadDashboard, refreshSeconds]);

  useEffect(() => {
    localStorage.setItem('weatherStation.temperatureUnit', temperatureUnit);
  }, [temperatureUnit]);

  useEffect(() => {
    localStorage.setItem('weatherStation.refreshSeconds', String(refreshSeconds));
  }, [refreshSeconds]);

  useEffect(() => {
    if (!credentials || !session || !liveEnabled || !canSubscribe) return;
    let stopped = false;
    let socket: WebSocket | null = null;
    let retryTimer = 0;
    let retries = 0;
    const deviceKey = `weatherStation.device.${session.username}`;
    const cursorKey = `weatherStation.cursor.${session.username}`;

    const scheduleRetry = () => {
      if (stopped) return;
      const delay = Math.min(30_000, 1_000 * (2 ** Math.min(retries++, 5)));
      setLiveStatus(`Reconnexion dans ${Math.ceil(delay / 1_000)} s…`);
      retryTimer = window.setTimeout(() => void connect(), delay);
    };

    const connect = async () => {
      if (stopped) return;
      try {
        let deviceId = localStorage.getItem(deviceKey);
        if (!deviceId) {
          const registered = await apiRequest<DeviceRegistration>('/api/v1/devices', credentials, {
            method: 'POST', body: JSON.stringify({ name: 'Weather Station — console navigateur' }),
          });
          await apiRequest('/api/v1/devices/activate', credentials, {
            method: 'POST', body: JSON.stringify({ externalId: registered.device.externalId, activationToken: registered.activationToken }),
          });
          deviceId = registered.device.id;
          localStorage.setItem(deviceKey, deviceId);
        }
        await apiRequest(`/api/v1/devices/${deviceId}/subscriptions/global`, credentials, { method: 'PUT' });
        const ticket = await apiRequest<WebSocketConnectionTicket>('/api/v1/realtime/tickets', credentials, {
          method: 'POST', body: JSON.stringify({ deviceId }),
        });
        if (stopped) return;
        const address = new URL(ticket.endpoint, window.location.href);
        address.protocol = address.protocol === 'https:' ? 'wss:' : 'ws:';
        socket = new WebSocket(address, ticket.subprotocols);
        setLiveStatus('Connexion au flux…');
        socket.onopen = () => {
          retries = 0;
          setLiveStatus('En direct');
          const lastEventId = localStorage.getItem(cursorKey);
          if (lastEventId) socket?.send(JSON.stringify({ type: 'resume', lastEventId }));
        };
        socket.onmessage = (message) => {
          try {
            const frame = JSON.parse(String(message.data)) as { type?: string; eventId?: string; nextCursor?: string; moreAvailable?: boolean };
            if (frame.type === 'measurement.created' && frame.eventId) {
              localStorage.setItem(cursorKey, frame.eventId);
              setLiveCount((count) => count + 1);
              void loadDashboard(credentials);
            } else if (frame.type === 'resume.completed' && frame.nextCursor) {
              localStorage.setItem(cursorKey, frame.nextCursor);
              if (frame.moreAvailable) socket?.send(JSON.stringify({ type: 'resume', lastEventId: frame.nextCursor }));
            }
          } catch {
            setLiveStatus('Message temps réel illisible');
          }
        };
        socket.onerror = () => setLiveStatus('Flux indisponible, nouvelle tentative…');
        socket.onclose = () => scheduleRetry();
      } catch (failure) {
        if (failure instanceof ApiError && failure.status === 403) {
          setLiveEnabled(false);
          setLiveStatus('Le compte ne peut pas activer ce flux.');
          return;
        }
        setLiveStatus(failure instanceof Error ? failure.message : 'Connexion impossible.');
        scheduleRetry();
      }
    };

    void connect();
    return () => {
      stopped = true;
      window.clearTimeout(retryTimer);
      socket?.close(1000, 'Notifications désactivées');
    };
  }, [credentials, session, liveEnabled, canSubscribe, loadDashboard]);

  if (!credentials || !session) return <LoginView onLogin={login} />;

  const temperature = currentValue(selectedLatest, 'AIR_TEMPERATURE');
  const humidity = currentValue(selectedLatest, 'RELATIVE_HUMIDITY');
  const pressure = currentValue(selectedLatest, 'AIR_PRESSURE');
  const currentSource = sources.find((source) => source.code === (selectedSource || temperature?.sourceCode));
  const currentFreshness = statuses.find((status) => status.sourceCode === (selectedSource || temperature?.sourceCode));
  const selectedSourceRows = history.filter((measurement) => !selectedSource || measurement.sourceCode === selectedSource);
  const temperatures = selectedSourceRows.filter((measurement) => measurement.parameterCode === 'AIR_TEMPERATURE');
  const forecastDays = groupForecasts(forecasts, selectedSource);
  const primaryLocation = temperature?.latitude !== null && temperature?.latitude !== undefined
    ? `${temperature.latitude.toFixed(2)}, ${temperature.longitude?.toFixed(2) ?? '—'}`
    : currentSource?.name || 'Station météo';

  function changeSearch(value: string) {
    setSearch(value);
    const found = sources.find((source) => source.code.toLocaleLowerCase() === value.toLocaleLowerCase()
      || source.name.toLocaleLowerCase('fr') === value.toLocaleLowerCase('fr'));
    if (found) setSelectedSource(found.code);
  }

  async function runHistorySearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const auth = credentials;
    if (!auth) return;
    setOperationError('');
    setOperationMessage('');
    try {
      const query = toMeasurementQuery({
        source: selectedSource || undefined,
        parameter: selectedParameter || undefined,
        from: toIso(filterFrom),
        to: toIso(filterTo),
        size: 200,
      });
      const result = await apiRequest<MeasurementPage>(`/api/v1/measurements${query}`, auth);
      setHistory(result.content);
      setOperationMessage(`${result.totalElements} mesure(s) correspondant aux filtres.`);
    } catch (failure) {
      setOperationError(failure instanceof Error ? failure.message : 'Recherche impossible.');
    }
  }

  async function download(format: 'csv' | 'xls') {
    const auth = credentials;
    if (!auth) return;
    setOperationError('');
    setOperationMessage('');
    try {
      await exportMeasurements(auth, {
        source: selectedSource || undefined,
        parameter: selectedParameter || undefined,
        from: toIso(filterFrom),
        to: toIso(filterTo),
        sortBy: 'observedAt',
        direction: 'desc',
      }, format);
      setOperationMessage(`Export ${format.toUpperCase()} téléchargé.`);
    } catch (failure) {
      setOperationError(failure instanceof Error ? failure.message : 'Export impossible.');
    }
  }

  async function toggleLive() {
    const auth = credentials;
    const account = session;
    if (!auth || !account) return;
    setOperationError('');
    setOperationMessage('');
    if (!canSubscribe) {
      setOperationError('Le rôle du compte ne permet pas de gérer les abonnements.');
      return;
    }
    try {
      const deviceKey = `weatherStation.device.${account.username}`;
      let deviceId = localStorage.getItem(deviceKey);
      const turnOn = !liveEnabled;
      if (turnOn && !deviceId) {
        const registered = await apiRequest<DeviceRegistration>('/api/v1/devices', auth, {
          method: 'POST', body: JSON.stringify({ name: 'Weather Station — console navigateur' }),
        });
        await apiRequest('/api/v1/devices/activate', auth, {
          method: 'POST', body: JSON.stringify({ externalId: registered.device.externalId, activationToken: registered.activationToken }),
        });
        deviceId = registered.device.id;
        localStorage.setItem(deviceKey, deviceId);
      }
      if (deviceId) {
        const method = turnOn ? 'PUT' : 'DELETE';
        await apiRequest(`/api/v1/devices/${deviceId}/subscriptions/global`, auth, { method });
      }
      setLiveEnabled(turnOn);
      setLiveStatus(turnOn ? 'Activation du flux…' : 'Notifications désactivées');
    } catch (failure) {
      setOperationError(failure instanceof Error ? failure.message : 'Impossible de modifier l’abonnement.');
    }
  }

  async function createAccount(event: FormEvent<HTMLFormElement>) {
    const auth = credentials;
    if (!auth) return;
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setCreatingUser(true);
    setOperationError('');
    setOperationMessage('');
    try {
      const result = await apiRequest<{ username: string }>('/api/v1/security/users', auth, {
        method: 'POST',
        body: JSON.stringify({ username: form.get('username'), password: form.get('password'), role: form.get('role') }),
      });
      setCreatedUsername(result.username);
      event.currentTarget.reset();
      setOperationMessage(`Le compte ${result.username} a été créé.`);
    } catch (failure) {
      setOperationError(failure instanceof Error ? failure.message : 'Création du compte impossible.');
    } finally {
      setCreatingUser(false);
    }
  }

  const title = navigation.find((item) => item.id === activePage)?.label || 'Météo';

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <button className="brand-mark brand-rail" onClick={() => setActivePage('weather')} aria-label="Accueil météo">◔</button>
        <nav className="rail-nav" aria-label="Navigation principale">
          {navigation.map((item) => (
            <button key={item.id} className={`nav-item ${activePage === item.id ? 'active' : ''}`} onClick={() => setActivePage(item.id)}>
              <span className="nav-icon" aria-hidden="true">{item.icon}</span><span>{item.label}</span>
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom"><span className="sidebar-avatar">{session.username.slice(0, 1).toUpperCase()}</span><button className="signout-button" onClick={() => { setLiveEnabled(false); setCredentials(null); setSession(null); }} title="Se déconnecter">↗</button></div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="search-box"><span aria-hidden="true">⌕</span><input list="source-options" value={search} onChange={(event) => changeSearch(event.target.value)} placeholder="Rechercher une source ou une station" aria-label="Rechercher une source ou une station" /><datalist id="source-options">{sources.map((source) => <option key={source.code} value={source.code}>{source.name}</option>)}</datalist>{search && <button onClick={() => { setSearch(''); setSelectedSource(''); }} aria-label="Effacer la recherche">×</button>}</div>
          <div className="topbar-actions"><span className="server-indicator"><i />API connectée</span><button className="icon-button" onClick={() => void loadDashboard(credentials)} title="Actualiser les données" aria-label="Actualiser">↻</button><button className="user-pill" onClick={() => setActivePage('settings')}><span>{session.username.slice(0, 1).toUpperCase()}</span><strong>{session.username}</strong><small>{session.roles.map((role) => roleLabel(role)).join(' · ')}</small></button></div>
        </header>

        <div className="content-area">
          <div className="page-heading"><div><span className="eyebrow">WEATHER STATION / {title.toUpperCase()}</span><h1>{title === 'Météo' ? 'La météo en un regard' : title}</h1></div><div className="updated-label">{loading ? <><i className="spinner" /> Mise à jour…</> : <>Mis à jour à {loadedAt ? formatDate(loadedAt, { dateStyle: undefined, timeStyle: 'short' }) : '—'}</>}</div></div>
          {(loadError || operationError) && <div className="notice notice-error" role="alert"><span>!</span>{loadError || operationError}<button onClick={() => { setLoadError(''); setOperationError(''); }} aria-label="Fermer">×</button></div>}
          {operationMessage && <div className="notice notice-success" role="status"><span>✓</span>{operationMessage}<button onClick={() => setOperationMessage('')} aria-label="Fermer">×</button></div>}

          {activePage === 'weather' && <section className="weather-page">
            <div className="weather-grid">
              <div className="weather-primary">
                <article className="hero-card">
                  <div className="hero-copy"><div className="hero-overline"><span className="status-dot" />{currentFreshness ? freshnessLabel(currentFreshness.state) : 'En attente de données'}</div><h2>{currentSource?.name || primaryLocation}</h2><p>{temperature ? `Dernière mesure · ${formatDate(temperature.observedAt)}` : 'Aucune mesure de température récente'}</p><div className="current-temperature">{displayTemperature(temperature, temperatureUnit)}</div><span className="hero-parameter">{temperature ? parameterLabel(temperature.parameterCode, parameters) : 'Air temperature'}</span></div>
                  <div className="weather-orb" aria-hidden="true"><span>☀</span></div>
                  <div className="hero-footer"><span>Source <strong>{temperature?.provider || currentSource?.provider || currentSource?.code || '—'}</strong></span><span>Position <strong>{primaryLocation}</strong></span><span>Donnée <strong>{temperature?.dataKind || '—'}</strong></span></div>
                </article>

                <article className="panel-card hourly-card">
                  <div className="section-title"><div><span className="eyebrow">DERNIÈRES MESURES</span><h3>Historique récent</h3></div><span className="soft-tag">{temperatures.length} points</span></div>
                  {temperatures.length ? <div className="hourly-list">{temperatures.slice(0, 7).reverse().map((measurement) => <div className="hourly-item" key={measurement.id}><time>{new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(new Date(measurement.observedAt))}</time><span className="temperature-glyph">◉</span><strong>{displayTemperature(measurement, temperatureUnit)}</strong><small>{measurement.dataKind}</small></div>)}</div> : <EmptyData text="Les mesures s’afficheront dès que la première donnée sera ingérée." />}
                </article>

                <article className="panel-card conditions-card">
                  <div className="section-title"><div><span className="eyebrow">CONDITIONS MESURÉES</span><h3>Atmosphère</h3></div><span className="soft-tag">{currentSource?.code || 'toutes sources'}</span></div>
                  <div className="condition-grid">
                    <Metric label={parameterLabel('RELATIVE_HUMIDITY', parameters)} value={humidity ? `${Number(humidity.value).toFixed(0)} ${humidity.unit}` : '—'} icon="◉" freshness={humidity?.quality} />
                    <Metric label={parameterLabel('AIR_PRESSURE', parameters)} value={pressure ? `${Number(pressure.value).toFixed(1)} ${pressure.unit}` : '—'} icon="⌁" freshness={pressure?.quality} />
                  </div>
                </article>

                <article className="panel-card history-card">
                  <div className="section-title"><div><span className="eyebrow">RECHERCHE TEMPORELLE</span><h3>Explorer les données</h3></div><span className="history-count">{history.length} affichées</span></div>
                  <form className="filter-form" onSubmit={runHistorySearch}>
                    <label>Depuis<input type="datetime-local" value={filterFrom} onChange={(event) => setFilterFrom(event.target.value)} /></label>
                    <label>Jusqu’à<input type="datetime-local" value={filterTo} onChange={(event) => setFilterTo(event.target.value)} /></label>
                    <label>Source<select value={selectedSource} onChange={(event) => setSelectedSource(event.target.value)}><option value="">Toutes les sources</option>{sources.map((source) => <option value={source.code} key={source.code}>{source.name}</option>)}</select></label>
                    <label>Paramètre<select value={selectedParameter} onChange={(event) => setSelectedParameter(event.target.value)}><option value="">Tous</option>{parameters.map((parameter) => <option value={parameter.code} key={parameter.code}>{parameter.name}</option>)}</select></label>
                    <button className="button button-primary" type="submit">Appliquer</button>
                  </form>
                  <div className="export-row"><span>Exporter ce filtre</span><div><button className="button button-quiet" onClick={() => void download('csv')}>↓ CSV</button><button className="button button-quiet" onClick={() => void download('xls')}>↓ XLS</button></div></div>
                  {history.length ? <div className="table-scroll"><table><thead><tr><th>Mesure</th><th>Valeur</th><th>Source</th><th>Heure UTC</th><th>Nature</th></tr></thead><tbody>{history.slice(0, 12).map((measurement) => <tr key={measurement.id}><td>{parameterLabel(measurement.parameterCode, parameters)}</td><td><strong>{Number(measurement.value).toLocaleString('fr-FR', { maximumFractionDigits: 2 })} {measurement.unit}</strong></td><td>{measurement.sourceCode}</td><td>{formatDate(measurement.observedAt)}</td><td><DataBadge value={measurement.dataKind} /></td></tr>)}</tbody></table></div> : <EmptyData text="Aucune mesure ne correspond aux critères sélectionnés." />}
                </article>
              </div>

              <aside className="weather-side">
                <article className="panel-card forecast-card">
                  <div className="section-title"><div><span className="eyebrow">PRÉVISIONS STOCKÉES</span><h3>À venir</h3></div><span className="soft-tag">{forecastDays.length} jours</span></div>
                  {forecastDays.length ? <div className="forecast-list">{forecastDays.slice(0, 7).map((day) => <div className="forecast-row" key={day.date}><span>{day.label}</span><span className="forecast-symbol">{day.value === null ? '·' : '◉'}</span><strong>{day.value === null ? '—' : displayTemperature(day.value, temperatureUnit)}</strong><small>{day.source}</small></div>)}</div> : <div className="forecast-empty"><span className="forecast-empty-icon">◌</span><strong>Aucune prévision disponible</strong><p>Les prévisions apparaîtront lorsqu’elles auront été ingérées par une source.</p></div>}
                </article>
                <article className="panel-card sources-card">
                  <div className="section-title"><div><span className="eyebrow">SOURCES</span><h3>État des stations</h3></div><button className="text-button" onClick={() => setActivePage('stations')}>Tout voir →</button></div>
                  <div className="source-list">{statuses.slice(0, 5).map((status) => <button className="source-row" key={status.sourceCode} onClick={() => setSelectedSource(status.sourceCode)}><span className={`freshness-dot ${status.state.toLowerCase()}`} /><span className="source-row-copy"><strong>{sources.find((source) => source.code === status.sourceCode)?.name || status.sourceCode}</strong><small>{freshnessLabel(status.state)}</small></span><span className="source-row-time">{status.latestMeasurementAt ? new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(new Date(status.latestMeasurementAt)) : '—'}</span></button>)}</div>
                  {!statuses.length && <EmptyData text="Le catalogue des sources est vide." />}
                </article>
                {canOperate && <article className="panel-card operations-card"><div className="section-title"><div><span className="eyebrow">OPÉRATIONS</span><h3>Relais d’événements</h3></div><span className={`health-pill ${outbox?.failed ? 'warning' : ''}`}>{outbox?.failed ? 'À vérifier' : 'Opérationnel'}</span></div><div className="operations-stats"><Metric label="En attente" value={outbox?.pending ?? '—'} icon="◷" /><Metric label="En échec" value={outbox?.failed ?? '—'} icon="!" /></div></article>}
              </aside>
            </div>
          </section>}

          {activePage === 'stations' && <section className="page-grid stations-page">
            <div className="panel-card station-directory"><div className="section-title"><div><span className="eyebrow">CATALOGUE CONNECTÉ</span><h3>Stations et sources</h3></div><span className="soft-tag">{filteredStations.length} éléments</span></div><div className="station-list">{filteredStations.map((station, index) => { const status = statuses.find((item) => item.sourceCode === station.sourceCode); const latestStation = station.measurements[0]; return <button className={`station-card ${selectedSource === station.sourceCode ? 'selected' : ''}`} key={station.id} onClick={() => setSelectedSource(station.sourceCode)}><span className={`station-emblem emblem-${index % 4}`}>{latestStation?.dataKind === 'SIMULATED' ? '≈' : '⌖'}</span><span className="station-copy"><strong>{station.label}</strong><small>{station.sourceCode}{station.latitude !== null ? ` · ${station.latitude.toFixed(2)}, ${station.longitude!.toFixed(2)}` : ' · sans coordonnées'}</small><small>{status ? freshnessLabel(status.state) : 'État inconnu'} · {latestStation ? formatDate(latestStation.observedAt) : 'aucune mesure'}</small></span><span className="station-value">{latestStation ? `${Number(latestStation.value).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} ${latestStation.unit}` : '—'}<small>{latestStation ? parameterLabel(latestStation.parameterCode, parameters) : 'pas de donnée'}</small></span></button>; })}</div>{!filteredStations.length && <EmptyData text="Aucune station ne correspond à cette recherche." />}</div>
            <aside className="panel-card station-details"><span className="eyebrow">SOURCE ACTIVE</span><h3>{sources.find((source) => source.code === selectedSource)?.name || currentSource?.name || 'Toutes les sources'}</h3><p>La console affiche les stations déduites des mesures enregistrées avec leurs coordonnées lorsqu’elles sont disponibles.</p><div className="detail-divider" />{sources.map((source) => <div className="detail-row" key={source.code}><span>{source.name}</span><span className={`freshness-dot ${statuses.find((status) => status.sourceCode === source.code)?.state.toLowerCase() || ''}`} /></div>)}<button className="button button-secondary button-wide" onClick={() => setActivePage('map')}>Voir la carte <span>↗</span></button></aside>
          </section>}

          {activePage === 'map' && <section className="map-page"><div className="map-heading"><div><span className="eyebrow">GÉOLOCALISATION</span><h2>Carte des mesures</h2><p>Les marqueurs représentent les coordonnées des mesures persistées.</p></div><span className="soft-tag">{stations.filter((station) => station.latitude !== null).length} stations localisées</span></div><div className="map-layout"><WeatherMap stations={stations} /><aside className="panel-card map-station-list"><div className="section-title"><div><span className="eyebrow">POINTS DE MESURE</span><h3>Stations</h3></div></div>{stations.map((station) => <button className="map-station-row" key={station.id} onClick={() => { setSelectedSource(station.sourceCode); setActivePage('stations'); }}><span className="freshness-dot" /><span><strong>{station.label}</strong><small>{station.latitude !== null ? `${station.latitude.toFixed(2)}, ${station.longitude!.toFixed(2)}` : 'Position indisponible'}</small></span><span>→</span></button>)}</aside></div></section>}

          {activePage === 'settings' && <section className="settings-page">
            <div className="settings-column">
              <article className="panel-card settings-card"><div className="section-title"><div><span className="eyebrow">AFFICHAGE</span><h3>Préférences</h3></div></div><div className="setting-row"><span><strong>Température</strong><small>Unité d’affichage des mesures AIR_TEMPERATURE</small></span><div className="segmented"><button className={temperatureUnit === 'C' ? 'selected' : ''} onClick={() => setTemperatureUnit('C')}>Celsius °C</button><button className={temperatureUnit === 'F' ? 'selected' : ''} onClick={() => setTemperatureUnit('F')}>Fahrenheit °F</button></div></div><div className="setting-row"><span><strong>Actualisation</strong><small>Fréquence de relecture des données REST</small></span><select value={refreshSeconds} onChange={(event) => setRefreshSeconds(Number(event.target.value))}><option value={15}>15 secondes</option><option value={30}>30 secondes</option><option value={60}>1 minute</option><option value={300}>5 minutes</option></select></div></article>

              <article className="panel-card settings-card"><div className="section-title"><div><span className="eyebrow">NOTIFICATIONS</span><h3>Flux en temps réel</h3></div><span className={`health-pill ${liveEnabled ? 'active' : ''}`}>{liveEnabled ? 'Activé' : 'Désactivé'}</span></div><div className="notification-setting"><div className="notification-icon">⌁</div><div className="notification-copy"><strong>Mesures en direct</strong><small>{canSubscribe ? liveStatus : 'Disponible pour les rôles ADMIN, OPERATOR et SUBSCRIBER.'}</small></div><button className={`toggle-switch ${liveEnabled ? 'on' : ''}`} role="switch" aria-checked={liveEnabled} aria-label="Activer les notifications en temps réel" disabled={!canSubscribe} onClick={() => void toggleLive()}><span /></button></div>{liveCount > 0 && <p className="live-events" role="status">{liveCount} nouvelle(s) mesure(s) reçue(s) depuis l’ouverture de cette session.</p>}</article>

              <article className="panel-card settings-card account-card"><div className="section-title"><div><span className="eyebrow">COMPTE</span><h3>Session active</h3></div></div><div className="account-details"><span className="account-avatar">{session.username.slice(0, 1).toUpperCase()}</span><div><strong>{session.username}</strong><small>{session.roles.map((role) => roleLabel(role)).join(' · ')}</small></div></div><p>Les identifiants ne sont pas enregistrés sur cet appareil. La fermeture de session les efface de la mémoire de l’application.</p><button className="button button-secondary" onClick={() => { setLiveEnabled(false); setCredentials(null); setSession(null); }}>Se déconnecter</button></article>
            </div>

            <aside className="settings-column">
              <article className="panel-card settings-card source-settings"><div className="section-title"><div><span className="eyebrow">SANTÉ DES SOURCES</span><h3>Disponibilité</h3></div></div>{statuses.map((status) => <div className="detail-row" key={status.sourceCode}><span><i className={`freshness-dot ${status.state.toLowerCase()}`} />{sources.find((source) => source.code === status.sourceCode)?.name || status.sourceCode}</span><strong>{freshnessLabel(status.state)}</strong></div>)}{!statuses.length && <EmptyData text="Aucun état de source à afficher." />}</article>
              {isAdmin && <article className="panel-card settings-card admin-settings"><div className="section-title"><div><span className="eyebrow">ADMINISTRATION</span><h3>Créer un compte</h3></div><span className="soft-tag">ADMIN</span></div><form className="admin-form" onSubmit={createAccount}><label>Identifiant<input name="username" minLength={3} maxLength={120} pattern="[A-Za-z0-9._-]{3,120}" required /></label><label>Mot de passe temporaire<input name="password" type="password" minLength={12} maxLength={72} required /></label><label>Rôle<select name="role" required><option value="SUBSCRIBER">Abonné</option><option value="OPERATOR">Opérateur</option><option value="API_CLIENT">Client API</option><option value="ADMIN">Administrateur</option></select></label><button className="button button-primary" disabled={creatingUser}>{creatingUser ? 'Création…' : 'Créer le compte'}</button>{createdUsername && <small className="helper-text">Compte créé : {createdUsername}</small>}</form></article>}
              {canOperate && <article className="panel-card system-card"><span className="system-card-icon">✦</span><span className="eyebrow">RÔLE OPÉRATIONNEL</span><h3>Outils de supervision</h3><p>La console adapte les opérations disponibles à votre rôle. Le backend vérifie également chaque autorisation.</p><div className="system-card-line"><span>Événements en attente</span><strong>{outbox?.pending ?? '—'}</strong></div><div className="system-card-line"><span>Événements en échec</span><strong>{outbox?.failed ?? '—'}</strong></div></article>}
            </aside>
          </section>}
        </div>
        <footer className="app-footer"><span>Weather Station <i>·</i> Données provenant des sources connectées</span><span>{statuses.filter((status) => status.state === 'FRESH').length} source(s) à jour <i>·</i> {loadedAt ? formatDate(loadedAt, { dateStyle: undefined, timeStyle: 'short' }) : '—'}</span></footer>
      </main>
    </div>
  );
}

function Metric({ label, value, icon, freshness }: { label: string; value: string | number; icon: string; freshness?: string }) {
  return <div className="metric"><span className="metric-icon" aria-hidden="true">{icon}</span><div><small>{label}</small><strong>{value}</strong>{freshness && <em>{freshness}</em>}</div></div>;
}

function DataBadge({ value }: { value: string }) {
  const klass = value === 'FORECAST' ? 'forecast' : value === 'SIMULATED' ? 'simulated' : 'observed';
  const label = value === 'FORECAST' ? 'Prévision' : value === 'SIMULATED' ? 'Simulée' : 'Observation';
  return <span className={`data-badge ${klass}`}>{label}</span>;
}

function EmptyData({ text }: { text: string }) {
  return <div className="empty-data"><span>◌</span><p>{text}</p></div>;
}

function groupForecasts(measurements: Measurement[], source: string): { date: string; label: string; value: Measurement | null; source: string }[] {
  const selected = measurements.filter((measurement) => !source || measurement.sourceCode === source);
  const byDate = new Map<string, Measurement>();
  for (const measurement of selected) {
    if (measurement.parameterCode !== 'AIR_TEMPERATURE') continue;
    const day = measurement.observedAt.slice(0, 10);
    const existing = byDate.get(day);
    if (!existing || measurement.observedAt > existing.observedAt) byDate.set(day, measurement);
  }
  return [...byDate].sort(([left], [right]) => left.localeCompare(right)).map(([date, value]) => ({
    date,
    label: date === new Date().toISOString().slice(0, 10)
      ? 'Aujourd’hui'
      : new Intl.DateTimeFormat('fr-FR', { weekday: 'short', day: 'numeric' }).format(new Date(`${date}T12:00:00`)),
    value,
    source: value.sourceCode,
  }));
}

export default App;
