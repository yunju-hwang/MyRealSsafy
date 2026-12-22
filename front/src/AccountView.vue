<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { resolveMediaUrl } from './api'
import { useAuth } from './stores/auth'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import { pixelAvatars, useOsTheme, wallpaperThemes } from './os/theme'
import { openAuthorization, socialProviders } from './socialAuth'
import { analyze, normalizeAnswers } from './planner/data'
import { readLocal } from './planner/storage'
import PersonaDesktopResult from './planner/PersonaDesktopResult.vue'

const props = defineProps({ preview: Boolean })
const osTheme = useOsTheme()
const previewProfile = {
  memberId: 0, loginId: 'preview-traveler', email: 'traveler@example.test',
  nickname: '제주를 걷는 여행자', profileImageUrl: null, emailVerified: true,
}
const previewPreferences = ref([{ type: 'COMPANION', value: 'FRIENDS' }, { type: 'PLACE', value: 'SEA' }])
const auth = useAuth()
const router = useRouter()
const route = useRoute()
const profile = ref(null)
const form = ref({})
const busy = ref(false)
const profileImageBusy = ref(false)
const profileFileInput = ref(null)
const error = ref('')
const message = ref('')
const socialConnections = ref([])
const socialConnectionsLoaded = ref(false)
const socialBusy = ref(false)
const socialError = ref('')
const socialMessage = ref('')
const panel = ref(route.query.social === 'withdraw_confirm' ? 'withdraw' : 'profile')
const hasNaverConnection = computed(() => socialConnections.value.includes('NAVER'))
const hasKakaoConnection = computed(() => socialConnections.value.includes('KAKAO'))
const isLinkConfirm = computed(() => route.query.social === 'link_confirm')
const preferences = ref([])
const preferencesLoaded = ref(false)
const personaProfileKey = 'enjoytrip.planner.profile.v1'
const savedPersonaAnswers = ref(null)

function loadSavedPersona() {
  const raw = readLocal(personaProfileKey, null)
  const valid = raw && typeof raw === 'object'
    && Object.values(raw).some(arr => Array.isArray(arr) && arr.length > 0)
  savedPersonaAnswers.value = valid ? normalizeAnswers(raw) : null
}

const personaResult = computed(() => {
  if (!savedPersonaAnswers.value) return null
  return analyze(savedPersonaAnswers.value)
})

async function sharePersonaResult() {
  if (!personaResult.value) return
  const p = personaResult.value
  const text = [p.name, p.style, p.tags.map(tag => '#' + tag).join(' ')].filter(Boolean).join('\n')
  try {
    if (navigator.share) await navigator.share({ title: '나의 TRIPBIT 여행 유형', text })
    else if (navigator.clipboard) {
      await navigator.clipboard.writeText(text)
      message.value = '여행 유형 결과를 클립보드에 복사했습니다.'
    } else {
      message.value = text
    }
  } catch (cause) {
    if (cause?.name !== 'AbortError') message.value = text
  }
}
const groups = {
  COMPANION: ['동행', 'SOLO:혼자', 'PARTNER:연인', 'FRIENDS:친구', 'FAMILY:가족', 'COLLEAGUES:동료', 'PET:반려동물', 'GROUP:단체 여행', 'UNDECIDED:미정'],
  TRAVEL_GOAL: ['여행 목적', 'HEALING:힐링', 'FOOD:미식', 'ADVENTURE:모험', 'PHOTO:사진', 'HISTORY_CULTURE:역사·문화', 'SHOPPING:쇼핑', 'NATURE:자연', 'ACTIVITY:액티비티', 'LANDMARK_COLLECTION:랜드마크 수집'],
  SPENDING_STYLE: ['소비 스타일', 'FRUGAL:절약', 'VALUE:가성비', 'SELECTIVE:선택적 소비', 'SPLURGE:아낌없이'],
  PACE: ['여행 속도', 'SLOW:느긋하게', 'BALANCED:균형 있게', 'PACKED:알차게', 'FULL_DAY:하루 종일'],
  PLACE: ['선호 장소', 'SEA:바다', 'MOUNTAIN:산', 'FOREST:숲', 'CITY_NIGHT:야경', 'RURAL_VILLAGE:시골 마을', 'CAFE:카페', 'HISTORIC_SITE:유적지', 'MARKET:시장', 'THEME_PARK:테마파크', 'FESTIVAL:축제', 'FAMOUS_ATTRACTION:유명 명소', 'HIDDEN_GEM:숨은 명소', 'MUSEUM:박물관', 'SPA:온천·스파', 'VIEWPOINT:전망대', 'LANDMARK:랜드마크'],
  PLANNING_STYLE: ['계획 스타일', 'DETAILED:세부 계획', 'MODERATE:주요 장소만', 'SPONTANEOUS:즉흥'],
  FOOD: ['선호 음식', 'LOCAL_RECOMMENDED:현지인 추천', 'FAMOUS:유명 맛집', 'STREET_FOOD:길거리 음식', 'TRADITIONAL:전통 음식', 'CAFE_DESSERT:카페·디저트', 'FINE_DINING:파인 다이닝', 'VALUE:가성비', 'NO_PREFERENCE:선호 없음'],
}
const priority = ['FOOD:음식', 'ACCOMMODATION:숙소', 'SIGHTSEEING:관광', 'EXPERIENCE:체험', 'REST:휴식', 'PHOTO:사진', 'SAVINGS:비용 절약']
for (let rank = 1; rank <= 3; rank++) groups['PRIORITY_' + rank] = [rank + '순위', ...priority]
const multi = ['TRAVEL_GOAL', 'PLACE']

const sections = [
  { id: 'profile', label: '프로필', icon: 'user' },
  { id: 'preferences', label: '여행 취향', icon: 'sparkle' },
  { id: 'password', label: '비밀번호', icon: 'lock' },
  { id: 'withdraw', label: '회원 탈퇴', icon: 'trash' },
]

async function run(operation) {
  busy.value = true
  error.value = ''
  message.value = ''
  try { await operation() } catch (cause) { error.value = cause.message }
  finally { busy.value = false }
}

function showProfile(data) {
  profile.value = data
  if (auth.member && !props.preview) Object.assign(auth.member, data)
  form.value.nickname = data.nickname
  form.value.profileImageUrl = data.profileImageUrl || ''
}

function socialLinkErrorText(code, fallback = '') {
  if (code === 'SOCIAL_LINK_CONFLICT') {
    return '이미 다른 계정에 연결된 네이버 계정입니다. 다른 네이버 계정으로 시도해 주세요.'
  }
  if (code === 'INVALID_SOCIAL_LINK_PROOF') {
    return '네이버 계정 연결 인증이 만료되었거나 유효하지 않습니다. 네이버 계정 연결 버튼부터 다시 시작해 주세요.'
  }
  return fallback || '네이버 계정 인증이 취소되었거나 실패했습니다. 다시 시도해 주세요.'
}

async function clearSocialQuery() {
  const nextQuery = { ...route.query }
  delete nextQuery.social
  delete nextQuery.code
  await router.replace({ path: route.path, query: nextQuery })
}

async function loadSocialConnections() {
  if (props.preview) {
    socialConnections.value = ['KAKAO']
    socialConnectionsLoaded.value = true
    return
  }
  try {
    const data = await auth.request('/auth/social/connections')
    socialConnections.value = Array.isArray(data?.providers) ? data.providers : []
  } catch {
    if (profile.value?.socialProvider) {
      socialConnections.value = [profile.value.socialProvider]
    }
  } finally {
    socialConnectionsLoaded.value = true
  }
}

async function startNaverLink() {
  if (socialBusy.value || props.preview) return
  socialBusy.value = true
  socialError.value = ''
  socialMessage.value = ''
  try {
    const result = await auth.request('/auth/social/NAVER/link/authorize', { method: 'POST' })
    openAuthorization(result.authorizationUrl)
  } catch (cause) {
    socialError.value = socialLinkErrorText(cause.code, cause.message)
  } finally {
    socialBusy.value = false
  }
}

async function confirmNaverLink() {
  if (socialBusy.value || props.preview) return
  socialBusy.value = true
  socialError.value = ''
  socialMessage.value = ''
  try {
    const result = await auth.request('/auth/social/link', { method: 'POST' })
    if (Array.isArray(result?.providers)) {
      socialConnections.value = result.providers
    } else if (!socialConnections.value.includes('NAVER')) {
      socialConnections.value = [...socialConnections.value, 'NAVER']
    }
    await clearSocialQuery()
    socialMessage.value = '네이버 계정을 성공적으로 연결했습니다.'
  } catch (cause) {
    socialError.value = socialLinkErrorText(cause.code, cause.message)
    if (cause.code === 'INVALID_SOCIAL_LINK_PROOF' || cause.code === 'SOCIAL_LINK_CONFLICT') {
      await clearSocialQuery()
    }
  } finally {
    socialBusy.value = false
  }
}

watch(
  () => [route.query.social, route.query.code],
  ([social, code]) => {
    if (social === 'link_confirm') {
      panel.value = 'profile'
      socialError.value = ''
    } else if (social === 'link_error') {
      panel.value = 'profile'
      socialMessage.value = ''
      socialError.value = socialLinkErrorText(String(code || ''))
    }
  },
  { immediate: true },
)

onMounted(async () => {
  loadSavedPersona()
  if (props.preview) {
    showProfile({ ...previewProfile })
    await loadSocialConnections()
    return
  }
  await run(async () => showProfile(await auth.request('/members/me')))
  if (profile.value) await loadSocialConnections()
})

async function uploadProfileFile(file) {
  if (!file || props.preview || profileImageBusy.value) return
  if (file.size > 5 * 1024 * 1024) {
    error.value = '프로필 사진은 최대 5MB까지 업로드할 수 있습니다.'
    return
  }
  profileImageBusy.value = true
  error.value = ''
  message.value = ''
  try {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('visibility', 'PUBLIC')
    const data = await auth.request('/media/images', { method: 'POST', body: formData })
    if (data?.url) {
      form.value.profileImageUrl = data.url
      message.value = '프로필 사진을 업로드했습니다. 아래 "프로필 저장"을 눌러 반영해 주세요.'
    }
  } catch (cause) {
    error.value = cause.message || '프로필 사진을 업로드하지 못했습니다.'
  } finally {
    profileImageBusy.value = false
  }
}

async function importProfileImageUrl(url) {
  const clean = String(url || '').trim()
  if (!clean || props.preview || profileImageBusy.value) return
  profileImageBusy.value = true
  error.value = ''
  message.value = ''
  try {
    const data = await auth.request('/media/images/from-url', {
      method: 'POST',
      body: { url: clean, visibility: 'PUBLIC' },
    })
    if (data?.url) {
      form.value.profileImageUrl = data.url
      message.value = '프로필 사진을 가져왔습니다. 아래 "프로필 저장"을 눌러 반영해 주세요.'
    }
  } catch (cause) {
    error.value = cause.message || '이미지 주소를 가져오지 못했습니다.'
  } finally {
    profileImageBusy.value = false
  }
}

function onProfileFileChange(event) {
  const input = event.target
  const file = input?.files?.[0]
  if (input) input.value = ''
  if (file) uploadProfileFile(file)
}

function onProfileImagePaste(event) {
  if (props.preview) return
  const clipboard = event.clipboardData
  if (!clipboard) return
  const file = Array.from(clipboard.files || []).find(f => f.type?.startsWith('image/'))
    || Array.from(clipboard.items || []).find(i => i.kind === 'file' && i.type?.startsWith('image/'))?.getAsFile?.()
  if (file) {
    event.preventDefault()
    uploadProfileFile(file)
    return
  }
  const text = clipboard.getData?.('text/plain')?.trim() || ''
  if (text.startsWith('data:image/') || /^https?:\/\/.+\.(png|jpe?g|gif|webp)(\?.*)?$/i.test(text)) {
    event.preventDefault()
    importProfileImageUrl(text)
  }
}

function saveProfile() {
  return run(async () => {
    const body = {}
    if (form.value.nickname !== profile.value.nickname) body.nickname = form.value.nickname
    const image = form.value.profileImageUrl.trim() || null
    if (image !== profile.value.profileImageUrl) body.profileImageUrl = image
    if (!Object.keys(body).length) return
    if (props.preview) showProfile({ ...profile.value, ...body })
    else showProfile(await auth.request('/members/me', { method: 'PATCH', body }))
    message.value = '프로필을 저장했습니다.'
  })
}

function open(next) {
  panel.value = next
  error.value = ''
  message.value = ''
  const { nickname, profileImageUrl } = form.value
  form.value = { nickname, profileImageUrl }
  if (next === 'preferences') {
    loadSavedPersona()
    preferencesLoaded.value = false
    return run(async () => {
      preferences.value = props.preview ? [...previewPreferences.value] : (await auth.request('/members/me/preferences')).preferences
      preferencesLoaded.value = true
    })
  }
}

function select(type, value, checked) {
  const updated = preferences.value.filter(item => item.type !== type || (multi.includes(type) && item.value !== value))
  if (checked && value) updated.push({ type, value })
  preferences.value = updated
}

function savePreferences() {
  return run(async () => {
    if (props.preview) previewPreferences.value = [...preferences.value]
    else preferences.value = (await auth.request('/members/me/preferences', {
      method: 'PUT', body: { preferences: preferences.value },
    })).preferences
    message.value = '여행 취향을 저장했습니다.'
  })
}

function updateSecurity() {
  if (props.preview) return
  return run(async () => {
    const { currentPassword, newPassword, passwordConfirm } = form.value
    if (panel.value === 'password') {
      if (newPassword !== passwordConfirm) throw new Error('비밀번호 확인이 일치하지 않습니다.')
      await auth.request('/members/me/password', { method: 'PATCH', body: { currentPassword, newPassword, passwordConfirm } })
      form.value.currentPassword = ''
      form.value.newPassword = ''
      form.value.passwordConfirm = ''
      // 백엔드 비밀번호 변경 시 기존 세션을 폐기하므로, 새 비밀번호로 세션을 재발급해 로그인 상태를 유지한다.
      try {
        if (profile.value?.loginId) {
          await auth.login({ loginId: profile.value.loginId, password: newPassword })
        }
        message.value = '비밀번호를 변경했습니다. 로그인 상태가 그대로 유지됩니다.'
      } catch {
        message.value = '비밀번호를 변경했습니다. 보안상 필요 시 다시 로그인해 주세요.'
      }
      return
    }
    if (!window.confirm('회원 탈퇴를 진행할까요?')) return
    await auth.request('/members/me', { method: 'DELETE', body: { currentPassword } })
    auth.clear()
    await router.push('/login')
  })
}

function authorizeWithdrawal() {
  return run(async () => {
    const provider = profile.value?.socialProvider
    if (!Object.hasOwn(socialProviders, provider)) throw new Error('연결된 소셜 계정을 확인하지 못했습니다.')
    const result = await auth.request(`/auth/social/${provider}/withdrawal/authorize`, { method: 'POST' })
    openAuthorization(result.authorizationUrl)
  })
}

function confirmWithdrawal() {
  if (!window.confirm('소셜 계정에서 탈퇴할까요?')) return
  return run(async () => {
    await auth.request('/auth/social/withdrawal', { method: 'DELETE' })
    auth.clear()
    await router.replace('/login')
  })
}
</script>

<template>
  <div class="os-app cp-app">
    <div v-if="preview" class="os-toolbar cp-preview-bar" role="status">
      <OsIcon name="info" :size="15"/>
      <span class="cp-preview-text">UI 미리보기 · 예시 프로필이며 변경 내용은 새로고침하면 초기화됩니다.</span>
      <span class="os-toolbar__spacer"/>
      <RouterLink class="os-btn os-btn--sm" to="/account">미리보기 닫기</RouterLink>
    </div>

    <div v-if="profile" class="os-split cp-split">
      <aside class="os-sidebar cp-sidebar" aria-label="제어판 항목">
        <div class="os-panel cp-user-card">
          <div class="cp-avatar">
            <img v-if="profile.profileImageUrl" :src="resolveMediaUrl(profile.profileImageUrl)" alt="프로필 사진">
            <OsPixelSprites v-else :kind="osTheme.avatar" :size="28" :label="profile.nickname" />
          </div>
          <div class="cp-user-meta">
            <strong class="cp-user-name">{{ profile.nickname }}</strong>
            <span class="os-meta os-mono cp-user-id">{{ profile.loginId }}</span>
            <span class="os-meta cp-user-email">{{ profile.email }}</span>
          </div>
        </div>

        <p class="os-sidebar__title">제어판 카테고리</p>
        <ul class="os-nav" role="tablist" aria-label="계정 설정 카테고리">
          <li v-for="item in sections" :key="item.id" v-show="item.id !== 'password' || !profile.socialProvider">
            <button
              v-if="item.id !== 'password' || !profile.socialProvider"
              type="button"
              role="tab"
              class="os-nav__item"
              :class="{ 'is-active': panel === item.id, 'cp-nav-danger': item.id === 'withdraw' }"
              :aria-selected="panel === item.id"
              :disabled="busy"
              @click="open(item.id)"
            >
              <OsIcon :name="item.icon" :size="15"/>
              <span>{{ item.label }}</span>
            </button>
          </li>
        </ul>

        <div class="cp-sidebar-foot">
          <button
            type="button"
            class="os-btn os-btn--block"
            :disabled="busy || preview"
            @click="run(() => auth.logout())"
          >
            <OsIcon name="power" :size="14"/>
            <span>로그아웃</span>
          </button>
        </div>
      </aside>

      <section class="os-content cp-content" aria-label="설정 시트">
        <div class="cp-feedback">
          <p v-if="error" class="os-alert" role="alert">{{ error }}</p>
          <p v-if="message" class="os-alert os-alert--ok" role="status">{{ message }}</p>
          <p v-if="busy" class="os-alert os-alert--info" role="status">처리 중…</p>
        </div>

        <!-- 프로필 -->
        <div v-if="panel === 'profile'" class="cp-sheet">
          <fieldset class="os-group">
            <legend>계정 등록 정보</legend>
            <dl class="cp-props">
              <div>
                <dt>아이디</dt>
                <dd class="os-mono">{{ profile.loginId }}</dd>
              </div>
              <div>
                <dt>이메일</dt>
                <dd class="cp-email-row">
                  <span class="os-mono">{{ profile.email }}</span>
                  <span class="os-badge" :class="profile.emailVerified ? 'os-badge--green' : 'os-badge--sun'">
                    {{ profile.emailVerified ? '이메일 인증 완료' : '이메일 미인증' }}
                  </span>
                </dd>
              </div>
            </dl>
          </fieldset>

          <fieldset class="os-group cp-social-group">
            <legend>소셜 계정 연결</legend>
            <div class="cp-social-body">
              <p v-if="socialError" class="os-alert" role="alert">{{ socialError }}</p>
              <p v-if="socialMessage" class="os-alert os-alert--ok" role="status">{{ socialMessage }}</p>

              <!-- 네이버 인증 복귀 후 연결 확인 단계 -->
              <div v-if="isLinkConfirm" class="cp-social-confirm os-well">
                <p class="cp-social-confirm__copy">
                  네이버 계정 인증이 완료되었습니다. 현재 로그인된 계정에 <strong>네이버 계정</strong>을 연결할까요?
                </p>
                <div class="cp-actions">
                  <button
                    type="button"
                    class="cp-naver-btn"
                    :disabled="socialBusy || busy || preview"
                    @click="confirmNaverLink"
                  >
                    <svg class="cp-naver-btn__logo" viewBox="0 0 24 24" aria-hidden="true">
                      <path fill="#FFFFFF" d="M15.17 12.64 8.53 3H3v18h5.83v-9.64L15.47 21H21V3h-5.83z" />
                    </svg>
                    <span>{{ socialBusy ? '연결 확인 중…' : '네이버 계정 연결 확인' }}</span>
                  </button>
                  <button
                    type="button"
                    class="os-btn os-btn--sm"
                    :disabled="socialBusy"
                    @click="clearSocialQuery"
                  >
                    취소
                  </button>
                </div>
              </div>

              <div class="cp-social-rows">
                <div v-if="hasKakaoConnection || profile.socialProvider === 'KAKAO'" class="cp-social-row">
                  <div class="cp-social-row__label">
                    <span class="cp-provider-dot cp-provider-dot--kakao" aria-hidden="true">K</span>
                    <strong>카카오 계정</strong>
                  </div>
                  <span class="os-badge os-badge--green">연결됨</span>
                </div>

                <div class="cp-social-row">
                  <div class="cp-social-row__label">
                    <span class="cp-provider-dot cp-provider-dot--naver" aria-hidden="true">N</span>
                    <strong>네이버 계정</strong>
                  </div>
                  <span v-if="hasNaverConnection" class="os-badge os-badge--green">연결됨</span>
                  <button
                    v-else
                    type="button"
                    class="cp-naver-btn"
                    :disabled="socialBusy || busy || preview || !socialConnectionsLoaded"
                    @click="startNaverLink"
                  >
                    <svg class="cp-naver-btn__logo" viewBox="0 0 24 24" aria-hidden="true">
                      <path fill="#FFFFFF" d="M15.17 12.64 8.53 3H3v18h5.83v-9.64L15.47 21H21V3h-5.83z" />
                    </svg>
                    <span>{{ socialBusy ? '이동 중…' : '네이버 계정 연결' }}</span>
                  </button>
                </div>
              </div>
            </div>
          </fieldset>

          <fieldset class="os-group">
            <legend>프로필 설정</legend>
            <form class="cp-form" @submit.prevent="saveProfile">
              <label class="os-field">
                <span>닉네임</span>
                <input v-model="form.nickname" class="os-input" required minlength="2" maxlength="30">
              </label>
              <label class="os-field">
                <span>프로필 이미지 (파일 업로드 · 붙여넣기 · URL)</span>
                <input
                  v-model="form.profileImageUrl"
                  class="os-input"
                  type="text"
                  maxlength="500"
                  placeholder="이미지 주소 입력 또는 Ctrl+V로 사진 붙여넣기"
                  @paste="onProfileImagePaste"
                >
              </label>
              <div class="cp-actions">
                <input
                  ref="profileFileInput"
                  type="file"
                  accept="image/jpeg,image/png,image/gif,image/webp"
                  class="sr-only"
                  @change="onProfileFileChange"
                >
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :disabled="busy || profileImageBusy || preview"
                  @click="profileFileInput?.click()"
                >
                  {{ profileImageBusy ? '업로드 중…' : '사진 파일 선택' }}
                </button>
                <button class="os-btn os-btn--primary" :disabled="busy || profileImageBusy">프로필 저장</button>
                <button type="button" class="os-btn" :disabled="busy || profileImageBusy" @click="form.profileImageUrl = ''">이미지 연결 해제</button>
              </div>
            </form>
          </fieldset>

          <fieldset class="os-group cp-theme-group">
            <legend>픽셀 미니미 아바타 &amp; 바탕화면 테마</legend>
            <div class="cp-theme-stack">
              <div class="cp-theme-block">
                <div class="cp-theme-block__head">
                  <span class="os-kicker">PIXEL MINIMI AVATAR</span>
                  <span class="os-badge os-badge--lime">
                    {{ pixelAvatars.find(a => a.id === osTheme.avatar)?.label }}
                  </span>
                </div>
                <div class="cp-avatar-grid" role="group" aria-label="픽셀 미니미 아바타 선택">
                  <button
                    v-for="item in pixelAvatars"
                    :key="item.id"
                    type="button"
                    class="cp-avatar-card"
                    :class="{ 'is-active': osTheme.avatar === item.id }"
                    :aria-pressed="osTheme.avatar === item.id"
                    @click="osTheme.setAvatar(item.id)"
                  >
                    <span class="cp-avatar-card__stage">
                      <OsPixelSprites :kind="item.id" :size="40" />
                    </span>
                    <strong class="cp-avatar-card__name">{{ item.label }}</strong>
                    <span class="os-meta cp-avatar-card__desc">{{ item.desc }}</span>
                  </button>
                </div>
              </div>

              <div class="cp-theme-block">
                <div class="cp-theme-block__head">
                  <span class="os-kicker">DESKTOP WALLPAPER</span>
                  <span class="os-badge os-badge--blue">
                    {{ wallpaperThemes.find(t => t.id === osTheme.wallpaper)?.label }}
                  </span>
                </div>
                <div class="cp-wp-grid" role="group" aria-label="바탕화면 테마 선택">
                  <button
                    v-for="item in wallpaperThemes"
                    :key="item.id"
                    type="button"
                    class="cp-wp-card"
                    :class="{ 'is-active': osTheme.wallpaper === item.id }"
                    :aria-pressed="osTheme.wallpaper === item.id"
                    @click="osTheme.setWallpaper(item.id)"
                  >
                    <span class="cp-wp-swatch" :class="`cp-wp-swatch--${item.id}`" aria-hidden="true" />
                    <strong class="cp-wp-card__name">{{ item.label }}</strong>
                    <span class="os-meta cp-wp-card__hint">{{ item.hint }}</span>
                  </button>
                </div>
              </div>

              <div class="os-well cp-pets-bar">
                <label class="os-check cp-pets-check">
                  <input type="checkbox" :checked="osTheme.petsVisible" @change="osTheme.togglePets()">
                  <span>바탕화면 픽셀 펫 표시 (깜냥이 · 별빛 유령)</span>
                </label>
                <span class="os-badge os-mono" :class="osTheme.petsVisible ? 'os-badge--lime' : ''">
                  {{ osTheme.petsVisible ? 'PETS ON' : 'PETS OFF' }}
                </span>
              </div>
            </div>
          </fieldset>
        </div>

        <!-- 여행 취향 (여행 유형 테스트 결과 카드 캐러셀) -->
        <div v-else-if="panel === 'preferences'" class="cp-sheet cp-sheet--wide">
          <!-- 여행 유형 테스트를 아직 하지 않은 경우 -->
          <div v-if="!personaResult" class="os-well cp-persona-empty">
            <OsIcon name="persona" :size="44" />
            <div class="cp-persona-empty__copy">
              <strong>아직 여행 유형 테스트 결과가 없어요</strong>
              <p class="os-meta">
                간단한 여행 유형 테스트를 완료하면 나만의 여행 캐릭터와 취향 분석 결과지를 이곳에서 확인할 수 있어요.
              </p>
            </div>
            <RouterLink class="os-btn os-btn--primary" to="/travel-test">
              <OsIcon name="sparkle" :size="14" />
              <span>여행 유형 테스트 하러 이동하기 →</span>
            </RouterLink>
          </div>

          <!-- 여행 유형 테스트 완료 결과지 (Y2K 레트로 데스크탑 캐릭터 쇼케이스) -->
          <div v-else class="cp-persona-shell">
            <PersonaDesktopResult
              :profile="personaResult"
              :answers="savedPersonaAnswers"
              mode="account"
              heading-tag="h3"
              @plan="reg => router.push({ path: '/planner', query: reg ? { region: reg } : {} })"
              @retake="router.push('/travel-test')"
              @share="sharePersonaResult"
            />
          </div>

          <!-- 서버 저장 세부 취향 (접힘 상태 유지로 기존 API 기능 보존) -->
          <details class="os-well cp-pref-details">
            <summary class="cp-pref-details__summary">
              <OsIcon name="edit" :size="13" />
              <span>세부 서버 취향 항목 직접 편집</span>
            </summary>
            <div class="cp-pref-details__body">
              <p v-if="!preferencesLoaded && !error" class="os-meta" role="status">여행 취향 정보를 불러오는 중…</p>
              <form v-else-if="preferencesLoaded" class="cp-form" @submit.prevent="savePreferences">
                <fieldset v-for="([label, ...options], type) in groups" :key="type" class="os-group" :disabled="busy">
                  <legend>{{ label }}</legend>
                  <div v-if="multi.includes(type)" class="cp-chip-grid">
                    <label
                      v-for="option in options"
                      :key="option"
                      class="os-chip cp-check-chip"
                      :class="{ 'is-active': preferences.some(item => item.type === type && item.value === option.split(':')[0]) }"
                    >
                      <input
                        type="checkbox"
                        :checked="preferences.some(item => item.type === type && item.value === option.split(':')[0])"
                        @change="select(type, option.split(':')[0], $event.target.checked)"
                      >
                      <span>{{ option.split(':')[1] }}</span>
                    </label>
                  </div>
                  <label v-else class="os-field">
                    <select
                      class="os-select"
                      :aria-label="label"
                      :value="preferences.find(item => item.type === type)?.value || ''"
                      @change="select(type, $event.target.value, true)"
                    >
                      <option value="">선택 안 함</option>
                      <option v-for="option in options" :key="option" :value="option.split(':')[0]">
                        {{ option.split(':')[1] }}
                      </option>
                    </select>
                  </label>
                </fieldset>
                <div class="cp-actions">
                  <button class="os-btn os-btn--primary" :disabled="busy">여행 취향 저장</button>
                </div>
              </form>
            </div>
          </details>
        </div>

        <!-- 비밀번호 변경 -->
        <div v-else-if="panel === 'password' && !profile.socialProvider" class="cp-sheet">
          <fieldset class="os-group">
            <legend>비밀번호 변경</legend>
            <form class="cp-form" @submit.prevent="updateSecurity">
              <label class="os-field">
                <span>현재 비밀번호</span>
                <input v-model="form.currentPassword" class="os-input" required type="password" maxlength="72" autocomplete="current-password">
              </label>
              <label class="os-field">
                <span>새 비밀번호</span>
                <input v-model="form.newPassword" class="os-input" required minlength="8" maxlength="72" type="password" autocomplete="new-password">
              </label>
              <label class="os-field">
                <span>새 비밀번호 확인</span>
                <input v-model="form.passwordConfirm" class="os-input" required type="password" maxlength="72" autocomplete="new-password">
              </label>
              <div class="cp-actions">
                <button class="os-btn os-btn--primary" :disabled="busy || preview">비밀번호 변경</button>
              </div>
            </form>
          </fieldset>
        </div>

        <!-- 회원 탈퇴 -->
        <div v-else-if="panel === 'withdraw'" class="cp-sheet">
          <fieldset class="os-group cp-danger-group">
            <legend>회원 탈퇴</legend>
            <div class="cp-form">
              <p class="os-alert">
                계정을 삭제하면 로그인 정보와 저장된 취향 설정이 즉시 제거되며 되돌릴 수 없습니다.
              </p>
              <div v-if="profile.socialProvider && route.query.social === 'withdraw_confirm'" class="cp-form">
                <p class="os-alert os-alert--info">소셜 계정 확인을 마쳤습니다. 탈퇴를 계속할까요?</p>
                <div class="cp-actions">
                  <button type="button" class="os-btn os-btn--danger" :disabled="busy || preview" @click="confirmWithdrawal">
                    소셜 계정 탈퇴 확인
                  </button>
                </div>
              </div>
              <div v-else-if="profile.socialProvider" class="cp-actions">
                <button type="button" class="os-btn os-btn--danger" :disabled="busy || preview" @click="authorizeWithdrawal">
                  소셜 계정으로 본인 확인
                </button>
              </div>
              <form v-else class="cp-form" @submit.prevent="updateSecurity">
                <label class="os-field">
                  <span>현재 비밀번호 확인</span>
                  <input v-model="form.currentPassword" class="os-input" required type="password" maxlength="72" autocomplete="current-password">
                </label>
                <div class="cp-actions">
                  <button class="os-btn os-btn--danger" :disabled="busy || preview">탈퇴 확인</button>
                </div>
              </form>
            </div>
          </fieldset>
        </div>
      </section>
    </div>

    <div v-else class="os-content cp-load-state">
      <p v-if="error" class="os-alert" role="alert">{{ error }}</p>
      <p v-else-if="busy" class="os-meta" role="status">계정 정보를 불러오는 중…</p>
      <div v-if="error" class="cp-actions">
        <button class="os-btn" :disabled="busy" @click="run(async () => showProfile(await auth.request('/members/me')))">
          다시 시도
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cp-preview-bar {
  background: var(--os-sun-soft);
  border-bottom-color: #f1d79a;
  color: #6b4500;
  font-size: var(--os-text-sm);
}

.cp-preview-text {
  font-weight: 600;
}

.cp-sidebar {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cp-user-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
}

.cp-avatar {
  flex: none;
  width: 40px;
  height: 40px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius);
  background: var(--os-sky-100);
  color: var(--os-blue-700);
  display: grid;
  place-items: center;
  font-weight: 700;
  font-size: var(--os-text-lg);
  overflow: hidden;
}

.cp-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cp-user-meta {
  min-width: 0;
  display: grid;
  gap: 1px;
}

.cp-user-name,
.cp-user-id,
.cp-user-email {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cp-user-name {
  font-size: var(--os-text-sm);
}

.cp-user-email {
  font-size: var(--os-text-xs);
}

.cp-nav-danger {
  color: var(--os-coral);
}

.cp-sidebar-foot {
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px solid var(--os-line);
}

.cp-content {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cp-feedback {
  display: grid;
  gap: 8px;
}

.cp-feedback:empty {
  display: none;
}

.cp-sheet {
  display: grid;
  gap: 14px;
  max-width: 620px;
}

.cp-props {
  display: grid;
  gap: 10px;
  margin: 0;
}

.cp-props > div {
  display: grid;
  grid-template-columns: 92px minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  font-size: var(--os-text-sm);
}

.cp-props dt {
  color: var(--os-ink-3);
  font-weight: 600;
}

.cp-props dd {
  margin: 0;
}

.cp-email-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.cp-social-body {
  display: grid;
  gap: 10px;
}

.cp-social-confirm {
  display: grid;
  gap: 10px;
  padding: 12px 14px;
  border-color: #86efac;
  background: #f2fdf6;
}

.cp-social-confirm__copy {
  font-size: var(--os-text-sm);
  color: var(--os-ink);
  line-height: 1.5;
  word-break: keep-all;
}

.cp-social-rows {
  display: grid;
  gap: 8px;
}

.cp-social-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 9px 11px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
}

.cp-social-row__label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: var(--os-text-sm);
}

.cp-provider-dot {
  display: inline-grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 850;
}

.cp-provider-dot--kakao {
  background: #fee500;
  color: #191919;
}

.cp-provider-dot--naver {
  background: #03c75a;
  color: #ffffff;
}

.cp-naver-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  min-height: 32px;
  padding: 0 13px;
  border: 1px solid #02b552;
  border-radius: 8px;
  background: #03c75a;
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 700;
  transition: filter var(--os-fast), transform var(--os-fast);
}

.cp-naver-btn:hover:not(:disabled) {
  filter: brightness(0.95);
}

.cp-naver-btn:active:not(:disabled) {
  transform: translateY(1px);
}

.cp-naver-btn:disabled {
  opacity: 0.55;
}

.cp-naver-btn__logo {
  width: 14px;
  height: 14px;
  flex: none;
}

.cp-form {
  display: grid;
  gap: 12px;
}

.cp-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.cp-chip-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.cp-check-chip {
  cursor: pointer;
}

.cp-check-chip input {
  width: 14px;
  height: 14px;
  accent-color: var(--os-blue-500);
}

.cp-danger-group {
  border-color: #f2b9b9;
}

.cp-danger-group > legend {
  color: #a83333;
}

.cp-theme-stack {
  display: grid;
  gap: var(--os-s4);
}

.cp-theme-block {
  display: grid;
  gap: 8px;
}

.cp-theme-block__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.cp-avatar-grid,
.cp-wp-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.cp-avatar-card,
.cp-wp-card {
  display: grid;
  justify-items: center;
  align-content: start;
  gap: 5px;
  padding: 10px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  box-shadow: var(--os-bevel);
  text-align: center;
  transition: border-color var(--os-fast), background var(--os-fast), transform var(--os-fast);
}

.cp-avatar-card:hover,
.cp-wp-card:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.cp-avatar-card.is-active,
.cp-wp-card.is-active {
  border-color: var(--os-lime-border);
  background: linear-gradient(180deg, var(--os-lime-soft) 0%, var(--os-white) 100%);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .9), 0 0 0 1px var(--os-lime-border);
}

.cp-avatar-card__stage {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  border: 1px solid var(--os-sky-200);
  border-radius: var(--os-radius-sm);
  background: linear-gradient(180deg, #eff8ff 0%, #d8ecff 100%);
  box-shadow: var(--os-bevel-in);
}

.cp-avatar-card__name,
.cp-wp-card__name {
  font-size: var(--os-text-sm);
  color: var(--os-ink);
}

.cp-avatar-card__desc,
.cp-wp-card__hint {
  font-size: var(--os-text-xs);
  line-height: 1.35;
  word-break: keep-all;
}

.cp-wp-swatch {
  width: 100%;
  height: 40px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius-sm);
  box-shadow: var(--os-bevel-in);
}

.cp-wp-swatch--water {
  background: linear-gradient(135deg, #b8e8ff 0%, #59b9ff 48%, #e9ff6e 100%);
}

.cp-wp-swatch--cosmic {
  background: linear-gradient(135deg, #1b3688 0%, #3d6be8 52%, #8d7cf7 100%);
}

.cp-wp-swatch--crt {
  background:
    repeating-linear-gradient(180deg, rgba(255, 255, 255, .14) 0 2px, transparent 2px 4px),
    linear-gradient(135deg, #112247 0%, #1e429f 55%, #21b8a6 100%);
}

.cp-pets-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  flex-wrap: wrap;
}

.cp-pets-check {
  font-weight: 600;
  color: var(--os-ink);
}

.cp-sheet--wide {
  max-width: 940px;
}

.cp-persona-empty {
  display: grid;
  justify-items: center;
  gap: 12px;
  padding: 28px 20px;
  text-align: center;
}

.cp-persona-empty__copy {
  display: grid;
  gap: 5px;
  max-width: 380px;
}

.cp-persona-empty__copy strong {
  font-size: 16px;
  color: var(--os-ink);
}

.cp-persona-shell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 18px;
  padding: 20px 16px 24px;
  border: 1px solid var(--os-line);
  border-radius: 16px;
  background: #ffffff;
}

.cp-pref-details {
  padding: 10px 12px;
}

.cp-pref-details__summary {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--os-ink-2);
}

.cp-pref-details__body {
  padding-top: 12px;
}

.cp-load-state {
  display: grid;
  align-content: start;
  gap: 12px;
}

@media (max-width: 720px) {
  .cp-split {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto minmax(0, 1fr);
  }

  .cp-sidebar {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
  }

  .cp-sidebar-foot {
    margin-top: 0;
  }

  .cp-props > div {
    grid-template-columns: minmax(0, 1fr);
    gap: 2px;
  }
}

@media (max-width: 520px) {
  .cp-avatar-grid,
  .cp-wp-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
