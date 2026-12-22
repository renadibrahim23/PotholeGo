import { useEffect, useState } from 'react'
import { api, egp } from '../api.js'
import { Receipt, printDocument } from '../components.jsx'

const formatType = (type) => ({
  FUNDRAISER: 'Fundraiser',
  WORKSHOP: 'Workshop',
  OUTREACH_PROGRAM: 'Outreach program',
}[type] || type)

const formatTime = (value) => new Date(value).toLocaleTimeString([], {
  hour: 'numeric',
  minute: '2-digit',
})

const formatEventDateRange = (startsAt, endsAt) => {
  const start = new Date(startsAt)
  const end = new Date(endsAt)
  const date = start.toLocaleDateString([], { weekday: 'short', month: 'short', day: 'numeric' })
  if (start.toDateString() === end.toDateString()) {
    return `From ${date} · ${formatTime(startsAt)} to ${formatTime(endsAt)}`
  }
  const startDate = start.toLocaleDateString([], { month: 'short', day: 'numeric' })
  const endDate = end.toLocaleDateString([], { month: 'short', day: 'numeric' })
  return `From ${startDate}, ${formatTime(startsAt)} to ${endDate}, ${formatTime(endsAt)}`
}

export default function Events({ user, onLogin }) {
  const [events, setEvents] = useState([])
  const [error, setError] = useState('')
  const [registering, setRegistering] = useState(null)
  const [ticket, setTicket] = useState(null)
  const [certificate, setCertificate] = useState('')
  const [certificateError, setCertificateError] = useState('')

  useEffect(() => {
    let active = true
    const loadEvents = () => {
      api.events()
        .then((loadedEvents) => {
          if (active) {
            setEvents(loadedEvents)
            setError('')
          }
        })
        .catch((e) => {
          if (active) setError(e.message)
        })
    }
    const onFocus = () => loadEvents()
    loadEvents()
    const intervalId = window.setInterval(loadEvents, 15000)
    window.addEventListener('focus', onFocus)
    return () => {
      active = false
      window.clearInterval(intervalId)
      window.removeEventListener('focus', onFocus)
    }
  }, [])

  const openTicketOrRegistration = async (event) => {
    setError('')
    setCertificate('')
    setCertificateError('')
    try {
      setTicket(await api.myEventTicket(event.id))
    } catch (e) {
      if (e.status === 404) {
        setRegistering(event)
      } else {
        setError(e.message)
      }
    }
  }

  const openCertificate = async (eventId) => {
    setCertificateError('')
    try {
      setCertificate(await api.eventCertificate(eventId))
    } catch (e) {
      setCertificateError(e.message)
    }
  }

  return (
    <section>
      <h1>Community events</h1>
      <p className="muted">Fundraisers, workshops, and outreach programs.</p>
      {error && <div className="error">{error}</div>}
      {!error && events.length === 0 && <p className="muted">No events have been published yet.</p>}
      <div className="grid">
        {events.map((event) => (
          <article key={event.id} className="card">
            <div>
              <span className="badge">{formatType(event.type)}</span>
              <h3>{event.title}</h3>
              <p>{event.description}</p>
              <p className="muted event-date">{formatEventDateRange(event.startsAt, event.endsAt)}</p>
              <p className="muted">{event.location}</p>
              <p><strong>{event.ticketPrice === 0 ? 'Free' : egp(event.ticketPrice)}</strong></p>
            </div>
            {user?.role === 'Resident' && (
              <div className="event-registration-status" aria-label="Your event status">
                <span className={event.registered ? 'status-registered' : 'status-unregistered'}>
                  {event.registered ? 'Registered' : 'Not registered'}
                </span>
                <span className={event.attended ? 'status-attended' : 'status-unattended'}>
                  {event.attended ? 'Attended' : 'Not attended'}
                </span>
              </div>
            )}
            {!user && (
              <button className="primary" onClick={onLogin}>Log in to register</button>
            )}
            {user?.role === 'Resident' && (
              <button className="primary" onClick={() => openTicketOrRegistration(event)}>
                {event.registered ? 'View ticket' : 'Register'}
              </button>
            )}
          </article>
        ))}
      </div>
      {registering && (
        <RegistrationModal
          event={registering}
          onClose={() => setRegistering(null)}
          onRegistered={(newTicket) => {
            setRegistering(null)
            setEvents((current) => current.map((event) =>
              event.id === newTicket.eventId ? { ...event, registered: true, attended: false } : event))
            setTicket(newTicket)
          }}
          onExistingTicket={setTicket}
        />
      )}
      {ticket && (
        <RegistrationDetailsModal
          ticket={ticket}
          certificateError={certificateError}
          onCertificate={openCertificate}
          onClose={() => setTicket(null)}
        />
      )}
      {certificate && <Receipt text={certificate} onClose={() => setCertificate('')} />}
    </section>
  )
}

function RegistrationModal({ event, onClose, onRegistered, onExistingTicket }) {
  const [paymentMethod, setPaymentMethod] = useState('card')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    setSaving(true)
    try {
      const ticket = await api.registerEvent(
        event.id,
        event.ticketPrice > 0 ? paymentMethod : null)
      onRegistered(ticket)
    } catch (err) {
      if (err.status === 409 && err.message.includes('already registered')) {
        try {
          onExistingTicket(await api.myEventTicket(event.id))
          onClose()
        } catch (ticketError) {
          setError(ticketError.message)
        }
      } else {
        setError(err.message)
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h2>Register to attend {event.title}</h2>
        <p>Registration fee: <strong>{event.ticketPrice === 0 ? 'Free' : egp(event.ticketPrice)}</strong></p>
        {event.ticketPrice > 0 && (
          <label>Payment method
            <select value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)}>
              <option value="card">Card</option>
              <option value="wallet">Mobile wallet</option>
              <option value="bank">Bank transfer</option>
            </select>
          </label>
        )}
        {error && <div className="error">{error}</div>}
        <div className="row-end">
          <button type="button" onClick={onClose}>Cancel</button>
          <button className="primary" type="submit" disabled={saving}>
            {saving ? 'Registering…' : 'Attend'}
          </button>
        </div>
      </form>
    </div>
  )
}

function RegistrationDetailsModal({ ticket, certificateError, onCertificate, onClose }) {
  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <h2>Your event registration</h2>
        {ticket.eventStatus === 'CANCELLED' && (
          <div className="error">This event has been cancelled.</div>
        )}
        <pre className="receipt">{ticket.document}</pre>
        {certificateError && <div className="error">{certificateError}</div>}
        <div className="row-end">
          {ticket.checkedInAt && (
            <button onClick={() => onCertificate(ticket.eventId)}>Attendance certificate</button>
          )}
          <button onClick={() => printDocument(ticket.document)}>Print ticket</button>
          <button className="primary" onClick={onClose}>Done</button>
        </div>
      </div>
    </div>
  )
}
