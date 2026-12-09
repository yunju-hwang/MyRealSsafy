<script setup>
import { nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const opened = ref(false)
const input = ref('')
const trigger = ref(null)
const field = ref(null)
const closeButton = ref(null)
const log = ref(null)
const panel = ref(null)
const panelStyle = ref({})
const messages = ref([])
const avatar = import.meta.env.BASE_URL + 'tripi-avatar.png'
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

function positionPanel() {
  if (!opened.value || !trigger.value || !panel.value) return
  const rect = trigger.value.getBoundingClientRect()
  const viewport = document.documentElement.clientWidth
  const mobile = viewport <= 760
  panelStyle.value = {
    '--tripi-panel-left': (mobile ? viewport - panel.value.offsetWidth - 12 : Math.min(rect.right + 12, viewport - panel.value.offsetWidth - 12)) + 'px',
    '--tripi-panel-top': (mobile ? Math.max(12, rect.top - panel.value.offsetHeight - 10) : Math.max(75, Math.min(rect.top - 8, window.innerHeight - panel.value.offsetHeight - 12))) + 'px',
  }
}

async function toggle(open) {
  opened.value = open
  await nextTick()
  if (!open) {
    trigger.value?.focus({ preventScroll: true })
    return
  }
  positionPanel()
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
onMounted(() => window.addEventListener('resize', positionPanel))
onUnmounted(() => window.removeEventListener('resize', positionPanel))
</script>

<template>
  <div class="tripi" :style="panelStyle">
    <button ref="trigger" class="tripi-launch" type="button" aria-label="My Real SSAFY 여행 도우미" :aria-expanded="opened" aria-controls="tripi-panel" @click="toggle(!opened)">
      <img class="tripi-avatar" :src="avatar" alt="">
    </button>
    <section v-show="opened" id="tripi-panel" ref="panel" class="tripi-window" aria-labelledby="tripi-title" @keydown.esc.stop="toggle(false)">
      <div class="tripi-bar">
        <img class="tripi-avatar" :src="avatar" alt="">
        <div><h2 id="tripi-title">My Real SSAFY 여행 도우미</h2><p>관광지부터 나만의 일정까지 · 시연 모드</p></div>
        <button ref="closeButton" type="button" class="tripi-close" aria-label="채팅 닫기" @click="toggle(false)">×</button>
      </div>
      <div ref="log" class="tripi-log" role="log" aria-label="트리피 대화" aria-relevant="additions" tabindex="0">
        <div class="tripi-message" data-from="tripi">
          <b>트리피</b><p>안녕하세요! 관광지 찾기, 일정 만들기, 랜드마크 둘러보기를 도와드려요.</p>
        </div>
        <div v-for="(message, index) in messages" :key="index" class="tripi-message" :data-from="message.from">
          <b>{{ message.from === 'user' ? '나' : '트리피' }}</b><p>{{ message.text }}</p>
          <RouterLink v-if="message.path" :to="message.path" class="tripi-result-link" @click="opened = false">{{ message.label }} →</RouterLink>
        </div>
      </div>
      <div class="tripi-suggestions" aria-label="빠른 질문">
        <button v-for="suggestion in suggestions" :key="suggestion" type="button" @click="send(suggestion)">{{ suggestion }}</button>
      </div>
      <form class="tripi-composer" @submit.prevent="send(input)">
        <input ref="field" v-model="input" aria-label="트리피에게 보낼 메시지" maxlength="300" placeholder="여행에 대해 물어보세요">
        <button class="primary" :disabled="!input.trim()">보내기</button>
      </form>
    </section>
  </div>
</template>

<style scoped>
.tripi { position:relative; z-index:5; width:max-content; margin:5px 0 0 16px; }
.tripi-launch { display:grid; place-items:center; width:73px; height:73px; padding:0; border-radius:50%; background:transparent; }
.tripi-avatar { width:49px; height:49px; display:block; object-fit:contain; flex:none; }
.tripi-launch .tripi-avatar { width:100%; height:100%; transition:transform 160ms ease; }
.tripi-launch:hover .tripi-avatar { transform:translateY(-2px); }
@media (prefers-reduced-motion:reduce) { .tripi-launch .tripi-avatar { transition:none; transform:none; } }
.tripi-window { position:fixed; top:var(--tripi-panel-top, 78px); left:var(--tripi-panel-left, 170px); width:min(390px,calc(100vw - 28px)); max-height:min(510px,calc(100dvh - 100px)); display:flex; flex-direction:column; background:#fff; border:1px solid #a9c1f4; border-radius:17px; box-shadow:0 15px 48px #203a7540; overflow:hidden; }
.tripi-bar { display:flex; align-items:center; gap:9px; padding:10px 12px; border-bottom:1px solid #e4edfa; }
.tripi-bar h2 { font-size:16px; }
.tripi-bar p { font-size:11px; color:#485a75; }
.tripi-close { margin-left:auto; width:40px; height:40px; border-radius:9px; color:#344f79; font-size:24px; line-height:1; }
.tripi-close:hover { background:#edf2ff; }
.tripi-log { flex:1 1 220px; min-height:90px; display:flex; flex-direction:column; align-items:flex-start; gap:9px; overflow:auto; overscroll-behavior:contain; padding:12px; }
.tripi-message { flex:none; max-width:91%; display:grid; gap:3px; padding:8px 11px; background:#f0f5ff; border-radius:4px 12px 12px 12px; color:#182e50; }
.tripi-message b { font-size:11px; }
.tripi-message p { color:inherit; overflow-wrap:anywhere; line-height:1.45; }
.tripi-message[data-from="user"] { align-self:flex-end; color:#fff; background:#194ff2; border-radius:12px 4px 12px 12px; }
.tripi-message[data-from="user"] > p { color:#fff; }
.tripi-result-link { color:#1546c7; text-decoration:underline; text-underline-offset:3px; font-weight:700; width:fit-content; font-size:12px; }
.tripi-suggestions { display:flex; flex-wrap:wrap; gap:5px; padding:4px 11px 7px; }
.tripi-suggestions button { flex:none; min-height:33px; padding:4px 8px; color:#1943ac; border:1px solid #c7d9fa; border-radius:20px; background:#fff; font-size:11px; white-space:nowrap; }
.tripi-suggestions button:hover { background:#ebf2ff; }
.tripi-composer { display:grid; grid-template-columns:minmax(0,1fr) auto; gap:6px; padding:9px 11px; border-top:1px solid #e4edfa; }
.tripi-composer input { min-width:0; width:100%; border:1px solid #bfd1ef; border-radius:9px; padding:7px 9px; color:#142747; background:#fff; }
.tripi-composer .primary { min-height:40px; padding-inline:12px; }
@media (max-width:760px) {
  .tripi { position:fixed; right:12px; bottom:12px; margin:0; }
  .tripi .tripi-launch { width:61px; height:61px; }
  .tripi-window { max-height:min(440px,calc(100dvh - 92px)); }
  .tripi-composer input { font-size:16px; }
}
</style>
