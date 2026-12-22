import { lazy, Suspense, useRef, useState } from 'react'
import AddressSearch from './AddressSearch.jsx'
import ReportPhoto, { preparePhoto } from './ReportPhoto.jsx'

const ReportMap = lazy(() => import('./ReportMap.jsx'))

export const typeNames = {
  POTHOLE: 'Pothole', STREETLIGHT: 'Streetlight', SIDEWALK: 'Sidewalk', ACCESSIBILITY: 'Accessibility',
}

export const tagNames = {
  NEAR_SCHOOL: 'Near a school', NEAR_HOSPITAL: 'Near a hospital', ACCESSIBILITY_HAZARD: 'Accessibility hazard',
}

// The same field names and labels are used for entry, editing and viewing.
export const typeFields = {
  POTHOLE: [
    ['road_name', 'Road name'],
    ['estimated_diameter_cm', 'Diameter (cm)', 'number'],
    ['estimated_depth_cm', 'Depth (cm)', 'number'],
  ],
  STREETLIGHT: [
    ['light_identifier', 'Pole number'],
    ['is_completely_out', 'Completely out?', 'boolean'],
  ],
  SIDEWALK: [
    ['obstruction_type', 'Obstruction'],
    ['affected_length_m', 'Affected length (m)', 'number'],
  ],
  ACCESSIBILITY: [
    ['accessibility_issue', 'Accessibility issue'],
    ['wheelchair_accessible', 'Wheelchair accessible?', 'boolean'],
  ],
}

export default function ReportForm({ report, options, busy, onSave, onCancel }) {
  const [type, setType] = useState(String(report?.type ?? options.types[0]))
  const [error, setError] = useState('')
  const details = report?.details ?? {}
  const [districtId, setDistrictId] = useState(details.districtId ?? '')
  const [photo, setPhoto] = useState(report?.photoUrl ?? null)
  const photoInput = useRef(null)
  const [preparing, setPreparing] = useState(false)
  const [photoError, setPhotoError] = useState('')

  const choosePhoto = async (event) => {
    const input = event.currentTarget
    const file = input.files[0]
    if (!file) return
    setPreparing(true)
    setPhotoError('')
    try {
      setPhoto(await preparePhoto(file))
    } catch (e) {
      input.value = ''
      setPhotoError(e instanceof DOMException ? 'Could not read this photo. Try another image.' : e.message)
    } finally {
      setPreparing(false)
    }
  }

  const submit = (event) => {
    event.preventDefault()
    if (preparing) return
    const data = new FormData(event.currentTarget)
    const text = (name) => data.get(name).trim()
    const number = (name) => text(name) === '' ? null : Number(text(name))
    const latitude = number('latitude')
    const longitude = number('longitude')
    if (!text('title')) return setError('Enter a title for the report.')
    if ((latitude === null) !== (longitude === null)) {
      return setError('Enter both coordinates or leave both blank.')
    }
    const fields = {}
    for (const [name, , kind] of typeFields[type]) {
      const value = text(name)
      if (value) fields[name] = kind === 'number' ? Number(value) : kind === 'boolean' ? value === 'true' : value
    }
    if (!Object.keys(fields).length) return setError('Fill in at least one ' + typeNames[type].toLowerCase() + ' detail.')
    setError('')
    onSave({
      type,
      details: {
        title: text('title'), districtId: number('districtId'), severity: number('severity'),
        description: text('description') || null, address: text('address') || null, latitude, longitude,
      },
      fields,
      decorators: data.getAll('decorators'),
      photoUrl: photo,
    })
  }

  return (
    <form onSubmit={submit}>
      <fieldset disabled={busy}>
        <label>Title
          <input name="title" required defaultValue={details.title} placeholder="e.g. Pothole on Main St" />
        </label>
        <div className="two">
          <label>Issue type
            <select disabled={!!report} value={type} onChange={(e) => { setType(e.target.value); setError('') }}>
              {options.types.map((t) => <option key={t} value={t}>{typeNames[t]}</option>)}
            </select>
          </label>
          <label>Severity
            <select name="severity" defaultValue={details.severity ?? 3}>
              <option value="1">1 – Minor</option>
              <option value="2">2 – Low</option>
              <option value="3">3 – Moderate</option>
              <option value="4">4 – High</option>
              <option value="5">5 – Critical</option>
            </select>
          </label>
        </div>
        <label>District
          <select name="districtId" required value={districtId} onChange={(e) => setDistrictId(e.target.value)}>
            <option value="">Choose a district</option>
            {options.districts.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
        </label>
        <ReportLocation details={details} district={options.districts.find((d) => d.id === Number(districtId))?.name} />
        <fieldset key={type} className="report-fields">
          <legend>{typeNames[type]} details · Fill in at least one</legend>
          <div className="two">
            {typeFields[type].map(([name, label, kind]) => (
              <label key={name}>{label}
                {kind === 'boolean' ? (
                  <select name={name} defaultValue={String(report?.fields[name] ?? (name === 'is_completely_out' ? true : ''))}>
                    {name !== 'is_completely_out' && <option value="">Not sure</option>}
                    <option value="true">Yes</option>
                    <option value="false">No</option>
                  </select>
                ) : (
                  <input name={name} type={kind || 'text'} min="0" step="any" defaultValue={report?.fields[name]} />
                )}
              </label>
            ))}
          </div>
        </fieldset>
        <label>Description<textarea name="description" defaultValue={details.description} rows="2" /></label>
        <div className="report-tags">
          {options.decorators.filter((tag) => tagNames[tag]).map((tag) => (
            <label key={tag}>
              <input type="checkbox" name="decorators" value={tag} defaultChecked={report?.decorators.includes(tag)} />
              {tagNames[tag]}
            </label>
          ))}
        </div>
        <div className="report-upload">
          <label>{photo ? 'Replace photo' : 'Upload photo (optional)'}
            <input ref={photoInput} type="file" accept="image/jpeg,image/png,image/webp"
                   disabled={preparing} onChange={choosePhoto} aria-describedby="photo-help" />
          </label>
          <div className="section-head">
            <span id="photo-help" className="muted" role="status">{preparing ? 'Preparing photo…' : 'JPEG, PNG or WebP up to 10 MB'}</span>
            {photo && <button type="button" className="link" disabled={preparing}
              onClick={() => { photoInput.current.value = ''; setPhoto(null); setPhotoError('') }}>Remove photo</button>}
          </div>
          {photoError && <p className="error" role="alert">{photoError}</p>}
          <ReportPhoto photo={photo} />
        </div>
        <div role="alert" className={error ? 'error' : ''}>{error}</div>
        <div className="row-end">
          <button type="button" onClick={onCancel}>Cancel</button>
          <button className="primary" disabled={preparing}>{busy ? 'Saving…' : report ? 'Save changes' : 'Submit report'}</button>
        </div>
      </fieldset>
    </form>
  )
}

function ReportLocation({ details, district }) {
  const [open, setOpen] = useState(false)
  const mapToggle = useRef(null)
  const [point, setPoint] = useState({ latitude: details.latitude ?? '', longitude: details.longitude ?? '' })
  const hasPoint = point.latitude !== '' || point.longitude !== ''

  const choosePlace = ({ latitude, longitude }) => {
    setPoint({ latitude, longitude, fromSearch: true })
    setOpen(true)
    mapToggle.current.focus()
  }

  return (
    <div className="report-location">
      <AddressSearch initialAddress={details.address} district={district} point={point} onSelect={choosePlace} />
      <div className="section-head">
        <button ref={mapToggle} type="button" aria-expanded={open} onClick={() => setOpen(!open)}>
          {open ? 'Hide map' : hasPoint ? 'Change location on map' : 'Pick location on map'}
        </button>
        {hasPoint ? (
          <button type="button" className="link" onClick={() => setPoint({ latitude: '', longitude: '' })}>Clear location</button>
        ) : <span className="muted">Optional</span>}
      </div>
      {open && (
        <Suspense fallback={<p role="status">Loading map…</p>}>
          <ReportMap district={district} point={point} onPick={setPoint} />
        </Suspense>
      )}
      <div hidden={!open && !hasPoint}>
        <div className="two">
          <label>Latitude<input name="latitude" type="number" step="any" min="-90" max="90" value={point.latitude}
            onChange={(e) => setPoint({ latitude: e.target.value, longitude: point.longitude })} /></label>
          <label>Longitude<input name="longitude" type="number" step="any" min="-180" max="180" value={point.longitude}
            onChange={(e) => setPoint({ latitude: point.latitude, longitude: e.target.value })} /></label>
        </div>
      </div>
    </div>
  )
}
