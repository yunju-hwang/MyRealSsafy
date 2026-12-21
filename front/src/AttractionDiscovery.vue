<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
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
  if (next === 'recommended' && !auth.member) {
    return router.push({ path: '/login', query: { next: route.fullPath } })
  }
  const current = ++version
  view.value = next
  busy.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ size: 8 })
    if (props.typeId) params.set('typeId', props.typeId)
    let response
    if (next === 'recommended') {
      if (props.regionId) params.set('regionId', props.regionId)
      response = { content: await auth.request('/attractions/recommendations?' + params), hasNext: false }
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
</script>

<template>
  <section class="panel stack" aria-label="주변 및 추천 관광지">
    <div class="actions">
      <label class="field">주변 검색 반경<select v-model.number="radius" :disabled="busy">
        <option :value="1000">1 km</option><option :value="5000">5 km</option><option :value="10000">10 km</option><option :value="20000">20 km</option>
      </select></label>
      <button type="button" class="secondary" :disabled="busy" @click="load('nearby')">내 주변 관광지</button>
      <button type="button" class="secondary" :disabled="busy" @click="load('recommended')">내 취향 추천</button>
    </div>
    <p v-if="busy" role="status">관광지를 찾고 있어요.</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <template v-else-if="data">
      <h2>{{ view === 'nearby' ? '내 주변 관광지' : '내 취향 추천' }}</h2>
      <p v-if="!data.content.length">조건에 맞는 관광지가 없어요.</p>
      <ul v-else>
        <li v-for="item in data.content" :key="item.attractionId">
          <RouterLink :to="{ path: '/explore', query: { ...route.query, attractionId: item.attractionId } }">{{ item.name }}</RouterLink>
          <span v-if="item.distanceMeters != null"> · {{ Math.round(item.distanceMeters).toLocaleString('ko-KR') }}m</span>
          <span v-else-if="item.address"> · {{ item.address }}</span>
          <small v-if="item.hubRank != null"> · 구·군 중심 관광지 {{ item.hubRank }}위</small>
        </li>
      </ul>
      <nav v-if="page || data.hasNext" class="actions" aria-label="주변 관광지 페이지">
        <button type="button" class="secondary" :disabled="!page || busy" @click="load('nearby', page - 1)">이전</button>
        <button type="button" class="secondary" :disabled="!data.hasNext || busy" @click="load('nearby', page + 1)">다음</button>
      </nav>
    </template>
  </section>
</template>
