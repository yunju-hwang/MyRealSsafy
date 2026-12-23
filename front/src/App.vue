<script setup>
import { computed, defineAsyncComponent, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { useAudioStore } from './stores/audio'
import { useNotifications } from './stores/notifications'
import { appForRoute, authPaths } from './os/apps'
import { useWindows } from './os/windows'
import { useOsTheme } from './os/theme'
import OsWallpaper from './os/OsWallpaper.vue'
import OsTopBar from './os/OsTopBar.vue'
import OsWindow from './os/OsWindow.vue'
import OsTaskbar from './os/OsTaskbar.vue'
import OsBootSplash from './os/OsBootSplash.vue'
import OsDesktopPets from './os/OsDesktopPets.vue'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import AuthView from './AuthView.vue'
import TripbitHome from './TripbitHome.vue'
import TripiChat from './TripiChat.vue'
import AccountView from './AccountView.vue'
import ExploreView from './ExploreView.vue'
import JourneysView from './JourneysView.vue'
import DesktopView from './DesktopView.vue'
import LandmarkCollection from './LandmarkCollection.vue'
import TravelDemo from './TravelDemo.vue'
import CommunityView from './CommunityView.vue'
import TravelRecordsView from './TravelRecordsView.vue'
import NotificationsView from './NotificationsView.vue'
import HotPlacesView from './HotPlacesView.vue'
import TourismUpdatesView from './TourismUpdatesView.vue'
import TermsView from './TermsView.vue'
import LandmarkObservatory from './LandmarkObservatory.vue'
import PlannerView from './planner/PlannerView.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const audio = useAudioStore()
const notifications = useNotifications()
const win = useWindows()
const theme = useOsTheme()

const restoring = ref(true)
const development = import.meta.env.DEV
const AdminView = defineAsyncComponent(() => import('./AdminView.vue'))
const isAdmin = computed(() => auth.member?.role === 'ADMIN')
const profilePreview = computed(() => development && route.path === '/account' && route.query.preview === '1')
const authPage = computed(() => authPaths.includes(route.path))
const activeApp = computed(() => appForRoute(route))

const mainRef = ref(null)
const windowRef = ref(null)
const homeRef = ref(null)
const tripBot = ref(null)
const loggingOut = ref(false)
const accountError = ref('')

function openChat(initial = '') {
  if (!activeApp.value && homeRef.value) {
    homeRef.value.focusChat(initial)
    return
  }
  tripBot.value?.open(initial)
}

const loginLink = computed(() => ({
  path: '/login',
  ...(route.path !== '/' && !authPage.value ? { query: { next: route.fullPath } } : {}),
}))

watch(() => route.fullPath, () => {
  win.syncRoute(route)
}, { immediate: true })

watch(() => auth.member?.memberId, memberId => {
  if (memberId != null) notifications.refresh()
  else notifications.clear()
})

watch(() => route.path, () => nextTick(() => {
  windowRef.value?.scrollTop()
  mainRef.value?.focus({ preventScroll: true })
}))

async function logout() {
  if (loggingOut.value) return
  loggingOut.value = true
  accountError.value = ''
  try {
    await auth.logout()
    await nextTick()
    mainRef.value?.focus({ preventScroll: true })
  } catch (error) {
    accountError.value = error.message
  } finally {
    loggingOut.value = false
  }
}

async function restoreSession() {
  restoring.value = true
  await auth.restore()
  restoring.value = false
}

function handleGlobalUiClick(event) {
  const el = event.target?.closest?.('button, a, summary')
  if (!el || el.disabled) return
  // Skip controls that already emit their own dedicated SFX
  if (el.closest('[data-audio-toggle="true"], .aw-pill, .y2k-wave-step, .os-pet, .os-dock-btn--start')) return
  if (el.closest('.os-win__btn--close, .y2k-bm-close')) {
    audio.playSfx('close')
  } else if (el.closest('.os-theme-btn, .y2k-star-bookmarks-btn')) {
    audio.playSfx('glass')
  } else if (el.closest('.os-dock-btn, .os-topbar__link, .os-start-row, .desktop-folder')) {
    audio.playSfx('select')
  } else {
    audio.playSfx('click')
  }
}

onMounted(() => {
  theme.initBoot()
  audio.init()
  restoreSession()
  document.addEventListener('click', handleGlobalUiClick, { passive: true })
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleGlobalUiClick)
})
</script>

<template>
  <a class="sr-only" href="#main-content" @click.prevent="mainRef?.focus()">본문 바로가기</a>

  <OsBootSplash v-if="theme.showBoot"/>
  <OsWallpaper/>

  <div class="os-shell" :class="{ 'is-max': win.maximized && activeApp }">
    <OsTopBar :restoring="restoring" :is-admin="isAdmin" @logout="logout">
      <template #assistant>
        <TripiChat v-if="activeApp" ref="tripBot"/>
      </template>
    </OsTopBar>

    <main id="main-content" ref="mainRef" class="os-stage" tabindex="-1">
      <!-- Editorial Interactive Multi-Window Y2K Desktop ('/') -->
      <TripbitHome v-if="!activeApp" ref="homeRef"/>

      <!-- Active Program Window -->
      <OsWindow
        v-else
        ref="windowRef"
        :key="activeApp.id"
        :app="activeApp"
        :maximized="win.maximized"
        @minimize="win.minimize(activeApp.id, router)"
        @toggle-maximize="win.toggleMaximize()"
        @close="win.close(activeApp.id, router)"
      >
        <AuthView v-if="authPage" :key="route.path"/>

        <template v-else-if="route.path === '/account'">
          <AccountView v-if="profilePreview" key="preview" preview/>
          <div v-else-if="restoring" class="os-empty" role="status">
            <OsPixelSprites kind="ghost" :size="48"/>
            <p>로그인 상태를 확인하고 있습니다…</p>
          </div>
          <AccountView v-else-if="auth.member" key="account"/>
          <section v-else class="os-guest-box">
            <OsPixelSprites kind="chibi" :size="48"/>
            <h1>마이페이지</h1>
            <p class="os-muted">로그인하고 나의 계정과 여행 활동을 확인하세요.</p>
            <p v-if="auth.error" class="os-alert" role="status">{{ auth.error }}</p>
            <div class="os-guest-actions">
              <RouterLink class="os-btn os-btn--primary" :to="loginLink">로그인</RouterLink>
              <button v-if="auth.error" type="button" class="os-btn" @click="restoreSession">다시 연결</button>
              <RouterLink v-if="development" class="os-btn" :to="{ path: '/account', query: { preview: '1' } }">UI 미리보기</RouterLink>
            </div>
          </section>
        </template>

        <ExploreView v-else-if="route.path === '/explore'" :key="route.fullPath"/>
        <PlannerView v-else-if="route.path === '/planner' || route.path === '/travel-test'" :test-only="route.path === '/travel-test'"/>
        <DesktopView v-else-if="route.path === '/desktop'"/>
        <LandmarkObservatory v-else-if="route.path === '/collection' && route.query.view === 'map'" from-collection/>
        <LandmarkCollection v-else-if="route.path === '/collection'"/>
        <JourneysView v-else-if="route.path === '/trips'"/>

        <template v-else-if="route.name === 'admin'">
          <AdminView v-if="development || isAdmin"/>
          <div v-else-if="restoring" class="os-empty" role="status">
            <OsIcon name="admin" :size="40"/>
            <p>로그인 상태를 확인하고 있습니다…</p>
          </div>
          <section v-else class="os-guest-box">
            <OsIcon name="admin" :size="44"/>
            <h1>관리자 권한이 필요해요</h1>
            <div class="os-guest-actions">
              <RouterLink v-if="!auth.member" class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: '/admin' } }">로그인</RouterLink>
              <RouterLink v-else class="os-btn" to="/">바탕화면으로</RouterLink>
            </div>
          </section>
        </template>

        <section v-else-if="route.name === 'not-found'" class="os-guest-box">
          <OsPixelSprites kind="ghost" :size="52"/>
          <h1>페이지를 찾을 수 없어요</h1>
          <p class="os-muted">주소를 확인하거나 바탕화면에서 다시 열어 보세요.</p>
          <div class="os-guest-actions">
            <RouterLink to="/" class="os-btn os-btn--primary">바탕화면으로</RouterLink>
          </div>
        </section>

        <LandmarkObservatory v-else-if="route.path === '/island' && (route.query.demo === '1' || route.query.view === 'map')" from-collection/>
        <LandmarkCollection v-else-if="route.path === '/island'"/>
        <CommunityView v-else-if="route.path === '/community'"/>
        <TravelRecordsView v-else-if="route.path === '/records'"/>
        <NotificationsView v-else-if="route.path === '/notifications'"/>
        <HotPlacesView v-else-if="route.path === '/hot-places'"/>
        <TourismUpdatesView v-else-if="route.path === '/tourism-updates'"/>
        <TermsView v-else-if="route.path === '/terms'"/>
        <TravelDemo v-else :page="route.path"/>
      </OsWindow>
    </main>

    <OsDesktopPets v-if="!activeApp"/>

    <p v-if="accountError" class="os-toast os-alert" role="alert">{{ accountError }}</p>

    <OsTaskbar :is-admin="isAdmin" @open-chat="openChat()" @logout="logout"/>
  </div>
</template>

<style scoped>
.os-shell {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 100%;
  padding-top: var(--os-topbar-h);
  padding-bottom: var(--os-taskbar-h);
  display: flex;
  flex-direction: column;
}

.os-stage {
  flex: 1;
  min-height: 0;
  padding: 12px 16px 8px;
  display: flex;
  flex-direction: column;
  outline: none;
}
.os-shell.is-max .os-stage { padding: 4px; }

.os-guest-box {
  margin: auto;
  max-width: 360px;
  padding: 32px 24px;
  display: grid;
  justify-items: center;
  text-align: center;
  gap: 10px;
}
.os-guest-box h1 { font-size: var(--os-text-xl); }
.os-guest-actions { display: flex; flex-wrap: wrap; justify-content: center; gap: 8px; margin-top: 6px; }

.os-toast {
  position: fixed;
  right: 14px;
  bottom: calc(var(--os-dock-h) + 18px);
  z-index: 750;
  box-shadow: var(--os-shadow-pop);
}

@media (max-width: 720px) {
  .os-stage { padding: 8px; }
}
</style>
