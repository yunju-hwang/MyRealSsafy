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

describe('소셜 계정 연결', () => {
  it.each([
    ['NAVER', '네이버', 'KAKAO', 'https://nid.naver.com/oauth2.0/authorize?state=abc'],
    ['KAKAO', '카카오', 'NAVER', 'https://kauth.kakao.com/oauth/authorize?state=abc'],
  ])('authorizes %s and confirms the authenticated provider on return', async (provider, name, existing, authorizationUrl) => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 10, loginId: 'member_10', nickname: '여행자', email: 'k@example.com', socialProvider: existing }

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
      if (url.endsWith('/auth/social/connections')) return ok({ providers: [existing] })
      if (url.endsWith(`/auth/social/${provider}/link/authorize`)) {
        expect(options.method).toBe('POST')
        return ok({ authorizationUrl })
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
      const linkBtn = view.findAll('button').find(b => b.text().includes(`${name} 계정 연결`))
      expect(linkBtn).toBeTruthy()
      await linkBtn.trigger('click')
      await flushPromises()
      expect(assignSpy).toHaveBeenCalledWith(authorizationUrl)

      await router.replace(`/account?social=link_confirm&provider=${provider}`)
      await flushPromises()
      const confirmBtn = view.findAll('button').find(b => b.text().includes(`${name} 계정 연결 확인`))
      expect(confirmBtn).toBeTruthy()
      await confirmBtn.trigger('click')
      await flushPromises()

      expect(router.currentRoute.value.query.social).toBeUndefined()
      expect(router.currentRoute.value.query.provider).toBeUndefined()
      expect(view.text()).toContain(`${name} 계정을 성공적으로 연결했습니다.`)
      expect(view.findAll('button').some(b => b.text().includes(`${name} 계정 연결`))).toBe(false)
    } finally {
      view.unmount()
      Object.defineProperty(window, 'location', { configurable: true, value: origLocation })
    }
  })

  it.each([['NAVER', '네이버'], ['KAKAO', '카카오']])('shows %s conflict and expired proof errors and lets user restart', async (provider, name) => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 10, loginId: 'kakao_10', nickname: '카카오유저', email: 'k@example.com', socialProvider: 'KAKAO' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/account', component: { render: () => null } }],
    })
    await router.push(`/account?social=link_error&code=SOCIAL_LINK_CONFLICT&provider=${provider}`)

    vi.stubGlobal('fetch', vi.fn(async url => {
      if (url.endsWith('/members/me')) return ok(auth.member)
      if (url.endsWith('/auth/social/connections')) return ok({ providers: ['KAKAO'] })
      if (url.endsWith('/auth/social/link')) return fail('INVALID_SOCIAL_LINK_PROOF', '만료됨', 400)
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(AccountView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      expect(view.text()).toContain(`이미 다른 계정에 연결된 ${name} 계정`)

      await router.replace(`/account?social=link_confirm&provider=${provider}`)
      await flushPromises()
      const confirmBtn = view.findAll('button').find(b => b.text().includes(`${name} 계정 연결 확인`))
      await confirmBtn.trigger('click')
      await flushPromises()

      expect(router.currentRoute.value.query.social).toBeUndefined()
      expect(view.text()).toContain(`${name} 계정 연결 버튼부터 다시 시작해 주세요`)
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
            content: '안전 텍스트\n<script>alert(1)</script>\n![악성](javascript:alert(1))\n![정상 사진|w=40|a=center](https://cdn.example.com/a.jpg)',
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
      expect(view.get('.cm-blog-figure').attributes('style')).toContain('width: 40%')
      expect(view.get('.cm-blog-figure').classes()).toContain('is-align-center')
      expect(view.get('.cm-blog-figure figcaption').text()).toBe('정상 사진')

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
    let uploadCallCount = 0
    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.includes('/posts?')) return ok({ content: [], totalPages: 0 })
      if (url.endsWith('/media/images')) {
        expect(options.method).toBe('POST')
        capturedForm = options.body
        capturedHeaders = options.headers
        uploadCallCount += 1
        const returnedUrl = uploadCallCount === 1
          ? 'https://cdn.example.com/uploads/sunset.png'
          : '/api/v1/media/public/9/00000000-0000-0000-0000-000000000001.png'
        return ok({ url: returnedUrl }, 201)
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
      expect(view.get('.nb-doc-canvas .nb-image-preview img').attributes('src')).toBe('https://cdn.example.com/uploads/sunset.png')
      expect(view.get('.nb-doc-canvas .nb-inline-image').attributes('style')).toContain('width: 55%')
      expect(view.find('.nb-img-controls').exists()).toBe(false)
      expect(view.find('.nb-img-size-pill').exists()).toBe(false)

      // Resize inline image cleanly via drag handle without any text controls below image
      await view.get('.nb-img-handle--e').trigger('pointerdown', { clientX: 352 })
      window.dispatchEvent(new MouseEvent('pointermove', { clientX: 256 }))
      window.dispatchEvent(new MouseEvent('pointerup'))
      await flushPromises()
      expect(view.get('.nb-doc-canvas .nb-inline-image').attributes('style')).toContain('width: 40%')

      // Align image horizontally via hover icon button & drag-move image vertically to top of text
      await view.get('button[aria-label="사진 가운데 정렬"]').trigger('click')
      await flushPromises()
      expect(view.get('.nb-doc-canvas .nb-inline-image').classes()).toContain('is-align-center')

      const firstTextarea = view.findAll('textarea[aria-label="게시글 본문"]')[0]
      vi.spyOn(firstTextarea.element, 'getBoundingClientRect').mockReturnValue({
        top: 0, bottom: 100, left: 0, right: 600, width: 600, height: 100,
      })
      await view.get('.nb-img-frame').trigger('dragstart')
      await firstTextarea.trigger('dragover', { clientY: 10 })
      await firstTextarea.trigger('drop')
      await flushPromises()
      const updatedTextareas = view.findAll('textarea[aria-label="게시글 본문"]')
      expect(updatedTextareas[0].element.value).toBe('')
      expect(updatedTextareas[1].element.value).toContain('바로 작성하는 자유 본문입니다.')

      // Image insert icon opens bar with "내 컴퓨터에서 찾기" button
      await view.get('button[aria-label="사진 삽입"]').trigger('click')
      await flushPromises()
      expect(view.text()).toContain('내 컴퓨터에서 찾기')

      // Clipboard image paste uploads via /media/images and renders inline inside body with resolved URL
      const pastedFile = new File(['pasted-png'], 'clipboard.png', { type: 'image/png' })
      await view.findAll('textarea[aria-label="게시글 본문"]')[0].trigger('paste', {
        clipboardData: {
          items: [{ kind: 'file', type: 'image/png', getAsFile: () => pastedFile }],
          files: [pastedFile],
          getData: () => '',
        },
      })
      await flushPromises()
      expect(capturedForm.get('file')).toBe(pastedFile)
      const previewSrcs = view.findAll('.nb-doc-canvas .nb-image-preview img').map(img => img.attributes('src'))
      expect(previewSrcs.some(src => src.endsWith('/api/v1/media/public/9/00000000-0000-0000-0000-000000000001.png') && /^https?:\/\//.test(src))).toBe(true)
    } finally {
      view.unmount()
    }
  })
})

describe('계정 여행 취향 결과지 및 비밀번호 변경 세션 유지', () => {
  it('shows travel-test CTA when no test result exists, shows persona result when present, and keeps session after password change', async () => {
    localStorage.clear()
    const pinia = createPinia()
    const auth = useAuth(pinia)
    const member = { memberId: 22, loginId: 'tripuser', nickname: '여행러', email: 'u@example.com', role: 'USER' }
    auth.member = { ...member }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/account', component: { render: () => null } },
        { path: '/travel-test', component: { render: () => null } },
        { path: '/planner', component: { render: () => null } },
        { path: '/login', component: { render: () => null } },
      ],
    })
    await router.push('/account')

    let reloginCalled = false
    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.endsWith('/members/me') && (!options?.method || options.method === 'GET')) return ok(member)
      if (url.endsWith('/members/me') && options?.method === 'PATCH') {
        const body = JSON.parse(options.body)
        return ok({ ...member, ...body })
      }
      if (url.endsWith('/auth/social/connections')) return ok({ providers: [] })
      if (url.endsWith('/members/me/password')) {
        expect(options.method).toBe('PATCH')
        return ok(null)
      }
      if (url.endsWith('/auth/login')) {
        reloginCalled = true
        const body = JSON.parse(options.body)
        expect(body).toEqual({ loginId: 'tripuser', password: 'newPassword123!' })
        return ok({ accessToken: 'fresh-access-token', member })
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(AccountView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      // 0-a) KakaoTalk social link button is always visible when Kakao is not yet connected
      expect(view.text()).toContain('카카오톡 계정')
      expect(view.findAll('button').some(b => b.text().includes('카카오 계정 연결'))).toBe(true)

      // 0) Saving profile displays top floating toast popup (not static inline alert)
      vi.useFakeTimers()
      const nickInput = view.get('input[minlength="2"]')
      await nickInput.setValue('새닉네임')
      await view.get('form.cp-form').trigger('submit')
      await flushPromises()
      expect(view.find('.cp-toast').exists()).toBe(true)
      expect(view.get('.cp-toast').text()).toContain('프로필을 저장했습니다.')
      expect(view.find('.cp-feedback .os-alert--ok').exists()).toBe(false)
      vi.advanceTimersByTime(3000)
      await flushPromises()
      expect(view.find('.cp-toast').exists()).toBe(false)
      vi.useRealTimers()

      // 1) Open 여행 취향 without saved quiz -> shows '테스트 하러 가기' link and no server preference editor
      await view.findAll('button[role="tab"]').find(b => b.text().includes('여행 취향')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('테스트 하러 가기')
      expect(view.text()).not.toContain('세부 서버 취향 항목 직접 편집')
      expect(view.get('a[href="/travel-test"]').exists()).toBe(true)

      // 2) Save quiz result and reopen 여행 취향 -> renders ONLY persona result card (no action buttons)
      localStorage.setItem('enjoytrip.planner.profile.v1', JSON.stringify({
        0: ['친구'],
        1: ['인생샷'],
        7: ['사진'],
      }))
      await view.findAll('button[role="tab"]').find(b => b.text().includes('프로필')).trigger('click')
      await view.findAll('button[role="tab"]').find(b => b.text().includes('여행 취향')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('셔터를 멈출 수 없는 여행가')
      expect(view.text()).toContain('MY TRAVEL TYPE')
      expect(view.find('.rt-char-svg, .rt-char-png').exists()).toBe(true)
      expect(view.findAll('button.rt-quiet-tab')).toHaveLength(0)
      expect(view.find('.rt-quiet-bar').exists()).toBe(false)
      expect(view.text()).not.toContain('내 취향으로 여행 계획하기')
      expect(view.text()).not.toContain('다시 테스트')
      expect(view.text()).not.toContain('공유')
      expect(view.text()).not.toContain('세부 서버 취향 항목 직접 편집')
      expect(view.text()).not.toContain('테스트 하러 가기')

      // 3) Change password -> stays logged in on /account via fresh session re-login
      await view.findAll('button[role="tab"]').find(b => b.text().includes('비밀번호')).trigger('click')
      await flushPromises()
      const pwInputs = view.findAll('input[type="password"]')
      await pwInputs[0].setValue('oldPassword123!')
      await pwInputs[1].setValue('newPassword123!')
      await pwInputs[2].setValue('newPassword123!')
      await view.get('form').trigger('submit')
      await flushPromises()

      expect(reloginCalled).toBe(true)
      expect(router.currentRoute.value.path).toBe('/account')
      expect(auth.member?.memberId).toBe(22)
      expect(view.text()).toContain('로그인 상태가 그대로 유지됩니다')
    } finally {
      localStorage.clear()
      view.unmount()
    }
  })
})
