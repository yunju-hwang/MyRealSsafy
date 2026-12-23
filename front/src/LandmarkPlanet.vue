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
  inSphere: Boolean,
  revealKey: { type: Number, default: 0 },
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
  경기: [259, 102],
  인천: [184, 92],
  강원: [318, 66],
  충북: [288, 130],
  충남: [195, 154],
  세종: [235, 148],
  대전: [248, 175],
  전북: [222, 206],
  전남: [204, 273],
  광주: [215, 240],
  경북: [348, 152],
  대구: [326, 196],
  경남: [294, 238],
  울산: [374, 214],
  부산: [356, 251],
  제주: [211, 319],
  독도: [448, 134],
}

/* Saturated vivid cartographic pastel palette (north → south) */
const wavePalette = {
  강원: '#56d2ff',
  경기: '#73b4ff',
  서울: '#60c8ff',
  인천: '#4be5f5',
  독도: '#4ade9c',
  충북: '#5eead4',
  충남: '#86efac',
  세종: '#d9f94b',
  경북: '#7cc0ff',
  대전: '#bef264',
  대구: '#67d4ff',
  전북: '#6ee7b7',
  울산: '#38bdf8',
  경남: '#81b5ff',
  광주: '#d9f961',
  부산: '#38d3ff',
  전남: '#5be6c5',
  제주: '#74c7ff',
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
  if (props.selectedRegion === mapped) return `url(#${svgUid}-sel)`
  if (activeRegions.value.has(mapped)) return `url(#${svgUid}-placed)`
  if (isHighlighted(areaId)) return '#b8e2ff'
  if (ownedRegions.value.has(mapped)) return '#a7f3c2'
  return `url(#${svgUid}-land)`
}

function regionStroke(areaId) {
  const mapped = mapRegion(areaId)
  if (props.selectedRegion === mapped || isHighlighted(areaId)) return 'rgba(29, 78, 216, 0.78)'
  if (activeRegions.value.has(mapped)) return 'rgba(37, 99, 235, 0.68)'
  if (ownedRegions.value.has(mapped)) return 'rgba(22, 163, 74, 0.65)'
  return 'rgba(84, 120, 174, 0.48)'
}

function regionWaveStyle(areaId) {
  const anchorY = anchors[areaId]?.[1] ?? 180
  const normalized = Math.max(0, Math.min(1, (anchorY - 50) / 280))
  const delaySec = (normalized * 2.05).toFixed(2)
  return {
    '--wave-color': wavePalette[areaId] || '#bae6fd',
    '--wave-delay': `${delaySec}s`,
  }
}
</script>

<template>
  <div class="atlas-stage" :class="{ 'is-in-sphere': inSphere }" aria-label="대한민국 랜드마크 지도">
    <div :key="`map-wrap-${revealKey}`" class="atlas-canvas-wrap atlas-map-reveal">
      <svg class="atlas-svg" viewBox="146 0 332 356" aria-hidden="true">
        <defs>
          <!-- Warm Archival Paper-Tinted Saturated Sky Landmass Gradient -->
          <linearGradient :id="`${svgUid}-land`" x1="12%" y1="0%" x2="88%" y2="100%">
            <stop offset="0%" stop-color="#fffdf6" />
            <stop offset="48%" stop-color="#e3f2ff" />
            <stop offset="100%" stop-color="#c3e3ff" />
          </linearGradient>

          <!-- Placed Region Gradient (Vibrant Saturated Azure-Cobalt) -->
          <linearGradient :id="`${svgUid}-placed`" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#60d1ff" />
            <stop offset="100%" stop-color="#3b82f6" />
          </linearGradient>

          <!-- Selected Region Gradient (Crisp Luminous Royal Sky) -->
          <linearGradient :id="`${svgUid}-sel`" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#38bdf8" />
            <stop offset="100%" stop-color="#2563eb" />
          </linearGradient>

          <!-- Tactile Cotton Paper Grain Filter -->
          <filter :id="`${svgUid}-paper-grain`" x="0%" y="0%" width="100%" height="100%">
            <feTurbulence type="fractalNoise" baseFrequency="0.82" numOctaves="3" seed="7" result="grain" />
            <feDiffuseLighting in="grain" lighting-color="#fffaf0" surfaceScale="1.35" result="lit">
              <feDistantLight azimuth="48" elevation="62" />
            </feDiffuseLighting>
          </filter>

          <!-- 4-Second Top-to-Bottom Vibrant Pastel + Luminous White Gradient Coloring Curtain -->
          <linearGradient :id="`${svgUid}-sweep`" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#ffffff" stop-opacity="0" />
            <stop offset="18%" stop-color="#56d2ff" stop-opacity="0.54" />
            <stop offset="38%" stop-color="#ffffff" stop-opacity="0.72" />
            <stop offset="56%" stop-color="#d9f94b" stop-opacity="0.56" />
            <stop offset="74%" stop-color="#ffffff" stop-opacity="0.62" />
            <stop offset="88%" stop-color="#4ade9c" stop-opacity="0.46" />
            <stop offset="100%" stop-color="#ffffff" stop-opacity="0" />
          </linearGradient>

          <clipPath :id="`${svgUid}-korea-clip`">
            <path v-for="area in collectionRegions" :key="'clip-' + area.id" :d="area.d" />
          </clipPath>

          <!-- Crisp Paper-Cut Emboss Shadow -->
          <filter :id="`${svgUid}-shadow`" x="-8%" y="-8%" width="118%" height="118%">
            <feDropShadow dx="0" dy="2.4" stdDeviation="1.8" flood-color="#1e40af" flood-opacity="0.2" />
          </filter>
        </defs>

        <!-- Soft Peninsula Silhouette Rim -->
        <g pointer-events="none" :filter="`url(#${svgUid}-shadow)`">
          <path
            v-for="area in collectionRegions"
            :key="'rim-' + area.id"
            :d="area.d"
            fill="#dbeeff"
            stroke="rgba(59, 108, 196, 0.45)"
            stroke-width="1.5"
            stroke-linejoin="round"
            stroke-linecap="round"
          />
        </g>

        <!-- Clean Interactive Regional Shapes -->
        <g class="atlas-peninsula">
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
                ? 1.4
                : metroEnclaves.has(area.id)
                  ? 0.88
                  : 1.0
            "
            stroke-linecap="round"
            stroke-linejoin="round"
            @mouseenter="hoveredRegion = mapRegion(area.id)"
            @mouseleave="hoveredRegion = ''"
            @click="emit('region', mapRegion(area.id))"
          />
        </g>

        <!-- Tactile Archival Paper Texture Overlay on Landmass -->
        <g :clip-path="`url(#${svgUid}-korea-clip)`" pointer-events="none">
          <rect
            x="146"
            y="0"
            width="332"
            height="356"
            :filter="`url(#${svgUid}-paper-grain)`"
            opacity="0.24"
            style="mix-blend-mode: multiply"
          />
        </g>

        <!-- 4-Second Top-to-Bottom Aurora Coloring Wave (pauses cleanly when a specific region category is selected) -->
        <g v-if="!preview && !selectedRegion" class="atlas-wave-layer" pointer-events="none">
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
          <circle class="atlas-pulse-ring" r="28" fill="none" stroke="#2563eb" stroke-width="2" />
        </g>
      </svg>

      <!-- 18 Clean Typographic Region Labels & Landmark Badges (No Cluttered Dots!) -->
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
          'is-spotlight': !owned.has(pin.id) && guidedPin?.region === pin.region,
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
        <!-- Placed on Map: Crisp Floating 3D Figurine -->
        <span
          v-if="displayed.has(pin.id)"
          class="pin-figurine"
          :class="{ 'is-landing': placementEffect?.id === pin.id }"
          aria-hidden="true"
        >
          <CollectionFigurine :id="pin.id" />
        </span>

        <!-- Owned (Not Yet Placed): Minimal Emerald Check Marker -->
        <span v-else-if="owned.has(pin.id)" class="pin-owned-mark" aria-hidden="true">
          <OsIcon name="check" :size="10" />
        </span>

        <!-- Uncollected: Clean Invisible Hit Area (Map stays pure; hover/select shows tooltip) -->
        <span v-else class="pin-hit-area" aria-hidden="true" />

        <!-- Hover / Active Glass Tooltip -->
        <span class="map-hover-tooltip">
          <strong>{{ pin.label }}</strong>
          <small>{{ pin.name }} · {{ statusLabel(pin.id) }}</small>
        </span>
      </button>
    </div>

    <!-- Refined Bottom Legend + Quick Recommendation (staggered glide-down reveal after map) -->
    <div v-if="!preview" :key="`atlas-foot-${revealKey}`" class="atlas-footer atlas-stagger-footer">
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
        <OsIcon name="sparkle" :size="12" />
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

.atlas-stage.is-in-sphere {
  padding: 4px 12px 10px;
  gap: 6px;
}

.atlas-stage.is-in-sphere .atlas-canvas-wrap {
  width: min(96%, 430px);
  max-height: calc(100% - 36px);
}

.atlas-stage.is-in-sphere .atlas-footer {
  justify-content: center;
  border-top: 0;
  padding-top: 2px;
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

/* 4-second top-to-bottom pastel + white shimmer coloring wave */
.atlas-region-wave {
  fill: var(--wave-color, #9be7ff);
  opacity: 0;
  animation: atlas-region-tint 4s ease-in-out var(--wave-delay, 0s) infinite;
}

@keyframes atlas-region-tint {
  0%, 100% { opacity: 0; }
  16% { opacity: 0.62; }
  36% { opacity: 0.32; }
  54% { opacity: 0; }
}

.atlas-sweep-band {
  animation: atlas-wave-sweep 4s cubic-bezier(0.42, 0, 0.25, 1) infinite;
}

@keyframes atlas-wave-sweep {
  0% { transform: translateY(0px); opacity: 0; }
  14% { opacity: 0.9; }
  76% { opacity: 0.78; }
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
  z-index: 14;
}

/* Clean Invisible Hit Target for Uncollected Regions (no dots or text clutter on the map) */
.pin-hit-area {
  display: block;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: transparent;
}

/* Minimal Owned Check Marker (no text label) */
.pin-owned-mark {
  display: inline-grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border: 1.5px solid #2e8b47;
  border-radius: 999px;
  background: rgba(224, 247, 229, 0.96);
  color: #166534;
  box-shadow: 0 2px 6px rgba(22, 101, 52, 0.18);
  transition: transform 160ms var(--os-ease);
}

.mapped-map-tag:hover .pin-owned-mark,
.mapped-map-tag.is-selected .pin-owned-mark {
  transform: scale(1.16);
}

.atlas-map-reveal {
  animation: atlas-map-in 420ms cubic-bezier(0.22, 1, 0.36, 1) both;
}

.atlas-stagger-footer {
  animation: atlas-footer-glide-down 480ms cubic-bezier(0.22, 1, 0.36, 1) 400ms both;
}

@keyframes atlas-map-in {
  from {
    opacity: 0;
    transform: scale(0.975);
  }
  to {
    opacity: 1;
    transform: scale(1);
  }
}

@keyframes atlas-footer-glide-down {
  from {
    opacity: 0;
    transform: translateY(-10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* Placed 3D Figurine directly on map: transparent background, zero outline */
.pin-figurine {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  padding: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
  filter: drop-shadow(0 3px 4px rgba(17, 34, 71, 0.28));
  transition: transform var(--os-fast), filter var(--os-fast);
}

.mapped-map-tag:hover .pin-figurine,
.mapped-map-tag.is-selected .pin-figurine {
  transform: scale(1.16) translateY(-2px);
  filter: drop-shadow(0 5px 8px rgba(29, 78, 216, 0.36));
}

.pin-figurine.is-landing {
  animation: pin-pop 360ms var(--os-ease);
}

@keyframes pin-pop {
  0% { transform: scale(0.6); }
  65% { transform: scale(1.18); }
  100% { transform: scale(1); }
}

/* Sleek Dark-Ink Glass Tooltip */
.map-hover-tooltip {
  position: absolute;
  left: 50%;
  bottom: calc(100% + 7px);
  transform: translateX(-50%) translateY(2px);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  padding: 6px 10px;
  border: 1px solid rgba(255, 255, 255, 0.25);
  border-radius: 8px;
  background: rgba(17, 34, 71, 0.92);
  backdrop-filter: blur(10px);
  box-shadow: 0 8px 20px -6px rgba(17, 34, 71, 0.45);
  color: #ffffff;
  white-space: nowrap;
  pointer-events: none;
  opacity: 0;
  transition: opacity 160ms var(--os-ease), transform 160ms var(--os-ease);
}

.map-hover-tooltip strong {
  font-size: var(--os-text-xs);
  color: var(--os-lime);
}

.map-hover-tooltip small {
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.88);
}

.mapped-map-tag:hover .map-hover-tooltip,
.mapped-map-tag:focus-visible .map-hover-tooltip,
.mapped-map-tag.is-selected .map-hover-tooltip {
  opacity: 1;
  transform: translateX(-50%) translateY(0);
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
  gap: 10px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.legend-swatch {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 999px;
  border: 1px solid var(--os-line-strong);
}

.legend-swatch.is-placed {
  background: #4b8df8;
  border-color: #1d4ed8;
}

.legend-swatch.is-owned {
  background: #86efac;
  border-color: #16a34a;
}

.legend-swatch.is-locked {
  background: #e3f3ff;
  border-color: #5b9cf6;
}

.atlas-guide-btn {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
