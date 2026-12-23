<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { useAudioStore } from './stores/audio'
import { useOsTheme } from './os/theme'
import { readLocal, savedTrips } from './planner/storage'
import { visitRewardsKey } from './visitDemo'
import { REGION_LANDMARK_MAP } from './collectionGeography'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import TripiChat from './TripiChat.vue'
import AudioWaveVisualizer from './AudioWaveVisualizer.vue'
import AttractionDetailModal from './AttractionDetailModal.vue'

const router = useRouter()
const auth = useAuth()
const audio = useAudioStore()
const theme = useOsTheme()

const wavePaletteLabel = computed(() => {
  const p = audio.wavePosition
  if (p < 20) return 'CRYSTAL AQUA'
  if (p < 42) return 'AURORA MINT'
  if (p < 66) return 'COSMIC PRISM'
  if (p < 86) return 'SUNSET CORAL'
  return 'STARLIGHT LIME'
})

const waveBarGradient = computed(() => {
  const p = audio.wavePosition
  if (p < 20) return 'linear-gradient(90deg, #2563eb 0%, #38bdf8 60%, #7df9ff 100%)'
  if (p < 42) return 'linear-gradient(90deg, #6366f1 0%, #38c9f5 55%, #2ef2d5 100%)'
  if (p < 66) return 'linear-gradient(90deg, #a855f7 0%, #f472b6 55%, #fef08a 100%)'
  if (p < 86) return 'linear-gradient(90deg, #f97316 0%, #fb7185 55%, #fef9c3 100%)'
  return 'linear-gradient(90deg, #10b981 0%, #bef264 58%, #a5f3fc 100%)'
})

function onWaveBarInput(event) {
  audio.setWavePosition(Number(event.target.value), { seekAudio: true })
}

const searchQuery = ref('')
const selectedSpot = ref('성산일출봉')
const inlineChatRef = ref(null)

/* Bookmarks Popup triggered by the red/coral star above AI Planner */
const bookmarksOpen = ref(false)
const bookmarksLoading = ref(false)
const bookmarksError = ref('')
const bookmarksData = ref(null)
const bookmarksPage = ref(0)
const bookmarkRemovingId = ref(null)
const detailModalOpen = ref(false)
const detailAttractionId = ref('')

async function loadBookmarks(pageIdx = 0) {
  if (!auth.member) {
    bookmarksData.value = null
    return
  }
  bookmarksLoading.value = true
  bookmarksError.value = ''
  try {
    const res = await auth.request(`/bookmarks?page=${pageIdx}&size=10`)
    bookmarksData.value = res
    bookmarksPage.value = pageIdx
  } catch (error) {
    bookmarksError.value = error.message || '찜한 목록을 불러오지 못했어요.'
  } finally {
    bookmarksLoading.value = false
  }
}

async function openBookmarksPopup() {
  bookmarksOpen.value = true
  if (auth.member) await loadBookmarks(0)
}

async function removeBookmark(attractionId) {
  if (!auth.member || bookmarkRemovingId.value) return
  bookmarkRemovingId.value = attractionId
  try {
    await auth.request(`/attractions/${attractionId}/bookmark`, { method: 'DELETE' })
    await loadBookmarks(bookmarksPage.value)
  } catch (error) {
    bookmarksError.value = error.message || '찜 취소에 실패했어요.'
  } finally {
    bookmarkRemovingId.value = null
  }
}

function openBookmarkedDetail(attractionId) {
  bookmarksOpen.value = false
  detailAttractionId.value = String(attractionId)
  detailModalOpen.value = true
}

/* Interactive multi-window drag & z-index focus manager */
const topZ = ref(10)
const activeCard = ref('planner')
const cards = reactive({
  explore: { x: 0, y: 0, z: 2 },
  planner: { x: 0, y: 0, z: 4 },
  wave: { x: 0, y: 0, z: 3 },
  messenger: { x: 0, y: 0, z: 2 },
})

const hasMoved = computed(() =>
  Object.values(cards).some(c => c.x !== 0 || c.y !== 0),
)

/* ─── Lock-Screen Live Clock, Current Location & Weather ─── */
const KOREAN_CITIES = [
  { name: '서울특별시', lat: 37.5665, lon: 126.9780 },
  { name: '부산광역시', lat: 35.1796, lon: 129.0756 },
  { name: '인천광역시', lat: 37.4563, lon: 126.7052 },
  { name: '대구광역시', lat: 35.8714, lon: 128.6014 },
  { name: '대전광역시', lat: 36.3504, lon: 127.3845 },
  { name: '광주광역시', lat: 35.1595, lon: 126.8526 },
  { name: '울산광역시', lat: 35.5384, lon: 129.3114 },
  { name: '세종특별자치시', lat: 36.4800, lon: 127.2890 },
  { name: '수원시', lat: 37.2636, lon: 127.0286 },
  { name: '강릉시', lat: 37.7519, lon: 128.8761 },
  { name: '춘천시', lat: 37.8813, lon: 127.7298 },
  { name: '전주시', lat: 35.8242, lon: 127.1480 },
  { name: '경주시', lat: 35.8562, lon: 129.2247 },
  { name: '여수시', lat: 34.7604, lon: 127.6622 },
  { name: '청주시', lat: 36.6424, lon: 127.4890 },
  { name: '천안시', lat: 36.8151, lon: 127.1139 },
  { name: '창원시', lat: 35.2279, lon: 128.6811 },
  { name: '포항시', lat: 36.0190, lon: 129.3435 },
  { name: '제주특별자치도', lat: 33.4996, lon: 126.5312 },
]

function nearestCityName(lat, lon) {
  let best = KOREAN_CITIES[0]
  let bestDist = Infinity
  for (const city of KOREAN_CITIES) {
    const d = (city.lat - lat) ** 2 + (city.lon - lon) ** 2
    if (d < bestDist) {
      bestDist = d
      best = city
    }
  }
  return best.name
}

function describeBackendWeather(condition) {
  const key = String(condition || '').toLowerCase()
  if (key.includes('clear')) return { label: '맑음', kind: 'clear', tone: 'clear' }
  if (key.includes('cloud')) return { label: '구름 많음', kind: 'cloud', tone: 'cloudy' }
  if (key.includes('rain') || key.includes('drizzle')) return { label: '비', kind: 'rain', tone: 'rain' }
  if (key.includes('snow')) return { label: '눈', kind: 'snow', tone: 'snow' }
  if (key.includes('thunder')) return { label: '뇌우', kind: 'rain', tone: 'rain' }
  if (key.includes('mist') || key.includes('fog') || key.includes('haze') || key.includes('dust')) {
    return { label: '안개', kind: 'cloud', tone: 'cloudy' }
  }
  return { label: '맑음', kind: 'clear', tone: 'clear' }
}

const nowTime = ref(new Date())
const weather = reactive({
  location: '서울특별시',
  temp: 12,
  high: 15,
  low: 5,
  rainProb: 10,
  label: '맑음',
  kind: 'clear',
  tone: 'clear',
  live: false,
  loading: false,
})

const lockClockText = computed(() => {
  const d = nowTime.value
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
})

const lockDateText = computed(() => {
  const d = nowTime.value
  const days = ['일요일', '월요일', '화요일', '수요일', '목요일', '금요일', '토요일']
  return `${d.getMonth() + 1}월 ${d.getDate()}일 ${days[d.getDay()]}`
})

async function fetchBackendWeather(lat, lon, customLabel = '') {
  if (import.meta.env.MODE === 'test' || !auth.member) return
  weather.loading = true
  try {
    const query = `latitude=${lat.toFixed(4)}&longitude=${lon.toFixed(4)}`
    const data = await auth.request(`/external/weather?${query}`)
    const list = Array.isArray(data?.forecasts) ? data.forecasts : []
    if (!list.length) return
    const nowMs = Date.now()
    const current = list.reduce((best, item) => {
      const diff = Math.abs(Date.parse(item.forecastAt) - nowMs)
      const bestDiff = Math.abs(Date.parse(best.forecastAt) - nowMs)
      return diff < bestDiff ? item : best
    }, list[0])
    const temps = list.map(item => Number(item.temperature)).filter(Number.isFinite)
    const meta = describeBackendWeather(current.weatherCondition)
    weather.location = customLabel || nearestCityName(lat, lon)
    if (Number.isFinite(Number(current.temperature))) {
      weather.temp = Math.round(Number(current.temperature))
    }
    if (temps.length) {
      weather.high = Math.round(Math.max(...temps))
      weather.low = Math.round(Math.min(...temps))
    }
    if (Number.isFinite(Number(current.precipitationProbability))) {
      weather.rainProb = Math.round(Number(current.precipitationProbability))
    }
    weather.label = meta.label
    weather.kind = meta.kind
    weather.tone = meta.tone
    weather.live = true
  } catch {
    // Keep graceful fallback weather if API is unavailable or unconfigured
  } finally {
    weather.loading = false
  }
}

function syncCurrentWeather() {
  if (import.meta.env.MODE === 'test') return
  if (typeof navigator !== 'undefined' && navigator.geolocation?.getCurrentPosition) {
    navigator.geolocation.getCurrentPosition(
      pos => {
        weather.location = nearestCityName(pos.coords.latitude, pos.coords.longitude)
        fetchBackendWeather(pos.coords.latitude, pos.coords.longitude, weather.location)
      },
      () => {
        fetchBackendWeather(37.5665, 126.9780, '서울특별시')
      },
      { timeout: 4500, maximumAge: 300000 },
    )
  } else {
    fetchBackendWeather(37.5665, 126.9780, '서울특별시')
  }
}

let clockTimer = null
onMounted(() => {
  clockTimer = setInterval(() => { nowTime.value = new Date() }, 30000)
  syncCurrentWeather()
})

watch(() => auth.member?.memberId, memberId => {
  if (memberId != null) syncCurrentWeather()
})

let dragId = ''
let startX = 0
let startY = 0
let baseX = 0
let baseY = 0

function focusCard(id) {
  if (!cards[id]) return
  topZ.value += 1
  cards[id].z = topZ.value
  activeCard.value = id
}

function onCardMove(event) {
  if (!dragId || !cards[dragId]) return
  const nx = baseX + (event.clientX - startX)
  const ny = baseY + (event.clientY - startY)
  const maxX = Math.max(360, Math.round(window.innerWidth * 0.72))
  const maxY = Math.max(240, Math.round(window.innerHeight * 0.65))
  cards[dragId].x = Math.max(-maxX, Math.min(maxX, nx))
  cards[dragId].y = Math.max(-maxY, Math.min(maxY, ny))
}

function stopCardDrag() {
  dragId = ''
  window.removeEventListener('pointermove', onCardMove)
  window.removeEventListener('pointerup', stopCardDrag)
}

function startCardDrag(id, event) {
  if (event.target.closest('button, input, a')) return
  focusCard(id)
  dragId = id
  startX = event.clientX
  startY = event.clientY
  baseX = cards[id].x
  baseY = cards[id].y
  window.addEventListener('pointermove', onCardMove)
  window.addEventListener('pointerup', stopCardDrag)
}

const messengerCardRef = ref(null)
const messengerWidth = ref(null)
const messengerHeight = ref(null)
let resizingMessenger = false
let msgResizeStartX = 0
let msgResizeStartY = 0
let msgOriginW = 0
let msgOriginH = 0

function onMessengerResizeMove(event) {
  if (!resizingMessenger) return
  const vw = window.innerWidth || 1280
  const vh = window.innerHeight || 800
  messengerWidth.value = Math.round(Math.max(260, Math.min(Math.min(680, vw - 40), msgOriginW + (event.clientX - msgResizeStartX))))
  messengerHeight.value = Math.round(Math.max(220, Math.min(Math.min(680, vh - 120), msgOriginH + (event.clientY - msgResizeStartY))))
}

function stopMessengerResize() {
  if (!resizingMessenger) return
  resizingMessenger = false
  window.removeEventListener('pointermove', onMessengerResizeMove)
  window.removeEventListener('pointerup', stopMessengerResize)
  window.removeEventListener('pointercancel', stopMessengerResize)
}

function startMessengerResize(event) {
  event.preventDefault()
  event.stopPropagation()
  focusCard('messenger')
  const rect = messengerCardRef.value?.getBoundingClientRect()
  resizingMessenger = true
  msgResizeStartX = event.clientX
  msgResizeStartY = event.clientY
  msgOriginW = messengerWidth.value ?? (rect?.width || 320)
  msgOriginH = messengerHeight.value ?? (rect?.height || 260)
  window.addEventListener('pointermove', onMessengerResizeMove)
  window.addEventListener('pointerup', stopMessengerResize)
  window.addEventListener('pointercancel', stopMessengerResize)
}

function resetCards() {
  Object.values(cards).forEach(c => { c.x = 0; c.y = 0 })
  messengerWidth.value = null
  messengerHeight.value = null
}

function cardStyle(id) {
  const c = cards[id]
  const style = {
    zIndex: c.z,
    transform: c.x || c.y ? `translate3d(${c.x}px, ${c.y}px, 0)` : undefined,
  }
  if (id === 'messenger') {
    if (messengerWidth.value != null) style.width = `${messengerWidth.value}px`
    if (messengerHeight.value != null) {
      style.height = `${messengerHeight.value}px`
      style.flex = 'none'
    }
  }
  return style
}

onBeforeUnmount(() => {
  stopCardDrag()
  stopMessengerResize()
  clearInterval(clockTimer)
})

const totalLandmarkCount = Object.keys(REGION_LANDMARK_MAP).length
const tripCount = computed(() => savedTrips.value?.length || 0)
const rewardCount = computed(() => {
  const list = readLocal(visitRewardsKey, [])
  return Array.isArray(list) ? list.length : 0
})
const rewardPct = computed(() => Math.min(100, Math.max(10, Math.round((rewardCount.value / totalLandmarkCount) * 100))))

const base = import.meta.env.BASE_URL
const clockWaterSurface = `${base}places/clock-water-surface.jpg`
const exploreSpots = [
  { name: '성산일출봉', region: '제주', img: `${base}places/seongsan-croquis.jpg`, pos: 'center 50%', to: '/explore?keyword=제주' },
  { name: '경복궁', region: '서울', img: `${base}places/gyeongbokgung-croquis.jpg`, pos: 'center 48%', to: '/explore?keyword=서울' },
  { name: '해운대', region: '부산', img: `${base}places/haeundae-croquis.jpg`, pos: 'center 50%', to: '/explore?keyword=부산' },
  { name: '전주 한옥마을', region: '전주', img: `${base}places/hanok-croquis.jpg`, pos: 'center 48%', to: '/explore?keyword=전주' },
]

function openSearch() {
  const q = searchQuery.value.trim()
  router.push({ path: '/explore', query: q ? { keyword: q } : {} })
}

function focusChat(initial = '') {
  focusCard('messenger')
  inlineChatRef.value?.focusInput(initial)
}

defineExpose({ focusChat })
</script>

<template>
  <div class="y2k-desk">
    <!-- ═══════════ COLUMN 1 (LEFT): Lime Notice + Draggable Photo Explorer Window ═══════════ -->
    <div class="y2k-col y2k-col--left">
      <!-- Top Notification Pill with user's Pixel Minimi Avatar -->
      <RouterLink to="/account" class="y2k-notice" title="제어판에서 픽셀 미니미와 테마를 바꿀 수 있어요">
        <span class="y2k-notice__avatar">
          <OsPixelSprites :kind="theme.avatar" :size="26"/>
        </span>
        <span class="y2k-notice__body">
          <span class="y2k-notice__top">
            <strong>TRIPBIT's Notice</strong>
            <span class="os-mono">NOW</span>
          </span>
          <span class="y2k-notice__msg">
            {{ auth.member ? `${auth.member.nickname}님의 여행 문서 ${tripCount}건 · 창을 드래그해 배치해 보세요!` : '물결·우주·도트로 완성한 나만의 여행 데스크톱 ✨' }}
          </span>
        </span>
        <OsIcon name="folder" :size="18"/>
      </RouterLink>

      <!-- Draggable Glossy Aqua Browser Window: Explore.app -->
      <section
        class="y2k-win y2k-browser"
        :class="{ 'is-focused': activeCard === 'explore' }"
        :style="cardStyle('explore')"
        aria-labelledby="tripbit-os-title"
        @pointerdown="focusCard('explore')"
      >
        <header class="y2k-win__bar is-draggable" @pointerdown="startCardDrag('explore', $event)">
          <span class="y2k-dots" aria-hidden="true">
            <i class="dot-coral"/><i class="dot-lime"/><i class="dot-aqua"/>
          </span>
          <form class="y2k-browser__search" role="search" aria-label="빠른 여행지 검색" @submit.prevent="openSearch">
            <OsIcon name="search" :size="11"/>
            <input
              v-model="searchQuery"
              type="search"
              maxlength="100"
              placeholder="여행지 검색 (제주, 서울, 강릉…)"
              aria-label="여행지 검색어"
            >
            <button type="submit" aria-label="검색 실행" class="y2k-browser__go">♥</button>
          </form>
        </header>

        <!-- Cosmic Starry Banner inside Browser -->
        <div class="y2k-browser__banner">
          <span class="y2k-browser__sub">Select your destination with</span>
          <h1 id="tripbit-os-title" class="y2k-browser__h1">TRIPBIT</h1>
          <span class="y2k-browser__caption">클릭하면 여행 탐색기에서 바로 열려요</span>
          <svg class="y2k-banner-stars" viewBox="0 0 120 72" aria-hidden="true">
            <circle cx="88" cy="24" r="18" fill="rgba(255,255,255,.22)"/>
            <path d="M88 6 L92 20 L106 24 L92 28 L88 42 L84 28 L70 24 L84 20 Z" fill="#ffffff"/>
            <path d="M46 12 L48 18 L54 20 L48 22 L46 28 L44 22 L38 20 L44 18 Z" fill="#e9ff6e"/>
            <rect x="24" y="42" width="4" height="4" fill="#ffffff"/>
            <rect x="104" y="50" width="4" height="4" fill="#e9ff6e"/>
          </svg>
        </div>

        <!-- 2x2 Cohesive Regional Destination Photo Grid -->
        <div class="y2k-photo-grid">
          <RouterLink
            v-for="spot in exploreSpots"
            :key="spot.name"
            :to="spot.to"
            class="y2k-photo-tile"
            :class="{ 'is-picked': selectedSpot === spot.name }"
            @mouseenter="selectedSpot = spot.name"
          >
            <img :src="spot.img" :alt="spot.name" :style="{ objectPosition: spot.pos }" loading="lazy">
            <div class="y2k-photo-tile__scrim" aria-hidden="true" />
            <div class="y2k-photo-tile__caption">
              <span class="y2k-photo-tile__region">{{ spot.region }}</span>
              <strong class="y2k-photo-tile__name">{{ spot.name }}</strong>
            </div>
            <span class="y2k-photo-tile__check" aria-hidden="true">✓</span>
          </RouterLink>
        </div>

        <!-- Glossy Browser Footer -->
        <footer class="y2k-browser__foot">
          <div class="y2k-browser__icons" aria-hidden="true">
            <OsIcon name="refresh" :size="13"/>
            <OsIcon name="pin" :size="13"/>
            <OsIcon name="heart" :size="13"/>
          </div>
          <button type="button" class="y2k-gloss-oval" @click="openSearch">
            explore →
          </button>
        </footer>
      </section>
    </div>

    <!-- ═══════════ COLUMN 2 (CENTER): Draggable AI Share Card + Floating Pill + Desktop Icons ═══════════ -->
    <div class="y2k-col y2k-col--center">
      <!-- Draggable Glossy Share/Planner Card Window -->
      <section
        class="y2k-win y2k-planner-card"
        :class="{ 'is-focused': activeCard === 'planner' }"
        :style="cardStyle('planner')"
        aria-label="AI 여행 플래너 빠른 시작"
        @pointerdown="focusCard('planner')"
      >
        <header class="y2k-planner-card__top is-draggable" @pointerdown="startCardDrag('planner', $event)">
          <div class="y2k-planner-card__meta">
            <span class="y2k-hearts" aria-hidden="true">♡ ♡ ♡</span>
            <button
              type="button"
              class="y2k-star-bookmarks-btn"
              title="찜한 관광지 목록 보기"
              aria-label="찜한 관광지 목록 보기"
              @click.stop="openBookmarksPopup"
            >
              <OsPixelSprites kind="starburst" :size="24"/>
            </button>
          </div>
          <div class="y2k-planner-card__pill">
            <span class="y2k-planner-card__badge">
              <OsIcon name="planner" :size="20"/>
            </span>
            <div>
              <strong>AI Planner</strong>
              <small>“TRIPBIT OS”가 맞춤 여행 항로를 설계합니다</small>
            </div>
          </div>
        </header>

        <div class="y2k-planner-card__body">
          <div class="y2k-q-bar">Q. 어떤 분위기의 여행을 떠나고 싶나요? ✨</div>
          <div class="y2k-lime-note">
            성향 8문항을 체크하면 AI가 동선과 날씨까지 고려한 일정을 바로 제안하고, 내 여행 문서에 저장해 드려요.
          </div>

          <!-- Minimal Slim Transparent Smartphone Lock-Screen over Translucent Water Surface Stage -->
          <div class="y2k-lockscreen" aria-label="현재 위치 및 실시간 날씨 잠금화면">
            <img
              class="y2k-lockscreen__water"
              :src="clockWaterSurface"
              alt=""
              aria-hidden="true"
              draggable="false"
            >
            <div class="y2k-lockscreen__top-veil" aria-hidden="true" />

            <div class="y2k-lockscreen__inner">
              <!-- Centered Minimal Transparent Lock-Screen Stack -->
              <div class="ls-center">
                <button
                  type="button"
                  class="ls-loc-btn"
                  :disabled="weather.loading"
                  title="현재 위치 날씨 새로고침"
                  @click.stop="syncCurrentWeather"
                >
                  <svg class="ls-pin-svg" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                    <path d="M8 14s4.5-4.1 4.5-7.6a4.5 4.5 0 1 0-9 0C3.5 9.9 8 14 8 14Z" stroke="currentColor" stroke-width="1.2"/>
                    <circle cx="8" cy="6.4" r="1.5" stroke="currentColor" stroke-width="1.2"/>
                  </svg>
                  <span class="ls-city">{{ weather.location }}</span>
                </button>

                <span class="ls-date">{{ lockDateText }}</span>
                <span class="ls-clock os-mono">{{ lockClockText }}</span>

                <div class="ls-hairline" aria-hidden="true"/>

                <div class="ls-weather-row">
                  <svg v-if="weather.kind === 'clear'" class="ls-w-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                    <circle cx="12" cy="12" r="4.2" stroke="currentColor" stroke-width="1.3"/>
                    <path d="M12 2.8v2.2M12 19v2.2M4.8 12H2.6M21.4 12h-2.2M6.2 6.2 4.7 4.7M19.3 19.3l-1.5-1.5M17.8 6.2l1.5-1.5M4.7 19.3l1.5-1.5" stroke="currentColor" stroke-width="1.2" stroke-linecap="round"/>
                  </svg>
                  <svg v-else-if="weather.kind === 'rain'" class="ls-w-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                    <path d="M6.5 14.5h11a3.5 3.5 0 0 0 .5-6.96A5 5 0 0 0 8.2 6.8a3.8 3.8 0 0 0-1.7 7.7Z" stroke="currentColor" stroke-width="1.3" stroke-linejoin="round"/>
                    <path d="M9 17.5 8 20.5M13 17.5 12 20.5M17 17.5 16 20.5" stroke="currentColor" stroke-width="1.2" stroke-linecap="round"/>
                  </svg>
                  <svg v-else-if="weather.kind === 'snow'" class="ls-w-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                    <path d="M12 3v18M4.2 7.5l15.6 9M19.8 7.5l-15.6 9" stroke="currentColor" stroke-width="1.2" stroke-linecap="round"/>
                  </svg>
                  <svg v-else class="ls-w-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                    <path d="M6.5 16.5h11a3.5 3.5 0 0 0 .5-6.96A5 5 0 0 0 8.2 8.8a3.8 3.8 0 0 0-1.7 7.7Z" stroke="currentColor" stroke-width="1.3" stroke-linejoin="round"/>
                  </svg>
                  <strong class="ls-temp os-mono">{{ weather.temp }}°</strong>
                  <span class="ls-cond">{{ weather.label }}</span>
                </div>

                <div class="ls-sub-row os-mono">
                  <span>최고 {{ weather.high }}°</span>
                  <span class="ls-dot" aria-hidden="true">·</span>
                  <span>최저 {{ weather.low }}°</span>
                  <span class="ls-dot" aria-hidden="true">·</span>
                  <span>강수 {{ weather.rainProb }}%</span>
                </div>
              </div>

              <span class="ls-home-bar" aria-hidden="true"/>
            </div>
          </div>
        </div>

        <!-- Iconic 2-way Split Footer -->
        <footer class="y2k-planner-card__actions">
          <RouterLink to="/travel-test" class="y2k-split-btn">성향 진단</RouterLink>
          <RouterLink to="/planner" class="y2k-split-btn y2k-split-btn--accept">AI 플래너 시작</RouterLink>
        </footer>
      </section>

      <button v-if="hasMoved" type="button" class="y2k-pill-reset y2k-pill-reset--solo" title="창 위치 초기화" @click="resetCards">
        창 위치 초기화
      </button>
    </div>

    <!-- ═══════════ COLUMN 3 (RIGHT): Draggable Cosmic Wave Player + Draggable Lime Messenger ═══════════ -->
    <div class="y2k-col y2k-col--right">
      <!-- Draggable Silver-White Portable Earphone Music Player Widget -->
      <section
        class="y2k-wave-card"
        :class="{ 'is-focused': activeCard === 'wave' }"
        :style="cardStyle('wave')"
        aria-label="여행 지도 및 수집 현황"
        @pointerdown="focusCard('wave')"
      >
        <header class="y2k-wave-card__head is-draggable" @pointerdown="startCardDrag('wave', $event)">
          <span class="y2k-wave-card__title">
            <span class="y2k-earphone-badge" aria-hidden="true">
              <svg viewBox="0 0 20 20" fill="none">
                <path d="M3.5 11.5v-1.2a6.5 6.5 0 0 1 13 0v1.2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/>
                <rect x="2.5" y="10.8" width="3.2" height="5.4" rx="1.6" fill="currentColor"/>
                <rect x="14.3" y="10.8" width="3.2" height="5.4" rx="1.6" fill="currentColor"/>
              </svg>
            </span>
            <span class="os-kicker y2k-wave-card__kicker">TRIPBIT AUDIO · PLAYER</span>
          </span>
          <span class="y2k-wave-card__right">
            <span class="y2k-speaker-dots" aria-hidden="true"><i/><i/><i/><i/></span>
            <span class="os-mono y2k-wave-card__count">{{ rewardCount }} / {{ totalLandmarkCount }}</span>
          </span>
        </header>

        <!-- Glowing Aurora / Spectrum Audio Wave Music Player Visualizer -->
        <AudioWaveVisualizer />

        <div class="y2k-wave-track">
          <div class="y2k-wave-track__copy">
            <strong class="y2k-wave-track__title">{{ audio.currentTrack.title }}</strong>
            <small class="y2k-wave-track__sub">{{ audio.currentTrack.subtitle }}</small>
          </div>
          <div class="y2k-wave-track__switch" role="group" aria-label="배경음악 트랙 변경">
            <button
              type="button"
              class="y2k-wave-step"
              title="이전 BGM 트랙"
              aria-label="이전 BGM 트랙"
              @click.stop="audio.prevTrack()"
            >‹</button>
            <span class="y2k-wave-eq os-mono">{{ audio.currentTrack.badge }}</span>
            <button
              type="button"
              class="y2k-wave-step"
              title="다음 BGM 트랙"
              aria-label="다음 BGM 트랙"
              @click.stop="audio.nextTrack()"
            >›</button>
          </div>
        </div>

        <div class="y2k-wave-card__meter">
          <div class="y2k-wave-slider-wrap" title="바를 옮겨 파형 색상·모양과 재생 구간을 바꿔 보세요">
            <div class="y2k-wave-bar" aria-hidden="true">
              <span
                class="y2k-wave-bar__fill"
                :style="{ width: `${audio.wavePosition}%`, background: waveBarGradient }"
              >
                <i class="y2k-wave-bar__knob" />
              </span>
            </div>
            <input
              class="y2k-wave-range"
              type="range"
              min="0"
              max="100"
              step="0.5"
              :value="audio.wavePosition"
              aria-label="오디오 파형 및 재생 위치 조절 바"
              @pointerdown.stop="audio.beginScrub()"
              @pointerup.stop="audio.endScrub()"
              @change="audio.endScrub()"
              @input="onWaveBarInput"
            >
          </div>
          <div class="y2k-wave-times os-mono">
            <span>{{ audio.formattedCurrentTime }} / {{ audio.formattedDuration }}</span>
            <span>{{ wavePaletteLabel }} · {{ Math.round(audio.wavePosition) }}%</span>
          </div>
        </div>

        <div class="y2k-wave-card__controls">
          <RouterLink to="/collection" class="y2k-wave-btn" title="수집품 보관함">◀◀ 보관함</RouterLink>
          <RouterLink :to="{ path: '/collection', query: { view: 'map' } }" class="y2k-wave-btn y2k-wave-btn--play" title="수집품 지도 보기">▶ 지도 보기</RouterLink>
          <RouterLink to="/records" class="y2k-wave-btn" title="여행 일기">일기 ▶▶</RouterLink>
        </div>
      </section>

      <!-- Draggable & Resizable Y2K Lime-Bubble Messenger Window: TRIPBOT.chat (Inline AI Chatbot) -->
      <section
        ref="messengerCardRef"
        class="y2k-win y2k-messenger"
        :class="{ 'is-focused': activeCard === 'messenger' }"
        :style="cardStyle('messenger')"
        aria-label="TRIPBOT 바로 질문하기"
        @pointerdown="focusCard('messenger')"
      >
        <header class="y2k-win__bar y2k-messenger__bar is-draggable" @pointerdown="startCardDrag('messenger', $event)">
          <span class="y2k-messenger__title">
            <OsIcon name="assistant" :size="16"/>
            TRIPBOT.chat · 바로 질문하기
          </span>
          <OsPixelSprites kind="bubble" mood="heart" :size="20"/>
        </header>

        <TripiChat ref="inlineChatRef" inline />

        <div
          class="y2k-messenger__resize"
          title="드래그해 채팅창 크기 조절"
          aria-label="채팅창 크기 조절"
          @pointerdown="startMessengerResize"
        />
      </section>
    </div>

    <!-- Bookmarks Popup triggered by AI Planner's Star -->
    <div
      v-if="bookmarksOpen"
      class="os-backdrop y2k-bm-backdrop"
      role="presentation"
      @click.self="bookmarksOpen = false"
    >
      <section class="os-subwindow y2k-bm-modal" role="dialog" aria-modal="true" aria-label="찜한 관광지 목록">
        <header class="os-subwindow__bar">
          <span class="y2k-bm-title">
            <OsPixelSprites kind="starburst" :size="16"/>
            <span>찜한 관광지 목록</span>
          </span>
          <button type="button" class="os-btn os-btn--ghost os-btn--sm y2k-bm-close" aria-label="닫기" @click="bookmarksOpen = false">
            <OsIcon name="close" :size="13"/>
          </button>
        </header>
        <div class="os-subwindow__body y2k-bm-body">
          <div v-if="!auth.member" class="os-empty y2k-bm-empty">
            <OsPixelSprites kind="starburst" :size="36"/>
            <p>로그인하면 찜한 관광지 목록을 바로 확인할 수 있어요.</p>
            <RouterLink class="os-btn os-btn--primary os-btn--sm" to="/login" @click="bookmarksOpen = false">로그인하기</RouterLink>
          </div>
          <p v-else-if="bookmarksLoading" class="os-meta" role="status">찜한 목록을 불러오는 중이에요...</p>
          <div v-else-if="bookmarksError" class="os-alert" role="alert">
            <span>{{ bookmarksError }}</span>
            <button type="button" class="os-btn os-btn--sm" @click="loadBookmarks(bookmarksPage)">다시 시도</button>
          </div>
          <div v-else-if="!bookmarksData?.content?.length" class="os-empty y2k-bm-empty">
            <OsPixelSprites kind="ghost" :size="36"/>
            <p>아직 찜한 관광지가 없어요.</p>
            <RouterLink class="os-btn os-btn--primary os-btn--sm" to="/explore" @click="bookmarksOpen = false">관광지 탐색하러 가기</RouterLink>
          </div>
          <template v-else>
            <ul class="y2k-bm-list">
              <li v-for="item in bookmarksData.content" :key="item.attractionId" class="y2k-bm-item">
                <button type="button" class="y2k-bm-main" @click="openBookmarkedDetail(item.attractionId)">
                  <img v-if="item.thumbnailUrl" class="y2k-bm-thumb" :src="item.thumbnailUrl" alt="" loading="lazy">
                  <span v-else class="y2k-bm-thumb y2k-bm-thumb--empty" aria-hidden="true">
                    <OsIcon name="star" :size="14"/>
                  </span>
                  <span class="y2k-bm-copy">
                    <strong>{{ item.name }}</strong>
                    <small class="os-meta">{{ item.address || '주소 정보 없음' }}</small>
                  </span>
                </button>
                <button
                  type="button"
                  class="os-btn os-btn--ghost os-btn--sm"
                  aria-label="찜 해제"
                  :disabled="bookmarkRemovingId === item.attractionId"
                  @click="removeBookmark(item.attractionId)"
                >
                  <OsIcon name="close" :size="12"/>
                </button>
              </li>
            </ul>
            <nav v-if="bookmarksPage > 0 || bookmarksData.hasNext" class="y2k-bm-pager">
              <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksPage || bookmarksLoading" @click="loadBookmarks(bookmarksPage - 1)">이전</button>
              <span class="os-mono os-meta">{{ bookmarksPage + 1 }}p</span>
              <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksData.hasNext || bookmarksLoading" @click="loadBookmarks(bookmarksPage + 1)">다음</button>
            </nav>
          </template>
        </div>
      </section>
    </div>

    <AttractionDetailModal
      :open="detailModalOpen"
      :attraction-id="detailAttractionId"
      @close="detailModalOpen = false"
      @bookmark-changed="bookmarksOpen && loadBookmarks(bookmarksPage)"
    />
  </div>
</template>

<style scoped>
.y2k-desk {
  width: min(1400px, 100%);
  height: 100%;
  margin: 0 auto;
  padding: 6px 10px;
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1.12fr) minmax(0, 0.96fr);
  gap: 14px;
  align-items: stretch;
  overflow: visible;
}

.y2k-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
}

/* Shared draggable glossy Y2K mini-window */
.y2k-win {
  position: relative;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 12px;
  background: rgba(255, 255, 255, .91);
  backdrop-filter: blur(14px);
  box-shadow: var(--os-shadow);
  overflow: hidden;
  display: flex;
  flex-direction: column;
  min-height: 0;
  transition: box-shadow var(--os-fast), border-color var(--os-fast);
}
.y2k-win.is-focused {
  border-color: var(--os-blue-500);
  box-shadow: 0 0 0 1px rgba(255, 255, 255, .9) inset, 0 22px 46px -14px rgba(17, 34, 71, .42);
}

.is-draggable { cursor: grab; user-select: none; }
.is-draggable:active { cursor: grabbing; }

.y2k-win__bar {
  display: flex; align-items: center; gap: 8px; height: 30px; padding: 0 9px;
  background: var(--os-titlebar-bg); color: var(--os-white);
  border-bottom: 1px solid var(--os-blue-700);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .58);
  flex: none;
}

.y2k-dots { display: inline-flex; gap: 5px; flex: none; }
.y2k-dots i {
  display: block; width: 9px; height: 9px; border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, .8);
}
.dot-coral { background: #ff8ea5; }
.dot-lime { background: #e9ff6e; }
.dot-aqua { background: #7ce8ff; }

/* Top-left Lime Notice Pill (intentionally narrower than the browser window below) */
.y2k-notice {
  align-self: flex-start;
  width: min(74%, 345px);
  max-width: 100%;
  display: flex; align-items: center; gap: 9px; padding: 7px 11px;
  border: 1.5px solid var(--os-lime-border); border-radius: 12px;
  background: linear-gradient(180deg, rgba(251, 255, 212, .96) 0%, rgba(235, 255, 138, .92) 100%);
  box-shadow: inset 0 1px 0 #ffffff, 0 8px 18px -10px rgba(24, 58, 138, .3);
  color: var(--os-ink); text-decoration: none; flex: none;
  transition: transform var(--os-fast);
}
.y2k-notice:hover { transform: translateY(-1px); text-decoration: none; }
.y2k-notice__avatar {
  width: 32px; height: 32px; border-radius: 999px;
  display: grid; place-items: center; overflow: hidden;
  background: var(--os-white); border: 1.5px solid var(--os-line-dark); flex: none;
}
.y2k-notice__body { flex: 1; min-width: 0; display: grid; gap: 1px; }
.y2k-notice__top { display: flex; justify-content: space-between; font-size: 10.5px; color: var(--os-ink-2); }
.y2k-notice__top strong { color: var(--os-ink); font-size: 11.5px; }
.y2k-notice__msg { font-size: 11px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

/* Left Browser Window */
.y2k-browser { flex: 1; width: 100%; }
.y2k-browser__search {
  flex: 1; display: flex; align-items: center; gap: 5px; height: 20px; padding: 0 7px;
  border-radius: 999px; background: rgba(255, 255, 255, .92); color: var(--os-ink);
}
.y2k-browser__search input {
  flex: 1; min-width: 0; height: 100%; border: 0; padding: 0;
  background: transparent; font-size: 11px; box-shadow: none;
}
.y2k-browser__search input:focus { box-shadow: none; }
.y2k-browser__go { border: 0; background: transparent; padding: 0; color: var(--os-blue-600); font-size: 11px; line-height: 1; }

.y2k-browser__banner {
  position: relative; padding: 10px 14px 9px;
  background: linear-gradient(135deg, #2d62d8 0%, #5a94f6 58%, #98c7ff 100%);
  color: var(--os-white); overflow: hidden; flex: none;
}
.y2k-browser__sub { display: block; font-size: 10.5px; opacity: .9; }
.y2k-browser__h1 {
  font-family: var(--os-font-display); font-size: 24px; font-weight: 800;
  letter-spacing: .04em; line-height: 1.08; color: var(--os-white);
  text-shadow: 0 2px 10px rgba(17, 34, 71, .35);
}
.y2k-browser__caption { display: block; margin-top: 2px; font-size: 11px; color: var(--os-lime-soft); }
.y2k-banner-stars { position: absolute; right: 6px; top: 4px; width: 104px; height: 64px; pointer-events: none; }

.y2k-photo-grid {
  flex: 1;
  min-height: 0;
  padding: 10px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  grid-template-rows: repeat(2, minmax(0, 1fr));
  gap: 10px;
  background: linear-gradient(180deg, #f3f9ff 0%, #e9f3ff 100%);
}
.y2k-photo-tile {
  position: relative;
  border: 1.5px solid rgba(17, 34, 71, .16);
  border-radius: 10px;
  overflow: hidden;
  background: #ffffff;
  box-shadow: 0 6px 14px -10px rgba(17, 34, 71, .22);
  text-decoration: none;
  transition: transform var(--os-fast), box-shadow var(--os-fast), border-color var(--os-fast);
}
.y2k-photo-tile:hover,
.y2k-photo-tile.is-picked {
  border-color: var(--os-blue-500);
  box-shadow: 0 10px 20px -10px rgba(47, 105, 228, .35);
}
.y2k-photo-tile img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform var(--os-mid) var(--os-ease);
}
.y2k-photo-tile:hover img { transform: scale(1.05); }
.y2k-photo-tile__scrim {
  position: absolute;
  inset: auto 0 0 0;
  height: 30%;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0) 0%, rgba(246, 251, 255, .82) 100%);
  pointer-events: none;
}
.y2k-photo-tile__caption {
  position: absolute;
  left: 8px;
  right: 8px;
  bottom: 8px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  width: fit-content;
  max-width: calc(100% - 16px);
  padding: 3px 9px 3px 4px;
  border-radius: 999px;
  border: 1px solid rgba(47, 105, 228, .22);
  background: rgba(255, 255, 255, .92);
  backdrop-filter: blur(6px);
}
.y2k-photo-tile__region {
  flex: none;
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--os-blue-600);
  color: #ffffff;
  font-size: 10px;
  font-weight: 800;
  line-height: 1.2;
}
.y2k-photo-tile__name {
  color: var(--os-ink);
  font-size: 12px;
  font-weight: 800;
  letter-spacing: -0.01em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.y2k-photo-tile__check {
  position: absolute; top: 7px; right: 7px; width: 20px; height: 20px; border-radius: 999px;
  display: grid; place-items: center; background: var(--os-blue-500); color: var(--os-white);
  border: 1.5px solid var(--os-white); font-size: 10.5px; font-weight: 800;
  opacity: 0; transform: scale(.8); transition: opacity var(--os-fast), transform var(--os-fast);
}
.y2k-photo-tile:hover .y2k-photo-tile__check,
.y2k-photo-tile.is-picked .y2k-photo-tile__check { opacity: 1; transform: scale(1); }

.y2k-browser__foot {
  display: flex; align-items: center; justify-content: space-between;
  padding: 7px 10px; border-top: 1px solid var(--os-line-soft); background: var(--os-white); flex: none;
}
.y2k-browser__icons { display: inline-flex; gap: 8px; color: var(--os-blue-600); }
.y2k-gloss-oval {
  height: 26px; padding: 0 18px; border: 1px solid var(--os-blue-700); border-radius: 999px;
  background: var(--os-btn-primary-gloss); color: var(--os-white);
  font-family: var(--os-font-display); font-size: 12px; font-weight: 700;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .6), 0 3px 8px rgba(47, 105, 228, .3);
}
.y2k-gloss-oval:hover { filter: brightness(1.08); }

/* Center Share/Planner Card */
.y2k-planner-card { flex: 1; }
.y2k-planner-card__top {
  padding: 8px 12px 10px;
  background: linear-gradient(180deg, #b8d8ff 0%, #eaf4ff 100%);
  border-bottom: 1px solid var(--os-line);
  display: grid; gap: 6px;
}
.y2k-planner-card__meta { display: flex; justify-content: space-between; align-items: center; }
.y2k-hearts { font-size: 11px; letter-spacing: 3px; color: var(--os-blue-600); font-weight: 700; }
.y2k-star-bookmarks-btn {
  display: inline-grid;
  place-items: center;
  padding: 2px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  transition: transform var(--os-fast), filter var(--os-fast);
}
.y2k-star-bookmarks-btn:hover {
  transform: scale(1.18) rotate(-8deg);
  filter: drop-shadow(0 2px 6px rgba(240, 90, 120, 0.45));
}
.y2k-bm-backdrop { z-index: 760; }
.y2k-bm-modal {
  width: min(460px, 100%);
  max-height: min(80vh, 560px);
  display: flex;
  flex-direction: column;
}
.y2k-bm-title { display: inline-flex; align-items: center; gap: 6px; }
.y2k-bm-close { color: var(--os-white); min-height: 22px; padding: 0 5px; }
.y2k-bm-body { overflow: auto; display: grid; gap: 10px; }
.y2k-bm-empty { padding: 24px 12px; }
.y2k-bm-list { list-style: none; display: grid; gap: 6px; }
.y2k-bm-item {
  display: flex; align-items: center; gap: 6px; padding: 6px 8px;
  border: 1px solid var(--os-line); border-radius: var(--os-radius);
  background: var(--os-white);
}
.y2k-bm-item:hover { border-color: var(--os-blue-400); background: var(--os-sky-25); }
.y2k-bm-main {
  flex: 1; min-width: 0; display: flex; align-items: center; gap: 9px;
  padding: 0; border: 0; background: transparent; text-align: left;
}
.y2k-bm-thumb {
  width: 44px; height: 34px; border-radius: var(--os-radius-xs);
  border: 1px solid var(--os-line); object-fit: cover; flex: none; background: var(--os-sky-50);
}
.y2k-bm-thumb--empty { display: grid; place-items: center; color: var(--os-blue-600); }
.y2k-bm-copy { display: grid; min-width: 0; }
.y2k-bm-copy strong { font-size: 13px; color: var(--os-ink); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.y2k-bm-copy small { font-size: 11px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.y2k-bm-pager { display: flex; align-items: center; justify-content: center; gap: 8px; }
.y2k-planner-card__pill {
  display: flex; align-items: center; gap: 10px; padding: 6px 12px;
  border: 1px solid rgba(255, 255, 255, .9); border-radius: 999px;
  background: linear-gradient(180deg, #ffffff 0%, #e5f1ff 100%);
  box-shadow: inset 0 1px 0 #fff, 0 3px 8px rgba(33, 81, 196, .14);
}
.y2k-planner-card__badge {
  width: 30px; height: 30px; border-radius: 999px; display: grid; place-items: center; background: var(--os-blue-500);
}
.y2k-planner-card__pill strong { display: block; font-size: 15px; color: var(--os-blue-700); line-height: 1.15; }
.y2k-planner-card__pill small { display: block; font-size: 11px; color: var(--os-ink-2); }

.y2k-planner-card__body {
  flex: 1; min-height: 0; padding: 10px 12px; display: flex; flex-direction: column; gap: 8px;
}
.y2k-q-bar {
  padding: 5px 10px; border-radius: 4px;
  background: linear-gradient(90deg, #4b82ea 0%, #86baff 100%);
  color: var(--os-white); font-size: 12px; font-weight: 700;
}
.y2k-lime-note {
  padding: 8px 10px; border: 1px solid var(--os-lime-border); border-radius: 6px;
  background: var(--os-lime-soft); color: var(--os-ink); font-size: 12px; line-height: 1.45; font-weight: 600;
}

/* ─── Minimal Slim Transparent Smartphone Lock-Screen over Translucent Water Surface ─── */
.y2k-lockscreen {
  position: relative;
  flex: 1;
  min-height: 210px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 10px;
  overflow: hidden;
  background: linear-gradient(155deg, #14378c 0%, #256de4 38%, #48bdf8 72%, #a8f1ff 100%);
}

.y2k-lockscreen__water {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  max-width: none;
  max-height: none;
  object-fit: cover;
  object-position: center 62%;
  transform-origin: center center;
  opacity: 0.86;
  pointer-events: none;
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.14) 0%, rgba(0, 0, 0, 0.56) 36%, rgba(0, 0, 0, 0.92) 68%, #000000 100%);
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.14) 0%, rgba(0, 0, 0, 0.56) 36%, rgba(0, 0, 0, 0.92) 68%, #000000 100%);
  animation: ls-water-breathe 13s ease-in-out infinite;
}

.y2k-lockscreen__top-veil {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    radial-gradient(ellipse 84% 46% at 50% -4%, rgba(255, 255, 255, 0.72) 0%, rgba(240, 250, 255, 0.44) 36%, rgba(196, 236, 255, 0.14) 68%, transparent 100%),
    radial-gradient(circle at 84% 12%, rgba(255, 255, 255, 0.62) 0%, rgba(226, 247, 255, 0.24) 38%, transparent 68%),
    radial-gradient(circle at 18% 14%, rgba(255, 255, 255, 0.34) 0%, rgba(210, 240, 255, 0.12) 34%, transparent 62%),
    linear-gradient(180deg, rgba(255, 255, 255, 0.26) 0%, rgba(37, 109, 228, 0.16) 40%, rgba(72, 189, 248, 0.03) 66%, rgba(255, 255, 255, 0) 100%);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.65);
}

@keyframes ls-water-breathe {
  0%, 100% { transform: scale(1.04) translate3d(0, 0, 0); opacity: 0.85; }
  50% { transform: scale(1.08) translate3d(-0.8%, -0.5%, 0); opacity: 0.93; }
}

@media (prefers-reduced-motion: reduce) {
  .y2k-lockscreen__water {
    animation: none;
    transform: scale(1.02);
  }
}

.y2k-lockscreen__inner {
  position: relative;
  z-index: 1;
  height: 100%;
  padding: 16px 16px 10px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  color: #ffffff;
}

.ls-center {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  text-align: center;
  background: transparent;
}

.ls-loc-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 4px;
  border: 0;
  background: transparent;
  color: rgba(255, 255, 255, .94);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.04em;
  text-shadow: 0 1px 8px rgba(12, 28, 72, .38);
  cursor: pointer;
  transition: opacity var(--os-fast);
}

.ls-loc-btn:hover:not(:disabled) {
  opacity: .78;
}

.ls-pin-svg {
  width: 13px;
  height: 13px;
  flex: none;
}

.ls-date {
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 0.06em;
  color: rgba(255, 255, 255, .82);
  text-shadow: 0 1px 6px rgba(12, 28, 72, .32);
}

.ls-clock {
  font-size: clamp(40px, 4.1vw, 52px);
  font-weight: 300;
  line-height: 1.05;
  letter-spacing: 0.02em;
  color: #ffffff;
  text-shadow: 0 4px 18px rgba(10, 24, 68, .28);
}

.ls-hairline {
  width: 44px;
  height: 1px;
  margin: 5px 0 4px;
  background: rgba(255, 255, 255, .42);
}

.ls-weather-row {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: transparent;
}

.ls-w-svg {
  width: 21px;
  height: 21px;
  color: #ffffff;
  filter: drop-shadow(0 1px 6px rgba(12, 28, 72, .3));
}

.ls-temp {
  font-size: 24px;
  font-weight: 400;
  line-height: 1;
  letter-spacing: -0.02em;
  color: #ffffff;
  text-shadow: 0 2px 10px rgba(12, 28, 72, .32);
}

.ls-cond {
  font-size: 13px;
  font-weight: 400;
  color: rgba(255, 255, 255, .92);
  text-shadow: 0 1px 6px rgba(12, 28, 72, .3);
}

.ls-sub-row {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 2px;
  background: transparent;
  font-size: 10.5px;
  font-weight: 400;
  letter-spacing: 0.03em;
  color: rgba(255, 255, 255, .82);
  text-shadow: 0 1px 6px rgba(12, 28, 72, .28);
}

.ls-dot {
  opacity: .55;
}

.ls-home-bar {
  width: 68px;
  height: 2px;
  border-radius: 999px;
  background: rgba(255, 255, 255, .52);
  margin-top: 6px;
}

.y2k-planner-card__actions {
  display: grid; grid-template-columns: 1fr 1fr; border-top: 1px solid var(--os-line); flex: none;
}
.y2k-split-btn {
  display: grid; place-items: center; height: 38px;
  background: var(--os-white); color: var(--os-ink); font-size: 13px; font-weight: 700; text-decoration: none;
  transition: filter var(--os-fast);
}
.y2k-split-btn:first-child { border-right: 1px solid var(--os-line); }
.y2k-split-btn--accept { background: var(--os-btn-lime-gloss); color: var(--os-ink); font-weight: 800; }
.y2k-split-btn:hover { filter: brightness(.97); text-decoration: none; }

.y2k-pill-reset {
  height: 26px; padding: 0 12px; border: 1px solid var(--os-lime-border); border-radius: 999px;
  background: var(--os-lime-soft); color: var(--os-ink); font-size: 11px; font-weight: 750;
}
.y2k-pill-reset--solo {
  align-self: center;
  flex: none;
  box-shadow: 0 6px 14px -6px rgba(24, 58, 138, .28);
}

/* Right Column: Metallic Silver-White Portable Earphone Player + Messenger */
.y2k-wave-card {
  position: relative;
  padding: 12px 14px;
  border: 1.5px solid #c7d0dc;
  border-radius: 16px;
  background: linear-gradient(155deg, #ffffff 0%, #f2f4f8 46%, #e2e7ef 86%, #f6f8fb 100%);
  box-shadow:
    inset 0 1.5px 0 rgba(255, 255, 255, .98),
    inset 0 -2px 0 rgba(148, 163, 184, .28),
    0 14px 28px -16px rgba(15, 23, 42, .26);
  color: #1e293b;
  display: grid;
  gap: 9px;
  flex: none;
}
.y2k-wave-card.is-focused {
  border-color: #94a3b8;
  box-shadow:
    inset 0 1.5px 0 #ffffff,
    0 18px 34px -16px rgba(15, 23, 42, .34);
}
.y2k-wave-card__head { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.y2k-wave-card__title { display: inline-flex; align-items: center; gap: 7px; }
.y2k-earphone-badge {
  width: 24px;
  height: 24px;
  border-radius: 999px;
  display: grid;
  place-items: center;
  border: 1px solid #cbd5e1;
  background: linear-gradient(180deg, #ffffff 0%, #e2e8f0 100%);
  color: #334155;
  box-shadow: inset 0 1px 0 #ffffff, 0 2px 4px rgba(15, 23, 42, .08);
}
.y2k-earphone-badge svg { width: 14px; height: 14px; }
.y2k-wave-card__kicker { color: #475569; letter-spacing: 0.08em; }
.y2k-wave-card__right { display: inline-flex; align-items: center; gap: 8px; }
.y2k-speaker-dots { display: inline-flex; gap: 3px; }
.y2k-speaker-dots i {
  display: block;
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #94a3b8;
  box-shadow: inset 0 1px 1px rgba(15, 23, 42, .35);
}
.y2k-wave-card__count {
  padding: 2px 7px;
  border-radius: 999px;
  border: 1px solid #cbd5e1;
  background: rgba(255, 255, 255, .82);
  font-size: 10.5px;
  color: #334155;
  font-weight: 700;
}

.y2k-wave-track {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.y2k-wave-track__copy {
  display: grid; gap: 1px; min-width: 0;
}
.y2k-wave-track__title {
  font-size: 12.5px; font-weight: 800; color: #1e293b;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.y2k-wave-track__sub {
  font-size: 10.5px; color: #64748b;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.y2k-wave-track__switch {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 3px;
}
.y2k-wave-step {
  width: 18px;
  height: 18px;
  padding: 0;
  display: grid;
  place-items: center;
  border: 1px solid #cbd5e1;
  border-radius: 999px;
  background: linear-gradient(180deg, #ffffff 0%, #e8edf4 100%);
  color: #334155;
  font-size: 12px;
  font-weight: 800;
  line-height: 1;
  cursor: pointer;
  transition: background var(--os-fast), border-color var(--os-fast);
}
.y2k-wave-step:hover {
  border-color: #64748b;
  background: #ffffff;
}
.y2k-wave-eq {
  flex: none; padding: 2px 7px; border-radius: 999px;
  border: 1px solid #cbd5e1;
  background: linear-gradient(180deg, #ffffff 0%, #e8edf4 100%);
  color: #475569; font-size: 9px; font-weight: 700;
  box-shadow: inset 0 1px 0 #ffffff;
}

.y2k-wave-card__meter { display: grid; gap: 4px; }
.y2k-wave-slider-wrap {
  position: relative;
  display: flex;
  align-items: center;
  height: 16px;
}
.y2k-wave-bar {
  position: relative;
  width: 100%;
  height: 6px;
  border-radius: 999px;
  background: linear-gradient(180deg, #cbd5e1 0%, #e2e8f0 100%);
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, .16);
  pointer-events: none;
}
.y2k-wave-bar__fill {
  position: relative; display: block; height: 100%; border-radius: 999px;
  background: linear-gradient(90deg, #64748b 0%, #94a3b8 52%, #38bdf8 100%);
  box-shadow: 0 0 8px rgba(56, 189, 248, .35);
  transition: background 180ms ease;
}
.y2k-wave-bar__knob {
  position: absolute; right: -6px; top: 50%; transform: translateY(-50%);
  width: 13px; height: 13px; border-radius: 50%;
  background: linear-gradient(180deg, #ffffff 0%, #cbd5e1 100%);
  border: 1.5px solid #475569;
  box-shadow: 0 2px 6px rgba(15, 23, 42, .28);
  transition: transform 120ms ease, box-shadow 120ms ease;
}
.y2k-wave-slider-wrap:hover .y2k-wave-bar__knob {
  transform: translateY(-50%) scale(1.14);
  box-shadow: 0 0 0 3px rgba(56, 189, 248, .22), 0 2px 6px rgba(15, 23, 42, .3);
}
.y2k-wave-range {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  opacity: 0;
  cursor: pointer;
}
.y2k-wave-times { display: flex; justify-content: space-between; font-size: 9.5px; color: #64748b; font-weight: 600; }

.y2k-wave-card__controls { display: flex; justify-content: space-between; gap: 6px; }
.y2k-wave-btn {
  flex: 1; height: 30px; display: grid; place-items: center;
  border: 1px solid #cbd5e1; border-radius: 999px;
  background: linear-gradient(180deg, #ffffff 0%, #e5ebf2 100%);
  color: #334155; font-size: 11px; font-weight: 750; text-decoration: none;
  box-shadow: inset 0 1px 0 #ffffff, 0 2px 5px -2px rgba(15, 23, 42, .16);
  transition: background var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}
.y2k-wave-btn:hover {
  background: linear-gradient(180deg, #ffffff 0%, #dbe3ee 100%);
  transform: translateY(-1px);
  text-decoration: none;
}
.y2k-wave-btn--play {
  border-color: #94a3b8;
  background: linear-gradient(180deg, #334155 0%, #1e293b 100%);
  color: #f8fafc;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .28), 0 4px 10px -4px rgba(15, 23, 42, .45);
}
.y2k-wave-btn--play:hover {
  background: linear-gradient(180deg, #475569 0%, #1e293b 100%);
  color: #ffffff;
}

/* Messenger Window */
.y2k-messenger { position: relative; flex: 1; min-height: 220px; }
.y2k-messenger__bar { justify-content: space-between; }
.y2k-messenger__title { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 700; }
.y2k-messenger__resize {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 14px;
  height: 14px;
  cursor: nwse-resize;
  touch-action: none;
  z-index: 6;
}
.y2k-messenger__resize::after {
  content: '';
  position: absolute;
  right: 3px;
  bottom: 3px;
  width: 7px;
  height: 7px;
  border-right: 2px solid rgba(33, 81, 196, 0.52);
  border-bottom: 2px solid rgba(33, 81, 196, 0.52);
  border-radius: 0 0 2px 0;
}

@media (max-width: 1080px) {
  .y2k-desk {
    grid-template-columns: 1fr 1fr; overflow: auto; height: auto; min-height: 100%; padding-bottom: 18px;
  }
  .y2k-col--right { grid-column: 1 / -1; }
}
@media (max-width: 720px) {
  .y2k-desk { grid-template-columns: 1fr; padding: 4px 2px 16px; gap: 10px; }
  .y2k-win, .y2k-wave-card { transform: none !important; }
  .y2k-photo-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); grid-template-rows: auto; }
  .y2k-photo-tile { aspect-ratio: 4 / 3; }
}
</style>
