import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import AdminOperations from '../AdminOperations.vue'
import TripExpenses from '../planner/TripExpenses.vue'
import PlanManagement from '../planner/PlanManagement.vue'
import ExploreView from '../ExploreView.vue'
import CommunityView from '../CommunityView.vue'
import { formatTimeLineBreaks } from '../utils/formatAttractionText'
import { useAuth } from '../stores/auth'

function session(role = 'USER') {
  const pinia = createPinia()
  const auth = useAuth(pinia)
  auth.member = { memberId: 9, role }
  return { pinia, auth }
}

it('requests 24 attractions with the selected sort, defaulting to popularity', async () => {
  const router = createRouter({
    history: createMemoryHistory(), routes: [{ path: '/explore', component: { render: () => null } }],
  })
  await router.push('/explore')
  const queries = []
  vi.stubGlobal('fetch', vi.fn(async url => {
    const request = new URL(url, 'http://localhost:8081')
    const listing = request.pathname.endsWith('/attractions')
    if (listing) queries.push(request.searchParams)
    return new Response(JSON.stringify({
      success: true,
      data: listing ? { content: [], totalElements: 0, hasNext: false }
        : request.pathname.endsWith('/attraction-types') ? [
          { typeId: 12, typeName: '명소' }, { typeId: 38, typeName: '쇼핑' },
        ] : [],
    }))
  }))
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
  const view = mount(ExploreView, { global: { plugins: [createPinia(), router] } })
  try {
    await vi.advanceTimersByTimeAsync(300)
    await flushPromises()
    expect(queries[0].get('size')).toBe('24')
    expect(queries[0].get('sort')).toBe('popularity,desc')
    const sort = view.get('select[aria-label="정렬"]')
    await sort.setValue('name,asc')
    await vi.advanceTimersByTimeAsync(300)
    await flushPromises()
    expect(queries[1].get('size')).toBe('24')
    expect(queries[1].get('sort')).toBe('name,asc')
    await sort.setValue('type:38')
    await vi.advanceTimersByTimeAsync(300)
    await flushPromises()
    expect(queries[2].get('typeId')).toBe('38')
    expect(queries[2].get('sort')).toBe('popularity,desc')
    expect(view.text()).not.toContain('관광지 유형')
    expect(view.text()).not.toContain('공지·관광 소식')
    await sort.setValue('type:12')
    await vi.advanceTimersByTimeAsync(300)
    expect(sort.element.value).toBe('type:12')
    expect(queries[3].get('typeId')).toBe('12')
    await sort.setValue('')
    await vi.advanceTimersByTimeAsync(300)
    expect(queries[4].has('typeId')).toBe(false)
    expect(queries[4].get('sort')).toBe('popularity,desc')
  } finally {
    view.unmount()
    vi.useRealTimers()
    vi.unstubAllGlobals()
  }
})

it('shows an optimized order and only saves it after confirmation with the returned version', async () => {
  const { pinia, auth } = session()
  const plan = { planId: 52, isOwner: true, version: 4, status: 'DRAFT', days: [
    { dayId: 7, travelDate: '2027-01-01', items: [
      { itemId: 81, attractionName: '첫 관광지' }, { itemId: 82, attractionName: '둘째 관광지' },
    ] },
  ] }
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path.endsWith('/route-optimization')) return { baseVersion: 4, optimizedOrder: [82, 81], savedDistanceMeters: 400 }
    if (path.endsWith('/items/order')) {
      expect(options).toEqual({ method: 'PUT', body: { expectedVersion: 4, days: [{ dayId: 7, itemIds: [82, 81] }] } })
      return { version: 5 }
    }
    return { ...plan, version: 5 }
  })
  const router = createRouter({
    history: createMemoryHistory(), routes: [{ path: '/trips', component: { render: () => null } }],
  })
  await router.push('/trips')
  const view = mount(PlanManagement, { props: { plan }, global: { plugins: [pinia, router] } })
  try {
    await view.findAll('button').find(button => button.text() === '동선 최적화 제안').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('둘째 관광지 → 첫 관광지')
    expect(request).toHaveBeenCalledTimes(1)
    await view.findAll('button').find(button => button.text() === '이 순서 적용').trigger('click')
    await flushPromises()
    expect(view.emitted('updated')[0][0].version).toBe(5)
    expect(request).toHaveBeenCalledTimes(3)
  } finally {
    view.unmount()
    request.mockRestore()
  }
})

it('sends the saved plan ID and refreshes server expense totals after adding an expense', async () => {
  const { pinia, auth } = session()
  const expenses = []
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    expect(path).toBe('/plans/52/expenses')
    if (options?.method === 'POST') expenses.push({ expenseId: 2, ...options.body })
    return { budget: 10000, estimatedTotal: 0, actualTotal: expenses.length ? 4500 : 0,
      remainingBudget: expenses.length ? 5500 : 10000, expenses: [...expenses] }
  })
  const view = mount(TripExpenses, { props: { plan: { planId: 52, days: [] } }, global: { plugins: [pinia] } })
  try {
    await view.get('button').trigger('click')
    await flushPromises()
    await view.findAll('button').find(button => button.text() === '경비 추가').trigger('click')
    const [title, category, , amount] = view.findAll('input')
    await title.setValue('점심')
    await category.setValue('식비')
    await amount.setValue('4500')
    await view.get('form').trigger('submit')
    await flushPromises()
    expect(request).toHaveBeenCalledWith('/plans/52/expenses', {
      method: 'POST', body: { title: '점심', category: '식비', itemId: null, expenseDate: null,
        estimatedAmount: null, actualAmount: 4500, memo: null },
    })
    expect(view.text()).toContain('남은 예산 5,500원')
  } finally {
    view.unmount()
    request.mockRestore()
  }
})

it('auto-loads AI-calculated itemized expenses when autoLoad is enabled and surfaces HTTP status errors', async () => {
  const { pinia, auth } = session()
  const request = vi.spyOn(auth, 'request').mockResolvedValueOnce({
    planId: 77,
    budget: 300000,
    estimatedTotal: 158000,
    actualTotal: 0,
    remainingBudget: 300000,
    expenses: [
      {
        expenseId: 101,
        itemId: null,
        category: '교통',
        title: 'KTX 서울→부산 (가는 편)',
        estimatedAmount: 119600,
        actualAmount: null,
        expenseDate: '2026-12-23',
        memo: 'AI 일정 · 시간표 기준 요금',
      },
      {
        expenseId: 102,
        itemId: 501,
        category: '식비',
        title: '해운대 국밥',
        estimatedAmount: 38400,
        actualAmount: null,
        expenseDate: '2026-12-23',
        memo: 'AI 일정 · 전국 평균 외식비 기준',
      },
    ],
  })
  const view = mount(TripExpenses, {
    props: { plan: { planId: 77, days: [] }, autoLoad: true },
    global: { plugins: [pinia] },
  })
  try {
    await flushPromises()
    expect(request).toHaveBeenCalledWith('/plans/77/expenses')
    expect(view.text()).toContain('2건')
    expect(view.text()).toContain('KTX 서울→부산 (가는 편)')
    expect(view.text()).toContain('119,600원')
    expect(view.text()).toContain('해운대 국밥')

    request.mockRejectedValueOnce(Object.assign(new Error('여행 계획을 볼 권한이 없습니다.'), { status: 403 }))
    await view.get('button').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('[403]')
  } finally {
    view.unmount()
    request.mockRestore()
  }
})

it('shows only active admin resources and updates post status via the admin endpoint', async () => {
  const { pinia, auth } = session('ADMIN')
  let status = 'ACTIVE'
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path === '/admin/posts/47/status') {
      expect(options).toEqual({ method: 'PATCH', body: { status: 'HIDDEN' } })
      status = 'HIDDEN'
      return null
    }
    expect(path).toMatch(/^\/admin\/posts\?/)
    return { content: [{ postId: 47, title: '테스트 게시글', boardType: 'FREE', memberId: 2, status }], hasNext: false }
  })
  const view = mount(AdminOperations, { global: { plugins: [pinia] } })
  try {
    const tabLabels = view.findAll('.ops-tab').map(btn => btn.text())
    expect(tabLabels).toEqual(['회원', '게시글', '댓글', '오브젝트', '공지사항', 'AI 참고 문서'])
    for (const removed of ['핫플레이스', '방문 인증', '보상 지급', '관광지', '보상 규칙']) {
      expect(tabLabels).not.toContain(removed)
    }
    await view.findAll('button').find(button => button.text() === '게시글').trigger('click')
    await flushPromises()
    await view.findAll('button').find(button => button.text() === '숨기기').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('다시 공개')
    expect(request).toHaveBeenCalledTimes(3)
  } finally {
    view.unmount()
    request.mockRestore()
  }
})

it('supports my-posts, my-comments, and 5 dot-emoji expressions on community comments', async () => {
  const { pinia, auth } = session('USER')
  auth.member = { memberId: 9, nickname: '여행러', role: 'USER' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/community', component: CommunityView },
      { path: '/login', component: { render: () => null } },
    ],
  })
  const posts = [
    { postId: 101, memberId: 9, nickname: '여행러', boardType: 'FREE', title: '내가 쓴 부산 후기', createdAt: '2026-12-20T10:00:00Z' },
    { postId: 102, memberId: 20, nickname: '다른사람', boardType: 'COURSE', title: '제주 코스 공유', createdAt: '2026-12-21T10:00:00Z' },
  ]
  const commentsByPost = {
    101: [],
    102: [
      { commentId: 501, memberId: 9, nickname: '여행러', content: '[dot:love] 정말 좋은 코스예요!', createdAt: '2026-12-22T08:00:00Z' },
    ],
  }
  const fetchSpy = vi.fn(async url => {
    const req = new URL(url, 'http://localhost:8081')
    if (req.pathname.endsWith('/posts')) {
      return new Response(JSON.stringify({ success: true, data: { content: posts, totalPages: 1, hasNext: false } }))
    }
    if (req.pathname.endsWith('/posts/101/comments')) {
      return new Response(JSON.stringify({ success: true, data: { content: commentsByPost[101], totalPages: 1, hasNext: false } }))
    }
    if (req.pathname.endsWith('/posts/102/comments')) {
      return new Response(JSON.stringify({ success: true, data: { content: commentsByPost[102], totalPages: 1, hasNext: false } }))
    }
    if (req.pathname.endsWith('/posts/102')) {
      return new Response(JSON.stringify({
        success: true,
        data: { post: posts[1], imageUrls: [], likes: { liked: false, likeCount: 0 } },
      }))
    }
    return new Response(JSON.stringify({ success: true, data: { content: [], totalPages: 0, hasNext: false } }))
  })
  vi.stubGlobal('fetch', fetchSpy)
  const requestSpy = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path === '/posts/102') {
      return { post: { ...posts[1], content: '제주 코스 본문' }, imageUrls: [], likes: { liked: false, likeCount: 0 } }
    }
    if (path === '/posts/102/comments' && options?.method === 'POST') {
      expect(options.body.content).toBe('[dot:cool] 최고예요!')
      commentsByPost[102].push({
        commentId: 502,
        memberId: 9,
        nickname: '여행러',
        content: options.body.content,
        createdAt: '2026-12-22T09:00:00Z',
      })
      return commentsByPost[102].at(-1)
    }
    throw new Error('Unexpected auth request: ' + path)
  })
  await router.push('/community')
  const view = mount(CommunityView, { global: { plugins: [pinia, router] } })
  try {
    await flushPromises()
    await view.findAll('button').find(btn => btn.text() === '내 글 보기').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('내가 쓴 부산 후기')
    expect(view.text()).not.toContain('제주 코스 공유')

    await view.findAll('button').find(btn => btn.text() === '내 댓글 보기').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('정말 좋은 코스예요!')
    expect(view.text()).not.toContain('[dot:love]')
    expect(view.text()).toContain('제주 코스 공유')

    await router.push('/community?post=102')
    await flushPromises()
    expect(view.findAll('.cm-dot-btn')).toHaveLength(5)
    await view.get('button[aria-label="도트 표정 최고"]').trigger('click')
    await view.get('.cm-comment-form textarea').setValue('최고예요!')
    await view.get('.cm-comment-form').trigger('submit')
    await flushPromises()
    expect(view.text()).toContain('최고예요!')
    expect(view.text()).not.toContain('[dot:cool]')
  } finally {
    view.unmount()
    requestSpy.mockRestore()
    vi.unstubAllGlobals()
  }
})

it('publishes admin community posts directly to top notices and breaks time schedules onto separate lines', async () => {
  expect(formatTimeLineBreaks('운영시간 평일 09:00~18:00 주말 10:00~19:00 휴무일 매주 월요일')).toBe(
    '운영시간\n평일 09:00~18:00\n주말 10:00~19:00\n휴무일 매주 월요일',
  )

  const { pinia, auth } = session('ADMIN')
  auth.member = { memberId: 1, nickname: '운영자', role: 'ADMIN' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/community', component: CommunityView },
      { path: '/login', component: { render: () => null } },
    ],
  })
  vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
    success: true,
    data: { content: [], totalPages: 0, hasNext: false },
  }))))
  const requestSpy = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path === '/admin/notices' && options?.method === 'POST') {
      expect(options.body).toEqual({
        title: '겨울 여행 이벤트 안내',
        content: '커뮤니티 상단 공지 테스트',
        isPinned: true,
      })
      return {
        noticeId: 77,
        title: options.body.title,
        content: options.body.content,
        isPinned: true,
        viewCount: 0,
        createdAt: '2026-12-22T09:00:00Z',
      }
    }
    throw new Error('Unexpected auth request: ' + path)
  })
  await router.push('/community')
  const view = mount(CommunityView, { global: { plugins: [pinia, router] } })
  try {
    await flushPromises()
    await view.findAll('button').find(btn => btn.text().includes('글쓰기')).trigger('click')
    await flushPromises()
    expect(view.text()).toContain('상단 공지 자동 등록')
    await view.get('input[placeholder*="제목"]').setValue('겨울 여행 이벤트 안내')
    await view.get('textarea').setValue('커뮤니티 상단 공지 테스트')
    await view.get('form.cm-compose').trigger('submit')
    await flushPromises()
    expect(requestSpy).toHaveBeenCalledWith('/admin/notices', expect.objectContaining({ method: 'POST' }))
    expect(view.get('.cm-notices').text()).toContain('겨울 여행 이벤트 안내')
  } finally {
    view.unmount()
    requestSpy.mockRestore()
    vi.unstubAllGlobals()
  }
})
