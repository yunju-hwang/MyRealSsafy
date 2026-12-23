<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import { api } from '../api'
import { useAuth } from '../stores/auth'
import TravelMap from '../TravelMap.vue'
import AttractionDetailModal from '../AttractionDetailModal.vue'
import TripExpenses from './TripExpenses.vue'
import PlanManagement from './PlanManagement.vue'
import CuteTrashBin from '../CuteTrashBin.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const plan = ref(null)
const plans = ref(null)
const loading = ref(false)
const error = ref('')
const page = ref(0)

const activeDayIdx = ref(0)
const layoutMode = ref('split') // 'split' (DAY 탭 + 지도) | 'board' (전체 일차 보드 + 지도)
const mapScope = ref('day') // 'day' | 'all'
const selectedStopId = ref('')
const mapStops = ref([])
const mapStatus = ref('')
const attractionCoordCache = new Map()

const mutateBusy = ref(false)
const mutateError = ref('')
const mutateNotice = ref('')
const draggingBlock = ref(null) // { dayId, dayIdx, itemId, itemIdx, item }
const draggingPlan = ref(null) // { planId, title }
const trashFeedback = ref('')
let trashFeedbackTimer = null
const dragOverKey = ref('') // 'tab-<dayId>' | 'day-<dayId>' | 'item-<dayId>-<idx>'
const droppedAttractionKey = ref('') // '<dayIdx>:<attractionId>' for pastel bloom spread effect
let droppedBloomTimer = null

function showTrashFeedback(msg) {
  trashFeedback.value = msg
  clearTimeout(trashFeedbackTimer)
  trashFeedbackTimer = setTimeout(() => { trashFeedback.value = '' }, 3600)
}

function triggerDropBloom(dayIdx, attractionId) {
  clearTimeout(droppedBloomTimer)
  droppedAttractionKey.value = `${dayIdx}:${attractionId}`
  droppedBloomTimer = setTimeout(() => {
    droppedAttractionKey.value = ''
  }, 1100)
}

onBeforeUnmount(() => {
  clearTimeout(droppedBloomTimer)
  clearTimeout(trashFeedbackTimer)
})

function onPlanRowDragStart(item, event) {
  draggingPlan.value = item
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-trash', `plan:${item.planId}`)
    event.dataTransfer.setData('text/plain', `plan:${item.planId}`)
  }
}

function onPlanRowDragEnd() {
  draggingPlan.value = null
}

async function handleTrashDrop(payload) {
  // 1) Dropping a stop block while viewing a trip detail
  let stopTarget = draggingBlock.value
  if (!stopTarget && typeof payload === 'string' && payload.startsWith('stop:') && plan.value) {
    const [, rawDayIdx, rawItemId] = payload.split(':')
    const dayIdx = Number(rawDayIdx)
    const itemId = Number(rawItemId)
    const item = plan.value.days?.[dayIdx]?.items?.find(it => Number(it.itemId) === itemId)
    if (item) stopTarget = { dayIdx, item }
  }
  if (stopTarget && plan.value) {
    const { dayIdx, item } = stopTarget
    draggingBlock.value = null
    dragOverKey.value = ''
    if (isItemLocked(item)) {
      showTrashFeedback('방문 완료된 장소는 삭제할 수 없다냥!')
      return
    }
    await removeStop(dayIdx, item, { viaCat: true })
    return
  }

  // 2) Dropping a saved trip row on the trip list
  const rawId = typeof payload === 'string' && payload.startsWith('plan:')
    ? Number(payload.slice(5))
    : draggingPlan.value?.planId
  const target = (plans.value?.content || []).find(p => p.planId === rawId) || draggingPlan.value
  draggingPlan.value = null
  if (!target) return
  try {
    await auth.request(`/plans/${target.planId}`, { method: 'DELETE' })
    if (plans.value?.content) {
      plans.value = {
        ...plans.value,
        content: plans.value.content.filter(p => p.planId !== target.planId),
      }
    }
    showTrashFeedback(`‘${target.title}’ 일정을 삭제했어요.`)
  } catch (failure) {
    showTrashFeedback(failure?.message || '여행 일정을 삭제하지 못했어요.')
  }
}

// Quick inline add stop drawer (for owners)
const addDrawerOpen = ref(false)
const addKeyword = ref('')
const addResults = ref([])
const addSearching = ref(false)
const addSelection = ref(null)

const shareBusy = ref(false)
const shareError = ref('')
const visibilityBusy = ref(false)
const detailModalOpen = ref(false)
const detailAttractionId = ref('')
const detailFallbackPlace = ref(null)
const suggestions = ref(null)
const suggestion = ref(null)
const suggestionBusy = ref(false)
const suggestionNotice = ref('')
const suggestionError = ref('')
let suggestionScope = 0

const activeDay = computed(() => plan.value?.days?.[activeDayIdx.value] || null)
const canEditOrder = computed(() => Boolean(plan.value?.isOwner))

function resolveStopCoords(item) {
  if (!item) return null
  const inMap = mapStops.value.find(s => s.id === String(item.itemId) || s.attractionId === String(item.attractionId))
  if (inMap && Number.isFinite(Number(inMap.latitude)) && Number.isFinite(Number(inMap.longitude))) {
    return { name: inMap.name || item.attractionName, lat: Number(inMap.latitude), lng: Number(inMap.longitude) }
  }
  const cached = attractionCoordCache.get(String(item.attractionId))
  if (cached && Number.isFinite(Number(cached.latitude)) && Number.isFinite(Number(cached.longitude))) {
    return { name: item.attractionName || cached.name, lat: Number(cached.latitude), lng: Number(cached.longitude) }
  }
  return null
}

function haversineKm(a, b) {
  if (!a || !b) return null
  const toRad = deg => (deg * Math.PI) / 180
  const dLat = toRad(b.lat - a.lat)
  const dLng = toRad(b.lng - a.lng)
  const sinLat = Math.sin(dLat / 2)
  const sinLng = Math.sin(dLng / 2)
  const h = sinLat * sinLat + Math.cos(toRad(a.lat)) * Math.cos(toRad(b.lat)) * sinLng * sinLng
  return 6371 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h))
}

function stopDirectionsUrl(item, itemIdx, dayItems = []) {
  if (!item) return 'https://map.kakao.com/'
  const cur = resolveStopCoords(item)
  const prev = itemIdx > 0 ? resolveStopCoords(dayItems[itemIdx - 1]) : null
  if (cur && prev) {
    return `https://map.kakao.com/link/from/${encodeURIComponent(prev.name)},${prev.lat},${prev.lng}/to/${encodeURIComponent(cur.name)},${cur.lat},${cur.lng}`
  }
  if (cur) {
    return `https://map.kakao.com/link/to/${encodeURIComponent(cur.name)},${cur.lat},${cur.lng}`
  }
  return `https://map.kakao.com/link/search/${encodeURIComponent(item.attractionName || '')}`
}

const activeNavLeg = computed(() => {
  const items = activeDay.value?.items || []
  if (!items.length) return null
  const foundIdx = items.findIndex(it => String(it.itemId) === selectedStopId.value)
  const idx = foundIdx >= 0 ? foundIdx : (items.length > 1 ? 1 : 0)
  const target = items[idx]
  const prev = idx > 0 ? items[idx - 1] : null
  const curCoord = resolveStopCoords(target)
  const prevCoord = prev ? resolveStopCoords(prev) : null
  const km = curCoord && prevCoord ? haversineKm(prevCoord, curCoord) : null
  const distanceText = km == null
    ? ''
    : km < 1
      ? `약 ${Math.round(km * 1000)}m`
      : `약 ${km.toFixed(1)}km`
  return {
    idx,
    total: items.length,
    fromName: prev ? prev.attractionName : '현재 위치',
    toName: target.attractionName,
    url: stopDirectionsUrl(target, idx, items),
    distanceText,
  }
})

function stepNavLeg(delta) {
  const items = activeDay.value?.items || []
  if (!items.length) return
  const curIdx = activeNavLeg.value?.idx ?? 0
  const nextIdx = (curIdx + delta + items.length) % items.length
  selectedStopId.value = String(items[nextIdx].itemId)
}

watch(() => plan.value?.planId, () => {
  activeDayIdx.value = 0
  selectedStopId.value = ''
  shareError.value = ''
  mutateError.value = ''
  mutateNotice.value = ''
  addDrawerOpen.value = false
  addResults.value = []
  addSelection.value = null
  addKeyword.value = ''
})

watch(() => plan.value?.days?.length, len => {
  if (len && activeDayIdx.value >= len) activeDayIdx.value = 0
})

async function fetchAttractionDetail(attractionId) {
  const key = String(attractionId)
  if (attractionCoordCache.has(key)) return attractionCoordCache.get(key)
  const fetched = await api('/attractions/' + key)
  attractionCoordCache.set(key, fetched)
  return fetched
}

const activeDayStopsKey = computed(() =>
  (plan.value?.days || [])
    .map(d => `${d.dayId}:${(d.items || []).map(i => i.itemId).join(',')}`)
    .join('|'),
)

function buildMapStopsFromResolved(resolved) {
  if (!resolved.length) return []
  const lats = resolved.map(r => Number(r.detail.latitude))
  const lngs = resolved.map(r => Number(r.detail.longitude))
  const north = Math.max(...lats)
  const west = Math.min(...lngs)
  const height = north - Math.min(...lats)
  const width = Math.max(...lngs) - west

  return resolved.map(({ item, badge, detail }) => ({
    id: String(item.itemId),
    attractionId: String(item.attractionId),
    badge,
    name: item.attractionName || detail.name,
    description: detail.address || '',
    thumbnailUrl: detail.imageUrls?.[0] || detail.thumbnailUrl || '',
    latitude: Number(detail.latitude),
    longitude: Number(detail.longitude),
    x: width ? 12 + ((Number(detail.longitude) - west) / width) * 76 : 50,
    y: height ? 15 + ((north - Number(detail.latitude)) / height) * 70 : 50,
  }))
}

watch(
  [() => plan.value?.planId, activeDayStopsKey, activeDayIdx, mapScope],
  async ([planId, , dayIdx, scope], [prevPlanId], onCleanup) => {
    if (!planId || !plan.value?.days?.length) {
      mapStops.value = []
      mapStatus.value = ''
      selectedStopId.value = ''
      return
    }

    const sourceEntries = scope === 'all'
      ? plan.value.days.flatMap((day, dIdx) =>
          (day.items || []).map((item, iIdx) => ({
            item,
            badge: `D${dIdx + 1}-${iIdx + 1}`,
          })),
        )
      : (plan.value.days[dayIdx]?.items || []).map((item, iIdx) => ({
          item,
          badge: String(iIdx + 1),
        }))

    if (!sourceEntries.length) {
      mapStops.value = []
      mapStatus.value = ''
      selectedStopId.value = ''
      return
    }

    // Fast synchronous path when all coordinates are already cached (zero flicker/stutter on reorder!)
    const allCached = sourceEntries.every(entry => attractionCoordCache.has(String(entry.item.attractionId)))
    if (allCached) {
      const resolved = sourceEntries
        .map(entry => ({ ...entry, detail: attractionCoordCache.get(String(entry.item.attractionId)) }))
        .filter(r => Number.isFinite(Number(r.detail?.latitude)) && Number.isFinite(Number(r.detail?.longitude)))
      mapStops.value = buildMapStopsFromResolved(resolved)
      mapStatus.value = ''
      if (selectedStopId.value && !mapStops.value.some(s => s.id === selectedStopId.value)) {
        selectedStopId.value = ''
      }
      return
    }

    if (planId !== prevPlanId) {
      mapStops.value = []
      selectedStopId.value = ''
    }

    let active = true
    onCleanup(() => { active = false })
    mapStatus.value = ''

    const results = await Promise.allSettled(
      sourceEntries.map(async entry => ({
        ...entry,
        detail: await fetchAttractionDetail(entry.item.attractionId),
      })),
    )
    if (!active) return

    const resolved = results.flatMap(res =>
      res.status === 'fulfilled'
        && Number.isFinite(Number(res.value.detail?.latitude))
        && Number.isFinite(Number(res.value.detail?.longitude))
        ? [res.value]
        : [],
    )
    mapStops.value = buildMapStopsFromResolved(resolved)
    if (selectedStopId.value && !mapStops.value.some(s => s.id === selectedStopId.value)) {
      selectedStopId.value = ''
    }
  },
  { immediate: true },
)

async function refreshPlan() {
  if (!plan.value?.planId) return
  plan.value = await auth.request('/plans/' + plan.value.planId)
}

async function runPlanMutation(action, successMessage = '') {
  if (mutateBusy.value || !plan.value) return
  mutateBusy.value = true
  mutateError.value = ''
  mutateNotice.value = ''
  try {
    await action()
    await refreshPlan()
    if (successMessage) mutateNotice.value = successMessage
  } catch (failure) {
    mutateError.value = failure.message || '일정 순서를 변경하지 못했어요.'
  } finally {
    mutateBusy.value = false
  }
}

function isItemLocked(item) {
  return item?.status === 'VISITED' || Boolean(item?.visited)
}

async function moveWithinDay(dayIdx, fromIdx, toIdx) {
  if (!canEditOrder.value || !plan.value || mutateBusy.value) return
  const day = plan.value.days[dayIdx]
  if (!day || fromIdx === toIdx || toIdx < 0 || toIdx >= day.items.length) return
  const moving = day.items[fromIdx]
  if (isItemLocked(moving)) {
    mutateError.value = '방문 완료된 장소는 순서를 바꿀 수 없어요.'
    return
  }
  const previousItems = [...day.items]
  const expectedVersion = plan.value.version
  const ids = day.items.map(item => item.itemId)
  const [movedId] = ids.splice(fromIdx, 1)
  ids.splice(toIdx, 0, movedId)

  // Instant optimistic reorder in place + pastel bloom (no refreshPlan stutter!)
  const nextItems = [...day.items]
  const [movedItem] = nextItems.splice(fromIdx, 1)
  nextItems.splice(toIdx, 0, movedItem)
  day.items = nextItems.map((it, idx) => ({ ...it, visitOrder: idx + 1 }))
  triggerDropBloom(dayIdx, moving.attractionId)

  mutateBusy.value = true
  mutateError.value = ''
  mutateNotice.value = ''
  try {
    const res = await auth.request(`/plans/${plan.value.planId}/items/order`, {
      method: 'PUT',
      body: {
        expectedVersion,
        days: [{ dayId: day.dayId, itemIds: ids }],
      },
    })
    if (plan.value) {
      plan.value.version = res?.version ?? (expectedVersion + 1)
    }
  } catch (failure) {
    day.items = previousItems
    mutateError.value = failure.message || '일정 순서를 변경하지 못했어요.'
    await refreshPlan().catch(() => {})
  } finally {
    mutateBusy.value = false
  }
}

function moveAcrossDays(fromDayIdx, fromItemIdx, toDayIdx, targetIndex = null) {
  if (!canEditOrder.value || !plan.value) return
  if (fromDayIdx === toDayIdx) {
    if (targetIndex != null) return moveWithinDay(fromDayIdx, fromItemIdx, targetIndex)
    return
  }
  const fromDay = plan.value.days[fromDayIdx]
  const toDay = plan.value.days[toDayIdx]
  const item = fromDay?.items?.[fromItemIdx]
  if (!fromDay || !toDay || !item) return
  if (isItemLocked(item)) {
    mutateError.value = '방문 완료된 장소는 다른 날짜로 옮길 수 없어요.'
    return
  }

  const expectedVersion = plan.value.version
  const visitOrder = targetIndex != null
    ? Math.max(1, Math.min(toDay.items.length + 1, targetIndex + 1))
    : toDay.items.length + 1

  triggerDropBloom(toDayIdx, item.attractionId)

  return runPlanMutation(async () => {
    const planId = plan.value.planId
    const delRes = await auth.request(
      `/plans/${planId}/items/${item.itemId}?expectedVersion=${expectedVersion}`,
      { method: 'DELETE' },
    )
    const nextVersion = delRes?.version ?? (expectedVersion + 1)
    await auth.request(`/plans/${planId}/days/${toDay.dayId}/items`, {
      method: 'POST',
      body: {
        expectedVersion: nextVersion,
        attractionId: item.attractionId,
        visitOrder,
        startTime: item.startTime || null,
        endTime: item.endTime || null,
        memo: item.memo || null,
      },
    })
    activeDayIdx.value = toDayIdx
    triggerDropBloom(toDayIdx, item.attractionId)
  })
}

async function removeStop(dayIdx, item, { viaCat = false } = {}) {
  if (!canEditOrder.value || !plan.value || isItemLocked(item) || mutateBusy.value) return
  mutateBusy.value = true
  mutateError.value = ''
  mutateNotice.value = ''
  try {
    await auth.request(
      `/plans/${plan.value.planId}/items/${item.itemId}?expectedVersion=${plan.value.version}`,
      { method: 'DELETE' },
    )
    await refreshPlan()
    showTrashFeedback(`‘${item.attractionName}’ 일정을 삭제했어요.`)
    if (!viaCat) {
      mutateNotice.value = ''
    }
  } catch (failure) {
    const errMsg = failure?.message || '일정을 삭제하지 못했어요.'
    if (viaCat) showTrashFeedback(errMsg)
    else mutateError.value = errMsg
  } finally {
    mutateBusy.value = false
  }
}

function onBlockDragStart(event, dayIdx, itemIdx, item) {
  if (!canEditOrder.value || isItemLocked(item) || mutateBusy.value) {
    event.preventDefault()
    return
  }
  const day = plan.value.days[dayIdx]
  draggingBlock.value = { dayId: day.dayId, dayIdx, itemId: item.itemId, itemIdx, item }
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-trash', `stop:${dayIdx}:${item.itemId}`)
    event.dataTransfer.setData('text/plain', `${dayIdx}:${itemIdx}`)
  }
}

function onBlockDragEnd() {
  draggingBlock.value = null
  dragOverKey.value = ''
}

function onDragOverTarget(event, key, selfItemId = null) {
  if (!draggingBlock.value) return
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  if (selfItemId != null && draggingBlock.value.itemId === selfItemId) {
    if (dragOverKey.value) dragOverKey.value = ''
    return
  }
  if (dragOverKey.value !== key) dragOverKey.value = key
}

function onDragLeaveTarget(event, key) {
  if (event.currentTarget?.contains?.(event.relatedTarget)) return
  if (dragOverKey.value === key) dragOverKey.value = ''
}

function onDropOnItem(event, targetDayIdx, targetItemIdx) {
  event.preventDefault()
  const payload = draggingBlock.value
  draggingBlock.value = null
  dragOverKey.value = ''
  if (!payload) return
  if (payload.dayIdx === targetDayIdx) {
    moveWithinDay(targetDayIdx, payload.itemIdx, targetItemIdx)
  } else {
    moveAcrossDays(payload.dayIdx, payload.itemIdx, targetDayIdx, targetItemIdx)
  }
}

function onDropOnDay(event, targetDayIdx) {
  event.preventDefault()
  const payload = draggingBlock.value
  draggingBlock.value = null
  dragOverKey.value = ''
  if (!payload) return
  if (payload.dayIdx === targetDayIdx) {
    const day = plan.value?.days?.[targetDayIdx]
    if (day && payload.itemIdx !== day.items.length - 1) {
      moveWithinDay(targetDayIdx, payload.itemIdx, day.items.length - 1)
    }
    return
  }
  moveAcrossDays(payload.dayIdx, payload.itemIdx, targetDayIdx)
}

async function searchAttractionToAdd() {
  const q = addKeyword.value.trim()
  if (!q || addSearching.value) return
  addSearching.value = true
  mutateError.value = ''
  try {
    const params = new URLSearchParams({ keyword: q, size: '10' })
    const res = await api('/attractions?' + params)
    addResults.value = res.content || []
    addSelection.value = addResults.value[0]?.attractionId ?? null
    if (!addResults.value.length) mutateNotice.value = '검색된 관광지가 없어요.'
  } catch (failure) {
    mutateError.value = failure.message || '관광지를 검색하지 못했어요.'
  } finally {
    addSearching.value = false
  }
}

function addAttractionToActiveDay() {
  if (!addSelection.value || !activeDay.value || !plan.value) return
  const targetDay = activeDay.value
  const targetDayNumber = activeDayIdx.value + 1
  return runPlanMutation(async () => {
    await auth.request(`/plans/${plan.value.planId}/days/${targetDay.dayId}/items`, {
      method: 'POST',
      body: {
        expectedVersion: plan.value.version,
        attractionId: addSelection.value,
        visitOrder: (targetDay.items?.length || 0) + 1,
      },
    })
    addSelection.value = null
    addResults.value = []
    addKeyword.value = ''
    addDrawerOpen.value = false
  }, `DAY ${targetDayNumber}에 장소를 추가했어요.`)
}

function openStopDetail(item) {
  if (!item) return
  selectedStopId.value = String(item.itemId)
  detailAttractionId.value = String(item.attractionId || '')
  detailFallbackPlace.value = { name: item.attractionName }
  detailModalOpen.value = true
}

function openMapStopDetail(stop) {
  if (!stop) return
  detailAttractionId.value = String(stop.attractionId || '')
  detailFallbackPlace.value = { name: stop.name, address: stop.description, thumbnailUrl: stop.thumbnailUrl }
  detailModalOpen.value = true
}

async function togglePlanVisibility() {
  if (!plan.value || !plan.value.isOwner || visibilityBusy.value) return
  visibilityBusy.value = true
  mutateError.value = ''
  mutateNotice.value = ''
  const nextPublic = !plan.value.isPublic
  try {
    const res = await auth.request(`/plans/${plan.value.planId}/visibility`, {
      method: 'PATCH',
      body: { isPublic: nextPublic, expectedVersion: plan.value.version },
    })
    if (plan.value) {
      plan.value.isPublic = res?.isPublic ?? nextPublic
      plan.value.version = res?.version ?? (plan.value.version + 1)
    }
    mutateNotice.value = nextPublic ? '일정을 공개로 전환했어요.' : '일정을 비공개로 전환했어요.'
  } catch (failure) {
    mutateError.value = failure.message || '공개 설정을 변경하지 못했어요.'
  } finally {
    visibilityBusy.value = false
  }
}

async function shareToCommunity() {
  if (!plan.value || shareBusy.value) return
  shareBusy.value = true
  shareError.value = ''
  try {
    let current = plan.value
    if (!current.isPublic) {
      if (!current.isOwner) {
        throw new Error('공개된 여행 일정만 커뮤니티에 공유할 수 있어요.')
      }
      await auth.request(`/plans/${current.planId}/visibility`, {
        method: 'PATCH',
        body: { isPublic: true, expectedVersion: current.version },
      })
      current = await auth.request(`/plans/${current.planId}`)
      plan.value = current
    }
    const courseDraft = {
      planId: current.planId,
      title: current.title,
      region: current.regionName || '',
      startDate: current.startDate,
      endDate: current.endDate,
      days: (current.days || []).map(day => (day.items || []).map(item => item.attractionName)),
    }
    await router.push({ path: '/community', state: { courseDraft } })
  } catch (failure) {
    shareError.value = failure.message || '커뮤니티 공유를 준비하지 못했어요.'
  } finally {
    shareBusy.value = false
  }
}

watch(() => [route.query.planId, auth.member?.memberId], () => {
  suggestionScope++
  suggestions.value = null
  suggestion.value = null
  suggestionNotice.value = ''
  suggestionError.value = ''
  suggestionBusy.value = false
}, { flush: 'sync' })

async function withSuggestion(action) {
  if (suggestionBusy.value || !plan.value) return
  const scope = suggestionScope
  const active = () => scope === suggestionScope
  suggestionBusy.value = true
  suggestionError.value = ''
  suggestionNotice.value = ''
  try {
    await action(active)
  } catch (failure) {
    if (active()) suggestionError.value = failure.message
  } finally {
    if (active()) suggestionBusy.value = false
  }
}

function loadSuggestions(page = 0) {
  return withSuggestion(async active => {
    const result = await auth.request(`/ai/plan-suggestions?planId=${plan.value.planId}&status=PENDING&suggestionType=WEATHER_CHANGE&page=${page}`)
    if (!active()) return
    suggestions.value = result
    suggestion.value = null
  })
}

function openSuggestion(id) {
  return withSuggestion(async active => {
    const result = await auth.request(`/ai/plan-suggestions/${id}`)
    if (active()) suggestion.value = result
  })
}

function decideSuggestion(approve) {
  if (suggestion.value?.status !== 'PENDING' || (approve && !suggestion.value.applicable)) return
  return withSuggestion(async active => {
    const id = suggestion.value.suggestionId
    const planId = plan.value.planId
    await auth.request(`/ai/plan-suggestions/${id}/${approve ? 'approve' : 'reject'}`, {
      method: 'POST', ...(approve ? { body: { expectedVersion: suggestion.value.baseVersion } } : {}),
    })
    if (!active()) return
    suggestion.value = null
    if (suggestions.value) {
      suggestions.value = { ...suggestions.value, content: suggestions.value.content.filter(item => item.suggestionId !== id) }
    }
    suggestionNotice.value = approve ? '변경을 승인했어요.' : '변경 제안을 거절했어요.'
    if (approve) {
      const updated = await auth.request(`/plans/${planId}`)
      if (active()) plan.value = updated
    }
  })
}

watch(() => route.query.planId, () => { page.value = 0 }, { flush: 'sync' })
watch([() => route.query.planId, () => route.query.suggestionId, page], async ([planId, suggestionId, currentPage], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  plan.value = null
  plans.value = null
  error.value = ''
  loading.value = true
  try {
    if (!auth.member) await auth.restore()
    if (!active || !auth.member) return
    if (planId == null) {
      const result = await auth.request('/plans?page=' + currentPage)
      if (active) plans.value = result
    } else {
      if (typeof planId !== 'string' || !/^[1-9]\d*$/.test(planId)) throw new Error('일정 번호가 올바르지 않아요.')
      const result = await auth.request('/plans/' + planId)
      if (active) {
        plan.value = result
        if (typeof suggestionId === 'string' && /^[1-9]\d*$/.test(suggestionId)) await openSuggestion(suggestionId)
      }
    }
  } catch (cause) {
    if (active) error.value = cause.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <section class="os-app server-trips" aria-label="서버에 저장한 여행 일정">
    <div class="os-toolbar">
      <RouterLink
        class="os-btn os-btn--sm"
        :to="route.query.planId ? '/trips?server=1' : '/trips'"
      >
        <OsIcon name="back" :size="13" />
        {{ route.query.planId ? '서버 일정 목록' : '내 여행' }}
      </RouterLink>
      <RouterLink
        v-if="!route.query.planId"
        class="os-btn os-btn--sm os-btn--ghost"
        :to="{ path: '/trips', query: { view: 'folders' } }"
      >
        이 브라우저의 여행 폴더
      </RouterLink>
      <span class="os-badge os-badge--blue">서버 저장소</span>
      <span v-if="plan" class="os-meta os-mono">#{{ route.query.planId }}</span>
      <div class="os-toolbar__spacer" />
      <RouterLink class="os-btn os-btn--sm" to="/planner">
        <OsIcon name="plus" :size="13" />
        새 일정 만들기
      </RouterLink>
    </div>

    <div class="os-content server-trips__body">
      <div v-if="loading" class="os-empty" role="status">
        <OsIcon name="documents" :size="40" />
        <p>저장한 여행을 불러오는 중이에요.</p>
      </div>

      <p v-else-if="error" class="os-alert" role="alert">{{ error }}</p>

      <div v-else-if="!auth.member" class="os-empty os-panel">
        <OsIcon name="lock" :size="36" />
        <p>서버에 저장한 여행 일정을 보려면 로그인이 필요해요.</p>
        <RouterLink class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: route.fullPath } }">
          로그인하고 일정 보기
        </RouterLink>
      </div>

      <article v-else-if="plan" class="server-trips__doc">
        <header class="os-panel server-trips__doc-head">
          <div>
            <span class="os-kicker">TRAVEL DOCUMENT · KAKAO ROUTE</span>
            <h1 class="os-title">{{ plan.title }}</h1>
            <p class="os-meta os-mono">{{ plan.startDate }} ~ {{ plan.endDate }} · {{ plan.travelerCount }}명</p>
          </div>
          <div class="server-trips__doc-actions">
            <span class="os-badge os-badge--green">{{ plan.days?.length ?? 0 }}일 일정</span>
            <button
              v-if="plan.isOwner"
              type="button"
              class="os-btn os-btn--sm server-trips__vis-btn"
              :class="plan.isPublic ? 'os-btn--primary' : ''"
              :aria-pressed="Boolean(plan.isPublic)"
              :disabled="visibilityBusy"
              :title="plan.isPublic ? '현재 공개 상태 (클릭 시 비공개 전환)' : '현재 비공개 상태 (클릭 시 공개 전환)'"
              @click="togglePlanVisibility"
            >
              <OsIcon :name="plan.isPublic ? 'check' : 'lock'" :size="12" />
              <span>{{ visibilityBusy ? '변경 중...' : plan.isPublic ? '일정 공개 중' : '일정 비공개' }}</span>
            </button>
            <button
              v-if="plan.isOwner || plan.isPublic"
              type="button"
              class="os-btn os-btn--lime os-btn--sm"
              :disabled="shareBusy"
              @click="shareToCommunity"
            >
              <OsIcon name="share" :size="13" />
              <span>{{ shareBusy ? '공유 준비 중...' : '커뮤니티에 공유' }}</span>
            </button>
          </div>
        </header>

        <p v-if="shareError" class="os-alert" role="alert">{{ shareError }}</p>
        <p v-if="mutateError" class="os-alert" role="alert">{{ mutateError }}</p>
        <p v-if="mutateNotice" class="os-alert os-alert--ok" role="status">{{ mutateNotice }}</p>

        <!-- Interactive Block Timeline (Drag Reorder & Cross-Day Move) + Kakao Connected Map -->
        <section v-if="plan.days?.length" class="os-panel server-trips__planner-view" aria-label="여행 일정 지도 및 블록 편집">
          <div class="server-trips__view-bar">
            <div class="os-tabs server-trips__day-tabs" role="tablist" aria-label="여행 일차 (블록을 드래그해 날짜 이동 가능)">
              <button
                v-for="(day, idx) in plan.days"
                :key="day.dayId"
                type="button"
                role="tab"
                class="os-tab server-trips__day-tab"
                :class="{
                  'is-active': activeDayIdx === idx && layoutMode === 'split',
                  'is-drop-ready': draggingBlock && draggingBlock.dayIdx !== idx,
                  'is-drop-hover': dragOverKey === `tab-${day.dayId}`,
                }"
                :aria-selected="activeDayIdx === idx"
                @click="activeDayIdx = idx"
                @dragover="onDragOverTarget($event, `tab-${day.dayId}`)"
                @dragleave="onDragLeaveTarget($event, `tab-${day.dayId}`)"
                @drop="onDropOnDay($event, idx)"
              >
                <span class="os-mono">DAY {{ idx + 1 }}</span>
                <span v-if="day.travelDate" class="os-meta os-mono">{{ String(day.travelDate).slice(5) }}</span>
                <span class="server-trips__tab-count os-mono">{{ day.items?.length || 0 }}</span>
              </button>
            </div>

            <div class="server-trips__mode-controls">
              <div class="server-trips__seg" role="group" aria-label="일정 보기 방식">
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="layoutMode === 'split'"
                  @click="layoutMode = 'split'"
                >
                  일차 + 지도
                </button>
                <button
                  v-if="plan.days.length > 1"
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="layoutMode === 'board'"
                  @click="layoutMode = 'board'"
                >
                  전체 일차 보드
                </button>
              </div>
              <div class="server-trips__seg" role="group" aria-label="지도 경로 범위">
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="mapScope === 'day'"
                  @click="mapScope = 'day'"
                >
                  DAY {{ activeDayIdx + 1 }} 경로
                </button>
                <button
                  v-if="plan.days.length > 1"
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="mapScope === 'all'"
                  @click="mapScope = 'all'"
                >
                  전체 경로
                </button>
              </div>
            </div>
          </div>

          <p v-if="canEditOrder" class="server-trips__drag-hint os-meta">
            <OsIcon name="sparkle" :size="12" />
            <span>
              장소 블록을 클릭하면 지도가 이동하고 길찾기를 바로 열 수 있어요. 드래그해 순서를 바꾸거나
              {{ plan.days.length > 1 ? '위 DAY 탭(또는 전체 일차 보드)으로 날짜를 옮겨 보세요.' : '순서를 자유롭게 정리해 보세요.' }}
            </span>
          </p>

          <!-- Instant Directions / Route Leg Bar -->
          <div v-if="activeNavLeg" class="server-trips__nav-bar" aria-label="선택 구간 길찾기">
            <div class="server-trips__nav-copy">
              <span class="os-badge os-badge--lime">구간 길찾기</span>
              <strong class="server-trips__nav-route">
                {{ activeNavLeg.fromName }}
                <span aria-hidden="true">→</span>
                {{ activeNavLeg.toName }}
              </strong>
              <span v-if="activeNavLeg.distanceText" class="os-badge os-badge--blue os-mono">
                {{ activeNavLeg.distanceText }}
              </span>
            </div>
            <div class="server-trips__nav-actions">
              <button
                v-if="activeNavLeg.total > 1"
                type="button"
                class="os-btn os-btn--sm"
                aria-label="이전 구간"
                @click="stepNavLeg(-1)"
              >‹ 이전</button>
              <button
                v-if="activeNavLeg.total > 1"
                type="button"
                class="os-btn os-btn--sm"
                aria-label="다음 구간"
                @click="stepNavLeg(1)"
              >다음 ›</button>
              <a
                class="os-btn os-btn--sm server-trips__nav-link"
                :href="activeNavLeg.url"
                target="_blank"
                rel="noopener noreferrer"
                title="카카오맵 길찾기"
                aria-label="카카오맵 길찾기"
              >
                <svg class="server-trips__nav-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                  <path d="M10 2.2 17.8 10 10 17.8 2.2 10 10 2.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                  <path d="M7.5 12.5v-2.2a1.3 1.3 0 0 1 1.3-1.3h3.7m0 0-2-2m2 2-2 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
                </svg>
              </a>
            </div>
          </div>

          <!-- MODE A: Split View (Active Day Draggable Blocks + Kakao Connected Map) -->
          <div v-if="layoutMode === 'split'" class="server-trips__map-split">
            <div
              class="server-trips__timeline"
              :class="{ 'is-drop-zone': draggingBlock && draggingBlock.dayIdx !== activeDayIdx && dragOverKey === `day-${activeDay?.dayId}` }"
              @dragover="activeDay && onDragOverTarget($event, `day-${activeDay.dayId}`)"
              @dragleave="activeDay && onDragLeaveTarget($event, `day-${activeDay.dayId}`)"
              @drop="activeDay && onDropOnDay($event, activeDayIdx)"
            >
              <div class="server-trips__timeline-head">
                <h2>
                  DAY {{ String(activeDayIdx + 1).padStart(2, '0') }}
                  · <span class="os-mono">{{ activeDay?.travelDate }}</span>
                </h2>
                <div class="server-trips__timeline-head-right">
                  <span class="os-badge os-badge--blue os-mono">{{ activeDay?.items?.length || 0 }}곳</span>
                  <button
                    v-if="canEditOrder"
                    type="button"
                    class="os-btn os-btn--sm"
                    :aria-expanded="addDrawerOpen"
                    @click="addDrawerOpen = !addDrawerOpen"
                  >
                    <OsIcon name="plus" :size="12" />
                    장소 추가
                  </button>
                </div>
              </div>

              <!-- Compact Inline Add Stop Panel -->
              <div v-if="canEditOrder && addDrawerOpen" class="os-well server-trips__add-box">
                <form class="server-trips__add-form" @submit.prevent="searchAttractionToAdd">
                  <input
                    v-model="addKeyword"
                    class="os-input"
                    type="search"
                    maxlength="100"
                    placeholder="추가할 관광지 이름 검색..."
                  >
                  <button type="submit" class="os-btn os-btn--sm" :disabled="addSearching || !addKeyword.trim()">
                    {{ addSearching ? '검색 중' : '검색' }}
                  </button>
                </form>
                <div v-if="addResults.length" class="server-trips__add-pick">
                  <select v-model="addSelection" class="os-select" aria-label="추가할 관광지 선택">
                    <option v-for="res in addResults" :key="res.attractionId" :value="res.attractionId">
                      {{ res.name }} · {{ res.address }}
                    </option>
                  </select>
                  <button
                    type="button"
                    class="os-btn os-btn--primary os-btn--sm"
                    :disabled="mutateBusy || !addSelection"
                    @click="addAttractionToActiveDay"
                  >
                    DAY {{ activeDayIdx + 1 }}에 추가
                  </button>
                </div>
              </div>

              <TransitionGroup
                v-if="activeDay?.items?.length"
                name="stop-glide"
                tag="ol"
                class="server-trips__stops"
              >
                <li
                  v-for="(item, itemIdx) in activeDay.items"
                  :key="item.itemId"
                  class="server-trips__stop"
                  :class="{
                    'is-selected': selectedStopId === String(item.itemId),
                    'is-draggable': canEditOrder && !isItemLocked(item),
                    'is-dragging': draggingBlock?.itemId === item.itemId,
                    'is-drop-over': dragOverKey === `item-${activeDay.dayId}-${itemIdx}`,
                    'is-just-dropped': droppedAttractionKey === `${activeDayIdx}:${item.attractionId}`,
                  }"
                  :draggable="canEditOrder && !isItemLocked(item) && !mutateBusy"
                  @dragstart="onBlockDragStart($event, activeDayIdx, itemIdx, item)"
                  @dragend="onBlockDragEnd"
                  @dragover.stop="onDragOverTarget($event, `item-${activeDay.dayId}-${itemIdx}`, item.itemId)"
                  @dragleave="onDragLeaveTarget($event, `item-${activeDay.dayId}-${itemIdx}`)"
                  @drop.stop="onDropOnItem($event, activeDayIdx, itemIdx)"
                >
                  <span
                    v-if="canEditOrder && !isItemLocked(item)"
                    class="server-trips__grip"
                    title="드래그해 순서 변경 또는 다른 날짜로 이동"
                    aria-hidden="true"
                  >⋮⋮</span>
                  <button
                    type="button"
                    class="server-trips__stop-btn"
                    @click="selectedStopId = String(item.itemId)"
                  >
                    <span class="server-trips__order os-mono">{{ itemIdx + 1 }}</span>
                    <span class="server-trips__stop-name">{{ item.attractionName }}</span>
                  </button>

                  <div class="server-trips__stop-tools">
                    <a
                      class="os-btn os-btn--sm server-trips__stop-nav"
                      :href="stopDirectionsUrl(item, itemIdx, activeDay.items)"
                      target="_blank"
                      rel="noopener noreferrer"
                      :title="`${item.attractionName} 카카오맵 길찾기`"
                      :aria-label="`${item.attractionName} 카카오맵 길찾기`"
                      @click.stop
                    >
                      <svg class="server-trips__nav-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                        <path d="M10 2.2 17.8 10 10 17.8 2.2 10 10 2.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                        <path d="M7.5 12.5v-2.2a1.3 1.3 0 0 1 1.3-1.3h3.7m0 0-2-2m2 2-2 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
                      </svg>
                    </a>
                    <button
                      type="button"
                      class="os-btn os-btn--ghost os-btn--sm"
                      @click="openStopDetail(item)"
                    >
                      상세
                    </button>
                    <button
                      v-if="canEditOrder && !isItemLocked(item)"
                      type="button"
                      class="os-btn os-btn--ghost os-btn--danger os-btn--sm server-trips__mini-btn"
                      title="일정에서 빼기"
                      aria-label="일정에서 빼기"
                      :disabled="mutateBusy"
                      @click="removeStop(activeDayIdx, item)"
                    >×</button>
                  </div>
                </li>
              </TransitionGroup>
              <div v-else class="server-trips__empty-drop os-meta">
                등록된 장소가 없어요. 다른 날짜의 블록을 여기로 드래그하거나 장소를 추가해 보세요.
              </div>
            </div>

            <div class="server-trips__map-col">
              <TravelMap
                v-model="selectedStopId"
                :stops="mapStops"
                route
                @detail="openMapStopDetail"
              />
            </div>
          </div>

          <!-- MODE B: Multi-Day Drag-and-Drop Board + Kakao Map Below -->
          <div v-else class="server-trips__board-wrap">
            <div class="server-trips__board">
              <section
                v-for="(day, dIdx) in plan.days"
                :key="day.dayId"
                class="server-trips__board-col os-well"
                :class="{
                  'is-active-day': activeDayIdx === dIdx,
                  'is-drop-zone': draggingBlock && draggingBlock.dayIdx !== dIdx && dragOverKey === `day-${day.dayId}`,
                }"
                @dragover="onDragOverTarget($event, `day-${day.dayId}`)"
                @dragleave="onDragLeaveTarget($event, `day-${day.dayId}`)"
                @drop="onDropOnDay($event, dIdx)"
              >
                <header class="server-trips__board-head" @click="activeDayIdx = dIdx">
                  <div>
                    <strong class="os-mono">DAY {{ dIdx + 1 }}</strong>
                    <span v-if="day.travelDate" class="os-meta os-mono">{{ String(day.travelDate).slice(5) }}</span>
                  </div>
                  <span class="os-badge os-badge--blue os-mono">{{ day.items?.length || 0 }}곳</span>
                </header>

                <TransitionGroup
                  v-if="day.items?.length"
                  name="stop-glide"
                  tag="ol"
                  class="server-trips__stops server-trips__stops--board"
                >
                  <li
                    v-for="(item, itemIdx) in day.items"
                    :key="item.itemId"
                    class="server-trips__stop"
                    :class="{
                      'is-selected': selectedStopId === String(item.itemId),
                      'is-draggable': canEditOrder && !isItemLocked(item),
                      'is-dragging': draggingBlock?.itemId === item.itemId,
                      'is-drop-over': dragOverKey === `item-${day.dayId}-${itemIdx}`,
                      'is-just-dropped': droppedAttractionKey === `${dIdx}:${item.attractionId}`,
                    }"
                    :draggable="canEditOrder && !isItemLocked(item) && !mutateBusy"
                    @dragstart="onBlockDragStart($event, dIdx, itemIdx, item)"
                    @dragend="onBlockDragEnd"
                    @dragover.stop="onDragOverTarget($event, `item-${day.dayId}-${itemIdx}`, item.itemId)"
                    @dragleave="onDragLeaveTarget($event, `item-${day.dayId}-${itemIdx}`)"
                    @drop.stop="onDropOnItem($event, dIdx, itemIdx)"
                  >
                    <span v-if="canEditOrder && !isItemLocked(item)" class="server-trips__grip" aria-hidden="true">⋮⋮</span>
                    <button
                      type="button"
                      class="server-trips__stop-btn"
                      @click="activeDayIdx = dIdx; selectedStopId = String(item.itemId)"
                    >
                      <span class="server-trips__order os-mono">{{ itemIdx + 1 }}</span>
                      <span class="server-trips__stop-name">{{ item.attractionName }}</span>
                    </button>
                    <a
                      class="os-btn os-btn--sm server-trips__stop-nav"
                      :href="stopDirectionsUrl(item, itemIdx, day.items)"
                      target="_blank"
                      rel="noopener noreferrer"
                      :title="`${item.attractionName} 카카오맵 길찾기`"
                      :aria-label="`${item.attractionName} 카카오맵 길찾기`"
                      @click.stop
                    >
                      <svg class="server-trips__nav-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                        <path d="M10 2.2 17.8 10 10 17.8 2.2 10 10 2.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                        <path d="M7.5 12.5v-2.2a1.3 1.3 0 0 1 1.3-1.3h3.7m0 0-2-2m2 2-2 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
                      </svg>
                    </a>
                    <button
                      type="button"
                      class="os-btn os-btn--ghost os-btn--sm"
                      @click="openStopDetail(item)"
                    >
                      상세
                    </button>
                  </li>
                </TransitionGroup>
                <div v-else class="server-trips__empty-drop os-meta">
                  여기로 블록을 드래그하세요
                </div>
              </section>
            </div>

            <div class="server-trips__board-map">
              <TravelMap
                v-model="selectedStopId"
                :stops="mapStops"
                route
                @detail="openMapStopDetail"
              />
            </div>
          </div>
        </section>

        <TripExpenses v-if="plan.isOwner" :key="plan.planId" :plan="plan" auto-load />

        <AttractionDetailModal
          :open="detailModalOpen"
          :attraction-id="detailAttractionId"
          :fallback-place="detailFallbackPlace"
          @close="detailModalOpen = false"
        />

        <section class="os-panel server-trips__suggestions" aria-label="날씨 일정 변경 제안">
          <div class="server-trips__suggestions-head">
            <span class="os-kicker">WEATHER SUGGESTIONS</span>
            <button type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions()">
              AI 날씨 변경 제안 보기
            </button>
          </div>
          <p v-if="suggestionBusy" class="os-meta" role="status">제안을 불러오거나 처리하고 있어요.</p>
          <p v-if="suggestionError" class="os-alert" role="alert">{{ suggestionError }}</p>
          <p v-if="suggestionNotice" class="os-alert os-alert--info" role="status">{{ suggestionNotice }}</p>
          <template v-if="suggestions">
            <p v-if="!suggestions.content.length" class="os-meta">승인 대기 중인 제안이 없어요.</p>
            <div v-else class="server-trips__suggestion-list">
              <button
                v-for="item in suggestions.content"
                :key="item.suggestionId"
                type="button"
                class="os-btn os-btn--sm"
                :disabled="suggestionBusy"
                @click="openSuggestion(item.suggestionId)"
              >
                {{ item.reason || '변경 비교 보기' }}
              </button>
            </div>
            <div v-if="suggestions.page || suggestions.hasNext" class="server-trips__pager">
              <button v-if="suggestions.page" type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page - 1)">이전</button>
              <button v-if="suggestions.hasNext" type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page + 1)">다음</button>
            </div>
          </template>
          <div v-if="suggestion" class="os-well server-trips__suggestion-detail">
            <p v-for="change in suggestion.changes" :key="change.itemId">
              {{ change.travelDate }} · {{ change.before?.name }} → {{ change.after?.name }}
            </p>
            <p v-for="forecast in suggestion.weatherEvidence" :key="forecast.attractionId" class="os-meta">
              방문 시간대 강수확률 {{ forecast.precipitationProbability }}%
            </p>
            <p v-if="!suggestion.applicable" class="os-alert">만료됐거나 일정이 변경돼 적용할 수 없어요.</p>
            <div class="server-trips__suggestion-actions">
              <button type="button" class="os-btn os-btn--sm os-btn--lime" :disabled="suggestionBusy || !suggestion.applicable" @click="decideSuggestion(true)">변경 승인</button>
              <button type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy || suggestion.status !== 'PENDING'" @click="decideSuggestion(false)">제안 거절</button>
            </div>
          </div>
        </section>
      </article>

      <div v-else-if="plans" class="server-trips__list-wrap">
        <div class="server-trips__list-head">
          <h1 class="os-heading">서버에 저장한 여행</h1>
          <span class="os-meta os-mono">PAGE {{ page + 1 }}</span>
        </div>

        <PlanManagement />

        <div v-if="!plans.content.length" class="os-empty os-panel">
          <OsIcon name="folder" :size="40" />
          <p>저장한 여행이 없어요.</p>
        </div>

        <div v-else class="os-well server-trips__table-wrap">
          <table class="os-table">
            <thead>
              <tr>
                <th>일정 문서 (클릭 시 길찾기·카카오지도 경로 열기)</th>
                <th>여행 기간</th>
                <th class="server-trips__col-action" aria-label="길찾기" />
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="item in plans.content"
                :key="item.planId"
                class="server-trips__row"
                :class="{ 'is-dragging': draggingPlan?.planId === item.planId }"
                draggable="true"
                @dragstart="onPlanRowDragStart(item, $event)"
                @dragend="onPlanRowDragEnd"
                @click="router.push({ path: '/trips', query: { planId: item.planId } })"
              >
                <td>
                  <RouterLink
                    class="server-trips__link"
                    :to="{ path: '/trips', query: { planId: item.planId } }"
                    draggable="false"
                    @click.stop
                  >
                    <OsIcon name="map" :size="17" />
                    <span>{{ item.title }}</span>
                  </RouterLink>
                </td>
                <td class="os-mono os-meta">{{ item.startDate }} ~ {{ item.endDate }}</td>
                <td class="server-trips__col-action">
                  <span class="server-trips__route-badge" title="길찾기 · 경로 보기" aria-label="길찾기 · 경로 보기">
                    <svg class="server-trips__nav-icon" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                      <path d="M10 2.2 17.8 10 10 17.8 2.2 10 10 2.2Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                      <path d="M7.5 12.5v-2.2a1.3 1.3 0 0 1 1.3-1.3h3.7m0 0-2-2m2 2-2 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
                    </svg>
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div v-if="page || plans.hasNext" class="server-trips__pager">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">이전</button>
          <span class="os-meta os-mono">{{ page + 1 }}페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!plans.hasNext" @click="page++">다음</button>
        </div>
      </div>
    </div>

    <CuteTrashBin
      context-label="일정"
      :dragging="Boolean(draggingPlan || draggingBlock)"
      :dragging-label="draggingPlan?.title || draggingBlock?.item?.attractionName || ''"
      :deleted-label="trashFeedback"
      @drop-item="handleTrashDrop"
    />
  </section>
</template>

<style scoped>
.server-trips__body {
  display: flex;
  flex-direction: column;
  gap: var(--os-s4);
}

.server-trips__doc {
  display: grid;
  gap: var(--os-s4);
}

.server-trips__doc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s3);
  padding: var(--os-s4);
  flex-wrap: wrap;
}

.server-trips__doc-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.server-trips__planner-view {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.server-trips__view-bar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  background: var(--os-sky-50);
  border-bottom: 1px solid var(--os-line-strong);
  padding-right: 10px;
}

.server-trips__day-tabs {
  overflow-x: auto;
  flex-wrap: nowrap;
  border-bottom: 0;
  background: transparent;
  padding-bottom: 0;
  scrollbar-width: none;
  -ms-overflow-style: none;
}

.server-trips__day-tabs::-webkit-scrollbar {
  display: none;
}

.server-trips__day-tab {
  transition: transform var(--os-fast), background var(--os-fast), border-color var(--os-fast);
}

.server-trips__day-tab.is-drop-ready {
  border-style: dashed;
  border-color: var(--os-blue-400);
  background: #eef6ff;
}

.server-trips__day-tab.is-drop-hover {
  background: var(--os-lime-soft);
  border-color: var(--os-blue-600);
  color: var(--os-ink);
}

.server-trips__tab-count {
  display: inline-grid;
  place-items: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--os-sky-100);
  color: var(--os-blue-700);
  font-size: 10.5px;
  font-weight: 700;
}

.server-trips__mode-controls {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 5px 0;
  flex-wrap: wrap;
}

.server-trips__seg {
  display: inline-flex;
  gap: 3px;
}

.server-trips__drag-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  background: #f6fbff;
  border-bottom: 1px solid var(--os-line-soft);
  font-size: 12px;
  color: var(--os-blue-700);
}

.server-trips__map-split {
  display: grid;
  grid-template-columns: minmax(280px, 0.96fr) minmax(0, 1.35fr);
  gap: 14px;
  padding: 14px;
  align-items: start;
}

.server-trips__timeline {
  display: grid;
  gap: 10px;
  min-width: 0;
  padding: 6px;
  border-radius: var(--os-radius);
  border: 1.5px solid transparent;
  transition: border-color var(--os-fast), background var(--os-fast);
}

.server-trips__timeline.is-drop-zone {
  border-color: var(--os-blue-400);
  border-style: dashed;
  background: rgba(230, 244, 255, 0.45);
}

.server-trips__timeline-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.server-trips__timeline-head h2 {
  font-size: var(--os-text-md);
}

.server-trips__timeline-head-right {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.server-trips__add-box {
  display: grid;
  gap: 8px;
  padding: 10px;
  background: var(--os-sky-25);
}

.server-trips__add-form,
.server-trips__add-pick {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.server-trips__add-form .os-input,
.server-trips__add-pick .os-select {
  flex: 1 1 160px;
  min-width: 0;
}

.server-trips__stops {
  position: relative;
  z-index: 1;
  list-style: none;
  display: grid;
  gap: 7px;
}

.server-trips__stop {
  position: relative;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  border: 1.5px solid var(--os-line);
  border-radius: var(--os-radius);
  background: linear-gradient(180deg, #ffffff 0%, #f5faff 100%);
  box-shadow: 0 2px 4px rgba(24, 58, 138, 0.06);
  font-size: var(--os-text-sm);
  will-change: transform;
  transition: border-color var(--os-fast), background var(--os-fast), opacity var(--os-fast), box-shadow var(--os-fast);
}

.stop-glide-move {
  transition: transform 380ms cubic-bezier(0.22, 1, 0.36, 1) !important;
}

.stop-glide-enter-active,
.stop-glide-leave-active {
  transition: opacity 240ms ease, transform 320ms cubic-bezier(0.22, 1, 0.36, 1);
}

.stop-glide-enter-from,
.stop-glide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

.server-trips__stop.is-draggable {
  cursor: grab;
}

.server-trips__stop.is-draggable:active {
  cursor: grabbing;
}

.server-trips__stop.is-selected {
  border-color: var(--os-blue-500);
  background: linear-gradient(180deg, #fcffd8 0%, #f2ffae 100%);
}

.server-trips__stop.is-dragging {
  opacity: 0.45;
}

.server-trips__stop.is-drop-over {
  border-color: #38bdf8;
  background: linear-gradient(135deg, rgba(224, 244, 255, 0.96) 0%, rgba(236, 253, 245, 0.95) 52%, rgba(243, 232, 255, 0.94) 100%);
  box-shadow:
    inset 0 3px 0 #38bdf8,
    0 0 0 2px rgba(56, 189, 248, 0.28);
}

.server-trips__stop.is-just-dropped {
  z-index: 3;
  border-color: #93c5fd;
  background: linear-gradient(135deg, #ffffff 0%, #f1faff 48%, #f7f2ff 100%);
  animation: pastel-drop-card 1020ms cubic-bezier(0.22, 1, 0.36, 1) forwards;
}

.server-trips__stop.is-just-dropped::after {
  content: '';
  position: absolute;
  inset: -6px;
  border-radius: calc(var(--os-radius) + 8px);
  pointer-events: none;
  background: radial-gradient(
    ellipse at 50% 50%,
    rgba(255, 255, 255, 0.96) 0%,
    rgba(198, 238, 255, 0.78) 26%,
    rgba(210, 249, 236, 0.5) 50%,
    rgba(232, 214, 255, 0.24) 74%,
    rgba(255, 255, 255, 0) 100%
  );
  filter: blur(10px);
  z-index: -1;
  animation: pastel-drop-spread 1080ms cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

@keyframes pastel-drop-card {
  0% {
    box-shadow:
      0 0 6px 2px rgba(255, 255, 255, 0.96),
      0 0 18px 4px rgba(186, 230, 253, 0.72),
      0 0 34px 8px rgba(196, 245, 230, 0.42),
      0 0 52px 12px rgba(221, 214, 254, 0.2);
  }
  48% {
    box-shadow:
      0 0 10px 4px rgba(255, 255, 255, 0.7),
      0 0 26px 10px rgba(186, 230, 253, 0.36),
      0 0 46px 16px rgba(216, 180, 254, 0.16);
  }
  100% {
    box-shadow:
      0 0 0 0 rgba(255, 255, 255, 0),
      0 2px 4px rgba(24, 58, 138, 0.06);
  }
}

@keyframes pastel-drop-spread {
  0% {
    opacity: 0.96;
    transform: scale(0.98);
  }
  52% {
    opacity: 0.72;
    transform: scale(1.12, 1.52);
  }
  100% {
    opacity: 0;
    transform: scale(1.26, 2.05);
  }
}

.server-trips__grip {
  color: var(--os-ink-3);
  font-size: 13px;
  letter-spacing: -2px;
  padding-right: 2px;
  user-select: none;
  flex: none;
}

.server-trips__stop-btn {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 2px 0;
  border: 0;
  background: transparent;
  text-align: left;
}

.server-trips__stop-name {
  flex: 1;
  min-width: 0;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.server-trips__stop-tools {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex: none;
}

.server-trips__mini-btn {
  min-width: 24px;
  padding: 0 5px;
  font-weight: 700;
}

.server-trips__empty-drop {
  padding: 18px 12px;
  border: 1.5px dashed var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
  text-align: center;
  font-size: var(--os-text-xs);
}

.server-trips__map-col {
  display: grid;
  gap: 8px;
  min-width: 0;
}

.server-trips__route-strip {
  display: flex;
  align-items: center;
  gap: 5px;
  overflow-x: auto;
  padding: 6px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
}

.server-trips__route-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 8px;
  border: 1px solid var(--os-line);
  border-radius: 999px;
  background: var(--os-white);
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
  flex: none;
}

.server-trips__route-pill.is-active {
  border-color: var(--os-blue-600);
  background: var(--os-lime-soft);
  color: var(--os-ink);
}

.server-trips__route-pill > span:first-child {
  color: var(--os-blue-700);
  font-weight: 800;
}

.server-trips__route-arrow {
  color: var(--os-blue-500);
  font-weight: 800;
  font-size: 12px;
  flex: none;
}

.server-trips__map-status {
  font-size: var(--os-text-xs);
}

/* Multi-day board mode */
.server-trips__board-wrap {
  display: grid;
  gap: 14px;
  padding: 14px;
}

.server-trips__board {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 12px;
  align-items: start;
}

.server-trips__board-col {
  display: grid;
  gap: 10px;
  padding: 10px;
  background: var(--os-sky-25);
  border: 1.5px solid var(--os-line);
  transition: border-color var(--os-fast), background var(--os-fast);
}

.server-trips__board-col.is-active-day {
  border-color: var(--os-blue-400);
  background: #f4faff;
}

.server-trips__board-col.is-drop-zone {
  border-style: dashed;
  border-color: var(--os-blue-600);
  background: rgba(233, 255, 110, 0.22);
}

.server-trips__board-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  cursor: pointer;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--os-line-soft);
}

.server-trips__board-head > div {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
}

.server-trips__board-map {
  display: grid;
  gap: 8px;
}

.server-trips__order {
  display: inline-grid;
  place-items: center;
  width: 21px;
  height: 21px;
  border-radius: var(--os-radius-xs);
  background: var(--os-blue-500);
  color: var(--os-white);
  font-size: 11px;
  font-weight: 800;
  flex: none;
}

.server-trips__list-wrap {
  display: grid;
  gap: var(--os-s3);
}

.server-trips__list-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--os-s2);
}

.server-trips__table-wrap {
  overflow-x: auto;
}

.server-trips__row {
  cursor: grab;
}

.server-trips__row.is-dragging {
  opacity: 0.45;
}

.server-trips__link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: var(--os-ink);
}

.server-trips__link:hover {
  color: var(--os-blue-600);
}

.server-trips__pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--os-s3);
}

.server-trips__suggestions {
  display: grid;
  gap: var(--os-s3);
  padding: var(--os-s4);
}

.server-trips__suggestions-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.server-trips__suggestion-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.server-trips__suggestion-detail {
  display: grid;
  gap: 6px;
  padding: var(--os-s3);
  font-size: var(--os-text-sm);
}

.server-trips__suggestion-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}

.server-trips__nav-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 9px 14px;
  border-bottom: 1px solid var(--os-line);
  background: linear-gradient(90deg, #f3f9ff 0%, #f8fff0 100%);
}

.server-trips__nav-copy {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

.server-trips__nav-route {
  font-size: 13px;
  color: var(--os-ink);
  word-break: keep-all;
}

.server-trips__nav-actions {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.server-trips__nav-link,
.server-trips__stop-nav {
  display: inline-grid;
  place-items: center;
  width: 28px;
  min-width: 28px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: var(--os-radius-sm);
  background: transparent;
  box-shadow: none;
  color: var(--os-blue-700, #1d4ed8);
  line-height: 1;
  text-decoration: none;
  white-space: nowrap;
  transition: background var(--os-fast), transform var(--os-fast), color var(--os-fast);
}

.server-trips__nav-link:hover,
.server-trips__stop-nav:hover {
  border: 0;
  background: rgba(37, 99, 235, 0.12);
  color: #1e40af;
  text-decoration: none;
  transform: scale(1.06);
}

.server-trips__nav-icon {
  width: 18px;
  height: 18px;
  display: block;
}

.server-trips__col-action {
  width: 48px;
  text-align: right;
  white-space: nowrap;
}

.server-trips__route-badge {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: var(--os-radius-sm);
  background: transparent;
  color: var(--os-blue-700, #1d4ed8);
  line-height: 1;
}

@media (max-width: 900px) {
  .server-trips__map-split {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .server-trips__view-bar {
    padding-right: 0;
  }
  .server-trips__mode-controls {
    width: 100%;
    padding: 6px 10px;
    border-top: 1px solid var(--os-line-soft);
    justify-content: space-between;
  }
  .server-trips__stop {
    flex-wrap: wrap;
  }
  .server-trips__stop-tools {
    width: 100%;
    justify-content: flex-end;
    padding-top: 4px;
    border-top: 1px dashed var(--os-line-soft);
  }
}
</style>
