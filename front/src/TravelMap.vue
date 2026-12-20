<script setup>
import { computed, useId } from 'vue'
import { photoUrl } from './placePhotos'

const props = defineProps({ stops: { type: Array, required: true }, route: Boolean, mapLabel: { type: String, default: '시연 개략도' } })
const selection = defineModel({ type: String, default: '' })
const patternId = useId()
const active = computed(() => props.stops.find(stop => stop.id === selection.value))
const points = computed(() => props.stops.map(stop => stop.x + ',' + stop.y).join(' '))
</script>

<template>
  <div class="travel-map">
    <div class="travel-map-canvas">
      <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
        <defs>
          <pattern :id="patternId" width="17" height="14" patternUnits="userSpaceOnUse" patternTransform="rotate(-18)">
            <path d="M0 0H17V14H0Z M8 0V14" fill="none" stroke="#9ec0eb" stroke-opacity=".34" stroke-width="1"/>
          </pattern>
          <linearGradient :id="patternId + '-terrain'" x2="1" y2="1">
            <stop stop-color="#f7faff"/>
            <stop offset="1" stop-color="#eaf2ff"/>
          </linearGradient>
        </defs>
        <path d="M0 0H32L27 18L17 27L20 39L0 52ZM72 100L78 83L93 78L100 65V100Z" fill="#d9e9fc"/>
        <path d="M0 57L21 42L18 29L31 19L36 0H100V59L89 76L75 80L68 100H0Z" :fill="'url(#' + patternId + '-terrain)'"/>
        <path d="M0 57L21 42L18 29L31 19L36 0H100V59L89 76L75 80L68 100H0Z" :fill="'url(#' + patternId + ')'"/>
        <path d="M49 8L59 18L55 28L43 23ZM10 65L23 58L33 66L26 77L12 78ZM72 34L83 28L95 35L87 48L75 46Z" fill="#d6e7fc"/>
        <path d="M2 76Q28 59 48 48T98 19M35 0Q43 29 66 49T80 100" fill="none" stroke="#c3d9f5" stroke-width="3.5"/>
        <path d="M2 76Q28 59 48 48T98 19M35 0Q43 29 66 49T80 100" fill="none" stroke="#ffffff" stroke-width="1.5"/>
        <polyline v-if="route" :points="points" fill="none" stroke="#3b82f6" stroke-width="2.2" stroke-dasharray="5 4" vector-effect="non-scaling-stroke"/>
      </svg>
      <span class="travel-map-label">{{ mapLabel }}</span>
      <button v-for="(stop, index) in stops" :key="stop.id" type="button" class="travel-map-pin"
        :style="{ left: stop.x + '%', top: stop.y + '%' }" :aria-label="stop.name"
        :aria-pressed="selection === stop.id" @click="selection = stop.id">{{ route ? index + 1 : stop.name }}</button>
      <p v-if="!stops.length" class="travel-map-empty">표시할 장소가 없어요.</p>
    </div>
    <div v-if="active" class="travel-map-detail" aria-live="polite">
      <img v-if="active.photoId" :src="photoUrl(active.photoId)" alt="">
      <div><strong>{{ active.name }}</strong><p>{{ active.description }}</p></div>
    </div>
  </div>
</template>

<style scoped>
.travel-map {
  border: 1px solid var(--tb-border);
  border-radius: 18px;
  overflow: hidden;
  background: var(--tb-surface-soft);
  box-shadow: var(--tb-shadow-sm);
}
.travel-map-canvas {
  position: relative;
  min-height: 290px;
  background: var(--tb-surface-soft);
}
.travel-map-canvas svg { position: absolute; width: 100%; height: 100%; inset: 0; }
.travel-map-label {
  position: absolute;
  top: 12px;
  left: 12px;
  border-radius: 999px;
  padding: 4px 11px;
  background: var(--tb-surface-soft);
  border: 1px solid var(--tb-border);
  color: var(--tb-ink);
  font-size: 11px;
  font-weight: 700;
  box-shadow: var(--tb-shadow-sm);
}
.travel-map-pin {
  position: absolute;
  translate: -50% -50%;
  min-width: 34px;
  min-height: 34px;
  padding: 5px 11px;
  border-radius: 999px;
  background: var(--tb-surface-soft);
  border: 2.5px solid var(--tb-border);
  color: var(--tb-ink);
  box-shadow: var(--tb-shadow-sm);
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
  transition: transform 160ms cubic-bezier(0.22, 1, 0.36, 1), background 160ms ease, box-shadow 160ms ease;
}
.travel-map-pin:hover {
  transform: scale(1.07);
}
.travel-map-pin[aria-pressed="true"] {
  z-index: 2;
  background: var(--tb-surface-soft);
  box-shadow: var(--tb-shadow-sm);
  transform: scale(1.08);
}
.travel-map-pin:focus-visible { outline: 2.5px solid var(--tb-border); outline-offset: 2px; z-index: 3; }
.travel-map-detail {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  background: var(--tb-surface-soft);
  border-top: 1px solid var(--tb-border);
}
.travel-map-detail img {
  width: 64px;
  height: 50px;
  border-radius: 10px;
  object-fit: cover;
  border: 1px solid var(--tb-border);
  flex: none;
}
.travel-map-detail strong {
  display: block;
  font-size: 14.5px;
  font-weight: 800;
  color: var(--tb-ink);
}
.travel-map-detail p {
  margin: 3px 0 0;
  font-size: 13px;
  color: var(--tb-ink);
}
.travel-map-empty {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  color: var(--tb-ink);
  font-weight: 600;
}
</style>
