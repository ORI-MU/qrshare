import { defineStore } from 'pinia'
import { groupApi } from '../api'

export const useGroupStore = defineStore('group', {
  state: () => ({
    groups: [],
    currentGroupId: Number(localStorage.getItem('qr_current_group_id')) || null,
    loading: false,
    loaded: false
  }),
  getters: {
    currentGroup: (s) => s.groups.find((g) => g.id === s.currentGroupId) || null
  },
  actions: {
    async fetchGroups(force = false) {
      if (this.loaded && !force) return this.groups
      this.loading = true
      try {
        const list = await groupApi.list()
        this.groups = Array.isArray(list) ? list : []
        if (!this.groups.some((g) => g.id === this.currentGroupId)) {
          this.setCurrentGroup(this.groups[0]?.id ?? null)
        }
        this.loaded = true
        return this.groups
      } finally { this.loading = false }
    },
    async refresh() { return this.fetchGroups(true) },
    setCurrentGroup(id) {
      this.currentGroupId = id ? Number(id) : null
      if (this.currentGroupId) localStorage.setItem('qr_current_group_id', String(this.currentGroupId))
      else localStorage.removeItem('qr_current_group_id')
    },
    upsertGroup(g) {
      if (!g) return
      const i = this.groups.findIndex((x) => x.id === g.id)
      if (i >= 0) this.groups[i] = { ...this.groups[i], ...g }
      else this.groups.unshift(g)
    },
    async createGroup(payload) {
      const g = await groupApi.create(payload)
      this.upsertGroup(g); this.setCurrentGroup(g.id); return g
    },
    async joinGroup(code) {
      const g = await groupApi.join({ code })
      await this.refresh(); this.setCurrentGroup(g.id); return g
    },
    reset() { this.groups = []; this.currentGroupId = null; this.loaded = false; this.loading = false }
  }
})
