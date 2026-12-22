<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import OsIcon from './os/OsIcon.vue'
import { useAuth } from './stores/auth'
import { useChatStore } from './stores/chat'

const props = defineProps({
  inline: { type: Boolean, default: false },
})
const route = useRoute()
const auth = useAuth()
const chat = useChatStore()
const opened = ref(false)
const trigger = ref(null)
const field = ref(null)
const closeButton = ref(null)
const log = ref(null)
const input = computed({ get: () => chat.input, set: v => { chat.input = v } })
const messages = computed({ get: () => chat.messages, set: v => { chat.messages = v } })
const pending = computed({ get: () => chat.pending, set: v => { chat.pending = v } })
const error = computed({ get: () => chat.error, set: v => { chat.error = v } })
const history = computed({ get: () => chat.history, set: v => { chat.history = v } })
const historyPage = computed({ get: () => chat.historyPage, set: v => { chat.historyPage = v } })
const selectedAttraction = computed({ get: () => chat.selectedAttraction, set: v => { chat.selectedAttraction = v } })
const plans = computed({ get: () => chat.plans, set: v => { chat.plans = v } })
const plan = computed({ get: () => chat.plan, set: v => { chat.plan = v } })
const dayId = computed({ get: () => chat.dayId, set: v => { chat.dayId = v } })
const actionNotice = computed({ get: () => chat.actionNotice, set: v => { chat.actionNotice = v } })
const suggestions = ['관광지는 어떻게 찾나요?', '여행 일정을 만들고 싶어요', '랜드마크는 어디서 보나요?']

function scrollLog() {
  if (log.value) log.value.scrollTop = log.value.scrollHeight
}

async function toggle(open, initialQuestion = '') {
  opened.value = open
  await nextTick()
  if (!open) {
    trigger.value?.focus({ preventScroll: true })
    return
  }
  if (typeof initialQuestion === 'string' && initialQuestion.trim()) {
    await send(initialQuestion)
  } else {
    scrollLog()
  }
  const smallScreen = window.matchMedia?.('(max-width: 690px)').matches
  const target = smallScreen ? closeButton.value : field.value
  target?.focus({ preventScroll: true })
}

async function runAction(action) {
  if (!auth.member || pending.value) return
  const session = chat.nextSession()
  const active = () => chat.isSession(session)
  pending.value = true
  error.value = ''
  try {
    await action(active)
  } catch (failure) {
    if (active()) error.value = failure.message
  } finally {
    if (active()) pending.value = false
  }
}

function showHistory(page = 0) {
  return runAction(async active => {
    const result = await auth.request(`/ai/conversations?conversationType=CHATBOT&page=${page}&size=20`)
    if (!active()) return
    history.value = result
    historyPage.value = page
  })
}

function replyMessage(reply) {
  return { text: reply.content, from: 'tripi', attractions: reply.recommendedAttractions,
    actions: reply.actions, sources: reply.sources, weather: reply.weatherEvidence }
}

function openConversation(id) {
  return runAction(async active => {
    const data = await auth.request(`/ai/conversations/${id}`)
    if (!active()) return
    chat.conversationId = id
    messages.value = data.messages.filter(item => ['USER', 'ASSISTANT'].includes(item.role))
      .map(item => item.role === 'USER' ? { text: item.content, from: 'user' } : replyMessage(item))
    history.value = null
    input.value = ''
    await nextTick()
    scrollLog()
  })
}

function newConversation() {
  chat.resetConversation()
}

function removeConversation(id) {
  if (!window.confirm('이 대화와 메시지를 삭제할까요?')) return
  return runAction(async active => {
    await auth.request(`/ai/conversations/${id}`, { method: 'DELETE' })
    if (!active()) return
    if (chat.conversationId === id) newConversation()
    else history.value = { ...history.value, content: history.value.content.filter(row => row.conversationId !== id) }
  })
}

function plannerLink(conditions) {
  const { regionId, startDate, endDate, travelerCount } = conditions || {}
  return { path: '/planner', query: { start: 'chat', regionId, startDate, endDate, travelerCount } }
}

function chooseAttraction(id) {
  return runAction(async active => {
    const available = []
    let page = 0
    let result
    do {
      result = await auth.request(`/plans?page=${page++}&size=100`)
      if (!active()) return
      available.push(...result.content)
    } while (result.hasNext)
    plans.value = available.filter(row => !['COMPLETED', 'CANCELLED'].includes(row.status))
    selectedAttraction.value = id
    actionNotice.value = ''
    plan.value = null
    dayId.value = ''
    await nextTick()
    scrollLog()
  })
}

function choosePlan(id) {
  plan.value = null
  dayId.value = ''
  if (!id) return
  return runAction(async active => {
    const result = await auth.request(`/plans/${id}`)
    if (active()) plan.value = result
  })
}

function addToPlan() {
  const target = plan.value
  const day = target?.days.find(row => String(row.dayId) === dayId.value)
  if (!day || !selectedAttraction.value) return
  return runAction(async active => {
    await auth.request(`/plans/${target.planId}/days/${day.dayId}/items`, {
      method: 'POST', body: { attractionId: selectedAttraction.value,
        visitOrder: day.items.length + 1, expectedVersion: target.version },
    })
    if (!active()) return
    selectedAttraction.value = null
    actionNotice.value = `${target.title} 일정에 추가했어요.`
  })
}

async function send(value) {
  const question = value.trim()
  if (!question || !auth.member || pending.value) return
  const session = chat.nextSession()
  pending.value = true
  error.value = ''
  input.value = question

  try {
    if (chat.conversationId === undefined) {
      const conversation = await auth.request('/ai/conversations', {
        method: 'POST', body: { conversationType: 'CHATBOT' },
      })
      if (!chat.isSession(session)) return
      chat.conversationId = conversation.conversationId
    }
    const reply = await auth.request(`/ai/conversations/${chat.conversationId}/messages`, {
      method: 'POST', body: { message: question },
    })
    if (!chat.isSession(session)) return
    chat.messages.push({ text: question, from: 'user' }, replyMessage(reply))
    input.value = ''
  } catch (failure) {
    if (chat.isSession(session)) error.value = failure.message
  } finally {
    if (chat.isSession(session)) {
      pending.value = false
      await nextTick()
      scrollLog()
    }
  }
}

async function focusInput(initialQuestion = '') {
  await nextTick()
  if (typeof initialQuestion === 'string' && initialQuestion.trim() && auth.member) {
    await send(initialQuestion)
  }
  field.value?.focus({ preventScroll: true })
  scrollLog()
}

watch(() => route.path, () => { opened.value = false })
defineExpose({
  open: (initial = '') => props.inline ? focusInput(initial) : toggle(true, initial),
  focusInput,
})
</script>

<template>
  <div class="tripi" :class="{ 'tripi--inline': inline }">
    <button
      v-if="!inline"
      ref="trigger"
      class="tripi-launch"
      :class="{ 'is-open': opened }"
      type="button"
      aria-label="TRIPBOT과 대화하기"
      title="TRIPBOT 데스크톱 도우미"
      :aria-expanded="opened"
      aria-controls="tripi-panel"
      @click="toggle(!opened)"
    >
      <OsIcon name="assistant" :size="14"/>
      <span class="tripi-launch-label">TRIPBOT</span>
    </button>
    <section
      v-show="inline || opened"
      :id="inline ? undefined : 'tripi-panel'"
      :class="inline ? 'tripi-inline-body' : 'tripi-window os-subwindow'"
      :aria-labelledby="inline ? undefined : 'tripi-title'"
      :aria-label="inline ? 'TRIPBOT 메인 화면 챗봇' : undefined"
      @keydown.esc.stop="!inline && toggle(false)"
    >
      <header v-if="!inline" class="os-subwindow__bar tripi-bar">
        <span class="tripi-bar__title">
          <OsIcon name="assistant" :size="16"/>
          <span id="tripi-title">TRIPBOT.chat · 여행 도우미</span>
        </span>
        <button
          ref="closeButton"
          type="button"
          class="tripi-close"
          aria-label="채팅 닫기"
          @click="toggle(false)"
        >
          <OsIcon name="close" :size="10"/>
        </button>
      </header>

      <div v-if="auth.member" class="tripi-tools">
        <button type="button" class="os-chip tripi-chip" :disabled="pending" @click="newConversation">새 대화</button>
        <button type="button" class="os-chip tripi-chip" :disabled="pending" @click="history ? history = null : showHistory()">대화 기록</button>
      </div>

      <div ref="log" class="tripi-log" role="log" aria-label="TRIPBOT 대화" aria-relevant="additions" tabindex="0">
        <template v-if="history">
          <p v-if="!history.content.length" class="os-meta">저장된 대화가 없어요.</p>
          <div v-for="item in history.content" :key="item.conversationId" class="tripi-history-row">
            <button type="button" class="os-btn os-btn--sm tripi-history-open" :disabled="pending" @click="openConversation(item.conversationId)">
              {{ item.title || '여행 상담' }}
            </button>
            <button type="button" class="os-btn os-btn--sm" :disabled="pending" @click="removeConversation(item.conversationId)">삭제</button>
          </div>
          <div v-if="historyPage || history.hasNext" class="tripi-history-pager">
            <button v-if="historyPage" type="button" class="os-btn os-btn--sm" :disabled="pending" @click="showHistory(historyPage - 1)">이전</button>
            <button v-if="history.hasNext" type="button" class="os-btn os-btn--sm" :disabled="pending" @click="showHistory(historyPage + 1)">다음</button>
          </div>
        </template>
        <template v-else>
          <div class="tripi-msg" data-from="tripi">
            <span class="tripi-msg__who">TRIPBOT</span>
            <p>안녕하세요! 여행 탐색, AI 일정 설계, 랜드마크 수집까지 도와드릴게요 ✨</p>
          </div>
          <div v-for="(message, index) in messages" :key="index" class="tripi-msg" :data-from="message.from">
            <span class="tripi-msg__who">{{ message.from === 'user' ? 'ME' : 'TRIPBOT' }}</span>
            <p>{{ message.text }}</p>
            <small v-if="message.weather?.forecast" class="tripi-meta">
              {{ message.weather.name }} 예보
              <template v-if="message.weather.forecast.temperature != null"> · {{ message.weather.forecast.temperature }}°C</template>
              <template v-if="message.weather.forecast.precipitationProbability != null"> · 강수확률 {{ message.weather.forecast.precipitationProbability }}%</template>
            </small>
            <small v-if="message.sources?.some(source => source.type === 'ATTRACTION_DATABASE')" class="tripi-meta">출처 · 관광지 데이터베이스</small>
            <small v-for="source in message.sources?.filter(source => source.type === 'RAG_DOCUMENT')" :key="source.resourceId" class="tripi-meta">참고 문서 · {{ source.title }}</small>
            <RouterLink
              v-for="place in message.attractions"
              :key="place.attractionId"
              class="os-btn os-btn--sm os-btn--primary tripi-link"
              :to="{ path: '/explore', query: { attractionId: place.attractionId } }"
              @click="opened = false"
            >
              {{ place.name }} 상세 보기 →
            </RouterLink>
            <template v-for="(action, actionIndex) in message.actions" :key="actionIndex">
              <RouterLink
                v-if="action.type === 'OPEN_PLANNER'"
                class="os-btn os-btn--sm os-btn--primary tripi-link"
                :to="plannerLink(action.conditions)"
                @click="opened = false"
              >
                여행 조건으로 AI 플래너 열기 →
              </RouterLink>
              <button
                v-else-if="action.type === 'ADD_ATTRACTION_TO_PLAN'"
                type="button"
                :disabled="pending"
                class="os-btn os-btn--sm tripi-link"
                @click="chooseAttraction(action.attractionId)"
              >
                {{ message.attractions?.find(place => place.attractionId === action.attractionId)?.name || '관광지' }} 일정에 추가
              </button>
            </template>
          </div>
          <form v-if="selectedAttraction" class="os-panel tripi-plan-form" @submit.prevent="addToPlan">
            <p v-if="!plans.length" class="os-meta">추가할 수 있는 여행 일정이 없어요.</p>
            <template v-else>
              <label class="tripi-field">
                <span>여행 일정</span>
                <select class="os-input" :disabled="pending" @change="choosePlan($event.target.value)">
                  <option value="">선택</option>
                  <option v-for="item in plans" :key="item.planId" :value="item.planId">{{ item.title }}</option>
                </select>
              </label>
              <label v-if="plan" class="tripi-field">
                <span>방문 날짜</span>
                <select v-model="dayId" class="os-input" :disabled="pending">
                  <option value="">선택</option>
                  <option v-for="day in plan.days" :key="day.dayId" :value="String(day.dayId)">{{ day.travelDate }}</option>
                </select>
              </label>
              <div class="tripi-plan-actions">
                <button type="submit" class="os-btn os-btn--sm os-btn--lime" :disabled="pending || !dayId">일정에 추가 확인</button>
                <button type="button" class="os-btn os-btn--sm" :disabled="pending" @click="selectedAttraction = null">닫기</button>
              </div>
            </template>
            <button v-if="!plans.length" type="button" class="os-btn os-btn--sm" :disabled="pending" @click="selectedAttraction = null">닫기</button>
          </form>
          <p v-if="actionNotice" class="os-meta" role="status">{{ actionNotice }}</p>
        </template>
        <p v-if="pending" class="os-meta" role="status">답변을 준비하고 있어요.</p>
        <p v-if="error" class="os-alert" role="alert">{{ error }}</p>
        <RouterLink v-if="!auth.member" class="os-btn os-btn--sm os-btn--primary tripi-link" to="/login" @click="opened = false">로그인하고 채팅하기 →</RouterLink>
      </div>

      <div v-if="auth.member && !history" class="tripi-suggestions" aria-label="빠른 질문">
        <button v-for="suggestion in suggestions" :key="suggestion" type="button" class="os-chip tripi-chip" :disabled="pending" @click="send(suggestion)">
          {{ suggestion }}
        </button>
      </div>

      <form v-if="auth.member && !history" class="tripi-composer" @submit.prevent="send(input)">
        <input
          ref="field"
          v-model="input"
          class="os-input"
          :readonly="pending"
          aria-label="TRIPBOT에게 보낼 메시지"
          maxlength="300"
          placeholder="Messages…"
        >
        <button class="os-btn os-btn--lime" :disabled="pending || !input.trim()">GO!</button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.tripi { position: relative; flex: none; }
.tripi--inline {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.tripi-inline-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  color: var(--os-ink);
}
.tripi--inline .tripi-log {
  padding: 9px 10px;
  gap: 7px;
}
.tripi--inline .tripi-msg {
  font-size: 12px;
  padding: 6px 9px;
}
.tripi--inline .tripi-tools {
  padding: 5px 8px;
}
.tripi--inline .tripi-suggestions {
  padding: 5px 8px;
}
.tripi--inline .tripi-composer {
  padding: 6px 8px;
}
.tripi--inline .tripi-composer .os-input {
  min-height: 28px;
  padding: 3px 10px;
  font-size: 12px;
}
.tripi--inline .tripi-composer .os-btn {
  min-height: 28px;
  padding: 0 10px;
  font-size: 11.5px;
}

.tripi-launch {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 24px;
  padding: 0 9px;
  border: 1px solid rgba(255, 255, 255, .52);
  border-radius: 999px;
  background: rgba(233, 255, 110, .92);
  color: var(--os-ink);
  font-size: 11.5px;
  font-weight: 750;
  text-shadow: none;
}
.tripi-launch:hover,
.tripi-launch.is-open {
  background: var(--os-white);
  border-color: var(--os-white);
}

.tripi-window {
  position: fixed;
  right: 14px;
  bottom: calc(var(--os-dock-h) + 18px);
  width: min(360px, calc(100vw - 28px));
  height: min(460px, calc(100vh - var(--os-topbar-h) - var(--os-dock-h) - 36px));
  display: flex;
  flex-direction: column;
  z-index: 720;
  text-shadow: none;
  color: var(--os-ink);
}

.tripi-bar__title { display: inline-flex; align-items: center; gap: 7px; }
.tripi-close {
  display: inline-flex; align-items: center; justify-content: center;
  width: 20px; height: 20px; padding: 0;
  border: 1px solid rgba(255, 255, 255, .75); border-radius: 4px;
  background: linear-gradient(180deg, #ffa4b6 0%, #f05576 100%);
  color: var(--os-white);
}
.tripi-close:hover { filter: brightness(1.08); }

.tripi-log {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 9px;
  background: linear-gradient(180deg, #f6fbff 0%, #eaf4ff 100%);
}

.tripi-msg {
  max-width: 88%;
  padding: 8px 11px;
  border: 1px solid var(--os-lime-border);
  border-radius: 11px 11px 11px 3px;
  background: var(--os-lime-soft);
  box-shadow: 0 2px 6px rgba(24, 58, 138, .08);
  font-size: 13px;
  display: grid;
  gap: 4px;
}
.tripi-msg p {
  white-space: pre-line;
  overflow-wrap: anywhere;
  line-height: 1.5;
}
.tripi-msg[data-from='user'] {
  align-self: flex-end;
  border-color: var(--os-sky-300);
  border-radius: 11px 11px 3px 11px;
  background: var(--os-white);
}
.tripi-meta {
  font-size: 11px;
  color: var(--os-ink-3);
}
.tripi-tools {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  padding: 6px 10px;
  border-bottom: 1px solid var(--os-line-soft);
  background: var(--os-sky-50);
}
.tripi-history-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.tripi-history-open {
  flex: 1;
  justify-content: flex-start;
  overflow: hidden;
  text-overflow: ellipsis;
}
.tripi-history-pager {
  display: flex;
  justify-content: center;
  gap: 6px;
  margin-top: 4px;
}
.tripi-plan-form {
  display: grid;
  gap: 8px;
  padding: 10px;
}
.tripi-field {
  display: grid;
  gap: 4px;
  font-size: 12px;
  font-weight: 600;
}
.tripi-plan-actions {
  display: flex;
  gap: 6px;
}
.tripi-msg__who {
  font-family: var(--os-font-pixel);
  font-size: 9.5px;
  color: var(--os-blue-700);
}
.tripi-link { justify-self: start; margin-top: 2px; }

.tripi-suggestions {
  display: flex; flex-wrap: wrap; gap: 5px;
  padding: 8px 10px; border-top: 1px solid var(--os-line-soft); background: var(--os-white);
}
.tripi-chip { min-height: 24px; padding: 0 9px; font-size: 11.5px; }

.tripi-composer {
  display: flex; gap: 6px; padding: 8px 10px;
  border-top: 1px solid var(--os-line);
  background: linear-gradient(180deg, #eef6ff, #dcebff);
}
.tripi-composer .os-input { min-height: 30px; padding: 4px 10px; border-radius: 999px; font-size: 13px; }

@media (max-width: 640px) {
  .tripi-launch-label { display: none; }
}
</style>
