import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App.vue'
import router from '../router'
import { demoRewardsKey, landmarks, visitRewardsKey } from '../visitDemo'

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
    expect(app.findAll('.os-desktop__icons .os-desk-icon')).toHaveLength(8)
    expect(app.get('.os-desktop__icons a[href="/planner"]').exists()).toBe(true)
    expect(app.get('.os-desktop__icons a[href="/collection"]').exists()).toBe(true)
    expect(app.find('.os-desktop__icons a[href="/island"]').exists()).toBe(false)
    expect(app.findAll('.portal-nav a').map(link => [link.text(), link.attributes('href')])).toEqual([
      ['홈', '/'],
      ['관광지 탐색', '/explore'],
      ['여행 유형 테스트', '/travel-test'],
      ['AI 여행 플래너', '/planner'],
      ['커뮤니티', '/community'],
      ['My desktop', '/desktop'],
    ])
    expect(app.find('.portal-nav a[href="/trips"]').exists()).toBe(false)
    expect(app.get('.site-header .account').attributes('href')).toBe('/login')
    expect(app.find('aside a[aria-label="마이페이지"]').exists()).toBe(false)
    expect(app.find('aside a[href="/admin"]').exists()).toBe(false)
    await app.get('.portal-search input').setValue('제주')
    await app.get('form.portal-search').trigger('submit')
    await flushPromises()
    expect(router.currentRoute.value.query.keyword).toBe('제주')
    expect(app.get('.portal-nav a[href="/planner"]').text()).toContain('AI 여행 플래너')
    await router.push('/desktop')
    expect(app.findAll('.desktop-folder').map(folder => [folder.text(), folder.attributes('href')])).toEqual([
      ['내 여행', '/trips?server=1'],
      ['여행 일기', '/records'],
      ['수집한 랜드마크', '/collection'],
    ])
    await app.get('.desktop-folder[href="/trips?server=1"]').trigger('click')
    await flushPromises()
    expect(app.text()).toContain('로그인하고 일정 보기')
    await app.get('a[href="/trips?view=folders"]').trigger('click')
    await flushPromises()
    expect(app.get('.journey-folder-toggle').attributes('aria-expanded')).toBe('true')
    expect(app.findAll('.journey-subfolders .journey-subfolder')).toHaveLength(4)
    const previousRewards = localStorage.getItem(visitRewardsKey)
    const previousDemo = localStorage.getItem(demoRewardsKey)
    const originalLocation = Object.getOwnPropertyDescriptor(navigator, 'geolocation')
    const { latitude, longitude } = landmarks.find(item => item.id === 'namsan').visit
    const getCurrentPosition = vi.fn()
      .mockImplementationOnce(success => success({ coords: { latitude: 0, longitude: 0, accuracy: 10 } }))
      .mockImplementationOnce(success => success({ coords: { latitude, longitude, accuracy: 10 } }))
    Object.defineProperty(navigator, 'geolocation', { configurable: true, value: { getCurrentPosition } })
    try {
      localStorage.setItem(visitRewardsKey, JSON.stringify(['hallasan']))
      localStorage.removeItem(demoRewardsKey)
      await router.push('/collection')
      expect(app.get('.portal-nav a[href="/desktop"]').classes()).toContain('retro-accent')
      expect(app.find('.landmark-hub').exists()).toBe(false)
      expect(app.findAll('button.clay-collection-slot')).toHaveLength(18)
      expect(app.findAll('.clay-collection-slot.is-empty')).toHaveLength(7)
      expect(app.get('[aria-label*="정부세종청사"]').exists()).toBe(true)
      expect(app.get('[aria-label="G3–H4 · 한라산 · 수집 완료"]').classes()).not.toContain('is-locked')
      expect(app.get('.clay-collection-count').text()).toContain('1 / 18')
      await app.get('[aria-label="A1–B2 · 남산 서울타워 · 미수집"]').trigger('click')
      expect(app.get('.clay-collection-details').text()).toContain('남산 서울타워')
      await app.get('.clay-collection-action').trigger('click')
      expect(app.get('.clay-collection-details [role="status"]').text()).toContain('인증 범위까지')
      expect(JSON.parse(localStorage.getItem(visitRewardsKey))).toEqual(['hallasan'])
      await app.get('.clay-collection-action').trigger('click')
      expect(JSON.parse(localStorage.getItem(visitRewardsKey))).toEqual(['hallasan', 'namsan'])
      await app.get('.clay-collection-demo').trigger('click')
      expect(app.get('.clay-collection-action').text()).toBe('체험 수집')
      await app.get('.clay-collection-action').trigger('click')
      expect(JSON.parse(localStorage.getItem(demoRewardsKey))).toEqual(['namsan'])
      expect(JSON.parse(localStorage.getItem(visitRewardsKey))).toEqual(['hallasan', 'namsan'])
      expect(getCurrentPosition).toHaveBeenCalledTimes(2)
      await router.push('/desktop')
      await router.push('/collection')
      await app.get('.clay-collection-demo').trigger('click')
      expect(app.get('.clay-collection-count').text()).toContain('1 / 18')
      const mapLink = app.get('.clay-collection-map-link')
      expect(mapLink.attributes('href')).toBe('/collection?view=map')
      expect(mapLink.find('button').exists()).toBe(false)
      await mapLink.trigger('click')
      await flushPromises()
      expect(router.currentRoute.value.path).toBe('/collection')
      expect(app.get('.hub-main-grid').classes()).toContain('is-disc-rotor')
      expect(app.get('.hub-collection-return').attributes('href')).toBe('/collection')
      expect(app.find('.portal-nav a[href="/island"]').exists()).toBe(false)
    } finally {
      if (previousRewards === null) localStorage.removeItem(visitRewardsKey)
      else localStorage.setItem(visitRewardsKey, previousRewards)
      if (previousDemo === null) localStorage.removeItem(demoRewardsKey)
      else localStorage.setItem(demoRewardsKey, previousDemo)
      if (originalLocation) Object.defineProperty(navigator, 'geolocation', originalLocation)
      else delete navigator.geolocation
      app.unmount()
    }
  })

  it('loads the account with the bearer token returned by login', async () => {
    const member = { memberId: 7, nickname: '새싹', email: 'test@example.com', loginId: 'traveler', role: 'USER' }
    const send = vi.fn(async url => {
      if (url.endsWith('/auth/refresh')) return response({ code: 'UNAUTHORIZED' }, 401)
      if (url.endsWith('/auth/login')) return response({ accessToken: 'test-access', member })
      if (url.endsWith('/members/me')) return response(member)
      if (url.includes('/posts?')) return response({ content: [{ postId: 12, title: '부산 여행', boardType: 'QNA', nickname: '새싹' }], totalPages: 1 })
      if (url.endsWith('/posts/12')) return response({ post: { postId: 12, memberId: 7, title: '부산 여행', content: '여행 질문', boardType: 'QNA' }, imageUrls: [], likes: { liked: false, likeCount: 0 } })
      if (url.includes('/posts/12/comments?')) return response({ content: [], totalPages: 0 })
      if (url.includes('/plans?page=')) return response({
        content: [{ planId: 43, title: '서버에 저장한 부산 여행', startDate: '2027-01-01', endDate: '2027-01-02' }],
        hasNext: false,
      })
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
    expect(router.currentRoute.value.path).toBe('/')
    expect(app.get('.site-account-menu summary').text()).toContain(member.nickname)
    await router.push('/account')
    await flushPromises()
    expect(app.text()).toContain(member.email)
    expect(app.find('aside a[aria-label="마이페이지"]').exists()).toBe(false)
    expect(app.get('.site-account-links a[href="/account"]').text()).toBe('마이페이지')
    expect(app.find('.site-account-links a[href="/admin"]').exists()).toBe(false)
    expect(send).toHaveBeenCalledWith(expect.stringMatching(/\/members\/me$/), expect.objectContaining({
      headers: { Authorization: 'Bearer test-access' },
      credentials: 'include',
    }))
    await router.push('/community')
    await flushPromises()
    await app.get('.console-dispatch').trigger('click')
    expect(app.find('.tripbit-admin-link').exists()).toBe(false)
    expect(app.find('[aria-label="게시글 관리"]').exists()).toBe(false)
    await router.push('/desktop')
    await app.get('.desktop-folder[href="/trips?server=1"]').trigger('click')
    await flushPromises()
    expect(app.get('a[href="/trips?planId=43"]').text()).toBe('서버에 저장한 부산 여행')
    expect(send).toHaveBeenCalledWith(expect.stringMatching(/\/plans\?page=0$/), expect.objectContaining({
      headers: { Authorization: 'Bearer test-access' },
    }))
    app.unmount()
  })

  it('opens a not-found page and keeps the development admin preview outside navigation', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    await router.push('/missing-page')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    expect(app.get('main h1').text()).toBe('페이지를 찾을 수 없어요')
    expect(router.resolve('/admin').name).toBe('admin')
    expect(app.find('.tripbit-admin-link').exists()).toBe(false)
    expect(app.find('aside a[href="/admin"]').exists()).toBe(false)
    app.unmount()
  })

  it('keeps normal navigation and lets an admin manage posts in the community', async () => {
    const member = { memberId: 8, nickname: '관리자', role: 'ADMIN' }
    const post = { postId: 9, title: '관리 테스트', content: '테스트 글', boardType: 'QNA', status: 'ACTIVE' }
    const send = vi.fn(async (url, options) => {
      if (url.endsWith('/auth/refresh')) return response({ accessToken: 'test-access' })
      if (url.endsWith('/admin/posts/9/status')) {
        expect(options.method).toBe('PATCH')
        post.status = JSON.parse(options.body).status
        return new Response(null, { status: 204 })
      }
      if (url.includes('/posts?')) return response({ content: [{ ...post }], totalPages: 1 })
      return response(member)
    })
    vi.stubGlobal('fetch', send)
    await router.push('/')
    const app = mount(App, { global: { plugins: [createPinia(), router] } })
    try {
      await flushPromises()
      expect(app.get('.tripbit-admin-link + .portal-search').exists()).toBe(true)
      expect(app.get('.portal-nav a[href="/community"]').exists()).toBe(true)
      await router.push('/admin')
      await vi.dynamicImportSettled()
      expect(app.get('main h1').text()).toBe('관리자 대시보드')
      expect(app.text()).not.toContain('게시글 관리')
      await router.push('/community')
      await flushPromises()
      await app.findAll('button').find(button => button.text() === '게시글 관리').trigger('click')
      await flushPromises()
      const moderation = app.get('[aria-label="게시글 관리"]')
      await moderation.get('button').trigger('click')
      await flushPromises()
      expect(post.status).toBe('HIDDEN')
      await app.get('[aria-label="게시글 관리"] button').trigger('click')
      await flushPromises()
      expect(post.status).toBe('ACTIVE')
    } finally {
      app.unmount()
    }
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
