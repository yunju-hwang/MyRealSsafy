<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'
import { useAudioStore } from '../stores/audio'
import { useNotifications } from '../stores/notifications'
import { authPaths } from './apps'
import { useWindows } from './windows'
import { useOsTheme, wallpaperThemes } from './theme'
import OsIcon from './OsIcon.vue'
import OsPixelSprites from './OsPixelSprites.vue'

defineProps({
  restoring: { type: Boolean, default: false },
  isAdmin: { type: Boolean, default: false },
})

const emit = defineEmits(['logout'])

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const audio = useAudioStore()
const notifications = useNotifications()
const win = useWindows()
const theme = useOsTheme()

const accountMenu = ref(null)
const mobileNavOpen = ref(false)
const keyword = ref('')
const clockText = ref('')
let clockTimer = null

const authPage = computed(() => authPaths.includes(route.path))

const primaryNav = [
  ['/', '홈'],
  ['/explore', '관광지 탐색'],
  ['/travel-test', '여행 유형 테스트'],
  ['/planner', 'AI 여행 플래너'],
  ['/community', '커뮤니티'],
  ['/desktop', 'My desktop'],
]
const desktopSections = ['/trips', '/records', '/collection']
const activePrimaryPath = computed(() =>
  desktopSections.includes(route.path) ? '/desktop' : route.path,
)

const loginLink = computed(() => ({
  path: '/login',
  ...(route.path !== '/' && !authPage.value ? { query: { next: route.fullPath } } : {}),
}))

function updateClock() {
  const d = new Date()
  const days = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
  const hh = String(d.getHours()).padStart(2, '0')
  const mm = String(d.getMinutes()).padStart(2, '0')
  clockText.value = `${days[d.getDay()]} ${months[d.getMonth()]} ${d.getDate()} ${hh}:${mm}`
}

function submitSearch() {
  const q = keyword.value.trim()
  router.push({ path: '/explore', query: q ? { keyword: q } : {} })
}

function closeAccount() {
  if (!accountMenu.value?.open) return
  accountMenu.value.open = false
  accountMenu.value.querySelector('summary')?.focus()
}

watch(() => route.fullPath, () => {
  if (accountMenu.value) accountMenu.value.open = false
  mobileNavOpen.value = false
})

onMounted(() => {
  updateClock()
  clockTimer = setInterval(updateClock, 15000)
})

onBeforeUnmount(() => {
  clearInterval(clockTimer)
})
</script>

<template>
  <!-- Signature Glossy Cobalt-Aqua OS Top Menu Bar -->
  <header class="site-header os-topbar" role="banner">
    <div class="os-topbar__left">
      <button
        type="button"
        class="os-topbar__menu-btn"
        :aria-expanded="mobileNavOpen"
        aria-label="모바일 메뉴 열기"
        @click="mobileNavOpen = !mobileNavOpen"
      >
        <OsIcon :name="mobileNavOpen ? 'close' : 'list'" :size="15"/>
      </button>

      <RouterLink to="/" class="os-topbar__brand" aria-label="TRIPBIT OS 바탕화면">
        <OsIcon name="logo" :size="16"/>
        <span>TRIPBIT</span>
      </RouterLink>

      <nav class="portal-nav os-topbar__nav" aria-label="주 메뉴">
        <RouterLink
          v-for="[path, label] in primaryNav"
          :key="path"
          :to="path"
          class="os-topbar__link"
          :class="{ 'retro-accent': activePrimaryPath === path, 'is-active': activePrimaryPath === path }"
        >
          {{ label }}
        </RouterLink>
      </nav>
    </div>

    <div class="os-topbar__right">
      <!-- Quick BGM Play/Pause Toggle synced with Home Audio Player -->
      <button
        type="button"
        class="os-topbar__bgm"
        :class="{ 'is-playing': audio.isPlaying }"
        data-audio-toggle="true"
        :title="audio.isPlaying ? `배경음악 재생 중 (${audio.currentTrack.title}) · 클릭하여 정지` : '배경음악 정지됨 · 클릭하여 재생'"
        :aria-label="audio.isPlaying ? '배경음악 일시정지' : '배경음악 재생'"
        :aria-pressed="audio.isPlaying"
        @click="audio.togglePlay()"
      >
        <span aria-hidden="true">{{ audio.isPlaying ? '♪' : '✕' }}</span>
        <span class="os-mono">{{ audio.isPlaying ? 'BGM' : 'MUTE' }}</span>
      </button>

      <!-- Wallpaper Theme Switcher (물결 / 우주 / CRT) -->
      <div class="os-theme-switch" role="group" aria-label="배경 테마 선택">
        <button
          v-for="item in wallpaperThemes"
          :key="item.id"
          type="button"
          class="os-theme-btn"
          :class="{ 'is-active': theme.wallpaper === item.id }"
          :title="item.hint"
          :aria-pressed="theme.wallpaper === item.id"
          @click="theme.setWallpaper(item.id)"
        >
          {{ item.label }}
        </button>
      </div>

      <RouterLink v-if="isAdmin" class="tripbit-admin-link os-topbar__pill" aria-label="관리자 대시보드" to="/admin">
        <OsIcon name="admin" :size="14"/>
        <span>관리자</span>
      </RouterLink>

      <form class="portal-search os-topbar__search" role="search" aria-label="관광지 검색" @submit.prevent="submitSearch">
        <button type="submit" aria-label="검색" class="os-topbar__search-btn">
          <OsIcon name="search" :size="12"/>
        </button>
        <input v-model="keyword" type="search" aria-label="관광지 검색" maxlength="100" placeholder="여행지 검색…">
      </form>

      <slot name="assistant"/>

      <details
        v-if="auth.member"
        ref="accountMenu"
        class="site-account-menu os-topbar__account"
        @keydown.esc="closeAccount"
        @focusout="accountMenu && !$event.currentTarget.contains($event.relatedTarget) && (accountMenu.open = false)"
      >
        <summary class="account os-topbar__pill os-topbar__pill--user" :aria-label="`${auth.member.nickname} 계정 메뉴`">
          <span class="os-topbar__avatar" aria-hidden="true">
            <OsPixelSprites :kind="theme.avatar" :size="14"/>
          </span>
          <span class="os-topbar__user-name">{{ auth.member.nickname }}</span>
        </summary>
        <div class="site-account-links os-topbar__dropdown">
          <RouterLink to="/account" @click="closeAccount">마이페이지</RouterLink>
          <button type="button" @click="closeAccount(); emit('logout')">로그아웃</button>
        </div>
      </details>

      <RouterLink v-else-if="!authPage && !restoring" class="account os-topbar__pill" :to="loginLink">
        <OsIcon name="user" :size="13"/>
        <span>로그인</span>
      </RouterLink>

      <button
        type="button"
        class="os-topbar__clock"
        title="바탕화면 보기"
        aria-label="바탕화면 보기"
        @click="win.minimizeAll(router)"
      >
        <span class="os-mono">{{ clockText }}</span>
      </button>
    </div>

    <!-- Responsive Mobile Navigation Drawer -->
    <div v-if="mobileNavOpen" class="os-mobile-drawer" role="dialog" aria-label="모바일 주 메뉴">
      <form class="os-mobile-search" role="search" @submit.prevent="submitSearch">
        <input v-model="keyword" type="search" maxlength="100" placeholder="여행지 검색…" aria-label="모바일 관광지 검색">
        <button type="submit" class="os-btn os-btn--primary os-btn--sm">검색</button>
      </form>
      <nav class="os-mobile-nav" aria-label="모바일 메뉴">
        <RouterLink
          v-for="[path, label] in primaryNav"
          :key="'m-' + path"
          :to="path"
          class="os-mobile-link"
          :class="{ 'is-active': activePrimaryPath === path }"
          @click="mobileNavOpen = false"
        >
          {{ label }}
        </RouterLink>
      </nav>
      <div class="os-mobile-themes" role="group" aria-label="배경 테마 선택">
        <button
          v-for="item in wallpaperThemes"
          :key="'mt-' + item.id"
          type="button"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': theme.wallpaper === item.id }"
          @click="theme.setWallpaper(item.id)"
        >
          {{ item.label }}
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.os-topbar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 650;
  height: var(--os-topbar-h);
  padding: 0 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  background: var(--os-topbar-bg);
  border-bottom: 1px solid var(--os-blue-700);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .58), 0 2px 10px rgba(20, 56, 138, .24);
  color: var(--os-white);
  text-shadow: 0 1px 1px rgba(17, 34, 71, .35);
}

.os-topbar__left,
.os-topbar__right {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.os-topbar__brand {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 8px 2px 4px;
  border-radius: 4px;
  color: var(--os-lime);
  font-family: var(--os-font-pixel);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: .04em;
  text-decoration: none;
  flex: none;
}
.os-topbar__brand:hover { background: rgba(255, 255, 255, .14); text-decoration: none; }

.os-topbar__nav { display: flex; align-items: center; gap: 2px; min-width: 0; }
.os-topbar__link {
  display: inline-flex; align-items: center; height: 24px; padding: 0 8px;
  border-radius: 4px; color: rgba(255, 255, 255, .94); font-size: 12px; font-weight: 600;
  white-space: nowrap; text-decoration: none;
  transition: background var(--os-fast), color var(--os-fast);
}
.os-topbar__link:hover { background: rgba(255, 255, 255, .18); color: var(--os-white); text-decoration: none; }
.os-topbar__link.is-active {
  background: var(--os-lime); color: var(--os-ink); font-weight: 750;
  text-shadow: none;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .85), 0 1px 3px rgba(17, 34, 71, .22);
}

/* Topbar BGM Toggle Pill */
.os-topbar__bgm {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid rgba(255, 255, 255, .42);
  border-radius: 999px;
  background: rgba(17, 34, 71, .26);
  color: rgba(255, 255, 255, .88);
  font-size: 10.5px;
  font-weight: 700;
  text-shadow: none;
  flex: none;
  transition: background var(--os-fast), color var(--os-fast), border-color var(--os-fast);
}
.os-topbar__bgm:hover {
  background: rgba(255, 255, 255, .24);
  color: var(--os-white);
}
.os-topbar__bgm.is-playing {
  background: rgba(233, 255, 110, .92);
  border-color: rgba(255, 255, 255, .85);
  color: var(--os-ink);
}

/* 3-mode Wallpaper Theme Switcher */
.os-theme-switch {
  display: inline-flex;
  align-items: center;
  padding: 2px;
  border: 1px solid rgba(255, 255, 255, .42);
  border-radius: 999px;
  background: rgba(17, 34, 71, .24);
  flex: none;
}
.os-theme-btn {
  height: 20px;
  padding: 0 7px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: rgba(255, 255, 255, .86);
  font-size: 10.5px;
  font-weight: 700;
  text-shadow: none;
  transition: background var(--os-fast), color var(--os-fast);
}
.os-theme-btn:hover { color: var(--os-white); }
.os-theme-btn.is-active {
  background: var(--os-lime);
  color: var(--os-ink);
}

/* Search pill */
.os-topbar__search {
  display: flex; align-items: center; height: 24px;
  border: 1px solid rgba(255, 255, 255, .55); border-radius: 999px;
  background: rgba(255, 255, 255, .9); box-shadow: inset 0 1px 2px rgba(17, 34, 71, .16); overflow: hidden;
}
.os-topbar__search-btn {
  display: inline-flex; align-items: center; justify-content: center;
  width: 24px; height: 100%; border: 0; background: transparent; color: var(--os-blue-600); padding: 0;
}
.os-topbar__search input {
  width: 112px; height: 100%; border: 0; padding: 0 9px 0 0;
  background: transparent; color: var(--os-ink); font-size: 11.5px; box-shadow: none; text-shadow: none;
}
.os-topbar__search input:focus { box-shadow: none; }

/* Right status pills */
.os-topbar__pill {
  display: inline-flex; align-items: center; gap: 5px; height: 24px; padding: 0 9px;
  border: 1px solid rgba(255, 255, 255, .42); border-radius: 999px;
  background: rgba(255, 255, 255, .18); color: var(--os-white);
  font-size: 11.5px; font-weight: 650; text-decoration: none; list-style: none; cursor: pointer;
}
.os-topbar__pill::-webkit-details-marker { display: none; }
.os-topbar__pill:hover { background: rgba(255, 255, 255, .3); text-decoration: none; }
.os-topbar__avatar {
  width: 18px; height: 18px; display: grid; place-items: center;
  border-radius: 999px; background: var(--os-white); overflow: hidden;
}

.os-topbar__account { position: relative; }
.os-topbar__dropdown {
  position: absolute; right: 0; top: calc(100% + 6px);
  min-width: 164px; padding: 5px; display: grid; gap: 2px;
  border: 1.5px solid var(--os-line-strong); border-radius: var(--os-radius);
  background: rgba(255, 255, 255, .96); backdrop-filter: blur(12px);
  box-shadow: var(--os-shadow-pop); text-shadow: none;
}
.os-topbar__dropdown a,
.os-topbar__dropdown button {
  display: flex; align-items: center; width: 100%; padding: 7px 10px;
  border: 0; border-radius: 4px; background: transparent; color: var(--os-ink);
  font-size: 12px; font-weight: 650; text-align: left; text-decoration: none;
}
.os-topbar__dropdown a:hover,
.os-topbar__dropdown button:hover { background: var(--os-lime-soft); text-decoration: none; }

.os-topbar__clock {
  display: inline-flex; align-items: center; height: 24px; padding: 0 6px;
  border: 0; border-radius: 4px; background: transparent; color: var(--os-lime-soft);
  font-size: 11px; font-weight: 650;
}
.os-topbar__clock:hover { background: rgba(255, 255, 255, .15); }

.os-topbar__menu-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 24px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, .42);
  border-radius: 5px;
  background: rgba(255, 255, 255, .16);
  color: var(--os-white);
  flex: none;
}
.os-topbar__menu-btn:hover { background: rgba(255, 255, 255, .28); }

.os-mobile-drawer {
  position: fixed;
  top: var(--os-topbar-h);
  left: 0;
  right: 0;
  z-index: 649;
  padding: 12px;
  display: grid;
  gap: 10px;
  background: rgba(255, 255, 255, .97);
  backdrop-filter: blur(16px);
  border-bottom: 1.5px solid var(--os-line-strong);
  box-shadow: var(--os-shadow-pop);
  color: var(--os-ink);
  text-shadow: none;
}
.os-mobile-search {
  display: flex;
  gap: 6px;
}
.os-mobile-search input {
  flex: 1;
  min-width: 0;
  min-height: 32px;
  font-size: 13px;
}
.os-mobile-nav {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
}
.os-mobile-link {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 34px;
  padding: 0 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
  color: var(--os-ink);
  font-size: 13px;
  font-weight: 650;
  text-decoration: none;
}
.os-mobile-link.is-active {
  background: var(--os-lime-soft);
  border-color: var(--os-lime-border);
  color: var(--os-ink);
}
.os-mobile-themes {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

@media (max-width: 1220px) {
  .os-topbar__clock { display: none; }
}
@media (max-width: 1040px) {
  .os-theme-switch { display: none; }
  .os-topbar__search input { width: 84px; }
}
@media (max-width: 820px) {
  .os-topbar__menu-btn { display: inline-flex; }
  .os-topbar__nav { display: none; }
}
@media (max-width: 540px) {
  .os-topbar { padding: 0 8px; }
  .os-topbar__search { display: none; }
  .os-topbar__user-name { display: none; }
}
</style>
