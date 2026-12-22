import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { Receipt } from '../components.jsx'
import ReportTeam from './ReportTeam.jsx'

const STATUS_LABEL = { OPEN: 'Open', FULL: 'Full', COMPLETED: 'Completed', CANCELLED: 'Cancelled' }

export function TaskStatus({ status }) {
  return <span className={`badge task-${status.toLowerCase()}`}>{STATUS_LABEL[status] ?? status}</span>
}

// Admin section for the volunteer module: tasks (State), actions with undo (Command), history, volunteers
export default function VolunteerAdmin() {
  const [tasks, setTasks] = useState([])
  const [volunteers, setVolunteers] = useState([])
  const [history, setHistory] = useState([])
  const [skills, setSkills] = useState([])
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [editingTask, setEditingTask] = useState(null) // null, 'new' or a task
  const [assigningTask, setAssigningTask] = useState(null)
  const [unassigningTask, setUnassigningTask] = useState(null)
  const [loggingHours, setLoggingHours] = useState(false)
  const [certificate, setCertificate] = useState('')

  const load = () =>
    Promise.all([api.volunteerTasks(), api.adminVolunteers(), api.volunteerHistory(), api.volunteerSkills()])
      .then(([t, v, h, s]) => { setTasks(t); setVolunteers(v); setHistory(h); setSkills(s) })
      .catch((e) => setError(e.message))
  useEffect(() => { load() }, [])

  // runs an action, then reloads everything (status, history and hours may all change)
  const run = (p, done) =>
    p.then(() => { setError(''); setMessage(done ?? '') ; return load() })
      .catch((e) => { setMessage(''); setError(e.message) })

  const volunteerName = (id) => volunteers.find((v) => v.id === id)?.name ?? `Volunteer #${id}`
  const taskTitle = (id) => tasks.find((t) => t.id === id)?.title ?? `Task #${id}`

  const describe = (a) => {
    switch (a.action) {
      case 'ASSIGN': return `Assigned ${volunteerName(a.volunteerId)} to "${taskTitle(a.taskId)}"`
      case 'UNASSIGN': return `Removed ${volunteerName(a.volunteerId)} from "${taskTitle(a.taskId)}"`
      case 'LOG_HOURS':
        return `Logged hours for ${volunteerName(a.volunteerId)}` + (a.taskId ? ` on "${taskTitle(a.taskId)}"` : '')
      case 'COMPLETE_TASK': return `Completed "${taskTitle(a.taskId)}"`
      case 'CANCEL_TASK': return `Cancelled "${taskTitle(a.taskId)}"`
      default: return a.action
    }
  }

  const undo = () =>
    api.undoVolunteerAction()
      .then((r) => {
        setError('')
        setMessage(r.undone ? 'Last action undone.' : 'Nothing to undo.')
        return load()
      })
      .catch((e) => { setMessage(''); setError(e.message) })

  return (
    <>
      <div className="section-head">
        <h2>Volunteer tasks</h2>
        <div>
          <button onClick={() => setLoggingHours(true)}>Log hours</button>{' '}
          <button className="primary" onClick={() => setEditingTask('new')}>+ New task</button>
        </div>
      </div>
      {error && <div className="error" onClick={() => setError('')}>{error}</div>}
      {message && <div className="ok" onClick={() => setMessage('')}>{message}</div>}
      {tasks.length === 0 ? (
        <p className="muted">No volunteer tasks yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Task</th><th>Date</th><th>Skill</th><th>Volunteers</th><th>Status</th><th /></tr>
            </thead>
            <tbody>
              {tasks.map((t) => (
                <tr key={t.id}>
                  <td>{t.title}{t.eventTitle && <div className="muted">Event: {t.eventTitle}</div>}</td>
                  <td>{t.taskDate ?? '—'}</td>
                  <td>{t.requiredSkill?.name ?? 'Any'}</td>
                  <td>{t.assignedVolunteerIds.length} / {t.volunteersNeeded}</td>
                  <td><TaskStatus status={t.status} /></td>
                  <td className="actions">
                    {/* buttons follow the task's State; the server checks the rules again */}
                    {t.status === 'OPEN' && <button onClick={() => setAssigningTask(t)}>Assign</button>}
                    {(t.status === 'OPEN' || t.status === 'FULL') && t.assignedVolunteerIds.length > 0 && (
                      <button onClick={() => setUnassigningTask(t)}>Unassign</button>
                    )}
                    {t.status === 'FULL' && (
                      <button className="primary" onClick={() => run(api.completeVolunteerTask(t.id), 'Task completed.')}>
                        Complete
                      </button>
                    )}
                    {(t.status === 'OPEN' || t.status === 'FULL') && (
                      <>
                        <button onClick={() => setEditingTask(t)}>Edit</button>
                        <button
                          className="danger"
                          onClick={() => confirm(`Cancel "${t.title}"?`) &&
                            run(api.cancelVolunteerTask(t.id), 'Task cancelled.')}
                        >
                          Cancel
                        </button>
                      </>
                    )}
                    <button
                      className="danger"
                      onClick={() => confirm(`Delete "${t.title}"? This cannot be undone.`) &&
                        run(api.deleteVolunteerTask(t.id))}
                    >
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <ReportAssignments volunteers={volunteers} />

      <div className="section-head">
        <h2>Volunteer action history</h2>
        <button onClick={undo} disabled={!history.some((a) => !a.undone && !a.undoFailed)}>↶ Undo last action</button>
      </div>
      {history.length === 0 ? (
        <p className="muted">No actions yet. Assigning, logging hours, completing and cancelling appear here.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Time</th><th>Action</th></tr></thead>
            <tbody>
              {history.slice(0, 30).map((a, i) => (
                <tr key={i} className={a.undone ? 'undone' : ''}>
                  <td>{new Date(a.time).toLocaleString()}</td>
                  <td>
                    {describe(a)}{' '}
                    {a.undone && <span className="badge">undone</span>}
                    {a.undoFailed && <span className="badge">could not be undone</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h2>Volunteers</h2>
      {volunteers.length === 0 ? (
        <p className="muted">No volunteers yet. Users sign up from the Volunteer page.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Name</th><th>Contact</th><th>Availability</th><th>Skills</th><th>Hours</th><th /></tr>
            </thead>
            <tbody>
              {volunteers.map((v) => (
                <tr key={v.id}>
                  <td>{v.name}</td>
                  <td>{v.email}<div className="muted">{v.phone}</div></td>
                  <td>{v.availability}</td>
                  <td>{v.skills.map((s) => <span key={s.id} className="badge">{s.name}</span>)}</td>
                  <td>{v.totalHours}</td>
                  <td className="actions">
                    <button
                      disabled={v.totalHours <= 0}
                      onClick={() => api.volunteerCertificate(v.id).then(setCertificate).catch((e) => setError(e.message))}
                    >
                      Certificate
                    </button>
                    <button
                      className="danger"
                      onClick={() => confirm(`Remove ${v.name} as a volunteer?`) && run(api.removeVolunteer(v.id))}
                    >
                      Remove
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editingTask && (
        <TaskForm
          task={editingTask === 'new' ? null : editingTask}
          skills={skills}
          onClose={() => setEditingTask(null)}
          onSave={(body) =>
            (editingTask === 'new' ? api.createVolunteerTask(body) : api.updateVolunteerTask(editingTask.id, body))
              .then(() => { setEditingTask(null); return load() })
          }
        />
      )}
      {assigningTask && (
        <AssignDialog
          task={assigningTask}
          onClose={() => setAssigningTask(null)}
          onAssign={(volunteer) =>
            api.assignVolunteer(assigningTask.id, volunteer.id).then(() => {
              setAssigningTask(null)
              setError('')
              setMessage(`${volunteer.name} assigned to "${assigningTask.title}".`)
              return load()
            })
          }
        />
      )}
      {unassigningTask && (
        <UnassignDialog
          task={unassigningTask}
          onClose={() => setUnassigningTask(null)}
          onUnassign={(volunteer) =>
            api.unassignVolunteer(unassigningTask.id, volunteer.id).then(() => {
              setUnassigningTask(null)
              setError('')
              setMessage(`${volunteer.name} removed from "${unassigningTask.title}".`)
              return load()
            })
          }
        />
      )}
      {loggingHours && (
        <HoursForm
          volunteers={volunteers}
          tasks={tasks}
          onClose={() => setLoggingHours(false)}
          onSave={(body) =>
            api.logVolunteerHours(body).then(() => {
              setLoggingHours(false)
              setError('')
              setMessage('Hours logged.')
              return load()
            })
          }
        />
      )}
      <Receipt text={certificate} onClose={() => setCertificate('')} />
    </>
  )
}

function ReportAssignments({ volunteers }) {
  const [reports, setReports] = useState(null)
  const [reportId, setReportId] = useState('')
  const [error, setError] = useState('')

  useEffect(() => {
    api.adminReports().then(setReports).catch((e) => setError(e.message))
  }, [])

  const open = reports?.filter((r) => r.status === 'Pending' || r.status === 'Assigned') ?? []
  const report = open.find((r) => r.id === Number(reportId))
  const update = (updated) => setReports((rows) => rows.map((r) => r.id === updated.id ? updated : r))

  return (
    <>
      <h2>Report assignments</h2>
      {error && <div className="error" role="alert">{error}</div>}
      {!reports ? (!error && <p className="muted">Loading reports…</p>) : !open.length ? (
        <p className="muted">No pending or assigned reports.</p>
      ) : (
        <div className="panel-form">
          <label>Report
            <select value={reportId} onChange={(e) => setReportId(e.target.value)}>
              <option value="">Choose a report</option>
              {open.map((r) => <option key={r.id} value={r.id}>#{r.id} · {r.details.title} · {r.status}</option>)}
            </select>
          </label>
          {report && (
            <>
              <p className="muted">{report.details.address || `District #${report.details.districtId}`} · Severity {report.details.severity}/5</p>
              <ReportTeam key={report.id} report={report} volunteers={volunteers} onChange={update} />
            </>
          )}
        </div>
      )}
    </>
  )
}

function TaskForm({ task, skills, onClose, onSave }) {
  const [form, setForm] = useState({
    title: task?.title ?? '',
    description: task?.description ?? '',
    requiredSkillId: task?.requiredSkill?.id ?? '',
    taskDate: task?.taskDate ?? '',
    volunteersNeeded: task?.volunteersNeeded ?? 1,
    eventId: task?.eventId ?? '',
  })
  const [error, setError] = useState('')
  const [events, setEvents] = useState([])
  // events a task can belong to: every event that is not cancelled
  useEffect(() => {
    api.adminEvents()
      .then((list) => setEvents(list.filter((ev) => ev.status !== 'CANCELLED' || ev.id === task?.eventId)))
      .catch(() => setEvents([]))
  }, [])
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  const submit = (e) => {
    e.preventDefault()
    setError('')
    onSave({
      title: form.title,
      description: form.description,
      requiredSkillId: form.requiredSkillId === '' ? null : Number(form.requiredSkillId),
      taskDate: form.taskDate === '' ? null : form.taskDate,
      volunteersNeeded: Number(form.volunteersNeeded),
      eventId: form.eventId === '' ? null : Number(form.eventId),
    }).catch((err) => setError(err.message))
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal wide" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h2>{task ? 'Edit task' : 'New volunteer task'}</h2>
        <label>Title<input value={form.title} onChange={set('title')} required /></label>
        <label>Description<textarea value={form.description} onChange={set('description')} /></label>
        <label>Event
          <select value={form.eventId} onChange={set('eventId')}>
            <option value="">Not part of an event</option>
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>
                {ev.title} · {new Date(ev.startsAt).toLocaleDateString()}
              </option>
            ))}
          </select>
        </label>
        <div className="two">
          <label>Required skill
            <select value={form.requiredSkillId} onChange={set('requiredSkillId')}>
              <option value="">Any volunteer</option>
              {skills.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
            </select>
          </label>
          <label>Date<input type="date" value={form.taskDate} onChange={set('taskDate')} />
            {form.eventId !== '' && form.taskDate === '' && <span className="muted">Empty = the event's date</span>}
          </label>
        </div>
        <label>Volunteers needed
          <input type="number" min="1" step="1" value={form.volunteersNeeded} onChange={set('volunteersNeeded')} required />
        </label>
        {error && <div className="error">{error}</div>}
        <div className="row-end">
          <button type="button" onClick={onClose}>Cancel</button>
          <button className="primary" type="submit">Save</button>
        </div>
      </form>
    </div>
  )
}

// skill-based assignment: only volunteers with the task's skill who are not on it yet
function AssignDialog({ task, onClose, onAssign }) {
  const [matches, setMatches] = useState(null)
  const [assigned, setAssigned] = useState([])
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([api.taskMatches(task.id), api.taskVolunteers(task.id)])
      .then(([m, a]) => { setMatches(m); setAssigned(a) })
      .catch((e) => setError(e.message))
  }, [task.id])

  const assign = (v) => onAssign(v).catch((e) => setError(e.message))

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal wide" onClick={(e) => e.stopPropagation()}>
        <h2>Assign to "{task.title}"</h2>
        <p className="muted">
          {task.assignedVolunteerIds.length} of {task.volunteersNeeded} places taken
          {task.requiredSkill && <> · needs <strong>{task.requiredSkill.name}</strong></>}
        </p>
        {assigned.length > 0 && (
          <p>On this task: {assigned.map((v) => <span key={v.id} className="badge">{v.name}</span>)}</p>
        )}
        {error && <div className="error">{error}</div>}
        {matches === null ? (
          <p className="muted">Loading…</p>
        ) : matches.length === 0 ? (
          <p className="muted">No available volunteer has the required skill.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <tbody>
                {matches.map((v) => (
                  <tr key={v.id}>
                    <td>{v.name}<div className="muted">{v.availability}</div></td>
                    <td>{v.totalHours} h</td>
                    <td className="actions"><button className="primary" onClick={() => assign(v)}>Assign</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="row-end">
          <button onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  )
}

// choose which assigned volunteer to remove from the task
function UnassignDialog({ task, onClose, onUnassign }) {
  const [assigned, setAssigned] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api.taskVolunteers(task.id).then(setAssigned).catch((e) => setError(e.message))
  }, [task.id])

  const unassign = (v) =>
    confirm(`Remove ${v.name} from "${task.title}"?`) && onUnassign(v).catch((e) => setError(e.message))

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal wide" onClick={(e) => e.stopPropagation()}>
        <h2>Unassign from "{task.title}"</h2>
        <p className="muted">{task.assignedVolunteerIds.length} of {task.volunteersNeeded} places taken</p>
        {error && <div className="error">{error}</div>}
        {assigned === null ? (
          <p className="muted">Loading…</p>
        ) : assigned.length === 0 ? (
          <p className="muted">Nobody is assigned to this task.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <tbody>
                {assigned.map((v) => (
                  <tr key={v.id}>
                    <td>{v.name}<div className="muted">{v.email}</div></td>
                    <td className="actions"><button className="danger" onClick={() => unassign(v)}>Unassign</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="row-end">
          <button onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  )
}

function HoursForm({ volunteers, tasks, onClose, onSave }) {
  const [volunteerId, setVolunteerId] = useState(volunteers[0]?.id ?? '')
  const [taskId, setTaskId] = useState('')
  const [hours, setHours] = useState('')
  const [error, setError] = useState('')

  // tasks the chosen volunteer is on, so hours are logged against real work
  const theirTasks = tasks.filter((t) => t.assignedVolunteerIds.includes(Number(volunteerId)))

  const submit = (e) => {
    e.preventDefault()
    setError('')
    onSave({
      volunteerId: Number(volunteerId),
      taskId: taskId === '' ? null : Number(taskId),
      hours: Number(hours),
    }).catch((err) => setError(err.message))
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h2>Log volunteer hours</h2>
        {volunteers.length === 0 ? (
          <p className="muted">There are no volunteers yet.</p>
        ) : (
          <>
            <label>Volunteer
              <select value={volunteerId} onChange={(e) => { setVolunteerId(e.target.value); setTaskId('') }}>
                {volunteers.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
              </select>
            </label>
            <label>Task
              <select value={taskId} onChange={(e) => setTaskId(e.target.value)}>
                <option value="">General (no task)</option>
                {theirTasks.map((t) => <option key={t.id} value={t.id}>{t.title}</option>)}
              </select>
            </label>
            <label>Hours
              <input type="number" min="0.25" step="0.25" value={hours} onChange={(e) => setHours(e.target.value)} required />
            </label>
          </>
        )}
        {error && <div className="error">{error}</div>}
        <div className="row-end">
          <button type="button" onClick={onClose}>Cancel</button>
          <button className="primary" type="submit" disabled={volunteers.length === 0}>Log hours</button>
        </div>
      </form>
    </div>
  )
}
