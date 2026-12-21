<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'
import OsIcon from './os/OsIcon.vue'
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
  '/login': '로그인',
  '/signup': '회원가입',
  '/forgot-password': '비밀번호 찾기',
  '/reset-password': '새 비밀번호 설정',
})[route.path])

const subtitle = computed(() => ({
  '/login': '아이디와 비밀번호를 입력해 TRIPBIT OS에 로그온하세요.',
  '/signup': '새 여행자 계정을 만들고 일정과 기록을 동기화하세요.',
  '/forgot-password': '가입한 이메일을 입력하면 재설정 안내를 보내드립니다.',
  '/reset-password': '계정에 사용할 새 비밀번호를 입력해 주세요.',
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
  <div class="auth-dialog">
    <nav v-if="route.path !== '/reset-password'" class="os-tabs auth-tabs" aria-label="인증 메뉴">
      <RouterLink
        class="os-tab"
        :class="{ 'is-active': route.path === '/login' }"
        :aria-current="route.path === '/login' ? 'page' : undefined"
        :to="{ path: '/login', query: returnQuery }"
      >
        로그인
      </RouterLink>
      <RouterLink
        class="os-tab"
        :class="{ 'is-active': route.path === '/signup' }"
        :aria-current="route.path === '/signup' ? 'page' : undefined"
        :to="{ path: '/signup', query: returnQuery }"
      >
        회원가입
      </RouterLink>
      <RouterLink
        class="os-tab"
        :class="{ 'is-active': route.path === '/forgot-password' }"
        :aria-current="route.path === '/forgot-password' ? 'page' : undefined"
        :to="{ path: '/forgot-password', query: returnQuery }"
      >
        비밀번호 찾기
      </RouterLink>
    </nav>

    <div class="auth-body">
      <div class="auth-intro">
        <OsIcon :name="route.path === '/login' ? 'key' : 'lock'" :size="route.path === '/login' ? 24 : 18"/>
        <p class="os-meta">{{ subtitle }}</p>
      </div>

      <p v-if="route.query.joined" class="os-alert os-alert--ok" role="status">
        가입이 완료됐습니다. 새 계정으로 로그인해 주세요.
      </p>
      <p v-if="route.query.reset" class="os-alert os-alert--ok" role="status">
        비밀번호가 변경됐습니다.
      </p>

      <form class="auth-form" :aria-busy="busy" @submit.prevent="submit">
        <template v-if="['/login', '/signup'].includes(route.path)">
          <div class="auth-field-group">
            <label class="os-field">
              <span>아이디</span>
              <div class="auth-inline-input">
                <input
                  v-model="form.loginId"
                  class="os-input"
                  required
                  :minlength="route.path === '/signup' ? 4 : undefined"
                  maxlength="50"
                  autocomplete="username"
                  placeholder="아이디 입력"
                  @input="delete checks.loginId"
                >
                <button
                  v-if="route.path === '/signup'"
                  class="os-btn"
                  type="button"
                  :disabled="busy"
                  @click="check('loginId', '/auth/check-id')"
                >
                  중복 확인
                </button>
              </div>
            </label>
            <small v-if="route.path === '/signup' && checks.loginId" class="auth-check-status" role="status">
              {{ checks.loginId }}
            </small>
          </div>

          <label class="os-field">
            <span>비밀번호</span>
            <input
              v-model="form.password"
              class="os-input"
              required
              :minlength="route.path === '/signup' ? 8 : undefined"
              maxlength="72"
              type="password"
              :autocomplete="route.path === '/login' ? 'current-password' : 'new-password'"
              placeholder="비밀번호 입력"
            >
          </label>
        </template>

        <label v-if="route.path === '/reset-password'" class="os-field">
          <span>새 비밀번호</span>
          <input
            v-model="form.newPassword"
            class="os-input"
            required
            minlength="8"
            maxlength="72"
            type="password"
            autocomplete="new-password"
            placeholder="8자 이상 입력"
          >
        </label>

        <label v-if="['/signup', '/reset-password'].includes(route.path)" class="os-field">
          <span>비밀번호 확인</span>
          <input
            v-model="form.passwordConfirm"
            class="os-input"
            required
            type="password"
            maxlength="72"
            autocomplete="new-password"
            placeholder="비밀번호 다시 입력"
          >
        </label>

        <div v-if="['/signup', '/forgot-password'].includes(route.path)" class="auth-field-group">
          <label class="os-field">
            <span>이메일</span>
            <div class="auth-inline-input">
              <input
                v-model="form.email"
                class="os-input"
                required
                type="email"
                maxlength="255"
                autocomplete="email"
                placeholder="name@example.com"
                @input="delete checks.email; sentEmail = ''; form.emailVerificationCode = ''"
              >
              <button
                v-if="route.path === '/signup'"
                class="os-btn"
                type="button"
                :disabled="busy"
                @click="check('email', '/auth/check-email')"
              >
                중복 확인
              </button>
            </div>
          </label>
          <small v-if="route.path === '/signup' && checks.email" class="auth-check-status" role="status">
            {{ checks.email }}
          </small>
          <div v-if="route.path === '/signup'" class="auth-inline-input">
            <button
              class="os-btn os-btn--sm"
              type="button"
              :disabled="busy"
              @click="sendVerification"
            >
              이메일 인증 코드 받기
            </button>
          </div>
          <label v-if="route.path === '/signup' && sentEmail" class="os-field">
            <span>이메일 인증 코드</span>
            <input
              v-model.trim="form.emailVerificationCode"
              class="os-input"
              autocomplete="one-time-code"
              maxlength="32"
              pattern="[a-f0-9]{32}"
              placeholder="인증 코드 입력"
            >
          </label>
        </div>

        <template v-if="route.path === '/signup'">
          <label class="os-field">
            <span>닉네임</span>
            <input
              v-model="form.nickname"
              class="os-input"
              required
              minlength="2"
              maxlength="30"
              autocomplete="nickname"
              placeholder="2~30자 닉네임"
            >
          </label>

          <fieldset class="os-group auth-terms">
            <legend>약관 동의</legend>
            <div v-if="termsUrl || privacyUrl" class="auth-terms__links">
              <a v-if="termsUrl" :href="termsUrl" target="_blank" rel="noopener noreferrer">이용약관 (새 탭)</a>
              <a v-if="privacyUrl" :href="privacyUrl" target="_blank" rel="noopener noreferrer">개인정보 처리방침 (새 탭)</a>
            </div>
            <p v-if="!termsUrl || !privacyUrl" class="os-hint">
              프로젝트 안내 · 공식 이용약관 및 개인정보 처리방침 링크는 준비 중입니다.
            </p>
            <label class="os-check">
              <input v-model="form.termsAgreed" required type="checkbox">
              <span>필수 약관에 동의합니다</span>
            </label>
          </fieldset>
        </template>

        <p v-if="error" class="os-alert" role="alert">{{ error }}</p>
        <p v-if="message" class="os-alert os-alert--info" role="status">{{ message }}</p>

        <div class="auth-actions">
          <button class="os-btn os-btn--primary os-btn--block" :disabled="busy">
            {{ busy ? '처리 중…' : route.path === '/forgot-password' ? '재설정 메일 요청' : title }}
          </button>
        </div>
      </form>

      <fieldset v-if="route.path === '/login'" class="os-group auth-social" aria-label="소셜 로그인">
        <legend>소셜 로그인</legend>
        <div class="auth-social__buttons">
          <button
            v-for="(label, provider) in socialProviders"
            :key="provider"
            type="button"
            class="os-btn"
            :disabled="busy"
            @click="socialLogin(provider)"
          >
            {{ label }}로 로그인
          </button>
        </div>
        <label class="os-check">
          <input v-model="socialTerms" type="checkbox">
          <span>소셜 계정으로 처음 가입하는 경우 필수 약관에 동의합니다</span>
        </label>
        <div v-if="termsUrl || privacyUrl" class="auth-terms__links">
          <a v-if="termsUrl" :href="termsUrl" target="_blank" rel="noopener noreferrer">이용약관</a>
          <a v-if="privacyUrl" :href="privacyUrl" target="_blank" rel="noopener noreferrer">개인정보 처리방침</a>
        </div>
      </fieldset>

      <footer class="auth-footer">
        <template v-if="route.path === '/login'">
          <RouterLink :to="{ path: '/signup', query: returnQuery }">새 계정 만들기</RouterLink>
          <span class="auth-sep" aria-hidden="true">·</span>
          <RouterLink :to="{ path: '/forgot-password', query: returnQuery }">비밀번호 찾기</RouterLink>
        </template>
        <RouterLink v-else :to="{ path: '/login', query: returnQuery }">로그인으로 돌아가기</RouterLink>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.auth-dialog {
  display: flex;
  flex-direction: column;
  background: var(--os-paper);
}

.auth-tabs {
  padding-top: 8px;
  background: var(--os-sky-50);
}

.auth-body {
  display: grid;
  gap: 14px;
  padding: 16px 18px 18px;
}

.auth-intro {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  color: var(--os-blue-700);
}

.auth-form {
  display: grid;
  gap: 12px;
}

.auth-field-group {
  display: grid;
  gap: 4px;
}

.auth-inline-input {
  display: flex;
  gap: 6px;
}

.auth-inline-input .os-input {
  flex: 1;
  min-width: 0;
}

.auth-check-status {
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
  font-weight: 600;
}

.auth-terms {
  display: grid;
  gap: 8px;
}

.auth-terms__links {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: var(--os-text-xs);
}

.auth-actions {
  padding-top: 2px;
}

.auth-social {
  display: grid;
  gap: 8px;
}

.auth-social__buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.auth-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--os-line-soft);
  font-size: var(--os-text-sm);
}

.auth-sep {
  color: var(--os-ink-3);
}
</style>
