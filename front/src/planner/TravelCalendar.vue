<script setup>
import { computed, ref } from 'vue'
import { dateKey, plusDays } from './data'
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
function changeMonth(offset) {
  month.value = new Date(month.value.getFullYear(), month.value.getMonth() + offset, 1, 12)
}
</script>

<template>
  <section class="tp-calendar os-well" :class="{ 'tp-calendar--large': large }" aria-label="여행 날짜 달력">
    <div class="cal-head">
      <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="이전 달" @click="changeMonth(-1)">
        <OsIcon name="back" :size="14" />
      </button>
      <strong class="cal-title os-mono">{{ label }}</strong>
      <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="다음 달" @click="changeMonth(1)">
        <OsIcon name="forward" :size="14" />
      </button>
    </div>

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
            'is-today': day === today,
          }"
          @click="emit('select', day)"
        >{{ Number(day.slice(-2)) }}</button>
        <span v-else class="cal-empty" aria-hidden="true"></span>
      </template>
    </div>

    <p class="cal-foot os-meta">
      <OsIcon name="calendar" :size="13" />
      <span>
        {{
          range && start && !end
            ? '종료일을 선택하세요 (당일치기는 같은 날 한 번 더 클릭)'
            : range && start && end
              ? '날짜가 선택되었어요. 다른 날짜를 클릭하면 새로 고를 수 있어요.'
              : range
                ? '달력에서 출발일과 종료일을 차례로 선택하세요 (최대 7일).'
                : '출발일을 선택하세요.'
        }}
      </span>
    </p>
  </section>
</template>

<style scoped>
.tp-calendar {
  width: 100%;
  max-width: 420px;
  padding: 12px 14px;
  background: var(--os-white);
}

.tp-calendar--large {
  max-width: 100%;
  padding: 20px 24px;
}

.tp-calendar--large .cal-head {
  padding-bottom: 12px;
  margin-bottom: 12px;
}

.tp-calendar--large .cal-title {
  font-size: 17px;
  letter-spacing: -0.01em;
}

.tp-calendar--large .tp-calendar-grid {
  gap: 6px;
}

.tp-calendar--large .cal-weekday {
  font-size: 13px;
  padding: 6px 0;
}

.tp-calendar--large .cal-day,
.tp-calendar--large .cal-empty {
  height: 52px;
  font-size: 15px;
  border-radius: 10px;
}

.tp-calendar--large .cal-foot {
  margin-top: 12px;
  padding-top: 10px;
  font-size: 12.5px;
}

@media (max-width: 600px) {
  .tp-calendar--large {
    padding: 14px 12px;
  }
  .tp-calendar--large .cal-day,
  .tp-calendar--large .cal-empty {
    height: 44px;
    font-size: 14px;
  }
}

.cal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 8px;
  margin-bottom: 8px;
  border-bottom: 1px solid var(--os-line-soft);
}

.cal-title {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
}

.tp-calendar-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 3px;
}

.cal-weekday {
  text-align: center;
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink-3);
  padding: 4px 0;
}

.cal-weekday.is-sun {
  color: var(--os-coral);
}

.cal-weekday.is-sat {
  color: var(--os-blue-600);
}

.cal-day {
  display: grid;
  place-items: center;
  height: 36px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: var(--os-radius-sm);
  background: transparent;
  color: var(--os-ink);
  font-size: var(--os-text-xs);
  font-weight: 600;
  transition: background var(--os-fast), border-color var(--os-fast);
}

.cal-day:hover:not(:disabled) {
  background: var(--os-sky-100);
  border-color: var(--os-sky-300);
}

.cal-day.is-today:not([aria-pressed='true']) {
  border-color: var(--os-blue-400);
  color: var(--os-blue-700);
}

.cal-day.tp-in-range {
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.cal-day[aria-pressed='true'] {
  background: var(--os-blue-500);
  border-color: var(--os-blue-700);
  color: var(--os-white);
  font-weight: 700;
}

.cal-day:disabled {
  color: var(--os-line);
  cursor: not-allowed;
}

.cal-empty {
  height: 36px;
}

.cal-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--os-line-soft);
  font-size: var(--os-text-xs);
}
</style>
