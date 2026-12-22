const defaultBase = import.meta.env.DEV ? 'http://localhost:8081/api/v1' : '/api/v1'
const base = (import.meta.env.VITE_API_BASE_URL || defaultBase).replace(/\/$/, '')
const apiOrigin = /^https?:\/\//i.test(base) ? new URL(base).origin : ''

export function resolveMediaUrl(url) {
  const raw = String(url || '').trim()
  if (!raw) return ''
  if (raw.startsWith('/') && !raw.startsWith('//') && apiOrigin) {
    return apiOrigin + raw
  }
  return raw
}

export async function api(path, { method = 'GET', body, token } = {}) {
  const headers = {}
  const multipart = body instanceof FormData
  if (body !== undefined && !multipart) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(base + path, {
      method, headers, credentials: 'include',
      body: body === undefined || multipart ? body : JSON.stringify(body),
    })
  } catch {
    throw new Error('서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.')
  }

  if (response.status === 204) return null
  if (response.status === 202 && !response.headers.get('content-type')?.includes('json')) return null
  const payload = await response.json().catch(() => null)
  if (!response.ok || payload?.success !== true) {
    throw Object.assign(new Error(payload?.message || '요청을 처리하지 못했습니다.'), {
      status: response.status,
      code: payload?.code,
    })
  }
  return payload.data
}
