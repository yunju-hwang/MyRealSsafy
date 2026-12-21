<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { getActivePinia } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import CollectionFigurine from './CollectionFigurine.vue'
import { collectionCatalog, collectionSlot, collectionVisitPoints, landmarkLayoutKey, REGION_LANDMARK_MAP } from './collectionGeography'
import { readLocal, writeLocal } from './planner/storage'
import { fetchServerInventory, resolveLandmarkId, verifyRegionArrival } from './regionArrival'
import { useAuth } from './stores/auth'
import { checkVisit, demoRewardsKey, landmarks as existingLandmarks, visitRadius, visitResultMessage, visitRewardsKey } from './visitDemo'

const boardSize = 10
const figureSize = 2
const figuresPerRow = boardSize / figureSize
const landmarks = Object.entries(REGION_LANDMARK_MAP).map(([regionKey, item]) => ({ ...item, regionKey }))
const visitPoints = { ...Object.fromEntries(existingLandmarks.map(item => [item.id, item.visit])), ...collectionVisitPoints }
const legacyNames = new Map([...existingLandmarks, ...collectionCatalog].map(item => [item.id, item.name]))
const coordinate = (row, column) => String.fromCharCode(65 + row) + (column + 1)

const slots = Array.from({ length: figuresPerRow ** 2 }, (_, index) => {
  const row = Math.floor(index / figuresPerRow) * figureSize
  const column = (index % figuresPerRow) * figureSize
  return {
    number: index + 1,
    coordinates: coordinate(row, column) + '–' + coordinate(row + figureSize - 1, column + figureSize - 1),
    landmark: landmarks[index] ?? null,
  }
})

const colHeaders = ['1–2', '3–4', '5–6', '7–8', '9–10']
const rowHeaders = ['A–B', 'C–D', 'E–F', 'G–H', 'I–J']

function readRewards(key) {
  const stored = readLocal(key, [])
  return new Set(Array.isArray(stored) ? stored : [])
}

const auth = getActivePinia() ? useAuth() : null
const route = useRoute()
const router = useRouter()

const demo = ref(false)
const localRewards = ref(readRewards(visitRewardsKey))
const serverInventory = ref([])
const serverRewards = ref(new Set())
const demoRewards = ref(readRewards(demoRewardsKey))
const mapPlacements = ref(readLocal(landmarkLayoutKey, {}) || {})
const realRewards = computed(() => auth?.member ? serverRewards.value : localRewards.value)
const displayedOnMap = computed(() => {
  const names = new Set(Object.values(mapPlacements.value))
  return new Set(landmarks.filter(item =>
    realRewards.value.has(item.id) && (names.has(item.name) || names.has(legacyNames.get(item.id))),
  ).map(item => item.id))
})

const collected = computed(() => demo.value ? demoRewards.value : realRewards.value)
const isCollected = item => collected.value.has(item.id)
const selected = ref(landmarks.find(isCollected) ?? null)
const selectedSlot = computed(() => slots.find(slot => slot.landmark?.id === selected.value?.id) ?? null)
const collectedCount = computed(() => landmarks.filter(isCollected).length)
const progressPercent = computed(() => Math.round((collectedCount.value / landmarks.length) * 100))

const details = ref(null)
const status = ref('')
const checking = ref(false)
let visitRequest = 0
let inventoryRequest = 0

async function refreshServerInventory() {
  if (!auth?.member) {
    serverInventory.value = []
    serverRewards.value = new Set()
    return
  }
  const token = ++inventoryRequest
  try {
    const { items, landmarkIds } = await fetchServerInventory(auth)
    if (token !== inventoryRequest) return
    serverInventory.value = items
    serverRewards.value = landmarkIds
  } catch {
    if (token !== inventoryRequest) return
  }
}

watch(() => auth?.member?.memberId, memberId => {
  if (memberId != null) {
    refreshServerInventory()
  } else {
    inventoryRequest++
    serverInventory.value = []
    serverRewards.value = new Set()
  }
}, { immediate: true })

function cancelVisit() {
  visitRequest++
  checking.value = false
  status.value = ''
}

function selectLandmark(item) {
  if (selected.value?.id !== item.id) cancelVisit()
  selected.value = item
  if (window.matchMedia?.('(max-width: 780px)').matches) {
    nextTick(() => details.value?.scrollIntoView?.({ block: 'nearest' }))
  }
}

function toggleDemo() {
  cancelVisit()
  demo.value = !demo.value
  if (!selected.value && demo.value) selected.value = landmarks.find(item => !isCollected(item)) ?? landmarks[0]
}

function placeOnMapLayout(item, layoutStorageKey) {
  const current = { ...(readLocal(layoutStorageKey, {}) || {}) }
  for (const [slot, name] of Object.entries(current)) {
    if (name === item.name || name === legacyNames.get(item.id)) delete current[slot]
  }
  const targetSlot = collectionSlot(item)
  if (current[targetSlot]) {
    const reserved = new Set(landmarks.map(collectionSlot))
    const free = Array.from({ length: 100 }, (_, index) => index + 1)
      .find(index => !reserved.has(index) && !current[index])
    if (free) current[free] = current[targetSlot]
  }
  current[targetSlot] = item.name
  writeLocal(layoutStorageKey, current)
  if (layoutStorageKey === landmarkLayoutKey) mapPlacements.value = current
  try { sessionStorage.setItem('tripbit.pendingSpread', item.id) } catch {}
}

function saveReward(item, key) {
  const rewards = readRewards(key)
  rewards.add(item.id)
  if (!writeLocal(key, [...rewards])) {
    status.value = '이 브라우저에 수집 기록을 저장하지 못했어요. 다시 시도해 주세요.'
    return
  }
  if (key === demoRewardsKey) {
    demoRewards.value = rewards
    placeOnMapLayout(item, 'tripbit.observatory.demo-layout.v1')
  } else {
    localRewards.value = rewards
    placeOnMapLayout(item, landmarkLayoutKey)
  }
  status.value = key === demoRewardsKey ? '체험 수집을 완료했어요.' : '방문 인증을 마치고 수집했어요.'
}

function collectDemo() {
  if (demo.value && selected.value && !isCollected(selected.value)) saveReward(selected.value, demoRewardsKey)
}

function verifyLocation() {
  const item = selected.value
  if (!item || demo.value || checking.value || isCollected(item)) return
  if (!auth?.member && import.meta.env.MODE !== 'test') {
    status.value = '로그인 후 지역 도착 인증을 이용할 수 있어요.'
    router?.push?.({ path: '/login', query: { next: route?.fullPath || '/collection' } })
    return
  }
  const point = visitPoints[item.id]
  if ((!auth?.member && !point) || !navigator.geolocation) {
    status.value = visitResultMessage({ state: 'unavailable' })
    return
  }
  const request = ++visitRequest
  checking.value = true
  status.value = ''
  navigator.geolocation.getCurrentPosition(async position => {
    if (request !== visitRequest) return
    if (!auth?.member) {
      checking.value = false
      const result = checkVisit(position.coords, point)
      if (result.state === 'within-range') saveReward(item, visitRewardsKey)
      else status.value = visitResultMessage(result)
      return
    }
    try {
      const result = await verifyRegionArrival(auth, position)
      if (request !== visitRequest) return
      const reward = result?.reward
      const rewardName = reward?.name || item.name
      const grantedLandmarkId = resolveLandmarkId(reward)
      const grantedLandmark = landmarks.find(entry => entry.id === grantedLandmarkId) || null
      if (result?.rewardGranted) {
        await refreshServerInventory()
        if (request !== visitRequest) return
        if (grantedLandmark) {
          selected.value = grantedLandmark
          placeOnMapLayout(grantedLandmark, landmarkLayoutKey)
        }
        status.value = reward?.regionName
          ? `${reward.regionName} 도착 인증을 완료해 '${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
          : `'${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
      } else {
        status.value = `이미 받은 지역 랜드마크(${rewardName})예요.`
      }
    } catch (failure) {
      if (request === visitRequest) {
        status.value = failure?.message || '지역 도착 인증에 실패했어요. 다시 시도해 주세요.'
      }
    } finally {
      if (request === visitRequest) checking.value = false
    }
  }, error => {
    if (request !== visitRequest) return
    checking.value = false
    status.value = visitResultMessage({ state: error.code === 1 ? 'denied' : 'unavailable' })
  }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
}

function refreshRewards(event) {
  if (event.key === visitRewardsKey || event.key === null) localRewards.value = readRewards(visitRewardsKey)
  if (event.key === demoRewardsKey || event.key === null) demoRewards.value = readRewards(demoRewardsKey)
  if (event.key === landmarkLayoutKey || event.key === null) mapPlacements.value = readLocal(landmarkLayoutKey, {}) || {}
}

function formatCoords(point) {
  if (!point) return ''
  return `${point.latitude.toFixed(4)}°N, ${point.longitude.toFixed(4)}°E`
}

onMounted(() => window.addEventListener('storage', refreshRewards))
onUnmounted(() => {
  visitRequest++
  window.removeEventListener('storage', refreshRewards)
})
</script>

<template>
  <section class="os-app cabinet-app" aria-label="수집품 보관함">
    <!-- App Toolbar -->
    <div class="os-toolbar" role="toolbar" aria-label="보관함 도구">
      <div class="cabinet-progress-wrap">
        <span class="os-kicker">CABINET 5×5</span>
        <div class="os-progress cabinet-progress-bar" :aria-label="`수집 진행률 ${progressPercent}%`">
          <span :style="{ width: progressPercent + '%' }"></span>
        </div>
        <span class="os-mono cabinet-pct">{{ progressPercent }}%</span>
      </div>

      <span class="os-toolbar__spacer"></span>

      <button
        type="button"
        class="os-btn os-btn--sm clay-collection-demo"
        :class="{ 'is-demo-active': demo }"
        :aria-pressed="demo"
        @click="toggleDemo"
      >
        <OsIcon name="sparkle" :size="14" />
        {{ demo ? '체험 모드 ON' : '체험 모드' }}
      </button>

      <RouterLink
        class="os-btn os-btn--sm os-btn--primary clay-collection-map-link"
        :to="{ path: '/collection', query: { view: 'map' } }"
      >
        <OsIcon name="map" :size="14" />
        지도 보기
      </RouterLink>
    </div>

    <!-- Main Split Workspace: 5x5 Display Case + Properties Inspector -->
    <div class="cabinet-workspace">
      <div class="cabinet-stage">
        <div class="cabinet-frame os-panel">
          <div class="cabinet-col-ruler" aria-hidden="true">
            <span class="ruler-corner os-mono">#</span>
            <span v-for="col in colHeaders" :key="col" class="ruler-cell os-mono">{{ col }}</span>
          </div>

          <div class="cabinet-body">
            <div class="cabinet-row-ruler" aria-hidden="true">
              <span v-for="row in rowHeaders" :key="row" class="ruler-cell os-mono">{{ row }}</span>
            </div>

            <div class="cabinet-grid os-well" role="group" aria-label="5×5 랜드마크 진열장">
              <template v-for="{ number, coordinates, landmark } in slots" :key="number">
                <button
                  v-if="landmark"
                  type="button"
                  class="clay-collection-slot cabinet-slot"
                  :class="{
                    'is-locked': !isCollected(landmark),
                    'is-collected': isCollected(landmark),
                    'is-selected': selected?.id === landmark.id,
                  }"
                  :aria-pressed="selected?.id === landmark.id"
                  :aria-label="coordinates + ' · ' + landmark.name + ' · ' + (isCollected(landmark) ? '수집 완료' : '미수집')"
                  :title="landmark.name"
                  @click="selectLandmark(landmark)"
                >
                  <span class="slot-meta">
                    <span class="slot-coord os-mono">{{ coordinates }}</span>
                    <span class="slot-state-icon" aria-hidden="true">
                      <OsIcon v-if="isCollected(landmark)" name="check" :size="12" />
                      <OsIcon v-else name="lock" :size="11" />
                    </span>
                  </span>
                  <span class="slot-artwork">
                    <CollectionFigurine :id="landmark.id" class="slot-figure" />
                  </span>
                  <span class="slot-caption">
                    <strong class="slot-region">{{ landmark.regionKey }}</strong>
                    <span class="slot-name">→ {{ landmark.name }}</span>
                  </span>
                </button>

                <span
                  v-else
                  class="clay-collection-slot cabinet-slot is-empty"
                  aria-hidden="true"
                >
                  <span class="slot-coord os-mono">{{ coordinates }}</span>
                  <span class="slot-empty-mark">EMPTY</span>
                </span>
              </template>
            </div>
          </div>
        </div>
      </div>

      <!-- Right-Hand Properties Inspector -->
      <aside ref="details" class="clay-collection-details cabinet-inspector" aria-label="랜드마크 상세">
        <template v-if="selected">
          <div class="inspector-preview os-well" :class="{ 'is-locked': !isCollected(selected) }">
            <div class="inspector-preview__top">
              <span v-if="selectedSlot" class="os-badge os-mono">{{ selectedSlot.coordinates }}</span>
              <span
                class="os-badge"
                :class="isCollected(selected) ? (demo ? 'os-badge--sun' : 'os-badge--green') : ''"
              >
                {{ isCollected(selected) ? (demo ? '체험 수집 완료' : '수집 완료') : '미수집' }}
              </span>
            </div>
            <div class="inspector-preview__art">
              <CollectionFigurine :key="selected.id" :id="selected.id" class="inspector-figure" />
            </div>
          </div>

          <div class="inspector-title-block">
            <span class="os-badge os-badge--blue">{{ selected.regionKey }} → {{ selected.name }}</span>
            <h2 class="os-heading">{{ selected.name }}</h2>
            <p class="os-meta">{{ selected.label }} · {{ selected.group }}</p>
          </div>

          <fieldset class="os-group inspector-group">
            <legend>표본 속성</legend>
            <dl class="inspector-dl">
              <div class="inspector-dl__row">
                <dt>지역</dt>
                <dd>{{ selected.label }}</dd>
              </div>
              <div class="inspector-dl__row">
                <dt>권역</dt>
                <dd>{{ selected.group }}</dd>
              </div>
              <div class="inspector-dl__row">
                <dt>지도 배치</dt>
                <dd>
                  <span v-if="displayedOnMap.has(selected.id)" class="os-badge os-badge--blue">지도에 배치됨</span>
                  <span v-else class="os-meta">미배치</span>
                </dd>
              </div>
              <div v-if="visitPoints[selected.id]" class="inspector-dl__row">
                <dt>인증 지점</dt>
                <dd>{{ visitPoints[selected.id].name }}</dd>
              </div>
              <div v-if="visitPoints[selected.id]" class="inspector-dl__row">
                <dt>좌표</dt>
                <dd class="os-mono">{{ formatCoords(visitPoints[selected.id]) }}</dd>
              </div>
            </dl>
          </fieldset>

          <fieldset class="os-group inspector-group">
            <legend>방문 인증</legend>
            <p v-if="demo" class="os-alert os-alert--info inspector-note">
              <OsIcon name="info" :size="15" />
              <span>체험 기록은 실제 방문 기록과 따로 저장돼요.</span>
            </p>

            <template v-if="!isCollected(selected)">
              <button
                v-if="demo"
                type="button"
                class="os-btn os-btn--primary os-btn--block clay-collection-action"
                @click="collectDemo"
              >체험 수집</button>
              <template v-else-if="visitPoints[selected.id]">
                <p class="os-meta inspector-help">
                  {{ visitPoints[selected.id].name }} 기준 반경 <span class="os-mono">{{ visitRadius }}m</span> 이내에서 GPS 방문 인증을 할 수 있어요.
                </p>
                <button
                  type="button"
                  class="os-btn os-btn--primary os-btn--block clay-collection-action"
                  :disabled="checking"
                  @click="verifyLocation"
                >
                  <OsIcon name="location" :size="14" />
                  {{ checking ? '위치 확인 중…' : '현재 위치 인증' }}
                </button>
              </template>
            </template>

            <p v-else class="os-alert os-alert--ok inspector-note">
              <OsIcon name="check" :size="15" />
              <span>{{ demo ? '체험 보관함에 등록된 랜드마크예요.' : '방문 인증이 완료된 수집품이에요.' }}</span>
            </p>

            <p v-if="status" class="os-alert os-alert--info inspector-status" role="status">{{ status }}</p>
          </fieldset>
        </template>

        <div v-else class="os-empty inspector-empty">
          <OsIcon name="collection" :size="40" />
          <h2 class="os-heading">랜드마크를 선택하세요</h2>
          <p>왼쪽 5×5 진열장에서 표본 슬롯을 클릭하면 지역 정보와 방문 인증 상태를 확인할 수 있어요.</p>
        </div>
      </aside>
    </div>

    <!-- Bottom Status Bar -->
    <footer class="os-statusbar">
      <span class="clay-collection-count">
        {{ demo ? '체험 수집' : '수집 완료' }}
        <strong class="os-mono">{{ collectedCount }} / {{ landmarks.length }}</strong>
      </span>
      <span>{{ demo ? '모드: 체험 (별도 저장)' : '모드: GPS 방문 인증 (' + visitRadius + 'm)' }}</span>
      <span v-if="selected && selectedSlot" class="statusbar-selected os-mono">
        {{ selectedSlot.coordinates }} · {{ selected.name }}
      </span>
    </footer>
  </section>
</template>

<style scoped>
.cabinet-app {
  background: var(--os-paper);
}

.cabinet-progress-wrap {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.cabinet-progress-bar {
  width: 112px;
}

.cabinet-pct {
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-blue-700);
}

.clay-collection-demo.is-demo-active {
  background: var(--os-sun-soft);
  border-color: var(--os-sun);
  color: #784c00;
}

.cabinet-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 316px;
  flex: 1;
  min-height: 0;
}

.cabinet-stage {
  min-height: 0;
  overflow: auto;
  padding: 16px 18px;
  display: grid;
  place-items: start center;
  background: var(--os-paper);
}

.cabinet-frame {
  width: min(100%, 660px);
  padding: 8px;
  background: var(--os-sky-50);
  border-color: var(--os-line-strong);
}

.cabinet-col-ruler {
  display: grid;
  grid-template-columns: 34px repeat(5, minmax(0, 1fr));
  gap: 4px;
  margin-bottom: 4px;
}

.cabinet-body {
  display: grid;
  grid-template-columns: 34px minmax(0, 1fr);
  gap: 4px;
}

.cabinet-row-ruler {
  display: grid;
  grid-template-rows: repeat(5, minmax(0, 1fr));
  gap: 4px;
}

.ruler-corner,
.ruler-cell {
  display: grid;
  place-items: center;
  font-size: 10px;
  font-weight: 600;
  color: var(--os-ink-3);
  background: var(--os-sky-25);
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-xs);
  min-height: 20px;
}

.cabinet-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  grid-template-rows: repeat(5, minmax(0, 1fr));
  gap: 4px;
  padding: 4px;
  background: var(--os-sky-25);
}

.cabinet-slot {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  gap: 3px;
  min-width: 0;
  aspect-ratio: 1;
  padding: 5px 4px 4px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  color: var(--os-ink);
  text-align: center;
  transition: border-color var(--os-fast), background var(--os-fast), box-shadow var(--os-fast);
}

button.cabinet-slot:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

button.cabinet-slot.is-collected {
  border-color: var(--os-sky-300);
  background: var(--os-white);
}

button.cabinet-slot.is-locked {
  background: var(--os-sky-50);
  border-color: var(--os-line);
}

button.cabinet-slot.is-selected {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: inset 0 0 0 1px var(--os-blue-500);
}

.cabinet-slot.is-empty {
  justify-content: center;
  background: repeating-linear-gradient(
    -45deg,
    var(--os-sky-25),
    var(--os-sky-25) 4px,
    var(--os-sky-50) 4px,
    var(--os-sky-50) 8px
  );
  border-style: dashed;
  border-color: var(--os-line);
  cursor: default;
}

.slot-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  line-height: 1;
}

.slot-coord {
  font-size: 9.5px;
  color: var(--os-ink-3);
}

.slot-state-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  border-radius: var(--os-radius-xs);
}

.is-collected .slot-state-icon {
  background: var(--os-grass-soft);
  color: #2f7a35;
}

.is-locked .slot-state-icon {
  color: var(--os-ink-3);
}

.slot-artwork {
  flex: 1;
  min-height: 0;
  width: 78%;
  display: grid;
  place-items: center;
}

.slot-figure {
  width: 100%;
  height: 100%;
}

.is-locked .slot-figure {
  filter: grayscale(1);
  opacity: 0.42;
}

.slot-caption {
  width: 100%;
  display: grid;
  gap: 1px;
  line-height: 1.15;
}

.slot-region {
  font-size: 10px;
  font-weight: 750;
  color: var(--os-blue-700);
}

.slot-name {
  width: 100%;
  font-size: 10px;
  font-weight: 600;
  line-height: 1.15;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: var(--os-ink);
}

.is-locked .slot-name {
  color: var(--os-ink-2);
}

.slot-empty-mark {
  font-family: var(--os-font-pixel);
  font-size: 8.5px;
  color: var(--os-ink-3);
  opacity: 0.55;
  letter-spacing: 0.06em;
}

/* Right-hand Inspector */
.cabinet-inspector {
  min-height: 0;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.inspector-preview {
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  background:
    linear-gradient(var(--os-line-soft) 1px, transparent 1px),
    linear-gradient(90deg, var(--os-line-soft) 1px, transparent 1px),
    var(--os-white);
  background-size: 16px 16px;
}

.inspector-preview__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.inspector-preview__art {
  width: 132px;
  height: 132px;
  margin: 4px auto;
  display: grid;
  place-items: center;
}

.inspector-preview.is-locked .inspector-figure {
  filter: grayscale(1);
  opacity: 0.48;
}

.inspector-title-block {
  display: grid;
  gap: 2px;
}

.inspector-group {
  display: grid;
  gap: 8px;
}

.inspector-dl {
  margin: 0;
  display: grid;
  gap: 6px;
  font-size: var(--os-text-sm);
}

.inspector-dl__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 5px;
  border-bottom: 1px solid var(--os-line-soft);
}

.inspector-dl__row:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

.inspector-dl dt {
  color: var(--os-ink-3);
  font-size: var(--os-text-xs);
  flex: none;
}

.inspector-dl dd {
  margin: 0;
  color: var(--os-ink);
  font-weight: 600;
  text-align: right;
  font-size: var(--os-text-xs);
}

.inspector-help {
  font-size: var(--os-text-xs);
  line-height: 1.5;
}

.inspector-note,
.inspector-status {
  font-size: var(--os-text-xs);
  padding: 7px 9px;
}

.inspector-empty {
  margin: auto 0;
}

.statusbar-selected {
  margin-left: auto;
  color: var(--os-ink-2);
}

@media (max-width: 820px) {
  .cabinet-workspace {
    grid-template-columns: minmax(0, 1fr);
    overflow: auto;
  }

  .cabinet-stage {
    overflow: visible;
    padding: 12px;
  }

  .cabinet-inspector {
    overflow: visible;
    border-left: 0;
    border-top: 1px solid var(--os-line);
  }
}

@media (max-width: 480px) {
  .cabinet-col-ruler,
  .cabinet-row-ruler {
    display: none;
  }

  .cabinet-body {
    grid-template-columns: minmax(0, 1fr);
  }

  .slot-coord {
    display: none;
  }

  .slot-name {
    font-size: 9.5px;
  }

  .statusbar-selected {
    display: none;
  }
}
</style>
