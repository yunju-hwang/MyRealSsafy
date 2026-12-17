<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import LandmarkPlanet from './LandmarkPlanet.vue'
import CollectionFigurine from './CollectionFigurine.vue'
import { collectionCatalog, REGION_LANDMARK_MAP, collectionSlot, collectionVisitPoints, landmarkLayoutKey } from './collectionGeography'
import { readLocal, writeLocal } from './planner/storage'
import { checkVisit, demoRewardsKey, landmarks as existingLandmarks, visitRadius, visitResultMessage, visitRewardsKey } from './visitDemo'
import './observatory.css'

defineProps({ fromCollection: Boolean })
const route = useRoute()
const demo = ref(route.query.demo === '1')
const earlierItems = [...existingLandmarks, ...collectionCatalog]
const landmarks = Object.entries(REGION_LANDMARK_MAP).map(([region, item]) => ({
  ...earlierItems.find(entry => entry.id === item.id), ...item, region,
  ...(collectionVisitPoints[item.id] && { visit: collectionVisitPoints[item.id] }),
}))
const legacyNames = new Map(earlierItems.map(item => [item.id, item.name]))
const matches = (name, item) => name === item.name || name === legacyNames.get(item.id)
const reservedSlots = new Set(landmarks.map(collectionSlot))

const demoLayoutKey = 'tripbit.observatory.demo-layout.v1'
const stored = readLocal(landmarkLayoutKey, {}) || {}
const initialDemo = readLocal(demoRewardsKey, [])
const demoOwned = ref(Array.isArray(initialDemo) ? initialDemo : [])
const realCells = ref(stored)
const demoCells = ref(readLocal(demoLayoutKey, {}) || {})
const cells = computed(() => demo.value ? demoCells.value : realCells.value)
const storedRewards = readLocal(visitRewardsKey, [])
const priorRewards = ref(new Set(Array.isArray(storedRewards) ? storedRewards : []))
const owned = computed(() => demo.value ? new Set(demoOwned.value) : priorRewards.value)
const inventory = computed(() => landmarks.filter(item => owned.value.has(item.id)))
const displayed = computed(() => new Set(inventory.value
  .filter(item => Object.values(cells.value).some(name => matches(name, item))).map(item => item.id)))

const selectedRegion = ref('')
const landmarkList = ref(null)
const notice = ref('')
const placementEffect = ref(null)
let spreadTick = 0
let spreadTimer = null

/* ==========================================================================
   3D Rotating Twin-Hemisphere Celestial Globe Mode vs Split Side-by-Side Mode
   ========================================================================== */
const viewMode = ref('disc')
const globeAngle = ref(0)
const isGlobeDragging = ref(false)
const globeCos = computed(() => Math.cos((globeAngle.value * Math.PI) / 180))
const isBackFace = computed(() => globeCos.value < 0)
const displayAngle = computed(() => Math.round(((globeAngle.value % 360) + 360) % 360))

const discRotorStyle = computed(() => (
  viewMode.value === 'disc'
    ? { transform: `rotateY(${globeAngle.value.toFixed(2)}deg)` }
    : {}
))
let globePointerId = null
let globeStartX = 0
let globeStartY = 0
let globeStartAngle = 0
let globeOriginFace = 0
let globeLastX = 0
let globeLastTime = 0
let globeAxisLocked = ''
let globeVelocity = 0
let globeRaf = 0
let inputRaf = 0
let pendingAngle = null
let wheelSettleTimer = null
let wheelOriginFace = null

function flushGlobeInput() {
  if (inputRaf) cancelAnimationFrame(inputRaf)
  inputRaf = 0
  if (pendingAngle === null) return
  globeAngle.value = pendingAngle
  pendingAngle = null
}

function queueGlobeAngle(angle) {
  pendingAngle = angle
  if (!inputRaf) inputRaf = requestAnimationFrame(flushGlobeInput)
}

function stopGlobeMotion() {
  flushGlobeInput()
  if (globeRaf) {
    cancelAnimationFrame(globeRaf)
    globeRaf = 0
  }
  if (wheelSettleTimer) {
    clearTimeout(wheelSettleTimer)
    wheelSettleTimer = null
  }
  globeVelocity = 0
}

function animateGlobeTo(targetAngle, duration = 360) {
  stopGlobeMotion()
  const from = globeAngle.value
  const delta = targetAngle - from
  if (Math.abs(delta) < 0.2) {
    globeAngle.value = targetAngle
    return
  }
  const start = performance.now()
  const step = now => {
    const t = Math.min(1, (now - start) / duration)
    const eased = 1 - (1 - t) ** 4
    globeAngle.value = from + delta * eased
    if (t < 1) globeRaf = requestAnimationFrame(step)
    else globeRaf = 0
  }
  globeRaf = requestAnimationFrame(step)
}

function lockToVisibleFace() {
  const nearest = Math.round(globeAngle.value / 180) * 180
  settleGlobeAt(nearest)
}

function settleGlobeAt(angle) {
  const distance = Math.abs(angle - globeAngle.value)
  animateGlobeTo(angle, 145 + Math.min(distance, 150) * 1.05)
}

function finishGlobeRelease() {
  flushGlobeInput()
  const turned = globeAngle.value - globeOriginFace
  const recentVelocity = performance.now() - globeLastTime < 85 ? globeVelocity : 0
  const speed = Math.abs(recentVelocity)
  if (Math.abs(turned) >= 28 || (Math.abs(turned) >= 12 && speed >= 0.55)) {
    const dir = turned !== 0 ? Math.sign(turned) : Math.sign(recentVelocity || 1)
    settleGlobeAt(globeOriginFace + dir * 180)
    return
  }
  settleGlobeAt(globeOriginFace)
}

function rotateToFace(face) {
  const wantBack = face === 'back'
  const targetMod = wantBack ? 180 : 0
  const currentMod = ((globeAngle.value % 360) + 360) % 360
  let diff = targetMod - currentMod
  if (diff > 180) diff -= 360
  if (diff < -180) diff += 360
  if (Math.abs(diff) < 1) return
  animateGlobeTo(globeAngle.value + diff, 170 + Math.abs(diff) * 1.15)
}

function onScrubAngle(e) {
  stopGlobeMotion()
  const baseTurns = Math.floor(globeAngle.value / 360) * 360
  globeAngle.value = baseTurns + Number(e.target.value)
}

function onScrubRelease() {
  // Softly settle onto Map (0°/360°) or List (180°) when released near a face
  const mod = ((globeAngle.value % 180) + 180) % 180
  if (mod <= 68 || mod >= 112) {
    lockToVisibleFace()
  }
}

function detachDiscWindowListeners() {
  window.removeEventListener('pointermove', onDiscPointerMove)
  window.removeEventListener('pointerup', onDiscPointerUp)
  window.removeEventListener('pointercancel', onDiscPointerUp)
}

function toggleSplitView() {
  stopGlobeMotion()
  detachDiscWindowListeners()
  viewMode.value = viewMode.value === 'split' ? 'disc' : 'split'
  isGlobeDragging.value = false
  globePointerId = null
}

function onDiscPointerDown(e) {
  if (viewMode.value !== 'disc' || e.button !== 0) return
  if (e.target.closest('.hub-view-controls, .hub-globe-scrubber, .hub-collection-buttons button, .hub-show-all')) return
  stopGlobeMotion()
  detachDiscWindowListeners()
  globePointerId = e.pointerId
  globeStartX = e.clientX
  globeStartY = e.clientY
  globeStartAngle = globeAngle.value
  globeOriginFace = Math.round(globeAngle.value / 180) * 180
  globeLastX = e.clientX
  globeLastTime = performance.now()
  globeAxisLocked = ''
  isGlobeDragging.value = false
  globeVelocity = 0
  window.addEventListener('pointermove', onDiscPointerMove)
  window.addEventListener('pointerup', onDiscPointerUp)
  window.addEventListener('pointercancel', onDiscPointerUp)
}

function onDiscPointerMove(e) {
  if (viewMode.value !== 'disc' || globePointerId !== e.pointerId) return
  const totalDx = e.clientX - globeStartX
  const totalDy = e.clientY - globeStartY
  if (!globeAxisLocked) {
    if (Math.hypot(totalDx, totalDy) < 7) return
    if (Math.abs(totalDx) >= Math.abs(totalDy) * 0.95) {
      globeAxisLocked = 'x'
      isGlobeDragging.value = true
      pointerDown = false
      isDragging.value = false
      globeLastX = e.clientX
      globeLastTime = performance.now()
    } else {
      globeAxisLocked = 'y'
      globePointerId = null
      detachDiscWindowListeners()
      return
    }
  }
  const now = performance.now()
  const dt = Math.max(8, now - globeLastTime)
  const stepDx = e.clientX - globeLastX
  globeLastX = e.clientX
  globeLastTime = now

  const stepDeg = stepDx * .42
  const minAngle = globeOriginFace - 180
  const maxAngle = globeOriginFace + 180
  const clamped = Math.max(minAngle, Math.min(maxAngle, globeStartAngle + totalDx * .42))
  queueGlobeAngle(clamped)
  const instantVel = (stepDeg / dt) * 16
  globeVelocity = globeVelocity * .6 + Math.max(-5, Math.min(5, instantVel)) * .4
}

function onDiscPointerUp(e) {
  if (globePointerId !== e.pointerId) return
  globePointerId = null
  detachDiscWindowListeners()
  if (!isGlobeDragging.value) {
    return
  }
  isGlobeDragging.value = false
  finishGlobeRelease()
  suppressClick = true
  setTimeout(() => { suppressClick = false }, 50)
}

function onDiscWheel(e) {
  if (viewMode.value !== 'disc' || e.ctrlKey) return
  const horiz = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : (e.shiftKey ? e.deltaY : 0)
  if (Math.abs(horiz) < 3) return
  e.preventDefault()

  if (wheelSettleTimer) clearTimeout(wheelSettleTimer)
  else {
    stopGlobeMotion()
    wheelOriginFace = Math.round(globeAngle.value / 180) * 180
  }

  const units = e.deltaMode === 1 ? 16 : e.deltaMode === 2 ? 320 : 1
  const minAngle = wheelOriginFace - 180
  const maxAngle = wheelOriginFace + 180
  const next = Math.max(minAngle, Math.min(maxAngle, (pendingAngle ?? globeAngle.value) - horiz * units * .24))
  queueGlobeAngle(next)
  wheelSettleTimer = setTimeout(() => {
    wheelSettleTimer = null
    flushGlobeInput()
    const turned = globeAngle.value - wheelOriginFace
    const origin = wheelOriginFace
    wheelOriginFace = null
    if (Math.abs(turned) >= 24) settleGlobeAt(origin + Math.sign(turned) * 180)
    else settleGlobeAt(origin)
  }, 75)
}
const mapPanel = ref(null)
const locatingId = ref('')
const visitResults = ref({})
let requestId = 0
let noticeTimer = null

const visible = computed(() => {
  const list = landmarks.filter(item => !selectedRegion.value || item.region === selectedRegion.value)
  return [...list].sort((a, b) => {
    const rank = item => (displayed.value.has(item.id) ? 0 : owned.value.has(item.id) ? 1 : 2)
    return rank(a) - rank(b)
  })
})

/* ==========================================================================
   Vertical Elliptical Orbital Drag Carousel State
   ========================================================================== */
const orbitPos = ref(0)
const isDragging = ref(false)
let pointerDown = false
let dragStartX = 0
let dragStartY = 0
let dragStartPos = 0
let lastPointerY = 0
let lastPointerTime = 0
let dragVelocity = 0
let suppressClick = false
let wheelAccum = 0

function normalizeIndex(val, len) {
  if (!len) return 0
  if (len >= 5) return ((val % len) + len) % len
  return Math.max(0, Math.min(len - 1, val))
}

const activeIndex = computed(() => {
  const len = visible.value.length
  if (!len) return 0
  return Math.round(normalizeIndex(orbitPos.value, len)) % len
})

const activeItem = computed(() => visible.value[activeIndex.value] || null)

watch(selectedRegion, () => {
  orbitPos.value = 0
})

watch(() => visible.value.length, len => {
  if (!len) orbitPos.value = 0
  else if (len < 5 && orbitPos.value > len - 1) orbitPos.value = len - 1
})

function shortestDelta(index) {
  const len = visible.value.length
  if (!len) return 0
  let d = index - orbitPos.value
  if (len >= 5) {
    d = ((d % len) + len) % len
    if (d > len / 2) d -= len
  }
  return d
}

function stepOrbit(delta) {
  const len = visible.value.length
  if (len <= 1) return
  const target = Math.round(orbitPos.value) + delta
  orbitPos.value = len >= 5 ? target : Math.max(0, Math.min(len - 1, target))
}

function focusIndex(index) {
  const len = visible.value.length
  if (!len) return
  const d = shortestDelta(index)
  orbitPos.value = orbitPos.value + d
}

function onOrbitPointerDown(e) {
  if (e.button !== 0 || e.target.closest('.orbit-demo-trigger, a')) return
  if (visible.value.length <= 1) return
  pointerDown = true
  isDragging.value = false
  suppressClick = false
  dragStartX = e.clientX
  dragStartY = e.clientY
  lastPointerY = e.clientY
  lastPointerTime = performance.now()
  dragStartPos = orbitPos.value
  dragVelocity = 0
}

function onOrbitPointerMove(e) {
  if (!pointerDown || isGlobeDragging.value) return
  const dx = e.clientX - dragStartX
  const dy = e.clientY - dragStartY
  if (!isDragging.value) {
    if (viewMode.value === 'disc' && Math.abs(dx) >= 6 && Math.abs(dx) >= Math.abs(dy) * 0.85) {
      pointerDown = false
      return
    }
    if (Math.abs(dy) <= 10 || (viewMode.value === 'disc' && Math.abs(dy) < Math.abs(dx) * 1.25)) return
    isDragging.value = true
    suppressClick = true
    e.currentTarget?.setPointerCapture?.(e.pointerId)
  }
  const now = performance.now()
  const dt = Math.max(8, now - lastPointerTime)
  dragVelocity = (lastPointerY - e.clientY) / dt
  lastPointerY = e.clientY
  lastPointerTime = now

  const len = visible.value.length
  const next = dragStartPos - dy / 82
  orbitPos.value = len >= 5 ? next : Math.max(-0.35, Math.min(len - 0.65, next))
}

function onOrbitPointerUp(e) {
  if (!pointerDown) return
  pointerDown = false
  if (!isDragging.value) return
  isDragging.value = false
  e.currentTarget?.releasePointerCapture?.(e.pointerId)
  const len = visible.value.length
  const momentum = Math.max(-2, Math.min(2, dragVelocity * 1.5))
  const snapped = Math.round(orbitPos.value + momentum)
  orbitPos.value = len >= 5 ? snapped : Math.max(0, Math.min(len - 1, snapped))
  if (suppressClick) {
    setTimeout(() => { suppressClick = false }, 40)
  }
}

function onOrbitWheel(e) {
  if (visible.value.length <= 1 || e.ctrlKey || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return
  e.preventDefault()
  wheelAccum += e.deltaY
  if (Math.abs(wheelAccum) >= 34) {
    stepOrbit(wheelAccum > 0 ? 1 : -1)
    wheelAccum = 0
  }
}

function onOrbitKeydown(e) {
  if (e.key === 'ArrowDown') { e.preventDefault(); stepOrbit(1) }
  else if (e.key === 'ArrowUp') { e.preventDefault(); stepOrbit(-1) }
}

// Clean vertical stack with subtle elliptical depth scaling matching reference
function cardOrbitStyle(index) {
  const d = shortestDelta(index)
  const abs = Math.abs(d)
  const theta = d * 0.42
  const y = Math.sin(theta)
  const x = (1 - Math.cos(theta)) * -10
  const scale = abs < 0.45 ? 1.09 : Math.max(0.91, 0.96 - (abs - 1) * 0.025)
  const opacity = abs > 2.35 ? 0 : abs < 0.45 ? 1 : Math.max(0.72, 0.94 - (abs - 1) * 0.14)
  const zIndex = 24 - Math.round(abs * 6)
  return {
    transform: `translate3d(${x.toFixed(1)}px, calc(var(--orbit-radius, 212px) * ${y.toFixed(4)}), 0) scale(${scale.toFixed(3)})`,
    opacity: opacity.toFixed(3),
    zIndex,
    pointerEvents: abs > 2.15 ? 'none' : 'auto',
  }
}

function showNotice(text) {
  notice.value = text
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => { notice.value = '' }, 3000)
}

watch(() => route.query.tab, () => { selectedRegion.value = '' })

function handleRegionClick(region) {
  if (suppressClick) return
  selectedRegion.value = region
  if (viewMode.value === 'disc') {
    rotateToFace('back')
  } else if (window.matchMedia?.('(max-width: 700px)').matches) {
    nextTick(() => landmarkList.value?.scrollIntoView({ block: 'nearest' }))
  }
}

async function showAllLandmarks() {
  selectedRegion.value = ''
  await nextTick()
  landmarkList.value?.focus({ preventScroll: true })
}

function persistPlacement(item, placing) {
  const next = { ...cells.value }
  for (const [slot, name] of Object.entries(next)) {
    if (matches(name, item)) delete next[slot]
  }
  if (placing) {
    const slot = collectionSlot(item)
    if (next[slot]) {
      const free = Array.from({ length: 100 }, (_, index) => index + 1)
        .find(index => !reservedSlots.has(index) && !next[index])
      if (!free) {
        showNotice('기존 배치를 보존할 빈 공간이 없어요.')
        return false
      }
      next[free] = next[slot]
    }
    next[slot] = item.name
  }
  const key = demo.value ? demoLayoutKey : landmarkLayoutKey
  if (!writeLocal(key, next)) {
    showNotice('배치를 브라우저에 저장할 수 없어요.')
    return false
  }
  if (demo.value) demoCells.value = next
  else realCells.value = next
  if (placing) {
    if (window.matchMedia?.('(max-width: 700px)').matches) {
      mapPanel.value?.scrollIntoView({ block: 'start', behavior: 'instant' })
    }
    placementEffect.value = { id: item.id, tick: ++spreadTick }
  }
  return true
}

function triggerCollectSpread(item) {
  if (spreadTimer) clearTimeout(spreadTimer)
  placementEffect.value = { id: item.id, tick: ++spreadTick }
  if (viewMode.value === 'disc' && isBackFace.value) {
    rotateToFace('front')
    spreadTimer = setTimeout(() => {
      placementEffect.value = { id: item.id, tick: ++spreadTick }
    }, 230)
  }
}

function toggleDisplay(item, index) {
  if (suppressClick) return
  if (!owned.value.has(item.id)) return
  const placing = !displayed.value.has(item.id)
  if (persistPlacement(item, placing)) {
    showNotice(placing ? item.label + ' 지도에 표시됨' : item.label + ' 지도에서 숨김')
    if (typeof index === 'number') {
      const nextIdx = visible.value.findIndex(entry => entry.id === item.id)
      if (nextIdx >= 0) focusIndex(nextIdx)
    }
  }
}

function unlockDemo(item) {
  if (!demo.value || owned.value.has(item.id)) return
  const updated = [...demoOwned.value, item.id]
  if (!writeLocal(demoRewardsKey, updated)) {
    showNotice('시연 수집을 브라우저에 저장할 수 없어요.')
    return
  }
  demoOwned.value = updated
  if (persistPlacement(item, true)) {
    triggerCollectSpread(item)
    showNotice(item.label + ' 탐험 기록 완료')
    const nextIdx = visible.value.findIndex(entry => entry.id === item.id)
    if (nextIdx >= 0) orbitPos.value = nextIdx
  }
}

function locate(item) {
  if (demo.value) return
  const target = item.visit
  if (!target || locatingId.value) return
  if (!navigator.geolocation) {
    visitResults.value = { ...visitResults.value, [item.id]: { state: 'unavailable' } }
    return
  }
  const token = ++requestId
  locatingId.value = item.id
  navigator.geolocation.getCurrentPosition(position => {
    if (token !== requestId) return
    locatingId.value = ''
    const result = checkVisit(position.coords, target)
    visitResults.value = { ...visitResults.value, [item.id]: result }
    if (result.state !== 'within-range' || owned.value.has(item.id)) return
    if (!writeLocal(visitRewardsKey, [...priorRewards.value, item.id])) {
      showNotice('방문은 확인했지만 수집 기록을 저장할 수 없어요. 다시 시도해 주세요.')
      return
    }
    priorRewards.value.add(item.id)
    if (persistPlacement(item, true)) triggerCollectSpread(item)
    const unlockedIndex = visible.value.findIndex(entry => entry.id === item.id)
    if (unlockedIndex >= 0) focusIndex(unlockedIndex)
    showNotice(item.name + ' 수집 완료 · 지도에 색칠됐어요.')
  }, error => {
    if (token !== requestId) return
    locatingId.value = ''
    visitResults.value = { ...visitResults.value, [item.id]: { state: error.code === 1 ? 'denied' : 'unavailable' } }
  }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
}

function openVisit(index) {
  if (suppressClick) return
  focusIndex(index)
}

function switchVisitMode() {
  const selectedId = activeItem.value?.id
  requestId++
  locatingId.value = ''
  visitResults.value = {}
  demo.value = !demo.value
  const index = visible.value.findIndex(item => item.id === selectedId)
  if (index >= 0) focusIndex(index)
  showNotice(demo.value ? '체험 모드 · 실제 방문 기록과 별도로 저장돼요.' : '실제 방문 수집으로 돌아왔어요.')
}

onMounted(() => {
  try {
    const pendingId = sessionStorage.getItem('tripbit.pendingSpread')
    if (pendingId && displayed.value.has(pendingId)) {
      sessionStorage.removeItem('tripbit.pendingSpread')
      spreadTimer = setTimeout(() => {
        placementEffect.value = { id: pendingId, tick: ++spreadTick }
      }, 160)
    }
  } catch {}
})

onBeforeUnmount(() => {
  requestId++
  stopGlobeMotion()
  detachDiscWindowListeners()
  if (noticeTimer) clearTimeout(noticeTimer)
  if (spreadTimer) clearTimeout(spreadTimer)
})
</script>

<template>
  <div class="landmark-hub" :class="viewMode === 'disc' ? 'is-disc-mode' : 'is-split-mode'">
    <svg class="hub-nebula" viewBox="0 0 1200 760" preserveAspectRatio="xMidYMid slice" aria-hidden="true" focusable="false">
      <defs>
        <filter id="hub-paper-grain" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB">
          <feTurbulence type="fractalNoise" baseFrequency=".58" numOctaves="3" seed="12" result="grain"/>
          <feColorMatrix in="grain" type="saturate" values="0" result="fibers"/>
          <feComponentTransfer in="fibers" result="soft-fibers">
            <feFuncA type="linear" slope=".24"/>
          </feComponentTransfer>
          <feComposite in="soft-fibers" in2="SourceAlpha" operator="in" result="surface"/>
          <feBlend in="SourceGraphic" in2="surface" mode="soft-light" result="textured"/>
          <feComposite in="textured" in2="SourceAlpha" operator="in"/>
        </filter>
        <path id="hub-nebula-path" d="M-140 745C130 675 253 595 421 473S743 393 887 270 1100 120 1335 79"/>
        <linearGradient id="hub-nebula-color" gradientUnits="userSpaceOnUse" x1="0" y1="680" x2="1200" y2="100">
          <stop stop-color="#d4e7ff"/>
          <stop offset=".42" stop-color="#e8f2ff"/>
          <stop offset=".75" stop-color="#dcebff"/>
          <stop offset="1" stop-color="#eef6ff"/>
        </linearGradient>
        <filter id="hub-nebula-soft" filterUnits="userSpaceOnUse" x="-200" y="-220" width="1600" height="1200">
          <feGaussianBlur stdDeviation="45"/>
        </filter>
      </defs>
      <use href="#hub-nebula-path" fill="none" stroke="url(#hub-nebula-color)" stroke-width="190" opacity=".55" filter="url(#hub-nebula-soft)"/>
    </svg>

    <!-- View Mode Controls: 3D Hemisphere Rotation Shortcuts + Simultaneously Split View Toggle -->
    <div class="hub-view-controls" role="toolbar" aria-label="랜드마크 보기 모드">
      <RouterLink v-if="fromCollection" class="hub-view-btn hub-collection-return" to="/collection">← 진열장</RouterLink>
      <div v-if="viewMode === 'disc'" class="hub-face-pills" role="group" aria-label="반구 앞뒷면 회전">
        <button
          type="button"
          class="hub-view-btn"
          :aria-pressed="!isBackFace"
          @click="rotateToFace('front')"
        >앞면 · 지도</button>
        <button
          type="button"
          class="hub-view-btn"
          :aria-pressed="isBackFace"
          @click="rotateToFace('back')"
        >뒷면 · 목록</button>
      </div>
      <button
        type="button"
        class="hub-view-btn is-split-toggle"
        :aria-pressed="viewMode === 'split'"
        @click="toggleSplitView"
      >
        <svg viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <rect x="2" y="3" width="14" height="12" rx="2.5"/>
          <path d="M9 3v12"/>
        </svg>
        {{ viewMode === 'split' ? '3D 반구로 보기' : '동시에 보기' }}
      </button>
    </div>

    <p v-if="notice" class="hub-toast" role="status">
      <span class="hub-toast-dot" aria-hidden="true"></span>
      {{ notice }}
    </p>

    <!-- 3D Rotating Twin-Hemisphere Globe Stage (or Full-Height 2-Column Split when viewMode === 'split') -->
    <div
      class="hub-stage-shell"
      :class="{ 'is-flipping': isGlobeDragging }"
      @pointerdown="onDiscPointerDown"
      @wheel="onDiscWheel"
    >
      <div v-if="viewMode === 'disc'" class="hub-sphere-orb" aria-hidden="true"></div>

      <div
        class="hub-main-grid"
        :class="{
          'is-disc-rotor': viewMode === 'disc',
          'is-flipping': isGlobeDragging,
          'is-back-face': isBackFace,
        }"
        :style="discRotorStyle"
      >
        <!-- 3D Rotating Spherical Latitude/Longitude Meridian Rings (Visible in 3D Hemisphere Mode) -->
        <span class="hub-meridian is-m-0" aria-hidden="true"></span>
        <span class="hub-meridian is-m-45" aria-hidden="true"></span>
        <span class="hub-meridian is-m-90" aria-hidden="true"></span>
        <span class="hub-meridian is-m-135" aria-hidden="true"></span>
        <span class="hub-meridian is-equator" aria-hidden="true"></span>

        <!-- Front Hemisphere (or Left Column in Split Mode): 2.5D Korea Map -->
        <section
          ref="mapPanel"
          class="hub-map-card"
          :class="{ 'is-inactive-face': viewMode === 'disc' && isBackFace }"
          aria-label="내 랜드마크 지도"
        >
          <LandmarkPlanet
            :owned="owned"
            :displayed="displayed"
            :placement-effect="placementEffect"
            :selected-region="selectedRegion"
            :focused-region="activeItem?.region"
            @region="handleRegionClick"
          />
        </section>

        <!-- Back Hemisphere (or Right Column in Split Mode): 나의 탐험 기록 Vertical Orbital Collection Panel -->
        <aside
          class="hub-side-card"
          :class="{ 'is-inactive-face': viewMode === 'disc' && !isBackFace }"
          aria-label="나의 탐험 기록"
        >
          <!-- Draggable Vertical Elliptical Stack -->
          <div
            ref="landmarkList"
            class="orbit-carousel-stage"
            :class="{ 'is-dragging': isDragging }"
            tabindex="0"
            role="region"
            aria-label="나의 탐험 기록 타원형 컬렉션"
            @pointerdown="onOrbitPointerDown"
            @pointermove="onOrbitPointerMove"
            @pointerup="onOrbitPointerUp"
            @pointercancel="onOrbitPointerUp"
            @wheel="onOrbitWheel"
            @keydown="onOrbitKeydown"
          >

          <div v-if="visible.length" class="orbit-track">
            <template v-for="(item, index) in visible" :key="item.id">
              <!-- Verified / Collected Region Card -->
              <button
                v-if="owned.has(item.id)"
                type="button"
                class="orbit-card hub-vitrine-card"
                :class="{
                  'is-center': index === activeIndex,
                  'is-placed': displayed.has(item.id),
                }"
                :style="cardOrbitStyle(index)"
                :aria-pressed="displayed.has(item.id)"
                :aria-label="`${item.label} (${item.name})`"
                @click="toggleDisplay(item, index)"
              >
                <span class="orbit-card-fig">
                  <CollectionFigurine :id="item.id" class="orbit-fig-media"/>
                </span>
                <span class="orbit-card-body">
                  <strong class="orbit-card-region">{{ item.label }}</strong>
                  <span class="site-sr-only">{{ item.name }}</span>
                </span>
                <span
                  class="orbit-status-icon is-verified"
                  :class="{ 'is-displayed': displayed.has(item.id) }"
                  aria-hidden="true"
                >
                  <svg viewBox="0 0 16 16">
                    <path d="M3.6 8.3 6.7 11.4 12.6 4.8" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"/>
                  </svg>
                </span>
              </button>

              <!-- Unvisited / Locked Region Card -->
              <button
                v-else
                type="button"
                class="orbit-card hub-locked-card"
                :class="{ 'is-center': index === activeIndex }"
                :style="cardOrbitStyle(index)"
                @click="openVisit(index)"
              >
                <span class="orbit-card-fig is-locked">
                  <CollectionFigurine :id="item.id" class="orbit-fig-media is-dim"/>
                </span>
                <span class="orbit-card-body">
                  <strong class="orbit-card-region">{{ item.label }}</strong>
                  <small>{{ item.name }}</small>
                </span>
                <span class="orbit-card-status">
                  <span class="orbit-status-icon is-locked" aria-hidden="true">
                    <svg viewBox="0 0 16 16">
                      <rect x="3.2" y="7" width="9.6" height="6.8" rx="1.8" fill="currentColor" opacity="0.88"/>
                      <path d="M5.4 7V5.2a2.6 2.6 0 0 1 5.2 0V7" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round"/>
                    </svg>
                  </span>
                </span>
              </button>
            </template>
          </div>
          <p v-else class="hub-side-empty">선택한 구역의 기록이 없어요.</p>
        </div>

        <div v-if="activeItem && (demo || !owned.has(activeItem.id))" class="hub-collection-actions">
          <small v-if="visitResults[activeItem.id]" role="status">{{ visitResultMessage(visitResults[activeItem.id]) }}</small>
          <small v-else-if="demo">체험 수집은 실제 방문 기록과 별도로 저장돼요.</small>
          <small v-else-if="activeItem.visit">기준 지점 반경 {{ visitRadius }}m에서 인증할 수 있어요.</small>
          <small v-else>이 랜드마크의 방문 인증 지점을 준비 중이에요.</small>
          <div class="hub-collection-buttons">
            <button type="button" class="hub-region-badge" :aria-pressed="demo" @click="switchVisitMode">{{ demo ? '체험 모드 종료' : '체험 모드' }}</button>
            <button v-if="demo && !owned.has(activeItem.id)" class="hub-btn-primary is-demo" type="button" @click="unlockDemo(activeItem)">체험 수집</button>
            <button v-else-if="!demo && activeItem.visit" class="hub-btn-primary" type="button"
              :aria-label="activeItem.name + ' 위치 인증'" :disabled="Boolean(locatingId)" @click="locate(activeItem)">
              {{ locatingId === activeItem.id ? '확인 중…' : '현재 위치로 인증' }}
            </button>
          </div>
        </div>
        <button v-if="selectedRegion" type="button" class="hub-show-all" @click="showAllLandmarks">
          <span aria-hidden="true">•••</span> 전체 목록 보기
        </button>
      </aside>
      </div>

      <div v-if="viewMode === 'disc'" class="hub-sphere-glass-cap" aria-hidden="true"></div>
    </div>

    <div v-if="viewMode === 'disc'" class="hub-globe-scrubber">
      <span class="hub-scrub-label">지도</span>
      <input
        type="range"
        min="0"
        max="360"
        step="1"
        :value="displayAngle"
        aria-label="3D 반구 360도 회전 각도"
        @input="onScrubAngle"
        @change="onScrubRelease"
      >
      <span class="hub-scrub-label">360°</span>
      <span class="hub-scrub-deg">{{ displayAngle }}°</span>
    </div>
  </div>
</template>
