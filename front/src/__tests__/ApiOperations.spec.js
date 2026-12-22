import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import AdminOperations from '../AdminOperations.vue'
import TripExpenses from '../planner/TripExpenses.vue'
import PlanManagement from '../planner/PlanManagement.vue'
import ExploreView from '../ExploreView.vue'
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
    await view.findAll('button').find(button => button.text() === '명소').trigger('click')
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

it('uses the admin hot-place moderation endpoint and shows the returned state after reloading', async () => {
  const { pinia, auth } = session('ADMIN')
  let hidden = false
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path === '/admin/hot-places/47/hidden') {
      expect(options).toEqual({ method: 'PATCH', body: { hidden: true } })
      hidden = true
      return null
    }
    expect(path).toMatch(/^\/admin\/hot-places\?/)
    return { content: [{ hotPlaceId: 47, title: '테스트 장소', isHidden: hidden }], hasNext: false }
  })
  const view = mount(AdminOperations, { global: { plugins: [pinia] } })
  try {
    await view.findAll('button').find(button => button.text() === '핫플레이스').trigger('click')
    await flushPromises()
    await view.findAll('button').find(button => button.text() === '숨기기').trigger('click')
    await flushPromises()
    expect(view.text()).toContain('숨김 해제')
    expect(request).toHaveBeenCalledTimes(3)
  } finally {
    view.unmount()
    request.mockRestore()
  }
})
