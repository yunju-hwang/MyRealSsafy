import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

const base = import.meta.env.BASE_URL

export const BGM_TRACKS = [
  {
    id: 'cozy-island-bossa',
    title: 'Cozy Island Bossa',
    subtitle: '평화로운 전기 신스 보사노바 그루브 · Joth (CC0)',
    src: `${base}audio/bgm/cozy-bossa-loop.mp3`,
    badge: 'COZY BOSSA',
  },
  {
    id: 'peaceful-lofi-breeze',
    title: 'Peaceful Breeze Lo-Fi',
    subtitle: '잔잔한 일렉트릭 키 로파이 · HoliznaCC0 (CC0)',
    src: `${base}audio/bgm/peaceful-lofi-breeze.mp3`,
    badge: 'CHILL LO-FI',
  },
  {
    id: 'dreamy-ambient',
    title: 'Dreamy Horizon',
    subtitle: '편안한 몽환 앰비언트 비트 · annandistance (CC0)',
    src: `${base}audio/bgm/dreamy-ambient-beat.mp3`,
    badge: 'AMBIENT BEAT',
  },
  {
    id: 'our-expanse',
    title: 'Our Expanse',
    subtitle: '우주 유영 몽환 신스 · Bobjt (CC0)',
    src: `${base}audio/bgm/our-expanse.mp3`,
    badge: 'SPACE SYNTH',
  },
]

const SFX_FILES = {
  click: `${base}audio/sfx/click.wav`,
  open: `${base}audio/sfx/open.wav`,
  close: `${base}audio/sfx/close.wav`,
  toggle: `${base}audio/sfx/toggle.wav`,
  select: `${base}audio/sfx/select.wav`,
  pluck: `${base}audio/sfx/pluck.wav`,
  glass: `${base}audio/sfx/glass.wav`,
}

const SFX_VOLUMES = {
  click: 0.22,
  open: 0.24,
  close: 0.22,
  toggle: 0.24,
  select: 0.22,
  pluck: 0.28,
  glass: 0.22,
}

export const useAudioStore = defineStore('tripbit-audio', () => {
  // Default: BGM playing on entry
  const isPlaying = ref(true)
  const trackIndex = ref(0)
  const bgmVolume = ref(0.32)
  const sfxEnabled = ref(true)
  const currentTime = ref(0)
  const duration = ref(0)
  // Interactive bar position (0..100): drives waveform color/shape morph AND scrubs BGM
  const wavePosition = ref(24)
  const isScrubbing = ref(false)
  const autoplayPending = ref(false)
  const waveMode = ref('aurora') // 'aurora' | 'prism'

  const currentTrack = computed(() => BGM_TRACKS[trackIndex.value] || BGM_TRACKS[0])

  const formattedCurrentTime = computed(() => formatClock(currentTime.value))
  const formattedDuration = computed(() => (duration.value > 0 ? formatClock(duration.value) : '--:--'))

  let bgmEl = null
  let initialized = false
  let unlockAttached = false
  const sfxTemplates = new Map()
  let lastSfxAt = 0

  function formatClock(sec) {
    if (!Number.isFinite(sec) || sec < 0) return '00:00'
    const total = Math.floor(sec)
    const m = Math.floor(total / 60)
    const s = total % 60
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
  }

  function removeUnlockListeners() {
    if (!unlockAttached || typeof window === 'undefined') return
    unlockAttached = false
    window.removeEventListener('pointerdown', handleFirstInteraction, true)
    window.removeEventListener('keydown', handleFirstInteraction, true)
  }

  function handleFirstInteraction(event) {
    // If user's very first click is explicitly the audio pause button, let that button stop playback cleanly
    if (event?.target?.closest?.('[data-audio-toggle="true"]')) {
      removeUnlockListeners()
      return
    }
    removeUnlockListeners()
    if (!isPlaying.value || !bgmEl) return
    autoplayPending.value = false
    bgmEl.play().catch(() => {
      autoplayPending.value = true
    })
  }

  function attachUnlockListeners() {
    if (unlockAttached || typeof window === 'undefined') return
    unlockAttached = true
    window.addEventListener('pointerdown', handleFirstInteraction, true)
    window.addEventListener('keydown', handleFirstInteraction, true)
  }

  function attemptPlay() {
    if (!bgmEl || !isPlaying.value) return
    const p = bgmEl.play()
    if (p && typeof p.then === 'function') {
      p.then(() => {
        autoplayPending.value = false
        removeUnlockListeners()
      }).catch(() => {
        // Browser autoplay policy blocked before user gesture; resume on first interaction
        autoplayPending.value = true
        attachUnlockListeners()
      })
    }
  }

  function init() {
    if (initialized || typeof window === 'undefined' || import.meta.env.MODE === 'test') return
    initialized = true

    if (typeof Audio === 'undefined') return

    bgmEl = new Audio(currentTrack.value.src)
    bgmEl.loop = true
    bgmEl.preload = 'auto'
    bgmEl.volume = bgmVolume.value

    bgmEl.addEventListener('loadedmetadata', () => {
      if (Number.isFinite(bgmEl?.duration)) {
        duration.value = bgmEl.duration
      }
    })

    bgmEl.addEventListener('timeupdate', () => {
      if (!bgmEl || isScrubbing.value) return
      currentTime.value = bgmEl.currentTime || 0
      if (Number.isFinite(bgmEl.duration) && bgmEl.duration > 0) {
        duration.value = bgmEl.duration
        wavePosition.value = Math.min(100, Math.max(0, (bgmEl.currentTime / bgmEl.duration) * 100))
      }
    })

    // Preload lightweight CC0 UI sound effects
    for (const [name, url] of Object.entries(SFX_FILES)) {
      try {
        const el = new Audio(url)
        el.preload = 'auto'
        sfxTemplates.set(name, el)
      } catch {
        // Ignore in restricted environments
      }
    }

    if (isPlaying.value) {
      attemptPlay()
    }
  }

  function play() {
    isPlaying.value = true
    autoplayPending.value = false
    if (!initialized) init()
    if (!bgmEl) return
    attemptPlay()
  }

  function pause() {
    isPlaying.value = false
    autoplayPending.value = false
    removeUnlockListeners()
    if (bgmEl) {
      bgmEl.pause()
    }
  }

  function togglePlay() {
    playSfx('toggle')
    if (isPlaying.value) pause()
    else play()
  }

  function toggleWaveMode() {
    playSfx('glass')
    waveMode.value = waveMode.value === 'aurora' ? 'prism' : 'aurora'
  }

  function selectTrack(index) {
    const nextIdx = ((index % BGM_TRACKS.length) + BGM_TRACKS.length) % BGM_TRACKS.length
    trackIndex.value = nextIdx
    currentTime.value = 0
    duration.value = 0
    playSfx('select')
    if (!bgmEl) return
    const wasPlaying = isPlaying.value
    bgmEl.pause()
    bgmEl.src = currentTrack.value.src
    bgmEl.currentTime = 0
    bgmEl.load()
    if (wasPlaying) {
      attemptPlay()
    }
  }

  function nextTrack() {
    selectTrack(trackIndex.value + 1)
  }

  function prevTrack() {
    selectTrack(trackIndex.value - 1)
  }

  function setWavePosition(pct, { seekAudio = true } = {}) {
    const clamped = Math.min(100, Math.max(0, Number(pct) || 0))
    wavePosition.value = clamped
    if (seekAudio && bgmEl && Number.isFinite(bgmEl.duration) && bgmEl.duration > 0) {
      const targetSec = (clamped / 100) * bgmEl.duration
      bgmEl.currentTime = targetSec
      currentTime.value = targetSec
    }
  }

  function beginScrub() {
    isScrubbing.value = true
  }

  function endScrub() {
    isScrubbing.value = false
    playSfx('glass')
  }

  function setVolume(vol) {
    const clamped = Math.min(1, Math.max(0, Number(vol)))
    bgmVolume.value = clamped
    if (bgmEl) bgmEl.volume = clamped
  }

  function toggleSfx() {
    sfxEnabled.value = !sfxEnabled.value
    if (sfxEnabled.value) playSfx('toggle')
  }

  function playSfx(kind = 'click') {
    if (!sfxEnabled.value || typeof window === 'undefined' || import.meta.env.MODE === 'test') return
    const now = performance.now()
    if (now - lastSfxAt < 45) return
    lastSfxAt = now

    const template = sfxTemplates.get(kind) || sfxTemplates.get('click')
    const src = template?.src || SFX_FILES[kind] || SFX_FILES.click
    if (!src || typeof Audio === 'undefined') return
    try {
      const instance = new Audio(src)
      instance.volume = SFX_VOLUMES[kind] ?? 0.22
      instance.play().catch(() => {})
    } catch {
      // Ignore playback errors
    }
  }

  function dispose() {
    removeUnlockListeners()
    if (bgmEl) {
      bgmEl.pause()
      bgmEl = null
    }
    initialized = false
  }

  return {
    tracks: BGM_TRACKS,
    trackIndex,
    currentTrack,
    isPlaying,
    autoplayPending,
    bgmVolume,
    sfxEnabled,
    currentTime,
    duration,
    formattedCurrentTime,
    formattedDuration,
    wavePosition,
    isScrubbing,
    waveMode,
    init,
    play,
    pause,
    togglePlay,
    toggleWaveMode,
    selectTrack,
    nextTrack,
    prevTrack,
    setWavePosition,
    beginScrub,
    endScrub,
    setVolume,
    toggleSfx,
    playSfx,
    dispose,
  }
})
