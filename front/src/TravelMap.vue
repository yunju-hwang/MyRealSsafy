<script setup>
import { computed, useId } from 'vue'
import OsIcon from './os/OsIcon.vue'
import { photoUrl } from './placePhotos'

const props = defineProps({
  stops: { type: Array, required: true },
  route: Boolean,
  mapLabel: { type: String, default: '시연 개략도' },
})

const selection = defineModel({ type: String, default: '' })
const patternId = useId()

const active = computed(() => props.stops.find(stop => stop.id === selection.value))
const points = computed(() => props.stops.map(stop => `${stop.x},${stop.y}`).join(' '))

const activeImage = computed(() => {
  if (!active.value) return ''
  if (active.value.photoId) return photoUrl(active.value.photoId)
  return active.value.thumbnailUrl || ''
})

const coordReadout = computed(() => {
  const target = active.value
  if (target && Number.isFinite(target.latitude) && Number.isFinite(target.longitude)) {
    return `${target.latitude.toFixed(4)}°N ${target.longitude.toFixed(4)}°E`
  }
  if (target && Number.isFinite(target.x) && Number.isFinite(target.y)) {
    return `X:${Math.round(target.x)} Y:${Math.round(target.y)}`
  }
  return `PTS:${String(props.stops.length).padStart(2, '0')}`
})
</script>

<template>
  <div class="tmap travel-map">
    <div class="tmap__bar">
      <span class="tmap__title travel-map-label">
        <OsIcon name="map" :size="14" />
        <span>{{ mapLabel }}</span>
      </span>
      <span v-if="route" class="os-badge os-badge--blue">경로 {{ stops.length }}</span>
      <span class="tmap__coords os-mono">{{ coordReadout }}</span>
    </div>

    <div class="tmap__canvas travel-map-canvas">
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

        <!-- Base drafting paper -->
        <rect width="100" height="100" fill="#fbfcff" />

        <!-- Schematic water & coastline blocks -->
        <path d="M0 0 H30 L24 18 L14 26 L18 39 L0 50 Z" fill="#e6f0fc" />
        <path d="M72 100 L78 84 L92 78 L100 64 V100 Z" fill="#e6f0fc" />

        <!-- Subtle topographic zones -->
        <path d="M46 10 L58 18 L54 29 L42 24 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />
        <path d="M12 64 L24 58 L34 67 L27 78 L13 77 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />
        <path d="M71 33 L84 27 L94 35 L86 48 L74 45 Z" fill="#f1f6fe" stroke="#d7e4f8" stroke-width="0.5" vector-effect="non-scaling-stroke" />

        <!-- Fine cartographic grid -->
        <rect width="100" height="100" :fill="'url(#' + patternId + '-major)'" />

        <!-- Schematic arterial lines -->
        <path d="M0 75 Q28 58 48 47 T100 18" fill="none" stroke="#d2e2f8" stroke-width="1.6" vector-effect="non-scaling-stroke" />
        <path d="M35 0 Q43 29 66 49 T80 100" fill="none" stroke="#d2e2f8" stroke-width="1.6" vector-effect="non-scaling-stroke" />

        <!-- Route polyline -->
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

      <!-- Corner compass / scale decoration -->
      <span class="tmap__compass os-mono" aria-hidden="true">N↑</span>

      <!-- Pins -->
      <button
        v-for="(stop, index) in stops"
        :key="stop.id"
        type="button"
        class="tmap__pin travel-map-pin"
        :class="{ 'tmap__pin--route': route }"
        :style="{ left: stop.x + '%', top: stop.y + '%' }"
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
  gap: 8px;
  min-height: 30px;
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

.tmap__canvas {
  position: relative;
  flex: 1;
  min-height: 280px;
  background: var(--os-paper);
  overflow: hidden;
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

.tmap__pin:focus-visible {
  z-index: 4;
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

.tmap__detail-copy {
  min-width: 0;
}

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
</style>
