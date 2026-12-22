import { useEffect, useRef, useState } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import pin from 'leaflet/dist/images/marker-icon.png'
import { districtCenter } from '../places.js'

const icon = L.icon({ iconUrl: pin, iconSize: [25, 41], iconAnchor: [12, 41] })

export default function ReportMap({ district, point, onPick }) {
  const container = useRef(null)
  const map = useRef(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    const view = L.map(container.current, { scrollWheelZoom: false, minZoom: 2, maxZoom: 19 })
    map.current = view
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
      maxZoom: 19,
    }).on('tileerror', () => setFailed(true)).on('tileload', () => setFailed(false)).addTo(view)
    view.on('click', ({ latlng }) => {
      const { lat, lng } = latlng.wrap()
      onPick({ latitude: lat.toFixed(6), longitude: lng.toFixed(6) })
    })
    const resize = new ResizeObserver(() => view.invalidateSize())
    resize.observe(container.current)
    return () => {
      resize.disconnect()
      view.remove()
    }
  }, [onPick])

  useEffect(() => {
    const view = map.current
    const { latitude, longitude } = point
    if (latitude === '' || longitude === '' || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
      view.setView(districtCenter(district), district ? 14 : 11, { animate: false })
      return
    }
    const position = [Number(latitude), Number(longitude)]
    if (!view.getZoom() || point.fromSearch) view.setView(position, 16, { animate: false })
    else if (!view.getBounds().contains(position)) view.panTo(position, { animate: false })
    const marker = L.marker(position, { icon, interactive: false, keyboard: false, alt: 'Selected location' }).addTo(view)
    if (point.fromSearch) container.current.scrollIntoView({ block: 'nearest' })
    return () => { marker.remove() }
  }, [district, point])

  return (
    <>
      <p className="muted">Tap the map to place or move the pin. You can also enter coordinates below.</p>
      <div className="report-map" ref={container} role="region" aria-label="Pick the issue location" />
      {failed && <p role="status">Map tiles could not load. You can still enter coordinates below.</p>}
    </>
  )
}
