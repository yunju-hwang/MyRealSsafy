import { ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { useAuth } from './auth'

const STORAGE_PREFIX = 'tripbit.tripi.chat.v1:'

function readSession(key) {
  try {
    const raw = sessionStorage.getItem(key)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function writeSession(key, value) {
  try {
    if (value == null) sessionStorage.removeItem(key)
    else sessionStorage.setItem(key, JSON.stringify(value))
  } catch {
    // Ignore quota/storage errors in restricted environments
  }
}

export const useChatStore = defineStore('tripi-chat', () => {
  const auth = useAuth()
  const conversationId = ref(undefined)
  const messages = ref([])
  const input = ref('')
  const pending = ref(false)
  const error = ref('')
  const history = ref(null)
  const historyPage = ref(0)
  const selectedAttraction = ref(null)
  const plans = ref([])
  const plan = ref(null)
  const dayId = ref('')
  const actionNotice = ref('')
  let sessionVersion = 0
  let initializedMember = undefined

  function storageKey(memberId) {
    return memberId != null ? `${STORAGE_PREFIX}${memberId}` : null
  }

  function persist() {
    const key = storageKey(auth.member?.memberId)
    if (!key) return
    writeSession(key, {
      conversationId: conversationId.value,
      messages: messages.value,
      input: input.value,
    })
  }

  function restoreForMember(memberId) {
    const key = storageKey(memberId)
    const saved = key ? readSession(key) : null
    conversationId.value = saved?.conversationId
    messages.value = Array.isArray(saved?.messages) ? saved.messages : []
    input.value = typeof saved?.input === 'string' ? saved.input : ''
    error.value = ''
    pending.value = false
    history.value = null
    historyPage.value = 0
    selectedAttraction.value = null
    plans.value = []
    plan.value = null
    dayId.value = ''
    actionNotice.value = ''
  }

  watch(() => auth.member?.memberId, (memberId) => {
    if (memberId === initializedMember) return
    initializedMember = memberId
    sessionVersion++
    if (memberId == null) {
      conversationId.value = undefined
      messages.value = []
      input.value = ''
      error.value = ''
      pending.value = false
      history.value = null
      historyPage.value = 0
      selectedAttraction.value = null
      plans.value = []
      plan.value = null
      dayId.value = ''
      actionNotice.value = ''
      return
    }
    restoreForMember(memberId)
  }, { immediate: true, flush: 'sync' })

  watch([conversationId, messages, input], persist, { deep: true })

  function nextSession() {
    return sessionVersion
  }

  function isSession(version) {
    return version === sessionVersion
  }

  function resetConversation() {
    conversationId.value = undefined
    messages.value = []
    input.value = ''
    error.value = ''
    history.value = null
    selectedAttraction.value = null
    actionNotice.value = ''
    const key = storageKey(auth.member?.memberId)
    if (key) writeSession(key, null)
  }

  return {
    conversationId,
    messages,
    input,
    pending,
    error,
    history,
    historyPage,
    selectedAttraction,
    plans,
    plan,
    dayId,
    actionNotice,
    nextSession,
    isSession,
    resetConversation,
  }
})
