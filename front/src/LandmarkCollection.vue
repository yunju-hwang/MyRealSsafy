<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, useId } from 'vue'
import CollectionFigurine from './CollectionFigurine.vue'
import LandmarkPlanet from './LandmarkPlanet.vue'
import CuteTrashBin from './CuteTrashBin.vue'
import { collectionCatalog, collectionSlot, collectionVisitPoints, landmarkLayoutKey, REGION_LANDMARK_MAP } from './collectionGeography'
import { readLocal, writeLocal } from './planner/storage'
import { checkVisit, demoRewardsKey, landmarks as existingLandmarks, visitRadius, visitResultMessage, visitRewardsKey } from './visitDemo'

const edgeId = useId()
const edgeImage = content => 'data:image/svg+xml,' + encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200">${content}</svg>`,
)
const rainbowPaint = edgeImage(`
  <linearGradient id="edge" x1="0" x2="0" y1="0" y2="100%">
    <stop stop-color="#ffc4d7" stop-opacity=".62"/>
    <stop offset=".29" stop-color="#ffafba" stop-opacity=".72"/>
    <stop offset=".42" stop-color="#ffe3a4" stop-opacity=".82"/>
    <stop offset=".54" stop-color="#b6eddf" stop-opacity=".72"/>
    <stop offset=".67" stop-color="#a3d9ff" stop-opacity=".67"/>
    <stop offset=".81" stop-color="#c6a4ff" stop-opacity=".66"/>
    <stop offset="1" stop-color="#efbffc" stop-opacity=".58"/>
  </linearGradient>
  <rect width="200" height="200" fill="url(#edge)"/>
`)
const diagonalMask = edgeImage('<path d="M0 0H200V200Z" fill="#fff"/>')
const boardSize = 10
const figureSize = 2
const figuresPerRow = boardSize / figureSize
const landmarks = Object.values(REGION_LANDMARK_MAP)
const visitPoints = { ...Object.fromEntries(existingLandmarks.map(item => [item.id, item.visit])), ...collectionVisitPoints }
const legacyNames = new Map([...existingLandmarks, ...collectionCatalog].map(item => [item.id, item.name]))
const coordinate = (row, column) => String.fromCharCode(65 + row) + (column + 1)
const slots = Array.from({ length: figuresPerRow ** 2 }, (_, index) => {
  const row = Math.floor(index / figuresPerRow) * figureSize
  const column = (index % figuresPerRow) * figureSize
  return {
    number: index + 1,
    coordinates: coordinate(row, column) + '–' + coordinate(row + figureSize - 1, column + figureSize - 1),
    landmark: landmarks[index],
  }
})

function readRewards(key) {
  const stored = readLocal(key, [])
  return new Set(Array.isArray(stored) ? stored : [])
}

const demo = ref(false)
const realRewards = ref(readRewards(visitRewardsKey))
const demoRewards = ref(readRewards(demoRewardsKey))
const mapPlacements = ref(readLocal(landmarkLayoutKey, {}) || {})
const displayedOnMap = computed(() => {
  const names = new Set(Object.values(mapPlacements.value))
  return new Set(landmarks.filter(item =>
    realRewards.value.has(item.id) && (names.has(item.name) || names.has(legacyNames.get(item.id))),
  ).map(item => item.id))
})
const collected = computed(() => demo.value ? demoRewards.value : realRewards.value)
const isCollected = item => collected.value.has(item.id)
const selected = ref(landmarks.find(isCollected) ?? null)
const collectedCount = computed(() => landmarks.filter(isCollected).length)
const details = ref(null)
const status = ref('')
const checking = ref(false)
let visitRequest = 0

function cancelVisit() {
  visitRequest++
  checking.value = false
  status.value = ''
}

function selectLandmark(item) {
  if (selected.value?.id !== item.id) cancelVisit()
  selected.value = item
  if (window.matchMedia?.('(max-width: 650px)').matches) {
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
    realRewards.value = rewards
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
  const point = visitPoints[item.id]
  if (!point || !navigator.geolocation) {
    status.value = visitResultMessage({ state: 'unavailable' })
    return
  }
  const request = ++visitRequest
  checking.value = true
  status.value = ''
  navigator.geolocation.getCurrentPosition(position => {
    if (request !== visitRequest) return
    checking.value = false
    const result = checkVisit(position.coords, point)
    if (result.state === 'within-range') saveReward(item, visitRewardsKey)
    else status.value = visitResultMessage(result)
  }, error => {
    if (request !== visitRequest) return
    checking.value = false
    status.value = visitResultMessage({ state: error.code === 1 ? 'denied' : 'unavailable' })
  }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
}

function refreshRewards(event) {
  if (event.key === visitRewardsKey || event.key === null) realRewards.value = readRewards(visitRewardsKey)
  if (event.key === demoRewardsKey || event.key === null) demoRewards.value = readRewards(demoRewardsKey)
  if (event.key === landmarkLayoutKey || event.key === null) mapPlacements.value = readLocal(landmarkLayoutKey, {}) || {}
}

onMounted(() => window.addEventListener('storage', refreshRewards))
onUnmounted(() => {
  visitRequest++
  window.removeEventListener('storage', refreshRewards)
})
</script>

<template>
  <section
    class="clay-collection"
    aria-labelledby="clay-collection-title"
    :style="{ '--clay-flowing-edge': `url(#${edgeId}-flow)`, '--clay-still-edge': `url(#${edgeId}-still)` }"
  >
    <svg class="clay-collection-effects" aria-hidden="true" width="0" height="0">
      <defs>
        <filter
          v-for="mode in ['still', 'flow']"
          :id="edgeId + '-' + mode"
          :key="mode"
          x="-15%" y="-15%" width="130%" height="130%"
          primitiveUnits="objectBoundingBox"
          color-interpolation-filters="sRGB"
        >
          <feComponentTransfer in="SourceAlpha" result="silhouette">
            <feFuncA type="linear" slope="3" intercept="-.12"/>
          </feComponentTransfer>
          <feMorphology in="silhouette" operator="dilate" radius=".019" result="expanded"/>
          <feComposite in="expanded" in2="silhouette" operator="out" result="outline"/>
          <feImage :href="diagonalMask" x="-.08" y="-.08" width="1.16" height="1.16" preserveAspectRatio="none" result="rightHalf"/>
          <feComposite in="outline" in2="rightHalf" operator="out" result="grayHalf"/>
          <feFlood flood-color="#c1c7d2" flood-opacity=".42" result="gray"/>
          <feComposite in="gray" in2="grayHalf" operator="in" result="grayRim"/>
          <feMorphology in="silhouette" operator="dilate" radius=".033" result="expandedColor"/>
          <feComposite in="expandedColor" in2="silhouette" operator="out" result="colorOutline"/>
          <feComposite in="colorOutline" in2="rightHalf" operator="in" result="colorHalf"/>
          <feImage :href="rainbowPaint" x="-.5" y="-.35" width="2" height="1.7" preserveAspectRatio="none" result="rainbow"/>
          <feOffset in="rainbow" result="light">
            <animate v-if="mode === 'flow'" attributeName="dy" values="-.13;.13;-.13" calcMode="spline"
              keySplines=".42 0 .58 1;.42 0 .58 1" dur="15s" repeatCount="indefinite"/>
          </feOffset>
          <feComposite in="light" in2="colorHalf" operator="in" result="rim"/>
          <feGaussianBlur in="rim" stdDeviation=".009" result="glow"/>
          <feMerge>
            <feMergeNode in="glow"/>
            <feMergeNode in="grayRim"/>
            <feMergeNode in="rim"/>
            <feMergeNode in="SourceGraphic"/>
          </feMerge>
        </filter>
      </defs>
    </svg>
    <header class="clay-collection-header">
      <div>
        <RouterLink class="clay-collection-back" to="/desktop">← My desktop</RouterLink>
        <h1 id="clay-collection-title">수집한 랜드마크</h1>
      </div>
      <div class="clay-collection-tools">
        <button type="button" class="clay-collection-demo" :aria-pressed="demo" @click="toggleDemo">체험 모드</button>
        <p class="clay-collection-count">
          <span>{{ demo ? '체험 수집' : '수집 완료' }}</span>
          <strong>{{ collectedCount }} / {{ landmarks.length }}</strong>
        </p>
      </div>
    </header>

    <div class="clay-collection-layout">
      <div class="clay-collection-cabinet">
        <div class="clay-collection-board" role="group" aria-label="5×5 랜드마크 진열장">
          <template v-for="{ number, coordinates, landmark } in slots" :key="number">
            <button
              v-if="landmark"
              type="button"
              class="clay-collection-slot clay-collection-cell"
              :class="{ 'is-locked': !isCollected(landmark) }"
              :aria-pressed="selected?.id === landmark.id"
              :aria-label="coordinates + ' · ' + landmark.name + ' · ' + (isCollected(landmark) ? '수집 완료' : '미수집')"
              :title="landmark.name"
              @click="selectLandmark(landmark)"
            >
              <span class="clay-collection-sculpture">
                <CollectionFigurine :id="landmark.id" class="clay-collection-figure"/>
              </span>
              <span v-if="!isCollected(landmark)" class="clay-collection-lock" aria-hidden="true"></span>
            </button>
            <span v-else class="clay-collection-slot clay-collection-cell is-empty" aria-hidden="true"></span>
          </template>
        </div>
      </div>

      <div class="clay-collection-sidebar">
      <RouterLink class="clay-collection-map-link" :to="{ path: '/collection', query: { view: 'map' } }">
        <span class="clay-collection-map-label">
          <strong>랜드마크 지도 열기</strong>
          <span aria-hidden="true">↗</span>
        </span>
        <LandmarkPlanet class="clay-collection-map-preview" :owned="realRewards" :displayed="displayedOnMap" preview aria-hidden="true"/>
      </RouterLink>
      <aside ref="details" class="clay-collection-details" aria-label="랜드마크 상세">
        <template v-if="selected">
          <div class="clay-collection-display" :class="{ 'is-locked': !isCollected(selected) }">
            <span class="clay-collection-sculpture">
              <CollectionFigurine :key="selected.id" :id="selected.id" class="clay-collection-figure"/>
            </span>
          </div>
          <h2>{{ selected.name }}</h2>
          <p>{{ selected.label }}</p>
          <strong class="clay-collection-status" :class="{ 'is-owned': isCollected(selected) }">
            {{ isCollected(selected) ? (demo ? '체험 수집 완료' : '수집 완료') : '미수집' }}
          </strong>
          <p v-if="demo" class="clay-collection-help">체험 기록은 실제 방문 기록과 따로 저장돼요.</p>
          <template v-if="!isCollected(selected)">
            <button v-if="demo" type="button" class="primary clay-collection-action" @click="collectDemo">체험 수집</button>
            <template v-else-if="visitPoints[selected.id]">
              <p class="clay-collection-help">{{ visitPoints[selected.id].name }} 기준 {{ visitRadius }}m 이내에서 인증할 수 있어요.</p>
              <button type="button" class="primary clay-collection-action" :disabled="checking" @click="verifyLocation">
                {{ checking ? '위치 확인 중…' : '현재 위치 인증' }}
              </button>
            </template>
          </template>
          <p v-if="status" class="clay-collection-help" role="status">{{ status }}</p>
        </template>
        <template v-else>
          <h2>아직 수집한 랜드마크가 없어요</h2>
          <p>방문을 인증한 랜드마크는 진열장에 자동으로 들어와요. 피규어를 눌러 이름과 지역을 볼 수 있어요.</p>
        </template>
      </aside>
      </div>
    </div>
    <CuteTrashBin context-label="랜드마크"/>
  </section>
</template>

<style scoped>
.clay-collection {
  width: min(100%, 880px);
  margin: auto;
  padding: clamp(10px, 1.8vw, 22px);
  color: #13233d;
}

.clay-collection-effects { position: absolute; pointer-events: none; }

.clay-collection-header {
  display: flex;
  justify-content: space-between;
  align-items: end;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}

.clay-collection-header h1 {
  margin: 4px 0 0;
  color: inherit;
  font-size: clamp(1.4rem, 3.3vw, 2.05rem);
}

.clay-collection-back {
  color: #3a5b8c;
  font-size: .85rem;
}

.clay-collection-count {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 6px 12px;
  border: 1px solid rgba(20, 46, 94, 0.12);
  border-radius: 10px;
  background: #f3f7fe;
  color: #13233d;
  font-size: .78rem;
}

.clay-collection-count strong { font-size: 1.15rem; }

.clay-collection-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.clay-collection-demo {
  min-height: 38px;
  padding: 5px 10px;
  border: 1px solid rgba(20, 46, 94, 0.14);
  border-radius: 9px;
  background: #f3f7fe;
  color: #13233d;
  font-weight: 750;
  cursor: pointer;
}

.clay-collection-demo[aria-pressed="true"] {
  border-color: #eab308;
  background: #fef3c7;
  color: #78350f;
}

.clay-collection-layout {
  display: grid;
  grid-template-columns: minmax(0, min(485px, calc(100dvh - 205px))) minmax(250px, 1fr);
  align-items: center;
  justify-content: center;
  gap: clamp(14px, 2.2vw, 26px);
}

.clay-collection-cabinet {
  min-width: 0;
  padding: clamp(6px, 1.2vw, 11px);
  border: 1px solid rgba(246, 215, 140, 0.28);
  border-radius: 18px;
  background: linear-gradient(150deg, rgba(66, 74, 108, 0.72), rgba(28, 38, 66, 0.86) 65%, rgba(18, 26, 48, 0.92));
  box-shadow: inset 0 1px rgba(255, 244, 214, 0.35), 0 16px 34px rgba(5, 11, 31, 0.45);
}

.clay-collection-board {
  --cabinet-gap: clamp(2px, .48vw, 5px);
  display: grid;
  grid-template-columns: repeat(10, minmax(0, 1fr));
  grid-template-rows: repeat(10, minmax(0, 1fr));
  gap: var(--cabinet-gap);
  aspect-ratio: 1;
}

.clay-collection-slot {
  grid-column: span 2;
  grid-row: span 2;
  min-width: 0;
  min-height: 0;
}

.clay-collection-cell {
  position: relative;
  display: grid;
  min-width: 0;
  min-height: 0;
  place-items: center;
  padding: 0;
  border: 1px solid #9ca8c453;
  border-radius: clamp(3px, .55vw, 8px);
  background: radial-gradient(ellipse at 45% 84%, #7f879c, #4c5670 75%);
  box-shadow: inset 0 2px 3px #11192b85;
}

button.clay-collection-cell { cursor: pointer; }

.clay-collection-cell.is-empty,
.clay-collection-cell.is-locked {
  background: #29334a;
  border-color: #8da2c52c;
}

button.clay-collection-cell:hover,
button.clay-collection-cell[aria-pressed="true"] {
  border-color: #f6d78c;
}

button.clay-collection-cell:focus-visible {
  z-index: 1;
  outline: 2px solid #ffe2a0;
  outline-offset: 1px;
}

.clay-collection-sculpture {
  display: block;
  width: 92%;
  height: 92%;
}

.clay-collection-figure {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
  filter: drop-shadow(0 2px 2px #10182c85);
}

.is-locked .clay-collection-sculpture { filter: var(--clay-flowing-edge); }
.is-locked .clay-collection-figure { opacity: .52; filter: grayscale(1); }

@media (prefers-reduced-motion: reduce) {
  .is-locked .clay-collection-sculpture { filter: var(--clay-still-edge); }
}

.clay-collection-lock {
  position: absolute;
  right: 7%;
  bottom: 8%;
  width: clamp(7px, 1vw, 12px);
  height: clamp(5px, .75vw, 9px);
  border-radius: 2px;
  background: #d4dbed;
}

.clay-collection-lock::before {
  content: '';
  position: absolute;
  inset: -65% 22% 80%;
  border: 1px solid #d4dbed;
  border-radius: 6px 6px 0 0;
}

.clay-collection-details {
  display: grid;
  justify-items: start;
  gap: 6px;
  min-width: 0;
  padding: clamp(12px, 2vw, 22px);
  border: 1px solid rgba(20, 46, 94, 0.11);
  border-radius: 16px;
  background: linear-gradient(155deg, #ffffff, #f4f8ff);
  color: #13233d;
  box-shadow: 0 8px 22px rgba(20, 44, 92, 0.06);
}

.clay-collection-sidebar {
  display: grid;
  gap: 12px;
  min-width: 0;
}

.clay-collection-map-link {
  display: grid;
  gap: 8px;
  min-width: 0;
  padding: 12px 12px 12px;
  border: 1px solid rgba(59, 130, 246, 0.18);
  border-radius: 16px;
  background: linear-gradient(155deg, #ffffff, #f2f7ff);
  color: #13233d;
  box-shadow: 0 8px 22px rgba(20, 44, 92, 0.06);
  text-decoration: none;
  transition: border-color 160ms ease, box-shadow 160ms ease, transform 160ms ease;
}

.clay-collection-map-link:hover,
.clay-collection-map-link:focus-visible {
  border-color: rgba(59, 130, 246, 0.42);
  box-shadow: 0 12px 26px rgba(59, 130, 246, 0.14);
  transform: translateY(-1px);
}

#app .clay-collection .clay-collection-map-link .clay-collection-map-preview {
  width: 100%;
  height: clamp(148px, 22dvh, 192px);
  flex: none;
  padding: 10px 8px;
  border-radius: 12px !important;
  border: 1px solid rgba(59, 130, 246, 0.14) !important;
  background: radial-gradient(circle at 50% 48%, #f7fbff 0%, #e7f1ff 66%, #d9e9fe 100%) !important;
  overflow: hidden;
  pointer-events: none;
}

#app .clay-collection .clay-collection-map-preview .diorama-canvas-wrap {
  width: auto;
  height: 100%;
  max-width: 100%;
  aspect-ratio: 332 / 356;
}

.clay-collection-map-label {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: #13233d;
  font-size: .9rem;
}

.clay-collection-details h2,
.clay-collection-details p {
  margin: 0;
  color: inherit;
}

.clay-collection-details .clay-collection-help { color: #4c6489; font-size: .82rem; }
.clay-collection-action { margin-top: 5px; }
.clay-collection-details { scroll-margin-top: 96px; }

.clay-collection-details h2 { font-size: clamp(1rem, 2vw, 1.35rem); }

.clay-collection-display {
  display: grid;
  width: 100%;
  min-height: 130px;
  place-items: center;
  border-radius: 12px;
  background: radial-gradient(ellipse at center 78%, #d7e5fb, #eef5ff 74%);
}

.clay-collection-display .clay-collection-sculpture {
  width: min(100%, 170px);
  height: auto;
  aspect-ratio: 1;
}

.clay-collection-status {
  padding: 4px 9px;
  border-radius: 6px;
  background: #eaf1fc;
  color: #2b446c;
  font-size: .8rem;
}

.clay-collection-status.is-owned {
  background: #fef3c7;
  color: #8a5200;
}

@media (max-width: 650px) {
  .clay-collection-layout { grid-template-columns: minmax(0, 1fr); }
  .clay-collection-display .clay-collection-sculpture { width: 136px; }
}
</style>
