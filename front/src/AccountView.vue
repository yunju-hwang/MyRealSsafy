<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { openAuthorization, socialProviders } from './socialAuth'

const props = defineProps({ preview: Boolean })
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
const error = ref('')
const message = ref('')
const panel = ref('')
const preferences = ref([])
const preferencesLoaded = ref(false)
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

onMounted(() => {
  if (props.preview) showProfile({ ...previewProfile })
  else run(async () => showProfile(await auth.request('/members/me')))
})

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
    } else {
      if (!window.confirm('회원 탈퇴를 진행할까요?')) return
      await auth.request('/members/me', { method: 'DELETE', body: { currentPassword } })
    }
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
  <div class="console-account">
  <section class="remaining-cover console-band">
    <div><h1>마이페이지</h1><p>프로필과 여행 취향을 관리하세요.</p></div>
    <div v-if="profile" class="remaining-profile-avatar"><img v-if="profile.profileImageUrl" :src="profile.profileImageUrl" alt="프로필 사진"><span v-else aria-hidden="true">{{ profile.nickname.slice(0, 1) }}</span></div>
  </section>
  <div v-if="preview" class="notice actions"><span>UI 미리보기 · 예시 프로필이며 변경 내용은 새로고침하면 초기화됩니다.</span><RouterLink class="secondary" to="/account">미리보기 닫기</RouterLink></div>
  <p v-if="error" class="notice error" role="alert">{{ error }}</p>
  <p v-if="message" class="notice" role="status">{{ message }}</p>
  <p v-if="busy" role="status">처리 중…</p>
  <div class="split remaining-profile-main" v-if="profile">
    <section class="panel stack console-pane">
      <div class="remaining-between remaining-wrap"><h2>{{ profile.nickname }}</h2><span class="remaining-pill">{{ profile.emailVerified ? '이메일 인증 완료' : '이메일 미인증' }}</span></div>
      <p>{{ profile.loginId }} · {{ profile.email }}</p>
      <form class="stack" @submit.prevent="saveProfile">
        <label class="field">닉네임<input v-model="form.nickname" required minlength="2" maxlength="30"></label>
        <label class="field">프로필 이미지 URL<input v-model="form.profileImageUrl" type="url" maxlength="500"></label>
        <div class="actions"><button class="primary" :disabled="busy">프로필 저장</button><button type="button" class="secondary" @click="form.profileImageUrl = ''">이미지 연결 해제</button></div>
      </form>
    </section>
    <section class="panel stack console-pane">
      <h2>계정 관리</h2>
      <div class="actions">
        <button class="secondary" :aria-pressed="panel === 'preferences'" :disabled="busy" @click="open('preferences')">여행 취향</button>
        <button v-if="!profile.socialProvider" class="secondary" :aria-pressed="panel === 'password'" :disabled="busy" @click="open('password')">비밀번호 변경</button>
        <button class="secondary" :disabled="busy || preview" @click="run(() => auth.logout())">로그아웃</button>
      </div>
      <div class="console-account-danger"><button class="secondary" :aria-pressed="panel === 'withdraw'" :disabled="busy" @click="open('withdraw')">회원 탈퇴</button></div>
      <form v-if="panel === 'preferences' && preferencesLoaded" class="stack" @submit.prevent="savePreferences">
        <fieldset v-for="([label, ...options], type) in groups" :key="type" :disabled="busy">
          <legend>{{ label }}</legend>
          <div v-if="multi.includes(type)" class="actions">
            <label v-for="option in options" :key="option"><input type="checkbox" :checked="preferences.some(item => item.type === type && item.value === option.split(':')[0])" @change="select(type, option.split(':')[0], $event.target.checked)"> {{ option.split(':')[1] }}</label>
          </div>
          <label v-else class="field"><select :aria-label="label" :value="preferences.find(item => item.type === type)?.value || ''" @change="select(type, $event.target.value, true)"><option value="">선택 안 함</option><option v-for="option in options" :key="option" :value="option.split(':')[0]">{{ option.split(':')[1] }}</option></select></label>
        </fieldset>
        <button class="primary" :disabled="busy">여행 취향 저장</button>
      </form>
      <div v-if="profile.socialProvider && route.query.social === 'withdraw_confirm'" class="stack">
        <p>소셜 계정 확인을 마쳤습니다. 탈퇴를 계속할까요?</p>
        <button type="button" class="primary" :disabled="busy || preview" @click="confirmWithdrawal">소셜 계정 탈퇴 확인</button>
      </div>
      <button v-else-if="profile.socialProvider && panel === 'withdraw'" type="button" class="secondary" :disabled="busy || preview" @click="authorizeWithdrawal">소셜 계정으로 본인 확인</button>
      <form v-else-if="['password', 'withdraw'].includes(panel)" class="stack" @submit.prevent="updateSecurity">
        <label class="field">현재 비밀번호<input v-model="form.currentPassword" required type="password" maxlength="72" autocomplete="current-password"></label>
        <template v-if="panel === 'password'">
          <label class="field">새 비밀번호<input v-model="form.newPassword" required minlength="8" maxlength="72" type="password" autocomplete="new-password"></label>
          <label class="field">새 비밀번호 확인<input v-model="form.passwordConfirm" required type="password" maxlength="72" autocomplete="new-password"></label>
        </template>
        <button class="primary" :disabled="busy || preview">{{ panel === 'password' ? '비밀번호 변경' : '탈퇴 확인' }}</button>
      </form>
    </section>
  </div>
  <button v-else-if="error" class="secondary" :disabled="busy" @click="run(async () => showProfile(await auth.request('/members/me')))">다시 시도</button>
  </div>
</template>
