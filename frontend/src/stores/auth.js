import { defineStore } from 'pinia'
import { authApi } from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({ token: localStorage.getItem('qr_token') || '', user: null, booted: false }),
  getters: {
    isLoggedIn: (s) => !!s.token,
    isAdmin: (s) => s.user?.role === 'ADMIN',
    displayName: (s) => s.user?.displayName || s.user?.username || '用户'
  },
  actions: {
    applySession(res) {
      if (res?.token) { this.token = res.token; localStorage.setItem('qr_token', res.token) }
      if (res?.user) this.user = res.user
    },
    async login(form) { const res = await authApi.login(form); this.applySession(res); this.booted = true; return res.user },
    async register(form) { const res = await authApi.register(form); this.applySession(res); this.booted = true; return res.user },
    async fetchMe() {
      if (!this.token) { this.user = null; this.booted = true; return null }
      try { const u = await authApi.me(); this.user = u; this.booted = true; return u }
      catch (e) { if (e.status === 401 || e.status === 403) this.clearAuth(); this.booted = true; return null }
    },
    async updateProfile(form) { const u = await authApi.updateProfile(form); this.user = u; return u },
    async logout() { try { if (this.token) await authApi.logout() } catch (e) { /* token may already be gone */ } this.clearAuth() },
    clearAuth() { this.token = ''; this.user = null; localStorage.removeItem('qr_token') }
  }
})
