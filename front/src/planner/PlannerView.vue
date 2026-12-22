<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'
import { api } from '../api'
import { analyze, initConditions, normalizeAnswers, plusDays, questions, regions } from './data'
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
const previousProposal = ref(null)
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
const profileTab = ref(0)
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
  '여유로운 낭만 수집가': { code: 'ROMANCE · 01', art: 'collage/cat-clay.png', gradient: 'linear-gradient(135deg, #2157d8 0%, #3790f5 52%, #68d8ff 100%)' },
  '발길 닿는 대로 방랑자': { code: 'DRIFTER · 02', art: 'collage/cat-clay.png', gradient: 'linear-gradient(135deg, #1d5ed6 0%, #2ca3ec 54%, #5de3da 100%)' },
  '위장이 이끄는 여행가': { code: 'GOURMET · 03', art: 'collage/cat-clay.png', gradient: 'linear-gradient(135deg, #2758dc 0%, #4884f8 52%, #67cbff 100%)' },
  '오늘만 사는 부르주아': { code: 'LUXURY · 04', art: 'collage/astronaut-clay.png', gradient: 'linear-gradient(135deg, #274fd1 0%, #4d7af4 52%, #7cc4ff 100%)' },
  '호기심 가득한 모험가': { code: 'EXPLORER · 05', art: 'collage/astronaut-clay.png', gradient: 'linear-gradient(135deg, #1b63d9 0%, #29a6f2 52%, #64e7df 100%)' },
  '전국 도감 정복자': { code: 'COLLECTOR · 06', art: 'collage/rocket-clay.png', gradient: 'linear-gradient(135deg, #1e52d2 0%, #348bf4 54%, #6ad4ff 100%)' },
  '셔터를 멈출 수 없는 여행가': { code: 'SHUTTER · 07', art: 'collage/cat-clay.png', gradient: 'linear-gradient(135deg, #225dda 0%, #3f96f8 52%, #7ad8ff 100%)' },
  '분 단위 여행 설계자': { code: 'PLANNER · 08', art: 'collage/astronaut-clay.png', gradient: 'linear-gradient(135deg, #1d50d8 0%, #3282f2 54%, #5ccbfa 100%)' },
  '지갑 지킴이 탐험대': { code: 'SMART · 09', art: 'collage/rocket-clay.png', gradient: 'linear-gradient(135deg, #1968ce 0%, #2ea8e8 54%, #72e6cf 100%)' },
}
const personaCardMeta = computed(() => personaCharacters[profile.value?.name] || personaCharacters['호기심 가득한 모험가'])
const personaAvatarSrc = computed(() => import.meta.env.BASE_URL + personaCardMeta.value.art)
const profileTabs = [
  { num: '01', label: '나의 여행 카드' },
  { num: '02', label: '취향 분석 그래프' },
  { num: '03', label: '추천 여행지' },
]
function stepProfileTab(delta) {
  profileTab.value = (profileTab.value + delta + profileTabs.length) % profileTabs.length
}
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
  if (previous == null) return
  generation++
  conversationId.value = null
  plannerReply.value = null
  plannerPrompt.value = ''
  approvedPlanId.value = null
  proposal.value = null
  previousProposal.value = null
  proposalVersions.value = []
  if (stage.value === 'loading' || stage.value === 'result') go('conditions')
}, { immediate: true })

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
      previousProposal.value = proposal.value
      proposalVersions.value.push(result.suggestion)
      proposal.value = result.suggestion
      notice.value = '수정된 일정을 타임라인에 색상으로 표시했어요.'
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
    previousProposal.value = null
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
  if (next === 'profile') profileTab.value = 0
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
  }, 750)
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
    const ktxEnabled = Boolean(current.ktx?.enabled)
    const ktxPayload = ktxEnabled
      ? {
          origin: current.ktx.origin || 'SEOUL',
          destination: current.ktx.destination || 'BUSAN',
          date: current.ktx.date || current.start,
          time: current.ktx.time || '11:00',
          mode: current.ktx.mode || 'ARRIVE_BY',
        }
      : null
    const effectiveStartDate = ktxEnabled
      ? (current.ktx.recommendedArrivalDate || ktxPayload.date || current.start)
      : current.start
    const effectiveEndDate = current.end && current.end >= effectiveStartDate
      ? current.end
      : plusDays(effectiveStartDate, Math.max(0, (current.days || 1) - 1))

    const transitNoteParts = []
    if (current.departureRegion) transitNoteParts.push(`출발 지역: ${current.departureRegion}`)
    if (current.transitMode === 'BUS') transitNoteParts.push('선호 교통: 고속·시외버스')
    else if (current.transitMode === 'KTX') transitNoteParts.push('선호 교통: KTX')
    else if (current.transitMode === 'AIR') transitNoteParts.push('선호 교통: 항공편 연계')
    const combinedNotes = [transitNoteParts.length ? `[${transitNoteParts.join(' · ')}]` : '', current.notes?.trim() || '']
      .filter(Boolean)
      .join(' ')

    const body = {
      conversationId: id,
      regionId: conditionRegion.value?.label === current.region ? conditionRegion.value.id : region.regionId,
      startDate: effectiveStartDate,
      endDate: effectiveEndDate,
      travelerCount: current.people,
      budget: current.budget,
      transportType: transportCodes[current.transport] || null,
      preferences: preferences.length ? preferences.slice(0, 20) : null,
      message: combinedNotes || null,
      ...(ktxPayload ? { ktx: ktxPayload } : {}),
    }
    const result = await auth.request('/ai/plan-suggestions', { method: 'POST', body })
    if (attempt !== generation) return
    proposal.value = result
    previousProposal.value = null
    proposalVersions.value = [result]
    approvedPlanId.value = null
    go('result')
    notice.value = 'AI 여행 일정이 생성되었어요! 아래 일정을 확인하고 "내 여행에 담기"로 저장해 보세요.'
  } catch (error) {
    if (attempt !== generation) return
    go(regenerate ? 'result' : 'conditions')
    if (error?.code === 'KTX_NO_MATCHING_TRAIN') {
      notice.value = '선택한 날짜와 시간에 맞는 KTX 열차가 없어요. KTX 출발일과 기준 시각을 다시 선택해 주세요.'
    } else if (error?.code === 'KTX_DESTINATION_MISMATCH') {
      notice.value = 'KTX 도착역과 선택한 여행 지역이 일치하지 않아요. 도착역과 여행 지역을 맞춰 주세요.'
    } else {
      notice.value = error.message || 'AI 여행 일정을 생성하지 못했어요.'
    }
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

    <!-- STAGE: PROFILE (성향 진단 결과 · 카드 비율 EXPLORER PASS + 액션 카드) -->
    <div v-else-if="stage === 'profile'" class="profile-shell">
      <nav class="pass-tabs" role="tablist" aria-label="성향 결과 보기 탭">
        <button
          v-for="(tab, idx) in profileTabs"
          :key="tab.num"
          type="button"
          role="tab"
          class="pass-tab"
          :class="{ 'is-active': profileTab === idx }"
          :aria-selected="profileTab === idx"
          @click="profileTab = idx"
        >
          <span class="pass-tab__num os-mono">{{ tab.num }}</span>
          <span>{{ tab.label }}</span>
        </button>
      </nav>

      <div class="profile-stage">
        <!-- Left/Center: Credit-Card Ratio Explorer Pass Carousel -->
        <div class="pass-carousel">
          <button
            type="button"
            class="pass-arrow"
            aria-label="이전 결과 카드"
            @click="stepProfileTab(-1)"
          >
            <OsIcon name="back" :size="15" />
          </button>

          <article
            class="pass-card"
            :style="{ background: personaCardMeta.gradient }"
            aria-label="나의 여행 성향 패스 카드"
          >
            <div class="pass-card__rings" aria-hidden="true" />

            <!-- Card Top Bar: Gold IC Chip + Brand + Code + NFC -->
            <header class="pass-card__top">
              <div class="pass-card__brand">
                <svg class="pass-chip" viewBox="0 0 38 28" aria-hidden="true">
                  <defs>
                    <linearGradient id="pass-chip-gold" x1="0" y1="0" x2="1" y2="1">
                      <stop offset="0%" stop-color="#f7e3a1" />
                      <stop offset="50%" stop-color="#e2be67" />
                      <stop offset="100%" stop-color="#c99b3b" />
                    </linearGradient>
                  </defs>
                  <rect x="1" y="1" width="36" height="26" rx="5" fill="url(#pass-chip-gold)" stroke="#9a7426" stroke-width="1" />
                  <path d="M13 1v26M25 1v26M1 10h12M25 10h12M1 18h12M25 18h12" stroke="#8e691e" stroke-opacity="0.55" stroke-width="1" fill="none" />
                </svg>
                <span class="pass-card__title"><strong>TRIPBIT</strong> EXPLORER PASS</span>
              </div>
              <div class="pass-card__code-wrap">
                <span class="pass-card__code os-mono">{{ personaCardMeta.code }}</span>
                <svg class="pass-nfc" viewBox="0 0 18 18" aria-hidden="true">
                  <path d="M5.5 6.5a4 4 0 0 1 0 5M8.5 4.5a6.8 6.8 0 0 1 0 9M11.5 2.5a9.6 9.6 0 0 1 0 13" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" />
                </svg>
              </div>
            </header>

            <!-- TAB 0: 01 나의 여행 카드 -->
            <template v-if="profileTab === 0">
              <div class="pass-card__main">
                <div class="pass-avatar">
                  <img :src="personaAvatarSrc" :alt="profile.name" draggable="false">
                  <span class="pass-avatar__badge" aria-hidden="true">{{ typeSymbols[profile.name] || '✦' }}</span>
                </div>

                <div class="pass-info">
                  <span class="pass-kicker">MY TRAVEL PERSONA</span>
                  <h1>{{ profile.name }}</h1>
                  <p class="pass-style">{{ profile.style }}</p>
                  <p class="pass-desc">{{ typeDescriptions[profile.name] || profile.description }}</p>
                  <div v-if="profile.tags.length" class="pass-tags">
                    <span v-for="tag in profile.tags.slice(0, 4)" :key="tag" class="pass-tag">#{{ tag }}</span>
                  </div>
                </div>
              </div>

              <dl class="pass-footer">
                <div>
                  <dt>선호 장소</dt>
                  <dd>{{ answers[4]?.join(' · ') || '자유 탐험' }}</dd>
                </div>
                <div>
                  <dt>기대 활동</dt>
                  <dd>{{ answers[1]?.join(' · ') || '맞춤 여정' }}</dd>
                </div>
                <div class="pass-footer__right">
                  <dt>ISSUED</dt>
                  <dd class="os-mono">ORBIT · 2026</dd>
                </div>
              </dl>
            </template>

            <!-- TAB 1: 02 취향 분석 그래프 -->
            <template v-else-if="profileTab === 1">
              <div class="pass-subview">
                <div class="pass-subview__head">
                  <div>
                    <span class="pass-kicker">TRAIT ANALYTICS</span>
                    <h2 class="pass-subview__title">{{ profile.name }} · 5대 성향 지수</h2>
                  </div>
                  <span v-if="topScoreTrait" class="pass-pill-accent os-mono">
                    TOP · {{ topScoreTrait.label }} {{ topScoreTrait.score }}%
                  </span>
                </div>

                <div class="pass-scores">
                  <div v-for="(score, index) in profile.scores" :key="scores[index]" class="pass-score-row">
                    <strong class="pass-score-name">{{ scores[index] }}</strong>
                    <div
                      class="pass-meter"
                      role="meter"
                      :aria-label="scores[index]"
                      aria-valuemin="0"
                      aria-valuemax="100"
                      :aria-valuenow="score"
                    >
                      <span :style="{ width: Math.max(6, score) + '%' }" />
                    </div>
                    <span class="pass-score-pct os-mono">{{ score }}%</span>
                  </div>
                </div>
              </div>
            </template>

            <!-- TAB 2: 03 추천 여행지 -->
            <template v-else>
              <div class="pass-subview">
                <div class="pass-subview__head">
                  <div>
                    <span class="pass-kicker">RECOMMENDED DESTINATIONS</span>
                    <h2 class="pass-subview__title">{{ profile.name }} 맞춤 추천 여행지</h2>
                  </div>
                </div>

                <div class="pass-rec-grid">
                  <article v-for="region in profile.recommended" :key="region" class="pass-rec-card">
                    <div class="pass-rec-media" :class="{ 'is-artwork': isArtworkImage(region) }">
                      <img v-if="destinationImage(region)" :src="destinationImage(region)" :alt="region" draggable="false">
                    </div>
                    <div class="pass-rec-body">
                      <strong>{{ region }}</strong>
                      <button type="button" class="pass-rec-btn" @click="startTrip(region)">계획하기 →</button>
                    </div>
                  </article>
                </div>
              </div>
            </template>
          </article>

          <button
            type="button"
            class="pass-arrow"
            aria-label="다음 결과 카드"
            @click="stepProfileTab(1)"
          >
            <OsIcon name="forward" :size="15" />
          </button>
        </div>

        <!-- Right Action Card (TRIPBIT OS Mini Glass Panel) -->
        <aside class="pass-actions-card" aria-label="결과 작업 메뉴">
          <div class="pass-actions-card__bar" aria-hidden="true">
            <span class="pass-actions-card__dots">
              <i class="is-coral" /><i class="is-lime" /><i class="is-aqua" />
            </span>
            <span class="os-mono pass-actions-card__kicker">PASS MENU</span>
          </div>

          <div class="pass-actions-card__body">
            <button type="button" class="pass-primary-cta" @click="startTrip()">
              내 취향으로 여행 계획하기 →
            </button>

            <div class="pass-action-list">
              <button type="button" class="pass-action-item" @click="startQuiz()">
                <OsIcon name="back" :size="14" />
                <span>이전 · 취향 수정</span>
              </button>
              <button type="button" class="pass-action-item" @click="startQuiz(true)">
                <OsIcon name="refresh" :size="14" />
                <span>다시 테스트하기</span>
              </button>
              <button type="button" class="pass-action-item" @click="saveProfile">
                <OsIcon name="download" :size="14" />
                <span>결과 저장하기</span>
              </button>
              <button type="button" class="pass-action-item" @click="share">
                <OsIcon name="share" :size="14" />
                <span>결과 공유하기</span>
              </button>
            </div>
          </div>
        </aside>
      </div>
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
      :previous-proposal="previousProposal"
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
  grid-auto-rows: 1fr;
  gap: 12px;
  align-items: stretch;
}

.quiz-choice-tile {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  min-height: 86px;
  height: 100%;
  padding: 12px 14px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast);
}

.quiz-choice-tile:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
  transform: translateY(-1px);
}

.quiz-choice-tile[aria-pressed='true'] {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: inset 2px 0 0 var(--os-blue-500);
}

.quiz-choice-copy {
  display: grid;
  gap: 3px;
  min-width: 0;
  flex: 1;
}

.quiz-choice-copy strong {
  font-size: var(--os-text-md);
  line-height: 1.32;
  color: var(--os-ink);
  word-break: keep-all;
}

.quiz-choice-copy small {
  font-size: var(--os-text-xs);
  line-height: 1.35;
  color: var(--os-ink-3);
  word-break: keep-all;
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

/* ─── PROFILE (TRIPBIT OS EXPLORER PASS 카드 UI) ─── */
.profile-shell {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 22px;
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 24px 20px 32px;
  background:
    radial-gradient(circle at 16% 18%, rgba(126, 232, 255, 0.34) 0%, transparent 42%),
    radial-gradient(circle at 86% 20%, rgba(233, 255, 110, 0.28) 0%, transparent 38%),
    radial-gradient(circle at 52% 90%, rgba(86, 152, 255, 0.18) 0%, transparent 48%),
    radial-gradient(rgba(47, 105, 228, 0.08) 1px, transparent 1px),
    linear-gradient(180deg, #eff7ff 0%, #f8fcff 54%, #eaf4ff 100%);
  background-size: auto, auto, auto, 22px 22px, auto;
}

.pass-tabs {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  flex-wrap: wrap;
}

.pass-tab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px 8px 11px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 999px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.96) 0%, rgba(228, 242, 255, 0.9) 100%);
  color: var(--os-blue-700);
  font-size: 13px;
  font-weight: 700;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.95), 0 4px 12px -6px rgba(24, 58, 138, 0.22);
  transition: background var(--os-fast), color var(--os-fast), border-color var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.pass-tab:hover {
  border-color: var(--os-blue-500);
  background: linear-gradient(180deg, #ffffff 0%, #e4f2ff 100%);
  transform: translateY(-1px);
}

.pass-tab.is-active {
  border-color: var(--os-blue-700);
  background: linear-gradient(135deg, #275ee0 0%, #3a92f6 56%, #56cffc 100%);
  color: #ffffff;
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.55),
    0 10px 22px -10px rgba(47, 105, 228, 0.65);
}

.pass-tab__num {
  display: inline-grid;
  place-items: center;
  min-width: 24px;
  height: 20px;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--os-sky-100);
  color: var(--os-blue-700);
  font-size: 11px;
  font-weight: 800;
}

.pass-tab.is-active .pass-tab__num {
  background: var(--os-lime);
  color: var(--os-ink);
}

.profile-stage {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  width: min(940px, 100%);
}

.pass-carousel {
  display: flex;
  align-items: center;
  gap: 14px;
  flex: 1;
  min-width: 0;
  justify-content: center;
}

.pass-arrow {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1.5px solid var(--os-line-strong);
  background: linear-gradient(180deg, #ffffff 0%, #e5f1ff 100%);
  color: var(--os-blue-700);
  display: grid;
  place-items: center;
  flex: none;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.95), 0 6px 14px -6px rgba(24, 58, 138, 0.25);
  transition: background var(--os-fast), color var(--os-fast), border-color var(--os-fast), transform var(--os-fast);
}

.pass-arrow:hover {
  border-color: var(--os-lime-border);
  background: var(--os-btn-lime-gloss);
  color: var(--os-ink);
  transform: scale(1.07);
}

/* Credit-card / Explorer Pass Aspect Ratio (1.586:1) */
.pass-card {
  position: relative;
  width: min(560px, 100%);
  aspect-ratio: 1.586 / 1;
  min-height: 332px;
  padding: 20px 24px 18px;
  border-radius: 20px;
  border: 1.5px solid rgba(255, 255, 255, 0.65);
  color: #ffffff;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  overflow: hidden;
  box-shadow:
    inset 0 1.5px 0 rgba(255, 255, 255, 0.68),
    inset 0 -1px 0 rgba(233, 255, 110, 0.3),
    0 24px 44px -18px rgba(33, 81, 196, 0.45),
    0 8px 18px -10px rgba(33, 81, 196, 0.28);
}

.pass-card__rings {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    linear-gradient(128deg, rgba(255, 255, 255, 0.28) 0%, rgba(255, 255, 255, 0.04) 38%, transparent 56%),
    radial-gradient(circle at 18% 20%, rgba(255, 255, 255, 0.22) 0%, transparent 44%),
    radial-gradient(circle at 88% 82%, rgba(233, 255, 110, 0.28) 0%, transparent 46%);
}

.pass-card__rings::after {
  content: '';
  position: absolute;
  width: 260px;
  height: 260px;
  right: -76px;
  top: -66px;
  border-radius: 50%;
  border: 1.5px dashed rgba(255, 255, 255, 0.28);
}

.pass-card__top,
.pass-card__main,
.pass-footer,
.pass-subview {
  position: relative;
  z-index: 1;
}

.pass-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.pass-card__brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.pass-chip {
  width: 36px;
  height: 26px;
  flex: none;
  filter: drop-shadow(0 2px 4px rgba(0, 0, 0, 0.22));
}

.pass-card__title {
  font-size: 11.5px;
  letter-spacing: 0.13em;
  color: rgba(235, 246, 255, 0.88);
  font-weight: 600;
}

.pass-card__title strong {
  color: #ffffff;
  font-weight: 800;
  margin-right: 4px;
}

.pass-card__code-wrap {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: rgba(230, 243, 255, 0.85);
}

.pass-card__code {
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(255, 255, 255, 0.1);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.pass-nfc {
  width: 16px;
  height: 16px;
  opacity: 0.78;
}

.pass-card__main {
  display: flex;
  align-items: center;
  gap: 18px;
  flex: 1;
  min-height: 0;
}

.pass-avatar {
  position: relative;
  width: 116px;
  height: 116px;
  flex: none;
  display: grid;
  place-items: center;
}

.pass-avatar img {
  width: 112px;
  height: 112px;
  object-fit: contain;
  filter: drop-shadow(0 12px 18px rgba(8, 22, 46, 0.44));
}

.pass-avatar__badge {
  position: absolute;
  right: 2px;
  bottom: 4px;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: rgba(20, 41, 74, 0.88);
  border: 1.5px solid rgba(255, 255, 255, 0.45);
  font-size: 14px;
  box-shadow: 0 4px 10px rgba(0, 0, 0, 0.3);
}

.pass-info {
  display: grid;
  gap: 5px;
  min-width: 0;
  flex: 1;
}

.pass-kicker {
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: 0.14em;
  color: var(--os-lime);
  text-shadow: 0 1px 4px rgba(17, 34, 71, 0.3);
}

.pass-info h1 {
  font-size: clamp(20px, 2.5vw, 26px);
  font-weight: 850;
  letter-spacing: -0.02em;
  color: #ffffff;
  line-height: 1.2;
  word-break: keep-all;
  text-shadow: 0 2px 10px rgba(16, 40, 96, 0.28);
}

.pass-style {
  font-size: 13px;
  font-weight: 700;
  color: #f4ffbd;
}

.pass-desc {
  font-size: 12px;
  line-height: 1.5;
  color: rgba(242, 250, 255, 0.92);
  word-break: keep-all;
}

.pass-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 3px;
}

.pass-tag {
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.36);
  background: rgba(255, 255, 255, 0.18);
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
}

.pass-footer {
  display: grid;
  grid-template-columns: 1fr 1fr auto;
  gap: 12px;
  margin: 0;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.28);
}

.pass-footer dt {
  font-size: 10px;
  color: rgba(226, 245, 255, 0.84);
  font-weight: 600;
}

.pass-footer dd {
  margin: 2px 0 0;
  font-size: 12.5px;
  font-weight: 700;
  color: #ffffff;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pass-footer__right {
  text-align: right;
}

/* Subviews inside the same Card Ratio Frame */
.pass-subview {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 14px;
  flex: 1;
  min-height: 0;
}

.pass-subview__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.pass-subview__title {
  margin-top: 3px;
  font-size: 18px;
  font-weight: 800;
  color: #ffffff;
}

.pass-pill-accent {
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(233, 255, 110, 0.2);
  border: 1px solid rgba(233, 255, 110, 0.55);
  color: #f3ff9c;
  font-size: 11px;
  font-weight: 700;
}

.pass-scores {
  display: grid;
  gap: 11px;
  margin: auto 0;
}

.pass-score-row {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) 42px;
  align-items: center;
  gap: 10px;
}

.pass-score-name {
  font-size: 13px;
  font-weight: 700;
  color: #eef7ff;
}

.pass-meter {
  height: 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  overflow: hidden;
}

.pass-meter > span {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #6ee7ff 0%, #93c5fd 55%, #e9ff6e 100%);
  transition: width 360ms ease;
}

.pass-score-pct {
  text-align: right;
  font-size: 12px;
  font-weight: 700;
  color: #c8ecff;
}

.pass-rec-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  flex: 1;
  align-items: stretch;
}

.pass-rec-card {
  display: flex;
  flex-direction: column;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.2);
  background: rgba(255, 255, 255, 0.1);
  backdrop-filter: blur(8px);
}

.pass-rec-media {
  flex: 1;
  min-height: 98px;
  background: rgba(15, 31, 61, 0.35);
  overflow: hidden;
  display: grid;
  place-items: center;
}

.pass-rec-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.pass-rec-media.is-artwork img {
  width: 68px;
  height: 68px;
  object-fit: contain;
}

.pass-rec-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 8px 10px;
  background: rgba(11, 25, 52, 0.42);
}

.pass-rec-body strong {
  font-size: 13px;
  color: #ffffff;
}

.pass-rec-btn {
  padding: 4px 8px;
  border: 1px solid rgba(255, 255, 255, 0.32);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.15);
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}

.pass-rec-btn:hover {
  background: #e9ff6e;
  border-color: #e9ff6e;
  color: #112247;
}

/* Right Action Card (TRIPBIT OS Mini Glass Window) */
.pass-actions-card {
  width: 236px;
  flex: none;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 14px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.96) 0%, rgba(235, 246, 255, 0.92) 100%);
  backdrop-filter: blur(12px);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.95), 0 16px 32px -14px rgba(33, 81, 196, 0.28);
  overflow: hidden;
  display: grid;
}

.pass-actions-card__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 26px;
  padding: 0 10px;
  background: var(--os-titlebar-bg);
  border-bottom: 1px solid var(--os-blue-700);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.55);
}

.pass-actions-card__dots {
  display: inline-flex;
  gap: 4px;
}

.pass-actions-card__dots i {
  display: block;
  width: 8px;
  height: 8px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.8);
}

.pass-actions-card__dots .is-coral { background: #ff8ea5; }
.pass-actions-card__dots .is-lime { background: #e9ff6e; }
.pass-actions-card__dots .is-aqua { background: #7ce8ff; }

.pass-actions-card__kicker {
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: rgba(255, 255, 255, 0.92);
}

.pass-actions-card__body {
  padding: 14px 13px 12px;
  display: grid;
  gap: 10px;
}

.pass-primary-cta {
  width: 100%;
  min-height: 42px;
  padding: 0 14px;
  border: 1.5px solid var(--os-lime-border);
  border-radius: 10px;
  background: var(--os-btn-lime-gloss);
  color: var(--os-ink);
  font-size: 13px;
  font-weight: 800;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.85), 0 8px 18px -8px rgba(140, 178, 22, 0.55);
  transition: filter var(--os-fast), transform var(--os-fast);
}

.pass-primary-cta:hover {
  filter: brightness(1.03);
  transform: translateY(-1px);
}

.pass-action-list {
  display: grid;
  gap: 3px;
}

.pass-action-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 8px 10px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: var(--os-ink-2);
  font-size: 12.5px;
  font-weight: 650;
  text-align: left;
  transition: background var(--os-fast), color var(--os-fast), border-color var(--os-fast);
}

.pass-action-item:hover {
  border-color: var(--os-sky-200);
  background: rgba(255, 255, 255, 0.88);
  color: var(--os-blue-700);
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
  .profile-stage {
    flex-direction: column;
    gap: 16px;
  }
  .pass-actions-card {
    width: min(560px, 100%);
  }
  .quiz-choices {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .profile-shell {
    padding: 16px 12px 24px;
    justify-content: flex-start;
  }
  .pass-carousel {
    gap: 6px;
    width: 100%;
  }
  .pass-arrow {
    width: 30px;
    height: 30px;
  }
  .pass-card {
    aspect-ratio: auto;
    min-height: 320px;
    padding: 16px;
    border-radius: 16px;
  }
  .pass-card__main {
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }
  .pass-avatar {
    width: 82px;
    height: 82px;
  }
  .pass-avatar img {
    width: 78px;
    height: 78px;
  }
  .pass-footer {
    grid-template-columns: 1fr 1fr;
  }
  .pass-footer__right {
    grid-column: 1 / -1;
    text-align: left;
  }
  .pass-rec-grid {
    grid-template-columns: 1fr;
  }
  .quiz-choices {
    grid-template-columns: 1fr;
  }
  .quiz-choice-tile {
    min-height: 70px;
  }
  .planner-toolbar {
    gap: 6px;
  }
  .planner-toolbar-actions {
    width: 100%;
    display: flex;
    flex-wrap: wrap;
    gap: 4px;
  }
  .planner-ai-form {
    flex-direction: column;
    align-items: stretch;
  }
  .planner-ai-actions {
    justify-content: flex-end;
  }
}
</style>
