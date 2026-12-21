<script setup>
import { nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import OsIcon from './os/OsIcon.vue'

const route = useRoute()
const opened = ref(false)
const input = ref('')
const trigger = ref(null)
const field = ref(null)
const closeButton = ref(null)
const log = ref(null)
const messages = ref([])
const suggestions = ['관광지는 어떻게 찾나요?', '여행 일정을 만들고 싶어요', '랜드마크는 어디서 보나요?']

function answer(question) {
  if (/랜드마크|여행 공간|꾸미기/.test(question)) {
    return { text: '나의 여행 지도에서 수집한 랜드마크를 확인하고 지도에 배치해 볼 수 있어요.', path: '/island', label: '나의 여행 지도 열기' }
  }
  if (/일정|계획|플래너/.test(question)) {
    return { text: 'AI 여행 플래너에서 지역과 기간을 고르면 맞춤 일정을 바로 설계하고 저장할 수 있어요.', path: '/planner', label: 'AI 플래너 열기' }
  }
  return { text: '여행 탐색기에서 이름이나 지역으로 검색해 보세요. 선택한 관광지는 지도에도 바로 표시돼요.', path: '/explore', label: '여행 탐색기 열기' }
}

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

async function send(value) {
  const question = value.trim()
  if (!question) return
  messages.value.push({ text: question, from: 'user' }, { ...answer(question), from: 'tripi' })
  input.value = ''
  await nextTick()
  scrollLog()
}

watch(() => route.path, () => { opened.value = false })
defineExpose({ open: (initial = '') => toggle(true, initial) })
</script>

<template>
  <div class="tripi">
    <button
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
      v-show="opened"
      id="tripi-panel"
      class="tripi-window os-subwindow"
      aria-labelledby="tripi-title"
      @keydown.esc.stop="toggle(false)"
    >
      <header class="os-subwindow__bar tripi-bar">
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

      <div ref="log" class="tripi-log" role="log" aria-label="TRIPBOT 대화" aria-relevant="additions" tabindex="0">
        <div class="tripi-msg" data-from="tripi">
          <span class="tripi-msg__who">TRIPBOT</span>
          <p>안녕하세요! 여행 탐색, AI 일정 설계, 랜드마크 수집까지 도와드릴게요 ✨</p>
        </div>
        <div v-for="(message, index) in messages" :key="index" class="tripi-msg" :data-from="message.from">
          <span class="tripi-msg__who">{{ message.from === 'user' ? 'ME' : 'TRIPBOT' }}</span>
          <p>{{ message.text }}</p>
          <RouterLink v-if="message.path" :to="message.path" class="os-btn os-btn--sm os-btn--primary tripi-link" @click="opened = false">
            {{ message.label }} →
          </RouterLink>
        </div>
      </div>

      <div class="tripi-suggestions" aria-label="빠른 질문">
        <button v-for="suggestion in suggestions" :key="suggestion" type="button" class="os-chip tripi-chip" @click="send(suggestion)">
          {{ suggestion }}
        </button>
      </div>

      <form class="tripi-composer" @submit.prevent="send(input)">
        <input
          ref="field"
          v-model="input"
          class="os-input"
          aria-label="TRIPBOT에게 보낼 메시지"
          maxlength="300"
          placeholder="Messages…"
        >
        <button class="os-btn os-btn--lime" :disabled="!input.trim()">GO!</button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.tripi { position: relative; flex: none; }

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
.tripi-msg[data-from='user'] {
  align-self: flex-end;
  border-color: var(--os-sky-300);
  border-radius: 11px 11px 3px 11px;
  background: var(--os-white);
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
