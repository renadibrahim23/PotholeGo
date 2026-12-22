import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { Receipt, Stat } from '../components.jsx'
import { TaskStatus } from './VolunteerAdmin.jsx'

// The logged-in user's volunteer page: sign up, profile and skills, tasks, hours, certificate
export default function Volunteer() {
  const [volunteer, setVolunteer] = useState(undefined) // undefined = loading, null = not a volunteer
  const [skills, setSkills] = useState([])
  const [tasks, setTasks] = useState([])
  const [reports, setReports] = useState([])
  const [hours, setHours] = useState([])
  const [certificate, setCertificate] = useState('')
  const [error, setError] = useState('')

  const load = () =>
    Promise.all([api.myVolunteer(), api.volunteerSkills()])
      .then(([v, s]) => {
        setVolunteer(v)
        setSkills(s)
        if (v) {
          api.myAssignedReports().then(setReports).catch((e) => setError(e.message))
          return Promise.all([api.myVolunteerTasks(), api.myVolunteerHours()])
            .then(([t, h]) => { setTasks(t); setHours(h) })
        }
      })
      .catch((e) => setError(e.message))
  useEffect(() => { load() }, [])

  const run = (p) => p.then(setVolunteer).catch((e) => setError(e.message))

  if (volunteer === undefined) {
    return error ? <div className="error">{error}</div> : <p className="muted">Loading…</p>
  }

  if (volunteer === null) {
    return (
      <section>
        <h1>Volunteer with us</h1>
        <p className="muted">Help fix your neighbourhood: road repairs, lighting, sidewalks and Fix-It Day events.</p>
        {error && <div className="error">{error}</div>}
        <SignUpForm
          skills={skills}
          onSubmit={(body) => api.becomeVolunteer(body).then(() => { setError(''); return load() })}
        />
      </section>
    )
  }

  const unusedSkills = skills.filter((s) => !volunteer.skills.some((m) => m.id === s.id))

  return (
    <section>
      <h1>My volunteering</h1>
      {error && <div className="error" onClick={() => setError('')}>{error}</div>}
      <div className="stats">
        <Stat label="Hours volunteered" value={volunteer.totalHours} />
        <Stat label="Tasks" value={tasks.length} />
        <Stat label="Volunteer since" value={volunteer.registeredAt} />
      </div>

      <h2>Profile</h2>
      <ProfileForm
        volunteer={volunteer}
        onSave={(body) => api.updateVolunteer(body).then(setVolunteer)}
      />

      <h2>My skills</h2>
      <div className="inline">
        {volunteer.skills.length === 0 && <span className="muted">No skills added yet.</span>}
        {volunteer.skills.map((s) => (
          <span key={s.id} className="badge">
            {s.name}{' '}
            <button className="link" title="Remove skill" onClick={() => run(api.removeMySkill(s.id))}>×</button>
          </span>
        ))}
        {unusedSkills.length > 0 && (
          <select value="" onChange={(e) => e.target.value && run(api.addMySkill(e.target.value))}>
            <option value="">+ Add a skill</option>
            {unusedSkills.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select>
        )}
      </div>

      <h2>My assigned reports</h2>
      {reports.length === 0 ? (
        <p className="muted">No reports assigned to you yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Report</th><th>Location</th><th>Severity</th><th>Status</th></tr></thead>
            <tbody>
              {reports.map(({ id, details, status }) => (
                <tr key={id}>
                  <td>#{id} {details.title}<div className="muted">{details.description}</div></td>
                  <td>
                    {details.address || `District #${details.districtId}`}
                    {details.latitude != null && <div className="muted">{details.latitude}, {details.longitude}</div>}
                  </td>
                  <td>{details.severity} / 5</td>
                  <td><span className="badge">{status}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h2>My tasks</h2>
      {tasks.length === 0 ? (
        <p className="muted">You have not been assigned to a task yet. An admin will assign you based on your skills.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Task</th><th>Date</th><th>Skill</th><th>Status</th></tr></thead>
            <tbody>
              {tasks.map((t) => (
                <tr key={t.id}>
                  <td>{t.title}{t.eventTitle && <div className="muted">Event: {t.eventTitle}</div>}{t.description && <div className="muted">{t.description}</div>}</td>
                  <td>{t.taskDate ?? '—'}</td>
                  <td>{t.requiredSkill?.name ?? 'Any'}</td>
                  <td><TaskStatus status={t.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="section-head">
        <h2>My hours</h2>
        <button
          className="primary"
          disabled={volunteer.totalHours <= 0}
          title={volunteer.totalHours <= 0 ? 'Available once hours are logged' : ''}
          onClick={() => api.myVolunteerCertificate().then(setCertificate).catch((e) => setError(e.message))}
        >
          Get certificate
        </button>
      </div>
      {hours.length === 0 ? (
        <p className="muted">No hours logged yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Date</th><th>Task</th><th>Hours</th></tr></thead>
            <tbody>
              {hours.map((h) => (
                <tr key={h.id}>
                  <td>{h.workDate}</td>
                  <td>{tasks.find((t) => t.id === h.taskId)?.title ?? (h.taskId ? `Task #${h.taskId}` : 'General')}</td>
                  <td>{h.hours}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Receipt text={certificate} onClose={() => setCertificate('')} />
    </section>
  )
}

function SignUpForm({ skills, onSubmit }) {
  const [phone, setPhone] = useState('')
  const [availability, setAvailability] = useState('')
  const [chosen, setChosen] = useState([])
  const [error, setError] = useState('')

  const toggle = (id) =>
    setChosen(chosen.includes(id) ? chosen.filter((c) => c !== id) : [...chosen, id])

  const submit = (e) => {
    e.preventDefault()
    setError('')
    onSubmit({ phone, availability, skillIds: chosen }).catch((err) => setError(err.message))
  }

  return (
    <form className="panel-form" onSubmit={submit}>
      <div className="two">
        <label>Phone<input value={phone} onChange={(e) => setPhone(e.target.value)} required /></label>
        <label>Availability
          <input
            value={availability}
            onChange={(e) => setAvailability(e.target.value)}
            placeholder="e.g. Weekends, weekday evenings"
            required
          />
        </label>
      </div>
      <label>Skills</label>
      <div className="inline">
        {skills.map((s) => (
          <button
            type="button"
            key={s.id}
            className={chosen.includes(s.id) ? 'seg active' : 'seg'}
            onClick={() => toggle(s.id)}
          >
            {s.name}
          </button>
        ))}
      </div>
      {error && <div className="error">{error}</div>}
      <button className="primary" type="submit">Become a volunteer</button>
    </form>
  )
}

function ProfileForm({ volunteer, onSave }) {
  const [phone, setPhone] = useState(volunteer.phone ?? '')
  const [availability, setAvailability] = useState(volunteer.availability ?? '')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  const submit = (e) => {
    e.preventDefault()
    setError('')
    setMessage('')
    onSave({ phone, availability })
      .then(() => setMessage('Profile saved.'))
      .catch((err) => setError(err.message))
  }

  return (
    <form className="panel-form" onSubmit={submit}>
      <div className="two">
        <label>Phone<input value={phone} onChange={(e) => setPhone(e.target.value)} required /></label>
        <label>Availability<input value={availability} onChange={(e) => setAvailability(e.target.value)} required /></label>
      </div>
      {message && <div className="ok">{message}</div>}
      {error && <div className="error">{error}</div>}
      <button className="primary" type="submit">Save</button>
    </form>
  )
}
