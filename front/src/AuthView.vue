<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'
import { openAuthorization, socialProviders } from './socialAuth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const form = ref({})
const checks = ref({})
const busy = ref(false)
const error = ref('')
const message = ref('')
const sentEmail = ref('')
const socialTerms = ref(false)
const socialReturnKey = 'tripbit.social-return'
const termsUrl = import.meta.env.VITE_TERMS_URL
const privacyUrl = import.meta.env.VITE_PRIVACY_URL
const returnPaths = new Set(['/', '/explore', '/planner', '/desktop', '/collection', '/trips', '/island', '/records', '/community', '/hot-places', '/tourism-updates', '/account', '/notifications', '/admin'])
function safeReturn(next) {
  if (typeof next !== 'string' || !next.startsWith('/') || /^\/[/\\]/.test(next)) return null
  const resolved = router.resolve(next)
  return returnPaths.has(resolved.path) ? resolved.fullPath : null
}
const returnTarget = computed(() => safeReturn(route.query.next))
const returnQuery = computed(() => returnTarget.value ? { next: returnTarget.value } : {})
const resetToken = route.path === '/reset-password' ? new URLSearchParams(route.hash.slice(1)).get('token') : null
if (resetToken && route.path === '/reset-password') {
  router.replace({ path: route.path, query: route.query, hash: '' })
}
const title = computed(() => ({
  '/login': '로그인', '/signup': '회원가입', '/forgot-password': '비밀번호 찾기', '/reset-password': '새 비밀번호 설정',
})[route.path])

async function run(operation) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  message.value = ''
  try { await operation() } catch (cause) { error.value = cause.message }
  finally { busy.value = false }
}

function check(field, path) {
  const value = form.value[field]
  if (!value) { error.value = '확인할 값을 입력해 주세요.'; return }
  return run(async () => {
    const result = await api(path + '?' + new URLSearchParams({ [field]: value }))
    if (value === form.value[field]) checks.value[field] = result.available ? '사용할 수 있습니다.' : '이미 사용 중입니다.'
  })
}

function sendVerification() {
  const email = form.value.email?.trim()
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    error.value = '인증 코드를 받을 이메일을 입력해 주세요.'
    return
  }
  return run(async () => {
    await api('/auth/signup/email-verification', { method: 'POST', body: { email } })
    if (form.value.email?.trim() === email) {
      sentEmail.value = email
      message.value = '이메일로 인증 코드를 보냈습니다. 코드는 10분 동안 유효합니다.'
    }
  })
}

function socialLogin(provider) {
  return run(async () => {
    const result = await api(`/auth/social/${provider}/authorize?termsAgreed=${socialTerms.value}`)
    try { sessionStorage.setItem(socialReturnKey, returnTarget.value || '/account') } catch {}
    openAuthorization(result.authorizationUrl)
  })
}

onMounted(() => {
  if (route.path !== '/login' || route.query.social !== 'success') return
  run(async () => {
    await auth.restore()
    if (!auth.member) throw new Error(auth.error || '소셜 로그인 세션을 불러오지 못했습니다.')
    let next
    try {
      next = sessionStorage.getItem(socialReturnKey)
      sessionStorage.removeItem(socialReturnKey)
    } catch {}
    await router.replace(safeReturn(next) || '/account')
  })
})

function submit() {
  return run(async () => {
    const { loginId, password, passwordConfirm, email, nickname, termsAgreed, newPassword } = form.value
    if (route.path === '/login') {
      await auth.login({ loginId, password })
      const { path, query, hash } = router.resolve(returnTarget.value || '/account')
      const courseDraft = router.options.history.state.courseDraft
      await router.replace({ path, query, hash, state: { courseDraft: path === '/community' ? courseDraft ?? null : null } })
    } else if (route.path === '/signup') {
      if (password !== passwordConfirm) throw new Error('비밀번호 확인이 일치하지 않습니다.')
      const emailVerificationCode = form.value.emailVerificationCode?.trim()
      await api('/auth/signup', { method: 'POST', body: { loginId, password, passwordConfirm, email, nickname,
        termsAgreed: Boolean(termsAgreed), ...(emailVerificationCode ? { emailVerificationCode } : {}) } })
      await router.replace({ path: '/login', query: { ...returnQuery.value, joined: '1' } })
    } else if (route.path === '/forgot-password') {
      await api('/auth/password/reset-request', { method: 'POST', body: { email } })
      message.value = '등록된 이메일인 경우 비밀번호 재설정 안내가 발송됩니다.'
    } else {
      if (!resetToken) throw new Error('메일에서 비밀번호 재설정 링크를 다시 열어 주세요.')
      if (newPassword !== passwordConfirm) throw new Error('비밀번호 확인이 일치하지 않습니다.')
      await api('/auth/password/reset', { method: 'POST', body: { resetToken, newPassword, passwordConfirm } })
      auth.clear()
      await router.replace({ path: '/login', query: { ...returnQuery.value, reset: '1' } })
    }
  })
}
</script>

<template>
  <section class="auth-card panel stack">
    <h1>{{ title }}</h1>
    <p v-if="route.query.joined" role="status">가입이 완료됐습니다. 새 계정으로 로그인해 주세요.</p>
    <p v-if="route.query.reset" role="status">비밀번호가 변경됐습니다.</p>
    <form class="stack" :class="{ 'console-signup': route.path === '/signup' }" :aria-busy="busy" @submit.prevent="submit">
      <template v-if="['/login', '/signup'].includes(route.path)">
        <div class="console-auth-field"><label class="field">아이디<input v-model="form.loginId" required :minlength="route.path === '/signup' ? 4 : undefined" maxlength="50" autocomplete="username" @input="delete checks.loginId"></label>
        <template v-if="route.path === '/signup'">
          <button class="secondary" type="button" :disabled="busy" @click="check('loginId', '/auth/check-id')">아이디 중복 확인</button>
          <small v-if="checks.loginId" role="status">{{ checks.loginId }}</small>
        </template>
        </div>
        <label class="field">비밀번호<input v-model="form.password" required :minlength="route.path === '/signup' ? 8 : undefined" maxlength="72" type="password" :autocomplete="route.path === '/login' ? 'current-password' : 'new-password'"></label>
      </template>
      <label v-if="route.path === '/reset-password'" class="field">새 비밀번호<input v-model="form.newPassword" required minlength="8" maxlength="72" type="password" autocomplete="new-password"></label>
      <label v-if="['/signup', '/reset-password'].includes(route.path)" class="field">비밀번호 확인<input v-model="form.passwordConfirm" required type="password" maxlength="72" autocomplete="new-password"></label>
      <div v-if="['/signup', '/forgot-password'].includes(route.path)" class="console-auth-field"><label class="field">이메일<input v-model="form.email" required type="email" maxlength="255" autocomplete="email" @input="delete checks.email; sentEmail = ''; form.emailVerificationCode = ''"></label>
      <template v-if="route.path === '/signup'">
        <button class="secondary" type="button" :disabled="busy" @click="check('email', '/auth/check-email')">이메일 중복 확인</button>
        <small v-if="checks.email" role="status">{{ checks.email }}</small>
        <button class="secondary" type="button" :disabled="busy" @click="sendVerification">이메일 인증 코드 받기</button>
        <label v-if="sentEmail" class="field">이메일 인증 코드<input v-model.trim="form.emailVerificationCode" autocomplete="one-time-code" maxlength="32" pattern="[a-f0-9]{32}"></label>
      </template></div>
      <template v-if="route.path === '/signup'">
        <label class="field">닉네임<input v-model="form.nickname" required minlength="2" maxlength="30" autocomplete="nickname"></label>
        <div class="auth-terms">
          <div v-if="termsUrl || privacyUrl" class="actions">
            <a v-if="termsUrl" :href="termsUrl" target="_blank" rel="noopener noreferrer">이용약관 (새 탭)</a>
            <a v-if="privacyUrl" :href="privacyUrl" target="_blank" rel="noopener noreferrer">개인정보 처리방침 (새 탭)</a>
          </div>
          <small v-if="!termsUrl || !privacyUrl">프로젝트 안내 · 공식 이용약관 및 개인정보 처리방침 링크는 준비 중입니다.</small>
          <label><input v-model="form.termsAgreed" required type="checkbox"> 필수 약관에 동의합니다</label>
        </div>
      </template>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="message" role="status">{{ message }}</p>
      <button class="primary" :disabled="busy">{{ busy ? '처리 중…' : route.path === '/forgot-password' ? '재설정 메일 요청' : title }}</button>
    </form>
    <section v-if="route.path === '/login'" class="stack" aria-label="소셜 로그인">
      <div class="actions">
        <button v-for="(label, provider) in socialProviders" :key="provider" type="button" class="secondary" :disabled="busy" @click="socialLogin(provider)">{{ label }}로 로그인</button>
      </div>
      <label><input v-model="socialTerms" type="checkbox"> 소셜 계정으로 처음 가입하는 경우 필수 약관에 동의합니다</label>
      <div v-if="termsUrl || privacyUrl" class="actions">
        <a v-if="termsUrl" :href="termsUrl" target="_blank" rel="noopener noreferrer">이용약관</a>
        <a v-if="privacyUrl" :href="privacyUrl" target="_blank" rel="noopener noreferrer">개인정보 처리방침</a>
      </div>
    </section>
    <div class="actions" v-if="route.path === '/login'"><RouterLink :to="{ path: '/signup', query: returnQuery }">회원가입</RouterLink><RouterLink :to="{ path: '/forgot-password', query: returnQuery }">비밀번호 찾기</RouterLink></div>
    <RouterLink v-else :to="{ path: '/login', query: returnQuery }">로그인으로 돌아가기</RouterLink>
  </section>
</template>


