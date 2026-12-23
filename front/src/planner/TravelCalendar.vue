<script setup>
import { computed, ref } from 'vue'
import { dateKey, plusDays } from './data'
import { durationLabel } from './itinerary'
import OsIcon from '../os/OsIcon.vue'

const props = defineProps({ start: String, end: String, range: Boolean, large: Boolean })
const emit = defineEmits(['select'])
const today = dateKey(new Date())
const first = props.start || today
const month = ref(new Date(first.slice(0, 7) + '-01T12:00:00'))
const label = computed(() => new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long' }).format(month.value))
const cells = computed(() => {
  const start = dateKey(month.value)
  const count = new Date(month.value.getFullYear(), month.value.getMonth() + 1, 0).getDate()
  return [...Array(month.value.getDay()).fill(''), ...Array.from({ length: count }, (_, i) => plusDays(start, i))]
})

const selectedDaysCount = computed(() => {
  if (!props.start || !props.end) return 0
  const diff = Math.round((Date.parse(props.end) - Date.parse(props.start)) / 86400000) + 1
  return diff > 0 ? diff : 1
})

function formatShortDate(value) {
  if (!value) return '선택 전'
  return String(value).replace(/-/g, '.')
}

function changeMonth(offset) {
  month.value = new Date(month.value.getFullYear(), month.value.getMonth() + offset, 1, 12)
}
</script>

<template>
  <section class="tp-calendar" :class="{ 'tp-calendar--large': large }" aria-label="여행 날짜 달력">
    <!-- Top Month Navigation Header -->
    <div class="cal-head">
      <button type="button" class="cal-nav-btn" aria-label="이전 달" @click="changeMonth(-1)">
        <OsIcon name="back" :size="13" />
      </button>
      <strong class="cal-title os-mono">{{ label }}</strong>
      <button type="button" class="cal-nav-btn" aria-label="다음 달" @click="changeMonth(1)">
        <OsIcon name="forward" :size="13" />
      </button>
    </div>

    <!-- Selected Date Range Status Strip -->
    <div v-if="range" class="cal-selection-bar" aria-live="polite">
      <div class="cal-sel-pill" :class="{ 'is-filled': Boolean(start) }">
        <span class="cal-sel-kicker">출발</span>
        <strong class="os-mono">{{ formatShortDate(start) }}</strong>
      </div>
      <span class="cal-sel-arrow" aria-hidden="true">→</span>
      <div class="cal-sel-pill" :class="{ 'is-filled': Boolean(end) }">
        <span class="cal-sel-kicker">종료</span>
        <strong class="os-mono">{{ formatShortDate(end) }}</strong>
      </div>
      <span v-if="selectedDaysCount > 0" class="os-badge os-badge--lime cal-sel-dur">
        {{ durationLabel(selectedDaysCount) }}
      </span>
    </div>

    <!-- Weekday & Day Matrix -->
    <div class="tp-calendar-grid">
      <span
        v-for="(day, idx) in ['일', '월', '화', '수', '목', '금', '토']"
        :key="day"
        class="cal-weekday"
        :class="{ 'is-sun': idx === 0, 'is-sat': idx === 6 }"
      >{{ day }}</span>
      <template v-for="(day, index) in cells" :key="day || index">
        <button
          v-if="day"
          type="button"
          class="cal-day os-mono"
          :disabled="day < today"
          :aria-label="day"
          :aria-pressed="day === start || day === end"
          :class="{
            'tp-in-range': start && end && day > start && day < end,
            'is-start': Boolean(start && day === start),
            'is-end': Boolean(end && day === end),
            'is-single': Boolean(start && end && start === end && day === start),
            'is-today': day === today,
          }"
          @click="emit('select', day)"
        >
          <span class="cal-day__num">{{ Number(day.slice(-2)) }}</span>
          <span
            v-if="start && day === start && end && day === end"
            class="cal-day__tag"
            aria-hidden="true"
          >당일</span>
          <span
            v-else-if="start && day === start"
            class="cal-day__tag"
            aria-hidden="true"
          >출발</span>
          <span
            v-else-if="end && day === end"
            class="cal-day__tag"
            aria-hidden="true"
          >종료</span>
          <span
            v-else-if="day === today"
            class="cal-day__today-dot"
            aria-hidden="true"
          />
        </button>
        <span v-else class="cal-empty" aria-hidden="true"></span>
      </template>
    </div>

    <p class="cal-foot os-meta">
      <OsIcon name="calendar" :size="12" />
      <span>
        {{
          range && start && !end
            ? '종료일을 선택하세요 (당일치기는 같은 날 한 번 더 클릭)'
            : range && start && end
              ? '날짜가 선택되었어요. 다른 날짜를 누르면 새로 고를 수 있어요.'
              : range
                ? '출발일과 종료일을 차례로 선택하세요 (최대 7일).'
                : '출발일을 선택하세요.'
        }}
      </span>
    </p>
  </section>
</template>

<style scoped>
.tp-calendar {
  width: 100%;
  max-width: 396px;
  margin: 0 auto;
  padding: 14px 16px 12px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 14px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
  box-shadow:
    inset 0 1px 0 #ffffff,
    0 12px 28px -18px rgba(24, 58, 138, 0.28);
}

.tp-calendar--large {
  max-width: 428px;
  padding: 15px 18px 13px;
}

.cal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 8px;
  margin-bottom: 10px;
  border: 1px solid var(--os-line-soft);
  border-radius: 10px;
  background: linear-gradient(180deg, #f3f9ff 0%, #e7f3ff 100%);
}

.cal-nav-btn {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid var(--os-line);
  border-radius: 8px;
  background: #ffffff;
  color: var(--os-blue-700);
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast);
}

.cal-nav-btn:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  transform: translateY(-1px);
}

.cal-title {
  font-size: 14.5px;
  font-weight: 800;
  letter-spacing: -0.01em;
  color: var(--os-ink);
}

/* Selected Start/End Summary Strip */
.cal-selection-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  padding: 7px 9px;
  border: 1.5px dotted var(--os-blue-300, #93c5fd);
  border-radius: 10px;
  background: rgba(240, 248, 255, 0.72);
  flex-wrap: wrap;
}

.cal-sel-pill {
  flex: 1 1 92px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid var(--os-line);
  border-radius: 7px;
  background: #ffffff;
  font-size: 11px;
  color: var(--os-ink-3);
  transition: border-color var(--os-fast), background var(--os-fast);
}

.cal-sel-pill.is-filled {
  border-color: var(--os-blue-500);
  background: linear-gradient(180deg, #ffffff 0%, #eaf4ff 100%);
  color: var(--os-blue-700);
}

.cal-sel-kicker {
  font-size: 10px;
  font-weight: 700;
  color: var(--os-blue-600);
}

.cal-sel-pill strong {
  font-size: 11.5px;
  font-weight: 750;
}

.cal-sel-arrow {
  font-size: 11px;
  font-weight: 800;
  color: var(--os-blue-500);
}

.cal-sel-dur {
  font-size: 10.5px;
  flex: none;
}

.tp-calendar-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
}

.cal-weekday {
  text-align: center;
  font-size: 11.5px;
  font-weight: 750;
  color: var(--os-ink-3);
  padding: 4px 0 5px;
}

.cal-weekday.is-sun {
  color: var(--os-coral);
}

.cal-weekday.is-sat {
  color: var(--os-blue-600);
}

.cal-day {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  height: 40px;
  padding: 0;
  border: 1.5px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: var(--os-ink);
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.cal-day__num {
  line-height: 1.1;
}

.cal-day__tag {
  font-family: var(--os-font-sans);
  font-size: 8.5px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1;
  color: #f4ff99;
}

.cal-day__today-dot {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--os-blue-500);
}

.cal-day:hover:not(:disabled):not([aria-pressed='true']) {
  background: #edf6ff;
  border-color: #7cb5ff;
  transform: translateY(-1px);
}

.cal-day.is-today:not([aria-pressed='true']) {
  border: 1.5px dotted var(--os-blue-500);
  background: rgba(235, 246, 255, 0.72);
  color: var(--os-blue-700);
  font-weight: 800;
}

/* Soft luminous aqua-lime range ribbon between start & end */
.cal-day.tp-in-range {
  border-color: rgba(96, 165, 250, 0.55);
  border-style: dashed;
  background: linear-gradient(180deg, rgba(224, 243, 255, 0.94) 0%, rgba(237, 255, 194, 0.62) 100%);
  color: #163a8c;
  font-weight: 750;
}

/* Selected Start / End Date Pill */
.cal-day[aria-pressed='true'] {
  background: linear-gradient(145deg, #4b8bff 0%, #2563eb 65%, #1d4ed8 100%);
  border-color: #1e40af;
  color: #ffffff;
  font-weight: 800;
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.45),
    0 4px 10px -3px rgba(37, 99, 235, 0.52);
}

.cal-day.is-start:not(.is-end) {
  border-radius: 10px 6px 6px 10px;
}

.cal-day.is-end:not(.is-start) {
  border-radius: 6px 10px 10px 6px;
}

.cal-day.is-single {
  border-radius: 10px;
}

.cal-day:disabled {
  color: #c8d3e3;
  cursor: not-allowed;
}

.cal-empty {
  height: 40px;
}

.cal-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
  padding-top: 9px;
  border-top: 1px dashed var(--os-line);
  font-size: 11px;
}

@media (max-width: 600px) {
  .tp-calendar,
  .tp-calendar--large {
    max-width: 100%;
    padding: 12px;
  }
  .cal-day,
  .cal-empty {
    height: 36px;
    font-size: 12px;
  }
}
</style>
