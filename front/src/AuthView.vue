<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'
import OsIcon from './os/OsIcon.vue'
import TermsView from './TermsView.vue'
import { openAuthorization, socialProviders } from './socialAuth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const form = ref({})
const checks = ref({})
const busy = ref(false)
const sendingVerification = ref(false)
const error = ref('')
const message = ref('')
const sentEmail = ref('')
const socialTerms = ref(false)
const pendingSocialProvider = ref('')
const guardAllAgreed = ref(false)
const termsModalTab = ref('')
const socialReturnKey = 'tripbit.social-return'
const termsUrl = import.meta.env.VITE_TERMS_URL
const privacyUrl = import.meta.env.VITE_PRIVACY_URL
const returnPaths = new Set(['/', '/explore', '/planner', '/desktop', '/collection', '/trips', '/island', '/records', '/community', '/hot-places', '/tourism-updates', '/account', '/notifications', '/admin', '/terms'])

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/
const SIGNUP_LOGIN_ID_RE = /^[A-Za-z0-9][A-Za-z0-9_-]{3,49}$/

function utf8Bytes(value) {
  return new TextEncoder().encode(String(value || '')).length
}

function validateLoginId(value, isSignup) {
  const raw = String(value || '')
  if (!raw) return '아이디를 입력해 주세요.'
  if (/\s/.test(raw)) return '아이디에는 공백을 포함할 수 없습니다.'
  if (isSignup) {
    if (!SIGNUP_LOGIN_ID_RE.test(raw)) {
      return '아이디는 4~50자이며 영문 또는 숫자로 시작하고 영문, 숫자, _, -만 사용할 수 있습니다.'
    }
    return ''
  }
  if (raw.includes('@') && !EMAIL_RE.test(raw)) return '이메일 형식의 아이디는 올바른 이메일 주소(예: name@example.com)여야 합니다.'
  return ''
}

function validateEmail(value) {
  const raw = String(value || '').trim()
  if (!raw) return '이메일을 입력해 주세요.'
  if (!EMAIL_RE.test(raw)) return '올바른 이메일 형식(예: name@example.com)을 입력해 주세요.'
  return ''
}

function validateNickname(value) {
  const raw = String(value || '')
  if (!raw.trim()) return '닉네임을 입력해 주세요.'
  if (raw !== raw.trim()) return '닉네임 앞뒤에는 공백을 넣을 수 없습니다.'
  if (raw.length < 2 || raw.length > 30) return '닉네임은 2~30자로 입력해 주세요.'
  return ''
}

const loginIdHint = computed(() => {
  if (!form.value.loginId) return ''
  return validateLoginId(form.value.loginId, route.path === '/signup')
})

const emailHint = computed(() => {
  if (!form.value.email) return ''
  return validateEmail(form.value.email)
})

const nicknameHint = computed(() => {
  if (route.path !== '/signup' || !form.value.nickname) return ''
  return validateNickname(form.value.nickname)
})

function openTermsModal(tab = 'terms') {
  termsModalTab.value = tab
}

function agreeFromTermsModal() {
  if (route.path === '/signup') form.value.termsAgreed = true
  else if (route.path === '/login') socialTerms.value = true
  termsModalTab.value = ''
}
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
  const value = String(form.value[field] || '').trim()
  if (!value) { error.value = '확인할 값을 입력해 주세요.'; return }
  const formatError = field === 'loginId'
    ? validateLoginId(value, true)
    : field === 'email'
      ? validateEmail(value)
      : ''
  if (formatError) {
    error.value = formatError
    checks.value[field] = { ok: false, text: formatError }
    return
  }
  return run(async () => {
    const result = await api(path + '?' + new URLSearchParams({ [field]: value }))
    if (value === String(form.value[field] || '').trim()) {
      checks.value[field] = result.available
        ? { ok: true, text: '사용할 수 있습니다.' }
        : { ok: false, text: '이미 사용 중입니다.' }
    }
  })
}

async function sendVerification() {
  if (busy.value || sendingVerification.value) return
  const email = form.value.email?.trim()
  const emailError = validateEmail(email)
  if (emailError) {
    error.value = emailError
    return
  }
  sendingVerification.value = true
  error.value = ''
  message.value = ''
  try {
    await api('/auth/signup/email-verification', { method: 'POST', body: { email } })
    if (form.value.email?.trim() === email) {
      sentEmail.value = email
      message.value = '이메일로 인증 코드를 보냈습니다. 코드는 10분 동안 유효합니다.'
    }
  } catch (cause) {
    if (cause?.code === 'MAIL_DELIVERY_FAILED' || cause?.status === 503) {
      error.value = cause.message || '인증 메일 발송에 실패했습니다. 잠시 후 다시 보내기 버튼을 눌러 주세요.'
    } else if (cause?.status === 429) {
      error.value = cause.message || '같은 이메일로 60초 이내에는 다시 발송할 수 없습니다. 잠시 후 다시 시도해 주세요.'
    } else {
      error.value = cause.message || '인증 코드를 발송하지 못했습니다.'
    }
  } finally {
    sendingVerification.value = false
  }
}

function socialLogin(provider, forceAgree = false) {
  if (!socialTerms.value && !forceAgree) {
    guardAllAgreed.value = false
    pendingSocialProvider.value = provider
    return
  }
  if (forceAgree) socialTerms.value = true
  pendingSocialProvider.value = ''
  guardAllAgreed.value = false
  return run(async () => {
    const result = await api(`/auth/social/${provider}/authorize?termsAgreed=${socialTerms.value}`)
    try { sessionStorage.setItem(socialReturnKey, returnTarget.value || '/') } catch {}
    openAuthorization(result.authorizationUrl)
  })
}

function agreeAndContinueSocial() {
  const provider = pendingSocialProvider.value
  if (!provider || !guardAllAgreed.value) return
  socialLogin(provider, true)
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
    await router.replace(safeReturn(next) || '/')
  })
})

function submit() {
  return run(async () => {
    const { loginId, password, passwordConfirm, email, nickname, termsAgreed, newPassword } = form.value
    if (route.path === '/login') {
      const idErr = validateLoginId(loginId, false)
      if (idErr) throw new Error(idErr)
      await auth.login({ loginId: loginId.trim(), password })
      const { path, query, hash } = router.resolve(returnTarget.value || '/')
      const courseDraft = router.options.history.state.courseDraft
      await router.replace({ path, query, hash, state: { courseDraft: path === '/community' ? courseDraft ?? null : null } })
    } else if (route.path === '/signup') {
      const idErr = validateLoginId(loginId, true)
      if (idErr) throw new Error(idErr)
      if (checks.value.loginId?.ok === false) throw new Error('이미 사용 중인 아이디입니다. 다른 아이디를 입력해 주세요.')
      if (utf8Bytes(password) > 72) throw new Error('비밀번호는 UTF-8 기준 최대 72바이트까지 입력할 수 있습니다.')
      if (password !== passwordConfirm) throw new Error('비밀번호 확인이 일치하지 않습니다.')
      const emailErr = validateEmail(email)
      if (emailErr) throw new Error(emailErr)
      if (checks.value.email?.ok === false) throw new Error('이미 등록된 이메일입니다. 다른 이메일을 입력해 주세요.')
      const nickErr = validateNickname(nickname)
      if (nickErr) throw new Error(nickErr)
      if (checks.value.nickname?.ok === false) throw new Error('이미 사용 중인 닉네임입니다. 다른 닉네임을 입력해 주세요.')
      if (!termsAgreed) throw new Error('필수 약관에 동의해 주세요.')
      const emailVerificationCode = form.value.emailVerificationCode?.trim()
      try {
        await api('/auth/signup', { method: 'POST', body: {
          loginId: loginId.trim(),
          password,
          passwordConfirm,
          email: email.trim(),
          nickname: nickname.trim(),
          termsAgreed: Boolean(termsAgreed),
          ...(emailVerificationCode ? { emailVerificationCode } : {}),
        } })
      } catch (cause) {
        if (cause.code === 'DUPLICATE_LOGIN_ID') checks.value.loginId = { ok: false, text: cause.message }
        else if (cause.code === 'DUPLICATE_EMAIL') checks.value.email = { ok: false, text: cause.message }
        else if (cause.code === 'DUPLICATE_NICKNAME') checks.value.nickname = { ok: false, text: cause.message }
        else if (cause.code === 'INVALID_EMAIL_VERIFICATION_CODE') {
          throw new Error(cause.message || '이메일 인증 코드가 올바르지 않거나 만료되었습니다. 새 코드를 받아 다시 입력해 주세요.')
        }
        throw cause
      }
      await router.replace({ path: '/login', query: { ...returnQuery.value, joined: '1' } })
    } else if (route.path === '/forgot-password') {
      const emailErr = validateEmail(email)
      if (emailErr) throw new Error(emailErr)
      await api('/auth/password/reset-request', { method: 'POST', body: { email: email.trim() } })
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
                  :aria-invalid="Boolean(loginIdHint || checks.loginId?.ok === false)"
                  placeholder="아이디 입력 (영문·숫자 또는 이메일)"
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
            <small v-if="loginIdHint" class="auth-check-status is-error" role="alert">
              {{ loginIdHint }}
            </small>
            <small
              v-else-if="route.path === '/signup' && checks.loginId"
              class="auth-check-status"
              :class="{ 'is-error': !checks.loginId.ok }"
              role="status"
            >
              {{ checks.loginId.text }}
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
                :aria-invalid="Boolean(emailHint || checks.email?.ok === false)"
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
          <small v-if="emailHint" class="auth-check-status is-error" role="alert">
            {{ emailHint }}
          </small>
          <small
            v-else-if="route.path === '/signup' && checks.email"
            class="auth-check-status"
            :class="{ 'is-error': !checks.email.ok }"
            role="status"
          >
            {{ checks.email.text }}
          </small>
          <div v-if="route.path === '/signup'" class="auth-inline-input">
            <button
              class="os-btn os-btn--sm"
              type="button"
              :disabled="busy || sendingVerification"
              @click="sendVerification"
            >
              {{ sendingVerification ? '인증 코드 발송 중…' : sentEmail ? '인증 코드 다시 받기' : '이메일 인증 코드 받기' }}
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
          <div class="auth-field-group">
            <label class="os-field">
              <span>닉네임</span>
              <input
                v-model="form.nickname"
                class="os-input"
                required
                minlength="2"
                maxlength="30"
                autocomplete="nickname"
                :aria-invalid="Boolean(nicknameHint || checks.nickname?.ok === false)"
                placeholder="2~30자 닉네임 (중복 불가)"
                @input="delete checks.nickname"
              >
            </label>
            <small v-if="nicknameHint" class="auth-check-status is-error" role="alert">
              {{ nicknameHint }}
            </small>
            <small
              v-else-if="checks.nickname"
              class="auth-check-status"
              :class="{ 'is-error': !checks.nickname.ok }"
              role="alert"
            >
              {{ checks.nickname.text }}
            </small>
            <small v-else class="os-hint">중복된 닉네임은 사용할 수 없으며 가입 시 중복 여부를 검증합니다.</small>
          </div>

          <fieldset class="os-group auth-terms">
            <legend>약관 동의</legend>
            <div class="auth-terms__links">
              <button type="button" class="os-btn os-btn--sm" @click="openTermsModal('terms')">
                <OsIcon name="documents" :size="12" />
                <span>이용약관 전문 보기</span>
              </button>
              <button type="button" class="os-btn os-btn--sm" @click="openTermsModal('privacy')">
                <OsIcon name="lock" :size="12" />
                <span>개인정보 처리방침 보기</span>
              </button>
              <a v-if="termsUrl" :href="termsUrl" target="_blank" rel="noopener noreferrer">외부 이용약관</a>
              <a v-if="privacyUrl" :href="privacyUrl" target="_blank" rel="noopener noreferrer">외부 처리방침</a>
            </div>
            <label class="os-check">
              <input v-model="form.termsAgreed" required type="checkbox">
              <span>[필수] 서비스 이용약관 및 개인정보 처리방침에 동의합니다</span>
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
            class="social-btn"
            :class="`social-btn--${provider.toLowerCase()}`"
            :disabled="busy"
            @click="socialLogin(provider)"
          >
            <svg
              v-if="provider === 'KAKAO'"
              class="social-btn__logo"
              viewBox="0 0 24 24"
              aria-hidden="true"
            >
              <path
                fill="#191919"
                d="M12 3C6.48 3 2 6.58 2 11c0 2.86 1.87 5.36 4.68 6.77-.16.58-.59 2.13-.68 2.46-.11.42.15.41.32.3.13-.09 2.1-1.42 2.95-2 .87.13 1.78.2 2.73.2 5.52 0 10-3.58 10-8S17.52 3 12 3z"
              />
            </svg>
            <svg
              v-else-if="provider === 'NAVER'"
              class="social-btn__logo"
              viewBox="0 0 24 24"
              aria-hidden="true"
            >
              <path
                fill="#FFFFFF"
                d="M15.17 12.64 8.53 3H3v18h5.83v-9.64L15.47 21H21V3h-5.83z"
              />
            </svg>
            <span class="social-btn__label">{{ label }} 로그인</span>
          </button>
        </div>
        <label class="os-check auth-social__terms">
          <input v-model="socialTerms" type="checkbox">
          <span>[필수] 서비스 이용약관 및 개인정보 처리방침에 동의합니다</span>
        </label>
      </fieldset>

      <footer class="auth-footer">
        <template v-if="route.path === '/login'">
          <RouterLink :to="{ path: '/signup', query: returnQuery }">새 계정 만들기</RouterLink>
          <span class="auth-sep" aria-hidden="true">·</span>
          <RouterLink :to="{ path: '/forgot-password', query: returnQuery }">비밀번호 찾기</RouterLink>
          <span class="auth-sep" aria-hidden="true">·</span>
          <RouterLink to="/terms">필수 약관</RouterLink>
        </template>
        <RouterLink v-else :to="{ path: '/login', query: returnQuery }">로그인으로 돌아가기</RouterLink>
      </footer>
    </div>

    <!-- Social Login Required Terms Guard Popup -->
    <div
      v-if="pendingSocialProvider"
      class="auth-modal-backdrop"
      role="presentation"
      @click.self="pendingSocialProvider = ''"
    >
      <section
        class="os-subwindow auth-guard-modal"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="social-terms-guard-title"
      >
        <header class="os-subwindow__bar auth-modal__bar">
          <span id="social-terms-guard-title">필수 약관 동의 필요</span>
          <button
            type="button"
            class="os-btn os-btn--ghost os-btn--sm auth-modal__close"
            aria-label="알림 닫기"
            @click="pendingSocialProvider = ''"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </header>
        <div class="os-subwindow__body auth-guard-body">
          <div class="auth-guard-intro">
            <p class="auth-guard-copy">
              <strong>{{ socialProviders[pendingSocialProvider] }} 로그인</strong>을 진행하려면 먼저 필수 약관에 동의해 주세요.
            </p>
            <p class="os-meta">서비스 이용약관과 개인정보 처리방침 각각의 맨 아래에서 체크하면 동의 버튼이 활성화됩니다.</p>
          </div>

          <TermsView
            :key="pendingSocialProvider"
            modal
            embedded
            initial-tab="terms"
            @update:all-agreed="guardAllAgreed = $event"
          />

          <div class="auth-guard-actions">
            <span class="os-meta auth-guard-status">
              {{ guardAllAgreed ? '필수 약관 2건 모두 동의됨' : '두 약관 모두 체크해 주세요' }}
            </span>
            <button
              type="button"
              class="os-btn os-btn--primary"
              :disabled="!guardAllAgreed"
              @click="agreeAndContinueSocial"
            >
              동의합니다
            </button>
            <button type="button" class="os-btn" @click="pendingSocialProvider = ''">
              닫기
            </button>
          </div>
        </div>
      </section>
    </div>

    <!-- In-place Terms & Privacy Modal (preserves form inputs) -->
    <div
      v-if="termsModalTab"
      class="auth-modal-backdrop"
      role="presentation"
      @click.self="termsModalTab = ''"
    >
      <section class="os-subwindow auth-modal" role="dialog" aria-modal="true" aria-label="TRIPBIT 필수 약관">
        <header class="os-subwindow__bar auth-modal__bar">
          <span>TRIPBIT 필수 약관 및 개인정보 처리방침</span>
          <button type="button" class="os-btn os-btn--ghost os-btn--sm auth-modal__close" aria-label="약관 닫기" @click="termsModalTab = ''">
            <OsIcon name="close" :size="13" />
          </button>
        </header>
        <TermsView modal :initial-tab="termsModalTab" @close="termsModalTab = ''" @agree="agreeFromTermsModal" />
      </section>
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

.auth-check-status.is-error {
  color: var(--os-coral-dark);
}

.auth-terms {
  display: grid;
  gap: 8px;
}

.auth-terms__links {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--os-text-xs);
}

.auth-modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 640;
  display: grid;
  place-items: center;
  padding: 18px;
  background: rgba(17, 34, 71, 0.44);
  backdrop-filter: blur(4px);
}

.auth-modal {
  width: min(680px, 100%);
  max-height: min(88vh, 720px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.auth-modal__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex: none;
}

.auth-modal__close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.auth-actions {
  padding-top: 2px;
}

.auth-social {
  display: grid;
  gap: 10px;
}

.auth-social__buttons {
  display: grid;
  gap: 8px;
}

.social-btn {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  min-height: 44px;
  padding: 0 16px;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: -0.01em;
  transition: filter var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.social-btn:hover:not(:disabled) {
  filter: brightness(0.97);
}

.social-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.social-btn:disabled {
  opacity: 0.55;
}

.social-btn--kakao {
  border: 1px solid #ecd400;
  background: #fee500;
  color: #191919;
  box-shadow: 0 2px 6px rgba(25, 25, 25, 0.08);
}

.social-btn--naver {
  border: 1px solid #02b552;
  background: #03c75a;
  color: #ffffff;
  box-shadow: 0 2px 6px rgba(3, 199, 90, 0.22);
}

.social-btn__logo {
  position: absolute;
  left: 16px;
  width: 20px;
  height: 20px;
  flex: none;
}

.social-btn__label {
  line-height: 1;
}

.auth-social__terms {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.auth-guard-modal {
  width: min(560px, 100%);
  max-height: min(88dvh, 640px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.auth-guard-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  padding: 16px 18px;
}

.auth-guard-intro {
  display: grid;
  gap: 4px;
  flex: none;
}

.auth-guard-copy {
  font-size: var(--os-text-md);
  line-height: 1.5;
  color: var(--os-ink);
  word-break: keep-all;
}

.auth-guard-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px solid var(--os-line-soft);
  flex: none;
}

.auth-guard-status {
  margin-right: auto;
  font-size: var(--os-text-xs);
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
