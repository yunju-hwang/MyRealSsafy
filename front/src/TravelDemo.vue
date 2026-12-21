<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { communityPosts, courseBookmarks, deletePost, hiddenPosts, persistPosts, toggleCourseBookmark, toggleHiddenPost } from './communityData'
import { readLocal, savedTrips, writeLocal } from './planner/storage'
import { copyCourse, courseSnapshot } from './planner/courseSharing'
import { analyticsToday } from './analytics'
import LandmarkGlyph from './LandmarkGlyph.vue'
import { places } from './demoPlaces'
import { photoUrl } from './placePhotos'
import { accuracyLimit, checkVisit, landmarks, visitRadius } from './visitDemo'
import CuteTrashBin from './CuteTrashBin.vue'
import OsIcon from './os/OsIcon.vue'

const props = defineProps({ page: { type: String, required: true }, canModerate: Boolean })
const route = useRoute()
const router = useRouter()
const auth = useAuth()
const journal = computed(() => props.page === '/records')
const island = computed(() => props.page === '/island')
const cells = ref(readLocal('enjoytrip.island.v1', { 22: '한라산', 66: '남산타워' }))
const rewardsKey = 'enjoytrip.visit.rewards.v1'
const placedNames = Object.values(cells.value)
const owned = ref([...new Set([
  'hallasan', 'namsan',
  ...readLocal(rewardsKey, []),
  ...landmarks.filter(item => placedNames.includes(item.name)).map(item => item.id),
])])
const inventory = computed(() => landmarks.filter(item => owned.value.includes(item.id)))
const visitLandmarks = landmarks.filter(item => item.visit)
const records = ref(readLocal('enjoytrip.records.v1', [
  { id: 'seed-jeju', title: '제주에서 만난 아침', body: '성산일출봉에서 바라본 바다가 기억에 남아요.', date: '', category: '제주' },
]))
const iconFor = name => landmarks.find(item => item.name === name)?.icon || '◆'
const picked = ref('')
const moving = ref(null)
const islandTab = ref('inventory')
const inspectedId = ref('')
const inspectedLandmark = computed(() => landmarks.find(item => item.id === inspectedId.value) || landmarks[0])
const entry = ref(null)
const choosingCourse = ref(false)
const coursePickerButton = ref(null)
const composerTrigger = ref(null)
const composerError = ref('')
const importingCourse = ref(false)
const composerTitle = ref(null)
const active = ref('')
const pendingPostDeletion = ref(null)
const category = ref('전체')
const bookmarkedOnly = ref(false)
const query = ref('')
const showVisitPanel = ref(true)
const targetId = ref(visitLandmarks[0].id)
const target = computed(() => visitLandmarks.find(item => item.id === targetId.value))
const visitStatus = ref(null)
const checkingLocation = ref(false)
const demo = import.meta.env.DEV
let locationRequest = 0
const notice = ref('')
const draggingRecordId = ref('')
const lastDeletedRecord = ref(null)
const deletedRecordMsg = ref('')
let recordToastTimer = null

function startDragRecord(event, item) {
  draggingRecordId.value = item.id
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-trash', item.id)
    event.dataTransfer.setData('text/plain', item.id)
  }
}

function endDragRecord() {
  draggingRecordId.value = ''
}

function deleteRecordByDrop(payload) {
  const id = payload || draggingRecordId.value
  draggingRecordId.value = ''
  const index = records.value.findIndex(item => item.id === id)
  if (index < 0) return
  const [removed] = records.value.splice(index, 1)
  if (!writeLocal('enjoytrip.records.v1', records.value)) {
    records.value.splice(index, 0, removed)
    notice.value = '이 브라우저에서 일기를 삭제할 수 없습니다.'
    return
  }
  if (active.value === removed.id) active.value = ''
  lastDeletedRecord.value = { item: removed, index }
  deletedRecordMsg.value = `‘${removed.title}’ 일기를 버렸어요.`
  clearTimeout(recordToastTimer)
  recordToastTimer = setTimeout(() => {
    deletedRecordMsg.value = ''
  }, 4500)
}

function undoDeleteRecord() {
  if (!lastDeletedRecord.value) return
  const { item, index } = lastDeletedRecord.value
  const insertAt = Math.min(index, records.value.length)
  records.value.splice(insertAt, 0, item)
  if (!writeLocal('enjoytrip.records.v1', records.value)) {
    records.value.splice(insertAt, 1)
    notice.value = '이 브라우저에서 일기를 복구할 수 없습니다.'
    return
  }
  lastDeletedRecord.value = null
  deletedRecordMsg.value = ''
  clearTimeout(recordToastTimer)
}

const categories = ['전체', '여행 후기', '코스 추천', '질문']
const visiblePosts = computed(() => props.canModerate
  ? communityPosts
  : communityPosts.filter(post => !hiddenPosts.includes(post.id)))
const content = computed(() => {
  const search = query.value.trim().toLowerCase()
  return (journal.value ? records.value : visiblePosts.value).filter(item =>
    (journal.value || category.value === '전체' || item.category === category.value) &&
    (journal.value || !bookmarkedOnly.value || courseBookmarks.includes(item.id)) &&
    (item.title + ' ' + item.body + ' ' + item.category).toLowerCase().includes(search),
  )
})

const selectedEntry = computed(() => content.value.find(item => item.id === active.value))
function postPhoto(post) {
  const text = post.title + ' ' + post.body
  const place = places.find(item => item.name.length > 2 && text.includes(item.name))
    ?? places.find(item => post.course?.region === item.region)
  return place ? photoUrl(place.id) : null
}
const reader = ref(null)
async function openEntry(id) {
  pendingPostDeletion.value = null
  active.value = active.value === id ? '' : id
  if (!active.value || !journal.value) return
  entry.value = null
  await nextTick()
  const panel = reader.value
  if (panel && panel.getBoundingClientRect().top >= window.innerHeight - 60) {
    panel.focus({ preventScroll: true })
    panel.scrollIntoView({ block: 'start' })
  }
}

function changePostVisibility(post) {
  if (!props.canModerate) return
  if (!toggleHiddenPost(post.id)) {
    notice.value = '게시글 공개 상태를 저장할 수 없어요.'
    return
  }
  notice.value = hiddenPosts.includes(post.id) ? '이 브라우저에서 게시글을 숨겼어요.' : '이 브라우저에서 게시글을 다시 공개했어요.'
}

function confirmPostDeletion(post) {
  if (!props.canModerate || pendingPostDeletion.value !== post.id) return
  if (!deletePost(post.id)) {
    notice.value = '게시글을 삭제할 수 없어요.'
    return
  }
  pendingPostDeletion.value = null
  active.value = ''
  notice.value = '이 브라우저에서 게시글을 삭제했어요.'
}

const postPage = ref(1)
const postPageCount = computed(() => Math.max(1, Math.ceil(content.value.length / 8)))
const listedEntries = computed(() => journal.value ? content.value : content.value.slice((postPage.value - 1) * 8, postPage.value * 8))
watch([query, category, bookmarkedOnly, () => props.page], () => { postPage.value = 1 })
watch(postPageCount, count => { if (postPage.value > count) postPage.value = count })

watch(() => props.page, () => {
  entry.value = null
  active.value = ''
  category.value = '전체'
  bookmarkedOnly.value = false
  query.value = ''
  notice.value = ''
  islandTab.value = route.query.tab === 'inventory' ? 'inventory' : islandTab.value
})
watch(() => route.query.visit, id => {
  if (visitLandmarks.some(item => item.id === id)) {
    targetId.value = id
    showVisitPanel.value = true
  }
}, { immediate: true })
watch(() => route.query.tab, tab => {
  if (island.value && ['inventory', 'catalog'].includes(tab)) islandTab.value = tab
}, { immediate: true })
watch([targetId, () => props.page], () => {
  locationRequest++
  checkingLocation.value = false
  visitStatus.value = null
})
onBeforeUnmount(() => {
  locationRequest++
  clearTimeout(recordToastTimer)
})

function persistIsland() {
  notice.value = writeLocal('enjoytrip.island.v1', cells.value) ? '배치를 이 브라우저에 저장했어요.' : '이 브라우저에 배치를 저장할 수 없습니다.'
}
function useCell(cell) {
  if (cells.value[cell]) {
    moving.value = moving.value === cell ? null : cell
    picked.value = ''
  } else if (moving.value !== null) {
    cells.value[cell] = cells.value[moving.value]
    delete cells.value[moving.value]
    moving.value = null
    persistIsland()
  } else if (picked.value) {
    cells.value[cell] = picked.value
    picked.value = ''
    persistIsland()
  }
}
function recover() {
  delete cells.value[moving.value]
  moving.value = null
  persistIsland()
}

function applyLocation(coords, landmark, simulated = false) {
  const result = checkVisit(coords, landmark.visit)
  if (result.state !== 'within-range') { visitStatus.value = result; return }
  if (owned.value.includes(landmark.id)) {
    visitStatus.value = { ...result, state: 'already-earned', simulated }
    return
  }
  const next = [...owned.value, landmark.id]
  if (!writeLocal(rewardsKey, next)) {
    visitStatus.value = { ...result, state: 'storage-error' }
    return
  }
  owned.value = next
  visitStatus.value = { ...result, state: 'unlocked', simulated, reward: landmark.name }
}

function checkLocation() {
  const landmark = target.value
  if (!navigator.geolocation) { visitStatus.value = { state: 'unavailable' }; return }
  const request = ++locationRequest
  checkingLocation.value = true
  visitStatus.value = null
  navigator.geolocation.getCurrentPosition(
    position => {
      if (request !== locationRequest) return
      checkingLocation.value = false
      applyLocation(position.coords, landmark)
    },
    error => {
      if (request !== locationRequest) return
      checkingLocation.value = false
      visitStatus.value = { state: error.code === 1 ? 'denied' : error.code === 3 ? 'timeout' : 'unavailable' }
    },
    { timeout: 10000, maximumAge: 0, enableHighAccuracy: true },
  )
}

function tryDemo() {
  if (!demo || checkingLocation.value) return
  const landmark = target.value
  applyLocation({ ...landmark.visit, accuracy: 20 }, landmark, true)
}

const statusText = computed(() => {
  const result = visitStatus.value
  if (!result) return ''
  return {
    'too-far': '기준 지점에서 200m를 벗어났어요. 관광지에 더 가까이 이동해 주세요.',
    inaccurate: '위치 정확도가 100m를 넘어요. 하늘이 트인 곳에서 다시 확인해 주세요.',
    denied: '위치 권한을 허용한 뒤 다시 확인해 주세요.',
    timeout: '위치를 확인하는 데 시간이 오래 걸렸어요. 다시 시도해 주세요.',
    unavailable: '기기 위치를 확인할 수 없어요.',
    'storage-error': '이 브라우저에 보상을 저장할 수 없어요.',
    'already-earned': '200m 이내예요. 이미 받은 랜드마크라 추가 보상은 없어요.',
    unlocked: (result.simulated ? '예시 방문 확인 · ' : '200m 이내 확인 · ') + result.reward + ' 잠금 해제!',
  }[result.state]
})

function loginForCommunity(query, course = null) {
  const next = router.resolve({ path: '/community', query: { ...route.query, ...query } }).fullPath
  return router.push({ path: '/login', query: { next }, state: { courseDraft: course } })
}

async function newEntry(course = null) {
  if (!journal.value && !auth.member) return loginForCommunity({ compose: '1' }, course)
  if (entry.value) {
    composerTitle.value?.focus()
    return
  }
  entry.value = { title: course?.title ?? '', body: '', category: course ? '코스 추천' : journal.value ? '' : '여행 후기', course }
  choosingCourse.value = false
  composerError.value = ''
  notice.value = ''
  await nextTick()
  composerTitle.value?.focus()
}
async function closeCoursePicker() {
  choosingCourse.value = false
  await nextTick()
  coursePickerButton.value?.focus()
}
function attachCourse(trip) {
  entry.value.course = courseSnapshot(trip)
  closeCoursePicker()
}
async function cancelEntry() {
  entry.value = null
  await nextTick()
  composerTrigger.value?.focus()
}
async function importCourse(course) {
  if (importingCourse.value) return
  const trip = copyCourse(course)
  if (!trip) {
    notice.value = '일정을 내 여행에 저장할 수 없어요. 다시 시도해 주세요.'
    return
  }
  importingCourse.value = true
  try {
    await router.push({ path: '/trips', query: { trip: trip.plannerId } })
  } finally {
    importingCourse.value = false
  }
}
watch(() => route.fullPath, () => {
  if (route.path !== '/community') return
  if (typeof route.query.post === 'string') active.value = route.query.post
  const course = router.options.history.state.courseDraft
  if (course || (route.query.compose === '1' && auth.member)) {
    const { compose, ...query } = route.query
    if (compose) router.replace({ path: route.path, query, state: { courseDraft: null } })
    else router.options.history.replace(route.fullPath, { courseDraft: null })
    newEntry(course)
  }
}, { immediate: true })

function saveEntry() {
  if (!journal.value && !auth.member) return loginForCommunity({ compose: '1' }, entry.value?.course)
  const { title, body, category: group, course } = entry.value
  if (!title.trim() || !body.trim()) {
    composerError.value = '제목과 내용을 입력해 주세요.'
    return
  }
  const item = { id: globalThis.crypto.randomUUID(), title: title.trim(), body: body.trim(), category: group.trim(), date: analyticsToday(), likes: 0, liked: false }
  let saved
  if (journal.value) {
    records.value.unshift(item)
    saved = writeLocal('enjoytrip.records.v1', records.value)
  } else {
    if (course) item.course = course
    communityPosts.unshift(item)
    saved = persistPosts()
    if (!saved) communityPosts.shift()
  }
  if (!saved) {
    if (journal.value) records.value.shift()
    composerError.value = '글을 저장할 수 없어요. 입력한 내용은 남아 있어요.'
    return
  }
  query.value = ''
  category.value = '전체'
  bookmarkedOnly.value = false
  postPage.value = 1
  active.value = item.id
  entry.value = null
  notice.value = '이 브라우저에 저장했어요.'
}

function like(post) {
  if (!auth.member) return loginForCommunity({ post: post.id })
  post.liked = !post.liked
  post.likes += post.liked ? 1 : -1
  persistPosts()
}
</script>

<template>
  <!-- ═══════════════ ISLAND MODE (/island) ═══════════════ -->
  <div v-if="island" class="os-app isl-app">
    <div class="os-toolbar">
      <span class="os-badge os-badge--blue os-mono">{{ Object.keys(cells).length }} / 100칸 사용</span>
      <span class="os-meta" role="status">
        {{ moving !== null ? cells[moving] + '을(를) 옮길 빈 칸을 선택하세요.' : picked ? picked + '을(를) 배치할 빈 칸을 선택하세요.' : '보관함에서 랜드마크를 고르거나, 배치된 랜드마크를 선택해 옮겨보세요.' }}
      </span>
      <span class="os-toolbar__spacer"/>
      <button v-if="moving !== null" type="button" class="os-btn os-btn--sm" @click="recover">선택한 오브젝트 회수</button>
    </div>
    <p v-if="notice" class="os-alert os-alert--info td-notice" role="status">{{ notice }}</p>

    <div class="os-split isl-split">
      <section class="os-content isl-board-pane">
        <div class="os-well isl-board-well" :class="{ 'is-placing': picked || moving !== null }">
          <div class="isl-cols os-mono" aria-hidden="true">
            <span v-for="n in 10" :key="n">{{ n }}</span>
          </div>
          <div class="isl-body">
            <div class="isl-rows os-mono" aria-hidden="true">
              <span v-for="letter in 'ABCDEFGHIJ'" :key="letter">{{ letter }}</span>
            </div>
            <div class="isl-grid">
              <button
                v-for="cell in 100"
                :key="cell"
                type="button"
                class="isl-cell"
                :class="{ 'is-occupied': Boolean(cells[cell]), 'is-moving': moving === cell }"
                :aria-label="Math.floor((cell - 1) / 10) + 1 + '행 ' + ((cell - 1) % 10 + 1) + '열 ' + (cells[cell] || '빈 칸')"
                :aria-pressed="moving === cell"
                :title="cells[cell]"
                @click="useCell(cell)"
              >
                <LandmarkGlyph
                  v-if="cells[cell] && landmarks.find(item => item.name === cells[cell])"
                  :landmark="landmarks.find(item => item.name === cells[cell]).id"
                />
                <span v-else-if="cells[cell]">{{ iconFor(cells[cell]) }}</span>
              </button>
            </div>
          </div>
        </div>
      </section>

      <aside class="os-sidebar isl-side">
        <div class="os-panel isl-summary">
          <div><span class="os-meta">수집</span><strong class="os-mono">{{ inventory.length }} / {{ landmarks.length }}</strong></div>
          <div><span class="os-meta">지역</span><strong class="os-mono">{{ new Set(inventory.map(item => item.region)).size }}곳</strong></div>
          <div><span class="os-meta">남음</span><strong class="os-mono">{{ landmarks.length - inventory.length }}개</strong></div>
        </div>

        <nav class="os-tabs isl-tabs" aria-label="랜드마크 메뉴">
          <button type="button" class="os-tab" :aria-pressed="islandTab === 'inventory'" :class="{ 'is-active': islandTab === 'inventory' }" @click="islandTab = 'inventory'">보관함</button>
          <button type="button" class="os-tab" :aria-pressed="islandTab === 'catalog'" :class="{ 'is-active': islandTab === 'catalog' }" @click="islandTab = 'catalog'">랜드마크 도감</button>
        </nav>

        <div class="os-well isl-list-well remaining-landmarks">
          <template v-if="islandTab === 'inventory'">
            <button
              v-for="item in inventory"
              :key="item.id"
              type="button"
              class="os-row isl-item"
              :aria-pressed="picked === item.name"
              :disabled="Object.values(cells).includes(item.name)"
              @click="picked = picked === item.name ? '' : item.name; moving = null; inspectedId = item.id"
            >
              <LandmarkGlyph :landmark="item.id" class="isl-glyph"/>
              <span class="isl-item-copy">
                <strong>{{ item.name }}</strong>
                <small class="os-meta">{{ Object.values(cells).includes(item.name) ? '배치됨' : '배치 가능' }}</small>
              </span>
            </button>
          </template>
          <template v-else>
            <article
              v-for="item in landmarks"
              :key="item.id"
              class="os-row isl-catalog-row"
              :class="{ 'is-locked': !owned.includes(item.id) }"
            >
              <button
                type="button"
                class="isl-catalog-btn"
                :aria-pressed="inspectedLandmark.id === item.id"
                @click="inspectedId = item.id"
              >
                <LandmarkGlyph :landmark="item.id" :locked="!owned.includes(item.id)" class="isl-glyph"/>
                <span class="isl-item-copy">
                  <strong>{{ item.name }}</strong>
                  <small class="os-meta">{{ !owned.includes(item.id) && item.visit ? item.visit.name + ' · 반경 ' + visitRadius + 'm' : item.region }}</small>
                </span>
              </button>
              <RouterLink
                v-if="!owned.includes(item.id) && item.visit"
                :to="{ path: '/records', query: { visit: item.id }, hash: '#visit-check' }"
                class="os-btn os-btn--sm"
                :aria-label="item.visit.name + ' 방문 인증'"
              >
                인증
              </RouterLink>
              <span v-else class="os-badge" :class="owned.includes(item.id) ? 'os-badge--green' : ''">
                {{ owned.includes(item.id) ? '획득' : '미획득' }}
              </span>
            </article>
          </template>
        </div>

        <section class="os-panel isl-detail" aria-label="선택한 랜드마크 상세">
          <LandmarkGlyph :landmark="inspectedLandmark.id" :locked="!owned.includes(inspectedLandmark.id)" class="isl-glyph-lg"/>
          <div>
            <strong>{{ inspectedLandmark.name }}</strong>
            <p class="os-meta">{{ inspectedLandmark.region }} · {{ owned.includes(inspectedLandmark.id) ? '수집 완료' : '미수집' }}</p>
          </div>
        </section>
      </aside>
    </div>
  </div>

  <!-- ═══════════════ RECORDS MODE (/records) — Travel Logbook ═══════════════ -->
  <div v-else-if="journal" class="os-app rec-app">
    <div class="os-toolbar">
      <RouterLink class="os-btn os-btn--sm os-btn--ghost" to="/desktop">
        <OsIcon name="back" :size="14"/>
        <span>내 여행 공간</span>
      </RouterLink>
      <label class="os-search rec-search">
        <OsIcon name="search" :size="14"/>
        <span class="sr-only">여행 일기 검색</span>
        <input v-model="query" class="os-input" type="search" placeholder="일기 제목·내용 검색">
      </label>
      <span class="os-toolbar__spacer"/>
      <button
        type="button"
        class="os-btn os-btn--sm"
        :aria-pressed="showVisitPanel"
        @click="showVisitPanel = !showVisitPanel"
      >
        <OsIcon name="location" :size="14"/>
        <span>GPS 방문 인증</span>
      </button>
      <button ref="composerTrigger" type="button" class="os-btn os-btn--sm os-btn--primary" @click="newEntry()">
        <OsIcon name="plus" :size="14"/>
        <span>여행 일기 작성</span>
      </button>
    </div>

    <p v-if="notice" class="os-alert os-alert--info td-notice" role="status">{{ notice }}</p>

    <div class="os-split rec-split">
      <aside class="os-sidebar rec-list-pane" aria-label="여행 일기 목록">
        <div class="rec-pane-header">
          <span class="os-sidebar__title">나의 여행 일기</span>
          <span class="os-badge os-mono">{{ content.length }}</span>
        </div>

        <div class="os-well rec-list-well">
          <div v-if="!content.length" class="os-empty rec-empty">
            <p>조건에 맞는 일기가 없어요.</p>
            <button v-if="query" type="button" class="os-btn os-btn--sm" @click="query = ''">전체 보기</button>
          </div>
          <ul v-else class="os-list">
            <li
              v-for="item in listedEntries"
              :key="item.id"
              :class="{ 'is-dragging': draggingRecordId === item.id }"
              draggable="true"
              @dragstart="startDragRecord($event, item)"
              @dragend="endDragRecord()"
            >
              <button
                type="button"
                class="os-row rec-entry-row"
                :class="{ 'is-selected': active === item.id }"
                aria-controls="tripbit-reader"
                :aria-expanded="active === item.id"
                @click="openEntry(item.id)"
              >
                <div class="rec-entry-top">
                  <span class="os-badge os-badge--blue">{{ item.category || '여행 일기' }}</span>
                  <span class="os-meta os-mono">{{ item.date || '예시' }}</span>
                </div>
                <strong class="rec-entry-title">{{ item.title }}</strong>
                <span class="rec-entry-excerpt">{{ item.body }}</span>
              </button>
            </li>
          </ul>
        </div>
      </aside>

      <div class="os-content rec-main">
        <!-- Editor -->
        <section v-if="entry" class="os-panel rec-editor" aria-label="새 여행 일기 작성">
          <div class="rec-sheet-head">
            <h2>새 여행 일기</h2>
            <button type="button" class="os-btn os-btn--sm os-btn--ghost" @click="cancelEntry">닫기</button>
          </div>
          <form class="rec-form" @submit.prevent="saveEntry">
            <div class="rec-form-row">
              <label class="os-field">
                <span>제목</span>
                <input ref="composerTitle" v-model="entry.title" class="os-input" required maxlength="100" placeholder="기억하고 싶은 여행의 제목">
              </label>
              <label class="os-field">
                <span>여행지</span>
                <input v-model="entry.category" class="os-input" maxlength="40" placeholder="예: 제주">
              </label>
            </div>
            <label class="os-field">
              <span>내용</span>
              <textarea v-model="entry.body" class="os-textarea rec-textarea" required maxlength="2000" placeholder="그날의 풍경과 느낌을 기록해 보세요."></textarea>
            </label>
            <p v-if="composerError" class="os-alert" role="alert">{{ composerError }}</p>
            <div class="rec-actions">
              <button class="os-btn os-btn--primary">일기 저장</button>
              <button type="button" class="os-btn" @click="cancelEntry">취소</button>
            </div>
          </form>
        </section>

        <!-- Reader -->
        <section v-else id="tripbit-reader" ref="reader" tabindex="-1" class="os-panel rec-reader" aria-label="선택한 글">
          <template v-if="selectedEntry">
            <div class="rec-sheet-head">
              <div class="rec-reader-meta">
                <span class="os-badge os-badge--blue">{{ selectedEntry.category || '여행 일기' }}</span>
                <span class="os-meta os-mono">{{ selectedEntry.date || '예시 기록' }}</span>
              </div>
              <h2 class="rec-reader-title">{{ selectedEntry.title }}</h2>
            </div>
            <div class="rec-reader-body">
              <p>{{ selectedEntry.body }}</p>
            </div>
          </template>
          <div v-else class="os-empty">
            <OsIcon name="records" :size="40"/>
            <p>목록에서 읽을 글을 선택하거나 새 여행 일기를 작성해 보세요.</p>
          </div>
        </section>

        <!-- GPS Visit Check Utility Sub-window -->
        <section v-show="showVisitPanel" id="visit-check" class="os-subwindow rec-visit" aria-label="방문 위치 확인">
          <header class="os-subwindow__bar">
            <span>GPS 방문 위치 확인</span>
            <span class="os-mono rec-visit-radius">R={{ visitRadius }}m · ACC≤{{ accuracyLimit }}m</span>
          </header>
          <div class="os-subwindow__body rec-visit-body">
            <p class="os-meta">
              관광지 기준점에서 {{ visitRadius }}m 이내, GPS 정확도 {{ accuracyLimit }}m 이하이면 랜드마크를 해금합니다.
            </p>
            <div class="rec-visit-controls">
              <label class="os-field rec-visit-select">
                <span>방문 관광지</span>
                <select v-model="targetId" class="os-select" :disabled="checkingLocation">
                  <option v-for="item in visitLandmarks" :key="item.id" :value="item.id">
                    {{ item.visit.name }}
                  </option>
                </select>
              </label>
              <div class="rec-visit-reward">
                <span class="os-meta">획득 랜드마크</span>
                <div class="rec-visit-reward__val">
                  <strong>{{ target.name }}</strong>
                  <span v-if="owned.includes(target.id)" class="os-badge os-badge--green">획득 완료</span>
                  <span v-else class="os-badge">미획득</span>
                </div>
              </div>
            </div>
            <div class="rec-actions">
              <button type="button" class="os-btn os-btn--primary" :disabled="checkingLocation" @click="checkLocation">
                <OsIcon name="location" :size="14"/>
                <span>{{ checkingLocation ? 'GPS 위치 확인 중…' : 'GPS 방문 인증' }}</span>
              </button>
              <button v-if="demo" type="button" class="os-btn" :disabled="checkingLocation" @click="tryDemo">예시 위치로 체험</button>
            </div>
            <div
              v-if="visitStatus"
              class="os-well visit-outcome"
              :class="{
                'is-ok': ['unlocked', 'already-earned'].includes(visitStatus.state),
                'is-warn': ['too-far', 'inaccurate', 'denied', 'timeout', 'unavailable', 'storage-error'].includes(visitStatus.state),
              }"
              :data-state="visitStatus.state"
              role="status"
            >
              <strong>{{ statusText }}</strong>
              <p v-if="visitStatus.distance !== undefined" class="os-mono">
                DIST {{ Math.round(visitStatus.distance) }}m · ACC {{ Math.round(visitStatus.accuracy) }}m
              </p>
              <RouterLink
                v-if="['unlocked', 'already-earned'].includes(visitStatus.state)"
                :to="{ path: '/island', query: { tab: 'inventory' } }"
                class="os-btn os-btn--sm"
              >
                보관함에서 확인 →
              </RouterLink>
            </div>
            <p class="os-hint">시연용 기준 좌표입니다. 확인 결과와 보상은 이 브라우저에서만 사용합니다.</p>
          </div>
        </section>
      </div>
    </div>

    <CuteTrashBin
      :dragging="Boolean(draggingRecordId)"
      :deleted-label="deletedRecordMsg"
      :can-undo="Boolean(lastDeletedRecord)"
      :always-open="Boolean(records.length)"
      context-label="여행 기록"
      guide-text="삭제할 기록을 여기에 버려요!"
      @drop-item="deleteRecordByDrop"
      @undo="undoDeleteRecord"
    />
  </div>

  <!-- ═══════════════ COMMUNITY MODE (/community) — Newsgroup Client ═══════════════ -->
  <div v-else class="os-app comm-app">
    <nav class="os-tabs comm-tabs" aria-label="게시글 분류">
      <button
        v-for="item in categories"
        :key="item"
        type="button"
        class="os-tab"
        :class="{ 'is-active': !bookmarkedOnly && category === item }"
        :aria-pressed="!bookmarkedOnly && category === item"
        @click="category = item; bookmarkedOnly = false"
      >
        {{ item }}
      </button>
      <button
        type="button"
        class="os-tab"
        :class="{ 'is-active': bookmarkedOnly }"
        :aria-pressed="bookmarkedOnly"
        @click="category = '전체'; bookmarkedOnly = !bookmarkedOnly"
      >
        <OsIcon name="star" :size="13"/>
        <span>북마크한 코스</span>
      </button>
    </nav>

    <div class="os-toolbar">
      <label class="os-search comm-search">
        <OsIcon name="search" :size="14"/>
        <span class="sr-only">게시글 검색</span>
        <input v-model="query" class="os-input" type="search" placeholder="제목 또는 본문 검색">
      </label>
      <span class="os-meta os-mono">{{ content.length }}건</span>
      <span class="os-toolbar__spacer"/>
      <button ref="composerTrigger" type="button" class="os-btn os-btn--sm os-btn--primary" @click="newEntry()">
        <OsIcon name="edit" :size="13"/>
        <span>글 쓰기</span>
      </button>
    </div>

    <p v-if="notice" class="os-alert os-alert--info td-notice" role="status">{{ notice }}</p>

    <div class="comm-panes">
      <!-- Thread list (Explorer details style) -->
      <section class="comm-list-pane" aria-label="게시글 목록">
        <div class="comm-list-head" aria-hidden="true">
          <span>분류</span>
          <span>제목</span>
          <span class="comm-col-meta">날짜 / 추천</span>
        </div>

        <div class="comm-list-scroll">
          <div v-if="!content.length" class="os-empty">
            <p>{{ bookmarkedOnly ? '북마크한 코스가 없어요.' : '조건에 맞는 글이 없어요.' }}</p>
            <button
              v-if="query || bookmarkedOnly || category !== '전체'"
              type="button"
              class="os-btn os-btn--sm"
              @click="query = ''; category = '전체'; bookmarkedOnly = false"
            >
              전체 글 보기
            </button>
          </div>
          <ul v-else class="os-list">
            <li v-for="item in listedEntries" :key="item.id">
              <button
                type="button"
                class="os-row console-dispatch comm-thread-row"
                :class="{ 'is-selected': active === item.id, 'is-hidden-post': canModerate && hiddenPosts.includes(item.id) }"
                :data-category="item.category"
                :aria-controls="active === item.id ? 'community-post-' + item.id : undefined"
                :aria-expanded="active === item.id"
                @click="openEntry(item.id)"
              >
                <span class="comm-row-badges">
                  <span class="os-badge os-badge--blue">{{ item.category }}</span>
                  <span v-if="item.course" class="os-badge os-badge--green">코스</span>
                  <span v-if="canModerate && hiddenPosts.includes(item.id)" class="os-badge os-badge--coral">숨김</span>
                </span>
                <span class="comm-row-main">
                  <strong class="comm-row-title">{{ item.title }}</strong>
                  <span class="comm-row-excerpt">{{ item.body }}</span>
                </span>
                <span class="comm-row-meta os-mono">
                  <small>{{ item.date || '예시' }}</small>
                  <span :class="{ 'is-liked': item.liked }">{{ item.liked ? '♥' : '♡' }} {{ item.likes }}</span>
                </span>
              </button>
            </li>
          </ul>
        </div>

        <nav v-if="postPageCount > 1" class="os-statusbar comm-pagination" aria-label="게시글 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="postPage === 1" aria-label="이전 게시글 페이지" @click="postPage--">‹</button>
          <span class="os-mono">{{ postPage }} / {{ postPageCount }}</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="postPage === postPageCount" aria-label="다음 게시글 페이지" @click="postPage++">›</button>
        </nav>
      </section>

      <!-- Reading pane -->
      <section class="comm-reading-pane" aria-label="게시글 본문">
        <article v-if="selectedEntry" :id="'community-post-' + selectedEntry.id" class="comm-article">
          <header class="comm-article-head">
            <div class="comm-article-tags">
              <span class="os-badge os-badge--blue">{{ selectedEntry.category }}</span>
              <span v-if="selectedEntry.course" class="os-badge os-badge--green">코스 포함</span>
              <span v-if="canModerate && hiddenPosts.includes(selectedEntry.id)" class="os-badge os-badge--coral">숨김 처리됨</span>
              <span class="os-meta os-mono">{{ selectedEntry.date || '예시 게시글' }}</span>
            </div>
            <h2 class="comm-article-title">{{ selectedEntry.title }}</h2>
          </header>

          <div class="comm-article-body">
            <img v-if="postPhoto(selectedEntry)" class="comm-article-photo" :src="postPhoto(selectedEntry)" alt="">
            <p class="comm-article-text">{{ selectedEntry.body }}</p>

            <fieldset v-if="selectedEntry.course" class="os-group comm-course-box">
              <legend>첨부된 여행 코스 · {{ selectedEntry.course.title }}</legend>
              <ol class="comm-course-days">
                <li v-for="(day, index) in selectedEntry.course.days" :key="index">
                  <span class="os-badge os-mono">DAY {{ index + 1 }}</span>
                  <span>{{ day.join(' → ') || '등록된 장소 없음' }}</span>
                </li>
              </ol>
              <div class="comm-article-actions">
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="courseBookmarks.includes(selectedEntry.id)"
                  @click="notice = toggleCourseBookmark(selectedEntry.id) ? '' : '북마크를 저장할 수 없어요.'"
                >
                  <OsIcon name="star" :size="13"/>
                  <span>{{ courseBookmarks.includes(selectedEntry.id) ? '북마크 해제' : '코스 북마크' }}</span>
                </button>
                <button
                  type="button"
                  class="os-btn os-btn--sm os-btn--primary"
                  :disabled="importingCourse"
                  @click="importCourse(selectedEntry.course)"
                >
                  내 일정으로 가져오기 →
                </button>
              </div>
            </fieldset>
          </div>

          <footer class="comm-article-foot">
            <button type="button" class="os-chip" :aria-pressed="selectedEntry.liked" @click="like(selectedEntry)">
              {{ selectedEntry.liked ? '♥' : '♡' }} 좋아요 {{ selectedEntry.likes }}
            </button>

            <div v-if="canModerate" class="comm-moderation" role="group" aria-label="게시글 관리">
              <template v-if="pendingPostDeletion === selectedEntry.id">
                <span class="os-meta">이 게시글을 삭제할까요?</span>
                <button type="button" class="os-btn os-btn--sm" @click="pendingPostDeletion = null">취소</button>
                <button type="button" class="os-btn os-btn--sm os-btn--danger" @click="confirmPostDeletion(selectedEntry)">삭제 확인</button>
              </template>
              <template v-else>
                <button type="button" class="os-btn os-btn--sm" @click="changePostVisibility(selectedEntry)">
                  {{ hiddenPosts.includes(selectedEntry.id) ? '다시 공개' : '숨기기' }}
                </button>
                <button type="button" class="os-btn os-btn--sm os-btn--danger" @click="pendingPostDeletion = selectedEntry.id">삭제</button>
              </template>
            </div>
          </footer>
        </article>

        <div v-else class="os-empty comm-empty-reader">
          <OsIcon name="community" :size="40"/>
          <p>목록에서 게시글을 선택하면 이곳에 내용이 표시됩니다.</p>
        </div>
      </section>
    </div>

    <!-- Compose Dialog Sub-window -->
    <div v-if="entry" class="os-backdrop" @click.self="cancelEntry">
      <section class="os-subwindow comm-compose-win" role="dialog" aria-modal="true" aria-label="새 게시글 작성">
        <header class="os-subwindow__bar">
          <span>새 게시글 작성</span>
          <button type="button" class="os-btn os-btn--sm os-btn--ghost comm-close-btn" aria-label="닫기" @click="cancelEntry">
            <OsIcon name="close" :size="12"/>
          </button>
        </header>
        <div class="os-subwindow__body">
          <form class="comm-compose-form" @submit.prevent="saveEntry">
            <div class="comm-compose-row">
              <label class="os-field">
                <span>카테고리</span>
                <select v-model="entry.category" class="os-select">
                  <option v-for="item in categories.slice(1)" :key="item">{{ item }}</option>
                </select>
              </label>
              <label class="os-field">
                <span>제목</span>
                <input ref="composerTitle" v-model="entry.title" class="os-input" required maxlength="100" placeholder="게시글 제목을 입력하세요">
              </label>
            </div>

            <label class="os-field">
              <span>내용</span>
              <textarea v-model="entry.body" class="os-textarea comm-compose-textarea" required maxlength="2000" placeholder="여행 후기, 추천 코스, 궁금한 점을 자유롭게 적어 주세요."></textarea>
            </label>

            <div class="comm-attach-area">
              <button
                ref="coursePickerButton"
                type="button"
                class="os-btn os-btn--sm"
                :aria-expanded="choosingCourse"
                aria-controls="community-course-picker"
                @click="choosingCourse = !choosingCourse"
                @keydown.esc.stop="closeCoursePicker"
              >
                <OsIcon name="route" :size="13"/>
                <span>{{ entry.course ? '첨부 일정 변경' : '내 여행 일정 첨부' }}</span>
              </button>

              <div
                v-show="choosingCourse"
                id="community-course-picker"
                class="os-well comm-course-picker"
                role="group"
                aria-label="첨부할 여행 일정"
                @keydown.esc.stop="closeCoursePicker"
              >
                <div v-if="savedTrips.length" class="comm-course-options">
                  <button
                    v-for="(trip, index) in savedTrips"
                    :key="trip.plannerId ?? index"
                    type="button"
                    class="os-row comm-course-opt"
                    @click="attachCourse(trip)"
                  >
                    <strong>{{ trip.title }}</strong>
                    <span class="os-meta">{{ trip.region || '지역 미정' }} · {{ trip.start || '날짜 미정' }} · {{ trip.days.length }}일</span>
                  </button>
                </div>
                <p v-else class="os-meta comm-course-empty">첨부할 일정이 없어요. 내 여행에서 일정을 먼저 저장해 주세요.</p>
              </div>

              <fieldset v-if="entry.course" class="os-group comm-course-box">
                <legend>첨부 일정 · {{ entry.course.title }} ({{ entry.course.days.length }}일)</legend>
                <ol class="comm-course-days">
                  <li v-for="(day, index) in entry.course.days" :key="index">
                    <span class="os-badge os-mono">DAY {{ index + 1 }}</span>
                    <span>{{ day.join(' → ') || '등록된 장소 없음' }}</span>
                  </li>
                </ol>
                <button type="button" class="os-btn os-btn--sm" @click="entry.course = null">일정 첨부 해제</button>
              </fieldset>
            </div>

            <p v-if="composerError" class="os-alert" role="alert">{{ composerError }}</p>

            <div class="comm-compose-foot">
              <button type="button" class="os-btn" @click="cancelEntry">취소</button>
              <button class="os-btn os-btn--primary">게시글 저장</button>
            </div>
          </form>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.td-notice {
  margin: 8px 12px 0;
  flex: none;
}

/* ═══════════════ RECORDS ═══════════════ */
.rec-search {
  width: min(260px, 100%);
}

.rec-split {
  grid-template-columns: 290px minmax(0, 1fr);
}

.rec-list-pane {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rec-pane-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.rec-list-well {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.rec-empty {
  padding: 24px 12px;
}

.rec-entry-row {
  flex-direction: column;
  align-items: stretch;
  gap: 4px;
}

.rec-entry-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.rec-entry-title {
  font-size: var(--os-text-sm);
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rec-entry-excerpt {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.is-dragging {
  opacity: 0.45;
}

.rec-main {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.rec-reader,
.rec-editor {
  padding: 16px 18px;
  display: grid;
  gap: 12px;
}

.rec-sheet-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--os-line-soft);
}

.rec-reader-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
}

.rec-reader-title {
  font-size: var(--os-text-lg);
}

.rec-reader-body {
  white-space: pre-wrap;
  line-height: 1.7;
  color: var(--os-ink);
  min-height: 100px;
}

.rec-form {
  display: grid;
  gap: 12px;
}

.rec-form-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 160px;
  gap: 10px;
}

.rec-textarea {
  min-height: 140px;
}

.rec-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.rec-visit {
  box-shadow: var(--os-shadow-sm);
}

.rec-visit-radius {
  font-size: var(--os-text-xs);
  opacity: 0.9;
}

.rec-visit-body {
  display: grid;
  gap: 10px;
}

.rec-visit-controls {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  align-items: end;
}

.rec-visit-reward {
  display: grid;
  gap: 4px;
  padding: 6px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
}

.rec-visit-reward__val {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: var(--os-text-sm);
}

.visit-outcome {
  display: grid;
  gap: 6px;
  padding: 10px 12px;
  font-size: var(--os-text-sm);
}

.visit-outcome.is-ok {
  border-color: #b8ddb6;
  background: var(--os-grass-soft);
  color: #26642b;
}

.visit-outcome.is-warn {
  border-color: #f2b9b9;
  background: var(--os-coral-soft);
  color: #9b2c2c;
}

/* ═══════════════ COMMUNITY ═══════════════ */
.comm-tabs {
  padding-top: 6px;
  background: var(--os-sky-50);
  flex: none;
}

.comm-search {
  width: min(280px, 100%);
}

.comm-panes {
  display: grid;
  grid-template-columns: minmax(320px, 1.05fr) minmax(0, 1fr);
  flex: 1;
  min-height: 0;
}

.comm-list-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-right: 1px solid var(--os-line);
  background: var(--os-white);
}

.comm-list-head {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr) 92px;
  gap: 10px;
  padding: 6px 12px;
  border-bottom: 1px solid var(--os-line-strong);
  background: var(--os-sky-50);
  color: var(--os-ink-2);
  font-size: var(--os-text-xs);
  font-weight: 700;
}

.comm-col-meta {
  text-align: right;
}

.comm-list-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.comm-thread-row {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr) 92px;
  gap: 10px;
  align-items: start;
}

.comm-thread-row.is-hidden-post {
  opacity: 0.65;
}

.comm-row-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.comm-row-main {
  min-width: 0;
  display: grid;
  gap: 2px;
}

.comm-row-title {
  font-size: var(--os-text-sm);
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.comm-row-excerpt {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.comm-row-meta {
  display: grid;
  justify-items: end;
  gap: 2px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.comm-row-meta .is-liked {
  color: var(--os-coral);
  font-weight: 700;
}

.comm-pagination {
  justify-content: center;
  gap: 10px;
  padding: 6px 12px;
}

.comm-pagination > * + *::before {
  display: none;
}

.comm-reading-pane {
  min-height: 0;
  overflow: auto;
  padding: 16px 18px;
  background: var(--os-paper);
}

.comm-article {
  display: grid;
  gap: 14px;
}

.comm-article-head {
  display: grid;
  gap: 6px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--os-line);
}

.comm-article-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.comm-article-title {
  font-size: var(--os-text-lg);
}

.comm-article-body {
  display: grid;
  gap: 14px;
}

.comm-article-photo {
  width: 100%;
  max-height: 220px;
  object-fit: cover;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
}

.comm-article-text {
  white-space: pre-wrap;
  line-height: 1.7;
}

.comm-course-box {
  display: grid;
  gap: 10px;
}

.comm-course-days {
  list-style: none;
  display: grid;
  gap: 6px;
  font-size: var(--os-text-sm);
}

.comm-course-days li {
  display: flex;
  align-items: center;
  gap: 8px;
}

.comm-article-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.comm-article-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--os-line-soft);
}

.comm-moderation {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.comm-empty-reader {
  height: 100%;
}

.comm-compose-win {
  width: min(560px, 100%);
  max-height: 90vh;
  display: flex;
  flex-direction: column;
}

.comm-compose-win .os-subwindow__body {
  overflow: auto;
}

.comm-close-btn {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 6px;
}

.comm-compose-form {
  display: grid;
  gap: 12px;
}

.comm-compose-row {
  display: grid;
  grid-template-columns: 140px minmax(0, 1fr);
  gap: 10px;
}

.comm-compose-textarea {
  min-height: 130px;
}

.comm-attach-area {
  display: grid;
  gap: 8px;
  justify-items: start;
}

.comm-course-picker {
  width: 100%;
  max-height: 160px;
  overflow: auto;
}

.comm-course-options {
  display: grid;
}

.comm-course-opt {
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
}

.comm-course-empty {
  padding: 10px 12px;
}

.comm-compose-foot {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 4px;
}

/* ═══════════════ ISLAND ═══════════════ */
.isl-split {
  grid-template-columns: minmax(0, 1fr) 290px;
}

.isl-board-pane {
  display: grid;
  place-items: center;
}

.isl-board-well {
  padding: 10px;
  width: min(540px, 100%);
}

.isl-cols {
  display: grid;
  grid-template-columns: repeat(10, 1fr);
  padding-left: 20px;
  margin-bottom: 4px;
  text-align: center;
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.isl-body {
  display: grid;
  grid-template-columns: 20px minmax(0, 1fr);
}

.isl-rows {
  display: grid;
  grid-template-rows: repeat(10, 1fr);
  align-items: center;
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.isl-grid {
  display: grid;
  grid-template-columns: repeat(10, 1fr);
  border-top: 1px solid var(--os-line);
  border-left: 1px solid var(--os-line);
}

.isl-cell {
  aspect-ratio: 1;
  display: grid;
  place-items: center;
  padding: 2px;
  border: 0;
  border-right: 1px solid var(--os-line-soft);
  border-bottom: 1px solid var(--os-line-soft);
  background: var(--os-sky-25);
}

.isl-cell:hover {
  background: var(--os-sky-100);
}

.isl-cell.is-occupied {
  background: var(--os-white);
}

.isl-cell.is-moving {
  background: var(--os-sky-200);
  box-shadow: inset 0 0 0 2px var(--os-blue-500);
}

.isl-side {
  border-right: 0;
  border-left: 1px solid var(--os-line);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.isl-summary {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  padding: 8px;
  text-align: center;
}

.isl-summary > div {
  display: grid;
  gap: 2px;
}

.isl-tabs {
  padding: 0;
}

.isl-list-well {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.isl-item,
.isl-catalog-row {
  padding: 7px 9px;
}

.isl-catalog-row {
  justify-content: space-between;
}

.isl-catalog-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  border: 0;
  background: transparent;
  padding: 0;
  text-align: left;
  flex: 1;
  min-width: 0;
}

.isl-item-copy {
  display: grid;
  min-width: 0;
}

.isl-glyph {
  width: 24px;
  height: 24px;
  flex: none;
}

.isl-glyph-lg {
  width: 34px;
  height: 34px;
  flex: none;
}

.isl-detail {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
}

@media (max-width: 860px) {
  .rec-split,
  .comm-panes,
  .isl-split {
    grid-template-columns: minmax(0, 1fr);
  }

  .rec-list-pane {
    max-height: 240px;
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
  }

  .comm-list-pane {
    max-height: 280px;
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
  }

  .isl-side {
    border-left: 0;
    border-top: 1px solid var(--os-line);
  }

  .rec-form-row,
  .rec-visit-controls,
  .comm-compose-row {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 560px) {
  .comm-list-head,
  .comm-thread-row {
    grid-template-columns: minmax(0, 1fr) 74px;
  }

  .comm-list-head > :first-child,
  .comm-row-badges {
    grid-column: 1 / -1;
  }
}
</style>
