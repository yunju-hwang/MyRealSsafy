<script setup>
import { computed, ref, watch } from 'vue'
import { analyticsToday, report } from './analytics'
import { communityPosts, deletePost, hiddenPosts, toggleHiddenPost } from './communityData'

const period = ref(7)
const sample = ref(false)
const selected = ref(null)
const tab = ref('overview')
const status = ref('')
const pageFilter = ref('')
const visibility = ref('all')
const pendingDeletion = ref(null)
const tabs = [['overview', '대시보드'], ['posts', '게시글 관리']]
const stats = computed(() => report(period.value, sample.value))
const series = computed(() => stats.value.series)
const total = computed(() => series.value.reduce((sum, item) => sum + item.visits, 0))
const ceiling = computed(() => Math.max(4, Math.ceil(Math.max(...series.value.map(item => item.visits)) / 4) * 4))
const best = computed(() => stats.value.ranking[0])
const number = value => new Intl.NumberFormat('ko-KR').format(value)
const delta = computed(() => {
  if (!stats.value.previousTotal) return '직전 기간 집계 없음'
  const rate = Math.round((total.value / stats.value.previousTotal - 1) * 100)
  return (rate > 0 ? '+' : '') + rate + '% · 직전 기간 대비'
})
const points = computed(() => series.value.map((item, index) => ({
  ...item, x: 48 + index * 646 / (series.value.length - 1),
  y: 182 - item.visits * 162 / ceiling.value,
})))
const ticks = computed(() => [0, 1, 2, 3, 4].map(index => ({ y: 182 - index * 162 / 4, value: index * ceiling.value / 4 })))
const activePoint = computed(() => points.value.find(point => point.date === selected.value) || points.value.at(-1))
const postResults = computed(() => communityPosts.filter(post =>
  (post.title + ' ' + post.body).includes(pageFilter.value.trim()) &&
  (visibility.value === 'all' || hiddenPosts.includes(post.id) === (visibility.value === 'hidden'))
))
const hiddenCount = computed(() => communityPosts.filter(post => hiddenPosts.includes(post.id)).length)
watch([period, sample], () => { selected.value = null })
function openTab(nextTab, nextVisibility = 'all') {
  tab.value = nextTab
  pageFilter.value = ''
  status.value = ''
  visibility.value = nextVisibility
  pendingDeletion.value = null
}


function csv() {
  const rows = ['date,page_views', ...series.value.map(item => item.date + ',' + item.visits)]
  const url = URL.createObjectURL(new Blob(['\ufeff' + rows.join('\r\n')], { type: 'text/csv;charset=utf-8;' }))
  const link = document.createElement('a')
  link.href = url
  link.download = (sample.value ? 'enjoytrip-sample-' : 'enjoytrip-local-') + period.value + 'days.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
function togglePost(post) {
  const persisted = toggleHiddenPost(post.id)
  status.value = persisted ? '이 브라우저의 게시글 공개 상태를 변경했습니다.' : '저장 공간을 사용할 수 없습니다.'
}
function confirmDeletion() {
  const post = pendingDeletion.value
  if (!post) return
  if (!deletePost(post.id)) {
    status.value = '게시글을 삭제할 수 없습니다.'
    return
  }
  status.value = '게시글을 이 브라우저에서 삭제했습니다.'
  pendingDeletion.value = null
}
</script>

<template>
  <div class="ops-view">
    <section class="remaining-cover ops-cover">
      <div><h1>관리자 대시보드</h1><p>페이지 조회 추이를 확인하고 운영 현황을 관리하세요.</p></div>
      <span class="remaining-pill">로컬 운영 미리보기</span>
    </section>
    <nav class="remaining-tabs" aria-label="관리 메뉴"><button v-for="[key, name] in tabs" :key="key" :aria-pressed="tab === key" @click="openTab(key)">{{ name }}</button></nav>
    <template v-if="tab === 'overview'">
      <div class="ops-toolbar"><div><h2>페이지 방문 현황</h2><p>{{ sample ? '시연용 예시 데이터 · 실제 집계와 별도' : '이 브라우저의 페이지 조회 수 · 한국 시간 기준 · 관리자 및 인증 화면 제외' }}</p></div><div class="actions"><button class="secondary" :aria-pressed="sample" @click="sample = !sample">{{ sample ? '내 브라우저 데이터 보기' : '예시 데이터 보기' }}</button><button class="secondary" @click="csv">CSV 내려받기</button></div></div>
      <div class="ops-metrics">
        <article class="panel"><span>기간 내 페이지 조회</span><strong>{{ number(total) }}회</strong><p>{{ delta }}</p></article>
        <article class="panel"><span>오늘의 조회</span><strong>{{ number(series.at(-1)?.visits || 0) }}회</strong><p>{{ analyticsToday() }}</p></article>
        <article class="panel"><span>일평균 조회</span><strong>{{ number(Math.round(total / period)) }}회</strong><p>최근 {{ period }}일 기준</p></article>
        <article class="panel"><span>가장 많이 본 화면</span><strong>{{ best?.visits ? best.name : '집계 대기' }}</strong><p>{{ number(best?.visits || 0) }}회</p></article>
      </div>
      <div class="ops-grid">
        <section class="panel ops-chart">
          <div class="ops-toolbar"><div><h2>일별 방문 추이</h2><p>{{ activePoint?.date }} · {{ number(activePoint?.visits || 0) }}회</p></div><div class="actions"><button v-for="days in [7,14,30]" :key="days" class="remaining-chip" :aria-pressed="period === days" @click="period = days">{{ days }}일</button></div></div>
          <svg class="ops-plot" viewBox="0 0 718 218" role="img" :aria-label="'최근 ' + period + '일 일별 페이지 조회 추이'">
            <defs><linearGradient id="ops-fill" x2="0" y2="1"><stop stop-color="#76aaff" stop-opacity=".43"/><stop offset="1" stop-color="#b7d8ff" stop-opacity=".05"/></linearGradient></defs>
            <g v-for="tick in ticks" :key="tick.y"><line x1="48" x2="694" :y1="tick.y" :y2="tick.y" stroke="#dfe9f7"/><text x="42" :y="tick.y + 4" text-anchor="end">{{ number(tick.value) }}</text></g>
            <polygon :points="'48,182 ' + points.map(point => point.x + ',' + point.y).join(' ') + ' 694,182'" fill="url(#ops-fill)"/>
            <polyline :points="points.map(point => point.x + ',' + point.y).join(' ')" fill="none" stroke="#316cce" stroke-width="3" stroke-linejoin="round"/>
            <g v-for="(point, index) in points" :key="point.date"><circle :cx="point.x" :cy="point.y" :r="activePoint?.date === point.date ? 5 : 2.5" fill="#316cce"/><text v-if="index === points.length - 1 || index % Math.ceil(period / 7) === 0" :x="point.x" y="204" :text-anchor="index === points.length - 1 ? 'end' : 'middle'">{{ point.date.slice(5) }}</text><circle :cx="point.x" :cy="point.y" :r="period === 30 ? 10 : 15" fill="transparent" @pointerenter="selected = point.date" @click="selected = point.date"><title>{{ point.date }} · {{ point.visits }}회</title></circle></g>
          </svg>
          <details><summary>일별 수치 보기</summary><table class="ops-table"><thead><tr><th scope="col">날짜</th><th scope="col">조회 수</th></tr></thead><tbody><tr v-for="item in series" :key="item.date"><td>{{ item.date }}</td><td>{{ number(item.visits) }}회</td></tr></tbody></table></details>
        </section>
        <section class="panel stack"><h2>화면별 조회 순위</h2><ol class="ops-ranking"><li v-for="item in stats.ranking" :key="item.path"><div><RouterLink :to="item.path">{{ item.name }}</RouterLink><strong>{{ number(item.visits) }}회</strong></div><meter :min="0" :max="best?.visits || 1" :value="item.visits" :aria-label="item.name"/></li></ol></section>
      </div>
      <section class="panel stack ops-management">
        <h2>운영 현황</h2>
        <div class="ops-management-links">
          <button class="secondary" @click="openTab('posts', 'hidden')"><span>숨김 게시글</span><strong>{{ hiddenCount }}건 →</strong></button>
        </div>
      </section>
    </template>
    <section v-else class="panel stack">
      <h2>게시글 관리</h2>
      <p>이 브라우저의 커뮤니티에서 게시글을 숨기거나 다시 공개하거나 삭제할 수 있습니다.</p>
      <div class="ops-filters">
        <label class="field">검색<input v-model="pageFilter" type="search" placeholder="게시글 제목 또는 본문"></label>
        <label class="field">공개 상태<select v-model="visibility"><option value="all">전체</option><option value="public">공개</option><option value="hidden">숨김</option></select></label>
      </div>
      <p role="status">{{ status }}</p>
      <section v-if="pendingDeletion" class="panel stack" aria-labelledby="delete-post-heading">
        <h3 id="delete-post-heading">게시글 삭제 확인</h3>
        <p>‘{{ pendingDeletion.title }}’ 게시글을 삭제하면 이 브라우저에서 복구할 수 없습니다.</p>
        <div class="actions"><button class="secondary" @click="pendingDeletion = null">취소</button><button class="secondary ops-danger" @click="confirmDeletion">삭제 확인</button></div>
      </section>
      <p v-if="!postResults.length">조건에 맞는 항목이 없습니다.</p>
      <div v-else class="ops-table-wrap">
        <table class="ops-table"><thead><tr><th scope="col">게시글</th><th scope="col">카테고리</th><th scope="col">상태</th><th scope="col">관리</th></tr></thead><tbody><tr v-for="post in postResults" :key="post.id"><td><details><summary>{{ post.title }}</summary><p class="ops-post-body">{{ post.body }}</p></details></td><td>{{ post.category }}</td><td>{{ hiddenPosts.includes(post.id) ? '숨김' : '공개' }}</td><td><button class="secondary" :aria-label="post.title + (hiddenPosts.includes(post.id) ? ' 다시 공개' : ' 숨기기')" @click="togglePost(post)">{{ hiddenPosts.includes(post.id) ? '다시 공개' : '숨기기' }}</button> <button class="secondary ops-danger" :disabled="!!pendingDeletion" @click="pendingDeletion = post; status = ''">삭제</button></td></tr></tbody></table>
      </div>
    </section>
  </div>
</template>
