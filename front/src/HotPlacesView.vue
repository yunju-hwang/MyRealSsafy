<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const mine = ref(false)
const page = ref(0)
const revision = ref(0)
const list = ref(null)
const place = ref(null)
const draft = ref(null)
const error = ref('')
const actionError = ref('')
const loading = ref(false)
const busy = ref(false)
const id = computed(() => typeof route.query.place === 'string' && /^[1-9]\d*$/.test(route.query.place) ? route.query.place : null)
const owner = computed(() => auth.member && place.value?.memberId === auth.member.memberId)
const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date())
const webUrl = value => { try {
  return ['http:', 'https:'].includes(new URL(value, window.location.origin).protocol) && !value.startsWith('//')
} catch { return false } }

watch([mine, () => auth.member?.memberId], () => { page.value = 0 }, { flush: 'sync' })
watch([id, mine, page, revision, () => auth.member?.memberId], async ([selected, ownOnly, index, _, memberId], old, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  loading.value = true
  error.value = ''
  list.value = null
  place.value = null
  try {
    const params = new URLSearchParams({ page: index, size: 12 })
    if (ownOnly && memberId != null) params.set('memberId', memberId)
    else params.set('isPublic', 'true')
    const path = selected ? '/hot-places/' + selected : '/hot-places?' + params
    const result = await (memberId == null ? api(path) : auth.request(path))
    if (!active) return
    if (selected) place.value = result
    else if (index && !result.content.length && index >= result.totalPages) page.value = Math.max(0, result.totalPages - 1)
    else list.value = result
  } catch (failure) {
    if (active) error.value = failure.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

function openForm(item = {}) {
  if (!auth.member) return router.push({ path: '/login', query: { next: '/hot-places?write=1' } })
  actionError.value = ''
  draft.value = { title: '', category: '', address: '', latitude: '', longitude: '', description: '',
    imageUrl: '', visitedDate: '', isPublic: false, ...item }
}

watch([() => route.query.write, () => auth.member?.memberId], ([write, memberId]) => {
  if (write === '1' && memberId != null) {
    openForm()
    router.replace('/hot-places')
  }
}, { immediate: true })
watch(() => auth.member?.memberId, (memberId, previous) => {
  if (previous != null) { draft.value = null; mine.value = false }
})

function fillLocation() {
  const current = draft.value
  if (!navigator.geolocation) {
    actionError.value = '이 브라우저에서는 현재 위치를 확인할 수 없어요.'
    return
  }
  actionError.value = ''
  navigator.geolocation.getCurrentPosition(({ coords }) => {
    if (draft.value !== current) return
    current.latitude = Number(coords.latitude.toFixed(7))
    current.longitude = Number(coords.longitude.toFixed(7))
  }, () => {
    if (draft.value === current) actionError.value = '위치 확인에 실패했어요. 좌표를 직접 입력할 수 있어요.'
  }, { maximumAge: 0, timeout: 10000 })
}

async function save() {
  if (!draft.value || busy.value) return
  const current = draft.value
  busy.value = true
  actionError.value = ''
  try {
    const { hotPlaceId, title, category, address, latitude, longitude, description, imageUrl, visitedDate, isPublic } = current
    if (!title.trim() || latitude === '' || longitude === '') throw new Error('장소 이름과 좌표를 입력해 주세요.')
    if (imageUrl?.trim() && !webUrl(imageUrl.trim())) throw new Error('사용할 수 있는 이미지 주소를 입력해 주세요.')
    const body = { title: title.trim(), category: category?.trim() || null, address: address?.trim() || null, latitude, longitude,
      description: description?.trim() || null, imageUrl: imageUrl?.trim() || null, visitedDate: visitedDate || null, isPublic }
    const result = await auth.request(hotPlaceId ? '/hot-places/' + hotPlaceId : '/hot-places', { method: hotPlaceId ? 'PATCH' : 'POST', body })
    if (draft.value !== current) return
    draft.value = null
    if (id.value === String(result.hotPlaceId)) revision.value++
    else await router.push({ path: '/hot-places', query: { place: result.hotPlaceId } })
  } catch (failure) {
    if (draft.value === current) actionError.value = failure.message
  } finally { busy.value = false }
}

async function remove() {
  if (!owner.value || busy.value || !window.confirm('이 핫플레이스를 삭제할까요?')) return
  const selected = id.value
  busy.value = true
  actionError.value = ''
  try {
    await auth.request('/hot-places/' + selected, { method: 'DELETE' })
    if (id.value === selected) { draft.value = null; await router.replace('/hot-places') }
  } catch (failure) {
    if (id.value === selected) actionError.value = failure.message
  } finally { busy.value = false }
}
</script>

<template>
  <div class="remaining-page">
    <header class="console-band"><h1>핫플레이스</h1><p>직접 발견한 여행 장소를 기록하고 공유하세요.</p></header>
    <section class="panel stack">
      <div class="actions">
        <RouterLink v-if="id" class="secondary" to="/hot-places">핫플레이스 목록</RouterLink>
        <template v-else-if="auth.member">
          <button type="button" class="secondary" :aria-pressed="!mine" @click="mine = false">공개 장소</button>
          <button type="button" class="secondary" :aria-pressed="mine" @click="mine = true">내 장소</button>
        </template>
        <button v-if="!draft" type="button" class="primary" @click="openForm()">장소 등록</button>
      </div>
      <p v-if="actionError" role="alert">{{ actionError }}</p>
      <form v-if="draft" class="panel stack" @submit.prevent="save">
        <label class="field">장소 이름<input v-model="draft.title" maxlength="150" required :readonly="busy"></label>
        <label class="field">분류<input v-model="draft.category" maxlength="30" :readonly="busy"></label>
        <label class="field">주소<input v-model="draft.address" maxlength="500" :readonly="busy"></label>
        <div class="actions">
          <label class="field">위도<input v-model.number="draft.latitude" type="number" min="-90" max="90" step="any" required :readonly="busy"></label>
          <label class="field">경도<input v-model.number="draft.longitude" type="number" min="-180" max="180" step="any" required :readonly="busy"></label>
          <button type="button" class="secondary" :disabled="busy" @click="fillLocation">현재 위치 사용</button>
        </div>
        <label class="field">방문일<input v-model="draft.visitedDate" type="date" :max="today" :readonly="busy"></label>
        <label class="field">사진 주소<input v-model="draft.imageUrl" maxlength="500" :readonly="busy"></label>
        <label class="field">설명<textarea v-model="draft.description" rows="5" maxlength="10000" :readonly="busy"></textarea></label>
        <label><input v-model="draft.isPublic" type="checkbox" :disabled="busy"> 공개</label>
        <div class="actions"><button class="primary" :disabled="busy">저장</button><button type="button" :disabled="busy" @click="draft = null">취소</button></div>
      </form>
      <p v-if="loading" role="status">장소를 불러오는 중이에요.</p>
      <p v-else-if="error" role="alert">{{ error }} <button type="button" @click="revision++">다시 시도</button></p>
      <article v-else-if="place" class="stack">
        <h2>{{ place.title }}</h2><p>{{ place.nickname }} · {{ place.isPublic ? '공개' : '나만 보기' }}</p>
        <img v-if="place.imageUrl && webUrl(place.imageUrl)" :src="place.imageUrl" alt="" loading="lazy">
        <p v-if="place.address">{{ place.address }}</p><p>위도 {{ place.latitude }} · 경도 {{ place.longitude }}</p>
        <p v-if="place.visitedDate">방문일 {{ place.visitedDate }}</p>
        <p class="hot-description">{{ place.description }}</p>
        <div v-if="owner" class="actions"><button type="button" class="secondary" :disabled="busy" @click="openForm(place)">수정</button>
          <button type="button" class="secondary" :disabled="busy" @click="remove">삭제</button></div>
      </article>
      <template v-else-if="list">
        <p v-if="!list.content.length">등록된 핫플레이스가 없어요.</p>
        <article v-for="item in list.content" :key="item.hotPlaceId" class="panel stack">
          <RouterLink :to="{ path: '/hot-places', query: { place: item.hotPlaceId } }">{{ item.title }}</RouterLink>
          <p>{{ [item.category, item.address, item.nickname].filter(Boolean).join(' · ') }}</p>
        </article>
        <nav v-if="page || list.hasNext" class="actions" aria-label="핫플레이스 페이지">
          <button type="button" class="secondary" :disabled="!page" @click="page--">이전</button><button type="button" class="secondary" :disabled="!list.hasNext" @click="page++">다음</button>
        </nav>
      </template>
    </section>
  </div>
</template>

<style scoped>
.hot-description { white-space: pre-wrap; overflow-wrap: anywhere; }
img { max-width: min(100%, 32rem); max-height: 24rem; object-fit: contain; }
</style>
