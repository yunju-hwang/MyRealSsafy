<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { places } from './demoPlaces'
import { photoLicense, photoSource, photoUrl, placePhotos } from './placePhotos'
import TravelMap from './TravelMap.vue'

const route = useRoute()
const keyword = ref(String(route.query.keyword || ''))
const region = ref('')
const type = ref('')
const selectedId = ref('')
const carouselIndex = ref(0)
const viewMode = ref('list')
const selectionHeading = ref(null)
const regions = [...new Set(places.map(place => place.region))]
const types = [...new Set(places.map(place => place.type))]
const hasFilters = computed(() => Boolean(keyword.value.trim() || region.value || type.value))

const results = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  return places.filter(place =>
    (!region.value || place.region === region.value) &&
    (!type.value || place.type === type.value) &&
    [place.name, place.region, place.type, place.description].some(value => value.toLowerCase().includes(query)),
  )
})
const mapStops = computed(() => results.value.map(place => ({ ...place, photoId: place.id })))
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
  selectedId.value = ''
}
</script>

<template>
  <div class="explore-page console-explore">
    <div class="console-band explore-command">
      <div><span class="terminal-kicker">DESTINATION RADAR</span><h1>관광지 탐색</h1><p>목록에서 장소를 고르거나 지도의 핀을 눌러 살펴보세요.</p></div>
      <span class="terminal-counter" role="status">{{ results.length }}곳 찾음</span>
      <div class="explore-view-options" role="group" aria-label="관광지 보기 방식">
        <button type="button" :aria-pressed="viewMode === 'list'" @click="viewMode = 'list'">목록·지도 보기</button>
        <button type="button" :aria-pressed="viewMode === 'cards'" @click="viewMode = 'cards'">카드 보기</button>
      </div>
    </div>
    <form class="panel explore-filters" role="search" aria-label="관광지 검색" @submit.prevent>
      <label class="field explore-keyword">키워드<input v-model="keyword" type="search" maxlength="100" placeholder="관광지 이름 또는 지역"></label>
      <label class="field">지역<select v-model="region"><option value="">전체</option><option v-for="name in regions" :key="name">{{ name }}</option></select></label>
      <label class="field">관광지 유형<select v-model="type"><option value="">전체</option><option v-for="name in types" :key="name">{{ name }}</option></select></label>
      <button v-if="hasFilters" type="button" class="explore-reset" @click="reset">필터 초기화</button>
      <div class="explore-quick-regions" role="group" aria-label="지역 빠른 선택">
        <button type="button" class="tp-chip" :aria-pressed="region === ''" @click="region = ''">전체 지역</button>
        <button v-for="name in regions" :key="name" type="button" class="tp-chip" :aria-pressed="region === name" @click="region = region === name ? '' : name">{{ name }}</button>
      </div>
    </form>

    <section v-if="viewMode === 'cards'" class="explore-recommend" aria-label="관광지 사진 카드" @keydown.left.prevent="navigate(-1)" @keydown.right.prevent="navigate(1)">
      <p v-if="!featured" class="explore-empty" role="status">조건에 맞는 관광지가 없습니다.</p>
      <template v-else>
      <div class="explore-gallery">
        <div class="explore-deck">
          <button v-for="(place, index) in results" :key="place.id" type="button" class="explore-photo-card" :aria-pressed="featured.id === place.id" :data-offset="offsetFor(index)" :style="{ '--offset': offsetFor(index), '--distance': Math.abs(offsetFor(index)) }" @click="carouselIndex = index">
            <img :src="photoUrl(place.id)" alt="">
            <span class="explore-card-copy"><small>{{ place.region }} · {{ place.type }}</small><strong>{{ place.name }}</strong></span>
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
          <img :src="photoUrl(place.id)" alt="" loading="lazy">
          <span><strong>{{ place.name }}</strong><small>{{ place.region }} · {{ place.type }}<template v-if="selectedId === place.id"> · 지도 선택됨</template></small></span>
          <span class="explore-row-arrow" aria-hidden="true">›</span>
        </button>
        <p v-if="!results.length" class="explore-empty" role="status">조건에 맞는 관광지가 없습니다.</p>
      </section>
      <section class="panel explore-map" aria-labelledby="explore-map-title">
        <h2 id="explore-map-title" class="retro-pane-title" ref="selectionHeading" tabindex="-1">지역 지도</h2>
        <TravelMap v-model="selectedId" :stops="mapStops"/>
      </section>
    </div>
    <details class="explore-photo-credits">
      <summary>사진 출처</summary>
      <ul><li v-for="place in places" :key="place.id"><a :href="photoSource(place.id)">{{ place.name }}</a> · {{ placePhotos[place.id].author }} · <a :href="photoLicense(place.id)">{{ placePhotos[place.id].license }}</a></li></ul>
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
