<script setup>
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { apps } from './os/apps'
import { useOsTheme, wallpaperThemes } from './os/theme'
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
const theme = useOsTheme()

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

function resetCards() {
  Object.values(cards).forEach(c => { c.x = 0; c.y = 0 })
}

function cardStyle(id) {
  const c = cards[id]
  return {
    zIndex: c.z,
    transform: c.x || c.y ? `translate3d(${c.x}px, ${c.y}px, 0)` : undefined,
  }
}

onBeforeUnmount(stopCardDrag)

const desktopApps = computed(() => apps.filter(a => a.desktop))
const totalLandmarkCount = Object.keys(REGION_LANDMARK_MAP).length
const tripCount = computed(() => savedTrips.value?.length || 0)
const rewardCount = computed(() => {
  const list = readLocal(visitRewardsKey, [])
  return Array.isArray(list) ? list.length : 0
})
const rewardPct = computed(() => Math.min(100, Math.max(10, Math.round((rewardCount.value / totalLandmarkCount) * 100))))

const base = import.meta.env.BASE_URL
const exploreSpots = [
  { name: '성산일출봉', region: '제주', img: `${base}places/seongsan.jpg`, pos: 'center 58%', to: '/explore?keyword=제주' },
  { name: '경복궁', region: '서울', img: `${base}places/gyeongbokgung.jpg`, pos: 'center 42%', to: '/explore?keyword=서울' },
  { name: '해운대', region: '부산', img: `${base}places/haeundae.jpg`, pos: 'center 52%', to: '/explore?keyword=부산' },
  { name: '전주 한옥마을', region: '전주', img: `${base}places/hanok.jpg`, pos: 'center 32%', to: '/explore?keyword=전주' },
]

function openSearch() {
  const q = searchQuery.value.trim()
  router.push({ path: '/explore', query: q ? { keyword: q } : {} })
}

function focusChat(initial = '') {
  focusCard('messenger')
  inlineChatRef.value?.focusInput(initial)
}

function cycleWallpaper() {
  const idx = wallpaperThemes.findIndex(t => t.id === theme.wallpaper)
  const next = wallpaperThemes[(idx + 1) % wallpaperThemes.length]
  theme.setWallpaper(next.id)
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

          <!-- Luminous Water-Wave + Cosmic Horizon Visual -->
          <div class="y2k-cosmic-stage">
            <svg class="y2k-cosmic-stage__svg" viewBox="0 0 360 132" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
              <defs>
                <linearGradient id="stage-water" x1="0" y1="0" x2="1" y2="1">
                  <stop offset="0%" stop-color="#193d99"/>
                  <stop offset="45%" stop-color="#2c75f0"/>
                  <stop offset="82%" stop-color="#4bc8ff"/>
                  <stop offset="100%" stop-color="#b8f4ff"/>
                </linearGradient>
                <radialGradient id="stage-prism" cx="72%" cy="32%" r="48%">
                  <stop offset="0%" stop-color="#ffffff" stop-opacity=".92"/>
                  <stop offset="32%" stop-color="#e9ff6e" stop-opacity=".5"/>
                  <stop offset="66%" stop-color="#ff7aa8" stop-opacity=".28"/>
                  <stop offset="100%" stop-color="#9e8cff" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect width="360" height="132" fill="url(#stage-water)"/>
              <rect width="360" height="132" fill="url(#stage-prism)"/>
              <path d="M-10 88 Q 50 64, 118 86 T 248 80 T 370 88" fill="none" stroke="#ffffff" stroke-width="2" stroke-opacity=".82"/>
              <path d="M-10 106 Q 70 86, 150 108 T 300 98 T 370 108" fill="none" stroke="#e9ff6e" stroke-width="1.5" stroke-opacity=".78"/>
              <path d="M-10 120 Q 90 104, 180 120 T 370 116" fill="none" stroke="#ffffff" stroke-width="1.2" stroke-opacity=".55"/>
              <g fill="#ffffff" shape-rendering="crispEdges">
                <path d="M56 26h2v6h6v2h-6v6h-2v-6h-6v-2h6z"/>
                <path d="M294 22h2v5h5v2h-5v5h-2v-5h-5v-2h5z" fill="#e9ff6e"/>
                <rect x="134" y="22" width="3" height="3"/>
                <rect x="218" y="42" width="4" height="4" fill="#e9ff6e"/>
              </g>
            </svg>
            <div class="y2k-cosmic-stage__overlay">
              <span class="y2k-stage-tag os-mono">WATER · COSMIC · RETRO</span>
              <span class="y2k-stage-sub">AI Route &amp; Weather Sync</span>
            </div>
          </div>
        </div>

        <!-- Iconic 2-way Split Footer -->
        <footer class="y2k-planner-card__actions">
          <RouterLink to="/travel-test" class="y2k-split-btn">성향 진단</RouterLink>
          <RouterLink to="/planner" class="y2k-split-btn y2k-split-btn--accept">AI 플래너 시작</RouterLink>
        </footer>
      </section>

      <!-- Floating Translucent Mini-Toolbar Pill (+ Theme Cycle & Reset Layout) -->
      <div class="y2k-float-pill" role="toolbar" aria-label="빠른 도구">
        <RouterLink to="/collection" title="수집품 보관함"><OsIcon name="collection" :size="18"/></RouterLink>
        <RouterLink to="/records" title="여행 일기"><OsIcon name="records" :size="18"/></RouterLink>
        <RouterLink to="/tourism-updates" title="관광 소식·축제"><OsIcon name="calendar" :size="16"/></RouterLink>
        <button type="button" class="y2k-pill-action" title="배경 테마 전환 (물결/우주/CRT)" @click="cycleWallpaper">
          <OsIcon name="sparkle" :size="15"/>
        </button>
        <button v-if="hasMoved" type="button" class="y2k-pill-reset" title="창 위치 초기화" @click="resetCards">
          창 정렬
        </button>
      </div>

      <!-- Compact Desktop Shortcut Bar -->
      <nav class="os-desktop__icons y2k-files-win" aria-label="바탕화면 프로그램">
        <RouterLink
          v-for="item in desktopApps"
          :key="item.id"
          :to="item.path"
          class="os-desk-icon"
        >
          <OsIcon :name="item.icon" :size="26"/>
          <span class="os-desk-icon__label">{{ item.label }}</span>
        </RouterLink>
      </nav>
    </div>

    <!-- ═══════════ COLUMN 3 (RIGHT): Draggable Cosmic Wave Player + Draggable Lime Messenger ═══════════ -->
    <div class="y2k-col y2k-col--right">
      <!-- Draggable Cosmic Cobalt Wave Player Widget -->
      <section
        class="y2k-wave-card"
        :class="{ 'is-focused': activeCard === 'wave' }"
        :style="cardStyle('wave')"
        aria-label="여행 지도 및 수집 현황"
        @pointerdown="focusCard('wave')"
      >
        <header class="y2k-wave-card__head is-draggable" @pointerdown="startCardDrag('wave', $event)">
          <span class="y2k-wave-card__title">
            <OsPixelSprites kind="starburst" :size="20"/>
            <span class="os-kicker y2k-wave-card__kicker">TRIPBIT WAVE · COSMIC</span>
          </span>
          <span class="os-mono y2k-wave-card__count">{{ rewardCount }} / {{ totalLandmarkCount }}</span>
        </header>

        <!-- Glowing Aurora / Spectrum Audio Wave Music Player Visualizer -->
        <AudioWaveVisualizer />

        <div class="y2k-wave-track">
          <div class="y2k-wave-track__copy">
            <strong class="y2k-wave-track__title">물결처럼 흐르는 여행 기록</strong>
            <small class="y2k-wave-track__sub">랜드마크를 모아 나만의 지도를 완성해 보세요</small>
          </div>
          <span class="y2k-wave-eq os-mono" aria-hidden="true">FM 20.26</span>
        </div>

        <div class="y2k-wave-card__meter">
          <div class="y2k-wave-bar">
            <span class="y2k-wave-bar__fill" :style="{ width: `${rewardPct}%` }">
              <i class="y2k-wave-bar__knob" aria-hidden="true" />
            </span>
          </div>
          <div class="y2k-wave-times os-mono">
            <span>COLLECTED · {{ rewardCount }}/{{ totalLandmarkCount }}</span>
            <span>{{ rewardPct }}%</span>
          </div>
        </div>

        <div class="y2k-wave-card__controls">
          <RouterLink to="/collection" class="y2k-wave-btn" title="수집품 보관함">◀◀ 보관함</RouterLink>
          <RouterLink :to="{ path: '/collection', query: { view: 'map' } }" class="y2k-wave-btn y2k-wave-btn--play" title="수집품 지도 보기">▶ 지도 보기</RouterLink>
          <RouterLink to="/records" class="y2k-wave-btn" title="여행 일기">일기 ▶▶</RouterLink>
        </div>
      </section>

      <!-- Draggable Y2K Lime-Bubble Messenger Window: TRIPBOT.chat (Inline AI Chatbot) -->
      <section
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
  border: 1.5px solid rgba(255, 255, 255, .95);
  border-radius: 10px;
  overflow: hidden;
  background: var(--os-sky-100);
  box-shadow: 0 6px 14px -8px rgba(24, 58, 138, .28);
  text-decoration: none;
  transition: transform var(--os-fast), box-shadow var(--os-fast), border-color var(--os-fast);
}
.y2k-photo-tile:hover,
.y2k-photo-tile.is-picked {
  border-color: var(--os-blue-400);
  box-shadow: 0 10px 20px -10px rgba(47, 105, 228, .42);
}
.y2k-photo-tile img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform var(--os-mid) var(--os-ease);
}
.y2k-photo-tile:hover img { transform: scale(1.06); }
.y2k-photo-tile__scrim {
  position: absolute;
  inset: auto 0 0 0;
  height: 52%;
  background: linear-gradient(180deg, rgba(17, 34, 71, 0) 0%, rgba(17, 34, 71, .76) 100%);
  pointer-events: none;
}
.y2k-photo-tile__caption {
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: 9px;
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.y2k-photo-tile__region {
  flex: none;
  padding: 2px 7px;
  border-radius: 999px;
  background: rgba(233, 255, 110, .92);
  color: var(--os-ink);
  font-size: 10.5px;
  font-weight: 800;
  line-height: 1.2;
}
.y2k-photo-tile__name {
  color: var(--os-white);
  font-size: 12.5px;
  font-weight: 750;
  letter-spacing: -0.01em;
  text-shadow: 0 1px 4px rgba(10, 22, 50, .65);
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

.y2k-cosmic-stage {
  position: relative; flex: 1; min-height: 92px;
  border: 1.5px solid var(--os-line-strong); border-radius: 8px; overflow: hidden;
}
.y2k-cosmic-stage__svg { width: 100%; height: 100%; display: block; }
.y2k-cosmic-stage__overlay { position: absolute; left: 10px; bottom: 8px; display: grid; gap: 2px; }
.y2k-stage-tag {
  display: inline-block; width: fit-content; padding: 1px 7px; border-radius: 3px;
  background: var(--os-lime); color: var(--os-ink); font-size: 10px; font-weight: 800;
}
.y2k-stage-sub { color: var(--os-white); font-size: 12px; font-weight: 700; text-shadow: 0 1px 4px rgba(17, 34, 71, .65); }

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

/* Floating translucent pill bar */
.y2k-float-pill {
  align-self: center; display: inline-flex; align-items: center; gap: 4px; padding: 4px 8px;
  border: 1.5px solid rgba(255, 255, 255, .95); border-radius: 999px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .92) 0%, rgba(226, 240, 255, .86) 100%);
  box-shadow: 0 6px 16px -6px rgba(24, 58, 138, .3); flex: none;
}
.y2k-float-pill a,
.y2k-pill-action {
  width: 28px; height: 28px; border-radius: 999px; border: 0; background: transparent;
  display: grid; place-items: center; color: var(--os-blue-700);
  transition: background var(--os-fast), transform var(--os-fast);
}
.y2k-float-pill a:hover,
.y2k-pill-action:hover { background: var(--os-lime-soft); transform: scale(1.1); }
.y2k-pill-reset {
  height: 24px; padding: 0 9px; border: 1px solid var(--os-lime-border); border-radius: 999px;
  background: var(--os-lime-soft); color: var(--os-ink); font-size: 11px; font-weight: 750;
}

/* Desktop icons folder bar */
.y2k-files-win {
  display: grid; grid-template-columns: repeat(8, minmax(0, 1fr)); gap: 4px; padding: 7px 8px;
  border: 1.5px solid rgba(255, 255, 255, .9); border-radius: 10px;
  background: rgba(255, 255, 255, .8); backdrop-filter: blur(12px);
  box-shadow: 0 8px 20px -10px rgba(24, 58, 138, .25); flex: none;
}
.os-desk-icon {
  display: flex; flex-direction: column; align-items: center; gap: 3px;
  padding: 4px 2px; border-radius: 6px; color: var(--os-ink); text-align: center; text-decoration: none;
  transition: background var(--os-fast), transform var(--os-fast);
}
.os-desk-icon:hover { background: var(--os-lime-soft); transform: translateY(-2px); text-decoration: none; }
.os-desk-icon__label {
  font-size: 9.5px; font-weight: 700; line-height: 1.15;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%;
}

/* Right Column: Cosmic Audio Wave Music Player + Messenger */
.y2k-wave-card {
  position: relative; padding: 12px 14px;
  border: 1.5px solid #5691ff; border-radius: 14px;
  background: linear-gradient(160deg, #1b3fb0 0%, #10256e 52%, #1d47b8 100%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .38),
    inset 0 -1px 0 rgba(56, 201, 245, .25),
    var(--os-shadow);
  color: var(--os-white); display: grid; gap: 9px; flex: none;
}
.y2k-wave-card.is-focused { border-color: var(--os-lime); }
.y2k-wave-card__head { display: flex; justify-content: space-between; align-items: center; }
.y2k-wave-card__title { display: inline-flex; align-items: center; gap: 6px; }
.y2k-wave-card__kicker { color: var(--os-lime); }
.y2k-wave-card__count { font-size: 11px; color: #a5f3fc; font-weight: 700; }

.y2k-wave-track {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.y2k-wave-track__copy {
  display: grid; gap: 1px; min-width: 0;
}
.y2k-wave-track__title {
  font-size: 12.5px; font-weight: 750; color: #ffffff;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.y2k-wave-track__sub {
  font-size: 10.5px; color: #b8dcff;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.y2k-wave-eq {
  flex: none; padding: 2px 7px; border-radius: 999px;
  border: 1px solid rgba(124, 232, 255, .4);
  background: rgba(8, 18, 56, .55);
  color: #7ce8ff; font-size: 9.5px; font-weight: 700;
}

.y2k-wave-card__meter { display: grid; gap: 4px; }
.y2k-wave-bar {
  position: relative; height: 6px; border-radius: 999px;
  background: rgba(255, 255, 255, .18);
  box-shadow: inset 0 1px 2px rgba(6, 12, 36, .45);
}
.y2k-wave-bar__fill {
  position: relative; display: block; height: 100%; border-radius: 999px;
  background: linear-gradient(90deg, #2ef2d5 0%, #38c9f5 48%, #e9ff6e 100%);
  box-shadow: 0 0 10px rgba(46, 242, 213, .65);
}
.y2k-wave-bar__knob {
  position: absolute; right: -4px; top: 50%; transform: translateY(-50%);
  width: 10px; height: 10px; border-radius: 50%;
  background: #ffffff; border: 2px solid #2ef2d5;
  box-shadow: 0 0 8px rgba(46, 242, 213, .9);
}
.y2k-wave-times { display: flex; justify-content: space-between; font-size: 10px; color: #bfe6ff; }

.y2k-wave-card__controls { display: flex; justify-content: space-between; gap: 6px; }
.y2k-wave-btn {
  flex: 1; height: 28px; display: grid; place-items: center;
  border: 1px solid rgba(255, 255, 255, .2); border-radius: 999px;
  background: rgba(255, 255, 255, .12);
  color: var(--os-white); font-size: 11px; font-weight: 700; text-decoration: none;
  transition: background var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}
.y2k-wave-btn:hover { background: rgba(255, 255, 255, .24); transform: translateY(-1px); text-decoration: none; }
.y2k-wave-btn--play {
  border-color: #d9f94d;
  background: linear-gradient(180deg, #f6ff99 0%, #dffb52 100%);
  color: var(--os-ink);
  box-shadow: 0 4px 12px -4px rgba(233, 255, 110, .65);
}
.y2k-wave-btn--play:hover { filter: brightness(1.05); }

/* Messenger Window */
.y2k-messenger { flex: 1; min-height: 220px; }
.y2k-messenger__bar { justify-content: space-between; }
.y2k-messenger__title { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 700; }

@media (max-width: 1080px) {
  .y2k-desk {
    grid-template-columns: 1fr 1fr; overflow: auto; height: auto; min-height: 100%; padding-bottom: 18px;
  }
  .y2k-col--right { grid-column: 1 / -1; }
  .y2k-files-win { grid-template-columns: repeat(4, minmax(0, 1fr)); }
}
@media (max-width: 720px) {
  .y2k-desk { grid-template-columns: 1fr; padding: 4px 2px 16px; gap: 10px; }
  .y2k-win, .y2k-wave-card { transform: none !important; }
  .y2k-photo-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); grid-template-rows: auto; }
  .y2k-photo-tile { aspect-ratio: 4 / 3; }
  .y2k-files-win { grid-template-columns: repeat(4, minmax(0, 1fr)); }
}
@media (max-width: 440px) {
  .y2k-files-win { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
