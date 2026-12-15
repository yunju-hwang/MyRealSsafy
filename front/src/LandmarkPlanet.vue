<script setup>
import { computed, ref } from 'vue'
import { collectionRegions, REGION_LANDMARK_MAP } from './collectionGeography'
import CollectionFigurine from './CollectionFigurine.vue'

const props = defineProps({
  owned: { type: Set, required: true },
  displayed: { type: Set, required: true },
  placementEffect: Object,
  selectedRegion: String,
  focusedRegion: String,
})
const emit = defineEmits(['region'])

const hoveredRegion = ref('')
const sparks = Array.from({ length: 18 }, (_, index) => {
  const angle = index * Math.PI * 2 / 18
  const reach = 22 + (index * 13) % 36
  return {
    '--spark-x': Math.round(Math.cos(angle) * reach) + 'px',
    '--spark-y': Math.round(Math.sin(angle) * reach * .65 - 15) + 'px',
    '--spark-delay': ((index * 17) % 95) + 'ms',
    '--spark-size': (2 + index % 4) + 'px',
  }
})
const mapRegion = region => (region === '세종' ? '대전' : region)

const activeRegions = computed(() => new Set(
  Object.entries(REGION_LANDMARK_MAP)
    .filter(([, item]) => props.displayed.has(item.id))
    .map(([region]) => region),
))
const spreadingPin = computed(() => pins.find(pin => pin.id === props.placementEffect?.id && props.displayed.has(pin.id)))

const regionTheme = {
  서울: { key: 'rose', accent: '#ef9eb8' },
  경기: { key: 'lilac', accent: '#ad99df' },
  인천: { key: 'glacier', accent: '#83c7f2' },
  강원: { key: 'sky', accent: '#8bbdf1' },
  충북: { key: 'peach', accent: '#f5b38c' },
  충남: { key: 'ice', accent: '#b2e6ff' },
  대전: { key: 'raspberry', accent: '#db96cf' },
  전북: { key: 'cornflower', accent: '#9ea9ed' },
  전남: { key: 'coral', accent: '#f09a92' },
  광주: { key: 'periwinkle', accent: '#b8c9f8' },
  경북: { key: 'butter', accent: '#f1d17e' },
  대구: { key: 'dusk', accent: '#899dc9' },
  경남: { key: 'lagoon', accent: '#72aedc' },
  울산: { key: 'lavender', accent: '#c6a7ee' },
  부산: { key: 'apricot', accent: '#f7ca96' },
  독도: { key: 'mauve', accent: '#c8a1b6' },
  제주: { key: 'lunar', accent: '#adc9ff' },
}

const themeOf = region => regionTheme[mapRegion(region)]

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
  theme: themeOf(region),
  anchor: anchors[region],
}))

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
</script>

<template>
  <div class="diorama-stage collection-map-stage" aria-label="대한민국 3D 입체 랜드마크 지도">
    <div class="diorama-canvas-wrap">
      <svg class="diorama-svg" viewBox="146 0 332 356" aria-hidden="true">
        <defs>
          <!-- Reference-Matched Matte Pastel 2.5D Territory Surfaces -->
          <template v-for="theme in regionTheme" :key="theme.key">
            <radialGradient :id="`clay-top-${theme.key}`" cx="28%" cy="22%" r="88%">
              <stop :stop-color="`oklch(from ${theme.accent} calc(l + .10) calc(c * 1.18) h)`"/>
              <stop offset=".48" :stop-color="`oklch(from ${theme.accent} l calc(c * 1.48) h)`"/>
              <stop offset="1" :stop-color="`oklch(from ${theme.accent} calc(l - .13) calc(c * 1.35) h)`"/>
            </radialGradient>
          </template>
          <linearGradient id="map-current-light" gradientUnits="userSpaceOnUse" x1="146" y1="265" x2="478" y2="94">
            <stop stop-color="#fff4d7" stop-opacity="0"/>
            <stop offset=".33" stop-color="#fff0cf" stop-opacity=".46"/>
            <stop offset=".67" stop-color="#d9fbff" stop-opacity=".36"/>
            <stop offset="1" stop-color="#d9fbff" stop-opacity="0"/>
          </linearGradient>
          <filter id="map-current-soft" x="-20%" y="-30%" width="140%" height="160%">
            <feGaussianBlur stdDeviation="4"/>
          </filter>
          <pattern id="map-contour-pattern" x="146" width="332" height="356" patternUnits="userSpaceOnUse" patternContentUnits="userSpaceOnUse" viewBox="146 0 332 356">
            <g fill="none" stroke="url(#map-current-light)" stroke-linecap="round">
              <path d="M145 112C205 136 245 24 312 49S399 108 478 53M145 247C218 264 237 131 306 139S407 217 478 162M145 327C221 352 268 231 329 247S418 311 478 267"
                stroke-width="18" filter="url(#map-current-soft)"/>
              <path d="M145 117C210 144 248 31 312 55S409 113 478 57M145 253C219 276 248 142 305 146S402 225 478 171M145 334C224 359 271 244 329 254S419 319 478 273"
                stroke-width="1.15" opacity=".68"/>
            </g>
          </pattern>
          <linearGradient id="clay-top-neutral" x1="15%" y1="0%" x2="85%" y2="100%">
            <stop stop-color="#f7f8f9"/>
            <stop offset=".55" stop-color="#e1e4e8"/>
            <stop offset="1" stop-color="#bbc1c9"/>
          </linearGradient>

          <!-- Clean Soft Ambient Ground Shadow -->
          <filter id="diorama-drop" x="-20%" y="-20%" width="140%" height="150%">
            <feGaussianBlur stdDeviation="7"/>
          </filter>
          <radialGradient id="map-ink-edge">
            <stop offset=".68" stop-color="white"/>
            <stop offset=".86" stop-color="white" stop-opacity=".7"/>
            <stop offset="1" stop-color="white" stop-opacity="0"/>
          </radialGradient>
          <mask v-if="spreadingPin" :key="spreadingPin.id" id="map-ink-spread" maskUnits="userSpaceOnUse" x="146" y="0" width="332" height="356" style="mask-type: alpha">
            <g :transform="`translate(${spreadingPin.anchor.join(' ')}) rotate(-24) scale(1 .78)`">
              <circle class="diorama-ink-drop" r="225" fill="url(#map-ink-edge)"/>
            </g>
          </mask>
          <clipPath id="map-land-silhouette">
            <path v-for="area in collectionRegions" :key="area.id" :d="area.d"/>
          </clipPath>
          <radialGradient id="map-surface-light">
            <stop stop-color="#fff7e5" stop-opacity=".36"/>
            <stop offset="1" stop-color="#fff7e5" stop-opacity="0"/>
          </radialGradient>
          <radialGradient id="map-surface-shadow">
            <stop stop-color="#28334e" stop-opacity=".26"/>
            <stop offset="1" stop-color="#28334e" stop-opacity="0"/>
          </radialGradient>
          <linearGradient id="map-clay-ridge" x2=".7" y2="1">
            <stop stop-color="#e6edab"/><stop offset=".5" stop-color="#9fb684"/><stop offset="1" stop-color="#5f8278"/>
          </linearGradient>
        </defs>

        <!-- Layer 1: Soft Grounded Cast Shadow -->
        <g filter="url(#diorama-drop)" transform="translate(4 9)" opacity=".68" aria-hidden="true">
          <path v-for="area in collectionRegions" :key="'shadow-' + area.id" :d="area.d" fill="#071020"/>
        </g>

        <!-- 2.5D Sculpted Extruded Korea Peninsula -->
        <g class="diorama-peninsula">
          <!-- Map surfaces and lightly drawn regional seams -->
          <g>
            <g
              v-for="area in collectionRegions"
              :key="area.id"
              class="diorama-territory"
              :class="{
                'is-unlocked': activeRegions.has(mapRegion(area.id)),
                'is-hovered': isHighlighted(area.id),
                'is-selected': selectedRegion === mapRegion(area.id),
              }"
              @mouseenter="hoveredRegion = mapRegion(area.id)"
              @mouseleave="hoveredRegion = ''"
              @click="emit('region', mapRegion(area.id))"
            >
              <path :d="area.d" fill="url(#clay-top-neutral)"/>
              <g
                v-if="activeRegions.has(mapRegion(area.id))"
                :mask="spreadingPin?.region === mapRegion(area.id) ? 'url(#map-ink-spread)' : undefined"
                pointer-events="none"
              >
                <path :d="area.d" :fill="`url(#clay-top-${themeOf(area.id).key})`"/>
                <path :d="area.d" fill="url(#map-contour-pattern)"/>
              </g>
              <path
                :d="area.d"
                fill="none"
                stroke="#627389"
                :stroke-opacity="
                  isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                    ? 0.72
                    : metroEnclaves.has(area.id)
                      ? 0.23
                      : 0.31
                "
                :stroke-width="
                  isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                    ? 1.35
                    : metroEnclaves.has(area.id)
                      ? 0.65
                      : 0.85
                "
                stroke-linejoin="round"
                pointer-events="none"
              />
            </g>
          </g>
          <g clip-path="url(#map-land-silhouette)" aria-hidden="true" pointer-events="none">
            <ellipse cx="251" cy="113" rx="118" ry="101" fill="url(#map-surface-light)" transform="rotate(-24 251 113)"/>
            <ellipse cx="334" cy="252" rx="106" ry="101" fill="url(#map-surface-shadow)" transform="rotate(-31 334 252)"/>
          </g>
          <g aria-hidden="true" pointer-events="none" style="filter: grayscale(1)">
            <path d="M285 75c0-6 7-11 11-18 3-6 8-5 11 1 4 8 10 12 11 17 0 5-27 7-33 0Zm19 23c0-5 5-10 8-15 3-4 7-4 10 1 3 5 8 10 8 14-3 5-23 5-26 0Z" fill="url(#map-clay-ridge)" opacity=".48"/>
            <path d="M293 61q6-5 10 0m10 25q4-3 7 1" fill="none" stroke="#fcf4ce" stroke-width="1.1" opacity=".7" stroke-linecap="round"/>
            <path d="M206 260q15 2 21-9m45-23q15 7 31 1m-95-47q13 4 21 0" fill="none" stroke="#f5e3ab" opacity=".56" stroke-width="1.6" stroke-linecap="round"/>
            <g fill="#ffdda0" opacity=".8">
              <circle cx="204" cy="260" r="1.8"/><circle cx="228" cy="251" r="1.2"/><circle cx="304" cy="228" r="1.4"/>
            </g>
          </g>
        </g>
      </svg>

      <!-- Direct On-Landmass 3D Miniature Figurines & Clean Hover Tooltips -->
      <!-- Note: viewBox is x=146..478 (w=332), y=0..356 (h=356) -->
      <button
        v-for="pin in pins"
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
          '--pin-accent': pin.theme.accent,
        }"
        @mouseenter="hoveredRegion = pin.region"
        @mouseleave="hoveredRegion = ''"
        @click="emit('region', pin.region)"
      >
        <span v-if="displayed.has(pin.id)" class="mapped-map-figurine" :class="{ 'is-landing': placementEffect?.id === pin.id }" aria-hidden="true">
          <CollectionFigurine :id="pin.id"/>
        </span>

        <span v-else class="map-lock-dot" aria-hidden="true">
          <svg v-if="owned.has(pin.id)" viewBox="0 0 16 16" class="map-pin-svg">
            <path d="M3.6 8.3 6.7 11.4 12.6 4.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
          <svg v-else viewBox="0 0 16 16" class="map-pin-svg">
            <rect x="3.5" y="7.2" width="9" height="6.6" rx="1.8" fill="none" stroke="currentColor" stroke-width="1.4"/>
            <path d="M5.5 7.2V5.4a2.5 2.5 0 0 1 5 0v1.8" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/>
          </svg>
        </span>

        <span v-if="displayed.has(pin.id) && placementEffect?.id === pin.id" class="map-placement-burst" aria-hidden="true">
          <i v-for="(spark, index) in sparks" :key="index" :style="spark"></i>
        </span>

        <!-- Clean Unified Ivory Hover Tooltip (Hidden at Rest, Revealed on Hover/Focus) -->
        <span class="map-hover-tooltip">
          <strong><i class="pill-dot" aria-hidden="true"></i>{{ pin.label }}</strong>
          <small>{{ pin.name }} · {{ statusLabel(pin.id) }}</small>
        </span>
      </button>
    </div>
  </div>
</template>
