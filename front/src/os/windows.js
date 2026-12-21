import { ref } from 'vue'
import { defineStore } from 'pinia'
import { appById, appForRoute } from './apps'

/**
 * TRIPBIT OS window manager.
 * Tracks open apps in the taskbar, minimized state, and maximized state.
 */
export const useWindows = defineStore('windows', () => {
  const openIds = ref([])
  const minimizedIds = ref([])
  const maximized = ref(false)

  function syncRoute(route) {
    const app = appForRoute(route)
    if (!app) return
    if (!openIds.value.includes(app.id)) {
      openIds.value.push(app.id)
    }
    const minIdx = minimizedIds.value.indexOf(app.id)
    if (minIdx >= 0) minimizedIds.value.splice(minIdx, 1)
  }

  function minimize(id, router) {
    if (!minimizedIds.value.includes(id)) {
      minimizedIds.value.push(id)
    }
    router.push('/')
  }

  function close(id, router) {
    const idx = openIds.value.indexOf(id)
    if (idx >= 0) openIds.value.splice(idx, 1)
    const minIdx = minimizedIds.value.indexOf(id)
    if (minIdx >= 0) minimizedIds.value.splice(minIdx, 1)

    const nextId = [...openIds.value].reverse().find(openId => !minimizedIds.value.includes(openId))
    const nextApp = nextId ? appById(nextId) : null
    router.push(nextApp?.path || '/')
  }

  function toggleMaximize() {
    maximized.value = !maximized.value
  }

  function activateOrToggle(id, currentRoute, router) {
    const app = appById(id)
    if (!app?.path) return
    const activeApp = appForRoute(currentRoute)
    const isMinimized = minimizedIds.value.includes(id)
    if (activeApp?.id === id && !isMinimized) {
      minimize(id, router)
      return
    }
    if (isMinimized) {
      const minIdx = minimizedIds.value.indexOf(id)
      if (minIdx >= 0) minimizedIds.value.splice(minIdx, 1)
    }
    router.push(app.path)
  }

  function minimizeAll(router) {
    minimizedIds.value = [...openIds.value]
    if (router.currentRoute.value.path !== '/') {
      router.push('/')
    }
  }

  return {
    openIds,
    minimizedIds,
    maximized,
    syncRoute,
    minimize,
    close,
    toggleMaximize,
    activateOrToggle,
    minimizeAll,
  }
})
