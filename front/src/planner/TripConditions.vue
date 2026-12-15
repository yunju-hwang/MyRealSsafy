<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import { questions, regions, mapPositions, requests, dateKey, plusDays } from './data'
import { durationLabel, money } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import RegionDiorama from '../RegionDiorama.vue'
import TravelCalendar from './TravelCalendar.vue'

const props = defineProps({ profile: { type: Object, required: true }, uid: { type: String, default: 'tp' }, showBack: Boolean })
const trip = defineModel({ type: Object, required: true })
const emit = defineEmits(['back', 'generate'])

const base = import.meta.env.BASE_URL
const mode = ref('cards')
const showAll = ref(false)
const customDays = ref(false)
const error = ref('')
const activeStep = ref(0)
const isSwiping = ref(false)
const swipeOffsetPx = ref(0)
const isSpinningRoulette = ref(false)
const chooseMultipleThemes = ref(trip.value.tags.length > 1)
const deck = ref(null)

let autoAdvanceTimer = null
let rouletteTimer = null
let swipePointerId = null
let swipeStartX = 0
let swipeStartY = 0
let swipeStartTime = 0

const stepMeta = [
  { id: 'region', badge: '01', label: '목적지' },
  { id: 'date', badge: '02', label: '기간·날짜' },
  { id: 'time', badge: '03', label: '여행 시간' },
  { id: 'companion', badge: '04', label: '동행' },
  { id: 'transport', badge: '05', label: '이동 수단' },
  { id: 'budget', badge: '06', label: '예산' },
  { id: 'requests', badge: '07', label: '여행 테마' },
  { id: 'summary', badge: '08', label: '탑승권' },
]

const regionArtAssets = {
  제주: 'landmarks/hallasan-3d.png',
  서울: 'landmarks/namsan-3d.png',
  부산: 'landmarks/gwangan-3d.png',
  강원: 'landmarks/seoraksan-3d.png',
  경기: 'landmarks/hwaseong-3d.png',
  인천: 'landmarks/incheon-bridge-3d.png',
  충북: 'landmarks/dodam-3d.png',
  충남: 'landmarks/muryeong-3d.png',
  전북: 'landmarks/hanok-3d.png',
  전남: 'landmarks/suncheon-3d.png',
  경북: 'landmarks/cheomseongdae-3d.png',
}

const regionImages = ['🏙️', '🌊', '⛰️', '⚓', '🏛️', '🌳', '🐋', '🌿', '🏯', '🏔️', '🌲', '🌾', '🏘️', '🦆', '🏛️', '🏞️', '🌋']
const transports = [['대중교통', '🚆'], ['자가용', '🚙'], ['렌터카', '🚗'], ['도보', '🥾'], ['자전거', '🚲'], ['AI 추천', '🧭']]
const companionIcons = {
  '나 홀로': '🎒',
  '연인': '💞',
  '친구': '🧑‍🤝‍🧑',
  '가족': '🏡',
  '동료': '☕',
  '반려동물': '🐕',
  '단체 여행': '🚌',
  '아직 미정': '🧭',
  '아이와 함께': '🧸',
}
const featuredRegions = ['제주', '서울', '부산']

const departureBadge = computed(() => {
  if (trip.value.dateMode === '미정' || !trip.value.start) return ''
  const days = (Date.parse(trip.value.start) - Date.parse(dateKey(new Date()))) / 86400000
  return days > 0 ? 'D-' + days : days === 0 ? 'D-DAY' : ''
})

const regionCards = computed(() => {
  const options = [...new Set([...featuredRegions, ...props.profile.recommended, ...regions])]
  return showAll.value ? options : [...new Set([...featuredRegions, trip.value.region].filter(Boolean))]
})

const dateText = computed(() => trip.value.dateMode === '미정' ? '날짜 미정' : [trip.value.start, trip.value.end].filter(Boolean).join(' ~ ') || '날짜 선택 필요')
const timeText = computed(() => [trip.value.startTime, trip.value.endTime].filter(Boolean).join(' → ') || '시간 선택')

const stepValues = computed(() => [
  trip.value.region || '선택',
  durationLabel(trip.value.days),
  timeText.value,
  `${trip.value.companion} ${trip.value.people}명`,
  trip.value.transport,
  trip.value.budget === null ? '예산 미정' : `${Math.round(trip.value.budget / 10000)}만`,
  trip.value.tags.length ? `${trip.value.tags.length}개 선택` : '선택 사항',
  trip.value.region ? '준비 완료' : '확인',
])

const missionProgress = computed(() => ((activeStep.value + 1) / stepMeta.length) * 100)

const deckTrackStyle = computed(() => ({
  transform: `translate3d(calc(${-activeStep.value * 100}% + ${swipeOffsetPx.value.toFixed(1)}px), 0, 0)`,
}))

function regionAssetUrl(region) {
  return regionArtAssets[region] ? base + regionArtAssets[region] : ''
}

function goStep(index) {
  clearTimeout(autoAdvanceTimer)
  activeStep.value = Math.max(0, Math.min(stepMeta.length - 1, index))
  swipeOffsetPx.value = 0
}

function stepBy(delta) {
  goStep(activeStep.value + delta)
}

function advanceAfterSelection(step) {
  if (stepMeta[activeStep.value].id !== step) return
  clearTimeout(autoAdvanceTimer)
  autoAdvanceTimer = setTimeout(async () => {
    autoAdvanceTimer = null
    stepBy(1)
    await nextTick()
    deck.value?.querySelector('.route-step-pane[aria-hidden="false"] h2')?.focus({ preventScroll: true })
  }, 200)
}

function selectRegion(region) {
  if (!region || isSpinningRoulette.value) return
  error.value = ''
  trip.value.region = region
  advanceAfterSelection('region')
}

function spinRoulette() {
  if (isSpinningRoulette.value) return
  clearInterval(rouletteTimer)
  clearTimeout(autoAdvanceTimer)
  isSpinningRoulette.value = true
  error.value = ''
  const pool = [...regions]
  const finalRegion = pool[Math.floor(Math.random() * pool.length)]
  let ticks = 0
  const maxTicks = 9
  rouletteTimer = setInterval(() => {
    ticks++
    if (ticks < maxTicks) {
      const candidate = pool[Math.floor(Math.random() * pool.length)]
      trip.value.region = candidate
      if (!featuredRegions.includes(candidate)) showAll.value = true
    } else {
      clearInterval(rouletteTimer)
      rouletteTimer = null
      trip.value.region = finalRegion
      if (!featuredRegions.includes(finalRegion)) showAll.value = true
      isSpinningRoulette.value = false
      advanceAfterSelection('region')
    }
  }, 65)
}

function dateMode(value) {
  clearTimeout(autoAdvanceTimer)
  error.value = ''
  trip.value.dateMode = value
  trip.value.start = ''
  trip.value.end = ''
  if (value === '미정') advanceAfterSelection('date')
}

function setDays(days, custom = false) {
  clearTimeout(autoAdvanceTimer)
  customDays.value = custom
  trip.value.days = days
  if (trip.value.dateMode === '직접 선택' && trip.value.start) trip.value.dateMode = '기간 기준'
  if (trip.value.start) trip.value.end = plusDays(trip.value.start, days - 1)
  if (!custom && days < 6 && (trip.value.end || trip.value.dateMode === '미정')) advanceAfterSelection('date')
}

function selectDay(day) {
  const current = trip.value
  error.value = ''
  if (current.dateMode === '기간 기준') {
    current.start = day
    current.end = plusDays(day, current.days - 1)
    advanceAfterSelection('date')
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
  advanceAfterSelection('date')
}

function changeCompanion(value) {
  trip.value.companion = value
  trip.value.people = value === '나 홀로' ? 1 : Math.max(2, trip.value.people)
  advanceAfterSelection('companion')
}

function changePeople(amount) {
  clearTimeout(autoAdvanceTimer)
  trip.value.people = Math.min(30, Math.max(1, trip.value.people + amount))
  if (trip.value.people > 1 && trip.value.companion === '나 홀로') trip.value.companion = '아직 미정'
}

function selectTransport(name) {
  trip.value.transport = name
  advanceAfterSelection('transport')
}

function selectBudget(amount) {
  trip.value.budget = amount
  advanceAfterSelection('budget')
}

function setThemeMode(event) {
  clearTimeout(autoAdvanceTimer)
  chooseMultipleThemes.value = event.target.checked
}

function toggleTag(tag) {
  if (!chooseMultipleThemes.value) {
    trip.value.tags = [tag]
    advanceAfterSelection('requests')
    return
  }
  const tags = trip.value.tags
  trip.value.tags = tags.includes(tag) ? tags.filter(item => item !== tag) : [...tags, tag]
}

function generate() {
  error.value = ''
  if (!trip.value.region) {
    error.value = '여행 지역을 선택하거나 AI에게 추천받기를 눌러 주세요.'
    jumpTo('region')
    return
  }
  if (trip.value.dateMode !== '미정' && !trip.value.end) {
    error.value = '여행 날짜를 선택하거나 날짜 미정을 선택해 주세요.'
    jumpTo('date')
    return
  }
  if (!trip.value.startTime || !trip.value.endTime || (trip.value.days === 1 && trip.value.startTime >= trip.value.endTime)) {
    error.value = !trip.value.startTime || !trip.value.endTime
      ? '출발 시간과 여행 종료 시간을 모두 정해 주세요.'
      : '당일치기 여행은 종료 시간이 출발 시간보다 늦어야 해요.'
    jumpTo('time')
    return
  }
  emit('generate')
}

function jumpTo(section) {
  const index = stepMeta.findIndex(step => step.id === section)
  if (index >= 0) goStep(index)
}

function onDeckPointerDown(e) {
  if (e.button !== 0 || e.target.closest('input, textarea, select, option, button, a, summary')) return
  swipePointerId = e.pointerId
  swipeStartX = e.clientX
  swipeStartY = e.clientY
  swipeStartTime = performance.now()
  isSwiping.value = false
  swipeOffsetPx.value = 0
}

function onDeckPointerMove(e) {
  if (swipePointerId !== e.pointerId) return
  const dx = e.clientX - swipeStartX
  const dy = e.clientY - swipeStartY
  if (!isSwiping.value) {
    if (Math.abs(dx) < 10) return
    if (Math.abs(dy) > Math.abs(dx)) {
      swipePointerId = null
      return
    }
    isSwiping.value = true
    e.currentTarget?.setPointerCapture?.(e.pointerId)
  }
  const atStart = activeStep.value === 0 && dx > 0
  const atEnd = activeStep.value === stepMeta.length - 1 && dx < 0
  swipeOffsetPx.value = atStart || atEnd ? dx * 0.25 : dx
}

function onDeckPointerUp(e) {
  if (swipePointerId !== e.pointerId) return
  swipePointerId = null
  if (!isSwiping.value) return
  isSwiping.value = false
  try { e.currentTarget?.releasePointerCapture?.(e.pointerId) } catch {}
  const dx = e.clientX - swipeStartX
  const dt = Math.max(16, performance.now() - swipeStartTime)
  const velocity = Math.abs(dx) / dt
  if (Math.abs(dx) >= 56 || (Math.abs(dx) >= 26 && velocity > 0.36)) {
    stepBy(dx < 0 ? 1 : -1)
  } else {
    swipeOffsetPx.value = 0
  }
}

onBeforeUnmount(() => {
  clearTimeout(autoAdvanceTimer)
  clearInterval(rouletteTimer)
})
</script>

<template>
  <div class="mission-route-deck">
    <!-- Top Interactive Boarding Stepper -->
    <div class="route-stepper-wrap">
      <nav class="route-stepper" aria-label="항로 설계 단계">
        <button
          v-for="(step, index) in stepMeta"
          :key="step.id"
          type="button"
          class="route-step-pill"
          :class="{
            'is-active': activeStep === index,
            'is-done': index < activeStep || (index === 0 && Boolean(trip.region)),
          }"
          :aria-current="activeStep === index ? 'step' : undefined"
          @click="goStep(index)"
        >
          <span class="route-step-num">{{ step.badge }}</span>
          <span class="route-step-text">
            <strong>{{ step.label }}</strong>
            <small>{{ stepValues[index] }}</small>
          </span>
        </button>
      </nav>
      <div class="route-progress-line" aria-hidden="true">
        <span :style="{ width: missionProgress + '%' }"></span>
      </div>
    </div>

    <p v-if="error" class="tp-error route-deck-alert" role="alert">{{ error }}</p>

    <!-- Horizontal Touch & Swipe Mission Deck (All panes live in DOM cleanly without scrolling) -->
    <div
      ref="deck"
      class="route-deck-viewport"
      :class="{ 'is-swiping': isSwiping }"
      @pointerdown="onDeckPointerDown"
      @pointermove="onDeckPointerMove"
      @pointerup="onDeckPointerUp"
      @pointercancel="onDeckPointerUp"
    >
      <div class="route-deck-track" :style="deckTrackStyle">
        <!-- STEP 1: 목적지 선택 -->
        <section
          class="route-step-pane"
          :id="uid + '-region'"
          :aria-hidden="activeStep !== 0"
          :inert="activeStep !== 0"
        >
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 01 · DESTINATION</span>
                <h2>어디로 갈까요?</h2>
              </div>
              <div class="route-head-tools">
                <div class="route-mode-switch" role="group" aria-label="목적지 선택 방식">
                  <button type="button" class="tp-chip" :aria-pressed="mode === 'cards'" @click="mode = 'cards'">지역 카드</button>
                  <button type="button" class="tp-chip" :aria-pressed="mode === 'map'" @click="mode = 'map'">지도에서 선택</button>
                </div>
                <button
                  type="button"
                  class="tp-button tp-outline route-roulette-btn"
                  :class="{ 'is-spinning': isSpinningRoulette }"
                  @click="spinRoulette"
                >🎲 랜덤 뽑기</button>
                <button type="button" class="tp-button tp-outline" @click="selectRegion(profile.recommended[0])">AI에게 추천받기</button>
              </div>
            </header>

            <div class="route-region-stage">
              <div
                v-if="mode === 'cards'"
                class="tp-region-grid"
                :class="{ 'is-expanded': showAll }"
              >
                <button
                  v-for="region in regionCards"
                  :key="region"
                  type="button"
                  class="tp-choice route-region-tile"
                  :aria-pressed="trip.region === region"
                  @click="selectRegion(region)"
                >
                  <img v-if="regionAssetUrl(region)" class="route-region-3d" :src="regionAssetUrl(region)" alt="" aria-hidden="true">
                  <RegionDiorama v-else-if="featuredRegions.includes(region)" :region="region"/>
                  <ChoiceArt v-else :symbol="regionImages[regions.indexOf(region)]" :tone="regions.indexOf(region)"/>
                  <strong>{{ region }}</strong>
                  <small>{{ profile.recommended.includes(region) ? '취향 추천' : region === '부산' ? '바다 여행' : region === '서울' ? '도시 탐방' : '지역 탐색' }}</small>
                  <small v-if="trip.region === region && departureBadge" class="terminal-departure">{{ departureBadge }}</small>
                  <span v-if="trip.region === region" class="tp-check" aria-hidden="true">✓</span>
                </button>
              </div>

              <div v-else class="tp-korea route-korea-stage">
                <svg viewBox="0 0 220 250" role="img" aria-label="대한민국 지역 선택 개략도"><path d="M61 33 92 18l25 9 15-3 25 11 18 9 9 22 2 28 14 24-12 26 4 25-20 27-24 13-28-9-20 12-45-7 6-20-15-16 12-19-3-23 9-17 4-22-14-9 12-11zM60 225l18-10 21 5 6 10-22 8-20-3z" fill="#203b5c" stroke="#8ec8ff" stroke-width="2"/></svg>
                <button
                  v-for="(region, index) in regions"
                  :key="region"
                  type="button"
                  :style="{ '--left': mapPositions[index][0] / 2.2 + '%', '--top': mapPositions[index][1] / 2.5 + '%' }"
                  :aria-pressed="trip.region === region"
                  @click="selectRegion(region)"
                >{{ region }}</button>
              </div>
            </div>

            <div class="route-pane-subbar">
              <button v-if="mode === 'cards'" type="button" class="tp-button tp-outline" @click="showAll = !showAll">
                {{ showAll ? '추천 지역만 보기' : '전국 지역 보기' }}
              </button>
              <span v-if="trip.region" class="tp-selection route-picked-pill" role="status">✈ {{ trip.region }} 선택</span>
            </div>
          </div>
        </section>

        <!-- STEP 2: 기간 및 날짜 -->
        <section
          class="route-step-pane"
          :id="uid + '-date'"
          :aria-hidden="activeStep !== 1"
          :inert="activeStep !== 1"
        >
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 02 · SCHEDULE</span>
                <h2 tabindex="-1">언제, 얼마나 떠날까요?</h2>
              </div>
              <p class="tp-selection route-picked-pill">{{ durationLabel(trip.days) }} · {{ dateText }}</p>
            </header>

            <div class="route-subcard route-question-body">
              <div class="route-touch-grid is-days">
                <button
                  v-for="days in [1, 2, 3, 4, 5]"
                  :key="days"
                  type="button"
                  class="tp-chip route-touch-tile"
                  :aria-pressed="!customDays && trip.days === days"
                  @click="setDays(days)"
                >{{ durationLabel(days) }}</button>
                <button
                  type="button"
                  class="tp-chip route-touch-tile"
                  :aria-pressed="!customDays && trip.days >= 6"
                  @click="setDays(6)"
                >5박 이상</button>
                <button
                  type="button"
                  class="tp-chip route-touch-tile"
                  :aria-pressed="customDays"
                  @click="setDays(trip.days, true)"
                >직접 선택</button>
              </div>
              <div v-if="customDays || trip.days >= 6" class="route-stepper-counter">
                <button type="button" class="tp-icon" aria-label="여행 하루 줄이기" :disabled="trip.days <= 1" @click="setDays(trip.days - 1, true)">−</button>
                <b>{{ durationLabel(trip.days) }}</b>
                <button type="button" class="tp-icon" aria-label="여행 하루 늘리기" :disabled="trip.days >= 30" @click="setDays(trip.days + 1, true)">+</button>
              </div>
              <div class="route-touch-grid">
                <button v-if="trip.dateMode === '미정'" type="button" class="tp-button tp-outline" @click="dateMode('기간 기준')">달력에서 날짜 고르기 →</button>
                <template v-else>
                  <button type="button" class="tp-chip" :aria-pressed="trip.dateMode === '직접 선택'" @click="dateMode(trip.dateMode === '직접 선택' ? '기간 기준' : '직접 선택')">달력에서 출발일·종료일 직접 선택</button>
                  <button type="button" class="tp-chip" @click="dateMode('미정')">날짜 미정으로 두기</button>
                </template>
              </div>
              <TravelCalendar
                v-if="trip.dateMode !== '미정'"
                :key="trip.dateMode"
                :start="trip.start"
                :end="trip.end"
                :range="trip.dateMode === '직접 선택'"
                @select="selectDay"
              />
            </div>
          </div>
        </section>

        <section class="route-step-pane" :id="uid + '-time'" :aria-hidden="activeStep !== 2" :inert="activeStep !== 2">
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 03 · TRAVEL HOURS</span>
                <h2 tabindex="-1">몇 시에 출발하고 마칠까요?</h2>
              </div>
            </header>
            <div class="route-subcard route-question-body">
              <div class="route-clock-grid">
                <label class="tp-field">
                  <span>출발 시간 <small v-if="trip.days > 1">첫날</small></span>
                  <input v-model="trip.startTime" type="time" required @input="error = ''">
                </label>
                <label class="tp-field">
                  <span>여행 종료 시간 <small v-if="trip.days > 1">마지막 날</small></span>
                  <input v-model="trip.endTime" type="time" required @input="error = ''">
                </label>
              </div>
            </div>
          </div>
        </section>

        <!-- 동행 선택 -->
        <section
          class="route-step-pane"
          :id="uid + '-companion'"
          :aria-hidden="activeStep !== 3"
          :inert="activeStep !== 3"
        >
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 04 · CREW</span>
                <h2 tabindex="-1">누구와 함께하나요?</h2>
              </div>
              <div class="route-crew-counter">
                <span>탑승 인원</span>
                <button type="button" class="tp-icon" aria-label="인원 줄이기" :disabled="trip.people <= 1" @click="changePeople(-1)">−</button>
                <strong aria-live="polite">{{ trip.people }}명</strong>
                <button type="button" class="tp-icon" aria-label="인원 늘리기" :disabled="trip.people >= 30" @click="changePeople(1)">+</button>
              </div>
            </header>

            <div class="route-subcard route-question-body">
              <div class="route-companion-grid">
                <button
                  v-for="companion in questions[0].options"
                  :key="companion"
                  type="button"
                  class="tp-chip route-touch-tile"
                  :aria-pressed="trip.companion === companion"
                  @click="changeCompanion(companion)"
                >
                  <span class="route-tile-emoji" aria-hidden="true">{{ companionIcons[companion] || '✦' }}</span>
                  <strong>{{ companion }}</strong>
                </button>
              </div>
            </div>
          </div>
        </section>

        <section class="route-step-pane" :id="uid + '-transport'" :aria-hidden="activeStep !== 4" :inert="activeStep !== 4">
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 05 · TRANSIT</span>
                <h2 tabindex="-1">어떻게 이동할까요?</h2>
              </div>
            </header>
            <div class="route-subcard route-question-body">
              <div class="tp-transport route-transport-grid">
                <button
                  v-for="([name, symbol], index) in transports"
                  :key="name"
                  type="button"
                  class="tp-choice route-transport-tile"
                  :aria-pressed="trip.transport === name"
                  @click="selectTransport(name)"
                >
                  <ChoiceArt :symbol="symbol" :tone="index"/>
                  <strong>{{ name }}</strong>
                  <span v-if="trip.transport === name" class="tp-check" aria-hidden="true">✓</span>
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- 예산 선택 -->
        <section
          class="route-step-pane"
          :id="uid + '-budget'"
          :aria-hidden="activeStep !== 5"
          :inert="activeStep !== 5"
        >
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 06 · BUDGET</span>
                <h2 tabindex="-1">예산은 얼마인가요?</h2>
              </div>
              <span class="route-picked-pill">전체 여행 인원 기준</span>
            </header>

            <div class="route-subcard route-question-body">
              <output class="tp-amount route-budget-out" for="tp-budget-range">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</output>
              <input
                id="tp-budget-range"
                aria-label="전체 여행 예산 조절"
                type="range"
                min="0"
                max="2000000"
                step="10000"
                :value="trip.budget ?? 0"
                @input="trip.budget = Number($event.target.value)"
              >
              <div class="route-touch-grid">
                <button
                  v-for="amount in [100000, 300000, 500000, 1000000]"
                  :key="amount"
                  type="button"
                  class="tp-chip"
                  :aria-pressed="trip.budget === amount"
                  @click="selectBudget(amount)"
                >{{ amount / 10000 }}만원</button>
                <button
                  type="button"
                  class="tp-chip"
                  :aria-pressed="trip.budget === null"
                  @click="selectBudget(null)"
                >예산 미정</button>
              </div>
              <details class="route-inline-details">
                <summary>금액 직접 입력</summary>
                <label class="tp-field">총 예산 (원)<input :value="trip.budget ?? ''" type="number" min="0" max="999999999" @change="trip.budget = $event.target.value === '' ? null : Math.min(999999999, Math.max(0, Number($event.target.value)))"></label>
              </details>
            </div>
          </div>
        </section>

        <section class="route-step-pane" :id="uid + '-requests'" :aria-hidden="activeStep !== 6" :inert="activeStep !== 6">
          <div class="route-pane-card">
            <header class="route-pane-head">
              <div>
                <span class="tp-tag route-eyebrow">STEP 07 · TRAVEL MOOD</span>
                <h2 tabindex="-1">이번 여행에 무엇을 더할까요?</h2>
              </div>
              <label class="route-theme-mode">
                <input :checked="chooseMultipleThemes" type="checkbox" @change="setThemeMode">
                여러 테마 선택
              </label>
            </header>
            <div class="route-subcard route-question-body">
              <div class="route-mood-grid">
                <button
                  v-for="tag in requests"
                  :key="tag"
                  type="button"
                  class="tp-chip"
                  :aria-pressed="trip.tags.includes(tag)"
                  @click="toggleTag(tag)"
                >{{ tag }}</button>
              </div>
              <details class="route-inline-details">
                <summary>기타 요청사항</summary>
                <label class="tp-field">기타 요청<textarea v-model="trip.notes" rows="2" maxlength="300" placeholder="예: 해 질 녘 전망대 코스를 넣고 싶어요"/></label>
              </details>
            </div>
          </div>
        </section>

        <!-- 탑승권 확인 및 출발 -->
        <section
          class="route-step-pane"
          :aria-hidden="activeStep !== 7"
          :inert="activeStep !== 7"
        >
          <div class="route-pane-card route-boarding-wrap">
            <section class="tp-panel tp-block tp-summary route-boarding-pass">
              <div class="route-pass-banner">
                <span class="route-pass-code">TRIPBIT ORBITAL BOARDING PASS</span>
                <span class="route-pass-flight">EARTH ✈ {{ trip.region || 'DESTINATION' }}</span>
                <span class="route-pass-badge">{{ departureBadge || 'READY' }}</span>
              </div>

              <h2 tabindex="-1">여행 조건 확인</h2>

              <div class="tp-row route-pass-grid">
                <a class="route-pass-cell" :href="'#' + uid + '-region'" @click.prevent="jumpTo('region')">
                  <span>목적지</span>
                  <strong>{{ trip.region || '지역 미정' }}</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-date'" @click.prevent="jumpTo('date')">
                  <span>일정 · 기간</span>
                  <strong>{{ durationLabel(trip.days) }} · {{ dateText }}</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-time'" @click.prevent="jumpTo('time')">
                  <span>출발 · 여행 종료 시간</span>
                  <strong>{{ timeText }}</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-companion'" @click.prevent="jumpTo('companion')">
                  <span>크루 · 인원</span>
                  <strong>{{ trip.companion }} · {{ trip.people }}명</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-transport'" @click.prevent="jumpTo('transport')">
                  <span>이동 수단</span>
                  <strong>{{ trip.transport }}</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-budget'" @click.prevent="jumpTo('budget')">
                  <span>예산</span>
                  <strong>{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</strong>
                </a>
                <a class="route-pass-cell" :href="'#' + uid + '-requests'" @click.prevent="jumpTo('requests')">
                  <span>여행 무드</span>
                  <strong>{{ [...trip.tags, trip.notes].filter(Boolean).join(' · ') || '추가 요청 없음' }}</strong>
                </a>
              </div>

              <div class="route-pass-launch">
                <button v-if="showBack" type="button" class="tp-button tp-outline" @click="emit('back')">이전</button>
                <button type="button" class="tp-button tp-primary route-launch-btn" @click="generate">나만의 여행 일정 생성하기</button>
              </div>
            </section>
          </div>
        </section>
      </div>
    </div>

    <!-- Bottom Touch Deck Footer -->
    <footer class="route-deck-footer">
      <button
        type="button"
        class="tp-button tp-outline"
        :disabled="activeStep === 0 && !showBack"
        @click="activeStep > 0 ? stepBy(-1) : emit('back')"
      >← 이전 단계</button>

      <div class="route-deck-dots" aria-label="단계 빠른 이동">
        <button
          v-for="(step, index) in stepMeta"
          :key="'dot-' + step.id"
          type="button"
          class="route-deck-dot"
          :class="{ 'is-active': activeStep === index }"
          :aria-label="step.label"
          @click="goStep(index)"
        ></button>
      </div>

      <button
        v-if="activeStep < stepMeta.length - 1"
        type="button"
        class="tp-button tp-primary route-next-btn"
        @click="stepBy(1)"
      >{{ activeStep === stepMeta.length - 2 ? '탑승권 확인 →' : '다음 단계 →' }}</button>
      <button
        v-else
        type="button"
        class="tp-button tp-primary route-next-btn"
        @click="generate"
      >일정 생성하기 →</button>
    </footer>
  </div>
</template>
