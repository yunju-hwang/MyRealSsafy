import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'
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
  localStorage.clear()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

describe('KTX 시간표 조회 및 도착 시간 맞춤 AI 일정', () => {
  it('queries KTX timetable, submits ktx conditions to AI plan-suggestions, and renders train/items/budgetEstimate', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 5, nickname: '기차여행자', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/login', '/collection', '/travel-test'].map(path => ({ path, component: { render: () => null } })),
    })
    await router.push('/planner?start=conditions')

    let capturedKtxQuery = null
    let capturedPlanBody = null

    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.includes('/transport/ktx?')) {
        capturedKtxQuery = new URL(url, 'http://localhost:8081').searchParams
        return ok([
          {
            grade: 'KTX',
            trainNumber: '023',
            departureAt: '2026-06-10T08:00:00',
            arrivalAt: '2026-06-10T10:42:00',
            adultFare: 59800,
          },
          {
            grade: 'KTX-산천',
            trainNumber: '025',
            departureAt: '2026-06-10T08:30:00',
            arrivalAt: '2026-06-10T10:58:00',
            adultFare: 59800,
          },
        ])
      }
      if (url.endsWith('/regions')) {
        return ok([
          { regionId: 11, regionCode: '11', regionName: '서울특별시', parentRegionId: null },
          { regionId: 26, regionCode: '26', regionName: '부산광역시', parentRegionId: null },
        ])
      }
      if (url.endsWith('/ai/conversations')) return ok({ conversationId: 901 })
      if (url.endsWith('/ai/plan-suggestions')) {
        capturedPlanBody = JSON.parse(options.body)
        return ok({
          suggestionId: 301,
          status: 'PENDING',
          proposedPlan: {
            title: '부산 KTX 당일치기',
            startDate: '2026-06-10',
            endDate: '2026-06-10',
            travelerCount: 2,
            train: {
              origin: 'SEOUL',
              destination: 'BUSAN',
              grade: 'KTX',
              trainNumber: '023',
              departureAt: '2026-06-10T08:00:00',
              arrivalAt: '2026-06-10T10:42:00',
              adultFare: 59800,
            },
            budgetEstimate: {
              intercityFare: 119600,
              total: 245000,
            },
            days: [
              {
                travelDate: '2026-06-10',
                items: [
                  { attractionId: 10, name: '초량 이바구길', startTime: '11:10', endTime: '12:20', kind: 'ATTRACTION' },
                  { attractionId: 11, name: '본전돼지국밥', startTime: '12:30', endTime: '13:30', kind: 'MEAL' },
                  { attractionId: 12, name: '브라운핸즈 백제', startTime: '13:45', endTime: '14:45', kind: 'CAFE' },
                ],
              },
            ],
          },
        })
      }
      if (url.includes('/attractions/')) {
        const id = Number(url.split('/').pop())
        return ok({ attractionId: id, name: '부산 장소 ' + id, address: '부산 동구', latitude: 35.115 + id * 0.001, longitude: 129.04 + id * 0.001 })
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(PlannerView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      // 1) Pick region 부산
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '부산').trigger('click')
      // 2) Go to Step 2 (날짜) and pick a date
      await view.findAll('.wiz-step-btn')[1].trigger('click')
      const dayBtn = view.findAll('.tp-calendar-grid button').find(b => !b.element.disabled)
      await dayBtn.trigger('click')
      await dayBtn.trigger('click')
      // 3) Go to Step 4 (이동), choose living/departure region first to get AI KTX/Bus recommendation
      await view.findAll('.wiz-step-btn')[3].trigger('click')
      await flushPromises()

      await view.findAll('.wiz-origin-chip').find(b => b.text() === '서울').trigger('click')
      await flushPromises()
      expect(view.get('.wiz-ai-transit').text()).toContain('KTX')
      expect(view.get('.wiz-ai-transit').text()).toContain('고속버스')
      expect(view.find('a[href="https://www.letskorail.com/"]').exists()).toBe(true)

      // Switching away from 대중교통 hides the KTX timetable panel
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '자가용').trigger('click')
      await flushPromises()
      expect(view.find('.wiz-ktx-group').exists()).toBe(false)
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '대중교통').trigger('click')
      await flushPromises()
      expect(view.find('.wiz-ktx-group').exists()).toBe(true)

      const originSelect = view.get('select[aria-label="KTX 출발역"]')
      const destSelect = view.get('select[aria-label="KTX 도착역"]')
      expect(originSelect.element.value).toBe('SEOUL')
      expect(destSelect.element.value).toBe('BUSAN')

      // Selecting origin BUSAN auto-switches destination to SEOUL (must differ)
      await originSelect.setValue('BUSAN')
      expect(destSelect.element.value).toBe('SEOUL')
      await originSelect.setValue('SEOUL')
      expect(destSelect.element.value).toBe('BUSAN')

      await view.get('input[aria-label="KTX 열차 출발일"]').setValue('2026-06-10')
      await view.get('input[aria-label="KTX 기준 시각"]').setValue('11:00')
      await view.findAll('button').find(b => b.text() === '이 시간까지 도착').trigger('click')
      await view.findAll('button').find(b => b.text().includes('KTX 시간표 조회')).trigger('click')
      await flushPromises()

      expect(capturedKtxQuery.get('origin')).toBe('SEOUL')
      expect(capturedKtxQuery.get('destination')).toBe('BUSAN')
      expect(capturedKtxQuery.get('date')).toBe('2026-06-10')
      expect(capturedKtxQuery.get('time')).toBe('11:00')
      expect(capturedKtxQuery.get('mode')).toBe('ARRIVE_BY')
      expect(view.text()).toContain('추천편')
      expect(view.text()).toContain('023')
      expect(view.text()).toContain('59,800원')

      // Duplicate generate buttons in sidebar & footer are removed
      expect(view.findAll('button').some(b => b.text().includes('일정 바로 생성'))).toBe(false)
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      expect(view.findAll('button').some(b => b.text().includes('일정 생성하기 >'))).toBe(false)

      // 4) Generate AI plan from Step 7 main CTA
      await view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()

      expect(capturedPlanBody).toMatchObject({
        regionId: 26,
        startDate: '2026-06-10',
        ktx: {
          origin: 'SEOUL',
          destination: 'BUSAN',
          date: '2026-06-10',
          time: '11:00',
          mode: 'ARRIVE_BY',
        },
      })

      // 5) Verify result train banner, timeline departure station, time slots, kinds, and budgetEstimate
      expect(view.text()).toContain('실제 KTX 시간표')
      expect(view.get('.res-timeline').text()).toContain('서울역 출발')
      expect(view.text()).toContain('023')
      expect(view.text()).toContain('11:10–12:20')
      expect(view.text()).toContain('명소')
      expect(view.text()).toContain('초량 이바구길')
      expect(view.text()).toContain('식사')
      expect(view.text()).toContain('본전돼지국밥')
      expect(view.text()).toContain('카페')
      expect(view.text()).toContain('브라운핸즈 백제')
      expect(view.text()).toContain('119,600원')
      expect(view.text()).toContain('245,000원')
    } finally {
      view.unmount()
    }
  })

  it('handles empty timetable, KTX_NO_MATCHING_TRAIN, and KTX_DESTINATION_MISMATCH cleanly', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 6, nickname: '기차여행자', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/login', '/travel-test'].map(path => ({ path, component: { render: () => null } })),
    })
    await router.push('/planner?start=conditions')

    let errorCodeToReturn = 'KTX_NO_MATCHING_TRAIN'
    vi.stubGlobal('fetch', vi.fn(async url => {
      if (url.includes('/transport/ktx?')) return ok([])
      if (url.endsWith('/regions')) {
        return ok([{ regionId: 26, regionCode: '26', regionName: '부산광역시', parentRegionId: null }])
      }
      if (url.endsWith('/ai/conversations')) return ok({ conversationId: 902 })
      if (url.endsWith('/ai/plan-suggestions')) {
        return fail(errorCodeToReturn, '오류', 400)
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(PlannerView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '부산').trigger('click')
      await view.findAll('.wiz-step-btn')[1].trigger('click')
      const dayBtn = view.findAll('.tp-calendar-grid button').find(b => !b.element.disabled)
      await dayBtn.trigger('click')
      await dayBtn.trigger('click')
      await view.findAll('.wiz-step-btn')[3].trigger('click')
      await flushPromises()

      await view.findAll('button').find(b => b.text() === '이 시간 이후 출발').trigger('click')
      await view.findAll('button').find(b => b.text().includes('KTX 시간표 조회')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('조건에 맞는 KTX 열차가 없어요')

      // Enable KTX and trigger KTX_NO_MATCHING_TRAIN
      await view.get('.wiz-ktx-toggle input[type="checkbox"]').setValue(true)
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      await view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('KTX 출발일과 기준 시각을 다시 선택해 주세요')

      // Trigger KTX_DESTINATION_MISMATCH
      errorCodeToReturn = 'KTX_DESTINATION_MISMATCH'
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      await view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('도착역과 여행 지역을 맞춰 주세요')
    } finally {
      view.unmount()
    }
  })
})
