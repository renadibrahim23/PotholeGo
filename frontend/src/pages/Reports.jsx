import { Fragment, useEffect, useRef, useState } from 'react'
import { api } from '../api.js'
import ReportForm, { tagNames, typeFields, typeNames } from './ReportForm.jsx'
import ReportTeam from './ReportTeam.jsx'
import ReportPhoto from './ReportPhoto.jsx'

const statuses = ['Pending', 'Assigned', 'In Progress', 'Resolved', 'Rejected']
const actions = {
  Pending: ['reject', 'Reject report'],
  Assigned: ['start', 'Start work'],
  'In Progress': ['resolve', 'Mark resolved'],
  Resolved: ['reopen', 'Reopen report'],
}
const date = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', year: 'numeric' })

function Status({ status }) {
  return <span className="badge report-status" data-status={status}>{status}</span>
}

export default function Reports({ admin = false, users = [] }) {
  const [rows, setRows] = useState([])
  const [options, setOptions] = useState(null)
  const [filter, setFilter] = useState('')
  const [selected, setSelected] = useState(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const load = async () => {
    setLoading(true)
    setError('')
    setMessage('')
    try {
      const [list, choices] = await Promise.all([admin ? api.adminReports() : api.myReports(), api.reportOptions()])
      setRows(list)
      setOptions(choices)
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }
  useEffect(() => { void load() }, [admin])

  const district = (id) => options?.districts.find((d) => d.id === id)?.name ?? `District #${id}`
  const flagged = rows.filter((row) => row.possibleDuplicates?.length)
  const visible = filter === 'duplicates' ? flagged : rows.filter((row) => !filter || row.status === filter)
  const open = (id) => { setMessage(''); setSelected(id) }
  const update = (report) => setRows((list) => list.map((r) => r.id === report.id ? { ...r, ...report } : r))
  const finish = (result) => {
    if (!result) {
      setRows((list) => list.filter((r) => r.id !== selected).map((r) => ({
        ...r, possibleDuplicates: r.possibleDuplicates?.filter((match) => match.id !== selected),
      })))
      setMessage(`Report #${selected} deleted.`)
    } else if (selected === 'new') {
      setRows((list) => [result, ...list])
      setFilter('')
      setMessage(`Report #${result.id} submitted for review.`)
    } else {
      update(result)
      setMessage(`Report #${result.id} updated.`)
    }
    setSelected(null)
  }

  return (
    <section className="reports">
      <div className="section-head">
        <h2>{admin ? 'Reports' : 'My reports'}</h2>
        <div className="report-tools">
          {rows.length > 0 && (
            <select aria-label={admin ? 'Filter reports' : 'Filter by status'} value={filter} onChange={(e) => setFilter(e.target.value)}>
              <option value="">All statuses ({rows.length})</option>
              {admin && <option value="duplicates">Possible duplicates ({flagged.length})</option>}
              {statuses.map((s) => <option key={s} value={s}>{s} ({rows.filter((r) => r.status === s).length})</option>)}
            </select>
          )}
          <button onClick={load} disabled={loading}>{error ? 'Retry' : 'Refresh'}</button>
          {!admin && options && <button className="primary" onClick={() => open('new')} disabled={loading}>+ New report</button>}
        </div>
      </div>
      <div role="alert" className={error ? 'error' : ''}>{error}</div>
      <div role="status" className={message ? 'ok' : ''}>{loading ? 'Loading reports…' : message}</div>
      {!loading && !error && !visible.length && (
        <p className="muted">{rows.length ? 'No reports match this filter. Choose another filter to see more.'
          : admin ? 'New reports will appear here when residents submit them.'
            : 'No reports yet. Use New report to tell us about an issue in your district.'}</p>
      )}
      {!loading && visible.length > 0 && (
        <ul className="report-list">
          {visible.map((row) => (
            <li key={row.id}>
              <button className="report-row" onClick={() => open(row.id)}>
                <span>
                  <strong>#{row.id} · {row.details.title}</strong>
                  <span className="muted">{typeNames[row.type]} · {district(row.details.districtId)} · {date.format(new Date(row.createdAt))}</span>
                  {admin && row.possibleDuplicates?.length > 0 && <span className="badge duplicate-flag">Possible duplicate</span>}
                </span>
                <span className="report-severity">Severity {row.details.severity}/5</span>
                <Status status={row.status} />
                <span aria-hidden="true">›</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {selected !== null && (
        <ReportDialog id={selected} admin={admin} options={options} rows={rows} users={users} district={district}
          onChange={update} onRefresh={setRows} onFinish={finish} onClose={() => setSelected(null)} />
      )}
    </section>
  )
}

function ReportDialog({ id, admin, options, rows, users, district, onChange, onRefresh, onFinish, onClose }) {
  const dialog = useRef(null)
  const [report, setReport] = useState(null)
  const [editing, setEditing] = useState(id === 'new')
  const [volunteers, setVolunteers] = useState([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    const element = dialog.current
    element.showModal()
    if (id !== 'new') {
      api.report(id).then(setReport).catch((e) => setError(e.message))
      if (admin) api.adminVolunteers().then(setVolunteers).catch((e) => setError(e.message))
    }
    return () => element.close()
  }, [id, admin])

  const run = async (task) => {
    setBusy(true)
    setError('')
    setNotice('')
    try {
      await task()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const update = (changes) => {
    setNotice('')
    setReport((previous) => ({ ...previous, ...changes }))
    onChange(changes)
  }
  const save = (body) => run(async () => {
    const saved = id === 'new' ? await api.createReport(body) : await api.updateReport(id, body)
    onFinish(saved)
  })
  const remove = () => {
    if (confirm(`Delete report #${id}? This cannot be undone.`)) {
      return run(async () => { await api.deleteReport(id); onFinish(null) })
    }
  }
  const refreshMatches = async () => {
    const [latest, list] = await Promise.all([api.report(id), api.adminReports()])
    setReport(latest)
    onRefresh(list)
  }
  const changeStatus = (action) => {
    if (action === 'reject' && !confirm(`Reject report #${id}? Rejected reports cannot be reopened.`)) return
    return run(async () => {
      const updated = await api.changeReportStatus(id, action)
      update(updated)
      if (action !== 'start') await refreshMatches()
      setNotice(`Report #${id} is now ${updated.status.toLowerCase()}.`)
    })
  }
  const changeDuplicate = (originalId, duplicateId, action) => run(async () => {
    if (action === 'unlink') await api.unlinkDuplicate(originalId, duplicateId)
    else await api.linkDuplicate(originalId, duplicateId, action === 'confirm')
    await refreshMatches()
    setNotice(action === 'unlink' ? `Unlinked reports #${originalId} and #${duplicateId}.`
      : `Linked report #${duplicateId} as a duplicate of #${originalId}.`)
  })

  const heading = id === 'new' ? 'New report' : editing ? `Edit report #${id}` : `Report #${id}`
  const action = actions[report?.status]
  const pending = report?.status === 'Pending'
  return (
    <dialog className="modal wide report-dialog" ref={dialog} aria-labelledby="report-heading"
            onCancel={(e) => { e.preventDefault(); if (!busy) onClose() }}>
      <div className="section-head">
        <h2 id="report-heading">{heading}</h2>
        <button type="button" disabled={busy} onClick={onClose}>Close</button>
      </div>
      {editing ? (
        <ReportForm report={report} options={options} busy={busy} onSave={save} onCancel={onClose} />
      ) : report ? (
        <fieldset disabled={busy}>
          <ReportDetails report={report} district={district} reporter={admin && users.find((u) => u.id === report.reporterId)} />
          {admin && (
            <>
              {(pending || report.status === 'Assigned' || report.assignedVolunteerIds.length > 0) && (
                <div className="report-group">
                  <h3>Volunteers</h3>
                  <ReportTeam report={report} volunteers={volunteers} onChange={update} onBusy={setBusy} />
                </div>
              )}
              <DuplicateLinks report={report} rows={rows} onChange={changeDuplicate} />
            </>
          )}
          <div className="row-end">
            {(pending || (admin && !report.assignedVolunteerIds.length)) && (
              <button className="danger" onClick={remove}>Delete report</button>
            )}
            {!admin && pending && <button className="primary" onClick={() => setEditing(true)}>Edit report</button>}
            {admin && action && <button className={pending ? 'danger' : 'primary'} onClick={() => changeStatus(action[0])}>{action[1]}</button>}
          </div>
        </fieldset>
      ) : !error && <p>Loading report…</p>}
      <div role="status" className={notice ? 'ok' : ''}>{notice}</div>
      <div role="alert" className={error ? 'error' : ''}>{error}</div>
    </dialog>
  )
}

function ReportDetails({ report, district, reporter }) {
  const { details, fields, type, photoUrl } = report
  return (
    <>
      <div className="section-head">
        <h3>{details.title}</h3>
        <Status status={report.status} />
      </div>
      {details.description && <p className="report-description">{details.description}</p>}
      <dl className="report-facts">
        <dt>Issue</dt><dd>{typeNames[type]}</dd>
        <dt>Location</dt><dd>{[details.address, district(details.districtId)].filter(Boolean).join(', ')}</dd>
        {details.latitude != null && details.longitude != null && (
          <>
            <dt>Map pin</dt>
            <dd>
              <a href={`https://www.openstreetmap.org/?mlat=${details.latitude}&mlon=${details.longitude}#map=17/${details.latitude}/${details.longitude}`}
                 target="_blank" rel="noreferrer">{details.latitude}, {details.longitude}</a>
            </dd>
          </>
        )}
        <dt>Severity</dt><dd>{details.severity}/5</dd>
        <dt>Urgency score</dt><dd>{report.urgencyScore}</dd>
        {reporter && <><dt>Reported by</dt><dd>{reporter.name}</dd></>}
        {typeFields[type].map(([name, label, kind]) => fields[name] != null && (
          <Fragment key={name}><dt>{label}</dt><dd>{kind === 'boolean' ? (fields[name] ? 'Yes' : 'No') : fields[name]}</dd></Fragment>
        ))}
      </dl>
      {report.decorators.map((tag) => tagNames[tag] && <span key={tag} className="badge">{tagNames[tag]}</span>)}
      <ReportPhoto photo={photoUrl} />
    </>
  )
}

function DuplicateLinks({ report, rows, onChange }) {
  const { id, possibleDuplicates = [] } = report
  return (
    <>
      {possibleDuplicates.length > 0 && (
        <section className="report-group">
          <h3>Possible duplicates ({possibleDuplicates.length})</h3>
          <p className="muted">Confirm only if both reports describe the same problem. The earlier report stays the original.</p>
          {possibleDuplicates.map((match) => {
            const other = rows.find((r) => r.id === match.id)
            return (
              <div className="section-head duplicate-match" key={match.id}>
                <div>
                  <strong>#{match.id} · {other?.details.title}</strong>
                  {other?.details.address && <div>{other.details.address}</div>}
                  <div className="muted">{match.reason === 'PIN' ? `Pins ${match.distanceMeters} m apart`
                    : match.reason === 'ADDRESS' ? 'Same address and district' : 'Same road and district'}</div>
                </div>
                <button type="button" aria-label={`Confirm duplicate with report #${match.id}`}
                  onClick={() => onChange(Math.min(id, match.id), Math.max(id, match.id), 'confirm')}>Confirm duplicate</button>
              </div>
            )
          })}
        </section>
      )}
      <ConfirmedDuplicates report={report} rows={rows} onChange={onChange} />
    </>
  )
}

function ConfirmedDuplicates({ report, rows, onChange }) {
  const { id, duplicateIds, originalIds = [] } = report
  const linked = [...originalIds, ...duplicateIds]
  const otherReports = rows.filter((r) => r.id !== id && !linked.includes(r.id))
  return (
    <details className="report-group">
      <summary>Duplicate reports ({linked.length})</summary>
      {linked.map((otherId) => {
        const original = originalIds.includes(otherId)
        return (
          <div key={otherId} className="section-head">
            <span>{original && 'Duplicate of '}#{otherId} · {rows.find((r) => r.id === otherId)?.details.title}</span>
            <button className="link" aria-label={`Unlink report #${otherId}`}
              onClick={() => original ? onChange(otherId, id, 'unlink') : onChange(id, otherId, 'unlink')}>Unlink</button>
          </div>
        )
      })}
      {otherReports.length ? (
        <form className="report-picker" onSubmit={(e) => {
          e.preventDefault()
          const otherId = new FormData(e.currentTarget).get('duplicateId')
          e.currentTarget.reset()
          return onChange(id, Number(otherId), 'link')
        }}>
          <select name="duplicateId" aria-label="Duplicate report" required defaultValue="">
            <option value="">Choose another report</option>
            {otherReports.map((r) => <option key={r.id} value={r.id}>#{r.id} · {r.details.title}</option>)}
          </select>
          <button>Link duplicate</button>
        </form>
      ) : <p className="muted">No other reports to link.</p>}
    </details>
  )
}
