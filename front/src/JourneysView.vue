<script setup>
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { places } from './demoPlaces'
import { dateKey, plusDays } from './planner/data'
import { candidatesFor, copy, durationLabel } from './planner/itinerary'
import { copyCourse, courseSnapshot, readCourse } from './planner/courseSharing'
import TravelMap from './TravelMap.vue'
import TripInvite from './planner/TripInvite.vue'
import ServerTrips from './planner/ServerTrips.vue'
import { commitTrips, savedTrips } from './planner/storage'
import ChoiceArt from './planner/ChoiceArt.vue'
import SpaceFolderArt from './SpaceFolderArt.vue'
import CuteTrashBin from './CuteTrashBin.vue'
import './journeys.css'

const busanCover = import.meta.env.BASE_URL + 'places/busan-neon-sunset.png'
const today = dateKey(new Date())
const formatShortDate = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' })
const activeFolder = ref(null)
const folderOpen = ref(false)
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
const folderToggle = ref(null)
const folderIndex = ref(null)
const subfolderTab = ref(null)
const preview = ref(null)
const previewHeading = ref(null)
const titleField = ref(null)
const pendingDelete = ref(null)
const pendingDayDelete = ref(null)
const scheduleFeedback = ref('')
const draggingTripIndex = ref(null)
const lastDeletedTrip = ref(null)
const deletedTripMsg = ref('')
let tripToastTimer = null
const route = useRoute()
const router = useRouter()
watch(() => [route?.query.trip, route?.query.recent, route?.query.view], ([tripId, recent, view]) => {
  const index = typeof tripId === 'string' ? savedTrips.findIndex(trip => trip.plannerId === tripId) : recent === '1' && savedTrips.length ? 0 : -1
  if (index >= 0) {
    activeFolder.value = 'all'
    expanded.value = index
    folderOpen.value = true
  } else if (view === 'folders') {
    activeFolder.value = null
    expanded.value = null
    folderOpen.value = true
  }
}, { immediate: true })
const previewDay = ref(0)
const mapSelection = ref('')
const sharedCourse = computed(() => {
  const hash = route?.hash || ''
  if (!hash.startsWith('#course=')) return null
  const value = hash.slice(8)
  try { return readCourse(value) || readCourse(decodeURIComponent(value)) } catch { return null }
})
const symbols = ['🌋', '🏯', '🌊', '🏘️']

const entries = computed(() => savedTrips.map((trip, index) => {
  const end = trip.start ? plusDays(trip.start, trip.days.length - 1) : ''
  const status = !trip.start ? 'undated' : end < today ? 'complete' : 'upcoming'
  return { trip, index, end, status }
}))
const upcoming = computed(() => entries.value.filter(entry => entry.status === 'upcoming').sort((a, b) => a.trip.start.localeCompare(b.trip.start)))
const complete = computed(() => entries.value.filter(entry => entry.status === 'complete').sort((a, b) => b.end.localeCompare(a.end)))
const undated = computed(() => entries.value.filter(entry => entry.status === 'undated'))
const folders = computed(() => [
  ['all', '전체', entries.value.length, 'planet'],
  ['upcoming', '여행 예정', upcoming.value.length, 'orbit'],
  ['undated', '날짜 미정', undated.value.length, 'star'],
  ['complete', '여행 완료', complete.value.length, 'constellation'],
])
const activeFolderLabel = computed(() => folders.value.find(([key]) => key === activeFolder.value)?.[1])
const hasOpenTrip = computed(() => folderOpen.value && expanded.value !== null)
const showFolderBrowser = computed(() => folderOpen.value && !hasOpenTrip.value)
const visible = computed(() => {
  if (activeFolder.value === 'upcoming') return upcoming.value
  if (activeFolder.value === 'complete') return complete.value
  if (activeFolder.value === 'undated') return undated.value
  if (activeFolder.value === 'all') return [...upcoming.value, ...undated.value, ...complete.value]
  return []
})

function selectFolder(key) {
  activeFolder.value = key
  expanded.value = null
  previewDay.value = 0
  mapSelection.value = ''
  pendingDelete.value = null
  saveError.value = ''
  if (folderOpen.value) nextTick(() => {
    const target = key ? subfolderTab.value : folderIndex.value?.querySelector('button')
    target?.focus({ preventScroll: true })
  })
}

function toggleFolder() {
  if (hasOpenTrip.value) {
    expanded.value = null
    pendingDelete.value = null
    nextTick(() => subfolderTab.value?.focus({ preventScroll: true }))
    return
  }
  folderOpen.value = !folderOpen.value
  if (folderOpen.value) {
    nextTick(() => folderIndex.value?.querySelector('button')?.focus({ preventScroll: true }))
    return
  }
  selectFolder(null)
  nextTick(() => folderToggle.value?.focus({ preventScroll: true }))
}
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
const unregisterGuard = router?.beforeEach((to, from) =>
  from.path !== '/trips' || to.path === from.path || canLeave(),
)
onUnmounted(() => {
  unregisterGuard?.()
  clearTimeout(tripToastTimer)
})

function moveToHeading() {
  nextTick(() => {
    const target = heading.value || previewHeading.value || folderToggle.value
    target?.focus({ preventScroll: true })
    target?.scrollIntoView?.({ block: 'start' })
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
function togglePreview(index) {
  expanded.value = expanded.value === index ? null : index
  previewDay.value = 0
  mapSelection.value = ''
  if (expanded.value !== null) {
    nextTick(() => {
      previewHeading.value?.focus({ preventScroll: true })
      if (window.matchMedia?.('(max-width: 800px)').matches) preview.value?.scrollIntoView?.({ block: 'start' })
    })
  }
}
function mapStops(trip) {
  const candidates = candidatesFor(trip.region)
  return (trip.days[previewDay.value] || []).map((name, index) => {
    const place = places.find(item => item.name === name)
    const candidate = candidates.find(item => item.name === name)
    return {
      id: String(index), name, photoId: place?.id,
      description: place?.description || candidate?.description || '여행 일정에 추가한 장소예요.',
      x: candidate?.x ?? place?.x ?? 25 + (index * 19) % 53,
      y: candidate?.y ?? place?.y ?? 25 + (index * 13) % 53,
    }
  })
}
function importShared() {
  if (!copyCourse(sharedCourse.value)) {
    saveError.value = '이 브라우저에 코스를 저장할 수 없어요.'
    return
  }
  edit({ trip: savedTrips[0], index: 0 })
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
  if (!visible.value.some(entry => entry.index === expanded.value)) activeFolder.value = 'all'
  folderOpen.value = true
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
function startDragTrip(event, entry) {
  draggingTripIndex.value = entry.index
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-trash', String(entry.index))
    event.dataTransfer.setData('text/plain', String(entry.index))
  }
}

function endDragTrip() {
  draggingTripIndex.value = null
}

function deleteTripByDrop(payload) {
  const targetIndex = payload !== '' ? Number(payload) : draggingTripIndex.value
  draggingTripIndex.value = null
  if (!Number.isInteger(targetIndex) || targetIndex < 0 || targetIndex >= savedTrips.length) return
  const removed = copy(savedTrips[targetIndex])
  if (!commitTrips(savedTrips.filter((_, index) => index !== targetIndex))) {
    saveError.value = '브라우저 저장 공간을 사용할 수 없어 일정을 삭제하지 못했습니다.'
    return
  }
  saveError.value = ''
  if (expanded.value === targetIndex) expanded.value = null
  else if (expanded.value !== null && expanded.value > targetIndex) expanded.value -= 1
  lastDeletedTrip.value = { trip: removed, index: targetIndex }
  deletedTripMsg.value = `‘${removed.title}’ 일정을 버렸어요.`
  clearTimeout(tripToastTimer)
  tripToastTimer = setTimeout(() => {
    deletedTripMsg.value = ''
  }, 4500)
}

function undoDeleteTrip() {
  if (!lastDeletedTrip.value) return
  const { trip, index } = lastDeletedTrip.value
  const next = [...savedTrips]
  next.splice(Math.min(index, next.length), 0, trip)
  if (!commitTrips(next)) {
    saveError.value = '브라우저 저장 공간을 사용할 수 없어 일정을 복구할 수 없습니다.'
    return
  }
  lastDeletedTrip.value = null
  deletedTripMsg.value = ''
  clearTimeout(tripToastTimer)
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
  <div class="journeys-view mission-journeys" :class="{ 'is-editing': draft, 'has-open-trip': hasOpenTrip }">
    <ServerTrips v-if="route?.query.planId || route?.query.server === '1'"/>
    <template v-else>
    <p v-if="saveError" class="notice error" role="alert">{{ saveError }}</p>
    <template v-if="!draft">
      <div class="journey-desktop-bar">
        <RouterLink class="desktop-back-link" to="/desktop">← My desktop</RouterLink>
        <RouterLink class="desktop-back-link" to="/trips?server=1">서버에 저장한 여행</RouterLink>
      </div>
      <p v-if="saved" class="notice" role="status">{{ saved }}</p>
      <section v-if="sharedCourse" class="panel stack">
        <h2>공유받은 일정 · {{ sharedCourse.title }}</h2>
        <p>{{ sharedCourse.region }} · {{ durationLabel(sharedCourse.days.length) }}</p>
        <button type="button" class="primary" @click="importShared">내 일정으로 가져와 편집</button>
      </section>
      <div class="journey-workspace" :class="{ 'has-trip': hasOpenTrip }">
      <section class="journey-explorer" :class="{ 'is-open': showFolderBrowser, 'is-folder-index': showFolderBrowser && !activeFolder }" :data-folder="activeFolder || undefined" aria-label="여행 일정 탐색기">
        <header v-if="showFolderBrowser && activeFolder" class="journey-explorer-toolbar">
          <div class="journey-explorer-path">
            <button
              type="button"
              class="journey-explorer-back"
              aria-label="상위 여행 폴더로 돌아가기"
              @click="selectFolder(null)"
            >←</button>
            <h1 ref="heading" tabindex="-1" class="journey-explorer-title">
              <button
                type="button"
                class="journey-explorer-tab"
                @click="selectFolder(null)"
              >여행 폴더</button>
            </h1>
            <span v-if="activeFolderLabel" ref="subfolderTab" tabindex="-1" class="journey-explorer-tab" aria-current="location">{{ activeFolderLabel }}</span>
          </div>
          <nav class="journey-explorer-actions" aria-label="여행 일정 메뉴">
            <RouterLink class="primary" to="/planner">+ 새 일정 만들기</RouterLink>
            <RouterLink class="secondary" to="/records">여행 기록</RouterLink>
            <RouterLink class="secondary" to="/community">코스 커뮤니티</RouterLink>
          </nav>
        </header>
        <div class="journey-explorer-grid">
        <aside class="console-trip-sidebar">
          <section class="journey-folder" :class="{ 'is-browsing': showFolderBrowser }" aria-label="여행 폴더">
            <h2 v-show="!showFolderBrowser" class="journey-folder-heading">
              <button
                ref="folderToggle"
                type="button"
                class="journey-folder-toggle"
                :aria-expanded="showFolderBrowser"
                aria-controls="journey-folder-contents"
                @click="toggleFolder"
              >
                <span class="journey-folder-tab">
                  <svg viewBox="0 0 152 44" aria-hidden="true">
                    <path d="M0 44V19C0 8 8 0 19 0h76c11 0 17 5 26 14l6 6c7 7 13 9 25 9v15Z" />
                  </svg>
                  <span>여행 폴더</span>
                  <span class="journey-folder-chevron" aria-hidden="true"></span>
                </span>
                <span v-if="!showFolderBrowser" class="journey-folder-pocket journey-folder-cover">
                  <span v-if="hasOpenTrip" class="journey-folder-label">{{ activeFolderLabel }}</span>
                  <span class="journey-folder-count">{{ hasOpenTrip ? visible.length : entries.length }}개 일정</span>
                </span>
              </button>
            </h2>
            <div v-show="showFolderBrowser" id="journey-folder-contents" class="journey-folder-pocket">
              <div v-if="!activeFolder" ref="folderIndex" class="journey-subfolders" role="group" aria-label="여행 일정 하위 폴더">
                <button
                  v-for="[key, label, count, motif] in folders"
                  :key="key"
                  type="button"
                  class="journey-subfolder"
                  :aria-label="label + ' 일정 ' + count + '개'"
                  aria-controls="journey-subfolder-contents"
                  @click="selectFolder(key)"
                >
                  <SpaceFolderArt :motif="motif" :theme="key"/>
                  <span class="journey-subfolder-label">{{ label }} <span class="journey-subfolder-count">{{ count }}</span></span>
                </button>
              </div>
              <div v-show="activeFolder" id="journey-subfolder-contents" class="journey-subfolder-contents">
                <ul v-if="visible.length" class="journey-folder-list" :aria-label="activeFolderLabel + ' 일정'">
                  <li
                    v-for="entry in visible"
                    :key="entry.trip.plannerId ?? entry.index"
                    :class="{ 'is-dragging-to-trash': draggingTripIndex === entry.index }"
                    draggable="true"
                    @dragstart="startDragTrip($event, entry)"
                    @dragend="endDragTrip"
                  >
                    <button
                      type="button"
                      class="journey-folder-file"
                      :aria-expanded="expanded === entry.index"
                      :aria-controls="'journey-days-' + entry.index"
                      @click="togglePreview(entry.index)"
                    >
                      <span class="journey-folder-file-copy">
                        <strong>{{ entry.trip.title }}</strong>
                        <small>{{ entry.trip.region || '지역 미정' }} · {{ durationLabel(entry.trip.days.length) }}</small>
                      </span>
                      <span class="journeys-status">{{ statusLabel(entry) }}</span>
                    </button>
                  </li>
                </ul>
                <p v-else class="journey-folder-empty">{{ entries.length ? '해당하는 여행 일정이 없어요.' : '저장한 여행 일정이 없어요.' }}</p>
              </div>
            </div>
          </section>
        </aside>
        </div>
      </section>
      <section v-if="hasOpenTrip" ref="preview" class="retro-file-preview" aria-label="선택한 여행 일정">
        <h2 ref="previewHeading" tabindex="-1" class="retro-pane-title">{{ savedTrips[expanded]?.title }}</h2>
        <div v-for="entry in visible" v-show="folderOpen && expanded === entry.index" :key="entry.trip.plannerId ?? entry.index" :id="'journey-days-' + entry.index" class="journeys-preview">
          <template v-if="folderOpen && expanded === entry.index">
            <div
              class="mission-trip-overview"
              draggable="true"
              @dragstart="startDragTrip($event, entry)"
              @dragend="endDragTrip"
            >
              <img v-if="entry.trip.region === '부산'" :src="busanCover" alt="">
              <div>
                <strong>{{ entry.trip.region || '지역 미정' }}</strong>
                <p>{{ dateRange(entry.trip) }}</p>
                <p v-if="entry.trip.startTime && entry.trip.endTime">출발 <time>{{ entry.trip.startTime }}</time> · 여행 종료 <time>{{ entry.trip.endTime }}</time></p>
              </div>
              <div class="actions console-trip-tools">
                <button type="button" class="secondary" @click="edit(entry)">일정 편집</button>
                <TripInvite :course="entry.trip"/>
                <button type="button" class="secondary" @click="router.push({ path: '/community', state: { courseDraft: courseSnapshot(entry.trip) } })">코스 추천</button>
                <details class="journeys-more" @keydown.esc="$event.currentTarget.open = false" @focusout="!$event.currentTarget.contains($event.relatedTarget) && ($event.currentTarget.open = false)"><summary :aria-label="entry.trip.title + ' 더보기'">⋯</summary><button type="button" class="secondary" @click="$event.currentTarget.closest('details').open = false; pendingDelete = entry.index">일정 삭제</button></details>
              </div>
            </div>
            <div class="actions" role="group" aria-label="지도 일차">
              <button v-for="(_, day) in entry.trip.days" :key="day" class="secondary" :aria-pressed="previewDay === day"
                @click="previewDay = day; mapSelection = ''">DAY {{ day + 1 }}</button>
            </div>
          </template>
            <div v-if="folderOpen && expanded === entry.index" class="mission-trip-detail">
            <div class="mission-timeline">
              <section v-for="(day, index) in entry.trip.days" v-show="previewDay === index" :key="index" :class="{ 'is-current': previewDay === index }">
                <strong>{{ dayLabel(entry.trip, index) }}</strong>
                <p v-if="!day.length">등록된 관광지가 없어요.</p>
                <ol v-else>
                  <li v-for="(name, item) in day" :key="item" :class="{ 'is-selected': mapSelection === String(item) }">
                    <button type="button" class="mission-stop-button" :aria-pressed="mapSelection === String(item)" @click="mapSelection = mapSelection === String(item) ? '' : String(item)">
                      <span class="mission-stop-order">{{ item + 1 }}</span>
                      <span>{{ name }}</span>
                    </button>
                  </li>
                </ol>
              </section>
            </div>
            <TravelMap v-model="mapSelection" :stops="mapStops(entry.trip)" route/>
            <aside class="console-trip-summary"><h3>여행 한눈에 보기</h3><dl class="console-facts"><div><dt>일정 상태</dt><dd>{{ statusLabel(entry) }}</dd></div><div><dt>여행 기간</dt><dd>{{ durationLabel(entry.trip.days.length) }}</dd></div><div><dt>주요 여행지</dt><dd>{{ countStops(entry.trip) }}곳</dd></div></dl></aside>
          </div>
          <RouterLink v-if="entry.status !== 'undated'" :to="{ path: '/records', hash: '#visit-check' }">방문 인증 열기 →</RouterLink>
        </div>
      </section>
      </div>
      <div v-if="pendingDelete !== null" class="journeys-card journeys-confirm" role="alert">
        <p>‘{{ savedTrips[pendingDelete]?.title }}’ 일정을 삭제할까요?</p><div class="actions"><button class="secondary" @click="pendingDelete = null">취소</button><button class="primary" @click="removeTrip">일정 삭제 확인</button></div>
      </div>
    </template>

    <template v-else>
      <div class="remaining-cover journeys-heading console-band">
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
    <CuteTrashBin
      :dragging="draggingTripIndex !== null"
      :deleted-label="deletedTripMsg"
      :can-undo="Boolean(lastDeletedTrip)"
      :always-open="Boolean(!draft && activeFolder && visible.length)"
      context-label="여행 일정"
      guide-text="삭제할 일정을 여기에 버려요!"
      @drop-item="deleteTripByDrop"
      @undo="undoDeleteTrip"
    />
    </template>
  </div>
</template>
