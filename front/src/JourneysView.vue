<script setup>
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import { places } from './demoPlaces'
import { dateKey, plusDays } from './planner/data'
import { candidatesFor, copy, durationLabel } from './planner/itinerary'
import { copyCourse, courseSnapshot, readCourse } from './planner/courseSharing'
import TravelMap from './TravelMap.vue'
import TripInvite from './planner/TripInvite.vue'
import ServerTrips from './planner/ServerTrips.vue'
import { commitTrips, savedTrips } from './planner/storage'
import ChoiceArt from './planner/ChoiceArt.vue'
import CuteTrashBin from './CuteTrashBin.vue'

const busanCover = import.meta.env.BASE_URL + 'places/busan-neon-sunset.png'
const today = dateKey(new Date())
const formatShortDate = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' })

const activeFolder = ref('all')
const folderOpen = ref(true)
const viewMode = ref('icon')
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
const previewHeading = ref(null)
const titleField = ref(null)
const pendingDelete = ref(null)
const pendingDayDelete = ref(null)
const scheduleFeedback = ref('')
const draggingTripIndex = ref(null)
const draggingStop = ref(null)
const dragOverStopKey = ref('')
const movedStopKey = ref('')
let movedStopTimer = null

function markStopMoved(day, name) {
  movedStopKey.value = `${day}:${name}`
  if (movedStopTimer) clearTimeout(movedStopTimer)
  movedStopTimer = setTimeout(() => {
    movedStopKey.value = ''
  }, 460)
}
const lastDeletedTrip = ref(null)
const deletedTripMsg = ref('')
let tripToastTimer = null

const route = useRoute()
const router = useRouter()

watch(() => [route?.query.trip, route?.query.recent, route?.query.view], ([tripId, recent, view]) => {
  const index = typeof tripId === 'string'
    ? savedTrips.findIndex(trip => trip.plannerId === tripId)
    : recent === '1' && savedTrips.length ? 0 : -1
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

const upcoming = computed(() => entries.value.filter(e => e.status === 'upcoming').sort((a, b) => a.trip.start.localeCompare(b.trip.start)))
const complete = computed(() => entries.value.filter(e => e.status === 'complete').sort((a, b) => b.end.localeCompare(a.end)))
const undated = computed(() => entries.value.filter(e => e.status === 'undated'))

const folders = computed(() => [
  ['all', '전체', entries.value.length],
  ['upcoming', '여행 예정', upcoming.value.length],
  ['undated', '날짜 미정', undated.value.length],
  ['complete', '여행 완료', complete.value.length],
])

const activeFolderLabel = computed(() => folders.value.find(([key]) => key === activeFolder.value)?.[1] ?? '')

const visible = computed(() => {
  if (activeFolder.value === 'upcoming') return upcoming.value
  if (activeFolder.value === 'complete') return complete.value
  if (activeFolder.value === 'undated') return undated.value
  if (activeFolder.value === 'all') return [...upcoming.value, ...undated.value, ...complete.value]
  return []
})

const openEntry = computed(() => {
  if (expanded.value === null) return null
  return entries.value.find(e => e.index === expanded.value) ?? null
})

function selectFolder(key) {
  activeFolder.value = key
  expanded.value = null
  previewDay.value = 0
  mapSelection.value = ''
  pendingDelete.value = null
  saveError.value = ''
}

function toggleFolder() {
  folderOpen.value = !folderOpen.value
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

function statusBadgeClass(entry) {
  if (entry.status === 'complete') return 'os-badge--green'
  if (entry.status === 'undated') return ''
  const days = Math.round((Date.parse(entry.trip.start) - Date.parse(today)) / 86400000)
  if (days <= 0) return 'os-badge--sun'
  return 'os-badge--blue'
}

function countStops(trip) {
  return trip.days.reduce((total, day) => total + day.length, 0)
}

function openTrip(index) {
  expanded.value = index
  previewDay.value = 0
  mapSelection.value = ''
  pendingDelete.value = null
  nextTick(() => {
    previewHeading.value?.focus({ preventScroll: true })
  })
}

function closeTrip() {
  expanded.value = null
  pendingDelete.value = null
  mapSelection.value = ''
}

function mapStops(trip) {
  const candidates = candidatesFor(trip.region)
  const knownCoords = {
    성산일출봉: [33.4584, 126.9425],
    경복궁: [37.5796, 126.977],
    해운대: [35.1587, 129.1604],
    '전주 한옥마을': [35.8147, 127.1526],
  }
  const regionCenters = {
    서울: [37.5665, 126.978],
    부산: [35.1796, 129.0756],
    제주: [33.4996, 126.5312],
    전북: [35.8242, 127.148],
    전주: [35.8242, 127.148],
    강원: [37.7519, 128.876],
    경기: [37.2636, 127.0286],
    인천: [37.4563, 126.7052],
    대구: [35.8714, 128.6014],
    대전: [36.3504, 127.3845],
    광주: [35.1595, 126.8526],
    울산: [35.5384, 129.3114],
    세종: [36.4801, 127.289],
    경북: [35.8562, 129.2247],
    경남: [35.2279, 128.6811],
    충북: [36.6424, 127.489],
    충남: [36.6588, 126.6728],
    전남: [34.7604, 127.6622],
  }
  const base = regionCenters[trip.region] || [37.5665, 126.978]
  return (trip.days[previewDay.value] || []).map((name, index) => {
    const place = places.find(item => item.name === name)
    const candidate = candidates.find(item => item.name === name)
    const x = candidate?.x ?? place?.x ?? 25 + (index * 19) % 53
    const y = candidate?.y ?? place?.y ?? 25 + (index * 13) % 53
    const preset = knownCoords[name]
    const latitude = preset ? preset[0] : Number((base[0] + (50 - y) * 0.0014).toFixed(6))
    const longitude = preset ? preset[1] : Number((base[1] + (x - 50) * 0.0018).toFixed(6))
    return {
      id: String(index),
      name,
      photoId: place?.id,
      description: place?.description || candidate?.description || '여행 일정에 추가한 장소예요.',
      latitude,
      longitude,
      x,
      y,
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
  if (draggingStop.value && draft.value) {
    const { day, index } = draggingStop.value
    const stopName = draft.value.days[day]?.[index]
    draggingStop.value = null
    dragOverStopKey.value = ''
    if (stopName) {
      removePlace(day, index)
      deletedTripMsg.value = `‘${stopName}’ 일정을 냠냠 비웠어요!`
      clearTimeout(tripToastTimer)
      tripToastTimer = setTimeout(() => {
        deletedTripMsg.value = ''
      }, 3600)
    }
    return
  }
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

function selectPlace(place) {
  selected.value = place
  editorFeedback.value = ''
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
}

function reorder(day, index, direction) {
  const stops = draft.value.days[day]
  const next = index + direction
  if (next < 0 || next >= stops.length) return
  const [stop] = stops.splice(index, 1)
  stops.splice(next, 0, stop)
  markStopMoved(day, stop)
}

function transfer(day, index, event) {
  const target = Number(event.target.value)
  const stops = draft.value.days[target]
  if (!stops.includes(draft.value.days[day][index])) {
    const [name] = draft.value.days[day].splice(index, 1)
    stops.push(name)
    activeDay.value = target
    markStopMoved(target, name)
  }
  event.target.value = ''
}

function startDragStop(day, index) {
  draggingStop.value = { day, index }
}

function onDragOverStop(day, name) {
  if (!draggingStop.value) return
  if (draggingStop.value.day === day && draft.value?.days?.[day]?.[draggingStop.value.index] === name) {
    if (dragOverStopKey.value) dragOverStopKey.value = ''
    return
  }
  const key = `${day}:${name}`
  if (dragOverStopKey.value !== key) dragOverStopKey.value = key
}

function onDragLeaveStop(event, day, name) {
  if (event?.currentTarget?.contains?.(event.relatedTarget)) return
  if (dragOverStopKey.value === `${day}:${name}`) {
    dragOverStopKey.value = ''
  }
}

function dropStop(targetDay, targetIndex) {
  dragOverStopKey.value = ''
  if (!draggingStop.value) return
  const { day: fromDay, index: fromIndex } = draggingStop.value
  draggingStop.value = null
  const name = draft.value.days[fromDay]?.[fromIndex]
  if (!name) return
  if (fromDay === targetDay) {
    if (fromIndex === targetIndex) return
    const stops = draft.value.days[fromDay]
    stops.splice(fromIndex, 1)
    stops.splice(targetIndex, 0, name)
    markStopMoved(fromDay, name)
  } else if (!draft.value.days[targetDay].includes(name)) {
    draft.value.days[fromDay].splice(fromIndex, 1)
    draft.value.days[targetDay].splice(targetIndex, 0, name)
    activeDay.value = targetDay
    markStopMoved(targetDay, name)
  }
}

function endDragStop() {
  draggingStop.value = null
  dragOverStopKey.value = ''
}
</script>

<template>
  <ServerTrips v-if="route?.query.planId || route?.query.server === '1'" />

  <div v-else class="os-app trips-app">
    <!-- ══════════ DOCUMENT MANAGER (BROWSE / VIEW) ══════════ -->
    <template v-if="!draft">
      <div class="os-toolbar trips-toolbar">
        <button
          v-if="openEntry"
          type="button"
          class="os-btn os-btn--sm"
          @click="closeTrip"
        >
          <OsIcon name="back" :size="13" />
          목록으로
        </button>
        <button
          v-else-if="activeFolder"
          type="button"
          class="os-btn os-btn--sm"
          aria-label="상위 여행 폴더로 돌아가기"
          @click="selectFolder(null)"
        >
          <OsIcon name="up" :size="13" />
          상위 폴더
        </button>

        <nav class="trips-breadcrumb" aria-label="현재 위치">
          <button
            type="button"
            class="trips-crumb"
            @click="selectFolder(null)"
          >
            여행 문서
          </button>
          <template v-if="activeFolderLabel">
            <span class="trips-crumb-sep" aria-hidden="true">/</span>
            <button
              type="button"
              class="trips-crumb"
              :aria-current="!openEntry ? 'location' : undefined"
              @click="closeTrip"
            >
              {{ activeFolderLabel }}
            </button>
          </template>
          <template v-if="openEntry">
            <span class="trips-crumb-sep" aria-hidden="true">/</span>
            <span class="trips-crumb is-current" aria-current="location">{{ openEntry.trip.title }}</span>
          </template>
        </nav>

        <div class="os-toolbar__spacer" />

        <div v-if="activeFolder && !openEntry" class="trips-view-toggle" role="group" aria-label="보기 방식">
          <button
            type="button"
            class="os-btn os-btn--sm"
            :aria-pressed="viewMode === 'icon'"
            @click="viewMode = 'icon'"
          >
            <OsIcon name="grid" :size="13" />
            아이콘
          </button>
          <button
            type="button"
            class="os-btn os-btn--sm"
            :aria-pressed="viewMode === 'detail'"
            @click="viewMode = 'detail'"
          >
            <OsIcon name="list" :size="13" />
            자세히
          </button>
        </div>

        <RouterLink class="os-btn os-btn--primary os-btn--sm" to="/planner">
          <OsIcon name="plus" :size="13" />
          새 일정
        </RouterLink>
        <RouterLink class="os-btn os-btn--sm" to="/records">여행 일기</RouterLink>
        <RouterLink class="os-btn os-btn--sm" to="/community">코스 커뮤니티</RouterLink>
        <RouterLink class="os-btn os-btn--ghost os-btn--sm" to="/desktop">내 여행 공간</RouterLink>
      </div>

      <!-- Notices / Shared course banner -->
      <div v-if="saveError || saved || sharedCourse" class="trips-banners">
        <p v-if="saveError" class="os-alert" role="alert">{{ saveError }}</p>
        <p v-if="saved" class="os-alert os-alert--ok" role="status">{{ saved }}</p>
        <section v-if="sharedCourse" class="os-panel trips-shared">
          <div class="trips-shared__info">
            <OsIcon name="documents" :size="28" />
            <div>
              <h2 class="os-heading">공유받은 일정 · {{ sharedCourse.title }}</h2>
              <p class="os-meta">{{ sharedCourse.region || '지역 미정' }} · {{ durationLabel(sharedCourse.days.length) }}</p>
            </div>
          </div>
          <button type="button" class="os-btn os-btn--primary" @click="importShared">내 일정으로 가져와 편집</button>
        </section>
      </div>

      <!-- Explorer split: left folder tree + right document pane -->
      <div class="os-split trips-split">
        <aside class="os-sidebar trips-sidebar" aria-label="여행 폴더 탐색">
          <p class="os-sidebar__title">폴더 탐색</p>
          <button
            ref="folderToggle"
            type="button"
            class="os-nav__item journey-folder-toggle"
            :aria-expanded="String(folderOpen)"
            aria-controls="journey-folder-contents"
            @click="toggleFolder"
          >
            <OsIcon :name="folderOpen ? 'chevron-down' : 'chevron'" :size="13" />
            <OsIcon :name="folderOpen ? 'folder-open' : 'folder'" :size="18" />
            <span class="trips-tree__label">내 여행 폴더</span>
            <span class="os-badge os-mono">{{ entries.length }}</span>
          </button>

          <div
            v-show="folderOpen"
            id="journey-folder-contents"
            class="journey-subfolders trips-tree__children"
            role="group"
            aria-label="여행 일정 하위 폴더"
          >
            <button
              v-for="[key, label, count] in folders"
              :key="key"
              type="button"
              class="os-nav__item journey-subfolder"
              :class="{ 'is-active': activeFolder === key }"
              :aria-label="label + ' 일정 ' + count + '개'"
              :aria-selected="activeFolder === key"
              @click="selectFolder(key)"
            >
              <OsIcon :name="activeFolder === key ? 'folder-open' : 'folder'" :size="16" />
              <span class="trips-tree__label">{{ label }}</span>
              <span class="os-meta os-mono">{{ count }}</span>
            </button>
          </div>

          <hr class="trips-tree__sep">
          <p class="os-sidebar__title">원격 저장소</p>
          <RouterLink class="os-nav__item" to="/trips?server=1">
            <OsIcon name="documents" :size="16" />
            <span class="trips-tree__label">서버에 저장된 일정</span>
          </RouterLink>
        </aside>

        <section class="os-content trips-main" aria-label="여행 문서 목록 및 상세">
          <!-- A. Open Trip Document Viewer -->
          <article v-if="openEntry" class="doc-viewer journeys-preview">
            <header
              class="os-panel doc-viewer__head"
              draggable="true"
              @dragstart="startDragTrip($event, openEntry)"
              @dragend="endDragTrip"
            >
              <div class="doc-viewer__title-wrap">
                <OsIcon name="documents" :size="32" />
                <div>
                  <h2 ref="previewHeading" tabindex="-1" class="os-title doc-viewer__title">{{ openEntry.trip.title }}</h2>
                  <p class="os-meta">
                    <strong>{{ openEntry.trip.region || '지역 미정' }}</strong>
                    · <span class="os-mono">{{ dateRange(openEntry.trip) }}</span>
                    <template v-if="openEntry.trip.startTime && openEntry.trip.endTime">
                      · 출발 <time class="os-mono">{{ openEntry.trip.startTime }}</time> ~ 종료 <time class="os-mono">{{ openEntry.trip.endTime }}</time>
                    </template>
                  </p>
                </div>
              </div>

              <div class="doc-viewer__actions">
                <button type="button" class="os-btn os-btn--primary os-btn--sm" @click="edit(openEntry)">
                  <OsIcon name="edit" :size="13" />
                  일정 편집
                </button>
                <TripInvite :course="openEntry.trip" />
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  @click="router.push({ path: '/community', state: { courseDraft: courseSnapshot(openEntry.trip) } })"
                >
                  코스 추천
                </button>
                <button
                  type="button"
                  class="os-btn os-btn--danger os-btn--sm"
                  @click="pendingDelete = openEntry.index"
                >
                  <OsIcon name="trash" :size="13" />
                  일정 삭제
                </button>
              </div>
            </header>

            <div class="os-tabs doc-viewer__tabs" role="tablist" aria-label="일차 선택">
              <button
                v-for="(_, day) in openEntry.trip.days"
                :key="day"
                type="button"
                role="tab"
                class="os-tab"
                :aria-selected="previewDay === day"
                @click="previewDay = day; mapSelection = ''"
              >
                DAY {{ day + 1 }}
              </button>
            </div>

            <div class="doc-viewer__grid">
              <div class="doc-viewer__schedule">
                <section
                  v-for="(day, index) in openEntry.trip.days"
                  v-show="previewDay === index"
                  :key="index"
                  class="os-panel doc-viewer__day"
                >
                  <header class="doc-viewer__day-head">
                    <strong>{{ dayLabel(openEntry.trip, index) }}</strong>
                    <span class="os-badge os-mono">{{ day.length }}곳</span>
                  </header>
                  <p v-if="!day.length" class="os-meta doc-viewer__empty-day">등록된 관광지가 없어요.</p>
                  <ol v-else class="os-list doc-viewer__stops">
                    <li v-for="(name, item) in day" :key="item">
                      <button
                        type="button"
                        class="os-row doc-viewer__stop"
                        :class="{ 'is-selected': mapSelection === String(item) }"
                        :aria-pressed="mapSelection === String(item)"
                        @click="mapSelection = mapSelection === String(item) ? '' : String(item)"
                      >
                        <span class="doc-viewer__order os-mono">{{ item + 1 }}</span>
                        <span>{{ name }}</span>
                      </button>
                    </li>
                  </ol>
                </section>

                <fieldset class="os-group doc-viewer__facts">
                  <legend>여행 요약</legend>
                  <dl class="doc-facts">
                    <div>
                      <dt>일정 상태</dt>
                      <dd><span class="os-badge" :class="statusBadgeClass(openEntry)">{{ statusLabel(openEntry) }}</span></dd>
                    </div>
                    <div>
                      <dt>여행 기간</dt>
                      <dd class="os-mono">{{ durationLabel(openEntry.trip.days.length) }}</dd>
                    </div>
                    <div>
                      <dt>주요 여행지</dt>
                      <dd class="os-mono">{{ countStops(openEntry.trip) }}곳</dd>
                    </div>
                  </dl>
                </fieldset>

                <RouterLink
                  v-if="openEntry.status !== 'undated'"
                  class="os-btn os-btn--sm doc-viewer__visit-link"
                  to="/records"
                >
                  <OsIcon name="records" :size="13" />
                  여행 일기 열기 →
                </RouterLink>
              </div>

              <div class="doc-viewer__map-col">
                <TravelMap v-model="mapSelection" :stops="mapStops(openEntry.trip)" route />
                <figure v-if="openEntry.trip.region === '부산'" class="os-panel doc-viewer__cover">
                  <img :src="busanCover" alt="부산 노을 풍경">
                </figure>
              </div>
            </div>
          </article>

          <!-- B. Folder Overview Grid (when activeFolder is null, e.g. ?view=folders) -->
          <div v-else-if="!activeFolder" class="folder-overview">
            <p class="os-meta">열어볼 여행 폴더를 선택하세요.</p>
            <div class="folder-overview__grid">
              <button
                v-for="[key, label, count] in folders"
                :key="key"
                type="button"
                class="folder-tile"
                @click="selectFolder(key)"
              >
                <OsIcon name="folder" :size="48" />
                <span class="folder-tile__name">{{ label }}</span>
                <span class="os-meta os-mono">{{ count }}개 문서</span>
              </button>
            </div>
          </div>

          <!-- C. Trip Documents List (Icon View / Detail View) -->
          <div v-else class="doc-browser">
            <div v-if="!visible.length" class="os-empty os-panel">
              <OsIcon name="folder" :size="44" />
              <p>{{ entries.length ? '해당하는 여행 일정이 없어요.' : '저장한 여행 일정이 없어요.' }}</p>
              <RouterLink class="os-btn os-btn--primary os-btn--sm" to="/planner">+ 새 일정 만들기</RouterLink>
            </div>

            <!-- Icon View -->
            <ul v-else-if="viewMode === 'icon'" class="doc-grid" :aria-label="activeFolderLabel + ' 일정'">
              <li
                v-for="entry in visible"
                :key="entry.trip.plannerId ?? entry.index"
                :class="{ 'is-dragging': draggingTripIndex === entry.index }"
                draggable="true"
                @dragstart="startDragTrip($event, entry)"
                @dragend="endDragTrip"
              >
                <button
                  type="button"
                  class="doc-tile journey-folder-file"
                  @click="openTrip(entry.index)"
                >
                  <div class="doc-tile__top">
                    <OsIcon name="documents" :size="36" />
                    <span class="os-badge journeys-status" :class="statusBadgeClass(entry)">{{ statusLabel(entry) }}</span>
                  </div>
                  <strong class="doc-tile__title">{{ entry.trip.title }}</strong>
                  <span class="os-meta">{{ entry.trip.region || '지역 미정' }} · {{ durationLabel(entry.trip.days.length) }}</span>
                  <span class="os-meta os-mono">{{ dateRange(entry.trip) }}</span>
                </button>
              </li>
            </ul>

            <!-- Detail View -->
            <div v-else class="os-well">
              <table class="os-table" :aria-label="activeFolderLabel + ' 일정'">
                <thead>
                  <tr>
                    <th>문서 이름</th>
                    <th>지역</th>
                    <th>기간</th>
                    <th>일정 날짜</th>
                    <th>장소</th>
                    <th>상태</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="entry in visible"
                    :key="entry.trip.plannerId ?? entry.index"
                    :class="{ 'is-dragging': draggingTripIndex === entry.index }"
                    draggable="true"
                    @dragstart="startDragTrip($event, entry)"
                    @dragend="endDragTrip"
                  >
                    <td>
                      <button
                        type="button"
                        class="doc-table-btn journey-folder-file"
                        @click="openTrip(entry.index)"
                      >
                        <OsIcon name="documents" :size="18" />
                        <span>{{ entry.trip.title }}</span>
                      </button>
                    </td>
                    <td>{{ entry.trip.region || '지역 미정' }}</td>
                    <td class="os-mono">{{ durationLabel(entry.trip.days.length) }}</td>
                    <td class="os-mono os-meta">{{ dateRange(entry.trip) }}</td>
                    <td class="os-mono">{{ countStops(entry.trip) }}곳</td>
                    <td>
                      <span class="os-badge journeys-status" :class="statusBadgeClass(entry)">{{ statusLabel(entry) }}</span>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </section>
      </div>

      <!-- Delete Trip Confirmation Sub-window -->
      <div v-if="pendingDelete !== null" class="os-backdrop" @click.self="pendingDelete = null">
        <div class="os-subwindow trips-confirm-dialog" role="alertdialog" aria-modal="true" aria-labelledby="delete-trip-title">
          <div class="os-subwindow__bar">
            <span id="delete-trip-title">일정 삭제 확인</span>
          </div>
          <div class="os-subwindow__body trips-confirm-dialog__body">
            <p>‘{{ savedTrips[pendingDelete]?.title }}’ 일정을 삭제할까요?</p>
            <div class="trips-confirm-dialog__actions">
              <button type="button" class="os-btn" @click="pendingDelete = null">취소</button>
              <button type="button" class="os-btn os-btn--primary" @click="removeTrip">일정 삭제 확인</button>
            </div>
          </div>
        </div>
      </div>

      <footer class="os-statusbar">
        <span>{{ activeFolderLabel ? activeFolderLabel + ' 폴더' : '여행 폴더' }}</span>
        <span>문서 <strong class="os-mono">{{ activeFolder ? visible.length : entries.length }}</strong>개</span>
        <span class="os-meta">문서를 오른쪽 아래 고양이 휴지통으로 끌어 삭제할 수 있어요</span>
      </footer>
    </template>

    <!-- ══════════ DOCUMENT EDITOR MODE ══════════ -->
    <template v-else>
      <div class="os-toolbar trips-toolbar">
        <button type="button" class="os-btn os-btn--sm" @click="leaveEdit">
          <OsIcon name="back" :size="13" />
          이전 화면
        </button>
        <div class="editor-head-info">
          <h1 ref="heading" tabindex="-1" class="editor-head-title">{{ draft.title || '나의 여행 일정' }}</h1>
          <span class="os-meta os-mono">{{ draft.region || '지역 미정' }} · {{ dateRange(draft) }} · {{ draft.days.length }}일</span>
        </div>
        <div class="os-toolbar__spacer" />
        <button type="button" class="os-btn os-btn--sm" @click="suggest">
          <OsIcon name="sparkle" :size="13" />
          예시 일정 추천받기
        </button>
        <button type="submit" form="journeys-edit" class="os-btn os-btn--primary os-btn--sm">
          <OsIcon name="check" :size="13" />
          일정 저장
        </button>
      </div>

      <div v-if="saveError" class="trips-banners">
        <p class="os-alert" role="alert">{{ saveError }}</p>
      </div>

      <form id="journeys-edit" class="doc-editor" @submit.prevent="saveTrip">
        <!-- Column 1: Place Search -->
        <section class="doc-editor__col" aria-label="관광지 탐색">
          <div class="doc-editor__col-head">
            <h2 class="os-heading">관광지 탐색</h2>
            <span class="os-meta os-mono">{{ matchingPlaces.length }}곳</span>
          </div>

          <div class="os-search">
            <OsIcon name="search" :size="14" />
            <input v-model="keyword" type="search" class="os-input" aria-label="관광지 검색" placeholder="관광지 또는 지역 검색">
          </div>

          <div class="doc-editor__filters">
            <label class="os-field">
              지역
              <select v-model="region" class="os-select">
                <option value="">전체</option>
                <option v-for="value in regions" :key="value">{{ value }}</option>
              </select>
            </label>
            <label class="os-field">
              카테고리
              <select v-model="category" class="os-select">
                <option value="">전체</option>
                <option v-for="value in categories" :key="value">{{ value }}</option>
              </select>
            </label>
          </div>

          <div class="doc-editor__scroll os-well">
            <p v-if="!matchingPlaces.length" class="os-empty">검색 조건에 맞는 관광지가 없어요.</p>
            <div v-else class="os-list">
              <button
                v-for="place in matchingPlaces"
                :key="place.id"
                type="button"
                class="os-row journeys-place"
                :class="{ 'is-selected': selected?.id === place.id }"
                :aria-pressed="selected?.id === place.id"
                @click="recommended = false; selectPlace(place)"
              >
                <ChoiceArt :symbol="symbols[Math.max(0, places.indexOf(place)) % symbols.length]" :tone="Math.max(0, places.indexOf(place))" />
                <span class="place-row__copy">
                  <strong>{{ place.name }}</strong>
                  <small class="os-meta">{{ place.region }} · {{ place.type }}</small>
                  <span
                    v-if="draft.days.some(day => day.includes(place.name))"
                    class="os-badge os-badge--blue os-mono"
                  >
                    DAY {{ draft.days.flatMap((day, idx) => day.includes(place.name) ? [String(idx + 1).padStart(2, '0')] : []).join(', ') }} 추가됨
                  </span>
                </span>
              </button>
            </div>
          </div>
        </section>

        <!-- Column 2: Place Detail -->
        <section class="doc-editor__col" aria-label="관광지 상세">
          <div class="doc-editor__col-head">
            <h2 id="journey-place-detail" tabindex="-1" class="os-heading">관광지 상세</h2>
          </div>

          <div v-if="selected" class="os-panel doc-editor__detail">
            <div class="doc-editor__detail-top">
              <ChoiceArt :symbol="symbols[Math.max(0, places.indexOf(selected)) % symbols.length]" :tone="Math.max(0, places.indexOf(selected))" />
              <div>
                <span class="os-badge os-badge--blue">{{ selected.region }} · {{ selected.type }}</span>
                <h3 class="os-title">{{ selected.name }}</h3>
              </div>
            </div>
            <p class="os-muted">{{ selected.description }}</p>
            <p v-if="recommended" class="os-alert os-alert--info" role="status">
              현재 선택한 날짜에 담을 수 있는 예시 추천입니다.
            </p>
            <label class="os-field">
              추가할 날짜
              <select v-model="activeDay" class="os-select">
                <option v-for="(_, index) in draft.days" :key="index" :value="index">{{ dayLabel(draft, index) }}</option>
              </select>
            </label>
            <button
              type="button"
              class="os-btn os-btn--primary os-btn--block"
              :disabled="draft.days[activeDay].includes(selected.name)"
              @click="addPlace(selected)"
            >
              {{ draft.days[activeDay].includes(selected.name) ? '이 날짜에 추가됨' : '선택한 날짜에 추가' }}
            </button>
            <p v-if="editorFeedback" class="os-alert os-alert--ok" role="status">{{ editorFeedback }}</p>
          </div>

          <div v-else class="os-empty os-panel doc-editor__placeholder">
            <OsIcon name="pin" :size="32" />
            <p>{{ recommended ? '이 날짜에 추천할 예시 관광지가 더 없어요.' : '목록에서 관광지를 선택해 주세요.' }}</p>
          </div>
        </section>

        <!-- Column 3: Day-by-day Document Sheet -->
        <section class="doc-editor__col doc-editor__schedule" aria-label="일차별 일정">
          <div class="doc-editor__col-head">
            <h2 id="journey-editor-schedule" tabindex="-1" class="os-heading">일차별 일정</h2>
            <span class="os-meta os-mono">{{ draft.days.length }}일 · {{ countStops(draft) }}곳</span>
          </div>

          <label class="os-field">
            여행 이름
            <input ref="titleField" v-model="draft.title" class="os-input" required maxlength="100">
          </label>

          <p v-if="scheduleFeedback" class="os-alert os-alert--info" role="status">{{ scheduleFeedback }}</p>

          <div class="doc-editor__scroll doc-editor__days">
            <fieldset
              v-for="(day, index) in draft.days"
              :key="index"
              class="os-group doc-day-card"
              :class="{ 'is-active': activeDay === index }"
              @dragover.prevent
              @drop="dropStop(index, day.length)"
            >
              <legend>
                <button
                  type="button"
                  class="doc-day-card__tab"
                  :aria-pressed="activeDay === index"
                  @click="activeDay = index"
                >
                  {{ dayLabel(draft, index) }}
                  <span class="os-mono">({{ day.length }}곳)</span>
                </button>
              </legend>

              <div class="doc-day-card__tools">
                <span class="os-meta">드래그 또는 버튼으로 순서 변경</span>
                <button
                  v-if="draft.days.length > 1"
                  type="button"
                  class="os-btn os-btn--danger os-btn--sm"
                  :aria-label="(index + 1) + '일차 삭제'"
                  :disabled="pendingDayDelete !== null"
                  @click="requestDayRemoval(index)"
                >
                  일차 삭제
                </button>
              </div>

              <div v-if="pendingDayDelete === index" class="os-alert doc-day-card__confirm">
                <div class="doc-day-card__confirm-body">
                  <p>이 일차와 관광지 {{ day.length }}곳을 삭제할까요? 이후 일정이 하루씩 앞당겨집니다.</p>
                  <div class="doc-day-card__confirm-actions">
                    <button type="button" class="os-btn os-btn--sm" @click="pendingDayDelete = null">취소</button>
                    <button type="button" class="os-btn os-btn--danger os-btn--sm" @click="removeDay(index)">일차 삭제 확인</button>
                  </div>
                </div>
              </div>

              <p v-if="!day.length" class="os-meta">아직 담은 관광지가 없어요.</p>

              <TransitionGroup v-else name="stop-glide" tag="div" class="doc-stop-list">
                <div
                  v-for="(name, item) in day"
                  :key="name"
                  class="doc-stop-item"
                  :class="{
                    'is-dragging': draggingStop?.day === index && draggingStop?.index === item,
                    'is-drag-over': dragOverStopKey === `${index}:${name}`,
                    'is-just-moved': movedStopKey === `${index}:${name}`,
                  }"
                  draggable="true"
                  @dragstart="startDragStop(index, item)"
                  @dragover.prevent="onDragOverStop(index, name)"
                  @dragleave="onDragLeaveStop($event, index, name)"
                  @drop.stop="dropStop(index, item)"
                  @dragend="endDragStop"
                >
                  <div class="doc-stop-item__row">
                    <OsIcon name="drag" :size="13" class="doc-stop-item__handle" />
                    <span class="doc-stop-item__name"><span class="os-mono">{{ item + 1 }}.</span> {{ name }}</span>
                    <div class="doc-stop-item__btns">
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :aria-label="name + ' 위로'"
                        :disabled="item === 0"
                        @click="reorder(index, item, -1)"
                      >↑</button>
                      <button
                        type="button"
                        class="os-btn os-btn--sm"
                        :aria-label="name + ' 아래로'"
                        :disabled="item === day.length - 1"
                        @click="reorder(index, item, 1)"
                      >↓</button>
                      <button
                        type="button"
                        class="os-btn os-btn--danger os-btn--sm"
                        :aria-label="name + ' 삭제'"
                        @click="removePlace(index, item)"
                      >삭제</button>
                    </div>
                  </div>
                  <select
                    v-if="draft.days.length > 1"
                    class="os-select doc-stop-item__move"
                    :aria-label="name + ' 날짜 이동'"
                    value=""
                    @change="transfer(index, item, $event)"
                  >
                    <option value="" disabled>날짜 이동</option>
                    <template v-for="(_, target) in draft.days" :key="target">
                      <option v-if="index !== target" :value="target" :disabled="draft.days[target].includes(name)">
                        {{ dayLabel(draft, target) }}
                      </option>
                    </template>
                  </select>
                </div>
              </TransitionGroup>
            </fieldset>

            <button
              type="button"
              class="os-btn os-btn--block"
              @click="draft.days.push([]); activeDay = draft.days.length - 1"
            >
              <OsIcon name="plus" :size="13" />
              일차 추가
            </button>
          </div>
        </section>
      </form>

      <footer class="os-statusbar">
        <span>문서 편집 중</span>
        <span>{{ draftChanged ? '저장되지 않은 변경사항 있음' : '변경사항 없음' }}</span>
        <span class="os-mono">{{ draft.days.length }}일 · {{ countStops(draft) }}곳</span>
      </footer>
    </template>

    <CuteTrashBin
      :dragging="draggingTripIndex !== null || draggingStop !== null"
      :dragging-label="draggingTripIndex !== null ? (savedTrips[draggingTripIndex]?.title || '') : (draggingStop ? (draft?.days?.[draggingStop.day]?.[draggingStop.index] || '') : '')"
      :deleted-label="deletedTripMsg"
      :can-undo="Boolean(lastDeletedTrip)"
      :always-open="Boolean(!draft && activeFolder && visible.length)"
      context-label="여행 일정"
      guide-text="삭제할 일정을 끌어달라냥!"
      @drop-item="deleteTripByDrop"
      @undo="undoDeleteTrip"
    />
  </div>
</template>

<style scoped>
.trips-app {
  position: relative;
}

.trips-toolbar {
  gap: 6px;
}

.trips-breadcrumb {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  font-size: var(--os-text-xs);
  max-width: 100%;
  overflow: hidden;
}

.trips-crumb {
  padding: 2px 4px;
  border: 0;
  border-radius: var(--os-radius-xs);
  background: transparent;
  color: var(--os-ink-2);
  font-weight: 600;
  white-space: nowrap;
}

.trips-crumb:hover {
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.trips-crumb.is-current,
.trips-crumb[aria-current='location'] {
  color: var(--os-ink);
  font-weight: 700;
}

.trips-crumb-sep {
  color: var(--os-ink-3);
}

.trips-view-toggle {
  display: inline-flex;
  gap: 3px;
}

.trips-banners {
  display: grid;
  gap: 8px;
  padding: 10px 14px 0;
}

.trips-shared {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  flex-wrap: wrap;
}

.trips-shared__info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.trips-split {
  grid-template-columns: 224px minmax(0, 1fr);
}

.trips-tree__label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.trips-tree__children {
  display: grid;
  gap: 2px;
  margin-top: 4px;
  padding-left: 14px;
}

.trips-tree__sep {
  border: 0;
  border-top: 1px solid var(--os-line);
  margin: 12px 0;
}

.trips-main {
  display: flex;
  flex-direction: column;
  gap: var(--os-s4);
}

/* Folder overview grid */
.folder-overview {
  display: grid;
  gap: var(--os-s3);
}

.folder-overview__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: var(--os-s3);
}

.folder-tile {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 18px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  color: var(--os-ink);
  transition: background var(--os-fast), border-color var(--os-fast);
}

.folder-tile:hover {
  background: var(--os-sky-50);
  border-color: var(--os-blue-400);
}

.folder-tile__name {
  font-size: var(--os-text-md);
  font-weight: 700;
}

/* Document browser — icon view & table view */
.doc-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(210px, 1fr));
  gap: var(--os-s3);
  list-style: none;
}

.doc-grid > li.is-dragging,
tr.is-dragging {
  opacity: 0.45;
}

.doc-tile {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  width: 100%;
  height: 100%;
  padding: 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  transition: background var(--os-fast), border-color var(--os-fast), box-shadow var(--os-fast);
}

.doc-tile:hover {
  background: var(--os-sky-25);
  border-color: var(--os-blue-400);
  box-shadow: var(--os-shadow-sm);
}

.doc-tile__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  width: 100%;
  gap: 8px;
}

.doc-tile__title {
  font-size: var(--os-text-md);
  font-weight: 700;
  color: var(--os-ink);
  word-break: keep-all;
}

.doc-table-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  background: transparent;
  font-weight: 600;
  color: var(--os-ink);
  text-align: left;
}

.doc-table-btn:hover {
  color: var(--os-blue-600);
  text-decoration: underline;
}

/* Document Viewer */
.doc-viewer {
  display: grid;
  gap: var(--os-s3);
}

.doc-viewer__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  flex-wrap: wrap;
}

.doc-viewer__title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.doc-viewer__title {
  margin-bottom: 2px;
}

.doc-viewer__actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.doc-viewer__tabs {
  padding: 0;
}

.doc-viewer__grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(260px, 1.15fr);
  gap: var(--os-s4);
  align-items: start;
}

.doc-viewer__schedule {
  display: grid;
  gap: var(--os-s3);
}

.doc-viewer__day {
  overflow: hidden;
}

.doc-viewer__day-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
  font-size: var(--os-text-sm);
}

.doc-viewer__empty-day {
  padding: 16px 12px;
}

.doc-viewer__stop {
  cursor: pointer;
}

.doc-viewer__order {
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: var(--os-radius-xs);
  background: var(--os-sky-200);
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
  font-weight: 700;
  flex: none;
}

.doc-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin: 0;
}

.doc-facts > div {
  display: grid;
  gap: 4px;
}

.doc-facts dt {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.doc-facts dd {
  margin: 0;
  font-weight: 700;
  font-size: var(--os-text-sm);
}

.doc-viewer__visit-link {
  justify-self: start;
}

.doc-viewer__map-col {
  display: grid;
  gap: var(--os-s3);
}

.doc-viewer__cover {
  margin: 0;
  overflow: hidden;
}

.doc-viewer__cover img {
  width: 100%;
  max-height: 150px;
  object-fit: cover;
}

/* Confirm dialog */
.trips-confirm-dialog {
  width: min(380px, 100%);
}

.trips-confirm-dialog__body {
  display: grid;
  gap: 14px;
}

.trips-confirm-dialog__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

/* Editor mode */
.editor-head-info {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.editor-head-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.doc-editor {
  display: grid;
  grid-template-columns: minmax(220px, 1fr) minmax(220px, 0.95fr) minmax(280px, 1.25fr);
  flex: 1;
  min-height: 0;
}

.doc-editor__col {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  padding: 12px 14px;
  border-right: 1px solid var(--os-line);
  overflow: hidden;
}

.doc-editor__col:last-child {
  border-right: 0;
}

.doc-editor__col-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.doc-editor__filters {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.doc-editor__scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.place-row__copy {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.doc-editor__detail {
  display: grid;
  gap: 12px;
  padding: 14px;
}

.doc-editor__detail-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.doc-editor__placeholder {
  flex: 1;
}

.doc-editor__days {
  display: grid;
  gap: 12px;
  align-content: start;
  padding-right: 2px;
}

.doc-day-card {
  display: grid;
  gap: 8px;
}

.doc-day-card.is-active {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.doc-day-card__tab {
  border: 0;
  background: transparent;
  padding: 0;
  color: inherit;
  font: inherit;
  cursor: pointer;
}

.doc-day-card__tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.doc-day-card__confirm-body {
  display: grid;
  gap: 8px;
  width: 100%;
}

.doc-day-card__confirm-actions {
  display: flex;
  gap: 6px;
}

.doc-stop-list {
  position: relative;
  display: grid;
  gap: 8px;
}

.doc-stop-item {
  display: grid;
  gap: 6px;
  padding: 7px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  cursor: grab;
  will-change: transform;
  transition: border-color 180ms ease, background 220ms ease, box-shadow 220ms ease, opacity 180ms ease;
}

.doc-stop-item:active {
  cursor: grabbing;
}

.doc-stop-item.is-dragging {
  opacity: 0.45;
  border-color: var(--os-blue-400);
}

.doc-stop-item.is-drag-over {
  border-color: var(--os-blue-500);
  background: linear-gradient(135deg, #f0f8ff 0%, #e9ffef 100%);
  box-shadow: inset 0 2px 0 var(--os-blue-400), 0 0 0 2px rgba(59, 130, 246, 0.16);
}

.doc-stop-item.is-just-moved {
  border-color: var(--os-blue-400);
  background: linear-gradient(135deg, #ffffff 0%, #eef7ff 60%, #f5ffda 100%);
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.18);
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

.doc-stop-item__row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.doc-stop-item__handle {
  color: var(--os-ink-3);
}

.doc-stop-item__name {
  flex: 1;
  font-size: var(--os-text-sm);
  font-weight: 600;
}

.doc-stop-item__btns {
  display: inline-flex;
  gap: 3px;
}

.doc-stop-item__move {
  min-height: 28px;
  padding: 3px 8px;
  font-size: var(--os-text-xs);
}

@media (max-width: 960px) {
  .doc-viewer__grid {
    grid-template-columns: 1fr;
  }
  .doc-editor {
    grid-template-columns: 1fr;
    overflow: auto;
  }
  .doc-editor__col {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    overflow: visible;
  }
  .doc-editor__scroll {
    max-height: 280px;
  }
}

@media (max-width: 720px) {
  .trips-split {
    grid-template-columns: 1fr;
  }
  .trips-sidebar {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    max-height: 210px;
  }
}
</style>
