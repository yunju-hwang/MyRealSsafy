<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { communityPosts, hiddenPosts, persistPosts } from './communityData'
import { readLocal, writeLocal } from './planner/storage'
import { analyticsToday } from './analytics'
import ChoiceArt from './planner/ChoiceArt.vue'
import { accuracyLimit, checkVisit, landmarks, visitRadius } from './visitDemo'

const props = defineProps({ page: { type: String, required: true } })
const route = useRoute()
const journal = computed(() => props.page === '/records')
const island = computed(() => props.page === '/island')
const artwork = import.meta.env.BASE_URL + 'travel-island.svg'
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
const entry = ref(null)
const active = ref('')
const category = ref('전체')
const query = ref('')
const targetId = ref(visitLandmarks[0].id)
const target = computed(() => visitLandmarks.find(item => item.id === targetId.value))
const visitStatus = ref(null)
const checkingLocation = ref(false)
const demo = import.meta.env.DEV
let locationRequest = 0
const notice = ref('')
const categories = ['전체', '여행 후기', '코스 추천', '질문']
const visiblePosts = computed(() => communityPosts.filter(post => !hiddenPosts.includes(post.id)))
const content = computed(() => {
  const search = query.value.trim().toLowerCase()
  return (journal.value ? records.value : visiblePosts.value).filter(item =>
    (journal.value || category.value === '전체' || item.category === category.value) &&
    (item.title + ' ' + item.body + ' ' + item.category).toLowerCase().includes(search),
  )
})

watch(() => props.page, () => {
  entry.value = null
  active.value = ''
  category.value = '전체'
  query.value = ''
  notice.value = ''
  islandTab.value = route.query.tab === 'inventory' ? 'inventory' : islandTab.value
})
watch(() => route.query.visit, id => {
  if (visitLandmarks.some(item => item.id === id)) targetId.value = id
}, { immediate: true })
watch([targetId, () => props.page], () => {
  locationRequest++
  checkingLocation.value = false
  visitStatus.value = null
})
onBeforeUnmount(() => { locationRequest++ })

function persistIsland() {
  notice.value = writeLocal('enjoytrip.island.v1', cells.value) ? '배치를 이 브라우저에 저장했어요.' : '이 브라우저에 배치를 저장할 수 없습니다.'
}
function useCell(cell) {
  if (cells.value[cell]) {
    moving.value = cell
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

function newEntry() {
  entry.value = { title: '', body: '', category: journal.value ? '' : '여행 후기' }
  notice.value = ''
}
function saveEntry() {
  const { title, body, category: group } = entry.value
  if (!title.trim() || !body.trim()) return
  const item = { id: globalThis.crypto.randomUUID(), title: title.trim(), body: body.trim(), category: group.trim(), date: analyticsToday(), likes: 0, liked: false }
  let saved
  if (journal.value) {
    records.value.unshift(item)
    saved = writeLocal('enjoytrip.records.v1', records.value)
  } else {
    communityPosts.unshift(item)
    saved = persistPosts()
  }
  query.value = ''
  category.value = '전체'
  active.value = item.id
  entry.value = null
  notice.value = saved ? '이 브라우저에 저장했어요.' : '이 브라우저에 저장할 수 없습니다.'
}
function like(post) {
  post.liked = !post.liked
  post.likes += post.liked ? 1 : -1
  persistPosts()
}
</script>

<template>
  <div class="remaining-page">
    <section class="remaining-cover" :class="{ 'remaining-island-cover': island }">
      <div>
        <h1>{{ island ? '나의 여행 공간' : journal ? '여행 기록' : '커뮤니티' }}</h1>
        <p>{{ island ? '모은 랜드마크로 나만의 스카이 스타디움을 꾸며보세요.' : journal ? '여행에서 기억하고 싶은 순간을 한곳에 모아보세요.' : '여행 후기와 추천 코스를 나누고 궁금한 점을 물어보세요.' }}</p>
      </div>
      <img v-if="island" :src="artwork" alt="">
      <button v-else class="primary" @click="newEntry">{{ journal ? '+ 여행 일기 작성' : '+ 글 쓰기' }}</button>
    </section>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>

    <div v-if="island" class="remaining-island-grid">
      <section class="panel stadium remaining-field">
        <div class="remaining-between"><div><h2>스카이 스타디움</h2><p>10 × 10 배치 영역</p></div><span class="remaining-pill">{{ Object.keys(cells).length }} / 100칸 사용</span></div>
        <div class="arena"><div class="pitch">
          <button v-for="cell in 100" :key="cell" :aria-label="Math.floor((cell - 1) / 10) + 1 + '행 ' + ((cell - 1) % 10 + 1) + '열 ' + (cells[cell] || '빈 칸')" :aria-pressed="moving === cell" :title="cells[cell]" @click="useCell(cell)">{{ cells[cell] ? iconFor(cells[cell]) : '' }}</button>
        </div></div>
        <p>{{ moving !== null ? cells[moving] + '을(를) 옮길 빈 칸을 선택하세요.' : picked ? picked + '을(를) 배치할 빈 칸을 선택하세요.' : '보관함에서 랜드마크를 고르거나, 배치된 랜드마크를 선택해 옮겨보세요.' }}</p>
        <button v-if="moving !== null" class="secondary" @click="recover">선택한 오브젝트 회수</button>
      </section>
      <section class="panel stack">
        <nav class="remaining-tabs" aria-label="랜드마크 메뉴"><button :aria-pressed="islandTab === 'inventory'" @click="islandTab = 'inventory'">보관함</button><button :aria-pressed="islandTab === 'catalog'" @click="islandTab = 'catalog'">랜드마크 도감</button></nav>
        <h2>{{ islandTab === 'inventory' ? '랜드마크 보관함' : '랜드마크 도감' }}</h2>
        <p>{{ islandTab === 'inventory' ? '보유 랜드마크 ' + inventory.length + '개' : inventory.length + ' / ' + landmarks.length + '개 수집' }}</p>
        <div class="remaining-landmarks">
          <template v-if="islandTab === 'inventory'">
            <button v-for="(item, index) in inventory" :key="item.id" class="remaining-landmark" :aria-pressed="picked === item.name" :disabled="Object.values(cells).includes(item.name)" @click="picked = item.name; moving = null">
              <ChoiceArt :symbol="item.icon" :tone="index"/><strong>{{ item.name }}</strong><small>{{ Object.values(cells).includes(item.name) ? '배치됨' : '배치 가능' }}</small>
            </button>
          </template>
          <template v-else>
            <article v-for="(item, index) in landmarks" :key="item.id" class="remaining-landmark" :class="{ 'landmark-locked': !owned.includes(item.id) }">
              <ChoiceArt :symbol="item.icon" :tone="index"/><strong>{{ item.name }}</strong>
              <span class="remaining-pill">{{ owned.includes(item.id) ? '획득 완료' : '🔒 미획득' }}</span>
              <template v-if="!owned.includes(item.id) && item.visit">
                <small>{{ item.visit.name }} · 반경 {{ visitRadius }}m</small>
                <RouterLink :to="{ path: '/records', query: { visit: item.id }, hash: '#visit-check' }" class="landmark-visit-link" :aria-label="item.visit.name + ' 방문 인증'">방문 인증 →</RouterLink>
              </template>
              <small v-else>{{ item.region }}</small>
            </article>
          </template>
        </div>
      </section>
    </div>

    <template v-else>
      <div class="remaining-content-grid">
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
          <div class="remaining-between remaining-wrap"><h2>{{ journal ? '나의 여행 일기' : '여행 이야기' }}</h2><label class="field remaining-search"><span class="remaining-sr">글 검색</span><input v-model="query" type="search" placeholder="글 검색"></label></div>
          <nav v-if="!journal" class="remaining-tabs" aria-label="게시글 분류"><button v-for="item in categories" :key="item" :aria-pressed="category === item" @click="category = item">{{ item }}</button></nav>
          <form v-if="entry" class="stack remaining-compose" @submit.prevent="saveEntry">
            <h3>{{ journal ? '새 여행 일기' : '새 게시글' }}</h3>
            <label class="field">제목<input v-model="entry.title" required maxlength="100"></label>
            <label v-if="journal" class="field">여행지<input v-model="entry.category" maxlength="40" placeholder="예: 제주"></label>
            <label v-else class="field">카테고리<select v-model="entry.category"><option v-for="item in categories.slice(1)" :key="item">{{ item }}</option></select></label>
            <label class="field">내용<textarea v-model="entry.body" required maxlength="2000"></textarea></label>
            <div class="actions"><button class="primary">저장</button><button type="button" class="secondary" @click="entry = null">취소</button></div>
          </form>
          <p v-if="!content.length">조건에 맞는 글이 없어요.</p>
          <article v-for="item in content" :key="item.id" class="remaining-story">
            <button class="remaining-story-title" :aria-expanded="active === item.id" @click="active = active === item.id ? '' : item.id">
              <span class="remaining-pill">{{ item.category || '여행 일기' }}</span><strong>{{ item.title }}</strong><small>{{ item.date || '예시' }}</small><span aria-hidden="true">{{ active === item.id ? '−' : '+' }}</span>
            </button>
            <div v-if="active === item.id" class="remaining-story-body"><p>{{ item.body }}</p><button v-if="!journal" class="remaining-chip" :aria-pressed="item.liked" @click="like(item)">♡ 좋아요 {{ item.likes }}</button></div>
          </article>
        </section>
      </div>
    </template>
  </div>
</template>
