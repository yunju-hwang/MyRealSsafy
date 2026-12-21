<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import { useAuth } from './stores/auth'

const props = defineProps({ regionId: [String, Number], typeId: [String, Number] })
const route = useRoute()
const router = useRouter()
const auth = useAuth()
const view = ref('')
const radius = ref(5000)
const data = ref(null)
const page = ref(0)
const busy = ref(false)
const error = ref('')
const expanded = ref(false)
let position
let version = 0

watch([() => props.regionId, () => props.typeId, radius, () => auth.member?.memberId], () => {
  version++
  data.value = null
  page.value = 0
  error.value = ''
})

function locate() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject(new Error('현재 위치를 지원하는 브라우저에서 다시 시도해 주세요.'))
    navigator.geolocation.getCurrentPosition(({ coords }) => resolve(coords), () => {
      reject(new Error('현재 위치를 확인하지 못했어요. 브라우저의 위치 권한을 확인해 주세요.'))
    }, { maximumAge: 0, timeout: 10000 })
  })
}

async function load(next, index = 0) {
  if (busy.value) return
  if ((next === 'recommended' || next === 'bookmarks') && !auth.member) {
    return router.push({ path: '/login', query: { next: route.fullPath } })
  }
  const current = ++version
  view.value = next
  expanded.value = true
  busy.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ size: 8 })
    if (props.typeId) params.set('typeId', props.typeId)
    let response
    if (next === 'recommended') {
      if (props.regionId) params.set('regionId', props.regionId)
      response = { content: await auth.request('/attractions/recommendations?' + params), hasNext: false }
    } else if (next === 'bookmarks') {
      response = await auth.request('/bookmarks?page=' + index + '&size=8')
    } else {
      if (!index || !position) position = await locate()
      if (current !== version) return
      params.set('latitude', position.latitude)
      params.set('longitude', position.longitude)
      params.set('radius', radius.value)
      params.set('page', index)
      response = await api('/attractions/nearby?' + params)
    }
    if (current === version) { data.value = response; page.value = index }
  } catch (failure) {
    if (current === version) { error.value = failure.message; data.value = null }
  } finally { busy.value = false }
}

const heading = computed(() => {
  if (view.value === 'nearby') return '내 주변 관광지'
  if (view.value === 'recommended') return '내 취향 추천'
  if (view.value === 'bookmarks') return '북마크한 관광지'
  return ''
})

const hasBody = computed(() => busy.value || Boolean(error.value) || Boolean(data.value))
</script>

<template>
  <section class="os-panel discovery" aria-label="주변 및 추천 관광지">
    <div class="discovery__bar">
      <div class="discovery__brand">
        <OsIcon name="sparkle" :size="14" />
        <span class="os-kicker">DISCOVERY</span>
      </div>

      <div class="discovery__tabs" role="tablist" aria-label="빠른 관광지 탐색">
        <button
          type="button"
          role="tab"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': view === 'nearby' && expanded }"
          :aria-selected="view === 'nearby' && expanded"
          :disabled="busy"
          @click="load('nearby')"
        >
          <OsIcon name="location" :size="13" />
          <span>내 주변</span>
        </button>
        <button
          type="button"
          role="tab"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': view === 'recommended' && expanded }"
          :aria-selected="view === 'recommended' && expanded"
          :disabled="busy"
          @click="load('recommended')"
        >
          <OsIcon name="sparkle" :size="13" />
          <span>취향 추천</span>
        </button>
        <button
          type="button"
          role="tab"
          class="os-btn os-btn--sm"
          :class="{ 'is-active': view === 'bookmarks' && expanded }"
          :aria-selected="view === 'bookmarks' && expanded"
          :disabled="busy"
          @click="load('bookmarks')"
        >
          <OsIcon name="star" :size="13" />
          <span>북마크</span>
        </button>
      </div>

      <span class="discovery__spacer" />

      <div class="discovery__controls">
        <label class="discovery__radius">
          <span class="os-meta">반경</span>
          <select v-model.number="radius" class="os-select discovery__select" aria-label="주변 검색 반경" :disabled="busy">
            <option :value="1000">1 km</option>
            <option :value="5000">5 km</option>
            <option :value="10000">10 km</option>
            <option :value="20000">20 km</option>
          </select>
        </label>

        <span v-if="data?.content" class="os-badge os-badge--blue os-mono">
          {{ data.content.length }}곳
        </span>

        <button
          v-if="hasBody"
          type="button"
          class="os-btn os-btn--ghost os-btn--sm"
          :aria-expanded="expanded"
          :aria-label="expanded ? '추천 패널 접기' : '추천 패널 펼치기'"
          @click="expanded = !expanded"
        >
          <OsIcon :name="expanded ? 'chevron-up' : 'chevron-down'" :size="13" />
          <span>{{ expanded ? '접기' : '펼치기' }}</span>
        </button>
      </div>
    </div>

    <div v-if="expanded && hasBody" class="discovery__body">
      <div v-if="busy" class="discovery__status" role="status">
        <span class="os-meta">관광지를 찾고 있어요...</span>
        <div class="os-progress discovery__progress" aria-hidden="true">
          <span style="width: 65%" />
        </div>
      </div>

      <p v-else-if="error" class="os-alert" role="alert">{{ error }}</p>

      <template v-else-if="data">
        <div class="discovery__head">
          <h2 class="discovery__title">{{ heading }}</h2>
          <nav v-if="page || data.hasNext" class="discovery__pager" aria-label="추천 관광지 페이지">
            <button type="button" class="os-btn os-btn--sm" :disabled="!page || busy" @click="load(view, page - 1)">
              <OsIcon name="back" :size="12" />
              <span>이전</span>
            </button>
            <span class="os-mono os-meta">{{ page + 1 }}p</span>
            <button type="button" class="os-btn os-btn--sm" :disabled="!data.hasNext || busy" @click="load(view, page + 1)">
              <span>다음</span>
              <OsIcon name="forward" :size="12" />
            </button>
          </nav>
        </div>

        <div v-if="!data.content.length" class="discovery__empty">
          <OsPixelSprites kind="ghost" :size="30" />
          <p class="os-meta">{{ view === 'bookmarks' ? '아직 북마크한 관광지가 없어요.' : '조건에 맞는 관광지가 없어요.' }}</p>
        </div>

        <ul v-else class="discovery__tiles">
          <li v-for="item in data.content" :key="item.attractionId" class="discovery__item">
            <RouterLink
              class="discovery__tile"
              :to="{ path: '/explore', query: { ...route.query, attractionId: item.attractionId } }"
            >
              <span class="discovery__tile-top">
                <strong class="discovery__tile-name">{{ item.name }}</strong>
                <span v-if="item.distanceMeters != null" class="os-badge os-badge--blue os-mono">
                  {{ Math.round(item.distanceMeters).toLocaleString('ko-KR') }}m
                </span>
                <span v-else-if="view === 'bookmarks'" class="os-badge os-badge--sun">북마크</span>
                <span v-else class="os-badge os-badge--lime">추천</span>
              </span>
              <span class="discovery__tile-sub">
                <span v-if="item.address" class="discovery__tile-addr os-meta">{{ item.address }}</span>
                <span v-if="item.hubRank != null" class="os-badge os-badge--green">중심 {{ item.hubRank }}위</span>
              </span>
            </RouterLink>
          </li>
        </ul>
      </template>
    </div>
  </section>
</template>

<style scoped>
.discovery {
  overflow: hidden;
  background: linear-gradient(180deg, rgba(255, 255, 255, .96) 0%, rgba(238, 247, 255, .94) 100%);
}

.discovery__bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 6px 10px;
}

.discovery__brand {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--os-blue-600);
}

.discovery__tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.discovery__spacer {
  flex: 1;
}

.discovery__controls {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.discovery__radius {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.discovery__select {
  width: auto;
  min-height: 26px;
  padding: 2px 8px;
  font-size: var(--os-text-xs);
}

.discovery__body {
  padding: 8px 10px 10px;
  border-top: 1px solid var(--os-line-soft);
  background: var(--os-white);
  display: grid;
  gap: 8px;
}

.discovery__status {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.discovery__progress {
  width: 140px;
}

.discovery__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.discovery__title {
  font-size: var(--os-text-sm);
  color: var(--os-blue-700);
}

.discovery__pager {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.discovery__empty {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 4px;
}

.discovery__tiles {
  list-style: none;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(195px, 1fr));
  gap: 6px;
}

.discovery__item {
  min-width: 0;
}

.discovery__tile {
  display: grid;
  gap: 4px;
  height: 100%;
  padding: 7px 9px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  color: var(--os-ink);
  text-decoration: none;
  transition: border-color var(--os-fast), background var(--os-fast);
}

.discovery__tile:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-50);
  text-decoration: none;
}

.discovery__tile-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  min-width: 0;
}

.discovery__tile-name {
  font-size: var(--os-text-sm);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.discovery__tile-sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  min-width: 0;
}

.discovery__tile-addr {
  font-size: var(--os-text-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 480px) {
  .discovery__brand .os-kicker {
    display: none;
  }

  .discovery__tiles {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
