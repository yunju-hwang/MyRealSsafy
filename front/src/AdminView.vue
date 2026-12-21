<script setup>
import { computed, ref, watch } from 'vue'
import { analyticsToday, report } from './analytics'
import AdminOperations from './AdminOperations.vue'

const period = ref(7)
const sample = ref(false)
const selected = ref(null)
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
watch([period, sample], () => { selected.value = null })
function csv() {
  const rows = ['date,page_views', ...series.value.map(item => item.date + ',' + item.visits)]
  const url = URL.createObjectURL(new Blob(['\ufeff' + rows.join('\r\n')], { type: 'text/csv;charset=utf-8;' }))
  const link = document.createElement('a')
  link.href = url
  link.download = (sample.value ? 'enjoytrip-sample-' : 'enjoytrip-local-') + period.value + 'days.csv'
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
</script>

<template>
  <div class="ops-view">
    <section class="remaining-cover ops-cover console-band">
      <div><h1>관리자 대시보드</h1><p>페이지 조회 추이를 확인하고 운영 현황을 관리하세요.</p></div>
    </section>
    <AdminOperations/>
    <div class="ops-toolbar ops-dataset"><div><h2>페이지 방문 현황</h2><p>{{ sample ? '시연용 예시 데이터 · 실제 집계와 별도' : '이 브라우저의 페이지 조회 수 · 한국 시간 기준 · 관리자 및 인증 화면 제외' }}</p></div><div class="actions"><button class="secondary" :aria-pressed="sample" @click="sample = !sample">{{ sample ? '내 브라우저 데이터 보기' : '예시 데이터 보기' }}</button><button class="secondary" @click="csv">CSV 내려받기</button></div></div>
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
  </div>
</template>
