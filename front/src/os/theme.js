import { ref } from 'vue'
import { defineStore } from 'pinia'

const THEME_KEY = 'tripbit.os.wallpaper.v1'
const AVATAR_KEY = 'tripbit.os.avatar.v1'
const PETS_KEY = 'tripbit.os.pets.v1'
const BOOT_KEY = 'tripbit.os.booted.v1'

export const wallpaperThemes = [
  { id: 'water', label: '물결', hint: '청량한 수면 카우스틱 물결' },
  { id: 'cosmic', label: '우주', hint: '별빛이 흐르는 우주 성운' },
  { id: 'crt', label: 'CRT', hint: '레트로 CRT 스캔라인 나이트' },
]

export const pixelAvatars = [
  { id: 'chibi', label: '비니 여행자', desc: '고양이 비니를 쓴 픽셀 여행자' },
  { id: 'cat', label: '깜냥이', desc: '호기심 많은 도트 검은 고양이' },
  { id: 'ghost', label: '별빛 유령', desc: '둥둥 떠다니는 픽셀 유령' },
]

function readStorage(key, fallback) {
  try {
    return localStorage.getItem(key) || fallback
  } catch {
    return fallback
  }
}

export const useOsTheme = defineStore('os-theme', () => {
  const initialTheme = readStorage(THEME_KEY, 'water')
  const wallpaper = ref(wallpaperThemes.some(t => t.id === initialTheme) ? initialTheme : 'water')

  const initialAvatar = readStorage(AVATAR_KEY, 'chibi')
  const avatar = ref(pixelAvatars.some(a => a.id === initialAvatar) ? initialAvatar : 'chibi')

  const petsVisible = ref(readStorage(PETS_KEY, '1') !== '0')

  const showBoot = ref(false)

  function setWallpaper(id) {
    if (!wallpaperThemes.some(t => t.id === id)) return
    wallpaper.value = id
    try { localStorage.setItem(THEME_KEY, id) } catch {}
  }

  function setAvatar(id) {
    if (!pixelAvatars.some(a => a.id === id)) return
    avatar.value = id
    try { localStorage.setItem(AVATAR_KEY, id) } catch {}
  }

  function togglePets() {
    petsVisible.value = !petsVisible.value
    try { localStorage.setItem(PETS_KEY, petsVisible.value ? '1' : '0') } catch {}
  }

  function initBoot() {
    if (typeof window === 'undefined') return
    if (import.meta.env.MODE === 'test') return
    if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
    try {
      if (sessionStorage.getItem(BOOT_KEY)) return
      sessionStorage.setItem(BOOT_KEY, '1')
    } catch {}
    showBoot.value = true
  }

  function replayBoot() {
    showBoot.value = true
  }

  function finishBoot() {
    showBoot.value = false
  }

  return {
    wallpaper,
    avatar,
    petsVisible,
    showBoot,
    setWallpaper,
    setAvatar,
    togglePets,
    initBoot,
    replayBoot,
    finishBoot,
  }
})
