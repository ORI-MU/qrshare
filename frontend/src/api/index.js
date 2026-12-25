import http, { API_BASE } from './http'

export const authApi = {
  register: (data) => http.post('/auth/register', data),
  login: (data) => http.post('/auth/login', data),
  me: () => http.get('/auth/me'),
  updateProfile: (data) => http.put('/auth/me', data),
  logout: () => http.post('/auth/logout')
}

export const groupApi = {
  list: () => http.get('/groups'),
  create: (data) => http.post('/groups', data),
  detail: (id) => http.get(`/groups/${id}`),
  update: (id, data) => http.put(`/groups/${id}`, data),
  remove: (id) => http.delete(`/groups/${id}`),
  join: (data) => http.post('/groups/join', data),
  removeMember: (groupId, userId) => http.delete(`/groups/${groupId}/members/${userId}`)
}

export const qrApi = {
  list: (params) => http.get('/qrcodes', { params }),
  get: (id) => http.get(`/qrcodes/${id}`),
  create: (data) => http.post('/qrcodes', data),
  update: (id, data) => http.put(`/qrcodes/${id}`, data),
  remove: (id) => http.delete(`/qrcodes/${id}`),
  stats: (params) => http.get('/stats', { params }),
  uploadImage: (file) => {
    const fd = new FormData()
    fd.append('file', file)
    return http.post('/files/images', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  }
}

export const publicApi = {
  share: (token) => http.get(`/public/share/${token}`),
  scan: (token) => http.post(`/public/share/${token}/scan`),
  qrImageUrl: (token, size = 720) => `${API_BASE}/public/qr/${token}/image?size=${size}`
}

export const TYPE_META = {
  INVITE: { label: '群组邀请', cls: 'invite' },
  LINK: { label: '链接', cls: 'link' },
  TEXT: { label: '文本', cls: 'text' },
  IMAGE: { label: '图片', cls: 'image' }
}

export function typeMeta(type) {
  return TYPE_META[type] || { label: '二维码', cls: 'link' }
}
