<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'
import { useAudioStore } from '../stores/audio'
import { appForRoute, apps } from './apps'
import { useWindows } from './windows'
import { readLocal } from '../planner/storage'
import { visitRewardsKey } from '../visitDemo'
import OsIcon from './OsIcon.vue'

defineProps({
  isAdmin: { type: Boolean, default: false },
})

const emit = defineEmits(['open-chat', 'logout'])

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const audio = useAudioStore()
const win = useWindows()

function toggleLauncher() {
  launcherOpen.value = !launcherOpen.value
  audio.playSfx(launcherOpen.value ? 'open' : 'close')
}

const launcherOpen = ref(false)
const activeApp = computed(() => appForRoute(route))

const dockItems = computed(() => apps.filter(a => a.desktop))
const mainApps = computed(() => apps.filter(a => a.group === 'main'))
const personalApps = computed(() => apps.filter(a => a.group === 'personal'))

const collectedCount = computed(() => {
  const list = readLocal(visitRewardsKey, [])
  return Array.isArray(list) ? list.length : 0
})

function onDocClick(event) {
  if (!launcherOpen.value) return
  if (!event.target.closest?.('.os-dock-launcher')) {
    launcherOpen.value = false
  }
}

watch(() => route.fullPath, () => {
  launcherOpen.value = false
})

onMounted(() => document.addEventListener('click', onDocClick))
onBeforeUnmount(() => document.removeEventListener('click', onDocClick))
</script>

<template>
  <!-- Signature Floating Translucent Aqua App Dock (inspired by hero reference) -->
  <nav class="os-dock-wrap" aria-label="앱 독">
    <div class="os-dock">
      <!-- All Apps / Start Popover Trigger -->
      <div class="os-dock-launcher">
        <button
          type="button"
          class="os-dock-btn os-dock-btn--start"
          :class="{ 'is-active': launcherOpen }"
          title="모든 프로그램"
          aria-label="TRIPBIT OS 시작 메뉴"
          :aria-expanded="launcherOpen"
          @click.stop="toggleLauncher"
        >
          <span class="os-dock-tile os-dock-tile--lime">
            <OsIcon name="logo" :size="24"/>
          </span>
        </button>

        <div
          v-if="launcherOpen"
          class="os-start-menu"
          role="dialog"
          aria-label="TRIPBIT OS 프로그램 런처"
          @keydown.esc="launcherOpen = false"
        >
          <header class="os-start-menu__bar">
            <OsIcon name="logo" :size="15"/>
            <span>TRIPBIT OS · 프로그램 런처</span>
          </header>
          <div class="os-start-menu__grid">
            <div class="os-start-menu__col">
              <p class="os-start-menu__kicker">MAIN APPS</p>
              <RouterLink v-for="item in mainApps" :key="item.id" :to="item.path" class="os-start-row" @click="launcherOpen = false">
                <OsIcon :name="item.icon" :size="20"/>
                <span><strong>{{ item.title }}</strong><small>{{ item.hint }}</small></span>
              </RouterLink>
            </div>
            <div class="os-start-menu__col os-start-menu__col--side">
              <p class="os-start-menu__kicker">MY SPACE</p>
              <RouterLink v-for="item in personalApps" :key="item.id" :to="item.path" class="os-start-row" @click="launcherOpen = false">
                <OsIcon :name="item.icon" :size="18"/>
                <span><strong>{{ item.title }}</strong></span>
              </RouterLink>
              <hr class="os-start-sep">
              <RouterLink to="/account" class="os-start-row" @click="launcherOpen = false">
                <OsIcon name="account" :size="18"/>
                <span><strong>제어판 · 내 계정</strong></span>
              </RouterLink>
              <RouterLink v-if="isAdmin" to="/admin" class="os-start-row" @click="launcherOpen = false">
                <OsIcon name="admin" :size="18"/>
                <span><strong>시스템 모니터</strong></span>
              </RouterLink>
            </div>
          </div>
          <footer class="os-start-menu__foot">
            <button type="button" class="os-btn os-btn--sm" @click="launcherOpen = false; win.minimizeAll(router)">
              <OsIcon name="desktop" :size="14"/>
              바탕화면 보기
            </button>
            <button v-if="auth.member" type="button" class="os-btn os-btn--sm os-btn--danger" @click="launcherOpen = false; emit('logout')">
              로그아웃
            </button>
            <RouterLink v-else to="/login" class="os-btn os-btn--sm os-btn--primary" @click="launcherOpen = false">
              로그인
            </RouterLink>
          </footer>
        </div>
      </div>

      <span class="os-dock__sep" aria-hidden="true"/>

      <!-- Dock App Icons -->
      <RouterLink
        v-for="item in dockItems"
        :key="item.id"
        :to="item.path"
        class="os-dock-btn"
        :class="{
          'is-active': activeApp?.id === item.id,
          'is-open': win.openIds.includes(item.id),
        }"
        :title="item.title"
        :aria-label="item.title"
      >
        <span class="os-dock-tile">
          <OsIcon :name="item.icon" :size="26"/>
          <span v-if="item.id === 'collection' && collectedCount > 0" class="os-dock-badge">{{ collectedCount }}</span>
        </span>
        <span class="os-dock-tip" aria-hidden="true">{{ item.label }}</span>
        <span class="os-dock-dot" aria-hidden="true"/>
      </RouterLink>

      <span class="os-dock__sep" aria-hidden="true"/>

      <!-- TRIPBOT Quick Dock Tile -->
      <button
        type="button"
        class="os-dock-btn"
        title="TRIPBOT 여행 도우미"
        aria-label="TRIPBOT 여행 도우미 열기"
        @click="emit('open-chat')"
      >
        <span class="os-dock-tile os-dock-tile--bot">
          <OsIcon name="assistant" :size="26"/>
        </span>
        <span class="os-dock-tip" aria-hidden="true">TRIPBOT</span>
      </button>
    </div>
  </nav>
</template>

<style scoped>
.os-dock-wrap {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 10px;
  z-index: 620;
  display: flex;
  justify-content: center;
  padding: 0 12px;
  pointer-events: none;
}

.os-dock {
  pointer-events: auto;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
  padding: 6px 10px;
  border: 1.5px solid rgba(255, 255, 255, .92);
  border-radius: 16px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .82) 0%, rgba(235, 245, 255, .74) 100%);
  backdrop-filter: blur(18px);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .98),
    0 12px 28px -10px rgba(24, 58, 138, .35),
    0 2px 6px rgba(24, 58, 138, .12);
}

.os-dock__sep {
  width: 1px;
  height: 28px;
  margin: 0 2px;
  background: rgba(75, 130, 234, .28);
  flex: none;
}

.os-dock-btn {
  position: relative;
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  padding: 0;
  border: 0;
  background: transparent;
  text-decoration: none;
}
.os-dock-btn:hover { text-decoration: none; }

.os-dock-tile {
  position: relative;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(107, 149, 216, .55);
  border-radius: 10px;
  background: linear-gradient(180deg, #ffffff 0%, #ebf4ff 54%, #dcebff 100%);
  box-shadow:
    inset 0 1.5px 0 rgba(255, 255, 255, .95),
    0 3px 6px rgba(24, 58, 138, .14);
  transition: transform var(--os-fast) var(--os-ease), border-color var(--os-fast), box-shadow var(--os-fast);
}
.os-dock-tile--lime {
  border-color: var(--os-lime-border);
  background: var(--os-btn-lime-gloss);
}
.os-dock-tile--bot {
  border-color: var(--os-blue-400);
  background: linear-gradient(180deg, #eff8ff 0%, #cce8ff 100%);
}

.os-dock-btn:hover .os-dock-tile {
  transform: translateY(-5px) scale(1.08);
  border-color: var(--os-blue-500);
  box-shadow:
    inset 0 1.5px 0 rgba(255, 255, 255, 1),
    0 8px 16px -4px rgba(47, 105, 228, .32);
}
.os-dock-btn.is-active .os-dock-tile {
  border-color: var(--os-blue-600);
  background: linear-gradient(180deg, #f9ffc2 0%, #e9ff70 100%);
}

/* Red notification badge (like hero image's dock pill) */
.os-dock-badge {
  position: absolute;
  top: -5px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  display: grid;
  place-items: center;
  border: 1.5px solid var(--os-white);
  border-radius: 999px;
  background: var(--os-coral);
  color: var(--os-white);
  font-family: var(--os-font-mono);
  font-size: 9.5px;
  font-weight: 800;
  line-height: 1;
}

.os-dock-dot {
  width: 5px;
  height: 5px;
  margin-top: 2px;
  border-radius: 999px;
  background: transparent;
}
.os-dock-btn.is-open .os-dock-dot { background: var(--os-blue-400); }
.os-dock-btn.is-active .os-dock-dot { background: var(--os-blue-600); width: 12px; }

/* Hover tooltip */
.os-dock-tip {
  position: absolute;
  bottom: calc(100% + 10px);
  padding: 3px 8px;
  border: 1px solid var(--os-line-dark);
  border-radius: 4px;
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: 2px 2px 0 rgba(17, 34, 71, .16);
  opacity: 0;
  pointer-events: none;
  transform: translateY(4px);
  transition: opacity var(--os-fast), transform var(--os-fast);
}
.os-dock-btn:hover .os-dock-tip {
  opacity: 1;
  transform: translateY(0);
}

/* Start launcher popover */
.os-dock-launcher { position: relative; }
.os-start-menu {
  position: absolute;
  left: 0;
  bottom: calc(100% + 14px);
  width: min(440px, calc(100vw - 24px));
  border: 1.5px solid var(--os-line-strong);
  border-radius: var(--os-radius-win);
  background: rgba(255, 255, 255, .96);
  backdrop-filter: blur(16px);
  box-shadow: var(--os-shadow-pop);
  overflow: hidden;
}
.os-start-menu__bar {
  display: flex; align-items: center; gap: 7px;
  height: 30px; padding: 0 10px;
  background: var(--os-titlebar-bg);
  color: var(--os-white);
  font-size: 12px; font-weight: 700;
}
.os-start-menu__grid { display: grid; grid-template-columns: 1.15fr 1fr; }
.os-start-menu__col { padding: 10px; display: grid; align-content: start; gap: 2px; }
.os-start-menu__col--side { background: var(--os-sky-25); border-left: 1px solid var(--os-line-soft); }
.os-start-menu__kicker {
  margin: 2px 6px 6px;
  font-family: var(--os-font-pixel);
  font-size: 9.5px;
  color: var(--os-blue-600);
}
.os-start-row {
  display: flex; align-items: center; gap: 8px;
  padding: 6px 7px; border-radius: 5px;
  color: var(--os-ink); text-decoration: none;
}
.os-start-row:hover { background: var(--os-lime-soft); text-decoration: none; }
.os-start-row > span { display: grid; }
.os-start-row strong { font-size: 12.5px; font-weight: 650; }
.os-start-row small { font-size: 10.5px; color: var(--os-ink-3); }
.os-start-sep { border: 0; border-top: 1px solid var(--os-line-soft); margin: 5px 4px; }
.os-start-menu__foot {
  display: flex; align-items: center; justify-content: space-between;
  padding: 8px 10px;
  background: var(--os-sky-50);
  border-top: 1px solid var(--os-line);
}

@media (hover: none) {
  .os-dock-tip { display: none; }
  .os-dock-btn:hover .os-dock-tile { transform: none; }
}

@media (max-width: 680px) {
  .os-dock-wrap { bottom: 6px; padding: 0 8px; }
  .os-dock { overflow-x: auto; padding: 5px 8px; gap: 4px; border-radius: 13px; scrollbar-width: none; }
  .os-dock-tile { width: 34px; height: 34px; border-radius: 8px; }
  .os-start-menu { left: 50%; transform: translateX(-50%); }
  .os-start-menu__grid { grid-template-columns: 1fr; }
  .os-start-menu__col--side { border-left: 0; border-top: 1px solid var(--os-line-soft); }
}
</style>
