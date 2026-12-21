<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import TravelMap from './TravelMap.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const mine = ref(false)
const page = ref(0)
const revision = ref(0)
const list = ref(null)
const place = ref(null)
const draft = ref(null)
const selectedMapId = ref('')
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

function onMapPick({ latitude, longitude, address }) {
  if (!draft.value) return
  draft.value.latitude = latitude
  draft.value.longitude = longitude
  if (address && !draft.value.address?.trim()) {
    draft.value.address = address
  }
}

const draftMapStops = computed(() => {
  if (!draft.value) return []
  const lat = Number(draft.value.latitude)
  const lng = Number(draft.value.longitude)
  if (!Number.isFinite(lat) || !Number.isFinite(lng) || draft.value.latitude === '' || draft.value.longitude === '') return []
  return [{
    id: 'draft',
    name: draft.value.title?.trim() || '선택한 위치',
    description: draft.value.address || `${lat}, ${lng}`,
    latitude: lat,
    longitude: lng,
    x: 50,
    y: 50,
  }]
})

const detailMapStops = computed(() => {
  if (!place.value || !Number.isFinite(Number(place.value.latitude)) || !Number.isFinite(Number(place.value.longitude))) return []
  return [{
    id: String(place.value.hotPlaceId),
    name: place.value.title,
    description: place.value.address || '',
    latitude: Number(place.value.latitude),
    longitude: Number(place.value.longitude),
    x: 50,
    y: 50,
  }]
})

const listMapStops = computed(() => {
  const items = (list.value?.content || []).filter(i => Number.isFinite(Number(i.latitude)) && Number.isFinite(Number(i.longitude)))
  if (!items.length) return []
  const lats = items.map(i => Number(i.latitude))
  const lngs = items.map(i => Number(i.longitude))
  const north = Math.max(...lats)
  const west = Math.min(...lngs)
  const h = north - Math.min(...lats)
  const w = Math.max(...lngs) - west
  return items.map(i => ({
    id: String(i.hotPlaceId),
    name: i.title,
    description: [i.category, i.address].filter(Boolean).join(' · '),
    latitude: Number(i.latitude),
    longitude: Number(i.longitude),
    x: w ? 12 + ((Number(i.longitude) - west) / w) * 76 : 50,
    y: h ? 15 + ((north - Number(i.latitude)) / h) * 70 : 50,
  }))
})

watch(selectedMapId, val => {
  if (val && list.value?.content?.some(i => String(i.hotPlaceId) === val)) {
    router.push({ path: '/hot-places', query: { place: val } })
  }
})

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
  <div class="os-app hp-app">
    <div class="os-toolbar hp-toolbar">
      <RouterLink v-if="id" class="os-btn os-btn--sm" to="/hot-places">
        <OsIcon name="back" :size="14"/>
        <span>핫플레이스 목록</span>
      </RouterLink>
      <div v-else class="hp-toolbar__brand">
        <OsIcon name="pin" :size="15"/>
        <span class="os-kicker">HOTSPOT EXPLORER</span>
      </div>

      <span class="os-toolbar__spacer"/>

      <button v-if="!draft" type="button" class="os-btn os-btn--lime os-btn--sm" @click="openForm()">
        <OsIcon name="plus" :size="13"/>
        <span>장소 등록</span>
      </button>
    </div>

    <div v-if="!id && auth.member" class="os-tabs hp-tabs" role="group" aria-label="장소 범위">
      <button
        type="button"
        class="os-tab"
        :class="{ 'is-active': !mine }"
        :aria-pressed="!mine"
        @click="mine = false"
      >
        <OsIcon name="map" :size="14"/>
        <span>공개 장소</span>
      </button>
      <button
        type="button"
        class="os-tab"
        :class="{ 'is-active': mine }"
        :aria-pressed="mine"
        @click="mine = true"
      >
        <OsIcon name="user" :size="14"/>
        <span>내 장소</span>
      </button>
    </div>

    <section class="os-content hp-content" aria-label="핫플레이스">
      <header v-if="!id" class="os-panel hp-banner">
        <div class="hp-banner__copy">
          <span class="os-kicker">TRIPBIT // HOT PLACES</span>
          <h1>핫플레이스</h1>
          <p class="os-meta">직접 발견한 여행 장소를 기록하고 공유하세요.</p>
        </div>
        <OsIcon name="explorer" :size="36" class="hp-banner__icon"/>
      </header>

      <p v-if="actionError" class="os-alert" role="alert">
        <OsIcon name="info" :size="15"/>
        <span>{{ actionError }}</span>
      </p>

      <!-- Create / Edit Form -->
      <form v-if="draft" class="os-panel hp-form" @submit.prevent="save">
        <div class="hp-form__head">
          <OsIcon name="pin" :size="16"/>
          <h2>{{ draft.hotPlaceId ? '핫플레이스 수정' : '장소 등록' }}</h2>
        </div>

        <div class="hp-form__body">
          <fieldset class="os-group hp-group-grid">
            <legend>기본 정보</legend>
            <label class="os-field">
              <span>장소 이름</span>
              <input v-model="draft.title" class="os-input" maxlength="150" required :readonly="busy">
            </label>
            <label class="os-field">
              <span>분류</span>
              <input v-model="draft.category" class="os-input" maxlength="30" :readonly="busy" placeholder="카페, 전망대, 맛집 등">
            </label>
            <label class="os-field hp-span-full">
              <span>주소</span>
              <input v-model="draft.address" class="os-input" maxlength="500" :readonly="busy">
            </label>
            <label class="os-field">
              <span>방문일</span>
              <input v-model="draft.visitedDate" class="os-input os-mono" type="date" :max="today" :readonly="busy">
            </label>
            <label class="os-field">
              <span>사진 주소</span>
              <input v-model="draft.imageUrl" class="os-input" maxlength="500" :readonly="busy" placeholder="https://...">
            </label>
          </fieldset>

          <fieldset class="os-group hp-coord-group">
            <legend>좌표 정보</legend>
            <div class="hp-coord-row">
              <label class="os-field">
                <span>위도</span>
                <input v-model.number="draft.latitude" class="os-input os-mono" type="number" min="-90" max="90" step="any" required :readonly="busy">
              </label>
              <label class="os-field">
                <span>경도</span>
                <input v-model.number="draft.longitude" class="os-input os-mono" type="number" min="-180" max="180" step="any" required :readonly="busy">
              </label>
              <button type="button" class="os-btn hp-loc-btn" :disabled="busy" @click="fillLocation">
                <OsIcon name="location" :size="14"/>
                <span>현재 위치 사용</span>
              </button>
            </div>
            <TravelMap
              :stops="draftMapStops"
              selectable
              map-label="지도에서 위치 선택"
              @pick="onMapPick"
            />
          </fieldset>

          <fieldset class="os-group hp-desc-group">
            <legend>설명 및 공개 여부</legend>
            <label class="os-field">
              <span>설명</span>
              <textarea v-model="draft.description" class="os-textarea" rows="5" maxlength="10000" :readonly="busy"></textarea>
            </label>
            <label class="os-check">
              <input v-model="draft.isPublic" type="checkbox" :disabled="busy">
              <span>공개</span>
            </label>
          </fieldset>

          <div class="hp-actions">
            <button class="os-btn os-btn--primary" :disabled="busy">
              <OsIcon name="check" :size="14"/>
              <span>저장</span>
            </button>
            <button type="button" class="os-btn" :disabled="busy" @click="draft = null">취소</button>
          </div>
        </div>
      </form>

      <!-- Status & Content -->
      <div v-if="loading" class="os-well os-empty" role="status">
        <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
        <p>장소를 불러오는 중이에요.</p>
      </div>

      <div v-else-if="error" class="os-alert" role="alert">
        <OsIcon name="info" :size="15"/>
        <span class="hp-error-text">{{ error }}</span>
        <button type="button" class="os-btn os-btn--sm" @click="revision++">다시 시도</button>
      </div>

      <!-- Place Detail -->
      <article v-else-if="place" class="os-panel hp-detail">
        <header class="hp-detail__head">
          <div class="hp-detail__badges">
            <span v-if="place.category" class="os-badge os-badge--blue">{{ place.category }}</span>
            <span class="os-badge" :class="place.isPublic ? 'os-badge--green' : 'os-badge--sun'">
              {{ place.isPublic ? '공개' : '나만 보기' }}
            </span>
          </div>
          <h2 class="hp-detail__title">{{ place.title }}</h2>
          <p class="os-meta">{{ place.nickname }} · {{ place.isPublic ? '공개' : '나만 보기' }}</p>
        </header>

        <div class="hp-detail__body">
          <figure v-if="place.imageUrl && webUrl(place.imageUrl)" class="os-well hp-photo-well">
            <img class="hp-photo" :src="place.imageUrl" alt="" loading="lazy">
          </figure>

          <fieldset class="os-group hp-specs">
            <legend>장소 정보</legend>
            <dl class="hp-dl">
              <div v-if="place.address">
                <dt>주소</dt>
                <dd>{{ place.address }}</dd>
              </div>
              <div>
                <dt>좌표</dt>
                <dd class="os-mono">위도 {{ place.latitude }} · 경도 {{ place.longitude }}</dd>
              </div>
              <div v-if="place.visitedDate">
                <dt>방문일</dt>
                <dd class="os-mono">방문일 {{ place.visitedDate }}</dd>
              </div>
            </dl>
          </fieldset>

          <div v-if="place.description" class="os-well hp-desc-well">
            <p class="hot-description">{{ place.description }}</p>
          </div>

          <TravelMap
            v-if="detailMapStops.length"
            :stops="detailMapStops"
            :model-value="String(place.hotPlaceId)"
            map-label="핫플레이스 위치"
          />
        </div>

        <footer v-if="owner" class="hp-detail__foot">
          <div class="hp-actions">
            <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="openForm(place)">
              <OsIcon name="edit" :size="13"/>
              <span>수정</span>
            </button>
            <button type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="remove">
              <OsIcon name="trash" :size="13"/>
              <span>삭제</span>
            </button>
          </div>
        </footer>
      </article>

      <!-- Place List -->
      <template v-else-if="list">
        <div v-if="!list.content.length" class="os-well os-empty">
          <OsPixelSprites kind="ghost" :size="44"/>
          <p>등록된 핫플레이스가 없어요.</p>
        </div>

        <div v-else class="hp-list-wrap">
          <TravelMap
            v-if="listMapStops.length"
            v-model="selectedMapId"
            :stops="listMapStops"
            map-label="핫플레이스 지도"
          />
          <div class="hp-grid">
          <article v-for="item in list.content" :key="item.hotPlaceId" class="os-panel hp-card">
            <div class="hp-card__top">
              <span class="os-badge" :class="item.category ? 'os-badge--blue' : 'os-badge--lime'">
                <OsIcon name="pin" :size="11"/>
                <span>{{ item.category || 'HOTSPOT' }}</span>
              </span>
              <span v-if="item.isPublic === false" class="os-badge os-badge--sun">나만 보기</span>
            </div>
            <RouterLink class="hp-card__title" :to="{ path: '/hot-places', query: { place: item.hotPlaceId } }">
              {{ item.title }}
            </RouterLink>
            <p class="os-meta hp-card__meta">
              {{ [item.category, item.address, item.nickname].filter(Boolean).join(' · ') }}
            </p>
          </article>
          </div>
        </div>

        <nav v-if="page || list.hasNext" class="hp-pagination" aria-label="핫플레이스 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
            <OsIcon name="back" :size="12"/>
            <span>이전</span>
          </button>
          <span class="os-badge os-mono">{{ page + 1 }} 페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!list.hasNext" @click="page++">
            <span>다음</span>
            <OsIcon name="forward" :size="12"/>
          </button>
        </nav>
      </template>
    </section>

    <footer class="os-statusbar">
      <span>{{ id ? `장소 #${id}` : mine ? '내 장소 보기' : '공개 장소 보기' }}</span>
      <span v-if="list" class="os-mono">{{ list.content.length }}건 표시</span>
      <span class="os-mono">{{ auth.member ? auth.member.nickname : '게스트' }}</span>
    </footer>
  </div>
</template>

<style scoped>
.hp-toolbar__brand {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--os-blue-700);
}

.hp-content {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.hp-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .96) 0%, rgba(231, 243, 255, .9) 100%);
}

.hp-banner__copy {
  display: grid;
  gap: 3px;
}

.hp-banner__copy h1 {
  font-size: var(--os-text-xl);
}

.hp-banner__icon {
  flex: none;
}

.hp-error-text {
  flex: 1;
}

.hp-form {
  overflow: hidden;
}

.hp-form__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.hp-form__head h2 {
  font-size: var(--os-text-md);
}

.hp-form__body {
  display: grid;
  gap: 12px;
  padding: 14px;
}

.hp-group-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.hp-span-full {
  grid-column: 1 / -1;
}

.hp-coord-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto;
  gap: 10px;
  align-items: end;
}

.hp-loc-btn {
  min-height: 34px;
}

.hp-desc-group {
  display: grid;
  gap: 10px;
}

.hp-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.hp-detail {
  overflow: hidden;
}

.hp-detail__head {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.hp-detail__badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.hp-detail__title {
  font-size: var(--os-text-xl);
}

.hp-detail__body {
  display: grid;
  gap: 14px;
  padding: 16px;
}

.hp-photo-well {
  margin: 0;
  padding: 8px;
  display: grid;
  place-items: center;
  background: var(--os-sky-25);
}

.hp-photo {
  max-width: min(100%, 32rem);
  max-height: 24rem;
  object-fit: contain;
  border-radius: var(--os-radius-xs);
}

.hp-dl {
  margin: 0;
  display: grid;
  gap: 8px;
}

.hp-dl > div {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  gap: 8px;
  font-size: var(--os-text-sm);
}

.hp-dl dt {
  color: var(--os-ink-3);
  font-weight: 600;
}

.hp-dl dd {
  margin: 0;
  overflow-wrap: anywhere;
}

.hp-desc-well {
  padding: 12px 14px;
}

.hot-description {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.65;
}

.hp-detail__foot {
  padding: 10px 16px;
  border-top: 1px solid var(--os-line-soft);
  background: var(--os-sky-25);
}

.hp-list-wrap {
  display: grid;
  gap: 12px;
}

.hp-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.hp-card {
  display: grid;
  align-content: start;
  gap: 8px;
  padding: 13px 14px;
  transition: border-color var(--os-fast), box-shadow var(--os-fast);
}

.hp-card:hover {
  border-color: var(--os-blue-400);
  box-shadow: var(--os-bevel), var(--os-shadow-sm);
}

.hp-card__top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.hp-card__title {
  font-size: var(--os-text-md);
  font-weight: 700;
  color: var(--os-ink);
  overflow-wrap: anywhere;
}

.hp-card__title:hover {
  color: var(--os-blue-600);
}

.hp-card__meta {
  font-size: var(--os-text-xs);
  overflow-wrap: anywhere;
}

.hp-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

@media (max-width: 640px) {
  .hp-content {
    padding: 12px;
  }

  .hp-group-grid,
  .hp-coord-row {
    grid-template-columns: minmax(0, 1fr);
  }

  .hp-dl > div {
    grid-template-columns: minmax(0, 1fr);
    gap: 2px;
  }

  .hp-list-wrap {
  display: grid;
  gap: 12px;
}

.hp-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
