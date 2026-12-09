<script setup>
import { computed, ref } from 'vue'
import { questions, regions, mapPositions, requests, plusDays } from './data'
import { durationLabel, money } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import TravelCalendar from './TravelCalendar.vue'

const props = defineProps({ profile: { type: Object, required: true }, uid: { type: String, default: 'tp' } })
const trip = defineModel({ type: Object, required: true })
const emit = defineEmits(['back', 'generate'])
const mode = ref('cards')
const showAll = ref(false)
const customDays = ref(false)
const error = ref('')
const regionImages = ['🏙️', '🌊', '⛰️', '⚓', '🏛️', '🌳', '🐋', '🌿', '🏯', '🏔️', '🌲', '🌾', '🏘️', '🦆', '🏛️', '🏞️', '🌋']
const transports = [['대중교통', '🚆'], ['자가용', '🚙'], ['렌터카', '🚗'], ['도보', '🥾'], ['자전거', '🚲'], ['AI 추천', '🧭']]
const regionCards = computed(() => showAll.value ? [...new Set([...props.profile.recommended, ...regions])] : props.profile.recommended)
const dateText = computed(() => trip.value.dateMode === '미정' ? '날짜 미정' : [trip.value.start, trip.value.end].filter(Boolean).join(' ~ ') || '날짜 선택 필요')

function dateMode(value) {
  trip.value.dateMode = value
  trip.value.start = ''
  trip.value.end = ''
}
function setDays(days, custom = false) {
  customDays.value = custom
  trip.value.days = days
  if (trip.value.dateMode === '직접 선택' && trip.value.start) trip.value.dateMode = '기간 기준'
  if (trip.value.start) trip.value.end = plusDays(trip.value.start, days - 1)
}
function selectDay(day) {
  const current = trip.value
  error.value = ''
  if (current.dateMode === '기간 기준') {
    current.start = day
    current.end = plusDays(day, current.days - 1)
    return
  }
  if (!current.start || current.end || day < current.start) {
    current.start = day
    current.end = ''
    return
  }
  let days = 1
  while (days <= 30 && plusDays(current.start, days - 1) !== day) days++
  if (days > 30) { error.value = '여행 기간은 최대 30일까지 선택할 수 있습니다.'; return }
  current.end = day
  current.days = days
}
function changeCompanion(value) {
  trip.value.companion = value
  trip.value.people = value === '나 홀로' ? 1 : Math.max(2, trip.value.people)
}
function changePeople(amount) {
  trip.value.people = Math.min(30, Math.max(1, trip.value.people + amount))
  if (trip.value.people > 1 && trip.value.companion === '나 홀로') trip.value.companion = '아직 미정'
}
function toggleTag(tag) {
  const tags = trip.value.tags
  trip.value.tags = tags.includes(tag) ? tags.filter(item => item !== tag) : [...tags, tag]
}
function generate() {
  error.value = ''
  if (!trip.value.region) { error.value = '여행 지역을 선택하거나 AI에게 추천받기를 눌러 주세요.'; return }
  if (trip.value.dateMode !== '미정' && !trip.value.end) { error.value = '여행 날짜를 선택하거나 날짜 미정을 선택해 주세요.'; return }
  emit('generate')
}
</script>

<template>
  <div class="tp-section-head"><h1>이번 여행 만들기</h1><p>내 여행 유형에 어울리는 곳부터 골라보세요.</p></div>
  <section class="tp-panel tp-block" :id="uid + '-region'">
    <div class="tp-between tp-wrap"><h2>어디로 갈까요?</h2><div class="tp-row"><button class="tp-chip" :aria-pressed="mode === 'cards'" @click="mode = 'cards'">지역 카드</button><button class="tp-chip" :aria-pressed="mode === 'map'" @click="mode = 'map'">지도에서 선택</button></div></div>
    <div v-if="mode === 'cards'" class="tp-region-grid">
      <button v-for="region in regionCards" :key="region" class="tp-choice" :aria-pressed="trip.region === region" @click="trip.region = region"><ChoiceArt :symbol="regionImages[regions.indexOf(region)]" :tone="regions.indexOf(region)"/><strong>{{ region }}</strong><small v-if="profile.recommended.includes(region)">취향 추천</small><span v-if="trip.region === region" class="tp-check" aria-hidden="true">✓</span></button>
    </div>
    <div v-else class="tp-korea">
      <svg viewBox="0 0 220 250" role="img" aria-label="대한민국 지역 선택 개략도"><path d="M61 33 92 18l25 9 15-3 25 11 18 9 9 22 2 28 14 24-12 26 4 25-20 27-24 13-28-9-20 12-45-7 6-20-15-16 12-19-3-23 9-17 4-22-14-9 12-11zM60 225l18-10 21 5 6 10-22 8-20-3z" fill="#d9eddf" stroke="#84b5a4" stroke-width="2"/></svg>
      <button v-for="(region, index) in regions" :key="region" :style="{ '--left': mapPositions[index][0] / 2.2 + '%', '--top': mapPositions[index][1] / 2.5 + '%' }" :aria-pressed="trip.region === region" @click="trip.region = region">{{ region }}</button>
    </div>
    <div class="tp-row"><button v-if="mode === 'cards'" class="tp-button tp-outline" @click="showAll = !showAll">{{ showAll ? '추천 지역만 보기' : '전국 지역 보기' }}</button><button class="tp-button tp-outline" @click="trip.region = profile.recommended[0]">✦ AI에게 추천받기</button><span v-if="trip.region" class="tp-selection" role="status">{{ trip.region }} 선택</span></div>
  </section>
  <div class="tp-conditions-grid">
    <section class="tp-panel tp-block" :id="uid + '-date'">
      <h2>언제, 얼마나 떠날까요?</h2>
      <div class="tp-row"><button v-for="days in [1, 2, 3, 4, 5]" :key="days" class="tp-chip" :aria-pressed="!customDays && trip.days === days" @click="setDays(days)">{{ durationLabel(days) }}</button><button class="tp-chip" :aria-pressed="!customDays && trip.days >= 6" @click="setDays(6)">5박 이상</button><button class="tp-chip" :aria-pressed="customDays" @click="setDays(trip.days, true)">직접 선택</button></div>
      <div v-if="customDays || trip.days >= 6" class="tp-row"><button class="tp-icon" aria-label="여행 하루 줄이기" :disabled="trip.days <= 1" @click="setDays(trip.days - 1, true)">−</button><b>{{ durationLabel(trip.days) }}</b><button class="tp-icon" aria-label="여행 하루 늘리기" :disabled="trip.days >= 30" @click="setDays(trip.days + 1, true)">+</button></div>
      <div class="tp-row"><button v-for="option in [['미정', '날짜 미정'], ['기간 기준', '출발일 기준'], ['직접 선택', '출발·종료 직접 선택']]" :key="option[0]" class="tp-chip" :aria-pressed="trip.dateMode === option[0]" @click="dateMode(option[0])">{{ option[1] }}</button></div>
      <TravelCalendar v-if="trip.dateMode !== '미정'" :key="trip.dateMode" :start="trip.start" :end="trip.end" :range="trip.dateMode === '직접 선택'" @select="selectDay"/>
      <p class="tp-selection">{{ dateText }}</p>
    </section>
    <section class="tp-panel tp-block" :id="uid + '-companion'">
      <h2>누구와 함께하나요?</h2>
      <div class="tp-row"><button v-for="companion in questions[0].options" :key="companion" class="tp-chip" :aria-pressed="trip.companion === companion" @click="changeCompanion(companion)">{{ companion }}</button></div>
      <div class="tp-row"><button class="tp-icon" aria-label="인원 줄이기" :disabled="trip.people <= 1" @click="changePeople(-1)">−</button><strong aria-live="polite">{{ trip.people }}명</strong><button class="tp-icon" aria-label="인원 늘리기" :disabled="trip.people >= 30" @click="changePeople(1)">+</button></div>
    </section>
    <section class="tp-panel tp-block" :id="uid + '-budget'">
      <h2>예산은 얼마인가요?</h2><p>전체 여행 인원 기준</p>
      <output class="tp-amount" for="tp-budget-range">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</output>
      <input id="tp-budget-range" aria-label="전체 여행 예산 조절" type="range" min="0" max="2000000" step="10000" :value="trip.budget ?? 0" @input="trip.budget = Number($event.target.value)">
      <div class="tp-row"><button v-for="amount in [100000, 300000, 500000, 1000000]" :key="amount" class="tp-chip" :aria-pressed="trip.budget === amount" @click="trip.budget = amount">{{ amount / 10000 }}만원</button><button class="tp-chip" :aria-pressed="trip.budget === null" @click="trip.budget = null">예산 미정</button></div>
      <details><summary>금액 직접 입력</summary><label class="tp-field">총 예산 (원)<input :value="trip.budget ?? ''" type="number" min="0" max="999999999" @change="trip.budget = $event.target.value === '' ? null : Math.min(999999999, Math.max(0, Number($event.target.value)))"></label></details>
    </section>
    <section class="tp-panel tp-block" :id="uid + '-transport'">
      <h2>어떻게 이동할까요?</h2>
      <div class="tp-transport"><button v-for="([name, symbol], index) in transports" :key="name" class="tp-choice" :aria-pressed="trip.transport === name" @click="trip.transport = name"><ChoiceArt :symbol="symbol" :tone="index"/><strong>{{ name }}</strong><span v-if="trip.transport === name" class="tp-check" aria-hidden="true">✓</span></button></div>
    </section>
  </div>
  <section class="tp-panel tp-block" :id="uid + '-requests'"><h2>이번 여행에 더하고 싶은 것</h2><div class="tp-row"><button v-for="tag in requests" :key="tag" class="tp-chip" :aria-pressed="trip.tags.includes(tag)" @click="toggleTag(tag)">{{ tag }}</button></div><details><summary>기타 요청사항</summary><label class="tp-field">기타 요청<textarea v-model="trip.notes" rows="3" maxlength="300"/></label></details></section>
  <section class="tp-panel tp-block tp-summary">
    <h2>여행 조건 확인</h2>
    <div class="tp-row">
      <a :href="'#' + uid + '-region'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-region').scrollIntoView()">{{ trip.region || '지역 미정' }}</a>
      <a :href="'#' + uid + '-date'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-date').scrollIntoView()">{{ durationLabel(trip.days) }} · {{ dateText }}</a>
      <a :href="'#' + uid + '-companion'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-companion').scrollIntoView()">{{ trip.companion }} · {{ trip.people }}명</a>
      <a :href="'#' + uid + '-budget'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-budget').scrollIntoView()">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</a>
      <a :href="'#' + uid + '-transport'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-transport').scrollIntoView()">{{ trip.transport }}</a>
      <a :href="'#' + uid + '-requests'" @click.prevent="$event.currentTarget.ownerDocument.getElementById(uid + '-requests').scrollIntoView()">{{ [...trip.tags, trip.notes].filter(Boolean).join(' · ') || '추가 요청 없음' }}</a>
    </div>
    <p v-if="error" class="tp-error" role="alert">{{ error }}</p>
    <div class="tp-between tp-wrap"><button class="tp-button tp-outline" @click="emit('back')">이전</button><button class="tp-button tp-primary" @click="generate">✦ 나만의 여행 일정 생성하기</button></div>
  </section>
</template>
