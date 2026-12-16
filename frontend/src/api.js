async function request(method, url, body) {
  const res = await fetch(url, {
    method,
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? JSON.stringify(body) : undefined,
  })
  if (!res.ok) {
    let message = `Request failed (${res.status})`
    try {
      const err = await res.json()
      if (typeof err.message === 'string' && err.message) message = err.message
      else if (typeof err.detail === 'string' && err.detail) message = err.detail
    } catch {
      // body was not JSON
    }
    const error = new Error(message)
    error.status = res.status
    throw error
  }
  if (res.status === 204) return null
  const type = res.headers.get('Content-Type') || ''
  return type.includes('json') ? res.json() : res.text()
}

export const api = {
  // AuthController
  me: () => request('GET', '/api/auth/me'),
  login: (email, password) => request('POST', '/api/auth/login', { email, password }),
  register: (name, email, password) => request('POST', '/api/auth/register', { name, email, password }),
  logout: () => request('POST', '/api/auth/logout'),

  // DonationController
  campaigns: () => request('GET', '/api/campaigns'),
  campaign: (id) => request('GET', `/api/campaigns/${id}`),
  donate: (d) => request('POST', '/api/donations', d),

  // EventController
  events: () => request('GET', '/api/events'),
  adminEvents: () => request('GET', '/api/admin/events'),
  createEvent: (event) => request('POST', '/api/admin/events', event),
  updateEvent: (id, event) => request('PUT', `/api/admin/events/${id}`, event),
  updateEventStatus: (id, status) =>
    request('PUT', `/api/admin/events/${id}/status`, { status }),
  registerEvent: (id, paymentMethod) =>
    request('POST', `/api/events/${id}/registrations`, { paymentMethod }),
  myEventTicket: (id) => request('GET', `/api/events/${id}/ticket`),
  eventCertificate: (id) => request('GET', `/api/events/${id}/certificate`),
  eventAttendees: (id) => request('GET', `/api/admin/events/${id}/attendees`),
  markEventAttended: (eventId, registrationId) =>
    request('POST', `/api/admin/events/${eventId}/attendees/${registrationId}/attend`),

  // UserPanelController
  myDonations: () => request('GET', '/api/user/donations'),
  receipt: (id) => request('GET', `/api/user/donations/${id}/receipt`),
  taxStatement: (year) => request('GET', `/api/user/tax-statement?year=${year}`),
  editProfile: (p) => request('PUT', '/api/user/profile', p),

  // AdminPanelController
  statistics: () => request('GET', '/api/admin/statistics'),
  createCampaign: (c) => request('POST', '/api/admin/campaigns', c),
  updateCampaign: (id, c) => request('PUT', `/api/admin/campaigns/${id}`, c),
  deleteCampaign: (id) => request('DELETE', `/api/admin/campaigns/${id}`),
  removeDonation: (id) => request('DELETE', `/api/admin/donations/${id}`),
  users: () => request('GET', '/api/admin/users'),
  changeRole: (id, role) => request('PUT', `/api/admin/users/${id}/role`, { role }),

  // VolunteerController: my volunteer profile
  volunteerSkills: () => request('GET', '/api/volunteers/skills'),
  myVolunteer: () => request('GET', '/api/volunteers/me'), // null if not a volunteer yet
  becomeVolunteer: (v) => request('POST', '/api/volunteers/me', v),
  updateVolunteer: (v) => request('PUT', '/api/volunteers/me', v),
  addMySkill: (skillId) => request('POST', `/api/volunteers/me/skills/${skillId}`),
  removeMySkill: (skillId) => request('DELETE', `/api/volunteers/me/skills/${skillId}`),
  myVolunteerTasks: () => request('GET', '/api/volunteers/me/tasks'),
  myVolunteerHours: () => request('GET', '/api/volunteers/me/hours'),
  myVolunteerCertificate: () => request('GET', '/api/volunteers/me/certificate'),

  // VolunteerController: admin
  adminVolunteers: () => request('GET', '/api/admin/volunteers'),
  removeVolunteer: (id) => request('DELETE', `/api/admin/volunteers/${id}`),
  volunteerCertificate: (id) => request('GET', `/api/admin/volunteers/${id}/certificate`),
  volunteerTasks: () => request('GET', '/api/admin/volunteers/tasks'),
  createVolunteerTask: (t) => request('POST', '/api/admin/volunteers/tasks', t),
  updateVolunteerTask: (id, t) => request('PUT', `/api/admin/volunteers/tasks/${id}`, t),
  deleteVolunteerTask: (id) => request('DELETE', `/api/admin/volunteers/tasks/${id}`),
  taskMatches: (id) => request('GET', `/api/admin/volunteers/tasks/${id}/matches`),
  taskVolunteers: (id) => request('GET', `/api/admin/volunteers/tasks/${id}/volunteers`),
  assignVolunteer: (taskId, volunteerId) =>
    request('POST', `/api/admin/volunteers/tasks/${taskId}/assign`, { volunteerId }),
  unassignVolunteer: (taskId, volunteerId) =>
    request('POST', `/api/admin/volunteers/tasks/${taskId}/unassign`, { volunteerId }),
  completeVolunteerTask: (id) => request('POST', `/api/admin/volunteers/tasks/${id}/complete`),
  cancelVolunteerTask: (id) => request('POST', `/api/admin/volunteers/tasks/${id}/cancel`),
  logVolunteerHours: (h) => request('POST', '/api/admin/volunteers/hours', h),
  undoVolunteerAction: () => request('POST', '/api/admin/volunteers/undo'),
  volunteerHistory: () => request('GET', '/api/admin/volunteers/history'),

  // InboxController: my in-app notifications (the bell)
  inbox: () => request('GET', '/api/inbox'),
  inboxUnread: () => request('GET', '/api/inbox/unread-count'),
  inboxRead: () => request('POST', '/api/inbox/read'),

  // NotificationController (admin)
  notifications: () => request('GET', '/api/notifications'),
  setChannel: (channel) => request('PUT', '/api/notifications/channel', { channel }),
}

export const egp = (n) =>
  n.toLocaleString('en-EG', { minimumFractionDigits: 0, maximumFractionDigits: 2 }) + ' EGP'
