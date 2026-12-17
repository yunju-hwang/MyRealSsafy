<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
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
  서울: { key: 'rose', accent: '#046eff' },
  경기: { key: 'lilac', accent: '#0884ff' },
  인천: { key: 'glacier', accent: '#067aff' },
  강원: { key: 'sky', accent: '#0264ff' },
  충북: { key: 'peach', accent: '#0ca4ef' },
  충남: { key: 'ice', accent: '#0fb2e3' },
  대전: { key: 'raspberry', accent: '#16c2d0' },
  전북: { key: 'cornflower', accent: '#36dc9c' },
  전남: { key: 'coral', accent: '#b7ee32' },
  광주: { key: 'periwinkle', accent: '#79e963' },
  경북: { key: 'butter', accent: '#23cfb8' },
  대구: { key: 'dusk', accent: '#4ee288' },
  경남: { key: 'lagoon', accent: '#8eeb52' },
  울산: { key: 'lavender', accent: '#6ae772' },
  부산: { key: 'apricot', accent: '#a8ef3c' },
  독도: { key: 'mauve', accent: '#0b98f4' },
  제주: { key: 'lunar', accent: '#d2f51e' },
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
</script>

<template>
  <div class="diorama-stage collection-map-stage" aria-label="대한민국 3D 입체 랜드마크 지도">
    <div class="diorama-canvas-wrap">
      <svg class="diorama-svg" viewBox="146 0 332 356" aria-hidden="true">
        <defs>
          <!-- Luminous Blue-to-Lime Peninsula Gradient (Matched to Reference) -->
          <linearGradient id="atlas-master-gradient" gradientUnits="userSpaceOnUse" x1="196" y1="36" x2="366" y2="334">
            <stop offset="0%" stop-color="#005bff"/>
            <stop offset="28%" stop-color="#0088ff"/>
            <stop offset="52%" stop-color="#0abce2"/>
            <stop offset="76%" stop-color="#4de286"/>
            <stop offset="100%" stop-color="#d2f51f"/>
          </linearGradient>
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
          <linearGradient id="clay-top-neutral" x1="12%" y1="0%" x2="88%" y2="100%">
            <stop stop-color="#f7f9fc"/>
            <stop offset=".52" stop-color="#e8eef7"/>
            <stop offset="1" stop-color="#d5e1f1"/>
          </linearGradient>
          <radialGradient id="sky-atlas-halo" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stop-color="#d6e5f9" stop-opacity=".62"/>
            <stop offset="62%" stop-color="#ebf2fc" stop-opacity=".32"/>
            <stop offset="100%" stop-color="#ffffff" stop-opacity="0"/>
          </radialGradient>
          <linearGradient id="map-sweep-grad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="white" stop-opacity="0"/>
            <stop offset="18%" stop-color="white" stop-opacity=".86"/>
            <stop offset="56%" stop-color="white" stop-opacity=".95"/>
            <stop offset="86%" stop-color="white" stop-opacity=".75"/>
            <stop offset="100%" stop-color="white" stop-opacity="0"/>
          </linearGradient>
          <linearGradient id="map-sweep-sheen-grad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#ffffff" stop-opacity="0"/>
            <stop offset="50%" stop-color="#ffffff" stop-opacity=".7"/>
            <stop offset="100%" stop-color="#ffffff" stop-opacity="0"/>
          </linearGradient>
          <mask v-if="!preview" id="map-paint-sweep-mask" maskUnits="userSpaceOnUse" x="146" y="-20" width="332" height="400" style="mask-type: alpha">
            <rect class="map-paint-sweep-band" x="146" y="-250" width="332" height="230" fill="url(#map-sweep-grad)"/>
          </mask>

          <!-- Soft Sky-Blue Ambient Ground Shadow -->
          <filter id="diorama-drop" x="-20%" y="-20%" width="140%" height="150%">
            <feGaussianBlur stdDeviation="6.5"/>
          </filter>
          <radialGradient id="map-ink-edge">
            <stop offset=".58" stop-color="white"/>
            <stop offset=".82" stop-color="white" stop-opacity=".75"/>
            <stop offset="1" stop-color="white" stop-opacity="0"/>
          </radialGradient>
          <mask v-if="spreadingPin" :key="`${spreadingPin.id}-${placementEffect?.tick || 0}`" id="map-ink-spread" maskUnits="userSpaceOnUse" x="146" y="0" width="332" height="356" style="mask-type: alpha">
            <g :transform="`translate(${spreadingPin.anchor.join(' ')}) rotate(-24) scale(1 .78)`">
              <circle class="diorama-ink-drop" r="225" fill="url(#map-ink-edge)"/>
            </g>
          </mask>
          <clipPath id="map-land-silhouette">
            <path v-for="area in collectionRegions" :key="area.id" :d="area.d"/>
          </clipPath>
          <radialGradient id="map-surface-light">
            <stop stop-color="#ffffff" stop-opacity=".46"/>
            <stop offset="1" stop-color="#ffffff" stop-opacity="0"/>
          </radialGradient>
          <radialGradient id="map-surface-shadow">
            <stop stop-color="#3568b2" stop-opacity=".16"/>
            <stop offset="1" stop-color="#3568b2" stop-opacity="0"/>
          </radialGradient>
          <linearGradient id="map-clay-ridge" x2=".7" y2="1">
            <stop stop-color="#dfeaf8"/><stop offset=".5" stop-color="#9ab8df"/><stop offset="1" stop-color="#5e84b8"/>
          </linearGradient>
        </defs>

        <!-- Soft Cool Wash Behind Peninsula (Zero Dotted Circles) -->
        <g aria-hidden="true" pointer-events="none">
          <circle cx="305" cy="182" r="154" fill="url(#sky-atlas-halo)"/>
        </g>

        <!-- Layer 1: Soft Cool-Blue Ambient Cast Shadow + Crisp Mineral-Slate Relief Sidewall -->
        <g filter="url(#diorama-drop)" transform="translate(4 9)" opacity=".28" aria-hidden="true">
          <path v-for="area in collectionRegions" :key="'shadow-' + area.id" :d="area.d" fill="#5b7eb3"/>
        </g>
        <g transform="translate(2.4 4.8)" opacity=".92" aria-hidden="true">
          <path v-for="area in collectionRegions" :key="'bevel-' + area.id" :d="area.d" fill="#99b4d9" stroke="#85a4cf" stroke-width=".8" stroke-linejoin="round"/>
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
                <path :d="area.d" fill="url(#atlas-master-gradient)"/>
                <path :d="area.d" fill="url(#map-contour-pattern)" opacity=".65"/>
              </g>
              <g
                v-else-if="!preview"
                mask="url(#map-paint-sweep-mask)"
                pointer-events="none"
              >
                <path :d="area.d" fill="url(#atlas-master-gradient)" opacity=".72"/>
                <path :d="area.d" fill="url(#map-contour-pattern)" opacity=".55"/>
              </g>
              <path
                :d="area.d"
                fill="none"
                :stroke="
                  isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                    ? '#0066ff'
                    : activeRegions.has(mapRegion(area.id))
                      ? '#ffffff'
                      : '#6a90c7'
                "
                :stroke-opacity="
                  isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                    ? 0.92
                    : activeRegions.has(mapRegion(area.id))
                      ? 0.72
                      : metroEnclaves.has(area.id)
                        ? 0.34
                        : 0.46
                "
                :stroke-width="
                  isHighlighted(area.id) || selectedRegion === mapRegion(area.id)
                    ? 1.5
                    : metroEnclaves.has(area.id)
                      ? 0.72
                      : 0.95
                "
                stroke-linejoin="round"
                pointer-events="none"
              />
            </g>
          </g>
          <g clip-path="url(#map-land-silhouette)" aria-hidden="true" pointer-events="none">
            <rect v-if="!preview" class="map-paint-sweep-sheen" x="146" y="-56" width="332" height="44" fill="url(#map-sweep-sheen-grad)"/>
            <g
              v-if="spreadingPin"
              :key="`ripple-${spreadingPin.id}-${placementEffect?.tick || 0}`"
              :transform="`translate(${spreadingPin.anchor.join(' ')})`"
            >
              <circle
                class="diorama-spread-ring"
                r="68"
                fill="none"
                :stroke="spreadingPin.theme.accent"
                stroke-width="3"
              />
            </g>
            <ellipse cx="251" cy="113" rx="118" ry="101" fill="url(#map-surface-light)" transform="rotate(-24 251 113)"/>
            <ellipse cx="334" cy="252" rx="106" ry="101" fill="url(#map-surface-shadow)" transform="rotate(-31 334 252)"/>
          </g>
          <g aria-hidden="true" pointer-events="none">
            <path d="M285 75c0-6 7-11 11-18 3-6 8-5 11 1 4 8 10 12 11 17 0 5-27 7-33 0Zm19 23c0-5 5-10 8-15 3-4 7-4 10 1 3 5 8 10 8 14-3 5-23 5-26 0Z" fill="url(#map-clay-ridge)" opacity=".62"/>
            <path d="M293 61q6-5 10 0m10 25q4-3 7 1" fill="none" stroke="#ffffff" stroke-width="1.2" opacity=".82" stroke-linecap="round"/>
            <path d="M206 260q15 2 21-9m45-23q15 7 31 1m-95-47q13 4 21 0" fill="none" stroke="#b9d6fa" opacity=".7" stroke-width="1.4" stroke-linecap="round"/>
            <g fill="#7bb0f4" opacity=".65">
              <circle cx="204" cy="260" r="1.8"/><circle cx="228" cy="251" r="1.2"/><circle cx="304" cy="228" r="1.4"/>
            </g>
          </g>
        </g>
      </svg>

      <!-- Direct On-Landmass 3D Miniature Figurines & Clean Hover Tooltips -->
      <!-- Note: viewBox is x=146..478 (w=332), y=0..356 (h=356) -->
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
          '--pin-accent': pin.theme.accent,
        }"
        @mouseenter="hoveredRegion = pin.region"
        @mouseleave="hoveredRegion = ''"
        @click="emit('region', pin.region)"
      >
        <span v-if="displayed.has(pin.id)" class="mapped-map-figurine" :class="{ 'is-landing': placementEffect?.id === pin.id }" aria-hidden="true">
          <CollectionFigurine :id="pin.id"/>
        </span>

        <span v-else-if="owned.has(pin.id)" class="map-lock-dot is-owned" aria-hidden="true">
          <svg viewBox="0 0 16 16" class="map-pin-svg">
            <path d="M3.6 8.3 6.7 11.4 12.6 4.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
        </span>

        <span
          v-else
          class="map-region-target"
          :class="{ 'is-spotlight': guidedPin?.region === pin.region }"
          aria-hidden="true"
        ></span>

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

    <button
      v-if="!preview && guidedPin"
      type="button"
      class="map-guide-pill"
      @click="emit('region', guidedPin.region)"
    >
      <span class="map-guide-dot" :style="{ background: guidedPin.theme.accent }" aria-hidden="true"></span>
      <span>색칠 추천 · <strong>{{ guidedPin.label }} {{ guidedPin.name }}</strong> 채우러 가기</span>
      <span class="map-guide-arrow" aria-hidden="true">→</span>
    </button>
  </div>
</template>
