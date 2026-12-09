<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'

const root = ref(null)
const trigger = ref(null)
const expanded = ref(false)
const position = ref({ x: 0, y: 0 })
const anchor = ref(null)
const trail = ref([])
const trailSegments = computed(() => trail.value.slice(1).map((end, index) => ({
  start: trail.value[index],
  end,
  width: 3 * (1 + end.opacity * 3),
})))
const dragging = ref(false)
const menuOffset = ref({ x: 0, y: 0 })
function trailColor(strength) {
  return `rgb(${Math.round(49 + strength * 86)} ${Math.round(145 + strength * 72)} 255)`
}

let gesture
let frame
let trailId = 0
let suppressClick = false
let boundsObserver
const links = [
  { label: '방문 인증', to: { path: '/records', hash: '#visit-check' }, icon: '⌖', points: '14,18 142,46 82,138' },
  { label: '나의 여행 공간', to: '/island', icon: '◇', points: '122,10 12,102 138,136' },
  { label: '여행 플래너', to: '/planner', icon: '✦', points: '94,12 12,118 138,138' },
  { label: '관광지 탐색', to: '/explore', icon: '♧', points: '14,14 138,42 52,142' },
]

function dismissOutside(event) {
  if (expanded.value && !root.value?.contains(event.target)) expanded.value = false
}
function dismissWithEscape() {
  if (!expanded.value) return
  expanded.value = false
  trigger.value?.focus()
}
function limits(margin) {
  const anchor = root.value.getBoundingClientRect()
  const arena = root.value.parentElement.getBoundingClientRect()
  const insetX = Math.min(margin, arena.width / 2)
  const insetY = Math.min(margin, arena.height / 2)
  return {
    left: arena.left - anchor.left + insetX,
    right: arena.right - anchor.left - insetX,
    top: arena.top - anchor.top + insetY,
    bottom: arena.bottom - anchor.top - insetY,
  }
}

function clampPosition(point, area) {
  return {
    x: Math.max(area.left, Math.min(area.right, point.x)),
    y: Math.max(area.top, Math.min(area.bottom, point.y)),
  }
}

function startDrag(event) {
  if (event.button !== 0 || !event.isPrimary) return
  cancelAnimationFrame(frame)
  trail.value = []
  suppressClick = false
  gesture = {
    id: event.pointerId, x: event.clientX, y: event.clientY, origin: position.value,
    lastX: event.clientX, lastY: event.clientY, time: performance.now(), vx: 0, vy: 0,
  }
  trigger.value.setPointerCapture(event.pointerId)
}

function moveDrag(event) {
  if (!gesture || event.pointerId !== gesture.id) return
  const dx = event.clientX - gesture.x
  const dy = event.clientY - gesture.y
  if (!dragging.value && Math.hypot(dx, dy) < 5) return
  dragging.value = true
  expanded.value = false
  const now = performance.now()
  const elapsed = Math.max(8, now - gesture.time)
  gesture.vx = gesture.vx * .35 + (event.clientX - gesture.lastX) / elapsed * .65
  gesture.vy = gesture.vy * .35 + (event.clientY - gesture.lastY) / elapsed * .65
  gesture.lastX = event.clientX
  gesture.lastY = event.clientY
  gesture.time = now
  position.value = clampPosition({ x: gesture.origin.x + dx, y: gesture.origin.y + dy }, limits(trigger.value.offsetWidth / 2 + 2))
}

function fly(vx, vy) {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const speed = Math.hypot(vx, vy)
  if (speed < .04) return
  const scale = Math.min(1, 2.2 / speed) * .9
  vx *= scale
  vy *= scale
  const area = limits(trigger.value.offsetWidth / 2 + 2)
  let previous = performance.now()
  let sampledAt = 0

  function animate(now) {
    const dt = Math.min(32, now - previous)
    previous = now
    if (Math.hypot(vx, vy) > .035) {
      const next = { x: position.value.x + vx * dt, y: position.value.y + vy * dt }
      const clamped = clampPosition(next, area)
      const hitX = next.x !== clamped.x
      const hitY = next.y !== clamped.y
      const bounceY = next.y > area.bottom ? .98 : .87
      if (hitX) vx *= -.87
      if (hitY) vy *= -bounceY
      const friction = Math.exp(-dt / 425)
      vx *= friction
      vy *= friction
      position.value = clampPosition({
        x: hitX ? clamped.x - (next.x - clamped.x) * .87 : next.x,
        y: hitY ? clamped.y - (next.y - clamped.y) * bounceY : next.y,
      }, area)
      if (hitX || hitY) trail.value.push({ ...clamped, time: now, id: trailId++, opacity: 1 })
      if (now - sampledAt > 12) {
        trail.value.push({ ...position.value, time: now, id: trailId++, opacity: 1 })
        sampledAt = now
      }
    }
    trail.value = trail.value.filter(point => now - point.time < 500)
    trail.value.forEach(point => { point.opacity = 1 - (now - point.time) / 500 })
    if (Math.hypot(vx, vy) > .035 || trail.value.length) frame = requestAnimationFrame(animate)
  }

  frame = requestAnimationFrame(animate)
}

function endDrag(event) {
  if (!gesture || gesture.id !== event.pointerId) return
  const last = gesture
  gesture = null
  if (!dragging.value) return
  dragging.value = false
  suppressClick = true
  if (event.type === 'pointerup' && performance.now() - last.time < 120) fly(last.vx, last.vy)
}

function toggle(event) {
  if (event.detail && suppressClick) {
    suppressClick = false
    return
  }
  cancelAnimationFrame(frame)
  trail.value = []
  expanded.value = !expanded.value
  if (expanded.value) alignMenu()
}

function alignMenu() {
  const link = root.value.querySelector('.home-compass-link')
  const center = position.value.x === 0 && position.value.y === 0
    ? position.value
    : clampPosition(position.value, limits(link.offsetWidth * 1.08))
  menuOffset.value = { x: center.x - position.value.x, y: center.y - position.value.y }
}

function alignToIsland(artwork) {
  const arena = root.value.parentElement.getBoundingClientRect()
  const image = artwork.getBoundingClientRect()
  // The island SVG is contained inside the image element on wide screens.
  const scale = Math.min(image.width / 620, image.height / 385)
  if (scale <= 0) return
  anchor.value = {
    left: image.left - arena.left + (image.width - 620 * scale) / 2 + 435 * scale + 'px',
    top: image.top - arena.top + (image.height - 385 * scale) / 2 + 65 * scale + 'px',
    right: 'auto',
    bottom: 'auto',
  }
}

onMounted(() => {
  document.addEventListener('pointerdown', dismissOutside)
  const artwork = root.value.parentElement.querySelector('.island-art')
  if (artwork) alignToIsland(artwork)
  if (typeof ResizeObserver === 'undefined') return
  boundsObserver = new ResizeObserver(() => {
    cancelAnimationFrame(frame)
    trail.value = []
    if (artwork) alignToIsland(artwork)
    position.value = clampPosition(position.value, limits(trigger.value.offsetWidth / 2 + 2))
    if (expanded.value) alignMenu()
  })
  boundsObserver.observe(root.value.parentElement)
  if (artwork) boundsObserver.observe(artwork)
})
onUnmounted(() => {
  document.removeEventListener('pointerdown', dismissOutside)
  boundsObserver?.disconnect()
  cancelAnimationFrame(frame)
})
</script>

<template>
  <div ref="root" class="home-compass" :style="anchor" :data-open="expanded" @keydown.esc="dismissWithEscape">
    <svg class="home-compass-trail" aria-hidden="true">
      <defs>
        <linearGradient v-for="{ start, end } in trailSegments" :id="'compass-trail-' + end.id" :key="end.id" gradientUnits="userSpaceOnUse" :x1="start.x" :y1="start.y" :x2="end.x" :y2="end.y">
          <stop offset="0%" :stop-color="trailColor(start.opacity)" :stop-opacity="start.opacity"/>
          <stop offset="100%" :stop-color="trailColor(end.opacity)" :stop-opacity="end.opacity"/>
        </linearGradient>
      </defs>
      <g>
        <line v-for="{ start, end, width } in trailSegments" :key="end.id" :x1="start.x" :y1="start.y" :x2="end.x" :y2="end.y" :stroke="'url(#compass-trail-' + end.id + ')'" :stroke-width="width"/>
      </g>
    </svg>
    <div class="home-compass-moving" :style="{ transform: 'translate(' + position.x + 'px,' + position.y + 'px)' }">
    <button ref="trigger" type="button" class="home-compass-trigger" aria-label="여행 나침반 메뉴" :aria-expanded="expanded" aria-controls="home-compass-links" :data-dragging="dragging" @pointerdown="startDrag" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag" @lostpointercapture="endDrag" @click="toggle">
      <svg viewBox="0 0 100 100" aria-hidden="true">
        <circle cx="50" cy="50" r="41" fill="none" stroke="#6ba8df" stroke-opacity=".55"/>
        <circle cx="50" cy="50" r="33" fill="none" stroke="#9cbfe5" stroke-dasharray="2 4"/>
        <path d="M50 8v7m0 70v7M8 50h7m70 0h7" fill="none" stroke="#6ba8df" stroke-width="2"/>
        <g class="home-compass-needle">
          <path d="m19 50 31-9v18z" fill="#2673cb"/>
          <path d="m81 50-31-9v18z" fill="#fff" stroke="#7ba5d1"/>
          <circle cx="50" cy="50" r="4.5" fill="#eff7ff" stroke="#6ba8df" stroke-width="2"/>
        </g>
      </svg>
    </button>
    <nav id="home-compass-links" class="home-compass-links" aria-label="여행 바로가기" :inert="!expanded" :style="{ transform: 'translate(' + menuOffset.x + 'px,' + menuOffset.y + 'px)' }">
      <RouterLink v-for="link in links" :key="link.label" :to="link.to" class="home-compass-link" @click="expanded = false">
        <svg viewBox="0 0 150 150" aria-hidden="true"><polygon :points="link.points"/></svg>
        <span class="home-compass-label"><span aria-hidden="true">{{ link.icon }}</span>{{ link.label }}</span>
      </RouterLink>
    </nav>
    </div>
  </div>
</template>

<style scoped>
.home-compass {
  --blade-size: clamp(94px, 10.5vw, 119px);
  --blade-offset: clamp(52px, 6vw, 67px);
  position: absolute;
  right: clamp(126px, 13vw, 172px);
  bottom: 123px;
  z-index: 2;
}
.home-compass-moving { position: absolute; inset: 0; }
.home-compass-trail { position: absolute; width: 1px; height: 1px; overflow: visible; pointer-events: none; }
.home-compass-trail g { stroke-linecap: round; filter: drop-shadow(0 0 3px #45baff) drop-shadow(0 0 5px #76ceff); }
.home-compass-trigger,
.home-compass-link { position: absolute; display: grid; place-items: center; padding: 0; }
.home-compass-trigger {
  width: clamp(61px, 6vw, 76px);
  aspect-ratio: 1;
  transform: translate(-50%, -50%);
  z-index: 1;
  border: 2px solid #fff;
  border-radius: 50%;
  background: radial-gradient(circle at 32% 30%, #fff 28%, #edf6ff 85%);
  box-shadow: 0 5px 13px #325b8c4a, 0 0 14px #fff;
  cursor: grab;
  touch-action: none;
  user-select: none;
}
.home-compass-trigger svg { width: 100%; pointer-events: none; }
.home-compass-trigger[data-dragging=true] { cursor: grabbing; }
.home-compass-needle { transform: rotate(-38deg); transform-origin: 50px 50px; transition: transform 260ms ease; }
.home-compass[data-open="true"] .home-compass-needle { transform: rotate(48deg); }
.home-compass-trigger:hover, .home-compass-trigger[aria-expanded="true"] {
  border-color: #b4d8fb;
  box-shadow: 0 5px 15px #325b8c50, 0 0 16px #fff;
}
.home-compass-links { display: block; position: absolute; inset: 0; }
:global(.hero:has(.home-compass[data-open="true"])) { overflow: visible; }
.home-compass-link {
  --glow: #70abea;
  width: var(--blade-size);
  aspect-ratio: 1;
  transform: translate(-50%, -50%) scale(.25) rotate(-35deg);
  opacity: 0;
  pointer-events: none;
  transition: transform 280ms cubic-bezier(.2,.82,.3,1), opacity 170ms ease, filter 160ms ease;
  filter: drop-shadow(0 3px 5px #1239645c);
}
.home-compass-link:nth-child(even) { --glow: #9bb7ed; }
.home-compass-link:nth-child(1) { --x: calc(-1 * var(--blade-offset)); --y: calc(-1 * var(--blade-offset)); }
.home-compass-link:nth-child(2) { --x: var(--blade-offset); --y: calc(-1 * var(--blade-offset)); }
.home-compass-link:nth-child(3) { --x: calc(-1 * var(--blade-offset)); --y: var(--blade-offset); }
.home-compass-link:nth-child(4) { --x: var(--blade-offset); --y: var(--blade-offset); }
.home-compass[data-open="true"] .home-compass-link {
  opacity: 1;
  pointer-events: auto;
  transform: translate(calc(-50% + var(--x)), calc(-50% + var(--y)));
}
.home-compass-link:hover, .home-compass-link:focus-visible { filter: drop-shadow(0 0 8px var(--glow)); }
.home-compass-link svg { position: absolute; inset: 0; width: 100%; height: 100%; }
.home-compass-link polygon { fill: #f9fcff; stroke: var(--glow); stroke-width: 2.5; stroke-linejoin: round; }
.home-compass-label { position: relative; display: grid; justify-items: center; gap: 1px; width: 56px; text-align: center; font-size: 11px; font-weight: 750; line-height: 1.13; color: #18385d; word-break: keep-all; }
.home-compass-label > span { font-size: 15px; color: #255ead; }
.home-compass-link:nth-child(1) .home-compass-label { translate: 0 -10%; }
.home-compass-link:nth-child(2) .home-compass-label { translate: 20% 12%; }
.home-compass-link:nth-child(3) .home-compass-label { translate: 4% 32%; }
.home-compass-link:nth-child(4) .home-compass-label { translate: -10% -12%; }
@media (max-width: 790px) {
  .home-compass { right: 96px; }
}
@media (max-width: 690px) {
  .home-compass { right: 86px; bottom: 92px; --blade-size: 88px; --blade-offset: 47px; }
}
@media (prefers-reduced-motion: reduce) {
  .home-compass-link, .home-compass-needle { transition: none; }
}
</style>
