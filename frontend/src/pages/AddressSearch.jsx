import { useEffect, useRef, useState } from 'react'
import { searchPlaces } from '../places.js'

export default function AddressSearch({ initialAddress, district, point, onSelect }) {
  const [address, setAddress] = useState(initialAddress ?? '')
  const [places, setPlaces] = useState([])
  const [message, setMessage] = useState('')
  const [searching, setSearching] = useState(false)
  const input = useRef(null)
  const pending = useRef(null)

  function reset() {
    pending.current?.abort()
    pending.current = null
    setSearching(false)
    setPlaces([])
    setMessage('')
  }

  useEffect(() => {
    reset()
    if (point.fromSearch) setMessage('Pin placed. You can adjust it on the map.')
    return () => pending.current?.abort()
  }, [district, point])

  async function search() {
    if (searching) return
    if (!address.trim()) {
      setMessage('Enter a street or landmark to search the map.')
      input.current.focus()
      return
    }
    const request = new AbortController()
    pending.current = request
    const timeout = setTimeout(() => request.abort(), 8000)
    setPlaces([])
    setSearching(true)
    setMessage('Searching for addresses…')
    try {
      const matches = await searchPlaces(address, district, request.signal)
      if (pending.current !== request) return
      setPlaces(matches)
      setMessage(matches.length
        ? `${matches.length} ${matches.length === 1 ? 'match' : 'matches'}. Choose an address to place the pin.`
        : 'No matches. Try another street, a nearby landmark or pick a point on the map.')
    } catch {
      if (pending.current === request) setMessage('Search is unavailable. You can still pick a location on the map.')
    } finally {
      clearTimeout(timeout)
      if (pending.current === request) {
        pending.current = null
        setSearching(false)
      }
    }
  }

  function choose(place) {
    setAddress(place.address)
    onSelect(place)
  }

  return (
    <div className="address-search" onKeyDown={(e) => {
      if (e.key === 'Escape' && (places.length || searching)) {
        e.preventDefault()
        reset()
        input.current.focus()
      }
    }}>
      <div className="address-row">
        <label>Address or landmark
          <input ref={input} name="address" dir="auto" value={address} placeholder="Street or landmark"
            enterKeyHint="search" aria-describedby="address-hint address-status"
            onChange={(e) => { reset(); setAddress(e.target.value) }}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.nativeEvent.isComposing) {
                e.preventDefault()
                void search()
              }
            }} />
        </label>
        <button type="button" aria-disabled={searching} onClick={search}>Search map</button>
      </div>
      <div className="muted" id="address-hint">Search uses Photon. Results are cached for 10 minutes.</div>
      <div id="address-status" role="status">{message}</div>
      {places.length > 0 && (
        <>
          <ul aria-label="Matching addresses">
            {places.map((place) => (
              <li key={place.address}><button type="button" dir="auto" onClick={() => choose(place)}>{place.address}</button></li>
            ))}
          </ul>
          <small>© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">OpenStreetMap contributors</a></small>
        </>
      )}
    </div>
  )
}
