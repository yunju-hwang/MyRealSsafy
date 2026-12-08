<script setup>
import { computed, defineAsyncComponent, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import AuthView from './AuthView.vue'
import HomeCompass from './HomeCompass.vue'
import TripiChat from './TripiChat.vue'
import AccountView from './AccountView.vue'
import ExploreView from './ExploreView.vue'
import JourneysView from './JourneysView.vue'
import TravelDemo from './TravelDemo.vue'
import './remaining.css'
import PlannerView from './planner/PlannerView.vue'
import './style.css'
import './shell.css'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const restoring = ref(true)
const development = import.meta.env.DEV
const AdminPreview = development ? defineAsyncComponent(() => import('./AdminView.vue')) : null
const profilePreview = computed(() => development && route.path === '/account' && route.query.preview === '1')
const keyword = ref('')
const islandArtwork = import.meta.env.BASE_URL + 'travel-island.svg'
const menuOpen = ref(false)
const menuToggle = ref(null)
const main = ref(null)
const accountMenu = ref(null)
const loggingOut = ref(false)
const accountError = ref('')
const menu = [
  ['/', '홈', 'M3 10l9-7 9 7v10h-6v-6H9v6H3z'],
  ['/explore', '관광지 탐색', 'M12 22s7-6 7-13a7 7 0 0 0-14 0c0 7 7 13 7 13z M12 6a3 3 0 1 0 0 6 3 3 0 0 0 0-6'],
  ['/planner', '여행 플래너', 'M12 2l2.5 7.5L22 12l-7.5 2.5L12 22l-2.5-7.5L2 12l7.5-2.5z'],
  ['/trips', '나의 여행 일정', 'M4 5h16v16H4z M4 10h16 M8 3v4m8-4v4'],
  ['/island', '나의 여행 공간', 'M12 3l9 5v9l-9 5-9-5V8z M3 8l9 5 9-5m-9 5v9'],
  ['/records', '여행 기록', 'M5 3h14v18H5z M8 8h8m-8 4h8m-8 4h5'],
  ['/community', '커뮤니티', 'M3 4h18v13H9l-6 4z M7 9h10m-10 4h7'],
]
const authPage = computed(() => ['/login', '/signup', '/forgot-password', '/reset-password'].includes(route.path))
const menuGroups = [
  { label: '둘러보기', links: [menu[0], menu[1], menu[2], menu[6]] },
  { label: '내 여행', links: menu.slice(3, 6) },
]
const currentMenu = computed(() => {
  if (route.name === 'admin-preview') return '관리자 미리보기'
  if (route.path === '/account') return '마이페이지'
  return menu.find(([path]) => path === route.path)?.[1] || '계정'
})
const loginLink = computed(() => ({
  path: '/login',
  ...(route.path !== '/' && menu.some(([path]) => path === route.path) ? { query: { next: route.fullPath } } : {}),
}))
watch(() => route.fullPath, () => {
  menuOpen.value = false
  if (accountMenu.value) accountMenu.value.open = false
})
watch(() => route.path, () => nextTick(() => main.value?.focus({ preventScroll: true })))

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


function closeMenuWithEscape() {
  if (!menuOpen.value) return
  menuOpen.value = false
  menuToggle.value?.focus()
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
  <a class="site-skip" href="#main-content" @click.prevent="main?.focus()">본문 바로가기</a>
  <header class="site-header" :class="{ 'site-header-home': route.path === '/' }">
    <RouterLink class="brand" to="/">My Real SSAFY</RouterLink>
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
      <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><path d="M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8M4 21v-2a8 6 0 0 1 16 0v2"/></svg>
      로그인
    </RouterLink>
  </header>
  <aside class="site-sidebar" aria-label="전체 메뉴" @keydown.esc="closeMenuWithEscape">
    <button ref="menuToggle" class="site-menu-toggle" type="button" :aria-expanded="menuOpen" aria-controls="site-menu" @click="menuOpen = !menuOpen">
      <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h16"/></svg>
      <span>전체 메뉴</span><span class="site-current">{{ currentMenu }}</span><span aria-hidden="true">{{ menuOpen ? '⌃' : '⌄' }}</span>
    </button>
    <div class="site-sidebar-content">
    <nav id="site-menu" class="site-menu" :class="{ 'is-open': menuOpen }" aria-label="주 메뉴">
      <div v-for="group in menuGroups" :key="group.label" class="site-menu-group">
        <p class="site-menu-heading">{{ group.label }}</p>
        <RouterLink v-for="[path, label, icon] in group.links" :key="path" :to="path" :aria-label="label" @click="menuOpen = false">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path :d="icon"/></svg>
          <span>{{ label }}</span>
        </RouterLink>
      </div>
    </nav>
    <TripiChat v-if="!authPage && !['admin-preview', 'not-found'].includes(route.name)"/>
    </div>
  </aside>
  <main id="main-content" ref="main" class="site-main" :class="{ 'site-main-home': route.path === '/' }" tabindex="-1">
    <template v-if="route.path === '/'">
      <section class="hero">
        <RouterLink to="/island" class="island island-button"><img class="island-art" :src="islandArtwork" alt="나의 여행 공간으로 이동"></RouterLink>
        <div class="hero-copy">
          <h1>여행할수록 넓어지는<br><em>나만의 여행 공간</em></h1>
          <p>국내 곳곳을 여행하고 랜드마크를 모아<br>나만의 특별한 여행 공간을 만들어 보세요.</p>
          <form class="searchbar" @submit.prevent="search"><input v-model="keyword" aria-label="관광지 검색" maxlength="100" placeholder="어디로 떠나고 싶으신가요?"><button class="primary">검색</button></form>
          <RouterLink class="planner-link" to="/planner">여행 플래너 시작하기 →</RouterLink>
        </div>
        <HomeCompass/>
      </section>
    </template>
    <AuthView v-else-if="authPage" :key="route.path"/>
    <template v-else-if="route.path === '/account'">
      <AccountView v-if="profilePreview" key="preview" preview/>
      <p v-else-if="restoring" role="status">로그인 상태를 확인하고 있습니다.</p>
      <AccountView v-else-if="auth.member" key="account"/>
      <section v-else class="remaining-cover remaining-account-guest"><div><h1>마이페이지</h1><p>로그인하고 나의 계정과 여행 활동을 확인하세요.</p><p v-if="auth.error" class="error" role="status">{{ auth.error }}</p><div class="actions"><RouterLink class="primary" :to="loginLink">로그인</RouterLink><button v-if="auth.error" type="button" class="secondary" @click="restoreSession">다시 연결</button><RouterLink v-if="development" class="secondary" :to="{ path: '/account', query: { preview: '1' } }">UI 미리보기</RouterLink></div></div><img :src="islandArtwork" alt=""></section>
    </template>
    <ExploreView v-else-if="route.path === '/explore'" :key="route.fullPath"/>
    <PlannerView v-else-if="route.path === '/planner'"/>
    <JourneysView v-else-if="route.path === '/trips'"/>
    <component :is="AdminPreview" v-else-if="AdminPreview && route.name === 'admin-preview'"/>
    <section v-else-if="route.name === 'not-found'" class="auth-card panel stack">
      <h1>페이지를 찾을 수 없어요</h1>
      <p>주소를 확인하거나 홈에서 다시 찾아보세요.</p>
      <RouterLink to="/" class="primary">홈으로 가기</RouterLink>
    </section>
    <TravelDemo v-else :page="route.path"/>
    <footer>My Real SSAFY</footer>
  </main>
</template>
