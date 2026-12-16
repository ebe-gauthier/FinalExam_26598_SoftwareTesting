import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' }
})

// Attach the JWT to every request
api.interceptors.request.use((config) => {
  try {
    const token = localStorage.getItem('token')
    if (token) config.headers.Authorization = `Bearer ${token}`
  } catch { /* storage unavailable */ }
  return config
})

// Expired / invalid session: clear it and go to login
api.interceptors.response.use(
  (r) => r,
  (err) => {
    const url = err.config?.url || ''
    if (err.response?.status === 401 && !url.includes('/auth/')) {
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      if (!location.pathname.startsWith('/login')) location.href = '/login?expired=1'
    }
    return Promise.reject(err)
  }
)

/** Standard error text from the API's {error, fieldErrors} format. */
export function errMsg(e, fallback = 'Something went wrong. Please try again.') {
  return e?.response?.data?.error || fallback
}
export function fieldErrors(e) {
  return e?.response?.data?.fieldErrors || {}
}

export const authApi = {
  register: (d) => api.post('/auth/register', d),
  login: (d) => api.post('/auth/login', d),
  social: (d) => api.post('/auth/social', d),
  verifyEmail: (token) => api.get('/auth/verify-email', { params: { token } }),
  verifyOtp: (d) => api.post('/auth/verify-otp', d),
  forgot: (d) => api.post('/auth/forgot-password', d),
  reset: (d) => api.post('/auth/reset-password', d),
  me: () => api.get('/auth/me')
}

export const userApi = {
  update: (d) => api.put('/users/me', d),
  remove: () => api.delete('/users/me'),
  notifications: () => api.get('/users/me/notifications'),
  rates: () => api.get('/config/rates')
}

export const eventApi = {
  search: (params) => api.get('/events', { params }),
  get: (id) => api.get(`/events/${id}`),
  types: (id) => api.get(`/events/${id}/ticket-types`),
  mine: () => api.get('/events/mine'),
  create: (d) => api.post('/events', d),
  update: (id, d) => api.put(`/events/${id}`, d),
  publish: (id) => api.post(`/events/${id}/publish`),
  unpublish: (id) => api.post(`/events/${id}/unpublish`),
  cancel: (id) => api.post(`/events/${id}/cancel`),
  announce: (id, d) => api.post(`/events/${id}/announcements`, d),
  addType: (id, d) => api.post(`/events/${id}/ticket-types`, d),
  updateType: (id, tid, d) => api.put(`/events/${id}/ticket-types/${tid}`, d),
  deleteType: (id, tid) => api.delete(`/events/${id}/ticket-types/${tid}`),
  report: (id) => api.get(`/events/${id}/report`),
  exportFile: (id, format) => api.get(`/events/${id}/export`, { params: { format }, responseType: 'blob' }),
  joinWaitlist: (id) => api.post(`/events/${id}/waitlist`)
}

export const promoApi = {
  list: () => api.get('/promos'),
  create: (d) => api.post('/promos', d),
  remove: (id) => api.delete(`/promos/${id}`)
}

export const checkoutApi = {
  quote: (d) => api.post('/cart/quote', d),
  reserve: (lines) => api.post('/checkout/reserve', { lines }),
  release: (id) => api.delete(`/checkout/reservations/${id}`),
  pay: (d) => api.post('/checkout', d)
}

export const orderApi = {
  mine: () => api.get('/orders'),
  refund: (id) => api.post(`/orders/${id}/refund`),
  rotate: (ticketId) => api.post(`/tickets/${ticketId}/rotate`),
  pdf: (ticketId) => api.get(`/tickets/${ticketId}/pdf`, { responseType: 'blob' }),
  wallet: (ticketId, platform) => api.get(`/tickets/${ticketId}/wallet`, { params: { platform } })
}

export const checkInApi = {
  scan: (payload, eventId) => api.post('/checkin/scan', { payload, eventId }),
  manual: (d) => api.post('/checkin/manual', d),
  manifest: (eventId) => api.get(`/checkin/manifest/${eventId}`),
  sync: (eventId, scans) => api.post('/checkin/sync', { eventId, scans })
}

export const financeApi = {
  payouts: () => api.get('/organizer/payouts'),
  transactions: () => api.get('/organizer/transactions'),
  statement: (format) => api.get('/organizer/statement', { params: { format }, responseType: 'blob' })
}

export const adminApi = {
  users: () => api.get('/admin/users'),
  createUser: (d) => api.post('/admin/users', d),
  suspend: (id) => api.post(`/admin/users/${id}/suspend`),
  activate: (id) => api.post(`/admin/users/${id}/activate`),
  verifyOrganizer: (id) => api.post(`/admin/users/${id}/verify-organizer`),
  setRole: (id, role) => api.post(`/admin/users/${id}/role`, { role }),
  deleteUser: (id) => api.delete(`/admin/users/${id}`),
  events: () => api.get('/admin/events'),
  suspendEvent: (id) => api.post(`/admin/events/${id}/suspend`),
  unsuspendEvent: (id) => api.post(`/admin/events/${id}/unsuspend`),
  analytics: () => api.get('/admin/analytics'),
  auditLogs: () => api.get('/admin/audit-logs'),
  runPayouts: () => api.post('/admin/payouts/run')
}

/** Save a blob response as a file download. */
export function downloadBlob(res, filename) {
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

export default api
