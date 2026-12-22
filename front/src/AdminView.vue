<script setup>
import { computed, ref, watch } from 'vue'
import { analyticsToday, report } from './analytics'
import OsIcon from './os/OsIcon.vue'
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
const bars = computed(() => {
  const count = series.value.length
  const plotLeft = 48
  const plotWidth = 648
  const slot = plotWidth / count
  const barWidth = Math.max(6, Math.min(34, slot * 0.62))
  return series.value.map((item, index) => {
    const height = Math.max(item.visits > 0 ? 3 : 0, (item.visits / ceiling.value) * 158)
    const cx = plotLeft + slot * (index + 0.5)
    return {
      ...item,
      x: cx - barWidth / 2,
      cx,
      y: 182 - height,
      width: barWidth,
      height,
      slotX: plotLeft + slot * index,
      slotW: slot,
    }
  })
})
const ticks = computed(() => [0, 1, 2, 3, 4].map(index => ({ y: 182 - index * 158 / 4, value: index * ceiling.value / 4 })))
const activePoint = computed(() => bars.value.find(bar => bar.date === selected.value) || bars.value.at(-1))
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
  <div class="os-app mon-app">
    <div class="os-toolbar mon-toolbar">
      <div class="mon-heading">
        <OsIcon name="admin" :size="18"/>
        <h1 class="mon-title">관리자 대시보드</h1>
        <span class="os-badge" :class="sample ? 'os-badge--sun' : 'os-badge--blue'">
          {{ sample ? '시연 데이터' : '로컬 운영 미리보기' }}
        </span>
      </div>
      <span class="os-toolbar__spacer"/>
      <div class="mon-controls" role="group" aria-label="조회 기간 선택">
        <button
          v-for="days in [7, 14, 30]"
          :key="days"
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="period === days"
          @click="period = days"
        >
          {{ days }}일
        </button>
      </div>
      <button type="button" class="os-btn os-btn--sm" :aria-pressed="sample" @click="sample = !sample">
        {{ sample ? '내 브라우저 데이터 보기' : '예시 데이터 보기' }}
      </button>
      <button type="button" class="os-btn os-btn--sm os-btn--primary" @click="csv">
        <OsIcon name="download" :size="13"/>
        <span>CSV 내려받기</span>
      </button>
    </div>

    <div class="mon-scroll-body">
      <div class="mon-ops-wrap">
        <AdminOperations/>
      </div>

      <div class="mon-kpi-strip" role="region" aria-label="핵심 지표">
        <div class="mon-kpi">
          <span class="mon-kpi__label">기간 내 페이지 조회</span>
          <strong class="mon-kpi__value os-mono">{{ number(total) }}회</strong>
          <span class="mon-kpi__meta">{{ delta }}</span>
        </div>
        <div class="mon-kpi">
          <span class="mon-kpi__label">오늘의 조회</span>
          <strong class="mon-kpi__value os-mono">{{ number(series.at(-1)?.visits || 0) }}회</strong>
          <span class="mon-kpi__meta os-mono">{{ analyticsToday() }}</span>
        </div>
        <div class="mon-kpi">
          <span class="mon-kpi__label">일평균 조회</span>
          <strong class="mon-kpi__value os-mono">{{ number(Math.round(total / period)) }}회</strong>
          <span class="mon-kpi__meta">최근 {{ period }}일 기준</span>
        </div>
        <div class="mon-kpi">
          <span class="mon-kpi__label">가장 많이 본 화면</span>
          <strong class="mon-kpi__value">{{ best?.visits ? best.name : '집계 대기' }}</strong>
          <span class="mon-kpi__meta os-mono">{{ number(best?.visits || 0) }}회</span>
        </div>
      </div>

      <div class="mon-body">
      <div class="mon-grid">
        <div class="mon-left">
          <section class="os-well mon-chart-well" aria-label="일별 방문 추이">
            <div class="mon-pane-head">
              <div>
                <h2 class="mon-pane-title">일별 방문 추이</h2>
                <p class="os-meta">
                  {{ sample ? '시연용 예시 데이터 · 실제 집계와 별도' : '이 브라우저의 페이지 조회 수 · 한국 시간 기준 · 관리자 및 인증 화면 제외' }}
                </p>
              </div>
              <div class="mon-active-readout os-mono">
                <span>{{ activePoint?.date }}</span>
                <strong>{{ number(activePoint?.visits || 0) }}회</strong>
              </div>
            </div>

            <svg class="mon-plot" viewBox="0 0 718 214" role="img" :aria-label="'최근 ' + period + '일 일별 페이지 조회 추이'">
              <g v-for="tick in ticks" :key="tick.y">
                <line x1="48" x2="696" :y1="tick.y" :y2="tick.y" stroke="#e3eaf6" stroke-width="1"/>
                <text x="42" :y="tick.y + 4" text-anchor="end" class="mon-axis-text">{{ number(tick.value) }}</text>
              </g>
              <line x1="48" x2="696" y1="182" y2="182" stroke="#8ea3c9" stroke-width="1"/>
              <g v-for="(bar, index) in bars" :key="bar.date">
                <rect
                  :x="bar.x"
                  :y="bar.y"
                  :width="bar.width"
                  :height="bar.height"
                  rx="1"
                  :fill="activePoint?.date === bar.date ? '#3d72e0' : '#a9c6f0'"
                  :stroke="activePoint?.date === bar.date ? '#21479c' : '#6f9be8'"
                  stroke-width="1"
                />
                <text
                  v-if="index === bars.length - 1 || index % Math.ceil(period / 7) === 0"
                  :x="bar.cx"
                  y="200"
                  text-anchor="middle"
                  class="mon-axis-text"
                >
                  {{ bar.date.slice(5) }}
                </text>
                <rect
                  :x="bar.slotX"
                  y="18"
                  :width="bar.slotW"
                  height="168"
                  fill="transparent"
                  class="mon-bar-hit"
                  @pointerenter="selected = bar.date"
                  @click="selected = bar.date"
                >
                  <title>{{ bar.date }} · {{ bar.visits }}회</title>
                </rect>
              </g>
            </svg>
          </section>

          <section class="os-well mon-table-well" aria-label="일별 수치 표">
            <div class="mon-pane-head mon-pane-head--compact">
              <h2 class="mon-pane-title">일별 조회 기록</h2>
              <span class="os-meta os-mono">{{ series.length }}일</span>
            </div>
            <div class="mon-table-scroll">
              <table class="os-table">
                <thead>
                  <tr>
                    <th scope="col">날짜</th>
                    <th scope="col">조회 수</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="item in series"
                    :key="item.date"
                    :class="{ 'is-selected-row': activePoint?.date === item.date }"
                    @click="selected = item.date"
                  >
                    <td class="os-mono">{{ item.date }}</td>
                    <td class="os-mono">{{ number(item.visits) }}회</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </div>

        <section class="os-panel mon-ranking-panel" aria-label="화면별 조회 순위">
          <div class="mon-pane-head mon-pane-head--compact">
            <h2 class="mon-pane-title">화면별 조회 순위</h2>
            <span class="os-meta">최근 {{ period }}일</span>
          </div>
          <ol class="mon-ranking">
            <li v-for="(item, idx) in stats.ranking" :key="item.path" class="mon-ranking__item">
              <div class="mon-ranking__row">
                <span class="mon-rank-num os-mono">{{ String(idx + 1).padStart(2, '0') }}</span>
                <RouterLink class="mon-rank-link" :to="item.path">{{ item.name }}</RouterLink>
                <strong class="os-mono">{{ number(item.visits) }}회</strong>
              </div>
              <div class="os-progress" :aria-label="item.name + ' 조회 비율'">
                <span :style="{ width: Math.round((item.visits / (best?.visits || 1)) * 100) + '%' }"/>
              </div>
            </li>
          </ol>
        </section>
      </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.mon-app {
  height: 100%;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
}

.mon-toolbar {
  flex: none;
  gap: 8px;
}

.mon-scroll-body {
  display: flex;
  flex-direction: column;
  flex: 0 0 auto;
}

.mon-ops-wrap {
  padding: 14px 14px 12px;
  border-bottom: 1px solid var(--os-line);
}

.mon-heading {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mon-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.mon-controls {
  display: inline-flex;
  gap: 4px;
}

.mon-kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border-bottom: 1px solid var(--os-line);
  background: var(--os-white);
}

.mon-kpi {
  display: grid;
  gap: 2px;
  padding: 10px 14px;
  border-right: 1px solid var(--os-line-soft);
}

.mon-kpi:last-child {
  border-right: 0;
}

.mon-kpi__label {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
  font-weight: 600;
}

.mon-kpi__value {
  font-size: var(--os-text-lg);
  color: var(--os-ink);
  font-weight: 750;
}

.mon-kpi__meta {
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
}

.mon-body {
  padding: 14px;
}

.mon-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(260px, 1fr);
  gap: 14px;
  align-items: start;
}

.mon-left {
  display: grid;
  gap: 14px;
}

.mon-chart-well {
  padding: 12px 14px;
}

.mon-pane-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.mon-pane-head--compact {
  align-items: center;
  padding: 10px 12px;
  margin-bottom: 0;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.mon-pane-title {
  font-size: var(--os-text-sm);
  font-weight: 700;
}

.mon-active-readout {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 3px 8px;
  border: 1px solid var(--os-sky-300);
  border-radius: var(--os-radius-xs);
  background: var(--os-sky-50);
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
  white-space: nowrap;
}

.mon-plot {
  width: 100%;
  height: auto;
  display: block;
}

.mon-axis-text {
  font-family: var(--os-font-mono);
  font-size: 11px;
  fill: var(--os-ink-3);
}

.mon-bar-hit {
  cursor: pointer;
}

.mon-table-well {
  overflow: hidden;
}

.mon-table-scroll {
  overflow-x: auto;
}

.is-selected-row td {
  background: var(--os-sky-100);
  font-weight: 600;
}

.mon-ranking-panel {
  overflow: hidden;
}

.mon-ranking {
  list-style: none;
  display: grid;
  gap: 10px;
  padding: 12px;
}

.mon-ranking__item {
  display: grid;
  gap: 5px;
}

.mon-ranking__row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--os-text-sm);
}

.mon-rank-num {
  color: var(--os-ink-3);
  font-size: var(--os-text-xs);
}

.mon-rank-link {
  flex: 1;
  min-width: 0;
  font-weight: 600;
}

@media (max-width: 900px) {
  .mon-kpi-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .mon-kpi {
    border-bottom: 1px solid var(--os-line-soft);
  }

  .mon-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 520px) {
  .mon-kpi-strip {
    grid-template-columns: minmax(0, 1fr);
  }

  .mon-kpi {
    border-right: 0;
  }
}
</style>
