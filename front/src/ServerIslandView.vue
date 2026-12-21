<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const publicId = computed(() => typeof route.query.islandId === 'string' && /^[1-9]\d*$/.test(route.query.islandId) ? route.query.islandId : null)
const island = ref(null)
const placements = ref([])
const inventory = ref([])
const inventoryLoaded = ref(false)
const selected = ref('')
const name = ref('')
const visibility = ref('PRIVATE')
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const notice = ref('')
const reload = ref(0)
let generation = 0

function display(data) {
  island.value = data
  name.value = data.name
  visibility.value = data.visibility
  placements.value = data.placements.map(item => ({ ...item }))
}

watch([publicId, () => auth.member?.memberId, reload], async ([id, memberId], _, onCleanup) => {
  const version = ++generation
  let active = true
  onCleanup(() => { active = false })
  island.value = null
  inventory.value = []
  inventoryLoaded.value = false
  selected.value = ''
  error.value = ''
  notice.value = ''
  loading.value = Boolean(id || memberId != null)
  if (!loading.value) return
  try {
    const path = id ? '/islands/' + id : '/islands/me'
    const result = await (memberId == null ? api(path) : auth.request(path))
    if (active && version === generation) display(result)
  } catch (failure) {
    if (active) error.value = failure.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

const unplaced = computed(() => inventory.value.filter(item => !placements.value.some(placement => placement.memberObjectId === item.memberObjectId)))

async function run(action) {
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  if (!island.value || busy.value) return
  const current = generation
  const active = () => current === generation
  busy.value = true
  error.value = ''
  notice.value = ''
  try {
    await action(active)
  } catch (failure) {
    if (active()) error.value = failure.message
  } finally {
    busy.value = false
  }
}

function loadInventory() {
  return run(async active => {
    const items = []
    let page = 0
    let response
    do {
      response = await auth.request(`/inventory/objects?page=${page++}&size=100`)
      if (!active()) return
      items.push(...response.content)
    } while (response.hasNext)
    inventory.value = items
    inventoryLoaded.value = true
  })
}

function addObject() {
  const item = unplaced.value.find(item => String(item.memberObjectId) === selected.value)
  if (!item) return
  placements.value.push({ ...item, gridX: 0, gridY: 0, rotation: 0 })
  selected.value = ''
}

function saveLayout() {
  return run(async active => {
    const entries = placements.value.map(({ memberObjectId, gridX, gridY, rotation }) => ({
      memberObjectId, gridX, gridY, rotation,
    }))
    if (entries.some(({ gridX, gridY }) => !Number.isInteger(gridX) || !Number.isInteger(gridY) || gridX < 0 || gridY < 0)) {
      throw new Error('좌표는 0 이상의 정수로 입력해 주세요.')
    }
    const result = await auth.request('/islands/me/placements', {
      method: 'PUT', body: { expectedVersion: island.value.version, placements: entries },
    })
    if (!active()) return
    island.value = { ...island.value, version: result.version }
    notice.value = '오브젝트 배치를 저장했어요.'
  })
}

function saveInfo() {
  return run(async active => {
    if (!name.value.trim()) throw new Error('여행섬 이름을 입력해 주세요.')
    const result = await auth.request('/islands/me', {
      method: 'PATCH', body: { expectedVersion: island.value.version, name: name.value.trim(), visibility: visibility.value },
    })
    if (!active()) return
    island.value = { ...island.value, ...result }
    name.value = result.name
    notice.value = '여행섬 정보를 저장했어요.'
  })
}

function toggleLike() {
  return run(async active => {
    const result = await auth.request(`/islands/${publicId.value}/likes`, {
      method: island.value.likes.liked ? 'DELETE' : 'POST',
    })
    if (active()) island.value = { ...island.value, likes: result }
  })
}

function tileStyle(item) {
  const rotated = item.rotation % 180 !== 0
  return {
    left: 100 * item.gridX / island.value.width + '%',
    top: 100 * item.gridY / island.value.height + '%',
    width: 100 * (rotated ? item.height : item.width) / island.value.width + '%',
    height: 100 * (rotated ? item.width : item.height) / island.value.height + '%',
  }
}
</script>

<template>
  <div class="remaining-page">
    <header class="console-band"><h1>{{ publicId ? '공개 여행섬' : '내 여행섬' }}</h1></header>
    <section class="panel stack">
      <div class="actions">
        <RouterLink to="/island?demo=1">여행섬 시연 열기</RouterLink>
        <RouterLink v-if="publicId" to="/island">내 여행섬</RouterLink>
        <RouterLink v-else :to="{ path: '/records', query: { tab: 'inventory' } }">인벤토리 보기</RouterLink>
      </div>
      <p v-if="loading" role="status">여행섬을 불러오는 중이에요.</p>
      <RouterLink v-else-if="!auth.member && !publicId" :to="{ path: '/login', query: { next: route.fullPath } }">로그인하고 내 여행섬 열기</RouterLink>
      <p v-if="error" class="error" role="alert">{{ error }} <button type="button" :disabled="busy" @click="reload++">서버 상태 다시 불러오기</button></p>
      <p v-if="notice" role="status">{{ notice }}</p>
      <template v-if="island">
        <h2>{{ island.name }}</h2>
        <p v-if="island.description">{{ island.description }}</p>
        <div class="island-grid" :style="{ aspectRatio: island.width + '/' + island.height }" aria-label="여행섬 배치 미리보기">
          <span v-for="item in placements" :key="item.memberObjectId" class="island-tile" :style="tileStyle(item)" :title="item.name">
            <img v-if="item.imageUrl" :src="item.imageUrl" :alt="item.name" :style="{ transform: 'rotate(' + item.rotation + 'deg)' }">
            <span v-else>{{ item.name }}</span>
          </span>
        </div>
        <template v-if="publicId">
          <button type="button" class="secondary" :aria-pressed="island.likes.liked" :disabled="busy" @click="toggleLike">
            좋아요 {{ island.likes.likeCount }}
          </button>
          <ul><li v-for="item in placements" :key="item.memberObjectId">{{ item.name }}</li></ul>
        </template>
        <template v-else>
          <form class="stack" @submit.prevent="saveInfo">
            <label class="field">여행섬 이름<input v-model="name" maxlength="100" required :readonly="busy"></label>
            <label class="field">공개 범위<select v-model="visibility" :disabled="busy"><option value="PRIVATE">나만 보기</option><option value="PUBLIC">공개</option></select></label>
            <button class="secondary" :disabled="busy">여행섬 정보 저장</button>
          </form>
          <RouterLink v-if="island.visibility === 'PUBLIC'" :to="{ path: '/island', query: { islandId: island.islandId } }">공개 여행섬 주소 열기</RouterLink>
          <form class="stack" @submit.prevent="saveLayout">
            <h3>오브젝트 배치</h3>
            <p>가로 {{ island.width }}칸 · 세로 {{ island.height }}칸. 왼쪽 위가 (0, 0)입니다.</p>
            <button v-if="!inventoryLoaded" type="button" class="secondary" :disabled="busy" @click="loadInventory">보유 오브젝트 불러오기</button>
            <div v-else-if="unplaced.length" class="actions">
              <select v-model="selected" aria-label="배치할 오브젝트" :disabled="busy">
                <option value="">보유 오브젝트 선택</option>
                <option v-for="item in unplaced" :key="item.memberObjectId" :value="String(item.memberObjectId)">{{ item.name }}</option>
              </select>
              <button type="button" class="secondary" :disabled="busy || !selected" @click="addObject">배치에 추가</button>
            </div>
            <p v-else>추가할 수 있는 오브젝트가 없어요.</p>
            <fieldset v-for="(item, index) in placements" :key="item.memberObjectId" class="actions" :disabled="busy">
              <legend>{{ item.name }}</legend>
              <label>가로 <input v-model.number="item.gridX" type="number" min="0" :max="island.width - 1" required></label>
              <label>세로 <input v-model.number="item.gridY" type="number" min="0" :max="island.height - 1" required></label>
              <label>회전 <select v-model.number="item.rotation" :disabled="item.rotatable === false || inventory.find(value => value.memberObjectId === item.memberObjectId)?.rotatable === false">
                <option v-for="angle in [0, 90, 180, 270]" :key="angle" :value="angle">{{ angle }}°</option>
              </select></label>
              <button type="button" class="secondary" @click="placements.splice(index, 1)">배치 해제</button>
            </fieldset>
            <button class="primary" :disabled="busy">배치 저장</button>
          </form>
        </template>
      </template>
    </section>
  </div>
</template>

<style scoped>
.island-grid { width: min(100%, 35rem); position: relative; overflow: hidden; border: 1px solid var(--tb-border); background: var(--tb-surface-soft); }
.island-tile { position: absolute; display: grid; place-items: center; border: 1px solid var(--tb-border); overflow: hidden; }
.island-tile img { width: 100%; height: 100%; object-fit: contain; }
fieldset input { width: 5rem; }
</style>
