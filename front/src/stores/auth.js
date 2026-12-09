import { ref } from 'vue'
import { defineStore } from 'pinia'
import { api } from '../api'

export const useAuth = defineStore('auth', () => {
  const token = ref('')
  const member = ref(null)
  const error = ref('')
  let refreshRequest
  let restoreRequest

  function clear() {
    token.value = ''
    member.value = null
  }

  function refresh() {
    refreshRequest ??= api('/auth/refresh', { method: 'POST' })
      .then(data => { token.value = data.accessToken })
      .catch(cause => {
        if (cause.status === 401) clear()
        throw cause
      })
      .finally(() => { refreshRequest = null })
    return refreshRequest
  }

  async function request(path, options) {
    if (refreshRequest) await refreshRequest
    const attemptedToken = token.value
    try {
      return await api(path, { ...options, token: attemptedToken })
    } catch (cause) {
      if (cause.status !== 401) throw cause
      if (cause.code === 'SESSION_REVOKED') clear()
      if (cause.code !== 'TOKEN_EXPIRED') throw cause
      if (attemptedToken === token.value) await refresh()
      return api(path, { ...options, token: token.value })
    }
  }

  function restore() {
    error.value = ''
    restoreRequest ??= refresh()
      .then(() => request('/members/me'))
      .then(data => { member.value = data })
      .catch(cause => {
        clear()
        if (cause.status !== 401) error.value = cause.message
      })
      .finally(() => { restoreRequest = null })
    return restoreRequest
  }

  async function login(body) {
    if (restoreRequest) await restoreRequest
    const data = await api('/auth/login', { method: 'POST', body })
    error.value = ''
    token.value = data.accessToken
    member.value = data.member
  }

  async function logout() {
    await request('/auth/logout', { method: 'POST' })
    clear()
  }

  return { member, error, clear, login, logout, request, restore }
})

