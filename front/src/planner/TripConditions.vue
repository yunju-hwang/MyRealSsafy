<script setup>
import { computed, nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'
import { api } from '../api'
import { useAuth } from '../stores/auth'
import { questions, recommendTransit, regions, requests, dateKey, plusDays } from './data'
import { durationLabel, money } from './itinerary'
import QuizPixelIcon from './QuizPixelIcon.vue'
import CollectionFigurine from '../CollectionFigurine.vue'
import { collectionRegions, REGION_LANDMARK_MAP } from '../collectionGeography'
import TravelCalendar from './TravelCalendar.vue'
import OsIcon from '../os/OsIcon.vue'
import {
  airportByCode,
  airportLabel,
  airportRegion,
  busTerminalsForType,
  defaultAirportCode,
  defaultBusTerminalId,
  DOMESTIC_AIRPORTS,
  KTX_STATIONS,
  ktxStationLabel,
  ktxStationRegion,
  REGION_COORDS,
  REGION_DEFAULT_STATION,
  regionLabelFromCode,
} from './transportCatalog'

const props = defineProps({ profile: { type: Object, required: true }, uid: { type: String, default: 'tp' }, showBack: Boolean })
const trip = defineModel({ type: Object, required: true })
const emit = defineEmits(['back', 'generate'])
const auth = useAuth()

const mode = ref('cards')
const showAll = ref(false)
const hoveredMapRegion = ref('')
const mapSvgId = useId()
const error = ref('')
const validationPopup = ref('')
const activeStep = ref(0)
const isSpinningRoulette = ref(false)
const gachaOpen = ref(false)
const gachaPhase = ref('idle') // 'idle' | 'spinning' | 'revealed'
const gachaRegion = ref('')
const deck = ref(null)

let autoAdvanceTimer = null
let rouletteTimer = null
let gachaHoldTimer = null

const stepMeta = [
  { id: 'region', label: '지역', full: '목적지 선택' },
  { id: 'date', label: '날짜', full: '기간·날짜' },
  { id: 'companion', label: '동행', full: '동행·인원' },
  { id: 'transport', label: '이동', full: '이동 수단' },
  { id: 'budget', label: '예산', full: '전체 예산' },
  { id: 'requests', label: '분위기', full: '분위기·요청' },
  { id: 'summary', label: '생성', full: '최종 확인' },
]

const plannerMapRegions = collectionRegions.filter(area => area.id !== '독도')
const plannerMapMetro = new Set(['서울', '인천', '대전', '세종', '광주', '대구', '울산', '부산'])
const plannerMapAnchors = {
  서울: [228, 76],
  경기: [262, 102],
  인천: [181, 93],
  강원: [318, 66],
  충북: [289, 130],
  충남: [195, 155],
  세종: [236, 148],
  대전: [248, 175],
  전북: [222, 206],
  전남: [204, 273],
  광주: [215, 240],
  경북: [345, 152],
  대구: [326, 194],
  경남: [294, 238],
  울산: [375, 214],
  부산: [358, 250],
  제주: [211, 319],
}

const activeMapPreviewRegion = computed(() => hoveredMapRegion.value || trip.value.region || props.profile.recommended[0] || '서울')

function mapAreaFill(areaId) {
  if (trip.value.region === areaId) return `url(#${mapSvgId}-sel)`
  if (hoveredMapRegion.value === areaId) return `url(#${mapSvgId}-hover)`
  if (props.profile.recommended.includes(areaId)) return `url(#${mapSvgId}-rec)`
  return `url(#${mapSvgId}-land)`
}

function mapAreaStroke(areaId) {
  if (trip.value.region === areaId || hoveredMapRegion.value === areaId) return '#1d4ed8'
  if (props.profile.recommended.includes(areaId)) return '#3b82f6'
  return '#6ba6f7'
}

function regionLandmark(region) {
  return REGION_LANDMARK_MAP[region] || { id: 'namsan', name: `${region} 대표 명소`, label: region, group: '대한민국' }
}

const transports = [['대중교통', '🚆'], ['자가용', '🚙'], ['렌터카', '🚗'], ['도보', '🥾'], ['자전거', '🚲'], ['AI 추천', '🧭']]
const companionIcons = {
  '나 홀로': '🎒',
  '연인': '💞',
  '친구': '🧑‍🤝‍🧑',
  '가족': '🏡',
  '동료': '☕',
  '반려동물': '🐕',
  '단체 여행': '🚌',
  '아직 미정': '🧭',
  '아이와 함께': '🧸',
}
const budgetOptions = [
  { amount: 100000, label: '10만원', symbol: '🪙' },
  { amount: 300000, label: '30만원', symbol: '🧺' },
  { amount: 500000, label: '50만원', symbol: '🎟️' },
  { amount: 1000000, label: '100만원', symbol: '💎' },
  { amount: null, label: '예산 미정', symbol: '🧭' },
]
const requestIcons = {
  '여유로운 일정': '🍃',
  '맛집 위주': '🍜',
  '이동 최소화': '🚆',
  '비 오는 날 대비': '☔',
  '유명 관광지 필수': '🗼',
  '숨은 명소 탐방': '🧭',
  '랜드마크 수집': '🏯',
  '숙소 주변 중심': '🛏️',
  '사진 명소 중심': '📸',
  '야간 관광': '🌃',
  '반려동물 동반': '🐕',
  '아이와 함께하기': '🧸',
}
const featuredRegions = ['제주', '서울', '부산']

const departureBadge = computed(() => {
  if (trip.value.dateMode === '미정' || !trip.value.start) return ''
  const days = (Date.parse(trip.value.start) - Date.parse(dateKey(new Date()))) / 86400000
  return days > 0 ? 'D-' + days : days === 0 ? 'D-DAY' : ''
})

const regionCards = computed(() => {
  const options = [...new Set([...featuredRegions, ...props.profile.recommended, ...regions])]
  return showAll.value ? options : [...new Set([...featuredRegions, trip.value.region].filter(Boolean))]
})

const dateText = computed(() => trip.value.dateMode === '미정' ? '날짜 미정' : [trip.value.start, trip.value.end].filter(Boolean).join(' ~ ') || '날짜 선택 필요')

const wizardProgress = computed(() => Math.round(((activeStep.value + 1) / stepMeta.length) * 100))

const ktxStations = KTX_STATIONS
const domesticAirports = DOMESTIC_AIRPORTS
const transitToolTab = ref('ktx') // 'ktx' | 'bus' | 'flight'

const ktxResults = ref([])
const ktxSearched = ref(false)
const ktxLoading = ref(false)
const ktxError = ref('')

// AI 추천 (여행 성향 검사 기반 실시간 교통편 비교: POST /transport/recommendations)
const recMode = ref('DEPART_AFTER')
const recTime = ref('08:00')
const recLoading = ref(false)
const recError = ref('')
const recData = ref(null)
const selectedRecIndex = ref(-1)

const recTagLabels = { RECOMMENDED: '추천', CHEAPEST: '최저가', FASTEST: '최단시간' }
const recSourceStatusLabels = {
  OK: '정상',
  NOT_CONFIGURED: '키·승인 필요',
  UNAVAILABLE: '일시 오류',
  NO_SERVICE: '운행 없음',
  OUT_OF_RANGE: '조회 기간 초과',
}

const profileTransitStyle = computed(() => {
  const prof = props.profile || {}
  const priorities = Array.isArray(prof.priorities) ? prof.priorities : []
  const tags = Array.isArray(prof.tags) ? prof.tags : []
  const name = String(prof.name || '')
  if (prof.dominant === 4 || priorities.includes('비용 절약') || name.includes('지갑')) {
    return {
      apiStyle: 'CHEAPEST',
      badge: '가성비 · 최저가 우선',
      headline: '이동 경비를 줄여 여행 예산 효율을 높이는 교통편이 잘 맞아요',
      reason: `‘${name || '실속형 여행자'}’ 성향에 맞춰 요금 부담이 적은 고속·시외버스와 실속 대중교통을 우선 추천해요.`,
      preferCar: false,
    }
  }
  if (prof.dominant === 3 || priorities.includes('편한 이동') || name.includes('설계자')) {
    return {
      apiStyle: 'FASTEST',
      badge: '최단시간 · 정시성 우선',
      headline: '이동 시간을 아껴 일정을 알차게 채우는 빠른 교통편이 잘 맞아요',
      reason: `‘${name || '계획형 여행자'}’ 성향에 맞춰 정시성이 높고 이동 시간을 가장 크게 줄여주는 KTX·항공편을 우선 추천해요.`,
      preferCar: false,
    }
  }
  if (prof.dominant === 2 || name.includes('모험가') || name.includes('방랑자') || tags.includes('자연 탐방') || tags.includes('산·숲')) {
    return {
      apiStyle: 'BALANCED',
      badge: '자유 동선 · 탐험 중심',
      headline: '숨은 명소와 자연 포인트까지 자유롭게 닿는 이동 수단이 잘 맞아요',
      reason: `‘${name || '탐험형 여행자'}’ 성향에 맞춰 발길 닿는 대로 움직이기 좋은 렌터카·자가용 또는 KTX+현지 버스 조합을 추천해요.`,
      preferCar: true,
    }
  }
  if (prof.dominant === 0 || name.includes('낭만') || name.includes('부르주아') || priorities.includes('휴식') || priorities.includes('숙소')) {
    return {
      apiStyle: 'BALANCED',
      badge: '여유 · 편안함 중심',
      headline: '환승 피로를 줄이고 편안하게 이동할 수 있는 교통편이 잘 맞아요',
      reason: `‘${name || '힐링형 여행자'}’ 성향에 맞춰 피로도가 낮은 KTX 쾌적 노선이나 여유로운 렌터카·자가용 이동을 추천해요.`,
      preferCar: trip.value.region === '제주' || trip.value.people >= 3 || ['가족', '아이와 함께', '반려동물'].includes(trip.value.companion),
    }
  }
  return {
    apiStyle: 'BALANCED',
    badge: '도심 접근성 · 균형 중심',
    headline: '주요 명소·맛집에 주차 걱정 없이 닿는 균형 잡힌 교통편이 잘 맞아요',
    reason: `‘${name || '균형형 여행자'}’ 성향에 맞춰 도심 접근성과 시간·비용 균형이 뛰어난 KTX·대중교통을 우선 추천해요.`,
    preferCar: false,
  }
})

const profileTransitOptions = computed(() => {
  const style = profileTransitStyle.value
  const origin = trip.value.departureRegion || ''
  const dest = trip.value.region || ''
  const baseRoute = transitRecommendation.value
  const hasJeju = origin === '제주' || dest === '제주'
  const needsCarForGroup = ['반려동물', '아이와 함께'].includes(trip.value.companion) || (trip.value.people || 1) >= 4

  if (hasJeju) {
    const isAirRoute = Boolean(origin && dest && origin !== dest)
    if (isAirRoute) {
      const primaryAir = !needsCarForGroup
      return [
        {
          id: 'ai-jeju-flight',
          icon: '✈️',
          label: '비행기 추천 (항공편 시간표 연동)',
          eta: '비행 약 1시간 5분',
          reason: '내륙과 제주 구간은 국내선 비행기로 이동한 뒤 일정에 바로 연결하는 동선이 가장 빨라요.',
          transport: '대중교통',
          mode: 'AIR',
          recommended: primaryAir,
        },
        {
          id: 'ai-jeju-car',
          icon: '🚗',
          label: '비행기 + 도착 후 렌터카',
          eta: '자유 동선',
          reason: '공항 도착 후 주요 스팟 간 이동 피로를 줄이고 일정 자유도를 높여줘요.',
          transport: '렌터카',
          mode: 'LOCAL',
          recommended: !primaryAir,
        },
      ]
    }
    const primaryCar = style.preferCar || needsCarForGroup || style.apiStyle !== 'CHEAPEST'
    return [
      {
        id: 'ai-jeju-car',
        icon: '🚗',
        label: '제주 렌터카',
        eta: '도내 자유 동선',
        reason: '제주 주요 스팟 간 이동 피로를 줄이고 일정 자유도를 높여줘요.',
        transport: '렌터카',
        mode: 'LOCAL',
        recommended: primaryCar,
      },
      {
        id: 'ai-jeju-bus',
        icon: '🚌',
        label: '제주 급행·시외버스',
        eta: '가성비 이동',
        reason: '렌터카 비용 없이 주요 해안·도심 구간을 실속 있게 이동할 수 있어요.',
        transport: '대중교통',
        mode: 'BUS',
        recommended: !primaryCar,
      },
    ]
  }

  if (style.apiStyle === 'CHEAPEST') {
    return [
      {
        id: 'ai-cheap-bus',
        icon: '🚌',
        label: baseRoute?.primaryMode === 'BUS' ? baseRoute.primaryLabel : '고속·시외버스 (가성비)',
        eta: baseRoute?.primaryMode === 'BUS' ? baseRoute.eta : '요금 절약형 이동',
        reason: '교통비를 가장 효과적으로 아껴 식비·체험 예산에 여유를 남겨줘요.',
        transport: '대중교통',
        mode: 'BUS',
        recommended: true,
      },
      {
        id: 'ai-cheap-ktx',
        icon: '🚆',
        label: 'KTX · ITX 철도',
        eta: baseRoute?.ktxRoute ? '약 2시간 40분' : '정시성 우수',
        reason: '이동 시간을 단축하고 싶을 때 선택할 수 있는 대안이에요.',
        transport: '대중교통',
        mode: 'KTX',
        recommended: false,
      },
    ]
  }

  if (style.apiStyle === 'FASTEST') {
    return [
      {
        id: 'ai-fast-ktx',
        icon: '🚆',
        label: baseRoute?.ktxRoute ? 'KTX 고속열차 (시간표 연동)' : 'KTX · 빠른 대중교통',
        eta: baseRoute?.primaryMode === 'KTX' ? baseRoute.eta : '최단시간 이동',
        reason: '도로 정체 없이 정확한 시각에 도착해 촘촘한 일정을 소화하기 좋아요.',
        transport: '대중교통',
        mode: 'KTX',
        recommended: true,
      },
      {
        id: 'ai-fast-car',
        icon: '🚗',
        label: '렌터카 · 자가용',
        eta: '도어 투 도어 이동',
        reason: '관광지 간 환승 대기 시간을 줄이고 바로 이동할 수 있어요.',
        transport: needsCarForGroup ? '자가용' : '렌터카',
        mode: 'LOCAL',
        recommended: false,
      },
    ]
  }

  if (style.preferCar || needsCarForGroup) {
    return [
      {
        id: 'ai-free-car',
        icon: '🚗',
        label: needsCarForGroup ? '자가용 · 렌터카 추천' : '렌터카 추천',
        eta: '유연한 출발 · 자유 동선',
        reason: '외곽 명소·자연 스팟·숙소까지 환승 없이 편하게 오갈 수 있어요.',
        transport: needsCarForGroup ? '자가용' : '렌터카',
        mode: 'LOCAL',
        recommended: true,
      },
      {
        id: 'ai-free-ktx',
        icon: '🚆',
        label: baseRoute?.primaryMode === 'BUS' ? '고속·시외버스' : 'KTX + 현지 대중교통',
        eta: baseRoute?.eta || '운전 피로 없음',
        reason: '장거리 운전 부담을 줄이고 도착 후 가볍게 둘러보기 좋아요.',
        transport: '대중교통',
        mode: baseRoute?.primaryMode === 'BUS' ? 'BUS' : 'KTX',
        recommended: false,
      },
    ]
  }

  const preferBus = baseRoute?.primaryMode === 'BUS'
  return [
    {
      id: 'ai-bal-primary',
      icon: preferBus ? '🚌' : '🚆',
      label: preferBus ? (baseRoute.primaryLabel || '고속·시외버스') : (baseRoute?.ktxRoute ? 'KTX 고속열차 (시간표 연동)' : 'KTX · 도심 대중교통'),
      eta: baseRoute?.eta || '시간·비용 균형',
      reason: '주요 도심·맛집·명소 접근성이 좋고 주차 스트레스 없이 이동할 수 있어요.',
      transport: '대중교통',
      mode: preferBus ? 'BUS' : 'KTX',
      recommended: true,
    },
    {
      id: 'ai-bal-alt',
      icon: preferBus ? '🚆' : '🚌',
      label: preferBus ? 'KTX · ITX 철도 연계' : '고속·시외버스 (가성비)',
      eta: preferBus ? '노선별 빠른 이동' : '실속 요금',
      reason: preferBus ? '정시성을 중시할 때 선택하기 좋은 철도 대안이에요.' : '여유롭게 이동하며 교통비를 절약할 수 있는 대안이에요.',
      transport: '대중교통',
      mode: preferBus ? 'KTX' : 'BUS',
      recommended: false,
    },
  ]
})

function applyProfileTransitOption(option) {
  if (!option) return
  clearTimeout(autoAdvanceTimer)
  trip.value.busSelection = null
  trip.value.flightSelection = null
  selectedFlightMeta.value = null
  trip.value.transitMode = option.mode || ''
  trip.value.transport = option.transport
  const ktx = ensureKtxState()
  if (option.mode === 'KTX') {
    if (transitRecommendation.value?.ktxRoute) {
      ktx.origin = transitRecommendation.value.ktxRoute.origin
      ktx.destination = transitRecommendation.value.ktxRoute.destination
    }
    if (!ktx.date) ktx.date = trip.value.start || dateKey(new Date())
    ktx.enabled = Boolean(transitRecommendation.value?.ktxRoute)
    transitToolTab.value = 'ktx'
    return
  }
  ktx.enabled = false
  if (option.mode === 'BUS' && option.transport === '대중교통') {
    transitToolTab.value = 'bus'
    return
  }
  if (option.mode === 'AIR' && option.transport === '대중교통') {
    transitToolTab.value = 'flight'
    return
  }
  advanceAfterSelection('transport')
}

// 고속·시외버스 시간표 (GET /transport/buses/terminals, GET /transport/buses)
const busType = ref('EXPRESS') // 'EXPRESS' | 'INTERCITY'
const busOriginKeyword = ref('')
const busDestKeyword = ref('')
const busOriginTerminals = ref([])
const busDestTerminals = ref([])
const busOriginId = ref(defaultBusTerminalId('EXPRESS', trip.value.departureRegion || '서울'))
const busDestId = ref(defaultBusTerminalId('EXPRESS', trip.value.region || '부산', busOriginId.value))
const busTime = ref('09:00')
const busMode = ref('DEPART_AFTER')
const busTermLoading = ref(false)
const busLoading = ref(false)
const busError = ref('')
const busResults = ref([])
const busSearched = ref(false)
const selectedBusMeta = ref(null)

const busDestRegion = computed(() => {
  const found = busDestOptions.value.find(t => t.id === busDestId.value)
  return found && found.region !== '검색' ? found.region : ''
})

const busRegionMismatch = computed(() => {
  if (!trip.value.busSelection || !trip.value.region || !busDestRegion.value) return false
  return busDestRegion.value !== trip.value.region
})

function isBusSelected(bus) {
  const sel = trip.value.busSelection
  if (!sel || !bus) return false
  return sel.originId === busOriginId.value
    && sel.destinationId === busDestId.value
    && sel.departureAt === bus.departureAt
    && sel.type === (bus.type || busType.value)
}

function selectBusSchedule(bus) {
  if (!bus) return
  clearTimeout(autoAdvanceTimer)
  if (isBusSelected(bus)) {
    clearBusSelection()
    return
  }
  const ktx = ensureKtxState()
  ktx.enabled = false
  trip.value.flightSelection = null
  selectedFlightMeta.value = null
  trip.value.transport = '대중교통'
  trip.value.transitMode = 'BUS'
  trip.value.busSelection = {
    type: bus.type || busType.value,
    originId: busOriginId.value,
    destinationId: busDestId.value,
    departureAt: bus.departureAt,
  }
  const arrivalDate = extractDatePart(bus.arrivalAt) || extractDatePart(bus.departureAt)
  if (arrivalDate) {
    trip.value.planSelectionStartDate = arrivalDate
  }
  selectedBusMeta.value = {
    originName: bus.originName || busOriginOptions.value.find(t => t.id === busOriginId.value)?.label || '',
    destinationName: bus.destinationName || busDestOptions.value.find(t => t.id === busDestId.value)?.label || '',
    grade: bus.grade || '',
    departureAt: bus.departureAt || '',
    arrivalAt: bus.arrivalAt || '',
    adultFare: bus.adultFare ?? null,
    destRegion: busDestRegion.value,
  }
}

function clearBusSelection() {
  trip.value.busSelection = null
  trip.value.planSelectionStartDate = ''
  selectedBusMeta.value = null
}

function syncRegionToBusDestination() {
  if (busDestRegion.value) trip.value.region = busDestRegion.value
}

const busOriginOptions = computed(() => {
  const preset = busTerminalsForType(busType.value)
  if (!busOriginTerminals.value.length) return preset
  const seen = new Set(busOriginTerminals.value.map(t => t.terminalId))
  return [
    ...busOriginTerminals.value.map(t => ({ id: t.terminalId, label: t.name, region: '검색' })),
    ...preset.filter(t => !seen.has(t.id)),
  ]
})

const busDestOptions = computed(() => {
  const preset = busTerminalsForType(busType.value)
  if (!busDestTerminals.value.length) return preset
  const seen = new Set(busDestTerminals.value.map(t => t.terminalId))
  return [
    ...busDestTerminals.value.map(t => ({ id: t.terminalId, label: t.name, region: '검색' })),
    ...preset.filter(t => !seen.has(t.id)),
  ]
})

function switchBusType(nextType) {
  busType.value = nextType
  busOriginTerminals.value = []
  busDestTerminals.value = []
  busOriginKeyword.value = ''
  busDestKeyword.value = ''
  busResults.value = []
  busSearched.value = false
  busError.value = ''
  clearBusSelection()
  const nextOrigin = defaultBusTerminalId(nextType, trip.value.departureRegion || '서울')
  busOriginId.value = nextOrigin
  busDestId.value = defaultBusTerminalId(nextType, trip.value.region || '부산', nextOrigin)
}

function setBusOrigin(id) {
  busOriginId.value = id
  if (busDestId.value === id) {
    busDestId.value = defaultBusTerminalId(busType.value, trip.value.region || '', id)
  }
  busResults.value = []
  busSearched.value = false
  clearBusSelection()
}

function setBusDestination(id) {
  busDestId.value = id
  if (busOriginId.value === id) {
    busOriginId.value = defaultBusTerminalId(busType.value, trip.value.departureRegion || '', id)
  }
  busResults.value = []
  busSearched.value = false
  clearBusSelection()
}

function swapBusTerminals() {
  const prev = busOriginId.value
  busOriginId.value = busDestId.value
  busDestId.value = prev
  busResults.value = []
  busSearched.value = false
  clearBusSelection()
}

// 국내선 비행기 시간표 (POST /transport/recommendations 기반 실시간 항공편 조회)
const flightOrigin = ref(defaultAirportCode(trip.value.departureRegion || '서울'))
const flightDest = ref(defaultAirportCode(trip.value.region || '제주', flightOrigin.value))
const flightDate = ref(trip.value.start || dateKey(new Date()))
const flightTime = ref('08:00')
const flightMode = ref('DEPART_AFTER')
const flightLoading = ref(false)
const flightError = ref('')
const flightResults = ref([])
const flightSearched = ref(false)
const selectedFlightMeta = ref(null)

const flightDestRegion = computed(() => airportRegion(flightDest.value))

const flightRegionMismatch = computed(() => {
  const sel = trip.value.flightSelection
  if (!sel || !trip.value.region) return false
  const targetRegion = airportRegion(sel.destination)
  return Boolean(targetRegion && targetRegion !== trip.value.region)
})

function syncRegionToFlightDestination() {
  const targetRegion = airportRegion(trip.value.flightSelection?.destination || flightDest.value)
  if (targetRegion) trip.value.region = targetRegion
}

function setFlightOrigin(code) {
  flightOrigin.value = code
  if (flightDest.value === code) {
    flightDest.value = defaultAirportCode(trip.value.region || '제주', code)
  }
  flightResults.value = []
  flightSearched.value = false
  flightError.value = ''
  clearFlightSelection()
}

function setFlightDestination(code) {
  flightDest.value = code
  if (flightOrigin.value === code) {
    flightOrigin.value = defaultAirportCode(trip.value.departureRegion || '서울', code)
  }
  flightResults.value = []
  flightSearched.value = false
  flightError.value = ''
  clearFlightSelection()
}

function swapFlightAirports() {
  const prev = flightOrigin.value
  flightOrigin.value = flightDest.value
  flightDest.value = prev
  flightResults.value = []
  flightSearched.value = false
  flightError.value = ''
  clearFlightSelection()
}

function flightSelectionPayload(flight) {
  if (!flight || flight.reference) return null
  if (flight.planSelection?.flight?.origin && flight.planSelection?.flight?.destination && flight.planSelection?.flight?.flightNumber && flight.planSelection?.flight?.departureAt) {
    return {
      origin: flight.planSelection.flight.origin,
      destination: flight.planSelection.flight.destination,
      flightNumber: String(flight.planSelection.flight.flightNumber),
      departureAt: flight.planSelection.flight.departureAt,
    }
  }
  if (flight.flightNumber && flight.departureAt) {
    return {
      origin: flight.origin || flightOrigin.value,
      destination: flight.destination || flightDest.value,
      flightNumber: String(flight.flightNumber),
      departureAt: flight.departureAt,
    }
  }
  return null
}

function isFlightSelected(flight) {
  const sel = trip.value.flightSelection
  const candidate = flightSelectionPayload(flight)
  if (!sel || !candidate) return false
  return sel.origin === candidate.origin
    && sel.destination === candidate.destination
    && sel.flightNumber === candidate.flightNumber
    && sel.departureAt === candidate.departureAt
}

function selectFlightSchedule(flight) {
  const candidate = flightSelectionPayload(flight)
  if (!candidate) return
  clearTimeout(autoAdvanceTimer)
  if (isFlightSelected(flight)) {
    clearFlightSelection()
    return
  }
  const ktx = ensureKtxState()
  ktx.enabled = false
  trip.value.busSelection = null
  selectedBusMeta.value = null
  trip.value.transport = '대중교통'
  trip.value.transitMode = 'AIR'
  trip.value.flightSelection = candidate
  const arrivalDate = flight.planSelection?.startDate || extractDatePart(flight.arrivalAt) || extractDatePart(candidate.departureAt)
  if (arrivalDate) {
    trip.value.planSelectionStartDate = arrivalDate
  }
  if (flight.planSelection?.regionCode) {
    trip.value.selectedRegionCode = flight.planSelection.regionCode
  }
  selectedFlightMeta.value = {
    airline: flight.airline || flight.title || '국내선 항공',
    flightNumber: candidate.flightNumber,
    origin: candidate.origin,
    destination: candidate.destination,
    originName: flight.originName || airportLabel(candidate.origin),
    destinationName: flight.destinationName || airportLabel(candidate.destination),
    departureAt: flight.departureAt || candidate.departureAt,
    arrivalAt: flight.arrivalAt || '',
    adultFare: flight.ticketFare ?? flight.farePerPerson ?? null,
    totalMinutes: flight.totalMinutes ?? null,
  }
}

function clearFlightSelection() {
  trip.value.flightSelection = null
  trip.value.planSelectionStartDate = ''
  selectedFlightMeta.value = null
}

function formatFlightSourceReason(source) {
  if (!source) return ''
  if (source.status === 'OUT_OF_RANGE') {
    return '출발·도착 공항 간 거리가 가까워 국내선 직항 항공편 조회 대상이 아니에요. KTX나 고속버스를 이용해 주세요.'
  }
  if (source.status === 'NOT_CONFIGURED') return '서버에 항공편 API 키가 설정되지 않았습니다.'
  if (source.status === 'UNAVAILABLE') return '항공편 시간표 서버가 일시적으로 응답하지 않아요. 잠시 후 다시 조회해 주세요.'
  if (source.status === 'NO_SERVICE') return source.message || '선택한 날짜와 공항 구간에 운항하는 국내선 항공편이 없어요.'
  return source.message || ''
}

async function searchFlightSchedules() {
  clearTimeout(autoAdvanceTimer)
  if (flightLoading.value) return
  if (!auth.member) {
    flightError.value = '로그인 후 비행기 시간표를 조회할 수 있어요.'
    return
  }
  if (flightOrigin.value === flightDest.value) {
    flightError.value = '출발 공항과 도착 공항은 서로 다르게 선택해 주세요.'
    return
  }
  const originAirport = airportByCode(flightOrigin.value)
  const destAirport = airportByCode(flightDest.value)
  if (!originAirport || !destAirport) {
    flightError.value = '출발 공항과 도착 공항을 선택해 주세요.'
    return
  }
  const date = flightDate.value || trip.value.start || dateKey(new Date())
  flightDate.value = date
  flightLoading.value = true
  flightError.value = ''
  flightSearched.value = false
  try {
    const body = {
      origin: { latitude: originAirport.latitude, longitude: originAirport.longitude },
      destination: { latitude: destAirport.latitude, longitude: destAirport.longitude },
      date,
      time: flightTime.value || '08:00',
      mode: flightMode.value || 'DEPART_AFTER',
      travelerCount: trip.value.people || 1,
      style: 'FASTEST',
    }
    const res = await auth.request('/transport/recommendations', { method: 'POST', body })
    const rawOptions = Array.isArray(res?.options) ? res.options : []
    const flights = rawOptions
      .filter(opt => opt?.mode === 'FLIGHT' || Boolean(opt?.planSelection?.flight))
      .map(opt => {
        const sel = opt.planSelection?.flight || null
        const titleStr = String(opt.title || opt.label || '').trim()
        const flightNumMatch = titleStr.match(/\b([A-Z0-9]{2}\d{2,4})\b/)
        const flightNumber = sel?.flightNumber || opt.flightNumber || flightNumMatch?.[1] || ''
        const airline = opt.airline || (flightNumber ? titleStr.replace(flightNumber, '').trim() : titleStr) || '국내선 항공'
        return {
          ...opt,
          airline,
          flightNumber,
          origin: sel?.origin || flightOrigin.value,
          destination: sel?.destination || flightDest.value,
          originName: opt.originName || airportLabel(sel?.origin || flightOrigin.value),
          destinationName: opt.destinationName || airportLabel(sel?.destination || flightDest.value),
          departureAt: sel?.departureAt || opt.departureAt || opt.leaveAt || '',
          arrivalAt: opt.arrivalAt || opt.reachAt || '',
          adultFare: opt.ticketFare ?? opt.farePerPerson ?? null,
        }
      })
    flightResults.value = flights
    flightSearched.value = true
    if (!flights.length) {
      const flightSource = Array.isArray(res?.sources)
        ? res.sources.find(src => src.mode === 'FLIGHT')
        : null
      const sourceMsg = formatFlightSourceReason(flightSource)
      if (sourceMsg) flightError.value = sourceMsg
    } else if (!trip.value.flightSelection) {
      const firstSelectable = flights.find(item => Boolean(flightSelectionPayload(item)))
      if (firstSelectable) selectFlightSchedule(firstSelectable)
    }
  } catch (cause) {
    flightResults.value = []
    flightSearched.value = true
    flightError.value = cause?.status === 401
      ? '로그인 후 비행기 시간표를 조회할 수 있어요.'
      : (cause?.message || '항공편 시간표를 불러오지 못했어요.')
  } finally {
    flightLoading.value = false
  }
}

function ensureKtxState() {
  if (!trip.value.ktx) {
    trip.value.ktx = {
      enabled: false,
      origin: 'SEOUL',
      destination: 'BUSAN',
      date: trip.value.start || dateKey(new Date()),
      time: '11:00',
      mode: 'ARRIVE_BY',
      trainNumber: '',
      departureAt: '',
      recommendedArrivalDate: '',
    }
  }
  return trip.value.ktx
}
ensureKtxState()

watch(() => trip.value.start, nextStart => {
  const ktx = ensureKtxState()
  if (nextStart && !ktx.date) ktx.date = nextStart
  if (nextStart) flightDate.value = nextStart
})

watch(() => trip.value.region, nextRegion => {
  const ktx = ensureKtxState()
  if (!ktx.enabled && nextRegion && REGION_DEFAULT_STATION[nextRegion]) {
    const destCode = REGION_DEFAULT_STATION[nextRegion]
    ktx.destination = destCode
    if (ktx.origin === destCode) {
      ktx.origin = destCode === 'SEOUL' ? 'BUSAN' : 'SEOUL'
    }
  }
  if (nextRegion && !busDestTerminals.value.length) {
    const matched = busTerminalsForType(busType.value).find(t => t.region === nextRegion && t.id !== busOriginId.value)
    if (matched) busDestId.value = matched.id
  }
  if (nextRegion && !trip.value.flightSelection) {
    const nextDestAirport = defaultAirportCode(nextRegion, flightOrigin.value)
    if (nextDestAirport) flightDest.value = nextDestAirport
  }
})

watch(() => trip.value.departureRegion, nextOrigin => {
  if (nextOrigin && !busOriginTerminals.value.length) {
    const matched = busTerminalsForType(busType.value).find(t => t.region === nextOrigin && t.id !== busDestId.value)
    if (matched) busOriginId.value = matched.id
  }
  if (nextOrigin && !trip.value.flightSelection) {
    const nextOriginAirport = defaultAirportCode(nextOrigin, flightDest.value)
    if (nextOriginAirport) flightOrigin.value = nextOriginAirport
  }
})

function setKtxOrigin(code) {
  const ktx = ensureKtxState()
  ktx.origin = code
  if (ktx.destination === code) {
    ktx.destination = code === 'SEOUL' ? 'BUSAN' : 'SEOUL'
  }
  ktxResults.value = []
  ktxSearched.value = false
  ktx.trainNumber = ''
  ktx.departureAt = ''
  ktx.recommendedArrivalDate = ''
}

function setKtxDestination(code) {
  const ktx = ensureKtxState()
  ktx.destination = code
  if (ktx.origin === code) {
    ktx.origin = code === 'SEOUL' ? 'BUSAN' : 'SEOUL'
  }
  ktxResults.value = []
  ktxSearched.value = false
  ktx.trainNumber = ''
  ktx.departureAt = ''
  ktx.recommendedArrivalDate = ''
}

function swapKtxStations() {
  const ktx = ensureKtxState()
  const prevOrigin = ktx.origin
  ktx.origin = ktx.destination
  ktx.destination = prevOrigin
  ktxResults.value = []
  ktxSearched.value = false
  ktx.trainNumber = ''
  ktx.departureAt = ''
  ktx.recommendedArrivalDate = ''
}

function toggleKtxEnabled(checked) {
  clearTimeout(autoAdvanceTimer)
  const ktx = ensureKtxState()
  ktx.enabled = checked
  if (checked) {
    trip.value.busSelection = null
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    if (!ktx.date) ktx.date = trip.value.start || dateKey(new Date())
    if (!trip.value.region) {
      trip.value.region = ktxStationRegion(ktx.destination)
    }
  }
}

function selectKtxTrain(train) {
  if (!train) return
  const ktx = ensureKtxState()
  trip.value.busSelection = null
  trip.value.flightSelection = null
  selectedFlightMeta.value = null
  ktx.enabled = true
  ktx.trainNumber = String(train.trainNumber || '')
  ktx.departureAt = train.departureAt || ''
  ktx.recommendedArrivalDate = extractDatePart(train.arrivalAt) || ktx.date || trip.value.start
}

async function searchTransportRecommendations() {
  clearTimeout(autoAdvanceTimer)
  if (recLoading.value) return
  if (!auth.member) {
    recError.value = '로그인 후 성향 기반 실시간 열차·버스 추천을 비교할 수 있어요.'
    return
  }
  const originCoord = REGION_COORDS[trip.value.departureRegion || '서울']
  const destCoord = REGION_COORDS[trip.value.region || '부산']
  if (!originCoord || !destCoord) {
    recError.value = '출발 지역과 목적지를 먼저 선택해 주세요.'
    return
  }
  recLoading.value = true
  recError.value = ''
  recData.value = null
  selectedRecIndex.value = -1
  try {
    const date = trip.value.start || dateKey(new Date())
    const prefs = [...new Set([...(trip.value.tags || []), ...(props.profile?.tags || []), props.profile?.name].filter(Boolean))]
    const body = {
      origin: originCoord,
      destination: destCoord,
      date,
      time: recTime.value || '08:00',
      mode: recMode.value || 'DEPART_AFTER',
      travelerCount: trip.value.people || 1,
      style: profileTransitStyle.value.apiStyle,
      ...(prefs.length ? { preferences: prefs.slice(0, 10) } : {}),
    }
    const data = await auth.request('/transport/recommendations', { method: 'POST', body })
    recData.value = data
  } catch (cause) {
    recError.value = cause?.message || 'AI 실시간 교통편 추천을 불러오지 못했어요.'
  } finally {
    recLoading.value = false
  }
}

function applyRecommendationOption(option, idx) {
  if (!option || option.reference || !option.planSelection) return
  clearTimeout(autoAdvanceTimer)
  selectedRecIndex.value = idx
  const sel = option.planSelection
  const ktx = ensureKtxState()
  trip.value.transport = '대중교통'
  trip.value.selectedRegionCode = sel.regionCode || ''
  trip.value.planSelectionStartDate = sel.startDate || ''
  if (sel.regionCode) {
    const mappedLabel = regionLabelFromCode(sel.regionCode)
    if (mappedLabel) trip.value.region = mappedLabel
  }
  if (sel.startDate) {
    trip.value.start = sel.startDate
    if (!trip.value.end || trip.value.end < sel.startDate) {
      trip.value.end = plusDays(sel.startDate, Math.max(0, (trip.value.days || 1) - 1))
    }
  }
  if (sel.ktx) {
    trip.value.busSelection = null
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    trip.value.transitMode = 'KTX'
    ktx.enabled = true
    ktx.origin = sel.ktx.origin || ktx.origin
    ktx.destination = sel.ktx.destination || ktx.destination
    ktx.date = sel.ktx.date || sel.startDate || ktx.date
    ktx.time = sel.ktx.time || recTime.value
    ktx.mode = sel.ktx.mode || recMode.value
    ktx.trainNumber = sel.ktx.trainNumber ? String(sel.ktx.trainNumber) : ''
    ktx.departureAt = sel.ktx.departureAt || ''
    ktx.recommendedArrivalDate = sel.startDate || extractDatePart(option.arrivalAt) || ktx.date
  } else if (sel.bus) {
    ktx.enabled = false
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    trip.value.transitMode = 'BUS'
    trip.value.busSelection = { ...sel.bus }
  } else if (sel.flight) {
    ktx.enabled = false
    trip.value.busSelection = null
    selectedBusMeta.value = null
    trip.value.transitMode = 'AIR'
    trip.value.flightSelection = { ...sel.flight }
    flightOrigin.value = sel.flight.origin || flightOrigin.value
    flightDest.value = sel.flight.destination || flightDest.value
    selectedFlightMeta.value = {
      airline: option.airline || option.title || '국내선 항공',
      flightNumber: sel.flight.flightNumber || '',
      origin: sel.flight.origin,
      destination: sel.flight.destination,
      originName: option.originName || airportLabel(sel.flight.origin),
      destinationName: option.destinationName || airportLabel(sel.flight.destination),
      departureAt: sel.flight.departureAt || option.departureAt || '',
      arrivalAt: option.arrivalAt || '',
      adultFare: option.ticketFare ?? option.farePerPerson ?? null,
    }
  }
}

async function searchBusTerminals(side) {
  if (!auth.member) {
    busError.value = '로그인 후 버스 터미널을 검색할 수 있어요.'
    return
  }
  const keyword = (side === 'origin' ? busOriginKeyword.value : busDestKeyword.value).trim()
  if (!keyword) return
  busTermLoading.value = true
  busError.value = ''
  try {
    const params = new URLSearchParams({ type: busType.value, keyword, page: '0', size: '20' })
    const res = await auth.request('/transport/buses/terminals?' + params)
    const content = Array.isArray(res?.content) ? res.content : []
    if (side === 'origin') {
      busOriginTerminals.value = content
      busOriginId.value = content[0]?.terminalId || ''
    } else {
      busDestTerminals.value = content
      busDestId.value = content[0]?.terminalId || ''
    }
    if (!content.length) busError.value = `'${keyword}'에 해당하는 터미널을 찾지 못했어요.`
  } catch (cause) {
    busError.value = formatBusError(cause)
  } finally {
    busTermLoading.value = false
  }
}

function formatBusError(cause) {
  if (cause?.code === 'BUS_API_NOT_CONFIGURED') return '서버에 버스 API 키가 설정되지 않았습니다.'
  if (cause?.code === 'BUS_API_NOT_APPROVED') return '공공데이터포털 버스 정보 활용 승인이 필요합니다.'
  if (cause?.code === 'BUS_API_LIMIT_EXCEEDED') return '버스 시간표 조회 일일 호출 한도를 초과했습니다.'
  return cause?.message || '버스 정보를 불러오지 못했어요.'
}

async function searchBusSchedules() {
  if (!auth.member) {
    busError.value = '로그인 후 버스 시간표를 조회할 수 있어요.'
    return
  }
  if (!busOriginId.value || !busDestId.value) {
    busError.value = '출발 터미널과 도착 터미널을 먼저 검색해 선택해 주세요.'
    return
  }
  busLoading.value = true
  busError.value = ''
  busSearched.value = false
  try {
    const date = trip.value.start || dateKey(new Date())
    const params = new URLSearchParams({
      type: busType.value,
      originId: busOriginId.value,
      destinationId: busDestId.value,
      date,
    })
    if (busTime.value && busMode.value) {
      params.set('time', busTime.value)
      params.set('mode', busMode.value)
    }
    const list = await auth.request('/transport/buses?' + params)
    busResults.value = Array.isArray(list) ? list : []
    busSearched.value = true
  } catch (cause) {
    busResults.value = []
    busSearched.value = true
    busError.value = formatBusError(cause)
  } finally {
    busLoading.value = false
  }
}

function syncRegionToKtxDestination() {
  const ktx = ensureKtxState()
  const targetRegion = ktxStationRegion(ktx.destination)
  if (targetRegion) trip.value.region = targetRegion
}

function extractDatePart(dateTimeStr = '') {
  const match = String(dateTimeStr || '').match(/^(\d{4}-\d{2}-\d{2})/)
  return match ? match[1] : ''
}

function formatKtxClock(dateTimeStr = '') {
  const raw = String(dateTimeStr || '')
  const match = raw.match(/(\d{2}:\d{2})/)
  return match ? match[1] : raw
}

async function searchKtxTimetable() {
  clearTimeout(autoAdvanceTimer)
  const ktx = ensureKtxState()
  if (ktxLoading.value) return
  if (ktx.origin === ktx.destination) {
    ktxError.value = '출발역과 도착역은 서로 다르게 선택해 주세요.'
    return
  }
  const date = ktx.date || trip.value.start || dateKey(new Date())
  const time = ktx.time || '11:00'
  ktx.date = date
  ktx.time = time
  ktxLoading.value = true
  ktxError.value = ''
  ktxSearched.value = false
  try {
    const params = new URLSearchParams({
      origin: ktx.origin,
      destination: ktx.destination,
      date,
      time,
      mode: ktx.mode || 'ARRIVE_BY',
    })
    const data = await (auth.member
      ? auth.request('/transport/ktx?' + params)
      : api('/transport/ktx?' + params))
    const list = Array.isArray(data) ? data.slice(0, 10) : []
    ktxResults.value = list
    ktxSearched.value = true
    if (list.length) {
      selectKtxTrain(list[0])
    } else {
      ktx.trainNumber = ''
      ktx.departureAt = ''
      ktx.recommendedArrivalDate = ''
    }
  } catch (cause) {
    ktxResults.value = []
    ktxSearched.value = true
    ktx.recommendedArrivalDate = ''
    ktxError.value = cause?.status === 401
      ? '로그인 후 KTX 시간표를 조회할 수 있어요.'
      : (cause.message || 'KTX 시간표를 불러오지 못했어요.')
  } finally {
    ktxLoading.value = false
  }
}

const ktxRegionMismatch = computed(() => {
  const ktx = trip.value.ktx
  if (!ktx?.enabled || !trip.value.region) return false
  return ktxStationRegion(ktx.destination) !== trip.value.region
})

const transitRecommendation = computed(() =>
  recommendTransit(
    trip.value.departureRegion || '',
    trip.value.region || '',
    trip.value.companion,
    trip.value.people,
  ),
)

const transitModeLabel = computed(() => {
  if (trip.value.transitMode === 'KTX') return 'KTX'
  if (trip.value.transitMode === 'BUS') return '고속·시외버스'
  if (trip.value.transitMode === 'AIR') return '비행기'
  return ''
})

watch(transitRecommendation, rec => {
  if (!rec) return
  if (rec.primaryMode === 'AIR') {
    if (!trip.value.ktx?.enabled && !trip.value.busSelection) {
      transitToolTab.value = 'flight'
    }
  } else if (rec.primaryMode === 'KTX') {
    if (!trip.value.flightSelection && !trip.value.busSelection) {
      transitToolTab.value = 'ktx'
    }
  }
}, { immediate: true })

function selectDepartureRegion(origin) {
  clearTimeout(autoAdvanceTimer)
  trip.value.departureRegion = origin
  if (origin && trip.value.region && stepMeta[activeStep.value]?.id === 'region') {
    validationPopup.value = ''
    advanceAfterSelection('region')
  }
  const rec = recommendTransit(origin, trip.value.region || '', trip.value.companion, trip.value.people)
  if (!rec) return
  if (rec.ktxRoute) {
    const ktx = ensureKtxState()
    ktx.origin = rec.ktxRoute.origin
    ktx.destination = rec.ktxRoute.destination
  }
}

function applyRecommendedTransit(option) {
  clearTimeout(autoAdvanceTimer)
  trip.value.transport = option.transport
  trip.value.transitMode = option.mode
  const ktx = ensureKtxState()
  if (option.mode === 'KTX' && transitRecommendation.value?.ktxRoute) {
    trip.value.busSelection = null
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    ktx.origin = transitRecommendation.value.ktxRoute.origin
    ktx.destination = transitRecommendation.value.ktxRoute.destination
    if (!ktx.date) ktx.date = trip.value.start || dateKey(new Date())
    ktx.enabled = true
    transitToolTab.value = 'ktx'
    return
  }
  ktx.enabled = false
  if (option.mode === 'BUS' && option.transport === '대중교통') {
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    transitToolTab.value = 'bus'
    return
  }
  if (option.mode === 'AIR' && option.transport === '대중교통') {
    trip.value.busSelection = null
    selectedBusMeta.value = null
    transitToolTab.value = 'flight'
    return
  }
  advanceAfterSelection('transport')
}

function stepValueSummary(id) {
  if (id === 'region') {
    if (trip.value.departureRegion && trip.value.region) return `${trip.value.departureRegion} → ${trip.value.region}`
    return trip.value.region || trip.value.departureRegion || '미선택'
  }
  if (id === 'date') return trip.value.start && trip.value.end ? `${durationLabel(trip.value.days)}` : trip.value.start ? '종료일 선택 중' : '날짜 미정'
  if (id === 'companion') return `${trip.value.companion} · ${trip.value.people}명`
  if (id === 'transport') {
    const ktx = trip.value.ktx
    const prefix = trip.value.departureRegion ? `${trip.value.departureRegion} 출발 · ` : ''
    if (ktx?.enabled) {
      return `${prefix}KTX(${ktxStationLabel(ktx.origin)}→${ktxStationLabel(ktx.destination)})`
    }
    if (trip.value.flightSelection) {
      return `${prefix}비행기(${airportLabel(trip.value.flightSelection.origin)}→${airportLabel(trip.value.flightSelection.destination)})`
    }
    if (transitModeLabel.value) {
      return `${prefix}${trip.value.transport} (${transitModeLabel.value})`
    }
    return `${prefix}${trip.value.transport}`
  }
  if (id === 'budget') return trip.value.budget === null ? '미정' : money(trip.value.budget)
  if (id === 'requests') return trip.value.tags.length ? `${trip.value.tags[0]}${trip.value.tags.length > 1 ? ` +${trip.value.tags.length - 1}` : ''}` : '선택 없음'
  return '준비 완료'
}

function isStepDone(index) {
  const id = stepMeta[index].id
  if (id === 'region') return Boolean(trip.value.departureRegion && trip.value.region)
  if (id === 'date') return Boolean(trip.value.start && trip.value.end)
  return index < activeStep.value
}

function validateRegionStep() {
  if (!trip.value.departureRegion && !trip.value.region) {
    validationPopup.value = '출발 지역과 목적지를 모두 선택해 주세요.'
    return false
  }
  if (!trip.value.departureRegion) {
    validationPopup.value = '출발 지역을 선택해 주세요.'
    return false
  }
  if (!trip.value.region) {
    validationPopup.value = '목적지를 선택해 주세요.'
    return false
  }
  validationPopup.value = ''
  return true
}

function clearGachaTimers() {
  clearTimeout(rouletteTimer)
  clearTimeout(gachaHoldTimer)
  rouletteTimer = null
  gachaHoldTimer = null
}

function goStep(index) {
  const target = Math.max(0, Math.min(stepMeta.length - 1, index))
  if (activeStep.value === 0 && target > 0 && !validateRegionStep()) {
    return
  }
  clearTimeout(autoAdvanceTimer)
  clearGachaTimers()
  gachaOpen.value = false
  gachaPhase.value = 'idle'
  isSpinningRoulette.value = false
  activeStep.value = target
}

function stepBy(delta) {
  goStep(activeStep.value + delta)
}

function advanceAfterSelection(step, delayMs = 850) {
  if (stepMeta[activeStep.value].id !== step) return
  clearTimeout(autoAdvanceTimer)
  autoAdvanceTimer = setTimeout(async () => {
    autoAdvanceTimer = null
    stepBy(1)
    await nextTick()
    deck.value?.querySelector('.route-step-pane[aria-hidden="false"] h2')?.focus({ preventScroll: true })
  }, delayMs)
}

function selectRegion(region) {
  if (!region || isSpinningRoulette.value) return
  error.value = ''
  trip.value.region = region
  if (trip.value.departureRegion) {
    validationPopup.value = ''
    advanceAfterSelection('region')
  }
}

function finishGachaAndAdvance() {
  clearGachaTimers()
  clearTimeout(autoAdvanceTimer)
  gachaOpen.value = false
  gachaPhase.value = 'idle'
  isSpinningRoulette.value = false
  if (stepMeta[activeStep.value].id === 'region') {
    if (!validateRegionStep()) return
    stepBy(1)
    nextTick().then(() => {
      deck.value?.querySelector('.route-step-pane[aria-hidden="false"] h2')?.focus({ preventScroll: true })
    })
  }
}

function spinRoulette() {
  if (isSpinningRoulette.value) return
  clearGachaTimers()
  clearTimeout(autoAdvanceTimer)
  isSpinningRoulette.value = true
  gachaOpen.value = true
  gachaPhase.value = 'spinning'
  error.value = ''

  const pool = [...regions]
  const finalRegion = pool[Math.floor(Math.random() * pool.length)]
  const delays = [60, 65, 70, 80, 90, 105, 125, 145, 175, 210, 250]
  let tick = 0
  let lastPick = ''

  const runTick = () => {
    if (tick < delays.length) {
      let candidate = pool[Math.floor(Math.random() * pool.length)]
      if (candidate === lastPick && pool.length > 1) {
        candidate = pool[(pool.indexOf(candidate) + 1) % pool.length]
      }
      lastPick = candidate
      gachaRegion.value = candidate
      trip.value.region = candidate
      if (!featuredRegions.includes(candidate)) showAll.value = true
      const wait = delays[tick++]
      rouletteTimer = setTimeout(runTick, wait)
    } else {
      rouletteTimer = null
      gachaRegion.value = finalRegion
      trip.value.region = finalRegion
      if (!featuredRegions.includes(finalRegion)) showAll.value = true
      gachaPhase.value = 'revealed'
      isSpinningRoulette.value = false
      gachaHoldTimer = setTimeout(() => {
        finishGachaAndAdvance()
      }, 1550)
    }
  }

  runTick()
}

function dateMode(value) {
  clearTimeout(autoAdvanceTimer)
  error.value = ''
  trip.value.dateMode = value
  trip.value.start = ''
  trip.value.end = ''
  trip.value.days = 1
  if (value === '미정') advanceAfterSelection('date')
}

function clearDates() {
  clearTimeout(autoAdvanceTimer)
  error.value = ''
  trip.value.dateMode = '직접 선택'
  trip.value.start = ''
  trip.value.end = ''
  trip.value.days = 1
}

function selectDay(day) {
  const current = trip.value
  error.value = ''
  current.dateMode = '직접 선택'

  if (!current.start || current.end || day < current.start) {
    current.start = day
    current.end = ''
    current.days = 1
    return
  }

  let days = 1
  while (days <= 30 && plusDays(current.start, days - 1) !== day) days++
  if (days > 7) {
    error.value = 'AI 일정은 최대 7일까지 선택할 수 있어요. 7일 이내의 종료일을 골라 주세요.'
    return
  }
  current.end = day
  current.days = days
  advanceAfterSelection('date')
}

function changeCompanion(value) {
  trip.value.companion = value
  trip.value.people = value === '나 홀로' ? 1 : Math.max(2, trip.value.people)
  advanceAfterSelection('companion')
}

function changePeople(amount) {
  clearTimeout(autoAdvanceTimer)
  trip.value.people = Math.min(30, Math.max(1, trip.value.people + amount))
  if (trip.value.people > 1 && trip.value.companion === '나 홀로') trip.value.companion = '아직 미정'
}

function selectTransport(name) {
  clearTimeout(autoAdvanceTimer)
  trip.value.transport = name
  if (name === 'AI 추천') {
    const best = profileTransitOptions.value.find(item => item.recommended) || profileTransitOptions.value[0]
    trip.value.transitMode = best?.mode || ''
    const ktx = ensureKtxState()
    ktx.enabled = false
    if (auth.member && trip.value.region && !recData.value && !recLoading.value) {
      searchTransportRecommendations()
    }
    return
  }
  if (name !== '대중교통') {
    trip.value.transitMode = ''
    trip.value.busSelection = null
    trip.value.flightSelection = null
    selectedFlightMeta.value = null
    const ktx = ensureKtxState()
    ktx.enabled = false
    advanceAfterSelection('transport')
    return
  }
  if (trip.value.transitMode === 'BUS') trip.value.transitMode = ''
  if (!trip.value.ktx?.enabled && !trip.value.flightSelection) {
    advanceAfterSelection('transport')
  }
}

function selectBudget(amount) {
  trip.value.budget = amount
  advanceAfterSelection('budget')
}

function toggleTag(tag) {
  clearTimeout(autoAdvanceTimer)
  const tags = trip.value.tags
  trip.value.tags = tags.includes(tag) ? tags.filter(item => item !== tag) : [...tags, tag]
}

function generate() {
  error.value = ''
  if (!validateRegionStep()) {
    jumpTo('region')
    return
  }
  if (!trip.value.start || !trip.value.end) {
    trip.value.dateMode = '직접 선택'
    error.value = '달력에서 출발일과 종료일을 모두 선택해 주세요.'
    jumpTo('date')
    return
  }
  if (trip.value.days > 7) {
    error.value = 'AI 일정은 최대 7일까지 생성할 수 있어요.'
    jumpTo('date')
    return
  }
  emit('generate')
}

function jumpTo(section) {
  const index = stepMeta.findIndex(step => step.id === section)
  if (index >= 0) goStep(index)
}

defineExpose({ jumpTo })

onBeforeUnmount(() => {
  clearTimeout(autoAdvanceTimer)
  clearGachaTimers()
})
</script>

<template>
  <div class="wiz-shell">
    <div class="wiz-body">
      <!-- Left Step Rail -->
      <aside class="wiz-rail" aria-label="플래너 마법사 단계">
        <div class="wiz-rail-head">
          <span class="os-kicker">PLANNER WIZARD</span>
          <div class="wiz-rail-prog">
            <div class="os-progress" aria-hidden="true">
              <span :style="{ width: wizardProgress + '%' }"></span>
            </div>
            <span class="os-mono os-meta">{{ activeStep + 1 }}/{{ stepMeta.length }}</span>
          </div>
        </div>

        <ol class="os-nav wiz-steps">
          <li v-for="(step, index) in stepMeta" :key="step.id">
            <button
              type="button"
              class="os-nav__item wiz-step-btn"
              :class="{ 'is-active': activeStep === index, 'is-done': isStepDone(index) && activeStep !== index }"
              :aria-current="activeStep === index ? 'step' : undefined"
              @click="goStep(index)"
            >
              <span class="wiz-step-num os-mono">
                <OsIcon v-if="isStepDone(index) && activeStep !== index" name="check" :size="12" />
                <template v-else>0{{ index + 1 }}</template>
              </span>
              <span class="wiz-step-copy">
                <strong>{{ step.label }}</strong>
                <small>{{ stepValueSummary(step.id) }}</small>
              </span>
            </button>
          </li>
        </ol>
      </aside>

      <!-- Center Step Pane -->
      <div ref="deck" class="wiz-main">
        <p v-if="error" class="os-alert wiz-alert" role="alert">
          <OsIcon name="info" :size="15" />
          <span>{{ error }}</span>
        </p>

        <!-- STEP 1: 지역 -->
        <section
          class="route-step-pane"
          :id="uid + '-region'"
          :hidden="activeStep !== 0"
          :aria-hidden="activeStep !== 0"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 01 · DESTINATION</span>
              <h2 tabindex="-1">어디로 갈까요?</h2>
            </div>
            <div class="wiz-head-tools">
              <div class="wiz-seg" role="group" aria-label="목적지 선택 방식">
                <button type="button" class="os-chip" :aria-pressed="mode === 'cards'" @click="mode = 'cards'">지역 카드</button>
                <button type="button" class="os-chip" :aria-pressed="mode === 'map'" @click="mode = 'map'">지도에서 선택</button>
              </div>
              <button
                type="button"
                class="os-btn os-btn--sm"
                :class="{ 'is-spinning': isSpinningRoulette }"
                @click="spinRoulette"
              >
                <OsIcon name="sparkle" :size="13" />
                랜덤 뽑기
              </button>
              <button type="button" class="os-btn os-btn--sm" @click="selectRegion(profile.recommended[0])">AI에게 추천받기</button>
            </div>
          </header>

          <div class="wiz-pane-body">
            <!-- Step 1 Departure Region Selector (Dropdown Only) -->
            <div class="os-well wiz-dep-bar">
              <div class="wiz-dep-bar__left">
                <span class="os-badge os-badge--blue">출발 지역</span>
                <select
                  class="os-select wiz-dep-select"
                  aria-label="출발 지역 선택"
                  :value="trip.departureRegion || ''"
                  @change="selectDepartureRegion($event.target.value)"
                >
                  <option value="">지역 선택</option>
                  <option v-for="reg in regions" :key="'s1-dep-' + reg" :value="reg">{{ reg }}</option>
                </select>
              </div>
            </div>

            <div v-if="mode === 'cards'" class="wiz-region-grid" :class="{ 'is-expanded': showAll }">
              <button
                v-for="region in regionCards"
                :key="region"
                type="button"
                class="wiz-tile wiz-region-tile"
                :aria-pressed="trip.region === region"
                @click="selectRegion(region)"
              >
                <div class="wiz-region-top">
                  <span class="os-badge os-badge--blue">{{ regionLandmark(region).group }}</span>
                  <span v-if="trip.region === region && departureBadge" class="os-badge os-badge--lime os-mono">{{ departureBadge }}</span>
                  <span v-else-if="profile.recommended.includes(region)" class="os-badge os-badge--lime">추천</span>
                </div>
                <div class="wiz-region-thumb">
                  <CollectionFigurine :id="regionLandmark(region).id" class="wiz-region-fig" />
                </div>
                <div class="wiz-tile-meta">
                  <strong>{{ region }}</strong>
                  <small class="wiz-region-landmark">→ {{ regionLandmark(region).name }}</small>
                </div>
                <span v-if="trip.region === region" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>

            <div v-else class="wiz-atlas-shell">
              <div class="wiz-atlas-board">
                <div class="wiz-atlas-canvas">
                  <svg class="wiz-atlas-svg" viewBox="148 0 278 352" role="img" aria-label="대한민국 지역 선택 지도">
                    <defs>
                      <linearGradient :id="`${mapSvgId}-land`" x1="15%" y1="0%" x2="85%" y2="100%">
                        <stop offset="0%" stop-color="#ffffff" />
                        <stop offset="52%" stop-color="#eef8ff" />
                        <stop offset="100%" stop-color="#dcf1ff" />
                      </linearGradient>
                      <linearGradient :id="`${mapSvgId}-rec`" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stop-color="#f5ffd1" />
                        <stop offset="100%" stop-color="#d2f7ec" />
                      </linearGradient>
                      <linearGradient :id="`${mapSvgId}-hover`" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stop-color="#c9eeff" />
                        <stop offset="100%" stop-color="#9cc9ff" />
                      </linearGradient>
                      <linearGradient :id="`${mapSvgId}-sel`" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stop-color="#60c5ff" />
                        <stop offset="100%" stop-color="#3b82f6" />
                      </linearGradient>
                      <linearGradient :id="`${mapSvgId}-sweep`" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stop-color="#ffffff" stop-opacity="0" />
                        <stop offset="30%" stop-color="#9be7ff" stop-opacity="0.42" />
                        <stop offset="55%" stop-color="#ffffff" stop-opacity="0.72" />
                        <stop offset="78%" stop-color="#eeff9c" stop-opacity="0.42" />
                        <stop offset="100%" stop-color="#ffffff" stop-opacity="0" />
                      </linearGradient>
                      <clipPath :id="`${mapSvgId}-clip`">
                        <path v-for="area in plannerMapRegions" :key="'clip-' + area.id" :d="area.d" />
                      </clipPath>
                      <filter :id="`${mapSvgId}-shadow`" x="-8%" y="-8%" width="118%" height="118%">
                        <feDropShadow dx="0" dy="2" stdDeviation="1.6" flood-color="#1d4ed8" flood-opacity="0.16" />
                      </filter>
                    </defs>

                    <g pointer-events="none" :filter="`url(#${mapSvgId}-shadow)`">
                      <path
                        v-for="area in plannerMapRegions"
                        :key="'rim-' + area.id"
                        :d="area.d"
                        fill="#d9efff"
                        stroke="#2f69e4"
                        stroke-width="2.1"
                        stroke-linejoin="round"
                        stroke-linecap="round"
                      />
                    </g>

                    <g>
                      <path
                        v-for="area in plannerMapRegions"
                        :key="area.id"
                        :d="area.d"
                        class="wiz-atlas-region"
                        :fill="mapAreaFill(area.id)"
                        :stroke="mapAreaStroke(area.id)"
                        :stroke-width="
                          trip.region === area.id || hoveredMapRegion === area.id
                            ? 1.7
                            : plannerMapMetro.has(area.id)
                              ? 1.0
                              : 1.15
                        "
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        @mouseenter="hoveredMapRegion = area.id"
                        @mouseleave="hoveredMapRegion = ''"
                        @click="selectRegion(area.id)"
                      />
                    </g>

                    <g pointer-events="none" :clip-path="`url(#${mapSvgId}-clip)`">
                      <rect
                        class="wiz-atlas-sweep"
                        x="148"
                        y="-140"
                        width="278"
                        height="140"
                        :fill="`url(#${mapSvgId}-sweep)`"
                      />
                    </g>
                  </svg>

                  <button
                    v-for="region in regions"
                    :key="region"
                    type="button"
                    class="wiz-map-pin"
                    :class="{
                      'is-hovered': hoveredMapRegion === region,
                      'is-recommended': profile.recommended.includes(region),
                    }"
                    :style="{
                      left: ((plannerMapAnchors[region][0] - 148) / 2.78) + '%',
                      top: (plannerMapAnchors[region][1] / 3.52) + '%',
                    }"
                    :aria-pressed="trip.region === region"
                    @mouseenter="hoveredMapRegion = region"
                    @mouseleave="hoveredMapRegion = ''"
                    @click="selectRegion(region)"
                  >{{ region }}</button>
                </div>
              </div>

              <aside class="wiz-atlas-preview" aria-label="선택 지역 미리보기">
                <div class="wiz-atlas-preview__head">
                  <span class="os-badge os-badge--blue">{{ regionLandmark(activeMapPreviewRegion).group }}</span>
                  <span v-if="profile.recommended.includes(activeMapPreviewRegion)" class="os-badge os-badge--lime">취향 추천</span>
                </div>
                <div class="wiz-atlas-preview__fig">
                  <CollectionFigurine :id="regionLandmark(activeMapPreviewRegion).id" class="wiz-atlas-fig" />
                </div>
                <strong class="wiz-atlas-preview__name">{{ activeMapPreviewRegion }}</strong>
                <p class="wiz-atlas-preview__landmark os-meta">대표 명소 · {{ regionLandmark(activeMapPreviewRegion).name }}</p>
                <div class="wiz-atlas-legend">
                  <span><i class="wiz-dot wiz-dot--rec" />취향 추천 지역</span>
                  <span><i class="wiz-dot wiz-dot--sel" />선택된 지역</span>
                </div>
                <button
                  type="button"
                  class="os-btn os-btn--primary os-btn--sm os-btn--block"
                  @click="selectRegion(activeMapPreviewRegion)"
                >
                  {{ activeMapPreviewRegion }}(으)로 선택하기 →
                </button>
              </aside>
            </div>

            <div class="wiz-subbar">
              <button v-if="mode === 'cards'" type="button" class="os-btn os-btn--sm" @click="showAll = !showAll">
                {{ showAll ? '추천 지역만 보기' : '전국 지역 보기' }}
              </button>
              <span v-if="trip.region" class="os-badge os-badge--blue" role="status">
                <OsIcon name="pin" :size="12" />
                {{ trip.region }} 선택됨
              </span>
            </div>
          </div>
        </section>

        <!-- STEP 2: 날짜 -->
        <section
          class="route-step-pane"
          :id="uid + '-date'"
          :hidden="activeStep !== 1"
          :aria-hidden="activeStep !== 1"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 02 · SCHEDULE</span>
              <h2 tabindex="-1">언제 떠날까요?</h2>
            </div>
            <div class="wiz-chip-row">
              <button v-if="trip.dateMode === '미정'" type="button" class="os-btn os-btn--sm os-btn--primary" @click="dateMode('직접 선택')">
                달력 열기
              </button>
              <template v-else>
                <button v-if="trip.start" type="button" class="os-btn os-btn--sm os-btn--ghost" @click="clearDates">
                  다시 선택
                </button>
                <button type="button" class="os-chip" @click="dateMode('미정')">날짜 미정으로 두기</button>
              </template>
            </div>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <div v-if="trip.dateMode !== '미정'" class="wiz-cal-wrap wiz-cal-wrap--full">
              <TravelCalendar
                :start="trip.start"
                :end="trip.end"
                range
                large
                @select="selectDay"
              />
            </div>
            <div v-else class="os-well wiz-date-undecided">
              <p class="os-meta">날짜가 미정으로 설정되어 있어요. 달력에서 날짜를 고르려면 오른쪽 위의 “달력 열기”를 눌러 주세요.</p>
            </div>
          </div>
        </section>

        <!-- STEP 3: 동행 -->
        <section
          class="route-step-pane"
          :id="uid + '-companion'"
          :hidden="activeStep !== 2"
          :aria-hidden="activeStep !== 2"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 03 · COMPANION</span>
              <h2 tabindex="-1">누구와 함께하나요?</h2>
            </div>
            <div class="wiz-people-box">
              <span class="os-meta">여행 인원</span>
              <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="인원 줄이기" :disabled="trip.people <= 1" @click="changePeople(-1)">−</button>
              <strong class="os-mono" aria-live="polite">{{ trip.people }}명</strong>
              <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="인원 늘리기" :disabled="trip.people >= 30" @click="changePeople(1)">+</button>
            </div>
          </header>

          <div class="wiz-pane-body">
            <div class="wiz-option-grid wiz-option-grid--retro">
              <button
                v-for="companion in questions[0].options"
                :key="companion"
                type="button"
                class="wiz-tile wiz-tile--retro"
                :aria-pressed="trip.companion === companion"
                @click="changeCompanion(companion)"
              >
                <QuizPixelIcon :symbol="companionIcons[companion] || '✦'" :size="38" />
                <strong>{{ companion }}</strong>
                <span v-if="trip.companion === companion" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>
          </div>
        </section>

        <!-- STEP 4: 이동 -->
        <section
          class="route-step-pane"
          :id="uid + '-transport'"
          :hidden="activeStep !== 3"
          :aria-hidden="activeStep !== 3"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 04 · TRANSIT</span>
              <h2 tabindex="-1">어떻게 이동할까요?</h2>
            </div>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <!-- 1) 사용자 사는 지역(출발지) 먼저 선택 -->
            <fieldset class="os-group wiz-origin-group">
              <legend>출발하는 지역 (사는 곳) · 먼저 선택하면 AI가 맞춤 교통편을 추천해요</legend>
              <div class="wiz-origin-head">
                <span class="os-meta">
                  {{ trip.departureRegion ? `${trip.departureRegion} 출발 → ${trip.region || '목적지 선택 전'}` : '사는 지역을 선택해 주세요' }}
                </span>
                <button
                  v-if="trip.departureRegion"
                  type="button"
                  class="os-btn os-btn--ghost os-btn--sm"
                  @click="trip.departureRegion = ''; trip.transitMode = ''"
                >
                  초기화
                </button>
              </div>
              <div class="wiz-origin-chips" role="group" aria-label="출발 지역 선택">
                <button
                  v-for="reg in regions"
                  :key="'dep-' + reg"
                  type="button"
                  class="os-chip wiz-origin-chip"
                  :aria-pressed="trip.departureRegion === reg"
                  @click="selectDepartureRegion(reg)"
                >
                  {{ reg }}
                </button>
              </div>
            </fieldset>

            <!-- 2) 출발지 → 목적지 맞춤 AI 교통편 추천 (KTX / 버스) -->
            <div v-if="transitRecommendation && trip.transport !== 'AI 추천'" class="os-well wiz-ai-transit" role="region" aria-label="AI 맞춤 교통편 추천">
              <div class="wiz-ai-transit__head">
                <span class="os-badge os-badge--lime">{{ transitRecommendation.badge }}</span>
                <span class="os-badge os-badge--blue os-mono">{{ transitRecommendation.eta }}</span>
              </div>
              <strong class="wiz-ai-transit__title">{{ transitRecommendation.title }}</strong>
              <p class="wiz-ai-transit__reason">{{ transitRecommendation.reason }}</p>
              <p v-if="transitRecommendation.extraTip" class="os-meta">{{ transitRecommendation.extraTip }}</p>
              <div class="wiz-ai-transit__options">
                <button
                  v-for="opt in transitRecommendation.options"
                  :key="opt.label"
                  type="button"
                  class="wiz-ai-opt"
                  :class="{
                    'is-recommended': opt.recommended,
                    'is-selected': trip.transitMode === opt.mode && trip.transport === opt.transport,
                  }"
                  @click="applyRecommendedTransit(opt)"
                >
                  <span class="wiz-ai-opt__icon" aria-hidden="true">{{ opt.icon }}</span>
                  <span class="wiz-ai-opt__copy">
                    <strong>{{ opt.label }}</strong>
                    <small>{{ opt.eta }}</small>
                  </span>
                  <span v-if="opt.recommended" class="os-badge os-badge--lime">추천</span>
                </button>
              </div>
              <div class="wiz-ai-booking-bar">
                <a
                  v-if="transitRecommendation.primaryMode === 'AIR' || transitRecommendation.options.some(o => o.mode === 'AIR')"
                  class="os-btn os-btn--lime os-btn--sm wiz-book-link"
                  href="https://flight.naver.com/"
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  ✈️ 항공권 예매 바로가기 ↗
                </a>
                <a
                  v-if="transitRecommendation.primaryMode === 'KTX' || transitRecommendation.options.some(o => o.mode === 'KTX')"
                  class="os-btn os-btn--lime os-btn--sm wiz-book-link"
                  href="https://www.letskorail.com/"
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  🎫 KTX 예매 바로가기 (레츠코레일) ↗
                </a>
                <a
                  v-if="transitRecommendation.primaryMode === 'BUS' || transitRecommendation.options.some(o => o.mode === 'BUS')"
                  class="os-btn os-btn--sm wiz-book-link"
                  href="https://www.kobus.co.kr/"
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  🚌 고속버스 예매 바로가기 ↗
                </a>
              </div>
            </div>

            <div class="wiz-option-grid wiz-option-grid--retro">
              <button
                v-for="([name, symbol]) in transports"
                :key="name"
                type="button"
                class="wiz-tile wiz-tile--retro"
                :aria-pressed="trip.transport === name"
                @click="selectTransport(name)"
              >
                <QuizPixelIcon :symbol="symbol" :size="38" />
                <strong>{{ name }}</strong>
                <span v-if="trip.transport === name" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>

            <!-- AI Personality-Based Transport Recommendation (When AI 추천 is selected) -->
            <fieldset v-if="activeStep === 3 && trip.transport === 'AI 추천'" class="os-group wiz-ai-pick-group" aria-label="성향 기반 AI 교통편 추천">
              <legend>AI 성향 기반 추천 교통편</legend>

              <div class="os-well wiz-ai-pick-head">
                <div class="wiz-ai-pick-badges">
                  <span class="os-badge os-badge--lime">여행 성향 · {{ profile.name }}</span>
                  <span class="os-badge os-badge--blue">{{ profileTransitStyle.badge }}</span>
                  <span v-if="trip.departureRegion && trip.region" class="os-badge os-mono">
                    {{ trip.departureRegion }} → {{ trip.region }}
                  </span>
                </div>
                <strong class="wiz-ai-pick-title">{{ profileTransitStyle.headline }}</strong>
                <p class="wiz-ai-pick-reason">{{ profileTransitStyle.reason }}</p>
                <div v-if="profile.tags?.length" class="wiz-ai-pick-tags">
                  <span v-for="tag in profile.tags.slice(0, 4)" :key="tag" class="os-meta">#{{ tag }}</span>
                </div>
              </div>

              <div class="wiz-ai-transit__options">
                <button
                  v-for="opt in profileTransitOptions"
                  :key="opt.id"
                  type="button"
                  class="wiz-ai-opt"
                  :class="{
                    'is-recommended': opt.recommended,
                    'is-selected': trip.transitMode === opt.mode,
                  }"
                  @click="applyProfileTransitOption(opt)"
                >
                  <span class="wiz-ai-opt__icon" aria-hidden="true">{{ opt.icon }}</span>
                  <span class="wiz-ai-opt__copy">
                    <strong>{{ opt.label }}</strong>
                    <small>{{ opt.eta }} · {{ opt.reason }}</small>
                  </span>
                  <span v-if="opt.recommended" class="os-badge os-badge--lime">AI 1순위</span>
                </button>
              </div>

              <div class="wiz-ktx-form wiz-ai-live-box">
                <div class="wiz-ktx-time-grid">
                  <label class="os-field">
                    <span>기준 시각</span>
                    <input v-model="recTime" class="os-input os-mono" type="time" aria-label="AI 추천 기준 시각">
                  </label>
                  <div class="os-field">
                    <span>시각 기준</span>
                    <div class="wiz-ktx-mode" role="group" aria-label="AI 추천 시각 기준">
                      <button type="button" class="os-chip" :aria-pressed="recMode === 'DEPART_AFTER'" @click="recMode = 'DEPART_AFTER'">이후 출발</button>
                      <button type="button" class="os-chip" :aria-pressed="recMode === 'ARRIVE_BY'" @click="recMode = 'ARRIVE_BY'">까지 도착</button>
                    </div>
                  </div>
                </div>

                <div class="wiz-ktx-search-bar">
                  <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="recLoading" @click="searchTransportRecommendations">
                    <OsIcon name="sparkle" :size="13" />
                    <span>{{ recLoading ? '성향 맞춤 교통편 분석 중…' : '실시간 AI 추천 교통편 조회' }}</span>
                  </button>
                  <span v-if="trip.busSelection" class="os-badge os-badge--lime">버스 편 일정 적용됨</span>
                  <span v-else-if="trip.flightSelection" class="os-badge os-badge--lime">비행기 편 일정 적용됨</span>
                  <span v-else-if="trip.ktx?.enabled" class="os-badge os-badge--lime">KTX 편 일정 적용됨</span>
                  <span v-else class="os-meta">그대로 진행해도 성향·출발지에 맞춰 AI가 최적 교통편을 자동 반영해요.</span>
                </div>

                <p v-if="recError" class="os-alert" role="alert">{{ recError }}</p>

                <div v-if="recData" class="wiz-ktx-results">
                  <p v-if="recData.summary" class="os-alert os-alert--info">{{ recData.summary }}</p>
                  <div v-if="Array.isArray(recData.sources) && recData.sources.length" class="wiz-rec-sources">
                    <span
                      v-for="src in recData.sources"
                      :key="src.mode || src.source"
                      class="os-badge os-mono"
                    >
                      {{ src.mode || src.source }}: {{ recSourceStatusLabels[src.status] || src.status }}
                    </span>
                  </div>
                  <p v-if="!recData.options?.length" class="os-meta">조건에 맞는 실시간 추천 교통편이 없어요. 날짜나 시각을 바꿔 다시 조회해 보세요.</p>
                  <ul v-else class="wiz-ktx-list" aria-label="AI 추천 교통편 목록">
                    <li
                      v-for="(opt, idx) in recData.options.slice(0, 8)"
                      :key="idx"
                      class="wiz-ktx-row"
                      :class="{ 'is-recommended': selectedRecIndex === idx || (selectedRecIndex < 0 && idx === 0) }"
                    >
                      <div class="wiz-rec-main">
                        <div class="wiz-ktx-train">
                          <span v-for="tag in (opt.tags || [])" :key="tag" class="os-badge os-badge--lime">
                            {{ recTagLabels[tag] || tag }}
                          </span>
                          <span v-if="opt.reference" class="os-badge os-badge--sun">참고 배차 (내일 기준 · 적용 불가)</span>
                          <strong class="os-mono">{{ opt.mode || opt.label || '대중교통' }}</strong>
                        </div>
                        <div class="wiz-ktx-times os-mono">
                          <span>{{ formatKtxClock(opt.leaveAt || opt.departureAt) }}</span>
                          <span class="wiz-ktx-arrow" aria-hidden="true">→</span>
                          <span>{{ formatKtxClock(opt.reachAt || opt.arrivalAt) }}</span>
                          <span v-if="opt.totalMinutes != null" class="os-meta">({{ opt.totalMinutes }}분)</span>
                        </div>
                        <small v-if="opt.departureAt && opt.arrivalAt && (opt.leaveAt || opt.reachAt)" class="os-meta os-mono">
                          본선 {{ formatKtxClock(opt.departureAt) }}→{{ formatKtxClock(opt.arrivalAt) }}
                        </small>
                        <small v-if="opt.access?.cityBus || opt.egress?.cityBus" class="os-meta">
                          <template v-if="opt.access?.cityBus">출발 시내버스 {{ opt.access.cityBus.routeNo || opt.access.cityBus.routeNumber }} </template>
                          <template v-if="opt.egress?.cityBus">도착 시내버스 {{ opt.egress.cityBus.routeNo || opt.egress.cityBus.routeNumber }}</template>
                        </small>
                      </div>
                      <div class="wiz-ktx-fare os-mono">
                        <strong>{{ opt.farePerPerson != null ? money(opt.farePerPerson) : '요금 미제공' }}</strong>
                        <small class="os-meta">1인 예상</small>
                      </div>
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :class="{ 'os-btn--primary': selectedRecIndex === idx }"
                        :disabled="opt.reference || !opt.planSelection"
                        @click="applyRecommendationOption(opt, idx)"
                      >
                        {{ opt.reference ? '참고용' : selectedRecIndex === idx ? '적용됨' : '일정에 적용' }}
                      </button>
                    </li>
                  </ul>
                </div>
              </div>
            </fieldset>

            <!-- Live KTX, Bus & Flight Timetable (Only for 대중교통) -->
            <fieldset v-if="activeStep === 3 && trip.transport === '대중교통'" class="os-group wiz-ktx-group">
              <legend>실시간 KTX · 고속/시외버스 · 비행기 시간표</legend>

              <div class="os-tabs wiz-transit-tabs" role="tablist" aria-label="실시간 교통 조회 도구">
                <button
                  type="button"
                  role="tab"
                  class="os-tab"
                  :class="{ 'is-active': transitToolTab === 'ktx' }"
                  :aria-selected="transitToolTab === 'ktx'"
                  @click="transitToolTab = 'ktx'"
                >
                  KTX 시간표
                </button>
                <button
                  type="button"
                  role="tab"
                  class="os-tab"
                  :class="{ 'is-active': transitToolTab === 'bus' }"
                  :aria-selected="transitToolTab === 'bus'"
                  @click="transitToolTab = 'bus'"
                >
                  고속·시외버스
                </button>
                <button
                  type="button"
                  role="tab"
                  class="os-tab"
                  :class="{ 'is-active': transitToolTab === 'flight' }"
                  :aria-selected="transitToolTab === 'flight'"
                  @click="transitToolTab = 'flight'"
                >
                  비행기
                </button>
              </div>

              <!-- TAB 1: KTX 시간표 조회 (GET /transport/ktx) -->
              <template v-if="transitToolTab === 'ktx'">
                <div class="wiz-ktx-top">
                  <label class="os-check wiz-ktx-toggle">
                    <input
                      type="checkbox"
                      :checked="Boolean(trip.ktx?.enabled)"
                      @change="toggleKtxEnabled($event.target.checked)"
                    >
                    <span>선택한 KTX 열차에 맞춰 첫날 일정 생성하기</span>
                  </label>
                  <span class="os-badge os-badge--blue">전국 주요 KTX 역 지원</span>
                </div>

                <div v-if="ktxRegionMismatch" class="os-alert wiz-ktx-warn" role="status">
                  <span>
                    선택한 여행 지역(<strong>{{ trip.region }}</strong>)과 KTX 도착역(<strong>{{ ktxStationLabel(trip.ktx.destination) }}</strong>)이 달라요.
                  </span>
                  <button type="button" class="os-btn os-btn--sm" @click="syncRegionToKtxDestination">
                    여행 지역을 {{ ktxStationRegion(trip.ktx.destination) }}(으)로 맞추기
                  </button>
                </div>

                <div class="wiz-ktx-form">
                  <div class="wiz-ktx-stations">
                    <label class="os-field">
                      <span>출발역</span>
                      <select
                        class="os-select"
                        aria-label="KTX 출발역"
                        :value="trip.ktx?.origin || 'SEOUL'"
                        @change="setKtxOrigin($event.target.value)"
                      >
                        <option v-for="st in ktxStations" :key="'o-' + st.code" :value="st.code">
                          {{ st.label }} ({{ st.region }})
                        </option>
                      </select>
                    </label>

                    <button
                      type="button"
                      class="os-btn os-btn--sm wiz-ktx-swap"
                      title="출발역·도착역 바꾸기"
                      aria-label="출발역과 도착역 바꾸기"
                      @click="swapKtxStations"
                    >⇄</button>

                    <label class="os-field">
                      <span>도착역</span>
                      <select
                        class="os-select"
                        aria-label="KTX 도착역"
                        :value="trip.ktx?.destination || 'BUSAN'"
                        @change="setKtxDestination($event.target.value)"
                      >
                        <option v-for="st in ktxStations" :key="'d-' + st.code" :value="st.code">
                          {{ st.label }} ({{ st.region }})
                        </option>
                      </select>
                    </label>
                  </div>

                  <div class="wiz-ktx-time-grid">
                    <label class="os-field">
                      <span>열차 출발일</span>
                      <input
                        v-model="trip.ktx.date"
                        class="os-input os-mono"
                        type="date"
                        aria-label="KTX 열차 출발일"
                      >
                    </label>
                    <label class="os-field">
                      <span>기준 시각 (한국 시간)</span>
                      <input
                        v-model="trip.ktx.time"
                        class="os-input os-mono"
                        type="time"
                        aria-label="KTX 기준 시각"
                      >
                    </label>
                    <div class="os-field">
                      <span>시간 기준</span>
                      <div class="wiz-ktx-mode" role="group" aria-label="KTX 시간 기준">
                        <button
                          type="button"
                          class="os-chip"
                          :aria-pressed="trip.ktx?.mode === 'ARRIVE_BY'"
                          @click="trip.ktx.mode = 'ARRIVE_BY'"
                        >이 시간까지 도착</button>
                        <button
                          type="button"
                          class="os-chip"
                          :aria-pressed="trip.ktx?.mode === 'DEPART_AFTER'"
                          @click="trip.ktx.mode = 'DEPART_AFTER'"
                        >이 시간 이후 출발</button>
                      </div>
                    </div>
                  </div>

                  <div class="wiz-ktx-search-bar">
                    <button
                      type="button"
                      class="os-btn os-btn--primary os-btn--sm"
                      :disabled="ktxLoading"
                      @click="searchKtxTimetable"
                    >
                      <OsIcon name="search" :size="13" />
                      <span>{{ ktxLoading ? 'KTX 시간표 조회 중…' : 'KTX 시간표 조회' }}</span>
                    </button>
                    <a
                      class="os-btn os-btn--lime os-btn--sm wiz-book-link"
                      href="https://www.letskorail.com/"
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      🎫 KTX 예매 페이지 바로가기 ↗
                    </a>
                    <span class="os-meta">원하는 열차 편을 클릭해 일정에 적용할 수 있어요.</span>
                  </div>
                </div>

                <p v-if="ktxError" class="os-alert" role="alert">{{ ktxError }}</p>

                <div v-if="ktxSearched && !ktxLoading && !ktxError && !ktxResults.length" class="os-well wiz-ktx-empty" role="status">
                  <p>조건에 맞는 KTX 열차가 없어요. 출발일이나 기준 시각을 바꿔 다시 검색해 주세요.</p>
                  <button type="button" class="os-btn os-btn--sm" @click="searchKtxTimetable">다시 조회</button>
                </div>

                <div v-else-if="ktxResults.length" class="wiz-ktx-results">
                  <ul class="wiz-ktx-list" aria-label="KTX 시간표 목록">
                    <li
                      v-for="(train, idx) in ktxResults"
                      :key="`${train.trainNumber}-${train.departureAt}-${idx}`"
                      class="wiz-ktx-row"
                      :class="{ 'is-recommended': trip.ktx?.trainNumber === String(train.trainNumber) && trip.ktx?.departureAt === train.departureAt }"
                    >
                      <div class="wiz-ktx-train">
                        <span v-if="idx === 0" class="os-badge os-badge--lime">추천편</span>
                        <span class="os-badge os-badge--blue">{{ train.grade }}</span>
                        <strong class="os-mono">{{ train.trainNumber }}</strong>
                      </div>
                      <div class="wiz-ktx-times os-mono">
                        <span>{{ formatKtxClock(train.departureAt) }}</span>
                        <span class="wiz-ktx-arrow" aria-hidden="true">→</span>
                        <span>{{ formatKtxClock(train.arrivalAt) }}</span>
                      </div>
                      <div class="wiz-ktx-fare os-mono">
                        <strong>{{ train.adultFare != null ? money(train.adultFare) : '확인 불가' }}</strong>
                        <small class="os-meta">성인 편도</small>
                      </div>
                      <div class="wiz-ktx-row-actions">
                        <button
                          type="button"
                          class="os-btn os-btn--sm"
                          :class="{ 'os-btn--primary': trip.ktx?.trainNumber === String(train.trainNumber) && trip.ktx?.departureAt === train.departureAt }"
                          @click="selectKtxTrain(train)"
                        >
                          {{ trip.ktx?.trainNumber === String(train.trainNumber) && trip.ktx?.departureAt === train.departureAt ? '선택됨' : '선택' }}
                        </button>
                        <a
                          class="os-btn os-btn--sm wiz-book-mini"
                          href="https://www.letskorail.com/"
                          target="_blank"
                          rel="noopener noreferrer"
                        >
                          예매 ↗
                        </a>
                      </div>
                    </li>
                  </ul>
                </div>
              </template>

              <!-- TAB 2: 고속·시외버스 시간표 (GET /transport/buses/terminals, GET /transport/buses) -->
              <div v-else-if="transitToolTab === 'bus'" class="wiz-ktx-form">
                <div class="wiz-ktx-mode" role="group" aria-label="버스 유형 선택">
                  <button
                    type="button"
                    class="os-chip"
                    :aria-pressed="busType === 'EXPRESS'"
                    @click="switchBusType('EXPRESS')"
                  >고속버스</button>
                  <button
                    type="button"
                    class="os-chip"
                    :aria-pressed="busType === 'INTERCITY'"
                    @click="switchBusType('INTERCITY')"
                  >시외버스</button>
                </div>

                <div class="wiz-ktx-stations">
                  <label class="os-field">
                    <span>출발 터미널</span>
                    <select
                      class="os-select"
                      aria-label="출발 터미널 선택"
                      :value="busOriginId"
                      @change="setBusOrigin($event.target.value)"
                    >
                      <option v-for="t in busOriginOptions" :key="'bo-' + t.id" :value="t.id">
                        {{ t.label }} ({{ t.region }})
                      </option>
                    </select>
                  </label>

                  <button
                    type="button"
                    class="os-btn os-btn--sm wiz-ktx-swap"
                    title="출발·도착 터미널 바꾸기"
                    aria-label="출발 터미널과 도착 터미널 바꾸기"
                    @click="swapBusTerminals"
                  >⇄</button>

                  <label class="os-field">
                    <span>도착 터미널</span>
                    <select
                      class="os-select"
                      aria-label="도착 터미널 선택"
                      :value="busDestId"
                      @change="setBusDestination($event.target.value)"
                    >
                      <option v-for="t in busDestOptions" :key="'bd-' + t.id" :value="t.id">
                        {{ t.label }} ({{ t.region }})
                      </option>
                    </select>
                  </label>
                </div>

                <details class="wiz-details os-panel">
                  <summary>목록에 없는 터미널 직접 검색</summary>
                  <div class="wiz-details-body wiz-bus-terminals">
                    <div class="wiz-bus-term-col">
                      <label class="os-field">
                        <span>출발 터미널명</span>
                        <div class="wiz-bus-search-row">
                          <input v-model="busOriginKeyword" class="os-input" type="search" placeholder="예: 서산" @keydown.enter.prevent="searchBusTerminals('origin')">
                          <button type="button" class="os-btn os-btn--sm" :disabled="busTermLoading || !busOriginKeyword.trim()" @click="searchBusTerminals('origin')">검색</button>
                        </div>
                      </label>
                    </div>
                    <div class="wiz-bus-term-col">
                      <label class="os-field">
                        <span>도착 터미널명</span>
                        <div class="wiz-bus-search-row">
                          <input v-model="busDestKeyword" class="os-input" type="search" placeholder="예: 여수" @keydown.enter.prevent="searchBusTerminals('dest')">
                          <button type="button" class="os-btn os-btn--sm" :disabled="busTermLoading || !busDestKeyword.trim()" @click="searchBusTerminals('dest')">검색</button>
                        </div>
                      </label>
                    </div>
                  </div>
                </details>

                <div class="wiz-ktx-time-grid">
                  <label class="os-field">
                    <span>기준 시각</span>
                    <input v-model="busTime" class="os-input os-mono" type="time" aria-label="버스 기준 시각">
                  </label>
                  <div class="os-field">
                    <span>시각 기준</span>
                    <div class="wiz-ktx-mode" role="group" aria-label="버스 시각 기준">
                      <button type="button" class="os-chip" :aria-pressed="busMode === 'DEPART_AFTER'" @click="busMode = 'DEPART_AFTER'">이후 출발</button>
                      <button type="button" class="os-chip" :aria-pressed="busMode === 'ARRIVE_BY'" @click="busMode = 'ARRIVE_BY'">까지 도착</button>
                    </div>
                  </div>
                </div>

                <div class="wiz-ktx-search-bar">
                  <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="busLoading || !busOriginId || !busDestId" @click="searchBusSchedules">
                    <OsIcon name="search" :size="13" />
                    <span>{{ busLoading ? '버스 시간표 조회 중…' : '버스 시간표 조회' }}</span>
                  </button>
                  <a
                    class="os-btn os-btn--sm wiz-book-link"
                    :href="busType === 'INTERCITY' ? 'https://txbus.t-money.co.kr/' : 'https://www.kobus.co.kr/'"
                    target="_blank"
                    rel="noopener noreferrer"
                  >
                    🚌 {{ busType === 'INTERCITY' ? '시외버스 예매 ↗' : '고속버스 예매 ↗' }}
                  </a>
                  <span v-if="trip.busSelection" class="os-badge os-badge--lime">
                    {{ selectedBusMeta?.originName }} → {{ selectedBusMeta?.destinationName }} {{ formatKtxClock(trip.busSelection.departureAt) }} 선택됨
                  </span>
                  <button v-if="trip.busSelection" type="button" class="os-btn os-btn--ghost os-btn--sm" @click="clearBusSelection">
                    선택 해제
                  </button>
                  <span v-else class="os-meta">원하는 버스 편을 선택해 일정에 적용할 수 있어요.</span>
                </div>

                <div v-if="busRegionMismatch" class="os-alert wiz-ktx-warn" role="status">
                  <span>
                    선택한 여행 지역(<strong>{{ trip.region }}</strong>)과 버스 도착 터미널 지역(<strong>{{ busDestRegion }}</strong>)이 달라요.
                  </span>
                  <button type="button" class="os-btn os-btn--sm" @click="syncRegionToBusDestination">
                    여행 지역을 {{ busDestRegion }}(으)로 맞추기
                  </button>
                </div>

                <p v-if="busError" class="os-alert" role="alert">{{ busError }}</p>
                <p v-else-if="busSearched && !busLoading && !busResults.length" class="os-meta" role="status">
                  조회된 버스 배차가 없어요. 버스 배차는 며칠 앞까지만 공개되므로 가까운 날짜나 다른 터미널로 다시 검색해 주세요.
                </p>
                <ul v-else-if="busResults.length" class="wiz-ktx-list" aria-label="버스 시간표 목록">
                  <li
                    v-for="(bus, idx) in busResults"
                    :key="`${bus.departureAt}-${bus.grade}-${idx}`"
                    class="wiz-ktx-row wiz-ktx-row--selectable"
                    :class="{ 'is-recommended': isBusSelected(bus) }"
                    @click="selectBusSchedule(bus)"
                  >
                    <div class="wiz-ktx-train">
                      <span v-if="idx === 0" class="os-badge os-badge--lime">추천편</span>
                      <span v-if="bus.grade" class="os-badge os-badge--blue">{{ bus.grade }}</span>
                      <strong>{{ bus.originName }} → {{ bus.destinationName }}</strong>
                    </div>
                    <div class="wiz-ktx-times os-mono">
                      <span>{{ formatKtxClock(bus.departureAt) }}</span>
                      <span class="wiz-ktx-arrow" aria-hidden="true">→</span>
                      <span>{{ bus.arrivalAt ? formatKtxClock(bus.arrivalAt) : '미제공' }}</span>
                    </div>
                    <div class="wiz-ktx-fare os-mono">
                      <strong>{{ bus.adultFare != null ? money(bus.adultFare) : '미제공' }}</strong>
                      <small class="os-meta">성인 편도</small>
                    </div>
                    <div class="wiz-ktx-row-actions" @click.stop>
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :class="{ 'os-btn--primary': isBusSelected(bus) }"
                        :aria-pressed="isBusSelected(bus)"
                        @click="selectBusSchedule(bus)"
                      >
                        {{ isBusSelected(bus) ? '선택됨' : '선택' }}
                      </button>
                      <a
                        class="os-btn os-btn--sm wiz-book-mini"
                        :href="busType === 'INTERCITY' ? 'https://txbus.t-money.co.kr/' : 'https://www.kobus.co.kr/'"
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        예매 ↗
                      </a>
                    </div>
                  </li>
                </ul>
              </div>

              <!-- TAB 3: 국내선 비행기 시간표 (POST /transport/recommendations) -->
              <div v-else class="wiz-ktx-form">
                <div class="wiz-ktx-stations">
                  <label class="os-field">
                    <span>출발 공항</span>
                    <select
                      class="os-select"
                      aria-label="출발 공항 선택"
                      :value="flightOrigin"
                      @change="setFlightOrigin($event.target.value)"
                    >
                      <option v-for="ap in domesticAirports" :key="'fo-' + ap.code" :value="ap.code">
                        {{ ap.label }} ({{ ap.region }})
                      </option>
                    </select>
                  </label>

                  <button
                    type="button"
                    class="os-btn os-btn--sm wiz-ktx-swap"
                    title="출발·도착 공항 바꾸기"
                    aria-label="출발 공항과 도착 공항 바꾸기"
                    @click="swapFlightAirports"
                  >⇄</button>

                  <label class="os-field">
                    <span>도착 공항</span>
                    <select
                      class="os-select"
                      aria-label="도착 공항 선택"
                      :value="flightDest"
                      @change="setFlightDestination($event.target.value)"
                    >
                      <option v-for="ap in domesticAirports" :key="'fd-' + ap.code" :value="ap.code">
                        {{ ap.label }} ({{ ap.region }})
                      </option>
                    </select>
                  </label>
                </div>

                <div class="wiz-ktx-time-grid">
                  <label class="os-field">
                    <span>항공편 출발일</span>
                    <input
                      v-model="flightDate"
                      class="os-input os-mono"
                      type="date"
                      aria-label="항공편 출발일"
                    >
                  </label>
                  <label class="os-field">
                    <span>기준 시각</span>
                    <input
                      v-model="flightTime"
                      class="os-input os-mono"
                      type="time"
                      aria-label="항공편 기준 시각"
                    >
                  </label>
                  <div class="os-field">
                    <span>시각 기준</span>
                    <div class="wiz-ktx-mode" role="group" aria-label="항공편 시각 기준">
                      <button type="button" class="os-chip" :aria-pressed="flightMode === 'DEPART_AFTER'" @click="flightMode = 'DEPART_AFTER'">이후 출발</button>
                      <button type="button" class="os-chip" :aria-pressed="flightMode === 'ARRIVE_BY'" @click="flightMode = 'ARRIVE_BY'">까지 도착</button>
                    </div>
                  </div>
                </div>

                <div class="wiz-ktx-search-bar">
                  <button
                    type="button"
                    class="os-btn os-btn--primary os-btn--sm"
                    :disabled="flightLoading"
                    @click="searchFlightSchedules"
                  >
                    <OsIcon name="search" :size="13" />
                    <span>{{ flightLoading ? '항공편 시간표 조회 중…' : '항공편 시간표 조회' }}</span>
                  </button>
                  <a
                    class="os-btn os-btn--lime os-btn--sm wiz-book-link"
                    href="https://flight.naver.com/"
                    target="_blank"
                    rel="noopener noreferrer"
                  >
                    ✈️ 항공권 예매 ↗
                  </a>
                  <span v-if="trip.flightSelection" class="os-badge os-badge--lime">
                    {{ selectedFlightMeta?.originName || airportLabel(trip.flightSelection.origin) }} → {{ selectedFlightMeta?.destinationName || airportLabel(trip.flightSelection.destination) }}
                    {{ trip.flightSelection.flightNumber }} ({{ formatKtxClock(trip.flightSelection.departureAt) }}) 선택됨
                  </span>
                  <button v-if="trip.flightSelection" type="button" class="os-btn os-btn--ghost os-btn--sm" @click="clearFlightSelection">
                    선택 해제
                  </button>
                  <span v-else class="os-meta">원하는 국내선 항공편을 선택해 일정에 적용할 수 있어요.</span>
                </div>

                <div v-if="flightRegionMismatch" class="os-alert wiz-ktx-warn" role="status">
                  <span>
                    선택한 여행 지역(<strong>{{ trip.region }}</strong>)과 도착 공항 지역(<strong>{{ airportRegion(trip.flightSelection.destination) }}</strong>)이 달라요.
                  </span>
                  <button type="button" class="os-btn os-btn--sm" @click="syncRegionToFlightDestination">
                    여행 지역을 {{ airportRegion(trip.flightSelection.destination) }}(으)로 맞추기
                  </button>
                </div>

                <p v-if="flightError" class="os-alert" role="alert">{{ flightError }}</p>
                <p v-else-if="flightSearched && !flightLoading && !flightResults.length" class="os-meta" role="status">
                  조건에 맞는 국내선 항공편이 없어요. 출발일·시각이나 공항 구간을 바꿔 다시 조회해 주세요.
                </p>
                <ul v-else-if="flightResults.length" class="wiz-ktx-list" aria-label="항공편 시간표 목록">
                  <li
                    v-for="(flight, idx) in flightResults"
                    :key="`${flight.flightNumber}-${flight.departureAt}-${idx}`"
                    class="wiz-ktx-row wiz-ktx-row--selectable"
                    :class="{ 'is-recommended': isFlightSelected(flight) }"
                    @click="selectFlightSchedule(flight)"
                  >
                    <div class="wiz-ktx-train">
                      <span v-if="idx === 0" class="os-badge os-badge--lime">추천편</span>
                      <span v-if="flight.reference" class="os-badge os-badge--sun">참고편</span>
                      <span class="os-badge os-badge--blue">{{ flight.airline }}</span>
                      <strong class="os-mono">{{ flight.flightNumber || '국내선' }}</strong>
                      <span class="os-meta">{{ flight.originName }} → {{ flight.destinationName }}</span>
                    </div>
                    <div class="wiz-ktx-times os-mono">
                      <span>{{ formatKtxClock(flight.departureAt) }}</span>
                      <span class="wiz-ktx-arrow" aria-hidden="true">→</span>
                      <span>{{ flight.arrivalAt ? formatKtxClock(flight.arrivalAt) : '미제공' }}</span>
                    </div>
                    <div class="wiz-ktx-fare os-mono">
                      <strong>{{ flight.adultFare != null ? money(flight.adultFare) : '미제공' }}</strong>
                      <small class="os-meta">성인 편도</small>
                    </div>
                    <div class="wiz-ktx-row-actions" @click.stop>
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :class="{ 'os-btn--primary': isFlightSelected(flight) }"
                        :aria-pressed="isFlightSelected(flight)"
                        :disabled="!flightSelectionPayload(flight)"
                        @click="selectFlightSchedule(flight)"
                      >
                        {{ flight.reference ? '참고용' : isFlightSelected(flight) ? '선택됨' : '선택' }}
                      </button>
                      <a
                        class="os-btn os-btn--sm wiz-book-mini"
                        href="https://flight.naver.com/"
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        예매 ↗
                      </a>
                    </div>
                  </li>
                </ul>
              </div>
            </fieldset>
          </div>
        </section>

        <!-- STEP 5: 예산 -->
        <section
          class="route-step-pane"
          :id="uid + '-budget'"
          :hidden="activeStep !== 4"
          :aria-hidden="activeStep !== 4"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 05 · BUDGET</span>
              <h2 tabindex="-1">예산은 얼마인가요?</h2>
            </div>
            <span class="os-badge">전체 여행 인원 기준</span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <div class="os-well wiz-budget-display">
              <span class="os-meta">설정된 총 예산</span>
              <output class="wiz-budget-out os-mono" for="tp-budget-range">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</output>
              <input
                id="tp-budget-range"
                class="wiz-range"
                aria-label="전체 여행 예산 조절"
                type="range"
                min="0"
                max="2000000"
                step="10000"
                :value="trip.budget ?? 0"
                @input="trip.budget = Number($event.target.value)"
              >
              <div class="wiz-range-scale os-mono os-meta">
                <span>0원</span>
                <span>100만원</span>
                <span>200만원</span>
              </div>
            </div>

            <div class="wiz-budget-grid">
              <button
                v-for="opt in budgetOptions"
                :key="opt.label"
                type="button"
                class="wiz-tile wiz-tile--retro wiz-tile--compact"
                :aria-pressed="trip.budget === opt.amount"
                @click="selectBudget(opt.amount)"
              >
                <QuizPixelIcon :symbol="opt.symbol" :size="32" />
                <strong>{{ opt.label }}</strong>
                <span v-if="trip.budget === opt.amount" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>

            <details class="wiz-details os-panel">
              <summary>금액 직접 입력</summary>
              <div class="wiz-details-body">
                <label class="os-field">
                  총 예산 (원)
                  <input
                    class="os-input os-mono"
                    :value="trip.budget ?? ''"
                    type="number"
                    min="0"
                    max="999999999"
                    @change="trip.budget = $event.target.value === '' ? null : Math.min(999999999, Math.max(0, Number($event.target.value)))"
                  >
                </label>
              </div>
            </details>
          </div>
        </section>

        <!-- STEP 6: 분위기 -->
        <section
          class="route-step-pane"
          :id="uid + '-requests'"
          :hidden="activeStep !== 5"
          :aria-hidden="activeStep !== 5"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 06 · MOOD & NOTES</span>
              <h2 tabindex="-1">이번 여행에 무엇을 더할까요?</h2>
            </div>
            <span class="os-badge" :class="trip.tags.length ? 'os-badge--lime' : 'os-badge--blue'">
              {{ trip.tags.length ? `${trip.tags.length}개 선택됨` : '원하는 만큼 여러 개 선택 가능' }}
            </span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <fieldset class="os-group">
              <legend>여행 분위기·테마 (여러 항목을 자유롭게 고른 뒤 다음을 눌러 주세요)</legend>
              <div class="wiz-mood-grid">
                <button
                  v-for="tag in requests"
                  :key="tag"
                  type="button"
                  class="wiz-tile wiz-tile--retro wiz-tile--compact"
                  :aria-pressed="trip.tags.includes(tag)"
                  @click="toggleTag(tag)"
                >
                  <QuizPixelIcon :symbol="requestIcons[tag] || '✦'" :size="32" />
                  <strong>{{ tag }}</strong>
                  <span v-if="trip.tags.includes(tag)" class="wiz-check" aria-hidden="true">
                    <OsIcon name="check" :size="12" />
                  </span>
                </button>
              </div>
            </fieldset>

            <details class="wiz-details os-panel" :open="Boolean(trip.notes)">
              <summary>기타 요청사항</summary>
              <div class="wiz-details-body">
                <label class="os-field">
                  AI에게 전할 추가 요청
                  <textarea
                    v-model="trip.notes"
                    class="os-textarea"
                    rows="3"
                    maxlength="300"
                    placeholder="예: 해 질 녘 전망대 코스를 넣고 싶어요"
                  />
                </label>
              </div>
            </details>

            <div class="wiz-mood-next-bar">
              <span class="os-meta">
                {{ trip.tags.length ? `선택한 테마: ${trip.tags.join(', ')}` : '테마를 선택하지 않고 넘어가도 괜찮아요.' }}
              </span>
              <button type="button" class="os-btn os-btn--primary" @click="stepBy(1)">
                선택 완료 · 다음 →
              </button>
            </div>
          </div>
        </section>

        <!-- STEP 7: 최종 확인 및 생성 -->
        <section
          class="route-step-pane"
          :hidden="activeStep !== 6"
          :aria-hidden="activeStep !== 6"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 07 · REVIEW & GENERATE</span>
              <h2 tabindex="-1">여행 조건 확인</h2>
            </div>
            <span class="os-badge os-badge--green os-mono">{{ departureBadge || 'READY' }}</span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <p class="os-muted wiz-review-lead">항목을 클릭하면 해당 단계로 바로 이동해 수정할 수 있어요.</p>
            <div class="os-panel wiz-review-sheet">
              <a class="wiz-review-row" :href="'#' + uid + '-region'" @click.prevent="jumpTo('region')">
                <span class="wiz-review-key">목적지</span>
                <strong>{{ trip.region || '지역 미정' }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-date'" @click.prevent="jumpTo('date')">
                <span class="wiz-review-key">일정 · 기간</span>
                <strong class="os-mono">{{ durationLabel(trip.days) }} · {{ dateText }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-companion'" @click.prevent="jumpTo('companion')">
                <span class="wiz-review-key">동행 · 인원</span>
                <strong>{{ trip.companion }} · {{ trip.people }}명</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-transport'" @click.prevent="jumpTo('transport')">
                <span class="wiz-review-key">이동 수단</span>
                <strong>
                  <template v-if="trip.departureRegion">{{ trip.departureRegion }} 출발 · </template>
                  {{ trip.transport }}
                  <template v-if="transitModeLabel && !trip.ktx?.enabled"> ({{ transitModeLabel }})</template>
                  <template v-if="trip.ktx?.enabled">
                    · KTX {{ ktxStationLabel(trip.ktx.origin) }} → {{ ktxStationLabel(trip.ktx.destination) }}
                    ({{ trip.ktx.date || trip.start }} {{ trip.ktx.time }} {{ trip.ktx.mode === 'DEPART_AFTER' ? '이후 출발' : '까지 도착' }})
                  </template>
                  <template v-else-if="trip.busSelection">
                    · {{ trip.busSelection.type === 'INTERCITY' ? '시외버스' : '고속버스' }}
                    {{ selectedBusMeta?.originName || trip.busSelection.originId }} → {{ selectedBusMeta?.destinationName || trip.busSelection.destinationId }}
                    ({{ formatKtxClock(trip.busSelection.departureAt) }} 출발)
                  </template>
                  <template v-else-if="trip.flightSelection">
                    · 비행기
                    {{ selectedFlightMeta?.originName || airportLabel(trip.flightSelection.origin) }} → {{ selectedFlightMeta?.destinationName || airportLabel(trip.flightSelection.destination) }}
                    {{ trip.flightSelection.flightNumber }} ({{ formatKtxClock(trip.flightSelection.departureAt) }} 출발)
                  </template>
                </strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-budget'" @click.prevent="jumpTo('budget')">
                <span class="wiz-review-key">예산</span>
                <strong class="os-mono">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-requests'" @click.prevent="jumpTo('requests')">
                <span class="wiz-review-key">분위기 · 요청</span>
                <strong>{{ [...trip.tags, trip.notes].filter(Boolean).join(' · ') || '추가 요청 없음' }}</strong>
                <span class="os-meta">수정</span>
              </a>
            </div>

            <div class="wiz-launch-bar">
              <button v-if="showBack" type="button" class="os-btn" @click="emit('back')">이전</button>
              <button type="button" class="os-btn os-btn--primary os-btn--lg" @click="generate">
                <OsIcon name="sparkle" :size="15" />
                나만의 여행 일정 생성하기
              </button>
            </div>
          </div>
        </section>
      </div>

      <!-- Right Live Trip Summary Panel -->
      <aside class="wiz-summary tp-summary" aria-label="실시간 여행 요약">
        <div class="wiz-summary-head">
          <span class="os-kicker">LIVE SUMMARY</span>
          <span v-if="departureBadge" class="os-badge os-badge--blue os-mono">{{ departureBadge }}</span>
        </div>

        <div class="os-well wiz-summary-card">
          <div class="wiz-summary-title">
            <OsIcon name="planner" :size="22" />
            <div>
              <strong>{{ trip.region || '목적지 미정' }}</strong>
              <small class="os-meta">{{ profile.name }}</small>
            </div>
          </div>

          <div class="wiz-summary-dl">
            <button type="button" class="wiz-sum-row" @click="jumpTo('region')">
              <span class="wiz-sum-key">지역</span>
              <span class="wiz-sum-val">{{ trip.region || '미선택' }}</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('date')">
              <span class="wiz-sum-key">일정</span>
              <span class="wiz-sum-val os-mono">{{ durationLabel(trip.days) }}<br><span class="wiz-sum-sub">{{ dateText }}</span></span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('companion')">
              <span class="wiz-sum-key">동행</span>
              <span class="wiz-sum-val">{{ trip.companion }} · {{ trip.people }}명</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('transport')">
              <span class="wiz-sum-key">이동</span>
              <span class="wiz-sum-val">
                <template v-if="trip.departureRegion">{{ trip.departureRegion }}→</template>{{ trip.transport }}<template v-if="transitModeLabel"> ({{ transitModeLabel }})</template>
              </span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('budget')">
              <span class="wiz-sum-key">예산</span>
              <span class="wiz-sum-val os-mono">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('requests')">
              <span class="wiz-sum-key">분위기</span>
              <span class="wiz-sum-val">{{ [...trip.tags, trip.notes].filter(Boolean).join(', ') || '없음' }}</span>
            </button>
          </div>
        </div>
      </aside>
    </div>

    <!-- Bottom Classic Wizard Footer -->
    <footer class="wiz-footer">
      <div class="wiz-footer-status os-meta os-mono">
        <span>STEP 0{{ activeStep + 1 }}/0{{ stepMeta.length }}</span>
        <span class="wiz-sep" aria-hidden="true">|</span>
        <span>{{ stepMeta[activeStep].full }}</span>
      </div>

      <div class="wiz-footer-actions">
        <button
          type="button"
          class="os-btn"
          :disabled="activeStep === 0 && !showBack"
          @click="activeStep > 0 ? stepBy(-1) : emit('back')"
        >&lt; 이전</button>

        <button
          v-if="activeStep < stepMeta.length - 1"
          type="button"
          class="os-btn os-btn--primary"
          @click="stepBy(1)"
        >다음 &gt;</button>
      </div>
    </footer>

    <!-- Center Gacha / Random Region Reveal Overlay -->
    <div
      v-if="gachaOpen"
      class="wiz-gacha-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label="랜덤 여행지 뽑기"
    >
      <div class="os-subwindow wiz-gacha-modal" :class="`is-${gachaPhase}`">
        <header class="os-subwindow__bar">
          <span>TRIPBIT GACHA · 랜덤 여행지 뽑기</span>
          <span class="os-mono">{{ gachaPhase === 'spinning' ? 'ROLLING...' : 'PICKED!' }}</span>
        </header>
        <div class="wiz-gacha-body">
          <div class="wiz-gacha-capsule" :class="`is-${gachaPhase}`">
            <span v-if="gachaPhase === 'revealed'" class="wiz-gacha-spark wiz-gacha-spark--1" aria-hidden="true">✦</span>
            <span v-if="gachaPhase === 'revealed'" class="wiz-gacha-spark wiz-gacha-spark--2" aria-hidden="true">★</span>
            <span v-if="gachaPhase === 'revealed'" class="wiz-gacha-spark wiz-gacha-spark--3" aria-hidden="true">✦</span>
            <CollectionFigurine
              v-if="gachaRegion"
              :id="regionLandmark(gachaRegion).id"
              class="wiz-gacha-fig"
            />
          </div>

          <span class="os-badge" :class="gachaPhase === 'revealed' ? 'os-badge--lime' : 'os-badge--blue'">
            {{ gachaPhase === 'spinning' ? '어디로 떠나볼까요?' : '🎉 이번 여행지가 결정되었어요!' }}
          </span>

          <strong class="wiz-gacha-name">{{ gachaRegion || '...' }}</strong>
          <p v-if="gachaRegion" class="wiz-gacha-landmark os-meta">
            {{ regionLandmark(gachaRegion).group }} · {{ regionLandmark(gachaRegion).name }}
          </p>

          <div v-if="gachaPhase === 'revealed'" class="wiz-gacha-actions">
            <button type="button" class="os-btn os-btn--primary os-btn--sm" @click="finishGachaAndAdvance">
              날짜 선택으로 이동 →
            </button>
          </div>
          <p v-else class="os-meta wiz-gacha-wait">지역을 무작위로 뽑고 있어요...</p>
        </div>
      </div>
    </div>

    <!-- Step 1 Required Departure & Destination Popup -->
    <div
      v-if="validationPopup"
      class="wiz-popup-backdrop"
      role="presentation"
      @click.self="validationPopup = ''"
      @keydown.esc="validationPopup = ''"
    >
      <section class="os-subwindow wiz-popup-modal" role="dialog" aria-modal="true" aria-label="지역 선택 안내">
        <header class="os-subwindow__bar wiz-popup-bar">
          <div class="wiz-popup-bar__title">
            <OsIcon name="info" :size="14" />
            <span>지역 선택 안내</span>
          </div>
          <button
            type="button"
            class="os-btn os-btn--ghost os-btn--sm wiz-popup-close"
            aria-label="팝업 닫기"
            @click="validationPopup = ''"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </header>
        <div class="os-subwindow__body wiz-popup-body">
          <p class="wiz-popup-msg">{{ validationPopup }}</p>
          <div class="wiz-popup-actions">
            <button type="button" class="os-btn os-btn--primary os-btn--sm" @click="validationPopup = ''">
              확인
            </button>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.wiz-shell {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  background: var(--os-paper);
}

.wiz-body {
  display: grid;
  grid-template-columns: 204px minmax(0, 1fr) 232px;
  flex: 1;
  min-height: 0;
}

/* Left Rail */
.wiz-rail {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  overflow: auto;
  padding: 12px 10px;
  border-right: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.wiz-rail-head {
  display: grid;
  gap: 6px;
  padding: 2px 4px 8px;
  border-bottom: 1px solid var(--os-line);
}

.wiz-rail-prog {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: 8px;
}

.wiz-steps {
  gap: 3px;
}

.wiz-step-btn {
  align-items: center;
  padding: 6px 8px;
}

.wiz-step-num {
  flex: none;
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  background: var(--os-white);
  color: var(--os-ink-2);
  font-size: 10.5px;
  font-weight: 700;
}

.wiz-step-btn.is-active .wiz-step-num {
  background: var(--os-blue-500);
  border-color: var(--os-blue-700);
  color: var(--os-white);
}

.wiz-step-btn.is-done .wiz-step-num {
  background: var(--os-grass-soft);
  border-color: #a9d6a7;
  color: #2f7a35;
}

.wiz-step-copy {
  display: grid;
  min-width: 0;
  line-height: 1.25;
}

.wiz-step-copy strong {
  font-size: var(--os-text-sm);
}

.wiz-step-copy small {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Center Main Pane */
.wiz-main {
  min-height: 0;
  overflow: auto;
  padding: 18px 22px;
}

.wiz-alert {
  margin-bottom: 14px;
}

.wiz-pane-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 12px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--os-line-soft);
}

.wiz-pane-head h2 {
  margin-top: 3px;
  font-size: var(--os-text-xl);
  color: var(--os-ink);
}

.wiz-head-tools {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.wiz-seg {
  display: inline-flex;
  gap: 4px;
}

.wiz-pane-body {
  display: grid;
  gap: 14px;
}

.wiz-stack {
  gap: 14px;
}

/* Region tiles & option tiles */
.wiz-region-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(156px, 1fr));
  gap: 10px;
}

.wiz-option-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(148px, 1fr));
  gap: 8px;
}

.wiz-option-grid--retro {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 13px;
  max-width: 540px;
  width: 100%;
  margin: 0 auto;
}

.wiz-budget-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
}

.wiz-mood-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.wiz-tile {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.wiz-tile:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.wiz-tile[aria-pressed='true'] {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: inset 2px 0 0 var(--os-blue-500);
}

.wiz-tile--retro {
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 9px;
  aspect-ratio: 1 / 0.84;
  min-height: 122px;
  padding: 14px 10px 12px;
  border: 2px dotted var(--os-blue-400);
  border-radius: 8px;
  background: linear-gradient(180deg, #ffffff 0%, #f5faff 100%);
  box-shadow: 3px 3px 0 rgba(47, 105, 228, 0.14);
  text-align: center;
}

.wiz-tile--retro strong {
  font-size: 13px;
  font-weight: 750;
  line-height: 1.32;
  color: var(--os-ink);
  word-break: keep-all;
  text-align: center;
}

.wiz-tile--retro:hover {
  border-color: var(--os-blue-600);
  background: linear-gradient(180deg, #ffffff 0%, #eaf4ff 100%);
  box-shadow: 4px 4px 0 rgba(47, 105, 228, 0.24);
  transform: translateY(-2px);
}

.wiz-tile--retro:hover :deep(.quiz-px-icon) {
  transform: translateY(-2px) scale(1.08);
}

.wiz-tile--retro[aria-pressed='true'] {
  border: 2px dotted var(--os-blue-700);
  background: linear-gradient(180deg, #fbffd6 0%, #e4f3ff 100%);
  box-shadow: 4px 4px 0 var(--os-blue-500);
}

.wiz-tile--compact {
  aspect-ratio: auto;
  min-height: 92px;
  gap: 7px;
  padding: 11px 8px 10px;
}

.wiz-tile--compact strong {
  font-size: 12px;
}

@media (max-width: 780px) {
  .wiz-budget-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .wiz-mood-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .wiz-option-grid--retro,
  .wiz-budget-grid,
  .wiz-mood-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.wiz-region-tile {
  flex-direction: column;
  align-items: stretch;
  gap: 6px;
  padding: 8px;
  text-align: center;
}

.wiz-region-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
  min-height: 18px;
}

.wiz-region-thumb {
  display: grid;
  place-items: center;
  height: 78px;
  padding: 6px;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  overflow: hidden;
}

.wiz-region-fig {
  width: 66px;
  height: 66px;
}

.wiz-tile-meta {
  display: grid;
  gap: 2px;
}

.wiz-tile-meta strong {
  font-size: var(--os-text-sm);
  color: var(--os-blue-700);
}

.wiz-tile-meta small {
  font-size: var(--os-text-xs);
  color: var(--os-ink);
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.wiz-check {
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

.wiz-subbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

/* Sleek Korea Atlas Map Selector (Landmark Map Style) */
.wiz-atlas-shell {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(200px, 232px);
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--os-line);
  border-radius: 16px;
  background: #ffffff;
  box-shadow: 0 10px 26px -16px rgba(24, 58, 138, 0.2);
  align-items: center;
}

.wiz-atlas-board {
  display: grid;
  place-items: center;
  padding: 6px 4px;
}

.wiz-atlas-canvas {
  position: relative;
  width: min(332px, 100%);
  aspect-ratio: 278 / 352;
}

.wiz-atlas-svg {
  width: 100%;
  height: 100%;
  display: block;
}

.wiz-atlas-region {
  cursor: pointer;
  transition: fill 180ms ease, stroke 180ms ease;
}

.wiz-atlas-sweep {
  animation: wiz-atlas-sweep-down 4.2s ease-in-out infinite;
}

@keyframes wiz-atlas-sweep-down {
  0% { transform: translateY(0); opacity: 0; }
  12% { opacity: 0.9; }
  82% { opacity: 0.85; }
  100% { transform: translateY(490px); opacity: 0; }
}

.wiz-map-pin {
  position: absolute;
  transform: translate(-50%, -50%);
  min-height: 21px;
  padding: 0 7px;
  border: 1px solid rgba(91, 156, 246, 0.55);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  color: #16305c;
  font-size: 10.5px;
  font-weight: 750;
  letter-spacing: -0.02em;
  box-shadow: 0 3px 8px -3px rgba(29, 78, 216, 0.28);
  transition: transform 140ms ease, background 140ms ease, border-color 140ms ease, color 140ms ease;
  white-space: nowrap;
}

.wiz-map-pin.is-recommended {
  border-color: #7cc96f;
  background: rgba(247, 255, 214, 0.96);
  color: #1c4b27;
}

.wiz-map-pin:hover,
.wiz-map-pin.is-hovered {
  z-index: 3;
  border-color: #2563eb;
  background: #e6f4ff;
  color: #1d4ed8;
  transform: translate(-50%, -54%) scale(1.08);
}

.wiz-map-pin[aria-pressed='true'] {
  z-index: 4;
  background: linear-gradient(135deg, #38bdf8 0%, #2563eb 100%);
  border-color: #1d4ed8;
  color: #ffffff;
  box-shadow: 0 5px 14px -4px rgba(37, 99, 235, 0.55);
  transform: translate(-50%, -54%) scale(1.1);
}

.wiz-atlas-preview {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 16px 14px;
  border: 1px solid #e1ecfa;
  border-radius: 14px;
  background: linear-gradient(180deg, #f8fbff 0%, #eef6ff 100%);
  text-align: center;
}

.wiz-atlas-preview__head {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 5px;
}

.wiz-atlas-preview__fig {
  width: 96px;
  height: 96px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: radial-gradient(circle at 50% 42%, #ffffff 0%, #dcf0ff 100%);
  border: 1.5px solid #cfe4ff;
  box-shadow: 0 8px 18px -10px rgba(37, 99, 235, 0.28);
}

.wiz-atlas-fig {
  width: 72px;
  height: 72px;
}

.wiz-atlas-preview__name {
  font-size: 20px;
  font-weight: 800;
  color: #152d5c;
  line-height: 1.2;
}

.wiz-atlas-preview__landmark {
  font-size: 12px;
}

.wiz-atlas-legend {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  padding: 6px 0 4px;
  font-size: 11px;
  color: var(--os-ink-2);
}

.wiz-atlas-legend > span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.wiz-dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
}

.wiz-dot--rec {
  background: linear-gradient(135deg, #f1ff9e, #a7f3d0);
  border: 1px solid #5bb976;
}

.wiz-dot--sel {
  background: linear-gradient(135deg, #60c5ff, #3b82f6);
  border: 1px solid #1d4ed8;
}

@media (max-width: 680px) {
  .wiz-atlas-shell {
    grid-template-columns: 1fr;
    padding: 12px;
  }
}

/* Chips, steppers, calendar */
.wiz-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-stepper,
.wiz-people-box {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.wiz-stepper {
  margin-top: 10px;
}

.wiz-cal-wrap {
  margin-top: 12px;
}

/* KTX Timetable Panel */
.wiz-ktx-group {
  display: grid;
  gap: 12px;
}

.wiz-ktx-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.wiz-ktx-toggle {
  font-weight: 700;
  color: var(--os-ink);
}

.wiz-ktx-warn {
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
}

.wiz-ktx-form {
  display: grid;
  gap: 10px;
}

.wiz-ktx-stations {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
  gap: 8px;
  align-items: end;
}

.wiz-ktx-swap {
  min-height: 34px;
  padding: 0 10px;
  font-weight: 800;
}

.wiz-ktx-time-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr)) minmax(0, 1.4fr);
  gap: 8px;
  align-items: end;
}

.wiz-ktx-mode {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-ktx-search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.wiz-ktx-empty {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px 14px;
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
}

.wiz-ktx-results {
  display: grid;
  gap: 8px;
}

.wiz-ktx-results__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.wiz-ktx-list {
  list-style: none;
  display: grid;
  gap: 6px;
  max-height: 290px;
  overflow: auto;
}

.wiz-ktx-row {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) auto auto auto;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  font-size: var(--os-text-sm);
}

.wiz-ktx-row--selectable {
  cursor: pointer;
}

.wiz-ktx-row--selectable:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.wiz-ktx-row.is-recommended {
  border-color: var(--os-lime-border);
  background: linear-gradient(135deg, rgba(247, 255, 200, 0.55) 0%, rgba(235, 248, 255, 0.8) 100%);
  box-shadow: inset 3px 0 0 #66b828;
}

.wiz-ktx-train {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.wiz-ktx-times {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 700;
  color: var(--os-ink);
}

.wiz-ktx-arrow {
  color: var(--os-blue-500);
}

.wiz-ktx-fare {
  display: grid;
  justify-items: end;
  line-height: 1.2;
}

.wiz-ktx-fare strong {
  color: var(--os-blue-700);
}

@media (max-width: 720px) {
  .wiz-ktx-stations {
    grid-template-columns: 1fr;
  }
  .wiz-ktx-swap {
    justify-self: center;
  }
  .wiz-ktx-time-grid {
    grid-template-columns: 1fr;
  }
  .wiz-ktx-row {
    grid-template-columns: 1fr auto;
  }
  .wiz-ktx-fare {
    grid-column: 1 / -1;
    justify-items: start;
    grid-auto-flow: column;
    gap: 6px;
  }
}

.wiz-date-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.wiz-cal-wrap--full {
  width: 100%;
  display: flex;
  justify-content: center;
}

.wiz-date-undecided {
  padding: 20px 18px;
  text-align: center;
}

.wiz-ai-pick-group {
  display: grid;
  gap: 12px;
}

.wiz-ai-pick-head {
  display: grid;
  gap: 6px;
  padding: 12px 14px;
  background: linear-gradient(135deg, rgba(235, 248, 255, 0.9) 0%, rgba(246, 255, 210, 0.72) 100%);
}

.wiz-ai-pick-badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-ai-pick-title {
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.wiz-ai-pick-reason {
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
  margin: 0;
}

.wiz-ai-pick-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-ai-live-box {
  padding-top: 8px;
  border-top: 1px dashed var(--os-line-soft);
}

.wiz-date-pills {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.wiz-date-pill {
  display: grid;
  gap: 2px;
  padding: 6px 11px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
  min-width: 112px;
}

.wiz-date-pill.is-filled {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
}

.wiz-date-pill small {
  font-size: 10.5px;
  font-weight: 700;
  color: var(--os-blue-600);
}

.wiz-date-pill strong {
  font-size: 12.5px;
  color: var(--os-ink);
}

.wiz-date-arrow {
  font-weight: 800;
  color: var(--os-blue-500);
}

/* Gacha / Random Region Reveal Overlay */
.wiz-gacha-backdrop {
  position: fixed;
  inset: 0;
  z-index: 820;
  display: grid;
  place-items: center;
  padding: 16px;
  background: rgba(17, 34, 71, 0.48);
  backdrop-filter: blur(5px);
}

.wiz-gacha-modal {
  width: min(360px, 100%);
  text-align: center;
  animation: wiz-gacha-in 240ms cubic-bezier(0.2, 0.9, 0.25, 1.15);
}

.wiz-gacha-modal.is-revealed {
  border-color: var(--os-blue-500);
  box-shadow: 0 24px 52px -12px rgba(24, 58, 138, 0.45), 0 0 0 3px rgba(233, 255, 110, 0.72);
}

.wiz-gacha-body {
  display: grid;
  justify-items: center;
  gap: 10px;
  padding: 22px 20px 20px;
  background: radial-gradient(circle at 50% 24%, #ffffff 0%, #eef7ff 65%, #e0efff 100%);
}

.wiz-gacha-capsule {
  position: relative;
  width: 118px;
  height: 118px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  border: 2.5px solid var(--os-blue-400);
  background: linear-gradient(180deg, #ffffff 0%, #dceeff 100%);
  box-shadow: inset 0 4px 12px rgba(255, 255, 255, 0.9), 0 10px 22px -8px rgba(47, 105, 228, 0.35);
}

.wiz-gacha-capsule.is-spinning {
  animation: wiz-gacha-shake 220ms ease-in-out infinite alternate;
}

.wiz-gacha-capsule.is-revealed {
  border-color: var(--os-lime-border);
  background: radial-gradient(circle at 50% 45%, #ffffff 0%, #f5ffc2 100%);
  animation: wiz-gacha-pop 440ms cubic-bezier(0.2, 1.2, 0.3, 1);
}

.wiz-gacha-fig {
  width: 82px;
  height: 82px;
}

.wiz-gacha-spark {
  position: absolute;
  font-size: 16px;
  color: var(--os-blue-500);
  animation: wiz-spark-float 900ms ease-out infinite alternate;
}

.wiz-gacha-spark--1 { top: -6px; left: 4px; color: #f59e0b; }
.wiz-gacha-spark--2 { top: 6px; right: -10px; color: #2563eb; font-size: 19px; }
.wiz-gacha-spark--3 { bottom: 2px; left: -10px; color: #16a34a; }

.wiz-gacha-name {
  font-size: 28px;
  font-weight: 850;
  letter-spacing: -0.02em;
  color: var(--os-blue-700);
  line-height: 1.15;
}

.wiz-gacha-landmark {
  font-size: 12.5px;
}

.wiz-popup-backdrop {
  position: fixed;
  inset: 0;
  z-index: 750;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(17, 34, 71, 0.42);
  backdrop-filter: blur(4px);
}

.wiz-popup-modal {
  width: min(360px, 100%);
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.wiz-popup-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.wiz-popup-bar__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.wiz-popup-close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.wiz-popup-body {
  display: grid;
  gap: 14px;
  padding: 16px;
  background: var(--os-paper);
}

.wiz-popup-msg {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
  line-height: 1.5;
  word-break: keep-all;
}

.wiz-popup-actions {
  display: flex;
  justify-content: flex-end;
}

.wiz-gacha-wait {
  font-size: 12px;
}

.wiz-gacha-actions {
  margin-top: 4px;
}

@keyframes wiz-gacha-in {
  from { opacity: 0; transform: scale(0.92) translateY(10px); }
  to { opacity: 1; transform: scale(1) translateY(0); }
}

@keyframes wiz-gacha-shake {
  from { transform: translateY(-2px) rotate(-3deg) scale(0.98); }
  to { transform: translateY(2px) rotate(3deg) scale(1.03); }
}

@keyframes wiz-gacha-pop {
  0% { transform: scale(0.84); }
  55% { transform: scale(1.1); }
  100% { transform: scale(1); }
}

@keyframes wiz-spark-float {
  from { transform: translateY(0) scale(0.9); opacity: 0.7; }
  to { transform: translateY(-5px) scale(1.15); opacity: 1; }
}

/* Budget */
.wiz-budget-display {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
}

.wiz-budget-out {
  font-size: var(--os-text-2xl);
  font-weight: 700;
  color: var(--os-blue-700);
}

.wiz-range {
  width: 100%;
  accent-color: var(--os-blue-500);
}

.wiz-range-scale {
  display: flex;
  justify-content: space-between;
}

.wiz-details summary {
  padding: 9px 12px;
  font-size: var(--os-text-sm);
  font-weight: 600;
  color: var(--os-ink-2);
  cursor: pointer;
}

.wiz-details-body {
  padding: 0 12px 12px;
}

/* Review sheet */
.wiz-review-lead {
  font-size: var(--os-text-sm);
}

.wiz-review-sheet {
  display: grid;
  overflow: hidden;
}

.wiz-review-row {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line-soft);
  color: var(--os-ink);
  text-decoration: none;
}

.wiz-review-row:last-child {
  border-bottom: 0;
}

.wiz-review-row:hover {
  background: var(--os-sky-50);
  text-decoration: none;
}

.wiz-review-key {
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink-3);
}

.wiz-launch-bar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 4px;
}

/* Right Live Summary Side Panel */
.wiz-summary {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  overflow: auto;
  padding: 12px;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.wiz-summary-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.wiz-summary-card {
  display: grid;
  gap: 10px;
  padding: 10px;
}

.wiz-summary-title {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--os-line-soft);
}

.wiz-summary-title > div {
  display: grid;
  min-width: 0;
}

.wiz-summary-title strong {
  font-size: var(--os-text-md);
}

.wiz-summary-dl {
  display: grid;
  margin: 0;
}

.wiz-sum-row {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 8px;
  padding: 6px 4px;
  border: 0;
  border-bottom: 1px solid var(--os-line-soft);
  background: transparent;
  text-align: left;
  font-size: var(--os-text-xs);
}

.wiz-sum-row:last-child {
  border-bottom: 0;
}

.wiz-sum-row:hover {
  background: var(--os-sky-50);
}

.wiz-sum-key {
  color: var(--os-ink-3);
  font-weight: 700;
}

.wiz-sum-val {
  color: var(--os-ink);
  font-weight: 600;
  word-break: keep-all;
}

.wiz-sum-sub {
  font-weight: 400;
  color: var(--os-ink-2);
}

/* Bottom Wizard Footer */
.wiz-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.wiz-footer-status {
  display: flex;
  align-items: center;
  gap: 8px;
}

.wiz-sep {
  color: var(--os-line-strong);
}

.wiz-footer-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

@media (max-width: 1040px) {
  .wiz-body {
    grid-template-columns: 184px minmax(0, 1fr);
  }
  .wiz-summary {
    display: none;
  }
}

@media (max-width: 720px) {
  .wiz-body {
    grid-template-columns: 1fr;
    grid-template-rows: auto minmax(0, 1fr);
  }
  .wiz-rail {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    padding: 8px 10px;
  }
  .wiz-rail-head {
    display: none;
  }
  .wiz-steps {
    display: flex;
    overflow-x: auto;
    gap: 4px;
  }
  .wiz-step-btn {
    white-space: nowrap;
  }
  .wiz-step-copy small {
    display: none;
  }
  .wiz-main {
    padding: 14px;
  }
  .wiz-review-row {
    grid-template-columns: 88px minmax(0, 1fr);
  }
  .wiz-review-row > .os-meta {
    display: none;
  }
  .wiz-footer {
    flex-wrap: wrap;
    padding: 8px 12px;
  }
}

.wiz-origin-group {
  display: grid;
  gap: 8px;
}

.wiz-origin-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.wiz-origin-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-origin-chip {
  min-height: 28px;
  padding: 0 11px;
  font-size: 12.5px;
}

.wiz-ai-transit {
  display: grid;
  gap: 8px;
  padding: 12px 14px;
  border-color: var(--os-blue-400);
  background: linear-gradient(180deg, #ffffff 0%, #eef6ff 100%);
}

.wiz-ai-transit__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-ai-transit__title {
  font-size: 14.5px;
  color: var(--os-ink);
}

.wiz-ai-transit__reason {
  font-size: 12.5px;
  color: var(--os-ink-2);
  line-height: 1.5;
}

.wiz-ai-transit__options {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 8px;
  margin-top: 2px;
}

.wiz-ai-opt {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 10px;
  background: #ffffff;
  color: var(--os-ink);
  text-align: left;
  cursor: pointer;
  transition: border-color var(--os-fast), background var(--os-fast), transform var(--os-fast);
}

.wiz-ai-opt:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-25);
  transform: translateY(-1px);
}

.wiz-ai-opt.is-recommended {
  border-color: var(--os-blue-500);
}

.wiz-ai-opt.is-selected {
  border-color: var(--os-blue-600);
  background: linear-gradient(135deg, #f4ffca 0%, #e7f4ff 100%);
  box-shadow: 0 0 0 2px rgba(47, 105, 228, 0.16);
}

.wiz-ai-opt__icon {
  font-size: 20px;
  line-height: 1;
  flex: none;
}

.wiz-ai-opt__copy {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}

.wiz-ai-opt__copy strong {
  font-size: 13px;
}

.wiz-ai-opt__copy small {
  font-size: 11.5px;
  color: var(--os-ink-3);
}

.wiz-dep-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 9px 12px;
  margin-bottom: 10px;
  background: linear-gradient(180deg, #ffffff 0%, #f2f8ff 100%);
}

.wiz-dep-bar__left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.wiz-dep-select {
  width: auto;
  min-width: 148px;
  min-height: 28px;
  font-size: 12.5px;
}

.wiz-dep-quick {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.wiz-dep-chip {
  min-height: 26px;
  padding: 0 9px;
  font-size: 12px;
}

.wiz-ai-booking-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 4px;
}

.wiz-book-link,
.wiz-book-mini {
  text-decoration: none;
  white-space: nowrap;
}

.wiz-book-link:hover,
.wiz-book-mini:hover {
  text-decoration: none;
}

.wiz-mood-next-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 4px;
}

.wiz-transit-tabs {
  margin-bottom: 10px;
}

.wiz-rec-sources {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.wiz-rec-main {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.wiz-ktx-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.wiz-bus-terminals {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.wiz-bus-term-col {
  display: grid;
  gap: 6px;
  min-width: 0;
}

.wiz-bus-search-row {
  display: flex;
  gap: 5px;
}

.wiz-bus-search-row .os-input {
  flex: 1;
  min-width: 0;
}

@media (max-width: 640px) {
  .wiz-bus-terminals {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 520px) {
  .wiz-region-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
  .wiz-option-grid {
    grid-template-columns: 1fr;
  }
  .wiz-pane-head {
    gap: 8px;
  }
  .wiz-date-pill {
    min-width: 96px;
    padding: 5px 8px;
  }
  .wiz-footer-status {
    width: 100%;
    justify-content: space-between;
  }
  .wiz-footer-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
