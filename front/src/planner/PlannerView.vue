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
import OsIcon from '../os/OsIcon.vue'
import { places } from '../demoPlaces'
import { photoUrl } from '../placePhotos'

const props = defineProps({ testOnly: Boolean })
const route = useRoute()
const router = useRouter()
const auth = useAuth()
const profileKey = 'enjoytrip.planner.profile.v1'
const latestKey = 'enjoytrip.planner.latest.v1'
const storedProfile = readLocal(profileKey, null)
const savedProfile = ref(storedProfile && normalizeAnswers(storedProfile))
const latest = ref(readLocal(latestKey, null))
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
const pendingSuggestions = ref([])
const loadingPending = ref(false)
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
const answeredCount = computed(() => Object.keys(answers.value).filter(key => answers.value[key]?.length).length)
const quizProgressPercent = computed(() => Math.round(Math.min(1, answeredCount.value / questions.length) * 100))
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
const personaCharacters = {
  '여유로운 낭만 수집가': { code: 'ROMANCE-01', badge: 'blue' },
  '발길 닿는 대로 방랑자': { code: 'DRIFTER-02', badge: 'blue' },
  '위장이 이끄는 여행가': { code: 'GOURMET-03', badge: 'sun' },
  '오늘만 사는 부르주아': { code: 'LUXURY-04', badge: 'sun' },
  '호기심 가득한 모험가': { code: 'EXPLORER-05', badge: 'green' },
  '전국 도감 정복자': { code: 'COLLECTOR-06', badge: 'green' },
  '셔터를 멈출 수 없는 여행가': { code: 'SHUTTER-07', badge: 'blue' },
  '분 단위 여행 설계자': { code: 'PLANNER-08', badge: 'blue' },
  '지갑 지킴이 탐험대': { code: 'SMART-09', badge: 'green' },
}
const personaCardMeta = computed(() => personaCharacters[profile.value?.name] || personaCharacters['호기심 가득한 모험가'])
const topScoreTrait = computed(() => {
  const values = profile.value?.scores || []
  const max = Math.max(...values, 0)
  const index = values.indexOf(max)
  return index >= 0 ? { label: scores[index], score: max } : null
})
const regionCodes = { 서울: '11', 부산: '26', 대구: '27', 인천: '28', 광주: '12', 대전: '30', 울산: '31',
  세종: '36110', 경기: '41', 강원: '51', 충북: '43', 충남: '44', 전북: '52', 전남: '12', 경북: '47', 경남: '48', 제주: '50' }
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
  if (id != null && !props.testOnly && import.meta.env.MODE !== 'test') {
    loadPendingSuggestions()
  } else if (id == null) {
    pendingSuggestions.value = []
  }
  if (previous == null) return
  generation++
  conversationId.value = null
  plannerReply.value = null
  plannerPrompt.value = ''
  approvedPlanId.value = null
  proposal.value = null
  proposalVersions.value = []
  if (stage.value === 'loading' || stage.value === 'result') go('conditions')
}, { immediate: true })

async function loadPendingSuggestions() {
  if (!auth.member || props.testOnly || import.meta.env.MODE === 'test') return
  loadingPending.value = true
  try {
    const res = await auth.request('/ai/plan-suggestions?status=PENDING&suggestionType=CREATE&size=5')
    pendingSuggestions.value = Array.isArray(res?.content) ? res.content : []
  } catch {
    pendingSuggestions.value = []
  } finally {
    loadingPending.value = false
  }
}

async function openPendingSuggestion(suggestionId) {
  if (!auth.member || plannerBusy.value || approving.value) return
  const attempt = ++generation
  plannerBusy.value = true
  notice.value = ''
  try {
    const detail = await auth.request(`/ai/plan-suggestions/${suggestionId}`)
    if (attempt !== generation) return
    if (!detail?.proposedPlan?.days?.length) throw new Error('생성된 일정 상세 정보를 불러오지 못했어요.')
    proposal.value = detail
    proposalVersions.value = [detail]
    approvedPlanId.value = null
    go('result')
    notice.value = '생성된 AI 여행 일정을 불러왔어요.'
  } catch (error) {
    if (attempt === generation) notice.value = error.message || '생성된 일정을 불러오지 못했어요.'
  } finally {
    plannerBusy.value = false
  }
}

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

const toolbarModeLabel = computed(() => {
  if (stage.value === 'quiz') return '성향 진단 프로그램'
  if (stage.value === 'profile') return '여행 성향 진단서'
  if (stage.value === 'loading') return 'AI 일정 생성 중'
  if (stage.value === 'result') return 'AI 일정 문서'
  return '일정 설계 마법사'
})

function go(next) {
  if ((next === 'welcome' || next === 'intro') && !trip.value) trip.value = initConditions(answers.value)
  stage.value = next
  notice.value = ''
  nextTick(() => {
    const host = focusedStep.value?.closest?.('.os-window__body')
    if (host) host.scrollTop = 0
    focusedStep.value?.focus({ preventScroll: true })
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
    notice.value = 'AI 여행 일정이 생성되었어요! 아래 일정을 확인하고 "내 여행에 담기"로 저장해 보세요.'
    loadPendingSuggestions()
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
    loadPendingSuggestions()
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
  <div class="os-app planner-app" :data-stage="stage" ref="focusedStep" tabindex="-1">
    <!-- In-app Toolbar -->
    <div class="os-toolbar planner-toolbar">
      <div class="planner-mode">
        <OsIcon :name="testOnly || stage === 'quiz' || stage === 'profile' ? 'persona' : 'planner'" :size="18" />
        <strong>{{ toolbarModeLabel }}</strong>
        <span class="os-badge os-badge--blue">{{ testOnly ? '진단 모드' : 'AI 플래너' }}</span>
      </div>

      <div class="os-toolbar__spacer"></div>

      <div class="planner-toolbar-actions">
        <RouterLink v-if="testOnly" class="os-btn os-btn--sm" to="/planner">AI 여행 플래너 열기</RouterLink>
        <template v-else-if="stage !== 'quiz' && stage !== 'profile' && stage !== 'loading' && stage !== 'result'">
          <button v-if="savedProfile" type="button" class="os-btn os-btn--sm os-btn--ghost" @click="answers = copy(savedProfile); go('profile')">내 유형 보기</button>
          <RouterLink v-if="latestWasEdited" class="os-btn os-btn--sm os-btn--ghost" to="/trips">최근 일정</RouterLink>
          <button v-else-if="latest && (!latest.saved || latestSavedTrip)" type="button" class="os-btn os-btn--sm os-btn--ghost" @click="openLatest">최근 일정</button>
          <RouterLink class="os-btn os-btn--sm os-btn--ghost" to="/trips">내 여행 정보</RouterLink>
          <RouterLink class="os-btn os-btn--sm" to="/travel-test">내 여행 유형 알아보기 →</RouterLink>
        </template>
        <button v-else-if="stage !== 'welcome' && (savedProfile || latest)" type="button" class="os-btn os-btn--sm" @click="go('welcome')">플래너 홈</button>
      </div>
    </div>

    <div v-if="notice" class="planner-notice-wrap">
      <p class="os-alert os-alert--info" role="status">
        <OsIcon name="info" :size="15" />
        <span>{{ notice }}</span>
      </p>
    </div>

    <!-- STAGE: QUIZ (성향 진단 프로그램) -->
    <div v-if="stage === 'quiz'" class="quiz-shell">
      <div class="quiz-progress-bar">
        <div class="quiz-progress-meta">
          <span class="os-kicker">DIAGNOSTIC QUESTIONNAIRE</span>
          <span class="os-mono os-meta">문항 {{ questionIndex + 1 }} / {{ questions.length }} · 완료 {{ answeredCount }} ({{ quizProgressPercent }}%)</span>
        </div>
        <div
          class="os-progress"
          role="progressbar"
          aria-label="여행 취향 테스트 진행률"
          :aria-valuemin="0"
          :aria-valuemax="questions.length"
          :aria-valuenow="answeredCount"
        >
          <span :style="{ width: quizProgressPercent + '%' }"></span>
        </div>
      </div>

      <section class="quiz-main">
        <div :key="questionIndex" class="quiz-question-box">
          <header class="quiz-question-head">
            <span class="os-badge os-badge--blue os-mono">Q{{ questionIndex + 1 }} · 한 개 선택 시 자동 이동</span>
            <h1>{{ question.title }}</h1>
            <p class="os-muted">{{ question.hint }}</p>
          </header>

          <div class="quiz-choices">
            <button
              v-for="(option, index) in question.options"
              :key="option"
              type="button"
              class="tp-choice quiz-choice-tile"
              :aria-pressed="selected.includes(option)"
              @click="select(option)"
            >
              <ChoiceArt :symbol="symbols[questionIndex][index]" :tone="index + questionIndex" />
              <div class="quiz-choice-copy">
                <strong>{{ option }}</strong>
                <small v-if="question.notes">{{ question.notes[index] }}</small>
              </div>
              <span v-if="selected.includes(option)" class="quiz-choice-check" aria-hidden="true">
                <OsIcon name="check" :size="12" />
              </span>
            </button>
          </div>
        </div>
      </section>

      <footer class="quiz-footer">
        <button type="button" class="os-btn" :disabled="testOnly && questionIndex === 0" @click="changeQuestion(-1)">← 이전</button>
        <button type="button" class="os-btn os-btn--ghost" @click="changeQuestion(1, true)">건너뛰기</button>
      </footer>
    </div>

    <!-- STAGE: PROFILE (성향 진단 결과 · ID 카드 + 속성 시트) -->
    <div v-else-if="stage === 'profile'" class="profile-shell">
      <div class="profile-main">
        <!-- Traveler ID Card -->
        <article class="os-panel id-card">
          <header class="id-card-bar">
            <span class="id-card-brand">TRIPBIT OS · TRAVELER ID CARD</span>
            <span class="os-mono id-card-code">{{ personaCardMeta.code }}</span>
          </header>

          <div class="id-card-body">
            <div class="id-card-avatar">
              <span class="id-card-symbol" aria-hidden="true">{{ typeSymbols[profile.name] || '✦' }}</span>
              <span class="os-mono id-card-ver">ID-2026</span>
            </div>

            <div class="id-card-info">
              <span class="os-kicker">DIAGNOSTIC RESULT</span>
              <h1>{{ profile.name }}</h1>
              <p class="id-card-style">{{ profile.style }}</p>
              <p class="os-muted id-card-desc">{{ typeDescriptions[profile.name] || profile.description }}</p>
              <div v-if="profile.tags.length" class="id-card-tags">
                <span v-for="tag in profile.tags.slice(0, 5)" :key="tag" class="os-badge os-badge--blue">#{{ tag }}</span>
              </div>
            </div>
          </div>

          <dl class="id-card-props">
            <div>
              <dt>선호 장소</dt>
              <dd>{{ answers[4]?.join(' · ') || '자유 탐험' }}</dd>
            </div>
            <div>
              <dt>기대 활동</dt>
              <dd>{{ answers[1]?.join(' · ') || '맞춤 여정' }}</dd>
            </div>
            <div>
              <dt>대표 성향</dt>
              <dd class="os-mono">{{ topScoreTrait ? `${topScoreTrait.label} ${topScoreTrait.score}%` : '-' }}</dd>
            </div>
          </dl>
        </article>

        <!-- Property Sheet: 5-axis Scores -->
        <fieldset class="os-group">
          <legend>5대 여행 성향 지수</legend>
          <div class="score-list">
            <div v-for="(score, index) in profile.scores" :key="scores[index]" class="score-row">
              <strong class="score-name">{{ scores[index] }}</strong>
              <div
                class="os-progress score-meter"
                role="meter"
                :aria-label="scores[index]"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="score"
              >
                <span :style="{ width: Math.max(4, score) + '%' }"></span>
              </div>
              <span class="os-mono score-pct">{{ score }}%</span>
            </div>
          </div>
        </fieldset>

        <!-- Property Sheet: Recommended Destinations -->
        <fieldset class="os-group">
          <legend>맞춤 추천 여행지</legend>
          <div class="rec-grid">
            <article v-for="region in profile.recommended" :key="region" class="os-panel rec-card">
              <div class="rec-media" :class="{ 'is-artwork': isArtworkImage(region) }">
                <img v-if="destinationImage(region)" :src="destinationImage(region)" :alt="region" draggable="false">
              </div>
              <div class="rec-body">
                <strong>{{ region }}</strong>
                <button type="button" class="os-btn os-btn--sm" @click="startTrip(region)">여행 계획하기 →</button>
              </div>
            </article>
          </div>
        </fieldset>
      </div>

      <!-- Right Action Pane -->
      <aside class="profile-aside" aria-label="결과 작업 메뉴">
        <span class="os-kicker">ACTIONS</span>
        <button type="button" class="os-btn os-btn--primary os-btn--lg os-btn--block" @click="startTrip()">
          내 취향으로 여행 계획하기 →
        </button>

        <div class="os-panel profile-aside-menu">
          <button type="button" class="os-nav__item" @click="startQuiz()">
            <OsIcon name="back" :size="14" />
            <span>이전 · 취향 수정</span>
          </button>
          <button type="button" class="os-nav__item" @click="startQuiz(true)">
            <OsIcon name="refresh" :size="14" />
            <span>다시 테스트하기</span>
          </button>
          <button type="button" class="os-nav__item" @click="saveProfile">
            <OsIcon name="download" :size="14" />
            <span>결과 저장하기</span>
          </button>
          <button type="button" class="os-nav__item" @click="share">
            <OsIcon name="share" :size="14" />
            <span>결과 공유하기</span>
          </button>
        </div>
      </aside>
    </div>

    <!-- STAGE: LOADING (OS Subwindow Dialog) -->
    <div v-else-if="stage === 'loading'" class="loading-shell">
      <section class="os-subwindow loading-dialog" aria-label="AI 여행 일정 생성">
        <div class="os-subwindow__bar">
          <span>AI 일정 생성기</span>
          <span class="os-mono">WORKING</span>
        </div>
        <div class="os-subwindow__body loading-body">
          <div class="loading-head">
            <OsIcon name="planner" :size="36" />
            <div>
              <h1>나만의 여행을 준비하고 있어요</h1>
              <p class="os-meta">선택한 조건과 성향을 바탕으로 최적의 동선을 구성합니다.</p>
            </div>
          </div>

          <div class="os-progress loading-bar" aria-hidden="true">
            <span :style="{ width: requestingProposal ? '78%' : '36%' }"></span>
          </div>

          <ol class="loading-steps" aria-live="polite">
            <li :aria-current="!requestingProposal ? 'step' : undefined" :class="{ 'is-done': requestingProposal }">
              <span class="os-mono">{{ requestingProposal ? '[✓]' : '[…]' }}</span>
              <span>여행 지역과 조건 확인 중</span>
            </li>
            <li :aria-current="requestingProposal ? 'step' : undefined">
              <span class="os-mono">{{ requestingProposal ? '[…]' : '[ ]' }}</span>
              <span>AI 여행 일정 생성 중</span>
            </li>
          </ol>

          <div class="loading-actions">
            <button type="button" class="os-btn" @click="stopLoading">조건으로 돌아가기</button>
          </div>
        </div>
      </section>
    </div>

    <!-- AI Planner Prompt Bar (Conditions & Pending Proposal Modification) -->
    <section
      v-if="(['welcome', 'intro', 'conditions'].includes(stage) && !testOnly) || (stage === 'result' && proposal?.status === 'PENDING' && !approvedPlanId)"
      class="planner-ai-bar"
      aria-label="AI 플래너 대화"
    >
      <div class="os-panel planner-ai-panel">
        <div v-if="stage !== 'result' && pendingSuggestions.length" class="planner-ai-pending">
          <span class="os-kicker">생성된 AI 일정</span>
          <div class="planner-ai-pending-list">
            <button
              v-for="item in pendingSuggestions"
              :key="item.suggestionId"
              type="button"
              class="os-btn os-btn--sm os-btn--lime"
              :disabled="plannerBusy"
              @click="openPendingSuggestion(item.suggestionId)"
            >
              <OsIcon name="calendar" :size="12" />
              <span>{{ item.reason ? item.reason.slice(0, 26) : `일정 제안 #${item.suggestionId}` }} 보기</span>
            </button>
          </div>
        </div>

        <div v-if="stage === 'result' && proposalVersions.length > 1" class="planner-ai-version">
          <label class="planner-ai-label">
            <span>비교할 일정 제안</span>
            <select
              class="os-input planner-ai-select"
              :value="proposal.suggestionId"
              :disabled="plannerBusy || approving"
              @change="proposal = proposalVersions.find(item => String(item.suggestionId) === $event.target.value)"
            >
              <option v-for="(item, index) in proposalVersions" :key="item.suggestionId" :value="item.suggestionId">
                {{ index === 0 ? '원안' : '수정안 ' + index }}
              </option>
            </select>
          </label>
        </div>

        <form class="planner-ai-form" @submit.prevent="sendPlannerPrompt">
          <label class="planner-ai-label planner-ai-input-wrap">
            <span class="os-kicker">{{ stage === 'result' ? 'AI에게 일정 수정 요청' : 'AI에게 여행 조건 알려주기' }}</span>
            <input
              v-model="plannerPrompt"
              class="os-input"
              maxlength="10000"
              :readonly="plannerBusy || approving"
              :placeholder="stage === 'result' ? '첫날을 실내 명소 위주로 바꿔줘' : '부산에 2명이서 2박 3일 여행을 가고 싶어요'"
            >
          </label>
          <div class="planner-ai-actions">
            <button type="submit" class="os-btn os-btn--sm os-btn--lime" :disabled="plannerBusy || approving || !plannerPrompt.trim()">보내기</button>
            <button v-if="stage === 'result'" type="button" class="os-btn os-btn--sm" :disabled="plannerBusy || approving" @click="rejectProposal">제안 거절</button>
          </div>
        </form>

        <p v-if="plannerBusy" class="os-meta" role="status">요청을 처리하고 있어요.</p>
        <div v-if="stage !== 'result' && plannerReply" class="planner-ai-reply">
          <p>{{ plannerReply.content }}</p>
          <ul v-if="plannerReply.questions?.length" class="planner-ai-questions">
            <li v-for="q in plannerReply.questions" :key="q">{{ q }}</li>
          </ul>
          <div v-if="plannerReply.ready" class="planner-ai-ready-actions">
            <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="plannerBusy" @click="generate()">
              <OsIcon name="sparkle" :size="13" />
              <span>이 조건으로 AI 일정 생성하기</span>
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- STAGE: RESULT (AI Itinerary Document) -->
    <TripResult
      v-if="stage === 'result' && (proposal || itinerary.length)"
      v-model="itinerary"
      :trip="trip"
      :profile="profile"
      :proposal="proposal"
      :approved-plan-id="approvedPlanId"
      :approving="approving"
      :saved="saved"
      :saved-id="savedId"
      :cover="destinationImage(trip.region)"
      @edit="go('conditions')"
      @regenerate="generate(true)"
      @save="saveTrip"
    />

    <!-- STAGE: CONDITIONS / WELCOME / INTRO (Desktop Wizard) -->
    <TripConditions
      v-else-if="stage !== 'quiz' && stage !== 'profile' && stage !== 'loading'"
      v-model="trip"
      :profile="profile"
      :show-back="Boolean(savedProfile)"
      @back="go('profile')"
      @generate="generate()"
    />
  </div>
</template>

<style scoped>
.planner-app {
  background: var(--os-paper);
}

.planner-app[data-stage='result'] {
  flex: none;
  min-height: 100%;
}

.planner-ai-pending {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--os-line-soft);
}

.planner-ai-pending-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.planner-ai-ready-actions {
  padding-top: 4px;
}

.planner-toolbar {
  flex: none;
}

.planner-mode {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: var(--os-text-sm);
}

.planner-toolbar-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.planner-notice-wrap {
  flex: none;
  padding: 8px 12px 0;
  background: var(--os-paper);
}

.planner-ai-bar {
  flex: none;
  padding: 10px 12px 0;
  background: var(--os-paper);
}

.planner-ai-panel {
  display: grid;
  gap: 8px;
  padding: 10px 12px;
}

.planner-ai-version {
  display: flex;
  align-items: center;
  gap: 8px;
}

.planner-ai-form {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}

.planner-ai-label {
  display: grid;
  gap: 4px;
  font-size: var(--os-text-xs);
  font-weight: 700;
}

.planner-ai-input-wrap {
  flex: 1;
  min-width: 220px;
}

.planner-ai-select {
  min-width: 160px;
}

.planner-ai-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.planner-ai-reply {
  display: grid;
  gap: 4px;
  font-size: var(--os-text-sm);
  color: var(--os-ink);
}

.planner-ai-questions {
  margin: 0;
  padding-left: 18px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

/* ─── QUIZ (성향 진단 프로그램) ─── */
.quiz-shell {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
}

.quiz-progress-bar {
  flex: none;
  display: grid;
  gap: 6px;
  padding: 12px 20px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.quiz-progress-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.quiz-main {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 20px 24px;
}

.quiz-question-box {
  max-width: 820px;
  margin: 0 auto;
  display: grid;
  gap: 16px;
}

.quiz-question-head {
  display: grid;
  gap: 6px;
  justify-items: start;
}

.quiz-question-head h1 {
  font-size: var(--os-text-2xl);
  color: var(--os-ink);
}

.quiz-choices {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.quiz-choice-tile {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  transition: background var(--os-fast), border-color var(--os-fast);
}

.quiz-choice-tile:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.quiz-choice-tile[aria-pressed='true'] {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: inset 2px 0 0 var(--os-blue-500);
}

.quiz-choice-copy {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.quiz-choice-copy strong {
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.quiz-choice-copy small {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.quiz-choice-check {
  position: absolute;
  top: 7px;
  right: 7px;
  display: inline-grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border-radius: var(--os-radius-xs);
  background: var(--os-blue-500);
  color: var(--os-white);
}

.quiz-footer {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 20px;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

/* ─── PROFILE (ID 카드 + 속성 시트) ─── */
.profile-shell {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 248px;
  flex: 1;
  min-height: 0;
}

.profile-main {
  display: grid;
  align-content: start;
  gap: 16px;
  min-height: 0;
  overflow: auto;
  padding: 18px 22px;
}

.id-card {
  overflow: hidden;
}

.id-card-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 12px;
  background: var(--os-blue-500);
  color: var(--os-white);
  font-size: var(--os-text-xs);
  font-weight: 700;
}

.id-card-code {
  opacity: 0.9;
}

.id-card-body {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px;
}

.id-card-avatar {
  flex: none;
  display: grid;
  place-items: center;
  gap: 4px;
  width: 84px;
  height: 92px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-50);
}

.id-card-symbol {
  font-size: 36px;
  line-height: 1;
}

.id-card-ver {
  font-size: 10px;
  color: var(--os-ink-3);
}

.id-card-info {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.id-card-info h1 {
  font-size: var(--os-text-2xl);
  color: var(--os-ink);
}

.id-card-style {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-blue-700);
}

.id-card-desc {
  font-size: var(--os-text-sm);
}

.id-card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 2px;
}

.id-card-props {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin: 0;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.id-card-props > div {
  padding: 9px 12px;
  border-right: 1px solid var(--os-line-soft);
}

.id-card-props > div:last-child {
  border-right: 0;
}

.id-card-props dt {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
  font-weight: 700;
}

.id-card-props dd {
  margin: 2px 0 0;
  font-size: var(--os-text-sm);
  font-weight: 600;
  color: var(--os-ink);
}

.score-list {
  display: grid;
  gap: 9px;
}

.score-row {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 44px;
  align-items: center;
  gap: 10px;
}

.score-name {
  font-size: var(--os-text-sm);
}

.score-pct {
  text-align: right;
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-blue-700);
}

.rec-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.rec-card {
  overflow: hidden;
  display: grid;
}

.rec-media {
  height: 92px;
  background: var(--os-sky-50);
  border-bottom: 1px solid var(--os-line-soft);
  overflow: hidden;
  display: grid;
  place-items: center;
}

.rec-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.rec-media.is-artwork img {
  width: 72px;
  height: 72px;
  object-fit: contain;
}

.rec-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 10px;
}

.profile-aside {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 14px;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.profile-aside-menu {
  padding: 6px;
  display: grid;
  gap: 2px;
}

/* ─── LOADING (OS Dialog) ─── */
.loading-shell {
  flex: 1;
  display: grid;
  place-items: center;
  padding: 24px;
  background: var(--os-sky-25);
}

.loading-dialog {
  width: min(440px, 100%);
}

.loading-body {
  display: grid;
  gap: 14px;
}

.loading-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.loading-head h1 {
  font-size: var(--os-text-lg);
}

.loading-steps {
  list-style: none;
  display: grid;
  gap: 6px;
  padding: 10px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  font-size: var(--os-text-sm);
}

.loading-steps li {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--os-ink-2);
}

.loading-steps li[aria-current='step'] {
  color: var(--os-blue-700);
  font-weight: 700;
}

.loading-steps li.is-done {
  color: #2f7a35;
}

.loading-actions {
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 900px) {
  .profile-shell {
    grid-template-columns: 1fr;
  }
  .profile-aside {
    border-left: 0;
    border-top: 1px solid var(--os-line);
  }
  .quiz-choices {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .rec-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  }
}

@media (max-width: 560px) {
  .quiz-choices {
    grid-template-columns: 1fr;
  }
  .id-card-body {
    flex-direction: column;
    align-items: flex-start;
  }
  .id-card-props {
    grid-template-columns: 1fr;
  }
  .id-card-props > div {
    border-right: 0;
    border-bottom: 1px solid var(--os-line-soft);
  }
}
</style>
