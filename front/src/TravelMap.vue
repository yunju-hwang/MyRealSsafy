<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'
import OsIcon from './os/OsIcon.vue'
import { photoUrl } from './placePhotos'
import { hasKakaoKey, loadKakaoMaps } from './os/kakaoMap'

const props = defineProps({
  stops: { type: Array, required: true },
  route: Boolean,
  mapLabel: { type: String, default: '' },
  selectable: { type: Boolean, default: false },
  center: { type: Object, default: null }, // optional { latitude, longitude }
  focusLevel: { type: Number, default: 0 }, // optional Kakao map level (1~14, lower = closer) when focusing selected stop
  focusTick: { type: Number, default: 0 }, // increments to re-focus selected stop even when ID is unchanged
})

const emit = defineEmits(['pick', 'detail'])
const selection = defineModel({ type: String, default: '' })
const patternId = useId()

const kakaoContainer = ref(null)
const kakaoReady = ref(false)
const kakaoError = ref('')
const forceSchematic = ref(false)
const overlaySegments = ref([])
const overlayPoints = ref([])
const overlaySize = ref({ width: 0, height: 0 })

let kakaoMaps = null
let mapInstance = null
let mapListeners = []
let resizeObserver = null
let fitTimer = null
let overlayRaf = null
let lastStopSetKey = ''

const pinPalette = ['#ff8a4c', '#a78bfa', '#38bdf8', '#fb923c', '#c084fc', '#60a5fa']
const routeDashPalette = ['#ff8a4c', '#a78bfa', '#38bdf8']

const geoStops = computed(() =>
  props.stops.filter(s => Number.isFinite(Number(s.latitude)) && Number.isFinite(Number(s.longitude))),
)

const shouldUseKakao = computed(() =>
  !forceSchematic.value && hasKakaoKey() && (geoStops.value.length > 0 || props.selectable),
)

const active = computed(() => props.stops.find(stop => stop.id === selection.value))
const points = computed(() => props.stops.map(stop => `${stop.x ?? 50},${stop.y ?? 50}`).join(' '))

const stopsSignature = computed(() =>
  props.stops.map(s => `${s.id}:${s.badge ?? ''}:${s.latitude ?? ''}:${s.longitude ?? ''}`).join('|'),
)

const stopSetKey = computed(() =>
  [...geoStops.value]
    .map(s => `${Number(s.latitude).toFixed(5)},${Number(s.longitude).toFixed(5)}`)
    .sort()
    .join('|'),
)

const activeImage = computed(() => {
  if (!active.value) return ''
  if (active.value.photoId) return photoUrl(active.value.photoId)
  return active.value.thumbnailUrl || ''
})

const activeDirectionsUrl = computed(() => {
  const cur = active.value
  if (!cur) return ''
  const lat = Number(cur.latitude)
  const lng = Number(cur.longitude)
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
    return cur.name ? `https://map.kakao.com/link/search/${encodeURIComponent(cur.name)}` : ''
  }
  const idx = geoStops.value.findIndex(s => s.id === cur.id)
  if (props.route && idx > 0) {
    const prev = geoStops.value[idx - 1]
    return `https://map.kakao.com/link/from/${encodeURIComponent(prev.name)},${prev.latitude},${prev.longitude}/to/${encodeURIComponent(cur.name)},${lat},${lng}`
  }
  return `https://map.kakao.com/link/to/${encodeURIComponent(cur.name)},${lat},${lng}`
})

const activePopupAnchor = computed(() => {
  if (!active.value || !kakaoReady.value) return null
  const pt = overlayPoints.value.find(p => p.id === active.value.id)
  if (!pt) return null
  const w = overlaySize.value.width || 400
  const h = overlaySize.value.height || 360
  const halfCard = 130
  const left = Math.max(halfCard + 8, Math.min(w - halfCard - 8, pt.x))
  const placeBelow = pt.y < 195
  const top = placeBelow ? Math.min(h - 14, pt.y + 14) : Math.max(12, pt.y - 38)
  return { left, top, placeBelow }
})

function updateOverlayLines() {
  if (!mapInstance || !kakaoMaps || !kakaoContainer.value || !geoStops.value.length) {
    overlaySegments.value = []
    overlayPoints.value = []
    return
  }
  const projection = mapInstance.getProjection?.()
  if (!projection || typeof projection.containerPointFromCoords !== 'function') {
    overlaySegments.value = []
    overlayPoints.value = []
    return
  }

  const width = kakaoContainer.value.clientWidth || 0
  const height = kakaoContainer.value.clientHeight || 0
  overlaySize.value = { width, height }
  if (!width || !height) {
    overlaySegments.value = []
    overlayPoints.value = []
    return
  }

  const pts = geoStops.value.map((stop, idx) => {
    const pt = projection.containerPointFromCoords(
      new kakaoMaps.LatLng(Number(stop.latitude), Number(stop.longitude)),
    )
    return {
      id: stop.id,
      name: stop.name,
      badge: stop.badge ? String(stop.badge) : String(idx + 1),
      x: pt.x,
      y: pt.y,
      color: pinPalette[idx % pinPalette.length],
    }
  })
  overlayPoints.value = pts

  if (!props.route || pts.length < 2) {
    overlaySegments.value = []
    return
  }

  const segments = []
  for (let i = 0; i < pts.length - 1; i++) {
    const a = pts[i]
    const b = pts[i + 1]
    const dx = b.x - a.x
    const dy = b.y - a.y
    const dist = Math.hypot(dx, dy)
    if (dist < 4) continue

    const mx = (a.x + b.x) / 2
    const my = (a.y + b.y) / 2
    const nx = -dy / dist
    const ny = dx / dist
    const curveOffset = Math.min(12, dist * 0.06) * (i % 2 === 0 ? 1 : -1)
    const cx = mx + nx * curveOffset
    const cy = my + ny * curveOffset

    segments.push({
      id: `seg-${i}`,
      d: `M ${a.x.toFixed(1)} ${a.y.toFixed(1)} Q ${cx.toFixed(1)} ${cy.toFixed(1)} ${b.x.toFixed(1)} ${b.y.toFixed(1)}`,
      color: routeDashPalette[i % routeDashPalette.length],
      markerIndex: i % routeDashPalette.length,
    })
  }
  overlaySegments.value = segments
}

function scheduleOverlayLines() {
  if (overlayRaf) cancelAnimationFrame(overlayRaf)
  overlayRaf = requestAnimationFrame(() => {
    overlayRaf = null
    updateOverlayLines()
  })
}

function togglePinSelection(stopId) {
  selection.value = selection.value === stopId ? '' : stopId
}

function focusedGeoStop() {
  if (!props.focusLevel || !selection.value) return null
  return geoStops.value.find(s => s.id === selection.value) || null
}

function focusOnStop(target, level = props.focusLevel) {
  if (!mapInstance || !kakaoMaps || !target) return
  const targetLatLng = new kakaoMaps.LatLng(Number(target.latitude), Number(target.longitude))
  if (level > 0) {
    mapInstance.setLevel(Math.max(1, Math.min(14, level)))
    mapInstance.setCenter(targetLatLng)
  } else {
    mapInstance.panTo(targetLatLng)
  }
  updateOverlayLines()
  scheduleOverlayLines()
}

function fitBounds(preferFocus = false) {
  if (!mapInstance || !kakaoMaps) return
  if (preferFocus) {
    const focused = focusedGeoStop()
    if (focused) {
      focusOnStop(focused, props.focusLevel)
      return
    }
  }
  if (geoStops.value.length === 1) {
    const s = geoStops.value[0]
    mapInstance.setCenter(new kakaoMaps.LatLng(Number(s.latitude), Number(s.longitude)))
    mapInstance.setLevel(props.focusLevel > 0 ? Math.max(1, Math.min(14, props.focusLevel)) : 4)
    updateOverlayLines()
    return
  }
  if (geoStops.value.length > 1) {
    const bounds = new kakaoMaps.LatLngBounds()
    for (const s of geoStops.value) {
      bounds.extend(new kakaoMaps.LatLng(Number(s.latitude), Number(s.longitude)))
    }
    mapInstance.setBounds(bounds, 56, 48, 48, 48)
    updateOverlayLines()
    return
  }
  if (props.center && Number.isFinite(Number(props.center.latitude)) && Number.isFinite(Number(props.center.longitude))) {
    mapInstance.setCenter(new kakaoMaps.LatLng(Number(props.center.latitude), Number(props.center.longitude)))
    mapInstance.setLevel(6)
    updateOverlayLines()
  }
}

function renderKakaoGraphics(autoFit = false) {
  if (!mapInstance || !kakaoMaps) return

  if (autoFit) {
    fitBounds(true)
    clearTimeout(fitTimer)
    fitTimer = setTimeout(() => {
      if (mapInstance) {
        mapInstance.relayout()
        fitBounds(true)
      }
    }, 120)
  } else {
    updateOverlayLines()
  }
}

function zoomIn() {
  if (!mapInstance) return
  mapInstance.setLevel(Math.max(1, mapInstance.getLevel() - 1))
  scheduleOverlayLines()
}

function zoomOut() {
  if (!mapInstance) return
  mapInstance.setLevel(Math.min(14, mapInstance.getLevel() + 1))
  scheduleOverlayLines()
}

function addMapListener(eventName, handler) {
  if (!mapInstance || !kakaoMaps?.event) return
  kakaoMaps.event.addListener(mapInstance, eventName, handler)
  mapListeners.push([eventName, handler])
}

async function initKakaoMap() {
  if (!shouldUseKakao.value) return
  kakaoError.value = ''
  try {
    kakaoMaps = await loadKakaoMaps()
    await nextTick()
    if (!kakaoContainer.value) return

    const focused = focusedGeoStop()
    const first = focused || geoStops.value[0]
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
    const initLevel = focused && props.focusLevel > 0
      ? Math.max(1, Math.min(14, props.focusLevel))
      : geoStops.value.length > 1 ? 8 : 4

    if (!mapInstance) {
      mapInstance = new kakaoMaps.Map(kakaoContainer.value, {
        center: new kakaoMaps.LatLng(initLat, initLng),
        level: initLevel,
      })

      addMapListener('drag', updateOverlayLines)
      addMapListener('center_changed', updateOverlayLines)
      addMapListener('bounds_changed', scheduleOverlayLines)
      addMapListener('zoom_changed', updateOverlayLines)
      addMapListener('idle', updateOverlayLines)
      addMapListener('tilesloaded', updateOverlayLines)

      if (props.selectable) {
        addMapListener('click', event => {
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
        })
      } else {
        addMapListener('click', () => {
          if (selection.value) selection.value = ''
        })
      }

      if (typeof ResizeObserver !== 'undefined') {
        resizeObserver = new ResizeObserver(() => {
          if (mapInstance) {
            mapInstance.relayout()
            scheduleOverlayLines()
          }
        })
        resizeObserver.observe(kakaoContainer.value)
      }
    }

    kakaoReady.value = true
    lastStopSetKey = stopSetKey.value
    renderKakaoGraphics(true)
  } catch (err) {
    kakaoReady.value = false
    if (err?.message && err.message !== 'KAKAO_KEY_MISSING' && err.message !== 'NO_WINDOW') {
      kakaoError.value = err.message
    }
  }
}

function destroyKakaoMap() {
  clearTimeout(fitTimer)
  fitTimer = null
  if (overlayRaf) cancelAnimationFrame(overlayRaf)
  overlayRaf = null
  if (mapInstance && kakaoMaps?.event) {
    for (const [eventName, handler] of mapListeners) {
      kakaoMaps.event.removeListener(mapInstance, eventName, handler)
    }
  }
  mapListeners = []
  resizeObserver?.disconnect()
  resizeObserver = null
  mapInstance = null
  kakaoReady.value = false
  overlaySegments.value = []
  overlayPoints.value = []
}

onMounted(() => {
  if (shouldUseKakao.value) initKakaoMap()
})

onBeforeUnmount(destroyKakaoMap)

watch(shouldUseKakao, useKakao => {
  if (useKakao) initKakaoMap()
  else destroyKakaoMap()
})

watch(() => [stopsSignature.value, props.route], () => {
  if (kakaoReady.value && mapInstance) {
    const shouldFit = stopSetKey.value !== lastStopSetKey
    lastStopSetKey = stopSetKey.value
    renderKakaoGraphics(shouldFit)
  } else if (shouldUseKakao.value && !mapInstance) {
    initKakaoMap()
  }
})

watch([selection, () => props.focusTick, () => props.focusLevel], () => {
  if (!kakaoReady.value || !mapInstance || !kakaoMaps) return
  renderKakaoGraphics(false)
  const target = geoStops.value.find(s => s.id === selection.value)
  if (target) {
    focusOnStop(target, props.focusLevel)
  }
})
</script>

<template>
  <div class="tmap travel-map">
    <p v-if="kakaoError" class="tmap__warn" role="status">
      카카오 지도를 불러오지 못해 개략도로 표시합니다. ({{ kakaoError }})
    </p>

    <div class="tmap__canvas travel-map-canvas" :class="{ 'is-kakao': shouldUseKakao && !kakaoError }">
      <!-- Real Kakao Map Canvas -->
      <template v-if="shouldUseKakao && !kakaoError">
        <div ref="kakaoContainer" class="tmap__kakao" />

        <!-- Refined Editorial Dashed Route Overlay directly on Kakao Map -->
        <svg
          v-if="kakaoReady && route && overlaySegments.length && overlaySize.width > 0"
          class="tmap__route-overlay"
          :viewBox="`0 0 ${overlaySize.width} ${overlaySize.height}`"
          aria-hidden="true"
        >
          <defs>
            <marker
              v-for="(color, cIdx) in routeDashPalette"
              :key="'arrow-' + cIdx"
              :id="`${patternId}-arrow-${cIdx}`"
              viewBox="0 0 10 10"
              refX="7.5"
              refY="5"
              markerWidth="5.6"
              markerHeight="5.6"
              orient="auto-start-reverse"
            >
              <path
                d="M 1.5 2 L 8 5 L 1.5 8"
                fill="none"
                :stroke="color"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            </marker>
          </defs>
          <g v-for="seg in overlaySegments" :key="seg.id">
            <path
              :d="seg.d"
              fill="none"
              stroke="#ffffff"
              stroke-opacity="0.92"
              stroke-width="5.6"
              stroke-dasharray="6.5 6"
              stroke-linecap="round"
            />
            <path
              :d="seg.d"
              fill="none"
              :stroke="seg.color"
              stroke-opacity="0.94"
              stroke-width="2.7"
              stroke-dasharray="6.5 6"
              stroke-linecap="round"
              :marker-end="`url(#${patternId}-arrow-${seg.markerIndex})`"
            />
          </g>
          <circle
            v-for="pt in overlayPoints"
            :key="'dot-' + pt.id"
            :cx="pt.x"
            :cy="pt.y"
            r="4.2"
            fill="#ffffff"
            :stroke="pt.color"
            stroke-width="2.4"
          />
        </svg>

        <!-- True-Color Crisp Floating Pins Above Veil & Dashed Route Lines -->
        <div v-if="kakaoReady && overlayPoints.length" class="tmap__pin-layer">
          <button
            v-for="pt in overlayPoints"
            :key="'kpin-' + pt.id"
            type="button"
            class="tb-kpin tmap__kpin-pos"
            :class="{ 'is-route': route, 'is-selected': selection === pt.id }"
            :style="{ left: pt.x + 'px', top: pt.y + 'px' }"
            :title="pt.name"
            :aria-label="pt.name"
            :aria-pressed="selection === pt.id"
            @click.stop="togglePinSelection(pt.id)"
          >
            <span v-if="route" class="tb-kpin__num" :style="{ background: pt.color }">{{ pt.badge }}</span>
            <span v-else class="tb-kpin__dot" :style="{ background: pt.color }" aria-hidden="true" />
            <span class="tb-kpin__lbl">{{ pt.name }}</span>
          </button>
        </div>

        <!-- Anchored Detail Popover around Selected Pin (always above route overlay & unclipped) -->
        <div
          v-if="active && activePopupAnchor"
          class="tb-kpop tmap__kakao-popup"
          :class="{ 'is-below': activePopupAnchor.placeBelow }"
          :style="{ left: activePopupAnchor.left + 'px', top: activePopupAnchor.top + 'px' }"
          role="dialog"
          :aria-label="active.name + ' 상세 정보'"
          @click.stop
        >
          <button type="button" class="tb-kpop__close" aria-label="팝업 닫기" @click="selection = ''">×</button>
          <div v-if="activeImage" class="tb-kpop__media">
            <img :src="activeImage" :alt="active.name">
          </div>
          <div class="tb-kpop__body">
            <div class="tb-kpop__head">
              <span v-if="route" class="tb-kpop__badge">
                {{ active.badge || (geoStops.findIndex(s => s.id === active.id) + 1) }}
              </span>
              <strong class="tb-kpop__title">{{ active.name }}</strong>
            </div>
            <p v-if="active.description" class="tb-kpop__desc">{{ active.description }}</p>
            <div class="tb-kpop__actions">
              <a
                v-if="activeDirectionsUrl"
                class="tb-kpop__nav"
                :href="activeDirectionsUrl"
                target="_blank"
                rel="noopener noreferrer"
                title="카카오맵 길찾기"
                aria-label="카카오맵 길찾기"
              >
                <svg class="tb-kpop__nav-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                  <path
                    d="M10 2.2 17.8 10 10 17.8 2.2 10 10 2.2Z"
                    stroke="currentColor"
                    stroke-width="1.6"
                    stroke-linejoin="round"
                  />
                  <path
                    d="M7.5 12.5v-2.2a1.3 1.3 0 0 1 1.3-1.3h3.7m0 0-2-2m2 2-2 2"
                    stroke="currentColor"
                    stroke-width="1.6"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </a>
              <button
                v-if="active.attractionId"
                type="button"
                class="tb-kpop__more"
                @click="emit('detail', active)"
              >
                상세 정보 →
              </button>
            </div>
          </div>
        </div>

        <!-- Minimal Floating Zoom Controls -->
        <div v-if="kakaoReady" class="tmap__float-controls" role="group" aria-label="지도 확대 축소">
          <button type="button" class="tmap__float-btn" title="확대" aria-label="지도 확대" @click="zoomIn">+</button>
          <button type="button" class="tmap__float-btn" title="축소" aria-label="지도 축소" @click="zoomOut">−</button>
          <button type="button" class="tmap__float-btn tmap__float-btn--fit" title="전체 보기" aria-label="전체 보기" @click="fitBounds(false)">맞춤</button>
        </div>
      </template>

      <!-- Schematic Retro SVG Fallback (used in unit tests or when Kakao key is missing) -->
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
            <linearGradient :id="patternId + '-route'" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stop-color="#ff8a4c" />
              <stop offset="50%" stop-color="#a78bfa" />
              <stop offset="100%" stop-color="#38bdf8" />
            </linearGradient>
          </defs>

          <rect width="100" height="100" fill="#ffffff" />
          <path d="M0 0 H30 L24 18 L14 26 L18 39 L0 50 Z" fill="#e9f5ff" />
          <path d="M72 100 L78 84 L92 78 L100 64 V100 Z" fill="#e9f5ff" />
          <path d="M46 10 L58 18 L54 29 L42 24 Z" fill="#effbf4" stroke="#d8f2e3" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <path d="M12 64 L24 58 L34 67 L27 78 L13 77 Z" fill="#f5f3ff" stroke="#e5defc" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <path d="M71 33 L84 27 L94 35 L86 48 L74 45 Z" fill="#fff7ed" stroke="#fde4cc" stroke-width="0.5" vector-effect="non-scaling-stroke" />
          <rect width="100" height="100" :fill="'url(#' + patternId + '-major)'" opacity="0.55" />
          <path d="M0 75 Q28 58 48 47 T100 18" fill="none" stroke="#dbeafe" stroke-width="1.6" vector-effect="non-scaling-stroke" />
          <path d="M35 0 Q43 29 66 49 T80 100" fill="none" stroke="#dbeafe" stroke-width="1.6" vector-effect="non-scaling-stroke" />

          <g v-if="route && stops.length > 1">
            <polyline
              :points="points"
              fill="none"
              stroke="#ffffff"
              stroke-opacity="0.9"
              stroke-width="5"
              stroke-dasharray="6.5 6"
              stroke-linecap="round"
              stroke-linejoin="round"
              vector-effect="non-scaling-stroke"
            />
            <polyline
              :points="points"
              fill="none"
              :stroke="'url(#' + patternId + '-route)'"
              stroke-opacity="0.94"
              stroke-width="2.7"
              stroke-dasharray="6.5 6"
              stroke-linecap="round"
              stroke-linejoin="round"
              vector-effect="non-scaling-stroke"
            />
          </g>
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
          @click="selection = selection === stop.id ? '' : stop.id"
        >
          <span v-if="route" class="os-mono">{{ stop.badge || index + 1 }}</span>
          <template v-else>
            <span class="tmap__pin-dot" aria-hidden="true" />
            <span class="tmap__pin-text">{{ stop.name }}</span>
          </template>
        </button>

        <!-- Anchored Info Popup for Schematic Fallback -->
        <div
          v-if="active"
          class="tmap__svg-popup"
          :style="{
            left: Math.min(76, Math.max(24, active.x ?? 50)) + '%',
            top: Math.max(18, (active.y ?? 50) - 10) + '%',
          }"
          aria-live="polite"
        >
          <button type="button" class="tb-kpop__close" aria-label="팝업 닫기" @click="selection = ''">×</button>
          <img v-if="activeImage" class="tmap__thumb" :src="activeImage" alt="">
          <div class="tmap__detail-copy">
            <strong>{{ active.name }}</strong>
            <p v-if="active.description">{{ active.description }}</p>
            <button
              v-if="active.attractionId"
              type="button"
              class="tb-kpop__more"
              @click="emit('detail', active)"
            >
              상세 정보 보기 →
            </button>
          </div>
        </div>

        <div v-if="!stops.length" class="tmap__empty travel-map-empty">
          <OsIcon name="map" :size="24" />
          <span>표시할 장소가 없어요.</span>
        </div>
      </template>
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
  min-height: 360px;
  background: var(--os-paper);
  overflow: hidden;
}

.tmap__kakao {
  width: 100%;
  height: 100%;
  min-height: 360px;
  background: #ffffff;
  /* Crisp, bright, vivid map colors (zero haze/veil) */
  filter: brightness(1.06) contrast(1.06) saturate(1.12);
}

.tmap__route-overlay {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 4;
}

.tmap__pin-layer {
  position: absolute;
  inset: 0;
  pointer-events: none;
  z-index: 10;
  overflow: hidden;
}

.tmap__kpin-pos {
  position: absolute;
  transform: translate(-50%, calc(-100% - 6px));
  pointer-events: auto;
}

.tmap__float-controls {
  position: absolute;
  top: 10px;
  right: 10px;
  z-index: 12;
  display: inline-flex;
  gap: 3px;
  padding: 3px;
  border: 1px solid rgba(147, 197, 253, 0.7);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(8px);
  box-shadow: 0 4px 12px -4px rgba(24, 58, 138, 0.24);
}

.tmap__float-btn {
  min-width: 26px;
  height: 24px;
  padding: 0 7px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #16305c;
  font-size: 12px;
  font-weight: 700;
  line-height: 1;
  transition: background var(--os-fast), color var(--os-fast);
}

.tmap__float-btn:hover {
  background: #e6f4ff;
  color: #1d4ed8;
}

.tmap__float-btn--fit {
  font-size: 11px;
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
  border-radius: 999px;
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
  border-radius: 50%;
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

.tmap__svg-popup {
  position: absolute;
  transform: translate(-50%, -100%);
  z-index: 15;
  display: flex;
  align-items: center;
  gap: 10px;
  width: min(250px, 84%);
  padding: 10px 26px 10px 10px;
  border: 1.5px solid #93c5fd;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.97);
  box-shadow: 0 12px 24px -10px rgba(24, 58, 138, 0.36);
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

.tmap__thumb {
  width: 52px;
  height: 44px;
  border: 1px solid var(--os-line);
  border-radius: 8px;
  object-fit: cover;
  background: var(--os-sky-50);
  flex: none;
}

.tmap__detail-copy {
  min-width: 0;
  display: grid;
  gap: 3px;
}

.tmap__detail-copy strong {
  display: block;
  font-size: 12.5px;
  font-weight: 750;
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tmap__detail-copy p {
  font-size: 11px;
  color: var(--os-ink-2);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* Crisp True-Color Pastel-Editorial Route Pins (rendered above veil & lines) */
.tb-kpin {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 164px;
  min-height: 29px;
  padding: 3px 10px 3px 4px;
  border: 1.5px solid rgba(255, 255, 255, 0.98);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.96);
  color: #1e293b;
  box-shadow: 0 6px 16px -4px rgba(30, 41, 59, 0.22), 0 0 0 1px rgba(148, 163, 184, 0.24);
  font-family: var(--os-font);
  font-size: 11.5px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color 140ms ease, background 140ms ease, box-shadow 140ms ease;
}
.tb-kpin:hover {
  z-index: 12;
  background: #ffffff;
  box-shadow: 0 8px 18px -4px rgba(59, 130, 246, 0.28), 0 0 0 1.5px rgba(96, 165, 250, 0.6);
}
.tb-kpin.is-selected {
  z-index: 14;
  background: #ffffff;
  border-color: #60a5fa;
  color: #0f172a;
  box-shadow: 0 8px 22px -4px rgba(96, 165, 250, 0.45), 0 0 0 3px rgba(186, 230, 253, 0.72);
}
.tb-kpin__dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #ff8a4c;
  flex: none;
}
.tb-kpin__num {
  display: inline-grid;
  place-items: center;
  min-width: 22px;
  height: 22px;
  padding: 0 5px;
  border-radius: 999px;
  background: #ff8a4c;
  color: #ffffff;
  font-family: var(--os-font-mono);
  font-size: 10.5px;
  font-weight: 800;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.16);
}
.tb-kpin.is-selected .tb-kpin__num {
  transform: scale(1.06);
}
.tb-kpin__lbl {
  overflow: hidden;
  text-overflow: ellipsis;
}

/* Kakao Anchored Detail Popover around Selected Pin */
.tmap__kakao-popup {
  position: absolute;
  z-index: 20;
  transform: translate(-50%, -100%);
  animation: kpop-in 160ms ease-out;
}
.tmap__kakao-popup.is-below {
  transform: translate(-50%, 0);
  animation: kpop-in-below 160ms ease-out;
}
.tmap__kakao-popup.is-below::after {
  bottom: auto;
  top: -6px;
  transform: translateX(-50%) rotate(225deg);
}
@keyframes kpop-in {
  from { opacity: 0; transform: translate(-50%, -92%) scale(0.96); }
  to { opacity: 1; transform: translate(-50%, -100%) scale(1); }
}
@keyframes kpop-in-below {
  from { opacity: 0; transform: translate(-50%, -8px) scale(0.96); }
  to { opacity: 1; transform: translate(-50%, 0) scale(1); }
}

.tb-kpop {
  position: relative;
  width: 248px;
  border: 1.5px solid #93c5fd;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.98);
  box-shadow:
    0 16px 32px -12px rgba(24, 58, 138, 0.4),
    0 0 0 3px rgba(255, 255, 255, 0.7);
  overflow: hidden;
  font-family: var(--os-font);
  white-space: normal;
  pointer-events: auto;
}
.tb-kpop::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: -6px;
  width: 11px;
  height: 11px;
  background: #ffffff;
  border-right: 1.5px solid #93c5fd;
  border-bottom: 1.5px solid #93c5fd;
  transform: translateX(-50%) rotate(45deg);
}
.tb-kpop__close {
  position: absolute;
  top: 6px;
  right: 6px;
  z-index: 2;
  width: 22px;
  height: 22px;
  border: 1px solid rgba(147, 197, 253, 0.6);
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.92);
  color: #334e7c;
  font-size: 14px;
  font-weight: 700;
  line-height: 1;
  display: grid;
  place-items: center;
  cursor: pointer;
}
.tb-kpop__close:hover {
  background: #eef6ff;
  color: #1d4ed8;
}
.tb-kpop__media {
  width: 100%;
  height: 98px;
  overflow: hidden;
  background: #eef6ff;
}
.tb-kpop__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.tb-kpop__body {
  display: grid;
  gap: 5px;
  padding: 10px 12px 11px;
}
.tb-kpop__head {
  display: flex;
  align-items: center;
  gap: 6px;
  padding-right: 20px;
}
.tb-kpop__badge {
  display: inline-grid;
  place-items: center;
  min-width: 19px;
  height: 19px;
  padding: 0 5px;
  border-radius: 999px;
  background: linear-gradient(135deg, #38bdf8, #3b82f6);
  color: #ffffff;
  font-family: var(--os-font-mono);
  font-size: 10px;
  font-weight: 800;
  flex: none;
}
.tb-kpop__title {
  font-size: 13px;
  font-weight: 800;
  color: #13284f;
  line-height: 1.3;
  word-break: keep-all;
}
.tb-kpop__desc {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.45;
  color: #4b6185;
  word-break: keep-all;
}
.tb-kpop__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 3px;
}
.tb-kpop__nav {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #18181b;
  line-height: 1;
  text-decoration: none;
  cursor: pointer;
  transition: background 140ms ease, transform 140ms ease;
}
.tb-kpop__nav:hover {
  background: rgba(24, 24, 27, 0.08);
  color: #18181b;
  text-decoration: none;
  transform: scale(1.06);
}
.tb-kpop__nav-icon {
  width: 18px;
  height: 18px;
  display: block;
}
.tb-kpop__more {
  justify-self: start;
  padding: 4px 10px;
  border: 1px solid #93c5fd;
  border-radius: 999px;
  background: linear-gradient(180deg, #f3f9ff 0%, #e1f0ff 100%);
  color: #1d4ed8;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
}
.tb-kpop__more:hover {
  background: #2563eb;
  border-color: #2563eb;
  color: #ffffff;
}
</style>
