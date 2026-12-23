<script setup>
import { computed, ref, watch } from 'vue'
import { plusDays } from './data'
import { api } from '../api'
import { candidatesFor, durationLabel, money, optimizeStops, transferMinutes } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import TravelMap from '../TravelMap.vue'
import AttractionDetailModal from '../AttractionDetailModal.vue'
import CollectionFigurine from '../CollectionFigurine.vue'
import { REGION_LANDMARK_MAP } from '../collectionGeography'
import OsIcon from '../os/OsIcon.vue'
import { places } from '../demoPlaces'
import { airportLabel, ktxStationLabel } from './transportCatalog'

const props = defineProps({
  trip: { type: Object, required: true }, profile: { type: Object, required: true },
  saved: Boolean, savedId: String, cover: String,
  proposal: Object, previousProposal: Object, approvedPlanId: Number, approving: Boolean,
})
const itinerary = defineModel({ type: Array, required: true })
const emit = defineEmits(['edit', 'regenerate', 'save', 'accept-revision', 'reject-revision'])
const dayIndex = ref(0)
const selectedStop = ref('')
const dragging = ref(null)
const adding = ref(false)
const notice = ref('')
const detailOpen = ref(false)
const detailAttractionId = ref('')
const detailFallbackPlace = ref(null)

const proposalKindMeta = {
  ATTRACTION: { label: '명소', symbol: '🏛️', badge: 'os-badge--blue' },
  MEAL: { label: '식사', symbol: '🍽️', badge: 'os-badge--sun' },
  CAFE: { label: '카페', symbol: '☕', badge: 'os-badge--lime' },
}

const formatClock = value => {
  const match = String(value || '').match(/(\d{2}:\d{2})/)
  return match ? match[1] : String(value || '')
}
const formatDateTime = value => {
  const raw = String(value || '')
  const match = raw.match(/^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2})/)
  return match ? `${match[1]} ${match[2]}` : raw
}
const stationLabel = code => ktxStationLabel(code)

const transportInfoStatusLabels = {
  APPLIED: { label: '자동 교통편 적용', badge: 'os-badge--lime' },
  ORIGIN_REQUIRED: { label: '출발지 필요', badge: 'os-badge--sun' },
  NOT_NEEDED: { label: '가까운 거리', badge: 'os-badge--blue' },
  NO_MATCH: { label: '맞는 편 없음', badge: 'os-badge--sun' },
  OVER_BUDGET: { label: '예산 초과', badge: 'os-badge--coral' },
  UNAVAILABLE: { label: '시간표 조회 실패', badge: 'os-badge--coral' },
}

const weatherConditionMeta = {
  Clear: { label: '맑음', icon: '☀️' },
  Clouds: { label: '흐림', icon: '☁️' },
  Rain: { label: '비', icon: '🌧️' },
  Drizzle: { label: '이슬비', icon: '🌦️' },
  Thunderstorm: { label: '뇌우', icon: '⛈️' },
  Snow: { label: '눈', icon: '❄️' },
  Mist: { label: '안개', icon: '🌫️' },
  Fog: { label: '안개', icon: '🌫️' },
}
const weatherDisplay = cond => weatherConditionMeta[cond] || { label: cond || '예보', icon: '🌤️' }
const priceLevelLabel = level => ({ LOW: '가성비', MID: '보통', HIGH: '프리미엄' }[level] || '')

const proposalTrain = computed(() => props.proposal?.proposedPlan?.train || null)
const proposalBus = computed(() => props.proposal?.proposedPlan?.bus || null)
const proposalFlight = computed(() => props.proposal?.proposedPlan?.flight || null)
const proposalReturnTrain = computed(() => props.proposal?.proposedPlan?.returnTrain || null)
const proposalReturnBus = computed(() => props.proposal?.proposedPlan?.returnBus || null)
const proposalReturnFlight = computed(() => props.proposal?.proposedPlan?.returnFlight || null)
const proposalTransportInfo = computed(() => props.proposal?.proposedPlan?.transportInfo || null)
const proposalBudgetNotice = computed(() => String(props.proposal?.proposedPlan?.budgetNotice || '').trim())

function describeTransitLeg(train, bus, flight) {
  if (train) {
    const grade = String(train.grade || '').trim()
    if (!grade || /^KTX/i.test(grade)) return { key: 'KTX', label: 'KTX' }
    return { key: `TRAIN:${grade}`, label: grade }
  }
  if (bus) {
    const rawType = String(bus.type || bus.busType || bus.grade || '').trim().toUpperCase()
    const rawText = String(bus.grade || bus.busType || bus.type || '').trim()
    if (rawType === 'EXPRESS' || /고속/.test(rawText)) return { key: 'EXPRESS_BUS', label: '고속버스' }
    if (rawType === 'INTERCITY' || /시외/.test(rawText)) return { key: 'INTERCITY_BUS', label: '시외버스' }
    return { key: 'BUS', label: '버스' }
  }
  if (flight) {
    return { key: 'FLIGHT', label: '항공' }
  }
  return null
}

const intercityFareLabel = computed(() => {
  const outbound = describeTransitLeg(proposalTrain.value, proposalBus.value, proposalFlight.value)
  const inbound = describeTransitLeg(proposalReturnTrain.value, proposalReturnBus.value, proposalReturnFlight.value)
  if (outbound && inbound) {
    return outbound.key === inbound.key ? `${outbound.label} 왕복 운임` : '왕복 교통비'
  }
  const single = outbound || inbound
  if (single) return `${single.label} 편도 운임`
  return '편도 운임'
})
const proposalLodgingGroups = computed(() => {
  const raw = props.proposal?.proposedPlan?.lodgings
  if (!Array.isArray(raw) || !raw.length) return []
  const map = new Map()
  for (const item of raw) {
    const key = `${item.checkIn || ''}__${item.nights || 1}`
    if (!map.has(key)) {
      map.set(key, { key, checkIn: item.checkIn || '', nights: item.nights || 1, items: [] })
    }
    const group = map.get(key)
    if (group.items.length < 3) group.items.push(item)
  }
  return [...map.values()]
})
const timelineKtxOrigin = computed(() => {
  if (proposalTrain.value) {
    return {
      mode: 'KTX',
      icon: '🚄',
      origin: stationLabel(proposalTrain.value.origin) || '출발역',
      destination: stationLabel(proposalTrain.value.destination) || '',
      departure: formatClock(proposalTrain.value.departureAt),
      arrival: formatClock(proposalTrain.value.arrivalAt),
      grade: proposalTrain.value.grade || 'KTX',
      trainNumber: proposalTrain.value.trainNumber || '',
    }
  }
  if (proposalBus.value) {
    return {
      mode: 'BUS',
      icon: '🚌',
      origin: proposalBus.value.originName || '출발 터미널',
      destination: proposalBus.value.destinationName || '',
      departure: formatClock(proposalBus.value.departureAt),
      arrival: formatClock(proposalBus.value.arrivalAt),
      grade: proposalBus.value.grade || '고속·시외버스',
      trainNumber: '',
    }
  }
  if (proposalFlight.value) {
    return {
      mode: 'FLIGHT',
      icon: '✈️',
      origin: airportLabel(proposalFlight.value.origin) || '출발 공항',
      destination: airportLabel(proposalFlight.value.destination) || '',
      departure: formatClock(proposalFlight.value.departureAt),
      arrival: formatClock(proposalFlight.value.arrivalAt),
      grade: proposalFlight.value.airline || '국내선 항공',
      trainNumber: proposalFlight.value.flightNumber || '',
    }
  }
  if (props.trip?.transport === '대중교통' && props.trip?.flightSelection?.origin) {
    return {
      mode: 'FLIGHT',
      icon: '✈️',
      origin: airportLabel(props.trip.flightSelection.origin) || '출발 공항',
      destination: airportLabel(props.trip.flightSelection.destination) || '',
      departure: formatClock(props.trip.flightSelection.departureAt),
      arrival: '',
      grade: '국내선 항공',
      trainNumber: props.trip.flightSelection.flightNumber || '',
    }
  }
  if (props.trip?.transport === '대중교통' && props.trip?.ktx?.enabled) {
    return {
      mode: 'KTX',
      icon: '🚄',
      origin: stationLabel(props.trip.ktx.origin) || '출발역',
      destination: stationLabel(props.trip.ktx.destination) || '',
      departure: props.trip.ktx.mode === 'DEPART_AFTER' ? props.trip.ktx.time : '',
      arrival: props.trip.ktx.mode === 'ARRIVE_BY' ? props.trip.ktx.time : '',
      grade: 'KTX',
      trainNumber: props.trip.ktx.trainNumber || '',
    }
  }
  return null
})
const budgetEstimate = computed(() => props.proposal?.proposedPlan?.budgetEstimate || null)
const budgetDetail = computed(() => props.proposal?.proposedPlan?.budgetDetail || null)
const budgetDetailLines = computed(() =>
  Array.isArray(budgetDetail.value?.lines) ? budgetDetail.value.lines : [],
)
const budgetLineSourceLabel = source => ({
  TAGO: '시간표 요금',
  TOUR_API: '객실 요금',
  GOOD_PRICE: '등록 메뉴',
  AVERAGE: '전국 평균',
  ESTIMATED: '추정',
}[source] || '')

const days = computed(() => props.proposal
  ? props.proposal.proposedPlan.days.map((day, dIdx) => ({
    date: day.travelDate,
    weather: day.weather || null,
    stops: (day.items || []).map((item, iIdx) => {
      const meta = proposalKindMeta[item.kind]
      return {
        id: item.attractionId != null ? String(item.attractionId) : `item-${dIdx}-${iIdx}`,
        attractionId: item.attractionId ?? null,
        name: item.name,
        startTime: item.startTime || '',
        endTime: item.endTime || '',
        rawKind: item.kind || '',
        kind: meta?.label || '관광',
        kindBadge: meta?.badge || 'os-badge--blue',
        kindSymbol: meta?.symbol || '',
        estimatedCost: item.estimatedCost ?? null,
        price: item.price || null,
        reason: item.reason || '',
      }
    }),
  }))
  : itinerary.value)

const stageRegionName = computed(() => props.trip?.region || '대한민국')
const totalStopsCount = computed(() => days.value.reduce((sum, day) => sum + (day.stops?.length || 0), 0))
const tripDateSpan = computed(() => {
  const start = props.proposal?.proposedPlan?.startDate || props.trip?.start
  const end = props.proposal?.proposedPlan?.endDate || props.trip?.end
  if (start && end) return start === end ? start : `${start} ~ ${end}`
  return durationLabel(days.value.length || props.trip?.days || 1)
})

const changedStopIdsByDay = computed(() => {
  const map = new Map()
  if (!props.proposal || !props.previousProposal) return map
  if (props.proposal.suggestionId === props.previousProposal.suggestionId) return map
  const prevDays = props.previousProposal.proposedPlan?.days || []
  const currDays = props.proposal.proposedPlan?.days || []
  currDays.forEach((day, idx) => {
    const prevIds = new Set((prevDays[idx]?.items || []).map(item => String(item.attractionId)))
    const added = new Set()
    for (const item of day.items || []) {
      const id = String(item.attractionId)
      if (!prevIds.has(id)) added.add(id)
    }
    if (added.size) map.set(idx, added)
  })
  return map
})

const totalChangedStops = computed(() => {
  let count = 0
  for (const set of changedStopIdsByDay.value.values()) count += set.size
  return count
})

const hasPendingRevision = computed(() =>
  Boolean(
    props.proposal
    && props.previousProposal
    && props.proposal.suggestionId !== props.previousProposal.suggestionId
    && props.proposal.status === 'PENDING'
    && !props.approvedPlanId,
  ),
)

function isStopChanged(dIdx, stopId) {
  return Boolean(changedStopIdsByDay.value.get(dIdx)?.has(String(stopId)))
}

function dayHasChanges(dIdx) {
  return (changedStopIdsByDay.value.get(dIdx)?.size || 0) > 0
}

watch(changedStopIdsByDay, nextMap => {
  if (!nextMap.size) return
  if (!nextMap.has(dayIndex.value)) {
    const firstChanged = [...nextMap.keys()][0]
    if (firstChanged != null) dayIndex.value = firstChanged
  }
})

function openStopDetail(stop) {
  if (!stop) return
  selectedStop.value = String(stop.id)
  if (props.proposal && /^[1-9]\d*$/.test(String(stop.id))) {
    detailAttractionId.value = String(stop.id)
    const serverStop = serverStopById.value.get(String(stop.id))
    detailFallbackPlace.value = {
      name: stop.name,
      address: serverStop?.description || '',
    }
  } else {
    detailAttractionId.value = ''
    const demo = places.find(p => p.name === stop.name)
    detailFallbackPlace.value = {
      name: stop.name,
      type: stop.kind || demo?.type || '관광지',
      region: props.trip.region,
      address: demo?.address || '',
      description: stop.description || demo?.description || '',
    }
  }
  detailOpen.value = true
}

function closeStopDetail() {
  detailOpen.value = false
}
const active = computed(() => days.value[dayIndex.value] || { stops: [] })
const serverStops = ref([])
const mapStatus = ref('')
watch([() => props.proposal, active], async ([proposal, day], _, onCleanup) => {
  serverStops.value = []
  mapStatus.value = ''
  if (!proposal || !day.stops.length) return
  let current = true
  onCleanup(() => { current = false })
  const validStops = day.stops.filter(stop => /^[1-9]\d*$/.test(String(stop.id)))
  if (!validStops.length) return
  mapStatus.value = '관광지 위치를 불러오는 중이에요.'
  const results = await Promise.allSettled(validStops.map(stop => api('/attractions/' + stop.id)))
  if (!current) return
  const placesWithCoords = results.flatMap(result =>
    result.status === 'fulfilled' && Number.isFinite(result.value?.latitude) && Number.isFinite(result.value?.longitude)
      ? [result.value] : [])
  mapStatus.value = placesWithCoords.length === day.stops.length ? '' : '일부 관광지의 위치를 불러올 수 없어요.'
  if (!placesWithCoords.length) return
  const latitudes = placesWithCoords.map(place => place.latitude)
  const longitudes = placesWithCoords.map(place => place.longitude)
  const north = Math.max(...latitudes)
  const west = Math.min(...longitudes)
  const height = north - Math.min(...latitudes)
  const width = Math.max(...longitudes) - west
  serverStops.value = placesWithCoords.map(place => ({
    id: String(place.attractionId), name: place.name, description: place.address,
    latitude: place.latitude, longitude: place.longitude,
    x: width ? 12 + (place.longitude - west) / width * 76 : 50,
    y: height ? 15 + (north - place.latitude) / height * 70 : 50,
  }))
}, { immediate: true })
const serverStopById = computed(() => new Map(serverStops.value.map(stop => [stop.id, stop])))
const mapStops = computed(() => props.proposal ? serverStops.value : active.value.stops.map(stop => ({
  ...stop, photoId: places.find(place => place.name === stop.name)?.id,
})))
const isSaved = computed(() => props.proposal ? Boolean(props.approvedPlanId) : props.saved)
const pool = computed(() => candidatesFor(props.trip.region))
const available = computed(() => pool.value.filter(stop => !active.value.stops.some(item => item.id === stop.id)))
const indoor = computed(() => available.value.find(stop => stop.kind === '실내'))
const total = computed(() => itinerary.value.flatMap(day => day.stops).reduce((sum, stop) => sum + stop.cost, 0) * props.trip.people)
const transfer = computed(() => active.value.stops.slice(1).reduce((total, stop, index) => total + transferMinutes(active.value.stops[index], stop, props.trip.transport), 0))
const symbols = { 관광: '🏯', 미식: '🍜', 사진: '📷', 실내: '🏛️', 휴식: '🌿', 체험: '🥾' }
const recommendation = { 관광: '지역의 대표 풍경과 이야기를 한 번에 둘러볼 수 있어요.', 미식: '현지 먹거리를 일정 속에 자연스럽게 넣을 수 있어요.', 사진: '여행의 분위기를 사진으로 남기기 좋은 곳이에요.', 실내: '비가 와도 실내에서 여행을 이어갈 수 있어요.', 휴식: '일정 사이에 여유를 갖기 좋아요.', 체험: '가볍게 움직이며 지역을 체험할 수 있어요.' }

watch(() => days.value.length, length => { dayIndex.value = Math.max(0, Math.min(dayIndex.value, length - 1)) })
watch(mapStops, stops => {
  if (!stops.some(stop => stop.id === selectedStop.value)) selectedStop.value = stops[0]?.id ?? ''
}, { immediate: true })
function dayLabel(index) {
  return props.trip.start ? plusDays(props.trip.start, index) : (index + 1) + '일차'
}
function selectDay(index) {
  dayIndex.value = index
  adding.value = false
  notice.value = ''
}
function move(from, to) {
  if (props.proposal || !Number.isInteger(from) || from === to || to < 0 || to >= active.value.stops.length) return
  const [stop] = active.value.stops.splice(from, 1)
  active.value.stops.splice(to, 0, stop)
  dragging.value = null
}
function replace(index) {
  const current = active.value.stops[index]
  const next = available.value.find(item => item.kind === current.kind) || available.value[0]
  if (!next) { notice.value = '이 일차에 추가할 다른 예시 관광지가 없습니다.'; return }
  active.value.stops.splice(index, 1, next)
  notice.value = next.name + '(으)로 바꿨어요.'
}
function applyRain() {
  if (!indoor.value) return
  const index = active.value.stops.findIndex(stop => stop.kind !== '실내')
  if (index < 0) active.value.stops.push(indoor.value)
  else active.value.stops.splice(index, 1, indoor.value)
  notice.value = '실내 중심 대체 일정을 반영했어요.'
}
function reasonFor(stop) {
  const matched = {
    관광: ['역사·문화', '랜드마크 수집', '관광'],
    미식: ['먹방', '음식'],
    사진: ['인생샷', '사진'],
    실내: ['전시·박물관', '역사·문화'],
    휴식: ['힐링', '휴식', '숲', '바다'],
    체험: ['모험', '체험', '액티비티', '자연 탐방'],
  }[stop.kind]?.find(tag => props.profile.tags.includes(tag))
  return matched ? '선택한 ‘' + matched + '’ 취향에 어울려요. ' + recommendation[stop.kind] : recommendation[stop.kind]
}
</script>

<template>
  <div class="res-shell">
    <!-- Clean TRIPBIT Web Itinerary Document Header -->
    <header class="res-header">
      <div class="res-header__main">
        <div class="res-header__badges">
          <span class="os-kicker">{{ proposal ? 'AI TRAVEL ITINERARY' : 'MY TRAVEL ITINERARY' }}</span>
          <span class="os-badge os-badge--blue">{{ stageRegionName }}</span>
          <span class="os-badge os-mono">{{ tripDateSpan }}</span>
          <span class="os-badge">{{ trip.people }}명 · {{ trip.transport }}</span>
          <span class="os-badge os-mono">{{ totalStopsCount }}곳 · {{ days.length }}일</span>
          <span v-if="isSaved" class="os-badge os-badge--lime">저장 완료</span>
        </div>

        <h1 class="res-header__title">
          {{ proposal?.proposedPlan.title || trip.region + '에서 보내는 ' + durationLabel(trip.days) }}
        </h1>

        <p v-if="proposal?.reason" class="res-header__reason">{{ proposal.reason }}</p>
        <p v-if="!proposal && trip.startTime && trip.endTime" class="os-meta os-mono">
          출발 <time>{{ trip.startTime }}</time> · 종료 <time>{{ trip.endTime }}</time>
        </p>
        <p v-if="trip.notes" class="os-meta">
          기타 요청 · {{ trip.notes }}<template v-if="!proposal"> (시연 일정에 자동 반영되지 않습니다)</template>
        </p>

        <div v-if="trip.tags?.length" class="res-header__tags">
          <span v-for="tag in trip.tags.slice(0, 5)" :key="tag" class="os-badge">#{{ tag }}</span>
        </div>
      </div>

      <div class="res-header__side">
        <img v-if="cover" class="res-header__cover" :src="cover" :alt="stageRegionName + ' 대표 이미지'">
        <div v-else-if="REGION_LANDMARK_MAP[trip.region]" class="res-header__cover res-header__cover--pixel" :aria-label="REGION_LANDMARK_MAP[trip.region].name">
          <CollectionFigurine :id="REGION_LANDMARK_MAP[trip.region].id" class="res-header__figurine" />
        </div>
        <div class="res-header__actions">
          <button
            v-if="!isSaved"
            type="button"
            class="os-btn os-btn--primary"
            :disabled="approving"
            @click="emit('save')"
          >
            <OsIcon name="check" :size="14" />
            <span>{{ approving ? '저장 중…' : '내 여행에 담기' }}</span>
          </button>
          <RouterLink
            v-else
            class="os-btn os-btn--lime"
            :to="{ path: '/trips', query: approvedPlanId ? { planId: approvedPlanId } : savedId ? { trip: savedId } : { recent: '1' } }"
          >
            내 여행에서 보기 →
          </RouterLink>
          <button type="button" class="os-btn" :disabled="approving" @click="emit('edit')">여행 조건 수정</button>
          <button type="button" class="os-btn" :disabled="approving" @click="emit('regenerate')">
            <OsIcon name="refresh" :size="13" />
            <span>전체 일정 재생성</span>
          </button>
        </div>
      </div>
    </header>

    <!-- AI Revised Schedule Accept / Reject Decision Banner -->
    <section
      v-if="hasPendingRevision"
      class="res-revision-banner"
      role="region"
      aria-label="AI 수정 일정 확인"
    >
      <div class="res-revision-banner__copy">
        <div class="res-revision-banner__badges">
          <span class="os-badge os-badge--lime">AI 수정 일정</span>
          <span v-if="totalChangedStops" class="os-badge os-badge--blue os-mono">변경 {{ totalChangedStops }}곳</span>
        </div>
        <strong>AI가 요청하신 내용으로 일정을 수정했어요. 바뀐 일정을 적용할까요?</strong>
      </div>
      <div class="res-revision-banner__actions">
        <button
          type="button"
          class="os-btn os-btn--primary os-btn--sm"
          :disabled="approving"
          @click="emit('accept-revision')"
        >
          <OsIcon name="check" :size="13" />
          <span>수락</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--danger os-btn--sm"
          :disabled="approving"
          @click="emit('reject-revision')"
        >
          <OsIcon name="close" :size="13" />
          <span>거절하기</span>
        </button>
      </div>
    </section>

    <!-- Automatic Transport Info Status Banner -->
    <section v-if="proposalTransportInfo" class="res-transport-info" aria-label="자동 교통편 추천 안내">
      <span
        class="os-badge"
        :class="transportInfoStatusLabels[proposalTransportInfo.status]?.badge || 'os-badge--blue'"
      >
        {{ transportInfoStatusLabels[proposalTransportInfo.status]?.label || proposalTransportInfo.status }}
      </span>
      <p class="res-transport-info__msg">{{ proposalTransportInfo.message }}</p>
    </section>

    <!-- KTX Train Info Banner (Actual Timetable applied to AI Plan) -->
    <section v-if="proposalTrain" class="res-train-banner" aria-label="적용된 KTX 열차 정보">
      <div class="res-train-banner__main">
        <div class="res-train-banner__badges">
          <span class="os-badge os-badge--lime">실제 KTX 시간표</span>
          <span v-if="proposalTrain.grade" class="os-badge os-badge--blue">{{ proposalTrain.grade }}</span>
          <strong v-if="proposalTrain.trainNumber" class="os-mono">{{ proposalTrain.trainNumber }}</strong>
        </div>
        <div class="res-train-banner__route os-mono">
          <strong>{{ stationLabel(proposalTrain.origin) || '출발역' }}</strong>
          <span>{{ formatDateTime(proposalTrain.departureAt) }}</span>
          <span class="res-train-arrow" aria-hidden="true">→</span>
          <strong>{{ stationLabel(proposalTrain.destination) || '도착역' }}</strong>
          <span>{{ formatDateTime(proposalTrain.arrivalAt) }}</span>
        </div>
        <p class="os-meta res-train-banner__note">
          열차는 실제 시간표이며, 명소·식당·카페 방문 시각은 추천 시간입니다. 늦게 도착하거나 가까운 후보가 부족하면 일부 항목이 생략될 수 있어요.
        </p>
      </div>
      <div class="res-train-banner__fare os-mono">
        <template v-if="proposalTrain.adultFare != null">
          <small class="os-meta">성인 편도 운임</small>
          <strong>{{ money(proposalTrain.adultFare) }}</strong>
        </template>
        <a
          class="os-btn os-btn--lime os-btn--sm"
          href="https://www.letskorail.com/"
          target="_blank"
          rel="noopener noreferrer"
        >
          🎫 KTX 예매하기 ↗
        </a>
      </div>
    </section>

    <!-- Bus Info Banner (When Bus is applied to AI Plan) -->
    <section v-else-if="proposalBus" class="res-train-banner" aria-label="적용된 버스 정보">
      <div class="res-train-banner__main">
        <div class="res-train-banner__badges">
          <span class="os-badge os-badge--lime">실제 버스 시간표</span>
          <span v-if="proposalBus.grade" class="os-badge os-badge--blue">{{ proposalBus.grade }}</span>
        </div>
        <div class="res-train-banner__route os-mono">
          <strong>{{ proposalBus.originName || '출발 터미널' }}</strong>
          <span>{{ formatDateTime(proposalBus.departureAt) }}</span>
          <span class="res-train-arrow" aria-hidden="true">→</span>
          <strong>{{ proposalBus.destinationName || '도착 터미널' }}</strong>
          <span>{{ proposalBus.arrivalAt ? formatDateTime(proposalBus.arrivalAt) : '도착 시각 미제공' }}</span>
        </div>
        <p class="os-meta res-train-banner__note">
          도착 터미널을 기준으로 첫날 동선과 예산을 계산했습니다. 방문 시각은 추천 추정치입니다.
        </p>
      </div>
      <div class="res-train-banner__fare os-mono">
        <template v-if="proposalBus.adultFare != null">
          <small class="os-meta">성인 편도 운임</small>
          <strong>{{ money(proposalBus.adultFare) }}</strong>
        </template>
        <small v-else class="os-meta">운임 미제공</small>
        <a
          class="os-btn os-btn--lime os-btn--sm"
          href="https://www.kobus.co.kr/"
          target="_blank"
          rel="noopener noreferrer"
        >
          🚌 버스 예매하기 ↗
        </a>
      </div>
    </section>

    <!-- Flight Info Banner (When Flight is applied to AI Plan) -->
    <section v-else-if="proposalFlight" class="res-train-banner" aria-label="적용된 항공편 정보">
      <div class="res-train-banner__main">
        <div class="res-train-banner__badges">
          <span class="os-badge os-badge--lime">실제 항공편 시간표</span>
          <span v-if="proposalFlight.airline" class="os-badge os-badge--blue">{{ proposalFlight.airline }}</span>
          <strong v-if="proposalFlight.flightNumber" class="os-mono">{{ proposalFlight.flightNumber }}</strong>
        </div>
        <div class="res-train-banner__route os-mono">
          <strong>{{ airportLabel(proposalFlight.origin) || '출발 공항' }}</strong>
          <span>{{ formatDateTime(proposalFlight.departureAt) }}</span>
          <span class="res-train-arrow" aria-hidden="true">→</span>
          <strong>{{ airportLabel(proposalFlight.destination) || '도착 공항' }}</strong>
          <span>{{ proposalFlight.arrivalAt ? formatDateTime(proposalFlight.arrivalAt) : '도착 시각 미제공' }}</span>
        </div>
        <p class="os-meta res-train-banner__note">
          도착 공항을 기준으로 첫날 동선과 예산을 계산했습니다. 방문 시각은 추천 추정치입니다.
        </p>
      </div>
      <div class="res-train-banner__fare os-mono">
        <template v-if="proposalFlight.adultFare != null">
          <small class="os-meta">성인 편도 운임</small>
          <strong>{{ money(proposalFlight.adultFare) }}</strong>
        </template>
        <small v-else class="os-meta">운임 미제공</small>
        <a
          class="os-btn os-btn--lime os-btn--sm"
          href="https://flight.naver.com/"
          target="_blank"
          rel="noopener noreferrer"
        >
          ✈️ 항공권 예매하기 ↗
        </a>
      </div>
    </section>

    <!-- Day Folder Tabs -->
    <div class="os-tabs tp-days" role="tablist" aria-label="여행 일차">
      <button
        v-for="(day, index) in days"
        :key="index"
        type="button"
        role="tab"
        class="os-tab"
        :class="{ 'is-active': dayIndex === index, 'has-changes': dayHasChanges(index) }"
        :aria-selected="dayIndex === index"
        :aria-pressed="dayIndex === index"
        @click="selectDay(index)"
      >
        <span class="os-mono">DAY {{ index + 1 }}</span>
        <span v-if="day.date" class="res-tab-date os-mono">{{ day.date.slice(5) }}</span>
        <span v-if="dayHasChanges(index)" class="res-tab-changed" aria-label="수정된 일정 포함">NEW</span>
      </button>
    </div>

    <!-- Split Document + Map Workspace -->
    <div class="res-split">
      <!-- Left: Day Timeline Document -->
      <section class="res-doc">
        <div class="res-doc-head">
          <div>
            <h2>DAY {{ dayIndex + 1 }} · 여행 타임라인</h2>
            <p class="os-meta os-mono">{{ active.date || dayLabel(dayIndex) }} · {{ active.stops.length }}개 코스</p>
          </div>
          <button
            v-if="!proposal"
            type="button"
            class="os-btn os-btn--sm"
            @click="active.stops = optimizeStops(active.stops); notice = '개략 좌표 기준으로 방문 순서를 정리했어요.'"
          >
            <OsIcon name="route" :size="13" />
            이동 동선 최적화
          </button>
        </div>

        <p v-if="!proposal" class="os-meta res-doc-hint">순서를 드래그하거나 위·아래 버튼으로 바꿀 수 있어요. 관광지를 클릭하면 상세 정보를 볼 수 있어요.</p>
        <p v-else class="os-meta res-doc-hint">
          관광지를 클릭하면 상세 정보를 볼 수 있어요.
          <span v-if="totalChangedStops" class="os-badge os-badge--lime res-change-summary">
            수정 반영 {{ totalChangedStops }}곳 강조 표시 중
          </span>
        </p>
        <p v-if="notice" class="os-alert os-alert--info" role="status">{{ notice }}</p>

        <!-- Per-Day Weather Forecast Banner from AI Plan Suggestion -->
        <div v-if="proposal && active.weather" class="res-day-weather" :class="{ 'is-rainy': active.weather.rainy }" aria-label="일차별 날씨 예보">
          <div v-if="active.weather.status === 'FORECASTED'" class="res-day-weather__stats">
            <span class="res-day-weather__icon" aria-hidden="true">{{ weatherDisplay(active.weather.weatherCondition).icon }}</span>
            <strong>{{ weatherDisplay(active.weather.weatherCondition).label }}</strong>
            <span v-if="active.weather.minTemperature != null || active.weather.maxTemperature != null" class="os-badge os-badge--blue os-mono">
              {{ active.weather.minTemperature ?? '—' }}℃ ~ {{ active.weather.maxTemperature ?? '—' }}℃
            </span>
            <span v-if="active.weather.precipitationProbability != null" class="os-badge os-mono" :class="active.weather.rainy ? 'os-badge--coral' : ''">
              강수확률 {{ active.weather.precipitationProbability }}%
            </span>
            <span v-if="active.weather.rainy" class="os-badge os-badge--lime">실내 우선 일정</span>
          </div>
          <p v-if="active.weather.message" class="res-day-weather__msg">{{ active.weather.message }}</p>
        </div>

        <div class="res-timeline">
          <!-- Day 1 KTX / Bus Departure Start Card -->
          <div v-if="dayIndex === 0 && timelineKtxOrigin" class="os-panel res-ktx-start" aria-label="출발 교통편 정보">
            <div class="res-ktx-start__lead">
              <span class="res-ktx-start__icon" aria-hidden="true">{{ timelineKtxOrigin.icon || '🚄' }}</span>
              <span class="os-badge os-badge--lime">{{ timelineKtxOrigin.mode === 'BUS' ? '출발 터미널' : '출발역' }}</span>
            </div>
            <div class="res-ktx-start__copy">
              <div class="res-ktx-start__head">
                <strong>{{ timelineKtxOrigin.origin }} 출발</strong>
                <span v-if="timelineKtxOrigin.destination" class="os-meta">→ {{ timelineKtxOrigin.destination }} 도착</span>
                <span class="os-badge os-badge--blue os-mono">
                  {{ timelineKtxOrigin.grade }}<template v-if="timelineKtxOrigin.trainNumber"> {{ timelineKtxOrigin.trainNumber }}</template>
                </span>
              </div>
              <p v-if="timelineKtxOrigin.departure || timelineKtxOrigin.arrival" class="os-meta os-mono">
                <template v-if="timelineKtxOrigin.departure">출발 {{ timelineKtxOrigin.departure }}</template>
                <template v-if="timelineKtxOrigin.departure && timelineKtxOrigin.arrival"> · </template>
                <template v-if="timelineKtxOrigin.arrival">도착 {{ timelineKtxOrigin.arrival }}</template>
              </p>
            </div>
          </div>

          <p v-if="!proposal && dayIndex === 0 && trip.startTime" class="res-transfer os-mono">
            <OsIcon name="clock" :size="12" /> 출발 · <time>{{ trip.startTime }}</time>
          </p>

          <div
            v-for="(stop, index) in active.stops"
            :key="stop.id"
            class="res-stop-group"
            @dragover.prevent
            @drop.prevent="move(dragging, index)"
          >
            <p v-if="index && !proposal" class="res-transfer os-mono">
              ↓ {{ trip.transport }} · 예상 {{ transferMinutes(active.stops[index - 1], stop, trip.transport) }}분
            </p>

            <article
              class="tp-stop os-panel res-stop-clickable"
              :class="{ 'is-changed': isStopChanged(dayIndex, stop.id) }"
              tabindex="0"
              role="button"
              :aria-label="`${stop.name} 상세 보기`"
              @click="openStopDetail(stop)"
              @keydown.enter.prevent="openStopDetail(stop)"
              @keydown.space.prevent="openStopDetail(stop)"
            >
              <div class="res-stop-lead">
                <button
                  v-if="!proposal"
                  class="os-btn os-btn--sm os-btn--icon os-btn--ghost res-drag"
                  type="button"
                  draggable="true"
                  :aria-label="stop.name + ' 순서 드래그'"
                  @click.stop
                  @dragstart="dragging = index; $event.dataTransfer.setData('text/plain', String(index))"
                  @dragend="dragging = null"
                >
                  <OsIcon name="drag" :size="14" />
                </button>
                <span class="res-stop-idx os-mono">{{ String(index + 1).padStart(2, '0') }}</span>
                <ChoiceArt :symbol="stop.kindSymbol || symbols[stop.kind] || '📍'" :tone="index" />
              </div>

              <div v-if="proposal" class="res-stop-copy">
                <div class="res-stop-meta-line">
                  <span v-if="stop.rawKind" class="os-badge" :class="stop.kindBadge">{{ stop.kind }}</span>
                  <span v-if="stop.startTime || stop.endTime" class="os-badge os-mono res-time-badge">
                    {{ formatClock(stop.startTime) }}–{{ formatClock(stop.endTime) }}
                  </span>
                  <small v-else-if="active.date" class="os-meta os-mono">{{ active.date }}</small>
                  <span v-if="stop.estimatedCost > 0" class="os-badge os-mono">
                    활동비 {{ money(stop.estimatedCost) }}
                  </span>
                  <span v-if="stop.price?.perPerson != null" class="os-badge os-mono">
                    1인 {{ money(stop.price.perPerson) }}
                    <template v-if="priceLevelLabel(stop.price.level)"> · {{ priceLevelLabel(stop.price.level) }}</template>
                    <template v-if="stop.price.source === 'ESTIMATED'"> (추정)</template>
                  </span>
                  <span v-if="isStopChanged(dayIndex, stop.id)" class="os-badge os-badge--lime res-new-badge">수정 반영</span>
                </div>
                <h3>{{ stop.name }}</h3>
                <p v-if="stop.reason" class="res-stop-reason-tag">✦ {{ stop.reason }}</p>
                <p v-if="serverStopById.get(stop.id)?.description" class="res-stop-desc">
                  {{ serverStopById.get(stop.id).description }}
                </p>
              </div>

              <div v-else class="res-stop-copy">
                <small class="os-meta os-mono">{{ stop.kind }} · 체류 {{ stop.minutes }}분 · 1인 {{ money(stop.cost) }}</small>
                <h3>{{ stop.name }}</h3>
                <p class="res-stop-desc">{{ stop.description }}</p>
                <p class="res-stop-reason"><strong>추천 이유</strong> · {{ reasonFor(stop) }}</p>
                <p v-if="stop.realIndex !== undefined" class="os-badge os-badge--sun">획득 후보 랜드마크 · {{ stop.name }}</p>
              </div>

              <div v-if="proposal" class="res-stop-detail-cta">
                <span class="os-btn os-btn--sm os-btn--ghost">상세 보기</span>
              </div>

              <div v-if="!proposal" class="res-stop-actions" @click.stop>
                <button type="button" class="os-btn os-btn--sm os-btn--icon" :aria-label="stop.name + ' 위로'" :disabled="index === 0" @click="move(index, index - 1)">↑</button>
                <button type="button" class="os-btn os-btn--sm os-btn--icon" :aria-label="stop.name + ' 아래로'" :disabled="index === active.stops.length - 1" @click="move(index, index + 1)">↓</button>
                <button type="button" class="os-btn os-btn--sm" @click="replace(index)">재추천</button>
                <button type="button" class="os-btn os-btn--sm os-btn--danger" :aria-label="stop.name + ' 삭제'" @click="active.stops.splice(index, 1)">삭제</button>
              </div>
            </article>
          </div>

          <div v-if="!active.stops.length" class="os-empty">
            <OsIcon name="documents" :size="36" />
            <p>이 일차에 관광지가 없습니다.</p>
          </div>

          <p v-if="!proposal && dayIndex === days.length - 1 && trip.endTime" class="res-transfer os-mono">
            <OsIcon name="clock" :size="12" /> 여행 종료 · <time>{{ trip.endTime }}</time>
          </p>
        </div>

        <div v-if="!proposal" class="res-add-wrap">
          <button type="button" class="os-btn os-btn--sm" :aria-expanded="adding" @click="adding = !adding">
            {{ adding ? '관광지 목록 닫기' : '+ 관광지 추가' }}
          </button>
          <div v-if="adding" class="res-add-list">
            <button v-for="stop in available" :key="stop.id" type="button" class="os-chip" @click="active.stops.push(stop)">{{ stop.name }}</button>
            <p v-if="!available.length" class="os-meta">추가할 관광지가 없습니다.</p>
          </div>
        </div>
      </section>

      <!-- Right: Map & Property Inspector -->
      <aside class="res-inspector">
        <fieldset class="os-group">
          <legend>여행 경로</legend>
          <p class="os-meta os-mono res-map-meta">
            {{ active.date || dayLabel(dayIndex) }}<template v-if="!proposal"> · 이동 약 {{ transfer }}분</template>
          </p>
          <p v-if="mapStatus" class="os-alert os-alert--info res-map-status" role="status">{{ mapStatus }}</p>
          <TravelMap v-model="selectedStop" :stops="mapStops" :map-label="proposal ? '관광지 위치 개략도' : undefined" route />
        </fieldset>

        <fieldset v-if="proposal && budgetEstimate" class="os-group res-budget-estimate">
          <legend>예상 여행 비용 (여행 전체 추정치)</legend>
          <dl class="res-budget-dl">
            <div v-if="budgetEstimate.intercityFare != null">
              <dt>{{ intercityFareLabel }} ({{ proposal.proposedPlan.travelerCount || trip.people }}명 전체)</dt>
              <dd class="os-mono">{{ money(budgetEstimate.intercityFare) }}</dd>
            </div>
            <div v-if="budgetEstimate.transport != null">
              <dt>교통비</dt>
              <dd class="os-mono">{{ money(budgetEstimate.transport) }}</dd>
            </div>
            <div v-if="budgetEstimate.meals != null">
              <dt>식비</dt>
              <dd class="os-mono">{{ money(budgetEstimate.meals) }}</dd>
            </div>
            <div v-if="budgetEstimate.lodging != null">
              <dt>숙박비</dt>
              <dd class="os-mono">{{ money(budgetEstimate.lodging) }}</dd>
            </div>
            <div v-if="budgetEstimate.activities != null">
              <dt>활동·입장비</dt>
              <dd class="os-mono">{{ money(budgetEstimate.activities) }}</dd>
            </div>
            <div v-if="budgetEstimate.total != null" class="res-budget-total">
              <dt>전체 추정 비용</dt>
              <dd class="os-mono">{{ money(budgetEstimate.total) }}</dd>
            </div>
            <div v-if="budgetDetail?.perPerson != null">
              <dt>1인당 추정 비용</dt>
              <dd class="os-mono">{{ money(budgetDetail.perPerson) }}</dd>
            </div>
          </dl>
          <div v-if="budgetDetailLines.length" class="res-budget-lines" aria-label="AI 항목별 예상 경비">
            <div class="res-budget-lines__head">
              <span class="os-kicker">AI 항목별 예상 경비</span>
              <span class="os-badge os-badge--blue os-mono">{{ budgetDetailLines.length }}건</span>
            </div>
            <ul class="res-budget-lines__list">
              <li v-for="(line, idx) in budgetDetailLines" :key="idx" class="res-budget-line">
                <div class="res-budget-line__main">
                  <span class="os-badge os-badge--blue">{{ line.category }}</span>
                  <span class="res-budget-line__title">{{ line.title }}</span>
                  <span v-if="line.date" class="os-meta os-mono">{{ String(line.date).slice(5) }}</span>
                  <span v-if="budgetLineSourceLabel(line.source)" class="os-meta">{{ budgetLineSourceLabel(line.source) }}</span>
                </div>
                <strong class="os-mono res-budget-line__amount">{{ money(line.amount) }}</strong>
              </li>
            </ul>
            <p class="os-meta">“내 여행에 담기”를 누르면 위 항목들이 내 여행 경비의 예상 금액으로 자동 등록돼요.</p>
          </div>
          <ul v-if="Array.isArray(budgetEstimate.assumptions) && budgetEstimate.assumptions.length" class="res-budget-assumptions">
            <li v-for="(line, idx) in budgetEstimate.assumptions" :key="idx" class="os-meta">{{ line }}</li>
          </ul>
          <p v-else class="os-meta">열차·버스는 실제 시간표·운임이며, 명소·식당·카페 방문 시각과 현지 비용은 추천 추정치입니다.</p>
          <p v-if="proposalBudgetNotice" class="os-alert" role="status">
            {{ proposalBudgetNotice }}
          </p>
          <p v-else-if="trip.budget != null && budgetEstimate.total != null && budgetEstimate.total > trip.budget" class="os-alert" role="status">
            전체 추정 비용이 설정한 예산({{ money(trip.budget) }})을 초과합니다.
          </p>
        </fieldset>

        <!-- Recommended Lodging Candidates (not persisted to travel plan on approve) -->
        <fieldset v-if="proposal && proposalLodgingGroups.length" class="os-group res-lodgings">
          <legend>추천 숙소 후보</legend>
          <p class="os-meta">숙소는 참고 후보이며 일정 승인 시 자동 저장되지 않습니다. 전체 인원 기준 요금입니다.</p>
          <div v-for="group in proposalLodgingGroups" :key="group.key" class="res-lodging-group">
            <div class="res-lodging-group__head os-mono">
              <strong>체크인 {{ group.checkIn }}</strong>
              <span class="os-badge os-badge--blue">{{ group.nights }}박</span>
            </div>
            <ul class="res-lodging-list">
              <li v-for="(lodging, idx) in group.items" :key="lodging.attractionId || lodging.name || idx" class="os-well res-lodging-item">
                <div class="res-lodging-item__head">
                  <strong>{{ lodging.name }}</strong>
                  <span v-if="lodging.overBudget" class="os-badge os-badge--coral">예산 초과</span>
                </div>
                <div class="res-lodging-item__meta os-mono">
                  <span v-if="lodging.pricePerNight != null">1박 {{ money(lodging.pricePerNight) }}</span>
                  <strong v-if="lodging.totalPrice != null">총 {{ money(lodging.totalPrice) }}</strong>
                  <span class="os-badge">
                    {{ lodging.priceSource === 'TOUR_API' ? '비수기 주중 최저가' : '추정치' }}
                  </span>
                </div>
                <p v-if="lodging.reason" class="os-meta">✦ {{ lodging.reason }}</p>
              </li>
            </ul>
          </div>
        </fieldset>

        <fieldset v-if="proposal && trip.budget != null" class="os-group">
          <legend>설정한 여행 예산</legend>
          <strong class="res-amount os-mono">{{ money(trip.budget) }}</strong>
        </fieldset>

        <fieldset v-if="!proposal" class="os-group">
          <legend>예상 관광 비용</legend>
          <strong class="res-amount os-mono">{{ money(total) }}</strong>
          <p class="os-meta">{{ trip.people }}명 기준 · 예시 관광 예산입니다. 숙박·교통비는 포함되지 않습니다.</p>
          <p v-if="trip.budget !== null && total > trip.budget" class="os-alert">예상 관광 비용이 선택한 전체 예산을 초과합니다.</p>
        </fieldset>

        <fieldset v-if="!proposal" class="os-group">
          <legend>날씨와 대체 일정</legend>
          <p class="os-meta">{{ dayLabel(dayIndex) }} · 예시 날씨 {{ active.rain ? '비' : '맑음' }}</p>
          <template v-if="active.rain && indoor">
            <p class="res-rain-info">실내 대안 · <strong>{{ indoor.name }}</strong></p>
            <button type="button" class="os-btn os-btn--sm" @click="applyRain">날씨 대체 일정 적용</button>
          </template>
          <p v-else-if="active.rain" class="os-meta">추가로 적용할 실내 관광지가 없습니다.</p>
        </fieldset>

        <div class="os-panel res-landmark-box">
          <div>
            <strong v-if="isSaved" class="res-saved-msg" role="status">
              {{ proposal ? '내 여행에 서버 일정으로 저장했어요.' : '이 브라우저의 나의 여행 일정에 저장했어요.' }}
            </strong>
            <p class="os-meta">여행지에서 방문을 인증하면 랜드마크를 수집할 수 있어요.</p>
          </div>
          <RouterLink class="os-btn os-btn--sm" to="/collection">수집품 보기</RouterLink>
        </div>
      </aside>
    </div>

    <AttractionDetailModal
      :open="detailOpen"
      :attraction-id="detailAttractionId"
      :fallback-place="detailFallbackPlace"
      @close="closeStopDetail"
    />
  </div>
</template>

<style scoped>
.res-shell {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  background: var(--os-paper);
}

.res-revision-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  padding: 11px 16px;
  border-bottom: 1.5px solid var(--os-lime-border);
  background: linear-gradient(90deg, #f8ffd6 0%, #eaf6ff 100%);
}

.res-revision-banner__copy {
  display: grid;
  gap: 4px;
}

.res-revision-banner__badges {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.res-revision-banner__copy strong {
  font-size: var(--os-text-sm);
  color: var(--os-ink);
}

.res-revision-banner__actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.res-transport-info {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 9px 14px;
  border-bottom: 1px solid var(--os-line);
  background: #f4f9ff;
}

.res-transport-info__msg {
  margin: 0;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.res-day-weather {
  display: grid;
  gap: 6px;
  padding: 10px 12px;
  border: 1px solid var(--os-sky-300);
  border-radius: var(--os-radius);
  background: linear-gradient(180deg, #f3faff 0%, #ebf5ff 100%);
}

.res-day-weather.is-rainy {
  border-color: #93c5fd;
  background: linear-gradient(180deg, #eef6ff 0%, #e0eeff 100%);
}

.res-day-weather__stats {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: var(--os-text-xs);
}

.res-day-weather__icon {
  font-size: 16px;
  line-height: 1;
}

.res-day-weather__msg {
  margin: 0;
  font-size: 12px;
  color: var(--os-ink-2);
  line-height: 1.5;
}

.res-stop-reason-tag {
  margin: 2px 0 0;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--os-blue-700);
}

.res-budget-assumptions {
  margin: 4px 0 0;
  padding-left: 16px;
  display: grid;
  gap: 3px;
}

.res-lodgings {
  display: grid;
  gap: 10px;
}

.res-lodging-group {
  display: grid;
  gap: 6px;
}

.res-lodging-group__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--os-blue-700);
}

.res-lodging-list {
  list-style: none;
  display: grid;
  gap: 6px;
}

.res-lodging-item {
  padding: 8px 10px;
  display: grid;
  gap: 4px;
}

.res-lodging-item__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  font-size: 12.5px;
}

.res-lodging-item__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 11.5px;
}

/* ─── CLEAN TRIPBIT WEB HEADER ─── */
.res-header {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  padding: 16px 20px;
  border-bottom: 1px solid var(--os-line);
  background: linear-gradient(180deg, #ffffff 0%, #f3f9ff 100%);
}

.res-header__main {
  display: grid;
  gap: 7px;
  min-width: 0;
  flex: 1 1 360px;
}

.res-header__badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.res-header__title {
  margin: 0;
  font-size: clamp(19px, 2.2vw, 24px);
  font-weight: 800;
  color: var(--os-ink);
  line-height: 1.28;
}

.res-header__reason {
  margin: 0;
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
  line-height: 1.55;
  word-break: keep-all;
}

.res-header__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.res-header__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  flex: none;
}

.res-header__cover {
  width: 168px;
  height: 92px;
  object-fit: cover;
  border-radius: var(--os-radius);
  border: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.res-header__cover--pixel {
  display: grid;
  place-items: center;
  padding: 6px;
  background: linear-gradient(180deg, #f3f9ff 0%, #e1f1ff 100%);
}

.res-header__figurine {
  width: 72px;
  height: 72px;
}

.res-header__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}

/* ─── KTX BANNER & WORKSPACE BELOW ─── */
.res-train-banner {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 18px;
  border-bottom: 1px solid var(--os-sky-300);
  background: linear-gradient(135deg, #eef7ff 0%, #f5ffdf 100%);
}

.res-train-banner__main {
  display: grid;
  gap: 5px;
  min-width: 0;
  flex: 1;
}

.res-train-banner__badges {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.res-train-banner__route {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.res-train-arrow {
  color: var(--os-blue-600);
  font-weight: 800;
}

.res-train-banner__note {
  font-size: 11.5px;
}

.res-train-banner__fare {
  display: grid;
  justify-items: end;
  gap: 4px;
  padding: 8px 12px;
  border: 1px solid var(--os-sky-300);
  border-radius: var(--os-radius);
  background: rgba(255, 255, 255, 0.85);
}

.res-train-banner__fare strong {
  font-size: var(--os-text-lg);
  color: var(--os-blue-700);
}

.res-time-badge {
  background: var(--os-sky-50);
  border-color: var(--os-sky-300);
  color: var(--os-blue-700);
}

.res-ktx-start {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 14px;
  border-color: var(--os-sky-300);
  background: linear-gradient(135deg, #f2f9ff 0%, #f7ffe3 100%);
}

.res-ktx-start__lead {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
}

.res-ktx-start__icon {
  font-size: 20px;
  line-height: 1;
}

.res-ktx-start__copy {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.res-ktx-start__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.res-budget-dl {
  margin: 0 0 8px;
  display: grid;
  gap: 7px;
}

.res-budget-dl > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  font-size: var(--os-text-sm);
}

.res-budget-dl dt {
  color: var(--os-ink-2);
}

.res-budget-dl dd {
  margin: 0;
  font-weight: 700;
  color: var(--os-ink);
}

.res-budget-total {
  padding-top: 7px;
  border-top: 1px dashed var(--os-line);
}

.res-budget-total dd {
  font-size: var(--os-text-lg);
  color: var(--os-blue-700);
}

.tp-days {
  flex: none;
  padding-top: 6px;
  background: var(--os-sky-50);
  overflow-x: auto;
}

.res-tab-date {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.res-split {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(300px, 0.9fr);
  flex: 1;
  min-height: 380px;
}

.res-doc {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  overflow: auto;
  padding: 16px 20px;
  border-right: 1px solid var(--os-line);
}

.res-doc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--os-line-soft);
}

.res-doc-head h2 {
  font-size: var(--os-text-lg);
}

.res-doc-hint {
  margin-top: -4px;
}

.res-timeline {
  display: grid;
  gap: 8px;
}

.res-stop-group {
  display: grid;
  gap: 6px;
}

.res-transfer {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding-left: 12px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.tp-stop {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 14px;
}

.res-stop-clickable {
  cursor: pointer;
  transition: border-color var(--os-fast), background var(--os-fast), transform var(--os-fast);
}

.res-stop-clickable:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.res-stop-clickable.is-changed {
  border-color: var(--os-lime-border);
  background: linear-gradient(135deg, rgba(244, 255, 178, 0.72) 0%, rgba(232, 252, 240, 0.88) 100%);
  box-shadow: inset 4px 0 0 #66b828, 0 4px 12px -6px rgba(68, 138, 24, 0.32);
}

.res-stop-meta-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.res-new-badge {
  min-height: 18px;
  padding: 0 6px;
  font-size: 10.5px;
  font-weight: 800;
}

.res-tab-changed {
  padding: 0 5px;
  border-radius: 999px;
  background: var(--os-lime);
  color: var(--os-ink);
  font-size: 9.5px;
  font-weight: 800;
}

.res-change-summary {
  margin-left: 6px;
}

.res-stop-detail-cta {
  flex: none;
  align-self: center;
}

.res-stop-lead {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.res-drag {
  cursor: grab;
}

.res-stop-idx {
  display: inline-grid;
  place-items: center;
  min-width: 24px;
  height: 24px;
  padding: 0 5px;
  border: 1px solid var(--os-sky-300);
  border-radius: var(--os-radius-xs);
  background: var(--os-sky-50);
  color: var(--os-blue-700);
  font-size: 11px;
  font-weight: 700;
}

.res-stop-copy {
  display: grid;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.res-stop-copy h3 {
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.res-stop-desc,
.res-stop-reason {
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
}

.res-stop-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
  flex: none;
}

.res-add-wrap {
  display: grid;
  gap: 8px;
  padding-top: 6px;
}

.res-add-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.res-inspector {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  overflow: auto;
  padding: 16px;
  background: var(--os-sky-25);
}

.res-map-meta {
  margin-bottom: 8px;
}

.res-map-status {
  margin-bottom: 8px;
}

.res-amount {
  display: block;
  font-size: var(--os-text-xl);
  color: var(--os-blue-700);
  margin-bottom: 4px;
}

.res-rain-info {
  margin: 6px 0 8px;
  font-size: var(--os-text-sm);
}

.res-landmark-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px;
}

.res-budget-lines {
  display: grid;
  gap: 6px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--os-line-soft);
}

.res-budget-lines__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.res-budget-lines__list {
  display: grid;
  gap: 5px;
  list-style: none;
  padding: 0;
  margin: 0;
}

.res-budget-line {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 8px;
  border-radius: var(--os-radius-xs);
  background: rgba(255, 255, 255, .78);
  border: 1px solid var(--os-line-soft);
  font-size: var(--os-text-xs);
}

.res-budget-line__main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  min-width: 0;
}

.res-budget-line__title {
  color: var(--os-ink);
  font-weight: 600;
  word-break: keep-all;
}

.res-budget-line__amount {
  flex: none;
  color: var(--os-blue-700);
  white-space: nowrap;
}

.res-saved-msg {
  display: block;
  margin-bottom: 3px;
  font-size: var(--os-text-sm);
  color: #2f7a35;
}

@media (max-width: 980px) {
  .res-header__side {
    width: 100%;
    align-items: flex-start;
  }
  .res-header__cover {
    display: none;
  }
  .res-split {
    grid-template-columns: 1fr;
  }
  .res-doc {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    overflow: visible;
  }
  .res-inspector {
    overflow: visible;
  }
}

@media (max-width: 600px) {
  .res-header {
    padding: 12px 14px;
  }
  .tp-stop {
    flex-wrap: wrap;
    padding: 10px 12px;
  }
  .res-stop-actions,
  .res-stop-detail-cta {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
