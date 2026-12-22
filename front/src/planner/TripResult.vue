<script setup>
import { computed, ref, watch } from 'vue'
import { plusDays } from './data'
import { api } from '../api'
import { candidatesFor, durationLabel, money, optimizeStops, transferMinutes } from './itinerary'
import { getPersonaTheme } from './personaThemes'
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
const selectedInvIndex = ref(0)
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
const regionLandmarkMap = {
  서울: { name: '남산서울타워', art: 'landmarks/namsan-3d.png', badge: 'SEOUL STAGE' },
  부산: { name: '광안대교', art: 'landmarks/gwangan-3d.png', badge: 'BUSAN STAGE' },
  제주: { name: '한라산', art: 'landmarks/hallasan-3d.png', badge: 'JEJU STAGE' },
  강원: { name: '설악산', art: 'landmarks/seoraksan-3d.png', badge: 'GANGWON STAGE' },
  전북: { name: '전주 한옥마을', art: 'landmarks/hanok-3d.png', badge: 'JEONBUK STAGE' },
  경기: { name: '수원 화성', art: 'landmarks/hwaseong-3d.png', badge: 'GYEONGGI STAGE' },
  인천: { name: '인천대교', art: 'landmarks/incheon-bridge-3d.png', badge: 'INCHEON STAGE' },
  충북: { name: '단양 도담삼봉', art: 'landmarks/dodam-3d.png', badge: 'CHUNGBUK STAGE' },
  충남: { name: '공주 무령왕릉', art: 'landmarks/muryeong-3d.png', badge: 'CHUNGNAM STAGE' },
  전남: { name: '순천만 습지', art: 'landmarks/suncheon-3d.png', badge: 'JEONNAM STAGE' },
  경북: { name: '경주 첨성대', art: 'landmarks/cheomseongdae-3d.png', badge: 'GYEONGBUK STAGE' },
  포항: { name: '호미곶 상생의 손', art: 'landmarks/homigot-3d.png', badge: 'HOMIGOT STAGE' },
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

const personaTheme = computed(() => getPersonaTheme(props.profile?.name))
const personaCharSrc = computed(() => import.meta.env.BASE_URL + personaTheme.value.art)
const stageRegionName = computed(() => {
  if (props.trip?.region) return props.trip.region
  const title = props.proposal?.proposedPlan?.title || ''
  return Object.keys(regionLandmarkMap).find(key => title.includes(key)) || '대한민국'
})
const regionLandmark = computed(() => {
  const matched = regionLandmarkMap[stageRegionName.value]
  if (matched) return { ...matched, src: import.meta.env.BASE_URL + matched.art }
  return {
    name: `${stageRegionName.value} 랜드마크`,
    badge: 'TRIPBIT STAGE',
    src: import.meta.env.BASE_URL + 'landmarks/trophy-3d.png',
  }
})
const totalStopsCount = computed(() => days.value.reduce((sum, day) => sum + (day.stops?.length || 0), 0))
const tripDateSpan = computed(() => {
  const start = props.proposal?.proposedPlan?.startDate || props.trip?.start
  const end = props.proposal?.proposedPlan?.endDate || props.trip?.end
  if (start && end) return start === end ? start : `${start} ~ ${end}`
  return durationLabel(days.value.length || props.trip?.days || 1)
})
const inventoryItems = computed(() => {
  const items = [
    {
      key: 'landmark-trophy',
      kind: 'LANDMARK',
      icon: '🏆',
      image: regionLandmark.value.src,
      name: regionLandmark.value.name,
      sub: '지역 대표 랜드마크',
      dayIdx: 0,
      stop: null,
    },
  ]
  days.value.forEach((day, dIdx) => {
    ;(day.stops || []).forEach((stop, sIdx) => {
      if (items.length < 6) {
        items.push({
          key: `stop-${dIdx}-${sIdx}-${stop.id}`,
          kind: stop.kind || '관광',
          icon: stop.kindSymbol || symbols[stop.kind] || '📍',
          image: null,
          name: stop.name,
          sub: `DAY ${dIdx + 1}${stop.startTime ? ' · ' + formatClock(stop.startTime) : ''}`,
          dayIdx: dIdx,
          stop,
        })
      }
    })
  })
  return items
})

function selectInventoryItem(item, idx) {
  selectedInvIndex.value = idx
  if (item.stop) {
    dayIndex.value = item.dayIdx
    openStopDetail(item.stop)
  }
}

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
    <!-- ─── 90s RETRO COMPUTER GAME CLEAR SHOWCASE (TRIPBIT Pastel Edition) ─── -->
    <section class="tr-game-stage" aria-label="레트로 게임 여행 결과 화면">
      <div class="tr-crt-monitor">
        <div class="tr-crt-screen">
          <div class="tr-crt-scanlines" aria-hidden="true" />

          <!-- Game Clear Animated Banner -->
          <div class="tr-clear-ribbon os-mono">
            <span class="tr-clear-star" aria-hidden="true">★</span>
            <strong>STAGE CLEAR!</strong>
            <span class="tr-clear-sub">{{ regionLandmark.badge }}</span>
            <span v-if="isSaved" class="tr-saved-pill">SAVED ✓</span>
          </div>

          <div class="tr-desktop-grid">
            <!-- LEFT: Desktop Shortcut Icons + Small Info Popup Window -->
            <div class="tr-left-col">
              <div class="tr-desk-icons" aria-hidden="true">
                <div class="tr-desk-icon">
                  <span class="tr-desk-icon__box">🖥️</span>
                  <span>TripBit</span>
                </div>
                <div class="tr-desk-icon">
                  <span class="tr-desk-icon__box">🗺️</span>
                  <span>Route</span>
                </div>
                <div class="tr-desk-icon">
                  <span class="tr-desk-icon__box">✨</span>
                  <span>clear.exe</span>
                </div>
              </div>

              <!-- Small Retro Info Popup Window (Region, Period, Spots) -->
              <article class="tr-retro-win tr-info-popup" aria-label="여행 정보 요약 팝업">
                <header class="tr-win-bar tr-win-bar--sky">
                  <span class="os-mono">ℹ TRIP_INFO.EXE</span>
                  <span class="tr-win-ctrls" aria-hidden="true"><i>─</i><i>×</i></span>
                </header>
                <dl class="tr-info-dl">
                  <div>
                    <dt>여행 지역</dt>
                    <dd>{{ stageRegionName }}</dd>
                  </div>
                  <div>
                    <dt>여행 기간</dt>
                    <dd class="os-mono">{{ tripDateSpan }}</dd>
                  </div>
                  <div>
                    <dt>방문 장소</dt>
                    <dd class="os-mono">{{ totalStopsCount }}곳 · {{ days.length }}일</dd>
                  </div>
                  <div>
                    <dt>동행 · 이동</dt>
                    <dd>{{ trip.people }}명 · {{ trip.transport }}</dd>
                  </div>
                </dl>
              </article>
            </div>

            <!-- CENTER: Main 3D Landmark & Character Showcase Window -->
            <article class="tr-retro-win tr-main-win" aria-label="여행 클리어 메인 창">
              <header class="tr-win-bar tr-win-bar--cobalt">
                <div class="tr-win-title">
                  <span class="tr-win-dot" aria-hidden="true">✦</span>
                  <span class="os-mono">CLEAR_VIEW · {{ proposal ? 'AI COURSE' : 'MY COURSE' }}</span>
                </div>
                <span class="tr-win-ctrls" aria-hidden="true"><i>─</i><i>×</i></span>
              </header>

              <!-- 3D Perspective Grid Room (TRIPBIT Sky-Aqua-Lime Pastel) -->
              <div class="tr-room-viewport">
                <svg class="tr-room-grid" viewBox="0 0 500 280" preserveAspectRatio="none" aria-hidden="true">
                  <defs>
                    <linearGradient id="tr-room-sky" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stop-color="#8cd6ff" />
                      <stop offset="56%" stop-color="#d7f6f2" />
                      <stop offset="100%" stop-color="#f2ffc9" />
                    </linearGradient>
                  </defs>
                  <rect x="0" y="0" width="500" height="280" fill="url(#tr-room-sky)" />
                  <g stroke="rgba(255,255,255,0.68)" stroke-width="1.2">
                    <rect x="74" y="34" width="352" height="164" fill="rgba(255,255,255,0.12)" />
                    <line x1="0" y1="0" x2="74" y2="34" />
                    <line x1="500" y1="0" x2="426" y2="34" />
                    <line x1="0" y1="280" x2="74" y2="198" />
                    <line x1="500" y1="280" x2="426" y2="198" />
                    <line x1="132" y1="34" x2="132" y2="198" />
                    <line x1="191" y1="34" x2="191" y2="198" />
                    <line x1="250" y1="34" x2="250" y2="198" />
                    <line x1="309" y1="34" x2="309" y2="198" />
                    <line x1="368" y1="34" x2="368" y2="198" />
                    <line x1="74" y1="75" x2="426" y2="75" />
                    <line x1="74" y1="116" x2="426" y2="116" />
                    <line x1="74" y1="157" x2="426" y2="157" />
                    <line x1="132" y1="198" x2="78" y2="280" />
                    <line x1="191" y1="198" x2="164" y2="280" />
                    <line x1="250" y1="198" x2="250" y2="280" />
                    <line x1="309" y1="198" x2="336" y2="280" />
                    <line x1="368" y1="198" x2="422" y2="280" />
                    <line x1="40" y1="234" x2="460" y2="234" />
                  </g>
                </svg>

                <div class="tr-room-content">
                  <!-- Center 3D Landmark + Buddy Character Duo -->
                  <div class="tr-hero-models">
                    <div class="tr-model-wrap is-landmark">
                      <img :src="regionLandmark.src" :alt="regionLandmark.name" draggable="false">
                      <span class="tr-model-tag os-mono">{{ regionLandmark.name }}</span>
                    </div>
                    <div class="tr-model-wrap is-buddy">
                      <img :src="personaCharSrc" :alt="profile.name" draggable="false">
                      <span class="tr-model-tag is-lime">{{ profile.name }}</span>
                    </div>
                  </div>

                  <!-- Trip Title & Reason Banner -->
                  <div class="tr-title-plate">
                    <div class="tr-title-head">
                      <h1>{{ proposal?.proposedPlan.title || trip.region + '에서 보내는 ' + durationLabel(trip.days) }}</h1>
                      <div class="tr-tags-inline">
                        <span v-for="tag in trip.tags.slice(0, 3)" :key="tag" class="tr-pixel-chip">#{{ tag }}</span>
                      </div>
                    </div>
                    <p v-if="proposal?.reason" class="tr-reason">{{ proposal.reason }}</p>
                    <p v-if="!proposal && trip.startTime && trip.endTime" class="tr-meta-line os-mono">
                      출발 <time>{{ trip.startTime }}</time> · 종료 <time>{{ trip.endTime }}</time>
                    </p>
                    <p v-if="trip.notes" class="tr-meta-line">
                      기타 요청 · {{ trip.notes }}<template v-if="!proposal"> (시연 일정에 자동 반영되지 않습니다)</template>
                    </p>
                  </div>
                </div>
              </div>

              <!-- 3D Tactile Retro Control Buttons -->
              <div class="tr-retro-actions">
                <button
                  v-if="!isSaved"
                  type="button"
                  class="tr-3d-btn tr-3d-btn--lime"
                  :disabled="approving"
                  @click="emit('save')"
                >
                  <OsIcon name="check" :size="14" />
                  <span>{{ approving ? '저장 중' : '내 여행에 담기' }}</span>
                </button>
                <RouterLink
                  v-else
                  class="tr-3d-btn tr-3d-btn--lime"
                  :to="{ path: '/trips', query: approvedPlanId ? { planId: approvedPlanId } : savedId ? { trip: savedId } : { recent: '1' } }"
                >
                  내 여행에서 보기 →
                </RouterLink>
                <button type="button" class="tr-3d-btn" :disabled="approving" @click="emit('edit')">여행 조건 수정</button>
                <button type="button" class="tr-3d-btn" :disabled="approving" @click="emit('regenerate')">
                  <OsIcon name="refresh" :size="13" />
                  <span>전체 일정 재생성</span>
                </button>
              </div>
            </article>

            <!-- RIGHT: Overlapping Checkered Game Inventory Window (Landmarks & Trip Items) -->
            <aside class="tr-retro-win tr-inv-win" aria-label="획득 랜드마크 및 여행 인벤토리">
              <header class="tr-win-bar tr-win-bar--aqua">
                <span class="os-mono">🎒 INVENTORY</span>
                <span class="tr-win-ctrls" aria-hidden="true"><i>─</i><i>×</i></span>
              </header>

              <div class="tr-inv-body">
                <div class="tr-inv-checkered">
                  <div class="tr-inv-grid">
                    <button
                      v-for="(item, idx) in inventoryItems"
                      :key="item.key"
                      type="button"
                      class="tr-inv-slot"
                      :class="{ 'is-selected': selectedInvIndex === idx, 'is-landmark': item.kind === 'LANDMARK' }"
                      @click="selectInventoryItem(item, idx)"
                    >
                      <span class="tr-inv-thumb">
                        <img v-if="item.image" :src="item.image" :alt="item.name" draggable="false">
                        <span v-else aria-hidden="true">{{ item.icon }}</span>
                      </span>
                      <span class="tr-inv-copy">
                        <strong>{{ item.name }}</strong>
                        <small class="os-mono">{{ item.sub }}</small>
                      </span>
                      <svg
                        v-if="selectedInvIndex === idx"
                        class="tr-inv-cursor"
                        viewBox="0 0 28 28"
                        aria-hidden="true"
                      >
                        <path
                          d="M5 4l18 9-7.5 2.5L13 23 5 4z"
                          fill="#e9ff6e"
                          stroke="#1f3b77"
                          stroke-width="2.4"
                          stroke-linejoin="round"
                        />
                      </svg>
                    </button>
                  </div>

                  <RouterLink class="tr-inv-collection-link os-mono" to="/collection">
                    🏆 수집품 도감 열기 →
                  </RouterLink>
                </div>

                <!-- Faux Retro Scrollbar -->
                <div class="tr-inv-scroll" aria-hidden="true">
                  <span>▲</span>
                  <div class="tr-inv-scroll__track"><i /></div>
                  <span>▼</span>
                </div>
              </div>
            </aside>
          </div>

          <!-- Retro OS Taskbar -->
          <footer class="tr-taskbar os-mono">
            <span class="tr-task-start">⊞ TRIPBIT OS</span>
            <span class="tr-task-app">★ {{ stageRegionName }}_clear.exe</span>
            <span class="tr-task-tray">🔊 {{ totalStopsCount }} SPOTS</span>
          </footer>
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
                  <small v-else-if="active.date" class="os-meta os-mono">{{ active.date }}</small>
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

/* ─── 90s RETRO GAME CLEAR SHOWCASE (TRIPBIT Pastel Sky-Cobalt-Lime) ─── */
.tr-game-stage {
  flex: none;
  padding: 14px 16px 16px;
  border-bottom: 1.5px solid var(--os-line);
  background: linear-gradient(180deg, #eff7ff 0%, #f8fcff 100%);
}

.tr-crt-monitor {
  max-width: 1120px;
  margin: 0 auto;
  padding: 9px;
  border-radius: 24px;
  background: linear-gradient(160deg, #273861 0%, #162344 100%);
  box-shadow:
    0 18px 36px -18px rgba(23, 46, 108, 0.45),
    inset 0 2px 2px rgba(255, 255, 255, 0.2);
  animation: tr-stage-enter 480ms cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes tr-stage-enter {
  0% { opacity: 0; transform: translateY(14px) scale(0.97); }
  100% { opacity: 1; transform: translateY(0) scale(1); }
}

.tr-crt-screen {
  position: relative;
  border-radius: 17px;
  overflow: hidden;
  border: 2px solid rgba(255, 255, 255, 0.52);
  background: linear-gradient(155deg, #c6ecff 0%, #b5dfff 48%, #d7f8ec 100%);
  display: flex;
  flex-direction: column;
}

.tr-crt-scanlines {
  position: absolute;
  inset: 0;
  pointer-events: none;
  z-index: 6;
  background:
    repeating-linear-gradient(
      0deg,
      rgba(255, 255, 255, 0.06) 0px,
      rgba(255, 255, 255, 0.06) 1px,
      transparent 1px,
      transparent 3px
    ),
    radial-gradient(ellipse at center, transparent 66%, rgba(23, 46, 108, 0.14) 100%);
}

.tr-clear-ribbon {
  position: relative;
  z-index: 3;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 6px 14px;
  background: linear-gradient(90deg, #2457d6 0%, #3a8ff6 52%, #2457d6 100%);
  color: #ffffff;
  border-bottom: 2px solid #1a356e;
  font-size: 12px;
  letter-spacing: 0.08em;
  animation: tr-ribbon-pop 520ms ease-out;
}

@keyframes tr-ribbon-pop {
  0% { opacity: 0; letter-spacing: 0.24em; }
  100% { opacity: 1; letter-spacing: 0.08em; }
}

.tr-clear-star {
  color: #e9ff6e;
  font-size: 14px;
}

.tr-clear-sub {
  padding: 1px 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
  font-size: 10.5px;
}

.tr-saved-pill {
  padding: 2px 8px;
  border-radius: 999px;
  background: #e9ff6e;
  color: #16284f;
  font-size: 10.5px;
  font-weight: 900;
}

.tr-desktop-grid {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: 186px minmax(0, 1fr) 232px;
  align-items: start;
  gap: 10px;
  padding: 14px 14px 12px;
}

/* Left Column: Shortcut Icons + Mini Info Popup */
.tr-left-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.tr-desk-icons {
  display: flex;
  gap: 8px;
}

.tr-desk-icon {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  font-size: 10px;
  font-weight: 800;
  color: #1c3d7a;
}

.tr-desk-icon__box {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  border: 2px solid #1f3b77;
  background: rgba(255, 255, 255, 0.85);
  font-size: 17px;
  box-shadow: 2px 2px 0 rgba(31, 59, 119, 0.22);
}

/* Shared Retro Window Chrome */
.tr-retro-win {
  border: 2.5px solid #1f3b77;
  border-radius: 13px;
  background: #f8ffd9;
  box-shadow:
    inset 0 2px 0 rgba(255, 255, 255, 0.9),
    inset 0 -3px 0 #e4f2a7,
    4px 5px 0 rgba(31, 59, 119, 0.22);
  padding: 5px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.tr-info-popup {
  animation: tr-popup-slide 520ms cubic-bezier(0.22, 1, 0.36, 1) 80ms both;
}

.tr-main-win {
  min-width: 0;
  margin-right: -18px;
  z-index: 2;
  animation: tr-popup-slide 520ms cubic-bezier(0.22, 1, 0.36, 1) 40ms both;
}

.tr-inv-win {
  margin-top: 14px;
  z-index: 4;
  box-shadow:
    inset 0 2px 0 rgba(255, 255, 255, 0.92),
    inset 0 -3px 0 #e4f2a7,
    -4px 8px 18px rgba(24, 52, 115, 0.24),
    3px 5px 0 rgba(31, 59, 119, 0.25);
  animation: tr-popup-slide 520ms cubic-bezier(0.22, 1, 0.36, 1) 140ms both;
}

@keyframes tr-popup-slide {
  0% { opacity: 0; transform: translateY(12px) scale(0.96); }
  100% { opacity: 1; transform: translateY(0) scale(1); }
}

.tr-win-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 4px 8px;
  border-radius: 7px;
  border: 1.5px solid rgba(25, 52, 110, 0.25);
  font-size: 11px;
  font-weight: 900;
  color: #ffffff;
}

.tr-win-bar--cobalt { background: linear-gradient(90deg, #275ee0 0%, #4b9bff 100%); }
.tr-win-bar--sky { background: linear-gradient(90deg, #2e84f2 0%, #58c9f8 100%); }
.tr-win-bar--aqua { background: linear-gradient(90deg, #1f74e8 0%, #37c7e8 100%); }

.tr-win-title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.tr-win-dot {
  display: inline-grid;
  place-items: center;
  width: 17px;
  height: 17px;
  border-radius: 5px;
  background: #e9ff6e;
  color: #18326b;
  font-size: 11px;
}

.tr-win-ctrls {
  display: inline-flex;
  gap: 3px;
}

.tr-win-ctrls i {
  font-style: normal;
  display: inline-grid;
  place-items: center;
  width: 16px;
  height: 16px;
  border-radius: 4px;
  border: 1.5px solid #1f3b77;
  background: #fffef4;
  color: #1f3b77;
  font-size: 9px;
  font-weight: 900;
}

/* Mini Info Popup Content */
.tr-info-dl {
  margin: 0;
  padding: 7px 8px;
  border-radius: 7px;
  border: 1.5px solid #1f3b77;
  background: #ffffff;
  display: grid;
  gap: 6px;
}

.tr-info-dl > div {
  display: grid;
  gap: 1px;
}

.tr-info-dl dt {
  font-size: 10px;
  font-weight: 800;
  color: #2f69e4;
}

.tr-info-dl dd {
  margin: 0;
  font-size: 11.5px;
  font-weight: 850;
  color: #16284f;
  word-break: keep-all;
}

/* Center 3D Room Viewport */
.tr-room-viewport {
  position: relative;
  border: 2px solid #1f3b77;
  border-radius: 8px;
  overflow: hidden;
  min-height: 224px;
}

.tr-room-grid {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 0;
}

.tr-room-content {
  position: relative;
  z-index: 1;
  padding: 12px 24px 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.tr-hero-models {
  display: flex;
  align-items: flex-end;
  justify-content: center;
  gap: 22px;
  min-height: 118px;
}

.tr-model-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.tr-model-wrap.is-landmark img {
  width: 106px;
  height: 106px;
  object-fit: contain;
  filter: drop-shadow(0 10px 12px rgba(24, 52, 115, 0.25));
  animation: tr-float 3s ease-in-out infinite;
}

.tr-model-wrap.is-buddy img {
  width: 96px;
  height: 96px;
  object-fit: contain;
  filter: drop-shadow(0 10px 12px rgba(24, 52, 115, 0.24));
  animation: tr-float 2.6s ease-in-out infinite 0.35s;
}

@keyframes tr-float {
  0%, 100% { transform: translateY(0px); }
  50% { transform: translateY(-7px); }
}

.tr-model-tag {
  padding: 2px 8px;
  border-radius: 999px;
  border: 1.5px solid #1f3b77;
  background: #ffffff;
  color: #16284f;
  font-size: 10px;
  font-weight: 850;
}

.tr-model-tag.is-lime {
  background: #e9ff6e;
}

.tr-title-plate {
  padding: 9px 12px;
  border-radius: 10px;
  border: 2px solid #1f3b77;
  background: rgba(255, 255, 255, 0.94);
  display: grid;
  gap: 4px;
}

.tr-title-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.tr-title-plate h1 {
  margin: 0;
  font-size: clamp(17px, 2vw, 20px);
  font-weight: 900;
  color: #152852;
}

.tr-tags-inline {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tr-pixel-chip {
  padding: 2px 7px;
  border-radius: 999px;
  border: 1.5px solid #2f69e4;
  background: #e8f4ff;
  color: #1d4bb8;
  font-size: 10.5px;
  font-weight: 800;
}

.tr-reason {
  margin: 0;
  font-size: 12px;
  color: #294170;
  line-height: 1.45;
}

.tr-meta-line {
  margin: 0;
  font-size: 11px;
  color: #4b628d;
}

/* 3D Tactile Retro Action Buttons */
.tr-retro-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  padding-right: 16px;
}

.tr-3d-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-height: 32px;
  padding: 0 12px;
  border-radius: 8px;
  border: 2px solid #1f3b77;
  background: linear-gradient(180deg, #ffffff 0%, #dceeff 100%);
  color: #16284f;
  font-size: 12px;
  font-weight: 850;
  text-decoration: none;
  box-shadow: inset 0 1.5px 0 rgba(255, 255, 255, 0.92), 0 3px 0 #1f3b77;
  transition: transform 110ms ease, filter 110ms ease;
}

.tr-3d-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  filter: brightness(1.03);
  text-decoration: none;
}

.tr-3d-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.tr-3d-btn--lime {
  background: linear-gradient(180deg, #f3ff9c 0%, #d4f742 100%);
  color: #16284f;
}

/* Right Checkered Game Inventory Window */
.tr-inv-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 14px;
  border: 2px solid #1f3b77;
  border-radius: 7px;
  overflow: hidden;
  background: #ffffff;
}

.tr-inv-checkered {
  padding: 8px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  background-color: #ffffff;
  background-image:
    linear-gradient(45deg, #e1f2ff 25%, transparent 25%),
    linear-gradient(-45deg, #e1f2ff 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, #e1f2ff 75%),
    linear-gradient(-45deg, transparent 75%, #e1f2ff 75%);
  background-size: 20px 20px;
  background-position: 0 0, 0 10px, 10px -10px, -10px 0;
}

.tr-inv-grid {
  display: grid;
  gap: 5px;
}

.tr-inv-slot {
  position: relative;
  display: flex;
  align-items: center;
  gap: 7px;
  width: 100%;
  padding: 5px 7px;
  border-radius: 8px;
  border: 1.5px solid rgba(31, 59, 119, 0.26);
  background: rgba(255, 255, 255, 0.92);
  color: #16284f;
  text-align: left;
  transition: transform 120ms ease, border-color 120ms ease;
}

.tr-inv-slot:hover {
  transform: translateY(-1px);
  border-color: #2f69e4;
}

.tr-inv-slot.is-selected {
  border-color: #1f3b77;
  background: #ffffff;
  box-shadow: 2px 2px 0 #2f69e4;
}

.tr-inv-slot.is-landmark {
  background: linear-gradient(135deg, #ffffff 0%, #f4ffc9 100%);
}

.tr-inv-thumb {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 7px;
  background: #eaf5ff;
  border: 1px solid #b8d8ff;
  font-size: 16px;
  flex: none;
  overflow: hidden;
}

.tr-inv-thumb img {
  width: 26px;
  height: 26px;
  object-fit: contain;
}

.tr-inv-copy {
  display: grid;
  min-width: 0;
  flex: 1;
}

.tr-inv-copy strong {
  font-size: 11px;
  font-weight: 850;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tr-inv-copy small {
  font-size: 9.5px;
  color: #3d62a8;
}

.tr-inv-cursor {
  position: absolute;
  right: -4px;
  bottom: -7px;
  width: 20px;
  height: 20px;
  pointer-events: none;
  filter: drop-shadow(0 2px 2px rgba(24, 52, 115, 0.28));
}

.tr-inv-collection-link {
  display: block;
  text-align: center;
  padding: 5px 8px;
  border-radius: 7px;
  border: 1.5px solid #1f3b77;
  background: #e9ff6e;
  color: #16284f;
  font-size: 10.5px;
  font-weight: 900;
  text-decoration: none;
}

.tr-inv-collection-link:hover {
  filter: brightness(1.04);
  text-decoration: none;
}

.tr-inv-scroll {
  display: flex;
  flex-direction: column;
  background: #f4ffd1;
  border-left: 1.5px solid #1f3b77;
  font-size: 7px;
  color: #1f3b77;
  text-align: center;
}

.tr-inv-scroll > span {
  height: 14px;
  display: grid;
  place-items: center;
}

.tr-inv-scroll__track {
  flex: 1;
  padding: 3px 2px;
  border-top: 1px solid rgba(31, 59, 119, 0.3);
  border-bottom: 1px solid rgba(31, 59, 119, 0.3);
}

.tr-inv-scroll__track i {
  display: block;
  width: 100%;
  height: 44%;
  border-radius: 3px;
  border: 1px solid #1f3b77;
  background: #b7deff;
}

/* Taskbar */
.tr-taskbar {
  position: relative;
  z-index: 3;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  background: linear-gradient(180deg, #ffffff 0%, #e4f1ff 100%);
  border-top: 2px solid #1f3b77;
  font-size: 11px;
  font-weight: 850;
  color: #16284f;
}

.tr-task-start {
  padding: 3px 9px;
  border-radius: 6px;
  border: 1.5px solid #1f3b77;
  background: #e9ff6e;
}

.tr-task-app {
  padding: 3px 10px;
  border-radius: 6px;
  border: 1.5px solid rgba(31, 59, 119, 0.4);
  background: #ffffff;
}

.tr-task-tray {
  margin-left: auto;
  color: #2f69e4;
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

.res-saved-msg {
  display: block;
  margin-bottom: 3px;
  font-size: var(--os-text-sm);
  color: #2f7a35;
}

@media (max-width: 980px) {
  .tr-desktop-grid {
    grid-template-columns: 1fr;
    gap: 12px;
  }
  .tr-main-win {
    margin-right: 0;
  }
  .tr-inv-win {
    margin-top: 0;
  }
  .tr-room-content {
    padding-right: 14px;
  }
  .tr-retro-actions {
    padding-right: 0;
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
  .tr-game-stage {
    padding: 10px 10px 12px;
  }
  .tr-hero-models {
    gap: 12px;
  }
  .tr-model-wrap.is-landmark img {
    width: 84px;
    height: 84px;
  }
  .tr-model-wrap.is-buddy img {
    width: 78px;
    height: 78px;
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
