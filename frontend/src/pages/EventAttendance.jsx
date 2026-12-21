import { useEffect, useState } from 'react'
import { api, egp } from '../api.js'

const formatDate = (value) => value ? new Date(value).toLocaleString() : 'Not attended'

export default function EventAttendance({ event, onClose }) {
  const [now, setNow] = useState(Date.now())
  const eventStarted = new Date(event.startsAt).getTime() <= now
  const attendanceAllowed = event.status === 'PUBLISHED' && eventStarted
  const [attendees, setAttendees] = useState([])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [markingId, setMarkingId] = useState(null)

  useEffect(() => {
    const timerId = window.setTimeout(
      () => setNow(Date.now()),
      Math.max(0, new Date(event.startsAt).getTime() - Date.now()))
    const updateOnFocus = () => setNow(Date.now())
    window.addEventListener('focus', updateOnFocus)
    return () => {
      window.clearTimeout(timerId)
      window.removeEventListener('focus', updateOnFocus)
    }
  }, [event.startsAt])

  useEffect(() => {
    api.eventAttendees(event.id).then(setAttendees).catch((e) => setError(e.message))
  }, [event.id])

  const markAttended = async (attendee) => {
    setError('')
    setNotice('')
    setMarkingId(attendee.registrationId)
    try {
      const updated = await api.markEventAttended(event.id, attendee.registrationId)
      setAttendees((current) =>
        current.map((item) =>
          item.registrationId === updated.registrationId ? updated : item))
      setNotice(`${updated.residentName} marked as attended.`)
    } catch (e) {
      setError(e.message)
    } finally {
      setMarkingId(null)
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <section className="modal wide" onClick={(e) => e.stopPropagation()}>
        <h2>Attendance: {event.title}</h2>
        {!attendanceAllowed && (
          <p className="muted">
            {event.status !== 'PUBLISHED'
              ? 'Attendance can only be marked for published events.'
              : `Attendance can be marked when the event starts (${new Date(event.startsAt).toLocaleString()}).`}
          </p>
        )}
        {notice && <div className="ok">{notice}</div>}
        {error && <div className="error">{error}</div>}
        <h3>
          Registrations ({attendees.length}; {attendees.filter((attendee) => attendee.checkedInAt).length} attended)
        </h3>
        {attendees.length === 0 ? (
          <p className="muted">No registrations yet.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Resident</th><th>Email</th><th>Paid</th><th>Attendance</th><th></th></tr>
              </thead>
              <tbody>
                {attendees.map((attendee) => (
                  <tr key={attendee.registrationId}>
                    <td>{attendee.residentName}</td>
                    <td>{attendee.residentEmail}</td>
                    <td>{attendee.amountPaid > 0 ? egp(attendee.amountPaid) : 'Free'}</td>
                    <td>{formatDate(attendee.checkedInAt)}</td>
                    <td>
                      {attendee.checkedInAt ? (
                        'Attended'
                      ) : (
                        <button
                          className="primary"
                          disabled={!attendanceAllowed || markingId !== null}
                          onClick={() => markAttended(attendee)}
                        >
                          {markingId === attendee.registrationId ? 'Saving…' : 'Attend'}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="row-end">
          <button className="primary" onClick={onClose}>Close</button>
        </div>
      </section>
    </div>
  )
}
