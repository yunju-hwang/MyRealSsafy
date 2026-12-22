import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { expect, it, vi } from 'vitest'
import LandmarkObservatory from '../LandmarkObservatory.vue'
import { collectionSlot, REGION_LANDMARK_MAP } from '../collectionGeography'
import { useAuth } from '../stores/auth'
import { landmarks } from '../visitDemo'

vi.mock('vue-router', () => ({ useRoute: () => ({ query: {} }) }))

it('unlocks a landmark only after an accurate visit inside the configured radius', async () => {
  const rewardKey = 'enjoytrip.visit.rewards.v1'
  const previous = localStorage.getItem(rewardKey)
  localStorage.setItem(rewardKey, '[]')
  const original = Object.getOwnPropertyDescriptor(navigator, 'geolocation')
  const { latitude, longitude } = landmarks.find(item => item.id === 'gwangan').visit
  const getCurrentPosition = vi.fn()
    .mockImplementationOnce(success => success({ coords: { latitude, longitude, accuracy: 200 } }))
    .mockImplementationOnce(success => success({ coords: { latitude, longitude, accuracy: 10 } }))
  Object.defineProperty(navigator, 'geolocation', { configurable: true, value: { getCurrentPosition } })
  const view = mount(LandmarkObservatory)
  try {
    await view.get('.mapped-map-tag[aria-label*="광안대교"]').trigger('click')
    const button = () => view.get('[aria-label="광안대교 위치 인증"]')
    await button().trigger('click')
    expect(JSON.parse(localStorage.getItem(rewardKey))).toEqual([])
    await button().trigger('click')
    expect(JSON.parse(localStorage.getItem(rewardKey))).toEqual(['gwangan'])
    expect(view.get('.hub-vitrine-card').text()).toContain('광안대교')
  } finally {
    view.unmount()
    if (previous === null) localStorage.removeItem(rewardKey)
    else localStorage.setItem(rewardKey, previous)
    if (original) Object.defineProperty(navigator, 'geolocation', original)
    else delete navigator.geolocation
  }
})

it('preserves ownership, uses the mapped coordinate, and retains an occupied legacy slot', async () => {
  const layout = 'enjoytrip.island.v1'
  const rewards = 'enjoytrip.visit.rewards.v1'
  const demo = 'tripbit.observatory.demo.v1'
  const previous = new Map([layout, rewards, demo].map(key => [key, localStorage.getItem(key)]))
  const slot = collectionSlot(REGION_LANDMARK_MAP.제주)
  localStorage.setItem(layout, JSON.stringify({ 22: '한라산', [slot]: '경복궁' }))
  localStorage.removeItem(rewards)
  localStorage.removeItem(demo)
  let view = mount(LandmarkObservatory)
  try {
    expect(view.findAll('.mapped-map-tag')).toHaveLength(18)
    expect(view.get('.mapped-map-tag[aria-label*="정부세종청사"]').exists()).toBe(true)
    expect(view.findAll('.mapped-map-tag.is-displayed')).toHaveLength(0)
    expect(view.get('.hub-main-grid').classes()).toContain('is-sphere-mode')
    await view.get('.hub-split-toggle').trigger('click')
    expect(view.get('.hub-main-grid').classes()).toContain('is-split-mode')
    view.unmount()
    localStorage.setItem(rewards, JSON.stringify(['hallasan']))
    view = mount(LandmarkObservatory)
    expect(view.find('.cabinet-grid').exists()).toBe(false)
    await view.get('.hub-vitrine-card').trigger('click')
    expect(view.get('.hub-vitrine-card').attributes('aria-pressed')).toBe('false')
    view.unmount()
    view = mount(LandmarkObservatory)
    expect(view.get('.hub-vitrine-card').attributes('aria-pressed')).toBe('false')
    await view.get('.hub-vitrine-card').trigger('click')
    const saved = JSON.parse(localStorage.getItem(layout))
    expect(saved[slot]).toBe('한라산')
    expect(Object.values(saved)).toContain('경복궁')
    expect(view.findAll('.mapped-map-tag.is-displayed')).toHaveLength(1)
  } finally {
    view.unmount()
    for (const [key, value] of previous) {
      if (value === null) localStorage.removeItem(key)
      else localStorage.setItem(key, value)
    }
  }
})

it('unlocks and displays one demo landmark at its assigned coordinates', async () => {
  const keys = ['enjoytrip.island.v1', 'enjoytrip.visit.rewards.v1',
    'tripbit.observatory.demo.v1', 'tripbit.observatory.demo-layout.v1']
  const previous = keys.map(key => localStorage.getItem(key))
  keys.forEach(key => localStorage.removeItem(key))
  const view = mount(LandmarkObservatory)
  try {
    await view.get('button[aria-pressed="false"].hub-region-badge').trigger('click')
    await view.get('.mapped-map-tag[aria-label*="독도 등대"]').trigger('click')
    await view.get('.is-demo').trigger('click')
    const placement = JSON.parse(localStorage.getItem(keys[3]))
    expect(placement[collectionSlot(REGION_LANDMARK_MAP.독도)]).toBe('독도 등대')
    expect(view.get('.mapped-map-tag.is-displayed').text()).toContain('울릉도/독도')
    expect(view.findAll('.mapped-map-tag.is-displayed')).toHaveLength(1)
    await view.get('button[aria-pressed="true"].hub-region-badge').trigger('click')
    expect(view.findAll('.mapped-map-tag.is-displayed')).toHaveLength(0)
    expect(localStorage.getItem(keys[1])).toBeNull()
  } finally {
    view.unmount()
    keys.forEach((key, index) => {
      if (previous[index] === null) localStorage.removeItem(key)
      else localStorage.setItem(key, previous[index])
    })
  }
})

it('verifies region arrival via server API, refreshes inventory on first grant, and avoids duplicates on repeat', async () => {
  const original = Object.getOwnPropertyDescriptor(navigator, 'geolocation')
  const measured = {
    coords: { latitude: 35.15417, longitude: 129.12056, accuracy: 12 },
    timestamp: Date.now(),
  }
  Object.defineProperty(navigator, 'geolocation', {
    configurable: true,
    value: { getCurrentPosition: vi.fn(success => success(measured)) },
  })
  const pinia = createPinia()
  const auth = useAuth(pinia)
  auth.member = { memberId: 42, nickname: '부산여행자', role: 'USER' }

  const serverItems = []
  let arrivalCalls = 0
  let inventoryCalls = 0
  const requestSpy = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path.startsWith('/inventory/objects')) {
      inventoryCalls++
      return { content: [...serverItems], page: 0, size: 100, totalElements: serverItems.length, totalPages: 1, hasNext: false }
    }
    if (path === '/visits/region-arrivals') {
      expect(options.method).toBe('POST')
      expect(options.body).toMatchObject({ latitude: 35.15417, longitude: 129.12056, accuracy: 12 })
      expect(typeof options.body.measuredAt).toBe('string')
      arrivalCalls++
      if (arrivalCalls === 1) {
        serverItems.push({ memberObjectId: 101, objectId: 2, name: '광안대교', category: 'LANDMARK', placed: false })
        return {
          rewardGranted: true,
          reward: { regionCode: '26', regionName: '부산광역시', memberObjectId: 101, objectId: 2, name: '광안대교', imageUrl: null },
        }
      }
      return {
        rewardGranted: false,
        reward: { regionCode: '26', regionName: '부산광역시', memberObjectId: 101, objectId: 2, name: '광안대교', imageUrl: null },
      }
    }
    throw new Error('Unexpected path: ' + path)
  })

  const view = mount(LandmarkObservatory, { global: { plugins: [pinia] } })
  try {
    await flushPromises()
    expect(inventoryCalls).toBe(1)

    await view.get('.mapped-map-tag[aria-label*="광안대교"]').trigger('click')
    await view.get('[aria-label="광안대교 위치 인증"]').trigger('click')
    await flushPromises()
    expect(arrivalCalls).toBe(1)
    expect(inventoryCalls).toBe(2)
    expect(view.get('.hub-vitrine-card').text()).toContain('광안대교')

    await view.get('.mapped-map-tag[aria-label*="남산 서울타워"]').trigger('click')
    await view.get('[aria-label="남산 서울타워 위치 인증"]').trigger('click')
    await flushPromises()
    expect(arrivalCalls).toBe(2)
    expect(inventoryCalls).toBe(2)
    expect(view.text()).toContain('이미 받은 지역 랜드마크(광안대교)')
  } finally {
    view.unmount()
    requestSpy.mockRestore()
    if (original) Object.defineProperty(navigator, 'geolocation', original)
    else delete navigator.geolocation
  }
})
