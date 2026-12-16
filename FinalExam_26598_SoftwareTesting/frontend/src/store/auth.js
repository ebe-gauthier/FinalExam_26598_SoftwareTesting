import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '../api/index.js'

function load(key) {
  try { return JSON.parse(localStorage.getItem(key) || 'null') } catch { return null }
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref(load('user'))
  const token = ref((() => { try { return localStorage.getItem('token') } catch { return null } })())

  const isLoggedIn = computed(() => !!token.value && !!user.value)
  const role = computed(() => user.value?.role || null)
  const isAdmin = computed(() => role.value === 'ADMIN')
  const isOrganizer = computed(() => role.value === 'ORGANIZER')
  const isStaff = computed(() => role.value === 'STAFF')

  function setSession(data) {
    token.value = data.token
    user.value = data.user
    localStorage.setItem('token', data.token)
    localStorage.setItem('user', JSON.stringify(data.user))
  }

  async function login(identifier, password, captchaToken) {
    const res = await authApi.login({ identifier, password, captchaToken })
    setSession(res.data)
    return res.data.user
  }

  async function social(provider, email, name) {
    const res = await authApi.social({ provider, providerToken: 'mock', email, name })
    setSession(res.data)
    return res.data.user
  }

  async function refresh() {
    const res = await authApi.me()
    user.value = res.data
    localStorage.setItem('user', JSON.stringify(res.data))
  }

  function updateUser(u) {
    user.value = u
    localStorage.setItem('user', JSON.stringify(u))
  }

  function logout() {
    user.value = null
    token.value = null
    localStorage.removeItem('user')
    localStorage.removeItem('token')
  }

  /** Where each role lands after login (SRS 4.1.2). */
  function homePath() {
    return { ADMIN: '/admin', ORGANIZER: '/organizer', STAFF: '/scanner' }[role.value] || '/tickets'
  }

  return { user, token, isLoggedIn, role, isAdmin, isOrganizer, isStaff, login, social, refresh, updateUser, logout, homePath, setSession }
})
