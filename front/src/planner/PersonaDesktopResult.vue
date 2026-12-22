<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { PERSONA_DESCRIPTIONS, PERSONA_SCORE_LABELS, getPersonaTheme } from './personaThemes'
import PersonaMascotArt from './PersonaMascotArt.vue'
import { places } from '../demoPlaces'
import { photoUrl } from '../placePhotos'

const props = defineProps({
  profile: { type: Object, required: true },
  answers: { type: Object, default: () => ({}) },
  mode: { type: String, default: 'planner' }, // 'planner' | 'account'
  headingTag: { type: String, default: 'h1' },
})

const emit = defineEmits(['plan', 'edit-quiz', 'retake', 'save', 'share'])

const viewTab = ref(0) // 0: 성향 결과 카드, 1: 성향 분석, 2: 추천 여행지
const staticFlash = ref(false)
let staticTimer = null

const CLOSEUP_PNG_MAP = {
  romance: 'personas/romance-closeup.png',
  drifter: 'personas/drifter-closeup.png',
}

const regionFallbackArt = {
  강원: 'landmarks/seoraksan-3d.png',
  경기: 'landmarks/hwaseong-3d.png',
  서울: 'landmarks/namsan-3d.png',
  전북: 'landmarks/hanok-3d.png',
  부산: 'landmarks/gwangan-3d.png',
  제주: 'landmarks/hallasan-3d.png',
}

function destinationImage(region) {
  if (region === '부산') return import.meta.env.BASE_URL + 'places/busan-neon-sunset.png'
  const place = places.find(item => item.region === region)
  if (place) return photoUrl(place.id)
  return regionFallbackArt[region] ? import.meta.env.BASE_URL + regionFallbackArt[region] : null
}

function isArtworkImage(region) {
  if (region === '부산') return false
  return !places.some(item => item.region === region) && Boolean(regionFallbackArt[region])
}

const theme = computed(() => getPersonaTheme(props.profile?.name))
const closeupPngSrc = computed(() => {
  const file = CLOSEUP_PNG_MAP[theme.value.id]
  return file ? import.meta.env.BASE_URL + file : ''
})
const descriptionText = computed(
  () => PERSONA_DESCRIPTIONS[props.profile?.name] || props.profile?.description || '',
)
const displayTags = computed(() => {
  const fromProfile = Array.isArray(props.profile?.tags) ? props.profile.tags.filter(Boolean) : []
  return (fromProfile.length ? fromProfile : theme.value.defaultTags).slice(0, 3)
})
const topTrait = computed(() => {
  const values = props.profile?.scores || []
  const max = Math.max(...values, 0)
  const idx = values.indexOf(max)
  return idx >= 0 ? { label: PERSONA_SCORE_LABELS[idx], score: max } : null
})

const tabs = [
  { id: 0, label: '결과 카드' },
  { id: 1, label: '성향 분석' },
  { id: 2, label: '추천 여행지' },
]

const tvVars = computed(() => ({
  '--rt-bg': theme.value.bg,
  '--rt-outline': theme.value.outline,
  '--rt-title-fill': theme.value.titleFill,
  '--rt-title-shadow': theme.value.titleShadow,
  '--rt-kicker': theme.value.kickerColor,
  '--rt-kicker-line': theme.value.kickerLine,
  '--rt-box-bg': theme.value.boxBg,
  '--rt-box-border': theme.value.boxBorder,
  '--rt-box-shadow': theme.value.boxShadow,
  '--rt-tag-bg': theme.value.tagBg,
  '--rt-tag-border': theme.value.tagBorder,
  '--rt-tag-text': theme.value.tagText,
  '--rt-bar-fill': theme.value.barFill,
}))

function switchTab(idx) {
  viewTab.value = idx
  staticFlash.value = true
  clearTimeout(staticTimer)
  staticTimer = setTimeout(() => { staticFlash.value = false }, 180)
}

watch(() => props.profile?.name, () => {
  viewTab.value = 0
})

onBeforeUnmount(() => clearTimeout(staticTimer))
</script>

<template>
  <section class="rt-stage" :style="tvVars" aria-label="여행 성향 진단 결과">
    <!-- ═══ PURE STANDALONE 16:9 ANALOG CRT TV RESULT CARD ═══ -->
    <article class="rt-crt-frame" aria-label="나의 여행 성향 아날로그 TV 결과 카드">
      <div class="rt-crt-glass" :class="{ 'is-static': staticFlash }">
        <!-- Subtle Analog CRT Scanlines, Barrel Vignette & RGB Color Bleed -->
        <div class="rt-crt-scanlines" aria-hidden="true" />
        <div class="rt-crt-rgb-bleed" aria-hidden="true" />
        <div class="rt-crt-static" aria-hidden="true" />

        <!-- Retro Pixel Grid & Theme Scenery Backdrop -->
        <svg class="rt-scenery" viewBox="0 0 800 450" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <pattern :id="'rt-grid-' + theme.id" width="22" height="22" patternUnits="userSpaceOnUse">
              <path d="M 22 0 L 0 0 0 22" fill="none" stroke="rgba(255,255,255,0.22)" stroke-width="1" />
            </pattern>
          </defs>
          <rect width="800" height="450" :fill="'url(#rt-grid-' + theme.id + ')'" />

          <!-- Perspective Grid Floor (Collector / Planner) -->
          <g v-if="theme.motif === 'gridfloor'" stroke="rgba(255,255,255,0.36)" stroke-width="1.3">
            <line x1="0" y1="360" x2="800" y2="360" />
            <line x1="0" y1="390" x2="800" y2="390" />
            <line x1="0" y1="424" x2="800" y2="424" />
            <line x1="120" y1="360" x2="20" y2="450" />
            <line x1="240" y1="360" x2="180" y2="450" />
            <line x1="360" y1="360" x2="340" y2="450" />
            <line x1="480" y1="360" x2="500" y2="450" />
            <line x1="600" y1="360" x2="660" y2="450" />
            <line x1="720" y1="360" x2="800" y2="450" />
          </g>

          <!-- Pixel Clouds Bottom Band (Drifter) -->
          <g v-else-if="theme.motif === 'clouds'" fill="rgba(255,255,255,0.82)">
            <path d="M0 424h48v-16h44v-18h56v18h36v16h74v-14h48v-20h68v20h42v14h80v-22h64v-18h56v18h44v22h64v-18h76v44H0z" />
          </g>

          <!-- Pixel Mountains + Fluffy Clouds (Explorer / Smart) -->
          <g v-else-if="theme.motif === 'mountains'">
            <polygon points="410,450 492,376 574,450" fill="rgba(64, 134, 200, 0.36)" />
            <polygon points="520,450 618,364 716,450" fill="rgba(52, 116, 186, 0.44)" />
            <polygon points="650,450 742,382 820,450" fill="rgba(64, 134, 200, 0.34)" />
            <path d="M402 220h28v-12h24v12h22v12h-74z" fill="rgba(255,255,255,0.8)" />
            <path d="M688 232h24v-12h28v12h20v12h-72z" fill="rgba(255,255,255,0.8)" />
          </g>

          <!-- Starry Night Crescent Moon + Pixel Mountains (Romance / Luxury) -->
          <g v-else-if="theme.motif === 'night'">
            <path d="M352 46a26 26 0 1 0 32 32 21 21 0 1 1-32-32Z" fill="#fff7bf" />
            <path d="M412 104h26v-12h30v12h22v12h-78z" fill="rgba(255,255,255,0.45)" />
            <polygon points="0,450 74,382 148,450" fill="rgba(75, 62, 152, 0.34)" />
            <polygon points="96,450 188,372 282,450" fill="rgba(75, 62, 152, 0.4)" />
            <polygon points="220,450 302,390 384,450" fill="rgba(75, 62, 152, 0.28)" />
          </g>

          <!-- Floating Pixel Sparkles -->
          <g fill="#fff8b0">
            <path d="M58 58h5v10h10v5H63v10h-5V73H48v-5h10z" opacity="0.9" />
            <path d="M740 88h4v8h8v4h-8v8h-4v-8h-8v-4h8z" opacity="0.88" />
            <rect x="424" y="38" width="6" height="6" opacity="0.82" />
            <rect x="752" y="214" width="6" height="6" opacity="0.82" />
          </g>
        </svg>

        <!-- VIEW 0: PURE REFERENCE-STYLE SPLIT CLOSE-UP CHARACTER + RETRO TYPOGRAPHY -->
        <div v-if="viewTab === 0" class="rt-composition" :class="`is-char-${theme.side}`">
          <!-- HUGE Face-Focused Close-up Character (~47% of Card Area) -->
          <div class="rt-char-zone">
            <!-- Yellow Pop Burst Lines (Reference Signature) -->
            <svg class="rt-burst-rays" viewBox="0 0 64 64" aria-hidden="true">
              <polygon points="8,14 26,4 30,15 10,23" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.6" stroke-linejoin="round" />
              <polygon points="24,30 52,20 54,32 26,39" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.6" stroke-linejoin="round" />
              <polygon points="24,49 48,47 46,58 22,57" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.6" stroke-linejoin="round" />
            </svg>

            <div class="rt-char-figure">
              <img
                v-if="closeupPngSrc"
                class="rt-char-png"
                :src="closeupPngSrc"
                :alt="profile.name"
                draggable="false"
              >
              <PersonaMascotArt
                v-else
                class="rt-char-svg"
                :id="theme.id"
                :label="profile.name"
              />
            </div>
          </div>

          <!-- Retro Pixel Typography, Stepped Cream Box & #Tags -->
          <div class="rt-copy-zone">
            <div class="rt-kicker-row">
              <span class="rt-kicker-star" aria-hidden="true">✦</span>
              <span class="rt-kicker os-mono">MY TRAVEL TYPE</span>
              <svg class="rt-plane-svg" viewBox="0 0 36 28" aria-hidden="true">
                <path d="M4 18 14 14 10 5l5-1 8 8 8-3c2-.6 3.5.7 2.5 2.4L25 18l3 7-4 1-5-6-9 3-4-2-2-3Z" fill="#fffdf2" :stroke="theme.outline" stroke-width="2.2" stroke-linejoin="round" />
              </svg>
            </div>

            <div class="rt-title-row">
              <component :is="headingTag" class="rt-big-title">{{ profile.name }}</component>
              <span class="rt-title-badge" aria-hidden="true">{{ theme.icon }}</span>
            </div>

            <div class="rt-pixel-box">
              <span class="rt-sparkle is-tl" aria-hidden="true">✦</span>
              <p class="rt-desc">{{ descriptionText }}</p>
              <span class="rt-sparkle is-br" aria-hidden="true">✦</span>
            </div>

            <div class="rt-tags">
              <span v-for="tag in displayTags" :key="tag" class="rt-tag">#{{ tag }}</span>
            </div>
          </div>
        </div>

        <!-- VIEW 1: TRAIT ANALYTICS -->
        <div v-else-if="viewTab === 1" class="rt-sub-view">
          <div class="rt-sub-head">
            <div>
              <span class="rt-sub-kicker os-mono">TRAIT ANALYTICS</span>
              <component :is="headingTag" class="rt-sub-title">{{ profile.name }}</component>
            </div>
            <span v-if="topTrait" class="rt-sub-pill os-mono">★ TOP {{ topTrait.label }} {{ topTrait.score }}%</span>
          </div>

          <div class="rt-scores">
            <div v-for="(score, idx) in profile.scores" :key="PERSONA_SCORE_LABELS[idx]" class="rt-score-row">
              <strong class="rt-score-label">{{ PERSONA_SCORE_LABELS[idx] }}</strong>
              <div
                class="rt-meter"
                role="meter"
                :aria-label="PERSONA_SCORE_LABELS[idx]"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="score"
              >
                <span :style="{ width: Math.max(8, score) + '%' }" />
              </div>
              <span class="rt-score-pct os-mono">{{ score }}%</span>
            </div>
          </div>
        </div>

        <!-- VIEW 2: RECOMMENDED SPOTS -->
        <div v-else class="rt-sub-view">
          <div class="rt-sub-head">
            <div>
              <span class="rt-sub-kicker os-mono">RECOMMENDED SPOTS</span>
              <component :is="headingTag" class="rt-sub-title">{{ profile.name }}</component>
            </div>
            <span class="rt-sub-pill os-mono">추천 {{ profile.recommended.length }}곳</span>
          </div>

          <div class="rt-rec-grid">
            <article v-for="reg in profile.recommended" :key="reg" class="rt-rec-card">
              <div class="rt-rec-media" :class="{ 'is-artwork': isArtworkImage(reg) }">
                <img v-if="destinationImage(reg)" :src="destinationImage(reg)" :alt="reg" draggable="false">
              </div>
              <div class="rt-rec-foot">
                <strong>{{ reg }}</strong>
                <button type="button" class="rt-rec-go" @click="emit('plan', reg)">계획 →</button>
              </div>
            </article>
          </div>
        </div>
      </div>
    </article>

    <!-- Quiet Minimal Action Row Separated Below the Standalone CRT Card -->
    <nav class="rt-quiet-bar" aria-label="성향 결과 작업">
      <div class="rt-quiet-tabs" role="tablist" aria-label="결과 보기 전환">
        <button
          v-for="tab in tabs"
          :key="tab.id"
          type="button"
          role="tab"
          class="rt-quiet-tab"
          :class="{ 'is-active': viewTab === tab.id }"
          :aria-selected="viewTab === tab.id"
          @click="switchTab(tab.id)"
        >
          {{ tab.label }}
        </button>
      </div>

      <div class="rt-quiet-actions">
        <button type="button" class="rt-plan-cta" @click="emit('plan', '')">
          내 취향으로 여행 계획하기 →
        </button>
        <button type="button" class="rt-quiet-link" @click="emit('retake')">다시 테스트</button>
        <button v-if="mode === 'planner'" type="button" class="rt-quiet-link" @click="emit('save')">저장</button>
        <button type="button" class="rt-quiet-link" @click="emit('share')">공유</button>
      </div>
    </nav>
  </section>
</template>

<style scoped>
.rt-stage {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  width: min(820px, 100%);
  margin: 0 auto;
}

/* ─── PURE STANDALONE 16:9 ANALOG CRT TV CARD (ZERO OS CHROME) ─── */
.rt-crt-frame {
  width: 100%;
  padding: 11px;
  border-radius: 34px;
  background: linear-gradient(180deg, #1b1c24 0%, #0b0c12 100%);
  border: 2.5px solid #06070a;
  box-shadow:
    0 26px 54px -26px rgba(12, 14, 28, 0.45),
    0 8px 18px -10px rgba(12, 14, 28, 0.26),
    inset 0 1.5px 0 rgba(255, 255, 255, 0.14);
  animation: rt-card-pop 380ms cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes rt-card-pop {
  0% { opacity: 0; transform: scale(0.96); }
  100% { opacity: 1; transform: scale(1); }
}

.rt-crt-glass {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 28px / 22px;
  overflow: hidden;
  background: var(--rt-bg);
  display: flex;
  flex-direction: column;
}

.rt-scenery {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 0;
}

/* Subtle CRT Scanlines + Barrel Corner Shadow */
.rt-crt-scanlines {
  position: absolute;
  inset: 0;
  z-index: 6;
  pointer-events: none;
  background:
    repeating-linear-gradient(
      0deg,
      rgba(0, 0, 0, 0.085) 0px,
      rgba(0, 0, 0, 0.085) 1.5px,
      transparent 1.5px,
      transparent 3.5px
    ),
    radial-gradient(ellipse at center, transparent 58%, rgba(8, 8, 22, 0.42) 100%);
}

/* Subtle Analog RGB Color Bleed & Glass Sheen */
.rt-crt-rgb-bleed {
  position: absolute;
  inset: 0;
  z-index: 7;
  pointer-events: none;
  border-radius: inherit;
  box-shadow:
    inset 2.5px 0 8px rgba(255, 70, 140, 0.2),
    inset -2.5px 0 8px rgba(45, 225, 255, 0.2),
    inset 0 2px 10px rgba(255, 255, 255, 0.22);
}

.rt-crt-static {
  position: absolute;
  inset: 0;
  z-index: 8;
  pointer-events: none;
  opacity: 0;
  background: repeating-linear-gradient(
    0deg,
    rgba(255, 255, 255, 0.85) 0px,
    rgba(120, 220, 255, 0.45) 2px,
    rgba(255, 130, 210, 0.45) 4px
  );
  transition: opacity 110ms ease;
}

.rt-crt-glass.is-static .rt-crt-static {
  opacity: 0.55;
}

/* ─── SPLIT COMPOSITION: ~47% HUGE FACE CLOSE-UP + ~53% RETRO TYPOGRAPHY ─── */
.rt-composition {
  position: relative;
  z-index: 3;
  flex: 1;
  display: grid;
  grid-template-columns: 0.96fr 1.04fr;
  align-items: center;
  padding: 0 24px 0 8px;
  gap: 8px;
}

.rt-composition.is-char-right {
  grid-template-columns: 1.04fr 0.96fr;
  padding: 0 8px 0 24px;
}

.rt-composition.is-char-right .rt-char-zone {
  order: 2;
}

.rt-composition.is-char-right .rt-copy-zone {
  order: 1;
}

.rt-char-zone {
  position: relative;
  height: 100%;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.rt-burst-rays {
  position: absolute;
  top: 22px;
  right: 2px;
  width: 60px;
  height: 60px;
  z-index: 4;
  pointer-events: none;
}

.is-char-right .rt-burst-rays {
  right: auto;
  left: 2px;
  transform: scaleX(-1);
}

.rt-char-figure {
  position: relative;
  width: 100%;
  max-width: 392px;
  height: 98%;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  margin-bottom: -14px;
}

.rt-char-png,
.rt-char-svg {
  width: 100%;
  height: 100%;
  object-fit: contain;
  object-position: center bottom;
  filter: drop-shadow(0 12px 18px rgba(14, 16, 44, 0.34));
  animation: rt-gentle-breathe 3.4s ease-in-out infinite;
}

.rt-char-png {
  transform: scale(1.06);
  transform-origin: center bottom;
}

@keyframes rt-gentle-breathe {
  0%, 100% { transform: translateY(0) scale(1.04); }
  50% { transform: translateY(-5px) scale(1.06); }
}

/* Retro Pixel Typography & Stepped Description Side */
.rt-copy-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 16px 6px;
  text-align: center;
  min-width: 0;
}

.rt-kicker-row {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding-bottom: 4px;
  border-bottom: 3px solid var(--rt-kicker-line);
}

.rt-kicker-star {
  color: #ffe866;
  font-size: 17px;
  text-shadow: 1.5px 1.5px 0 var(--rt-outline);
}

.rt-kicker {
  font-size: 15px;
  font-weight: 900;
  font-style: italic;
  letter-spacing: 0.08em;
  color: var(--rt-kicker);
  text-shadow:
    2px 2px 0 var(--rt-outline),
    -1px 0 0 rgba(255, 60, 140, 0.35),
    1px 0 0 rgba(40, 220, 255, 0.35);
}

.rt-plane-svg {
  width: 32px;
  height: 24px;
  flex: none;
  filter: drop-shadow(2px 2px 0 var(--rt-outline));
}

.rt-title-row {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  flex-wrap: wrap;
}

.rt-big-title {
  margin: 0;
  max-width: 350px;
  font-size: clamp(28px, 4.1vw, 42px);
  font-weight: 950;
  line-height: 1.16;
  letter-spacing: -0.02em;
  color: var(--rt-title-fill);
  word-break: keep-all;
  -webkit-text-stroke: 2.5px var(--rt-outline);
  paint-order: stroke fill;
  text-shadow:
    3px 3px 0 var(--rt-outline),
    5px 6px 0 var(--rt-title-shadow);
}

.rt-title-badge {
  font-size: 32px;
  line-height: 1;
  filter: drop-shadow(2px 3px 0 var(--rt-outline));
}

.rt-pixel-box {
  position: relative;
  width: 100%;
  max-width: 368px;
  padding: 13px 18px;
  border-radius: 12px;
  border: 3.5px solid var(--rt-box-border);
  background: var(--rt-box-bg);
  box-shadow:
    0 5px 0 var(--rt-box-shadow),
    0 10px 20px -10px rgba(15, 18, 44, 0.3);
}

.rt-sparkle {
  position: absolute;
  color: #ffe24a;
  font-size: 20px;
  line-height: 1;
  text-shadow:
    -1.5px -1.5px 0 var(--rt-outline),
    1.5px -1.5px 0 var(--rt-outline),
    -1.5px 1.5px 0 var(--rt-outline),
    1.5px 1.5px 0 var(--rt-outline);
}

.rt-sparkle.is-tl { top: -11px; left: 10px; }
.rt-sparkle.is-br { bottom: -11px; right: 10px; }

.rt-desc {
  margin: 0;
  font-size: 14px;
  font-weight: 850;
  line-height: 1.5;
  color: #192038;
  word-break: keep-all;
}

.rt-tags {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 2px;
}

.rt-tag {
  padding: 5px 14px;
  border-radius: 999px;
  border: 3px solid var(--rt-tag-border);
  background: var(--rt-tag-bg);
  color: var(--rt-tag-text);
  font-size: 13.5px;
  font-weight: 900;
  box-shadow: 0 3px 0 var(--rt-box-shadow);
}

/* ─── SUB-VIEWS (ANALYTICS & RECOMMENDATIONS) ─── */
.rt-sub-view {
  position: relative;
  z-index: 3;
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 14px;
  padding: 22px 26px;
}

.rt-sub-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 15px;
  border-radius: 12px;
  border: 3px solid var(--rt-outline);
  background: rgba(255, 254, 246, 0.96);
  box-shadow: 0 4px 0 var(--rt-box-shadow);
}

.rt-sub-kicker {
  display: block;
  font-size: 10px;
  font-weight: 900;
  letter-spacing: 0.1em;
  color: var(--rt-outline);
}

.rt-sub-title {
  margin: 1px 0 0;
  font-size: 19px;
  font-weight: 950;
  color: #151c33;
}

.rt-sub-pill {
  padding: 4px 11px;
  border-radius: 999px;
  border: 2px solid var(--rt-outline);
  background: var(--rt-tag-bg);
  color: var(--rt-tag-text);
  font-size: 11.5px;
  font-weight: 900;
}

.rt-scores {
  display: grid;
  gap: 12px;
  padding: 18px 18px;
  border-radius: 14px;
  border: 3px solid var(--rt-outline);
  background: rgba(255, 254, 246, 0.96);
  box-shadow: 0 4px 0 var(--rt-box-shadow);
  margin: auto 0;
}

.rt-score-row {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) 44px;
  align-items: center;
  gap: 10px;
}

.rt-score-label {
  font-size: 13.5px;
  font-weight: 850;
  color: #151c33;
}

.rt-meter {
  height: 15px;
  border-radius: 999px;
  border: 2px solid var(--rt-outline);
  background: #edf2ff;
  overflow: hidden;
  padding: 1.5px;
}

.rt-meter > span {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--rt-bar-fill);
  transition: width 300ms ease;
}

.rt-score-pct {
  text-align: right;
  font-size: 13px;
  font-weight: 900;
  color: var(--rt-outline);
}

.rt-rec-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  flex: 1;
}

.rt-rec-card {
  display: flex;
  flex-direction: column;
  border-radius: 12px;
  border: 3px solid var(--rt-outline);
  background: #ffffff;
  overflow: hidden;
  box-shadow: 0 4px 0 var(--rt-box-shadow);
}

.rt-rec-media {
  flex: 1;
  min-height: 126px;
  background: #eef5ff;
  display: grid;
  place-items: center;
  overflow: hidden;
}

.rt-rec-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.rt-rec-media.is-artwork img {
  width: 72px;
  height: 72px;
  object-fit: contain;
}

.rt-rec-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 8px 10px;
  border-top: 2.5px solid var(--rt-outline);
  background: var(--rt-tag-bg);
}

.rt-rec-foot strong {
  font-size: 13.5px;
  font-weight: 900;
  color: var(--rt-tag-text);
}

.rt-rec-go {
  padding: 3px 9px;
  border-radius: 999px;
  border: 1.5px solid var(--rt-outline);
  background: var(--rt-outline);
  color: #ffffff;
  font-size: 11px;
  font-weight: 850;
}

/* ─── QUIET MINIMAL ACTION BAR BELOW STANDALONE TV CARD ─── */
.rt-quiet-bar {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 0 4px;
}

.rt-quiet-tabs {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.rt-quiet-tab {
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid #d7dfec;
  background: #ffffff;
  color: #4b5a78;
  font-size: 12px;
  font-weight: 750;
  transition: background 120ms ease, color 120ms ease, border-color 120ms ease;
}

.rt-quiet-tab.is-active {
  border-color: #1c243b;
  background: #1c243b;
  color: #ffffff;
}

.rt-quiet-actions {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.rt-plan-cta {
  padding: 8px 16px;
  border-radius: 999px;
  border: 1px solid #1f5ce0;
  background: #2f69e4;
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 800;
  transition: filter 120ms ease, transform 120ms ease;
}

.rt-plan-cta:hover {
  filter: brightness(1.06);
  transform: translateY(-1px);
}

.rt-quiet-link {
  padding: 6px 10px;
  border-radius: 999px;
  border: 1px solid transparent;
  background: transparent;
  color: #5c6b88;
  font-size: 12px;
  font-weight: 700;
}

.rt-quiet-link:hover {
  border-color: #d7dfec;
  background: #f5f8fc;
  color: #1c243b;
}

@media (max-width: 720px) {
  .rt-crt-glass {
    aspect-ratio: auto;
  }

  .rt-composition,
  .rt-composition.is-char-right {
    grid-template-columns: 1fr;
    padding: 18px 16px 0;
  }

  .rt-composition.is-char-right .rt-char-zone,
  .rt-composition.is-char-right .rt-copy-zone {
    order: initial;
  }

  .rt-char-figure {
    max-width: 260px;
    height: 250px;
  }

  .rt-rec-grid {
    grid-template-columns: 1fr;
  }

  .rt-quiet-bar {
    justify-content: center;
  }
}
</style>
