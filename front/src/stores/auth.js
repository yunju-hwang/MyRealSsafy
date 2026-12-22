import { ref } from 'vue'
import { defineStore } from 'pinia'
import { api, resolveMediaUrl } from '../api'

const previewSessionKey = 'tripbit.dev-admin-session'
function previewAccount(loginId) {
  switch (loginId) {
    case '1': // Restore tabs that signed in before the preview supported two accounts.
    case 'admin':
      return { memberId: 0, loginId: 'admin', nickname: '개발용 관리자', role: 'ADMIN' }
    case 'user':
      return { memberId: -1, loginId: 'user', nickname: '개발용 일반 회원', role: 'USER' }
    default:
      return null
  }
}

function previewLoginEnabled() {
  return import.meta.env.DEV && ['localhost', '127.0.0.1', '[::1]'].includes(window.location.hostname)
}

export const useAuth = defineStore('auth', () => {
  const token = ref('')
  const member = ref(null)
  const error = ref('')
  let refreshRequest
  let restoreRequest
  let previewSession = false

  function clear() {
    if (previewSession) sessionStorage.removeItem(previewSessionKey)
    previewSession = false
    token.value = ''
    member.value = null
  }

  function startPreviewSession(account) {
    sessionStorage.setItem(previewSessionKey, account.loginId)
    previewSession = true
    token.value = ''
    member.value = {
      ...account,
      email: account.loginId + '@example.test',
      emailVerified: true,
      profileImageUrl: null,
    }
    error.value = ''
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
    if (import.meta.env.DEV && previewSession) {
      if (path === '/members/me' && (!options?.method || options.method === 'GET')) return { ...member.value }
      throw new Error('이 기능은 서버 계정으로 로그인하면 사용할 수 있어요.')
    }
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
    if (previewLoginEnabled()) {
      const account = previewAccount(sessionStorage.getItem(previewSessionKey))
      if (account) {
        startPreviewSession(account)
        return Promise.resolve()
      }
    }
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
    if (previewLoginEnabled() && (body.loginId === 'user' || body.loginId === 'admin')) {
      const account = previewAccount(body.loginId)
      if (body.password === account.loginId) {
        startPreviewSession(account)
        return
      }
    }
    const data = await api('/auth/login', { method: 'POST', body })
    clear()
    error.value = ''
    token.value = data.accessToken
    member.value = data.member
  }

  async function logout() {
    if (!previewSession) await request('/auth/logout', { method: 'POST' })
    clear()
  }

  async function fetchBlob(url) {
    const resolved = resolveMediaUrl(url)
    if (!resolved) return null
    if (refreshRequest) await refreshRequest
    const attempt = async () => {
      const headers = token.value ? { Authorization: `Bearer ${token.value}` } : {}
      return fetch(resolved, { headers, credentials: 'include' })
    }
    let res = await attempt()
    if (res.status === 401 && member.value && !previewSession) {
      try {
        await refresh()
        res = await attempt()
      } catch {
        return null
      }
    }
    if (!res.ok) return null
    return res.blob()
  }

  return { member, error, clear, login, logout, request, restore, fetchBlob }
})

