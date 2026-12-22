import { useState } from 'react'
import { api } from '../api.js'

export default function ReportTeam({ report, volunteers, onChange, onBusy }) {
  const [volunteerId, setVolunteerId] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const team = report.assignedVolunteerIds ?? []
  const available = volunteers.filter((v) => !team.includes(v.id))
  const canAssign = report.status === 'Pending' || report.status === 'Assigned'
  const name = (id) => volunteers.find((v) => v.id === id)?.name ?? 'Volunteer'

  const change = async (id, adding) => {
    setBusy(true)
    onBusy?.(true)
    setError('')
    setMessage('')
    try {
      const update = adding ? api.assignReport : api.unassignReport
      onChange(await update(report.id, id))
      setVolunteerId('')
      setMessage(`${name(id)} ${adding ? 'assigned to' : 'removed from'} report #${report.id}.`)
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
      onBusy?.(false)
    }
  }

  return (
    <form onSubmit={(e) => { e.preventDefault(); return change(Number(volunteerId), true) }}>
      {team.map((id) => (
        <div className="section-head" key={id}>
          <span>{name(id)} (#{id})</span>
          {canAssign && <button type="button" className="link" disabled={busy} onClick={() => change(id, false)}
            aria-label={`Unassign ${name(id)}`}>Unassign</button>}
        </div>
      ))}
      {canAssign && (available.length ? (
        <div className="report-picker">
          <select aria-label="Volunteer" value={volunteerId} disabled={busy} required onChange={(e) => setVolunteerId(e.target.value)}>
            <option value="">Choose a volunteer</option>
            {available.map((v) => <option key={v.id} value={v.id}>{v.name} (#{v.id}){v.availability && ` · ${v.availability}`}</option>)}
          </select>
          <button className="primary" disabled={busy}>Assign volunteer</button>
        </div>
      ) : <p className="muted">{team.length ? 'All volunteers are assigned.' : 'No registered volunteers yet.'}</p>)}
      {canAssign && <div className={error ? 'error' : ''} role="alert">{error}</div>}
      {canAssign && <div className={message ? 'ok' : ''} role="status">{message}</div>}
    </form>
  )
}
