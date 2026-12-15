<script setup>
import { computed, defineAsyncComponent, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import AuthView from './AuthView.vue'
import TripbitHome from './TripbitHome.vue'
import OrbitalObject from './OrbitalObject.vue'
import TripiChat from './TripiChat.vue'
import AccountView from './AccountView.vue'
import ExploreView from './ExploreView.vue'
import JourneysView from './JourneysView.vue'
import TravelDemo from './TravelDemo.vue'
import LandmarkObservatory from './LandmarkObservatory.vue'
import './remaining.css'
import PlannerView from './planner/PlannerView.vue'
import './tripbit.css'
import './space-terminal.css'
import './collage-tokens.css'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const restoring = ref(true)
const development = import.meta.env.DEV
const AdminPreview = development ? defineAsyncComponent(() => import('./AdminView.vue')) : null
const profilePreview = computed(() => development && route.path === '/account' && route.query.preview === '1')
const keyword = ref('')
const rocketArtwork = import.meta.env.BASE_URL + 'tripbit-rocket.svg'
const main = ref(null)
const accountMenu = ref(null)
const tripBot = ref(null)
const loggingOut = ref(false)
const accountError = ref('')
const menu = [
  ['/', '홈'],
  ['/explore', '관광지 탐색'],
  ['/planner', '여행 플래너'],
  ['/trips', '나의 여행 일정'],
  ['/island', '나의 여행 공간'],
  ['/records', '여행 기록'],
  ['/community', '커뮤니티'],
]
const authPage = computed(() => ['/login', '/signup', '/forgot-password', '/reset-password'].includes(route.path))
const primaryMenu = [
  ['/', '홈', 'M2 10l8-7 8 7M4 9v8h4v-5h4v5h4V9'],
  ['/island', '랜드마크', 'M6 3h8v5a4 4 0 0 1-8 0zm0 2H3v2a3 3 0 0 0 3 3m8-5h3v2a3 3 0 0 1-3 3m-4 2v5m-4 0h8'],
  ['/travel-test', '여행 유형 테스트', 'M10 2l2.5 5.2 5.7.8-4.1 4 .9 5.7-5-2.7-5 2.7.9-5.7-4.1-4 5.7-.8z'],
  ['/planner', 'AI 항로 설계소'],
  ['/trips', '내 여행', 'M5 8a4 4 0 0 1 4-4h2a4 4 0 0 1 4 4v9H5zm3-4V2h4v2M7 11h6v4H7z'],
  ['/community', '커뮤니티', 'M3 4h14v10H9l-4 3v-3H3zM6 8h8m-8 3h5'],
]
const workspaceTitle = computed(() =>
  primaryMenu.find(([path]) => path === route.path)?.[1]
  ?? menu.find(([path]) => path === route.path)?.[1]
  ?? (authPage.value ? '계정 접속' : route.path === '/account' ? '마이페이지' : route.name === 'admin-preview' ? '운영 콘솔' : 'TRIPBIT'),
)
const alignedWorkspace = computed(() => primaryMenu.some(([path]) => path === route.path))
const workspaceBody = ref(null)
const loginLink = computed(() => ({
  path: '/login',
  ...(route.path !== '/' && menu.some(([path]) => path === route.path) ? { query: { next: route.fullPath } } : {}),
}))
watch(() => route.fullPath, () => {
  if (accountMenu.value) accountMenu.value.open = false
})
watch(() => route.path, () => nextTick(() => {
  if (workspaceBody.value) workspaceBody.value.scrollTop = 0
  main.value?.focus({ preventScroll: true })
}))

function closeAccount() {
  if (!accountMenu.value?.open) return
  accountMenu.value.open = false
  accountMenu.value.querySelector('summary')?.focus()
}

async function logout() {
  if (loggingOut.value) return
  loggingOut.value = true
  accountError.value = ''
  try {
    await auth.logout()
    await nextTick()
    main.value?.focus({ preventScroll: true })
  }
  catch (error) { accountError.value = error.message }
  finally { loggingOut.value = false }
}


async function restoreSession() {
  restoring.value = true
  await auth.restore()
  restoring.value = false
}
onMounted(restoreSession)
function search() {
  router.push({ path: '/explore', query: { keyword: keyword.value.trim() } })
}
</script>

<template>
  <svg class="clay-lighting-defs" width="0" height="0" aria-hidden="true">
    <defs>
      <filter id="tripbit-clay-light" x="-18%" y="-18%" width="136%" height="145%" color-interpolation-filters="sRGB">
        <feGaussianBlur in="SourceAlpha" stdDeviation="3" result="roundedAlpha"/>
        <feSpecularLighting in="roundedAlpha" surfaceScale="10" specularConstant=".29" specularExponent="13" lighting-color="#ffe6bf" result="light">
          <feDistantLight azimuth="230" elevation="47"/>
        </feSpecularLighting>
        <feComposite in="light" in2="SourceAlpha" operator="in" result="rim"/>
        <feBlend in="SourceGraphic" in2="rim" mode="screen"/>
      </filter>
    </defs>
  </svg>
  <a class="site-skip" href="#main-content" @click.prevent="main?.focus()">본문 바로가기</a>
  <div class="tripbit-desktop">
    <header class="site-header tripbit-shell-bar">
      <div class="tripbit-brand-group">
        <RouterLink class="brand tripbit-brand" to="/">
          <svg class="orbital-brand-icon" viewBox="0 0 42 36" aria-hidden="true">
            <circle cx="20" cy="18" r="11" fill="#ffdc9c"/>
            <ellipse cx="20" cy="18" rx="19" ry="6" transform="rotate(-32 20 18)" fill="none" stroke="#fff0c9" stroke-width="2"/>
            <path d="m30 2 2 4 4 2-4 2-2 4-2-4-4-2 4-2z" fill="#fff5db"/>
          </svg>
          TRIPBIT
        </RouterLink>
        <span class="tripbit-version"><b aria-hidden="true">+</b> Orbital Deck</span>
      </div>
      <nav class="portal-nav" aria-label="주 메뉴">
        <RouterLink v-for="[path, label, icon] in primaryMenu" :key="path" :to="path" class="retro-button" :class="{ 'retro-accent': route.path === path }">
          <img v-if="path === '/planner'" class="tripbit-nav-icon" :src="rocketArtwork" alt="">
          <svg v-else class="tripbit-nav-icon" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path :d="icon"/></svg>
          {{ label }}
        </RouterLink>
      </nav>
      <div class="tripbit-right-tools">
        <form class="portal-search" role="search" aria-label="관광지 검색" @submit.prevent="search">
          <button type="submit" aria-label="검색" class="portal-search-submit">
            <svg viewBox="0 0 20 20" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="8.5" cy="8.5" r="5"/><path d="m12.5 12.5 4.2 4.2"/></svg>
          </button>
          <input v-model="keyword" type="search" aria-label="관광지 검색" maxlength="100" placeholder="여행지 검색…">
        </form>
        <div class="tripbit-account">
          <TripiChat ref="tripBot">
            <template #launch-avatar><OrbitalObject kind="robot" badge/></template>
          </TripiChat>
          <details v-if="auth.member" ref="accountMenu" class="site-account-menu" @keydown.esc="closeAccount" @focusout="accountMenu && !$event.currentTarget.contains($event.relatedTarget) && (accountMenu.open = false)">
            <summary class="account"><span class="site-account-avatar" aria-hidden="true">{{ auth.member.nickname.slice(0, 1) }}</span><span class="site-account-name">{{ auth.member.nickname }}</span><span aria-hidden="true">▾</span></summary>
            <div class="site-account-links">
              <RouterLink to="/account" @click="closeAccount">마이페이지</RouterLink>
              <RouterLink v-if="development && auth.member.role === 'ADMIN'" to="/admin" @click="closeAccount">관리자 대시보드</RouterLink>
              <button type="button" :disabled="loggingOut" @click="logout">{{ loggingOut ? '로그아웃 중…' : '로그아웃' }}</button>
              <p v-if="accountError" class="error" role="alert">{{ accountError }}</p>
            </div>
          </details>
          <RouterLink v-else-if="!authPage && !restoring" class="account" :to="loginLink">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8M4 21v-2a8 6 0 0 1 16 0v2"/></svg>
            로그인
          </RouterLink>
        </div>
      </div>
    </header>
  </div>
  <main id="main-content" ref="main" class="site-main" :class="{ 'site-main-home': route.path === '/', 'site-main-aligned': alignedWorkspace }" tabindex="-1">
    <TripbitHome v-if="route.path === '/'" @open-chat="tripBot?.open()"/>
    <div v-else :key="route.path" class="retro-workspace">
    <div class="retro-workspace-title">{{ workspaceTitle }}</div>
    <div ref="workspaceBody" class="retro-workspace-body">
    <div v-if="authPage" class="retro-auth-terminal">
      <div class="retro-auth-brand"><img :src="rocketArtwork" alt="" width="96" height="76"><strong>TRIPBIT</strong><span>우주 항로 플래너와<br>나만의 랜드마크 행성</span></div>
      <AuthView :key="route.path"/>
    </div>
    <template v-else-if="route.path === '/account'">
      <AccountView v-if="profilePreview" key="preview" preview/>
      <p v-else-if="restoring" role="status">로그인 상태를 확인하고 있습니다.</p>
      <AccountView v-else-if="auth.member" key="account"/>
      <section v-else class="remaining-cover remaining-account-guest"><div><h1>마이페이지</h1><p>로그인하고 나의 계정과 여행 활동을 확인하세요.</p><p v-if="auth.error" class="error" role="status">{{ auth.error }}</p><div class="actions"><RouterLink class="primary" :to="loginLink">로그인</RouterLink><button v-if="auth.error" type="button" class="secondary" @click="restoreSession">다시 연결</button><RouterLink v-if="development" class="secondary" :to="{ path: '/account', query: { preview: '1' } }">UI 미리보기</RouterLink></div></div><img :src="rocketArtwork" alt=""></section>
    </template>
    <ExploreView v-else-if="route.path === '/explore'" :key="route.fullPath"/>
    <PlannerView v-else-if="route.path === '/planner' || route.path === '/travel-test'" :test-only="route.path === '/travel-test'"/>
    <JourneysView v-else-if="route.path === '/trips'"/>
    <component :is="AdminPreview" v-else-if="AdminPreview && route.name === 'admin-preview'"/>
    <section v-else-if="route.name === 'not-found'" class="auth-card panel stack">
      <h1>페이지를 찾을 수 없어요</h1>
      <p>주소를 확인하거나 홈에서 다시 찾아보세요.</p>
      <RouterLink to="/" class="primary">홈으로 가기</RouterLink>
    </section>
    <LandmarkObservatory v-else-if="route.path === '/island'"/>
    <TravelDemo v-else :page="route.path"/>
    </div>
    </div>
    <footer>TRIPBIT</footer>
  </main>
</template>
