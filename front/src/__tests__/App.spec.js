import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App.vue'
import router from '../router'

const response = (data, status = 200) => new Response(
  status < 400 ? JSON.stringify({ success: true, data }) : JSON.stringify(data),
  { status },
)

beforeEach(() => vi.stubGlobal('scrollTo', vi.fn()))
afterEach(() => vi.unstubAllGlobals())

describe('My Real SSAFY', () => {
  it('opens a shared course from a URL without exposing-trip dates', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    const course = { title: '제주의 하루', region: '제주', days: [['성산일출봉']] }
    const href = router.resolve({ path: '/trips', hash: '#course=' + encodeURIComponent(JSON.stringify(course)) }).href
    await router.push(href)
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    try {
      expect(app.text()).toContain('공유받은 일정 · 제주의 하루')
      expect(app.text()).toContain('내 일정으로 가져와 편집')
    } finally {
      app.unmount()
    }
  })

  it('renders the prototype home and navigation', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    await router.push('/')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    expect(app.get('h1').text()).toContain('TRIPBIT')
    expect(app.find('.tripbit-home-drawer').exists()).toBe(false)
    expect(app.findAll('.orbital-station')).toHaveLength(5)
    expect(app.get('.station-rocket').attributes('href')).toBe('/planner')
    expect(app.get('.station-dome').attributes('href')).toBe('/island')
    expect(app.get('.portal-nav a[href="/trips"]').text()).toContain('내 여행')
    expect(app.get('.site-header .account').attributes('href')).toBe('/login')
    expect(app.find('aside a[aria-label="마이페이지"]').exists()).toBe(false)
    expect(app.find('aside a[href="/admin"]').exists()).toBe(false)
    await app.get('.portal-search input').setValue('제주')
    await app.get('form.portal-search').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value.query.keyword).toBe('제주')
    expect(app.get('.portal-nav a[href="/planner"]').text()).toContain('AI 항로 설계소')
    app.unmount()
  })

  it('loads the account with the bearer token returned by login', async () => {
    const member = { memberId: 7, nickname: '새싹', email: 'test@example.com', loginId: 'traveler', role: 'USER' }
    const send = vi.fn(async url => {
      if (url.endsWith('/auth/refresh')) return response({ code: 'UNAUTHORIZED' }, 401)
      if (url.endsWith('/auth/login')) return response({ accessToken: 'test-access', member })
      if (url.endsWith('/members/me')) return response(member)
      throw new Error('Unexpected API request')
    })
    vi.stubGlobal('fetch', send)
    await router.push('/login')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    await app.get('input[autocomplete="username"]').setValue(member.loginId)
    await app.get('input[autocomplete="current-password"]').setValue('local-test-password')
    await app.get('main form').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/account')
    expect(app.text()).toContain(member.email)
    expect(app.find('aside a[aria-label="마이페이지"]').exists()).toBe(false)
    expect(app.get('.site-account-links a[href="/account"]').text()).toBe('마이페이지')
    expect(app.find('.site-account-links a[href="/admin"]').exists()).toBe(false)
    expect(app.get('.site-account-menu summary').text()).toContain(member.nickname)
    expect(send).toHaveBeenCalledWith(expect.stringMatching(/\/members\/me$/), expect.objectContaining({
      headers: { Authorization: 'Bearer test-access' },
      credentials: 'include',
    }))
    app.unmount()
  })

  it('opens a not-found page and keeps the development admin preview outside navigation', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    await router.push('/missing-page')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    expect(app.get('main h1').text()).toBe('페이지를 찾을 수 없어요')
    expect(router.resolve('/admin').name).toBe('admin-preview')
    expect(app.find('aside a[href="/admin"]').exists()).toBe(false)
    app.unmount()
  })

  it('shows the development dashboard in the account menu for an admin', async () => {
    const member = { memberId: 8, nickname: '관리자', role: 'ADMIN' }
    vi.stubGlobal('fetch', vi.fn(async url => response(
      url.endsWith('/auth/refresh') ? { accessToken: 'test-access' } : member,
    )))
    await router.push('/')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    expect(app.get('.site-account-links a[href="/admin"]').text()).toBe('관리자 대시보드')
    expect(app.find('aside a[href="/admin"]').exists()).toBe(false)
    app.unmount()
  })

  it('returns to the internal page requested before signing in', async () => {
    vi.stubGlobal('fetch', vi.fn(async url => {
      if (url.endsWith('/auth/refresh')) return response({ code: 'UNAUTHORIZED' }, 401)
      return response({ accessToken: 'test-access', member: { nickname: '새싹', role: 'USER' } })
    }))
    await router.push({ path: '/login', query: { next: '/explore?keyword=제주' } })
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    await app.get('input[autocomplete="username"]').setValue('traveler')
    await app.get('input[autocomplete="current-password"]').setValue('local-test-password')
    await app.get('main form').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/explore')
    expect(router.currentRoute.value.query.keyword).toBe('제주')
    app.unmount()
  })
})
