import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, expect, it, vi } from 'vitest'
import TravelDemo from '../TravelDemo.vue'
import router from '../router'
import { accuracyLimit, checkVisit, landmarks, visitRadius } from '../visitDemo'

afterEach(() => {
  localStorage.clear()
  vi.unstubAllGlobals()
})

it('checks both the 200 m radius and the accuracy limit', () => {
  const target = landmarks.find(item => item.id === 'harubang').visit
  const north = meters => target.latitude + meters / 6371000 * 180 / Math.PI
  expect(checkVisit({ ...target, latitude: north(visitRadius - .1), accuracy: accuracyLimit }, target).state).toBe('within-range')
  expect(checkVisit({ ...target, latitude: north(visitRadius + .1), accuracy: 20 }, target).state).toBe('too-far')
  expect(checkVisit({ ...target, accuracy: accuracyLimit + 1 }, target).state).toBe('inaccurate')
})

it('preselects the visit target, unlocks it, and prevents duplicate awards', async () => {
  localStorage.clear()
  vi.stubGlobal('scrollTo', vi.fn())
  await router.push('/records?visit=harubang')
  const view = mount(TravelDemo, { props: { page: '/records' }, global: { plugins: [router, createPinia()] } })
  await flushPromises()
  const demo = view.findAll('button').find(button => button.text() === '예시 위치로 체험')
  expect(view.get('#visit-check select').element.value).toBe('harubang')
  await demo.trigger('click')
  expect(view.get('.visit-outcome').text()).toContain('돌하르방 잠금 해제')
  await demo.trigger('click')
  expect(view.get('.visit-outcome').text()).toContain('이미 받은 랜드마크')
  await view.setProps({ page: '/island' })
  expect(view.get('.remaining-landmarks').text()).toContain('돌하르방')
  expect(view.get('.remaining-landmarks').text()).not.toContain('광안대교')
  view.unmount()
})
