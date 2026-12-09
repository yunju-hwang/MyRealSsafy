<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { analyze, initConditions, normalizeAnswers, questions } from './data'
import { copy, createItinerary, durationLabel } from './itinerary'
import { commitTrips, readLocal, savedTrips, writeLocal } from './storage'
import ChoiceArt from './ChoiceArt.vue'
import TripConditions from './TripConditions.vue'
import TripResult from './TripResult.vue'
import './planner.css'

const profileKey = 'enjoytrip.planner.profile.v1'
const latestKey = 'enjoytrip.planner.latest.v1'
const storedProfile = readLocal(profileKey, null)
const savedProfile = ref(storedProfile && normalizeAnswers(storedProfile))
const latest = ref(readLocal(latestKey, null))
const artwork = import.meta.env.BASE_URL + 'travel-island.svg'
const latestSavedTrip = computed(() => latest.value?.saved
  ? savedTrips.find(item => item.plannerId === latest.value.savedId)
  : null)
const latestWasEdited = computed(() => {
  const savedTrip = latestSavedTrip.value
  if (!savedTrip) return false
  const { trip, itinerary } = latest.value
  return savedTrip.title !== trip.region + '에서 보내는 ' + durationLabel(trip.days)
    || JSON.stringify(savedTrip.days) !== JSON.stringify(itinerary.map(day => day.stops.map(stop => stop.name)))
})
const stage = ref('welcome')
const questionIndex = ref(0)
const answers = ref(copy(savedProfile.value || {}))
const trip = ref(null)
const itinerary = ref([])
const focusedStep = ref(null)
const dragged = ref(null)
const variant = ref(0)
const preparing = ref(0)
const notice = ref('')
const savedId = ref(null)
const saved = ref(false)
let timer
let loadingWasResult = false

const question = computed(() => questions[questionIndex.value])
const profile = computed(() => analyze(answers.value))
const selected = computed(() => answers.value[questionIndex.value] || [])
const isRank = computed(() => questionIndex.value === questions.length - 1)
const phase = computed(() => ({ welcome: 0, quiz: 1, profile: 2, conditions: 3, loading: 4, result: 4 })[stage.value])
const labels = ['취향 탐색', '여행 유형', '여행 만들기', '일정 완성']
const symbols = [
  ['🎒', '💞', '🧑‍🤝‍🧑', '🏡', '☕', '🐕', '🚌', '🧭', '🧸'],
  ['🌿', '🍜', '🧗', '📸', '🏯', '🛍️', '🌄', '🚣', '🗼'],
  ['🪙', '🧺', '🎟️', '💎', '🍽️', '🛏️', '🎡', '🏷️', '📝'],
  ['🍃', '☕', '🚶', '⚡', '🏡', '🌤️', '🌅', '🗓️', '🧭'],
  ['🌊', '⛰️', '🌃', '🏡', '☕', '🏯', '🧺', '🎡', '🗼'],
  ['🗓️', '📍', '🧭', '🗺️', '🚆', '🤝', '☔', '🛣️', '💬'],
  ['🍚', '🍽️', '🍢', '🥘', '🍰', '🥂', '🥙', '🧺', '🌽'],
  ['🍜', '🛏️', '🗺️', '🥾', '🌿', '📷', '🪙', '🚆', '🤝'],
]
const scores = ['힐링', '미식', '모험', '계획성', '절약']
const preparations = ['여행 취향 분석 중', '어울리는 관광지 탐색 중', '효율적인 이동 동선 구성 중', '예상 여행 비용 계산 중', '나만의 여행 일정 완성 중']
const typeSymbols = {
  '여유로운 낭만 수집가': '🌿', '위장이 이끄는 여행가': '🍜', '지갑 지킴이 탐험대': '🪙',
  '오늘만 사는 부르주아': '💎', '분 단위 여행 설계자': '🗓️', '발길 닿는 대로 방랑자': '🧭',
  '전국 도감 정복자': '🗼', '셔터를 멈출 수 없는 여행가': '📸', '호기심 가득한 모험가': '🥾',
}
const typeDescriptions = {
  '오늘만 사는 부르주아': '오래 기억할 한 끼와 한 장면에는 흔쾌히 예산을 쓰는 여행자예요.',
  '발길 닿는 대로 방랑자': '지도에 없던 골목이 여행의 가장 좋은 장면이 되곤 해요.',
  '전국 도감 정복자': '도시마다 꼭 하나씩, 돌아와서도 꺼내 볼 랜드마크를 모아요.',
  '셔터를 멈출 수 없는 여행가': '빛이 좋으면 예정에 없던 길도 한참 걸을 수 있어요.',
}

function go(next) {
  stage.value = next
  notice.value = ''
  nextTick(() => {
    focusedStep.value?.focus({ preventScroll: true })
    focusedStep.value?.scrollIntoView?.({ block: 'start' })
  })
}
function select(option) {
  const index = questionIndex.value
  const values = selected.value
  if (question.value.multi || isRank.value) {
    if (values.includes(option)) answers.value[index] = values.filter(value => value !== option)
    else if (!isRank.value || values.length < 3) answers.value[index] = [...values, option]
  } else {
    answers.value[index] = [option]
  }
}
function moveRank(from, to) {
  if (!Number.isInteger(from) || from === to || to < 0 || to >= selected.value.length) return
  const ranked = [...selected.value]
  const [value] = ranked.splice(from, 1)
  ranked.splice(to, 0, value)
  answers.value[questionIndex.value] = ranked
  dragged.value = null
}
function changeQuestion(offset, skip = false) {
  if (skip) delete answers.value[questionIndex.value]
  const next = questionIndex.value + offset
  if (next === questions.length) {
    savedProfile.value = copy(answers.value)
    const stored = writeLocal(profileKey, savedProfile.value)
    go('profile')
    if (!stored) notice.value = '이 브라우저의 저장 공간을 사용할 수 없어 이번 탭에서만 결과를 유지합니다.'
  } else if (next < 0) {
    go(savedProfile.value || latest.value ? 'welcome' : 'intro')
  } else {
    questionIndex.value = next
    go('quiz')
  }
}
function startQuiz(reset = false) {
  if (reset) { answers.value = {}; trip.value = null }
  questionIndex.value = 0
  go('quiz')
}
function startTrip(newTrip = false) {
  if (!trip.value || newTrip) trip.value = initConditions(answers.value)
  go('conditions')
}
async function share() {
  const text = [profile.value.name, profile.value.style, profile.value.tags.map(tag => '#' + tag).join(' ')].filter(Boolean).join('\n')
  try {
    if (navigator.share) await navigator.share({ title: '나의 EnjoyTrip 여행 유형', text })
    else if (navigator.clipboard) { await navigator.clipboard.writeText(text); notice.value = '여행 유형을 복사했어요.' }
    else notice.value = text
  } catch (error) {
    if (error.name !== 'AbortError') notice.value = text
  }
}
function saveProfile() {
  savedProfile.value = copy(answers.value)
  notice.value = writeLocal(profileKey, savedProfile.value) ? '이 브라우저에 여행 취향을 저장했어요.' : '이 브라우저에 저장할 수 없습니다.'
}
function stopLoading() {
  clearInterval(timer)
  go(loadingWasResult ? 'result' : 'conditions')
}
function generate(regenerate = false) {
  clearInterval(timer)
  loadingWasResult = regenerate
  if (regenerate) variant.value++
  else { variant.value = 0; savedId.value = null }
  preparing.value = 0
  go('loading')
  timer = setInterval(() => {
    if (preparing.value < preparations.length - 1) { preparing.value++; return }
    clearInterval(timer)
    itinerary.value = createItinerary(trip.value, answers.value, variant.value)
    saved.value = false
    go('result')
    persistLatest()
  }, 380)
}
function persistLatest() {
  const item = { trip: copy(trip.value), answers: copy(answers.value), itinerary: copy(itinerary.value), savedId: savedId.value, saved: saved.value }
  latest.value = item
  return writeLocal(latestKey, item)
}
watch(itinerary, () => {
  if (stage.value !== 'result' || !itinerary.value.length) return
  saved.value = false
  persistLatest()
}, { deep: true, flush: 'sync' })
function openLatest() {
  const item = latest.value
  if (!item) return
  trip.value = copy(item.trip)
  answers.value = normalizeAnswers(copy(item.answers))
  itinerary.value = copy(item.itinerary)
  savedId.value = item.savedId
  saved.value = Boolean(item.saved) && savedTrips.some(value => value.plannerId === savedId.value)
  go('result')
}
function saveTrip() {
  const current = trip.value
  savedId.value ||= globalThis.crypto?.randomUUID?.() || String(Date.now())
  const item = {
    plannerId: savedId.value,
    title: current.region + '에서 보내는 ' + durationLabel(current.days),
    region: current.region,
    start: current.start,
    days: itinerary.value.map(day => day.stops.map(stop => stop.name)),
  }
  const index = savedTrips.findIndex(value => value.plannerId === item.plannerId)
  const next = [...savedTrips]
  if (index < 0) next.unshift(item)
  else next.splice(index, 1, item)
  if (!commitTrips(next)) {
    notice.value = '브라우저 저장 공간을 사용할 수 없습니다. 현재 일정은 이 화면에 남아 있습니다.'
    return
  }
  saved.value = true
  if (!persistLatest()) notice.value = '이 브라우저에 저장할 수 없어 이번 탭에서만 일정을 유지합니다.'
}
onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="tp-root" ref="focusedStep" tabindex="-1">
    <div class="tp-top">
      <div class="tp-brand"><span class="tp-brand-icon" aria-hidden="true">✦</span><div><strong>AI 여행 플래너</strong></div></div>
      <div class="tp-top-actions">
        <button v-if="stage !== 'welcome' && (savedProfile || latest)" class="tp-home" @click="go('welcome')">플래너 홈</button>
        <span class="tp-demo">시연용</span>
      </div>
    </div>
    <ol v-if="phase" class="tp-steps" aria-label="여행 플래너 단계">
      <li v-for="(label, index) in labels" :key="label" :aria-current="phase === index + 1 ? 'step' : undefined" :class="{ done: phase > index + 1 }"><span>{{ phase > index + 1 ? '✓' : String(index + 1).padStart(2, '0') }}</span><b>{{ label }}</b></li>
    </ol>
    <p v-if="notice" class="tp-notice" role="status">{{ notice }}</p>

    <section v-if="stage === 'intro' || stage === 'welcome'" class="tp-welcome">
      <h1>나의 여행 유형은?</h1>
      <p>8개의 질문으로 나만의 여행 취향을 발견해 보세요.</p>
      <ul class="tp-type-fan" aria-label="여행 유형 예시">
        <li><ChoiceArt symbol="🌿" :tone="3"/><strong>낭만 수집가</strong></li>
        <li><ChoiceArt symbol="🍜" :tone="1"/><strong>미식 여행가</strong></li>
        <li><ChoiceArt symbol="📸" :tone="2"/><strong>사진 여행가</strong></li>
      </ul>
      <button class="tp-button tp-primary" @click="startQuiz(true)">내 여행 유형 알아보기 →</button>
      <div v-if="savedProfile || latestSavedTrip || (latest && !latest.saved)" class="tp-row tp-welcome-actions">
        <template v-if="savedProfile">
          <button class="tp-button tp-text" @click="answers = copy(savedProfile); go('profile')">내 유형 보기</button>
          <button class="tp-button tp-text" @click="answers = copy(savedProfile); startTrip(true)">새 여행 계획</button>
        </template>
        <RouterLink v-if="latestWasEdited" class="tp-button tp-text" to="/trips">최근 일정</RouterLink>
        <button v-else-if="latest && (!latest.saved || latestSavedTrip)" class="tp-button tp-text" @click="openLatest">최근 일정</button>
      </div>
    </section>
    <section v-else-if="stage === 'quiz'" class="tp-quiz">
      <div class="tp-progress"><div class="tp-between"><span>여행 취향 테스트</span><strong>{{ questionIndex + 1 }} / {{ questions.length }}</strong></div><progress :value="questionIndex + 1" :max="questions.length" aria-label="여행 취향 테스트 진행률"/></div>
      <Transition name="tp-fade" mode="out-in">
        <div :key="questionIndex" class="tp-question">
          <div class="tp-question-head"><span class="tp-tag">{{ isRank ? '3개 선택 · 우선순위' : question.multi ? '복수 선택' : '단일 선택' }}</span><h1>{{ question.title }}</h1><p>{{ question.hint }}</p></div>
          <template v-if="isRank">
            <div class="tp-ranking" aria-label="선택한 우선순위">
              <div v-for="rank in 3" :key="rank" class="tp-rank-slot" :class="{ filled: selected[rank - 1] }" @dragover.prevent @drop.prevent="moveRank(dragged, rank - 1)">
                <b>{{ rank }}순위</b>
                <template v-if="selected[rank - 1]">
                  <button class="tp-icon tp-drag" :aria-label="selected[rank - 1] + ' 순위 드래그'" draggable="true" @dragstart="dragged = rank - 1; $event.dataTransfer.setData('text/plain', String(rank - 1))" @dragend="dragged = null">⠿</button><strong>{{ selected[rank - 1] }}</strong>
                  <div class="tp-row"><button class="tp-icon" :disabled="rank === 1" :aria-label="selected[rank - 1] + ' 순위 올리기'" @click="moveRank(rank - 1, rank - 2)">↑</button><button class="tp-icon" :disabled="rank >= selected.length" :aria-label="selected[rank - 1] + ' 순위 내리기'" @click="moveRank(rank - 1, rank)">↓</button></div>
                </template>
                <span v-else>카드를 골라 주세요</span>
              </div>
            </div>
          </template>
          <div class="tp-choices">
            <button v-for="(option, index) in question.options" :key="option" class="tp-choice" :aria-pressed="selected.includes(option)" :disabled="isRank && selected.length === 3 && !selected.includes(option)" @click="select(option)">
              <ChoiceArt :symbol="symbols[questionIndex][index]" :tone="index + questionIndex"/>
              <strong>{{ option }}</strong><small v-if="question.notes">{{ question.notes[index] }}</small>
              <span v-if="selected.includes(option)" class="tp-check" aria-hidden="true">{{ isRank ? selected.indexOf(option) + 1 : '✓' }}</span>
            </button>
          </div>
        </div>
      </Transition>
      <div class="tp-quiz-footer tp-between"><button class="tp-button tp-outline" @click="changeQuestion(-1)">← 이전</button><div class="tp-row"><button class="tp-button tp-text" @click="changeQuestion(1, true)">건너뛰기</button><button class="tp-button tp-primary" :disabled="isRank ? selected.length !== 3 : !selected.length" @click="changeQuestion(1)">{{ isRank ? '여행 유형 보기 →' : '다음 →' }}</button></div></div>
    </section>

    <template v-else-if="stage === 'profile'">
      <div class="tp-profile-layout">
        <section class="tp-result-cover tp-profile-card">
          <ChoiceArt class="tp-profile-art" :symbol="typeSymbols[profile.name]" :tone="profile.dominant"/>
          <div class="tp-block"><span class="tp-kicker">나의 여행 유형</span><h1>{{ profile.name }}</h1><p>{{ typeDescriptions[profile.name] || profile.description }}</p><div class="tp-row" v-if="profile.tags.length"><span class="tp-tag" v-for="tag in profile.tags" :key="tag">#{{ tag }}</span></div></div>
        </section>
        <div class="tp-profile-details">
          <section class="tp-panel tp-block"><h2>나의 여행 취향 그래프</h2><div v-for="(score, index) in profile.scores" :key="scores[index]" class="tp-score"><strong>{{ scores[index] }}</strong><meter min="0" max="100" :value="score" :aria-label="scores[index]"/><span>{{ score }}</span></div></section>
          <section class="tp-panel tp-block"><h2>취향으로 고른 여행 스타일</h2><strong class="tp-amount">{{ profile.style }}</strong><p>선호 장소 · {{ answers[4]?.join(' · ') || '선택 없음' }}</p><p>기대 활동 · {{ answers[1]?.join(' · ') || '선택 없음' }}</p><p>추천 지역 · {{ profile.recommended.join(' · ') }}</p></section>
        </div>
      </div>
      <div class="tp-panel tp-between tp-wrap tp-save"><div class="tp-row"><button class="tp-button tp-outline" @click="startQuiz()">이전 · 취향 수정</button><button class="tp-button tp-outline" @click="startQuiz(true)">다시 테스트하기</button><button class="tp-button tp-outline" @click="saveProfile">결과 저장하기</button><button class="tp-button tp-outline" @click="share">결과 공유하기</button></div><button class="tp-button tp-primary" @click="startTrip()">내 취향으로 여행 계획하기 →</button></div>
    </template>

    <TripConditions v-else-if="stage === 'conditions'" v-model="trip" :profile="profile" @back="go('profile')" @generate="generate()"/>

    <section v-else-if="stage === 'loading'" class="tp-panel tp-loading" aria-label="예시 여행 일정 생성">
      <div class="tp-loading-art"><img :src="artwork" alt=""><span aria-hidden="true">✦</span></div>
      <h1>나만의 여행을 준비하고 있어요</h1>
      <ol aria-live="polite"><li v-for="(item, index) in preparations" :key="item" :aria-current="preparing === index ? 'step' : undefined"><span aria-hidden="true">{{ preparing > index ? '✓' : '·' }}</span>{{ item }}</li></ol>
      <button class="tp-button tp-outline" @click="stopLoading">생성 취소</button>
    </section>

    <TripResult v-else-if="stage === 'result'" v-model="itinerary" :trip="trip" :profile="profile" :saved="saved" @edit="go('conditions')" @regenerate="generate(true)" @save="saveTrip"/>
  </div>
</template>
