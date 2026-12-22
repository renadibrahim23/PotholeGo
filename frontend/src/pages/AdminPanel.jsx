import { useEffect, useState } from 'react'
import { api, egp } from '../api.js'
import { DonationTable, ProgressBar, Stat } from '../components.jsx'
import EventAttendance from './EventAttendance.jsx'
import BeneficiaryManagement from './BeneficiaryManagement.jsx'
import VolunteerAdmin from './VolunteerAdmin.jsx'
import PaymentsAdmin from './PaymentsAdmin.jsx'
import Reports from './Reports.jsx'

const adminSections = [
  { id: 'overview', label: 'Overview' },
  { id: 'reports', label: 'Reports' },
  { id: 'campaigns', label: 'Campaigns' },
  { id: 'events', label: 'Events' },
  { id: 'donations', label: 'Donations' },
  { id: 'payments', label: 'Payments' },
  { id: 'users', label: 'Users' },
  { id: 'volunteers', label: 'Volunteers' },
  { id: 'notifications', label: 'Notifications' },
  { id: 'beneficiaries', label: 'Beneficiaries' },
]

export default function AdminPanel({ user }) {
  const [dash, setDash] = useState(null)
  const [users, setUsers] = useState([])
  const [error, setError] = useState('')
  const [activeSection, setActiveSection] = useState('overview')
  const [editing, setEditing] = useState(null) // null, 'new', or a campaign
  const [notes, setNotes] = useState({ channel: 'Email', entries: [] })
  const [events, setEvents] = useState([])
  const [eventsError, setEventsError] = useState('')
  const [editingEvent, setEditingEvent] = useState(null)
  const [attendingEvent, setAttendingEvent] = useState(null)

  const load = () =>
      Promise.all([api.statistics(), api.users()])
          .then(([d, u]) => { setDash(d); setUsers(u) })
          .catch((e) => setError(e.message))
  const loadNotifications = () =>
      api.notifications().then(setNotes).catch((e) => setError(e.message))
  const updateNotificationChannel = (channel) =>
      api.setChannel(channel).then(setNotes).catch((e) => setError(e.message))
  useEffect(() => { load() }, [])
  useEffect(() => { loadNotifications() }, [])
  // while the Notifications section is open, keep its log current (e.g. to watch the rate-limit proxy)
  useEffect(() => {
    if (activeSection !== 'notifications') return
    loadNotifications()
    const timer = setInterval(loadNotifications, 5000)
    return () => clearInterval(timer)
  }, [activeSection])

  const loadEvents = () =>
      api.adminEvents().then(setEvents).catch((e) => setEventsError(e.message))
  useEffect(() => { loadEvents() }, [])

  const run = (p) => p.then(load).catch((e) => setError(e.message))
  const runEvent = (p) =>
      p.then(loadEvents).catch((e) => setEventsError(e.message))

  if (!dash) return error ? <div className="error">{error}</div> : <p className="muted">Loading…</p>

  return (
      <section className="admin-panel">
        <h1>Admin panel</h1>
        {error && <div className="error" onClick={() => setError('')}>{error}</div>}
        <div className="admin-layout">
          <nav className="admin-sidebar" aria-label="Admin sections">
            {adminSections.map((section) => (
                <button
                    key={section.id}
                    className={activeSection === section.id ? 'admin-sidebar-link active' : 'admin-sidebar-link'}
                    aria-current={activeSection === section.id ? 'page' : undefined}
                    onClick={() => setActiveSection(section.id)}
                >
                  {section.label}
                </button>
            ))}
          </nav>
          <div className="admin-section-content">
            {activeSection === 'overview' && (
                <>
                  <h2>Overview</h2>
                  <div className="stats">
                    <Stat label="Total raised" value={egp(dash.totalRaised)} />
                    <Stat label="Campaigns" value={dash.campaignCount} />
                    <Stat label="Fully funded" value={dash.campaignsFunded} />
                    <Stat label="Donations" value={dash.donationCount} />
                  </div>
                  {Object.keys(dash.donationsByType).length > 0 && (
                      <p className="muted">
                        By type:{' '}
                        {Object.entries(dash.donationsByType).map(([t, n]) => (
                            <span key={t} className={`badge ${t.toLowerCase()}`}>{t}: {n}</span>
                        ))}
                      </p>
                  )}
                </>
            )}

            {activeSection === 'reports' && <Reports admin users={users} />}

            {activeSection === 'campaigns' && (
                <>
                  <div className="section-head">
                    <h2>Campaigns</h2>
                    <button className="primary" onClick={() => setEditing('new')}>+ New campaign</button>
                  </div>
                  <div className="table-wrap">
                    <table>
                      <thead>
                      <tr><th>#</th><th>Title</th><th style={{ width: '34%' }}>Progress</th><th>Donations</th><th /></tr>
                      </thead>
                      <tbody>
                      {dash.campaigns.map((c) => (
                          <tr key={c.id}>
                            <td>{c.id}</td>
                            <td>{c.title}</td>
                            <td><ProgressBar campaign={c} /></td>
                            <td>{c.donationCount}</td>
                            <td className="actions">
                              <button onClick={() => setEditing(c)}>Edit</button>
                              <button
                                  className="danger"
                                  onClick={() => confirm(`Delete "${c.title}"?`) && run(api.deleteCampaign(c.id))}
                              >
                                Delete
                              </button>
                            </td>
                          </tr>
                      ))}
                      </tbody>
                    </table>
                  </div>
                </>
            )}

            {activeSection === 'events' && (
                <>
                  <div className="section-head">
                    <h2>Events</h2>
                    <button className="primary" onClick={() => setEditingEvent('new')}>+ New event</button>
                  </div>
                  {eventsError && <div className="error">{eventsError}</div>}
                  {events.length === 0 ? (
                      <p className="muted">No events yet.</p>
                  ) : (
                      <div className="table-wrap">
                        <table>
                          <thead>
                          <tr><th>Title</th><th>Type</th><th>Starts</th><th>Location</th><th>District</th><th>Ticket</th><th>Status</th><th /></tr>
                          </thead>
                          <tbody>
                          {events.map((event) => (
                              <tr key={event.id}>
                                <td>{event.title}</td>
                                <td>{formatEventType(event.type)}</td>
                                <td>{new Date(event.startsAt).toLocaleString()}</td>
                                <td>{event.location}</td>
                                <td>{event.districtId ? `#${event.districtId}` : '—'}</td>
                                <td>{event.ticketPrice === 0 ? 'Free' : egp(event.ticketPrice)}</td>
                                <td><span className="badge">{event.status}</span></td>
                                <td className="actions">
                                  <button onClick={() => setAttendingEvent(event)}>Attendees</button>
                                  {event.status !== 'CANCELLED' && (
                                      <button onClick={() => setEditingEvent(event)}>Edit</button>
                                  )}
                                  {event.status === 'DRAFT' && (
                                      <button className="primary" onClick={() =>
                                          runEvent(api.updateEventStatus(event.id, 'PUBLISHED'))}>
                                        Publish
                                      </button>
                                  )}
                                  {event.status !== 'CANCELLED' && (
                                      <button
                                          className="danger"
                                          onClick={() => confirm(`Cancel "${event.title}"?`) &&
                                              runEvent(api.updateEventStatus(event.id, 'CANCELLED'))}
                                      >
                                        Cancel
                                      </button>
                                  )}
                                </td>
                              </tr>
                          ))}
                          </tbody>
                        </table>
                      </div>
                  )}
                </>
            )}

            {activeSection === 'donations' && (
                <>
                  <h2>Recent donations</h2>
                  <DonationTable
                      donations={dash.recentDonations}
                      actions={(d) => (
                          <button
                              className="danger"
                              title="Remove a bounced check or a pledge that never arrived"
                              onClick={() => confirm(`Remove donation #${d.id}?`) && run(api.removeDonation(d.id))}
                          >
                            Remove
                          </button>
                      )}
                  />
                </>
            )}

            {activeSection === 'payments' && <PaymentsAdmin onChanged={load} />}

            {activeSection === 'volunteers' && <VolunteerAdmin />}

            {activeSection === 'users' && (
                <>
                  <h2>Users</h2>
                  <div className="table-wrap">
                    <table>
                      <thead>
                      <tr><th>#</th><th>Name</th><th>Email</th><th>Role</th></tr>
                      </thead>
                      <tbody>
                      {users.map((u) => (
                          <tr key={u.id}>
                            <td>{u.id}</td>
                            <td>{u.name}</td>
                            <td>{u.email}</td>
                            <td>
                              {u.id === user.id ? (
                                  <span className="badge">{u.role} (you)</span>
                              ) : (
                                  <select value={u.role} onChange={(e) => run(api.changeRole(u.id, e.target.value))}>
                                    <option>Resident</option>
                                    <option>Admin</option>
                                  </select>
                              )}
                            </td>
                          </tr>
                      ))}
                      </tbody>
                    </table>
                  </div>
                </>
            )}

            {activeSection === 'notifications' && (
                <>
                  <div className="section-head">
                    <h2>Notifications</h2>
                    <div className="notification-controls">
                      <label>
                        Channel
                        <select value={notes.channel} onChange={(e) => updateNotificationChannel(e.target.value)}>
                          <option>Email</option>
                          <option>SMS</option>
                          <option>Push</option>
                        </select>
                      </label>
                      <button onClick={loadNotifications}>Refresh</button>
                    </div>
                  </div>
                  {notes.entries.length === 0 ? (
                      <p className="muted">No notifications sent yet. Notifications are sent after donations, refunds and event registrations.</p>
                  ) : (
                      <div className="table-wrap">
                        <table>
                          <thead>
                          <tr><th>Time</th><th>Channel</th><th>Recipient</th><th>Message</th><th>Status</th></tr>
                          </thead>
                          <tbody>
                          {notes.entries.map((n) => (
                              <tr key={n.id}>
                                <td>{new Date(n.sentAt).toLocaleString()}</td>
                                <td>{n.channel}</td>
                                <td>{n.recipient}</td>
                                <td>{n.message}</td>
                                <td>
                                  <span className={`badge payment-${n.status === 'SENT' ? 'success' : 'failed'}`}>{n.status}</span>
                                  <div className="muted">{n.status === 'SENT' ? n.providerRef : n.detail}</div>
                                </td>
                              </tr>
                          ))}
                          </tbody>
                        </table>
                      </div>
                  )}
                </>
            )}

            {activeSection === 'beneficiaries' && (
                <BeneficiaryManagement users={users} campaigns={dash.campaigns} />
            )}
          </div>
        </div>
        {editing && (
            <CampaignForm
                campaign={editing === 'new' ? null : editing}
                onClose={() => setEditing(null)}
                onSave={(body) =>
                    (editing === 'new' ? api.createCampaign(body) : api.updateCampaign(editing.id, body))
                        .then(() => { setEditing(null); load() })
                }
            />
        )}
        {editingEvent && (
            <EventForm
                event={editingEvent === 'new' ? null : editingEvent}
                onClose={() => setEditingEvent(null)}
                onSave={(body) =>
                    (editingEvent === 'new'
                        ? api.createEvent(body)
                        : api.updateEvent(editingEvent.id, body))
                        .then(() => { setEditingEvent(null); return loadEvents() })
                }
            />
        )}
        {attendingEvent && (
            <EventAttendance
                event={attendingEvent}
                onClose={() => setAttendingEvent(null)}
            />
        )}
      </section>
  )
}

function formatEventType(type) {
  return {
    FUNDRAISER: 'Fundraiser',
    WORKSHOP: 'Workshop',
    OUTREACH_PROGRAM: 'Outreach program',
  }[type] || type
}

function EventForm({ event, onClose, onSave }) {
  const [districts, setDistricts] = useState([])
  const today = new Date()
  const minEndDate = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}T00:00`
  const [form, setForm] = useState({
    title: event?.title ?? '',
    description: event?.description ?? '',
    type: event?.type ?? 'FUNDRAISER',
    startsAt: event?.startsAt?.slice(0, 16) ?? '',
    endsAt: event?.endsAt?.slice(0, 16) ?? '',
    location: event?.location ?? '',
    districtId: event?.districtId ?? '',
    ticketPrice: event?.ticketPrice ?? 0,
  })
  const [error, setError] = useState('')
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  useEffect(() => {
    api.adminDistricts().then(setDistricts).catch((err) => setError(err.message))
  }, [])

  const submit = (e) => {
    e.preventDefault()
    setError('')
    onSave({
      ...form,
      districtId: form.districtId ? Number(form.districtId) : null,
      ticketPrice: Number(form.ticketPrice),
    }).catch((err) => setError(err.message))
  }

  return (
      <div className="modal-backdrop" onClick={onClose}>
        <form className="modal wide" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
          <h2>{event ? 'Edit event' : 'New event'}</h2>
          <label>Title<input value={form.title} onChange={set('title')} required /></label>
          <label>Description<textarea value={form.description} onChange={set('description')} required /></label>
          <label>Type
            <select value={form.type} onChange={set('type')}>
              <option value="FUNDRAISER">Fundraiser</option>
              <option value="WORKSHOP">Workshop</option>
              <option value="OUTREACH_PROGRAM">Outreach program</option>
            </select>
          </label>
          <div className="two">
            <label>Starts<input type="datetime-local" value={form.startsAt} onChange={set('startsAt')} required /></label>
            <label>Ends<input
              type="datetime-local"
              min={!event ? minEndDate : undefined}
              value={form.endsAt}
              onChange={set('endsAt')}
              required
            /></label>
          </div>
          <label>Location<input value={form.location} onChange={set('location')} required /></label>
          <label>District (optional)
            <select value={form.districtId} onChange={set('districtId')}>
              <option value="">No district</option>
              {districts.map((district) => (
                  <option key={district.id} value={district.id}>{district.name}</option>
              ))}
            </select>
          </label>
          <label>Ticket price (EGP; use 0 for free)
            <input type="number" min="0" step="0.01" value={form.ticketPrice} onChange={set('ticketPrice')} required />
          </label>
          {error && <div className="error">{error}</div>}
          <div className="row-end">
            <button type="button" onClick={onClose}>Cancel</button>
            <button className="primary" type="submit">{event ? 'Save changes' : 'Save as draft'}</button>
          </div>
        </form>
      </div>
  )
}

function CampaignForm({ campaign, onClose, onSave }) {
  const [title, setTitle] = useState(campaign?.title ?? '')
  const [goal, setGoal] = useState(campaign?.goalAmount ?? '')
  const [error, setError] = useState('')

  const submit = (e) => {
    e.preventDefault()
    onSave({ title, goalAmount: Number(goal) }).catch((err) => setError(err.message))
  }

  return (
      <div className="modal-backdrop" onClick={onClose}>
        <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
          <h2>{campaign ? 'Edit campaign' : 'New campaign'}</h2>
          <label>Title<input value={title} onChange={(e) => setTitle(e.target.value)} required /></label>
          <label>Goal (EGP)<input type="number" min="1" step="any" value={goal} onChange={(e) => setGoal(e.target.value)} required /></label>
          {error && <div className="error">{error}</div>}
          <div className="row-end">
            <button type="button" onClick={onClose}>Cancel</button>
            <button className="primary" type="submit">Save</button>
          </div>
        </form>
      </div>
  )
}
