import { defineStore } from 'pinia'

export const useThemeStore = defineStore('theme', {
  state: () => ({ mode: localStorage.getItem('qr_theme') || 'dark' }),
  actions: {
    apply(mode) {
      this.mode = mode === 'light' ? 'light' : 'dark'
      localStorage.setItem('qr_theme', this.mode)
      document.documentElement.dataset.theme = this.mode
    },
    toggle() { this.apply(this.mode === 'dark' ? 'light' : 'dark') }
  }
})
