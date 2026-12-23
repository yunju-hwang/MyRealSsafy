import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'
import { useAuth } from '../stores/auth'

const button = (view, label) => view.findAll('button').find(item => item.text() === label || item.find('strong').exists() && item.find('strong').text() === label)
async function click(view, label) {
  await button(view, label).trigger('click')
  await vi.advanceTimersByTimeAsync(900)
  await flushPromises()
}

beforeEach(() => {
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'] })
})
afterEach(() => { vi.useRealTimers(); vi.unstubAllGlobals() })

describe('여행 플래너', () => {
  it('retains selections through login and saves the AI proposal through the server', async () => {
    const emptyView = { render: () => null }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/travel-test', '/planner', '/trips', '/login'].map(path => ({ path, component: emptyView })),
    })
    await router.push('/travel-test')
    const pinia = createPinia()
    const options = { global: { plugins: [router, pinia] } }
    let view = mount(PlannerView, { ...options, props: { testOnly: true } })
    expect(view.findAll('[aria-pressed="true"].tp-choice')).toHaveLength(0)
    await button(view, '친구').trigger('click')
    expect(view.get('[aria-pressed="true"].tp-choice').text()).toContain('친구')
    await vi.advanceTimersByTimeAsync(800)
    await flushPromises()
    await click(view, '먹방')
    await click(view, '← 이전')
    expect(view.get('[aria-pressed="true"].tp-choice').text()).toContain('먹방')
    await click(view, '← 이전')
    expect(view.get('[aria-pressed="true"].tp-choice').text()).toContain('친구')
    await click(view, '친구')
    await click(view, '인생샷')
    for (let count = 0; count < 5; count++) await click(view, '건너뛰기')
    await click(view, '사진')
    expect(view.get('h1').text()).toBe('셔터를 멈출 수 없는 여행가')
    await click(view, '내 취향으로 여행 계획하기 →')
    expect(router.currentRoute.value.path).toBe('/planner')
    view.unmount()
    view = mount(PlannerView, options)
    expect(button(view, '친구').attributes('aria-pressed')).toBe('true')
    await view.get('select[aria-label="출발 지역 선택"]').setValue('부산')
    await click(view, '지도에서 선택')
    await click(view, '서울')
    expect(view.get('.route-step-pane[aria-hidden="false"] .tp-calendar').exists()).toBe(true)
    const firstDay = view.findAll('.tp-calendar-grid button').find(day => !day.element.disabled)
    await firstDay.trigger('click')
    await firstDay.trigger('click')
    const start = firstDay.attributes('aria-label')
    expect(view.get('.tp-summary').text()).toContain(start + ' ~ ' + start)
    await vi.advanceTimersByTimeAsync(900)
    await flushPromises()
    expect(view.findAll('input[type="time"]')).toHaveLength(0)
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('누구와 함께하나요?')
    await click(view, '친구')
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('어떻게 이동할까요?')
    await click(view, '대중교통')
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('예산은 얼마인가요?')
    await click(view, '50만원')
    expect(view.get('output').text()).toBe('500,000원')
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('이번 여행에 무엇을 더할까요?')
    await click(view, '맛집 위주')
    await click(view, '여유로운 일정')
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('이번 여행에 무엇을 더할까요?')
    await click(view, '선택 완료 · 다음 →')
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('여행 조건 확인')
    await click(view, '나만의 여행 일정 생성하기')
    expect(router.currentRoute.value.path).toBe('/login')
    const returnPath = router.currentRoute.value.query.next
    view.unmount()

    const auth = useAuth(pinia)
    auth.member = { nickname: '일반 회원', role: 'USER' }
    const send = vi.fn(async (url, options) => {
      let data
      if (url.endsWith('/regions')) data = [{ regionId: 21, regionCode: '11', regionName: '서울특별시', parentRegionId: null }]
      else if (url.endsWith('/attractions/4')) data = { attractionId: 4, name: '서버 추천 관광지', latitude: 37.57, longitude: 126.98 }
      else if (url.endsWith('/ai/conversations')) {
        expect(JSON.parse(options.body)).toEqual({ conversationType: 'PLANNER' })
        data = { conversationId: 502 }
      }
      else if (url.endsWith('/ai/plan-suggestions')) {
        expect(options.method).toBe('POST')
        expect(JSON.parse(options.body)).toMatchObject({ conversationId: 502, regionId: 21, startDate: start, endDate: start, transportType: 'PUBLIC_TRANSPORT' })
        data = { suggestionId: 72, status: 'PENDING', proposedPlan: { title: '서울특별시 여행', startDate: start, endDate: start,
          travelerCount: 2, days: [{ travelDate: start, items: [{ attractionId: 4, name: '서버 추천 관광지' }] }] } }
      } else if (url.endsWith('/ai/conversations/502/messages')) {
        expect(JSON.parse(options.body)).toEqual({ message: '실내 위주로 바꿔줘', suggestionId: 72 })
        data = { sourceSuggestionId: 72, suggestion: { suggestionId: 73, status: 'PENDING',
          proposedPlan: { title: '서울 실내 여행', startDate: start, endDate: start, travelerCount: 2,
            days: [{ travelDate: start, items: [{ attractionId: 4, name: '서버 추천 관광지' }] }] } } }
      } else if (url.endsWith('/ai/plan-suggestions/73/approve')) {
        expect(options.method).toBe('POST')
        data = { planId: 43 }
      } else throw new Error('Unexpected API request')
      return new Response(JSON.stringify({ success: true, data }), { status: 200 })
    })
    vi.stubGlobal('fetch', send)
    await router.replace(returnPath)
    view = mount(PlannerView, options)
    await click(view, '나만의 여행 일정 생성하기')
    expect(view.get('h1').text()).toBe('서울특별시 여행')
    expect(view.get('.tp-days').text()).toContain('DAY 1')
    expect(view.get('.tp-stop h3').text()).toBe('서버 추천 관광지')
    expect(view.get('.travel-map-pin').attributes('aria-label')).toBe('서버 추천 관광지')
    const revision = view.get('input[placeholder="첫날을 실내 명소 위주로 바꿔줘"]')
    await revision.setValue('실내 위주로 바꿔줘')
    await revision.element.closest('form').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    await flushPromises()
    expect(view.get('h1').text()).toBe('서울 실내 여행')
    await click(view, '내 여행에 담기')
    expect(view.findAll('a').some(link => link.attributes('href') === '/trips?planId=43')).toBe(true)
    expect(send.mock.calls.some(([url]) => url.endsWith('/ai/plan-suggestions/73/approve'))).toBe(true)
    view.unmount()
  })
})
