import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'
import TripResult from '../planner/TripResult.vue'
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
      // 1) Pick departure region and destination region 부산
      await view.get('select[aria-label="출발 지역 선택"]').setValue('서울')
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

      // 5) Verify result train banner, dynamic fare label, timeline departure station, time slots, kinds, and budgetEstimate
      expect(view.text()).toContain('실제 KTX 시간표')
      expect(view.text()).toContain('KTX 편도 운임')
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
      await view.get('select[aria-label="출발 지역 선택"]').setValue('서울')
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

      // Enable KTX and trigger KTX_NO_MATCHING_TRAIN -> stays on failure screen with retry & edit conditions
      await view.get('.wiz-ktx-toggle input[type="checkbox"]').setValue(true)
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      await view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()
      expect(view.attributes('data-stage')).toBe('loading')
      expect(view.text()).toContain('선택한 날짜와 시간에 맞는 열차가 없어요')
      expect(view.findAll('button').some(b => b.text().includes('다시 시도'))).toBe(true)
      expect(view.findAll('button').some(b => b.text().includes('조건 수정'))).toBe(true)

      // Retry with KTX_DESTINATION_MISMATCH using preserved conditions
      errorCodeToReturn = 'KTX_DESTINATION_MISMATCH'
      await view.findAll('button').find(b => b.text().includes('다시 시도')).trigger('click')
      await flushPromises()
      expect(view.attributes('data-stage')).toBe('loading')
      expect(view.text()).toContain('KTX 도착역과 여행 지역이 달라요')

      // Click 조건 수정 -> returns to conditions keeping previously selected region 부산
      await view.findAll('button').find(b => b.text().includes('조건 수정')).trigger('click')
      await flushPromises()
      expect(view.attributes('data-stage')).toBe('conditions')
      expect(view.text()).toContain('부산')
    } finally {
      view.unmount()
    }
  })

  it('renders dynamic intercity fare labels, budgetNotice, and keeps previous result on regenerate failure', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/collection'].map(path => ({ path, component: { render: () => null } })),
    })
    await router.push('/planner')

    const baseTrip = { region: '부산', people: 2, transport: '대중교통', budget: 1000, days: 2, tags: [] }
    const baseProfile = { name: '균형 여행가', tags: [] }

    // 1) Express bus round-trip + budgetNotice verbatim
    const roundBusView = mount(TripResult, {
      props: {
        trip: baseTrip,
        profile: baseProfile,
        modelValue: [],
        proposal: {
          suggestionId: 501,
          status: 'PENDING',
          proposedPlan: {
            title: '부산 버스 여행',
            startDate: '2026-06-10',
            endDate: '2026-06-11',
            travelerCount: 2,
            bus: { type: 'EXPRESS', grade: '고속우등', originName: '서울경부', destinationName: '부산', departureAt: '2026-06-10T08:00:00', arrivalAt: '2026-06-10T12:10:00', adultFare: 30000 },
            returnBus: { type: 'EXPRESS', grade: '고속우등', originName: '부산', destinationName: '서울경부', departureAt: '2026-06-11T17:00:00', arrivalAt: '2026-06-11T21:10:00', adultFare: 30000 },
            budgetNotice: '예산 1,000원에 최대한 맞췄지만 59,400원이 부족해요.',
            budgetEstimate: { intercityFare: 120000, total: 180000 },
            days: [{ travelDate: '2026-06-10', items: [] }],
          },
        },
      },
      global: { plugins: [router] },
    })
    try {
      expect(roundBusView.text()).toContain('고속버스 왕복 운임')
      expect(roundBusView.text()).toContain('120,000원')
      expect(roundBusView.text()).toContain('예산 1,000원에 최대한 맞췄지만 59,400원이 부족해요.')
      expect(roundBusView.text()).not.toContain('전체 추정 비용이 설정한 예산')
    } finally {
      roundBusView.unmount()
    }

    // 2) Mixed outbound (KTX) + inbound (bus) -> 왕복 교통비, fallback overflow alert when budgetNotice absent
    const mixedView = mount(TripResult, {
      props: {
        trip: baseTrip,
        profile: baseProfile,
        modelValue: [],
        proposal: {
          suggestionId: 502,
          status: 'PENDING',
          proposedPlan: {
            title: '부산 복합 교통 여행',
            startDate: '2026-06-10',
            endDate: '2026-06-11',
            travelerCount: 2,
            train: { grade: 'KTX', trainNumber: '023', origin: 'SEOUL', destination: 'BUSAN', departureAt: '2026-06-10T08:00:00', arrivalAt: '2026-06-10T10:42:00', adultFare: 59800 },
            returnBus: { type: 'EXPRESS', grade: '고속우등', originName: '부산', destinationName: '서울경부', departureAt: '2026-06-11T17:00:00', arrivalAt: '2026-06-11T21:10:00', adultFare: 30000 },
            budgetEstimate: { intercityFare: 179600, total: 240000 },
            days: [{ travelDate: '2026-06-10', items: [] }],
          },
        },
      },
      global: { plugins: [router] },
    })
    try {
      expect(mixedView.text()).toContain('왕복 교통비')
      expect(mixedView.text()).toContain('179,600원')
      expect(mixedView.text()).toContain('전체 추정 비용이 설정한 예산(1,000원)을 초과합니다.')
    } finally {
      mixedView.unmount()
    }

    // 3) Regenerate failure keeps previous result visible alongside error & retry button
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 7, nickname: '재생성유저', role: 'USER' }
    let attempt = 0
    vi.stubGlobal('fetch', vi.fn(async url => {
      if (url.endsWith('/regions')) {
        return ok([{ regionId: 26, regionCode: '26', regionName: '부산광역시', parentRegionId: null }])
      }
      if (url.endsWith('/ai/conversations')) return ok({ conversationId: 903 })
      if (url.endsWith('/ai/plan-suggestions')) {
        attempt++
        if (attempt === 1) {
          return ok({
            suggestionId: 601,
            status: 'PENDING',
            proposedPlan: {
              title: '이전 부산 여행 일정',
              startDate: '2026-06-10',
              endDate: '2026-06-10',
              travelerCount: 2,
              budgetEstimate: { total: 100000 },
              days: [{ travelDate: '2026-06-10', items: [] }],
            },
          })
        }
        return fail('SERVER_ERROR', '일시적인 오류가 발생했어요.', 500)
      }
      throw new Error('Unexpected request: ' + url)
    }))
    const plannerRouter = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/login', '/collection', '/travel-test'].map(path => ({ path, component: { render: () => null } })),
    })
    await plannerRouter.push('/planner?start=conditions')
    const planner = mount(PlannerView, { global: { plugins: [pinia, plannerRouter] } })
    try {
      await flushPromises()
      await planner.get('select[aria-label="출발 지역 선택"]').setValue('서울')
      await planner.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '부산').trigger('click')
      await planner.findAll('.wiz-step-btn')[1].trigger('click')
      const dayBtn = planner.findAll('.tp-calendar-grid button').find(b => !b.element.disabled)
      await dayBtn.trigger('click')
      await dayBtn.trigger('click')
      await planner.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      await planner.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()
      expect(planner.text()).toContain('이전 부산 여행 일정')

      await planner.findAll('button').find(b => b.text().includes('전체 일정 재생성')).trigger('click')
      await flushPromises()
      expect(planner.attributes('data-stage')).toBe('result')
      expect(planner.text()).toContain('이전 부산 여행 일정')
      expect(planner.text()).toContain('일시적인 오류가 발생했어요.')
      expect(planner.findAll('button').some(b => b.text().includes('다시 시도'))).toBe(true)
    } finally {
      planner.unmount()
    }
  })

  it('shows large calendar without start/end header pills, removes KTX summary count and transit preference tab, and renders personality-based AI transport recommendations', async () => {
    localStorage.setItem('enjoytrip.planner.profile.v1', JSON.stringify({
      2: ['지갑을 지키는 짠돌이'],
      7: ['비용 절약'],
    }))
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 8, nickname: '절약여행가', role: 'USER' }

    let capturedRecBody = null
    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.includes('/transport/ktx?')) {
        return ok([
          { grade: 'KTX', trainNumber: '023', departureAt: '2026-06-10T08:00:00', arrivalAt: '2026-06-10T10:42:00', adultFare: 59800 },
        ])
      }
      if (url.includes('/transport/buses?')) {
        return ok([
          {
            type: 'EXPRESS',
            originName: '서울경부',
            destinationName: '부산(노포)',
            grade: '우등',
            departureAt: '2026-06-10T14:30:00',
            arrivalAt: '2026-06-10T18:50:00',
            adultFare: 32000,
          },
        ])
      }
      if (url.includes('/transport/recommendations')) {
        capturedRecBody = JSON.parse(options.body)
        return ok({
          summary: '지갑 지킴이 탐험대 성향에 맞춰 최저가 고속버스와 KTX를 비교했어요.',
          options: [
            {
              mode: '고속버스',
              tags: ['RECOMMENDED', 'CHEAPEST'],
              leaveAt: '2026-06-10T08:00:00',
              reachAt: '2026-06-10T12:15:00',
              totalMinutes: 255,
              farePerPerson: 25400,
              reference: false,
              planSelection: {
                regionCode: '26',
                startDate: '2026-06-10',
                bus: { type: 'EXPRESS', originId: 'NAEK010', destinationId: 'NAEK700', departureAt: '2026-06-10T08:00:00' },
              },
            },
          ],
        })
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/login', '/collection', '/travel-test'].map(path => ({ path, component: { render: () => null } })),
    })
    await router.push('/planner?start=conditions')

    const view = mount(PlannerView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      await view.get('select[aria-label="출발 지역 선택"]').setValue('서울')
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '부산').trigger('click')

      // Step 2: Calendar only (large), no 출발일/종료일 pills, keep 다시 선택 & 날짜 미정으로 두기
      await view.findAll('.wiz-step-btn')[1].trigger('click')
      await flushPromises()
      const datePane = view.get('[id$="-date"]')
      expect(datePane.find('.wiz-date-pills').exists()).toBe(false)
      expect(datePane.find('.tp-calendar--large').exists()).toBe(true)
      expect(datePane.findAll('button').some(b => b.text() === '날짜 미정으로 두기')).toBe(true)
      const dayBtn = datePane.findAll('.tp-calendar-grid button').find(b => !b.element.disabled)
      await dayBtn.trigger('click')
      await flushPromises()
      expect(datePane.findAll('button').some(b => b.text() === '다시 선택')).toBe(true)

      // Step 4: 대중교통 has no '취향별 교통 추천' tab and no '편 조회됨 · 성인 편도 운임 기준' text
      await view.findAll('.wiz-step-btn')[3].trigger('click')
      await flushPromises()
      expect(view.text()).not.toContain('취향별 교통 추천')
      await view.findAll('button').find(b => b.text().includes('KTX 시간표 조회')).trigger('click')
      await flushPromises()
      expect(view.text()).not.toContain('편 조회됨 · 성인 편도 운임 기준')

      // Bus tab provides dropdowns directly for origin & destination terminals without typing, and lets user select a bus row
      await view.findAll('button[role="tab"]').find(b => b.text() === '고속·시외버스').trigger('click')
      await flushPromises()
      const busOriginSelect = view.get('select[aria-label="출발 터미널 선택"]')
      const busDestSelect = view.get('select[aria-label="도착 터미널 선택"]')
      expect(busOriginSelect.findAll('option').length).toBeGreaterThan(20)
      expect(busDestSelect.element.value).toBe('NAEK700')
      await view.findAll('button').find(b => b.text().includes('버스 시간표 조회')).trigger('click')
      await flushPromises()
      const busSelectBtn = view.get('[aria-label="버스 시간표 목록"]').findAll('button').find(b => b.text() === '선택')
      await busSelectBtn.trigger('click')
      await flushPromises()
      expect(view.get('[aria-label="버스 시간표 목록"]').text()).toContain('선택됨')
      expect(view.text()).toContain('서울경부 → 부산(노포) 14:30 선택됨')

      // Clicking 'AI 추천' shows personality-test-based AI recommendation panel & fetches CHEAPEST style
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === 'AI 추천').trigger('click')
      await flushPromises()
      const aiPick = view.get('.wiz-ai-pick-group')
      expect(aiPick.text()).toContain('지갑 지킴이 탐험대')
      expect(aiPick.text()).toContain('가성비 · 최저가 우선')
      expect(aiPick.text()).toContain('고속·시외버스 (가성비)')
      expect(capturedRecBody).toMatchObject({ style: 'CHEAPEST' })
      expect(aiPick.text()).toContain('25,400원')
    } finally {
      view.unmount()
    }
  })

  it('supports domestic flight search, selection, AI plan submission, and flight result banner', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 12, nickname: '하늘여행자', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/planner', '/trips', '/login', '/collection', '/travel-test'].map(path => ({ path, component: { render: () => null } })),
    })
    await router.push('/planner?start=conditions')

    let capturedFlightRecBody = null
    let capturedPlanBody = null

    vi.stubGlobal('fetch', vi.fn(async (url, options) => {
      if (url.endsWith('/transport/recommendations')) {
        capturedFlightRecBody = JSON.parse(options.body)
        return ok({
          options: [
            {
              mode: 'FLIGHT',
              title: '대한항공 KE1203',
              originName: '김포공항',
              destinationName: '제주공항',
              departureAt: '2026-07-15T08:15:00',
              arrivalAt: '2026-07-15T09:25:00',
              totalMinutes: 70,
              farePerPerson: 78000,
              ticketFare: 78000,
              reference: false,
              planSelection: {
                regionCode: '50',
                startDate: '2026-07-15',
                flight: {
                  origin: 'GIMPO',
                  destination: 'JEJU',
                  flightNumber: 'KE1203',
                  departureAt: '2026-07-15T08:15:00',
                },
              },
            },
          ],
          sources: [{ mode: 'FLIGHT', status: 'AVAILABLE' }],
        })
      }
      if (url.endsWith('/regions')) {
        return ok([
          { regionId: 11, regionCode: '11', regionName: '서울특별시', parentRegionId: null },
          { regionId: 50, regionCode: '50', regionName: '제주특별자치도', parentRegionId: null },
        ])
      }
      if (url.endsWith('/ai/conversations')) return ok({ conversationId: 912 })
      if (url.endsWith('/ai/plan-suggestions')) {
        capturedPlanBody = JSON.parse(options.body)
        return ok({
          suggestionId: 401,
          status: 'PENDING',
          proposedPlan: {
            title: '제주 항공 1박 2일',
            startDate: '2026-07-15',
            endDate: '2026-07-15',
            travelerCount: 2,
            flight: {
              origin: 'GIMPO',
              destination: 'JEJU',
              airline: '대한항공',
              flightNumber: 'KE1203',
              departureAt: '2026-07-15T08:15:00',
              arrivalAt: '2026-07-15T09:25:00',
              adultFare: 78000,
            },
            budgetEstimate: {
              intercityFare: 156000,
              total: 310000,
            },
            days: [
              {
                travelDate: '2026-07-15',
                items: [
                  { attractionId: 801, name: '용두암', startTime: '10:15', endTime: '11:30', kind: 'ATTRACTION' },
                ],
              },
            ],
          },
        })
      }
      if (url.includes('/attractions/')) {
        return ok({ attractionId: 801, name: '용두암', address: '제주 제주시', latitude: 33.516, longitude: 126.512 })
      }
      throw new Error('Unexpected request: ' + url)
    }))

    const view = mount(PlannerView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      await view.get('select[aria-label="출발 지역 선택"]').setValue('서울')
      await view.findAll('button').find(b => b.find('strong').exists() && b.find('strong').text() === '제주').trigger('click')
      await view.findAll('.wiz-step-btn')[1].trigger('click')
      const dayBtn = view.findAll('.tp-calendar-grid button').find(b => !b.element.disabled)
      await dayBtn.trigger('click')
      await dayBtn.trigger('click')

      // Step 4 -> for 서울 → 제주, AI recommendation highlights 비행기 (not 고속버스) and auto-selects 비행기 tab
      await view.findAll('.wiz-step-btn')[3].trigger('click')
      await flushPromises()

      const aiTransit = view.get('.wiz-ai-transit')
      expect(aiTransit.text()).toContain('비행기 추천')
      expect(aiTransit.text()).not.toContain('고속버스 예매')
      expect(aiTransit.find('a[href="https://flight.naver.com/"]').exists()).toBe(true)

      const tabLabels = view.findAll('.wiz-transit-tabs button[role="tab"]').map(b => b.text().trim())
      expect(tabLabels).toEqual(['KTX 시간표', '고속·시외버스', '비행기'])
      const flightTab = view.findAll('.wiz-transit-tabs button[role="tab"]').find(b => b.text().trim() === '비행기')
      expect(flightTab.attributes('aria-selected')).toBe('true')

      expect(view.get('select[aria-label="출발 공항 선택"]').element.value).toBe('GIMPO')
      expect(view.get('select[aria-label="도착 공항 선택"]').element.value).toBe('JEJU')

      await view.get('input[aria-label="항공편 출발일"]').setValue('2026-07-15')
      await view.findAll('button').find(b => b.text().includes('항공편 시간표 조회')).trigger('click')
      await flushPromises()

      expect(capturedFlightRecBody).toMatchObject({
        date: '2026-07-15',
        origin: { latitude: 37.5587, longitude: 126.7945 },
        destination: { latitude: 33.507, longitude: 126.4929 },
      })
      expect(view.get('[aria-label="항공편 시간표 목록"]').text()).toContain('KE1203')
      expect(view.get('[aria-label="항공편 시간표 목록"]').text()).toContain('선택됨')

      // Generate AI plan and verify flight payload + TripResult banner
      await view.findAll('.wiz-step-btn')[6].trigger('click')
      await flushPromises()
      expect(view.text()).toContain('김포공항 → 제주공항')
      await view.findAll('button').find(b => b.text().includes('나만의 여행 일정 생성하기')).trigger('click')
      await flushPromises()

      expect(capturedPlanBody).toMatchObject({
        regionId: 50,
        startDate: '2026-07-15',
        flight: {
          origin: 'GIMPO',
          destination: 'JEJU',
          flightNumber: 'KE1203',
          departureAt: '2026-07-15T08:15:00',
        },
      })
      expect(capturedPlanBody.ktx).toBeUndefined()
      expect(capturedPlanBody.bus).toBeUndefined()

      expect(view.text()).toContain('실제 항공편 시간표')
      expect(view.text()).toContain('KE1203')
      expect(view.text()).toContain('항공 편도 운임')
      expect(view.get('.res-timeline').text()).toContain('김포공항 출발')
    } finally {
      view.unmount()
    }
  })
})
