import { useEffect, useMemo, useState } from 'react'
import {
  CircleMarker,
  MapContainer,
  TileLayer,
  Tooltip,
  useMap,
  useMapEvents,
} from 'react-leaflet'

const defaultCenter = [20, 0]
const tileUrl = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png'
const tileAttribution = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>'

function isValidCoordinate(latitude, longitude) {
  return Number.isFinite(latitude)
    && Number.isFinite(longitude)
    && latitude >= -90
    && latitude <= 90
    && longitude >= -180
    && longitude <= 180
}

function MapClickHandler({ onSelect }) {
  useMapEvents({
    click(event) {
      onSelect(event.latlng.lat, event.latlng.lng)
    },
  })
  return null
}

function RecenterMap({ position, points }) {
  const map = useMap()

  useEffect(() => {
    if (position) {
      map.setView(position, 12)
    } else if (points.length) {
      map.fitBounds(points.map((point) => point.position), { padding: [24, 24], maxZoom: 12 })
    }
  }, [map, points, position])

  return null
}

function MapCanvas({ points, position, onSelect, label }) {
  const initialPosition = position ?? points[0]?.position ?? defaultCenter
  const initialZoom = position || points.length ? 12 : 2

  return (
    <MapContainer
      center={initialPosition}
      className="h-72 w-full rounded-lg"
      scrollWheelZoom={false}
      style={{ minHeight: '18rem' }}
      zoom={initialZoom}
    >
      <TileLayer attribution={tileAttribution} url={tileUrl} />
      {points.map((point) => (
        <CircleMarker
          center={point.position}
          key={point.id}
          pathOptions={{ color: '#047857', fillColor: '#10b981', fillOpacity: 0.9 }}
          radius={8}
        >
          <Tooltip><span>{point.label}</span></Tooltip>
        </CircleMarker>
      ))}
      {position && (
        <CircleMarker
          center={position}
          pathOptions={{ color: '#1d4ed8', fillColor: '#3b82f6', fillOpacity: 0.95 }}
          radius={9}
        >
          <Tooltip><span>{label}</span></Tooltip>
        </CircleMarker>
      )}
      {onSelect && <MapClickHandler onSelect={onSelect} />}
      <RecenterMap position={position} points={points} />
    </MapContainer>
  )
}

export function LocationMap({ points, title, approximate = false }) {
  const validPoints = useMemo(
    () => points
      .filter((point) => point.latitude !== null
        && point.latitude !== undefined
        && point.longitude !== null
        && point.longitude !== undefined
        && point.latitude !== ''
        && point.longitude !== ''
        && isValidCoordinate(Number(point.latitude), Number(point.longitude)))
      .map((point) => ({
        ...point,
        position: [Number(point.latitude), Number(point.longitude)],
      })),
    [points],
  )

  if (!validPoints.length) return null

  return (
    <section className="rounded-xl border border-slate-200 bg-white p-4" aria-label={title}>
      <h2 className="mb-3 text-lg font-semibold text-slate-900">{title}</h2>
      {approximate && (
        <p className="mb-3 text-sm text-slate-600">
          Pickup markers show an approximate area; exact addresses remain private until assignment.
        </p>
      )}
      <MapCanvas points={validPoints} />
      <p className="mt-2 text-xs text-slate-500">
        Map tiles are provided by OpenStreetMap; the visible map area is sent to its tile service.
      </p>
    </section>
  )
}

export function LocationPicker({ latitude, longitude, onChange, label = 'Location' }) {
  const [locationError, setLocationError] = useState('')
  const latitudeValue = latitude === '' || latitude == null ? '' : String(latitude)
  const longitudeValue = longitude === '' || longitude == null ? '' : String(longitude)
  const parsedLatitude = latitudeValue === '' ? null : Number(latitudeValue)
  const parsedLongitude = longitudeValue === '' ? null : Number(longitudeValue)
  const complete = parsedLatitude !== null
    && parsedLongitude !== null
    && isValidCoordinate(parsedLatitude, parsedLongitude)
  const position = useMemo(
    () => complete ? [parsedLatitude, parsedLongitude] : null,
    [complete, parsedLatitude, parsedLongitude],
  )
  const validationMessage = latitudeValue === '' && longitudeValue === ''
    ? 'Select an optional map point or enter both coordinates.'
    : complete
      ? 'Coordinates are within valid latitude and longitude ranges.'
      : 'Enter both coordinates: latitude -90 to 90 and longitude -180 to 180.'

  function updateCoordinate(field, value) {
    setLocationError('')
    onChange({
      latitude: field === 'latitude' ? value : latitudeValue,
      longitude: field === 'longitude' ? value : longitudeValue,
    })
  }

  function selectLocation(nextLatitude, nextLongitude) {
    setLocationError('')
    onChange({
      latitude: nextLatitude.toFixed(6),
      longitude: nextLongitude.toFixed(6),
    })
  }

  function useCurrentLocation() {
    setLocationError('')
    if (!navigator.geolocation) {
      setLocationError('This browser does not support location access.')
      return
    }
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => selectLocation(coords.latitude, coords.longitude),
      () => setLocationError('Location access was unavailable or denied. You can select a point on the map.'),
      { enableHighAccuracy: false, timeout: 10000, maximumAge: 60000 },
    )
  }

  return (
    <fieldset className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 sm:col-span-2">
      <legend className="px-1 text-sm font-semibold text-slate-900">{label}</legend>
      <div className="grid gap-3 sm:grid-cols-2">
        <label className="block text-sm text-slate-700">
          Latitude
          <input
            aria-label={`${label} latitude`}
            className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
            max="90"
            min="-90"
            onChange={(event) => updateCoordinate('latitude', event.target.value)}
            step="any"
            type="number"
            value={latitudeValue}
          />
        </label>
        <label className="block text-sm text-slate-700">
          Longitude
          <input
            aria-label={`${label} longitude`}
            className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
            max="180"
            min="-180"
            onChange={(event) => updateCoordinate('longitude', event.target.value)}
            step="any"
            type="number"
            value={longitudeValue}
          />
        </label>
      </div>
      <p className={`text-xs ${complete ? 'text-emerald-800' : 'text-slate-600'}`} role="status">
        {validationMessage}
      </p>
      {locationError && <p className="text-sm text-red-800" role="alert">{locationError}</p>}
      <button
        className="rounded border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700"
        onClick={useCurrentLocation}
        type="button"
      >
        Use my current location
      </button>
      <MapCanvas
        label="Selected location"
        onSelect={selectLocation}
        points={[]}
        position={position}
      />
      <p className="text-xs text-slate-500">
        Click the map to select a point. OpenStreetMap receives requests for the visible map tiles.
      </p>
    </fieldset>
  )
}
