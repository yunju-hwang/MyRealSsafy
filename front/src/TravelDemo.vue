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

const props = defineProps({ page: { type: String, required: true }, canModerate: Boolean })
const route = useRoute()
const router = useRouter()
const auth = useAuth()
const communityVan = import.meta.env.BASE_URL + 'collage/community-travel-van.png'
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
const postPageCount = computed(() => Math.max(1, Math.ceil(content.value.length / 4)))
const listedEntries = computed(() => journal.value ? content.value : content.value.slice((postPage.value - 1) * 4, postPage.value * 4))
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
  if (visitLandmarks.some(item => item.id === id)) targetId.value = id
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
  <div class="remaining-page" :class="{ 'mission-landmarks': island, 'mission-community': !island && !journal, 'console-journal': journal }">
    <section v-if="island || journal" class="remaining-cover console-band" :class="{ 'remaining-island-cover': island }">
      <div>
        <RouterLink v-if="journal" class="desktop-back-link" to="/desktop">← My desktop</RouterLink>
        <span v-if="journal" class="terminal-kicker">FLIGHT LOG</span>
        <h1>{{ island ? '랜드마크' : journal ? '여행 기록' : '커뮤니티' }}</h1>
        <p>{{ island ? '수집한 랜드마크를 전시 보드에 배치하세요.' : journal ? '여행에서 기억하고 싶은 순간을 한곳에 모아보세요.' : '여행 후기와 추천 코스를 나누고 궁금한 점을 물어보세요.' }}</p>
      </div>
      <button v-if="journal" ref="composerTrigger" class="primary" @click="newEntry()">+ 여행 일기 작성</button>
    </section>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>

    <div v-if="island" class="remaining-island-grid">
      <section class="panel stadium remaining-field" :class="{ 'is-placing': picked || moving !== null }">
        <div class="remaining-between"><div><h2>랜드마크 전시 보드</h2><p>10 × 10 배치 영역</p></div><span class="remaining-pill">{{ Object.keys(cells).length }} / 100칸 사용</span></div>
        <div class="arena"><div class="mission-board-columns" aria-hidden="true"><span v-for="n in 10" :key="n">{{ n }}</span></div><div class="mission-board-rows" aria-hidden="true"><span v-for="letter in 'ABCDEFGHIJ'" :key="letter">{{ letter }}</span></div><div class="pitch">
          <button v-for="cell in 100" :key="cell" :aria-label="Math.floor((cell - 1) / 10) + 1 + '행 ' + ((cell - 1) % 10 + 1) + '열 ' + (cells[cell] || '빈 칸')" :aria-pressed="moving === cell" :title="cells[cell]" @click="useCell(cell)"><LandmarkGlyph v-if="cells[cell] && landmarks.find(item => item.name === cells[cell])" :landmark="landmarks.find(item => item.name === cells[cell]).id"/><span v-else-if="cells[cell]">{{ iconFor(cells[cell]) }}</span><span v-else-if="cell % 7 === 0" class="mission-cell-star" aria-hidden="true">✦</span></button>
        </div></div>
        <p role="status">{{ moving !== null ? cells[moving] + '을(를) 옮길 빈 칸을 선택하세요.' : picked ? picked + '을(를) 배치할 빈 칸을 선택하세요.' : '보관함에서 랜드마크를 고르거나, 배치된 랜드마크를 선택해 옮겨보세요.' }}</p>
        <button v-if="moving !== null" class="secondary" @click="recover">선택한 오브젝트 회수</button>
      </section>
      <div class="mission-inventory">
      <section class="panel mission-collection-summary">
        <h2 class="retro-pane-title">컬렉션 요약</h2>
        <dl><div><dt>수집한 랜드마크</dt><dd>{{ inventory.length }} / {{ landmarks.length }}</dd></div><div><dt>수집 지역</dt><dd>{{ new Set(inventory.map(item => item.region)).size }}곳</dd></div><div><dt>남은 랜드마크</dt><dd>{{ landmarks.length - inventory.length }}개</dd></div></dl>
      </section>
      <section class="panel stack landmark-terminal">
        <h2 class="retro-pane-title">{{ islandTab === 'inventory' ? '랜드마크 보관함' : '랜드마크 도감' }}</h2>
        <nav class="remaining-tabs" aria-label="랜드마크 메뉴"><button :aria-pressed="islandTab === 'inventory'" @click="islandTab = 'inventory'">보관함</button><button :aria-pressed="islandTab === 'catalog'" @click="islandTab = 'catalog'">랜드마크 도감</button></nav>
        <div class="remaining-landmarks">
          <template v-if="islandTab === 'inventory'">
            <button v-for="item in inventory" :key="item.id" class="remaining-landmark" :aria-pressed="picked === item.name" :disabled="Object.values(cells).includes(item.name)" @click="picked = picked === item.name ? '' : item.name; moving = null; inspectedId = item.id">
              <LandmarkGlyph :landmark="item.id"/><strong>{{ item.name }}</strong><small>{{ Object.values(cells).includes(item.name) ? '배치됨' : '배치 가능' }}</small>
            </button>
          </template>
          <template v-else>
            <article v-for="item in landmarks" :key="item.id" class="remaining-landmark" :class="{ 'landmark-locked': !owned.includes(item.id) }">
              <button class="mission-glyph-button" type="button" :aria-pressed="inspectedLandmark.id === item.id" @click="inspectedId = item.id"><LandmarkGlyph :landmark="item.id" :locked="!owned.includes(item.id)"/><strong>{{ item.name }}</strong></button>
              <span class="remaining-pill">{{ owned.includes(item.id) ? '획득 완료' : '미획득' }}</span>
              <template v-if="!owned.includes(item.id) && item.visit">
                <small>{{ item.visit.name }} · 반경 {{ visitRadius }}m</small>
                <RouterLink :to="{ path: '/records', query: { visit: item.id }, hash: '#visit-check' }" class="landmark-visit-link" :aria-label="item.visit.name + ' 방문 인증'">방문 인증 →</RouterLink>
              </template>
              <small v-else>{{ item.region }}</small>
            </article>
          </template>
        </div>
      </section>
      <section class="panel mission-landmark-detail" aria-label="선택한 랜드마크 상세">
        <LandmarkGlyph :landmark="inspectedLandmark.id" :locked="!owned.includes(inspectedLandmark.id)"/>
        <div><h3>{{ inspectedLandmark.name }}</h3><p>{{ inspectedLandmark.region }} · {{ owned.includes(inspectedLandmark.id) ? '수집 완료' : '미수집' }}</p></div>
      </section>
      </div>
    </div>

    <template v-else>
      <div class="remaining-content-grid retro-message-grid" :class="{ 'has-visit': journal }">
        <section v-if="journal" id="visit-check" class="panel stack remaining-visit">
          <div class="remaining-between remaining-wrap"><h2>방문 위치 확인</h2><span class="remaining-pill">반경 {{ visitRadius }}m</span></div>
          <p>관광지 기준점에서 {{ visitRadius }}m 이내, GPS 정확도 {{ accuracyLimit }}m 이하이면 랜드마크를 해금합니다.</p>
          <label class="field">방문 관광지<select v-model="targetId" :disabled="checkingLocation"><option v-for="item in visitLandmarks" :key="item.id" :value="item.id">{{ item.visit.name }}</option></select></label>
          <p><strong>획득 랜드마크</strong> · {{ target.name }}<span v-if="owned.includes(target.id)"> · 획득 완료</span></p>
          <button class="primary" :disabled="checkingLocation" @click="checkLocation">{{ checkingLocation ? 'GPS 위치 확인 중…' : 'GPS 방문 인증' }}</button>
          <button v-if="demo" class="secondary" :disabled="checkingLocation" @click="tryDemo">예시 위치로 체험</button>
          <small>시연용 기준 좌표입니다. 확인 결과와 보상은 이 브라우저에서만 사용합니다.</small>
          <div v-if="visitStatus" class="visit-outcome" :data-state="visitStatus.state" role="status">
            <strong>{{ statusText }}</strong>
            <p v-if="visitStatus.distance !== undefined">기준점까지 약 {{ Math.round(visitStatus.distance) }}m · GPS 정확도 {{ Math.round(visitStatus.accuracy) }}m</p>
            <RouterLink v-if="['unlocked', 'already-earned'].includes(visitStatus.state)" :to="{ path: '/island', query: { tab: 'inventory' } }" class="landmark-visit-link">보관함에서 확인 →</RouterLink>
          </div>
        </section>
        <section class="panel stack remaining-feed">
          <header v-if="!journal" class="console-band console-feed-banner community-road-banner">
            <div>
              <h1>커뮤니티</h1>
              <p>여행 후기와 추천 코스를 나누고 궁금한 점을 물어보세요.</p>
            </div>
            <img class="community-travel-van" :src="communityVan" width="450" height="300" alt="">
            <button ref="composerTrigger" type="button" class="primary" @click="newEntry()">+ 글 쓰기</button>
          </header>
          <h2 v-if="journal" class="retro-pane-title">나의 여행 일기</h2>
          <div class="remaining-between remaining-wrap">
            <nav v-if="!journal" class="remaining-tabs community-filter-bar" aria-label="게시글 분류"><button v-for="item in categories" :key="item" :aria-pressed="!bookmarkedOnly && category === item" @click="category = item; bookmarkedOnly = false">{{ item }}</button><button :aria-pressed="bookmarkedOnly" @click="category = '전체'; bookmarkedOnly = !bookmarkedOnly">북마크한 코스</button></nav>
            <label class="field remaining-search"><span class="remaining-sr">글 검색</span><input v-model="query" type="search" placeholder="제목 또는 본문 검색"></label>
          </div>
          <form v-if="entry" class="stack remaining-compose" @submit.prevent="saveEntry">
            <h3>{{ journal ? '새 여행 일기' : '새 게시글' }}</h3>
            <label class="field">제목<input ref="composerTitle" v-model="entry.title" required maxlength="100"></label>
            <label v-if="journal" class="field">여행지<input v-model="entry.category" maxlength="40" placeholder="예: 제주"></label>
            <label v-else class="field">카테고리<select v-model="entry.category"><option v-for="item in categories.slice(1)" :key="item">{{ item }}</option></select></label>
            <label class="field">내용<textarea v-model="entry.body" required maxlength="2000"></textarea></label>
            <div v-if="!journal" class="stack">
              <div class="actions">
                <button ref="coursePickerButton" type="button" class="secondary" :aria-expanded="choosingCourse" aria-controls="community-course-picker" @click="choosingCourse = !choosingCourse" @keydown.esc.stop="closeCoursePicker">
                  {{ entry.course ? '첨부 일정 변경' : '내 여행 일정 첨부' }}
                </button>
              </div>
              <div v-show="choosingCourse" id="community-course-picker" class="stack" role="group" aria-label="첨부할 여행 일정" @keydown.esc.stop="closeCoursePicker">
                <div v-if="savedTrips.length" class="community-course-options">
                  <button v-for="(trip, index) in savedTrips" :key="trip.plannerId ?? index" type="button" class="secondary" @click="attachCourse(trip)">
                    <strong>{{ trip.title }}</strong>
                    <span>{{ trip.region || '지역 미정' }} · {{ trip.start || '날짜 미정' }} · {{ trip.days.length }}일</span>
                  </button>
                </div>
                <p v-else>첨부할 일정이 없어요. 내 여행에서 일정을 먼저 저장해 주세요.</p>
              </div>
            </div>
            <details v-if="entry.course">
              <summary>첨부 일정 · {{ entry.course.title }} · {{ entry.course.days.length }}일</summary>
              <ol><li v-for="(day, index) in entry.course.days" :key="index">DAY {{ index + 1 }} · {{ day.join(' → ') || '등록된 장소 없음' }}</li></ol>
              <button type="button" class="secondary" @click="entry.course = null">일정 첨부 해제</button>
            </details>
            <p v-if="composerError" role="alert">{{ composerError }}</p>
            <div class="actions"><button class="primary">{{ journal ? '일기 저장' : '게시글 저장' }}</button><button type="button" class="secondary" @click="cancelEntry">취소</button></div>
          </form>
          <div class="remaining-story-list">
          <div v-if="!content.length" class="console-feed-empty">
            <strong>{{ bookmarkedOnly ? '북마크한 코스가 없어요.' : '조건에 맞는 글이 없어요.' }}</strong>
            <button v-if="query || bookmarkedOnly || category !== '전체'" type="button" class="secondary" @click="query = ''; category = '전체'; bookmarkedOnly = false">전체 글 보기</button>
          </div>
          <article
            v-for="item in listedEntries"
            :key="item.id"
            class="remaining-story"
            :class="{ 'is-dragging-to-trash': journal && draggingRecordId === item.id }"
            :draggable="journal ? 'true' : undefined"
            @dragstart="journal && startDragRecord($event, item)"
            @dragend="journal && endDragRecord()"
          >
            <button v-if="!journal" class="console-dispatch" :data-category="item.category" :aria-controls="active === item.id ? 'community-post-' + item.id : undefined" :aria-expanded="active === item.id" @click="openEntry(item.id)">
              <span class="console-dispatch-image" aria-hidden="true"><img v-if="postPhoto(item)" :src="postPhoto(item)" alt=""><span v-else>{{ item.category === '질문' ? '?' : item.category === '코스 추천' ? '⚑' : '▤' }}</span></span>
              <span class="console-dispatch-copy"><span class="console-dispatch-category">{{ item.category }}</span><span v-if="item.course" class="console-course-pill">코스 포함</span><span v-if="canModerate && hiddenPosts.includes(item.id)" class="console-course-pill">숨김</span><strong>{{ item.title }}</strong><span class="console-dispatch-excerpt">{{ item.body }}</span></span>
              <span class="console-dispatch-meta"><small>{{ item.date || '예시' }}</small><span :class="{ 'is-liked': item.liked }">{{ item.liked ? '♥' : '♡' }} {{ item.likes }}</span></span>
            </button>
            <button v-else class="remaining-story-title" aria-controls="tripbit-reader" :aria-expanded="active === item.id" @click="openEntry(item.id)">
              <span class="remaining-pill">{{ item.category || '여행 일기' }}</span><strong>{{ item.title }}</strong><small>{{ item.date || '예시' }}</small>
            </button>
            <div v-if="!journal && active === item.id" :id="'community-post-' + item.id" class="remaining-story-body console-post-body">
              <p>{{ item.body }}</p>
              <template v-if="item.course">
                <ol><li v-for="(day, index) in item.course.days" :key="index">DAY {{ index + 1 }} · {{ day.join(' → ') || '등록된 장소 없음' }}</li></ol>
                <div class="actions">
                  <button class="secondary" :aria-pressed="courseBookmarks.includes(item.id)" @click="notice = toggleCourseBookmark(item.id) ? '' : '북마크를 저장할 수 없어요.'">{{ courseBookmarks.includes(item.id) ? '북마크 해제' : '코스 북마크' }}</button>
                  <button type="button" class="primary" :disabled="importingCourse" @click="importCourse(item.course)">내 일정으로 가져오기 →</button>
                </div>
              </template>
              <button class="remaining-chip" :aria-pressed="item.liked" @click="like(item)">{{ item.liked ? '♥' : '♡' }} 좋아요 {{ item.likes }}</button>
              <div v-if="canModerate" class="actions" role="group" aria-label="게시글 관리">
                <template v-if="pendingPostDeletion === item.id">
                  <p>이 게시글을 삭제할까요?</p>
                  <button type="button" class="secondary" @click="pendingPostDeletion = null">취소</button>
                  <button type="button" class="secondary ops-danger" @click="confirmPostDeletion(item)">삭제 확인</button>
                </template>
                <template v-else>
                  <button type="button" class="secondary" @click="changePostVisibility(item)">
                    {{ hiddenPosts.includes(item.id) ? '다시 공개' : '숨기기' }}
                  </button>
                  <button type="button" class="secondary ops-danger" @click="pendingPostDeletion = item.id">삭제</button>
                </template>
              </div>
            </div>
          </article>
          </div>
          <nav v-if="!journal && postPageCount > 1" class="console-pagination" aria-label="게시글 페이지"><button class="secondary" :disabled="postPage === 1" @click="postPage--" aria-label="이전 게시글 페이지">‹</button><span>{{ postPage }} / {{ postPageCount }}</span><button class="secondary" :disabled="postPage === postPageCount" @click="postPage++" aria-label="다음 게시글 페이지">›</button></nav>
        </section>
        <section v-if="journal" id="tripbit-reader" ref="reader" tabindex="-1" class="panel stack retro-reader" aria-label="선택한 글">
          <h2>{{ selectedEntry?.title || '글 미리보기' }}</h2>
          <div v-if="!selectedEntry" class="console-reader-empty">
            <p>목록에서 읽을 글을 선택하세요.</p>
          </div>
            <div v-if="selectedEntry" class="remaining-story-body">
              <p>{{ selectedEntry.body }}</p>
            </div>
        </section>
      </div>
    </template>
    <CuteTrashBin
      v-if="journal"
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
</template>
