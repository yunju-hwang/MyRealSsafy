import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'
import { useAuth } from '../stores/auth'

const jsonOk = data => new Response(JSON.stringify({ success: true, data }), { status: 200 })

beforeEach(() => {
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'] })
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('AI Travel Planner UI and revision accept/reject', () => {
  it('renders upgraded compact calendar, retro pixel-icon choice cards, and accept/reject buttons after AI revision', async () => {
    const emptyView = { render: () => null }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/travel-test', '/planner', '/trips', '/login'].map(path => ({ path, component: emptyView })),
    })
    await router.push('/planner')
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 11, nickname: '여행자', role: 'USER' }
    auth.accessToken = 'token'

    let rejectedIds = []
    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.endsWith('/regions')) {
        return jsonOk([{ regionId: 21, regionCode: '11', regionName: '서울특별시', parentRegionId: null }])
      }
      if (url.endsWith('/attractions/4') || url.endsWith('/attractions/9')) {
        const id = url.endsWith('/9') ? 9 : 4
        return jsonOk({ attractionId: id, name: id === 9 ? '서울 실내 박물관' : '경복궁', latitude: 37.57, longitude: 126.98 })
      }
      if (url.endsWith('/ai/conversations')) return jsonOk({ conversationId: 900 })
      if (url.endsWith('/ai/plan-suggestions')) {
        const body = JSON.parse(options.body)
        return jsonOk({
          suggestionId: 101,
          status: 'PENDING',
          proposedPlan: {
            title: '서울 기본 일정',
            startDate: body.startDate,
            endDate: body.endDate,
            travelerCount: 2,
            days: [{ travelDate: body.startDate, items: [{ attractionId: 4, name: '경복궁' }] }],
          },
        })
      }
      if (url.endsWith('/ai/conversations/900/messages')) {
        return jsonOk({
          sourceSuggestionId: 101,
          suggestion: {
            suggestionId: 102,
            status: 'PENDING',
            proposedPlan: {
              title: '서울 실내 수정 일정',
              startDate: '2027-01-01',
              endDate: '2027-01-01',
              travelerCount: 2,
              days: [{ travelDate: '2027-01-01', items: [{ attractionId: 9, name: '서울 실내 박물관' }] }],
            },
          },
        })
      }
      if (url.endsWith('/ai/plan-suggestions/102/reject')) {
        rejectedIds.push(102)
        return jsonOk({})
      }
      return jsonOk({})
    }))

    const view = mount(PlannerView, { global: { plugins: [router, pinia] } })
    try {
      // Step 1: departure selector has dropdown only (no quick buttons, no '출발' suffix)
      expect(view.find('.wiz-dep-quick').exists()).toBe(false)
      const depSelect = view.get('select[aria-label="출발 지역 선택"]')
      const depOptionTexts = depSelect.findAll('option').slice(1).map(o => o.text())
      expect(depOptionTexts).toContain('서울')
      expect(depOptionTexts.every(text => !text.includes('출발'))).toBe(true)

      // Trying to advance without selecting both departure and destination opens popup & stays on step 1
      await view.findAll('button').find(b => b.text().includes('다음 >')).trigger('click')
      expect(view.find('.wiz-popup-modal').exists()).toBe(true)
      expect(view.get('.wiz-popup-msg').text()).toContain('출발 지역과 목적지를 모두 선택')
      await view.get('.wiz-popup-actions button').trigger('click')
      expect(view.find('.wiz-popup-modal').exists()).toBe(false)

      // Pick destination only -> stays on step 1 and shows popup when clicking next
      const seoulBtn = view.findAll('.wiz-region-tile').find(b => b.text().includes('서울'))
      await seoulBtn.trigger('click')
      await vi.advanceTimersByTimeAsync(900)
      await flushPromises()
      expect(view.get('.route-step-pane[aria-hidden="false"] h2').text()).toBe('어디로 갈까요?')
      await view.findAll('button').find(b => b.text().includes('다음 >')).trigger('click')
      expect(view.get('.wiz-popup-msg').text()).toContain('출발 지역을 선택')
      await view.get('.wiz-popup-actions button').trigger('click')

      // Pick departure region -> advances to Step 2 calendar
      await depSelect.setValue('부산')
      await vi.advanceTimersByTimeAsync(900)
      await flushPromises()

      // Step 2: Calendar shows selection strip & date tag after selecting start/end
      expect(view.find('.cal-selection-bar').exists()).toBe(true)
      const dayButtons = view.findAll('.tp-calendar-grid button:not(:disabled)')
      await dayButtons[0].trigger('click')
      expect(dayButtons[0].text()).toContain('출발')
      await dayButtons[1].trigger('click')
      expect(dayButtons[1].text()).toContain('종료')
      expect(view.get('.cal-selection-bar').text()).toContain('1박 2일')
      await vi.advanceTimersByTimeAsync(900)
      await flushPromises()

      // Step 3: Companion choice cards use frameless pixel icons & retro centered tiles
      const companionPane = view.get('.route-step-pane[aria-hidden="false"]')
      expect(companionPane.findAll('.wiz-tile--retro .quiz-px-icon').length).toBe(9)
      expect(companionPane.find('.tp-art').exists()).toBe(false)

      // Step 4: Transport choice cards use frameless pixel icons
      await view.findAll('.wiz-step-btn')[3].trigger('click')
      const transportPane = view.get('.route-step-pane[aria-hidden="false"]')
      expect(transportPane.findAll('.wiz-tile--retro .quiz-px-icon').length).toBe(6)

      // Step 5 & 6: Budget & Mood cards also use pixel icons
      await view.findAll('.wiz-step-btn')[4].trigger('click')
      expect(view.get('.route-step-pane[aria-hidden="false"]').findAll('.wiz-tile--retro .quiz-px-icon').length).toBe(5)
      await view.findAll('.wiz-step-btn')[5].trigger('click')
      expect(view.get('.route-step-pane[aria-hidden="false"]').findAll('.wiz-tile--retro .quiz-px-icon').length).toBe(12)

      // Generate initial schedule
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      const genBtn = view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기'))
      await genBtn.trigger('click')
      await flushPromises()
      expect(view.get('h1').text()).toBe('서울 기본 일정')
      expect(view.find('.res-revision-banner').exists()).toBe(false)

      // Request AI modification -> revision banner with '수락' & '거절하기' appears
      const promptInput = view.get('input[placeholder="첫날을 실내 명소 위주로 바꿔줘"]')
      await promptInput.setValue('실내 박물관으로 바꿔줘')
      await promptInput.element.closest('form').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
      await flushPromises()

      expect(view.get('h1').text()).toBe('서울 실내 수정 일정')
      const banner = view.get('.res-revision-banner')
      expect(banner.text()).toContain('수락')
      expect(banner.text()).toContain('거절하기')

      // Test 거절하기 -> calls reject API & reverts to previous schedule
      const rejectBtn = banner.findAll('button').find(b => b.text().includes('거절하기'))
      await rejectBtn.trigger('click')
      await flushPromises()
      expect(rejectedIds).toEqual([102])
      expect(view.get('h1').text()).toBe('서울 기본 일정')
      expect(view.find('.res-revision-banner').exists()).toBe(false)

      // Request AI modification again -> test 수락 -> keeps revised schedule & closes revision banner
      await promptInput.setValue('다시 실내 박물관으로 바꿔줘')
      await promptInput.element.closest('form').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
      await flushPromises()
      expect(view.get('h1').text()).toBe('서울 실내 수정 일정')
      const acceptBtn = view.get('.res-revision-banner').findAll('button').find(b => b.text().includes('수락'))
      await acceptBtn.trigger('click')
      await flushPromises()
      expect(view.get('h1').text()).toBe('서울 실내 수정 일정')
      expect(view.find('.res-revision-banner').exists()).toBe(false)
    } finally {
      view.unmount()
    }
  })
})
