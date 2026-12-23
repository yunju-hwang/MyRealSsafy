<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { useAuth } from '../stores/auth'
import OsIcon from '../os/OsIcon.vue'
import TravelMap from '../TravelMap.vue'

const props = defineProps({ plan: Object })
const emit = defineEmits(['updated'])
const router = useRouter()
const auth = useAuth()
const draft = ref(null)
const regions = ref([])
const routeDetail = ref(null)
const optimization = ref(null)
const dayId = ref(null)
const keyword = ref('')
const attractions = ref([])
const selection = ref(null)
const busy = ref(false)
const error = ref('')
const notice = ref('')
const path = computed(() => '/plans/' + props.plan?.planId)
const day = computed(() => props.plan?.days.find(item => item.dayId === dayId.value))
const labels = { DRAFT: '초안', CONFIRMED: '확정', IN_PROGRESS: '진행 중', COMPLETED: '완료', CANCELLED: '취소' }
const states = { DRAFT: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['IN_PROGRESS', 'CANCELLED'], IN_PROGRESS: ['COMPLETED', 'CANCELLED'] }
const statusTone = {
  DRAFT: 'os-badge--blue',
  CONFIRMED: 'os-badge--lime',
  IN_PROGRESS: 'os-badge--sun',
  COMPLETED: 'os-badge--green',
  CANCELLED: 'os-badge--coral',
}
const transportOptions = { PUBLIC_TRANSPORT: '대중교통', CAR: '자동차', WALK: '도보', BICYCLE: '자전거' }
const date = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(new Date())

watch(() => props.plan?.version, () => {
  routeDetail.value = null
  optimization.value = null
  if (!props.plan?.days.some(item => item.dayId === dayId.value)) dayId.value = props.plan?.days[0]?.dayId || null
}, { immediate: true })
watch(dayId, () => { routeDetail.value = null; optimization.value = null; selection.value = null; attractions.value = [] })

async function run(action) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  notice.value = ''
  try { await action() }
  catch (failure) { error.value = failure.message }
  finally { busy.value = false }
}

function edit() {
  return run(async () => {
    if (!props.plan && !regions.value.length) regions.value = (await api('/regions')).filter(row => row.parentRegionId == null)
    draft.value = props.plan ? { ...props.plan } : {
      title: '', description: '', regionId: null, startDate: date, endDate: date, travelerCount: 1, budget: null,
      transportType: 'PUBLIC_TRANSPORT', isPublic: false,
    }
  })
}

async function reload() {
  emit('updated', await auth.request(path.value))
}

function save() {
  return run(async () => {
    const { title, description, startDate, endDate, budget, regionId, travelerCount, transportType, isPublic, version } = draft.value
    if (!title.trim()) throw new Error('일정 이름을 입력해 주세요.')
    const body = { title: title.trim(), description: description?.trim() || '', startDate, endDate,
      budget: typeof budget === 'number' ? budget : null }
    if (!props.plan) {
      const result = await auth.request('/plans', { method: 'POST', body: { ...body, regionId, travelerCount, transportType, isPublic } })
      draft.value = null
      await router.push({ path: '/trips', query: { planId: result.planId } })
    } else {
      await auth.request(path.value, { method: 'PATCH', body: { ...body, expectedVersion: version } })
      draft.value = null
      await reload()
      notice.value = '여행 일정을 수정했어요.'
    }
  })
}

function patch(suffix, body) {
  if (body.status === 'CANCELLED' && !window.confirm('이 여행 일정을 취소할까요?')) return
  return run(async () => {
    await auth.request(path.value + '/' + suffix, { method: 'PATCH', body: { ...body, expectedVersion: props.plan.version } })
    await reload()
    notice.value = '여행 일정 설정을 저장했어요.'
  })
}

function remove() {
  if (!window.confirm('저장된 여행 일정을 삭제할까요?')) return
  return run(async () => {
    await auth.request(path.value, { method: 'DELETE' })
    await router.replace('/trips?server=1')
  })
}

function copy() {
  return run(async () => {
    const result = await auth.request(path.value + '/copy', { method: 'POST' })
    await router.push({ path: '/trips', query: { planId: result.planId } })
  })
}

function search() {
  return run(async () => {
    const params = new URLSearchParams({ keyword: keyword.value.trim(), size: 10 })
    attractions.value = (await api('/attractions?' + params)).content
    selection.value = null
    if (!attractions.value.length) notice.value = '일치하는 관광지가 없어요.'
  })
}

function add() {
  return run(async () => {
    await auth.request(`${path.value}/days/${day.value.dayId}/items`, { method: 'POST', body: {
      attractionId: selection.value, visitOrder: day.value.items.length + 1, expectedVersion: props.plan.version,
    } })
    selection.value = null
    await reload()
    notice.value = '관광지를 추가했어요.'
  })
}

function removeItem(itemId) {
  if (!window.confirm('이 관광지를 일정에서 뺄까요?')) return
  return run(async () => {
    await auth.request(`${path.value}/items/${itemId}?expectedVersion=${props.plan.version}`, { method: 'DELETE' })
    await reload()
  })
}

async function reorder(itemIds, expectedVersion = props.plan.version) {
  await auth.request(path.value + '/items/order', { method: 'PUT',
    body: { expectedVersion, days: [{ dayId: dayId.value, itemIds }] } })
  await reload()
  notice.value = '방문 순서를 저장했어요.'
}

function move(index, delta) {
  const currentDay = day.value
  if (!currentDay) return
  const target = index + delta
  if (target < 0 || target >= currentDay.items.length) return
  const previous = [...currentDay.items]
  const reordered = [...currentDay.items]
  const [moved] = reordered.splice(index, 1)
  reordered.splice(target, 0, moved)
  currentDay.items = reordered
  const ids = reordered.map(item => item.itemId)
  return run(async () => {
    try {
      await reorder(ids)
    } catch (failure) {
      currentDay.items = previous
      throw failure
    }
  })
}

function showRoute() {
  return run(async () => { routeDetail.value = await auth.request(`${path.value}/route?dayId=${dayId.value}`) })
}

const routeMapStops = computed(() => {
  const items = (routeDetail.value?.stops || []).filter(s => Number.isFinite(Number(s.latitude)) && Number.isFinite(Number(s.longitude)))
  if (!items.length) return []
  const lats = items.map(i => Number(i.latitude))
  const lngs = items.map(i => Number(i.longitude))
  const north = Math.max(...lats)
  const west = Math.min(...lngs)
  const h = north - Math.min(...lats)
  const w = Math.max(...lngs) - west
  return items.map(stop => ({
    id: String(stop.itemId),
    name: stop.name,
    latitude: Number(stop.latitude),
    longitude: Number(stop.longitude),
    x: w ? 12 + ((Number(stop.longitude) - west) / w) * 76 : 50,
    y: h ? 15 + ((north - Number(stop.latitude)) / h) * 70 : 50,
  }))
})

function optimize() {
  return run(async () => {
    optimization.value = await auth.request(path.value + '/route-optimization', { method: 'POST',
      body: { dayId: dayId.value, expectedVersion: props.plan.version } })
  })
}

const attractionName = id => day.value?.items.find(item => item.itemId === id)?.attractionName || '#' + id
</script>

<template>
  <section class="pm-sheet" :aria-label="plan ? '저장 일정 관리' : '여행 일정 만들기'">
    <!-- 일정 생성 / 기본 제어 바 -->
    <div v-if="!plan" class="os-panel pm-create-bar">
      <div class="pm-create-bar__copy">
        <span class="os-kicker">PLAN BUILDER</span>
        <span class="os-meta">날짜·지역·예산을 지정해 새 여행 문서를 직접 만들 수 있어요.</span>
      </div>
      <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="busy" @click="edit">
        <OsIcon name="plus" :size="13" />
        직접 일정 만들기
      </button>
    </div>

    <fieldset v-else class="os-group pm-group">
      <legend>PLAN PROPERTIES · 일정 제어</legend>

      <div class="pm-prop-head">
        <div class="pm-status-strip">
          <span class="os-badge" :class="statusTone[plan.status] || 'os-badge--blue'">
            {{ labels[plan.status] || plan.status }}
          </span>
          <span class="os-badge" :class="plan.isPublic ? 'os-badge--lime' : ''">
            {{ plan.isPublic ? '공개' : '나만 보기' }}
          </span>
          <span v-if="plan.version != null" class="os-badge os-mono">v{{ plan.version }}</span>
          <p class="os-meta pm-status-text">
            일정 상태 · {{ labels[plan.status] }} · {{ plan.isPublic ? '공개' : '나만 보기' }}
          </p>
        </div>

        <div class="pm-actions">
          <button v-if="plan.isOwner" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="edit">
            <OsIcon name="edit" :size="13" />
            일정 정보 수정
          </button>
          <button v-if="plan.isPublic || plan.isOwner" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="copy">
            <OsIcon name="documents" :size="14" />
            내 여행에 복사
          </button>
          <button v-if="plan.isOwner" type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="remove">
            <OsIcon name="trash" :size="13" />
            일정 삭제
          </button>
        </div>
      </div>

      <div v-if="plan.isOwner" class="pm-state-controls">
        <button
          type="button"
          class="os-btn os-btn--sm"
          :disabled="busy"
          @click="patch('visibility', { isPublic: !plan.isPublic })"
        >
          <OsIcon name="lock" :size="13" />
          {{ plan.isPublic ? '일정을 비공개로' : '일정을 공개로' }}
        </button>
        <button
          v-for="status in states[plan.status]"
          :key="status"
          type="button"
          class="os-btn os-btn--sm"
          :class="status === 'CANCELLED' ? 'os-btn--danger' : ''"
          :disabled="busy"
          @click="patch('status', { status })"
        >
          {{ labels[status] }} 처리
        </button>
      </div>
    </fieldset>

    <!-- 피드백 배너 -->
    <div v-if="error" class="os-alert pm-alert" role="alert">
      <OsIcon name="info" :size="15" />
      <span class="pm-alert__text">{{ error }}</span>
      <button v-if="plan" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="run(reload)">
        서버 일정 다시 불러오기
      </button>
    </div>
    <p v-if="notice" class="os-alert os-alert--ok" role="status">
      <OsIcon name="check" :size="14" />
      <span>{{ notice }}</span>
    </p>

    <!-- 일정 생성 / 수정 속성 시트 -->
    <fieldset v-if="draft" class="os-group pm-editor-group">
      <legend>{{ plan ? '일정 정보 수정' : '새 여행 일정 만들기' }}</legend>
      <form class="pm-form" @submit.prevent="save">
        <label class="os-field pm-field-full">
          <span>일정 이름</span>
          <input v-model="draft.title" class="os-input" required maxlength="150" placeholder="예: 제주 동부 2박 3일" :readonly="busy">
        </label>

        <div class="pm-form-grid">
          <label v-if="!plan" class="os-field">
            <span>지역</span>
            <select v-model="draft.regionId" class="os-select" required :disabled="busy">
              <option :value="null" disabled>선택</option>
              <option v-for="region in regions" :key="region.regionId" :value="region.regionId">
                {{ region.regionName }}
              </option>
            </select>
          </label>
          <label class="os-field">
            <span>시작일</span>
            <input v-model="draft.startDate" class="os-input os-mono" type="date" required :readonly="busy">
          </label>
          <label class="os-field">
            <span>종료일</span>
            <input v-model="draft.endDate" class="os-input os-mono" type="date" :min="draft.startDate" required :readonly="busy">
          </label>
          <label v-if="!plan" class="os-field">
            <span>인원</span>
            <input v-model.number="draft.travelerCount" class="os-input os-mono" type="number" min="1" required :readonly="busy">
          </label>
          <label v-if="!plan" class="os-field">
            <span>이동수단</span>
            <select v-model="draft.transportType" class="os-select" :disabled="busy">
              <option v-for="(name, key) in transportOptions" :key="key" :value="key">{{ name }}</option>
            </select>
          </label>
          <label class="os-field">
            <span>예산 (원)</span>
            <input v-model.number="draft.budget" class="os-input os-mono" type="number" min="0" max="9999999999999.99" step="0.01" placeholder="미설정" :readonly="busy">
          </label>
        </div>

        <label class="os-field pm-field-full">
          <span>설명</span>
          <textarea v-model="draft.description" class="os-textarea" maxlength="16000" placeholder="일정 메모나 동선 계획을 적어 두세요." :readonly="busy" />
        </label>

        <div class="pm-actions">
          <button class="os-btn os-btn--primary" :disabled="busy">일정 저장</button>
          <button type="button" class="os-btn" :disabled="busy" @click="draft = null">취소</button>
        </div>
      </form>
    </fieldset>

    <!-- 일차별 장소 · 동선 관리 시트 -->
    <fieldset v-if="plan && plan.days.length" class="os-group pm-group">
      <legend>ITINERARY &amp; ROUTE · 일차별 장소 및 동선</legend>

      <div class="pm-day-bar">
        <label class="os-field pm-day-select">
          <span>관리할 날짜</span>
          <select v-model="dayId" class="os-select os-mono" :disabled="busy">
            <option v-for="item in plan.days" :key="item.dayId" :value="item.dayId">{{ item.travelDate }}</option>
          </select>
        </label>
        <div v-if="day" class="pm-day-summary">
          <span class="os-badge os-badge--blue os-mono">{{ day.items.length }}개 경유지</span>
        </div>
      </div>

      <template v-if="day">
        <div class="os-well pm-stops-well">
          <TransitionGroup v-if="day.items.length" name="stop-glide" tag="ol" class="pm-stops">
            <li v-for="(item, index) in day.items" :key="item.itemId" class="pm-stop-row">
              <span class="pm-stop-index os-mono">{{ String(index + 1).padStart(2, '0') }}</span>
              <span class="pm-stop-name">{{ item.attractionName }}</span>
              <span v-if="item.status === 'VISITED'" class="os-badge os-badge--green">방문 완료</span>
              <div v-if="plan.isOwner && item.status !== 'VISITED'" class="pm-stop-controls">
                <button type="button" class="os-btn os-btn--sm" :disabled="busy || !index" @click="move(index, -1)">앞으로</button>
                <button type="button" class="os-btn os-btn--sm" :disabled="busy || index === day.items.length - 1" @click="move(index, 1)">뒤로</button>
                <button type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="removeItem(item.itemId)">빼기</button>
              </div>
            </li>
          </TransitionGroup>
          <p v-else class="os-meta pm-empty-stops">이 날짜에 등록된 관광지가 없어요. 아래에서 관광지를 검색해 추가해 보세요.</p>
        </div>

        <div v-if="plan.isOwner" class="os-panel pm-add-panel">
          <span class="os-kicker">ADD STOP</span>
          <form class="pm-search-row" @submit.prevent="search">
            <div class="os-search pm-search-input">
              <OsIcon name="search" :size="14" />
              <input
                v-model="keyword"
                class="os-input"
                type="search"
                maxlength="100"
                aria-label="일정에 추가할 관광지"
                placeholder="관광지 검색"
              >
            </div>
            <button class="os-btn os-btn--sm" :disabled="busy || !keyword.trim()">검색</button>
          </form>

          <div v-if="attractions.length" class="pm-pick-row">
            <select v-model="selection" class="os-select pm-pick-select" aria-label="추가할 관광지">
              <option :value="null">선택</option>
              <option v-for="item in attractions" :key="item.attractionId" :value="item.attractionId">
                {{ item.name }} · {{ item.address }}
              </option>
            </select>
            <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="busy || !selection" @click="add">
              일정에 추가
            </button>
          </div>
        </div>

        <div class="pm-actions pm-route-actions">
          <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="showRoute">
            <OsIcon name="map" :size="13" />동선 조회
          </button>
          <button v-if="plan.isOwner" type="button" class="os-btn os-btn--sm" :disabled="busy || day.items.length < 2" @click="optimize">
            <OsIcon name="route" :size="13" />동선 최적화 제안
          </button>
        </div>

        <!-- 현재 동선 조회 카드 -->
        <div v-if="routeDetail" class="os-panel pm-route-card">
          <div class="pm-card-head">
            <span class="os-kicker">CURRENT ROUTE</span>
            <span class="os-badge os-badge--blue os-mono">
              직선거리 기준 {{ (routeDetail.totalDistanceMeters / 1000).toFixed(2) }} km
            </span>
          </div>
          <ol class="pm-route-list">
            <li v-for="(stop, idx) in routeDetail.stops" :key="stop.itemId" class="pm-route-chip">
              <span class="pm-stop-index os-mono">{{ idx + 1 }}</span>
              <span>{{ stop.name }}</span>
            </li>
          </ol>
          <TravelMap v-if="routeMapStops.length" :stops="routeMapStops" route map-label="일차 동선 지도" />
        </div>

        <!-- 동선 최적화 비교 카드 -->
        <div v-if="optimization" class="os-panel pm-opt-card">
          <div class="pm-card-head">
            <div class="pm-opt-title">
              <OsIcon name="sparkle" :size="14" />
              <span class="os-kicker">ROUTE OPTIMIZATION</span>
            </div>
            <span class="os-badge os-badge--lime os-mono">
              직선거리 {{ (optimization.savedDistanceMeters / 1000).toFixed(2) }} km 감소
            </span>
          </div>

          <div class="pm-opt-compare">
            <div class="pm-opt-row pm-opt-row--before">
              <span class="pm-opt-label">현재 순서</span>
              <p class="pm-opt-seq">{{ day.items.map(item => item.attractionName).join(' → ') }}</p>
            </div>
            <div class="pm-opt-row pm-opt-row--after">
              <span class="pm-opt-label">제안 순서</span>
              <p class="pm-opt-seq">제안 순서 · {{ optimization.optimizedOrder.map(attractionName).join(' → ') }}</p>
            </div>
          </div>

          <div class="pm-actions">
            <button
              type="button"
              class="os-btn os-btn--lime"
              :disabled="busy"
              @click="run(() => reorder(optimization.optimizedOrder, optimization.baseVersion))"
            >
              <OsIcon name="check" :size="14" />이 순서 적용
            </button>
          </div>
        </div>
      </template>
    </fieldset>
  </section>
</template>

<style scoped>
.pm-sheet {
  display: grid;
  gap: var(--os-s3);
}

.pm-create-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s3);
  padding: 10px 14px;
  flex-wrap: wrap;
}

.pm-create-bar__copy {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.pm-group {
  display: grid;
  gap: var(--os-s3);
}

.pm-prop-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s3);
  flex-wrap: wrap;
}

.pm-status-strip {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.pm-status-text {
  margin-left: 4px;
}

.pm-state-controls {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding-top: var(--os-s2);
  border-top: 1px dashed var(--os-line);
}

.pm-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.pm-alert {
  align-items: center;
  flex-wrap: wrap;
}

.pm-alert__text {
  flex: 1;
  min-width: 0;
}

.pm-editor-group {
  background: linear-gradient(180deg, rgba(255, 255, 255, .96), rgba(240, 248, 255, .94));
}

.pm-form {
  display: grid;
  gap: var(--os-s3);
}

.pm-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--os-s3);
}

.pm-field-full {
  grid-column: 1 / -1;
}

.pm-day-bar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--os-s3);
  flex-wrap: wrap;
}

.pm-day-select {
  min-width: 190px;
  flex: 0 1 240px;
}

.pm-day-summary {
  display: flex;
  align-items: center;
  gap: 6px;
}

.pm-stops-well {
  overflow: hidden;
}

.pm-stops {
  list-style: none;
  display: grid;
}

.pm-stop-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px solid var(--os-line-soft);
  flex-wrap: wrap;
}

.pm-stop-row:last-child {
  border-bottom: 0;
}

.pm-stop-row:hover {
  background: var(--os-sky-25);
}

.pm-stop-index {
  display: inline-grid;
  place-items: center;
  min-width: 24px;
  height: 22px;
  padding: 0 5px;
  border: 1px solid var(--os-sky-300);
  border-radius: var(--os-radius-xs);
  background: var(--os-sky-100);
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
  font-weight: 700;
  flex: none;
}

.pm-stop-name {
  flex: 1;
  min-width: 120px;
  font-weight: 600;
  font-size: var(--os-text-sm);
}

.pm-stop-controls {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.pm-empty-stops {
  padding: 14px 12px;
  text-align: center;
}

.pm-add-panel {
  display: grid;
  gap: 8px;
  padding: 10px 12px;
  background: var(--os-sky-25);
}

.pm-search-row,
.pm-pick-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.pm-search-input,
.pm-pick-select {
  flex: 1 1 200px;
  min-width: 0;
}

.pm-route-actions {
  padding-top: 2px;
}

.pm-route-card,
.pm-opt-card {
  display: grid;
  gap: 10px;
  padding: 12px 14px;
}

.pm-opt-card {
  border-color: var(--os-lime-border);
  background: linear-gradient(180deg, rgba(252, 255, 232, .92) 0%, rgba(242, 251, 255, .96) 100%);
}

.pm-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.pm-opt-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--os-blue-700);
}

.pm-route-list {
  list-style: none;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pm-route-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px 4px 5px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  font-size: var(--os-text-sm);
}

.pm-opt-compare {
  display: grid;
  gap: 6px;
}

.pm-opt-row {
  display: grid;
  gap: 3px;
  padding: 8px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
}

.pm-opt-row--before {
  background: var(--os-sky-25);
  color: var(--os-ink-2);
}

.pm-opt-row--after {
  border-color: var(--os-lime-border);
  background: var(--os-white);
  box-shadow: inset 3px 0 0 var(--os-lime-border);
}

.pm-opt-label {
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink-3);
}

.pm-opt-seq {
  font-size: var(--os-text-sm);
  font-weight: 600;
  word-break: keep-all;
}

.stop-glide-move {
  transition: transform 380ms cubic-bezier(0.22, 1, 0.36, 1) !important;
}

.stop-glide-enter-active,
.stop-glide-leave-active {
  transition: opacity 240ms ease, transform 320ms cubic-bezier(0.22, 1, 0.36, 1);
}

.stop-glide-enter-from,
.stop-glide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

@media (max-width: 560px) {
  .pm-form-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .pm-day-select {
    flex: 1 1 100%;
  }

  .pm-stop-controls {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
