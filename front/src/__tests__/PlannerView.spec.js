import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import PlannerView from '../planner/PlannerView.vue'
import { savedTrips } from '../planner/storage'
import { plusDays } from '../planner/data'

const button = (view, label) => view.findAll('button').find(item => item.text() === label || item.find('strong').exists() && item.find('strong').text() === label)
async function click(view, label) {
  await button(view, label).trigger('click')
  await flushPromises()
}

beforeEach(() => {
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval'] })
})
afterEach(() => vi.useRealTimers())

describe('여행 플래너', () => {
  it('retains selections, produces an itinerary, and restores it on revisit', async () => {
    const options = { global: { stubs: { RouterLink: true } } }
    const view = mount(PlannerView, options)
    await click(view, '내 여행 유형 알아보기 →')
    await click(view, '친구')
    await click(view, '다음 →')
    await click(view, '먹방')
    await click(view, '← 이전')
    expect(view.get('[aria-pressed="true"].tp-choice').text()).toContain('친구')
    await click(view, '다음 →')
    expect(view.get('[aria-pressed="true"].tp-choice').text()).toContain('먹방')
    await click(view, '인생샷')
    expect(view.findAll('[aria-pressed="true"].tp-choice')).toHaveLength(2)
    await click(view, '다음 →')
    for (let count = 0; count < 5; count++) await click(view, '건너뛰기')
    await click(view, '관광')
    await click(view, '사진')
    await click(view, '음식')
    await view.get('[aria-label="사진 순위 올리기"]').trigger('click')
    expect(view.findAll('.tp-rank-slot')[0].text()).toContain('사진')
    await click(view, '여행 유형 보기 →')
    expect(view.get('h1').text()).toBe('셔터를 멈출 수 없는 여행가')
    await click(view, '내 취향으로 여행 계획하기 →')
    expect(button(view, '친구').attributes('aria-pressed')).toBe('true')
    await click(view, '지도에서 선택')
    await click(view, '서울')
    await click(view, '2박 3일')
    await click(view, '출발일 기준')
    const firstDay = view.findAll('.tp-calendar-grid button').find(day => !day.element.disabled)
    await firstDay.trigger('click')
    const start = firstDay.attributes('aria-label')
    expect(view.get('.tp-summary').text()).toContain(start + ' ~ ' + plusDays(start, 2))
    await click(view, '50만원')
    expect(view.get('output').text()).toBe('500,000원')
    await click(view, '맛집 위주')
    await click(view, '✦ 나만의 여행 일정 생성하기')
    expect(view.get('h1').text()).toContain('준비하고 있어요')
    await vi.advanceTimersByTimeAsync(2000)
    expect(view.get('h1').text()).toBe('서울에서 보내는 2박 3일')
    expect(view.findAll('.tp-days button')).toHaveLength(3)
    const original = view.findAll('.tp-stop h3').map(item => item.text())
    await view.get('[aria-label="' + original[0] + ' 아래로"]').trigger('click')
    expect(view.findAll('.tp-stop h3')[0].text()).toBe(original[1])
    await click(view, '여행 일정 저장')
    expect(savedTrips[0].days[0][0]).toBe(original[1])
    view.unmount()

    const revisited = mount(PlannerView, options)
    await click(revisited, '최근 일정')
    expect(revisited.get('h1').text()).toBe('서울에서 보내는 2박 3일')
    expect(revisited.text()).toContain('이 브라우저의 나의 여행 일정에 저장했어요.')
    revisited.unmount()
    savedTrips.shift()
  })
})
