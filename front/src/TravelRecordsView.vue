<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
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

function isWebUrl(url) {
  try { return ['https:', 'http:'].includes(new URL(url).protocol) } catch { return false }
}

const format = date => date ? new Date(date).toLocaleString('ko-KR') : ''
</script>

<template>
  <div class="remaining-page">
    <header class="console-band"><h1>여행 기록</h1></header>
    <section id="visit-check" class="panel stack">
      <h2>방문 인증</h2>
      <form v-if="!attraction" class="actions" role="search" @submit.prevent="searchAttractions">
        <input v-model="query" maxlength="100" type="search" aria-label="방문할 관광지 이름" placeholder="관광지 이름">
        <button class="secondary" :disabled="busy || !query.trim()">관광지 검색</button>
      </form>
      <ul v-if="!attraction && choices?.length">
        <li v-for="item in choices" :key="item.attractionId">
          <RouterLink :to="{ path: '/records', query: { attractionId: item.attractionId, tab: 'visits' }, hash: '#visit-check' }">{{ item.name }} · {{ item.address }}</RouterLink>
        </li>
      </ul>
      <p v-else-if="!attraction && choices">검색 결과가 없어요.</p>
      <template v-if="attraction">
        <h3>{{ attraction.name }}</h3><p>{{ attraction.address }}</p>
        <p v-if="rewardPreview?.rewardAvailable">예상 보상 · {{ rewardPreview.reward?.name }}</p>
        <button type="button" class="primary" :disabled="busy || Boolean(visitResult)" @click="verify">
          {{ auth.member ? '현재 위치로 방문 인증' : '로그인하고 방문 인증' }}
        </button>
        <RouterLink class="secondary" :to="{ path: '/records', query: { tab: 'visits' }, hash: '#visit-check' }">다른 관광지 선택</RouterLink>
      </template>
      <div v-if="visitResult" class="stack" role="status">
        <p>방문이 인증됐어요. 관광지까지 {{ Math.round(visitResult.distanceMeters) }}m예요.</p>
        <p v-if="visitResult.rewardGranted">획득한 보상 · {{ visitResult.reward?.name }}</p>
        <button v-if="visitResult.recordWritable" type="button" class="secondary" @click="startRecord(visitResult)">여행 일기 쓰기</button>
      </div>
    </section>
    <p v-if="busy" role="status">요청을 처리하는 중이에요.</p>
    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <p v-if="notice" role="status">{{ notice }}</p>
    <section v-if="draft" class="panel stack">
      <h2>{{ draft.recordId ? '여행 일기 수정' : '여행 일기 쓰기' }}</h2>
      <template v-if="!draft.recordId">
        <label class="field">초안에 사용할 방문 메모<textarea v-model="draft.memo" maxlength="2000" :readonly="busy"></textarea></label>
        <button type="button" class="secondary" :disabled="busy || !draft.memo.trim()" @click="generateDraft">AI 초안 작성</button>
      </template>
      <form class="stack" @submit.prevent="saveRecord">
        <label class="field">제목<input v-model="draft.title" maxlength="150" required :readonly="busy"></label>
        <label class="field">내용<textarea v-model="draft.content" maxlength="10000" rows="6" required :readonly="busy"></textarea></label>
        <label class="field">공개 범위<select v-model="draft.visibility" :disabled="busy"><option value="PRIVATE">나만 보기</option><option value="PUBLIC">공개</option></select></label>
        <div class="actions"><button class="primary" :disabled="busy">일기 저장</button><button type="button" :disabled="busy" @click="draft = null">취소</button></div>
      </form>
    </section>
    <section v-if="recordId" class="panel stack">
      <RouterLink to="/records">일기 목록</RouterLink>
      <p v-if="recordError" role="alert">{{ recordError }}</p>
      <p v-else-if="!record" role="status">일기를 불러오는 중이에요.</p>
      <template v-else>
        <h2>{{ record.title }}</h2><p>{{ record.attractionName }} · {{ format(record.createdAt) }}</p>
        <p class="record-content">{{ record.content }}</p>
        <div v-for="photo in record.photos.filter(item => isWebUrl(item.imageUrl))" :key="photo.photoId" class="stack">
          <img :src="photo.imageUrl" alt="여행 일기 사진" loading="lazy">
          <button v-if="ownRecord" type="button" :disabled="busy" @click="photoAction(photo.photoId)">사진 삭제</button>
        </div>
        <template v-if="ownRecord">
          <div class="actions">
            <button type="button" class="secondary" :disabled="busy" @click="draft = { ...record }">일기 수정</button>
            <button type="button" class="secondary" :disabled="busy" @click="deleteRecord">일기 삭제</button>
          </div>
          <form class="actions" @submit.prevent="photoAction()">
            <input v-model="photoUrl" type="url" maxlength="500" required aria-label="여행 일기 사진 주소" :readonly="busy">
            <button class="secondary" :disabled="busy">사진 주소 추가</button>
          </form>
        </template>
      </template>
    </section>
    <section v-else class="panel stack">
      <nav class="remaining-tabs" aria-label="내 여행 기록 종류">
        <RouterLink v-for="(label, key) in tabs" :key="key" class="secondary" :aria-current="tab === key ? 'page' : undefined"
          :to="{ path: '/records', query: { tab: key } }">{{ label }}</RouterLink>
      </nav>
      <RouterLink v-if="!auth.member" :to="{ path: '/login', query: { next: route.fullPath } }">로그인하고 내 기록 보기</RouterLink>
      <template v-else>
        <button v-if="tab === 'visits'" type="button" class="secondary" :disabled="busy"
          @click="loadExtra('/visits/statistics', result => statistics = result)">방문 통계 보기</button>
        <p v-if="tab === 'visits' && statistics">방문 {{ statistics.totalVisitCount }}회 · 관광지 {{ statistics.visitedAttractionCount }}곳 · 지역 {{ statistics.visitedRegionCount }}곳</p>
        <button v-if="tab === 'inventory'" type="button" class="secondary" :disabled="busy"
          @click="loadExtra('/objects', result => catalog = result)">오브젝트 도감 보기</button>
        <div v-if="tab === 'inventory' && catalog" class="stack">
          <p>수집 {{ catalog.collectedCount }} / {{ catalog.totalCount }}</p>
          <ul><li v-for="item in catalog.content" :key="item.objectId">{{ item.name }} · {{ item.collected ? '수집 완료' : '미수집' }}</li></ul>
        </div>
        <div v-if="(tab === 'inventory' || tab === 'rewards') && memory" class="panel stack">
          <h3>{{ memory.name }}</h3>
          <p v-if="memory.visit">{{ memory.visit.attractionName }} · {{ format(memory.visit.visitedAt) }}</p>
          <RouterLink v-if="memory.record" :to="{ path: '/records', query: { recordId: memory.record.recordId } }">{{ memory.record.title }}</RouterLink>
        </div>
        <p v-if="loading" role="status">기록을 불러오는 중이에요.</p>
        <p v-else-if="listError" role="alert">{{ listError }} <button type="button" @click="refresh++">다시 시도</button></p>
        <p v-else-if="!list?.content.length">아직 표시할 기록이 없어요.</p>
        <article v-for="item in list?.content" :key="item.recordId ?? item.rewardHistoryId ?? item.memberObjectId ?? item.visitId ?? item.attractionId" class="panel stack">
          <template v-if="tab === 'records'">
            <RouterLink :to="{ path: '/records', query: { recordId: item.recordId } }">{{ item.title }}</RouterLink>
            <p>{{ item.attractionName }} · {{ item.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}</p>
          </template>
          <template v-else-if="tab === 'bookmarks'">
            <RouterLink :to="{ path: '/explore', query: { attractionId: item.attractionId } }">{{ item.name }}</RouterLink>
            <p>{{ item.address }}</p>
          </template>
          <template v-else-if="tab === 'visits'">
            <RouterLink :to="{ path: '/explore', query: { attractionId: item.attractionId } }">{{ item.attractionName }}</RouterLink>
            <p>{{ format(item.visitedAt) }}</p>
            <button type="button" class="secondary" :disabled="busy" @click="startRecord(item)">이 방문으로 일기 쓰기</button>
          </template>
          <template v-else>
            <h3>{{ item.objectName || item.name }}</h3>
            <p v-if="item.attractionName">{{ item.attractionName }} · {{ format(item.grantedAt) }}</p>
            <img v-if="isWebUrl(item.imageUrl)" :src="item.imageUrl" alt="" loading="lazy">
            <button type="button" class="secondary" :disabled="busy"
              @click="loadExtra('/inventory/objects/' + item.memberObjectId, result => memory = result)">획득한 추억 보기</button>
          </template>
        </article>
        <div v-if="list?.totalPages > 1" class="actions">
          <button type="button" class="secondary" :disabled="!page" @click="page--">이전</button>
          <span>{{ page + 1 }} / {{ list.totalPages }}</span>
          <button type="button" class="secondary" :disabled="!list.hasNext" @click="page++">다음</button>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.record-content { white-space: pre-wrap; overflow-wrap: anywhere; }
img { max-width: min(100%, 28rem); max-height: 22rem; object-fit: contain; }
</style>
