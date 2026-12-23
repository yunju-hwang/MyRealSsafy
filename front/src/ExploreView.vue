<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import TravelMap from './TravelMap.vue'
import AttractionDetailModal from './AttractionDetailModal.vue'
import { useAuth } from './stores/auth'
import { formatTimeLineBreaks, parseAttractionDescription } from './utils/formatAttractionText'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const keyword = ref(String(route.query.keyword || ''))
const region = ref('')
const type = ref('')
const sort = ref('')
const selectedId = ref('')
const modalAttractionId = ref('')
const modalPlace = ref(null)
const focusedMapPlace = ref(null)
const detailModalOpen = ref(false)
const viewMode = ref('details') // 'details' | 'icons' | 'map'
const previousViewMode = ref('details')
const inspectorTab = ref('properties') // 'properties' | 'bookmarks'
const bookmarkSubTab = ref('bookmarks') // 'bookmarks' | 'recommended' | 'nearby'
const bookmarkModalOpen = ref(false)
const sidebarOpen = ref(false)
const expandedProvinceId = ref(null)
const selectionHeading = ref(null)

const recommendedData = ref(null)
const recommendedLoading = ref(false)
const recommendedError = ref('')
const nearbyData = ref(null)
const nearbyPage = ref(0)
const nearbyLoading = ref(false)
const nearbyError = ref('')
let nearbyCoords = null
let discoveryVersion = 0

const sortOptions = [
  { key: 'popular', label: '인기순', patterns: [] },
  { key: 'spot', label: '명소', patterns: ['관광지', '명소'], fallbackId: 12 },
  { key: 'festival', label: '축제·행사', patterns: ['축제', '행사', '공연'], fallbackId: 15 },
  { key: 'culture', label: '문화시설', patterns: ['문화시설', '문화'], fallbackId: 14 },
  { key: 'course', label: '여행코스', patterns: ['여행코스', '코스'], fallbackId: 25 },
  { key: 'leports', label: '레포츠', patterns: ['레포츠', '스포츠'], fallbackId: 28 },
  { key: 'stay', label: '숙박', patterns: ['숙박'], fallbackId: 32 },
  { key: 'shopping', label: '쇼핑', patterns: ['쇼핑'], fallbackId: 38 },
  { key: 'food', label: '음식점', patterns: ['음식점', '음식'], fallbackId: 39 },
]

const regions = ref([])
const types = ref([])
const sortTypeOptions = computed(() => {
  if (types.value.length) {
    return types.value.map(item => ({ value: `type:${item.typeId}`, label: item.typeName }))
  }
  return sortOptions
    .filter(opt => opt.key !== 'popular')
    .map(opt => ({ value: `type:${opt.fallbackId}`, label: opt.label }))
})

const sortSelection = computed({
  get: () => type.value ? `type:${type.value}` : sort.value,
  set: value => {
    const selectedType = types.value.find(item => `type:${item.typeId}` === value)
    if (selectedType) {
      type.value = selectedType.typeId
      sort.value = ''
      return
    }
    if (String(value).startsWith('type:')) {
      type.value = Number(String(value).slice(5)) || ''
      sort.value = ''
      return
    }
    type.value = ''
    sort.value = value
  },
})
const results = ref([])
const total = ref(0)
const page = ref(0)
const hasNext = ref(false)
const loading = ref(true)
const searchError = ref('')
const filterError = ref('')
const detail = ref(null)
const detailError = ref('')
const detailLoading = ref(false)
const rewardPreview = ref(null)
const festivalMatch = ref(null)
const bookmarkBusy = ref(false)
const bookmarkError = ref('')
const bookmarkedIds = ref(new Set())
const togglingBookmarkIds = ref(new Set())
const bookmarksData = ref(null)
const bookmarksPage = ref(0)
const bookmarksLoading = ref(false)
const bookmarksError = ref('')
const linkedId = computed(() => {
  const id = route.query.attractionId
  return typeof id === 'string' && /^[1-9]\d*$/.test(id) ? id : ''
})
const retry = ref(0)

const hasFilters = computed(() => Boolean(keyword.value.trim() || region.value || type.value))
const provinces = computed(() => regions.value.filter(item => item.parentRegionId == null))
const provinceNames = computed(() => new Map(provinces.value.map(item => [item.regionId, item.regionName])))
const regionById = computed(() => new Map(regions.value.map(item => [String(item.regionId), item])))
const subRegionsByParent = computed(() => {
  const map = new Map()
  for (const item of regions.value) {
    if (item.parentRegionId == null) continue
    const key = item.parentRegionId
    if (!map.has(key)) map.set(key, [])
    map.get(key).push(item)
  }
  return map
})
const typeNames = computed(() => new Map(types.value.map(item => [item.typeId, item.typeName])))
const order = computed(() => sort.value || 'popularity,desc')

const ymd = date => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(date)

function addDaysYmd(baseYmd, days) {
  const [y, m, d] = String(baseYmd).split('-').map(Number)
  const dt = new Date(Date.UTC(y, (m || 1) - 1, (d || 1) + days))
  return dt.toISOString().slice(0, 10)
}

const todayYmd = ymd(new Date())
const festivalStartDate = ref(todayYmd)
const festivalEndDate = ref(addDaysYmd(todayYmd, 89))
const maxFestivalEndDate = computed(() => addDaysYmd(festivalStartDate.value || todayYmd, 89))

watch(festivalStartDate, next => {
  const safeStart = !next || next < todayYmd ? todayYmd : next
  if (safeStart !== festivalStartDate.value) {
    festivalStartDate.value = safeStart
    return
  }
  const maxEnd = addDaysYmd(safeStart, 89)
  if (!festivalEndDate.value || festivalEndDate.value < safeStart) {
    festivalEndDate.value = maxEnd
  } else if (festivalEndDate.value > maxEnd) {
    festivalEndDate.value = maxEnd
  }
})

watch(festivalEndDate, next => {
  const minEnd = festivalStartDate.value || todayYmd
  const maxEnd = addDaysYmd(minEnd, 89)
  if (!next || next < minEnd) festivalEndDate.value = minEnd
  else if (next > maxEnd) festivalEndDate.value = maxEnd
})

function formatFestivalDate(value) {
  if (!value) return ''
  return String(value).replace(/-/g, '.')
}

function formatFestivalPeriod(place) {
  if (!place) return '일정 미정'
  const start = place.startDate || place.eventStartDate
  const end = place.endDate || place.eventEndDate
  if (start && end) {
    return start === end
      ? formatFestivalDate(start)
      : `${formatFestivalDate(start)} ~ ${formatFestivalDate(end)}`
  }
  if (start) return `${formatFestivalDate(start)} ~`
  return '일정 확인'
}

function isNumericId(value) {
  return /^[1-9]\d*$/.test(String(value || '').trim())
}

function extractScheduleInfo(text = '') {
  const source = String(text || '')
  if (!source) return { dateRange: '', timeRange: '' }
  const dateMatch = source.match(
    /(\d{4}[.\-/년]\s*\d{1,2}[.\-/월]\s*\d{1,2}일?\s*[~\-–]\s*(?:\d{4}[.\-/년]\s*)?\d{1,2}[.\-/월]\s*\d{1,2}일?)/,
  )
  const timeMatch = source.match(
    /(?:(?:운영|이용|관람|공연|행사|개방)\s*시간\s*[:：]?\s*)?((?:오전|오후)?\s*\d{1,2}\s*[:시]\s*\d{0,2}분?\s*[~\-–]\s*(?:오전|오후)?\s*\d{1,2}\s*[:시]\s*\d{0,2}분?)/,
  )
  return {
    dateRange: dateMatch ? dateMatch[1].replace(/\s+/g, ' ').trim() : '',
    timeRange: timeMatch ? timeMatch[1].replace(/\s+/g, ' ').trim() : '',
  }
}

const inspectorSchedule = computed(() => {
  const text = detail.value?.description || ''
  const parsed = extractScheduleInfo(text)
  const typeLabel = detail.value?.typeName || typeNames.value.get(selectedPlace.value?.typeId) || ''
  const isFestival = /축제|행사|공연/.test(typeLabel) || detail.value?.typeId === 15 || selectedPlace.value?.typeId === 15
  const dateRange = detail.value?.eventStartDate && detail.value?.eventEndDate
    ? `${detail.value.eventStartDate} ~ ${detail.value.eventEndDate}`
    : selectedPlace.value?.startDate && selectedPlace.value?.endDate
      ? `${selectedPlace.value.startDate} ~ ${selectedPlace.value.endDate}`
      : festivalMatch.value?.startDate && festivalMatch.value?.endDate
        ? `${festivalMatch.value.startDate} ~ ${festivalMatch.value.endDate}`
        : parsed.dateRange || (isFestival ? '홈페이지·현장 안내 참고' : '')
  const timeRange = formatTimeLineBreaks(
    detail.value?.operatingHours || detail.value?.useTime || parsed.timeRange
    || (isFestival ? '프로그램별 상이' : ''),
  )
  return { dateRange, timeRange }
})

const inspectorSummary = computed(() => parseAttractionDescription(detail.value?.description || ''))

const selectedPlace = computed(() =>
  results.value.find(item => item.id === selectedId.value)
  || (focusedMapPlace.value && focusedMapPlace.value.id === selectedId.value ? focusedMapPlace.value : null),
)

const activeRegionLabel = computed(() => {
  if (!region.value) return '전체 지역'
  const item = regionById.value.get(String(region.value))
  if (!item) return '지역'
  const parent = provinceNames.value.get(item.parentRegionId)
  return parent ? `${parent} \\ ${item.regionName}` : item.regionName
})

const activeTypeLabel = computed(() => {
  if (!type.value) return ''
  return typeNames.value.get(Number(type.value)) || typeNames.value.get(type.value) || ''
})

const isFestivalFilter = computed(() =>
  Number(type.value) === 15 || /축제|행사|공연/.test(activeTypeLabel.value),
)

const showDateColumn = computed(() =>
  isFestivalFilter.value || results.value.some(item => Boolean(item.startDate || item.eventStartDate)),
)

watch(() => route.query.keyword, value => {
  const next = String(value || '')
  if (next !== keyword.value) keyword.value = next
})

async function loadFilters() {
  filterError.value = ''
  try {
    const [regionItems, typeItems] = await Promise.all([api('/regions'), api('/attraction-types')])
    if (!Array.isArray(regionItems) || !Array.isArray(typeItems)) {
      throw new Error('필터 목록 응답 형식이 올바르지 않습니다.')
    }
    regions.value = regionItems
    types.value = typeItems
  } catch {
    filterError.value = '지역과 관광지 유형을 불러오지 못했어요.'
  }
}
onMounted(loadFilters)

watch([keyword, region, type, sort, festivalStartDate, festivalEndDate], () => { page.value = 0 }, { flush: 'sync' })
watch(
  [keyword, region, type, page, retry, sort, festivalStartDate, festivalEndDate],
  ([query, regionId, typeId, currentPage, , sortOrder, startDate, endDate], _, onCleanup) => {
    let active = true
    loading.value = true
    searchError.value = ''
    results.value = []
    const timer = setTimeout(async () => {
      const festivalMode = Number(typeId) === 15
        || /축제|행사|공연/.test(typeNames.value.get(Number(typeId)) || '')

      if (festivalMode) {
        const safeStart = startDate && startDate >= todayYmd ? startDate : todayYmd
        const maxEnd = addDaysYmd(safeStart, 89)
        const safeEnd = endDate && endDate >= safeStart && endDate <= maxEnd ? endDate : maxEnd
        const fParams = new URLSearchParams({
          startDate: safeStart,
          endDate: safeEnd,
          page: String(currentPage),
          size: '24',
        })
        if (regionId) fParams.set('regionId', String(regionId))
        if (query.trim()) fParams.set('keyword', query.trim())
        try {
          const data = await api('/festivals?' + fParams)
          if (!active) return
          const mapped = (Array.isArray(data?.content) ? data.content : [])
            .map(item => ({
              id: item.attractionId ? String(item.attractionId) : `festival-${item.contentId}`,
              attractionId: item.attractionId ?? null,
              contentId: item.contentId,
              name: item.title,
              typeId: 15,
              typeName: '축제·공연·행사',
              address: item.address || '',
              thumbnailUrl: item.imageUrl || '',
              latitude: item.latitude,
              longitude: item.longitude,
              startDate: item.startDate || '',
              endDate: item.endDate || '',
              bookmarked: item.attractionId ? bookmarkedIds.value.has(String(item.attractionId)) : false,
            }))
            .sort((a, b) => {
              const s = (a.startDate || '9999-12-31').localeCompare(b.startDate || '9999-12-31')
              if (s !== 0) return s
              const e = (a.endDate || '9999-12-31').localeCompare(b.endDate || '9999-12-31')
              if (e !== 0) return e
              return String(a.name || '').localeCompare(String(b.name || ''), 'ko')
            })
          results.value = mapped
          total.value = Number(data?.totalElements ?? mapped.length)
          hasNext.value = Boolean(data?.hasNext)
          loading.value = false
          return
        } catch {
          // Fallback to DB attractions when TourAPI festival endpoint is unavailable
        }
      }

      const params = new URLSearchParams({ page: currentPage, size: 24 })
      if (query.trim()) params.set('keyword', query.trim())
      if (regionId) params.set('regionId', regionId)
      if (typeId) params.set('typeId', typeId)
      params.set('sort', sortOrder || 'popularity,desc')
      try {
        const data = await api('/attractions?' + params)
        if (!active) return
        const mapped = data.content.map(item => ({ ...item, id: String(item.attractionId) }))
        if (festivalMode) {
          mapped.sort((a, b) => {
            const s = (a.startDate || a.eventStartDate || '9999-12-31')
              .localeCompare(b.startDate || b.eventStartDate || '9999-12-31')
            if (s !== 0) return s
            return String(a.name || '').localeCompare(String(b.name || ''), 'ko')
          })
        }
        results.value = mapped
        total.value = data.totalElements
        hasNext.value = data.hasNext
      } catch (error) {
        if (!active) return
        searchError.value = error.message
        hasNext.value = false
      } finally {
        if (active) loading.value = false
      }
    }, 250)
    onCleanup(() => { active = false; clearTimeout(timer) })
  },
  { immediate: true },
)

const activeDetailId = computed(() => modalAttractionId.value || linkedId.value || selectedId.value)

watch(linkedId, value => {
  if (value) {
    modalAttractionId.value = value
    detailModalOpen.value = true
  }
}, { immediate: true })

watch([selectedId, () => auth.member?.memberId], async ([id, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  detail.value = null
  detailError.value = ''
  rewardPreview.value = null
  festivalMatch.value = null
  bookmarkError.value = ''
  detailLoading.value = isNumericId(id)
  if (!isNumericId(id)) return
  try {
    const data = await (memberId == null ? api('/attractions/' + id) : auth.request('/attractions/' + id))
    if (!active) return
    detail.value = data
    if (data?.attractionId != null && typeof data.bookmarked === 'boolean') {
      setBookmarkedId(data.attractionId, data.bookmarked)
    }
    if (memberId != null && import.meta.env.MODE !== 'test') {
      auth.request(`/attractions/${id}/reward`).then(r => { if (active) rewardPreview.value = r }).catch(() => {})
    }
    const typeLabel = data?.typeName || typeNames.value.get(data?.typeId) || ''
    if (import.meta.env.MODE !== 'test' && (/축제|행사|공연/.test(typeLabel) || data?.typeId === 15)) {
      const params = new URLSearchParams({
        startDate: ymd(new Date()),
        endDate: ymd(new Date(Date.now() + 89 * 86400000)),
        page: '0',
        size: '30',
      })
      if (data?.regionId) params.set('regionId', String(data.regionId))
      api('/festivals?' + params)
        .then(res => {
          if (!active || !Array.isArray(res?.content)) return
          const clean = String(data.name || '').replace(/\s+/g, '')
          const hit = res.content.find(item => {
            const t = String(item.title || '').replace(/\s+/g, '')
            return t && clean && (t.includes(clean) || clean.includes(t))
          })
          if (hit) festivalMatch.value = hit
        })
        .catch(() => {})
    }
  } catch (error) {
    if (active) detailError.value = error.message
  } finally {
    if (active) detailLoading.value = false
  }
}, { immediate: true })

async function syncBookmarkedIds() {
  if (!auth.member || import.meta.env.MODE === 'test') {
    bookmarkedIds.value = new Set()
    return
  }
  try {
    const collected = new Set()
    let p = 0
    let res
    do {
      res = await auth.request(`/bookmarks?page=${p++}&size=100`)
      for (const item of res?.content || []) {
        if (item?.attractionId != null) collected.add(String(item.attractionId))
      }
    } while (res?.hasNext && p < 5)
    bookmarkedIds.value = collected
  } catch {
    // Keep existing state on network error
  }
}

function setBookmarkedId(attractionId, bookmarked) {
  const id = String(attractionId || '')
  if (!id) return
  const next = new Set(bookmarkedIds.value)
  if (bookmarked) next.add(id)
  else next.delete(id)
  bookmarkedIds.value = next
}

function isPlaceBookmarked(place) {
  if (!place) return false
  return bookmarkedIds.value.has(String(place.id ?? place.attractionId))
}

async function toggleRowBookmark(place) {
  if (!place) return
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  const id = String(place.id ?? place.attractionId)
  if (!id || togglingBookmarkIds.value.has(id)) return

  const wasBookmarked = bookmarkedIds.value.has(id)
  const nextBusy = new Set(togglingBookmarkIds.value)
  nextBusy.add(id)
  togglingBookmarkIds.value = nextBusy
  setBookmarkedId(id, !wasBookmarked)
  bookmarkError.value = ''

  try {
    await auth.request(`/attractions/${id}/bookmark`, { method: wasBookmarked ? 'DELETE' : 'POST' })
    if (detail.value && String(detail.value.attractionId) === id) {
      detail.value = { ...detail.value, bookmarked: !wasBookmarked }
    }
    if (inspectorTab.value === 'bookmarks' || bookmarkModalOpen.value) {
      loadBookmarks(bookmarksPage.value)
    }
  } catch (error) {
    setBookmarkedId(id, wasBookmarked)
    bookmarkError.value = error.message || '북마크를 변경하지 못했어요.'
  } finally {
    const cleaned = new Set(togglingBookmarkIds.value)
    cleaned.delete(id)
    togglingBookmarkIds.value = cleaned
  }
}

async function loadBookmarks(index = 0) {
  if (!auth.member) {
    bookmarksData.value = null
    return
  }
  bookmarksLoading.value = true
  bookmarksError.value = ''
  try {
    const res = await auth.request(`/bookmarks?page=${index}&size=10`)
    bookmarksData.value = res
    bookmarksPage.value = index
    for (const item of res?.content || []) {
      if (item?.attractionId != null) setBookmarkedId(item.attractionId, true)
    }
  } catch (error) {
    bookmarksError.value = error.message || '북마크 목록을 불러오지 못했어요.'
  } finally {
    bookmarksLoading.value = false
  }
}

watch(() => auth.member?.memberId, memberId => {
  if (memberId != null) {
    syncBookmarkedIds()
    if (inspectorTab.value === 'bookmarks' || bookmarkModalOpen.value) {
      if (bookmarkSubTab.value === 'recommended') loadRecommended()
      else if (bookmarkSubTab.value === 'bookmarks') loadBookmarks(0)
    }
  } else {
    bookmarksData.value = null
    recommendedData.value = null
    bookmarkedIds.value = new Set()
  }
}, { immediate: true })

watch([region, type], () => {
  discoveryVersion++
  recommendedData.value = null
  nearbyData.value = null
  nearbyPage.value = 0
  if (inspectorTab.value === 'bookmarks') {
    if (bookmarkSubTab.value === 'recommended') loadRecommended()
    else if (bookmarkSubTab.value === 'nearby') loadNearby(0)
  }
})

function locateCurrentPosition() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject(new Error('현재 위치를 지원하는 브라우저에서 다시 시도해 주세요.'))
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve(coords),
      () => reject(new Error('현재 위치를 확인하지 못했어요. 브라우저의 위치 권한을 확인해 주세요.')),
      { maximumAge: 0, timeout: 10000 },
    )
  })
}

async function loadRecommended() {
  if (!auth.member) {
    recommendedData.value = null
    return
  }
  const token = ++discoveryVersion
  recommendedLoading.value = true
  recommendedError.value = ''
  try {
    const params = new URLSearchParams({ size: '12' })
    if (region.value) params.set('regionId', String(region.value))
    if (type.value) params.set('typeId', String(type.value))
    const list = await auth.request('/attractions/recommendations?' + params)
    if (token !== discoveryVersion) return
    recommendedData.value = Array.isArray(list) ? list : (list?.content || [])
  } catch (error) {
    if (token === discoveryVersion) {
      recommendedError.value = error.message || '취향 추천 목록을 불러오지 못했어요.'
      recommendedData.value = null
    }
  } finally {
    if (token === discoveryVersion) recommendedLoading.value = false
  }
}

async function loadNearby(index = 0) {
  const token = ++discoveryVersion
  nearbyLoading.value = true
  nearbyError.value = ''
  try {
    if (!index || !nearbyCoords) nearbyCoords = await locateCurrentPosition()
    if (token !== discoveryVersion) return
    const params = new URLSearchParams({
      latitude: String(nearbyCoords.latitude),
      longitude: String(nearbyCoords.longitude),
      radius: '5000',
      page: String(index),
      size: '10',
    })
    if (type.value) params.set('typeId', String(type.value))
    const res = await api('/attractions/nearby?' + params)
    if (token !== discoveryVersion) return
    nearbyData.value = res
    nearbyPage.value = index
  } catch (error) {
    if (token === discoveryVersion) {
      nearbyError.value = error.message || '내 주변 관광지를 불러오지 못했어요.'
      nearbyData.value = null
    }
  } finally {
    if (token === discoveryVersion) nearbyLoading.value = false
  }
}

async function selectBookmarkSubTab(nextTab) {
  bookmarkSubTab.value = nextTab
  if (nextTab === 'bookmarks') {
    if (auth.member) await loadBookmarks(0)
  } else if (nextTab === 'recommended') {
    if (auth.member) await loadRecommended()
  } else if (nextTab === 'nearby') {
    await loadNearby(0)
  }
}

async function openBookmarksPanel() {
  if (window.innerWidth <= 860) {
    bookmarkModalOpen.value = true
  } else {
    inspectorTab.value = 'bookmarks'
  }
  await selectBookmarkSubTab(bookmarkSubTab.value)
}

async function removeBookmarkFromPanel(attractionId) {
  if (!auth.member || bookmarkBusy.value) return
  bookmarkBusy.value = true
  try {
    await auth.request(`/attractions/${attractionId}/bookmark`, { method: 'DELETE' })
    setBookmarkedId(attractionId, false)
    if (detail.value && String(detail.value.attractionId) === String(attractionId)) {
      detail.value = { ...detail.value, bookmarked: false }
    }
    await loadBookmarks(bookmarksPage.value)
  } catch (error) {
    bookmarksError.value = error.message
  } finally {
    bookmarkBusy.value = false
  }
}

async function toggleBookmark() {
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  const current = detail.value
  if (!current || bookmarkBusy.value) return
  bookmarkBusy.value = true
  bookmarkError.value = ''
  try {
    await auth.request(`/attractions/${current.attractionId}/bookmark`, { method: current.bookmarked ? 'DELETE' : 'POST' })
    setBookmarkedId(current.attractionId, !current.bookmarked)
    if (detail.value === current) detail.value = { ...current, bookmarked: !current.bookmarked }
    if (inspectorTab.value === 'bookmarks' || bookmarkModalOpen.value) {
      loadBookmarks(bookmarksPage.value)
    }
  } catch (error) {
    if (detail.value === current) bookmarkError.value = error.message
  } finally {
    bookmarkBusy.value = false
  }
}

function handleModalBookmarkChanged({ attractionId, bookmarked }) {
  setBookmarkedId(attractionId, bookmarked)
  if (detail.value && String(detail.value.attractionId) === String(attractionId)) {
    detail.value = { ...detail.value, bookmarked }
  }
  if (inspectorTab.value === 'bookmarks' || bookmarkModalOpen.value) {
    loadBookmarks(bookmarksPage.value)
  }
}

function openDetailById(id, placeObj = null) {
  const normalized = String(id || '')
  if (!normalized) return
  const fromResults = results.value.find(item => item.id === normalized)
  if (fromResults) {
    selectedId.value = normalized
    modalPlace.value = fromResults
  } else if (placeObj) {
    modalPlace.value = {
      ...placeObj,
      id: String(placeObj.attractionId ?? placeObj.id ?? normalized),
      attractionId: placeObj.attractionId ?? (isNumericId(normalized) ? Number(normalized) : null),
    }
  } else {
    modalPlace.value = null
  }
  modalAttractionId.value = isNumericId(normalized) ? normalized : ''
  detailModalOpen.value = true
}

function closeDetailModal() {
  detailModalOpen.value = false
  modalAttractionId.value = ''
  modalPlace.value = null
  if (linkedId.value) {
    const query = { ...route.query }
    delete query.attractionId
    router.replace({ path: '/explore', query })
  }
}

function setViewMode(nextMode) {
  if (nextMode !== 'map') {
    previousViewMode.value = nextMode
    focusedMapPlace.value = null
  } else if (viewMode.value !== 'map') {
    previousViewMode.value = viewMode.value
  }
  viewMode.value = nextMode
}

function closeMapView() {
  focusedMapPlace.value = null
  viewMode.value = previousViewMode.value === 'icons' ? 'icons' : 'details'
}

function handleShowOnMap(placeData = null) {
  const source = placeData || modalPlace.value || selectedPlace.value
  const targetId = String(
    source?.attractionId ?? source?.id ?? modalAttractionId.value ?? selectedId.value ?? '',
  )
  if (source && targetId) {
    const thumbnail = source.thumbnailUrl || (Array.isArray(source.imageUrls) ? source.imageUrls[0] : '') || ''
    focusedMapPlace.value = {
      ...source,
      id: targetId,
      attractionId: source.attractionId ?? (isNumericId(targetId) ? Number(targetId) : null),
      name: source.name || '',
      address: source.address || '',
      thumbnailUrl: thumbnail,
      latitude: source.latitude != null ? Number(source.latitude) : source.latitude,
      longitude: source.longitude != null ? Number(source.longitude) : source.longitude,
    }
    selectedId.value = targetId
  }
  if (viewMode.value !== 'map') {
    previousViewMode.value = viewMode.value
  }
  viewMode.value = 'map'
  closeDetailModal()
}

function onKeydown(event) {
  if (event.key === 'Escape' && bookmarkModalOpen.value) bookmarkModalOpen.value = false
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))

const mapStops = computed(() => {
  const combined = [...results.value]
  if (
    focusedMapPlace.value
    && !combined.some(item => item.id === focusedMapPlace.value.id)
  ) {
    combined.unshift(focusedMapPlace.value)
  }
  const places = combined.filter(
    item => Number.isFinite(Number(item.latitude)) && Number.isFinite(Number(item.longitude)),
  )
  if (!places.length) return []
  const latitudes = places.map(item => Number(item.latitude))
  const longitudes = places.map(item => Number(item.longitude))
  const north = Math.max(...latitudes)
  const west = Math.min(...longitudes)
  const height = north - Math.min(...latitudes)
  const width = Math.max(...longitudes) - west
  return places.map(item => ({
    ...item,
    latitude: Number(item.latitude),
    longitude: Number(item.longitude),
    description: item.id === (linkedId.value || selectedId.value) && detail.value
      ? [detail.value.address, detail.value.description, detail.value.telephone].filter(Boolean).join(' · ')
      : item.address,
    x: width ? 12 + (Number(item.longitude) - west) / width * 76 : 50,
    y: height ? 15 + (north - Number(item.latitude)) / height * 70 : 50,
  }))
})

watch(results, items => {
  if (focusedMapPlace.value && focusedMapPlace.value.id === selectedId.value) return
  if (!items.some(place => place.id === selectedId.value)) selectedId.value = ''
})

async function selectPlace(place) {
  selectedId.value = place.id
  inspectorTab.value = 'properties'
  modalPlace.value = place
  modalAttractionId.value = isNumericId(place.attractionId ?? place.id)
    ? String(place.attractionId ?? place.id)
    : ''
  detailModalOpen.value = true
  await nextTick()
  const heading = selectionHeading.value
  if (heading && window.innerWidth <= 960) {
    heading.focus({ preventScroll: true })
    heading.scrollIntoView({ block: 'nearest' })
  }
}

function selectProvince(province) {
  const children = subRegionsByParent.value.get(province.regionId) || []
  if (region.value === province.regionId) {
    if (children.length) {
      expandedProvinceId.value = expandedProvinceId.value === province.regionId ? null : province.regionId
    } else {
      region.value = ''
      expandedProvinceId.value = null
    }
  } else {
    region.value = province.regionId
    expandedProvinceId.value = children.length ? province.regionId : null
  }
  sidebarOpen.value = false
}

function toggleProvinceExpand(province) {
  expandedProvinceId.value = expandedProvinceId.value === province.regionId ? null : province.regionId
}

function selectSubRegion(sub) {
  region.value = region.value === sub.regionId ? '' : sub.regionId
  sidebarOpen.value = false
}

function selectType(typeId) {
  sortSelection.value = type.value === typeId ? '' : `type:${typeId}`
  sidebarOpen.value = false
}

function reset() {
  keyword.value = ''
  region.value = ''
  type.value = ''
  sort.value = ''
  festivalStartDate.value = todayYmd
  festivalEndDate.value = addDaysYmd(todayYmd, 89)
  selectedId.value = ''
  focusedMapPlace.value = null
  expandedProvinceId.value = null
}
</script>

<template>
  <div class="os-app explore">
    <!-- Explorer Toolbar -->
    <div class="os-toolbar explore__toolbar">
      <button
        type="button"
        class="os-btn os-btn--sm explore__drawer-toggle"
        :aria-expanded="sidebarOpen"
        aria-controls="explore-sidebar"
        @click="sidebarOpen = !sidebarOpen"
      >
        <OsIcon name="filter" :size="14" />
        <span>폴더</span>
      </button>

      <!-- Breadcrumb / Address Bar -->
      <nav class="explore__address os-well" aria-label="현재 탐색 경로">
        <OsIcon name="folder-open" :size="16" />
        <button type="button" class="explore__crumb" @click="region = ''; type = ''">내 여행지</button>
        <span class="explore__sep" aria-hidden="true">\</span>
        <button type="button" class="explore__crumb" @click="type = ''">{{ activeRegionLabel }}</button>
        <template v-if="activeTypeLabel">
          <span class="explore__sep" aria-hidden="true">\</span>
          <span class="explore__crumb is-current">{{ activeTypeLabel }}</span>
        </template>
        <template v-if="keyword.trim()">
          <span class="explore__sep" aria-hidden="true">\</span>
          <span class="explore__crumb is-current">"{{ keyword.trim() }}"</span>
        </template>
      </nav>

      <!-- Search Box -->
      <form class="explore__search" role="search" aria-label="관광지 검색" @submit.prevent>
        <label class="sr-only" for="explore-keyword-input">관광지 키워드 검색</label>
        <div class="os-search">
          <OsIcon name="search" :size="14" />
          <input
            id="explore-keyword-input"
            v-model="keyword"
            class="os-input explore__search-input"
            type="search"
            maxlength="100"
            placeholder="이름 또는 지역 검색..."
          >
        </div>
        <button
          v-if="hasFilters"
          type="button"
          class="os-btn os-btn--sm"
          title="모든 필터 초기화"
          @click="reset"
        >
          초기화
        </button>
      </form>

      <!-- View Switcher -->
      <div class="explore__views" role="group" aria-label="관광지 보기 방식">
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'details'"
          @click="setViewMode('details')"
        >
          <OsIcon name="list" :size="14" />
          <span>상세 목록</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'icons'"
          @click="setViewMode('icons')"
        >
          <OsIcon name="grid" :size="14" />
          <span>큰 아이콘</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'map'"
          @click="setViewMode('map')"
        >
          <OsIcon name="map" :size="14" />
          <span>지도</span>
        </button>
      </div>
    </div>

    <!-- Sub-toolbar: Sort & Festival Date Range Filter -->
    <div class="os-toolbar explore__subbar">
      <label class="explore__sort-wrap">
        <span class="os-meta explore__sort-label">정렬</span>
        <select
          v-model="sortSelection"
          class="os-select explore__sort"
          aria-label="정렬"
        >
          <option value="">인기순</option>
          <option value="name,asc">이름순</option>
          <option v-for="opt in sortTypeOptions" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </option>
        </select>
      </label>

      <div v-if="isFestivalFilter" class="explore__festival-dates" role="group" aria-label="축제·행사 기간 선택">
        <span class="os-meta explore__sort-label">
          <OsIcon name="calendar" :size="12" />
          <span>행사 기간</span>
        </span>
        <input
          v-model="festivalStartDate"
          type="date"
          class="os-input os-mono explore__date-input"
          :min="todayYmd"
          aria-label="행사 시작일"
        >
        <span class="os-meta" aria-hidden="true">~</span>
        <input
          v-model="festivalEndDate"
          type="date"
          class="os-input os-mono explore__date-input"
          :min="festivalStartDate"
          :max="maxFestivalEndDate"
          aria-label="행사 종료일"
        >
        <span class="os-badge os-badge--lime explore__date-order">날짜 오름차순</span>
      </div>
    </div>

    <!-- 3-Pane Explorer Body -->
    <div class="explore__workspace">
      <!-- Left Sidebar: Drives & Folders -->
      <aside
        id="explore-sidebar"
        class="os-sidebar explore__sidebar"
        :class="{ 'is-open': sidebarOpen }"
        aria-label="지역 및 유형 폴더"
      >
        <div v-if="filterError" class="os-alert explore__filter-error" role="status">
          <span>{{ filterError }}</span>
          <button type="button" class="os-btn os-btn--sm" @click="loadFilters">다시 불러오기</button>
        </div>

        <section class="explore__tree-group">
          <h2 class="os-sidebar__title">지역 드라이브</h2>
          <ul class="os-nav">
            <li>
              <button
                type="button"
                class="os-nav__item"
                :aria-selected="region === ''"
                @click="region = ''; expandedProvinceId = null; sidebarOpen = false"
              >
                <OsIcon name="computer" :size="16" />
                <span>전체 지역</span>
              </button>
            </li>
            <li v-for="prov in provinces" :key="prov.regionId">
              <div class="explore__tree-row">
                <button
                  type="button"
                  class="os-nav__item explore__tree-main"
                  :aria-selected="region === prov.regionId"
                  @click="selectProvince(prov)"
                >
                  <OsIcon
                    :name="region === prov.regionId || expandedProvinceId === prov.regionId ? 'folder-open' : 'folder'"
                    :size="16"
                  />
                  <span class="explore__tree-label">{{ prov.regionName }}</span>
                </button>
                <button
                  v-if="subRegionsByParent.get(prov.regionId)?.length"
                  type="button"
                  class="explore__tree-toggle"
                  :aria-expanded="expandedProvinceId === prov.regionId"
                  :title="expandedProvinceId === prov.regionId ? `${prov.regionName} 상세 지역 접기` : `${prov.regionName} 상세 지역 펼치기`"
                  :aria-label="expandedProvinceId === prov.regionId ? `${prov.regionName} 상세 지역 접기` : `${prov.regionName} 상세 지역 펼치기`"
                  @click.stop="toggleProvinceExpand(prov)"
                >
                  <OsIcon :name="expandedProvinceId === prov.regionId ? 'chevron-up' : 'chevron-down'" :size="12" />
                </button>
              </div>
              <ul
                v-if="expandedProvinceId === prov.regionId && subRegionsByParent.get(prov.regionId)?.length"
                class="os-nav explore__sublist"
              >
                <li class="explore__sublist-head">
                  <button
                    type="button"
                    class="explore__sublist-collapse"
                    :aria-label="`${prov.regionName} 하위 지역 접기`"
                    @click="expandedProvinceId = null"
                  >
                    <OsIcon name="chevron-up" :size="11" />
                    <span>접기</span>
                  </button>
                </li>
                <li v-for="sub in subRegionsByParent.get(prov.regionId)" :key="sub.regionId">
                  <button
                    type="button"
                    class="os-nav__item explore__subitem"
                    :aria-selected="region === sub.regionId"
                    @click="selectSubRegion(sub)"
                  >
                    <OsIcon name="pin" :size="13" />
                    <span>{{ sub.regionName }}</span>
                  </button>
                </li>
              </ul>
            </li>
          </ul>
        </section>
      </aside>

      <!-- Center Main Pane -->
      <section class="explore__main" aria-label="관광지 탐색 목록">
        <div v-if="loading" class="os-empty explore__state" role="status">
          <OsIcon name="explorer" :size="40" />
          <p>관광지를 불러오는 중이에요...</p>
          <div class="os-progress explore__progress" aria-hidden="true">
            <span style="width: 65%" />
          </div>
        </div>

        <div v-else-if="searchError" class="explore__state-pad">
          <div class="os-alert" role="alert">
            <span>{{ searchError }}</span>
            <button type="button" class="os-btn os-btn--sm" @click="retry++">다시 시도</button>
          </div>
        </div>

        <div v-else-if="!results.length && !(viewMode === 'map' && mapStops.length)" class="os-empty explore__state" role="status">
          <OsIcon name="folder" :size="42" />
          <p>조건에 맞는 관광지가 없습니다.</p>
          <button v-if="hasFilters" type="button" class="os-btn os-btn--sm" @click="reset">
            필터 초기화
          </button>
        </div>

        <!-- View 1: Details Table -->
        <div v-else-if="viewMode === 'details'" class="explore__scroll">
          <table class="os-table explore__table">
            <thead>
              <tr>
                <th scope="col">이름</th>
                <th v-if="showDateColumn" scope="col" class="explore__col-date">기간</th>
                <th scope="col" class="explore__col-type">유형</th>
                <th scope="col" class="explore__col-addr">주소</th>
                <th scope="col" class="explore__col-bm" aria-label="북마크">
                  <span class="explore__bm-col-head" title="북마크">
                    <svg viewBox="0 0 24 24" class="explore__star-svg" aria-hidden="true">
                      <path d="M12 3.2l2.75 5.57 6.15.9-4.45 4.34 1.05 6.12L12 17.24l-5.5 2.89 1.05-6.12-4.45-4.34 6.15-.9L12 3.2z" />
                    </svg>
                  </span>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="place in results"
                :key="place.id"
                class="explore__tr"
                :class="{ 'is-selected': selectedId === place.id }"
                :aria-selected="selectedId === place.id"
                tabindex="0"
                @click="selectPlace(place)"
                @keydown.enter.prevent="selectPlace(place)"
                @keydown.space.prevent="selectPlace(place)"
              >
                <td class="explore__cell-name">
                  <div class="explore__cell-name-inner">
                    <img
                      v-if="place.thumbnailUrl"
                      class="explore__mini-thumb"
                      :src="place.thumbnailUrl"
                      alt=""
                      loading="lazy"
                    >
                    <span v-else class="explore__mini-thumb explore__mini-thumb--empty" aria-hidden="true">
                      <OsIcon name="pin" :size="14" />
                    </span>
                    <span class="explore__place-name">{{ place.name }}</span>
                  </div>
                </td>
                <td v-if="showDateColumn" class="explore__col-date">
                  <span class="explore__date-pill os-mono">{{ formatFestivalPeriod(place) }}</span>
                </td>
                <td class="explore__col-type">
                  <span class="os-badge os-badge--blue">{{ typeNames.get(place.typeId) || place.typeName || '관광지' }}</span>
                </td>
                <td class="explore__col-addr os-muted">{{ place.address || '—' }}</td>
                <td class="explore__col-bm" @click.stop>
                  <button
                    v-if="isNumericId(place.attractionId ?? place.id)"
                    type="button"
                    class="explore__row-star"
                    :class="{ 'is-bookmarked': isPlaceBookmarked(place) }"
                    :disabled="togglingBookmarkIds.has(place.id)"
                    :aria-pressed="isPlaceBookmarked(place)"
                    :aria-label="`${place.name} ${isPlaceBookmarked(place) ? '북마크 해제' : '북마크 추가'}`"
                    :title="isPlaceBookmarked(place) ? '북마크 해제' : '북마크 추가'"
                    @click.stop="toggleRowBookmark(place)"
                  >
                    <svg viewBox="0 0 24 24" class="explore__star-svg" aria-hidden="true">
                      <path d="M12 3.2l2.75 5.57 6.15.9-4.45 4.34 1.05 6.12L12 17.24l-5.5 2.89 1.05-6.12-4.45-4.34 6.15-.9L12 3.2z" />
                    </svg>
                  </button>
                  <span v-else class="os-meta">—</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <!-- View 2: Large Icons Grid -->
        <div v-else-if="viewMode === 'icons'" class="explore__scroll explore__grid-wrap">
          <div class="explore__grid">
            <div
              v-for="place in results"
              :key="place.id"
              class="explore__tile"
              :class="{ 'is-selected': selectedId === place.id }"
              role="button"
              tabindex="0"
              :aria-pressed="selectedId === place.id"
              @click="selectPlace(place)"
              @keydown.enter.prevent="selectPlace(place)"
              @keydown.space.prevent="selectPlace(place)"
            >
              <button
                v-if="isNumericId(place.attractionId ?? place.id)"
                type="button"
                class="explore__row-star explore__tile-star"
                :class="{ 'is-bookmarked': isPlaceBookmarked(place) }"
                :disabled="togglingBookmarkIds.has(place.id)"
                :aria-pressed="isPlaceBookmarked(place)"
                :aria-label="`${place.name} ${isPlaceBookmarked(place) ? '북마크 해제' : '북마크 추가'}`"
                :title="isPlaceBookmarked(place) ? '북마크 해제' : '북마크 추가'"
                @click.stop="toggleRowBookmark(place)"
              >
                <svg viewBox="0 0 24 24" class="explore__star-svg" aria-hidden="true">
                  <path d="M12 3.2l2.75 5.57 6.15.9-4.45 4.34 1.05 6.12L12 17.24l-5.5 2.89 1.05-6.12-4.45-4.34 6.15-.9L12 3.2z" />
                </svg>
              </button>
              <span class="explore__tile-media">
                <img v-if="place.thumbnailUrl" :src="place.thumbnailUrl" alt="" loading="lazy">
                <span v-else class="explore__tile-fallback" aria-hidden="true">
                  <OsIcon name="explorer" :size="32" />
                </span>
              </span>
              <span class="explore__tile-meta">
                <span class="os-badge os-badge--blue">{{ typeNames.get(place.typeId) || place.typeName || '관광지' }}</span>
                <strong class="explore__tile-name">{{ place.name }}</strong>
                <span v-if="showDateColumn" class="explore__tile-date os-mono">
                  <OsIcon name="calendar" :size="11" />
                  <span>{{ formatFestivalPeriod(place) }}</span>
                </span>
                <small class="explore__tile-addr">{{ place.address || '주소 정보 없음' }}</small>
              </span>
            </div>
          </div>
        </div>

        <!-- View 3: Map View -->
        <div v-else class="explore__map-pane">
          <div class="explore__map-bar">
            <div class="explore__map-bar-info">
              <OsIcon name="map" :size="14" />
              <strong>지도 보기</strong>
              <span v-if="focusedMapPlace?.name || selectedPlace?.name" class="os-badge os-badge--blue explore__map-place-pill">
                {{ focusedMapPlace?.name || selectedPlace?.name }}
              </span>
            </div>
            <button
              type="button"
              class="os-btn os-btn--sm explore__map-close"
              title="지도 닫기"
              aria-label="지도 닫기"
              @click="closeMapView"
            >
              <OsIcon name="close" :size="13" />
              <span>닫기</span>
            </button>
          </div>
          <TravelMap
            v-model="selectedId"
            class="explore__map-viewer"
            :stops="mapStops"
            map-label="관광지 위치 개략도"
            @detail="stop => stop && openDetailById(stop.attractionId ?? stop.id, stop)"
          />
        </div>

        <!-- Pagination -->
        <nav
          v-if="!loading && !searchError && (page > 0 || hasNext)"
          class="explore__pager"
          aria-label="관광지 검색 페이지"
        >
          <button type="button" class="os-btn os-btn--sm" :disabled="page === 0" @click="page--">
            <OsIcon name="back" :size="13" />
            <span>이전</span>
          </button>
          <span class="os-mono explore__page-num">{{ page + 1 }} 페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!hasNext" @click="page++">
            <span>다음</span>
            <OsIcon name="forward" :size="13" />
          </button>
        </nav>
      </section>

      <!-- Right Pane: Properties & Bookmarks Inspector -->
      <aside class="explore__inspector" aria-label="선택한 관광지 속성 및 북마크">
        <div class="explore__inspector-head">
          <div class="explore__inspector-tabs" role="tablist" aria-label="속성 패널 전환">
            <button
              type="button"
              role="tab"
              class="explore__inspector-tab"
              :class="{ 'is-active': inspectorTab === 'properties' }"
              :aria-selected="inspectorTab === 'properties'"
              @click="inspectorTab = 'properties'"
            >
              <OsIcon name="info" :size="13" />
              <span>속성</span>
            </button>
            <button
              type="button"
              role="tab"
              class="explore__inspector-tab"
              :class="{ 'is-active': inspectorTab === 'bookmarks' }"
              :aria-selected="inspectorTab === 'bookmarks'"
              @click="openBookmarksPanel"
            >
              <OsIcon name="star" :size="13" />
              <span>북마크</span>
              <span v-if="bookmarksData?.totalElements != null" class="os-mono explore__tab-count">
                {{ bookmarksData.totalElements }}
              </span>
            </button>
          </div>
          <button
            v-if="inspectorTab === 'properties' && selectedPlace"
            type="button"
            class="os-btn os-btn--ghost os-btn--sm explore__close-btn"
            aria-label="선택 해제"
            @click="selectedId = ''"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </div>

        <div class="explore__inspector-body">
          <!-- Tab 2: Bookmarks + Recommended + Nearby Panel -->
          <template v-if="inspectorTab === 'bookmarks'">
            <div class="explore__bm-subtabs" role="tablist" aria-label="북마크 및 추천 탐색">
              <button
                type="button"
                role="tab"
                class="os-btn os-btn--sm explore__bm-subtab"
                :class="{ 'is-active': bookmarkSubTab === 'bookmarks' }"
                :aria-selected="bookmarkSubTab === 'bookmarks'"
                @click="selectBookmarkSubTab('bookmarks')"
              >
                <OsIcon name="star" :size="12" />
                <span>북마크</span>
              </button>
              <button
                type="button"
                role="tab"
                class="os-btn os-btn--sm explore__bm-subtab"
                :class="{ 'is-active': bookmarkSubTab === 'recommended' }"
                :aria-selected="bookmarkSubTab === 'recommended'"
                @click="selectBookmarkSubTab('recommended')"
              >
                <OsIcon name="sparkle" :size="12" />
                <span>취향 추천</span>
              </button>
              <button
                type="button"
                role="tab"
                class="os-btn os-btn--sm explore__bm-subtab"
                :class="{ 'is-active': bookmarkSubTab === 'nearby' }"
                :aria-selected="bookmarkSubTab === 'nearby'"
                @click="selectBookmarkSubTab('nearby')"
              >
                <OsIcon name="location" :size="12" />
                <span>내 주변</span>
              </button>
            </div>

            <!-- Sub-tab A: 북마크 -->
            <template v-if="bookmarkSubTab === 'bookmarks'">
              <div v-if="!auth.member" class="explore__inspector-empty">
                <OsIcon name="star" :size="34" />
                <strong>로그인이 필요해요</strong>
                <p>로그인하면 찜한 관광지를 즐겨찾기처럼 모아볼 수 있어요.</p>
                <RouterLink class="os-btn os-btn--primary os-btn--sm" :to="{ path: '/login', query: { next: route.fullPath } }">
                  로그인하기
                </RouterLink>
              </div>
              <div v-else-if="bookmarksLoading" class="explore__inspector-empty" role="status">
                <p>북마크 목록을 불러오는 중이에요...</p>
              </div>
              <div v-else-if="bookmarksError" class="os-alert" role="alert">
                <span>{{ bookmarksError }}</span>
                <button type="button" class="os-btn os-btn--sm" @click="loadBookmarks(bookmarksPage)">다시 시도</button>
              </div>
              <div v-else-if="!bookmarksData?.content?.length" class="explore__inspector-empty">
                <OsIcon name="star" :size="34" />
                <strong>찜한 관광지가 없어요</strong>
                <p>마음에 드는 관광지를 찜해두면 여기에 즐겨찾기로 표시됩니다.</p>
              </div>
              <div v-else class="explore__bm-panel">
                <ul class="explore__bm-list">
                  <li v-for="item in bookmarksData.content" :key="item.attractionId" class="explore__bm-item">
                    <button type="button" class="explore__bm-main" @click="openDetailById(item.attractionId, item)">
                      <img v-if="item.thumbnailUrl" class="explore__bm-thumb" :src="item.thumbnailUrl" alt="" loading="lazy">
                      <span v-else class="explore__bm-thumb explore__bm-thumb--empty" aria-hidden="true">
                        <OsIcon name="star" :size="14" />
                      </span>
                      <span class="explore__bm-copy">
                        <strong>{{ item.name }}</strong>
                        <small class="os-meta">{{ item.address || '주소 정보 없음' }}</small>
                      </span>
                    </button>
                    <button
                      type="button"
                      class="os-btn os-btn--ghost os-btn--sm explore__bm-remove"
                      title="북마크 해제"
                      aria-label="북마크 해제"
                      :disabled="bookmarkBusy"
                      @click="removeBookmarkFromPanel(item.attractionId)"
                    >
                      <OsIcon name="close" :size="12" />
                    </button>
                  </li>
                </ul>

                <nav v-if="bookmarksPage > 0 || bookmarksData.hasNext" class="explore__bm-pager" aria-label="북마크 페이지">
                  <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksPage || bookmarksLoading" @click="loadBookmarks(bookmarksPage - 1)">이전</button>
                  <span class="os-mono os-meta">{{ bookmarksPage + 1 }}p</span>
                  <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksData.hasNext || bookmarksLoading" @click="loadBookmarks(bookmarksPage + 1)">다음</button>
                </nav>
              </div>
            </template>

            <!-- Sub-tab B: 취향 추천 -->
            <template v-else-if="bookmarkSubTab === 'recommended'">
              <div v-if="!auth.member" class="explore__inspector-empty">
                <OsIcon name="sparkle" :size="34" />
                <strong>로그인이 필요해요</strong>
                <p>로그인하면 내 여행 취향에 맞는 관광지를 추천받을 수 있어요.</p>
                <RouterLink class="os-btn os-btn--primary os-btn--sm" :to="{ path: '/login', query: { next: route.fullPath } }">
                  로그인하기
                </RouterLink>
              </div>
              <div v-else-if="recommendedLoading" class="explore__inspector-empty" role="status">
                <p>취향 추천 관광지를 불러오는 중이에요...</p>
              </div>
              <div v-else-if="recommendedError" class="os-alert" role="alert">
                <span>{{ recommendedError }}</span>
                <button type="button" class="os-btn os-btn--sm" @click="loadRecommended()">다시 시도</button>
              </div>
              <div v-else-if="!recommendedData?.length" class="explore__inspector-empty">
                <OsIcon name="sparkle" :size="34" />
                <strong>추천 관광지가 없어요</strong>
                <p>여행 유형 테스트를 완료하거나 다른 지역 조건으로 찾아보세요.</p>
              </div>
              <div v-else class="explore__bm-panel">
                <ul class="explore__bm-list">
                  <li v-for="item in recommendedData" :key="'rec-' + item.attractionId" class="explore__bm-item">
                    <button type="button" class="explore__bm-main explore__rec-item" @click="openDetailById(item.attractionId, item)">
                      <img v-if="item.thumbnailUrl" class="explore__bm-thumb" :src="item.thumbnailUrl" alt="" loading="lazy">
                      <span v-else class="explore__bm-thumb explore__bm-thumb--empty" aria-hidden="true">
                        <OsIcon name="sparkle" :size="14" />
                      </span>
                      <span class="explore__bm-copy">
                        <strong>{{ item.name }}</strong>
                        <small class="os-meta">{{ item.address || '주소 정보 없음' }}</small>
                      </span>
                    </button>
                  </li>
                </ul>
              </div>
            </template>

            <!-- Sub-tab C: 내 주변 -->
            <template v-else>
              <div v-if="nearbyLoading" class="explore__inspector-empty" role="status">
                <p>내 주변 관광지를 찾고 있어요...</p>
              </div>
              <div v-else-if="nearbyError" class="os-alert" role="alert">
                <span>{{ nearbyError }}</span>
                <button type="button" class="os-btn os-btn--sm" @click="loadNearby(0)">다시 시도</button>
              </div>
              <div v-else-if="!nearbyData?.content?.length" class="explore__inspector-empty">
                <OsIcon name="location" :size="34" />
                <strong>주변 관광지가 없어요</strong>
                <p>현재 위치 반경 5km 내 관광지를 찾지 못했어요.</p>
                <button type="button" class="os-btn os-btn--sm" @click="loadNearby(0)">다시 찾기</button>
              </div>
              <div v-else class="explore__bm-panel">
                <ul class="explore__bm-list">
                  <li v-for="item in nearbyData.content" :key="'near-' + item.attractionId" class="explore__bm-item">
                    <button type="button" class="explore__bm-main explore__nearby-item" @click="openDetailById(item.attractionId, item)">
                      <img v-if="item.thumbnailUrl" class="explore__bm-thumb" :src="item.thumbnailUrl" alt="" loading="lazy">
                      <span v-else class="explore__bm-thumb explore__bm-thumb--empty" aria-hidden="true">
                        <OsIcon name="location" :size="14" />
                      </span>
                      <span class="explore__bm-copy">
                        <strong>{{ item.name }}</strong>
                        <small class="os-meta">{{ item.address || '주소 정보 없음' }}</small>
                      </span>
                    </button>
                  </li>
                </ul>
                <nav v-if="nearbyPage > 0 || nearbyData.hasNext" class="explore__bm-pager" aria-label="내 주변 페이지">
                  <button type="button" class="os-btn os-btn--sm" :disabled="!nearbyPage || nearbyLoading" @click="loadNearby(nearbyPage - 1)">이전</button>
                  <span class="os-mono os-meta">{{ nearbyPage + 1 }}p</span>
                  <button type="button" class="os-btn os-btn--sm" :disabled="!nearbyData.hasNext || nearbyLoading" @click="loadNearby(nearbyPage + 1)">다음</button>
                </nav>
              </div>
            </template>
          </template>

          <!-- Tab 1: Selected Place Properties -->
          <template v-else-if="selectedPlace">
            <div class="explore__preview os-well">
              <img v-if="selectedPlace.thumbnailUrl" :src="selectedPlace.thumbnailUrl" alt="">
              <div v-else class="explore__preview-empty" aria-hidden="true">
                <OsIcon name="explorer" :size="36" />
              </div>
            </div>

            <div class="explore__prop-header">
              <span class="os-badge os-badge--blue">{{ typeNames.get(selectedPlace.typeId) || '관광지' }}</span>
              <h2 ref="selectionHeading" class="explore__prop-name" tabindex="-1">
                {{ detail?.name || selectedPlace.name }}
              </h2>
            </div>

            <p v-if="detailLoading" class="os-meta" role="status">상세 정보를 불러오는 중이에요...</p>
            <p v-else-if="detailError" class="os-alert" role="alert">{{ detailError }}</p>

            <fieldset class="os-group explore__prop-group">
              <legend>기본 정보</legend>
              <dl class="explore__dl">
                <div>
                  <dt>주소</dt>
                  <dd>{{ detail?.address || selectedPlace.address || '정보 없음' }}</dd>
                </div>
                <div v-if="detail?.telephone">
                  <dt>연락처</dt>
                  <dd class="os-mono">{{ detail.telephone }}</dd>
                </div>
                <div v-if="inspectorSchedule.dateRange">
                  <dt>행사 기간</dt>
                  <dd class="os-mono">{{ inspectorSchedule.dateRange }}</dd>
                </div>
                <div v-if="inspectorSchedule.timeRange">
                  <dt>운영 시간</dt>
                  <dd>{{ inspectorSchedule.timeRange }}</dd>
                </div>
                <div v-if="rewardPreview?.reward">
                  <dt>방문 보상</dt>
                  <dd>
                    <span class="os-badge" :class="rewardPreview.rewardAvailable ? 'os-badge--lime' : 'os-badge--green'">
                      {{ rewardPreview.reward.name }}{{ rewardPreview.rewardAvailable ? ' (첫 방문 지급)' : ' (획득 완료)' }}
                    </span>
                  </dd>
                </div>
              </dl>
            </fieldset>

            <div v-if="inspectorSummary.lead || inspectorSummary.facts.length" class="explore__desc os-well">
              <span class="os-kicker">SUMMARY</span>
              <p v-if="inspectorSummary.lead" class="explore__desc-lead">{{ inspectorSummary.lead }}</p>
              <div v-if="inspectorSummary.facts.length" class="explore__desc-facts">
                <span v-for="fact in inspectorSummary.facts.slice(0, 3)" :key="fact.label" class="os-badge">
                  {{ fact.label }}: {{ fact.value }}
                </span>
              </div>
              <p v-if="inspectorSummary.paragraphs.length" class="explore__desc-more os-meta">
                {{ inspectorSummary.paragraphs[0] }}
              </p>
            </div>

            <div class="explore__prop-actions">
              <button
                type="button"
                class="os-btn os-btn--primary os-btn--block"
                @click="openDetailById(selectedPlace.id)"
              >
                <OsIcon name="info" :size="14" />
                <span>상세 정보 팝업 보기</span>
              </button>
              <button
                v-if="viewMode !== 'map'"
                type="button"
                class="os-btn os-btn--block"
                @click="setViewMode('map')"
              >
                <OsIcon name="map" :size="14" />
                <span>지도에서 위치 보기</span>
              </button>
              <button
                v-else
                type="button"
                class="os-btn os-btn--block"
                @click="closeMapView"
              >
                <OsIcon name="close" :size="13" />
                <span>지도 닫기</span>
              </button>
              <template v-if="detail">
                <button
                  type="button"
                  class="os-btn os-btn--block"
                  :class="{ 'os-btn--lime': detail.bookmarked }"
                  :disabled="bookmarkBusy"
                  :aria-pressed="Boolean(detail.bookmarked)"
                  @click="toggleBookmark"
                >
                  <OsIcon name="star" :size="13" />
                  <span>{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</span>
                </button>
                <p v-if="bookmarkError" class="os-alert" role="alert">{{ bookmarkError }}</p>
              </template>
            </div>
          </template>

          <template v-else>
            <div class="explore__inspector-empty">
              <OsIcon name="folder-open" :size="36" />
              <strong>항목을 선택하세요</strong>
              <p>목록이나 지도에서 관광지를 고르면 상세 속성과 설명이 여기에 표시됩니다.</p>
            </div>
            <fieldset class="os-group explore__prop-group">
              <legend>현재 폴더 요약</legend>
              <dl class="explore__dl">
                <div>
                  <dt>경로</dt>
                  <dd>{{ activeRegionLabel }}</dd>
                </div>
                <div>
                  <dt>유형</dt>
                  <dd>{{ activeTypeLabel || '전체' }}</dd>
                </div>
                <div>
                  <dt>항목 수</dt>
                  <dd class="os-mono">{{ loading ? '...' : total.toLocaleString('ko-KR') + '곳' }}</dd>
                </div>
              </dl>
            </fieldset>
          </template>
        </div>
      </aside>
    </div>

    <!-- Mobile Bookmarks Popup -->
    <div
      v-if="bookmarkModalOpen"
      class="explore__modal-backdrop"
      role="presentation"
      @click.self="bookmarkModalOpen = false"
    >
      <section class="os-subwindow explore__bm-modal" role="dialog" aria-modal="true" aria-label="북마크 즐겨찾기">
        <header class="os-subwindow__bar explore__modal-bar">
          <div class="explore__modal-bar-title">
            <OsIcon name="star" :size="14" />
            <span>내 북마크 즐겨찾기</span>
          </div>
          <button type="button" class="os-btn os-btn--ghost os-btn--sm explore__modal-close" aria-label="북마크 닫기" @click="bookmarkModalOpen = false">
            <OsIcon name="close" :size="13" />
          </button>
        </header>
        <div class="os-subwindow__body explore__modal-body">
          <p v-if="bookmarksLoading" class="os-meta" role="status">북마크를 불러오는 중이에요...</p>
          <p v-else-if="bookmarksError" class="os-alert" role="alert">{{ bookmarksError }}</p>
          <p v-else-if="!bookmarksData?.content?.length" class="os-meta">아직 찜한 관광지가 없어요.</p>
          <ul v-else class="explore__bm-list">
            <li v-for="item in bookmarksData.content" :key="'m-' + item.attractionId" class="explore__bm-item">
              <button type="button" class="explore__bm-main" @click="bookmarkModalOpen = false; openDetailById(item.attractionId)">
                <img v-if="item.thumbnailUrl" class="explore__bm-thumb" :src="item.thumbnailUrl" alt="" loading="lazy">
                <span v-else class="explore__bm-thumb explore__bm-thumb--empty" aria-hidden="true">
                  <OsIcon name="star" :size="14" />
                </span>
                <span class="explore__bm-copy">
                  <strong>{{ item.name }}</strong>
                  <small class="os-meta">{{ item.address || '주소 정보 없음' }}</small>
                </span>
              </button>
              <button
                type="button"
                class="os-btn os-btn--ghost os-btn--sm explore__bm-remove"
                aria-label="북마크 해제"
                :disabled="bookmarkBusy"
                @click="removeBookmarkFromPanel(item.attractionId)"
              >
                <OsIcon name="close" :size="12" />
              </button>
            </li>
          </ul>
          <nav v-if="bookmarksData && (bookmarksPage > 0 || bookmarksData.hasNext)" class="explore__bm-pager">
            <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksPage || bookmarksLoading" @click="loadBookmarks(bookmarksPage - 1)">이전</button>
            <span class="os-mono os-meta">{{ bookmarksPage + 1 }}p</span>
            <button type="button" class="os-btn os-btn--sm" :disabled="!bookmarksData.hasNext || bookmarksLoading" @click="loadBookmarks(bookmarksPage + 1)">다음</button>
          </nav>
        </div>
      </section>
    </div>

    <!-- Shared Attraction Detail Modal Popup -->
    <AttractionDetailModal
      :open="detailModalOpen"
      :attraction-id="activeDetailId"
      :fallback-place="modalPlace || selectedPlace"
      :type-names="typeNames"
      :show-map-action="true"
      @close="closeDetailModal"
      @bookmark-changed="handleModalBookmarkChanged"
      @show-on-map="handleShowOnMap"
    />

    <!-- Bottom Explorer Status Bar -->
    <footer class="os-statusbar explore__statusbar">
      <span role="status">
        {{ loading ? '검색 중...' : searchError ? '검색 실패' : total.toLocaleString('ko-KR') + '개 항목' }}
      </span>
      <span class="os-mono">페이지 {{ page + 1 }} · {{ results.length }}개 표시</span>
      <span v-if="selectedPlace" class="explore__status-sel">선택: {{ selectedPlace.name }}</span>
      <span class="explore__status-credit">사진 출처: 한국관광공사 TourAPI</span>
    </footer>
  </div>
</template>

<style scoped>
.explore {
  background: var(--os-paper);
}

.explore__toolbar {
  gap: 8px;
}

.explore__drawer-toggle {
  display: none;
}

.explore__address {
  display: flex;
  align-items: center;
  gap: 5px;
  flex: 1 1 220px;
  min-width: 0;
  min-height: 30px;
  padding: 2px 8px;
  font-size: var(--os-text-xs);
  overflow: hidden;
  white-space: nowrap;
}

.explore__crumb {
  border: 0;
  background: transparent;
  padding: 2px 4px;
  border-radius: var(--os-radius-xs);
  color: var(--os-ink-2);
  font-size: var(--os-text-xs);
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

button.explore__crumb:hover {
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.explore__crumb.is-current {
  color: var(--os-ink);
  font-weight: 700;
}

.explore__sep {
  color: var(--os-ink-3);
  font-family: var(--os-font-mono);
}

.explore__search {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 0 1 260px;
}

.explore__search .os-search {
  flex: 1;
}

.explore__search-input {
  min-height: 30px;
  padding: 4px 8px 4px 30px;
  font-size: var(--os-text-sm);
}

.explore__views {
  display: inline-flex;
  gap: 4px;
}

.explore__subbar {
  gap: 10px;
  padding-block: 6px;
  flex-wrap: wrap;
}

.explore__festival-dates {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  padding-left: 10px;
  border-left: 1px solid var(--os-line);
}

.explore__festival-dates .explore__sort-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.explore__date-input {
  width: auto;
  min-height: 28px;
  padding: 2px 7px;
  font-size: var(--os-text-xs);
}

.explore__date-order {
  font-size: 10.5px;
}

.explore__sort-wrap {
  display: inline-flex;
  align-items: center;
  flex-wrap: nowrap;
  flex: none;
  gap: 8px;
}

.explore__sort-label {
  flex: none;
  white-space: nowrap;
  writing-mode: horizontal-tb;
  word-break: keep-all;
}

.explore__sort {
  width: auto;
  min-width: 128px;
  flex: none;
  min-height: 28px;
  padding-block: 2px;
  font-size: var(--os-text-xs);
}

.explore__linked {
  margin: 8px 10px 0;
  padding: 12px;
  display: grid;
  gap: 8px;
}

.explore__linked-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.explore__linked-title {
  margin: 0;
  font-size: var(--os-text-base);
}

.explore__linked-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.explore__discovery {
  padding: 8px 10px 0;
}

/* 3-pane explorer layout */
.explore__workspace {
  display: grid;
  grid-template-columns: 224px minmax(0, 1fr) 292px;
  flex: 1;
  min-height: 0;
  position: relative;
}

.explore__sidebar {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.explore__filter-error {
  flex-direction: column;
  gap: 6px;
}

.explore__tree-group {
  display: grid;
  gap: 4px;
}

.explore__tree-row {
  display: flex;
  align-items: center;
  gap: 2px;
}

.explore__tree-main {
  flex: 1;
  min-width: 0;
}

.explore__tree-toggle {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  min-height: 28px;
  padding: 0 6px;
  border: 1px solid transparent;
  border-radius: var(--os-radius-sm);
  background: transparent;
  color: var(--os-ink-2);
  flex: none;
}

.explore__tree-toggle:hover {
  border-color: var(--os-line);
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.explore__tree-label {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__sublist {
  margin-left: 14px;
  padding-left: 8px;
  border-left: 1px solid var(--os-line);
  margin-top: 2px;
}

.explore__sublist-head {
  display: flex;
  align-items: center;
  padding: 2px 2px 5px;
}

.explore__sublist-collapse {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: 100%;
  min-height: 24px;
  padding: 2px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: linear-gradient(180deg, #ffffff 0%, var(--os-sky-50) 100%);
  color: var(--os-blue-700);
  font-size: 11px;
  font-weight: 700;
  transition: background var(--os-fast), border-color var(--os-fast), color var(--os-fast);
}

.explore__sublist-collapse:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.explore__subitem {
  min-height: 28px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

/* Main Pane */
.explore__main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  background: var(--os-white);
}

.explore__scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.explore__state {
  flex: 1;
}

.explore__state-pad {
  padding: 16px;
}

.explore__progress {
  width: 180px;
}

/* Details Table */
.explore__table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
}

.explore__table th,
.explore__table td {
  vertical-align: middle;
  border-bottom: 1px solid var(--os-line-soft);
}

.explore__col-date {
  width: 174px;
  white-space: nowrap;
}

.explore__date-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 7px;
  border: 1px solid var(--os-lime-border);
  border-radius: 999px;
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.explore__col-type {
  width: 108px;
}

.explore__col-coords {
  width: 126px;
}

.explore__tr {
  cursor: pointer;
}

.explore__tr:focus-visible {
  outline: none;
  box-shadow: inset 0 0 0 2px var(--os-blue-400);
}

.explore__tr.is-selected td {
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.explore__tr.is-selected td:first-child {
  box-shadow: inset 3px 0 0 var(--os-blue-500);
}

.explore__cell-name {
  min-width: 0;
}

.explore__cell-name-inner {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.explore__mini-thumb {
  width: 34px;
  height: 24px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  object-fit: cover;
  background: var(--os-sky-50);
  flex: none;
}

.explore__mini-thumb--empty {
  display: grid;
  place-items: center;
  color: var(--os-ink-3);
}

.explore__place-name {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__col-addr {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Large Icons Grid */
.explore__grid-wrap {
  padding: 14px;
}

.explore__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(164px, 1fr));
  gap: 10px;
}

.explore__tile {
  display: flex;
  flex-direction: column;
  padding: 0;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  overflow: hidden;
  transition: border-color var(--os-fast), background var(--os-fast);
}

.explore__tile:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.explore__tile.is-selected {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: 0 0 0 1px var(--os-blue-500);
}

.explore__tile-media {
  display: block;
  width: 100%;
  aspect-ratio: 4 / 3;
  border-bottom: 1px solid var(--os-line-soft);
  background: var(--os-sky-50);
  overflow: hidden;
}

.explore__tile-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.explore__tile-fallback {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  color: var(--os-ink-3);
}

.explore__tile-meta {
  display: grid;
  gap: 4px;
  padding: 8px 9px 10px;
}

.explore__tile-meta .os-badge {
  justify-self: start;
}

.explore__tile-name {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__tile-date {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 1px solid var(--os-lime-border);
  border-radius: var(--os-radius-xs);
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-size: 10px;
  font-weight: 700;
  width: fit-content;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__tile-addr {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Map Pane */
.explore__map-pane {
  flex: 1;
  min-height: 0;
  padding: 10px 12px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.explore__map-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: linear-gradient(180deg, #ffffff 0%, var(--os-sky-50) 100%);
  flex: none;
}

.explore__map-bar-info {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
}

.explore__map-place-pill {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__map-close {
  flex: none;
  gap: 4px;
  border-color: var(--os-line-strong);
  background: var(--os-white);
  color: var(--os-ink);
}

.explore__map-close:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.explore__map-viewer {
  flex: 1;
  min-height: 0;
}

/* Pagination */
.explore__pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 8px 12px;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.explore__page-num {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
  min-width: 72px;
  text-align: center;
}

/* Right Properties Inspector */
.explore__inspector {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.explore__inspector-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 32px;
  padding: 4px 10px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.explore__inspector-title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink-2);
}

.explore__inspector-tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.explore__inspector-tab {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 24px;
  padding: 0 8px;
  border: 1px solid transparent;
  border-radius: var(--os-radius-sm);
  background: transparent;
  color: var(--os-ink-2);
  font-size: var(--os-text-xs);
  font-weight: 700;
}

.explore__inspector-tab:hover {
  background: var(--os-white);
  border-color: var(--os-line);
}

.explore__inspector-tab.is-active {
  background: var(--os-lime-soft);
  border-color: var(--os-lime-border);
  color: var(--os-ink);
}

.explore__tab-count {
  padding: 0 5px;
  border-radius: 999px;
  background: var(--os-white);
  border: 1px solid var(--os-line);
  font-size: 10px;
}

.explore__bm-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.explore__bm-list {
  list-style: none;
  display: grid;
  gap: 6px;
}

.explore__bm-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
}

.explore__bm-item:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.explore__bm-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0;
  border: 0;
  background: transparent;
  text-align: left;
}

.explore__bm-thumb {
  width: 40px;
  height: 30px;
  border-radius: var(--os-radius-xs);
  border: 1px solid var(--os-line);
  object-fit: cover;
  flex: none;
  background: var(--os-sky-50);
}

.explore__bm-thumb--empty {
  display: grid;
  place-items: center;
  color: var(--os-blue-600);
}

.explore__bm-copy {
  display: grid;
  min-width: 0;
}

.explore__bm-copy strong {
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__bm-copy small {
  font-size: 10.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__bm-remove {
  flex: none;
  min-height: 22px;
  padding: 0 5px;
}

.explore__bm-pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}

.explore__bm-modal {
  width: min(440px, 100%);
  max-height: min(80vh, 560px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.explore__close-btn {
  padding: 0 5px;
  min-height: 22px;
}

.explore__inspector-body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.explore__preview {
  overflow: hidden;
  aspect-ratio: 16 / 10;
  background: var(--os-sky-50);
}

.explore__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.explore__preview-empty {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
}

.explore__prop-header {
  display: grid;
  gap: 6px;
}

.explore__prop-header .os-badge {
  justify-self: start;
}

.explore__prop-name {
  font-size: var(--os-text-lg);
  font-weight: 700;
  color: var(--os-ink);
  line-height: 1.3;
}

.explore__prop-group {
  width: 100%;
  min-width: 0;
  margin: 0;
  padding: 10px 12px;
  box-sizing: border-box;
}

.explore__dl {
  margin: 0;
  display: grid;
  gap: 7px;
  font-size: var(--os-text-xs);
}

.explore__dl > div {
  display: grid;
  grid-template-columns: 52px minmax(0, 1fr);
  gap: 8px;
  align-items: baseline;
}

.explore__dl dt {
  color: var(--os-ink-3);
  font-weight: 600;
}

.explore__dl dd {
  margin: 0;
  color: var(--os-ink);
  word-break: break-word;
  overflow-wrap: anywhere;
  white-space: pre-line;
}

.explore__desc {
  width: 100%;
  min-width: 0;
  box-sizing: border-box;
  padding: 10px 12px;
  display: grid;
  gap: 8px;
}

.explore__desc p {
  font-size: var(--os-text-xs);
  line-height: 1.65;
  color: var(--os-ink-2);
  white-space: pre-line;
}

.explore__prop-actions {
  margin-top: auto;
  display: grid;
  gap: 6px;
}

.explore__bm-subtabs {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--os-line-soft);
}

.explore__bm-subtab {
  justify-content: center;
  padding: 0 6px;
  min-height: 28px;
  font-size: 11px;
  white-space: nowrap;
}

.explore__bm-subtab.is-active {
  border-color: var(--os-blue-500);
  background: linear-gradient(180deg, #eff7ff 0%, #dbeeff 100%);
  color: var(--os-blue-700);
  font-weight: 700;
}

/* Detail Modal Popup */
.explore__modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 620;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(17, 34, 71, 0.44);
  backdrop-filter: blur(4px);
}

.explore__modal {
  width: min(740px, 100%);
  max-height: min(86vh, 720px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.explore__modal-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex: none;
}

.explore__modal-bar-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.explore__modal-bar-title span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore__modal-close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.explore__modal-body {
  display: grid;
  gap: 12px;
  overflow: auto;
  padding: 14px 16px;
  background: var(--os-paper);
}

.explore__modal-state {
  padding: 28px 16px;
}

.explore__modal-top {
  display: grid;
  grid-template-columns: minmax(220px, 0.95fr) minmax(0, 1.15fr);
  gap: 14px;
  align-items: start;
}

.explore__modal-media {
  overflow: hidden;
  background: var(--os-sky-50);
  display: grid;
}

.explore__modal-media > img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.explore__modal-thumbs {
  display: flex;
  gap: 4px;
  padding: 6px;
  overflow-x: auto;
  border-top: 1px solid var(--os-line-soft);
  background: var(--os-white);
}

.explore__modal-thumb {
  width: 48px;
  height: 36px;
  padding: 0;
  border: 1.5px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  overflow: hidden;
  flex: none;
}

.explore__modal-thumb.is-active {
  border-color: var(--os-blue-500);
}

.explore__modal-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.explore__modal-summary {
  display: grid;
  gap: 8px;
  min-width: 0;
}

.explore__modal-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.explore__modal-name {
  font-size: var(--os-text-xl);
  color: var(--os-ink);
  line-height: 1.3;
}

.explore__modal-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding-top: 4px;
  border-top: 1px solid var(--os-line-soft);
}

.explore__modal-done {
  margin-left: auto;
}

@media (max-width: 680px) {
  .explore__modal-top {
    grid-template-columns: 1fr;
  }
}

.explore__inspector-empty {
  display: grid;
  place-items: center;
  gap: 6px;
  text-align: center;
  padding: 20px 10px 8px;
  color: var(--os-ink-3);
  font-size: var(--os-text-xs);
}

.explore__inspector-empty strong {
  color: var(--os-ink-2);
  font-size: var(--os-text-sm);
}

/* Status bar */
.explore__statusbar {
  flex-wrap: wrap;
}

.explore__status-sel {
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--os-blue-700);
  font-weight: 600;
}

.explore__status-credit {
  margin-left: auto;
}

.explore__desc-lead {
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.65;
  color: var(--os-ink);
  word-break: keep-all;
  white-space: pre-line;
}

.explore__desc-facts {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.explore__desc-more {
  font-size: 12px;
  line-height: 1.6;
  word-break: keep-all;
  white-space: pre-line;
}

/* Per-place Bookmark Star Column & Tile Overlay */
.explore__col-bm {
  width: 48px;
  text-align: center !important;
  padding-inline: 6px !important;
}

.explore__bm-col-head {
  display: inline-grid;
  place-items: center;
  color: #64748b;
}

.explore__bm-col-head .explore__star-svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.9;
}

.explore__row-star {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: #94a3b8;
  transition: transform 140ms ease, color 140ms ease;
}

.explore__row-star:hover:not(:disabled) {
  color: #92b816;
  background: transparent;
  border: 0;
  transform: scale(1.14);
}

.explore__row-star.is-bookmarked {
  color: var(--os-lime, #e9ff6e);
}

.explore__row-star .explore__star-svg {
  width: 19px;
  height: 19px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.85;
  stroke-linejoin: round;
  transition: fill 160ms ease, stroke 160ms ease, filter 160ms ease;
}

.explore__row-star.is-bookmarked .explore__star-svg {
  fill: var(--os-lime, #e9ff6e);
  stroke: #8eb314;
  filter: drop-shadow(0 0 2px rgba(206, 242, 46, 0.28));
}

.explore__tile {
  position: relative;
  cursor: pointer;
}

.explore__tile-star {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 3;
  background: transparent;
  border: 0;
  box-shadow: none;
}

.explore__tile-star .explore__star-svg {
  filter: drop-shadow(0 1px 3px rgba(15, 23, 42, 0.45));
}

/* Responsive: tablet & mobile */
@media (max-width: 1080px) {
  .explore__workspace {
    grid-template-columns: 200px minmax(0, 1fr) 256px;
  }
  .explore__col-coords {
    display: none;
  }
}

@media (max-width: 860px) {
  .explore__drawer-toggle {
    display: inline-flex;
  }

  .explore__workspace {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: minmax(0, 1fr) auto;
  }

  .explore__sidebar {
    display: none;
    position: absolute;
    inset: 0 auto 0 0;
    width: min(260px, 82vw);
    z-index: 20;
    box-shadow: var(--os-shadow-pop);
  }

  .explore__sidebar.is-open {
    display: flex;
  }

  .explore__inspector {
    border-left: 0;
    border-top: 1px solid var(--os-line-strong);
    max-height: 42vh;
  }

  .explore__col-addr {
    display: none;
  }
}

@media (max-width: 560px) {
  .explore__address {
    flex-basis: 100%;
    order: 3;
  }

  .explore__search {
    flex: 1 1 160px;
  }

  .explore__views span {
    display: none;
  }

  .explore__status-credit {
    display: none;
  }
}
</style>
