import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import ExploreView from '../ExploreView.vue'
import TravelMap from '../TravelMap.vue'
import router from '../router'
import { useAuth } from '../stores/auth'

const jsonResponse = (data, status = 200) => new Response(
  status < 400 ? JSON.stringify({ success: true, data }) : JSON.stringify(data),
  { status },
)

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('scrollTo', vi.fn())
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('ExploreView refinements', () => {
  it('supports festival date filter (>= today), displays dates, and sorts ascending by date', async () => {
    const fetchMock = vi.fn(async url => {
      if (url.endsWith('/regions')) {
        return jsonResponse([
          { regionId: 1, parentRegionId: null, regionCode: '44', regionName: '충청남도', regionLevel: 1 },
          { regionId: 2, parentRegionId: 1, regionCode: '44131', regionName: '천안시', regionLevel: 2 },
        ])
      }
      if (url.endsWith('/attraction-types')) {
        return jsonResponse([
          { typeId: 12, typeName: '명소' },
          { typeId: 15, typeName: '축제·공연·행사' },
        ])
      }
      if (url.includes('/festivals?')) {
        return jsonResponse({
          content: [
            {
              contentId: 202,
              attractionId: 902,
              title: '겨울 불빛 축제',
              startDate: '2027-01-10',
              endDate: '2027-01-20',
              address: '충남 천안시',
              imageUrl: null,
              latitude: 36.8,
              longitude: 127.1,
            },
            {
              contentId: 201,
              attractionId: 901,
              title: '새해 해맞이 행사',
              startDate: '2026-12-31',
              endDate: '2027-01-01',
              address: '강원 강릉시',
              imageUrl: null,
              latitude: 37.7,
              longitude: 128.9,
            },
          ],
          page: 0,
          size: 24,
          totalElements: 2,
          hasNext: false,
        })
      }
      if (url.includes('/attractions?')) {
        return jsonResponse({ content: [], page: 0, size: 24, totalElements: 0, totalPages: 0, hasNext: false })
      }
      return jsonResponse({})
    })
    vi.stubGlobal('fetch', fetchMock)

    await router.push('/explore')
    const wrapper = mount(ExploreView, { global: { plugins: [createPinia(), router] } })
    await flushPromises()
    vi.advanceTimersByTime(300)
    await flushPromises()

    try {
      // Select 축제·공연·행사
      await wrapper.get('select[aria-label="정렬"]').setValue('type:15')
      vi.advanceTimersByTime(300)
      await flushPromises()

      // Date range inputs visible with min set to today (cannot select before today)
      const startInput = wrapper.get('input[aria-label="행사 시작일"]')
      const endInput = wrapper.get('input[aria-label="행사 종료일"]')
      expect(startInput.attributes('min')).toMatch(/^\d{4}-\d{2}-\d{2}$/)
      expect(startInput.element.value).toBe(startInput.attributes('min'))
      expect(endInput.attributes('min')).toBe(startInput.element.value)

      // List shows date column & is sorted ascending by startDate
      const rows = wrapper.findAll('tbody tr')
      expect(rows).toHaveLength(2)
      expect(rows[0].text()).toContain('새해 해맞이 행사')
      expect(rows[0].text()).toContain('2026.12.31 ~ 2027.01.01')
      expect(rows[1].text()).toContain('겨울 불빛 축제')
      expect(rows[1].text()).toContain('2027.01.10 ~ 2027.01.20')

      // Regional drive collapse UI omits "<지역> 상세 지역" text and shows clean 접기 button
      await wrapper.get('.explore__tree-toggle').trigger('click')
      const subHead = wrapper.get('.explore__sublist-head')
      expect(subHead.text()).toBe('접기')
      expect(subHead.text()).not.toContain('상세 지역')
      await wrapper.get('.explore__sublist-collapse').trigger('click')
      expect(wrapper.find('.explore__sublist').exists()).toBe(false)
    } finally {
      wrapper.unmount()
    }
  })

  it('shows all 4 top-level right inspector tabs and opens map directly on bookmark/recommendation/nearby clicks', async () => {
    const fetchMock = vi.fn(async url => {
      if (url.endsWith('/regions')) return jsonResponse([])
      if (url.endsWith('/attraction-types')) return jsonResponse([{ typeId: 12, typeName: '명소' }])
      if (url.includes('/attractions?')) {
        return jsonResponse({ content: [], page: 0, size: 24, totalElements: 0, totalPages: 0, hasNext: false })
      }
      if (url.includes('/attractions/recommendations')) {
        return jsonResponse([
          { attractionId: 501, name: '추천 명소 A', address: '서울 종로구', latitude: 37.57, longitude: 126.97 },
          { attractionId: 502, name: '추천 명소 B', address: '부산 해운대구', latitude: 35.16, longitude: 129.16 },
        ])
      }
      if (url.endsWith('/attractions/501')) {
        return jsonResponse({
          attractionId: 501,
          name: '추천 명소 A',
          typeId: 12,
          typeName: '명소',
          address: '서울 종로구',
          latitude: 37.57,
          longitude: 126.97,
          imageUrls: [],
          bookmarked: false,
        })
      }
      if (url.endsWith('/attractions/502')) {
        return jsonResponse({
          attractionId: 502,
          name: '추천 명소 B',
          typeId: 12,
          typeName: '명소',
          address: '부산 해운대구',
          latitude: 35.16,
          longitude: 129.16,
          imageUrls: [],
          bookmarked: false,
        })
      }
      if (url.endsWith('/attractions/601')) {
        return jsonResponse({
          attractionId: 601,
          name: '북마크 명소 C',
          typeId: 12,
          typeName: '명소',
          address: '제주 서귀포시',
          latitude: 33.25,
          longitude: 126.56,
          imageUrls: [],
          bookmarked: true,
        })
      }
      if (url.includes('/bookmarks')) {
        return jsonResponse({
          content: [{ attractionId: 601, name: '북마크 명소 C', address: '제주 서귀포시' }],
          hasNext: false,
        })
      }
      return jsonResponse({})
    })
    vi.stubGlobal('fetch', fetchMock)

    await router.push('/explore')
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 1, nickname: '여행자', role: 'USER' }
    auth.accessToken = 'token'

    const wrapper = mount(ExploreView, { global: { plugins: [pinia, router] } })
    await flushPromises()
    vi.advanceTimersByTime(300)
    await flushPromises()

    try {
      // Top discovery strip is removed; all 4 tabs appear directly in the right inspector
      expect(wrapper.find('.explore__discovery').exists()).toBe(false)
      expect(wrapper.find('.explore__bm-subtabs').exists()).toBe(false)

      const topTabLabels = wrapper.findAll('.explore__inspector-tab').map(btn => btn.text().trim())
      expect(topTabLabels).toEqual(['속성', '북마크', '취향 추천', '내 주변'])
      expect(wrapper.find('.explore__tab-count').exists()).toBe(false)

      // Click 취향 추천 tab directly -> clicking an item opens the map immediately
      const recTab = wrapper.findAll('.explore__inspector-tab').find(btn => btn.text().includes('취향 추천'))
      await recTab.trigger('click')
      await flushPromises()

      const tiles = wrapper.findAll('.explore__rec-item')
      expect(tiles).toHaveLength(2)
      await tiles[0].trigger('click')
      await flushPromises()

      // Map opens immediately with close X button and close-up zoom level (level 3)
      expect(wrapper.find('.explore__map-pane').exists()).toBe(true)
      expect(wrapper.get('.explore__map-bar').text()).toContain('추천 명소 A')
      expect(wrapper.find('button[aria-label="지도 닫기"]').exists()).toBe(true)
      const mapComp = wrapper.findComponent(TravelMap)
      expect(mapComp.props('focusLevel')).toBe(3)
      const firstTick = mapComp.props('focusTick')
      expect(firstTick).toBeGreaterThan(0)

      // Clicking second recommendation immediately switches the map focus and bumps focusTick
      await tiles[1].trigger('click')
      await flushPromises()
      expect(wrapper.get('.explore__map-bar').text()).toContain('추천 명소 B')
      expect(mapComp.props('focusTick')).toBeGreaterThan(firstTick)

      // Click 북마크 tab -> clicking a bookmarked item enriches coordinates and opens map
      const bookmarkTab = wrapper.findAll('.explore__inspector-tab').find(btn => btn.text().includes('북마크'))
      await bookmarkTab.trigger('click')
      await flushPromises()

      await wrapper.get('.explore__bm-main').trigger('click')
      await flushPromises()
      expect(wrapper.find('.explore__map-pane').exists()).toBe(true)
      expect(wrapper.get('.explore__map-bar').text()).toContain('북마크 명소 C')

      // Close map via X button
      await wrapper.get('button[aria-label="지도 닫기"]').trigger('click')
      await flushPromises()
      expect(wrapper.find('.explore__map-pane').exists()).toBe(false)
    } finally {
      wrapper.unmount()
    }
  })
})
