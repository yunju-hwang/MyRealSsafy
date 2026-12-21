<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const publicId = computed(() => typeof route.query.islandId === 'string' && /^[1-9]\d*$/.test(route.query.islandId) ? route.query.islandId : null)
const publicMemberId = computed(() => typeof route.query.memberId === 'string' && /^[1-9]\d*$/.test(route.query.memberId) ? route.query.memberId : null)
const isPublicView = computed(() => Boolean(publicId.value || publicMemberId.value))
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
const activeObjectId = ref(null)
const memory = ref(null)
const memoryLoading = ref(false)
const memoryError = ref('')
const catalog = ref(null)
const hoveredCell = ref(null)
let generation = 0

function display(data) {
  island.value = data
  name.value = data.name
  visibility.value = data.visibility
  placements.value = data.placements.map(item => ({ ...item }))
}

watch([publicId, publicMemberId, () => auth.member?.memberId, reload], async ([id, targetMemberId, memberId], _, onCleanup) => {
  const version = ++generation
  let active = true
  onCleanup(() => { active = false })
  island.value = null
  inventory.value = []
  inventoryLoaded.value = false
  selected.value = ''
  activeObjectId.value = null
  memory.value = null
  memoryError.value = ''
  catalog.value = null
  error.value = ''
  notice.value = ''
  loading.value = Boolean(id || targetMemberId || memberId != null)
  if (!loading.value) return
  try {
    const path = id ? '/islands/' + id : targetMemberId ? `/members/${targetMemberId}/island` : '/islands/me'
    const result = await (memberId == null ? api(path) : auth.request(path))
    if (active && version === generation) display(result)
  } catch (failure) {
    if (active) error.value = failure.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

const unplaced = computed(() => inventory.value.filter(item => !placements.value.some(placement => placement.memberObjectId === item.memberObjectId)))

const gridCols = computed(() => Math.max(1, Number(island.value?.width) || 10))
const gridRows = computed(() => Math.max(1, Number(island.value?.height) || 10))
const gridCells = computed(() => {
  const cells = []
  for (let y = 0; y < gridRows.value; y++) {
    for (let x = 0; x < gridCols.value; x++) {
      cells.push({ x, y, key: `${x}-${y}` })
    }
  }
  return cells
})

const activePlacement = computed(() => placements.value.find(item => item.memberObjectId === activeObjectId.value) || null)

const progressPercent = computed(() => {
  if (catalog.value?.totalCount) {
    return Math.min(100, Math.round((catalog.value.collectedCount / catalog.value.totalCount) * 100))
  }
  if (inventoryLoaded.value && inventory.value.length) {
    return Math.min(100, Math.round((placements.value.length / inventory.value.length) * 100))
  }
  const capacity = Math.max(1, gridCols.value * gridRows.value)
  return Math.min(100, Math.round((placements.value.length / capacity) * 100))
})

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

function loadCatalog() {
  return run(async active => {
    const result = await auth.request('/objects')
    if (active()) catalog.value = result
  })
}

function addObject() {
  const item = unplaced.value.find(item => String(item.memberObjectId) === selected.value)
  if (!item) return
  placements.value.push({ ...item, gridX: 0, gridY: 0, rotation: 0 })
  activeObjectId.value = item.memberObjectId
  memory.value = null
  memoryError.value = ''
  selected.value = ''
}

function removePlacement(index) {
  const removed = placements.value[index]
  placements.value.splice(index, 1)
  if (removed && activeObjectId.value === removed.memberObjectId) {
    activeObjectId.value = null
    memory.value = null
    memoryError.value = ''
  }
}

function selectPlacement(item) {
  if (activeObjectId.value === item.memberObjectId) {
    activeObjectId.value = null
    memory.value = null
    memoryError.value = ''
    return
  }
  activeObjectId.value = item.memberObjectId
  memory.value = null
  memoryError.value = ''
}

function moveActiveToCell(x, y) {
  if (isPublicView.value || busy.value || !activePlacement.value) return
  activePlacement.value.gridX = Math.max(0, Math.min(gridCols.value - 1, x))
  activePlacement.value.gridY = Math.max(0, Math.min(gridRows.value - 1, y))
}

function nudgeActive(dx, dy) {
  if (isPublicView.value || busy.value || !activePlacement.value) return
  moveActiveToCell(Number(activePlacement.value.gridX) + dx, Number(activePlacement.value.gridY) + dy)
}

function isRotatable(item) {
  return item.rotatable !== false && inventory.value.find(value => value.memberObjectId === item.memberObjectId)?.rotatable !== false
}

function rotateActive() {
  if (isPublicView.value || busy.value || !activePlacement.value || !isRotatable(activePlacement.value)) return
  activePlacement.value.rotation = (Number(activePlacement.value.rotation || 0) + 90) % 360
}

async function loadObjectMemory() {
  const target = activePlacement.value
  if (!target || isPublicView.value || !auth.member || memoryLoading.value) return
  const current = generation
  memoryLoading.value = true
  memoryError.value = ''
  try {
    const result = await auth.request('/inventory/objects/' + target.memberObjectId)
    if (current === generation && activeObjectId.value === target.memberObjectId) {
      memory.value = result
    }
  } catch (failure) {
    if (current === generation) memoryError.value = failure.message
  } finally {
    memoryLoading.value = false
  }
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
    const targetId = island.value?.islandId || publicId.value
    const result = await auth.request(`/islands/${targetId}/likes`, {
      method: island.value.likes.liked ? 'DELETE' : 'POST',
    })
    if (active()) island.value = { ...island.value, likes: result }
  })
}

function tileStyle(item) {
  const rotated = item.rotation % 180 !== 0
  const itemW = (rotated ? item.height : item.width) || 1
  const itemH = (rotated ? item.width : item.height) || 1
  return {
    left: 100 * item.gridX / island.value.width + '%',
    top: 100 * item.gridY / island.value.height + '%',
    width: 100 * itemW / island.value.width + '%',
    height: 100 * itemH / island.value.height + '%',
  }
}

const format = date => date ? new Date(date).toLocaleString('ko-KR') : ''
</script>

<template>
  <div class="os-app island">
    <!-- Top Studio Toolbar -->
    <header class="os-toolbar island__toolbar">
      <div class="island__title-group">
        <OsIcon name="island" :size="18" />
        <strong class="island__title">{{ island?.name || (isPublicView ? '공개 여행섬' : '내 여행섬') }}</strong>
        <span
          v-if="island"
          class="os-badge"
          :class="island.visibility === 'PUBLIC' ? 'os-badge--green' : 'os-badge--blue'"
        >
          {{ island.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}
        </span>
        <span v-if="island" class="os-badge os-mono">{{ island.width }}×{{ island.height }}</span>
      </div>

      <span class="os-toolbar__spacer" />

      <div class="island__toolbar-actions">
        <button
          v-if="isPublicView && island && island.likes"
          type="button"
          class="os-btn os-btn--sm"
          :class="{ 'os-btn--lime': island.likes.liked }"
          :aria-pressed="island.likes.liked"
          :disabled="busy"
          @click="toggleLike"
        >
          <OsIcon name="heart" :size="13" />
          <span>좋아요 {{ island.likes.likeCount }}</span>
        </button>
        <RouterLink class="os-btn os-btn--sm" to="/island?demo=1">
          <OsIcon name="map" :size="13" />
          <span>여행섬 시연 열기</span>
        </RouterLink>
        <RouterLink v-if="isPublicView" class="os-btn os-btn--sm" to="/island">
          <OsIcon name="island" :size="13" />
          <span>내 여행섬</span>
        </RouterLink>
        <RouterLink v-else class="os-btn os-btn--sm" :to="{ path: '/records', query: { tab: 'inventory' } }">
          <OsIcon name="collection" :size="13" />
          <span>인벤토리 보기</span>
        </RouterLink>
        <button type="button" class="os-btn os-btn--sm" :disabled="busy || loading" title="다시 불러오기" @click="reload++">
          <OsIcon name="refresh" :size="13" />
        </button>
      </div>
    </header>

    <!-- Status / Error Feedback -->
    <div v-if="loading || error || notice" class="island__feedback">
      <p v-if="loading" class="os-alert os-alert--info" role="status">여행섬을 불러오는 중이에요.</p>
      <div v-if="error" class="os-alert" role="alert">
        <span>{{ error }}</span>
        <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="reload++">서버 상태 다시 불러오기</button>
      </div>
      <p v-if="notice" class="os-alert os-alert--ok" role="status">{{ notice }}</p>
    </div>

    <!-- Unauthenticated Empty State -->
    <div v-if="!loading && !auth.member && !isPublicView" class="os-content island__gate">
      <div class="os-empty os-panel island__gate-card">
        <OsPixelSprites kind="chibi" :size="48" />
        <h2 class="os-heading">나만의 10×10 여행섬 스튜디오</h2>
        <p>방문 인증으로 수집한 랜드마크 오브젝트를 타일 위에 배치하고 공개 섬으로 공유해 보세요.</p>
        <RouterLink class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: route.fullPath } }">
          로그인하고 내 여행섬 열기
        </RouterLink>
      </div>
    </div>

    <!-- Studio 2-Pane Workspace -->
    <div v-else-if="island" class="island__workspace">
      <!-- Left/Center: 10×10 Interactive Aqua Tile Canvas + Object Memory Sub-panel -->
      <section class="os-content island__stage" aria-label="10×10 여행섬 캔버스">
        <div class="island__stage-head">
          <div>
            <span class="os-kicker">{{ isPublicView ? 'PUBLIC ISLAND VIEWER' : 'ISLAND STUDIO 10×10' }}</span>
            <h2 class="os-title">{{ island.name }}</h2>
            <p v-if="island.description" class="os-muted island__desc">{{ island.description }}</p>
          </div>
          <span v-if="!isPublicView" class="os-bubble island__tip">
            {{ activePlacement ? `${activePlacement.name} 선택됨 · 빈 타일 클릭으로 이동` : '오브젝트를 클릭해 위치·추억을 확인하세요' }}
          </span>
        </div>

        <!-- Retro Aqua Grid Frame -->
        <div class="os-panel island__canvas-frame">
          <div class="island__ruler-x" :style="{ gridTemplateColumns: `repeat(${gridCols}, minmax(0, 1fr))` }" aria-hidden="true">
            <span v-for="x in gridCols" :key="x" class="os-mono">{{ x - 1 }}</span>
          </div>

          <div class="island__grid-shell">
            <div class="island__ruler-y" :style="{ gridTemplateRows: `repeat(${gridRows}, minmax(0, 1fr))` }" aria-hidden="true">
              <span v-for="y in gridRows" :key="y" class="os-mono">{{ y - 1 }}</span>
            </div>

            <div
              class="island-grid"
              :style="{ aspectRatio: island.width + '/' + island.height }"
              aria-label="여행섬 배치 미리보기"
            >
              <!-- Interactive Background Aqua Cells -->
              <div
                class="island__cells"
                :style="{
                  gridTemplateColumns: `repeat(${gridCols}, minmax(0, 1fr))`,
                  gridTemplateRows: `repeat(${gridRows}, minmax(0, 1fr))`,
                }"
              >
                <button
                  v-for="cell in gridCells"
                  :key="cell.key"
                  type="button"
                  class="island__cell"
                  :class="{ 'is-targetable': !isPublicView && Boolean(activePlacement) }"
                  :title="`(${cell.x}, ${cell.y})`"
                  :aria-label="`타일 ${cell.x}, ${cell.y}`"
                  @mouseenter="hoveredCell = cell"
                  @mouseleave="hoveredCell = null"
                  @click="moveActiveToCell(cell.x, cell.y)"
                />
              </div>

              <!-- Placed Objects Layer -->
              <button
                v-for="item in placements"
                :key="item.memberObjectId"
                type="button"
                class="island-tile"
                :class="{ 'is-selected': activeObjectId === item.memberObjectId }"
                :style="tileStyle(item)"
                :title="`${item.name} (${item.gridX}, ${item.gridY})`"
                @click.stop="selectPlacement(item)"
              >
                <img
                  v-if="item.imageUrl"
                  :src="item.imageUrl"
                  :alt="item.name"
                  :style="{ transform: 'rotate(' + item.rotation + 'deg)' }"
                >
                <span v-else class="island-tile__label">{{ item.name }}</span>
                <span class="island-tile__coord os-mono">{{ item.gridX }},{{ item.gridY }}</span>
              </button>
            </div>
          </div>
        </div>

        <!-- Object Memory Sub-panel -->
        <section class="os-subwindow island__memory-panel" aria-label="선택한 오브젝트 추억 패널">
          <div class="os-subwindow__bar">
            <span>
              {{ activePlacement ? `오브젝트 추억 · ${activePlacement.name}` : '오브젝트 추억 인스펙터' }}
            </span>
            <button
              v-if="activePlacement"
              type="button"
              class="os-btn os-btn--ghost os-btn--sm island__sub-close"
              aria-label="선택 해제"
              @click="activeObjectId = null; memory = null; memoryError = ''"
            >
              <OsIcon name="close" :size="12" />
            </button>
          </div>

          <div class="os-subwindow__body">
            <div v-if="!activePlacement" class="island__memory-empty">
              <OsPixelSprites kind="ghost" :size="36" />
              <p class="os-meta">섬 위 오브젝트를 클릭하면 좌표 조절과 획득한 방문 추억을 확인할 수 있어요.</p>
            </div>

            <div v-else class="island__memory-content">
              <div class="island__memory-summary">
                <div class="os-well island__memory-thumb">
                  <img v-if="activePlacement.imageUrl" :src="activePlacement.imageUrl" :alt="activePlacement.name">
                  <OsIcon v-else name="island" :size="24" />
                </div>
                <div class="island__memory-meta">
                  <strong>{{ activePlacement.name }}</strong>
                  <div class="island__memory-badges">
                    <span class="os-badge os-badge--blue os-mono">좌표 ({{ activePlacement.gridX }}, {{ activePlacement.gridY }})</span>
                    <span class="os-badge os-mono">{{ activePlacement.rotation }}°</span>
                  </div>
                </div>
              </div>

              <!-- Quick Studio Move & Rotate Controls -->
              <div v-if="!isPublicView" class="island__quick-controls">
                <div class="island__nudge" role="group" aria-label="좌표 한 칸 이동">
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy || activePlacement.gridX <= 0" @click="nudgeActive(-1, 0)">←</button>
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy || activePlacement.gridY <= 0" @click="nudgeActive(0, -1)">↑</button>
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy || activePlacement.gridY >= gridRows - 1" @click="nudgeActive(0, 1)">↓</button>
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy || activePlacement.gridX >= gridCols - 1" @click="nudgeActive(1, 0)">→</button>
                </div>
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :disabled="busy || !isRotatable(activePlacement)"
                  @click="rotateActive"
                >
                  <OsIcon name="refresh" :size="12" />
                  <span>90° 회전</span>
                </button>
                <button
                  type="button"
                  class="os-btn os-btn--lime os-btn--sm"
                  :disabled="memoryLoading"
                  @click="loadObjectMemory"
                >
                  <OsIcon name="sparkle" :size="12" />
                  <span>{{ memoryLoading ? '불러오는 중...' : '획득한 추억 보기' }}</span>
                </button>
              </div>

              <p v-if="memoryError" class="os-alert" role="alert">{{ memoryError }}</p>
              <div v-else-if="memory" class="os-well island__memory-record">
                <span class="os-kicker">LINKED MEMORY</span>
                <p v-if="memory.visit">
                  <strong>{{ memory.visit.attractionName }}</strong>
                  <span class="os-mono os-meta"> · {{ format(memory.visit.visitedAt) }}</span>
                </p>
                <RouterLink
                  v-if="memory.record"
                  class="os-btn os-btn--sm"
                  :to="{ path: '/records', query: { recordId: memory.record.recordId } }"
                >
                  <OsIcon name="records" :size="13" />
                  <span>{{ memory.record.title }}</span>
                </RouterLink>
                <p v-else class="os-meta">연결된 여행 일기가 아직 없어요.</p>
              </div>
            </div>
          </div>
        </section>
      </section>

      <!-- Right Sidebar: Studio Inspector / Editor / Public Info -->
      <aside class="os-sidebar island__inspector" aria-label="여행섬 편집 및 정보 패널">
        <!-- Public Island Mode -->
        <template v-if="isPublicView">
          <fieldset class="os-group island__group">
            <legend>공개 여행섬</legend>
            <p class="os-meta">{{ island.description || '여행자가 꾸민 공개 10×10 여행섬이에요.' }}</p>
            <button
              v-if="island.likes"
              type="button"
              class="os-btn os-btn--block"
              :class="{ 'os-btn--lime': island.likes.liked }"
              :aria-pressed="island.likes.liked"
              :disabled="busy"
              @click="toggleLike"
            >
              <OsIcon name="heart" :size="14" />
              <span>좋아요 {{ island.likes.likeCount }}</span>
            </button>
          </fieldset>

          <fieldset class="os-group island__group">
            <legend>배치된 오브젝트 ({{ placements.length }})</legend>
            <div v-if="!placements.length" class="os-empty island__mini-empty">
              <OsPixelSprites kind="ghost" :size="36" />
              <p>아직 배치된 오브젝트가 없어요.</p>
            </div>
            <ul v-else class="os-list os-well island__public-list">
              <li v-for="item in placements" :key="item.memberObjectId">
                <button
                  type="button"
                  class="os-row"
                  :class="{ 'is-selected': activeObjectId === item.memberObjectId }"
                  @click="selectPlacement(item)"
                >
                  <OsIcon name="pin" :size="13" />
                  <span class="island__pub-name">{{ item.name }}</span>
                  <span class="os-mono os-meta">({{ item.gridX }}, {{ item.gridY }})</span>
                </button>
              </li>
            </ul>
          </fieldset>
        </template>

        <!-- Owner Island Studio Mode -->
        <template v-else>
          <!-- Inventory & Object-Catalog Progress -->
          <fieldset class="os-group island__group">
            <legend>인벤토리 · 도감 진행률</legend>
            <div class="island__progress-head">
              <span class="os-meta">
                <template v-if="catalog">도감 {{ catalog.collectedCount }} / {{ catalog.totalCount }}</template>
                <template v-else-if="inventoryLoaded">배치 {{ placements.length }} / 보유 {{ inventory.length }}</template>
                <template v-else>배치된 오브젝트 {{ placements.length }}개</template>
              </span>
              <span class="os-badge os-badge--lime os-mono">{{ progressPercent }}%</span>
            </div>
            <div class="os-progress" aria-hidden="true">
              <span :style="{ width: progressPercent + '%' }" />
            </div>

            <div class="island__inv-buttons">
              <button
                v-if="!inventoryLoaded"
                type="button"
                class="os-btn os-btn--sm"
                :disabled="busy"
                @click="loadInventory"
              >
                <OsIcon name="collection" :size="13" />
                <span>보유 오브젝트 불러오기</span>
              </button>
              <button
                type="button"
                class="os-btn os-btn--sm"
                :disabled="busy"
                @click="loadCatalog"
              >
                <OsIcon name="sparkle" :size="13" />
                <span>도감 수집률 확인</span>
              </button>
            </div>

            <template v-if="inventoryLoaded">
              <div v-if="unplaced.length" class="island__add-row">
                <select v-model="selected" class="os-select" aria-label="배치할 오브젝트" :disabled="busy">
                  <option value="">보유 오브젝트 선택 ({{ unplaced.length }})</option>
                  <option v-for="item in unplaced" :key="item.memberObjectId" :value="String(item.memberObjectId)">
                    {{ item.name }}
                  </option>
                </select>
                <button type="button" class="os-btn os-btn--lime os-btn--sm" :disabled="busy || !selected" @click="addObject">
                  <OsIcon name="plus" :size="13" />
                  <span>배치에 추가</span>
                </button>
              </div>
              <p v-else class="os-meta">추가할 수 있는 오브젝트가 없어요.</p>
            </template>
          </fieldset>

          <!-- Placement Editor -->
          <form class="island__form" @submit.prevent="saveLayout">
            <fieldset class="os-group island__group">
              <legend>오브젝트 배치 ({{ placements.length }})</legend>
              <p class="os-meta island__guide">
                가로 {{ island.width }}칸 · 세로 {{ island.height }}칸. 왼쪽 위가 (0, 0)입니다.
              </p>

              <div v-if="!placements.length" class="os-empty island__mini-empty">
                <OsPixelSprites kind="ghost" :size="36" />
                <p>보유 오브젝트를 불러와 여행섬에 배치해 보세요.</p>
              </div>

              <div v-else class="island__placement-list">
                <fieldset
                  v-for="(item, index) in placements"
                  :key="item.memberObjectId"
                  class="os-group island__item-card"
                  :class="{ 'is-active': activeObjectId === item.memberObjectId }"
                  :disabled="busy"
                  @click="activeObjectId = item.memberObjectId"
                >
                  <legend>{{ item.name }}</legend>
                  <div class="island__coord-grid">
                    <label class="os-field">
                      가로
                      <input v-model.number="item.gridX" class="os-input os-mono" type="number" min="0" :max="island.width - 1" required>
                    </label>
                    <label class="os-field">
                      세로
                      <input v-model.number="item.gridY" class="os-input os-mono" type="number" min="0" :max="island.height - 1" required>
                    </label>
                    <label class="os-field">
                      회전
                      <select v-model.number="item.rotation" class="os-select os-mono" :disabled="!isRotatable(item)">
                        <option v-for="angle in [0, 90, 180, 270]" :key="angle" :value="angle">{{ angle }}°</option>
                      </select>
                    </label>
                  </div>
                  <div class="island__item-foot">
                    <button
                      type="button"
                      class="os-btn os-btn--danger os-btn--sm"
                      @click.stop="removePlacement(index)"
                    >
                      <OsIcon name="trash" :size="12" />
                      <span>배치 해제</span>
                    </button>
                  </div>
                </fieldset>
              </div>

              <button class="os-btn os-btn--primary os-btn--block" :disabled="busy">
                <OsIcon name="check" :size="14" />
                <span>배치 저장</span>
              </button>
            </fieldset>
          </form>

          <!-- Island Metadata Form -->
          <form class="island__form" @submit.prevent="saveInfo">
            <fieldset class="os-group island__group">
              <legend>여행섬 정보 설정</legend>
              <label class="os-field">
                여행섬 이름
                <input v-model="name" class="os-input" maxlength="100" required :readonly="busy">
              </label>
              <label class="os-field">
                공개 범위
                <select v-model="visibility" class="os-select" :disabled="busy">
                  <option value="PRIVATE">나만 보기</option>
                  <option value="PUBLIC">공개</option>
                </select>
              </label>
              <button class="os-btn os-btn--block" :disabled="busy">여행섬 정보 저장</button>
              <RouterLink
                v-if="island.visibility === 'PUBLIC'"
                class="os-btn os-btn--sm os-btn--block"
                :to="{ path: '/island', query: { islandId: island.islandId } }"
              >
                <OsIcon name="share" :size="13" />
                <span>공개 여행섬 주소 열기</span>
              </RouterLink>
            </fieldset>
          </form>
        </template>
      </aside>
    </div>

    <!-- Bottom Statusbar -->
    <footer class="os-statusbar island__statusbar">
      <span>{{ isPublicView ? '공개 여행섬 뷰어' : '10×10 여행섬 스튜디오' }}</span>
      <span v-if="island" class="os-mono">배치 {{ placements.length }}개</span>
      <span v-if="island" class="os-mono">v{{ island.version ?? 0 }}</span>
      <span v-if="hoveredCell" class="os-mono">타일 ({{ hoveredCell.x }}, {{ hoveredCell.y }})</span>
    </footer>
  </div>
</template>

<style scoped>
.island {
  background: var(--os-paper);
}

.island__toolbar {
  gap: 8px;
}

.island__title-group {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex-wrap: wrap;
}

.island__title {
  font-size: var(--os-text-md);
  color: var(--os-ink);
}

.island__toolbar-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.island__feedback {
  display: grid;
  gap: 6px;
  padding: 8px 12px 0;
}

.island__gate {
  display: grid;
  place-items: center;
}

.island__gate-card {
  max-width: 440px;
  width: 100%;
  padding: 28px 20px;
}

.island__workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  flex: 1;
  min-height: 0;
}

.island__stage {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px 18px;
  background: linear-gradient(180deg, #f5fbff 0%, #e7f4ff 100%);
}

.island__stage-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.island__desc {
  margin-top: 3px;
  font-size: var(--os-text-sm);
}

.island__tip {
  font-size: var(--os-text-xs);
}

/* 10x10 Retro Aqua Tile Grid */
.island__canvas-frame {
  padding: 12px 14px 14px 10px;
  background: linear-gradient(180deg, #dff4ff 0%, #c8e9ff 100%);
  border-color: var(--os-line-strong);
  display: grid;
  gap: 4px;
  max-width: 560px;
  width: 100%;
  margin-inline: auto;
}

.island__ruler-x {
  display: grid;
  padding-left: 20px;
  text-align: center;
  font-size: 10px;
  color: var(--os-blue-700);
}

.island__grid-shell {
  display: grid;
  grid-template-columns: 18px minmax(0, 1fr);
  gap: 4px;
  align-items: stretch;
}

.island__ruler-y {
  display: grid;
  align-items: center;
  justify-items: center;
  font-size: 10px;
  color: var(--os-blue-700);
}

.island-grid {
  width: 100%;
  position: relative;
  overflow: hidden;
  border: 1.5px solid var(--os-blue-600);
  border-radius: var(--os-radius-sm);
  background: linear-gradient(135deg, #ecfaff 0%, #d4f1ff 50%, #e4f8ea 100%);
  box-shadow: var(--os-bevel-in), 0 4px 14px rgba(33, 81, 196, .16);
}

.island__cells {
  position: absolute;
  inset: 0;
  display: grid;
}

.island__cell {
  border: 0;
  border-right: 1px dashed rgba(47, 105, 228, .2);
  border-bottom: 1px dashed rgba(47, 105, 228, .2);
  background: transparent;
  padding: 0;
  cursor: default;
  transition: background var(--os-fast);
}

.island__cell.is-targetable {
  cursor: crosshair;
}

.island__cell.is-targetable:hover {
  background: rgba(233, 255, 110, .42);
}

.island-tile {
  position: absolute;
  display: grid;
  place-items: center;
  padding: 2px;
  border: 1.5px solid var(--os-blue-500);
  border-radius: var(--os-radius-xs);
  background: rgba(255, 255, 255, .92);
  box-shadow: 0 2px 5px rgba(24, 58, 138, .22);
  overflow: hidden;
  cursor: pointer;
  transition: border-color var(--os-fast), box-shadow var(--os-fast), background var(--os-fast);
}

.island-tile:hover {
  border-color: var(--os-blue-700);
  background: var(--os-white);
  z-index: 2;
}

.island-tile.is-selected {
  border-color: var(--os-line-dark);
  background: var(--os-lime-soft);
  box-shadow: 0 0 0 2px var(--os-lime), 0 3px 8px rgba(24, 58, 138, .3);
  z-index: 3;
}

.island-tile img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.island-tile__label {
  font-size: 10px;
  font-weight: 700;
  line-height: 1.15;
  text-align: center;
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.island-tile__coord {
  position: absolute;
  right: 2px;
  bottom: 1px;
  padding: 0 3px;
  border-radius: 2px;
  background: rgba(17, 34, 71, .72);
  color: var(--os-white);
  font-size: 9px;
  line-height: 1.3;
  opacity: 0;
  pointer-events: none;
  transition: opacity var(--os-fast);
}

.island-tile:hover .island-tile__coord,
.island-tile.is-selected .island-tile__coord {
  opacity: 1;
}

/* Object Memory Sub-panel */
.island__memory-panel {
  max-width: 560px;
  width: 100%;
  margin-inline: auto;
}

.island__sub-close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.island__memory-empty {
  display: flex;
  align-items: center;
  gap: 12px;
}

.island__memory-content {
  display: grid;
  gap: 10px;
}

.island__memory-summary {
  display: flex;
  align-items: center;
  gap: 10px;
}

.island__memory-thumb {
  width: 48px;
  height: 48px;
  padding: 4px;
  display: grid;
  place-items: center;
  flex: none;
}

.island__memory-thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.island__memory-meta {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.island__memory-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.island__quick-controls {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.island__nudge {
  display: inline-flex;
  gap: 3px;
}

.island__memory-record {
  padding: 10px 12px;
  display: grid;
  gap: 6px;
  justify-items: start;
}

/* Right Inspector */
.island__inspector {
  border-right: 0;
  border-left: 1px solid var(--os-line);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.island__group {
  display: grid;
  gap: 10px;
}

.island__form {
  display: grid;
}

.island__progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.island__inv-buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.island__add-row {
  display: grid;
  gap: 6px;
}

.island__guide {
  font-size: var(--os-text-xs);
}

.island__mini-empty {
  padding: 18px 10px;
}

.island__placement-list {
  display: grid;
  gap: 8px;
  max-height: 360px;
  overflow: auto;
  padding-right: 2px;
}

.island__item-card {
  padding: 10px;
  display: grid;
  gap: 8px;
  cursor: pointer;
}

.island__item-card.is-active {
  border-color: var(--os-blue-500);
  background: var(--os-sky-25);
}

.island__coord-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
}

.island__coord-grid .os-input,
.island__coord-grid .os-select {
  min-height: 30px;
  padding: 4px 6px;
  font-size: var(--os-text-sm);
}

.island__item-foot {
  display: flex;
  justify-content: flex-end;
}

.island__public-list {
  max-height: 320px;
  overflow: auto;
}

.island__pub-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.island__statusbar {
  overflow: hidden;
  white-space: nowrap;
}

@media (max-width: 900px) {
  .island__workspace {
    grid-template-columns: minmax(0, 1fr);
    overflow: auto;
  }

  .island__stage,
  .island__inspector {
    overflow: visible;
  }

  .island__inspector {
    border-left: 0;
    border-top: 1px solid var(--os-line);
  }
}

@media (max-width: 480px) {
  .island__stage {
    padding: 10px;
  }

  .island__canvas-frame {
    padding: 8px;
  }

  .island__memory-empty {
    flex-direction: column;
    text-align: center;
  }
}
</style>
