import { getIdToken } from './auth/authService'

const BASE = '/api'

async function request(path, options = {}) {
  const token = await getIdToken()
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers['Authorization'] = `Bearer ${token}`

  const res = await fetch(`${BASE}${path}`, { headers, ...options })
  if (!res.ok) {
    let msg = `${res.status} ${res.statusText}`
    try {
      const body = await res.json()
      if (body.message) msg = body.message
    } catch {}
    throw new Error(msg)
  }
  if (res.status === 204) return null
  return res.json()
}

function buildQuery(params) {
  const q = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') q.set(k, v)
  })
  const str = q.toString()
  return str ? `?${str}` : ''
}

export const goodsApi = {
  getAll: (params = {}) => request(`/goods${buildQuery(params)}`),
  getById: (id) => request(`/goods/${id}`),
  create: (goods) => request('/goods', { method: 'POST', body: JSON.stringify(goods) }),
  update: (id, goods) => request(`/goods/${id}`, { method: 'PUT', body: JSON.stringify(goods) }),
  delete: (id) => request(`/goods/${id}`, { method: 'DELETE' }),
  sell: (id, amount) => request(`/goods/${id}/sell/${amount}`, { method: 'PUT' }),
  getEvents: (landownerId) => request(`/goods/events/${landownerId}`),
}

export const marketplaceApi = {
  getAll: (params = {}) => request(`/marketplace/market${buildQuery(params)}`),
  getByType: (type) => request(`/marketplace/market/${type}`),
}

export const cartApi = {
  get: (customerId) => request(`/order/cart/${customerId}`),
  add: (item) => request('/order/cart', { method: 'POST', body: JSON.stringify(item) }),
  updateQuantity: (id, quantity) => request(`/order/cart/${id}?quantity=${quantity}`, { method: 'PATCH' }),
  remove: (id) => request(`/order/cart/${id}`, { method: 'DELETE' }),
  clear: (customerId) => request(`/order/cart/clear/${customerId}`, { method: 'DELETE' }),
}

export const orderApi = {
  getAll: (params = {}) => request(`/order/orders${buildQuery(params)}`),
  getById: (id) => request(`/order/orders/${id}`),
  getBySeller: (sellerId, params = {}) => request(`/order/orders/seller/${sellerId}${buildQuery(params)}`),
  create: (order) => request('/order/orders', { method: 'POST', body: JSON.stringify(order) }),
  cancel: (id) => request(`/order/orders/${id}/cancel`, { method: 'PATCH' }),
  updateStatus: (id, status) => request(`/order/orders/${id}/status?status=${status}`, { method: 'PATCH' }),
}

export const adminApi = {
  getUsers: () => request('/order/admin/users'),
  getEventsByDate: (date) => request(`/goods/events?date=${date}`),
}
