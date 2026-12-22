<script setup>
import { computed, getCurrentInstance, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { getActivePinia } from 'pinia'
import { useRoute } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import LandmarkPlanet from './LandmarkPlanet.vue'
import CollectionFigurine from './CollectionFigurine.vue'
import { collectionCatalog, REGION_LANDMARK_MAP, collectionSlot, collectionVisitPoints, landmarkLayoutKey } from './collectionGeography'
import { readLocal, writeLocal } from './planner/storage'
import { fetchServerInventory, resolveLandmarkId, verifyRegionArrival } from './regionArrival'
import { useAuth } from './stores/auth'
import { checkVisit, demoRewardsKey, landmarks as existingLandmarks, visitRadius, visitResultMessage, visitRewardsKey } from './visitDemo'

defineProps({ fromCollection: Boolean })
const route = useRoute()
const router = getCurrentInstance()?.appContext.config.globalProperties.$router ?? null
const auth = getActivePinia() ? useAuth() : null
const demo = ref(route.query.demo === '1')

const earlierItems = [...existingLandmarks, ...collectionCatalog]
const landmarks = Object.entries(REGION_LANDMARK_MAP).map(([region, item]) => ({
  ...earlierItems.find(entry => entry.id === item.id),
  ...item,
  region,
  ...(collectionVisitPoints[item.id] && { visit: collectionVisitPoints[item.id] }),
}))
const legacyNames = new Map(earlierItems.map(item => [item.id, item.name]))
const matches = (name, item) => name === item.name || name === legacyNames.get(item.id)
const reservedSlots = new Set(landmarks.map(collectionSlot))
const regionGroups = ['전체', '수도권', '강원·충청', '전라·제주', '경상·독도']

const demoLayoutKey = 'tripbit.observatory.demo-layout.v1'
const stored = readLocal(landmarkLayoutKey, {}) || {}
const initialDemo = readLocal(demoRewardsKey, [])
const demoOwned = ref(Array.isArray(initialDemo) ? initialDemo : [])
const realCells = ref(stored)
const demoCells = ref(readLocal(demoLayoutKey, {}) || {})
const cells = computed(() => demo.value ? demoCells.value : realCells.value)
const storedRewards = readLocal(visitRewardsKey, [])
const priorRewards = ref(new Set(Array.isArray(storedRewards) ? storedRewards : []))
const serverInventory = ref([])
const serverOwned = ref(new Set())
const owned = computed(() => demo.value ? new Set(demoOwned.value) : (auth?.member ? serverOwned.value : priorRewards.value))
const inventory = computed(() => landmarks.filter(item => owned.value.has(item.id)))
const displayed = computed(() => new Set(inventory.value
  .filter(item => Object.values(cells.value).some(name => matches(name, item))).map(item => item.id)))

const selectedRegion = ref('')
const selectedGroup = ref('전체')
const activeId = ref('')
const landmarkList = ref(null)
const mapPanel = ref(null)
const sphereStage = ref(null)
const notice = ref('')
const placementEffect = ref(null)
const locatingId = ref('')
const visitResults = ref({})

/* 3D Dimensional Sphere Swipe vs Simultaneous Split View */
const splitView = ref(false)
const sphereFace = ref('map') // 'map' (0deg front) | 'list' (180deg back)
const sphereAngle = ref(0) // snaps cleanly to multiples of 180deg (front/back locked straight)
const dragDeg = ref(0)
const isSwiping = ref(false)
const isRotating = ref(false)
let rotateEndTimer = null
let swipeStartX = 0
let swipeStartY = 0
let swipeStartTime = 0
let swipeAxis = ''
let activePointerId = null
let suppressNextClick = false
let wheelLockUntil = 0
let wheelAccum = 0
let wheelResetTimer = null

const currentAngle = computed(() => sphereAngle.value + dragDeg.value)

const rotorStyle = computed(() => {
  if (splitView.value) return undefined
  return {
    transform: `rotateY(${currentAngle.value}deg)`,
  }
})

function triggerRotateWindow() {
  isRotating.value = true
  clearTimeout(rotateEndTimer)
  rotateEndTimer = setTimeout(() => { isRotating.value = false }, 700)
}

function setSphereFace(face) {
  if (splitView.value) return
  if (sphereFace.value === face) return
  triggerRotateWindow()
  sphereFace.value = face
  // Snap smoothly to nearest front (0 mod 360) or back (180 mod 360)
  sphereAngle.value = face === 'map'
    ? Math.round(sphereAngle.value / 360) * 360
    : Math.round((sphereAngle.value - 180) / 360) * 360 + 180
}

function flipSphere(direction = 1) {
  if (splitView.value) return
  triggerRotateWindow()
  sphereAngle.value += direction * 180
  sphereFace.value = Math.abs(Math.round(sphereAngle.value / 180)) % 2 === 0 ? 'map' : 'list'
}

function toggleSplitView() {
  splitView.value = !splitView.value
  dragDeg.value = 0
  isSwiping.value = false
}

function onSpherePointerDown(event) {
  if (splitView.value) return
  if (event.pointerType === 'mouse' && event.button !== 0) return
  if (event.target.closest('input, select, textarea')) return
  activePointerId = event.pointerId
  swipeStartX = event.clientX
  swipeStartY = event.clientY
  swipeStartTime = Date.now()
  swipeAxis = ''
  dragDeg.value = 0
  suppressNextClick = false
  window.addEventListener('pointermove', onSpherePointerMove)
  window.addEventListener('pointerup', onSpherePointerUp)
  window.addEventListener('pointercancel', onSpherePointerUp)
}

function onSpherePointerMove(event) {
  if (event.pointerId !== activePointerId) return
  const dx = event.clientX - swipeStartX
  const dy = event.clientY - swipeStartY
  if (!swipeAxis) {
    if (Math.abs(dx) < 10 && Math.abs(dy) < 10) return
    if (Math.abs(dx) > Math.abs(dy) * 1.15) {
      swipeAxis = 'x'
      isSwiping.value = true
      suppressNextClick = true
    } else {
      // Preserve vertical scrolling inside the back-face landmark list
      swipeAxis = 'y'
      cleanupSwipeListeners()
      return
    }
  }
  if (swipeAxis === 'x') {
    const diameter = Math.min(sphereStage.value?.clientWidth || 540, 560)
    const rawDeg = (dx / Math.max(240, diameter * 0.78)) * 180
    dragDeg.value = Math.max(-180, Math.min(180, rawDeg))
  }
}

function onSpherePointerUp(event) {
  if (event.pointerId !== activePointerId) return
  const elapsed = Math.max(1, Date.now() - swipeStartTime)
  const dx = event.clientX - swipeStartX
  const velocity = Math.abs(dx) / elapsed

  if (swipeAxis === 'x') {
    if (Math.abs(dragDeg.value) >= 30 || (Math.abs(dx) >= 26 && velocity >= 0.28)) {
      const dir = dragDeg.value >= 0 ? 1 : -1
      flipSphere(dir)
    }
    setTimeout(() => { suppressNextClick = false }, 40)
  }
  dragDeg.value = 0
  isSwiping.value = false
  swipeAxis = ''
  activePointerId = null
  cleanupSwipeListeners()
}

function onSphereClickCapture(event) {
  if (suppressNextClick) {
    event.stopPropagation()
    event.preventDefault()
    suppressNextClick = false
  }
}

function onSphereWheel(event) {
  if (splitView.value) return
  const absX = Math.abs(event.deltaX)
  const absY = Math.abs(event.deltaY)
  if (absX < 2 && absY < 2) return

  // On the back face (landmark list), allow vertical scrolling inside the list when it can still scroll
  if (sphereFace.value === 'list' && absY >= absX) {
    const listEl = landmarkList.value
    if (listEl && listEl.contains(event.target)) {
      const canScrollUp = listEl.scrollTop > 1
      const canScrollDown = listEl.scrollTop + listEl.clientHeight < listEl.scrollHeight - 1
      if ((event.deltaY < 0 && canScrollUp) || (event.deltaY > 0 && canScrollDown)) {
        wheelAccum = 0
        return
      }
    }
  }

  event.preventDefault()
  const now = Date.now()
  if (now < wheelLockUntil) return

  const dominantDelta = absX > absY ? event.deltaX : event.deltaY
  wheelAccum += dominantDelta
  clearTimeout(wheelResetTimer)
  wheelResetTimer = setTimeout(() => { wheelAccum = 0 }, 220)

  const threshold = sphereFace.value === 'list' && absY >= absX ? 90 : 35
  if (Math.abs(wheelAccum) >= threshold) {
    const dir = wheelAccum > 0 ? 1 : -1
    wheelAccum = 0
    wheelLockUntil = now + 560
    flipSphere(dir)
  }
}

function cleanupSwipeListeners() {
  window.removeEventListener('pointermove', onSpherePointerMove)
  window.removeEventListener('pointerup', onSpherePointerUp)
  window.removeEventListener('pointercancel', onSpherePointerUp)
}

let spreadTick = 0
let spreadTimer = null
let requestId = 0
let inventoryRequestId = 0
let noticeTimer = null

async function refreshServerInventory() {
  if (!auth?.member) {
    serverInventory.value = []
    serverOwned.value = new Set()
    return
  }
  const token = ++inventoryRequestId
  try {
    const { items, landmarkIds } = await fetchServerInventory(auth)
    if (token !== inventoryRequestId) return
    serverInventory.value = items
    serverOwned.value = landmarkIds
  } catch {
    if (token !== inventoryRequestId) return
  }
}

watch(() => auth?.member?.memberId, memberId => {
  if (memberId != null) {
    refreshServerInventory()
  } else {
    inventoryRequestId++
    serverInventory.value = []
    serverOwned.value = new Set()
  }
}, { immediate: true })

const visible = computed(() => {
  const list = landmarks.filter(item => {
    if (selectedRegion.value) return item.region === selectedRegion.value
    if (selectedGroup.value !== '전체') return item.group === selectedGroup.value
    return true
  })
  return [...list].sort((a, b) => {
    const rank = item => (displayed.value.has(item.id) ? 0 : owned.value.has(item.id) ? 1 : 2)
    return rank(a) - rank(b)
  })
})

const activeItem = computed(() => {
  if (!visible.value.length) return null
  return visible.value.find(item => item.id === activeId.value) ?? visible.value[0]
})

watch(() => route.query.tab, () => {
  selectedRegion.value = ''
  selectedGroup.value = '전체'
})

function showNotice(text) {
  notice.value = text
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => { notice.value = '' }, 3200)
}

function selectGroup(group) {
  selectedGroup.value = group
  selectedRegion.value = ''
  activeId.value = visible.value[0]?.id ?? ''
}

function handleRegionClick(region) {
  selectedRegion.value = region
  const item = landmarks.find(entry => entry.region === region)
  if (item) activeId.value = item.id
  if (splitView.value && window.matchMedia?.('(max-width: 820px)').matches) {
    nextTick(() => landmarkList.value?.scrollIntoView?.({ block: 'nearest' }))
  }
}

async function showAllLandmarks() {
  selectedRegion.value = ''
  selectedGroup.value = '전체'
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
    if (splitView.value && window.matchMedia?.('(max-width: 820px)').matches) {
      mapPanel.value?.scrollIntoView?.({ block: 'start', behavior: 'instant' })
    }
    placementEffect.value = { id: item.id, tick: ++spreadTick }
  }
  return true
}

function triggerCollectSpread(item) {
  if (spreadTimer) clearTimeout(spreadTimer)
  placementEffect.value = { id: item.id, tick: ++spreadTick }
}

function toggleDisplay(item) {
  activeId.value = item.id
  if (!owned.value.has(item.id)) return
  const placing = !displayed.value.has(item.id)
  if (persistPlacement(item, placing)) {
    showNotice(placing ? item.label + ' 지도에 표시됨' : item.label + ' 지도에서 숨김')
  }
}

function selectLocked(item) {
  activeId.value = item.id
}

function unlockDemo(item) {
  if (!demo.value || owned.value.has(item.id)) return
  const updated = [...demoOwned.value, item.id]
  if (!writeLocal(demoRewardsKey, updated)) {
    showNotice('시연 수집을 브라우저에 저장할 수 없어요.')
    return
  }
  demoOwned.value = updated
  activeId.value = item.id
  if (persistPlacement(item, true)) {
    triggerCollectSpread(item)
    showNotice(item.label + ' 탐험 기록 완료')
  }
}

function visitFeedback(result) {
  if (!result) return ''
  if (result.message) return result.message
  return visitResultMessage(result)
}

function locate(item) {
  if (demo.value) return
  if (locatingId.value) return
  if (!auth?.member && import.meta.env.MODE !== 'test') {
    const message = '로그인 후 지역 도착 인증을 이용할 수 있어요.'
    visitResults.value = { ...visitResults.value, [item.id]: { state: 'error', message } }
    showNotice(message)
    router?.push?.({ path: '/login', query: { next: route?.fullPath || '/collection?view=map' } })
    return
  }
  const target = item.visit
  if (!auth?.member && !target) return
  if (!navigator.geolocation) {
    visitResults.value = { ...visitResults.value, [item.id]: { state: 'unavailable' } }
    return
  }
  const token = ++requestId
  locatingId.value = item.id
  navigator.geolocation.getCurrentPosition(async position => {
    if (token !== requestId) return
    if (!auth?.member) {
      locatingId.value = ''
      const result = checkVisit(position.coords, target)
      visitResults.value = { ...visitResults.value, [item.id]: result }
      if (result.state !== 'within-range' || owned.value.has(item.id)) return
      if (!writeLocal(visitRewardsKey, [...priorRewards.value, item.id])) {
        showNotice('방문은 확인했지만 수집 기록을 저장할 수 없어요. 다시 시도해 주세요.')
        return
      }
      priorRewards.value.add(item.id)
      activeId.value = item.id
      if (persistPlacement(item, true)) triggerCollectSpread(item)
      showNotice(item.name + ' 수집 완료 · 지도에 배치됐어요.')
      return
    }
    try {
      const result = await verifyRegionArrival(auth, position)
      if (token !== requestId) return
      const reward = result?.reward
      const rewardName = reward?.name || item.name
      const grantedLandmarkId = resolveLandmarkId(reward)
      const grantedLandmark = landmarks.find(entry => entry.id === grantedLandmarkId) || null
      if (result?.rewardGranted) {
        await refreshServerInventory()
        if (token !== requestId) return
        const message = reward?.regionName
          ? `${reward.regionName} 도착 인증 완료 · '${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
          : `'${rewardName}' 랜드마크를 인벤토리에 지급했어요.`
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'granted', message } }
        if (grantedLandmark) {
          activeId.value = grantedLandmark.id
          if (persistPlacement(grantedLandmark, true)) triggerCollectSpread(grantedLandmark)
        }
        showNotice(message)
      } else {
        const message = `이미 받은 지역 랜드마크(${rewardName})예요.`
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'duplicate', message } }
        showNotice(message)
      }
    } catch (failure) {
      if (token === requestId) {
        const message = failure?.message || '지역 도착 인증에 실패했어요. 다시 시도해 주세요.'
        visitResults.value = { ...visitResults.value, [item.id]: { state: 'error', message } }
        showNotice(message)
      }
    } finally {
      if (token === requestId) locatingId.value = ''
    }
  }, error => {
    if (token !== requestId) return
    locatingId.value = ''
    visitResults.value = { ...visitResults.value, [item.id]: { state: error.code === 1 ? 'denied' : 'unavailable' } }
  }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
}

function switchVisitMode() {
  const currentId = activeItem.value?.id
  requestId++
  locatingId.value = ''
  visitResults.value = {}
  demo.value = !demo.value
  if (currentId) activeId.value = currentId
  showNotice(demo.value ? '체험 모드 · 실제 방문 기록과 별도로 저장돼요.' : '실제 방문 수집으로 돌아왔어요.')
}

onMounted(() => {
  try {
    const pendingId = sessionStorage.getItem('tripbit.pendingSpread')
    if (pendingId && displayed.value.has(pendingId)) {
      sessionStorage.removeItem('tripbit.pendingSpread')
      activeId.value = pendingId
      spreadTimer = setTimeout(() => {
        placementEffect.value = { id: pendingId, tick: ++spreadTick }
      }, 160)
    }
  } catch {}
})

onBeforeUnmount(() => {
  requestId++
  cleanupSwipeListeners()
  clearTimeout(wheelResetTimer)
  clearTimeout(rotateEndTimer)
  if (noticeTimer) clearTimeout(noticeTimer)
  if (spreadTimer) clearTimeout(spreadTimer)
})
</script>

<template>
  <div class="os-app landmark-hub">
    <!-- Top App Toolbar -->
    <div class="os-toolbar" role="toolbar" aria-label="여행 지도 도구">
      <RouterLink
        v-if="fromCollection"
        class="os-btn os-btn--sm hub-collection-return"
        to="/collection"
      >
        <OsIcon name="back" :size="14" />
        보관함
      </RouterLink>

      <div class="group-filters" role="group" aria-label="권역 필터">
        <button
          v-for="group in regionGroups"
          :key="group"
          type="button"
          class="os-chip group-chip"
          :aria-pressed="!selectedRegion && selectedGroup === group"
          @click="selectGroup(group)"
        >{{ group }}</button>
      </div>

      <button
        v-if="selectedRegion"
        type="button"
        class="os-btn os-btn--sm"
        @click="showAllLandmarks"
      >
        <OsIcon name="close" :size="12" />
        {{ selectedRegion }} 필터 해제
      </button>

      <span class="os-toolbar__spacer"></span>

      <!-- 3D Sphere Front / Back Quick Controls -->
      <div v-if="!splitView" class="sphere-face-switch" role="group" aria-label="구체 앞뒤 전환">
        <button
          type="button"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': sphereFace === 'map' }"
          :aria-pressed="sphereFace === 'map'"
          @click="setSphereFace('map')"
        >
          <OsIcon name="map" :size="13" />
          <span>앞면 · 지도</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': sphereFace === 'list' }"
          :aria-pressed="sphereFace === 'list'"
          @click="setSphereFace('list')"
        >
          <OsIcon name="list" :size="13" />
          <span>뒷면 · 랜드마크</span>
        </button>
      </div>

      <!-- Simultaneous View Toggle Button -->
      <button
        type="button"
        class="os-btn os-btn--sm hub-split-toggle"
        :class="{ 'os-btn--lime': splitView, 'os-btn--primary': !splitView }"
        :aria-pressed="splitView"
        @click="toggleSplitView"
      >
        <OsIcon name="grid" :size="13" />
        <span>{{ splitView ? '구체로 보기' : '동시에 보기' }}</span>
      </button>

      <button
        type="button"
        class="os-btn os-btn--sm hub-region-badge"
        :class="{ 'is-demo-active': demo }"
        :aria-pressed="demo"
        @click="switchVisitMode"
      >
        <OsIcon name="sparkle" :size="14" />
        {{ demo ? '체험 모드 종료' : '체험 모드' }}
      </button>
    </div>

    <!-- Main Stage: 3D Dimensional Sphere Rotor OR Simultaneous Split View -->
    <div
      ref="sphereStage"
      class="hub-main-grid is-disc-rotor"
      :class="{
        'is-split-mode': splitView,
        'is-sphere-mode': !splitView,
        'is-swiping': isSwiping,
      }"
      @pointerdown="onSpherePointerDown"
      @wheel="onSphereWheel"
      @click.capture="onSphereClickCapture"
    >
      <!-- Top Swipe Hint & Direction Controls (Sphere Mode) -->
      <div v-if="!splitView" class="sphere-hint-bar">
        <button type="button" class="os-btn os-btn--sm os-btn--ghost" aria-label="왼쪽으로 구 회전" @click.stop="flipSphere(-1)">
          <OsIcon name="back" :size="13" />
          <span>왼쪽 회전</span>
        </button>
        <span class="os-meta sphere-hint-text">
          {{ sphereFace === 'map' ? '구의 앞면 · 지도 (좌우 스와이프 · 마우스 휠로 구 회전)' : '구의 뒷면 · 랜드마크 목록 (목록 스크롤 · 좌우 스와이프/휠로 지도)' }}
        </span>
        <button type="button" class="os-btn os-btn--sm os-btn--ghost" aria-label="오른쪽으로 구 회전" @click.stop="flipSphere(1)">
          <span>오른쪽 회전</span>
          <OsIcon name="forward" :size="13" />
        </button>
      </div>

      <div class="sphere-viewport">
        <!-- 3D Sphere Wrapper -->
        <div class="sphere-orb-wrap">
          <div
            class="sphere-rotor"
            :class="{
              'is-dragging': isSwiping,
              'is-rotating': isRotating || isSwiping,
              'is-face-map': !splitView && sphereFace === 'map',
              'is-face-list': !splitView && sphereFace === 'list',
            }"
            :style="rotorStyle"
          >
            <!-- FRONT HEMISPHERE (0deg) / LEFT PANE (Split): Korea Map -->
            <section ref="mapPanel" class="atlas-pane sphere-face sphere-face--front" aria-label="내 랜드마크 지도">
              <div class="atlas-pane__head">
                <span class="os-kicker">KR-ATLAS · FRONT</span>
                <div class="atlas-pane__head-right">
                  <span class="os-mono atlas-pane__meta">배치 {{ displayed.size }} / {{ landmarks.length }}</span>
                  <button
                    v-if="!splitView && selectedRegion && activeItem"
                    type="button"
                    class="os-btn os-btn--sm os-btn--lime"
                    @click.stop="setSphereFace('list')"
                  >
                    {{ activeItem.label }} 목록 →
                  </button>
                </div>
              </div>
              <div class="atlas-pane__well" :class="{ 'os-well': splitView }">
                <LandmarkPlanet
                  :owned="owned"
                  :displayed="displayed"
                  :placement-effect="placementEffect"
                  :selected-region="selectedRegion"
                  :focused-region="activeItem?.region"
                  :in-sphere="!splitView"
                  @region="handleRegionClick"
                />
              </div>
            </section>

            <!-- BACK HEMISPHERE (180deg) / RIGHT PANE (Split): Scrollable Landmark List -->
            <aside class="inventory-pane sphere-face sphere-face--back" aria-label="나의 탐험 기록">
              <div class="inventory-pane__head">
                <div>
                  <h2 class="inventory-title">랜드마크 목록</h2>
                  <p class="os-meta">항목을 클릭해 지도 표시나 인증을 진행하세요.</p>
                </div>
                <span class="os-badge os-badge--blue os-mono">{{ owned.size }} / {{ landmarks.length }}</span>
              </div>

              <div
                ref="landmarkList"
                class="inventory-list os-well"
                tabindex="0"
                role="region"
                aria-label="랜드마크 목록"
              >
                <ul v-if="visible.length" class="os-list">
                  <li v-for="item in visible" :key="item.id">
                    <!-- Owned Landmark Row -->
                    <button
                      v-if="owned.has(item.id)"
                      type="button"
                      class="os-row hub-vitrine-card"
                      :class="{
                        'is-selected': activeItem?.id === item.id,
                        'is-placed': displayed.has(item.id),
                      }"
                      :aria-pressed="displayed.has(item.id)"
                      :aria-label="`${item.label} (${item.name})`"
                      @click="toggleDisplay(item)"
                    >
                      <span class="row-thumb">
                        <CollectionFigurine :id="item.id" />
                      </span>
                      <span class="row-text">
                        <strong class="row-name">{{ item.name }}</strong>
                        <small class="row-region">{{ item.label }}</small>
                      </span>
                      <span
                        class="os-badge"
                        :class="displayed.has(item.id) ? 'os-badge--blue' : 'os-badge--green'"
                      >
                        {{ displayed.has(item.id) ? '지도 표시' : '보유 중' }}
                      </span>
                    </button>

                    <!-- Locked Landmark Row -->
                    <button
                      v-else
                      type="button"
                      class="os-row hub-locked-card"
                      :class="{ 'is-selected': activeItem?.id === item.id }"
                      @click="selectLocked(item)"
                    >
                      <span class="row-thumb is-locked">
                        <CollectionFigurine :id="item.id" />
                      </span>
                      <span class="row-text">
                        <strong class="row-name">{{ item.name }}</strong>
                        <small class="row-region">{{ item.label }}</small>
                      </span>
                      <span class="os-badge">
                        <OsIcon name="lock" :size="11" />
                        미수집
                      </span>
                    </button>
                  </li>
                </ul>
                <p v-else class="os-empty">선택한 구역의 기록이 없어요.</p>
              </div>

              <!-- Bottom Action Inspector for Active Item -->
              <fieldset v-if="activeItem" class="os-group inventory-inspector">
                <legend>{{ activeItem.label }} · {{ activeItem.name }}</legend>

                <template v-if="owned.has(activeItem.id)">
                  <p class="os-meta inspector-copy">
                    {{ displayed.has(activeItem.id)
                      ? '현재 지도 위에 배치되어 있어요. 버튼을 눌러 숨길 수 있어요.'
                      : '보유 중인 랜드마크예요. 지도에 배치해 색칠해 보세요.' }}
                  </p>
                  <button
                    type="button"
                    class="os-btn os-btn--block"
                    :class="{ 'os-btn--primary': !displayed.has(activeItem.id) }"
                    @click="toggleDisplay(activeItem)"
                  >
                    <OsIcon name="map" :size="14" />
                    {{ displayed.has(activeItem.id) ? '지도에서 숨기기' : '지도에 배치하기' }}
                  </button>
                </template>

                <template v-else>
                  <p v-if="visitResults[activeItem.id]" class="os-alert os-alert--info inspector-status" role="status">
                    {{ visitFeedback(visitResults[activeItem.id]) }}
                  </p>
                  <p v-else-if="demo" class="os-meta inspector-copy">
                    체험 수집은 실제 방문 기록과 별도로 저장돼요.
                  </p>
                  <p v-else-if="activeItem.visit" class="os-meta inspector-copy">
                    {{ activeItem.visit.name }} 기준 반경 <span class="os-mono">{{ visitRadius }}m</span> 이내에서 인증할 수 있어요.
                  </p>
                  <p v-else class="os-meta inspector-copy">
                    이 랜드마크의 방문 인증 지점을 준비 중이에요.
                  </p>

                  <button
                    v-if="demo"
                    class="os-btn os-btn--primary os-btn--block is-demo"
                    type="button"
                    @click="unlockDemo(activeItem)"
                  >체험 수집</button>
                  <button
                    v-else-if="activeItem.visit"
                    class="os-btn os-btn--primary os-btn--block"
                    type="button"
                    :aria-label="activeItem.name + ' 위치 인증'"
                    :disabled="Boolean(locatingId)"
                    @click="locate(activeItem)"
                  >
                    <OsIcon name="location" :size="14" />
                    {{ locatingId === activeItem.id ? '확인 중…' : '현재 위치로 인증' }}
                  </button>
                </template>
              </fieldset>
            </aside>
          </div>
        </div>
      </div>
    </div>

    <!-- Bottom Status Bar -->
    <footer class="os-statusbar">
      <span v-if="notice" class="statusbar-notice" role="status">{{ notice }}</span>
      <span v-else>{{ splitView ? '왼쪽 지도와 오른쪽 랜드마크 목록을 동시에 보고 있어요.' : '입체 구체를 좌우로 스와이프해 앞면(지도)과 뒷면(랜드마크 목록)을 회전하세요.' }}</span>
      <span class="statusbar-right os-mono">
        배치 {{ displayed.size }} · 보유 {{ owned.size }} / {{ landmarks.length }}
      </span>
    </footer>
  </div>
</template>

<style scoped>
.landmark-hub {
  background: #ffffff;
}

.group-filters {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.group-chip {
  min-height: 26px;
  padding: 0 9px;
  font-size: var(--os-text-xs);
}

.sphere-face-switch {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.hub-region-badge.is-demo-active {
  background: var(--os-sun-soft);
  border-color: var(--os-sun);
  color: #784c00;
}

/* ══════════ VIRTUAL 3D SPHERE STAGE (CRISP WHITE BACKGROUND) ══════════ */
.hub-main-grid {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
  background: #ffffff;
}

.hub-main-grid.is-sphere-mode {
  cursor: grab;
  touch-action: pan-y;
}

.hub-main-grid.is-swiping {
  cursor: grabbing;
  user-select: none;
}

.sphere-hint-bar {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 14px;
  border-bottom: 1px solid var(--os-line-soft);
  background: #ffffff;
  z-index: 5;
}

.sphere-hint-text {
  font-size: var(--os-text-xs);
  text-align: center;
  color: var(--os-blue-600);
  font-weight: 700;
}

.is-sphere-mode .sphere-viewport {
  flex: 1;
  min-height: 0;
  padding: 12px 16px 16px;
  display: grid;
  place-items: center;
  overflow: hidden;
  background: #ffffff;
}

.is-sphere-mode .sphere-orb-wrap {
  position: relative;
  width: min(100%, 640px);
  height: 100%;
  min-height: 420px;
  display: grid;
  place-items: center;
  perspective: 1400px;
}

.is-sphere-mode .sphere-rotor {
  position: relative;
  width: 100%;
  height: 100%;
  transform-style: preserve-3d;
  transition: transform 640ms cubic-bezier(0.22, 1, 0.36, 1);
}

.is-sphere-mode .sphere-rotor.is-rotating {
  will-change: transform;
}

.is-sphere-mode .sphere-rotor.is-dragging {
  transition: none;
}

/* Front & Back Virtual Sphere Faces (translateZ(0) keeps 1:1 native sharpness with zero perspective blur!) */
.is-sphere-mode .sphere-face {
  position: absolute;
  inset: 0;
  backface-visibility: hidden;
  -webkit-backface-visibility: hidden;
  overflow: hidden;
}

.is-sphere-mode .sphere-face--front {
  transform: rotateY(0deg);
  border: 0;
  border-radius: 0;
  background: #ffffff;
  box-shadow: none;
  padding: 8px 12px;
}

.is-sphere-mode .sphere-face--back {
  transform: rotateY(180deg);
  width: min(100%, 440px);
  margin: 0 auto;
  border: 1.5px solid #93c5fd;
  border-radius: 14px;
  background: #ffffff;
  box-shadow: 0 12px 28px -12px rgba(33, 81, 196, 0.16);
  padding: 16px 16px;
}

.is-sphere-mode .sphere-rotor.is-face-map:not(.is-rotating) .sphere-face--back {
  pointer-events: none;
}

.is-sphere-mode .sphere-rotor.is-face-list:not(.is-rotating) .sphere-face--front {
  pointer-events: none;
}

.is-sphere-mode .atlas-pane__head {
  justify-content: space-between;
  position: relative;
  z-index: 2;
}

.is-sphere-mode .atlas-pane__well {
  background: #ffffff;
  border: 0;
  box-shadow: none;
  border-radius: 0;
}

.is-sphere-mode .inventory-pane__head {
  align-items: center;
}

.is-sphere-mode .inventory-list {
  border-radius: 10px;
  border-color: #bfdbfe;
  background: #ffffff;
}

.is-sphere-mode .inventory-inspector {
  padding: 10px 12px;
  border-radius: 10px;
  border-color: #93c5fd;
  background: #f5faff;
}

/* ══════════ SIMULTANEOUS SPLIT MODE (LEFT: MAP, RIGHT: LANDMARKS) ══════════ */
.hub-main-grid.is-split-mode {
  background: #ffffff;
}

.is-split-mode .sphere-viewport,
.is-split-mode .sphere-orb-wrap {
  flex: 1;
  width: 100%;
  height: 100%;
  min-height: 0;
  display: flex;
  background: #ffffff;
}

.is-split-mode .sphere-rotor {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(260px, 324px);
  transform: none !important;
}

.is-split-mode .sphere-face {
  position: static;
  transform: none !important;
  backface-visibility: visible;
  border-radius: 0;
  box-shadow: none;
  border: 0;
}

/* ══════════ SHARED PANES ══════════ */
.atlas-pane {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-height: 0;
  padding: 12px 14px;
  background: #ffffff;
}

.atlas-pane__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  flex: none;
}

.atlas-pane__head-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.atlas-pane__meta {
  font-size: var(--os-text-xs);
  color: var(--os-blue-700);
  font-weight: 700;
}

.atlas-pane__well {
  flex: 1;
  min-height: 0;
  background: #ffffff;
  overflow: hidden;
  border-radius: 12px;
}

.inventory-pane {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
  padding: 12px 14px;
  border-left: 1px solid #cfe3fc;
  background: #f8fbff;
}

.inventory-pane__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
  flex: none;
}

.inventory-title {
  font-size: var(--os-text-md);
  font-weight: 800;
  color: var(--os-ink);
}

.inventory-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  touch-action: pan-y;
  background: #ffffff;
}

.row-thumb {
  width: 34px;
  height: 34px;
  flex: none;
  padding: 2px;
  border: 1px solid #bfdbfe;
  border-radius: var(--os-radius-sm);
  background: #ffffff;
  display: grid;
  place-items: center;
}

.row-thumb.is-locked {
  background: #f1f7ff;
  filter: grayscale(0.85);
  opacity: 0.65;
}

.row-text {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 1px;
}

.row-name {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.row-region {
  font-size: var(--os-text-xs);
  color: var(--os-blue-600);
  font-weight: 600;
}

.inventory-inspector {
  flex: none;
  display: grid;
  gap: 6px;
}

.inspector-copy {
  font-size: var(--os-text-xs);
  line-height: 1.45;
}

.inspector-status {
  font-size: var(--os-text-xs);
  padding: 6px 8px;
}

.statusbar-notice {
  color: var(--os-blue-700);
  font-weight: 600;
}

.statusbar-right {
  margin-left: auto;
  color: var(--os-ink-2);
}

@media (max-width: 820px) {
  .is-split-mode .sphere-rotor {
    grid-template-columns: minmax(0, 1fr);
    overflow: auto;
  }

  .is-split-mode .atlas-pane {
    min-height: 380px;
  }

  .is-split-mode .inventory-pane {
    border-left: 0;
    border-top: 1px solid var(--os-line);
    min-height: 360px;
  }

  .is-sphere-mode .sphere-viewport {
    padding: 8px 10px 12px;
  }

  .is-sphere-mode .sphere-orb-wrap {
    width: 100%;
    min-height: 360px;
  }

  .is-sphere-mode .sphere-face--front {
    padding: 6px;
  }

  .is-sphere-mode .sphere-face--back {
    padding: 12px;
  }

  .sphere-hint-text {
    font-size: 11px;
  }
}
</style>
