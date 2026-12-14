import { useEffect } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet';
import type { LatLngBoundsExpression } from 'leaflet';
import type { Station } from '../types';

function FitStations({ points }: { points: Station[] }) {
  const map = useMap();
  useEffect(() => {
    const located = points.filter((station) => station.latitude !== null && station.longitude !== null);
    if (located.length === 1) {
      map.setView([located[0].latitude!, located[0].longitude!], 8);
    } else if (located.length > 1) {
      const bounds: LatLngBoundsExpression = located.map((station) => [station.latitude!, station.longitude!]);
      map.fitBounds(bounds, { padding: [42, 42], maxZoom: 9 });
    }
  }, [map, points]);
  return null;
}

export default function WeatherMap({ stations }: { stations: Station[] }) {
  const located = stations.filter((station) => station.latitude !== null && station.longitude !== null);
  const center: [number, number] = located.length
    ? [located[0].latitude!, located[0].longitude!]
    : [5.5, 12];

  if (!located.length) {
    return (
      <div className="map-empty" role="status">
        <div className="map-empty-grid" />
        <div className="map-empty-message">
          <span className="map-empty-icon">⌖</span>
          <strong>Aucune station géolocalisée</strong>
          <span>Les mesures avec latitude et longitude apparaîtront ici.</span>
        </div>
        <a className="map-attribution" href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">
          © OpenStreetMap contributors
        </a>
      </div>
    );
  }

  return (
    <div className="map-wrap">
      <MapContainer key={`${center[0]}:${center[1]}:${located.length}`} center={center} zoom={5} scrollWheelZoom>
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>'
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        <FitStations points={located} />
        {located.map((station) => (
          <CircleMarker
            key={station.id}
            center={[station.latitude!, station.longitude!]}
            radius={10}
            pathOptions={{ color: '#0a92ff', fillColor: '#58c8ff', fillOpacity: 0.92, weight: 3 }}
          >
            <Popup>
              <strong>{station.label}</strong>
              <br />{station.sourceCode}
              <br />{station.measurements[0]
                ? `${Number(station.measurements[0].value).toFixed(1)} ${station.measurements[0].unit}`
                : 'Aucune mesure récente'}
            </Popup>
          </CircleMarker>
        ))}
      </MapContainer>
      <a className="map-report" href="https://www.openstreetmap.org/fixthemap" target="_blank" rel="noreferrer">Signaler un problème de carte</a>
    </div>
  );
}
