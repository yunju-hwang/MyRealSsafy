import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'
import { savedTrips } from '../planner/storage'
import { plusDays } from '../planner/data'
import { useAuth } from '../stores/auth'

const button = (view, label) => view.findAll('button').find(item => item.text() === label || item.find('strong').exists() && item.find('strong').text() === label)
async function click(view, label) {
  await button(view, label).trigger('click')
  await vi.advanceTimersByTimeAsync(360)
  await flushPromises()
}

beforeEach(() => {
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'] })
})
afterEach(() => vi.useRealTimers())

describe('여행 플래너', () => {
  it('retains selections, produces an itinerary, and restores it on revisit', async () => {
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
    await vi.advanceTimersByTimeAsync(360)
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
    await click(view, '지도에서 선택')
    await click(view, '서울')
    await click(view, '달력에서 날짜 고르기 →')
    await click(view, '2박 3일')
    const firstDay = view.findAll('.tp-calendar-grid button').find(day => !day.element.disabled)
    await firstDay.trigger('click')
    const start = firstDay.attributes('aria-label')
    expect(view.get('.tp-summary').text()).toContain(start + ' ~ ' + plusDays(start, 2))
    await vi.advanceTimersByTimeAsync(200)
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
    expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('여행 조건 확인')
    await click(view, '나만의 여행 일정 생성하기')
    expect(view.get('h1').text()).toContain('준비하고 있어요')
    await vi.advanceTimersByTimeAsync(2000)
    expect(view.get('h1').text()).toBe('서울에서 보내는 2박 3일')
    expect(view.findAll('.tp-days button')).toHaveLength(3)
    await click(view, 'DAY 2')
    expect(button(view, 'DAY 2').attributes('aria-pressed')).toBe('true')
    const pin = view.get('.travel-map-pin')
    await pin.trigger('click')
    expect(view.get('.travel-map-detail strong').text()).toBe(pin.attributes('aria-label'))
    await click(view, 'DAY 1')
    const original = view.findAll('.tp-stop h3').map(item => item.text())
    await view.get('[aria-label="' + original[0] + ' 아래로"]').trigger('click')
    expect(view.findAll('.tp-stop h3')[0].text()).toBe(original[1])
    const previouslySaved = [...savedTrips]
    await click(view, '내 여행에 담기')
    expect(router.currentRoute.value.path).toBe('/login')
    expect([...savedTrips]).toEqual(previouslySaved)
    const returnPath = router.currentRoute.value.query.next
    view.unmount()

    useAuth(pinia).member = { nickname: '일반 회원', role: 'USER' }
    await router.replace(returnPath)
    view = mount(PlannerView, options)
    expect(view.findAll('.tp-stop h3')[0].text()).toBe(original[1])
    await click(view, '내 여행에 담기')
    expect(savedTrips[0].days[0][0]).toBe(original[1])
    view.unmount()

    await router.replace('/planner')
    const revisited = mount(PlannerView, options)
    await click(revisited, '최근 일정')
    expect(revisited.get('h1').text()).toBe('서울에서 보내는 2박 3일')
    expect(revisited.text()).toContain('이 브라우저의 나의 여행 일정에 저장했어요.')
    revisited.unmount()
    savedTrips.shift()
  })
})
