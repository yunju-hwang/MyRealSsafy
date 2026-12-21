<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { api } from './api'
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
const carouselIndex = ref(0)
const viewMode = ref('list')
const selectionHeading = ref(null)
const regions = ref([])
const types = ref([])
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
const typeNames = computed(() => new Map(types.value.map(item => [item.typeId, item.typeName])))
const order = computed(() => {
  if (sort.value) return sort.value
  const selected = regions.value.find(item => String(item.regionId) === String(region.value))
  const province = provinces.value.find(item => item.regionId === selected?.parentRegionId) || selected
  return province?.regionCode === '26' ? 'popularity,desc' : 'name,asc'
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

watch([keyword, region, type, order], () => { page.value = 0 }, { flush: 'sync' })
watch([keyword, region, type, page, retry, order], ([query, regionId, typeId, currentPage, , sortOrder], _, onCleanup) => {
  let active = true
  loading.value = true
  searchError.value = ''
  results.value = []
  const timer = setTimeout(async () => {
    const params = new URLSearchParams({ page: currentPage, size: 12 })
    if (query.trim()) params.set('keyword', query.trim())
    if (regionId) params.set('regionId', regionId)
    if (typeId) params.set('typeId', typeId)
    if (sortOrder !== 'name,asc') params.set('sort', sortOrder)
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

watch([() => linkedId.value || selectedId.value, () => auth.member?.memberId], async ([id, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  detail.value = null
  detailError.value = ''
  bookmarkError.value = ''
  detailLoading.value = Boolean(id)
  if (!id) return
  try {
    const data = await (memberId == null ? api('/attractions/' + id) : auth.request('/attractions/' + id))
    if (active) detail.value = data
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
  } catch (error) {
    if (detail.value === current) bookmarkError.value = error.message
  } finally {
    bookmarkBusy.value = false
  }
}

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
const featured = computed(() => results.value[carouselIndex.value])
watch(results, items => {
  carouselIndex.value = 0
  if (!items.some(place => place.id === selectedId.value)) selectedId.value = ''
})

async function select(place) {
  selectedId.value = selectedId.value === place.id ? '' : place.id
  if (!selectedId.value) return
  await nextTick()
  const heading = selectionHeading.value
  if (heading && heading.getBoundingClientRect().top >= window.innerHeight - 100) {
    heading.focus({ preventScroll: true })
    heading.scrollIntoView({ block: 'start' })
  }
}
function navigate(offset) {
  const count = results.value.length
  if (count) carouselIndex.value = (carouselIndex.value + offset + count) % count
}
function offsetFor(index) {
  const count = results.value.length
  const distance = index - carouselIndex.value
  return Math.abs(distance) > count / 2 ? distance - Math.sign(distance) * count : distance
}
async function showDetail() {
  selectedId.value = featured.value.id
  viewMode.value = 'list'
  await nextTick()
  selectionHeading.value?.focus()
}
function reset() {
  keyword.value = ''
  region.value = ''
  type.value = ''
  sort.value = ''
  selectedId.value = ''
}
</script>

<template>
  <div class="explore-page console-explore">
    <div class="console-band explore-command">
      <div><span class="terminal-kicker">DESTINATION RADAR</span><h1>관광지 탐색</h1><p>목록에서 장소를 고르거나 지도의 핀을 눌러 살펴보세요.</p></div>
      <span class="terminal-counter" role="status">{{ loading ? '검색 중' : searchError ? '검색 실패' : total.toLocaleString('ko-KR') + '곳 찾음' }}</span>
      <div class="explore-view-options" role="group" aria-label="관광지 보기 방식">
        <button type="button" :aria-pressed="viewMode === 'list'" @click="viewMode = 'list'">목록·지도 보기</button>
        <button type="button" :aria-pressed="viewMode === 'cards'" @click="viewMode = 'cards'">카드 보기</button>
      </div>
    </div>
    <div class="actions">
      <RouterLink class="secondary" to="/hot-places">핫플레이스</RouterLink>
      <RouterLink class="secondary" to="/tourism-updates">공지·관광 소식</RouterLink>
    </div>
    <section v-if="linkedId" class="panel stack" aria-labelledby="linked-attraction-title">
      <h2 id="linked-attraction-title">{{ detail?.name || '관광지 상세' }}</h2>
      <p v-if="detailLoading" role="status">상세 정보를 불러오는 중이에요.</p>
      <p v-else-if="detailError" role="alert">{{ detailError }}</p>
      <template v-else-if="detail">
        <p v-if="detail.address">{{ detail.address }}</p>
        <p v-if="detail.description">{{ detail.description }}</p>
        <p v-if="detail.telephone">{{ detail.telephone }}</p>
        <RouterLink class="primary" :to="{ path: '/records', query: { attractionId: detail.attractionId, tab: 'visits' }, hash: '#visit-check' }">방문 인증</RouterLink>
        <button type="button" class="secondary" :disabled="bookmarkBusy" :aria-pressed="Boolean(detail.bookmarked)" @click="toggleBookmark">{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</button>
        <p v-if="bookmarkError" role="alert">{{ bookmarkError }}</p>
      </template>
      <RouterLink :to="{ path: '/explore', query: { ...route.query, attractionId: undefined } }">상세 닫기</RouterLink>
    </section>
    <form class="panel explore-filters" role="search" aria-label="관광지 검색" @submit.prevent>
      <label class="field explore-keyword">키워드<input v-model="keyword" type="search" maxlength="100" placeholder="관광지 이름 또는 지역"></label>
      <label class="field">지역<select v-model="region"><option value="">전체</option><option v-for="item in regions" :key="item.regionId" :value="item.regionId">{{ [provinceNames.get(item.parentRegionId), item.regionName].filter(Boolean).join(' · ') }}</option></select></label>
      <label class="field">관광지 유형<select v-model="type"><option value="">전체</option><option v-for="item in types" :key="item.typeId" :value="item.typeId">{{ item.typeName }}</option></select></label>
      <label class="field">정렬<select v-model="sort"><option value="">기본 (부산 선택 시 중심 관광지 우선)</option>
        <option value="popularity,desc">중심 관광지 우선</option><option value="name,asc">이름순</option></select></label>
      <button v-if="hasFilters" type="button" class="explore-reset" @click="reset">필터 초기화</button>
      <div class="explore-quick-regions" role="group" aria-label="지역 빠른 선택">
        <button type="button" class="tp-chip" :aria-pressed="region === ''" @click="region = ''">전체 지역</button>
        <button v-for="item in provinces" :key="item.regionId" type="button" class="tp-chip" :aria-pressed="region === item.regionId" @click="region = region === item.regionId ? '' : item.regionId">{{ item.regionName }}</button>
      </div>
    </form>
    <AttractionDiscovery :region-id="region" :type-id="type"/>

    <p v-if="filterError" role="status">{{ filterError }} <button type="button" @click="loadFilters">필터 다시 불러오기</button></p>
    <p v-if="loading" class="explore-empty" role="status">관광지를 불러오는 중이에요.</p>
    <p v-else-if="searchError" class="explore-empty" role="alert">{{ searchError }} <button type="button" @click="retry++">다시 시도</button></p>
    <section v-else-if="viewMode === 'cards'" class="explore-recommend" aria-label="관광지 사진 카드" @keydown.left.prevent="navigate(-1)" @keydown.right.prevent="navigate(1)">
      <p v-if="!featured" class="explore-empty" role="status">조건에 맞는 관광지가 없습니다.</p>
      <template v-else>
      <div class="explore-gallery">
        <div class="explore-deck">
          <button v-for="(place, index) in results" :key="place.id" type="button" class="explore-photo-card" :aria-pressed="featured.id === place.id" :data-offset="offsetFor(index)" :style="{ '--offset': offsetFor(index), '--distance': Math.abs(offsetFor(index)) }" @click="carouselIndex = index">
            <img :src="place.thumbnailUrl || undefined" alt="" loading="lazy">
            <span class="explore-card-copy"><small>{{ typeNames.get(place.typeId) || '관광지' }}<template v-if="place.address"> · {{ place.address }}</template></small><strong>{{ place.name }}</strong></span>
          </button>
        </div>
        <div v-if="results.length > 1" class="explore-carousel-controls">
          <button class="explore-carousel-arrow" type="button" aria-label="이전 추천 관광지" @click="navigate(-1)">‹</button>
          <div class="explore-carousel-current" aria-live="polite"><strong>{{ featured.name }}</strong><small>{{ carouselIndex + 1 }} / {{ results.length }}</small></div>
          <button class="explore-carousel-arrow" type="button" aria-label="다음 추천 관광지" @click="navigate(1)">›</button>
        </div>
      </div>
      <button type="button" class="primary explore-recommend-action" @click="showDetail">선택한 관광지 상세 보기 →</button>
      </template>
    </section>
    <div v-else class="explore-results">
      <section class="panel explore-list" aria-label="관광지 검색 결과">
        <h2 class="retro-pane-title">검색 결과</h2>
        <button v-for="place in results" :key="place.id" type="button" class="list explore-place" :aria-pressed="selectedId === place.id" @click="select(place)">
          <img :src="place.thumbnailUrl || undefined" alt="" loading="lazy">
          <span><strong>{{ place.name }}</strong><small>{{ typeNames.get(place.typeId) || '관광지' }}<template v-if="place.address"> · {{ place.address }}</template><template v-if="selectedId === place.id"> · 지도 선택됨</template></small></span>
          <span class="explore-row-arrow" aria-hidden="true">›</span>
        </button>
        <p v-if="!results.length" class="explore-empty" role="status">조건에 맞는 관광지가 없습니다.</p>
      </section>
      <section class="panel explore-map" aria-labelledby="explore-map-title">
        <h2 id="explore-map-title" class="retro-pane-title" ref="selectionHeading" tabindex="-1">지역 지도</h2>
        <TravelMap v-model="selectedId" :stops="mapStops" map-label="관광지 위치 개략도"/>
        <template v-if="!linkedId">
          <p v-if="detailLoading" role="status">상세 정보를 불러오는 중이에요.</p>
          <p v-else-if="detailError" role="alert">{{ detailError }}</p>
          <RouterLink v-else-if="detail" :to="{ path: '/explore', query: { ...route.query, attractionId: detail.attractionId } }">관광지 상세 보기 →</RouterLink>
        </template>
      </section>
    </div>
    <nav v-if="!loading && !searchError && (page > 0 || hasNext)" class="explore-carousel-controls" aria-label="관광지 검색 페이지">
      <button type="button" :disabled="page === 0" @click="page--">이전</button>
      <span>{{ page + 1 }} 페이지</span>
      <button type="button" :disabled="!hasNext" @click="page++">다음</button>
    </nav>
    <details class="explore-photo-credits">
      <summary>사진 출처</summary>
      <ul><li>한국관광공사 TourAPI</li></ul>
    </details>
  </div>
</template>

<style scoped>
.explore-filters :is(input, select) { min-height: 42px; }
.explore-filters select { padding-right: 26px; }
.explore-empty { padding: 18px; text-align: center; color: var(--tb-ink); }
.explore-recommend { display: grid; gap: 14px; }
.explore-gallery {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  border-radius: 24px;
  padding: 12px 0 16px;
  background: var(--tb-surface-soft);
}
.explore-deck { position: relative; height: clamp(260px, 34vw, 330px); }
.explore-photo-card {
  --card-gap: clamp(82px, 12vw, 152px);
  position: absolute;
  inset: auto;
  left: 50%;
  top: 22px;
  z-index: calc(4 - var(--distance));
  width: clamp(165px, 20vw, 238px);
  display: grid;
  padding: 0;
  text-align: left;
  border-radius: 18px;
  overflow: hidden;
  border: 1px solid var(--tb-border);
  background: var(--tb-surface-soft);
  box-shadow: var(--tb-shadow-sm);
  transform: translate(calc(-50% + var(--offset) * var(--card-gap)), calc(var(--distance) * 16px)) rotate(calc(var(--offset) * 10deg)) scale(calc(1 - var(--distance) * .08));
  transition: transform .26s cubic-bezier(0.22, 1, 0.36, 1), opacity .2s ease, box-shadow .2s ease;
}
.explore-photo-card[aria-pressed="false"] { opacity: .76; }
.explore-photo-card:hover { opacity: 1; }
.explore-photo-card:focus-visible { z-index: 5; outline: 2.5px solid var(--tb-border); outline-offset: 2px; }
.explore-photo-card[aria-pressed="true"] {
  border-color: var(--tb-border);
  box-shadow: var(--tb-shadow-sm);
}
.explore-photo-card[data-offset="2"] { --card-gap: clamp(68px, 10vw, 124px); }
.explore-photo-card img { display: block; width: 100%; aspect-ratio: 1.25; object-fit: cover; background: var(--tb-surface-soft); }
.explore-card-copy { display: grid; gap: 3px; padding: 11px 14px 13px; background: var(--tb-surface-soft); }
.explore-card-copy small { color: var(--tb-ink); font-size: 11.5px; font-weight: 700; }
.explore-card-copy strong { font-size: clamp(15px, 1.6vw, 18px); color: var(--tb-ink); font-weight: 800; }
.explore-carousel-controls {
  position: relative;
  z-index: 6;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 4px 0 8px;
}
.explore-carousel-arrow {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: var(--tb-surface-soft);
  border: 1px solid var(--tb-border);
  color: var(--tb-ink);
  font-size: 24px;
  line-height: 1;
  box-shadow: var(--tb-shadow-sm);
  transition: background 150ms ease, transform 150ms ease;
}
.explore-carousel-arrow:hover { background: var(--tb-surface-soft); transform: scale(1.06); }
.explore-carousel-current { display: grid; gap: 2px; text-align: center; min-width: 130px; }
.explore-carousel-current strong { font-size: 15px; color: var(--tb-ink); }
.explore-carousel-current small { font-size: 11.5px; color: var(--tb-ink); font-weight: 700; }
.explore-recommend-action { justify-self: center; border-radius: 999px; padding: 10px 24px; }
.explore-photo-credits { font-size: 12px; color: var(--tb-ink); margin: 6px 0 0; }
.explore-photo-credits ul { padding-left: 18px; margin-top: 6px; }
.explore-photo-credits a { text-decoration: underline; }
@media (max-width: 740px) {
  .explore-deck { height: 260px; }
  .explore-photo-card { width: min(78%, 240px); top: 14px; }
  .explore-photo-card:not([data-offset="0"]) { display: none; }
}
@media (prefers-reduced-motion: reduce) { .explore-photo-card { transition: none; } }
</style>
