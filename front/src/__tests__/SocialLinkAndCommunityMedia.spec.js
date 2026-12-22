import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import AccountView from '../AccountView.vue'
import CommunityView from '../CommunityView.vue'
import { useAuth } from '../stores/auth'

const ok = (data, status = 200) => new Response(JSON.stringify({ success: true, data }), {
  status,
  headers: { 'content-type': 'application/json' },
})
const fail = (code, message, status = 400) => new Response(JSON.stringify({ success: false, code, message }), {
  status,
  headers: { 'content-type': 'application/json' },
})

afterEach(() => {
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

describe('네이버 소셜 계정 연결', () => {
  it('checks social connections, authorizes NAVER link, and confirms link on return', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 10, loginId: 'kakao_10', nickname: '카카오유저', email: 'k@example.com', socialProvider: 'KAKAO' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/account', component: { render: () => null } }],
    })
    await router.push('/account')

    const assignSpy = vi.fn()
    const origLocation = window.location
    Object.defineProperty(window, 'location', {
      configurable: true,
      value: { ...origLocation, assign: assignSpy },
    })

    const fetchMock = vi.fn(async (url, options) => {
      if (url.endsWith('/members/me')) return ok(auth.member)
      if (url.endsWith('/auth/social/connections')) return ok({ providers: ['KAKAO'] })
      if (url.endsWith('/auth/social/NAVER/link/authorize')) {
        expect(options.method).toBe('POST')
        return ok({ authorizationUrl: 'https://nid.naver.com/oauth2.0/authorize?state=abc' })
      }
      if (url.endsWith('/auth/social/link')) {
        expect(options.method).toBe('POST')
        expect(options.credentials).toBe('include')
        expect(options.body).toBeUndefined()
        return ok({ providers: ['KAKAO', 'NAVER'] })
      }
      throw new Error('Unexpected request: ' + url)
    })
    vi.stubGlobal('fetch', fetchMock)

    const view = mount(AccountView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      const linkBtn = view.findAll('button').find(b => b.text().includes('네이버 계정 연결'))
      expect(linkBtn).toBeTruthy()
      await linkBtn.trigger('click')
      await flushPromises()
      expect(assignSpy).toHaveBeenCalledWith('https://nid.naver.com/oauth2.0/authorize?state=abc')

      await router.replace('/account?social=link_confirm')
      await flushPromises()
      const confirmBtn = view.findAll('button').find(b => b.text().includes('네이버 계정 연결 확인'))
      expect(confirmBtn).toBeTruthy()
      await confirmBtn.trigger('click')
      await flushPromises()

      expect(router.currentRoute.value.query.social).toBeUndefined()
      expect(view.text()).toContain('네이버 계정을 성공적으로 연결했습니다.')
      expect(view.findAll('button').some(b => b.text().includes('네이버 계정 연결'))).toBe(false)
    } finally {
      view.unmount()
      Object.defineProperty(window, 'location', { configurable: true, value: origLocation })
    }
  })

  it('shows conflict and expired proof errors and lets user restart on INVALID_SOCIAL_LINK_PROOF', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 10, loginId: 'kakao_10', nickname: '카카오유저', email: 'k@example.com', socialProvider: 'KAKAO' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/account', component: { render: () => null } }],
    })
    await router.push('/account?social=link_error&code=SOCIAL_LINK_CONFLICT')

    vi.stubGlobal('fetch', vi.fn(async url => {
      if (url.endsWith('/members/me')) return ok(auth.member)
      if (url.endsWith('/auth/social/connections')) return ok({ providers: ['KAKAO'] })
      if (url.endsWith('/auth/social/link')) return fail('INVALID_SOCIAL_LINK_PROOF', '만료됨', 400)
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(AccountView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      expect(view.text()).toContain('이미 다른 계정에 연결된 네이버 계정')

      await router.replace('/account?social=link_confirm')
      await flushPromises()
      const confirmBtn = view.findAll('button').find(b => b.text().includes('네이버 계정 연결 확인'))
      await confirmBtn.trigger('click')
      await flushPromises()

      expect(router.currentRoute.value.query.social).toBeUndefined()
      expect(view.text()).toContain('네이버 계정 연결 버튼부터 다시 시작해 주세요')
      expect(view.findAll('button').some(b => b.text().includes('네이버 계정 연결'))).toBe(true)
    } finally {
      view.unmount()
    }
  })
})

describe('커뮤니티 첨부 일정 지도 및 사진 업로드', () => {
  it('loads public attached plan map for guests and shows permission message on 403', async () => {
    const pinia = createPinia()
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/community', component: { render: () => null } },
        { path: '/trips', component: { render: () => null } },
        { path: '/login', component: { render: () => null } },
      ],
    })
    await router.push('/community?post=5')

    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.includes('/posts?')) return ok({ content: [], totalPages: 0 })
      if (url.endsWith('/posts/5')) {
        return ok({
          post: {
            postId: 5,
            memberId: 1,
            nickname: '작성자',
            boardType: 'COURSE',
            title: '공개 코스',
            content: '안전 텍스트\n<script>alert(1)</script>\n![악성](javascript:alert(1))\n![정상 사진](https://cdn.example.com/a.jpg)',
            planId: 77,
            viewCount: 3,
          },
          imageUrls: [],
          likes: { liked: false, likeCount: 0 },
        })
      }
      if (url.includes('/posts/5/comments')) return ok({ content: [], totalPages: 0 })
      if (url.endsWith('/plans/77')) {
        expect(options?.headers?.Authorization).toBeUndefined()
        return ok({
          planId: 77,
          title: '제주 공개 일정',
          startDate: '2026-05-01',
          endDate: '2026-05-02',
          days: [{ dayId: 1, dayNumber: 1, items: [{ itemId: 11, attractionId: 101, attractionName: '성산일출봉' }] }],
        })
      }
      if (url.endsWith('/attractions/101')) {
        return ok({ attractionId: 101, name: '성산일출봉', address: '제주', latitude: 33.4584, longitude: 126.9425 })
      }
      if (url.endsWith('/posts/6')) {
        return ok({
          post: { postId: 6, memberId: 2, nickname: '작성자', boardType: 'COURSE', title: '비공개 코스', content: '본문', planId: 88, viewCount: 1 },
          imageUrls: [],
          likes: { liked: false, likeCount: 0 },
        })
      }
      if (url.includes('/posts/6/comments')) return ok({ content: [], totalPages: 0 })
      if (url.endsWith('/plans/88')) return fail('PLAN_FORBIDDEN', '권한 없음', 403)
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(CommunityView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      expect(view.text()).toContain('제주 공개 일정')
      expect(view.text()).toContain('성산일출봉')
      // Raw HTML must stay escaped and javascript: URL must not render an img
      expect(view.html()).not.toContain('<script>')
      const imgs = view.findAll('img.community-attachment')
      expect(imgs).toHaveLength(1)
      expect(imgs[0].attributes('src')).toBe('https://cdn.example.com/a.jpg')

      await router.push('/community?post=6')
      await flushPromises()
      expect(view.text()).toContain('이 일정을 볼 권한이 없어요.')
    } finally {
      view.unmount()
    }
  })

  it('uploads JPEG/PNG/GIF up to 5MB via FormData to /media/images and inserts markdown image', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 9, nickname: '여행자', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/community', component: { render: () => null } },
        { path: '/login', component: { render: () => null } },
      ],
    })
    await router.push('/community')

    let capturedForm = null
    let capturedHeaders = null
    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.includes('/posts?')) return ok({ content: [], totalPages: 0 })
      if (url.endsWith('/media/images')) {
        expect(options.method).toBe('POST')
        capturedForm = options.body
        capturedHeaders = options.headers
        return ok({ url: 'https://cdn.example.com/uploads/sunset.png' }, 201)
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(CommunityView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      await view.findAll('button').find(b => b.text().includes('글쓰기')).trigger('click')
      await flushPromises()

      // Icon-only toolbar without '본문 텍스트' and direct free-writing textarea (no block gutter)
      const toolButtons = view.findAll('.nb-toolbar .nb-icon-btn')
      expect(toolButtons.length).toBeGreaterThan(0)
      expect(toolButtons.every(btn => btn.text().trim() === '')).toBe(true)
      expect(toolButtons.some(btn => btn.attributes('aria-label') === '본문 텍스트')).toBe(false)
      expect(view.find('.nb-gutter').exists()).toBe(false)

      const bodyTextarea = view.get('textarea[aria-label="게시글 본문"]')
      await bodyTextarea.setValue('바로 작성하는 자유 본문입니다.')
      expect(bodyTextarea.element.value).toBe('바로 작성하는 자유 본문입니다.')

      const fileInput = view.get('input[type="file"]')
      const file = new File(['fake-png-bytes'], 'haeundae.png', { type: 'image/png' })
      Object.defineProperty(fileInput.element, 'files', { value: [file], configurable: true })
      await fileInput.trigger('change')
      await flushPromises()

      expect(capturedForm).toBeInstanceOf(FormData)
      expect(capturedForm.get('visibility')).toBe('PUBLIC')
      expect(capturedForm.get('file')).toBe(file)
      expect(capturedHeaders?.['Content-Type']).toBeUndefined()
      expect(bodyTextarea.element.value).toContain('![haeundae](https://cdn.example.com/uploads/sunset.png)')
      expect(view.get('.nb-image-preview img').attributes('src')).toBe('https://cdn.example.com/uploads/sunset.png')

      // Image insert icon opens bar with "내 컴퓨터에서 찾기" button
      await view.get('button[aria-label="사진 삽입"]').trigger('click')
      await flushPromises()
      expect(view.text()).toContain('내 컴퓨터에서 찾기')

      // Clipboard image paste uploads via /media/images and inserts into body
      const pastedFile = new File(['pasted-png'], 'clipboard.png', { type: 'image/png' })
      await bodyTextarea.trigger('paste', {
        clipboardData: {
          items: [{ kind: 'file', type: 'image/png', getAsFile: () => pastedFile }],
          files: [pastedFile],
          getData: () => '',
        },
      })
      await flushPromises()
      expect(capturedForm.get('file')).toBe(pastedFile)
      expect(bodyTextarea.element.value).toContain('![clipboard](https://cdn.example.com/uploads/sunset.png)')
    } finally {
      view.unmount()
    }
  })
})
