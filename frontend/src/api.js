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

  // Beneficiary management (admin)
  beneficiaryManagement: () => request('GET', '/api/admin/beneficiaries'),
  createBeneficiary: (beneficiary) => request('POST', '/api/admin/beneficiaries', beneficiary),
  updateBeneficiaryActive: (id, active) =>
    request('PUT', `/api/admin/beneficiaries/${id}/active`, { active }),
  createBeneficiaryNeed: (id, need) =>
    request('POST', `/api/admin/beneficiaries/${id}/needs`, need),
  updateBeneficiaryNeedStatus: (id, status) =>
    request('PUT', `/api/admin/beneficiaries/needs/${id}`, { status }),
  createCommunityProgram: (program) =>
    request('POST', '/api/admin/beneficiaries/programs', program),
  deleteCommunityProgram: (id) =>
    request('DELETE', `/api/admin/beneficiaries/programs/${id}`),
  enrollBeneficiary: (programId, beneficiaryId) =>
    request('POST', `/api/admin/beneficiaries/programs/${programId}/enrollments`, { beneficiaryId }),
  updateProgramEnrollmentStatus: (id, status) =>
    request('PUT', `/api/admin/beneficiaries/enrollments/${id}/status`, { status }),
  createResourceService: (resourceService) =>
    request('POST', '/api/admin/beneficiaries/resources-services', resourceService),
  createDistribution: (enrollmentId, distribution) =>
    request('POST', `/api/admin/beneficiaries/enrollments/${enrollmentId}/distributions`, distribution),
  createImpactAssessment: (enrollmentId, assessment) =>
    request('POST', `/api/admin/beneficiaries/enrollments/${enrollmentId}/assessments`, assessment),

  // NotificationController (admin)
  notifications: () => request('GET', '/api/notifications'),
  setChannel: (channel) => request('PUT', '/api/notifications/channel', { channel }),
}

export const egp = (n) =>
  n.toLocaleString('en-EG', { minimumFractionDigits: 0, maximumFractionDigits: 2 }) + ' EGP'
