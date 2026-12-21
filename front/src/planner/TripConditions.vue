<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import { questions, regions, mapPositions, requests, dateKey, plusDays } from './data'
import { durationLabel, money } from './itinerary'
import ChoiceArt from './ChoiceArt.vue'
import RegionDiorama from '../RegionDiorama.vue'
import TravelCalendar from './TravelCalendar.vue'
import OsIcon from '../os/OsIcon.vue'

const props = defineProps({ profile: { type: Object, required: true }, uid: { type: String, default: 'tp' }, showBack: Boolean })
const trip = defineModel({ type: Object, required: true })
const emit = defineEmits(['back', 'generate'])

const base = import.meta.env.BASE_URL
const mode = ref('cards')
const showAll = ref(false)
const customDays = ref(false)
const error = ref('')
const activeStep = ref(0)
const isSpinningRoulette = ref(false)
const chooseMultipleThemes = ref(trip.value.tags.length > 1)
const deck = ref(null)

let autoAdvanceTimer = null
let rouletteTimer = null

const stepMeta = [
  { id: 'region', label: '지역', full: '목적지 선택' },
  { id: 'date', label: '날짜', full: '기간·날짜' },
  { id: 'companion', label: '동행', full: '동행·인원' },
  { id: 'transport', label: '이동', full: '이동 수단' },
  { id: 'budget', label: '예산', full: '전체 예산' },
  { id: 'requests', label: '분위기', full: '분위기·요청' },
  { id: 'summary', label: '생성', full: '최종 확인' },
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

const wizardProgress = computed(() => Math.round(((activeStep.value + 1) / stepMeta.length) * 100))

function stepValueSummary(id) {
  if (id === 'region') return trip.value.region || '미선택'
  if (id === 'date') return trip.value.start ? `${durationLabel(trip.value.days)}` : '날짜 미정'
  if (id === 'companion') return `${trip.value.companion} · ${trip.value.people}명`
  if (id === 'transport') return trip.value.transport
  if (id === 'budget') return trip.value.budget === null ? '미정' : money(trip.value.budget)
  if (id === 'requests') return trip.value.tags.length ? `${trip.value.tags[0]}${trip.value.tags.length > 1 ? ` +${trip.value.tags.length - 1}` : ''}` : '선택 없음'
  return '준비 완료'
}

function isStepDone(index) {
  const id = stepMeta[index].id
  if (id === 'region') return Boolean(trip.value.region)
  if (id === 'date') return Boolean(trip.value.start && trip.value.end)
  return index < activeStep.value
}

function regionAssetUrl(region) {
  return regionArtAssets[region] ? base + regionArtAssets[region] : ''
}

function goStep(index) {
  clearTimeout(autoAdvanceTimer)
  activeStep.value = Math.max(0, Math.min(stepMeta.length - 1, index))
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
  if (!trip.value.start || trip.value.dateMode === '직접 선택') trip.value.dateMode = '기간 기준'
  if (trip.value.start) trip.value.end = plusDays(trip.value.start, days - 1)
  if (!custom && days < 6 && trip.value.end) advanceAfterSelection('date')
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
  if (!trip.value.start || !trip.value.end) {
    if (trip.value.dateMode === '미정') trip.value.dateMode = '기간 기준'
    error.value = trip.value.days === 1 ? '달력에서 당일치기 여행 날짜를 선택해 주세요.' : '달력에서 여행 날짜를 선택해 주세요.'
    jumpTo('date')
    return
  }
  if (trip.value.days > 7) {
    error.value = 'AI 일정은 최대 7일까지 생성할 수 있어요.'
    jumpTo('date')
    return
  }
  emit('generate')
}

function jumpTo(section) {
  const index = stepMeta.findIndex(step => step.id === section)
  if (index >= 0) goStep(index)
}

onBeforeUnmount(() => {
  clearTimeout(autoAdvanceTimer)
  clearInterval(rouletteTimer)
})
</script>

<template>
  <div class="wiz-shell">
    <div class="wiz-body">
      <!-- Left Step Rail -->
      <aside class="wiz-rail" aria-label="플래너 마법사 단계">
        <div class="wiz-rail-head">
          <span class="os-kicker">PLANNER WIZARD</span>
          <div class="wiz-rail-prog">
            <div class="os-progress" aria-hidden="true">
              <span :style="{ width: wizardProgress + '%' }"></span>
            </div>
            <span class="os-mono os-meta">{{ activeStep + 1 }}/{{ stepMeta.length }}</span>
          </div>
        </div>

        <ol class="os-nav wiz-steps">
          <li v-for="(step, index) in stepMeta" :key="step.id">
            <button
              type="button"
              class="os-nav__item wiz-step-btn"
              :class="{ 'is-active': activeStep === index, 'is-done': isStepDone(index) && activeStep !== index }"
              :aria-current="activeStep === index ? 'step' : undefined"
              @click="goStep(index)"
            >
              <span class="wiz-step-num os-mono">
                <OsIcon v-if="isStepDone(index) && activeStep !== index" name="check" :size="12" />
                <template v-else>0{{ index + 1 }}</template>
              </span>
              <span class="wiz-step-copy">
                <strong>{{ step.label }}</strong>
                <small>{{ stepValueSummary(step.id) }}</small>
              </span>
            </button>
          </li>
        </ol>
      </aside>

      <!-- Center Step Pane -->
      <div ref="deck" class="wiz-main">
        <p v-if="error" class="os-alert wiz-alert" role="alert">
          <OsIcon name="info" :size="15" />
          <span>{{ error }}</span>
        </p>

        <!-- STEP 1: 지역 -->
        <section
          class="route-step-pane"
          :id="uid + '-region'"
          :hidden="activeStep !== 0"
          :aria-hidden="activeStep !== 0"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 01 · DESTINATION</span>
              <h2 tabindex="-1">어디로 갈까요?</h2>
            </div>
            <div class="wiz-head-tools">
              <div class="wiz-seg" role="group" aria-label="목적지 선택 방식">
                <button type="button" class="os-chip" :aria-pressed="mode === 'cards'" @click="mode = 'cards'">지역 카드</button>
                <button type="button" class="os-chip" :aria-pressed="mode === 'map'" @click="mode = 'map'">지도에서 선택</button>
              </div>
              <button
                type="button"
                class="os-btn os-btn--sm"
                :class="{ 'is-spinning': isSpinningRoulette }"
                @click="spinRoulette"
              >
                <OsIcon name="sparkle" :size="13" />
                랜덤 뽑기
              </button>
              <button type="button" class="os-btn os-btn--sm" @click="selectRegion(profile.recommended[0])">AI에게 추천받기</button>
            </div>
          </header>

          <div class="wiz-pane-body">
            <div v-if="mode === 'cards'" class="wiz-region-grid" :class="{ 'is-expanded': showAll }">
              <button
                v-for="region in regionCards"
                :key="region"
                type="button"
                class="wiz-tile wiz-region-tile"
                :aria-pressed="trip.region === region"
                @click="selectRegion(region)"
              >
                <div class="wiz-region-thumb">
                  <img v-if="regionAssetUrl(region)" class="wiz-region-img" :src="regionAssetUrl(region)" alt="" aria-hidden="true">
                  <RegionDiorama v-else-if="featuredRegions.includes(region)" :region="region" />
                  <ChoiceArt v-else :symbol="regionImages[regions.indexOf(region)]" :tone="regions.indexOf(region)" />
                </div>
                <div class="wiz-tile-meta">
                  <strong>{{ region }}</strong>
                  <small>{{ profile.recommended.includes(region) ? '취향 추천' : region === '부산' ? '바다 여행' : region === '서울' ? '도시 탐방' : '지역 탐색' }}</small>
                </div>
                <span v-if="trip.region === region && departureBadge" class="os-badge os-badge--blue os-mono">{{ departureBadge }}</span>
                <span v-if="trip.region === region" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>

            <div v-else class="wiz-korea-well os-well">
              <div class="wiz-korea-canvas">
                <svg viewBox="0 0 220 250" role="img" aria-label="대한민국 지역 선택 개략도">
                  <path
                    d="M61 33 92 18l25 9 15-3 25 11 18 9 9 22 2 28 14 24-12 26 4 25-20 27-24 13-28-9-20 12-45-7 6-20-15-16 12-19-3-23 9-17 4-22-14-9 12-11zM60 225l18-10 21 5 6 10-22 8-20-3z"
                    fill="#dcebfa"
                    stroke="#6f9be8"
                    stroke-width="1.6"
                  />
                </svg>
                <button
                  v-for="(region, index) in regions"
                  :key="region"
                  type="button"
                  class="wiz-map-pin"
                  :style="{ left: mapPositions[index][0] / 2.2 + '%', top: mapPositions[index][1] / 2.5 + '%' }"
                  :aria-pressed="trip.region === region"
                  @click="selectRegion(region)"
                >{{ region }}</button>
              </div>
            </div>

            <div class="wiz-subbar">
              <button v-if="mode === 'cards'" type="button" class="os-btn os-btn--sm" @click="showAll = !showAll">
                {{ showAll ? '추천 지역만 보기' : '전국 지역 보기' }}
              </button>
              <span v-if="trip.region" class="os-badge os-badge--blue" role="status">
                <OsIcon name="pin" :size="12" />
                {{ trip.region }} 선택됨
              </span>
            </div>
          </div>
        </section>

        <!-- STEP 2: 날짜 -->
        <section
          class="route-step-pane"
          :id="uid + '-date'"
          :hidden="activeStep !== 1"
          :aria-hidden="activeStep !== 1"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 02 · SCHEDULE</span>
              <h2 tabindex="-1">언제, 얼마나 떠날까요?</h2>
            </div>
            <span class="os-badge os-badge--blue os-mono">{{ durationLabel(trip.days) }} · {{ dateText }}</span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <fieldset class="os-group">
              <legend>여행 기간</legend>
              <div class="wiz-chip-row">
                <button
                  v-for="days in [1, 2, 3, 4, 5]"
                  :key="days"
                  type="button"
                  class="os-chip"
                  :aria-pressed="!customDays && trip.days === days"
                  @click="setDays(days)"
                >{{ durationLabel(days) }}</button>
                <button
                  type="button"
                  class="os-chip"
                  :aria-pressed="!customDays && trip.days >= 6"
                  @click="setDays(6)"
                >5박 이상</button>
                <button
                  type="button"
                  class="os-chip"
                  :aria-pressed="customDays"
                  @click="setDays(trip.days, true)"
                >직접 선택</button>
              </div>
              <div v-if="customDays || trip.days >= 6" class="wiz-stepper">
                <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="여행 하루 줄이기" :disabled="trip.days <= 1" @click="setDays(trip.days - 1, true)">−</button>
                <strong class="os-mono">{{ durationLabel(trip.days) }}</strong>
                <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="여행 하루 늘리기" :disabled="trip.days >= 30" @click="setDays(trip.days + 1, true)">+</button>
              </div>
            </fieldset>

            <fieldset class="os-group">
              <legend>출발일 선택</legend>
              <div class="wiz-chip-row">
                <button v-if="trip.dateMode === '미정'" type="button" class="os-btn os-btn--sm" @click="dateMode('기간 기준')">달력에서 날짜 고르기 →</button>
                <template v-else>
                  <button type="button" class="os-chip" :aria-pressed="trip.dateMode === '직접 선택'" @click="dateMode(trip.dateMode === '직접 선택' ? '기간 기준' : '직접 선택')">달력에서 출발일·종료일 직접 선택</button>
                  <button type="button" class="os-chip" @click="dateMode('미정')">날짜 미정으로 두기</button>
                </template>
              </div>
              <div v-if="trip.dateMode !== '미정'" class="wiz-cal-wrap">
                <TravelCalendar
                  :key="trip.dateMode"
                  :start="trip.start"
                  :end="trip.end"
                  :range="trip.dateMode === '직접 선택'"
                  @select="selectDay"
                />
              </div>
            </fieldset>
          </div>
        </section>

        <!-- STEP 3: 동행 -->
        <section
          class="route-step-pane"
          :id="uid + '-companion'"
          :hidden="activeStep !== 2"
          :aria-hidden="activeStep !== 2"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 03 · COMPANION</span>
              <h2 tabindex="-1">누구와 함께하나요?</h2>
            </div>
            <div class="wiz-people-box">
              <span class="os-meta">여행 인원</span>
              <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="인원 줄이기" :disabled="trip.people <= 1" @click="changePeople(-1)">−</button>
              <strong class="os-mono" aria-live="polite">{{ trip.people }}명</strong>
              <button type="button" class="os-btn os-btn--sm os-btn--icon" aria-label="인원 늘리기" :disabled="trip.people >= 30" @click="changePeople(1)">+</button>
            </div>
          </header>

          <div class="wiz-pane-body">
            <div class="wiz-option-grid">
              <button
                v-for="(companion, index) in questions[0].options"
                :key="companion"
                type="button"
                class="wiz-tile"
                :aria-pressed="trip.companion === companion"
                @click="changeCompanion(companion)"
              >
                <ChoiceArt :symbol="companionIcons[companion] || '✦'" :tone="index" />
                <strong>{{ companion }}</strong>
                <span v-if="trip.companion === companion" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>
          </div>
        </section>

        <!-- STEP 4: 이동 -->
        <section
          class="route-step-pane"
          :id="uid + '-transport'"
          :hidden="activeStep !== 3"
          :aria-hidden="activeStep !== 3"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 04 · TRANSIT</span>
              <h2 tabindex="-1">어떻게 이동할까요?</h2>
            </div>
          </header>

          <div class="wiz-pane-body">
            <div class="wiz-option-grid">
              <button
                v-for="([name, symbol], index) in transports"
                :key="name"
                type="button"
                class="wiz-tile"
                :aria-pressed="trip.transport === name"
                @click="selectTransport(name)"
              >
                <ChoiceArt :symbol="symbol" :tone="index" />
                <strong>{{ name }}</strong>
                <span v-if="trip.transport === name" class="wiz-check" aria-hidden="true">
                  <OsIcon name="check" :size="12" />
                </span>
              </button>
            </div>
          </div>
        </section>

        <!-- STEP 5: 예산 -->
        <section
          class="route-step-pane"
          :id="uid + '-budget'"
          :hidden="activeStep !== 4"
          :aria-hidden="activeStep !== 4"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 05 · BUDGET</span>
              <h2 tabindex="-1">예산은 얼마인가요?</h2>
            </div>
            <span class="os-badge">전체 여행 인원 기준</span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <div class="os-well wiz-budget-display">
              <span class="os-meta">설정된 총 예산</span>
              <output class="wiz-budget-out os-mono" for="tp-budget-range">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</output>
              <input
                id="tp-budget-range"
                class="wiz-range"
                aria-label="전체 여행 예산 조절"
                type="range"
                min="0"
                max="2000000"
                step="10000"
                :value="trip.budget ?? 0"
                @input="trip.budget = Number($event.target.value)"
              >
              <div class="wiz-range-scale os-mono os-meta">
                <span>0원</span>
                <span>100만원</span>
                <span>200만원</span>
              </div>
            </div>

            <div class="wiz-chip-row">
              <button
                v-for="amount in [100000, 300000, 500000, 1000000]"
                :key="amount"
                type="button"
                class="os-chip"
                :aria-pressed="trip.budget === amount"
                @click="selectBudget(amount)"
              >{{ amount / 10000 }}만원</button>
              <button
                type="button"
                class="os-chip"
                :aria-pressed="trip.budget === null"
                @click="selectBudget(null)"
              >예산 미정</button>
            </div>

            <details class="wiz-details os-panel">
              <summary>금액 직접 입력</summary>
              <div class="wiz-details-body">
                <label class="os-field">
                  총 예산 (원)
                  <input
                    class="os-input os-mono"
                    :value="trip.budget ?? ''"
                    type="number"
                    min="0"
                    max="999999999"
                    @change="trip.budget = $event.target.value === '' ? null : Math.min(999999999, Math.max(0, Number($event.target.value)))"
                  >
                </label>
              </div>
            </details>
          </div>
        </section>

        <!-- STEP 6: 분위기 -->
        <section
          class="route-step-pane"
          :id="uid + '-requests'"
          :hidden="activeStep !== 5"
          :aria-hidden="activeStep !== 5"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 06 · MOOD & NOTES</span>
              <h2 tabindex="-1">이번 여행에 무엇을 더할까요?</h2>
            </div>
            <label class="os-check">
              <input :checked="chooseMultipleThemes" type="checkbox" @change="setThemeMode">
              <span>여러 테마 선택</span>
            </label>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <fieldset class="os-group">
              <legend>여행 분위기·테마</legend>
              <div class="wiz-chip-row">
                <button
                  v-for="tag in requests"
                  :key="tag"
                  type="button"
                  class="os-chip"
                  :aria-pressed="trip.tags.includes(tag)"
                  @click="toggleTag(tag)"
                >{{ tag }}</button>
              </div>
            </fieldset>

            <details class="wiz-details os-panel" :open="Boolean(trip.notes)">
              <summary>기타 요청사항</summary>
              <div class="wiz-details-body">
                <label class="os-field">
                  AI에게 전할 추가 요청
                  <textarea
                    v-model="trip.notes"
                    class="os-textarea"
                    rows="3"
                    maxlength="300"
                    placeholder="예: 해 질 녘 전망대 코스를 넣고 싶어요"
                  />
                </label>
              </div>
            </details>
          </div>
        </section>

        <!-- STEP 7: 최종 확인 및 생성 -->
        <section
          class="route-step-pane"
          :hidden="activeStep !== 6"
          :aria-hidden="activeStep !== 6"
        >
          <header class="wiz-pane-head">
            <div>
              <span class="os-kicker">STEP 07 · REVIEW & GENERATE</span>
              <h2 tabindex="-1">여행 조건 확인</h2>
            </div>
            <span class="os-badge os-badge--green os-mono">{{ departureBadge || 'READY' }}</span>
          </header>

          <div class="wiz-pane-body wiz-stack">
            <p class="os-muted wiz-review-lead">항목을 클릭하면 해당 단계로 바로 이동해 수정할 수 있어요.</p>
            <div class="os-panel wiz-review-sheet">
              <a class="wiz-review-row" :href="'#' + uid + '-region'" @click.prevent="jumpTo('region')">
                <span class="wiz-review-key">목적지</span>
                <strong>{{ trip.region || '지역 미정' }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-date'" @click.prevent="jumpTo('date')">
                <span class="wiz-review-key">일정 · 기간</span>
                <strong class="os-mono">{{ durationLabel(trip.days) }} · {{ dateText }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-companion'" @click.prevent="jumpTo('companion')">
                <span class="wiz-review-key">동행 · 인원</span>
                <strong>{{ trip.companion }} · {{ trip.people }}명</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-transport'" @click.prevent="jumpTo('transport')">
                <span class="wiz-review-key">이동 수단</span>
                <strong>{{ trip.transport }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-budget'" @click.prevent="jumpTo('budget')">
                <span class="wiz-review-key">예산</span>
                <strong class="os-mono">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</strong>
                <span class="os-meta">수정</span>
              </a>
              <a class="wiz-review-row" :href="'#' + uid + '-requests'" @click.prevent="jumpTo('requests')">
                <span class="wiz-review-key">분위기 · 요청</span>
                <strong>{{ [...trip.tags, trip.notes].filter(Boolean).join(' · ') || '추가 요청 없음' }}</strong>
                <span class="os-meta">수정</span>
              </a>
            </div>

            <div class="wiz-launch-bar">
              <button v-if="showBack" type="button" class="os-btn" @click="emit('back')">이전</button>
              <button type="button" class="os-btn os-btn--primary os-btn--lg" @click="generate">
                <OsIcon name="sparkle" :size="15" />
                나만의 여행 일정 생성하기
              </button>
            </div>
          </div>
        </section>
      </div>

      <!-- Right Live Trip Summary Panel -->
      <aside class="wiz-summary tp-summary" aria-label="실시간 여행 요약">
        <div class="wiz-summary-head">
          <span class="os-kicker">LIVE SUMMARY</span>
          <span v-if="departureBadge" class="os-badge os-badge--blue os-mono">{{ departureBadge }}</span>
        </div>

        <div class="os-well wiz-summary-card">
          <div class="wiz-summary-title">
            <OsIcon name="planner" :size="22" />
            <div>
              <strong>{{ trip.region || '목적지 미정' }}</strong>
              <small class="os-meta">{{ profile.name }}</small>
            </div>
          </div>

          <div class="wiz-summary-dl">
            <button type="button" class="wiz-sum-row" @click="jumpTo('region')">
              <span class="wiz-sum-key">지역</span>
              <span class="wiz-sum-val">{{ trip.region || '미선택' }}</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('date')">
              <span class="wiz-sum-key">일정</span>
              <span class="wiz-sum-val os-mono">{{ durationLabel(trip.days) }}<br><span class="wiz-sum-sub">{{ dateText }}</span></span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('companion')">
              <span class="wiz-sum-key">동행</span>
              <span class="wiz-sum-val">{{ trip.companion }} · {{ trip.people }}명</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('transport')">
              <span class="wiz-sum-key">이동</span>
              <span class="wiz-sum-val">{{ trip.transport }}</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('budget')">
              <span class="wiz-sum-key">예산</span>
              <span class="wiz-sum-val os-mono">{{ trip.budget === null ? '예산 미정' : money(trip.budget) }}</span>
            </button>
            <button type="button" class="wiz-sum-row" @click="jumpTo('requests')">
              <span class="wiz-sum-key">분위기</span>
              <span class="wiz-sum-val">{{ [...trip.tags, trip.notes].filter(Boolean).join(', ') || '없음' }}</span>
            </button>
          </div>
        </div>

        <button type="button" class="os-btn os-btn--primary os-btn--block" @click="generate">
          일정 바로 생성
        </button>
      </aside>
    </div>

    <!-- Bottom Classic Wizard Footer -->
    <footer class="wiz-footer">
      <div class="wiz-footer-status os-meta os-mono">
        <span>STEP 0{{ activeStep + 1 }}/0{{ stepMeta.length }}</span>
        <span class="wiz-sep" aria-hidden="true">|</span>
        <span>{{ stepMeta[activeStep].full }}</span>
      </div>

      <div class="wiz-footer-actions">
        <button
          type="button"
          class="os-btn"
          :disabled="activeStep === 0 && !showBack"
          @click="activeStep > 0 ? stepBy(-1) : emit('back')"
        >&lt; 이전</button>

        <button
          v-if="activeStep < stepMeta.length - 1"
          type="button"
          class="os-btn os-btn--primary"
          @click="stepBy(1)"
        >다음 &gt;</button>
        <button
          v-else
          type="button"
          class="os-btn os-btn--primary"
          @click="generate"
        >일정 생성하기 &gt;</button>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.wiz-shell {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  background: var(--os-paper);
}

.wiz-body {
  display: grid;
  grid-template-columns: 204px minmax(0, 1fr) 232px;
  flex: 1;
  min-height: 0;
}

/* Left Rail */
.wiz-rail {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  overflow: auto;
  padding: 12px 10px;
  border-right: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.wiz-rail-head {
  display: grid;
  gap: 6px;
  padding: 2px 4px 8px;
  border-bottom: 1px solid var(--os-line);
}

.wiz-rail-prog {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: 8px;
}

.wiz-steps {
  gap: 3px;
}

.wiz-step-btn {
  align-items: center;
  padding: 6px 8px;
}

.wiz-step-num {
  flex: none;
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  background: var(--os-white);
  color: var(--os-ink-2);
  font-size: 10.5px;
  font-weight: 700;
}

.wiz-step-btn.is-active .wiz-step-num {
  background: var(--os-blue-500);
  border-color: var(--os-blue-700);
  color: var(--os-white);
}

.wiz-step-btn.is-done .wiz-step-num {
  background: var(--os-grass-soft);
  border-color: #a9d6a7;
  color: #2f7a35;
}

.wiz-step-copy {
  display: grid;
  min-width: 0;
  line-height: 1.25;
}

.wiz-step-copy strong {
  font-size: var(--os-text-sm);
}

.wiz-step-copy small {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* Center Main Pane */
.wiz-main {
  min-height: 0;
  overflow: auto;
  padding: 18px 22px;
}

.wiz-alert {
  margin-bottom: 14px;
}

.wiz-pane-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 12px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--os-line-soft);
}

.wiz-pane-head h2 {
  margin-top: 3px;
  font-size: var(--os-text-xl);
  color: var(--os-ink);
}

.wiz-head-tools {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.wiz-seg {
  display: inline-flex;
  gap: 4px;
}

.wiz-pane-body {
  display: grid;
  gap: 14px;
}

.wiz-stack {
  gap: 14px;
}

/* Region tiles & option tiles */
.wiz-region-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(156px, 1fr));
  gap: 10px;
}

.wiz-option-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(148px, 1fr));
  gap: 8px;
}

.wiz-tile {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  text-align: left;
  transition: background var(--os-fast), border-color var(--os-fast);
}

.wiz-tile:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
}

.wiz-tile[aria-pressed='true'] {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
  box-shadow: inset 2px 0 0 var(--os-blue-500);
}

.wiz-region-tile {
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
  padding: 10px;
}

.wiz-region-thumb {
  display: grid;
  place-items: center;
  height: 74px;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  overflow: hidden;
}

.wiz-region-img {
  width: 64px;
  height: 64px;
  object-fit: contain;
}

.wiz-tile-meta {
  display: grid;
  gap: 2px;
}

.wiz-tile-meta strong {
  font-size: var(--os-text-md);
}

.wiz-tile-meta small {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.wiz-check {
  position: absolute;
  top: 7px;
  right: 7px;
  display: inline-grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border-radius: var(--os-radius-xs);
  background: var(--os-blue-500);
  color: var(--os-white);
}

.wiz-subbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

/* Korea map selector */
.wiz-korea-well {
  display: grid;
  place-items: center;
  padding: 14px;
  background: var(--os-sky-25);
}

.wiz-korea-canvas {
  position: relative;
  width: min(290px, 100%);
  aspect-ratio: 220 / 250;
}

.wiz-korea-canvas svg {
  width: 100%;
  height: 100%;
}

.wiz-map-pin {
  position: absolute;
  transform: translate(-50%, -50%);
  min-height: 22px;
  padding: 0 7px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  color: var(--os-ink);
  font-size: 11px;
  font-weight: 700;
  box-shadow: var(--os-shadow-sm);
}

.wiz-map-pin:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-100);
}

.wiz-map-pin[aria-pressed='true'] {
  background: var(--os-blue-500);
  border-color: var(--os-blue-700);
  color: var(--os-white);
  z-index: 2;
}

/* Chips, steppers, calendar */
.wiz-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.wiz-stepper,
.wiz-people-box {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.wiz-stepper {
  margin-top: 10px;
}

.wiz-cal-wrap {
  margin-top: 12px;
}

/* Budget */
.wiz-budget-display {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
}

.wiz-budget-out {
  font-size: var(--os-text-2xl);
  font-weight: 700;
  color: var(--os-blue-700);
}

.wiz-range {
  width: 100%;
  accent-color: var(--os-blue-500);
}

.wiz-range-scale {
  display: flex;
  justify-content: space-between;
}

.wiz-details summary {
  padding: 9px 12px;
  font-size: var(--os-text-sm);
  font-weight: 600;
  color: var(--os-ink-2);
  cursor: pointer;
}

.wiz-details-body {
  padding: 0 12px 12px;
}

/* Review sheet */
.wiz-review-lead {
  font-size: var(--os-text-sm);
}

.wiz-review-sheet {
  display: grid;
  overflow: hidden;
}

.wiz-review-row {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line-soft);
  color: var(--os-ink);
  text-decoration: none;
}

.wiz-review-row:last-child {
  border-bottom: 0;
}

.wiz-review-row:hover {
  background: var(--os-sky-50);
  text-decoration: none;
}

.wiz-review-key {
  font-size: var(--os-text-xs);
  font-weight: 700;
  color: var(--os-ink-3);
}

.wiz-launch-bar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 4px;
}

/* Right Live Summary Side Panel */
.wiz-summary {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  overflow: auto;
  padding: 12px;
  border-left: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.wiz-summary-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.wiz-summary-card {
  display: grid;
  gap: 10px;
  padding: 10px;
}

.wiz-summary-title {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--os-line-soft);
}

.wiz-summary-title > div {
  display: grid;
  min-width: 0;
}

.wiz-summary-title strong {
  font-size: var(--os-text-md);
}

.wiz-summary-dl {
  display: grid;
  margin: 0;
}

.wiz-sum-row {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 8px;
  padding: 6px 4px;
  border: 0;
  border-bottom: 1px solid var(--os-line-soft);
  background: transparent;
  text-align: left;
  font-size: var(--os-text-xs);
}

.wiz-sum-row:last-child {
  border-bottom: 0;
}

.wiz-sum-row:hover {
  background: var(--os-sky-50);
}

.wiz-sum-key {
  color: var(--os-ink-3);
  font-weight: 700;
}

.wiz-sum-val {
  color: var(--os-ink);
  font-weight: 600;
  word-break: keep-all;
}

.wiz-sum-sub {
  font-weight: 400;
  color: var(--os-ink-2);
}

/* Bottom Wizard Footer */
.wiz-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  border-top: 1px solid var(--os-line);
  background: var(--os-sky-50);
}

.wiz-footer-status {
  display: flex;
  align-items: center;
  gap: 8px;
}

.wiz-sep {
  color: var(--os-line-strong);
}

.wiz-footer-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

@media (max-width: 1040px) {
  .wiz-body {
    grid-template-columns: 184px minmax(0, 1fr);
  }
  .wiz-summary {
    display: none;
  }
}

@media (max-width: 720px) {
  .wiz-body {
    grid-template-columns: 1fr;
    grid-template-rows: auto minmax(0, 1fr);
  }
  .wiz-rail {
    border-right: 0;
    border-bottom: 1px solid var(--os-line);
    padding: 8px 10px;
  }
  .wiz-rail-head {
    display: none;
  }
  .wiz-steps {
    display: flex;
    overflow-x: auto;
    gap: 4px;
  }
  .wiz-step-btn {
    white-space: nowrap;
  }
  .wiz-step-copy small {
    display: none;
  }
  .wiz-main {
    padding: 14px;
  }
  .wiz-review-row {
    grid-template-columns: 88px minmax(0, 1fr);
  }
  .wiz-review-row > .os-meta {
    display: none;
  }
}
</style>
