<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'

const route = useRoute()
const sections = { notices: '공지사항', news: '관광 뉴스', festivals: '지역 축제' }
const sectionIcons = { notices: 'bell', news: 'list', festivals: 'calendar' }
const endpoints = { notices: '/notices', news: '/tourism-news', festivals: '/festivals' }
const section = computed(() => Object.hasOwn(sections, route.query.tab) ? route.query.tab : 'notices')
const contentRef = ref(null)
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
watch(section, () => {
  page.value = 0
  if (contentRef.value) contentRef.value.scrollTop = 0
}, { flush: 'sync' })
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
  <div class="os-app tu-app">
    <nav class="os-tabs tu-tabs" aria-label="소식 종류">
      <RouterLink
        v-for="(label, key) in sections"
        :key="key"
        class="os-tab"
        :class="{ 'is-active': section === key }"
        :aria-current="section === key ? 'page' : undefined"
        :to="{ path: '/tourism-updates', query: { tab: key } }"
      >
        <OsIcon :name="sectionIcons[key]" :size="14"/>
        <span>{{ label }}</span>
      </RouterLink>
    </nav>

    <div class="os-toolbar tu-toolbar">
      <div class="tu-toolbar__head">
        <RouterLink v-if="noticeId" class="os-btn os-btn--sm" to="/tourism-updates">
          <OsIcon name="back" :size="14"/>
          <span>공지 목록</span>
        </RouterLink>
        <div v-else class="tu-toolbar__title">
          <OsIcon name="documents" :size="18"/>
          <h1>공지·관광 소식</h1>
          <span class="os-badge os-badge--blue">{{ sections[section] }}</span>
        </div>
      </div>

      <span class="os-toolbar__spacer"/>

      <form v-if="section !== 'notices'" class="tu-filter-form" @submit.prevent="apply">
        <label class="tu-filter-field">
          <span>지역</span>
          <select v-model="filters.regionId" class="os-select tu-select">
            <option value="">전국</option>
            <option v-for="item in regions" :key="item.regionId" :value="item.regionId">{{ item.regionName }}</option>
          </select>
        </label>
        <template v-if="section === 'festivals'">
          <label class="tu-filter-field">
            <span>시작일</span>
            <input v-model="filters.startDate" class="os-input os-mono tu-date" type="date" required>
          </label>
          <label class="tu-filter-field">
            <span>종료일</span>
            <input v-model="filters.endDate" class="os-input os-mono tu-date" type="date" :min="filters.startDate" required>
          </label>
        </template>
        <button class="os-btn os-btn--primary os-btn--sm">
          <OsIcon name="filter" :size="13"/>
          <span>조회</span>
        </button>
      </form>
    </div>

    <section ref="contentRef" class="os-content tu-content" aria-label="공지 및 관광 소식">
      <p v-if="regionsError && section !== 'notices'" class="os-alert os-alert--info" role="status">
        <OsIcon name="info" :size="15"/>
        <span>지역 목록을 불러오지 못했어요. {{ regionsError }}</span>
      </p>

      <div v-if="loading" class="os-well os-empty" role="status">
        <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
        <p>소식을 불러오는 중이에요.</p>
      </div>

      <div v-else-if="error" class="os-alert" role="alert">
        <OsIcon name="info" :size="15"/>
        <span class="tu-error-text">{{ error }}</span>
        <button type="button" class="os-btn os-btn--sm" @click="retry++">다시 시도</button>
      </div>

      <!-- Notice Detail -->
      <article v-else-if="detail" class="os-panel tu-detail">
        <header class="tu-detail__head">
          <span class="os-badge os-badge--blue">공지사항</span>
          <h2>{{ detail.title }}</h2>
          <p class="os-meta os-mono">{{ date(detail.createdAt) }} · 조회 {{ detail.viewCount }}</p>
        </header>
        <div class="tu-detail__body">
          <div class="os-well tu-detail__well">
            <p class="update-content">{{ detail.content }}</p>
          </div>
        </div>
      </article>

      <!-- Section Lists -->
      <template v-else-if="list">
        <div v-if="!list.content.length" class="os-well os-empty">
          <OsPixelSprites kind="ghost" :size="44"/>
          <p>등록된 {{ sections[section] }}이 없어요.</p>
        </div>

        <!-- Notices Table -->
        <div v-else-if="section === 'notices'" class="os-well tu-table-wrap">
          <table class="os-table tu-table">
            <thead>
              <tr>
                <th scope="col" class="tu-col-type">구분</th>
                <th scope="col">제목</th>
                <th scope="col" class="tu-col-date">등록일</th>
                <th scope="col" class="tu-col-views">조회</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in list.content" :key="item.noticeId">
                <td class="tu-col-type">
                  <span class="os-badge" :class="item.isPinned ? 'os-badge--lime' : 'os-badge--blue'">
                    {{ item.isPinned ? '고정' : '공지' }}
                  </span>
                </td>
                <td>
                  <RouterLink class="tu-notice-link" :to="{ path: '/tourism-updates', query: { notice: item.noticeId } }">
                    {{ item.isPinned ? '고정 · ' : '' }}{{ item.title }}
                  </RouterLink>
                </td>
                <td class="os-mono os-meta tu-col-date">{{ date(item.createdAt) }}</td>
                <td class="os-mono os-meta tu-col-views">{{ item.viewCount }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- Tourism News Cards -->
        <div v-else-if="section === 'news'" class="tu-news-list">
          <article v-for="item in list.content" :key="item.newsId" class="os-panel tu-news-card">
            <div class="tu-news-card__meta">
              <span v-if="item.sourceName" class="os-badge os-badge--blue">{{ item.sourceName }}</span>
              <span class="os-meta os-mono">{{ item.sourceName }} · {{ date(item.publishedAt) }}</span>
            </div>
            <h2 class="tu-card-title">{{ item.title }}</h2>
            <p v-if="item.summary" class="os-muted tu-summary">{{ item.summary }}</p>
            <div v-if="webUrl(item.sourceUrl)" class="tu-news-card__actions">
              <a class="os-btn os-btn--sm" :href="item.sourceUrl" target="_blank" rel="noopener noreferrer">
                <OsIcon name="forward" :size="13"/>
                <span>뉴스 원문 보기</span>
              </a>
            </div>
          </article>
        </div>

        <!-- Regional Festivals Grid -->
        <div v-else class="tu-festival-grid">
          <article v-for="item in list.content" :key="item.contentId" class="os-panel tu-festival-card">
            <div class="os-well tu-festival-media">
              <img v-if="webUrl(item.imageUrl)" :src="item.imageUrl" :alt="item.title" loading="lazy">
              <div v-else class="tu-festival-placeholder" aria-hidden="true">
                <OsIcon name="calendar" :size="30"/>
                <span>지역 축제</span>
              </div>
            </div>
            <div class="tu-festival-body">
              <span class="os-badge os-badge--lime os-mono">
                <OsIcon name="calendar" :size="12"/>
                <span>{{ item.startDate }} ~ {{ item.endDate }}</span>
              </span>
              <h2 class="tu-card-title">{{ item.title }}</h2>
              <p v-if="item.eventTime || item.playTime" class="os-meta tu-festival-time">
                <OsIcon name="clock" :size="13"/>
                <span>{{ item.eventTime || item.playTime }}</span>
              </p>
              <p v-if="item.address" class="os-meta tu-festival-addr">
                <OsIcon name="pin" :size="13"/>
                <span>{{ item.address }}</span>
              </p>
            </div>
          </article>
        </div>

        <nav v-if="page || list.hasNext" class="tu-pagination" aria-label="소식 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
            <OsIcon name="back" :size="12"/>
            <span>이전</span>
          </button>
          <span class="os-badge os-mono">{{ page + 1 }} 페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!list.hasNext" @click="page++">
            <span>다음</span>
            <OsIcon name="forward" :size="12"/>
          </button>
        </nav>
      </template>
    </section>

    <footer class="os-statusbar">
      <span>{{ sections[section] }}</span>
      <span v-if="list" class="os-mono">{{ list.content.length }}건 표시</span>
      <span v-else-if="detail" class="os-mono">공지 #{{ noticeId }}</span>
      <span v-if="section === 'festivals'" class="os-mono">{{ applied.startDate }} ~ {{ applied.endDate }}</span>
    </footer>
  </div>
</template>

<style scoped>
.tu-app {
  height: 100%;
  min-height: 0;
  overflow: hidden;
}

.tu-tabs {
  flex: none;
  position: sticky;
  top: 0;
  z-index: 12;
  overflow-x: auto;
  flex-wrap: nowrap;
}

.tu-toolbar {
  flex: none;
  gap: 10px;
}

.tu-toolbar__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.tu-toolbar__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.tu-toolbar__title h1 {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.tu-filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.tu-filter-field {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--os-text-xs);
  font-weight: 600;
  color: var(--os-ink-2);
}

.tu-select {
  width: auto;
  min-width: 110px;
  min-height: 28px;
  padding: 3px 8px;
  font-size: var(--os-text-xs);
}

.tu-date {
  width: auto;
  min-height: 28px;
  padding: 3px 8px;
  font-size: var(--os-text-xs);
}

.tu-content {
  flex: 1;
  min-height: 0;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.tu-error-text {
  flex: 1;
}

.tu-detail {
  overflow: hidden;
}

.tu-detail__head {
  display: grid;
  justify-items: start;
  gap: 6px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.tu-detail__head h2 {
  font-size: var(--os-text-xl);
}

.tu-detail__body {
  padding: 14px 16px;
}

.tu-detail__well {
  padding: 14px;
}

.update-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.7;
}

.tu-table-wrap {
  overflow-x: auto;
}

.tu-col-type {
  width: 74px;
  white-space: nowrap;
}

.tu-col-date {
  width: 112px;
  white-space: nowrap;
}

.tu-col-views {
  width: 68px;
  text-align: right;
  white-space: nowrap;
}

.tu-notice-link {
  font-weight: 650;
  color: var(--os-ink);
}

.tu-notice-link:hover {
  color: var(--os-blue-600);
}

.tu-news-list {
  display: grid;
  gap: 10px;
}

.tu-news-card {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
}

.tu-news-card__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.tu-card-title {
  font-size: var(--os-text-md);
  line-height: 1.4;
}

.tu-summary {
  font-size: var(--os-text-sm);
  line-height: 1.6;
}

.tu-news-card__actions {
  display: flex;
  padding-top: 2px;
}

.tu-festival-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  gap: 12px;
}

.tu-festival-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.tu-festival-media {
  width: 100%;
  aspect-ratio: 16 / 10;
  height: 180px;
  margin: 0;
  padding: 0;
  border: 0;
  border-bottom: 1px solid var(--os-line-soft);
  border-radius: 0;
  overflow: hidden;
  background: var(--os-sky-50);
  flex: none;
}

.tu-festival-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.tu-festival-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--os-ink-3);
  font-size: var(--os-text-xs);
  font-weight: 600;
}

.tu-festival-time {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--os-text-xs);
}

.tu-festival-body {
  display: grid;
  align-content: start;
  justify-items: start;
  gap: 8px;
  padding: 12px 14px 14px;
}

.tu-festival-addr {
  display: inline-flex;
  align-items: flex-start;
  gap: 5px;
  font-size: var(--os-text-xs);
}

.tu-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

@media (max-width: 640px) {
  .tu-content {
    padding: 12px;
  }

  .tu-filter-form {
    width: 100%;
  }

  .tu-filter-field {
    flex: 1 1 130px;
  }

  .tu-select,
  .tu-date {
    flex: 1;
    width: 100%;
  }

  .tu-col-views {
    display: none;
  }

  .tu-festival-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
