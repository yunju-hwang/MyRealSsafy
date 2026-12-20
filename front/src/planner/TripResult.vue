<script setup>
import { computed, ref, watch } from 'vue'
import { plusDays } from './data'
import { api } from '../api'
import { candidatesFor, durationLabel, money, optimizeStops, transferMinutes } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import TravelMap from '../TravelMap.vue'
import { places } from '../demoPlaces'

const props = defineProps({
  trip: { type: Object, required: true }, profile: { type: Object, required: true },
  saved: Boolean, savedId: String, cover: String,
  proposal: Object, approvedPlanId: Number, approving: Boolean,
})
const itinerary = defineModel({ type: Array, required: true })
const emit = defineEmits(['edit', 'regenerate', 'save'])
const dayIndex = ref(0)
const selectedStop = ref('')
const dragging = ref(null)
const adding = ref(false)
const notice = ref('')
const days = computed(() => props.proposal
  ? props.proposal.proposedPlan.days.map(day => ({
    date: day.travelDate,
    stops: day.items.map(item => ({ id: String(item.attractionId), name: item.name, kind: '관광' })),
  }))
  : itinerary.value)
const active = computed(() => days.value[dayIndex.value] || { stops: [] })
const serverStops = ref([])
const mapStatus = ref('')
watch([() => props.proposal, active], async ([proposal, day], _, onCleanup) => {
  serverStops.value = []
  mapStatus.value = ''
  if (!proposal || !day.stops.length) return
  let current = true
  onCleanup(() => { current = false })
  mapStatus.value = '관광지 위치를 불러오는 중이에요.'
  const results = await Promise.allSettled(day.stops.map(stop => api('/attractions/' + stop.id)))
  if (!current) return
  const placesWithCoords = results.flatMap(result =>
    result.status === 'fulfilled' && Number.isFinite(result.value?.latitude) && Number.isFinite(result.value?.longitude)
      ? [result.value] : [])
  mapStatus.value = placesWithCoords.length === day.stops.length ? '' : '일부 관광지의 위치를 불러올 수 없어요.'
  if (!placesWithCoords.length) return
  const latitudes = placesWithCoords.map(place => place.latitude)
  const longitudes = placesWithCoords.map(place => place.longitude)
  const north = Math.max(...latitudes)
  const west = Math.min(...longitudes)
  const height = north - Math.min(...latitudes)
  const width = Math.max(...longitudes) - west
  serverStops.value = placesWithCoords.map(place => ({
    id: String(place.attractionId), name: place.name, description: place.address,
    x: width ? 12 + (place.longitude - west) / width * 76 : 50,
    y: height ? 15 + (north - place.latitude) / height * 70 : 50,
  }))
}, { immediate: true })
const mapStops = computed(() => props.proposal ? serverStops.value : active.value.stops.map(stop => ({
  ...stop, photoId: places.find(place => place.name === stop.name)?.id,
})))
const isSaved = computed(() => props.proposal ? Boolean(props.approvedPlanId) : props.saved)
const pool = computed(() => candidatesFor(props.trip.region))
const available = computed(() => pool.value.filter(stop => !active.value.stops.some(item => item.id === stop.id)))
const indoor = computed(() => available.value.find(stop => stop.kind === '실내'))
const total = computed(() => itinerary.value.flatMap(day => day.stops).reduce((sum, stop) => sum + stop.cost, 0) * props.trip.people)
const transfer = computed(() => active.value.stops.slice(1).reduce((total, stop, index) => total + transferMinutes(active.value.stops[index], stop, props.trip.transport), 0))
const symbols = { 관광: '🏯', 미식: '🍜', 사진: '📷', 실내: '🏛️', 휴식: '🌿', 체험: '🥾' }
const recommendation = { 관광: '지역의 대표 풍경과 이야기를 한 번에 둘러볼 수 있어요.', 미식: '현지 먹거리를 일정 속에 자연스럽게 넣을 수 있어요.', 사진: '여행의 분위기를 사진으로 남기기 좋은 곳이에요.', 실내: '비가 와도 실내에서 여행을 이어갈 수 있어요.', 휴식: '일정 사이에 여유를 갖기 좋아요.', 체험: '가볍게 움직이며 지역을 체험할 수 있어요.' }

watch(() => days.value.length, length => { dayIndex.value = Math.max(0, Math.min(dayIndex.value, length - 1)) })
watch(mapStops, stops => {
  if (!stops.some(stop => stop.id === selectedStop.value)) selectedStop.value = stops[0]?.id ?? ''
}, { immediate: true })
function dayLabel(index) {
  return props.trip.start ? plusDays(props.trip.start, index) : (index + 1) + '일차'
}
function selectDay(index) {
  dayIndex.value = index
  adding.value = false
  notice.value = ''
}
function move(from, to) {
  if (props.proposal || !Number.isInteger(from) || from === to || to < 0 || to >= active.value.stops.length) return
  const [stop] = active.value.stops.splice(from, 1)
  active.value.stops.splice(to, 0, stop)
  dragging.value = null
}
function replace(index) {
  const current = active.value.stops[index]
  const next = available.value.find(item => item.kind === current.kind) || available.value[0]
  if (!next) { notice.value = '이 일차에 추가할 다른 예시 관광지가 없습니다.'; return }
  active.value.stops.splice(index, 1, next)
  notice.value = next.name + '(으)로 바꿨어요.'
}
function applyRain() {
  if (!indoor.value) return
  const index = active.value.stops.findIndex(stop => stop.kind !== '실내')
  if (index < 0) active.value.stops.push(indoor.value)
  else active.value.stops.splice(index, 1, indoor.value)
  notice.value = '실내 중심 대체 일정을 반영했어요.'
}
function reasonFor(stop) {
  const matched = {
    관광: ['역사·문화', '랜드마크 수집', '관광'],
    미식: ['먹방', '음식'],
    사진: ['인생샷', '사진'],
    실내: ['전시·박물관', '역사·문화'],
    휴식: ['힐링', '휴식', '숲', '바다'],
    체험: ['모험', '체험', '액티비티', '자연 탐방'],
  }[stop.kind]?.find(tag => props.profile.tags.includes(tag))
  return matched ? '선택한 ‘' + matched + '’ 취향에 어울려요. ' + recommendation[stop.kind] : recommendation[stop.kind]
}

</script>

<template>
  <section class="tp-result-cover console-result-cover">
    <img v-if="cover" :src="cover" alt="">
    <div class="tp-block">
      <h1>{{ proposal?.proposedPlan.title || trip.region + '에서 보내는 ' + durationLabel(trip.days) }}</h1>
      <p>{{ profile.name }} · {{ trip.people }}명 · {{ trip.transport }}</p>
      <p v-if="!proposal && trip.startTime && trip.endTime">출발 <time>{{ trip.startTime }}</time> · 여행 종료 <time>{{ trip.endTime }}</time></p>
      <p v-if="trip.tags.length">{{ trip.tags.join(' · ') }}</p>
      <p v-if="proposal?.reason">{{ proposal.reason }}</p>
      <p v-if="trip.notes">기타 요청 · {{ trip.notes }}<template v-if="!proposal"> (시연 일정에 자동 반영되지 않습니다)</template></p>
      <div class="tp-row">
        <button class="tp-button tp-outline" :disabled="approving" @click="emit('edit')">여행 조건 수정</button>
        <button class="tp-button tp-outline" :disabled="approving" @click="emit('regenerate')">전체 일정 재생성</button>
      </div>
    </div>
    <div class="tp-result-save-dock">
      <button v-if="!isSaved" class="tp-button tp-primary tp-save-cta" :disabled="approving" @click="emit('save')">{{ approving ? '저장 중' : '내 여행에 담기' }}</button>
      <RouterLink v-else class="tp-button tp-primary tp-save-cta" :to="{ path: '/trips', query: approvedPlanId ? { planId: approvedPlanId } : savedId ? { trip: savedId } : { recent: '1' } }">내 여행에서 보기 →</RouterLink>
      <small class="tp-save-dock-hint">{{ isSaved ? '내 여행에 저장됐어요' : '클릭해 내 여행에 저장' }}</small>
    </div>
  </section>
  <div class="tp-result-layout">
    <div class="tp-days mission-day-commands" aria-label="여행 일차"><button v-for="(_, index) in days" :key="index" class="tp-chip" :aria-pressed="dayIndex === index" @click="selectDay(index)">DAY {{ index + 1 }}</button></div>
    <section class="tp-panel tp-block">
      <div class="tp-between tp-wrap"><h2>DAY {{ dayIndex + 1 }} · 여행 타임라인</h2><button v-if="!proposal" class="tp-button tp-outline" @click="active.stops = optimizeStops(active.stops); notice = '개략 좌표 기준으로 방문 순서를 정리했어요.'">이동 동선 최적화</button></div>
      <p v-if="!proposal" class="tp-muted">순서를 드래그하거나 위·아래 버튼으로 바꿀 수 있어요.</p>
      <p v-if="!proposal && dayIndex === 0 && trip.startTime" class="tp-transfer">출발 · <time>{{ trip.startTime }}</time></p>
      <div v-for="(stop, index) in active.stops" :key="stop.id" class="tp-stop-group" @dragover.prevent @drop.prevent="move(dragging, index)">
        <p v-if="index && !proposal" class="tp-transfer">↓ {{ trip.transport }} · 예상 {{ transferMinutes(active.stops[index - 1], stop, trip.transport) }}분</p>
        <article class="tp-stop">
          <button v-if="!proposal" class="tp-icon tp-drag" type="button" draggable="true" :aria-label="stop.name + ' 순서 드래그'" @dragstart="dragging = index; $event.dataTransfer.setData('text/plain', String(index))" @dragend="dragging = null">⠿</button>
          <ChoiceArt :symbol="symbols[stop.kind]" :tone="index"/>
          <div v-if="proposal" class="tp-stop-copy"><small>{{ active.date }} · 방문 순서 {{ index + 1 }}</small><h3>{{ stop.name }}</h3></div>
          <div v-else class="tp-stop-copy"><small>{{ stop.kind }} · 체류 {{ stop.minutes }}분 · 1인 {{ money(stop.cost) }}</small><h3>{{ stop.name }}</h3><p>{{ stop.description }}</p><p><strong>추천 이유</strong> · {{ reasonFor(stop) }}</p><p v-if="stop.realIndex !== undefined">획득 후보 랜드마크 · {{ stop.name }}</p></div>
          <div v-if="!proposal" class="tp-stop-actions"><button class="tp-icon" :aria-label="stop.name + ' 위로'" :disabled="index === 0" @click="move(index, index - 1)">↑</button><button class="tp-icon" :aria-label="stop.name + ' 아래로'" :disabled="index === active.stops.length - 1" @click="move(index, index + 1)">↓</button><button class="tp-chip" @click="replace(index)">재추천</button><button class="tp-chip" :aria-label="stop.name + ' 삭제'" @click="active.stops.splice(index, 1)">삭제</button></div>
        </article>
      </div>
      <p v-if="!active.stops.length">이 일차에 관광지가 없습니다.</p>
      <p v-if="!proposal && dayIndex === days.length - 1 && trip.endTime" class="tp-transfer">여행 종료 · <time>{{ trip.endTime }}</time></p>
      <button v-if="!proposal" class="tp-button tp-outline" :aria-expanded="adding" @click="adding = !adding">{{ adding ? '관광지 목록 닫기' : '+ 관광지 추가' }}</button>
      <div v-if="!proposal && adding" class="tp-row"><button v-for="stop in available" :key="stop.id" class="tp-chip" @click="active.stops.push(stop)">{{ stop.name }}</button><p v-if="!available.length">추가할 관광지가 없습니다.</p></div>
      <p v-if="notice" role="status">{{ notice }}</p>
    </section>
    <div class="tp-block tp-result-map-column">
      <section class="tp-panel tp-block">
        <h2>여행 경로</h2><p>{{ active.date || dayLabel(dayIndex) }}<template v-if="!proposal"> · 이동 약 {{ transfer }}분</template></p>
        <p v-if="mapStatus" role="status">{{ mapStatus }}</p>
        <TravelMap v-model="selectedStop" :stops="mapStops" :map-label="proposal ? '관광지 위치 개략도' : undefined" route/>
      </section>
      <section v-if="proposal && trip.budget != null" class="tp-panel tp-block"><h2>설정한 여행 예산</h2><strong class="tp-amount">{{ money(trip.budget) }}</strong></section>
      <section v-if="!proposal" class="tp-panel tp-block"><h2>예상 관광 비용</h2><strong class="tp-amount">{{ money(total) }}</strong><p>{{ trip.people }}명 기준 · 예시 관광 예산입니다. 숙박·교통비는 포함되지 않습니다.</p><p v-if="trip.budget !== null && total > trip.budget" class="tp-error">예상 관광 비용이 선택한 전체 예산을 초과합니다.</p></section>
      <section v-if="!proposal" class="tp-panel tp-block">
        <h2>날씨와 대체 일정</h2><p>{{ dayLabel(dayIndex) }} · 예시 날씨 {{ active.rain ? '비' : '맑음' }}</p>
        <template v-if="active.rain && indoor"><p>실내 대안 · {{ indoor.name }}</p><button class="tp-button tp-outline" @click="applyRain">날씨 대체 일정 적용</button></template>
        <p v-else-if="active.rain">추가로 적용할 실내 관광지가 없습니다.</p>
      </section>
    </div>
  </div>
  <div class="tp-panel tp-between tp-wrap tp-save"><div><strong v-if="isSaved" role="status">{{ proposal ? '내 여행에 서버 일정으로 저장했어요.' : '이 브라우저의 나의 여행 일정에 저장했어요.' }}</strong><p>여행지에서 방문을 인증하면 랜드마크를 수집할 수 있어요.</p></div><RouterLink class="tp-button tp-outline" to="/island">랜드마크 보기</RouterLink></div>
</template>
