<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { places } from './demoPlaces'
import { photoLicense, photoSource, photoUrl, placePhotos } from './placePhotos'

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
const selected = computed(() => results.value.find(place => place.id === selectedId.value))
const featured = computed(() => results.value[carouselIndex.value])
watch(results, items => {
  carouselIndex.value = 0
  if (!items.some(place => place.id === selectedId.value)) selectedId.value = ''
})

function select(place) {
  selectedId.value = selectedId.value === place.id ? '' : place.id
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
  selectionHeading.value?.focus({ preventScroll: true })
}
function reset() {
  keyword.value = ''
  region.value = ''
  type.value = ''
  selectedId.value = ''
}
</script>

<template>
  <div class="explore-page">
    <div class="remaining-cover explore-heading">
      <div>
      <h1>관광지 탐색</h1>
      <p>키워드나 지역을 골라 예시 관광지를 둘러보세요.</p></div>
    </div>

    <form class="panel explore-filters" role="search" aria-label="관광지 검색" @submit.prevent>
      <label class="field explore-keyword">키워드<input v-model="keyword" type="search" maxlength="100" placeholder="관광지 이름 또는 지역"></label>
      <label class="field">지역<select v-model="region"><option value="">전체</option><option v-for="name in regions" :key="name">{{ name }}</option></select></label>
      <label class="field">관광지 유형<select v-model="type"><option value="">전체</option><option v-for="name in types" :key="name">{{ name }}</option></select></label>
      <button v-if="hasFilters" type="button" class="explore-reset" @click="reset">필터 초기화</button>
    </form>

    <div class="explore-view-options" role="group" aria-label="관광지 보기 방식">
      <button type="button" :aria-pressed="viewMode === 'list'" @click="viewMode = 'list'">목록·지도 보기</button>
      <button type="button" :aria-pressed="viewMode === 'cards'" @click="viewMode = 'cards'">카드 보기</button>
    </div>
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
        <button v-for="place in results" :key="place.id" type="button" class="list explore-place" :aria-pressed="selectedId === place.id" @click="select(place)">
          <strong>{{ place.name }}</strong>
          <span>{{ place.region }} · {{ place.type }} — {{ place.description }}</span>
        </button>
        <p v-if="!results.length" class="explore-empty" role="status">조건에 맞는 관광지가 없습니다.</p>
      </section>
      <section class="panel explore-map" aria-labelledby="explore-map-title">
        <h2 id="explore-map-title">지역 지도 · 개략도</h2>
        <div class="explore-map-area">
          <div class="explore-land" aria-hidden="true"></div>
          <button v-for="place in results" :key="place.id" type="button" class="explore-pin" :style="{ '--x': place.x + '%', '--y': place.y + '%' }" :aria-pressed="selectedId === place.id" @click="select(place)">{{ place.name }}</button>
          <p v-if="!results.length" class="explore-map-empty">지도에 표시할 관광지가 없습니다.</p>
        </div>
        <div v-if="selected" class="explore-detail" role="status"><strong ref="selectionHeading" tabindex="-1">{{ selected.name }}</strong><p>{{ selected.region }} · {{ selected.type }} — {{ selected.description }}</p></div>
      </section>
    </div>
    <details class="explore-photo-credits">
      <summary>사진 출처</summary>
      <ul><li v-for="place in places" :key="place.id"><a :href="photoSource(place.id)">{{ place.name }}</a> · {{ placePhotos[place.id].author }} · <a :href="photoLicense(place.id)">{{ placePhotos[place.id].license }}</a></li></ul>
    </details>
  </div>
</template>

<style scoped>
.explore-filters { display: flex; flex-wrap: wrap; align-items: end; gap: 14px; padding: 21px; }
.explore-keyword { width: min(100%, 262px); }
.explore-filters :is(input, select) { min-height: 48px; }
.explore-filters select { padding-right: 22px; }
.explore-reset { min-height: 44px; color: #245da9; font-weight: 700; }
.explore-results { display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr); gap: 18px; margin-top: 18px; align-items: start; }
.explore-list { display: grid; gap: 14px; padding: 21px; }
.explore-place { display: grid; width: 100%; padding: 13px 15px; min-height: 76px; align-content: center; }
.explore-place span { line-height: 1.55; }
.explore-list + .explore-map { margin-top: 0; }
.explore-map { padding: 21px; background: #eaf4fd; }
.explore-map h2 { margin-bottom: 8px; }
.explore-map-area { min-height: 275px; position: relative; }
.explore-land { position: absolute; width: 63%; height: 68%; left: 12%; top: 5%; border-radius: 50%; background: #e5f2e6; }
.explore-pin { position: absolute; left: var(--x); top: var(--y); transform: translate(-50%, -50%); border: 1px solid #cddff8; border-radius: 11px; color: #22529c; background: #eff5ff; min-height: 42px; padding: 6px 13px; font-weight: 750; white-space: nowrap; }
.explore-map .explore-pin:hover, .explore-map .explore-pin[aria-pressed="true"] { background: #dceaff; border-color: #74a4ef; }
.explore-map-empty { position: absolute; inset: 0; display: grid; place-items: center; text-align: center; padding: 10px; }
.explore-detail { padding: 11px 13px; border: 1px solid #d3e3f6; border-radius: 11px; background: #fff; }
.explore-detail p { margin-top: 3px; line-height: 1.5; }
.explore-empty { padding: 10px; }
.explore-recommend { display:grid; gap:8px; margin-top:9px; }
.explore-view-options { display:flex; flex-wrap:wrap; gap:6px; margin-top:12px; }
.explore-view-options button { padding:8px 14px; min-height:44px; border-radius:9px; color:#245da9; }
.explore-view-options button[aria-pressed="true"] { background:#eaf2ff; color:#194abb; font-weight:750; }
.explore-gallery {
  position:relative; isolation:isolate; overflow:hidden; border-radius:19px;
  background:radial-gradient(ellipse at 50% 90%, #e5f2ff, transparent 68%), #fff;
}
.explore-deck { position:relative; height:clamp(245px,37vw,315px); }
.explore-photo-card {
  --card-gap:clamp(75px,11.5vw,137px);
  position:absolute; inset:auto; left:50%; top:23px;
  z-index:calc(4 - var(--distance)); width:clamp(150px,19vw,221px);
  display:grid; padding:0; text-align:left; border-radius:15px; overflow:hidden;
  border:1px solid #d8e6f9; background:#fff;
  box-shadow:0 7px 18px #173b681c;
  transform:translate(calc(-50% + var(--offset) * var(--card-gap)), calc(var(--distance) * 16px)) rotate(calc(var(--offset) * 12deg)) scale(calc(1 - var(--distance) * .09));
  transition:transform .24s ease, opacity .2s ease;
}
.explore-photo-card[aria-pressed="false"] { opacity:.72; }
.explore-photo-card:hover { opacity:1; }
.explore-photo-card:focus-visible { z-index:5; outline:2px solid #194ff2; outline-offset:1px; }
.explore-photo-card[aria-pressed="true"] { outline:1px solid #809ff6; }
.explore-photo-card[data-offset="2"] { --card-gap:clamp(64px,9.8vw,116px); }
.explore-photo-card img { display:block; width:100%; aspect-ratio:1.22; object-fit:cover; background:#e6f2ff; }
.explore-card-copy { display:grid; gap:3px; padding:10px 12px 12px; }
.explore-card-copy small { color:#245da9; font-size:12px; }
.explore-card-copy strong { font-size:clamp(16px,2vw,20px); }
.explore-carousel-controls { position:relative; z-index:6; display:flex; align-items:center; justify-content:center; gap:12px; padding:3px 0 9px; }
.explore-carousel-arrow { min-width:44px; min-height:44px; border-radius:50%; background:#fff; border:1px solid #cbdcf8; color:#1c51c1; font-size:25px; line-height:1; }
.explore-carousel-arrow:hover { background:#edf4ff; }
.explore-carousel-current { display:grid; gap:2px; text-align:center; min-width:120px; }
.explore-carousel-current small { font-size:11px; }
.explore-recommend-action { justify-self:center; }
.explore-photo-credits { font-size:12px; color:#4c607e; margin:12px 0 0; }
.explore-photo-credits ul { padding-left:17px; }
.explore-photo-credits a { text-decoration:underline; }
@media (max-width:740px) {
  .explore-deck { height:245px; }
  .explore-photo-card { width:min(77%,225px); top:13px; }
  .explore-photo-card:not([data-offset="0"]) { display:none; }
}
@media (prefers-reduced-motion:reduce) { .explore-photo-card { transition:none; } }
@media (max-width: 940px) and (min-width: 741px) { .explore-pin { padding-inline: 8px; font-size: 12px; } }
@media (max-width: 740px) {
  .explore-results { grid-template-columns: minmax(0, 1fr); gap: 14px; }
  .explore-filters, .explore-map, .explore-list { padding: 15px; }
}
@media (max-width: 430px) {
  .explore-keyword { width: 100%; }
  .explore-pin { padding-inline: 8px; font-size: 12px; }
}
</style>
