import { useEffect, useState } from 'react'
import { api } from './api.js'
import Landing from './pages/Landing.jsx'
import Login from './pages/Login.jsx'
import Campaigns from './pages/Campaigns.jsx'
import Events from './pages/Events.jsx'
import UserPanel from './pages/UserPanel.jsx'
import AdminPanel from './pages/AdminPanel.jsx'
import Volunteer from './pages/Volunteer.jsx'
import Notifications, { BellIcon } from './pages/Notifications.jsx'

export default function App() {
  const [dark, setDark] = useState(document.documentElement.dataset.theme === 'dark')
  const [user, setUser] = useState(null)
  const [ready, setReady] = useState(false)
  const [page, setPage] = useState('landing')
  // where to go after logging in (e.g. back to the donate button)
  const [afterLogin, setAfterLogin] = useState('campaigns')
  const [unread, setUnread] = useState(0)

  useEffect(() => {
    api.me().then(setUser).catch(() => setUser(null)).finally(() => setReady(true))
  }, [])

  // unread count for the bell: checked on every page change and every 20 seconds
  useEffect(() => {
    if (!user) { setUnread(0); return }
    const check = () => api.inboxUnread().then((r) => setUnread(r.unread)).catch(() => {})
    check()
    const timer = setInterval(check, 20000)
    return () => clearInterval(timer)
  }, [user, page])

  const isAdmin = user?.role === 'Admin'

  const toggleTheme = () => {
    const next = dark ? 'light' : 'dark'
    document.documentElement.dataset.theme = next
    setDark(!dark)
    try {
      localStorage.setItem('pothole-go-theme', next)
    } catch { /* Keep the selected theme for this page. */ }
  }

  const goLogin = (next = 'campaigns') => {
    setAfterLogin(next)
    setPage('login')
  }

  const onLoggedIn = (u) => {
    setUser(u)
    setPage(u.role === 'Admin' && afterLogin === 'campaigns' ? 'admin' : afterLogin)
  }

  const logout = async () => {
    await api.logout()
    setUser(null)
    setPage('landing')
  }

  // pages that need a login fall back to the login page
  let current = page
  if ((page === 'user' || page === 'admin' || page === 'volunteer' || page === 'notifications') && !user) current = 'login'
  if (page === 'admin' && user && !isAdmin) current = 'user'

  const tabs = [
    { key: 'landing', label: 'Home' },
    { key: 'campaigns', label: 'Campaigns' },
    { key: 'events', label: 'Events' },
    ...(user ? [{ key: 'volunteer', label: 'Volunteer' }] : []),
    ...(user ? [{ key: 'user', label: 'My Panel' }] : []),
    ...(isAdmin ? [{ key: 'admin', label: 'Admin Panel' }] : []),
  ]

  if (!ready) return null

  return (
    <div className="app">
      <header className="topbar">
        <button className="brand" onClick={() => setPage('landing')}>
          <img className="brand-logo" src="/logo.png" alt="Pothole Go" />
        </button>
        <nav>
          {tabs.map((t) => (
            <button
              key={t.key}
              className={current === t.key ? 'tab active' : 'tab'}
              onClick={() => setPage(t.key)}
            >
              {t.label}
            </button>
          ))}
          <button type="button" className="tab theme-toggle" aria-pressed={dark} onClick={toggleTheme}
                  title={dark ? 'Switch to light mode' : 'Switch to dark mode'}>
            Theme <span aria-hidden="true" />
          </button>
          {user && (
            <button
              className={current === 'notifications' ? 'tab bell active' : 'tab bell'}
              title="Notifications"
              aria-label={`Notifications${unread ? ` (${unread} unread)` : ''}`}
              onClick={() => setPage('notifications')}
            >
              <BellIcon />
              {unread > 0 && <span className="bell-count">{unread > 99 ? '99+' : unread}</span>}
            </button>
          )}
          {user ? (
            <>
              <span className="who">{user.name}</span>
              <button onClick={logout}>Log out</button>
            </>
          ) : (
            <button className="primary" onClick={() => goLogin()}>Log in</button>
          )}
        </nav>
      </header>
      <main className={current === 'landing' ? 'wide' : ''}>
        {current === 'landing' && <Landing user={user} onNavigate={setPage} onLogin={goLogin} />}
        {current === 'login' && <Login onLoggedIn={onLoggedIn} />}
        {current === 'campaigns' && <Campaigns user={user} onLogin={() => goLogin('campaigns')} />}
        {current === 'events' && <Events user={user} onLogin={() => goLogin('events')} />}
        {current === 'user' && <UserPanel user={user} onUserChange={setUser} />}
        {current === 'admin' && <AdminPanel user={user} />}
        {current === 'volunteer' && <Volunteer />}
        {current === 'notifications' && <Notifications onRead={() => setUnread(0)} />}
      </main>
    </div>
  )
}
