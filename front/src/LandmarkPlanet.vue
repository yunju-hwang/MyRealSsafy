<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'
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

const svgUid = useId()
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

const mapRegion = region => region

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
  경기: [256, 106],
  인천: [185, 92],
  강원: [318, 66],
  충북: [286, 130],
  충남: [195, 154],
  세종: [236, 149],
  대전: [247, 174],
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

/* Pastel wave palette ordered north → south for the 4-second top-to-bottom coloring sweep */
const wavePalette = {
  강원: '#7ee8fa',
  경기: '#8cc7ff',
  서울: '#ffe47a',
  인천: '#9ee6ff',
  독도: '#a3f7e8',
  충북: '#a8f0c6',
  충남: '#b7f5a2',
  세종: '#e9ff6e',
  경북: '#b9dbff',
  대전: '#d6f98a',
  대구: '#ffd39b',
  전북: '#b5f3d7',
  울산: '#ffc4d6',
  경남: '#c8d6ff',
  광주: '#ffe29c',
  부산: '#9ad8ff',
  전남: '#98f2d8',
  제주: '#ffbfd9',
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
  if (props.selectedRegion === mapped) return '#bfd8ff'
  if (activeRegions.value.has(mapped)) return '#cde2ff'
  if (isHighlighted(areaId)) return '#e4f0ff'
  if (ownedRegions.value.has(mapped)) return '#e2f6e5'
  return '#ffffff'
}

function regionStroke(areaId) {
  const mapped = mapRegion(areaId)
  if (props.selectedRegion === mapped || isHighlighted(areaId)) return '#2f69e4'
  if (activeRegions.value.has(mapped)) return '#2151c4'
  if (ownedRegions.value.has(mapped)) return '#3db35c'
  return '#7e9ed0'
}

function regionWaveStyle(areaId) {
  const anchorY = anchors[areaId]?.[1] ?? 180
  const normalized = Math.max(0, Math.min(1, (anchorY - 50) / 280))
  const delaySec = (normalized * 2.1).toFixed(2)
  return {
    '--wave-color': wavePalette[areaId] || '#b8e8ff',
    '--wave-delay': `${delaySec}s`,
  }
}
</script>

<template>
  <div class="atlas-stage" aria-label="대한민국 랜드마크 지도">
    <div class="atlas-canvas-wrap">
      <svg class="atlas-svg" viewBox="146 0 332 356" aria-hidden="true">
        <defs>
          <!-- Soft Spherical Ocean Aura -->
          <radialGradient :id="`${svgUid}-ocean`" cx="46%" cy="44%" r="58%">
            <stop offset="0%" stop-color="#ffffff" stop-opacity="0.92" />
            <stop offset="48%" stop-color="#e3f4ff" stop-opacity="0.72" />
            <stop offset="85%" stop-color="#c6e4ff" stop-opacity="0.56" />
            <stop offset="100%" stop-color="#9bcaff" stop-opacity="0.28" />
          </radialGradient>

          <!-- 4-Second Top-to-Bottom Sweeping Luminous Coloring Band -->
          <linearGradient :id="`${svgUid}-sweep`" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#38c9f5" stop-opacity="0" />
            <stop offset="22%" stop-color="#38c9f5" stop-opacity="0.34" />
            <stop offset="48%" stop-color="#e9ff6e" stop-opacity="0.52" />
            <stop offset="74%" stop-color="#ff8fb8" stop-opacity="0.32" />
            <stop offset="100%" stop-color="#9b8cff" stop-opacity="0" />
          </linearGradient>

          <!-- Clip path combining every curved Korea region -->
          <clipPath :id="`${svgUid}-korea-clip`">
            <path v-for="area in collectionRegions" :key="'clip-' + area.id" :d="area.d" />
          </clipPath>

          <!-- Soft drop shadow for curved peninsula depth -->
          <filter :id="`${svgUid}-shadow`" x="-10%" y="-10%" width="125%" height="125%">
            <feDropShadow dx="2" dy="4" stdDeviation="3.2" flood-color="#2f69e4" flood-opacity="0.18" />
          </filter>
        </defs>

        <!-- Spherical Globe Backdrop & Curved Latitude / Longitude Arcs -->
        <circle cx="308" cy="178" r="166" :fill="`url(#${svgUid}-ocean)`" stroke="#b9d6fa" stroke-width="1" opacity="0.95" />
        <g fill="none" stroke="#c3dcf9" stroke-width="0.75" stroke-dasharray="3 4" pointer-events="none" opacity="0.85">
          <path d="M162 110 Q308 142 454 110" />
          <path d="M144 178 Q308 214 472 178" />
          <path d="M164 248 Q308 278 452 248" />
          <path d="M242 18 Q208 178 242 338" />
          <path d="M308 12 Q308 178 308 344" />
          <path d="M374 18 Q408 178 374 338" />
        </g>

        <!-- Curved Peninsula Base + Interactive Regional Polygons -->
        <g class="atlas-peninsula" :filter="`url(#${svgUid}-shadow)`">
          <path
            v-for="area in collectionRegions"
            :key="area.id"
            :d="area.d"
            class="atlas-territory"
            :style="regionWaveStyle(area.id)"
            :fill="regionFill(area.id)"
            :stroke="regionStroke(area.id)"
            :stroke-width="
              isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                ? 1.9
                : metroEnclaves.has(area.id)
                  ? 1.05
                  : 1.25
            "
            stroke-linecap="round"
            stroke-linejoin="round"
            @mouseenter="hoveredRegion = mapRegion(area.id)"
            @mouseleave="hoveredRegion = ''"
            @click="emit('region', mapRegion(area.id))"
          />
        </g>

        <!-- 4-Second Top-to-Bottom Coloring Wave Overlay (per-region staggered + smooth curtain sweep) -->
        <g v-if="!preview" pointer-events="none">
          <path
            v-for="area in collectionRegions"
            :key="'wave-' + area.id"
            :d="area.d"
            class="atlas-region-wave"
            :style="regionWaveStyle(area.id)"
          />
          <g :clip-path="`url(#${svgUid}-korea-clip)`">
            <rect
              class="atlas-sweep-band"
              x="146"
              y="-150"
              width="332"
              height="150"
              :fill="`url(#${svgUid}-sweep)`"
            />
          </g>
        </g>

        <!-- Placement Pulse Ring -->
        <g
          v-if="spreadingPin"
          :key="`ripple-${spreadingPin.id}-${placementEffect?.tick || 0}`"
          :transform="`translate(${spreadingPin.anchor.join(' ')})`"
          pointer-events="none"
        >
          <circle class="atlas-pulse-ring" r="28" fill="none" stroke="#2f69e4" stroke-width="2.2" />
        </g>
      </svg>

      <!-- 18 Interactive Landmark Pins -->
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
        @click.stop="emit('region', pin.region)"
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
        @click.stop="emit('region', guidedPin.region)"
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
  width: min(100%, 440px);
  max-height: calc(100% - 42px);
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
  transition: fill 220ms var(--os-ease), stroke 220ms var(--os-ease), stroke-width 220ms var(--os-ease);
}

/* 4-second top-to-bottom per-region pastel coloring wave */
.atlas-region-wave {
  fill: var(--wave-color, #9fe4ff);
  opacity: 0;
  animation: atlas-region-tint 4s ease-in-out var(--wave-delay, 0s) infinite;
}

@keyframes atlas-region-tint {
  0%, 100% { opacity: 0; }
  14% { opacity: 0.44; }
  34% { opacity: 0.24; }
  52% { opacity: 0; }
}

/* 4-second continuous north-to-south luminous coloring sweep band */
.atlas-sweep-band {
  animation: atlas-wave-sweep 4s cubic-bezier(0.42, 0, 0.25, 1) infinite;
}

@keyframes atlas-wave-sweep {
  0% { transform: translateY(0px); opacity: 0; }
  12% { opacity: 0.95; }
  76% { opacity: 0.85; }
  92% { transform: translateY(520px); opacity: 0; }
  100% { transform: translateY(520px); opacity: 0; }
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
  width: 36px;
  height: 36px;
  padding: 2px;
  border: 1.5px solid var(--os-blue-500);
  border-radius: 10px;
  background: linear-gradient(180deg, #ffffff 0%, #eef7ff 100%);
  box-shadow: 0 4px 10px -3px rgba(33, 81, 196, 0.36);
  transition: transform var(--os-fast), border-color var(--os-fast);
}

.mapped-map-tag:hover .pin-figurine,
.mapped-map-tag.is-selected .pin-figurine {
  transform: scale(1.14);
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
  width: 21px;
  height: 21px;
  border: 1.5px solid #288542;
  border-radius: 999px;
  background: var(--os-grass-soft);
  color: #1d6e35;
  box-shadow: 0 2px 6px rgba(40, 133, 66, 0.28);
  transition: transform var(--os-fast);
}

.mapped-map-tag:hover .pin-owned-dot,
.mapped-map-tag.is-selected .pin-owned-dot {
  transform: scale(1.18);
}

.pin-uncollected-dot {
  width: 11px;
  height: 11px;
  border: 1.5px solid var(--os-blue-500);
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 1px 4px rgba(33, 81, 196, 0.24);
  transition: transform var(--os-fast), border-color var(--os-fast), background var(--os-fast);
}

.mapped-map-tag:hover .pin-uncollected-dot,
.mapped-map-tag.is-selected .pin-uncollected-dot,
.mapped-map-tag.is-focused .pin-uncollected-dot {
  transform: scale(1.38);
  border-color: var(--os-blue-700);
  background: var(--os-lime);
}

.pin-uncollected-dot.is-spotlight {
  border-color: var(--os-blue-500);
  box-shadow: 0 0 0 3.5px rgba(56, 201, 245, 0.34);
}

.map-hover-tooltip {
  position: absolute;
  left: 50%;
  bottom: calc(100% + 7px);
  transform: translateX(-50%);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  padding: 5px 9px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(8px);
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
  border-radius: 999px;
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
  border-color: var(--os-blue-400);
}

.atlas-guide-btn {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
