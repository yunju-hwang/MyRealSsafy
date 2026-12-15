<script setup>
import { nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const opened = ref(false)
const input = ref('')
const trigger = ref(null)
const field = ref(null)
const closeButton = ref(null)
const log = ref(null)
const messages = ref([])
const avatar = import.meta.env.BASE_URL + 'tripbit-robot.png'
const suggestions = ['관광지는 어떻게 찾나요?', '여행 일정을 만들고 싶어요', '랜드마크는 어디서 보나요?']

function answer(question) {
  if (/랜드마크|여행 공간|꾸미기/.test(question)) {
    return { text: '나의 여행 공간에서 랜드마크 보관함과 도감을 둘러보고, 스카이 스타디움에 오브젝트를 배치해 보세요.', path: '/island', label: '나의 여행 공간 열기' }
  }
  if (/일정|계획|플래너/.test(question)) {
    return { text: '여행 플래너에서 취향 테스트를 시작해 보세요. 지역과 기간을 고르면 예시 일정을 만들고 저장할 수 있어요.', path: '/planner', label: '여행 플래너 열기' }
  }
  return { text: '관광지 탐색에서 이름이나 지역으로 검색해 보세요. 결과를 고르면 지도에도 같은 장소가 표시돼요.', path: '/explore', label: '관광지 탐색 열기' }
}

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

async function send(value) {
  const question = value.trim()
  if (!question) return
  messages.value.push({ text: question, from: 'user' }, { ...answer(question), from: 'tripi' })
  input.value = ''
  await nextTick()
  scrollLog()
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
        <div><h2 id="tripi-title">TRIPBOT</h2><p>여행 상담 채팅 · 시연 모드</p></div>
        <button ref="closeButton" type="button" class="tripi-close" aria-label="채팅 닫기" @click="toggle(false)">×</button>
      </div>
      <div ref="log" class="tripi-log" role="log" aria-label="TRIPBOT 대화" aria-relevant="additions" tabindex="0">
        <div class="tripi-message" data-from="tripi">
          <b>TRIPBOT</b><p>관광지 찾기, 일정 만들기, 랜드마크 둘러보기를 도와드려요.</p>
        </div>
        <div v-for="(message, index) in messages" :key="index" class="tripi-message" :data-from="message.from">
          <b>{{ message.from === 'user' ? '나' : 'TRIPBOT' }}</b><p>{{ message.text }}</p>
          <RouterLink v-if="message.path" :to="message.path" class="tripi-result-link" @click="opened = false">{{ message.label }} →</RouterLink>
        </div>
      </div>
      <div class="tripi-suggestions" aria-label="빠른 질문">
        <button v-for="suggestion in suggestions" :key="suggestion" type="button" @click="send(suggestion)">{{ suggestion }}</button>
      </div>
      <form class="tripi-composer" @submit.prevent="send(input)">
        <input ref="field" v-model="input" aria-label="TRIPBOT에게 보낼 메시지" maxlength="300" placeholder="여행에 대해 물어보세요">
        <button class="primary" :disabled="!input.trim()">보내기</button>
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
