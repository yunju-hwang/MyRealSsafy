import { ref } from 'vue'
import { defineStore } from 'pinia'
import { useAuth } from './auth'

export const useNotifications = defineStore('notifications', () => {
  const unreadCount = ref(0)

  function setCount(value) {
    unreadCount.value = Number.isFinite(Number(value)) ? Math.max(0, Number(value)) : 0
  }

  function clear() {
    unreadCount.value = 0
  }

  async function refresh() {
    if (import.meta.env.MODE === 'test') return
    const auth = useAuth()
    if (!auth.member) {
      unreadCount.value = 0
      return
    }
    try {
      const data = await auth.request('/notifications?page=0&size=1')
      setCount(data?.unreadCount ?? 0)
    } catch {
      // Ignore background badge errors silently
    }
  }

  return { unreadCount, setCount, clear, refresh }
})
