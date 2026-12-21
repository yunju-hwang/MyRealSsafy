<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { useAuth } from '../stores/auth'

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
  const ids = day.value.items.map(item => item.itemId)
  const target = index + delta
  if (target < 0 || target >= ids.length) return
  const [item] = ids.splice(index, 1)
  ids.splice(target, 0, item)
  return run(() => reorder(ids))
}

function showRoute() {
  return run(async () => { routeDetail.value = await auth.request(`${path.value}/route?dayId=${dayId.value}`) })
}

function optimize() {
  return run(async () => {
    optimization.value = await auth.request(path.value + '/route-optimization', { method: 'POST',
      body: { dayId: dayId.value, expectedVersion: props.plan.version } })
  })
}

const attractionName = id => day.value?.items.find(item => item.itemId === id)?.attractionName || '#' + id
</script>

<template>
  <section class="stack" :aria-label="plan ? '저장 일정 관리' : '여행 일정 만들기'">
    <div class="actions">
      <button v-if="!plan || plan.isOwner" type="button" class="secondary" :disabled="busy" @click="edit">{{ plan ? '일정 정보 수정' : '직접 일정 만들기' }}</button>
      <button v-if="plan && (plan.isPublic || plan.isOwner)" type="button" class="secondary" :disabled="busy" @click="copy">내 여행에 복사</button>
      <button v-if="plan?.isOwner" type="button" class="secondary" :disabled="busy" @click="remove">일정 삭제</button>
    </div>
    <p v-if="error" role="alert">{{ error }} <button v-if="plan" type="button" :disabled="busy" @click="run(reload)">서버 일정 다시 불러오기</button></p>
    <p v-if="notice" role="status">{{ notice }}</p>
    <form v-if="draft" class="panel stack" @submit.prevent="save">
      <label class="field">일정 이름<input v-model="draft.title" required maxlength="150" :readonly="busy"></label>
      <label v-if="!plan" class="field">지역<select v-model="draft.regionId" required :disabled="busy">
        <option :value="null" disabled>선택</option><option v-for="region in regions" :key="region.regionId" :value="region.regionId">{{ region.regionName }}</option></select></label>
      <label class="field">시작일<input v-model="draft.startDate" type="date" required :readonly="busy"></label>
      <label class="field">종료일<input v-model="draft.endDate" type="date" :min="draft.startDate" required :readonly="busy"></label>
      <label v-if="!plan" class="field">인원<input v-model.number="draft.travelerCount" type="number" min="1" required :readonly="busy"></label>
      <label v-if="!plan" class="field">이동수단<select v-model="draft.transportType" :disabled="busy"><option v-for="(name, key) in transportOptions" :key="key" :value="key">{{ name }}</option></select></label>
      <label class="field">예산<input v-model.number="draft.budget" type="number" min="0" max="9999999999999.99" step="0.01" :readonly="busy"></label>
      <label class="field">설명<textarea v-model="draft.description" maxlength="16000" :readonly="busy"></textarea></label>
      <div class="actions"><button class="primary" :disabled="busy">일정 저장</button><button type="button" :disabled="busy" @click="draft = null">취소</button></div>
    </form>
    <template v-if="plan">
      <p>일정 상태 · {{ labels[plan.status] }} · {{ plan.isPublic ? '공개' : '나만 보기' }}</p>
      <div v-if="plan.isOwner" class="actions">
        <button type="button" class="secondary" :disabled="busy" @click="patch('visibility', { isPublic: !plan.isPublic })">{{ plan.isPublic ? '일정을 비공개로' : '일정을 공개로' }}</button>
        <button v-for="status in states[plan.status]" :key="status" type="button" class="secondary" :disabled="busy" @click="patch('status', { status })">{{ labels[status] }} 처리</button>
      </div>
      <label v-if="plan.days.length" class="field">관리할 날짜<select v-model="dayId" :disabled="busy">
        <option v-for="item in plan.days" :key="item.dayId" :value="item.dayId">{{ item.travelDate }}</option></select></label>
      <template v-if="day">
        <ol>
          <li v-for="(item, index) in day.items" :key="item.itemId">
            <span>{{ item.attractionName }} </span>
            <template v-if="plan.isOwner && item.status !== 'VISITED'">
              <button type="button" :disabled="busy || !index" @click="move(index, -1)">앞으로</button>
              <button type="button" :disabled="busy || index === day.items.length - 1" @click="move(index, 1)">뒤로</button>
              <button type="button" :disabled="busy" @click="removeItem(item.itemId)">빼기</button>
            </template>
          </li>
        </ol>
        <template v-if="plan.isOwner">
          <form class="actions" @submit.prevent="search">
            <input v-model="keyword" type="search" maxlength="100" aria-label="일정에 추가할 관광지" placeholder="관광지 검색">
            <button class="secondary" :disabled="busy || !keyword.trim()">검색</button>
          </form>
          <div v-if="attractions.length" class="actions">
            <select v-model="selection" aria-label="추가할 관광지"><option :value="null">선택</option>
              <option v-for="item in attractions" :key="item.attractionId" :value="item.attractionId">{{ item.name }} · {{ item.address }}</option></select>
            <button type="button" class="secondary" :disabled="busy || !selection" @click="add">일정에 추가</button>
          </div>
        </template>
        <div class="actions">
          <button type="button" class="secondary" :disabled="busy" @click="showRoute">동선 조회</button>
          <button v-if="plan.isOwner" type="button" class="secondary" :disabled="busy || day.items.length < 2" @click="optimize">동선 최적화 제안</button>
        </div>
        <div v-if="routeDetail" class="panel stack">
          <p>직선거리 기준 {{ (routeDetail.totalDistanceMeters / 1000).toFixed(2) }} km</p>
          <ol><li v-for="stop in routeDetail.stops" :key="stop.itemId">{{ stop.name }}</li></ol>
        </div>
        <div v-if="optimization" class="panel stack">
          <p>제안 순서 · {{ optimization.optimizedOrder.map(attractionName).join(' → ') }}</p>
          <p>직선거리 {{ (optimization.savedDistanceMeters / 1000).toFixed(2) }} km 감소</p>
          <button type="button" class="primary" :disabled="busy" @click="run(() => reorder(optimization.optimizedOrder, optimization.baseVersion))">이 순서 적용</button>
        </div>
      </template>
    </template>
  </section>
</template>
