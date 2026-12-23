import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlannerView from '../planner/PlannerView.vue'

beforeEach(() => {
  localStorage.clear()
  vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'] })
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('Travel type test refinements', () => {
  it('renders frameless pixel icons, removes Q3 gray notes, and shows frameless standalone result card', async () => {
    const emptyView = { render: () => null }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: ['/travel-test', '/planner', '/trips', '/login'].map(path => ({ path, component: emptyView })),
    })
    await router.push('/travel-test')
    const view = mount(PlannerView, {
      global: { plugins: [router, createPinia()] },
      props: { testOnly: true },
    })

    try {
      // Q1: frameless pixel icons (no .tp-art square wrapper)
      expect(view.findAll('.quiz-choice-tile')).toHaveLength(9)
      expect(view.findAll('.quiz-choice-tile .quiz-px-icon')).toHaveLength(9)
      expect(view.find('.quiz-choice-tile .tp-art').exists()).toBe(false)

      // Advance to Q3 ("여행할 때 나의 소비 스타일은?")
      const skip = async () => {
        const btn = view.findAll('button').find(b => b.text() === '건너뛰기')
        await btn.trigger('click')
        await flushPromises()
      }
      await skip()
      await skip()

      expect(view.get('h1').text()).toBe('여행할 때 나의 소비 스타일은?')
      // Q3 must have NO gray small subtext inside option cards
      expect(view.findAll('.quiz-choice-tile small')).toHaveLength(0)

      // Finish remaining questions to view result card
      for (let i = 0; i < 6; i++) await skip()

      // Standalone frameless result card: no black CRT frame, no scanlines, no grid pattern, no tab labels
      expect(view.find('.rt-card').exists()).toBe(true)
      expect(view.find('.rt-crt-frame').exists()).toBe(false)
      expect(view.find('.rt-crt-scanlines').exists()).toBe(false)
      expect(view.find('.rt-atmosphere').exists()).toBe(true)
      expect(view.html()).not.toContain('rt-grid-')
      expect(view.text()).not.toContain('결과 카드')
      expect(view.text()).not.toContain('성향 분석')
      expect(view.text()).not.toContain('추천 여행지')
      const actionLabels = view.findAll('.rt-quiet-bar button').map(b => b.text().trim())
      expect(actionLabels).not.toContain('저장')
      expect(actionLabels).not.toContain('공유')
    } finally {
      view.unmount()
    }
  })
})
