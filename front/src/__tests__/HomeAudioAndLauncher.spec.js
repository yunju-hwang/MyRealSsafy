import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App.vue'
import router from '../router'
import { useAudioStore } from '../stores/audio'

const response = (data, status = 200) => new Response(
  status < 400 ? JSON.stringify({ success: true, data }) : JSON.stringify(data),
  { status },
)

beforeEach(() => vi.stubGlobal('scrollTo', vi.fn()))
afterEach(() => vi.unstubAllGlobals())

describe('Home refinements, audio player, and launcher', () => {
  it('removes 관광 소식 · 축제 from the program launcher and keeps pets enlarged', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    await router.push('/')
    const pinia = createPinia()
    const app = mount(App, { global: { plugins: [pinia, router] } })
    await flushPromises()
    try {
      // Open program launcher (leftmost dock button)
      await app.get('.os-dock-btn--start').trigger('click')
      const launcher = app.get('[aria-label="TRIPBIT OS 프로그램 런처"]')
      expect(launcher.text()).not.toContain('관광 소식')
      expect(launcher.text()).not.toContain('축제')
      expect(launcher.text()).toContain('여행 탐색기')
      expect(launcher.text()).toContain('AI 여행 플래너')

      // Desktop pets are larger (54px) and include spook/startle animation cues
      const catSvg = app.get('.os-pet--cat svg.px-sprite--cat')
      const ghostSvg = app.get('.os-pet--ghost svg.px-sprite--ghost')
      expect(catSvg.attributes('width')).toBe('54')
      expect(ghostSvg.attributes('width')).toBe('54')
      expect(app.find('.os-pet__fx--boo').exists()).toBe(true)
      expect(app.find('.os-pet__fx--startle').exists()).toBe(true)
    } finally {
      app.unmount()
    }
  })

  it('plays BGM by default, pauses via audio player, and morphs waveform palette when dragging bar', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => response({ code: 'UNAUTHORIZED' }, 401)))
    await router.push('/')
    const pinia = createPinia()
    const app = mount(App, { global: { plugins: [pinia, router] } })
    await flushPromises()
    try {
      const audio = useAudioStore(pinia)
      // Default state: playing BGM
      expect(audio.isPlaying).toBe(true)
      expect(app.get('.aw-live').text()).toContain('BGM ON')

      // Pausing via audio player stops BGM
      await app.get('.aw-pill--play').trigger('click')
      expect(audio.isPlaying).toBe(false)
      expect(app.get('.aw-live').text()).toContain('PAUSED')

      // Resuming plays BGM again
      await app.get('.aw-pill--play').trigger('click')
      expect(audio.isPlaying).toBe(true)

      // Moving the audio player bar updates wavePosition and switches waveform palette theme
      const slider = app.get('.y2k-wave-range')
      await slider.setValue('8')
      expect(app.get('.y2k-wave-times').text()).toContain('CRYSTAL AQUA')
      await slider.setValue('55')
      expect(app.get('.y2k-wave-times').text()).toContain('COSMIC PRISM')
      await slider.setValue('94')
      expect(app.get('.y2k-wave-times').text()).toContain('STARLIGHT LIME')
    } finally {
      app.unmount()
    }
  })
})
