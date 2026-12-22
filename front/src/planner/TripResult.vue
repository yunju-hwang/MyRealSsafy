<script setup>
import { computed, ref, watch } from 'vue'
import { plusDays } from './data'
import { api } from '../api'
import { candidatesFor, durationLabel, money, optimizeStops, transferMinutes } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import TravelMap from '../TravelMap.vue'
import AttractionDetailModal from '../AttractionDetailModal.vue'
import OsIcon from '../os/OsIcon.vue'
import { places } from '../demoPlaces'

const props = defineProps({
  trip: { type: Object, required: true }, profile: { type: Object, required: true },
  saved: Boolean, savedId: String, cover: String,
  proposal: Object, previousProposal: Object, approvedPlanId: Number, approving: Boolean,
})
const itinerary = defineModel({ type: Array, required: true })
const emit = defineEmits(['edit', 'regenerate', 'save'])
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
const ktxStationNames = { SEOUL: '서울역', BUSAN: '부산역' }
const formatClock = value => {
  const match = String(value || '').match(/(\d{2}:\d{2})/)
  return match ? match[1] : String(value || '')
}
const formatDateTime = value => {
  const raw = String(value || '')
  const match = raw.match(/^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2})/)
  return match ? `${match[1]} ${match[2]}` : raw
}
const stationLabel = code => ktxStationNames[code] || code || ''

const proposalTrain = computed(() => props.proposal?.proposedPlan?.train || null)
const timelineKtxOrigin = computed(() => {
  if (proposalTrain.value) {
    return {
      origin: stationLabel(proposalTrain.value.origin) || '출발역',
      destination: stationLabel(proposalTrain.value.destination) || '',
      departure: formatClock(proposalTrain.value.departureAt),
      arrival: formatClock(proposalTrain.value.arrivalAt),
      grade: proposalTrain.value.grade || 'KTX',
      trainNumber: proposalTrain.value.trainNumber || '',
    }
  }
  if (props.trip?.transport === '대중교통' && props.trip?.ktx?.enabled) {
    return {
      origin: stationLabel(props.trip.ktx.origin) || '출발역',
      destination: stationLabel(props.trip.ktx.destination) || '',
      departure: props.trip.ktx.mode === 'DEPART_AFTER' ? props.trip.ktx.time : '',
      arrival: props.trip.ktx.mode === 'ARRIVE_BY' ? props.trip.ktx.time : '',
      grade: 'KTX',
      trainNumber: '',
    }
  }
  return null
})
const budgetEstimate = computed(() => props.proposal?.proposedPlan?.budgetEstimate || null)

const days = computed(() => props.proposal
  ? props.proposal.proposedPlan.days.map((day, dIdx) => ({
    date: day.travelDate,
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
      }
    }),
  }))
  : itinerary.value)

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
    <!-- Document Header Bar -->
    <section class="res-header">
      <div class="res-header-main">
        <div v-if="cover" class="res-cover">
          <img :src="cover" alt="">
        </div>
        <div class="res-header-copy">
          <div class="res-title-row">
            <span class="os-kicker">{{ proposal ? 'AI ITINERARY DOCUMENT' : 'LOCAL ITINERARY' }}</span>
            <span v-if="isSaved" class="os-badge os-badge--green">저장 완료</span>
          </div>
          <h1>{{ proposal?.proposedPlan.title || trip.region + '에서 보내는 ' + durationLabel(trip.days) }}</h1>
          <div class="res-meta-badges">
            <span class="os-badge os-badge--blue">{{ profile.name }}</span>
            <span class="os-badge">{{ trip.people }}명</span>
            <span class="os-badge">{{ trip.transport }}</span>
            <span v-for="tag in trip.tags" :key="tag" class="os-badge">#{{ tag }}</span>
          </div>
          <p v-if="!proposal && trip.startTime && trip.endTime" class="os-meta os-mono">
            출발 <time>{{ trip.startTime }}</time> · 여행 종료 <time>{{ trip.endTime }}</time>
          </p>
          <p v-if="proposal?.reason" class="res-reason">{{ proposal.reason }}</p>
          <p v-if="trip.notes" class="os-meta">
            기타 요청 · {{ trip.notes }}<template v-if="!proposal"> (시연 일정에 자동 반영되지 않습니다)</template>
          </p>
        </div>
      </div>

      <div class="res-header-actions">
        <div class="res-btn-row">
          <button type="button" class="os-btn os-btn--sm" :disabled="approving" @click="emit('edit')">여행 조건 수정</button>
          <button type="button" class="os-btn os-btn--sm" :disabled="approving" @click="emit('regenerate')">
            <OsIcon name="refresh" :size="13" />
            전체 일정 재생성
          </button>
        </div>
        <div class="res-save-box">
          <button
            v-if="!isSaved"
            type="button"
            class="os-btn os-btn--primary"
            :disabled="approving"
            @click="emit('save')"
          >
            <OsIcon name="check" :size="14" />
            {{ approving ? '저장 중' : '내 여행에 담기' }}
          </button>
          <RouterLink
            v-else
            class="os-btn os-btn--primary"
            :to="{ path: '/trips', query: approvedPlanId ? { planId: approvedPlanId } : savedId ? { trip: savedId } : { recent: '1' } }"
          >내 여행에서 보기 →</RouterLink>
          <small class="os-meta">{{ isSaved ? '내 여행에 저장됐어요' : '클릭해 내 여행에 저장' }}</small>
        </div>
      </div>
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

        <div class="res-timeline">
          <!-- Day 1 KTX Departure Station Start Card (when 대중교통 KTX is used) -->
          <div v-if="dayIndex === 0 && timelineKtxOrigin" class="os-panel res-ktx-start" aria-label="KTX 출발역 정보">
            <div class="res-ktx-start__lead">
              <span class="res-ktx-start__icon" aria-hidden="true">🚄</span>
              <span class="os-badge os-badge--lime">출발역</span>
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
                  <small v-else class="os-meta os-mono">{{ active.date }} · 방문 순서 {{ index + 1 }}</small>
                  <span v-if="isStopChanged(dayIndex, stop.id)" class="os-badge os-badge--lime res-new-badge">수정 반영</span>
                </div>
                <h3>{{ stop.name }}</h3>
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
          <legend>예상 여행 비용 (KTX 운임 포함)</legend>
          <dl class="res-budget-dl">
            <div v-if="budgetEstimate.intercityFare != null">
              <dt>KTX 편도 운임 ({{ proposal.proposedPlan.travelerCount || trip.people }}명 전체)</dt>
              <dd class="os-mono">{{ money(budgetEstimate.intercityFare) }}</dd>
            </div>
            <div v-if="budgetEstimate.total != null" class="res-budget-total">
              <dt>전체 추정 비용 (운임 포함)</dt>
              <dd class="os-mono">{{ money(budgetEstimate.total) }}</dd>
            </div>
          </dl>
          <p class="os-meta">열차는 실제 시간표·운임이며, 명소·식당·카페 방문 시각과 현지 비용은 추천 추정치입니다.</p>
          <p v-if="trip.budget != null && budgetEstimate.total != null && budgetEstimate.total > trip.budget" class="os-alert">
            전체 추정 비용이 설정한 예산({{ money(trip.budget) }})을 초과합니다.
          </p>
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

.res-header {
  flex: none;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 14px 18px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-white);
}

.res-header-main {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
  flex: 1;
}

.res-cover {
  flex: none;
  width: 78px;
  height: 78px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  overflow: hidden;
  background: var(--os-sky-50);
}

.res-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.res-header-copy {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.res-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.res-header-copy h1 {
  font-size: var(--os-text-xl);
  color: var(--os-ink);
}

.res-meta-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.res-reason {
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
}

.res-header-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.res-btn-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.res-save-box {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
}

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

.res-saved-msg {
  display: block;
  margin-bottom: 3px;
  font-size: var(--os-text-sm);
  color: #2f7a35;
}

@media (max-width: 900px) {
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
  .res-header-actions {
    align-items: flex-start;
  }
  .res-save-box {
    align-items: flex-start;
  }
}

@media (max-width: 600px) {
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
