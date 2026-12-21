<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'
import { api } from '../api'
import { analyze, initConditions, normalizeAnswers, questions, regions } from './data'
import { copy, durationLabel } from './itinerary'
import { readLocal, savedTrips, writeLocal } from './storage'
import ChoiceArt from './ChoiceArt.vue'
import TripConditions from './TripConditions.vue'
import TripResult from './TripResult.vue'
import { places } from '../demoPlaces'
import { photoUrl } from '../placePhotos'
import './planner.css'

const props = defineProps({ testOnly: Boolean })
const route = useRoute()
const router = useRouter()
const auth = useAuth()
const profileKey = 'enjoytrip.planner.profile.v1'
const latestKey = 'enjoytrip.planner.latest.v1'
const storedProfile = readLocal(profileKey, null)
const savedProfile = ref(storedProfile && normalizeAnswers(storedProfile))
const latest = ref(readLocal(latestKey, null))
const artwork = import.meta.env.BASE_URL + 'tripbit-rocket.svg'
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
const initialStart = route?.query.start
const stage = ref(props.testOnly || initialStart === 'quiz' ? 'quiz' : 'welcome')
const questionIndex = ref(0)
const answers = ref(props.testOnly ? {} : copy(savedProfile.value || {}))
const trip = ref(initConditions(props.testOnly ? copy(savedProfile.value || {}) : answers.value))
if (!props.testOnly && regions.includes(route?.query.region)) trip.value.region = route.query.region
const itinerary = ref([])
const focusedStep = ref(null)
const proposal = ref(null)
const approvedPlanId = ref(null)
const approving = ref(false)
const requestingProposal = ref(false)
const plannerPrompt = ref('')
const plannerReply = ref(null)
const plannerBusy = ref(false)
const conversationId = ref(null)
const conditionRegion = ref(null)
const proposalVersions = ref([])
const notice = ref('')
const savedId = ref(null)
const saved = ref(false)
let generation = 0
let advanceTimer
let loadingWasResult = false

const question = computed(() => questions[questionIndex.value])
const profile = computed(() => analyze(answers.value))
const regionFallbackArt = {
  강원: 'landmarks/seoraksan-3d.png',
  경기: 'landmarks/hwaseong-3d.png',
  서울: 'landmarks/namsan-3d.png',
  전북: 'landmarks/hanok-3d.png',
  부산: 'landmarks/gwangan-3d.png',
  제주: 'landmarks/hallasan-3d.png',
}
function destinationImage(region) {
  if (region === '부산') return import.meta.env.BASE_URL + 'places/busan-neon-sunset.png'
  const place = places.find(item => item.region === region)
  if (place) return photoUrl(place.id)
  return regionFallbackArt[region] ? import.meta.env.BASE_URL + regionFallbackArt[region] : null
}
function isArtworkImage(region) {
  if (region === '부산') return false
  return !places.some(item => item.region === region) && Boolean(regionFallbackArt[region])
}
const selected = computed(() => answers.value[questionIndex.value] || [])
const quizRingRadius = 56
const quizRingCircumference = 2 * Math.PI * quizRingRadius
const answeredCount = computed(() => Object.keys(answers.value).filter(key => answers.value[key]?.length).length)
const quizProgressRatio = computed(() => Math.min(1, answeredCount.value / questions.length))
const quizProgressPercent = computed(() => Math.round(quizProgressRatio.value * 100))
const quizRingOffset = computed(() => quizRingCircumference * (1 - quizProgressRatio.value))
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
const profileSlides = [
  { id: 'summary', badge: '01', label: '나의 여행 카드' },
  { id: 'graph', badge: '02', label: '취향 분석 그래프' },
  { id: 'recommend', badge: '03', label: '추천 여행지' },
]
const profileSlide = ref(0)
const cardTilt = ref({ x: 0, y: 0, gx: 50, gy: 30, active: false })

function setProfileSlide(index) {
  profileSlide.value = Math.max(0, Math.min(profileSlides.length - 1, index))
}
function stepProfileSlide(delta) {
  setProfileSlide(profileSlide.value + delta)
}
function onCardTiltMove(e) {
  const rect = e.currentTarget.getBoundingClientRect()
  const px = (e.clientX - rect.left) / rect.width
  const py = (e.clientY - rect.top) / rect.height
  cardTilt.value = {
    x: (0.5 - py) * 10,
    y: (px - 0.5) * 12,
    gx: Math.round(px * 100),
    gy: Math.round(py * 100),
    active: true,
  }
}
function resetCardTilt() {
  cardTilt.value = { x: 0, y: 0, gx: 50, gy: 30, active: false }
}
const profileTrackStyle = computed(() => ({
  transform: `translate3d(${-profileSlide.value * 100}%, 0, 0)`,
}))
const creditCardStyle = computed(() => ({
  '--tilt-x': `${cardTilt.value.x.toFixed(2)}deg`,
  '--tilt-y': `${cardTilt.value.y.toFixed(2)}deg`,
  '--glare-x': `${cardTilt.value.gx}%`,
  '--glare-y': `${cardTilt.value.gy}%`,
}))
const personaCharacters = {
  '여유로운 낭만 수집가': { img: 'collage/cat-clay.png', code: 'ROMANCE · 01', theme: 'mint' },
  '발길 닿는 대로 방랑자': { img: 'collage/cat-clay.png', code: 'DRIFTER · 02', theme: 'mint' },
  '위장이 이끄는 여행가': { img: 'collage/astronaut-clay.png', code: 'GOURMET · 03', theme: 'sunset' },
  '오늘만 사는 부르주아': { img: 'collage/astronaut-clay.png', code: 'LUXURY · 04', theme: 'sunset' },
  '호기심 가득한 모험가': { img: 'collage/astronaut-clay.png', code: 'EXPLORER · 05', theme: 'aurora' },
  '전국 도감 정복자': { img: 'collage/astronaut-clay.png', code: 'COLLECTOR · 06', theme: 'aurora' },
  '셔터를 멈출 수 없는 여행가': { img: 'collage/astronaut-clay.png', code: 'SHUTTER · 07', theme: 'aurora' },
  '분 단위 여행 설계자': { img: 'collage/tripbot-collage.png', code: 'PLANNER · 08', theme: 'cobalt' },
  '지갑 지킴이 탐험대': { img: 'collage/tripbot-collage.png', code: 'SMART · 09', theme: 'cobalt' },
}
const personaCardMeta = computed(() => {
  const meta = personaCharacters[profile.value?.name] || personaCharacters['호기심 가득한 모험가']
  return { ...meta, src: import.meta.env.BASE_URL + meta.img }
})
const topScoreTrait = computed(() => {
  const values = profile.value?.scores || []
  const max = Math.max(...values, 0)
  const index = values.indexOf(max)
  return index >= 0 ? { label: scores[index], score: max } : null
})
const regionCodes = { 서울: '11', 부산: '26', 대구: '27', 인천: '28', 광주: '29', 대전: '30', 울산: '31',
  세종: '36', 경기: '41', 강원: '51', 충북: '43', 충남: '44', 전북: '52', 전남: '46', 경북: '47', 경남: '48', 제주: '50' }
const transportCodes = { 대중교통: 'PUBLIC_TRANSPORT', 자가용: 'CAR', 렌터카: 'CAR', 도보: 'WALK', 자전거: 'BICYCLE' }

async function applyConditions(conditions, active = () => true) {
  const catalog = conditions.regionId ? await api('/regions') : []
  if (!active()) return
  const region = catalog.find(item => item.regionId === conditions.regionId)
  const province = catalog.find(item => item.regionId === region?.parentRegionId) || region
  const label = Object.keys(regionCodes).find(name => regionCodes[name] === province?.regionCode)
  const current = { ...trip.value }
  if (label) {
    current.region = label
    conditionRegion.value = { label, id: region.regionId }
  }
  if (conditions.startDate) current.start = conditions.startDate
  if (conditions.endDate) current.end = conditions.endDate
  if (current.start && current.end) {
    current.days = Math.round((Date.parse(current.end) - Date.parse(current.start)) / 86400000) + 1
    current.dateMode = '직접 선택'
  }
  if (conditions.travelerCount) current.people = conditions.travelerCount
  if (conditions.budget != null) current.budget = conditions.budget
  const transport = Object.keys(transportCodes).find(name => transportCodes[name] === conditions.transportType)
  if (transport) current.transport = transport
  trip.value = current
}

watch(() => route.query, async (query, _, onCleanup) => {
  if (props.testOnly || query.start !== 'chat') return
  let active = true
  onCleanup(() => { active = false })
  go('conditions')
  try {
    await applyConditions({
      regionId: Number(query.regionId) || null,
      startDate: query.startDate, endDate: query.endDate, travelerCount: Number(query.travelerCount) || null,
    }, () => active)
  } catch (error) {
    if (active) notice.value = error.message
  }
}, { immediate: true })

watch(() => auth.member?.memberId, (id, previous) => {
  if (previous == null) return
  generation++
  conversationId.value = null
  plannerReply.value = null
  plannerPrompt.value = ''
  approvedPlanId.value = null
  proposal.value = null
  proposalVersions.value = []
  if (stage.value === 'loading' || stage.value === 'result') go('conditions')
})

async function ensurePlannerConversation() {
  if (conversationId.value) return conversationId.value
  const memberId = auth.member?.memberId
  const result = await auth.request('/ai/conversations', {
    method: 'POST', body: { conversationType: 'PLANNER' },
  })
  if (auth.member?.memberId !== memberId) return null
  conversationId.value = result.conversationId
  return conversationId.value
}

async function sendPlannerPrompt() {
  const message = plannerPrompt.value.trim()
  if (!message || plannerBusy.value) return
  if (!auth.member) return router.push({ path: '/login', query: { next: '/planner?start=conditions' } })
  const attempt = generation
  const modifying = stage.value === 'result' && proposal.value?.status === 'PENDING'
  plannerBusy.value = true
  notice.value = ''
  try {
    const id = await ensurePlannerConversation()
    if (!id || attempt !== generation) return
    const body = modifying ? { message, suggestionId: proposal.value.suggestionId } : { message }
    const result = await auth.request(`/ai/conversations/${id}/messages`, { method: 'POST', body })
    if (attempt !== generation) return
    if (modifying) {
      proposalVersions.value.push(result.suggestion)
      proposal.value = result.suggestion
      notice.value = '수정된 일정을 확인하세요.'
    } else {
      plannerReply.value = result
      await applyConditions(result.conditions || {}, () => attempt === generation)
    }
    if (attempt === generation) plannerPrompt.value = ''
  } catch (error) {
    if (attempt === generation) notice.value = error.message
  } finally {
    plannerBusy.value = false
  }
}

async function rejectProposal() {
  if (plannerBusy.value || approving.value || proposal.value?.status !== 'PENDING' || approvedPlanId.value) return
  plannerBusy.value = true
  const suggestionId = proposal.value.suggestionId
  const attempt = generation
  try {
    await auth.request(`/ai/plan-suggestions/${suggestionId}/reject`, { method: 'POST' })
    if (attempt !== generation) return
    proposalVersions.value = proposalVersions.value.filter(item => item.suggestionId !== suggestionId)
    proposal.value = proposalVersions.value.at(-1) || null
    if (!proposal.value) go('conditions')
    notice.value = '일정 제안을 거절했어요.'
  } catch (error) {
    if (attempt === generation) notice.value = error.message
  } finally {
    plannerBusy.value = false
  }
}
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
  if ((next === 'welcome' || next === 'intro') && !trip.value) trip.value = initConditions(answers.value)
  if (next === 'profile') profileSlide.value = 0
  stage.value = next
  notice.value = ''
  nextTick(() => {
    focusedStep.value?.focus({ preventScroll: true })
    if (document.scrollingElement) document.scrollingElement.scrollTop = 0
  })
}
function select(option) {
  answers.value[questionIndex.value] = [option]
  clearTimeout(advanceTimer)
  advanceTimer = setTimeout(() => {
    advanceTimer = null
    changeQuestion(1)
  }, 340)
}
function changeQuestion(offset, skip = false) {
  clearTimeout(advanceTimer)
  advanceTimer = null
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
function startTrip(region = '') {
  if (props.testOnly) {
    router.push({ path: '/planner', query: region ? { region } : {} })
    return
  }
  const newTrip = Boolean(region)
  if (!trip.value || newTrip) trip.value = initConditions(answers.value)
  if (region) trip.value.region = region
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
  generation++
  go(loadingWasResult ? 'result' : 'conditions')
}
async function generate(regenerate = false) {
  if (plannerBusy.value || approving.value) return
  const current = copy(trip.value)
  if (!current.start || !current.end) {
    notice.value = '여행 조건에서 날짜를 선택한 후 다시 시도해 주세요.'
    return
  }
  if (current.days > 7) {
    notice.value = 'AI 일정은 최대 7일까지 생성할 수 있어요.'
    return
  }
  if (!auth.member) {
    if (!writeLocal(latestKey + '.draft', { trip: current, answers: copy(answers.value) })) {
      notice.value = '여행 조건을 보관할 수 없어요. 로그인 후 다시 입력해 주세요.'
      return
    }
    return router.push({ path: '/login', query: { next: '/planner?start=conditions' } })
  }
  const attempt = ++generation
  loadingWasResult = regenerate
  requestingProposal.value = false
  go('loading')
  try {
    const catalog = await api('/regions')
    if (attempt !== generation) return
    const provinces = catalog.filter(item => item.parentRegionId == null)
    const region = provinces.find(item => item.regionCode === regionCodes[current.region])
      || provinces.find(item => item.regionName.startsWith(current.region))
      || (['광주', '전남'].includes(current.region) && provinces.find(item => item.regionName.startsWith('전남광주')))
    if (!region) throw new Error('선택한 지역의 관광 데이터가 아직 없어요.')
    requestingProposal.value = true
    const id = await ensurePlannerConversation()
    if (!id || attempt !== generation) return
    const preferences = [...new Set([
      ...(plannerReply.value?.conditions?.preferences || []), ...current.tags, ...profile.value.tags,
    ])]
    if (!preferences.length) {
      preferences.push(...(plannerReply.value?.savedPreferences || []).map(item => item.value).filter(Boolean))
    }
    const result = await auth.request('/ai/plan-suggestions', { method: 'POST', body: {
      conversationId: id, regionId: conditionRegion.value?.label === current.region ? conditionRegion.value.id : region.regionId,
      startDate: current.start, endDate: current.end,
      travelerCount: current.people, budget: current.budget,
      transportType: transportCodes[current.transport] || null,
      preferences: preferences.length ? preferences.slice(0, 20) : null,
      message: current.notes?.trim() || null,
    } })
    if (attempt !== generation) return
    proposal.value = result
    proposalVersions.value = [result]
    approvedPlanId.value = null
    go('result')
  } catch (error) {
    if (attempt !== generation) return
    go(regenerate ? 'result' : 'conditions')
    notice.value = error.message || 'AI 여행 일정을 생성하지 못했어요.'
  }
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
  answers.value = normalizeAnswers(copy(item.answers))
  trip.value = { ...initConditions(answers.value), ...copy(item.trip) }
  itinerary.value = copy(item.itinerary)
  savedId.value = item.savedId
  saved.value = Boolean(item.saved) && savedTrips.some(value => value.plannerId === savedId.value)
  go('result')
}
async function saveTrip() {
  if (!proposal.value) return generate(true)
  if (approving.value || plannerBusy.value || approvedPlanId.value) return
  approving.value = true
  notice.value = ''
  try {
    const result = await auth.request('/ai/plan-suggestions/' + proposal.value.suggestionId + '/approve',
      { method: 'POST' })
    approvedPlanId.value = result.planId
    notice.value = '내 여행에 서버 일정으로 저장했어요.'
  } catch (error) {
    notice.value = error.message || '여행 일정을 저장하지 못했어요.'
  } finally {
    approving.value = false
  }
}
if (!props.testOnly && initialStart === 'result') openLatest()
if (!props.testOnly && initialStart === 'conditions') {
  const draft = readLocal(latestKey + '.draft', null)
  if (draft) {
    answers.value = normalizeAnswers(draft.answers)
    trip.value = { ...initConditions(answers.value), ...draft.trip }
    writeLocal(latestKey + '.draft', null)
  }
  stage.value = 'conditions'
}
onBeforeUnmount(() => {
  generation++
  clearTimeout(advanceTimer)
})
</script>

<template>
  <div class="tp-root console-planner" :data-stage="stage" ref="focusedStep" tabindex="-1">
    <header class="console-band tp-top">
      <div class="tp-brand"><img class="tripbit-rocket-icon" :src="artwork" alt=""><div><h1 v-if="['welcome', 'intro', 'conditions'].includes(stage)">AI 항로 설계소</h1><strong v-else>{{ stage === 'quiz' ? '여행 취향 테스트' : stage === 'profile' ? '여행 취향 테스트 결과' : 'AI 항로 설계소' }}</strong><p v-if="['welcome', 'intro', 'conditions'].includes(stage)">AI가 설계하는 맞춤형 우주·지구 여행 플래너</p></div></div>
      <div class="tp-top-actions">
        <RouterLink v-if="testOnly" class="tp-home" to="/planner">AI 항로 설계소</RouterLink>
        <template v-else-if="stage !== 'quiz' && stage !== 'profile' && stage !== 'loading' && stage !== 'result'">
          <button v-if="savedProfile" class="tp-button tp-text" @click="answers = copy(savedProfile); go('profile')">내 유형 보기</button>
          <RouterLink v-if="latestWasEdited" class="tp-button tp-text" to="/trips">최근 일정</RouterLink>
          <button v-else-if="latest && (!latest.saved || latestSavedTrip)" class="tp-button tp-text" @click="openLatest">최근 일정</button>
          <RouterLink class="tp-button tp-text" to="/trips">내 여행 정보</RouterLink>
          <RouterLink class="tp-button tp-outline console-quiz-link" to="/travel-test">내 여행 유형 알아보기 →</RouterLink>
        </template>
        <button v-else-if="stage !== 'welcome' && (savedProfile || latest)" class="tp-home" @click="go('welcome')">플래너 홈</button>
        <span class="tp-demo">{{ testOnly ? '여행 유형 테스트' : 'AI 일정' }}</span>
      </div>
    </header>
    <p v-if="notice" class="tp-notice" role="status">{{ notice }}</p>

    <div v-if="stage === 'quiz'" class="mission-quiz">
      <aside class="mission-quiz-crew" aria-label="취향 테스트 진행도 및 안내">
        <div
          class="quiz-ring-wrap"
          role="progressbar"
          aria-label="여행 취향 테스트 진행률"
          :aria-valuemin="0"
          :aria-valuemax="questions.length"
          :aria-valuenow="answeredCount"
        >
          <svg class="quiz-ring-svg" viewBox="0 0 140 140" aria-hidden="true">
            <defs>
              <linearGradient id="quiz-ring-grad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stop-color="#7bc6ff"/>
                <stop offset="55%" stop-color="#5396f7"/>
                <stop offset="100%" stop-color="#8788f7"/>
              </linearGradient>
            </defs>
            <circle class="quiz-ring-track" cx="70" cy="70" :r="quizRingRadius"/>
            <circle
              class="quiz-ring-arc"
              cx="70"
              cy="70"
              :r="quizRingRadius"
              :stroke-dasharray="quizRingCircumference"
              :stroke-dashoffset="quizRingOffset"
            />
          </svg>
          <div class="quiz-ring-center">
            <span class="quiz-ring-label">진행도</span>
            <strong class="quiz-ring-step">{{ answeredCount }}<span> / {{ questions.length }}</span></strong>
            <span class="quiz-ring-percent">{{ quizProgressPercent }}%</span>
          </div>
        </div>
        <p>여행 취향을 골라 나의 탐험 유형을 알아보세요.</p>
      </aside>
    <section class="tp-quiz">
        <div :key="questionIndex" class="tp-question">
          <div class="tp-question-head"><span class="tp-tag">한 개 선택 · 선택하면 바로 이동</span><h1><span aria-hidden="true">Q{{ questionIndex + 1 }}.</span> {{ question.title }}</h1><p>{{ question.hint }}</p></div>
          <div class="tp-choices">
            <button v-for="(option, index) in question.options" :key="option" class="tp-choice" :aria-pressed="selected.includes(option)" @click="select(option)">
              <ChoiceArt :symbol="symbols[questionIndex][index]" :tone="index + questionIndex"/>
              <strong>{{ option }}</strong><small v-if="question.notes">{{ question.notes[index] }}</small>
              <span v-if="selected.includes(option)" class="tp-check" aria-hidden="true">✓</span>
            </button>
          </div>
        </div>
      <div class="tp-quiz-footer tp-between"><button class="tp-button tp-outline" :disabled="testOnly && questionIndex === 0" @click="changeQuestion(-1)">← 이전</button><div class="tp-row"><button class="tp-button tp-text" @click="changeQuestion(1, true)">건너뛰기</button></div></div>
    </section>
    </div>

    <section
      v-else-if="stage === 'profile'"
      class="profile-deck"
      aria-label="여행 취향 테스트 결과 슬라이드"
      @keydown.left="stepProfileSlide(-1)"
      @keydown.right="stepProfileSlide(1)"
    >
      <div class="profile-deck-nav" role="tablist" aria-label="결과 섹션 선택">
        <button
          v-for="(slide, index) in profileSlides"
          :key="slide.id"
          type="button"
          role="tab"
          class="profile-deck-tab"
          :aria-selected="profileSlide === index"
          :aria-pressed="profileSlide === index"
          @click="setProfileSlide(index)"
        >
          <span class="profile-deck-num">{{ slide.badge }}</span>
          <span>{{ slide.label }}</span>
        </button>
      </div>

      <div class="profile-stage-layout">
        <div class="profile-stage-spacer" aria-hidden="true"></div>

        <div class="profile-stage-center">
          <div class="profile-slide-shell">
            <button
              type="button"
              class="profile-slide-arrow is-prev"
              :disabled="profileSlide === 0"
              aria-label="이전 결과 슬라이드"
              @click="stepProfileSlide(-1)"
            >‹</button>

            <div class="profile-slide-viewport">
              <div class="profile-swipe-track" :style="profileTrackStyle">
                <!-- Slide 1: Credit-Card-Ratio Animated Character Persona Pass -->
                <div class="profile-swipe-pane" :aria-hidden="profileSlide !== 0">
                  <div class="profile-card-stage">
                    <article
                      class="travel-credit-card"
                      :class="['is-theme-' + personaCardMeta.theme, { 'is-tilting': cardTilt.active }]"
                      :style="creditCardStyle"
                      @pointermove="onCardTiltMove"
                      @pointerleave="resetCardTilt"
                    >
                      <div class="tcc-holo-sheen" aria-hidden="true"></div>
                      <div class="tcc-glare" aria-hidden="true"></div>
                      <div class="tcc-orbit-rings" aria-hidden="true"></div>

                      <header class="tcc-top">
                        <div class="tcc-brand">
                          <span class="tcc-chip" aria-hidden="true">
                            <i></i><i></i><i></i>
                          </span>
                          <span class="tcc-brand-name">TRIPBIT <b>EXPLORER PASS</b></span>
                        </div>
                        <div class="tcc-top-right">
                          <span class="tcc-code">{{ personaCardMeta.code }}</span>
                          <svg class="tcc-wave" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true">
                            <path d="M7 13a4 4 0 0 0 0-6M10.5 15.5a7.5 7.5 0 0 0 0-11M14 18a11 11 0 0 0 0-16"/>
                          </svg>
                        </div>
                      </header>

                      <div class="tcc-body">
                        <div class="tcc-character-col">
                          <div class="tcc-character-halo" aria-hidden="true"></div>
                          <img
                            class="tcc-character-img"
                            :src="personaCardMeta.src"
                            :alt="profile.name + ' 캐릭터'"
                            draggable="false"
                          >
                          <span class="tcc-symbol-pill" aria-hidden="true">{{ typeSymbols[profile.name] || '✦' }}</span>
                        </div>

                        <div class="tcc-info-col">
                          <span class="tcc-eyebrow">MY TRAVEL PERSONA</span>
                          <h1>{{ profile.name }}</h1>
                          <p class="tcc-style">{{ profile.style }}</p>
                          <p class="tcc-desc">{{ typeDescriptions[profile.name] || profile.description }}</p>
                          <div class="tcc-tags" v-if="profile.tags.length">
                            <span v-for="tag in profile.tags.slice(0, 4)" :key="tag">#{{ tag }}</span>
                          </div>
                        </div>
                      </div>

                      <footer class="tcc-bottom">
                        <div class="tcc-meta-item">
                          <span>선호 장소</span>
                          <strong>{{ answers[4]?.join(' · ') || '자유 탐험' }}</strong>
                        </div>
                        <div class="tcc-meta-item">
                          <span>기대 활동</span>
                          <strong>{{ answers[1]?.join(' · ') || '맞춤 여정' }}</strong>
                        </div>
                        <div class="tcc-meta-item is-right">
                          <span>ISSUED</span>
                          <strong>ORBIT · 2026</strong>
                        </div>
                      </footer>
                    </article>
                  </div>
                </div>

                <!-- Slide 2: 취향 분석 그래프 -->
                <div class="profile-swipe-pane" :aria-hidden="profileSlide !== 1">
                  <article class="profile-slide-card is-graph">
                    <header class="profile-slide-head">
                      <div>
                        <span class="tp-tag profile-eyebrow">5대 여행 성향 지수</span>
                        <h2>나의 여행 취향 그래프</h2>
                      </div>
                      <span v-if="topScoreTrait" class="profile-top-pill">
                        가장 높은 성향 · {{ topScoreTrait.label }} {{ topScoreTrait.score }}%
                      </span>
                    </header>
                    <div class="profile-score-list">
                      <div v-for="(score, index) in profile.scores" :key="scores[index]" class="profile-score-row">
                        <strong class="profile-score-name">{{ scores[index] }}</strong>
                        <div
                          class="profile-score-track"
                          role="meter"
                          :aria-label="scores[index]"
                          aria-valuemin="0"
                          aria-valuemax="100"
                          :aria-valuenow="score"
                        >
                          <div
                            class="profile-score-fill"
                            :class="'is-tone-' + index"
                            :style="{ width: Math.max(4, score) + '%' }"
                          ></div>
                        </div>
                        <span class="profile-score-pct">{{ score }}%</span>
                      </div>
                    </div>
                  </article>
                </div>

                <!-- Slide 3: 추천 여행지 -->
                <div class="profile-swipe-pane" :aria-hidden="profileSlide !== 2">
                  <article class="profile-slide-card is-recommend">
                    <header class="profile-slide-head">
                      <div>
                        <span class="tp-tag profile-eyebrow">{{ profile.name }} 맞춤 추천</span>
                        <h2>나에게 추천하는 여행지</h2>
                      </div>
                      <span class="profile-slide-hint">도시를 누르면 바로 일정을 설계해 드려요</span>
                    </header>
                    <div class="profile-rec-grid">
                      <article v-for="region in profile.recommended" :key="region" class="profile-rec-card">
                        <div class="profile-rec-media" :class="{ 'is-artwork': isArtworkImage(region) }">
                          <img v-if="destinationImage(region)" :src="destinationImage(region)" :alt="region" draggable="false">
                        </div>
                        <div class="profile-rec-body">
                          <strong>{{ region }}</strong>
                          <button class="tp-button tp-outline" @click="startTrip(region)">여행 계획하기 →</button>
                        </div>
                      </article>
                    </div>
                  </article>
                </div>
              </div>
            </div>

            <button
              type="button"
              class="profile-slide-arrow is-next"
              :disabled="profileSlide === profileSlides.length - 1"
              aria-label="다음 결과 슬라이드"
              @click="stepProfileSlide(1)"
            >›</button>
          </div>

          <div class="profile-slide-dots" aria-label="슬라이드 페이지">
            <div class="profile-dots-group">
              <button
                v-for="(slide, index) in profileSlides"
                :key="'dot-' + slide.id"
                type="button"
                class="profile-dot"
                :class="{ 'is-active': profileSlide === index }"
                :aria-label="slide.label"
                @click="setProfileSlide(index)"
              ></button>
            </div>
          </div>
        </div>

        <aside class="profile-side-actions" aria-label="결과 작업 메뉴">
          <button class="tp-button tp-primary profile-side-cta" @click="startTrip()">내 취향으로 여행 계획하기 →</button>
          <div class="profile-side-divider" aria-hidden="true"></div>
          <div class="profile-side-links">
            <button type="button" class="profile-side-btn" @click="startQuiz()">
              <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12.5 5 7.5 10l5 5"/></svg>
              이전 · 취향 수정
            </button>
            <button type="button" class="profile-side-btn" @click="startQuiz(true)">
              <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4.5 10a5.5 5.5 0 1 1 1.6 3.9M4.5 6.5v3.5H8"/></svg>
              다시 테스트하기
            </button>
            <button type="button" class="profile-side-btn" @click="saveProfile">
              <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 3.5h10v13l-5-3-5 3z"/></svg>
              결과 저장하기
            </button>
            <button type="button" class="profile-side-btn" @click="share">
              <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="14.5" cy="5.5" r="2"/><circle cx="5.5" cy="10" r="2"/><circle cx="14.5" cy="14.5" r="2"/><path d="M7.3 9.1 12.7 6.4M7.3 10.9l5.4 2.7"/></svg>
              결과 공유하기
            </button>
          </div>
        </aside>
      </div>
    </section>

    <div v-else class="mission-flight-deck planner-single-deck">
        <section v-if="stage === 'conditions' || (stage === 'result' && proposal?.status === 'PENDING' && !approvedPlanId)" class="tp-panel stack">
          <label v-if="stage === 'result' && proposalVersions.length > 1" class="field">비교할 일정 제안
            <select :value="proposal.suggestionId" :disabled="plannerBusy || approving"
              @change="proposal = proposalVersions.find(item => String(item.suggestionId) === $event.target.value)">
              <option v-for="(item, index) in proposalVersions" :key="item.suggestionId" :value="item.suggestionId">
                {{ index === 0 ? '원안' : '수정안 ' + index }}
              </option>
            </select>
          </label>
          <form class="stack" @submit.prevent="sendPlannerPrompt">
            <label class="field">{{ stage === 'result' ? 'AI에게 일정 수정 요청' : 'AI에게 여행 조건 알려주기' }}
              <input v-model="plannerPrompt" maxlength="10000" :readonly="plannerBusy || approving"
                :placeholder="stage === 'result' ? '첫날을 실내 명소 위주로 바꿔줘' : '부산에 2명이서 2박 3일 여행을 가고 싶어요'">
            </label>
            <button type="submit" class="tp-button tp-outline" :disabled="plannerBusy || approving || !plannerPrompt.trim()">보내기</button>
          </form>
          <p v-if="plannerBusy" role="status">요청을 처리하고 있어요.</p>
          <template v-if="stage === 'conditions' && plannerReply">
            <p>{{ plannerReply.content }}</p>
            <ul v-if="plannerReply.questions?.length"><li v-for="question in plannerReply.questions" :key="question">{{ question }}</li></ul>
          </template>
          <button v-if="stage === 'result'" type="button" class="tp-button tp-outline" :disabled="plannerBusy || approving" @click="rejectProposal">제안 거절</button>
        </section>
        <section v-if="stage !== 'result' && stage !== 'loading'" class="console-pane console-plan-input">
          <div class="console-form">
            <TripConditions v-model="trip" :profile="profile" :show-back="Boolean(savedProfile)" @back="go('profile')" @generate="generate()"/>
          </div>
        </section>
        <section v-else class="console-pane console-plan-output" aria-label="여행 일정">
    <section v-if="stage === 'loading'" class="tp-panel tp-loading" aria-label="AI 여행 일정 생성">
      <div class="tp-loading-art"><img :src="artwork" alt=""><span aria-hidden="true">✦</span></div>
      <h1>나만의 여행을 준비하고 있어요</h1>
      <ol aria-live="polite">
        <li :aria-current="!requestingProposal ? 'step' : undefined"><span aria-hidden="true">{{ requestingProposal ? '✓' : '·' }}</span>여행 지역과 조건 확인 중</li>
        <li :aria-current="requestingProposal ? 'step' : undefined"><span aria-hidden="true">·</span>AI 여행 일정 생성 중</li>
      </ol>
      <button class="tp-button tp-outline" @click="stopLoading">조건으로 돌아가기</button>
    </section>

    <TripResult v-else-if="stage === 'result' && (proposal || itinerary.length)"
      v-model="itinerary" :trip="trip" :profile="profile"
      :proposal="proposal" :approved-plan-id="approvedPlanId" :approving="approving"
      :saved="saved" :saved-id="savedId" :cover="destinationImage(trip.region)"
      @edit="go('conditions')" @regenerate="generate(true)" @save="saveTrip"/>
        </section>
    </div>
  </div>
</template>
