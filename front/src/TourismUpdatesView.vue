<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api } from './api'

const route = useRoute()
const sections = { notices: '공지사항', news: '관광 뉴스', festivals: '지역 축제' }
const endpoints = { notices: '/notices', news: '/tourism-news', festivals: '/festivals' }
const section = computed(() => Object.hasOwn(sections, route.query.tab) ? route.query.tab : 'notices')
const ymd = date => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(date)
const filters = ref({ regionId: '', startDate: ymd(new Date()), endDate: ymd(new Date(Date.now() + 29 * 86400000)) })
const applied = ref({ ...filters.value })
const regions = ref([])
const regionsError = ref('')
const page = ref(0)
const list = ref(null)
const detail = ref(null)
const loading = ref(false)
const error = ref('')
const retry = ref(0)
const noticeId = computed(() => section.value === 'notices' && typeof route.query.notice === 'string' && /^[1-9]\d*$/.test(route.query.notice) ? route.query.notice : null)
const webUrl = value => { try { return ['http:', 'https:'].includes(new URL(value).protocol) } catch { return false } }
const date = value => value ? new Date(value).toLocaleDateString('ko-KR') : ''

watch(section, async (view, _, onCleanup) => {
  if (view === 'notices' || regions.value.length) return
  let active = true
  onCleanup(() => { active = false })
  regionsError.value = ''
  try {
    const response = await api('/regions')
    if (active) regions.value = response
  } catch (failure) {
    if (active) regionsError.value = failure.message
  }
}, { immediate: true })
watch(section, () => { page.value = 0 }, { flush: 'sync' })
watch([section, page, applied, noticeId, retry], async ([view, index, selected, id], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  list.value = null
  detail.value = null
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: index, size: 12 })
    if (view !== 'notices' && selected.regionId) params.set('regionId', selected.regionId)
    if (view === 'festivals') {
      params.set('startDate', selected.startDate)
      params.set('endDate', selected.endDate)
    }
    const response = await api(id ? '/notices/' + id : endpoints[view] + '?' + params)
    if (!active) return
    if (id) detail.value = response
    else list.value = response
  } catch (failure) {
    if (active) error.value = failure.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

function apply() {
  page.value = 0
  applied.value = { ...filters.value }
}
</script>

<template>
  <div class="remaining-page">
    <header class="console-band"><h1>공지·관광 소식</h1></header>
    <section class="panel stack">
      <nav class="actions" aria-label="소식 종류">
        <RouterLink v-for="(label, key) in sections" :key="key" class="secondary" :aria-current="section === key ? 'page' : undefined"
          :to="{ path: '/tourism-updates', query: { tab: key } }">{{ label }}</RouterLink>
      </nav>
      <form v-if="section !== 'notices'" class="actions" @submit.prevent="apply">
        <label class="field">지역<select v-model="filters.regionId"><option value="">전국</option>
          <option v-for="item in regions" :key="item.regionId" :value="item.regionId">{{ item.regionName }}</option></select></label>
        <template v-if="section === 'festivals'">
          <label class="field">시작일<input v-model="filters.startDate" type="date" required></label>
          <label class="field">종료일<input v-model="filters.endDate" type="date" :min="filters.startDate" required></label>
        </template>
        <button class="secondary">조회</button>
      </form>
      <p v-if="regionsError && section !== 'notices'" role="status">지역 목록을 불러오지 못했어요. {{ regionsError }}</p>
      <RouterLink v-if="noticeId" to="/tourism-updates">공지 목록</RouterLink>
      <p v-if="loading" role="status">소식을 불러오는 중이에요.</p>
      <p v-else-if="error" role="alert">{{ error }} <button type="button" @click="retry++">다시 시도</button></p>
      <article v-else-if="detail" class="stack">
        <h2>{{ detail.title }}</h2><p>{{ date(detail.createdAt) }} · 조회 {{ detail.viewCount }}</p><p class="update-content">{{ detail.content }}</p>
      </article>
      <template v-else-if="list">
        <p v-if="!list.content.length">등록된 {{ sections[section] }}이 없어요.</p>
        <article v-for="item in list.content" :key="item.noticeId ?? item.newsId ?? item.contentId" class="panel stack">
          <template v-if="section === 'notices'">
            <RouterLink :to="{ path: '/tourism-updates', query: { notice: item.noticeId } }">{{ item.isPinned ? '고정 · ' : '' }}{{ item.title }}</RouterLink>
            <p>{{ date(item.createdAt) }} · 조회 {{ item.viewCount }}</p>
          </template>
          <template v-else-if="section === 'news'">
            <h2>{{ item.title }}</h2><p>{{ item.sourceName }} · {{ date(item.publishedAt) }}</p>
            <p v-if="item.summary">{{ item.summary }}</p>
            <a v-if="webUrl(item.sourceUrl)" :href="item.sourceUrl" target="_blank" rel="noopener noreferrer">뉴스 원문 보기</a>
          </template>
          <template v-else>
            <h2>{{ item.title }}</h2><p>{{ item.startDate }} ~ {{ item.endDate }}</p><p v-if="item.address">{{ item.address }}</p>
            <img v-if="webUrl(item.imageUrl)" :src="item.imageUrl" alt="" loading="lazy">
          </template>
        </article>
        <nav v-if="page || list.hasNext" class="actions" aria-label="소식 페이지">
          <button type="button" class="secondary" :disabled="!page" @click="page--">이전</button><span>{{ page + 1 }} 페이지</span>
          <button type="button" class="secondary" :disabled="!list.hasNext" @click="page++">다음</button>
        </nav>
      </template>
    </section>
  </div>
</template>

<style scoped>
.update-content { white-space: pre-wrap; overflow-wrap: anywhere; }
img { max-width: min(100%, 28rem); max-height: 20rem; object-fit: contain; }
</style>
