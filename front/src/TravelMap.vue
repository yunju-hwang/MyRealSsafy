<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'
import OsIcon from './os/OsIcon.vue'
import { photoUrl } from './placePhotos'
import { hasKakaoKey, loadKakaoMaps } from './os/kakaoMap'

const props = defineProps({
  stops: { type: Array, required: true },
  route: Boolean,
  mapLabel: { type: String, default: '시연 개략도' },
  selectable: { type: Boolean, default: false },
  center: { type: Object, default: null }, // optional { latitude, longitude }
})

const emit = defineEmits(['pick'])
const selection = defineModel({ type: String, default: '' })
const patternId = useId()

const kakaoContainer = ref(null)
const kakaoReady = ref(false)
const kakaoError = ref('')
const forceSchematic = ref(false)

let kakaoMaps = null
let mapInstance = null
let overlays = []
let polyline = null
let clickListener = null
let resizeObserver = null

const geoStops = computed(() =>
  props.stops.filter(s => Number.isFinite(Number(s.latitude)) && Number.isFinite(Number(s.longitude))),
)

const shouldUseKakao = computed(() =>
  !forceSchematic.value && hasKakaoKey() && (geoStops.value.length > 0 || props.selectable),
)

const active = computed(() => props.stops.find(stop => stop.id === selection.value))
const points = computed(() => props.stops.map(stop => `${stop.x ?? 50},${stop.y ?? 50}`).join(' '))

const activeImage = computed(() => {
  if (!active.value) return ''
  if (active.value.photoId) return photoUrl(active.value.photoId)
  return active.value.thumbnailUrl || ''
})

const coordReadout = computed(() => {
  const target = active.value
  if (target && Number.isFinite(Number(target.latitude)) && Number.isFinite(Number(target.longitude))) {
    return `${Number(target.latitude).toFixed(4)}°N ${Number(target.longitude).toFixed(4)}°E`
  }
  if (target && Number.isFinite(target.x) && Number.isFinite(target.y)) {
    return `X:${Math.round(target.x)} Y:${Math.round(target.y)}`
  }
  return `PTS:${String(props.stops.length).padStart(2, '0')}`
})

function clearMapGraphics() {
  for (const overlay of overlays) overlay.setMap(null)
  overlays = []
  if (polyline) {
    polyline.setMap(null)
    polyline = null
  }
}

function createPinElement(stop, index, isSelected) {
  const btn = document.createElement('button')
  btn.type = 'button'
  btn.className = `tb-kpin${props.route ? ' is-route' : ''}${isSelected ? ' is-selected' : ''}`
  btn.setAttribute('aria-label', stop.name)
  btn.setAttribute('title', stop.name)
  if (props.route) {
    const num = document.createElement('span')
    num.className = 'tb-kpin__num'
    num.textContent = String(index + 1)
    btn.appendChild(num)
    const lbl = document.createElement('span')
    lbl.className = 'tb-kpin__lbl'
    lbl.textContent = stop.name
    btn.appendChild(lbl)
  } else {
    const dot = document.createElement('span')
    dot.className = 'tb-kpin__dot'
    btn.appendChild(dot)
    const lbl = document.createElement('span')
    lbl.className = 'tb-kpin__lbl'
    lbl.textContent = stop.name
    btn.appendChild(lbl)
  }
  btn.addEventListener('click', event => {
    event.stopPropagation()
    selection.value = stop.id
  })
  return btn
}

function fitBounds() {
  if (!mapInstance || !kakaoMaps) return
  if (geoStops.value.length === 1) {
    const s = geoStops.value[0]
    mapInstance.setCenter(new kakaoMaps.LatLng(Number(s.latitude), Number(s.longitude)))
    mapInstance.setLevel(5)
    return
  }
  if (geoStops.value.length > 1) {
    const bounds = new kakaoMaps.LatLngBounds()
    for (const s of geoStops.value) {
      bounds.extend(new kakaoMaps.LatLng(Number(s.latitude), Number(s.longitude)))
    }
    mapInstance.setBounds(bounds, 44, 44, 44, 44)
    return
  }
  if (props.center && Number.isFinite(Number(props.center.latitude)) && Number.isFinite(Number(props.center.longitude))) {
    mapInstance.setCenter(new kakaoMaps.LatLng(Number(props.center.latitude), Number(props.center.longitude)))
    mapInstance.setLevel(6)
  }
}

function renderKakaoGraphics(autoFit = false) {
  if (!mapInstance || !kakaoMaps) return
  clearMapGraphics()

  const path = []
  geoStops.value.forEach((stop, index) => {
    const pos = new kakaoMaps.LatLng(Number(stop.latitude), Number(stop.longitude))
    path.push(pos)
    const isSelected = selection.value === stop.id
    const overlay = new kakaoMaps.CustomOverlay({
      position: pos,
      content: createPinElement(stop, index, isSelected),
      yAnchor: 1.15,
      zIndex: isSelected ? 10 : index + 1,
    })
    overlay.setMap(mapInstance)
    overlays.push(overlay)
  })

  if (props.route && path.length > 1) {
    polyline = new kakaoMaps.Polyline({
      path,
      strokeWeight: 4,
      strokeColor: '#2f69e4',
      strokeOpacity: 0.85,
      strokeStyle: 'shortdash',
    })
    polyline.setMap(mapInstance)
  }

  if (autoFit) fitBounds()
}

function zoomIn() {
  if (!mapInstance) return
  mapInstance.setLevel(Math.max(1, mapInstance.getLevel() - 1))
}

function zoomOut() {
  if (!mapInstance) return
  mapInstance.setLevel(Math.min(14, mapInstance.getLevel() + 1))
}

async function initKakaoMap() {
  if (!shouldUseKakao.value) return
  kakaoError.value = ''
  try {
    kakaoMaps = await loadKakaoMaps()
    await nextTick()
    if (!kakaoContainer.value) return

    const first = geoStops.value[0]
    const initLat = Number.isFinite(Number(first?.latitude))
      ? Number(first.latitude)
      : Number.isFinite(Number(props.center?.latitude))
        ? Number(props.center.latitude)
        : 37.5665
    const initLng = Number.isFinite(Number(first?.longitude))
      ? Number(first.longitude)
      : Number.isFinite(Number(props.center?.longitude))
        ? Number(props.center.longitude)
        : 126.978

    if (!mapInstance) {
      mapInstance = new kakaoMaps.Map(kakaoContainer.value, {
        center: new kakaoMaps.LatLng(initLat, initLng),
        level: geoStops.value.length > 1 ? 8 : 5,
      })

      if (props.selectable) {
        clickListener = event => {
          const latLng = event.latLng
          const latitude = Number(latLng.getLat().toFixed(7))
          const longitude = Number(latLng.getLng().toFixed(7))
          if (kakaoMaps.services?.Geocoder) {
            const geocoder = new kakaoMaps.services.Geocoder()
            geocoder.coord2Address(longitude, latitude, (result, status) => {
              const addr = status === kakaoMaps.services.Status.OK
                ? (result[0]?.road_address?.address_name || result[0]?.address?.address_name || '')
                : ''
              emit('pick', { latitude, longitude, address: addr })
            })
          } else {
            emit('pick', { latitude, longitude, address: '' })
          }
        }
        kakaoMaps.event.addListener(mapInstance, 'click', clickListener)
      }

      if (typeof ResizeObserver !== 'undefined') {
        resizeObserver = new ResizeObserver(() => {
          if (mapInstance) mapInstance.relayout()
        })
        resizeObserver.observe(kakaoContainer.value)
      }
    }

    kakaoReady.value = true
    renderKakaoGraphics(true)
  } catch (err) {
    kakaoReady.value = false
    if (err?.message && err.message !== 'KAKAO_KEY_MISSING' && err.message !== 'NO_WINDOW') {
      kakaoError.value = err.message
    }
  }
}

function destroyKakaoMap() {
  clearMapGraphics()
  if (mapInstance && clickListener && kakaoMaps?.event) {
    kakaoMaps.event.removeListener(mapInstance, 'click', clickListener)
  }
  clickListener = null
  resizeObserver?.disconnect()
  resizeObserver = null
  mapInstance = null
  kakaoReady.value = false
}

onMounted(() => {
  if (shouldUseKakao.value) initKakaoMap()
})

onBeforeUnmount(destroyKakaoMap)

watch(shouldUseKakao, useKakao => {
  if (useKakao) initKakaoMap()
  else destroyKakaoMap()
})

watch(() => [props.stops, props.route], () => {
  if (kakaoReady.value && mapInstance) {
    renderKakaoGraphics(true)
  } else if (shouldUseKakao.value && !mapInstance) {
    initKakaoMap()
  }
}, { deep: true })

watch(selection, () => {
  if (!kakaoReady.value || !mapInstance || !kakaoMaps) return
  renderKakaoGraphics(false)
  const target = geoStops.value.find(s => s.id === selection.value)
  if (target) {
    mapInstance.panTo(new kakaoMaps.LatLng(Number(target.latitude), Number(target.longitude)))
  }
})
</script>

<template>
  <div class="tmap travel-map">
    <div class="tmap__bar">
      <span class="tmap__title travel-map-label">
        <OsIcon name="map" :size="14" />
        <span>{{ mapLabel }}</span>
      </span>
      <span v-if="kakaoReady" class="os-badge os-badge--lime">KAKAO MAP</span>
      <span v-if="route" class="os-badge os-badge--blue">경로 {{ stops.length }}</span>
      <span v-if="selectable && kakaoReady" class="os-badge os-badge--blue">지도 클릭으로 위치 선택</span>

      <span class="tmap__coords os-mono">{{ coordReadout }}</span>

      <div v-if="kakaoReady" class="tmap__controls" role="group" aria-label="지도 확대 축소">
        <button type="button" class="os-btn os-btn--sm tmap__ctrl" title="확대" aria-label="지도 확대" @click="zoomIn">+</button>
        <button type="button" class="os-btn os-btn--sm tmap__ctrl" title="축소" aria-label="지도 축소" @click="zoomOut">−</button>
        <button type="button" class="os-btn os-btn--sm tmap__ctrl" title="전체 보기" aria-label="전체 보기" @click="fitBounds">맞춤</button>
      </div>
    </div>

    <p v-if="kakaoError" class="tmap__warn" role="status">
      카카오 지도를 불러오지 못해 개략도로 표시합니다. ({{ kakaoError }})
    </p>

    <div class="tmap__canvas travel-map-canvas" :class="{ 'is-kakao': shouldUseKakao && !kakaoError }">
      <!-- Real Kakao Map Canvas -->
      <div v-if="shouldUseKakao && !kakaoError" ref="kakaoContainer" class="tmap__kakao" />

      <!-- Schematic Retro SVG Fallback (used in unit tests, demo places without lat/lng, or when no key) -->
      <template v-else>
        <svg class="tmap__svg" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <pattern :id="patternId + '-minor'" width="5" height="5" patternUnits="userSpaceOnUse">
              <path d="M 5 0 L 0 0 0 5" fill="none" stroke="#e3eaf6" stroke-width="0.35" vector-effect="non-scaling-stroke" />
            </pattern>
            <pattern :id="patternId + '-major'" width="20" height="20" patternUnits="userSpaceOnUse">
              <rect width="20" height="20" :fill="'url(#' + patternId + '-minor)'" />
              <path d="M 20 0 L 0 0 0 20" fill="none" stroke="#cadcf6" stroke-width="0.7" vector-effect="non-scaling-stroke" />
            </pattern>
          </defs>

          <rect width="100" height="100" fill="#fbfcff" />
          <path d="M0 0 H30 L24 18 L14 26 L18 39 L0 50 Z" fill="#e6f0fc" />
          <path d="M72 100 L78 84 L92 78 L100 64 V100 Z" fill="#e6f0fc" />
          <path d="M46 10 L58 18 L54 29 L42 24 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <path d="M12 64 L24 58 L34 67 L27 78 L13 77 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <path d="M71 33 L84 27 L94 35 L86 48 L74 45 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <rect width="100" height="100" :fill="'url(#' + patternId + '-major)'" />
          <path d="M0 75 Q28 58 48 47 T100 18" fill="none" stroke="#d2e2f8" stroke-width="1.6" vector-effect="non-scaling-stroke" />
          <path d="M35 0 Q43 29 66 49 T80 100" fill="none" stroke="#d2e2f8" stroke-width="1.6" vector-effect="non-scaling-stroke" />

          <polyline
            v-if="route && stops.length > 1"
            :points="points"
            fill="none"
            stroke="#3d72e0"
            stroke-width="2"
            stroke-dasharray="5 4"
            stroke-linecap="round"
            stroke-linejoin="round"
            vector-effect="non-scaling-stroke"
          />
        </svg>

        <span class="tmap__compass os-mono" aria-hidden="true">N↑</span>

        <button
          v-for="(stop, index) in stops"
          :key="stop.id"
          type="button"
          class="tmap__pin travel-map-pin"
          :class="{ 'tmap__pin--route': route }"
          :style="{ left: (stop.x ?? 50) + '%', top: (stop.y ?? 50) + '%' }"
          :title="stop.name"
          :aria-label="stop.name"
          :aria-pressed="selection === stop.id"
          @click="selection = stop.id"
        >
          <span v-if="route" class="os-mono">{{ index + 1 }}</span>
          <template v-else>
            <span class="tmap__pin-dot" aria-hidden="true" />
            <span class="tmap__pin-text">{{ stop.name }}</span>
          </template>
        </button>

        <div v-if="!stops.length" class="tmap__empty travel-map-empty">
          <OsIcon name="map" :size="24" />
          <span>표시할 장소가 없어요.</span>
        </div>
      </template>
    </div>

    <div v-if="active" class="tmap__detail travel-map-detail" aria-live="polite">
      <img v-if="activeImage" class="tmap__thumb" :src="activeImage" alt="">
      <div class="tmap__detail-copy">
        <strong>{{ active.name }}</strong>
        <p v-if="active.description">{{ active.description }}</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.tmap {
  display: flex;
  flex-direction: column;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius);
  background: var(--os-white);
  overflow: hidden;
}

.tmap__bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-height: 32px;
  padding: 4px 10px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-50);
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.tmap__title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 700;
  color: var(--os-ink);
}

.tmap__coords {
  margin-left: auto;
  color: var(--os-ink-3);
  font-size: 11px;
}

.tmap__controls {
  display: inline-flex;
  gap: 3px;
}
.tmap__ctrl {
  min-height: 22px;
  padding: 0 7px;
  font-size: 11px;
}

.tmap__warn {
  padding: 6px 10px;
  background: var(--os-sun-soft);
  border-bottom: 1px solid #f0cf78;
  color: #7a4b00;
  font-size: 11.5px;
}

.tmap__canvas {
  position: relative;
  flex: 1;
  min-height: 300px;
  background: var(--os-paper);
  overflow: hidden;
}

.tmap__kakao {
  width: 100%;
  height: 100%;
  min-height: 300px;
}

.tmap__svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.tmap__compass {
  position: absolute;
  right: 8px;
  bottom: 8px;
  padding: 2px 6px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  background: rgba(255, 255, 255, 0.9);
  color: var(--os-ink-3);
  font-size: 10px;
  font-weight: 700;
  pointer-events: none;
}

.tmap__pin {
  position: absolute;
  translate: -50% -50%;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 132px;
  min-height: 26px;
  padding: 3px 8px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  color: var(--os-ink);
  box-shadow: var(--os-shadow-sm);
  font-size: var(--os-text-xs);
  font-weight: 600;
  line-height: 1.2;
  white-space: nowrap;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast);
}

.tmap__pin--route {
  justify-content: center;
  min-width: 26px;
  padding: 3px 6px;
  font-weight: 700;
}

.tmap__pin-dot {
  width: 6px;
  height: 6px;
  border-radius: 1px;
  background: var(--os-blue-500);
  flex: none;
}

.tmap__pin-text {
  overflow: hidden;
  text-overflow: ellipsis;
}

.tmap__pin:hover {
  z-index: 2;
  background: var(--os-sky-100);
  border-color: var(--os-blue-400);
  transform: translateY(-1px);
}

.tmap__pin[aria-pressed='true'] {
  z-index: 3;
  background: var(--os-blue-500);
  border-color: var(--os-blue-700);
  color: var(--os-white);
  box-shadow: 0 2px 6px rgba(33, 71, 156, 0.28);
}

.tmap__pin[aria-pressed='true'] .tmap__pin-dot {
  background: var(--os-white);
}

.tmap__empty {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--os-ink-3);
  font-size: var(--os-text-sm);
  font-weight: 500;
}

.tmap__detail {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.tmap__thumb {
  width: 56px;
  height: 42px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  object-fit: cover;
  background: var(--os-sky-50);
  flex: none;
}

.tmap__detail-copy { min-width: 0; }
.tmap__detail-copy strong {
  display: block;
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tmap__detail-copy p {
  margin-top: 2px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* Kakao CustomOverlay Retro Pins */
:deep(.tb-kpin) {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 156px;
  min-height: 28px;
  padding: 3px 9px;
  border: 1.5px solid #1d428a;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.96);
  color: #112247;
  box-shadow: 2px 3px 0 rgba(17, 34, 71, 0.24);
  font-family: var(--os-font);
  font-size: 11.5px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
}
:deep(.tb-kpin:hover) {
  background: #e7f3ff;
  border-color: #2f69e4;
}
:deep(.tb-kpin.is-selected) {
  background: #e9ff6e;
  border-color: #112247;
  color: #112247;
  box-shadow: 2px 3px 0 rgba(17, 34, 71, 0.36);
}
:deep(.tb-kpin__dot) {
  width: 7px;
  height: 7px;
  border-radius: 2px;
  background: #2f69e4;
  flex: none;
}
:deep(.tb-kpin__num) {
  display: inline-grid;
  place-items: center;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  border-radius: 3px;
  background: #2f69e4;
  color: #ffffff;
  font-family: var(--os-font-mono);
  font-size: 10.5px;
  font-weight: 800;
}
:deep(.tb-kpin.is-selected .tb-kpin__num) {
  background: #112247;
  color: #e9ff6e;
}
:deep(.tb-kpin__lbl) {
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
