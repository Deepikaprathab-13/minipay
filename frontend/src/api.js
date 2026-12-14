// All calls to the backend go through this file.
const TOKEN_KEY = 'minipay_token'
const USER_KEY = 'minipay_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function getStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY))
  } catch {
    return null
  }
}

export function saveSession(auth) {
  localStorage.setItem(TOKEN_KEY, auth.token)
  localStorage.setItem(USER_KEY, JSON.stringify({ name: auth.name, email: auth.email }))
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

async function request(path, { method = 'GET', body, headers: extraHeaders } = {}) {
  const headers = { ...extraHeaders }
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let payload
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  const res = await fetch(`/api${path}`, { method, headers, body: payload })

  if (!res.ok) {
    // Token expired or invalid: log out so the user can sign in again.
    if (res.status === 401 && token) {
      clearSession()
      window.location.href = '/login'
    }
    let message = `Something went wrong (${res.status})`
    try {
      const data = await res.json()
      message = data.message || message
    } catch {
      /* response had no JSON body */
    }
    const error = new Error(message)
    error.status = res.status
    throw error
  }
  return res.status === 204 ? null : res.json()
}

export const api = {
  login: (email, password) => request('/auth/login', { method: 'POST', body: { email, password } }),
  register: (name, email, password) =>
    request('/auth/register', { method: 'POST', body: { name, email, password } }),

  wallet: () => request('/wallet'),
  topUp: (amount, note) => request('/wallet/topup', { method: 'POST', body: { amount, note } }),
  // The Idempotency-Key makes a retried / double-clicked request move money only once.
  transfer: (toEmail, amount, note, idempotencyKey) =>
    request('/wallet/transfer', {
      method: 'POST',
      body: { toEmail, amount, note },
      headers: { 'Idempotency-Key': idempotencyKey },
    }),
  transactions: ({ type = '', page = 0, size = 10 } = {}) => {
    const params = new URLSearchParams({ page, size })
    if (type) params.set('type', type)
    return request(`/wallet/transactions?${params}`)
  },
}
