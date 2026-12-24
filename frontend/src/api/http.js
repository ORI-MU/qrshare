import axios from 'axios'

export const API_BASE = (import.meta.env.VITE_API_BASE || '/api').replace(/\/+$/, '')
export const ASSET_BASE = API_BASE.replace(/\/api$/, '')

const http = axios.create({ baseURL: API_BASE, timeout: 25000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('qr_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

http.interceptors.response.use(
  (res) => res.data,
  (err) => {
    const status = err.response?.status
    const data = err.response?.data
    let msg = data?.message || data?.error
    if (Array.isArray(data?.errors) && data.errors.length) msg = data.errors[0]
    if (!msg) {
      if (err.code === 'ECONNABORTED') msg = '请求超时，请稍后再试'
      else if (!err.response) msg = '无法连接到服务，请检查后端是否已启动'
      else if (status >= 500) msg = '服务暂时不可用，请稍后再试'
      else msg = '操作失败，请稍后再试'
    }
    const url = err.config?.url || ''
    if (status === 401 && !url.includes('/auth/login') && !url.includes('/auth/register')) {
      localStorage.removeItem('qr_token')
      window.dispatchEvent(new Event('auth-expired'))
    }
    const e = new Error(msg)
    e.status = status
    e.data = data
    return Promise.reject(e)
  }
)

export default http
