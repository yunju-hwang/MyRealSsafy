<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import TravelMap from './TravelMap.vue'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const tabs = { records: '여행 일기', visits: '방문 기록', rewards: '보상 이력', inventory: '인벤토리', bookmarks: '찜한 관광지' }
const paths = { records: '/records', visits: '/visits', rewards: '/rewards/history', inventory: '/inventory/objects', bookmarks: '/bookmarks' }
const tab = computed(() => Object.hasOwn(tabs, route.query.tab) ? route.query.tab : 'records')
const number = value => typeof value === 'string' && /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value)) ? Number(value) : null
const attractionId = computed(() => number(route.query.attractionId))
const planItemId = computed(() => number(route.query.planItemId))
const recordId = computed(() => number(route.query.recordId))
const page = ref(0)
const list = ref(null)
const refresh = ref(0)
const loading = ref(false)
const listError = ref('')
const actionError = ref('')
const notice = ref('')
const busy = ref(false)
const attraction = ref(null)
const rewardPreview = ref(null)
const visitResult = ref(null)
const record = ref(null)
const recordError = ref('')
const ownRecord = ref(false)
const memory = ref(null)
const draft = ref(null)
const photoUrl = ref('')
const statistics = ref(null)
const catalog = ref(null)
const query = ref('')
const choices = ref(null)
const statsMode = ref(false)
const checkinOpen = ref(true)
let pendingVisit
let context = 0

watch([tab, recordId, attractionId, planItemId, () => auth.member?.memberId], () => {
  context++
  draft.value = null
  memory.value = null
  actionError.value = ''
  notice.value = ''
  visitResult.value = null
  pendingVisit = null
  if (attractionId.value) checkinOpen.value = true
  if (tab.value !== 'visits') statsMode.value = false
})
watch(tab, () => { page.value = 0 }, { flush: 'sync' })

watch([tab, page, refresh, () => auth.member?.memberId], async ([view, index, _, memberId], old, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  list.value = null
  listError.value = ''
  loading.value = memberId != null
  if (!loading.value) return
  try {
    const result = await auth.request(paths[view] + '?page=' + index + '&size=12')
    if (!active) return
    if (index > 0 && !result.content.length && index >= result.totalPages) {
      page.value = Math.max(0, result.totalPages - 1)
    } else list.value = result
  } catch (error) {
    if (active) listError.value = error.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

watch([attractionId, () => auth.member?.memberId], async ([id, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  attraction.value = null
  rewardPreview.value = null
  if (!id) return
  const [place, reward] = await Promise.allSettled([
    api('/attractions/' + id),
    memberId == null ? Promise.resolve(null) : auth.request(`/attractions/${id}/reward`),
  ])
  if (!active) return
  if (place.status === 'fulfilled') attraction.value = place.value
  else actionError.value = place.reason.message
  if (reward.status === 'fulfilled') rewardPreview.value = reward.value
}, { immediate: true })

watch([recordId, refresh, () => auth.member?.memberId], async ([id, _, memberId], old, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  record.value = null
  ownRecord.value = false
  recordError.value = ''
  if (!id) return
  try {
    const data = await (memberId == null ? api('/records/' + id) : auth.request('/records/' + id))
    if (!active) return
    record.value = data
    if (memberId != null) {
      await auth.request('/visits/' + data.visitId).then(
        () => { if (active) ownRecord.value = true },
        () => {},
      )
    }
  } catch (error) {
    if (active) recordError.value = error.message
  }
}, { immediate: true })

async function run(action, needsLogin = true) {
  if (needsLogin && !auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  if (busy.value) return
  const current = context
  const active = () => context === current
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    await action(active)
  } catch (error) {
    if (active()) actionError.value = error.message
  } finally {
    busy.value = false
  }
}

function searchAttractions() {
  if (!query.value.trim()) return
  return run(async active => {
    const data = await api('/attractions?' + new URLSearchParams({ keyword: query.value.trim(), size: 8 }))
    if (active()) choices.value = data.content
  }, false)
}

function measureLocation() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject(new Error('이 브라우저에서 현재 위치를 확인할 수 없어요.'))
    navigator.geolocation.getCurrentPosition(resolve, error => {
      reject(new Error(error.code === 1 ? '브라우저에서 위치 권한을 허용해 주세요.' : '현재 위치를 가져오지 못했어요. 다시 시도해 주세요.'))
    }, { enableHighAccuracy: true, maximumAge: 0, timeout: 12000 })
  })
}

function verify() {
  if (!attraction.value || visitResult.value) return
  return run(async active => {
    const id = attractionId.value
    const item = planItemId.value
    if (!pendingVisit) {
      const measured = await measureLocation()
      if (!active()) return
      const { latitude, longitude, accuracy } = measured.coords
      pendingVisit = { attractionId: id, planItemId: item, latitude, longitude, accuracy,
        measuredAt: new Date(measured.timestamp).toISOString(), requestKey: crypto.randomUUID() }
    }
    try {
      const result = await auth.request('/visits', { method: 'POST', body: pendingVisit })
      if (!active()) return
      visitResult.value = result
      pendingVisit = null
      statistics.value = null
      catalog.value = null
      refresh.value++
    } catch (error) {
      if (active() && error.status && error.status < 500) pendingVisit = null
      throw error
    }
  })
}

function startRecord(visit) {
  draft.value = { visitId: visit.visitId, title: '', content: '', memo: '', visibility: 'PRIVATE' }
}

function generateDraft() {
  const current = draft.value
  if (!current?.memo.trim()) return
  return run(async active => {
    const result = await auth.request(`/visits/${current.visitId}/records/draft`, {
      method: 'POST', body: { memo: current.memo.trim() },
    })
    if (active() && draft.value === current) Object.assign(current, result)
  })
}

function saveRecord() {
  const current = draft.value
  if (!current?.title.trim() || !current.content.trim()) return
  return run(async active => {
    const result = await auth.request(current.recordId ? '/records/' + current.recordId : `/visits/${current.visitId}/records`, {
      method: current.recordId ? 'PATCH' : 'POST',
      body: { title: current.title.trim(), content: current.content.trim(), visibility: current.visibility },
    })
    if (!active()) return
    draft.value = null
    if (recordId.value === result.recordId) refresh.value++
    else {
      page.value = 0
      await router.push({ path: '/records', query: { recordId: result.recordId } })
      refresh.value++
    }
  })
}

function deleteRecord() {
  if (!window.confirm('이 여행 일기를 삭제할까요?')) return
  const id = recordId.value
  return run(async active => {
    await auth.request('/records/' + id, { method: 'DELETE' })
    if (!active()) return
    await router.replace('/records')
    refresh.value++
  })
}

function photoAction(photoId) {
  if (photoId && !window.confirm('이 사진을 삭제할까요?')) return
  return run(async active => {
    const path = `/records/${recordId.value}/photos`
    if (photoId) await auth.request(path + '/' + photoId, { method: 'DELETE' })
    else {
      if (!isWebUrl(photoUrl.value)) throw new Error('HTTP 또는 HTTPS 이미지 주소를 입력해 주세요.')
      await auth.request(path, { method: 'POST', body: { imageUrl: photoUrl.value.trim(), displayOrder: record.value.photos.length } })
    }
    if (!active()) return
    photoUrl.value = ''
    refresh.value++
  })
}

function loadExtra(path, target) {
  return run(async active => {
    const result = await auth.request(path)
    if (active()) target(result)
  })
}

function openStatsMode() {
  statsMode.value = true
  if (tab.value !== 'visits') {
    router.push({ path: '/records', query: { tab: 'visits' } }).then(() => {
      statsMode.value = true
      loadExtra('/visits/statistics', result => { statistics.value = result })
    })
  } else {
    loadExtra('/visits/statistics', result => { statistics.value = result })
  }
}

function isWebUrl(url) {
  try { return ['https:', 'http:'].includes(new URL(url).protocol) } catch { return false }
}

const format = date => date ? new Date(date).toLocaleString('ko-KR') : ''

const activeMode = computed(() => {
  if (statsMode.value) return 'stats'
  if (tab.value === 'visits' || attractionId.value) return 'visits'
  return 'records'
})

const validPhotos = computed(() => (record.value?.photos || []).filter(item => isWebUrl(item.imageUrl)))
const catalogRatio = computed(() => {
  if (!catalog.value?.totalCount) return 0
  return Math.min(100, Math.round((catalog.value.collectedCount / catalog.value.totalCount) * 100))
})

const statMapStops = computed(() => {
  const markers = (statistics.value?.markers || []).filter(m => Number.isFinite(Number(m.latitude)) && Number.isFinite(Number(m.longitude)))
  if (!markers.length) return []
  const lats = markers.map(m => Number(m.latitude))
  const lngs = markers.map(m => Number(m.longitude))
  const north = Math.max(...lats)
  const west = Math.min(...lngs)
  const h = north - Math.min(...lats)
  const w = Math.max(...lngs) - west
  return markers.map(m => ({
    id: String(m.attractionId),
    name: m.attractionName,
    description: `${m.regionName || ''} · 방문 ${m.visitCount || 1}회`,
    latitude: Number(m.latitude),
    longitude: Number(m.longitude),
    x: w ? 12 + ((Number(m.longitude) - west) / w) * 76 : 50,
    y: h ? 15 + ((north - Number(m.latitude)) / h) * 70 : 50,
  }))
})
</script>

<template>
  <div class="os-app records">
    <!-- Top Retro Logbook & Check-in Toolbar -->
    <header class="os-toolbar records__toolbar">
      <div class="records__brand">
        <OsIcon name="records" :size="18" />
        <span class="os-kicker">LOGBOOK.EXE</span>
      </div>

      <nav class="records__modes" aria-label="기록 콘솔 모드">
        <RouterLink
          class="os-btn os-btn--sm"
          :class="{ 'is-active': activeMode === 'records' }"
          :to="{ path: '/records', query: { tab: 'records' } }"
          @click="statsMode = false"
        >
          <OsIcon name="edit" :size="13" />
          <span>여행 일기</span>
        </RouterLink>
        <RouterLink
          class="os-btn os-btn--sm"
          :class="{ 'is-active': activeMode === 'visits' }"
          :to="{ path: '/records', query: { tab: 'visits' }, hash: '#visit-check' }"
          @click="statsMode = false; checkinOpen = true"
        >
          <OsIcon name="location" :size="13" />
          <span>방문 인증</span>
        </RouterLink>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': activeMode === 'stats' }"
          :aria-pressed="activeMode === 'stats'"
          :disabled="busy"
          @click="openStatsMode"
        >
          <OsIcon name="grid" :size="13" />
          <span>방문 통계</span>
        </button>
      </nav>

      <span class="os-toolbar__spacer" />

      <button
        type="button"
        class="os-btn os-btn--sm records__checkin-toggle"
        :aria-expanded="checkinOpen"
        @click="checkinOpen = !checkinOpen"
      >
        <OsIcon name="pin" :size="13" />
        <span>GPS 콘솔</span>
      </button>

      <button
        type="button"
        class="os-btn os-btn--sm"
        :disabled="busy || loading"
        title="새로고침"
        @click="refresh++"
      >
        <OsIcon name="refresh" :size="13" />
        <span>새로고침</span>
      </button>
    </header>

    <!-- Global Feedback Banner -->
    <div v-if="busy || actionError || notice" class="records__feedback">
      <p v-if="busy" class="os-alert os-alert--info" role="status">요청을 처리하는 중이에요.</p>
      <p v-if="actionError" class="os-alert" role="alert">{{ actionError }}</p>
      <p v-if="notice" class="os-alert os-alert--ok" role="status">{{ notice }}</p>
    </div>

    <!-- 2-Pane Split Workspace -->
    <div class="os-split records__workspace">
      <!-- Left Pane: GPS Check-in Console -->
      <aside
        id="visit-check"
        class="os-sidebar records__sidebar"
        :class="{ 'is-collapsed': !checkinOpen }"
        aria-label="방문 인증 콘솔"
      >
        <fieldset class="os-group records__group">
          <legend>GPS 방문 인증</legend>

          <template v-if="!attraction">
            <p class="os-meta records__lead">방문할 관광지를 검색한 뒤 현재 위치로 인증하고 보상을 받아보세요.</p>
            <form class="records__search-form" role="search" @submit.prevent="searchAttractions">
              <div class="os-search">
                <OsIcon name="search" :size="14" />
                <input
                  v-model="query"
                  class="os-input records__search-input"
                  maxlength="100"
                  type="search"
                  aria-label="방문할 관광지 이름"
                  placeholder="관광지 이름 검색..."
                >
              </div>
              <button class="os-btn os-btn--sm" :disabled="busy || !query.trim()">관광지 검색</button>
            </form>

            <div v-if="choices?.length" class="os-well records__choices">
              <ul class="os-list">
                <li v-for="item in choices" :key="item.attractionId">
                  <RouterLink
                    class="os-row records__choice-row"
                    :to="{ path: '/records', query: { attractionId: item.attractionId, tab: 'visits' }, hash: '#visit-check' }"
                  >
                    <OsIcon name="pin" :size="14" />
                    <span class="records__choice-body">
                      <strong>{{ item.name }}</strong>
                      <small class="os-meta">{{ item.address }}</small>
                    </span>
                  </RouterLink>
                </li>
              </ul>
            </div>
            <div v-else-if="choices" class="os-empty records__mini-empty">
              <OsPixelSprites kind="ghost" :size="36" />
              <p>검색 결과가 없어요.</p>
            </div>
          </template>

          <template v-else>
            <div class="os-panel records__target-card">
              <div class="records__target-head">
                <span class="os-badge os-badge--blue">GPS TARGET</span>
                <span class="os-mono os-meta">#{{ attraction.attractionId }}</span>
              </div>
              <h3 class="records__target-name">{{ attraction.name }}</h3>
              <p class="os-meta">{{ attraction.address }}</p>
              <div v-if="rewardPreview?.rewardAvailable" class="records__reward-preview">
                <span class="os-badge os-badge--lime">예상 보상 · {{ rewardPreview.reward?.name }}</span>
              </div>
              <div class="records__target-actions">
                <button
                  type="button"
                  class="os-btn os-btn--primary os-btn--block"
                  :disabled="busy || Boolean(visitResult)"
                  @click="verify"
                >
                  <OsIcon name="location" :size="14" />
                  {{ auth.member ? '현재 위치로 방문 인증' : '로그인하고 방문 인증' }}
                </button>
                <RouterLink
                  class="os-btn os-btn--sm os-btn--block"
                  :to="{ path: '/records', query: { tab: 'visits' }, hash: '#visit-check' }"
                >
                  다른 관광지 선택
                </RouterLink>
              </div>
            </div>
          </template>

          <div v-if="visitResult" class="os-panel records__verified" role="status">
            <div class="records__verified-head">
              <span class="os-badge os-badge--green">CHECK-IN OK</span>
              <span class="os-mono os-meta">{{ Math.round(visitResult.distanceMeters) }}m</span>
            </div>
            <p class="records__verified-msg">방문이 인증됐어요. 관광지까지 {{ Math.round(visitResult.distanceMeters) }}m예요.</p>
            <p v-if="visitResult.rewardGranted" class="os-badge os-badge--lime">
              획득한 보상 · {{ visitResult.reward?.name }}
            </p>
            <button
              v-if="visitResult.recordWritable"
              type="button"
              class="os-btn os-btn--lime os-btn--block"
              @click="startRecord(visitResult)"
            >
              <OsIcon name="edit" :size="14" />
              여행 일기 쓰기
            </button>
          </div>
        </fieldset>

        <!-- Quick Console Utilities -->
        <fieldset v-if="auth.member" class="os-group records__group">
          <legend>보관함 바로가기</legend>
          <ul class="os-nav">
            <li v-for="(label, key) in tabs" :key="key">
              <RouterLink
                class="os-nav__item"
                :class="{ 'is-active': !recordId && tab === key }"
                :to="{ path: '/records', query: { tab: key } }"
                @click="statsMode = false"
              >
                <OsIcon
                  :name="key === 'records' ? 'records' : key === 'visits' ? 'location' : key === 'rewards' ? 'sparkle' : key === 'inventory' ? 'collection' : 'star'"
                  :size="15"
                />
                <span>{{ label }}</span>
              </RouterLink>
            </li>
          </ul>
        </fieldset>
      </aside>

      <!-- Right Pane: Logbook Editor / Reader / Browser -->
      <main class="os-content records__main">
        <!-- Draft / AI Composer -->
        <section v-if="draft" class="os-panel records__composer">
          <div class="records__section-head">
            <div>
              <span class="os-kicker">{{ draft.recordId ? 'EDIT LOG' : 'NEW LOG' }}</span>
              <h2 class="os-heading">{{ draft.recordId ? '여행 일기 수정' : '여행 일기 쓰기' }}</h2>
            </div>
            <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="busy" @click="draft = null">
              <OsIcon name="close" :size="14" />
            </button>
          </div>

          <fieldset v-if="!draft.recordId" class="os-group records__ai-box">
            <legend>AI 초안 생성기</legend>
            <label class="os-field">
              초안에 사용할 방문 메모
              <textarea
                v-model="draft.memo"
                class="os-textarea"
                rows="3"
                maxlength="2000"
                placeholder="인상 깊었던 풍경, 함께한 사람, 먹었던 음식 등을 짧게 적어주세요..."
                :readonly="busy"
              />
            </label>
            <div class="records__ai-actions">
              <span class="os-hint">짧은 메모만 입력해도 여행 일기 제목과 본문을 자동으로 구성해요.</span>
              <button
                type="button"
                class="os-btn os-btn--lime"
                :disabled="busy || !draft.memo.trim()"
                @click="generateDraft"
              >
                <OsIcon name="sparkle" :size="14" />
                <span>AI 초안 작성</span>
              </button>
            </div>
          </fieldset>

          <form class="records__form" @submit.prevent="saveRecord">
            <fieldset class="os-group records__form-fields">
              <legend>일기 내용</legend>
              <label class="os-field">
                제목
                <input v-model="draft.title" class="os-input" maxlength="150" required :readonly="busy" placeholder="여행 일기 제목">
              </label>
              <label class="os-field">
                내용
                <textarea v-model="draft.content" class="os-textarea" maxlength="10000" rows="7" required :readonly="busy" placeholder="그날의 기록을 남겨보세요." />
              </label>
              <label class="os-field records__vis-field">
                공개 범위
                <select v-model="draft.visibility" class="os-select" :disabled="busy">
                  <option value="PRIVATE">나만 보기</option>
                  <option value="PUBLIC">공개</option>
                </select>
              </label>
            </fieldset>
            <div class="records__form-actions">
              <button class="os-btn os-btn--primary" :disabled="busy">
                <OsIcon name="check" :size="14" />
                <span>일기 저장</span>
              </button>
              <button type="button" class="os-btn" :disabled="busy" @click="draft = null">취소</button>
            </div>
          </form>
        </section>

        <!-- Single Record Reader -->
        <section v-if="recordId" class="os-panel records__detail">
          <div class="records__detail-bar">
            <RouterLink class="os-btn os-btn--sm" to="/records">
              <OsIcon name="back" :size="13" />
              <span>일기 목록</span>
            </RouterLink>
            <span class="os-toolbar__spacer" />
            <template v-if="record && ownRecord">
              <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="draft = { ...record }">
                <OsIcon name="edit" :size="13" />
                <span>일기 수정</span>
              </button>
              <button type="button" class="os-btn os-btn--danger os-btn--sm" :disabled="busy" @click="deleteRecord">
                <OsIcon name="trash" :size="13" />
                <span>일기 삭제</span>
              </button>
            </template>
          </div>

          <p v-if="recordError" class="os-alert" role="alert">{{ recordError }}</p>
          <div v-else-if="!record" class="os-empty" role="status">
            <OsIcon name="records" :size="36" />
            <p>일기를 불러오는 중이에요.</p>
            <div class="os-progress records__progress"><span style="width: 60%" /></div>
          </div>
          <template v-else>
            <div class="records__detail-head">
              <div class="records__detail-badges">
                <span class="os-badge os-badge--blue">{{ record.attractionName }}</span>
                <span class="os-badge" :class="record.visibility === 'PUBLIC' ? 'os-badge--green' : ''">
                  {{ record.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}
                </span>
                <span class="os-mono os-meta">{{ format(record.createdAt) }}</span>
              </div>
              <h2 class="os-title">{{ record.title }}</h2>
            </div>

            <div class="os-well records__body-well">
              <p class="record-content">{{ record.content }}</p>
            </div>

            <!-- Photo Grid -->
            <section v-if="validPhotos.length || ownRecord" class="records__photos-section">
              <div class="records__section-head">
                <span class="os-kicker">PHOTO ALBUM ({{ validPhotos.length }})</span>
              </div>

              <div v-if="validPhotos.length" class="records__photo-grid">
                <figure v-for="photo in validPhotos" :key="photo.photoId" class="os-panel records__photo-card">
                  <div class="records__photo-frame">
                    <img :src="photo.imageUrl" alt="여행 일기 사진" loading="lazy">
                  </div>
                  <figcaption v-if="ownRecord" class="records__photo-foot">
                    <button type="button" class="os-btn os-btn--danger os-btn--sm" :disabled="busy" @click="photoAction(photo.photoId)">
                      <OsIcon name="trash" :size="12" />
                      <span>사진 삭제</span>
                    </button>
                  </figcaption>
                </figure>
              </div>
              <div v-else class="os-well records__photo-empty">
                <OsPixelSprites kind="ghost" :size="44" />
                <p class="os-meta">등록된 여행 사진이 아직 없어요.</p>
              </div>

              <fieldset v-if="ownRecord" class="os-group records__photo-add">
                <legend>사진 주소 추가</legend>
                <form class="records__photo-form" @submit.prevent="photoAction()">
                  <input
                    v-model="photoUrl"
                    class="os-input"
                    type="url"
                    maxlength="500"
                    required
                    aria-label="여행 일기 사진 주소"
                    placeholder="https://example.com/photo.jpg"
                    :readonly="busy"
                  >
                  <button class="os-btn os-btn--sm" :disabled="busy">
                    <OsIcon name="plus" :size="13" />
                    <span>사진 주소 추가</span>
                  </button>
                </form>
              </fieldset>
            </section>
          </template>
        </section>

        <!-- List & Stats Browser -->
        <section v-else class="records__browser">
          <nav class="os-tabs records__tabs" aria-label="내 여행 기록 종류">
            <RouterLink
              v-for="(label, key) in tabs"
              :key="key"
              class="os-tab"
              :aria-current="tab === key ? 'page' : undefined"
              :to="{ path: '/records', query: { tab: key } }"
              @click="statsMode = false"
            >
              {{ label }}
            </RouterLink>
          </nav>

          <div class="os-panel records__tab-body">
            <div v-if="!auth.member" class="os-empty">
              <OsPixelSprites kind="ghost" :size="44" />
              <p>로그인하면 내 여행 일기, 방문 기록, 보상 인벤토리를 한곳에서 관리할 수 있어요.</p>
              <RouterLink class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: route.fullPath } }">
                로그인하고 내 기록 보기
              </RouterLink>
            </div>

            <template v-else>
              <!-- Visit Statistics Panel -->
              <div v-if="tab === 'visits' || statsMode" class="records__extra-band">
                <div class="records__extra-head">
                  <span class="os-kicker">VISIT TELEMETRY</span>
                  <button
                    type="button"
                    class="os-btn os-btn--sm"
                    :disabled="busy"
                    @click="loadExtra('/visits/statistics', result => statistics = result)"
                  >
                    <OsIcon name="grid" :size="13" />
                    <span>방문 통계 보기</span>
                  </button>
                </div>

                <div v-if="statistics" class="records__stats-wrap">
                  <div class="records__stats-grid">
                    <div class="os-panel records__stat-card">
                      <span class="os-kicker">TOTAL VISITS</span>
                      <strong class="os-mono records__stat-val">{{ statistics.totalVisitCount }}<small>회</small></strong>
                      <span class="os-meta">누적 방문 인증</span>
                    </div>
                    <div class="os-panel records__stat-card">
                      <span class="os-kicker">ATTRACTIONS</span>
                      <strong class="os-mono records__stat-val">{{ statistics.visitedAttractionCount }}<small>곳</small></strong>
                      <span class="os-meta">방문한 관광지</span>
                    </div>
                    <div class="os-panel records__stat-card">
                      <span class="os-kicker">REGIONS</span>
                      <strong class="os-mono records__stat-val">{{ statistics.visitedRegionCount }}<small>곳</small></strong>
                      <span class="os-meta">탐험한 지역</span>
                    </div>
                  </div>
                  <p class="os-meta records__stats-line">
                    방문 {{ statistics.totalVisitCount }}회 · 관광지 {{ statistics.visitedAttractionCount }}곳 · 지역 {{ statistics.visitedRegionCount }}곳<template v-if="statistics.acquiredObjectCount != null"> · 획득 오브젝트 {{ statistics.acquiredObjectCount }}개</template>
                  </p>
                  <p v-if="statistics.regions?.length" class="os-meta records__stats-line">
                    지역별 방문: {{ statistics.regions.map(r => `${r.regionName} ${r.visitedAttractionCount}곳`).join(' · ') }}
                  </p>
                  <TravelMap
                    v-if="statMapStops.length"
                    :stops="statMapStops"
                    map-label="방문한 여행지 지도"
                  />
                </div>
              </div>

              <!-- Object Catalog Panel -->
              <div v-if="tab === 'inventory'" class="records__extra-band">
                <div class="records__extra-head">
                  <span class="os-kicker">OBJECT CATALOG</span>
                  <button
                    type="button"
                    class="os-btn os-btn--sm"
                    :disabled="busy"
                    @click="loadExtra('/objects', result => catalog = result)"
                  >
                    <OsIcon name="collection" :size="13" />
                    <span>오브젝트 도감 보기</span>
                  </button>
                </div>

                <div v-if="catalog" class="os-well records__catalog">
                  <div class="records__catalog-top">
                    <strong class="os-mono">수집 {{ catalog.collectedCount }} / {{ catalog.totalCount }}</strong>
                    <span class="os-badge os-badge--lime">{{ catalogRatio }}%</span>
                  </div>
                  <div class="os-progress" aria-hidden="true">
                    <span :style="{ width: catalogRatio + '%' }" />
                  </div>
                  <ul class="records__catalog-list">
                    <li v-for="item in catalog.content" :key="item.objectId" class="records__catalog-item">
                      <span>{{ item.name }}</span>
                      <span class="os-badge" :class="item.collected ? 'os-badge--green' : ''">
                        {{ item.collected ? '수집 완료' : '미수집' }}
                      </span>
                    </li>
                  </ul>
                </div>
              </div>

              <!-- Object Memory Subwindow -->
              <section v-if="(tab === 'inventory' || tab === 'rewards') && memory" class="os-subwindow records__memory">
                <div class="os-subwindow__bar">
                  <span>획득한 추억 · {{ memory.name }}</span>
                  <button type="button" class="os-btn os-btn--ghost os-btn--sm records__memory-close" aria-label="추억 닫기" @click="memory = null">
                    <OsIcon name="close" :size="12" />
                  </button>
                </div>
                <div class="os-subwindow__body records__memory-body">
                  <h3>{{ memory.name }}</h3>
                  <p v-if="memory.visit" class="os-meta">
                    {{ memory.visit.attractionName }} · <span class="os-mono">{{ format(memory.visit.visitedAt) }}</span>
                  </p>
                  <RouterLink
                    v-if="memory.record"
                    class="os-btn os-btn--lime os-btn--sm"
                    :to="{ path: '/records', query: { recordId: memory.record.recordId } }"
                  >
                    <OsIcon name="records" :size="13" />
                    <span>{{ memory.record.title }}</span>
                  </RouterLink>
                </div>
              </section>

              <!-- List States -->
              <div v-if="loading" class="os-empty" role="status">
                <OsIcon name="records" :size="36" />
                <p>기록을 불러오는 중이에요.</p>
                <div class="os-progress records__progress"><span style="width: 65%" /></div>
              </div>

              <div v-else-if="listError" class="os-alert" role="alert">
                <span>{{ listError }}</span>
                <button type="button" class="os-btn os-btn--sm" @click="refresh++">다시 시도</button>
              </div>

              <div v-else-if="!list?.content.length" class="os-empty">
                <OsPixelSprites kind="ghost" :size="44" />
                <p>아직 표시할 기록이 없어요.</p>
              </div>

              <!-- Cards Grid -->
              <div v-else class="records__grid">
                <article
                  v-for="item in list?.content"
                  :key="item.recordId ?? item.rewardHistoryId ?? item.memberObjectId ?? item.visitId ?? item.attractionId"
                  class="os-panel records__card"
                >
                  <template v-if="tab === 'records'">
                    <div class="records__card-top">
                      <span class="os-badge" :class="item.visibility === 'PUBLIC' ? 'os-badge--green' : 'os-badge--blue'">
                        {{ item.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}
                      </span>
                      <span class="os-meta">{{ item.attractionName }}</span>
                    </div>
                    <RouterLink class="records__card-title" :to="{ path: '/records', query: { recordId: item.recordId } }">
                      {{ item.title }}
                    </RouterLink>
                  </template>

                  <template v-else-if="tab === 'bookmarks'">
                    <div class="records__card-top">
                      <span class="os-badge os-badge--sun">찜한 관광지</span>
                    </div>
                    <RouterLink class="records__card-title" :to="{ path: '/explore', query: { attractionId: item.attractionId } }">
                      {{ item.name }}
                    </RouterLink>
                    <p class="os-meta">{{ item.address }}</p>
                  </template>

                  <template v-else-if="tab === 'visits'">
                    <div class="records__card-top">
                      <span class="os-badge os-badge--green">방문 인증</span>
                      <span class="os-mono os-meta">{{ format(item.visitedAt) }}</span>
                    </div>
                    <RouterLink class="records__card-title" :to="{ path: '/explore', query: { attractionId: item.attractionId } }">
                      {{ item.attractionName }}
                    </RouterLink>
                    <div class="records__card-foot">
                      <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="startRecord(item)">
                        <OsIcon name="edit" :size="13" />
                        <span>이 방문으로 일기 쓰기</span>
                      </button>
                    </div>
                  </template>

                  <template v-else>
                    <div class="records__card-top">
                      <span class="os-badge os-badge--lime">{{ tab === 'rewards' ? '보상 획득' : '보유 오브젝트' }}</span>
                    </div>
                    <h3 class="records__card-title">{{ item.objectName || item.name }}</h3>
                    <p v-if="item.attractionName" class="os-meta">
                      {{ item.attractionName }} · <span class="os-mono">{{ format(item.grantedAt) }}</span>
                    </p>
                    <div v-if="isWebUrl(item.imageUrl)" class="records__obj-thumb os-well">
                      <img :src="item.imageUrl" alt="" loading="lazy">
                    </div>
                    <div class="records__card-foot">
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :disabled="busy"
                        @click="loadExtra('/inventory/objects/' + item.memberObjectId, result => memory = result)"
                      >
                        <OsIcon name="sparkle" :size="13" />
                        <span>획득한 추억 보기</span>
                      </button>
                    </div>
                  </template>
                </article>
              </div>

              <!-- Pager -->
              <nav v-if="list?.totalPages > 1" class="records__pager" aria-label="기록 페이지">
                <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
                  <OsIcon name="back" :size="13" />
                  <span>이전</span>
                </button>
                <span class="os-mono records__page-num">{{ page + 1 }} / {{ list.totalPages }}</span>
                <button type="button" class="os-btn os-btn--sm" :disabled="!list.hasNext" @click="page++">
                  <span>다음</span>
                  <OsIcon name="forward" :size="13" />
                </button>
              </nav>
            </template>
          </div>
        </section>
      </main>
    </div>

    <!-- Bottom Statusbar -->
    <footer class="os-statusbar records__statusbar">
      <span class="os-mono">{{ tabs[tab] }}</span>
      <span v-if="list" class="os-mono">{{ list.content.length }}건 표시</span>
      <span class="records__status-gps">GPS: {{ attraction ? attraction.name : '대상 대기' }}</span>
      <span v-if="statistics" class="os-mono">누적 {{ statistics.totalVisitCount }}회 방문</span>
    </footer>
  </div>
</template>

<style scoped>
.records {
  background: var(--os-paper);
}

.records__toolbar {
  gap: 8px;
}

.records__brand {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding-right: 4px;
}

.records__modes {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.records__checkin-toggle {
  display: none;
}

.records__feedback {
  display: grid;
  gap: 6px;
  padding: 8px 12px 0;
}

.records__workspace {
  grid-template-columns: 300px minmax(0, 1fr);
}

.records__sidebar {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.records__group {
  display: grid;
  gap: 10px;
}

.records__lead {
  font-size: var(--os-text-xs);
  line-height: 1.5;
}

.records__search-form {
  display: grid;
  gap: 6px;
}

.records__search-input {
  min-height: 30px;
  padding: 4px 8px 4px 30px;
  font-size: var(--os-text-sm);
}

.records__choices {
  max-height: 240px;
  overflow: auto;
}

.records__choice-row {
  align-items: flex-start;
  padding: 7px 9px;
  gap: 8px;
  text-decoration: none;
  color: var(--os-ink);
}

.records__choice-row:hover {
  text-decoration: none;
}

.records__choice-body {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.records__choice-body strong {
  font-size: var(--os-text-sm);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.records__choice-body small {
  font-size: var(--os-text-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.records__mini-empty {
  padding: 18px 10px;
}

.records__target-card {
  padding: 12px;
  display: grid;
  gap: 8px;
}

.records__target-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.records__target-name {
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.records__reward-preview {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.records__target-actions {
  display: grid;
  gap: 6px;
  margin-top: 2px;
}

.records__verified {
  padding: 12px;
  display: grid;
  gap: 8px;
  border-color: #93d6a2;
  background: var(--os-grass-soft);
}

.records__verified-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.records__verified-msg {
  font-size: var(--os-text-sm);
  font-weight: 600;
  color: #1d6e35;
}

/* Right Main Pane */
.records__main {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 14px 16px;
}

.records__composer {
  padding: 14px;
  display: grid;
  gap: 12px;
}

.records__section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.records__ai-box {
  display: grid;
  gap: 8px;
  background: var(--os-sky-25);
}

.records__ai-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.records__form {
  display: grid;
  gap: 10px;
}

.records__form-fields {
  display: grid;
  gap: 10px;
}

.records__vis-field {
  max-width: 220px;
}

.records__form-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

/* Detail Reader */
.records__detail {
  padding: 14px;
  display: grid;
  gap: 14px;
}

.records__detail-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--os-line-soft);
}

.records__detail-head {
  display: grid;
  gap: 6px;
}

.records__detail-badges {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.records__body-well {
  padding: 14px;
}

.record-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.7;
}

.records__photos-section {
  display: grid;
  gap: 10px;
}

.records__photo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: 10px;
}

.records__photo-card {
  margin: 0;
  padding: 8px;
  display: grid;
  gap: 8px;
}

.records__photo-frame {
  aspect-ratio: 4 / 3;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  overflow: hidden;
  display: grid;
  place-items: center;
}

.records__photo-frame img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.records__photo-foot {
  display: flex;
  justify-content: flex-end;
}

.records__photo-empty {
  padding: 20px 14px;
  display: grid;
  place-items: center;
  gap: 6px;
  text-align: center;
}

.records__photo-form {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.records__photo-form .os-input {
  flex: 1 1 220px;
}

/* Browser & Tabs */
.records__browser {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.records__tabs {
  padding-left: 8px;
  padding-right: 8px;
  flex-wrap: wrap;
  border-radius: var(--os-radius) var(--os-radius) 0 0;
  border: 1px solid var(--os-line);
  border-bottom: 1px solid var(--os-line-strong);
}

.records__tab-body {
  padding: 14px;
  display: grid;
  gap: 14px;
  border-top: 0;
  border-radius: 0 0 var(--os-radius) var(--os-radius);
}

.records__extra-band {
  display: grid;
  gap: 10px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--os-line-soft);
}

.records__extra-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.records__stats-wrap {
  display: grid;
  gap: 8px;
}

.records__stats-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.records__stat-card {
  padding: 12px;
  display: grid;
  gap: 4px;
  background: linear-gradient(180deg, #ffffff 0%, #f1f8ff 100%);
}

.records__stat-val {
  font-size: var(--os-text-xl);
  color: var(--os-blue-700);
  line-height: 1.2;
}

.records__stat-val small {
  font-size: var(--os-text-xs);
  margin-left: 2px;
  color: var(--os-ink-2);
}

.records__stats-line {
  font-size: var(--os-text-xs);
}

.records__catalog {
  padding: 12px;
  display: grid;
  gap: 10px;
}

.records__catalog-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.records__catalog-list {
  list-style: none;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 6px;
}

.records__catalog-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 6px 8px;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  font-size: var(--os-text-sm);
}

.records__memory-close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.records__memory-body {
  display: grid;
  gap: 8px;
  justify-items: start;
}

.records__progress {
  width: min(220px, 100%);
}

.records__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 10px;
}

.records__card {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.records__card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  flex-wrap: wrap;
}

.records__card-title {
  font-size: var(--os-text-md);
  font-weight: 700;
  color: var(--os-ink);
  overflow-wrap: anywhere;
}

.records__obj-thumb {
  height: 112px;
  padding: 6px;
  display: grid;
  place-items: center;
  overflow: hidden;
}

.records__obj-thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.records__card-foot {
  margin-top: auto;
  padding-top: 4px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.records__pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding-top: 6px;
  border-top: 1px solid var(--os-line-soft);
}

.records__page-num {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.records__statusbar {
  overflow: hidden;
  white-space: nowrap;
}

.records__status-gps {
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 860px) {
  .records__workspace {
    grid-template-columns: minmax(0, 1fr);
  }

  .records__checkin-toggle {
    display: inline-flex;
  }

  .records__sidebar {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    overflow: visible;
  }

  .records__sidebar.is-collapsed {
    display: none;
  }

  .records__stats-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 480px) {
  .records__main {
    padding: 10px;
  }

  .records__grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .records__photo-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .records__brand .os-kicker {
    display: none;
  }
}
</style>
