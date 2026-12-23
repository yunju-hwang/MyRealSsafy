<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'
import { api } from '../api'
import { analyze, initConditions, normalizeAnswers, plusDays, questions, regions } from './data'
import { copy, durationLabel } from './itinerary'
import { readLocal, savedTrips, writeLocal } from './storage'
import QuizPixelIcon from './QuizPixelIcon.vue'
import PersonaDesktopResult from './PersonaDesktopResult.vue'
import TripConditions from './TripConditions.vue'
import TripResult from './TripResult.vue'
import OsIcon from '../os/OsIcon.vue'
import { places } from '../demoPlaces'
import { photoUrl } from '../placePhotos'
import { REGION_COORDS, REGION_DEFAULT_STATION } from './transportCatalog'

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
const generating = ref(false)
const requestingProposal = ref(false)
const generateError = ref('')
const generateErrorCode = ref('')
const lastGenerateRegenerate = ref(false)
const plannerPrompt = ref('')
const plannerReply = ref(null)
const plannerBusy = ref(false)
const conversationId = ref(null)
const conditionRegion = ref(null)
const proposalVersions = ref([])
const notice = ref('')
const budgetInsufficient = ref(false)
const conditionsRef = ref(null)
const savedId = ref(null)
const saved = ref(false)
let generation = 0
let advanceTimer
let loadingWasResult = false

const question = computed(() => questions[questionIndex.value])
const profile = computed(() => analyze(answers.value))
function destinationImage(region) {
  if (region === '부산') return import.meta.env.BASE_URL + 'places/busan-neon-sunset.png'
  const place = places.find(item => item.region === region)
  return place ? photoUrl(place.id) : null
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

function acceptRevision() {
  if (!previousProposal.value || !proposal.value) return
  previousProposal.value = null
  notice.value = '수정된 일정을 수락했어요! 마음에 드시면 “내 여행에 담기”로 저장해 보세요.'
}

async function rejectProposal() {
  if (plannerBusy.value || approving.value || proposal.value?.status !== 'PENDING' || approvedPlanId.value) return
  plannerBusy.value = true
  const suggestionId = proposal.value.suggestionId
  const hadPrevious = Boolean(previousProposal.value && previousProposal.value.suggestionId !== suggestionId)
  const attempt = generation
  try {
    await auth.request(`/ai/plan-suggestions/${suggestionId}/reject`, { method: 'POST' })
    if (attempt !== generation) return
    proposalVersions.value = proposalVersions.value.filter(item => item.suggestionId !== suggestionId)
    proposal.value = proposalVersions.value.at(-1) || (hadPrevious ? previousProposal.value : null)
    previousProposal.value = null
    if (!proposal.value) go('conditions')
    notice.value = hadPrevious ? '수정된 일정을 거절하고 이전 일정으로 되돌렸어요.' : '일정 제안을 거절했어요.'
  } catch (error) {
    if (attempt === generation) notice.value = error.message
  } finally {
    plannerBusy.value = false
  }
}
const toolbarModeLabel = computed(() => {
  if (stage.value === 'quiz') return '성향 진단 프로그램'
  if (stage.value === 'profile') return '여행 성향 진단서'
  if (stage.value === 'loading') return generateError.value ? 'AI 일정 생성 실패' : 'AI 일정 생성 중'
  if (stage.value === 'result') return 'AI 일정 문서'
  return '일정 설계 마법사'
})

const needsConditionEdit = computed(() =>
  ['KTX_DESTINATION_MISMATCH', 'KTX_NO_MATCHING_TRAIN', 'KTX_SELECTION_UNAVAILABLE',
    'BUS_DESTINATION_MISMATCH', 'BUS_SELECTION_UNAVAILABLE', 'BUS_FARE_UNAVAILABLE',
    'INVALID_TRANSPORT_SELECTION', 'AI_BUDGET_INSUFFICIENT'].includes(generateErrorCode.value),
)

function go(next) {
  if ((next === 'welcome' || next === 'intro') && !trip.value) trip.value = initConditions(answers.value)
  stage.value = next
  notice.value = ''
  if (next !== 'loading' && next !== 'result') {
    generateError.value = ''
    generateErrorCode.value = ''
  }
  if (next !== 'conditions') budgetInsufficient.value = false
  nextTick(() => {
    const host = focusedStep.value?.closest?.('.os-window__body')
    if (host) host.scrollTop = 0
    focusedStep.value?.focus({ preventScroll: true })
  })
}

function editConditionsFromError() {
  const code = generateErrorCode.value
  generateError.value = ''
  generateErrorCode.value = ''
  go('conditions')
  if (code === 'AI_BUDGET_INSUFFICIENT') {
    nextTick(() => conditionsRef.value?.jumpTo?.('budget'))
  } else if (code.startsWith('KTX_') || code.startsWith('BUS_') || code === 'INVALID_TRANSPORT_SELECTION') {
    nextTick(() => conditionsRef.value?.jumpTo?.('transport'))
  }
}

function retryGenerate() {
  if (generating.value || plannerBusy.value || approving.value) return
  generate(lastGenerateRegenerate.value)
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
  generating.value = false
  requestingProposal.value = false
  generateError.value = ''
  generateErrorCode.value = ''
  go(loadingWasResult ? 'result' : 'conditions')
}

function formatGenerateError(error) {
  if (error?.code === 'KTX_DESTINATION_MISMATCH') {
    return 'KTX 도착역과 여행 지역이 달라요. 도착역과 여행 지역을 맞춰 다시 시도해 주세요.'
  }
  if (error?.code === 'KTX_NO_MATCHING_TRAIN') {
    return '선택한 날짜와 시간에 맞는 열차가 없어요. 출발일이나 기준 시각을 바꿔 다시 시도해 주세요.'
  }
  if (error?.code === 'AI_BUDGET_INSUFFICIENT') {
    return '현재 인원과 여행 기간으로는 설정하신 예산에 맞추기 어려워요. 예산을 늘리거나 "예산 미정"으로 변경해 다시 시도해 주세요.'
  }
  if (error?.code === 'KTX_SELECTION_UNAVAILABLE') {
    return '선택한 KTX 열차를 현재 시간표에서 찾을 수 없어요. KTX 시간표를 다시 조회해 선택해 주세요.'
  }
  if (error?.code === 'KTX_API_NOT_CONFIGURED') {
    return '서버에 TAGO 열차정보 인증키(TAGO_TRAIN_API_KEY)가 설정되지 않았습니다.'
  }
  if (error?.code === 'BUS_SELECTION_UNAVAILABLE') {
    return '선택한 버스 편을 다시 조회할 수 없어요. 교통편을 다시 검색해 선택해 주세요.'
  }
  if (error?.code === 'BUS_DESTINATION_MISMATCH') {
    return '선택한 버스의 도착 지역·출발일과 여행 조건이 일치하지 않아요. 지역과 날짜를 확인해 주세요.'
  }
  if (error?.code === 'BUS_FARE_UNAVAILABLE') {
    return '선택한 버스 편의 운임 정보가 제공되지 않아 예산 검증이 어렵습니다. 다른 편을 선택하거나 예산을 미정으로 설정해 주세요.'
  }
  if (error?.code === 'INVALID_TRANSPORT_SELECTION') {
    return 'KTX와 버스를 동시에 적용할 수 없어요. 하나만 선택해 주세요.'
  }
  return error?.message || 'AI 여행 일정을 생성하지 못했어요. 잠시 후 다시 시도해 주세요.'
}

async function generate(regenerate = false) {
  if (generating.value || plannerBusy.value || approving.value) return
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
  lastGenerateRegenerate.value = regenerate
  generating.value = true
  requestingProposal.value = false
  generateError.value = ''
  generateErrorCode.value = ''
  budgetInsufficient.value = false
  if (!regenerate) {
    go('loading')
  }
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
    const transportType = transportCodes[current.transport]
      || (current.transport === 'AI 추천'
        ? (current.transitMode === 'LOCAL' ? 'CAR' : 'PUBLIC_TRANSPORT')
        : null)
    const busPayload = current.busSelection && !current.ktx?.enabled && !current.flightSelection ? current.busSelection : null
    const flightPayload = current.flightSelection && !current.ktx?.enabled && !busPayload
      ? {
          origin: current.flightSelection.origin,
          destination: current.flightSelection.destination,
          flightNumber: String(current.flightSelection.flightNumber),
          departureAt: current.flightSelection.departureAt,
        }
      : null
    const ktxEnabled = Boolean(current.ktx?.enabled && !busPayload && !flightPayload)
    const ktxPayload = ktxEnabled
      ? {
          origin: current.ktx.origin || 'SEOUL',
          destination: current.ktx.destination || 'BUSAN',
          date: current.ktx.date || current.start,
          time: current.ktx.time || '11:00',
          mode: current.ktx.mode || 'ARRIVE_BY',
          ...(current.ktx.trainNumber ? { trainNumber: String(current.ktx.trainNumber) } : {}),
          ...(current.ktx.departureAt ? { departureAt: current.ktx.departureAt } : {}),
        }
      : null

    const effectiveStartDate = current.planSelectionStartDate
      || (ktxEnabled ? (current.ktx.recommendedArrivalDate || ktxPayload.date || current.start) : current.start)
    const effectiveEndDate = current.end && current.end >= effectiveStartDate
      ? current.end
      : plusDays(effectiveStartDate, Math.max(0, (current.days || 1) - 1))

    // 대중교통 선택 + ktx/bus/flight 직접 미선택 시 서버 자동 교통 추천용 origin / originStation / departureTime 전달
    const autoOriginPayload = {}
    if (transportType === 'PUBLIC_TRANSPORT' && !ktxPayload && !busPayload && !flightPayload && current.departureRegion) {
      const originCoord = REGION_COORDS[current.departureRegion]
      const originStation = REGION_DEFAULT_STATION[current.departureRegion]
      if (originCoord) autoOriginPayload.origin = originCoord
      else if (originStation) autoOriginPayload.originStation = originStation
      autoOriginPayload.departureTime = current.departureTime || '08:00'
    }

    const transitNoteParts = []
    if (current.departureRegion) transitNoteParts.push(`출발 지역: ${current.departureRegion}`)
    if (current.transitMode === 'BUS') transitNoteParts.push('선호 교통: 고속·시외버스')
    else if (current.transitMode === 'KTX') transitNoteParts.push('선호 교통: KTX')
    else if (current.transitMode === 'AIR') transitNoteParts.push('선호 교통: 항공편 연계')
    const combinedNotes = [transitNoteParts.length ? `[${transitNoteParts.join(' · ')}]` : '', current.notes?.trim() || '']
      .filter(Boolean)
      .join(' ')

    const targetRegionCode = current.selectedRegionCode || regionCodes[current.region]
    const matchedRegion = (targetRegionCode && provinces.find(item => item.regionCode === String(targetRegionCode)))
      || region

    const body = {
      conversationId: id,
      regionId: conditionRegion.value?.label === current.region ? conditionRegion.value.id : matchedRegion.regionId,
      startDate: effectiveStartDate,
      endDate: effectiveEndDate,
      travelerCount: current.people,
      budget: current.budget,
      transportType,
      preferences: preferences.length ? preferences.slice(0, 20) : null,
      message: combinedNotes || null,
      ...autoOriginPayload,
      ...(ktxPayload ? { ktx: ktxPayload } : {}),
      ...(busPayload ? { bus: busPayload } : {}),
      ...(flightPayload ? { flight: flightPayload } : {}),
    }
    const result = await auth.request('/ai/plan-suggestions', { method: 'POST', body })
    if (attempt !== generation) return
    proposal.value = result
    previousProposal.value = null
    proposalVersions.value = [result]
    approvedPlanId.value = null
    budgetInsufficient.value = false
    generateError.value = ''
    generateErrorCode.value = ''
    go('result')
    notice.value = 'AI 여행 일정이 생성되었어요! 아래 일정을 확인하고 "내 여행에 담기"로 저장해 보세요.'
  } catch (error) {
    if (attempt !== generation) return
    generateErrorCode.value = error?.code || ''
    generateError.value = formatGenerateError(error)
    budgetInsufficient.value = error?.code === 'AI_BUDGET_INSUFFICIENT'
    if (regenerate) {
      // 기존 일정 재생성 실패 시 이전 결과 화면을 그대로 유지한 채 오류 안내 + 다시 시도 표시
      stage.value = 'result'
    }
  } finally {
    if (attempt === generation) {
      generating.value = false
      requestingProposal.value = false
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
        <template v-if="testOnly">
          <button
            v-if="stage !== 'profile'"
            type="button"
            class="os-btn os-btn--sm os-btn--primary"
            @click="savedProfile ? (answers = copy(savedProfile), go('profile')) : (answeredCount > 0 ? go('profile') : (notice = '아직 저장된 여행 유형이 없어요. 아래 진단 문항을 완료하면 바로 확인할 수 있어요.'))"
          >
            내 여행 유형 보기
          </button>
          <button v-else type="button" class="os-btn os-btn--sm os-btn--ghost" @click="startQuiz(true)">다시 진단하기</button>
          <RouterLink class="os-btn os-btn--sm" to="/planner">AI 여행 플래너 열기</RouterLink>
        </template>
        <template v-else-if="stage !== 'quiz' && stage !== 'profile' && stage !== 'loading' && stage !== 'result'">
          <button v-if="savedProfile" type="button" class="os-btn os-btn--sm os-btn--ghost" @click="answers = copy(savedProfile); go('profile')">내 여행 유형 보기</button>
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
        <button
          v-if="budgetInsufficient"
          type="button"
          class="os-btn os-btn--sm os-btn--primary"
          @click="stage = 'conditions'; nextTick(() => conditionsRef?.jumpTo?.('budget'))"
        >
          예산 입력으로 이동
        </button>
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
              <QuizPixelIcon :symbol="symbols[questionIndex][index]" :size="40" />
              <div class="quiz-choice-copy">
                <strong>{{ option }}</strong>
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

    <!-- STAGE: PROFILE (성향 진단 결과 · Y2K 레트로 데스크탑 캐릭터 쇼케이스) -->
    <div v-else-if="stage === 'profile'" class="profile-shell">
      <PersonaDesktopResult
        :profile="profile"
        :answers="answers"
        mode="planner"
        heading-tag="h1"
        @plan="startTrip"
        @edit-quiz="startQuiz()"
        @retake="startQuiz(true)"
        @save="saveProfile"
        @share="share"
      />
    </div>

    <!-- STAGE: LOADING / FAILURE (OS Subwindow Dialog) -->
    <div v-else-if="stage === 'loading'" class="loading-shell">
      <section class="os-subwindow loading-dialog" aria-label="AI 여행 일정 생성">
        <div class="os-subwindow__bar">
          <span>AI 일정 생성기</span>
          <span class="os-mono">{{ generateError ? 'ERROR' : 'WORKING' }}</span>
        </div>

        <div v-if="generateError" class="os-subwindow__body loading-body" role="alert">
          <div class="loading-head">
            <OsIcon name="info" :size="36" />
            <div>
              <h1>일정을 생성하지 못했어요</h1>
              <p class="os-meta">입력하신 여행 조건은 그대로 유지되어 있어요.</p>
            </div>
          </div>

          <p class="os-alert">{{ generateError }}</p>

          <div class="os-well loading-preserved os-mono">
            <span>{{ trip.region || '지역 미정' }}</span>
            <span v-if="trip.start && trip.end">· {{ trip.start }} ~ {{ trip.end }}</span>
            <span>· {{ trip.people }}명</span>
            <span>· {{ trip.transport }}</span>
          </div>

          <div class="loading-actions">
            <button
              type="button"
              class="os-btn os-btn--primary"
              :disabled="generating || plannerBusy || approving"
              @click="retryGenerate"
            >
              <OsIcon name="refresh" :size="13" />
              <span>{{ generating ? '다시 시도 중…' : '다시 시도' }}</span>
            </button>
            <button
              type="button"
              class="os-btn"
              :class="{ 'os-btn--lime': needsConditionEdit }"
              :disabled="generating"
              @click="editConditionsFromError"
            >
              조건 수정
            </button>
          </div>
        </div>

        <div v-else class="os-subwindow__body loading-body">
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

    <!-- Regenerate In-Progress / Failure Banner on Result Stage (keeps previous result intact!) -->
    <div v-if="stage === 'result' && (generating || generateError)" class="planner-notice-wrap">
      <div v-if="generating" class="os-alert os-alert--info" role="status">
        <OsIcon name="planner" :size="15" />
        <span>새로운 AI 여행 일정을 다시 생성하고 있어요…</span>
      </div>
      <div v-else class="os-alert planner-regen-error" role="alert">
        <OsIcon name="info" :size="15" />
        <span class="planner-regen-error__text">{{ generateError }}</span>
        <div class="planner-regen-error__actions">
          <button
            type="button"
            class="os-btn os-btn--sm os-btn--primary"
            :disabled="generating || plannerBusy || approving"
            @click="retryGenerate"
          >
            다시 시도
          </button>
          <button
            type="button"
            class="os-btn os-btn--sm"
            :disabled="generating"
            @click="editConditionsFromError"
          >
            조건 수정
          </button>
        </div>
      </div>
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
      :approving="approving || generating || plannerBusy"
      :saved="saved"
      :saved-id="savedId"
      :cover="destinationImage(trip.region)"
      @edit="go('conditions')"
      @regenerate="generate(true)"
      @save="saveTrip"
      @accept-revision="acceptRevision"
      @reject-revision="rejectProposal"
    />

    <!-- STAGE: CONDITIONS / WELCOME / INTRO (Desktop Wizard) -->
    <TripConditions
      ref="conditionsRef"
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

.loading-preserved {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px 10px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.planner-regen-error {
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.planner-regen-error__text {
  flex: 1 1 220px;
}

.planner-regen-error__actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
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
  max-width: 600px;
  margin: 0 auto;
  display: grid;
  gap: 18px;
}

.quiz-question-head {
  display: grid;
  gap: 6px;
  justify-items: center;
  text-align: center;
}

.quiz-question-head h1 {
  font-size: var(--os-text-2xl);
  color: var(--os-ink);
}

.quiz-choices {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  grid-auto-rows: 1fr;
  gap: 14px;
  align-items: stretch;
  max-width: 560px;
  width: 100%;
  margin: 0 auto;
}

.quiz-choice-tile {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  aspect-ratio: 1 / 0.86;
  min-height: 138px;
  padding: 16px 12px 14px;
  border: 2px dotted var(--os-blue-400);
  border-radius: 8px;
  background: linear-gradient(180deg, #ffffff 0%, #f5faff 100%);
  box-shadow: 3px 3px 0 rgba(47, 105, 228, 0.14);
  text-align: center;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.quiz-choice-tile:hover {
  border-color: var(--os-blue-600);
  background: linear-gradient(180deg, #ffffff 0%, #eaf4ff 100%);
  box-shadow: 4px 4px 0 rgba(47, 105, 228, 0.24);
  transform: translateY(-2px);
}

.quiz-choice-tile:hover :deep(.quiz-px-icon) {
  transform: translateY(-2px) scale(1.08);
}

.quiz-choice-tile[aria-pressed='true'] {
  border: 2px dotted var(--os-blue-700);
  background: linear-gradient(180deg, #fbffd6 0%, #e4f3ff 100%);
  box-shadow: 4px 4px 0 var(--os-blue-500);
}

.quiz-choice-copy {
  display: grid;
  place-items: center;
  gap: 2px;
  min-width: 0;
  width: 100%;
}

.quiz-choice-copy strong {
  font-size: 13.5px;
  font-weight: 750;
  line-height: 1.35;
  color: var(--os-ink);
  word-break: keep-all;
  text-align: center;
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

/* ─── PROFILE (흰색 바탕 + 가운데 아날로그 TV 카드 단독 배치) ─── */
.profile-shell {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 28px 20px 34px;
  background: #ffffff;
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
  .quiz-choices {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .profile-shell {
    padding: 12px 10px 22px;
    justify-content: flex-start;
  }
  .quiz-choices {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
  .quiz-choice-tile {
    aspect-ratio: 1 / 0.9;
    min-height: 112px;
    padding: 12px 10px;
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
