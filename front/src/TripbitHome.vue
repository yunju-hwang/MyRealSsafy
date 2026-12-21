<script setup>
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { apps } from './os/apps'
import { useOsTheme, wallpaperThemes } from './os/theme'
import { readLocal, savedTrips } from './planner/storage'
import { visitRewardsKey } from './visitDemo'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'

const emit = defineEmits(['open-chat'])

const router = useRouter()
const auth = useAuth()
const theme = useOsTheme()

const searchQuery = ref('')
const quickMessage = ref('')
const selectedSpot = ref('제주 성산일출봉')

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
  cards[dragId].x = Math.max(-280, Math.min(280, nx))
  cards[dragId].y = Math.max(-140, Math.min(180, ny))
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
const tripCount = computed(() => savedTrips.value?.length || 0)
const rewardCount = computed(() => {
  const list = readLocal(visitRewardsKey, [])
  return Array.isArray(list) ? list.length : 0
})
const rewardPct = computed(() => Math.min(100, Math.max(10, Math.round((rewardCount.value / 17) * 100))))

const base = import.meta.env.BASE_URL
const exploreSpots = [
  { name: '성산일출봉', region: '제주', img: `${base}places/seongsan.jpg`, to: '/explore?keyword=제주' },
  { name: '경복궁', region: '서울', img: `${base}places/gyeongbokgung.jpg`, to: '/explore?keyword=서울' },
  { name: '해운대', region: '부산', img: `${base}places/haeundae.jpg`, to: '/explore?keyword=부산' },
  { name: '전주 한옥마을', region: '전주', img: `${base}places/hanok.jpg`, to: '/explore?keyword=전주' },
  { name: '부산 야경', region: '부산', img: `${base}places/busan-neon-sunset.png`, to: '/planner?region=부산' },
  { name: '남산타워', region: '컬렉션', img: `${base}landmarks/namsan-3d.png`, to: '/collection' },
]

function openSearch() {
  const q = searchQuery.value.trim()
  router.push({ path: '/explore', query: q ? { keyword: q } : {} })
}

function submitQuickChat() {
  const text = quickMessage.value.trim()
  quickMessage.value = ''
  emit('open-chat', text)
}

function cycleWallpaper() {
  const idx = wallpaperThemes.findIndex(t => t.id === theme.wallpaper)
  const next = wallpaperThemes[(idx + 1) % wallpaperThemes.length]
  theme.setWallpaper(next.id)
}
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

        <!-- 3x2 Interactive Destination Photo Grid -->
        <div class="y2k-photo-grid">
          <RouterLink
            v-for="spot in exploreSpots"
            :key="spot.name"
            :to="spot.to"
            class="y2k-photo-tile"
            :class="{ 'is-picked': selectedSpot === spot.name }"
            @mouseenter="selectedSpot = spot.name"
          >
            <img :src="spot.img" :alt="spot.name" loading="lazy">
            <span class="y2k-photo-tile__tag">{{ spot.region }} · {{ spot.name }}</span>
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
            <OsPixelSprites kind="starburst" :size="24"/>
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
        <RouterLink to="/records" title="여행 기록"><OsIcon name="records" :size="18"/></RouterLink>
        <RouterLink to="/island" title="나의 여행 지도"><OsIcon name="island" :size="18"/></RouterLink>
        <RouterLink to="/hot-places" title="핫플레이스"><OsIcon name="pin" :size="16"/></RouterLink>
        <RouterLink to="/tourism-updates" title="관광 소식·축제"><OsIcon name="calendar" :size="16"/></RouterLink>
        <button type="button" class="y2k-pill-action" title="배경 테마 전환 (물결/우주/CRT)" @click="cycleWallpaper">
          <OsIcon name="sparkle" :size="15"/>
        </button>
        <button v-if="hasMoved" type="button" class="y2k-pill-reset" title="창 위치 초기화" @click="resetCards">
          창 정렬
        </button>
      </div>

      <!-- Compact Desktop Shortcut Bar (All 9 desktop apps) -->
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
          <span class="os-mono y2k-wave-card__count">{{ rewardCount }} / 17</span>
        </header>

        <!-- Glowing Neon-Aqua Soundwave SVG -->
        <div class="y2k-soundwave" aria-hidden="true">
          <svg viewBox="0 0 280 54" preserveAspectRatio="none">
            <path
              d="M0 27 Q 25 8, 50 27 T 100 27 T 150 27 T 200 27 T 250 27 T 280 27"
              fill="none" stroke="#6ce5ff" stroke-width="1.6" opacity=".75"
            />
            <g>
              <rect
                v-for="(h, i) in [8,14,22,12,28,38,18,44,32,48,26,38,20,30,42,24,16,32,20,12,18,10]"
                :key="i"
                :x="10 + i * 12"
                :y="27 - h / 2"
                width="4"
                :height="h"
                rx="1"
                :fill="i % 5 === 1 ? '#e9ff6e' : i % 5 === 3 ? '#ff8bb3' : '#7ce8ff'"
              />
            </g>
          </svg>
        </div>

        <p class="y2k-wave-card__quote">
          <span>물결처럼 흐르는 여행 기록,</span>
          <span>랜드마크를 모아 나만의 지도를 완성해 보세요</span>
        </p>

        <div class="y2k-wave-card__meter">
          <div class="y2k-wave-bar"><span :style="{ width: `${rewardPct}%` }"/></div>
          <div class="y2k-wave-times os-mono"><span>COLLECTED</span><span>{{ rewardPct }}%</span></div>
        </div>

        <div class="y2k-wave-card__controls">
          <RouterLink to="/collection" class="y2k-wave-btn" title="수집품 보관함">◀◀ 보관함</RouterLink>
          <RouterLink to="/island" class="y2k-wave-btn y2k-wave-btn--play" title="나의 여행 지도">▶ 여행 지도</RouterLink>
          <RouterLink to="/records" class="y2k-wave-btn" title="여행 기록">기록 ▶▶</RouterLink>
        </div>
      </section>

      <!-- Draggable Y2K Lime-Bubble Messenger Window: TRIPBOT.chat -->
      <section
        class="y2k-win y2k-messenger"
        :class="{ 'is-focused': activeCard === 'messenger' }"
        :style="cardStyle('messenger')"
        aria-label="TRIPBOT 빠른 메시지"
        @pointerdown="focusCard('messenger')"
      >
        <header class="y2k-win__bar y2k-messenger__bar is-draggable" @pointerdown="startCardDrag('messenger', $event)">
          <span class="y2k-messenger__title">
            <OsIcon name="assistant" :size="16"/>
            TRIPBOT.chat
          </span>
          <OsPixelSprites kind="bubble" mood="heart" :size="20"/>
        </header>

        <div class="y2k-messenger__log">
          <div class="y2k-chat-bubble">
            어디로 떠날지 고민될 땐 나에게 물어봐!
          </div>
          <div class="y2k-chat-bubble y2k-chat-bubble--reply">
            실제 AI 챗봇으로 관광지 추천·날씨 확인·일정 추가까지 바로 도와줄게 ✨
          </div>
        </div>

        <form class="y2k-messenger__form" @submit.prevent="submitQuickChat">
          <input
            v-model="quickMessage"
            type="text"
            maxlength="200"
            placeholder="Messages…"
            aria-label="TRIPBOT에게 빠른 질문 보내기"
          >
          <button type="submit" class="y2k-go-btn">GO!</button>
        </form>
      </section>

      <!-- Bottom-right Rocket Trash + TRIPBOT Strip -->
      <div class="y2k-trash-strip">
        <RouterLink to="/trips" class="y2k-trash-pill" title="로켓 휴지통 — 여행 문서에서 항목을 드래그해 정리할 수 있어요">
          <OsIcon name="trash-rocket" :size="24"/>
          <span>
            <strong>로켓 휴지통</strong>
            <small>여행 문서 {{ tripCount }}건</small>
          </span>
        </RouterLink>
        <button type="button" class="y2k-trash-pill" @click="emit('open-chat', '')">
          <OsIcon name="assistant" :size="24"/>
          <span>
            <strong>TRIPBOT</strong>
            <small>도우미 열기</small>
          </span>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.y2k-desk {
  width: min(1320px, 100%);
  height: 100%;
  margin: 0 auto;
  padding: 6px 10px;
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1.15fr) minmax(0, .95fr);
  gap: 14px;
  align-items: stretch;
  overflow: hidden;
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

/* Top-left Lime Notice Pill */
.y2k-notice {
  display: flex; align-items: center; gap: 10px; padding: 8px 12px;
  border: 1.5px solid var(--os-lime-border); border-radius: 12px;
  background: linear-gradient(180deg, rgba(251, 255, 212, .96) 0%, rgba(235, 255, 138, .92) 100%);
  box-shadow: inset 0 1px 0 #ffffff, 0 8px 18px -10px rgba(24, 58, 138, .3);
  color: var(--os-ink); text-decoration: none; flex: none;
  transition: transform var(--os-fast);
}
.y2k-notice:hover { transform: translateY(-1px); text-decoration: none; }
.y2k-notice__avatar {
  width: 36px; height: 36px; border-radius: 999px;
  display: grid; place-items: center; overflow: hidden;
  background: var(--os-white); border: 1.5px solid var(--os-line-dark); flex: none;
}
.y2k-notice__body { flex: 1; min-width: 0; display: grid; gap: 1px; }
.y2k-notice__top { display: flex; justify-content: space-between; font-size: 11px; color: var(--os-ink-2); }
.y2k-notice__top strong { color: var(--os-ink); font-size: 12px; }
.y2k-notice__msg { font-size: 11.5px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

/* Left Browser Window */
.y2k-browser { flex: 1; }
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
  position: relative; padding: 12px 14px 10px;
  background: linear-gradient(135deg, #2d62d8 0%, #5a94f6 58%, #98c7ff 100%);
  color: var(--os-white); overflow: hidden; flex: none;
}
.y2k-browser__sub { display: block; font-size: 11px; opacity: .9; }
.y2k-browser__h1 {
  font-family: var(--os-font-display); font-size: 28px; font-weight: 800;
  letter-spacing: .04em; line-height: 1.05; color: var(--os-white);
  text-shadow: 0 2px 10px rgba(17, 34, 71, .35);
}
.y2k-browser__caption { display: block; margin-top: 2px; font-size: 11px; color: var(--os-lime-soft); }
.y2k-banner-stars { position: absolute; right: 6px; top: 4px; width: 104px; height: 64px; pointer-events: none; }

.y2k-photo-grid {
  flex: 1; min-height: 0; padding: 8px;
  display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); grid-template-rows: repeat(2, minmax(0, 1fr));
  gap: 6px; background: var(--os-sky-25);
}
.y2k-photo-tile {
  position: relative; border: 1.5px solid var(--os-white); border-radius: 5px;
  overflow: hidden; background: var(--os-sky-100);
  box-shadow: 0 2px 6px rgba(24, 58, 138, .12); text-decoration: none;
}
.y2k-photo-tile img { width: 100%; height: 100%; object-fit: cover; transition: transform var(--os-mid) var(--os-ease); }
.y2k-photo-tile:hover img { transform: scale(1.06); }
.y2k-photo-tile__tag {
  position: absolute; left: 4px; right: 4px; bottom: 4px; padding: 2px 5px; border-radius: 3px;
  background: rgba(17, 34, 71, .74); color: var(--os-white);
  font-size: 10px; font-weight: 650; text-align: center;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.y2k-photo-tile__check {
  position: absolute; top: 4px; right: 4px; width: 18px; height: 18px; border-radius: 999px;
  display: grid; place-items: center; background: var(--os-blue-500); color: var(--os-white);
  border: 1.5px solid var(--os-white); font-size: 10px; font-weight: 800;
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
  display: grid; grid-template-columns: repeat(9, minmax(0, 1fr)); gap: 4px; padding: 7px 8px;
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

/* Right Column: Cosmic Wave Player + Messenger */
.y2k-wave-card {
  position: relative; padding: 12px 14px;
  border: 1.5px solid #4d86ef; border-radius: 12px;
  background: linear-gradient(155deg, #2758cb 0%, #1c3f9e 58%, #356be2 100%);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .45), var(--os-shadow);
  color: var(--os-white); display: grid; gap: 8px; flex: none;
}
.y2k-wave-card.is-focused { border-color: var(--os-lime); }
.y2k-wave-card__head { display: flex; justify-content: space-between; align-items: center; }
.y2k-wave-card__title { display: inline-flex; align-items: center; gap: 6px; }
.y2k-wave-card__kicker { color: var(--os-lime); }
.y2k-wave-card__count { font-size: 11px; color: #c7e6ff; }

.y2k-soundwave {
  height: 46px; padding: 3px 6px;
  border: 1px solid rgba(124, 232, 255, .38); border-radius: 6px; background: rgba(11, 24, 62, .52);
}
.y2k-soundwave svg { width: 100%; height: 100%; }

.y2k-wave-card__quote {
  display: flex; flex-direction: column; gap: 3px; align-items: flex-start;
  font-size: 11.5px; font-weight: 700; line-height: 1.3;
}
.y2k-wave-card__quote span { padding: 1px 5px; border-radius: 2px; background: var(--os-lime); color: var(--os-ink); }

.y2k-wave-card__meter { display: grid; gap: 3px; }
.y2k-wave-bar { height: 6px; border-radius: 999px; background: rgba(255, 255, 255, .24); overflow: hidden; }
.y2k-wave-bar > span { display: block; height: 100%; background: linear-gradient(90deg, var(--os-lime) 0%, #ff8bb3 55%, #7ce8ff 100%); }
.y2k-wave-times { display: flex; justify-content: space-between; font-size: 10px; color: #c7e6ff; }

.y2k-wave-card__controls { display: flex; justify-content: space-between; gap: 6px; }
.y2k-wave-btn {
  flex: 1; height: 26px; display: grid; place-items: center;
  border-radius: 6px; background: rgba(255, 255, 255, .14);
  color: var(--os-white); font-size: 11px; font-weight: 700; text-decoration: none;
}
.y2k-wave-btn:hover { background: rgba(255, 255, 255, .26); text-decoration: none; }
.y2k-wave-btn--play { background: var(--os-lime); color: var(--os-ink); }
.y2k-wave-btn--play:hover { filter: brightness(1.05); }

/* Messenger Window */
.y2k-messenger { flex: 1; }
.y2k-messenger__bar { justify-content: space-between; }
.y2k-messenger__title { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 700; }
.y2k-messenger__log {
  flex: 1; min-height: 0; overflow: auto; padding: 10px;
  display: flex; flex-direction: column; gap: 7px;
  background: linear-gradient(180deg, #f8fbff 0%, #edf6ff 100%);
}
.y2k-chat-bubble {
  max-width: 92%; padding: 7px 10px;
  border: 1px solid var(--os-lime-border); border-radius: 10px 10px 10px 3px;
  background: var(--os-lime-soft); color: var(--os-ink); font-size: 12px; font-weight: 600; line-height: 1.4;
}
.y2k-chat-bubble--reply {
  align-self: flex-end; border-color: var(--os-sky-300);
  border-radius: 10px 10px 3px 10px; background: var(--os-white);
}
.y2k-messenger__form {
  display: flex; gap: 6px; padding: 7px 8px;
  border-top: 1px solid var(--os-line); background: linear-gradient(180deg, #eef6ff, #dcebff);
}
.y2k-messenger__form input { flex: 1; min-width: 0; height: 28px; border-radius: 999px; padding: 0 10px; font-size: 12px; }
.y2k-go-btn {
  height: 28px; padding: 0 12px; border: 1px solid var(--os-line-strong); border-radius: 6px;
  background: var(--os-btn-gloss); color: var(--os-ink);
  font-family: var(--os-font-display); font-size: 11.5px; font-weight: 800;
}
.y2k-go-btn:hover { background: var(--os-lime-soft); border-color: var(--os-lime-border); }

/* Bottom-right Rocket Trash + TRIPBOT strip */
.y2k-trash-strip { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; flex: none; }
.y2k-trash-pill {
  display: flex; align-items: center; gap: 8px; padding: 6px 10px;
  border: 1.5px solid rgba(255, 255, 255, .92); border-radius: 10px;
  background: rgba(255, 255, 255, .84); backdrop-filter: blur(10px);
  box-shadow: 0 6px 14px -8px rgba(24, 58, 138, .28);
  color: var(--os-ink); text-align: left; text-decoration: none;
}
.y2k-trash-pill:hover { background: var(--os-lime-soft); border-color: var(--os-lime-border); text-decoration: none; }
.y2k-trash-pill > span { display: grid; }
.y2k-trash-pill strong { font-size: 11.5px; font-weight: 750; line-height: 1.2; }
.y2k-trash-pill small { font-size: 10px; color: var(--os-ink-3); }

@media (max-width: 1080px) {
  .y2k-desk {
    grid-template-columns: 1fr 1fr; overflow: auto; height: auto; min-height: 100%; padding-bottom: 18px;
  }
  .y2k-col--right { grid-column: 1 / -1; }
  .y2k-files-win { grid-template-columns: repeat(5, minmax(0, 1fr)); }
}
@media (max-width: 720px) {
  .y2k-desk { grid-template-columns: 1fr; }
  .y2k-files-win { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
</style>
