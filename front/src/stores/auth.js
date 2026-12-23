import { ref } from 'vue'
import { defineStore } from 'pinia'
import { api, resolveMediaUrl } from '../api'
import { handleDevAdminMockRequest } from '../devAdminMock'

const previewSessionKey = 'tripbit.dev-admin-session'
const previewAccounts = {
  '1': { memberId: 0, loginId: 'admin', password: 'admin', nickname: '개발용 관리자', role: 'ADMIN' },
  admin: { memberId: 0, loginId: 'admin', password: 'admin', nickname: '개발용 관리자', role: 'ADMIN' },
  tripadmin: { memberId: 0, loginId: 'tripadmin', password: 'tripadmin1234', nickname: '프론트 관리자', role: 'ADMIN' },
  user: { memberId: -1, loginId: 'user', password: 'user', nickname: '개발용 일반 회원', role: 'USER' },
}

function previewAccount(loginId) {
  const entry = previewAccounts[loginId]
  if (!entry) return null
  const { password: _, ...account } = entry
  return account
}

function previewLoginEnabled() {
  return import.meta.env.DEV && ['localhost', '127.0.0.1', '[::1]'].includes(window.location.hostname)
}

export const useAuth = defineStore('auth', () => {
  const token = ref('')
  const member = ref(null)
  const error = ref('')
  const isPreviewSession = ref(false)
  let refreshRequest
  let restoreRequest

  function clear() {
    if (isPreviewSession.value) sessionStorage.removeItem(previewSessionKey)
    isPreviewSession.value = false
    token.value = ''
    member.value = null
  }

  function startPreviewSession(account) {
    sessionStorage.setItem(previewSessionKey, account.loginId)
    isPreviewSession.value = true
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
    if (import.meta.env.DEV && isPreviewSession.value) {
      if (member.value?.role === 'ADMIN') {
        const mocked = handleDevAdminMockRequest(path, options, member.value)
        if (mocked !== undefined) return mocked
      }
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
    const previewEntry = previewLoginEnabled() ? previewAccounts[body.loginId] : null
    if (previewEntry && body.password === previewEntry.password) {
      const { password: _, ...account } = previewEntry
      startPreviewSession(account)
      return
    }
    const data = await api('/auth/login', { method: 'POST', body })
    clear()
    error.value = ''
    token.value = data.accessToken
    member.value = data.member
  }

  async function logout() {
    if (!isPreviewSession.value) await request('/auth/logout', { method: 'POST' })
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
    if (res.status === 401 && member.value && !isPreviewSession.value) {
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

  return { member, error, isPreviewSession, clear, login, logout, request, restore, fetchBlob }
})

