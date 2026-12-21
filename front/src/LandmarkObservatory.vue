<script setup>
import { computed, getCurrentInstance, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { getActivePinia } from 'pinia'
import { useRoute } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import LandmarkPlanet from './LandmarkPlanet.vue'
import CollectionFigurine from './CollectionFigurine.vue'
import { collectionCatalog, REGION_LANDMARK_MAP, collectionSlot, collectionVisitPoints, landmarkLayoutKey } from './collectionGeography'
import { readLocal, writeLocal } from './planner/storage'
import { fetchServerInventory, resolveLandmarkId, verifyRegionArrival } from './regionArrival'
import { useAuth } from './stores/auth'
import { checkVisit, demoRewardsKey, landmarks as existingLandmarks, visitRadius, visitResultMessage, visitRewardsKey } from './visitDemo'

defineProps({ fromCollection: Boolean })
const route = useRoute()
const router = getCurrentInstance()?.appContext.config.globalProperties.$router ?? null
const auth = getActivePinia() ? useAuth() : null
const demo = ref(route.query.demo === '1')

const earlierItems = [...existingLandmarks, ...collectionCatalog]
const landmarks = Object.entries(REGION_LANDMARK_MAP).map(([region, item]) => ({
  ...earlierItems.find(entry => entry.id === item.id),
  ...item,
  region,
  ...(collectionVisitPoints[item.id] && { visit: collectionVisitPoints[item.id] }),
}))
const legacyNames = new Map(earlierItems.map(item => [item.id, item.name]))
const matches = (name, item) => name === item.name || name === legacyNames.get(item.id)
const reservedSlots = new Set(landmarks.map(collectionSlot))
const regionGroups = ['전체', '수도권', '강원·충청', '전라·제주', '경상·독도']

const demoLayoutKey = 'tripbit.observatory.demo-layout.v1'
const stored = readLocal(landmarkLayoutKey, {}) || {}
const initialDemo = readLocal(demoRewardsKey, [])
const demoOwned = ref(Array.isArray(initialDemo) ? initialDemo : [])
const realCells = ref(stored)
const demoCells = ref(readLocal(demoLayoutKey, {}) || {})
const cells = computed(() => demo.value ? demoCells.value : realCells.value)
const storedRewards = readLocal(visitRewardsKey, [])
const priorRewards = ref(new Set(Array.isArray(storedRewards) ? storedRewards : []))
const serverInventory = ref([])
const serverOwned = ref(new Set())
const owned = computed(() => demo.value ? new Set(demoOwned.value) : (auth?.member ? serverOwned.value : priorRewards.value))
const inventory = computed(() => landmarks.filter(item => owned.value.has(item.id)))
const displayed = computed(() => new Set(inventory.value
  .filter(item => Object.values(cells.value).some(name => matches(name, item))).map(item => item.id)))

const selectedRegion = ref('')
const selectedGroup = ref('전체')
const activeId = ref('')
const landmarkList = ref(null)
const mapPanel = ref(null)
const notice = ref('')
const placementEffect = ref(null)
const locatingId = ref('')
const visitResults = ref({})
let spreadTick = 0
let spreadTimer = null
let requestId = 0
let inventoryRequestId = 0
let noticeTimer = null

async function refreshServerInventory() {
  if (!auth?.member) {
    serverInventory.value = []
    serverOwned.value = new Set()
    return
  }
  const token = ++inventoryRequestId
  try {
    const { items, landmarkIds } = await fetchServerInventory(auth)
    if (token !== inventoryRequestId) return
    serverInventory.value = items
    serverOwned.value = landmarkIds
  } catch {
    if (token !== inventoryRequestId) return
  }
}

watch(() => auth?.member?.memberId, memberId => {
  if (memberId != null) {
    refreshServerInventory()
  } else {
    inventoryRequestId++
    serverInventory.value = []
    serverOwned.value = new Set()
  }
}, { immediate: true })

const visible = computed(() => {
  const list = landmarks.filter(item => {
    if (selectedRegion.value) return item.region === selectedRegion.value
    if (selectedGroup.value !== '전체') return item.group === selectedGroup.value
    return true
  })
  return [...list].sort((a, b) => {
    const rank = item => (displayed.value.has(item.id) ? 0 : owned.value.has(item.id) ? 1 : 2)
    return rank(a) - rank(b)
  })
})

const activeItem = computed(() => {
  if (!visible.value.length) return null
  return visible.value.find(item => item.id === activeId.value) ?? visible.value[0]
})

watch(() => route.query.tab, () => {
  selectedRegion.value = ''
  selectedGroup.value = '전체'
})

function showNotice(text) {
  notice.value = text
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => { notice.value = '' }, 3200)
}

function selectGroup(group) {
  selectedGroup.value = group
  selectedRegion.value = ''
  activeId.value = visible.value[0]?.id ?? ''
}

function handleRegionClick(region) {
  selectedRegion.value = region
  const item = landmarks.find(entry => entry.region === region)
  if (item) activeId.value = item.id
  if (window.matchMedia?.('(max-width: 820px)').matches) {
    nextTick(() => landmarkList.value?.scrollIntoView?.({ block: 'nearest' }))
  }
}

async function showAllLandmarks() {
  selectedRegion.value = ''
  selectedGroup.value = '전체'
  await nextTick()
  landmarkList.value?.focus({ preventScroll: true })
}

function persistPlacement(item, placing) {
  const next = { ...cells.value }
  for (const [slot, name] of Object.entries(next)) {
    if (matches(name, item)) delete next[slot]
  }
  if (placing) {
    const slot = collectionSlot(item)
    if (next[slot]) {
      const free = Array.from({ length: 100 }, (_, index) => index + 1)
        .find(index => !reservedSlots.has(index) && !next[index])
      if (!free) {
        showNotice('기존 배치를 보존할 빈 공간이 없어요.')
        return false
      }
      next[free] = next[slot]
    }
    next[slot] = item.name
  }
  const key = demo.value ? demoLayoutKey : landmarkLayoutKey
  if (!writeLocal(key, next)) {
    showNotice('배치를 브라우저에 저장할 수 없어요.')
    return false
  }
  if (demo.value) demoCells.value = next
  else realCells.value = next
  if (placing) {
    if (window.matchMedia?.('(max-width: 820px)').matches) {
      mapPanel.value?.scrollIntoView?.({ block: 'start', behavior: 'instant' })
    }
    placementEffect.value = { id: item.id, tick: ++spreadTick }
  }
  return true
}

function triggerCollectSpread(item) {
  if (spreadTimer) clearTimeout(spreadTimer)
  placementEffect.value = { id: item.id, tick: ++spreadTick }
}

function toggleDisplay(item) {
  activeId.value = item.id
  if (!owned.value.has(item.id)) return
  const placing = !displayed.value.has(item.id)
  if (persistPlacement(item, placing)) {
    showNotice(placing ? item.label + ' 지도에 표시됨' : item.label + ' 지도에서 숨김')
  }
}

function selectLocked(item) {
  activeId.value = item.id
}

function unlockDemo(item) {
  if (!demo.value || owned.value.has(item.id)) return
  const updated = [...demoOwned.value, item.id]
  if (!writeLocal(demoRewardsKey, updated)) {
    showNotice('시연 수집을 브라우저에 저장할 수 없어요.')
    return
  }
  demoOwned.value = updated
  activeId.value = item.id
  if (persistPlacement(item, true)) {
    triggerCollectSpread(item)
    showNotice(item.label + ' 탐험 기록 완료')
  }
}

function visitFeedback(result) {
  if (!result) return ''
  if (result.message) return result.message
  return visitResultMessage(result)
}

function locate(item) {
  if (demo.value) return
  if (locatingId.value) return
  if (!auth?.member && import.meta.env.MODE !== 'test') {
    const message = '로그인 후 지역 도착 인증을 이용할 수 있어요.'
    visitResults.value = { ...visitResults.value, [item.id]: { state: 'error', message } }
    showNotice(message)
    router?.push?.({ path: '/login', query: { next: route?.fullPath || '/collection?view=map' } })
    return
  }
  const target = item.visit
  if (!auth?.member && !target) return
  if (!navigator.geolocation) {
    visitResults.value = { ...visitResults.value, [item.id]: { state: 'unavailable' } }
    return
  }
  const token = ++requestId
  locatingId.value = item.id
  navigator.geolocation.getCurrentPosition(async position => {
    if (token !== requestId) return
    if (!auth?.member) {
      locatingId.value = ''
      const result = checkVisit(position.coords, target)
      visitResults.value = { ...visitResults.value, [item.id]: result }
      if (result.state !== 'within-range' || owned.value.has(item.id)) return
      if (!writeLocal(visitRewardsKey, [...priorRewards.value, item.id])) {
        showNotice('방문은 확인했지만 수집 기록을 저장할 수 없어요. 다시 시도해 주세요.')
        return
      }
      priorRewards.value.add(item.id)
      activeId.value = item.id
      if (persistPlacement(item, true)) triggerCollectSpread(item)
      showNotice(item.name + ' 수집 완료 · 지도에 배치됐어요.')
      return
    }
    try {
      const result = await verifyRegionArrival(auth, position)
      if (token !== requestId) return
      const reward = result?.reward
      const rewardName = reward?.name || item.name
      const grantedLandmarkId = resolveLandmarkId(reward)
      const grantedLandmark = landmarks.find(entry => entry.id === grantedLandmarkId) || null
      if (result?.rewardGranted) {
        await refreshServerInventory()
        if (token !== requestId) return
        const message = reward?.regionName
          ? `${reward.regionName} 도착 인증 완료 · '${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
          : `'${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'granted', message } }
        if (grantedLandmark) {
          activeId.value = grantedLandmark.id
          if (persistPlacement(grantedLandmark, true)) triggerCollectSpread(grantedLandmark)
        }
        showNotice(message)
      } else {
        const message = `이미 받은 지역 랜드마크(${rewardName})예요.`
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'duplicate', message } }
        showNotice(message)
      }
    } catch (failure) {
      if (token === requestId) {
        const message = failure?.message || '지역 도착 인증에 실패했어요. 다시 시도해 주세요.'
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'error', message } }
        showNotice(message)
      }
    } finally {
      if (token === requestId) locatingId.value = ''
    }
  }, error => {
    if (token !== requestId) return
    locatingId.value = ''
    visitResults.value = { ...visitResults.value, [item.id]: { state: error.code === 1 ? 'denied' : 'unavailable' } }
  }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
}

function switchVisitMode() {
  const currentId = activeItem.value?.id
  requestId++
  locatingId.value = ''
  visitResults.value = {}
  demo.value = !demo.value
  if (currentId) activeId.value = currentId
  showNotice(demo.value ? '체험 모드 · 실제 방문 기록과 별도로 저장돼요.' : '실제 방문 수집으로 돌아왔어요.')
}

onMounted(() => {
  try {
    const pendingId = sessionStorage.getItem('tripbit.pendingSpread')
    if (pendingId && displayed.value.has(pendingId)) {
      sessionStorage.removeItem('tripbit.pendingSpread')
      activeId.value = pendingId
      spreadTimer = setTimeout(() => {
        placementEffect.value = { id: pendingId, tick: ++spreadTick }
      }, 160)
    }
  } catch {}
})

onBeforeUnmount(() => {
  requestId++
  if (noticeTimer) clearTimeout(noticeTimer)
  if (spreadTimer) clearTimeout(spreadTimer)
})
</script>

<template>
  <div class="os-app landmark-hub">
    <!-- Top App Toolbar -->
    <div class="os-toolbar" role="toolbar" aria-label="여행 지도 도구">
      <RouterLink
        v-if="fromCollection"
        class="os-btn os-btn--sm hub-collection-return"
        to="/collection"
      >
        <OsIcon name="back" :size="14" />
        보관함
      </RouterLink>

      <div class="group-filters" role="group" aria-label="권역 필터">
        <button
          v-for="group in regionGroups"
          :key="group"
          type="button"
          class="os-chip group-chip"
          :aria-pressed="!selectedRegion && selectedGroup === group"
          @click="selectGroup(group)"
        >{{ group }}</button>
      </div>

      <button
        v-if="selectedRegion"
        type="button"
        class="os-btn os-btn--sm"
        @click="showAllLandmarks"
      >
        <OsIcon name="close" :size="12" />
        {{ selectedRegion }} 필터 해제
      </button>

      <span class="os-toolbar__spacer"></span>

      <button
        type="button"
        class="os-btn os-btn--sm hub-region-badge"
        :class="{ 'is-demo-active': demo }"
        :aria-pressed="demo"
        @click="switchVisitMode"
      >
        <OsIcon name="sparkle" :size="14" />
        {{ demo ? '체험 모드 종료' : '체험 모드' }}
      </button>
    </div>

    <!-- Main 2-Pane Split: Schematic Map Viewer + Landmark Inventory -->
    <div class="hub-main-grid is-disc-rotor">
      <section ref="mapPanel" class="atlas-pane" aria-label="내 랜드마크 지도">
        <div class="atlas-pane__head">
          <span class="os-kicker">KR-ATLAS · SCHEMATIC VIEW</span>
          <span class="os-mono atlas-pane__meta">배치 {{ displayed.size }} / {{ landmarks.length }}</span>
        </div>
        <div class="atlas-pane__well os-well">
          <LandmarkPlanet
            :owned="owned"
            :displayed="displayed"
            :placement-effect="placementEffect"
            :selected-region="selectedRegion"
            :focused-region="activeItem?.region"
            @region="handleRegionClick"
          />
        </div>
      </section>

      <aside class="inventory-pane" aria-label="나의 탐험 기록">
        <div class="inventory-pane__head">
          <div>
            <h2 class="inventory-title">랜드마크 인벤토리</h2>
            <p class="os-meta">보유한 항목을 클릭해 지도 표시를 전환하세요.</p>
          </div>
          <span class="os-badge os-badge--blue os-mono">{{ owned.size }} / {{ landmarks.length }}</span>
        </div>

        <div
          ref="landmarkList"
          class="inventory-list os-well"
          tabindex="0"
          role="region"
          aria-label="랜드마크 목록"
        >
          <ul v-if="visible.length" class="os-list">
            <li v-for="item in visible" :key="item.id">
              <!-- Owned Landmark Row -->
              <button
                v-if="owned.has(item.id)"
                type="button"
                class="os-row hub-vitrine-card"
                :class="{
                  'is-selected': activeItem?.id === item.id,
                  'is-placed': displayed.has(item.id),
                }"
                :aria-pressed="displayed.has(item.id)"
                :aria-label="`${item.label} (${item.name})`"
                @click="toggleDisplay(item)"
              >
                <span class="row-thumb">
                  <CollectionFigurine :id="item.id" />
                </span>
                <span class="row-text">
                  <strong class="row-name">{{ item.name }}</strong>
                  <small class="row-region">{{ item.label }}</small>
                </span>
                <span
                  class="os-badge"
                  :class="displayed.has(item.id) ? 'os-badge--blue' : 'os-badge--green'"
                >
                  {{ displayed.has(item.id) ? '지도 표시' : '보유 중' }}
                </span>
              </button>

              <!-- Locked Landmark Row -->
              <button
                v-else
                type="button"
                class="os-row hub-locked-card"
                :class="{ 'is-selected': activeItem?.id === item.id }"
                @click="selectLocked(item)"
              >
                <span class="row-thumb is-locked">
                  <CollectionFigurine :id="item.id" />
                </span>
                <span class="row-text">
                  <strong class="row-name">{{ item.name }}</strong>
                  <small class="row-region">{{ item.label }}</small>
                </span>
                <span class="os-badge">
                  <OsIcon name="lock" :size="11" />
                  미수집
                </span>
              </button>
            </li>
          </ul>
          <p v-else class="os-empty">선택한 구역의 기록이 없어요.</p>
        </div>

        <!-- Bottom Action Inspector for Active Item -->
        <fieldset v-if="activeItem" class="os-group inventory-inspector">
          <legend>{{ activeItem.label }} · {{ activeItem.name }}</legend>

          <template v-if="owned.has(activeItem.id)">
            <p class="os-meta inspector-copy">
              {{ displayed.has(activeItem.id)
                ? '현재 지도 위에 배치되어 있어요. 버튼을 눌러 숨길 수 있어요.'
                : '보유 중인 랜드마크예요. 지도에 배치해 색칠해 보세요.' }}
            </p>
            <button
              type="button"
              class="os-btn os-btn--block"
              :class="{ 'os-btn--primary': !displayed.has(activeItem.id) }"
              @click="toggleDisplay(activeItem)"
            >
              <OsIcon name="map" :size="14" />
              {{ displayed.has(activeItem.id) ? '지도에서 숨기기' : '지도에 배치하기' }}
            </button>
          </template>

          <template v-else>
            <p v-if="visitResults[activeItem.id]" class="os-alert os-alert--info inspector-status" role="status">
              {{ visitFeedback(visitResults[activeItem.id]) }}
            </p>
            <p v-else-if="demo" class="os-meta inspector-copy">
              체험 수집은 실제 방문 기록과 별도로 저장돼요.
            </p>
            <p v-else-if="activeItem.visit" class="os-meta inspector-copy">
              {{ activeItem.visit.name }} 기준 반경 <span class="os-mono">{{ visitRadius }}m</span> 이내에서 인증할 수 있어요.
            </p>
            <p v-else class="os-meta inspector-copy">
              이 랜드마크의 방문 인증 지점을 준비 중이에요.
            </p>

            <button
              v-if="demo"
              class="os-btn os-btn--primary os-btn--block is-demo"
              type="button"
              @click="unlockDemo(activeItem)"
            >체험 수집</button>
            <button
              v-else-if="activeItem.visit"
              class="os-btn os-btn--primary os-btn--block"
              type="button"
              :aria-label="activeItem.name + ' 위치 인증'"
              :disabled="Boolean(locatingId)"
              @click="locate(activeItem)"
            >
              <OsIcon name="location" :size="14" />
              {{ locatingId === activeItem.id ? '확인 중…' : '현재 위치로 인증' }}
            </button>
          </template>
        </fieldset>
      </aside>
    </div>

    <!-- Bottom Status Bar -->
    <footer class="os-statusbar">
      <span v-if="notice" class="statusbar-notice" role="status">{{ notice }}</span>
      <span v-else>지도에서 지역을 클릭하거나 오른쪽 목록에서 배치를 전환하세요.</span>
      <span class="statusbar-right os-mono">
        배치 {{ displayed.size }} · 보유 {{ owned.size }} / {{ landmarks.length }}
      </span>
    </footer>
  </div>
</template>

<style scoped>
.landmark-hub {
  background: var(--os-paper);
}

.group-filters {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.group-chip {
  min-height: 26px;
  padding: 0 9px;
  font-size: var(--os-text-xs);
}

.hub-region-badge.is-demo-active {
  background: var(--os-sun-soft);
  border-color: var(--os-sun);
  color: #784c00;
}

.hub-main-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(300px, 370px);
  flex: 1;
  min-height: 0;
}

.atlas-pane {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
  padding: 12px 14px;
  background: var(--os-paper);
}

.atlas-pane__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.atlas-pane__meta {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.atlas-pane__well {
  flex: 1;
  min-height: 0;
  background:
    linear-gradient(var(--os-line-soft) 1px, transparent 1px),
    linear-gradient(90deg, var(--os-line-soft) 1px, transparent 1px),
    var(--os-sky-25);
  background-size: 24px 24px;
  overflow: hidden;
}

.inventory-pane {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  padding: 12px 14px;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.inventory-pane__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.inventory-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.inventory-list {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.row-thumb {
  width: 34px;
  height: 34px;
  flex: none;
  padding: 2px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  display: grid;
  place-items: center;
}

.row-thumb.is-locked {
  background: var(--os-sky-50);
  filter: grayscale(1);
  opacity: 0.45;
}

.row-text {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 1px;
}

.row-name {
  font-size: var(--os-text-sm);
  font-weight: 600;
  color: var(--os-ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.row-region {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.inventory-inspector {
  flex: none;
  display: grid;
  gap: 8px;
}

.inspector-copy {
  font-size: var(--os-text-xs);
  line-height: 1.5;
}

.inspector-status {
  font-size: var(--os-text-xs);
  padding: 7px 9px;
}

.statusbar-notice {
  color: var(--os-blue-700);
  font-weight: 600;
}

.statusbar-right {
  margin-left: auto;
  color: var(--os-ink-2);
}

@media (max-width: 820px) {
  .hub-main-grid {
    grid-template-columns: minmax(0, 1fr);
    overflow: auto;
  }

  .atlas-pane {
    min-height: 380px;
  }

  .inventory-pane {
    border-left: 0;
    border-top: 1px solid var(--os-line);
    min-height: 360px;
  }
}
</style>
