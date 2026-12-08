<script setup>
import { computed, nextTick, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { places } from './demoPlaces'
import { dateKey, plusDays } from './planner/data'
import { copy, durationLabel } from './planner/itinerary'
import { commitTrips, savedTrips } from './planner/storage'
import ChoiceArt from './planner/ChoiceArt.vue'
import './journeys.css'

const today = dateKey(new Date())
const formatShortDate = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' })
const filter = ref('all')
const expanded = ref(null)
const editingIndex = ref(null)
const draft = ref(null)
const saved = ref('')
const saveError = ref('')
const keyword = ref('')
const region = ref('')
const category = ref('')
const selected = ref(null)
const recommended = ref(false)
const activeDay = ref(0)
const editorFeedback = ref('')
const heading = ref(null)
const titleField = ref(null)
const pendingDelete = ref(null)
const pendingDayDelete = ref(null)
const scheduleFeedback = ref('')
const symbols = ['🌋', '🏯', '🌊', '🏘️']

const entries = computed(() => savedTrips.map((trip, index) => {
  const end = trip.start ? plusDays(trip.start, trip.days.length - 1) : ''
  const status = !trip.start ? 'undated' : end < today ? 'complete' : 'upcoming'
  return { trip, index, end, status }
}))
const upcoming = computed(() => entries.value.filter(entry => entry.status === 'upcoming').sort((a, b) => a.trip.start.localeCompare(b.trip.start)))
const complete = computed(() => entries.value.filter(entry => entry.status === 'complete').sort((a, b) => b.end.localeCompare(a.end)))
const undated = computed(() => entries.value.filter(entry => entry.status === 'undated'))
const filters = computed(() => [
  ['all', '전체', entries.value.length],
  ['upcoming', '여행 예정', upcoming.value.length],
  ['undated', '날짜 미정', undated.value.length],
  ['complete', '여행 완료', complete.value.length],
])
const visible = computed(() => {
  if (filter.value === 'upcoming') return upcoming.value
  if (filter.value === 'complete') return complete.value
  if (filter.value === 'undated') return undated.value
  return [...upcoming.value, ...undated.value, ...complete.value]
})
const regions = [...new Set(places.map(place => place.region))]
const categories = [...new Set(places.map(place => place.type))]
const matchingPlaces = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  return places.filter(place =>
    (!region.value || place.region === region.value) &&
    (!category.value || place.type === category.value) &&
    (place.name + ' ' + place.region).toLowerCase().includes(query),
  )
})
const draftChanged = computed(() => draft.value && JSON.stringify(draft.value) !== JSON.stringify(savedTrips[editingIndex.value]))
const canLeave = () => !draftChanged.value || window.confirm('저장하지 않은 변경사항을 버리고 돌아갈까요?')
const unregisterGuard = useRouter()?.beforeEach((to, from) =>
  from.path !== '/trips' || to.path === from.path || canLeave(),
)
onUnmounted(() => unregisterGuard?.())

function moveToHeading() {
  nextTick(() => {
    heading.value?.focus({ preventScroll: true })
    heading.value?.scrollIntoView?.({ block: 'start' })
  })
}
function shortDate(date) {
  return formatShortDate.format(new Date(date + 'T12:00:00'))
}
function dateRange(trip) {
  if (!trip.start) return '날짜 미정'
  return trip.days.length > 1 ? trip.start + ' ~ ' + plusDays(trip.start, trip.days.length - 1) : trip.start
}
function dayLabel(trip, index) {
  return 'DAY ' + String(index + 1).padStart(2, '0') + (trip.start ? ' · ' + shortDate(plusDays(trip.start, index)) : '')
}
function statusLabel(entry) {
  if (entry.status === 'undated') return '날짜 미정'
  if (entry.status === 'complete') return '여행 완료'
  const days = Math.round((Date.parse(entry.trip.start) - Date.parse(today)) / 86400000)
  if (days < 0) return '여행 중'
  return days === 0 ? 'D-Day' : 'D-' + days
}
function countStops(trip) {
  return trip.days.reduce((total, day) => total + day.length, 0)
}

function edit(entry) {
  draft.value = copy(entry.trip)
  editingIndex.value = entry.index
  selected.value = null
  keyword.value = ''
  region.value = ''
  category.value = ''
  recommended.value = false
  activeDay.value = 0
  pendingDelete.value = null
  pendingDayDelete.value = null
  scheduleFeedback.value = ''
  editorFeedback.value = ''
  saved.value = ''
  saveError.value = ''
  moveToHeading()
}
function leaveEdit() {
  if (!canLeave()) return
  saveError.value = ''
  draft.value = null
  moveToHeading()
}
function saveTrip() {
  const title = draft.value.title.trim()
  if (!title) {
    titleField.value?.reportValidity()
    titleField.value?.focus()
    return
  }
  const next = [...savedTrips]
  next[editingIndex.value] = { ...copy(draft.value), title }
  if (!commitTrips(next)) {
    saveError.value = '브라우저 저장 공간을 사용할 수 없습니다. 편집 내용은 이 화면에 남아 있습니다.'
    return
  }
  saveError.value = ''
  expanded.value = editingIndex.value
  draft.value = null
  saved.value = '이 브라우저에 일정을 저장했어요.'
  moveToHeading()
}
function removeTrip() {
  if (pendingDelete.value === null) return
  if (!commitTrips(savedTrips.filter((_, index) => index !== pendingDelete.value))) {
    saveError.value = '브라우저 저장 공간을 사용할 수 없어 일정을 삭제하지 못했습니다.'
    return
  }
  saveError.value = ''
  pendingDelete.value = null
  expanded.value = null
  saved.value = '일정을 삭제했어요.'
}
function jumpTo(id) {
  nextTick(() => {
    const section = document.getElementById(id)
    section?.focus({ preventScroll: true })
    section?.scrollIntoView?.({ block: 'start' })
  })
}
function selectPlace(place) {
  selected.value = place
  editorFeedback.value = ''
  if (window.matchMedia?.('(max-width: 600px)').matches) jumpTo('journey-place-detail')
}
function suggest() {
  const options = places.filter(place => !draft.value.days[activeDay.value].includes(place.name))
  const choice = options.find(place => place.region === draft.value.region) ?? options[0]
  recommended.value = true
  if (choice) selectPlace(choice)
  else selected.value = null
}
function addPlace(place) {
  const stops = draft.value.days[activeDay.value]
  if (stops.includes(place.name)) return
  stops.push(place.name)
  editorFeedback.value = place.name + '을(를) ' + (activeDay.value + 1) + '일차에 추가했어요.'
}
function removePlace(day, index) {
  const [name] = draft.value.days[day].splice(index, 1)
  editorFeedback.value = ''
  scheduleFeedback.value = name + '을(를) ' + (day + 1) + '일차에서 삭제했어요.'
}
function requestDayRemoval(index) {
  if (draft.value.days[index].length) pendingDayDelete.value = index
  else removeDay(index)
}
function removeDay(index) {
  const days = draft.value.days
  if (days.length <= 1) return
  days.splice(index, 1)
  if (activeDay.value > index) activeDay.value--
  else if (activeDay.value === index) activeDay.value = Math.min(index, days.length - 1)
  pendingDayDelete.value = null
  editorFeedback.value = ''
  scheduleFeedback.value = (index + 1) + '일차를 삭제했어요. 이후 일정의 날짜가 하루씩 앞당겨집니다.'
  jumpTo('journey-editor-schedule')
}
function reorder(day, index, direction) {
  const stops = draft.value.days[day]
  const next = index + direction
  if (next < 0 || next >= stops.length) return
  const [stop] = stops.splice(index, 1)
  stops.splice(next, 0, stop)
}
function transfer(day, index, event) {
  const target = Number(event.target.value)
  const stops = draft.value.days[target]
  if (!stops.includes(draft.value.days[day][index])) {
    const [name] = draft.value.days[day].splice(index, 1)
    stops.push(name)
    activeDay.value = target
  }
  event.target.value = ''
}
</script>

<template>
  <div class="journeys-view">
    <p v-if="saveError" class="notice error" role="alert">{{ saveError }}</p>
    <template v-if="!draft">
      <div class="remaining-cover journeys-heading">
        <div><h1 ref="heading" tabindex="-1">나의 여행 일정.</h1><p>다음 여행과 지난 일정을 한눈에 확인하세요.</p></div>
        <RouterLink class="primary" to="/planner">+ 새 일정 만들기</RouterLink>
      </div>
      <p v-if="saved" class="notice" role="status">{{ saved }}</p>
      <div class="journeys-tabs" aria-label="여행 일정 필터">
        <button v-for="[key, label, count] in filters" :key="key" :aria-pressed="filter === key" @click="filter = key; expanded = null; pendingDelete = null; saveError = ''">{{ label }} <span class="journeys-filter-count">{{ count }}</span></button>
      </div>
      <p v-if="!visible.length" class="journeys-card journeys-empty">{{ entries.length ? '해당하는 여행 일정이 없습니다.' : '저장한 여행 일정이 없습니다.' }}</p>
      <article v-for="entry in visible" :key="entry.trip.plannerId ?? entry.index" class="journeys-card">
        <div class="journeys-row">
          <div class="journeys-card-info">
            <span v-if="entry.trip.start" class="journeys-date" aria-hidden="true"><small>{{ Number(entry.trip.start.slice(5, 7)) }}월</small><strong>{{ entry.trip.start.slice(-2) }}</strong></span>
            <div class="journeys-name"><h2>{{ entry.trip.title }}</h2><span>{{ entry.trip.region || '지역 미정' }} · {{ durationLabel(entry.trip.days.length) }} · 관광지 {{ countStops(entry.trip) }}곳</span><span v-if="entry.trip.start">{{ dateRange(entry.trip) }}</span></div>
            <span class="journeys-status">{{ statusLabel(entry) }}</span>
          </div>
          <div class="journeys-card-actions">
            <button type="button" class="journeys-preview-toggle" :aria-expanded="expanded === entry.index" :aria-controls="'journey-days-' + entry.index" @click="expanded = expanded === entry.index ? null : entry.index">{{ expanded === entry.index ? '일정 접기' : '일정 보기' }} <span aria-hidden="true">{{ expanded === entry.index ? '⌃' : '⌄' }}</span></button>
            <button type="button" class="secondary" @click="edit(entry)">일정 편집</button>
            <details class="journeys-more"><summary :aria-label="entry.trip.title + ' 더보기'">⋯</summary><button type="button" class="secondary" @click="$event.currentTarget.closest('details').open = false; pendingDelete = entry.index">일정 삭제</button></details>
          </div>
        </div>
        <div v-show="expanded === entry.index" :id="'journey-days-' + entry.index" class="journeys-preview">
          <div v-for="(day, index) in entry.trip.days" :key="index">
            <strong>{{ dayLabel(entry.trip, index) }}</strong>
            <p v-if="!day.length">등록된 관광지가 없어요.</p>
            <div v-else class="journeys-stops"><span v-for="(name, item) in day" :key="item">{{ name }}</span></div>
          </div>
        </div>
      </article>
      <div v-if="pendingDelete !== null" class="journeys-card journeys-confirm" role="alert">
        <p>‘{{ savedTrips[pendingDelete]?.title }}’ 일정을 삭제할까요?</p><div class="actions"><button class="secondary" @click="pendingDelete = null">취소</button><button class="primary" @click="removeTrip">일정 삭제 확인</button></div>
      </div>
    </template>

    <template v-else>
      <div class="remaining-cover journeys-heading">
        <div><span class="journeys-kicker">맞춤 일정 편집</span><h1 ref="heading" tabindex="-1">{{ draft.title || '나의 여행 일정' }}</h1><p>{{ draft.region || '지역 미정' }} · {{ dateRange(draft) }} · {{ draft.days.length }}일</p></div>
        <div class="actions"><button class="secondary" @click="leaveEdit">← 이전 화면</button><button class="secondary" @click="suggest">예시 일정 추천받기</button><button class="primary" type="submit" form="journeys-edit">일정 저장</button></div>
      </div>
      <div class="journeys-editor-tools">
        <span>관광지를 추가하거나 일차별 일정에서 삭제하고 순서를 바꿀 수 있어요.</span>
        <button type="button" class="secondary" @click="jumpTo('journey-editor-schedule')">일차별 일정으로 이동 ↓</button>
      </div>
      <form id="journeys-edit" class="journeys-editor" @submit.prevent="saveTrip">
        <section class="journeys-column">
          <h2>관광지 탐색</h2>
          <label class="field">검색<input v-model="keyword" type="search" placeholder="관광지 또는 지역 검색"></label>
          <div class="journeys-selectors"><label class="field">지역<select v-model="region"><option value="">전체</option><option v-for="value in regions" :key="value">{{ value }}</option></select></label><label class="field">카테고리<select v-model="category"><option value="">전체</option><option v-for="value in categories" :key="value">{{ value }}</option></select></label></div>
          <p v-if="!matchingPlaces.length">검색 조건에 맞는 관광지가 없어요.</p>
          <button v-for="place in matchingPlaces" :key="place.id" type="button" class="journeys-place" :aria-pressed="selected?.id === place.id" @click="recommended = false; selectPlace(place)">
            <ChoiceArt :symbol="symbols[places.indexOf(place)]" :tone="places.indexOf(place)"/>
            <span><strong>{{ place.name }}</strong><small>{{ place.region }} · {{ place.type }}</small><small v-if="draft.days.some(day => day.includes(place.name))" class="journeys-kicker">DAY {{ draft.days.flatMap((day, index) => day.includes(place.name) ? [String(index + 1).padStart(2, '0')] : []).join(', ') }} 추가됨</small></span>
          </button>
        </section>
        <section class="journeys-column">
          <h2 id="journey-place-detail" tabindex="-1">관광지 상세</h2>
          <div v-if="selected" class="journeys-detail">
            <ChoiceArt :symbol="symbols[places.indexOf(selected)]" :tone="places.indexOf(selected)"/>
            <span class="journeys-kicker">{{ selected.region }} · {{ selected.type }}</span><h3>{{ selected.name }}</h3><p>{{ selected.description }}</p>
            <p v-if="recommended" role="status">현재 선택한 날짜에 담을 수 있는 예시 추천입니다.</p>
            <label class="field">추가할 날짜<select v-model="activeDay"><option v-for="(_, index) in draft.days" :key="index" :value="index">{{ dayLabel(draft, index) }}</option></select></label>
            <button type="button" class="primary" :disabled="draft.days[activeDay].includes(selected.name)" @click="addPlace(selected)">{{ draft.days[activeDay].includes(selected.name) ? '이 날짜에 추가됨' : '선택한 날짜에 추가' }}</button>
            <p v-if="editorFeedback" role="status">{{ editorFeedback }}</p>
          </div>
          <div v-else class="journeys-placeholder"><p>{{ recommended ? '이 날짜에 추천할 예시 관광지가 더 없어요.' : '목록에서 관광지를 선택해 주세요.' }}</p></div>
        </section>
        <section class="journeys-column journeys-schedule">
          <h2 id="journey-editor-schedule" tabindex="-1">일차별 일정</h2>
          <label class="field">여행 이름<input ref="titleField" v-model="draft.title" required maxlength="100"></label>
          <p>{{ dateRange(draft) }} · {{ draft.days.length }}일 · 관광지 {{ countStops(draft) }}곳</p>
          <p v-if="scheduleFeedback" role="status">{{ scheduleFeedback }}</p>
          <section v-for="(day, index) in draft.days" :key="index" class="journeys-day" :class="{ 'is-active': activeDay === index }">
            <div class="journeys-day-tools"><button type="button" class="journeys-day-heading" :aria-pressed="activeDay === index" @click="activeDay = index"><strong>{{ dayLabel(draft, index) }}</strong><span>{{ day.length }}곳</span></button>
            <button v-if="draft.days.length > 1" type="button" class="journeys-remove" :aria-label="(index + 1) + '일차 삭제'" :disabled="pendingDayDelete !== null" @click="requestDayRemoval(index)">일차 삭제</button></div>
            <div v-if="pendingDayDelete === index" class="journeys-confirm">
              <p>이 일차와 관광지 {{ day.length }}곳을 삭제할까요? 이후 일정이 하루씩 앞당겨집니다.</p>
              <div class="actions"><button type="button" class="secondary" @click="pendingDayDelete = null">취소</button><button type="button" class="secondary journeys-remove" @click="removeDay(index)">일차 삭제 확인</button></div>
            </div>
            <p v-if="!day.length">아직 담은 관광지가 없어요.</p>
            <div v-for="(name, item) in day" :key="item" class="journeys-stop">
              <div class="journeys-stop-row"><span>{{ item + 1 }}. {{ name }}</span><button type="button" :aria-label="name + ' 위로'" :disabled="item === 0" @click="reorder(index, item, -1)">↑</button><button type="button" :aria-label="name + ' 아래로'" :disabled="item === day.length - 1" @click="reorder(index, item, 1)">↓</button><button type="button" class="journeys-remove" :aria-label="name + ' 삭제'" @click="removePlace(index, item)">삭제</button></div>
              <label v-if="draft.days.length > 1" class="field"><select :aria-label="name + ' 날짜 이동'" value="" @change="transfer(index, item, $event)"><option value="" disabled>날짜 이동</option><template v-for="(_, target) in draft.days" :key="target"><option v-if="index !== target" :value="target" :disabled="draft.days[target].includes(name)">{{ dayLabel(draft, target) }}</option></template></select></label>
            </div>
          </section>
          <button type="button" class="secondary" @click="draft.days.push([]); activeDay = draft.days.length - 1">+ 일차 추가</button>
        </section>
      </form>
    </template>
  </div>
</template>
