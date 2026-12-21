<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import TravelMap from './TravelMap.vue'
import AttractionDiscovery from './AttractionDiscovery.vue'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const keyword = ref(String(route.query.keyword || ''))
const region = ref('')
const type = ref('')
const sort = ref('')
const selectedId = ref('')
const modalAttractionId = ref('')
const detailModalOpen = ref(false)
const activePhotoIndex = ref(0)
const viewMode = ref('details') // 'details' | 'icons' | 'map'
const sidebarOpen = ref(false)
const expandedProvinceId = ref(null)
const selectionHeading = ref(null)
const discoveryRef = ref(null)
const discoveryWrap = ref(null)

const regions = ref([])
const types = ref([])
const sortSelection = computed({
  get: () => type.value ? `type:${type.value}` : sort.value,
  set: value => {
    const selectedType = types.value.find(item => `type:${item.typeId}` === value)
    type.value = selectedType?.typeId ?? ''
    sort.value = selectedType ? '' : value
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
const weatherForecast = ref(null)
const bookmarkBusy = ref(false)
const bookmarkError = ref('')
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

const selectedPlace = computed(() => results.value.find(item => item.id === selectedId.value) || null)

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

watch([keyword, region, type, sort], () => { page.value = 0 }, { flush: 'sync' })
watch([keyword, region, type, page, retry, sort], ([query, regionId, typeId, currentPage, , sortOrder], _, onCleanup) => {
  let active = true
  loading.value = true
  searchError.value = ''
  results.value = []
  const timer = setTimeout(async () => {
    const params = new URLSearchParams({ page: currentPage, size: 24 })
    if (query.trim()) params.set('keyword', query.trim())
    if (regionId) params.set('regionId', regionId)
    if (typeId) params.set('typeId', typeId)
    params.set('sort', sortOrder || 'popularity,desc')
    try {
      const data = await api('/attractions?' + params)
      if (!active) return
      results.value = data.content.map(item => ({ ...item, id: String(item.attractionId) }))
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
}, { immediate: true })

const activeDetailId = computed(() => modalAttractionId.value || linkedId.value || selectedId.value)

const detailImages = computed(() => {
  const urls = Array.isArray(detail.value?.imageUrls) ? detail.value.imageUrls.filter(Boolean) : []
  if (urls.length) return urls
  return selectedPlace.value?.thumbnailUrl ? [selectedPlace.value.thumbnailUrl] : []
})

const safeHomepageUrl = computed(() => {
  const raw = detail.value?.homepageUrl
  if (!raw) return ''
  const hrefMatch = raw.match(/href\s*=\s*["']([^"']+)["']/i)
  const candidate = (hrefMatch ? hrefMatch[1] : raw).trim()
  try {
    const parsed = new URL(candidate)
    return ['http:', 'https:'].includes(parsed.protocol) ? parsed.href : ''
  } catch {
    return ''
  }
})

const environmentLabel = computed(() => {
  const env = detail.value?.environmentType
  if (env === 'INDOOR') return '실내'
  if (env === 'OUTDOOR') return '실외'
  if (env === 'BOTH') return '실내·실외'
  return ''
})

watch(linkedId, value => {
  if (value) {
    modalAttractionId.value = value
    detailModalOpen.value = true
  }
}, { immediate: true })

watch([activeDetailId, () => auth.member?.memberId], async ([id, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  detail.value = null
  detailError.value = ''
  rewardPreview.value = null
  weatherForecast.value = null
  bookmarkError.value = ''
  activePhotoIndex.value = 0
  detailLoading.value = Boolean(id)
  if (!id) return
  try {
    const data = await (memberId == null ? api('/attractions/' + id) : auth.request('/attractions/' + id))
    if (!active) return
    detail.value = data
    if (memberId != null && import.meta.env.MODE !== 'test') {
      auth.request(`/attractions/${id}/reward`).then(r => { if (active) rewardPreview.value = r }).catch(() => {})
      if (Number.isFinite(Number(data?.latitude)) && Number.isFinite(Number(data?.longitude))) {
        auth.request(`/external/weather?latitude=${data.latitude}&longitude=${data.longitude}`)
          .then(w => { if (active) weatherForecast.value = w?.forecasts?.[0] || null })
          .catch(() => {})
      }
    }
  } catch (error) {
    if (active) detailError.value = error.message
  } finally {
    if (active) detailLoading.value = false
  }
}, { immediate: true })

async function toggleBookmark() {
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  const current = detail.value
  if (!current || bookmarkBusy.value) return
  bookmarkBusy.value = true
  bookmarkError.value = ''
  try {
    await auth.request(`/attractions/${current.attractionId}/bookmark`, { method: current.bookmarked ? 'DELETE' : 'POST' })
    if (detail.value === current) detail.value = { ...current, bookmarked: !current.bookmarked }
    discoveryRef.value?.refreshBookmarks()
  } catch (error) {
    if (detail.value === current) bookmarkError.value = error.message
  } finally {
    bookmarkBusy.value = false
  }
}

async function openBookmarkedList() {
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  closeDetailModal()
  await nextTick()
  await discoveryRef.value?.openBookmarks()
  discoveryWrap.value?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
}

function openDetailById(id) {
  const normalized = String(id || '')
  if (!normalized) return
  if (results.value.some(item => item.id === normalized)) selectedId.value = normalized
  modalAttractionId.value = normalized
  detailModalOpen.value = true
}

function closeDetailModal() {
  detailModalOpen.value = false
  modalAttractionId.value = ''
  if (linkedId.value) {
    const query = { ...route.query }
    delete query.attractionId
    router.replace({ path: '/explore', query })
  }
}

function onKeydown(event) {
  if (event.key === 'Escape' && detailModalOpen.value) closeDetailModal()
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))

const mapStops = computed(() => {
  const places = results.value.filter(item => Number.isFinite(item.latitude) && Number.isFinite(item.longitude))
  if (!places.length) return []
  const latitudes = places.map(item => item.latitude)
  const longitudes = places.map(item => item.longitude)
  const north = Math.max(...latitudes)
  const west = Math.min(...longitudes)
  const height = north - Math.min(...latitudes)
  const width = Math.max(...longitudes) - west
  return places.map(item => ({
    ...item,
    description: item.id === (linkedId.value || selectedId.value) && detail.value
      ? [detail.value.address, detail.value.description, detail.value.telephone].filter(Boolean).join(' · ')
      : item.address,
    x: width ? 12 + (item.longitude - west) / width * 76 : 50,
    y: height ? 15 + (north - item.latitude) / height * 70 : 50,
  }))
})

watch(results, items => {
  if (!items.some(place => place.id === selectedId.value)) selectedId.value = ''
})

async function selectPlace(place) {
  selectedId.value = place.id
  modalAttractionId.value = place.id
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

function formatCoords(place) {
  if (!place || !Number.isFinite(place.latitude) || !Number.isFinite(place.longitude)) return '—'
  return `${place.latitude.toFixed(3)}, ${place.longitude.toFixed(3)}`
}

function reset() {
  keyword.value = ''
  region.value = ''
  type.value = ''
  sort.value = ''
  selectedId.value = ''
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
          @click="viewMode = 'details'"
        >
          <OsIcon name="list" :size="14" />
          <span>상세 목록</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'icons'"
          @click="viewMode = 'icons'"
        >
          <OsIcon name="grid" :size="14" />
          <span>큰 아이콘</span>
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'map'"
          @click="viewMode = 'map'"
        >
          <OsIcon name="map" :size="14" />
          <span>지도</span>
        </button>
      </div>
    </div>

    <!-- Sub-toolbar: Sort & Quick Shortcuts -->
    <div class="os-toolbar explore__subbar">
      <label class="explore__sort-wrap">
        <span class="os-meta">정렬</span>
        <select v-model="sortSelection" class="os-select explore__sort" aria-label="정렬">
          <option value="">기본 (인기순)</option>
          <option value="popularity,desc">중심 관광지 우선</option>
          <option value="name,asc">이름순</option>
          <optgroup v-if="types.length" label="관광지 유형">
            <option v-for="item in types" :key="item.typeId" :value="`type:${item.typeId}`">
              {{ item.typeName }}
            </option>
          </optgroup>
        </select>
      </label>
      <span class="os-toolbar__spacer" />
      <RouterLink class="os-btn os-btn--sm" to="/hot-places">핫플레이스</RouterLink>
      <RouterLink class="os-btn os-btn--sm" to="/tourism-updates">공지·관광 소식</RouterLink>
    </div>

    <div ref="discoveryWrap" class="explore__discovery">
      <AttractionDiscovery ref="discoveryRef" :region-id="region" :type-id="type" @select="openDetailById" />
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
                  <span class="explore__tree-count os-mono">{{ subRegionsByParent.get(prov.regionId).length }}</span>
                  <OsIcon :name="expandedProvinceId === prov.regionId ? 'chevron-up' : 'chevron-down'" :size="12" />
                </button>
              </div>
              <ul
                v-if="expandedProvinceId === prov.regionId && subRegionsByParent.get(prov.regionId)?.length"
                class="os-nav explore__sublist"
              >
                <li class="explore__sublist-head">
                  <span class="os-meta">{{ prov.regionName }} 상세 지역</span>
                  <button
                    type="button"
                    class="explore__sublist-collapse"
                    @click="expandedProvinceId = null"
                  >
                    접기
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

        <section class="explore__tree-group">
          <h2 class="os-sidebar__title">관광지 유형</h2>
          <ul class="os-nav">
            <li>
              <button
                type="button"
                class="os-nav__item"
                :aria-selected="type === ''"
                @click="type = ''; sidebarOpen = false"
              >
                <OsIcon name="folder-open" :size="16" />
                <span>전체 유형</span>
              </button>
            </li>
            <li v-for="item in types" :key="item.typeId">
              <button
                type="button"
                class="os-nav__item"
                :aria-selected="type === item.typeId"
                @click="selectType(item.typeId)"
              >
                <OsIcon :name="type === item.typeId ? 'folder-open' : 'folder'" :size="16" />
                <span>{{ item.typeName }}</span>
              </button>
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

        <div v-else-if="!results.length" class="os-empty explore__state" role="status">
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
                <th scope="col" class="explore__col-type">유형</th>
                <th scope="col" class="explore__col-addr">주소</th>
                <th scope="col" class="explore__col-coords">좌표</th>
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
                </td>
                <td class="explore__col-type">
                  <span class="os-badge os-badge--blue">{{ typeNames.get(place.typeId) || '관광지' }}</span>
                </td>
                <td class="explore__col-addr os-muted">{{ place.address || '—' }}</td>
                <td class="explore__col-coords os-mono os-meta">{{ formatCoords(place) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <!-- View 2: Large Icons Grid -->
        <div v-else-if="viewMode === 'icons'" class="explore__scroll explore__grid-wrap">
          <div class="explore__grid">
            <button
              v-for="place in results"
              :key="place.id"
              type="button"
              class="explore__tile"
              :class="{ 'is-selected': selectedId === place.id }"
              :aria-pressed="selectedId === place.id"
              @click="selectPlace(place)"
            >
              <span class="explore__tile-media">
                <img v-if="place.thumbnailUrl" :src="place.thumbnailUrl" alt="" loading="lazy">
                <span v-else class="explore__tile-fallback" aria-hidden="true">
                  <OsIcon name="explorer" :size="32" />
                </span>
              </span>
              <span class="explore__tile-meta">
                <span class="os-badge os-badge--blue">{{ typeNames.get(place.typeId) || '관광지' }}</span>
                <strong class="explore__tile-name">{{ place.name }}</strong>
                <small class="explore__tile-addr">{{ place.address || '주소 정보 없음' }}</small>
              </span>
            </button>
          </div>
        </div>

        <!-- View 3: Map View -->
        <div v-else class="explore__map-pane">
          <TravelMap
            v-model="selectedId"
            class="explore__map-viewer"
            :stops="mapStops"
            map-label="관광지 위치 개략도"
            @update:model-value="id => id && openDetailById(id)"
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

      <!-- Right Pane: Properties Inspector -->
      <aside class="explore__inspector" aria-label="선택한 관광지 속성">
        <div class="explore__inspector-head">
          <span class="explore__inspector-title">
            <OsIcon name="info" :size="14" />
            <span>속성</span>
          </span>
          <button
            v-if="selectedPlace"
            type="button"
            class="os-btn os-btn--ghost os-btn--sm explore__close-btn"
            aria-label="선택 해제"
            @click="selectedId = ''"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </div>

        <div class="explore__inspector-body">
          <template v-if="selectedPlace">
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
                <div>
                  <dt>좌표</dt>
                  <dd class="os-mono">{{ formatCoords(selectedPlace) }}</dd>
                </div>
                <div>
                  <dt>코드</dt>
                  <dd class="os-mono">#{{ selectedPlace.attractionId }}</dd>
                </div>
                <div v-if="rewardPreview?.reward">
                  <dt>방문 보상</dt>
                  <dd>
                    <span class="os-badge" :class="rewardPreview.rewardAvailable ? 'os-badge--lime' : 'os-badge--green'">
                      {{ rewardPreview.reward.name }}{{ rewardPreview.rewardAvailable ? ' (첫 방문 지급)' : ' (획득 완료)' }}
                    </span>
                  </dd>
                </div>
                <div v-if="weatherForecast">
                  <dt>현재 날씨</dt>
                  <dd class="os-mono">
                    {{ weatherForecast.weatherCondition }} · {{ weatherForecast.temperature }}°C · 강수 {{ weatherForecast.precipitationProbability }}%
                  </dd>
                </div>
              </dl>
            </fieldset>

            <div v-if="detail?.description" class="explore__desc os-well">
              <span class="os-kicker">DESCRIPTION</span>
              <p>{{ detail.description }}</p>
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
                @click="viewMode = 'map'"
              >
                <OsIcon name="map" :size="14" />
                <span>지도에서 위치 보기</span>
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
                  <OsIcon name="heart" :size="13" />
                  <span>{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</span>
                </button>
                <button
                  type="button"
                  class="os-btn os-btn--block"
                  @click="openBookmarkedList"
                >
                  <OsIcon name="star" :size="13" />
                  <span>찜한 목록 보기</span>
                </button>
                <RouterLink
                  class="os-btn os-btn--block"
                  :to="{ path: '/records', query: { attractionId: detail.attractionId, tab: 'visits' }, hash: '#visit-check' }"
                >
                  방문 인증
                </RouterLink>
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

    <!-- Attraction Detail Modal Popup (GET /api/v1/attractions/{attractionId}) -->
    <div
      v-if="detailModalOpen && activeDetailId"
      class="explore__modal-backdrop"
      role="presentation"
      @click.self="closeDetailModal"
    >
      <section
        class="os-subwindow explore__modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="attraction-modal-title"
      >
        <header class="os-subwindow__bar explore__modal-bar">
          <div class="explore__modal-bar-title">
            <OsIcon name="explorer" :size="14" />
            <span id="attraction-modal-title">{{ detail?.name || selectedPlace?.name || '관광지 상세 정보' }}</span>
          </div>
          <button
            type="button"
            class="os-btn os-btn--ghost os-btn--sm explore__modal-close"
            aria-label="상세 팝업 닫기"
            @click="closeDetailModal"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </header>

        <div class="os-subwindow__body explore__modal-body">
          <div v-if="detailLoading" class="os-empty explore__modal-state" role="status">
            <OsIcon name="explorer" :size="36" />
            <p>관광지 상세 정보를 불러오는 중이에요...</p>
          </div>

          <div v-else-if="detailError" class="os-alert" role="alert">
            <span>{{ detailError }}</span>
            <button type="button" class="os-btn os-btn--sm" @click="closeDetailModal">닫기</button>
          </div>

          <template v-else-if="detail">
            <div class="explore__modal-top">
              <div class="explore__modal-media os-well">
                <img
                  v-if="detailImages.length"
                  :src="detailImages[activePhotoIndex] || detailImages[0]"
                  :alt="detail.name"
                >
                <div v-else class="explore__preview-empty" aria-hidden="true">
                  <OsIcon name="explorer" :size="44" />
                </div>
                <div v-if="detailImages.length > 1" class="explore__modal-thumbs">
                  <button
                    v-for="(url, idx) in detailImages"
                    :key="url + idx"
                    type="button"
                    class="explore__modal-thumb"
                    :class="{ 'is-active': idx === activePhotoIndex }"
                    :aria-label="`사진 ${idx + 1}`"
                    @click="activePhotoIndex = idx"
                  >
                    <img :src="url" alt="" loading="lazy">
                  </button>
                </div>
              </div>

              <div class="explore__modal-summary">
                <div class="explore__modal-badges">
                  <span class="os-badge os-badge--blue">{{ detail.typeName || typeNames.get(detail.typeId) || '관광지' }}</span>
                  <span v-if="detail.regionName" class="os-badge">{{ detail.regionName }}</span>
                  <span v-if="environmentLabel" class="os-badge os-badge--green">{{ environmentLabel }}</span>
                  <span class="os-badge os-mono">#{{ detail.attractionId }}</span>
                </div>
                <h2 class="explore__modal-name">{{ detail.name }}</h2>

                <fieldset class="os-group explore__prop-group">
                  <legend>상세 정보</legend>
                  <dl class="explore__dl">
                    <div>
                      <dt>주소</dt>
                      <dd>{{ [detail.address, detail.detailAddress].filter(Boolean).join(' ') || '정보 없음' }}</dd>
                    </div>
                    <div v-if="detail.telephone">
                      <dt>연락처</dt>
                      <dd class="os-mono">{{ detail.telephone }}</dd>
                    </div>
                    <div v-if="safeHomepageUrl">
                      <dt>홈페이지</dt>
                      <dd>
                        <a :href="safeHomepageUrl" target="_blank" rel="noopener noreferrer">{{ safeHomepageUrl }}</a>
                      </dd>
                    </div>
                    <div v-if="Number.isFinite(Number(detail.latitude)) && Number.isFinite(Number(detail.longitude))">
                      <dt>좌표</dt>
                      <dd class="os-mono">{{ Number(detail.latitude).toFixed(5) }}, {{ Number(detail.longitude).toFixed(5) }}</dd>
                    </div>
                    <div v-if="rewardPreview?.reward">
                      <dt>방문 보상</dt>
                      <dd>
                        <span class="os-badge" :class="rewardPreview.rewardAvailable ? 'os-badge--lime' : 'os-badge--green'">
                          {{ rewardPreview.reward.name }}{{ rewardPreview.rewardAvailable ? ' (첫 방문 지급)' : ' (획득 완료)' }}
                        </span>
                      </dd>
                    </div>
                    <div v-if="weatherForecast">
                      <dt>현재 날씨</dt>
                      <dd class="os-mono">
                        {{ weatherForecast.weatherCondition }} · {{ weatherForecast.temperature }}°C · 강수 {{ weatherForecast.precipitationProbability }}%
                      </dd>
                    </div>
                  </dl>
                </fieldset>
              </div>
            </div>

            <div v-if="detail.description" class="explore__desc os-well">
              <span class="os-kicker">DESCRIPTION</span>
              <p>{{ detail.description }}</p>
            </div>

            <p v-if="bookmarkError" class="os-alert" role="alert">{{ bookmarkError }}</p>

            <footer class="explore__modal-actions">
              <button
                type="button"
                class="os-btn"
                :class="{ 'os-btn--lime': detail.bookmarked }"
                :disabled="bookmarkBusy"
                :aria-pressed="Boolean(detail.bookmarked)"
                @click="toggleBookmark"
              >
                <OsIcon name="heart" :size="14" />
                <span>{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</span>
              </button>
              <button
                type="button"
                class="os-btn"
                @click="openBookmarkedList"
              >
                <OsIcon name="star" :size="14" />
                <span>찜한 목록 보기</span>
              </button>
              <RouterLink
                class="os-btn os-btn--primary"
                :to="{ path: '/records', query: { attractionId: detail.attractionId, tab: 'visits' }, hash: '#visit-check' }"
                @click="closeDetailModal"
              >
                <OsIcon name="pin" :size="14" />
                <span>방문 인증</span>
              </RouterLink>
              <button
                v-if="selectedPlace && viewMode !== 'map'"
                type="button"
                class="os-btn"
                @click="viewMode = 'map'; closeDetailModal()"
              >
                <OsIcon name="map" :size="14" />
                <span>지도에서 보기</span>
              </button>
              <button type="button" class="os-btn os-btn--ghost explore__modal-done" @click="closeDetailModal">
                닫기
              </button>
            </footer>
          </template>
        </div>
      </section>
    </div>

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
  gap: 8px;
  padding-block: 6px;
}

.explore__sort-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.explore__sort {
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

.explore__tree-count {
  font-size: 10.5px;
  color: var(--os-ink-3);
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
  justify-content: space-between;
  gap: 6px;
  padding: 2px 6px 4px;
  font-size: var(--os-text-xs);
}

.explore__sublist-collapse {
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  background: var(--os-white);
  color: var(--os-blue-700);
  padding: 1px 6px;
  font-size: 11px;
  font-weight: 600;
}

.explore__sublist-collapse:hover {
  background: var(--os-sky-100);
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
  table-layout: fixed;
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
  padding: 12px;
  display: flex;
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
  padding: 10px 12px;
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
}

.explore__desc {
  padding: 10px;
  display: grid;
  gap: 6px;
}

.explore__desc p {
  font-size: var(--os-text-xs);
  line-height: 1.65;
  color: var(--os-ink-2);
}

.explore__prop-actions {
  margin-top: auto;
  display: grid;
  gap: 6px;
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
