import { useEffect, useState } from 'react'
import { api } from '../api.js'

// The logged-in user's notifications (the bell tab). Opening it marks them as read.
export default function Notifications({ onRead }) {
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api.inbox()
      .then((list) => {
        setItems(list)
        if (list.some((n) => !n.read)) return api.inboxRead().then(onRead)
      })
      .catch((e) => setError(e.message))
  }, [])

  if (items === null) return error ? <div className="error">{error}</div> : <p className="muted">Loading…</p>

  return (
    <section>
      <h1>Notifications</h1>
      {error && <div className="error">{error}</div>}
      {items.length === 0 ? (
        <p className="muted">No notifications yet. You will see updates about your tasks, events and donations here.</p>
      ) : (
        <ul className="inbox">
          {items.map((n) => (
            <li key={n.id} className={n.read ? '' : 'unread'}>
              <div>{n.message}</div>
              {n.deliveryNote && <div className="delivery-note">{n.deliveryNote}</div>}
              <div className="muted">{new Date(n.createdAt).toLocaleString()}</div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export function BellIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
      <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
    </svg>
  )
}
