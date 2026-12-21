<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import OsIcon from '@/os/OsIcon.vue'
import { collectionRegions, REGION_LANDMARK_MAP } from './collectionGeography'
import CollectionFigurine from './CollectionFigurine.vue'

const props = defineProps({
  owned: { type: Set, required: true },
  displayed: { type: Set, required: true },
  placementEffect: Object,
  selectedRegion: String,
  focusedRegion: String,
  preview: Boolean,
})
const emit = defineEmits(['region'])

const hoveredRegion = ref('')
const spotlightStep = ref(0)
let spotlightTimer = null

onMounted(() => {
  if (props.preview) return
  spotlightTimer = setInterval(() => {
    spotlightStep.value += 1
  }, 8500)
})

onBeforeUnmount(() => {
  if (spotlightTimer) clearInterval(spotlightTimer)
})

const mapRegion = region => (region === '세종' ? '대전' : region)

const activeRegions = computed(() => new Set(
  Object.entries(REGION_LANDMARK_MAP)
    .filter(([, item]) => props.displayed.has(item.id))
    .map(([region]) => region),
))

const ownedRegions = computed(() => new Set(
  Object.entries(REGION_LANDMARK_MAP)
    .filter(([, item]) => props.owned.has(item.id))
    .map(([region]) => region),
))

const anchors = {
  서울: [228, 76],
  경기: [256, 108],
  인천: [185, 92],
  강원: [318, 66],
  충북: [286, 130],
  충남: [195, 154],
  대전: [244, 174],
  전북: [222, 206],
  전남: [204, 273],
  광주: [215, 240],
  경북: [350, 152],
  대구: [326, 196],
  경남: [294, 238],
  울산: [374, 214],
  부산: [356, 251],
  제주: [211, 319],
  독도: [448, 134],
}

const pins = Object.entries(REGION_LANDMARK_MAP).map(([region, item]) => ({
  region,
  ...item,
  anchor: anchors[region],
}))

const spreadingPin = computed(() => pins.find(pin => pin.id === props.placementEffect?.id && props.displayed.has(pin.id)))

const uncollectedPins = computed(() =>
  pins
    .filter(pin => !props.owned.has(pin.id))
    .sort((a, b) => a.anchor[1] - b.anchor[1]),
)

const guidedPin = computed(() => {
  const list = uncollectedPins.value
  if (!list.length) return null
  return list[spotlightStep.value % list.length]
})

function statusLabel(id) {
  if (props.displayed.has(id)) return '전시 중'
  if (props.owned.has(id)) return '보유 중'
  return '미수집'
}

const metroEnclaves = new Set(['서울', '인천', '대전', '세종', '광주', '대구', '울산', '부산'])

function isHighlighted(areaId) {
  const mapped = mapRegion(areaId)
  return hoveredRegion.value === mapped || props.focusedRegion === mapped
}

function regionFill(areaId) {
  const mapped = mapRegion(areaId)
  if (props.selectedRegion === mapped) return '#cadcf6'
  if (activeRegions.value.has(mapped)) return '#d6e7fc'
  if (isHighlighted(areaId)) return '#e8f1fd'
  if (ownedRegions.value.has(mapped)) return '#eef7ee'
  return '#ffffff'
}

function regionStroke(areaId) {
  const mapped = mapRegion(areaId)
  if (props.selectedRegion === mapped || isHighlighted(areaId)) return '#3d72e0'
  if (activeRegions.value.has(mapped)) return '#2c5cc6'
  if (ownedRegions.value.has(mapped)) return '#5aa95f'
  return '#8ea3c9'
}
</script>

<template>
  <div class="atlas-stage" aria-label="대한민국 랜드마크 지도">
    <div class="atlas-canvas-wrap">
      <svg class="atlas-svg" viewBox="146 0 332 356" aria-hidden="true">
        <!-- Subtle Cartographic Coordinate Grid -->
        <g stroke="#dce6f5" stroke-width="0.6" pointer-events="none">
          <line x1="146" y1="89" x2="478" y2="89" stroke-dasharray="3 3" />
          <line x1="146" y1="178" x2="478" y2="178" stroke-dasharray="3 3" />
          <line x1="146" y1="267" x2="478" y2="267" stroke-dasharray="3 3" />
          <line x1="229" y1="0" x2="229" y2="356" stroke-dasharray="3 3" />
          <line x1="312" y1="0" x2="312" y2="356" stroke-dasharray="3 3" />
          <line x1="395" y1="0" x2="395" y2="356" stroke-dasharray="3 3" />
        </g>

        <!-- Crisp 1px Offset Drop Plate -->
        <g transform="translate(2 3)" pointer-events="none">
          <path
            v-for="area in collectionRegions"
            :key="'plate-' + area.id"
            :d="area.d"
            fill="#d7e4f7"
          />
        </g>

        <!-- Interactive Regional Polygons -->
        <g class="atlas-peninsula">
          <path
            v-for="area in collectionRegions"
            :key="area.id"
            :d="area.d"
            class="atlas-territory"
            :fill="regionFill(area.id)"
            :stroke="regionStroke(area.id)"
            :stroke-width="
              isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                ? 1.6
                : metroEnclaves.has(area.id)
                  ? 0.9
                  : 1.1
            "
            stroke-linejoin="round"
            @mouseenter="hoveredRegion = mapRegion(area.id)"
            @mouseleave="hoveredRegion = ''"
            @click="emit('region', mapRegion(area.id))"
          />
        </g>

        <!-- Placement Pulse Ring -->
        <g
          v-if="spreadingPin"
          :key="`ripple-${spreadingPin.id}-${placementEffect?.tick || 0}`"
          :transform="`translate(${spreadingPin.anchor.join(' ')})`"
          pointer-events="none"
        >
          <circle class="atlas-pulse-ring" r="28" fill="none" stroke="#3d72e0" stroke-width="2" />
        </g>
      </svg>

      <!-- 17 Interactive Landmark Pins -->
      <button
        v-for="pin in preview ? [] : pins"
        :key="pin.region"
        type="button"
        class="mapped-map-tag"
        :class="{
          'is-displayed': displayed.has(pin.id),
          'is-owned': owned.has(pin.id) && !displayed.has(pin.id),
          'is-hovered': hoveredRegion === pin.region,
          'is-focused': focusedRegion === pin.region,
          'is-selected': selectedRegion === pin.region,
        }"
        :aria-pressed="selectedRegion === pin.region"
        :aria-label="`${pin.label} · ${pin.name} (${statusLabel(pin.id)})`"
        :style="{
          left: ((pin.anchor[0] - 146) / 3.32) + '%',
          top: (pin.anchor[1] / 3.56) + '%',
        }"
        @mouseenter="hoveredRegion = pin.region"
        @mouseleave="hoveredRegion = ''"
        @click="emit('region', pin.region)"
      >
        <span
          v-if="displayed.has(pin.id)"
          class="pin-figurine"
          :class="{ 'is-landing': placementEffect?.id === pin.id }"
          aria-hidden="true"
        >
          <CollectionFigurine :id="pin.id" />
        </span>

        <span v-else-if="owned.has(pin.id)" class="pin-owned-dot" aria-hidden="true">
          <OsIcon name="check" :size="11" />
        </span>

        <span
          v-else
          class="pin-uncollected-dot"
          :class="{ 'is-spotlight': guidedPin?.region === pin.region }"
          aria-hidden="true"
        ></span>

        <span class="map-hover-tooltip">
          <strong>{{ pin.label }}</strong>
          <small>{{ pin.name }} · {{ statusLabel(pin.id) }}</small>
        </span>
      </button>
    </div>

    <!-- Bottom Legend + Quick Recommendation -->
    <div v-if="!preview" class="atlas-footer">
      <div class="atlas-legend" aria-label="지도 범례">
        <span class="legend-item"><i class="legend-swatch is-placed"></i>배치됨</span>
        <span class="legend-item"><i class="legend-swatch is-owned"></i>보유 중</span>
        <span class="legend-item"><i class="legend-swatch is-locked"></i>미수집</span>
      </div>

      <button
        v-if="guidedPin"
        type="button"
        class="os-btn os-btn--sm atlas-guide-btn"
        @click="emit('region', guidedPin.region)"
      >
        <OsIcon name="pin" :size="12" />
        <span>추천: <strong>{{ guidedPin.label }} {{ guidedPin.name }}</strong></span>
      </button>
    </div>
  </div>
</template>

<style scoped>
.atlas-stage {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  height: 100%;
  min-height: 0;
  padding: 12px;
}

.atlas-canvas-wrap {
  position: relative;
  width: min(100%, 420px);
  max-height: calc(100% - 40px);
  aspect-ratio: 332 / 356;
  margin: auto;
}

.atlas-svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.atlas-territory {
  cursor: pointer;
  transition: fill var(--os-fast), stroke var(--os-fast);
}

.atlas-pulse-ring {
  transform-origin: center;
  animation: atlas-pulse 720ms var(--os-ease) forwards;
}

@keyframes atlas-pulse {
  from { opacity: 0.9; transform: scale(0.35); }
  to { opacity: 0; transform: scale(1.65); }
}

.mapped-map-tag {
  position: absolute;
  transform: translate(-50%, -50%);
  padding: 0;
  border: 0;
  background: transparent;
  display: grid;
  place-items: center;
  z-index: 2;
}

.mapped-map-tag:hover,
.mapped-map-tag:focus-visible,
.mapped-map-tag.is-selected,
.mapped-map-tag.is-focused {
  z-index: 12;
}

.pin-figurine {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  padding: 2px;
  border: 1.5px solid var(--os-blue-500);
  border-radius: var(--os-radius);
  background: var(--os-white);
  box-shadow: var(--os-shadow-sm);
  transition: transform var(--os-fast), border-color var(--os-fast);
}

.mapped-map-tag:hover .pin-figurine,
.mapped-map-tag.is-selected .pin-figurine {
  transform: scale(1.12);
  border-color: var(--os-blue-700);
}

.pin-figurine.is-landing {
  animation: pin-pop 360ms var(--os-ease);
}

@keyframes pin-pop {
  0% { transform: scale(0.6); }
  65% { transform: scale(1.18); }
  100% { transform: scale(1); }
}

.pin-owned-dot {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border: 1px solid #2f7a35;
  border-radius: var(--os-radius-sm);
  background: var(--os-grass-soft);
  color: #2f7a35;
  box-shadow: var(--os-shadow-sm);
  transition: transform var(--os-fast);
}

.mapped-map-tag:hover .pin-owned-dot,
.mapped-map-tag.is-selected .pin-owned-dot {
  transform: scale(1.16);
}

.pin-uncollected-dot {
  width: 11px;
  height: 11px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 50%;
  background: var(--os-white);
  transition: transform var(--os-fast), border-color var(--os-fast), background var(--os-fast);
}

.mapped-map-tag:hover .pin-uncollected-dot,
.mapped-map-tag.is-selected .pin-uncollected-dot,
.mapped-map-tag.is-focused .pin-uncollected-dot {
  transform: scale(1.35);
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
}

.pin-uncollected-dot.is-spotlight {
  border-color: var(--os-blue-500);
  box-shadow: 0 0 0 3px rgba(61, 114, 224, 0.22);
}

.map-hover-tooltip {
  position: absolute;
  left: 50%;
  bottom: calc(100% + 6px);
  transform: translateX(-50%);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  padding: 5px 8px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  box-shadow: var(--os-shadow-sm);
  color: var(--os-ink);
  white-space: nowrap;
  pointer-events: none;
  opacity: 0;
  transition: opacity var(--os-fast);
}

.map-hover-tooltip strong {
  font-size: var(--os-text-xs);
  color: var(--os-blue-700);
}

.map-hover-tooltip small {
  font-size: 10.5px;
  color: var(--os-ink-2);
}

.mapped-map-tag:hover .map-hover-tooltip,
.mapped-map-tag:focus-visible .map-hover-tooltip,
.mapped-map-tag.is-selected .map-hover-tooltip {
  opacity: 1;
}

.atlas-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  width: 100%;
  padding-top: 8px;
  border-top: 1px solid var(--os-line-soft);
}

.atlas-legend {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.legend-swatch {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  border: 1px solid var(--os-line-strong);
}

.legend-swatch.is-placed {
  background: var(--os-sky-200);
  border-color: var(--os-blue-500);
}

.legend-swatch.is-owned {
  background: var(--os-grass-soft);
  border-color: var(--os-grass);
}

.legend-swatch.is-locked {
  background: var(--os-white);
  border-color: var(--os-line-strong);
}

.atlas-guide-btn {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
