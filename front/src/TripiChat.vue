<script setup>
import { nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAuth } from './stores/auth'

const route = useRoute()
const auth = useAuth()
const opened = ref(false)
const input = ref('')
const trigger = ref(null)
const field = ref(null)
const closeButton = ref(null)
const log = ref(null)
const messages = ref([])
const pending = ref(false)
const error = ref('')
const history = ref(null)
const historyPage = ref(0)
const selectedAttraction = ref(null)
const plans = ref([])
const plan = ref(null)
const dayId = ref('')
const actionNotice = ref('')
let conversationId
let sessionVersion = 0
const avatar = import.meta.env.BASE_URL + 'tripbit-robot.png'
const suggestions = ['관광지는 어떻게 찾나요?', '여행 일정을 만들고 싶어요', '랜드마크는 어디서 보나요?']

watch(() => auth.member?.memberId, () => {
  sessionVersion++
  conversationId = undefined
  messages.value = []
  input.value = ''
  error.value = ''
  pending.value = false
  history.value = null
  selectedAttraction.value = null
  plans.value = []
  plan.value = null
  dayId.value = ''
  actionNotice.value = ''
}, { flush: 'sync' })

function scrollLog() {
  if (log.value) log.value.scrollTop = log.value.scrollHeight
}

async function toggle(open) {
  opened.value = open
  await nextTick()
  if (!open) {
    trigger.value?.focus({ preventScroll: true })
    return
  }
  scrollLog()
  const smallScreen = window.matchMedia?.('(max-width: 690px)').matches
  const target = smallScreen ? closeButton.value : field.value
  target?.focus({ preventScroll: true })
}

async function runAction(action) {
  if (!auth.member || pending.value) return
  const session = sessionVersion
  const active = () => session === sessionVersion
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
    conversationId = id
    messages.value = data.messages.filter(item => ['USER', 'ASSISTANT'].includes(item.role))
      .map(item => item.role === 'USER' ? { text: item.content, from: 'user' } : replyMessage(item))
    history.value = null
    input.value = ''
    await nextTick()
    scrollLog()
  })
}

function newConversation() {
  conversationId = undefined
  messages.value = []
  input.value = ''
  error.value = ''
  history.value = null
  selectedAttraction.value = null
  actionNotice.value = ''
}

function removeConversation(id) {
  if (!window.confirm('이 대화와 메시지를 삭제할까요?')) return
  return runAction(async active => {
    await auth.request(`/ai/conversations/${id}`, { method: 'DELETE' })
    if (!active()) return
    if (conversationId === id) newConversation()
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
  const session = sessionVersion
  pending.value = true
  error.value = ''
  input.value = question

  try {
    if (conversationId === undefined) {
      const conversation = await auth.request('/ai/conversations', {
        method: 'POST', body: { conversationType: 'CHATBOT' },
      })
      if (session !== sessionVersion) return
      conversationId = conversation.conversationId
    }
    const reply = await auth.request(`/ai/conversations/${conversationId}/messages`, {
      method: 'POST', body: { message: question },
    })
    if (session !== sessionVersion) return
    messages.value.push({ text: question, from: 'user' }, replyMessage(reply))
    input.value = ''
  } catch (failure) {
    if (session === sessionVersion) error.value = failure.message
  } finally {
    if (session === sessionVersion) {
      pending.value = false
      await nextTick()
      scrollLog()
    }
  }
}

watch(() => route.path, () => { opened.value = false })
defineExpose({ open: () => toggle(true) })
</script>

<template>
  <div class="tripi">
    <button ref="trigger" class="tripi-launch" type="button" aria-label="TRIPBOT과 대화하기" title="TRIPBOT과 대화하기" :aria-expanded="opened" aria-controls="tripi-panel" @click="toggle(!opened)">
      <slot name="launch-avatar"><img class="tripi-avatar" :src="avatar" alt=""></slot>
      <span class="tripi-launch-label">TRIPBOT</span>
    </button>
    <section v-show="opened" id="tripi-panel" class="tripi-window" aria-labelledby="tripi-title" @keydown.esc.stop="toggle(false)">
      <div class="tripi-bar">
        <img class="tripi-avatar" :src="avatar" alt="">
        <div><h2 id="tripi-title">TRIPBOT</h2><p>여행 상담 채팅</p></div>
        <button ref="closeButton" type="button" class="tripi-close" aria-label="채팅 닫기" @click="toggle(false)">×</button>
      </div>
      <div v-if="auth.member" class="tripi-suggestions">
        <button type="button" :disabled="pending" @click="newConversation">새 대화</button>
        <button type="button" :disabled="pending" @click="history ? history = null : showHistory()">대화 기록</button>
      </div>
      <div ref="log" class="tripi-log" role="log" aria-label="TRIPBOT 대화" aria-relevant="additions" tabindex="0">
        <template v-if="history">
          <p v-if="!history.content.length">저장된 대화가 없어요.</p>
          <div v-for="item in history.content" :key="item.conversationId" class="actions">
            <button type="button" :disabled="pending" @click="openConversation(item.conversationId)">{{ item.title || '여행 상담' }}</button>
            <button type="button" :disabled="pending" @click="removeConversation(item.conversationId)">삭제</button>
          </div>
          <div class="actions">
            <button v-if="historyPage" type="button" :disabled="pending" @click="showHistory(historyPage - 1)">이전</button>
            <button v-if="history.hasNext" type="button" :disabled="pending" @click="showHistory(historyPage + 1)">다음</button>
          </div>
        </template>
        <template v-else>
        <div class="tripi-message" data-from="tripi">
          <b>TRIPBOT</b><p>관광지 찾기, 일정 만들기, 랜드마크 둘러보기를 도와드려요.</p>
        </div>
        <div v-for="(message, index) in messages" :key="index" class="tripi-message" :data-from="message.from">
          <b>{{ message.from === 'user' ? '나' : 'TRIPBOT' }}</b><p>{{ message.text }}</p>
          <small v-if="message.weather?.forecast">
            {{ message.weather.name }} 예보
            <template v-if="message.weather.forecast.temperature != null"> · {{ message.weather.forecast.temperature }}°C</template>
            <template v-if="message.weather.forecast.precipitationProbability != null"> · 강수확률 {{ message.weather.forecast.precipitationProbability }}%</template>
          </small>
          <small v-if="message.sources?.some(source => source.type === 'ATTRACTION_DATABASE')">출처 · 관광지 데이터베이스</small>
          <small v-for="source in message.sources?.filter(source => source.type === 'RAG_DOCUMENT')" :key="source.resourceId">참고 문서 · {{ source.title }}</small>
          <RouterLink v-for="place in message.attractions" :key="place.attractionId"
            class="tripi-result-link" :to="{ path: '/explore', query: { attractionId: place.attractionId } }"
            @click="opened = false">{{ place.name }} 상세 보기 →</RouterLink>
          <template v-for="(action, actionIndex) in message.actions" :key="actionIndex">
            <RouterLink v-if="action.type === 'OPEN_PLANNER'" class="tripi-result-link"
              :to="plannerLink(action.conditions)" @click="opened = false">여행 조건으로 항로 설계하기 →</RouterLink>
            <button v-else-if="action.type === 'ADD_ATTRACTION_TO_PLAN'" type="button" :disabled="pending"
              class="tripi-result-link" @click="chooseAttraction(action.attractionId)">
              {{ message.attractions?.find(place => place.attractionId === action.attractionId)?.name || '관광지' }} 일정에 추가
            </button>
          </template>
        </div>
        <form v-if="selectedAttraction" class="stack" @submit.prevent="addToPlan">
          <p v-if="!plans.length">추가할 수 있는 여행 일정이 없어요.</p>
          <template v-else>
            <label class="field">여행 일정
              <select :disabled="pending" @change="choosePlan($event.target.value)">
                <option value="">선택</option>
                <option v-for="item in plans" :key="item.planId" :value="item.planId">{{ item.title }}</option>
              </select>
            </label>
            <label v-if="plan" class="field">방문 날짜
              <select v-model="dayId" :disabled="pending">
                <option value="">선택</option>
                <option v-for="day in plan.days" :key="day.dayId" :value="String(day.dayId)">{{ day.travelDate }}</option>
              </select>
            </label>
            <button type="submit" :disabled="pending || !dayId">일정에 추가 확인</button>
          </template>
          <button type="button" :disabled="pending" @click="selectedAttraction = null">닫기</button>
        </form>
        <p v-if="actionNotice" role="status">{{ actionNotice }}</p>
        </template>
        <p v-if="pending" role="status">답변을 준비하고 있어요.</p>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <RouterLink v-if="!auth.member" class="tripi-result-link" to="/login">로그인하고 채팅하기 →</RouterLink>
      </div>
      <div v-if="auth.member && !history" class="tripi-suggestions" aria-label="빠른 질문">
        <button v-for="suggestion in suggestions" :key="suggestion" type="button" :disabled="pending" @click="send(suggestion)">{{ suggestion }}</button>
      </div>
      <form v-if="auth.member && !history" class="tripi-composer" @submit.prevent="send(input)">
        <input ref="field" v-model="input" :readonly="pending" aria-label="TRIPBOT에게 보낼 메시지" maxlength="300" placeholder="여행에 대해 물어보세요">
        <button class="primary" :disabled="pending || !input.trim()">보내기</button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.tripi { position: relative; flex: none; }

.tripi-launch {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 38px;
  padding: 3px 13px 3px 5px;
  border-radius: 999px;
  border: 1px solid var(--tb-border);
  background: var(--tb-surface-soft);
  color: var(--tb-ink);
  box-shadow: var(--tb-shadow-sm);
  transition: transform 180ms cubic-bezier(0.22, 1, 0.36, 1), border-color 180ms ease, box-shadow 180ms ease, background 180ms ease;
}
.tripi-launch:hover,
.tripi-launch[aria-expanded="true"] {
  border-color: var(--tb-border);
  background: var(--tb-surface-soft);
  box-shadow: var(--tb-shadow-sm);
  transform: translateY(-1px);
}
.tripi-launch .tripi-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
  background: var(--tb-surface-soft);
  border: 1.5px solid var(--tb-border);
}
.tripi-launch-label {
  font-size: 12.5px;
  font-weight: 800;
  letter-spacing: 0.02em;
  color: var(--tb-ink);
}

.tripi-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: block;
  object-fit: cover;
  flex: none;
  background: var(--tb-surface-soft);
  border: 2px solid var(--tb-border);
  box-shadow: var(--tb-shadow-sm);
}

.tripi-window {
  position: fixed;
  top: 76px;
  right: clamp(12px, 2.4vw, 28px);
  z-index: 60;
  width: min(390px, calc(100vw - 24px));
  max-height: min(540px, calc(100dvh - 96px));
  display: flex;
  flex-direction: column;
  background: var(--tb-surface-soft);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border: 1px solid var(--tb-border);
  border-radius: 22px;
  box-shadow: var(--tb-shadow-sm);
  overflow: hidden;
}

.tripi-bar {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 13px 14px 13px 16px;
  background: var(--tb-surface-soft);
  border-bottom: 1px solid var(--tb-border);
}
.tripi-bar h2 {
  color: var(--tb-ink);
  font-size: 15.5px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.tripi-bar p {
  font-size: 11.5px;
  color: var(--tb-ink);
  margin-top: 1px;
}
.tripi-close {
  margin-left: auto;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--tb-ink);
  background: var(--tb-surface-soft);
  border: 1px solid var(--tb-border);
  font-size: 20px;
  line-height: 1;
  transition: background 150ms ease, color 150ms ease;
}
.tripi-close:hover {
  background: var(--tb-surface-soft);
  color: var(--tb-ink);
}

.tripi-log {
  flex: 1 1 220px;
  min-height: 120px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  overflow: auto;
  overscroll-behavior: contain;
  padding: 14px 15px;
  background: var(--tb-surface-soft);
}

.tripi-message {
  flex: none;
  max-width: 88%;
  display: grid;
  gap: 4px;
  padding: 10px 13px;
  background: var(--tb-surface-soft);
  border: 1px solid var(--tb-border);
  border-radius: 4px 16px 16px 16px;
  color: var(--tb-ink);
  box-shadow: var(--tb-shadow-sm);
}
.tripi-message b {
  font-size: 11px;
  font-weight: 800;
  color: var(--tb-ink);
}
.tripi-message p {
  white-space: pre-line;
  color: inherit;
  font-size: 13px;
  overflow-wrap: anywhere;
  line-height: 1.5;
}
.tripi-message[data-from="user"] {
  align-self: flex-end;
  color: var(--tb-ink);
  background: var(--tb-surface-soft);
  border-color: transparent;
  border-radius: 16px 4px 16px 16px;
  box-shadow: var(--tb-shadow-sm);
}
.tripi-message[data-from="user"] b { color: var(--tb-ink); }
.tripi-message[data-from="user"] > p { color: var(--tb-ink); }

.tripi-result-link {
  display: inline-flex;
  align-items: center;
  margin-top: 3px;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--tb-surface-soft);
  color: var(--tb-ink);
  font-weight: 700;
  width: fit-content;
  font-size: 12px;
}
.tripi-result-link:hover { background: var(--tb-surface-soft); }

.tripi-suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px 13px;
  background: var(--tb-surface-soft);
  border-top: 1px solid var(--tb-border);
}
.tripi-suggestions button {
  flex: none;
  min-height: 30px;
  padding: 4px 10px;
  color: var(--tb-ink);
  border: 1px solid var(--tb-border);
  border-radius: 999px;
  background: var(--tb-surface-soft);
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
  transition: background 150ms ease, border-color 150ms ease;
}
.tripi-suggestions button:hover {
  background: var(--tb-surface-soft);
  border-color: var(--tb-border);
}

.tripi-composer {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  padding: 10px 13px;
  background: var(--tb-surface-soft);
  border-top: 1px solid var(--tb-border);
}
.tripi-composer input {
  min-width: 0;
  width: 100%;
  min-height: 38px;
  border: 1px solid var(--tb-border);
  border-radius: 999px;
  padding: 7px 14px;
  font-size: 13px;
  color: var(--tb-ink);
  background: var(--tb-surface-soft);
}
.tripi-composer input:focus {
  background: var(--tb-surface-soft);
  border-color: var(--tb-border);
  outline: none;
  box-shadow: var(--tb-shadow-sm);
}
.tripi-composer .primary {
  min-height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  font-size: 13px;
}

@media (max-width: 760px) {
  .tripi-launch-label { display: none; }
  .tripi-launch { padding: 3px; }
  .tripi-window { top: 68px; max-height: min(460px, calc(100dvh - 84px)); }
  .tripi-composer input { font-size: 16px; }
}
</style>
