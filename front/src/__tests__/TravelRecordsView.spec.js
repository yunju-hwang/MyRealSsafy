import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import TravelRecordsView from '../TravelRecordsView.vue'
import { useAuth } from '../stores/auth'

it('sends browser location and keeps the same request key when retrying a lost response', async () => {
  const pinia = createPinia()
  const auth = useAuth(pinia)
  auth.member = { memberId: 42 }
  const measured = { coords: { latitude: 35.16, longitude: 129.16, accuracy: 12 }, timestamp: Date.now() }
  const measure = vi.fn(success => success(measured))
  const original = Object.getOwnPropertyDescriptor(navigator, 'geolocation')
  Object.defineProperty(navigator, 'geolocation', { value: { getCurrentPosition: measure }, configurable: true })
  vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
    success: true, data: { attractionId: 9, name: '부산 관광지', address: '부산' },
  }))))
  const attempts = []
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path === '/attractions/9/reward') return { rewardAvailable: false }
    if (path.startsWith('/visits?')) return { content: [], totalPages: 0 }
    if (path !== '/visits') throw new Error('Unexpected API: ' + path)
    attempts.push(options.body)
    if (attempts.length === 1) throw new Error('서버에 연결할 수 없습니다.')
    return { visitId: 19, distanceMeters: 7, recordWritable: true }
  })
  const router = createRouter({
    history: createMemoryHistory(), routes: [{ path: '/records', component: { render: () => null } }],
  })
  await router.push('/records?tab=visits&attractionId=9&planItemId=15')
  const view = mount(TravelRecordsView, { global: { plugins: [pinia, router] } })
  try {
    await flushPromises()
    const verify = () => view.findAll('button').find(button => button.text() === '현재 위치로 방문 인증').trigger('click')
    await verify()
    await flushPromises()
    expect(view.get('[role="alert"]').text()).toContain('서버에 연결할 수 없습니다.')
    await verify()
    await flushPromises()
    expect(request).toHaveBeenCalledWith('/visits', {
      method: 'POST', body: { attractionId: 9, planItemId: 15, latitude: 35.16, longitude: 129.16,
        accuracy: 12, measuredAt: new Date(measured.timestamp).toISOString(), requestKey: expect.any(String) },
    })
    expect(measure).toHaveBeenCalledTimes(1)
    expect(attempts[1]).toBe(attempts[0])
    expect(view.text()).toContain('방문이 인증됐어요')
    expect(view.text()).toContain('여행 일기 쓰기')
  } finally {
    view.unmount()
    request.mockRestore()
    vi.unstubAllGlobals()
    if (original) Object.defineProperty(navigator, 'geolocation', original)
    else delete navigator.geolocation
  }
})
