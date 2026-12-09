<script setup>
import { computed, ref } from 'vue'
import { dateKey, plusDays } from './data'

const props = defineProps({ start: String, end: String, range: Boolean })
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
  <section class="tp-calendar" aria-label="여행 날짜 달력">
    <div class="tp-between">
      <button type="button" class="tp-icon" aria-label="이전 달" @click="changeMonth(-1)">‹</button><strong>{{ label }}</strong><button type="button" class="tp-icon" aria-label="다음 달" @click="changeMonth(1)">›</button>
    </div>
    <div class="tp-calendar-grid">
      <span v-for="day in ['일', '월', '화', '수', '목', '금', '토']" :key="day" class="tp-weekday">{{ day }}</span>
      <template v-for="(day, index) in cells" :key="day || index">
        <button v-if="day" type="button" :disabled="day < today" :aria-label="day" :aria-pressed="day === start || day === end" :class="{ 'tp-in-range': start && end && day > start && day < end }" @click="emit('select', day)">{{ Number(day.slice(-2)) }}</button>
        <span v-else></span>
      </template>
    </div>
    <p>{{ range && start && !end ? '종료일을 선택하세요.' : range ? '출발일과 종료일을 선택하세요.' : '출발일을 선택하세요.' }}</p>
  </section>
</template>
