<script setup>
import { computed } from 'vue'
import { PERSONA_DESCRIPTIONS, getPersonaTheme } from './personaThemes'
import PersonaMascotArt from './PersonaMascotArt.vue'

const props = defineProps({
  profile: { type: Object, required: true },
  answers: { type: Object, default: () => ({}) },
  mode: { type: String, default: 'planner' }, // 'planner' | 'account'
  headingTag: { type: String, default: 'h1' },
})

const emit = defineEmits(['plan', 'edit-quiz', 'retake', 'save', 'share'])

const CLOSEUP_PNG_MAP = {
  romance: 'personas/romance-closeup.png',
  drifter: 'personas/drifter-closeup.png',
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

const cardVars = computed(() => ({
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
}))
</script>

<template>
  <section class="rt-stage" :style="cardVars" aria-label="여행 성향 진단 결과">
    <!-- ═══ FRAMELESS 16:9 ATMOSPHERIC PERSONA RESULT CARD ═══ -->
    <article class="rt-card" aria-label="나의 여행 성향 결과 카드">
      <div class="rt-card-surface">
        <!-- Detailed Soft Atmospheric Scenery Backdrop (Zero Harsh Grid / Scanlines) -->
        <svg class="rt-scenery" viewBox="0 0 800 450" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
          <defs>
            <filter :id="'rt-blur-lg-' + theme.id" x="-20%" y="-20%" width="140%" height="140%">
              <feGaussianBlur stdDeviation="16" />
            </filter>
            <filter :id="'rt-blur-md-' + theme.id" x="-15%" y="-15%" width="130%" height="130%">
              <feGaussianBlur stdDeviation="6" />
            </filter>
            <filter :id="'rt-blur-sm-' + theme.id" x="-10%" y="-10%" width="120%" height="120%">
              <feGaussianBlur stdDeviation="2.5" />
            </filter>
            <radialGradient :id="'rt-center-bloom-' + theme.id" cx="52%" cy="46%" r="58%">
              <stop offset="0%" stop-color="#ffffff" stop-opacity="0.34" />
              <stop offset="48%" stop-color="#ffffff" stop-opacity="0.1" />
              <stop offset="100%" stop-color="#ffffff" stop-opacity="0" />
            </radialGradient>
            <linearGradient :id="'rt-horizon-mist-' + theme.id" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#ffffff" stop-opacity="0" />
              <stop offset="55%" stop-color="#ffffff" stop-opacity="0.16" />
              <stop offset="100%" stop-color="#ffffff" stop-opacity="0.42" />
            </linearGradient>
            <radialGradient :id="'rt-sun-glow-' + theme.id" cx="50%" cy="50%" r="50%">
              <stop offset="0%" stop-color="#fffce0" stop-opacity="0.92" />
              <stop offset="35%" stop-color="#ffe89c" stop-opacity="0.46" />
              <stop offset="100%" stop-color="#ffe89c" stop-opacity="0" />
            </radialGradient>
            <linearGradient :id="'rt-aurora-' + theme.id" x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stop-color="#a78bfa" stop-opacity="0" />
              <stop offset="28%" stop-color="#c4b5fd" stop-opacity="0.48" />
              <stop offset="58%" stop-color="#67e8f9" stop-opacity="0.4" />
              <stop offset="82%" stop-color="#f9a8d4" stop-opacity="0.35" />
              <stop offset="100%" stop-color="#c4b5fd" stop-opacity="0" />
            </linearGradient>
          </defs>

          <!-- Soft Luminous Core Light -->
          <rect width="800" height="450" :fill="'url(#rt-center-bloom-' + theme.id + ')'" />

          <!-- MOTIF 1: DREAMY STARRY NIGHT + AURORA + LAYERED MISTY PEAKS (Romance / Luxury) -->
          <g v-if="theme.motif === 'night'">
            <!-- Blurred Aurora Ribbons -->
            <path
              d="M-30 130 C 140 50, 320 180, 520 92 C 660 32, 740 96, 830 74"
              fill="none"
              :stroke="'url(#rt-aurora-' + theme.id + ')'"
              stroke-width="46"
              stroke-linecap="round"
              :filter="'url(#rt-blur-lg-' + theme.id + ')'"
            />
            <path
              d="M40 190 C 210 120, 410 218, 620 142 C 710 108, 760 145, 830 130"
              fill="none"
              :stroke="'url(#rt-aurora-' + theme.id + ')'"
              stroke-width="32"
              stroke-linecap="round"
              opacity="0.72"
              :filter="'url(#rt-blur-lg-' + theme.id + ')'"
            />
            <!-- Glowing Crescent Moon with Soft Halo -->
            <circle cx="358" cy="74" r="56" :fill="'url(#rt-sun-glow-' + theme.id + ')'" opacity="0.58" />
            <path d="M352 46a26 26 0 1 0 32 32 21 21 0 1 1-32-32Z" fill="#fff8c9" />
            <!-- Soft Drifting Night Clouds -->
            <g :filter="'url(#rt-blur-md-' + theme.id + ')'" fill="#ffffff" opacity="0.22">
              <ellipse cx="148" cy="112" rx="76" ry="18" />
              <ellipse cx="478" cy="118" rx="68" ry="15" />
              <ellipse cx="672" cy="154" rx="84" ry="18" />
            </g>
            <!-- Shooting Star Trail -->
            <line x1="210" y1="54" x2="274" y2="82" stroke="#fff8d6" stroke-width="2" stroke-linecap="round" opacity="0.7" />
            <circle cx="274" cy="82" r="2.6" fill="#ffffff" />
            <!-- 3-Tier Atmospheric Mountain Silhouettes -->
            <path d="M-20 450 L 90 342 L 195 386 L 315 322 L 430 374 L 560 330 L 690 382 L 820 338 L 820 450 Z" fill="#46388f" opacity="0.28" />
            <path d="M-20 450 L 58 368 L 164 410 L 268 352 L 386 408 L 512 362 L 642 404 L 820 364 L 820 450 Z" fill="#322575" opacity="0.38" />
            <rect x="0" y="346" width="800" height="104" :fill="'url(#rt-horizon-mist-' + theme.id + ')'" opacity="0.5" />
            <!-- Distant Warm Village Lights -->
            <g fill="#ffe98a" opacity="0.72">
              <circle cx="118" cy="414" r="1.8" /><circle cx="132" cy="418" r="1.4" /><circle cx="154" cy="412" r="2" />
              <circle cx="246" cy="416" r="1.6" /><circle cx="268" cy="420" r="1.8" /><circle cx="288" cy="415" r="1.4" />
              <circle cx="520" cy="418" r="1.6" /><circle cx="546" cy="414" r="1.9" />
            </g>
          </g>

          <!-- MOTIF 2: LUSH SUNLIT CLOUD SEA & DISTANT TURQUOISE HORIZON (Drifter) -->
          <g v-else-if="theme.motif === 'clouds'">
            <!-- Warm Sunburst Halo -->
            <circle cx="635" cy="92" r="110" :fill="'url(#rt-sun-glow-' + theme.id + ')'" opacity="0.65" />
            <!-- Diagonal Soft Sunbeams -->
            <g :filter="'url(#rt-blur-lg-' + theme.id + ')'" fill="#ffffff" opacity="0.14">
              <polygon points="590,0 710,0 480,450 360,450" />
              <polygon points="720,0 800,0 640,450 540,450" />
            </g>
            <!-- Distant Soft Island Silhouettes Above Cloud Horizon -->
            <path d="M40 356 Q 150 310, 260 350 T 490 342 T 760 356 L 800 450 L 0 450 Z" fill="#2991b8" opacity="0.18" />
            <!-- Layered Fluffy Volumetric Cloud Banks (3 Depth Tiers) -->
            <g fill="#d8f9ff" opacity="0.58" :filter="'url(#rt-blur-sm-' + theme.id + ')'">
              <circle cx="72" cy="396" r="54" /><circle cx="150" cy="382" r="64" /><circle cx="246" cy="394" r="56" />
              <circle cx="348" cy="378" r="66" /><circle cx="456" cy="392" r="58" /><circle cx="566" cy="376" r="68" />
              <circle cx="678" cy="388" r="62" /><circle cx="764" cy="394" r="54" />
            </g>
            <g fill="#ffffff" opacity="0.82">
              <circle cx="42" cy="424" r="52" /><circle cx="122" cy="412" r="58" /><circle cx="212" cy="424" r="54" />
              <circle cx="304" cy="408" r="60" /><circle cx="404" cy="422" r="56" /><circle cx="508" cy="406" r="62" />
              <circle cx="614" cy="418" r="58" /><circle cx="722" cy="410" r="64" /><circle cx="792" cy="424" r="48" />
            </g>
            <!-- Soft Upper Sky Clouds -->
            <g fill="#ffffff" opacity="0.46" :filter="'url(#rt-blur-md-' + theme.id + ')'">
              <ellipse cx="188" cy="112" rx="74" ry="20" />
              <ellipse cx="520" cy="88" rx="88" ry="22" />
            </g>
          </g>

          <!-- MOTIF 3: LAYERED ALPINE RIDGES, SUNLIT VALLEY & MIST (Explorer / Smart) -->
          <g v-else-if="theme.motif === 'mountains'">
            <circle cx="640" cy="96" r="102" :fill="'url(#rt-sun-glow-' + theme.id + ')'" opacity="0.62" />
            <!-- Soft Drifting Clouds -->
            <g fill="#ffffff" opacity="0.54" :filter="'url(#rt-blur-sm-' + theme.id + ')'">
              <ellipse cx="164" cy="108" rx="68" ry="18" />
              <ellipse cx="204" cy="102" rx="44" ry="16" />
              <ellipse cx="500" cy="126" rx="76" ry="19" />
              <ellipse cx="696" cy="168" rx="62" ry="15" />
            </g>
            <!-- Far Misty Mountain Range -->
            <path d="M-10 450 L 120 330 L 245 384 L 395 296 L 525 362 L 665 284 L 810 356 L 810 450 Z" fill="#2e7dc4" opacity="0.24" />
            <!-- Mid Alpine Peaks with Sunlit / Shaded Slopes -->
            <polygon points="350,450 478,314 606,450" fill="#2c6eb3" opacity="0.34" />
            <polygon points="478,314 532,450 606,450" fill="#a8e8ff" opacity="0.24" />
            <polygon points="498,450 622,302 746,450" fill="#235fa0" opacity="0.4" />
            <polygon points="622,302 678,450 746,450" fill="#d4fbff" opacity="0.22" />
            <polygon points="620,450 740,336 836,450" fill="#2d74b8" opacity="0.32" />
            <!-- Valley Horizon Haze -->
            <rect x="0" y="346" width="800" height="104" :fill="'url(#rt-horizon-mist-' + theme.id + ')'" opacity="0.65" />
          </g>

          <!-- MOTIF 4: GOLDEN SUNSET COASTLINE, SHIMMERING SEA & DUSK CLOUDS (Gourmet / Shutter) -->
          <g v-else-if="theme.motif === 'sunset'">
            <!-- Glowing Setting Sun + Soft Atmospheric Bloom -->
            <circle cx="242" cy="242" r="126" :fill="'url(#rt-sun-glow-' + theme.id + ')'" opacity="0.72" />
            <circle cx="242" cy="242" r="52" fill="#fff6c4" opacity="0.82" />
            <!-- Soft Rose-Gold & Apricot Dusk Clouds -->
            <g :filter="'url(#rt-blur-md-' + theme.id + ')'" opacity="0.38">
              <ellipse cx="140" cy="126" rx="92" ry="20" fill="#ffd8b8" />
              <ellipse cx="456" cy="96" rx="108" ry="22" fill="#ffe6c4" />
              <ellipse cx="678" cy="148" rx="86" ry="18" fill="#ffb8cc" />
            </g>
            <!-- Distant Coastal Horizon & Silhouetted Headland -->
            <path d="M0 322 Q 110 296, 200 318 T 420 314 T 660 304 L 800 318 L 800 450 L 0 450 Z" fill="#8c3663" opacity="0.22" />
            <!-- Shimmering Sunset Water Plane & Light Ripples -->
            <rect x="0" y="328" width="800" height="122" fill="#5e244c" opacity="0.18" />
            <g fill="#fff2b2" opacity="0.52" :filter="'url(#rt-blur-sm-' + theme.id + ')'">
              <ellipse cx="242" cy="346" rx="96" ry="5" />
              <ellipse cx="242" cy="364" rx="74" ry="4" />
              <ellipse cx="242" cy="382" rx="54" ry="3.5" />
              <ellipse cx="242" cy="400" rx="38" ry="3" />
            </g>
          </g>

          <!-- MOTIF 5: DREAMY COSMIC ORBITAL HORIZON & SOFT PRISM NEBULA (Collector / Planner) -->
          <g v-else>
            <!-- Soft Blurred Nebula Orbs -->
            <circle cx="190" cy="130" r="145" fill="#7ce8ff" opacity="0.24" :filter="'url(#rt-blur-lg-' + theme.id + ')'" />
            <circle cx="620" cy="320" r="165" fill="#f0a6ff" opacity="0.28" :filter="'url(#rt-blur-lg-' + theme.id + ')'" />
            <circle cx="430" cy="190" r="120" fill="#ffffff" opacity="0.16" :filter="'url(#rt-blur-lg-' + theme.id + ')'" />
            <!-- Subtle Translucent Orbital Arcs (Replacing Harsh Grid Lines) -->
            <g fill="none" stroke="#ffffff" stroke-linecap="round">
              <ellipse cx="420" cy="420" rx="440" ry="138" stroke-opacity="0.24" stroke-width="1.6" />
              <ellipse cx="420" cy="420" rx="330" ry="102" stroke-opacity="0.18" stroke-width="1.2" />
              <ellipse cx="420" cy="420" rx="220" ry="68" stroke-opacity="0.16" stroke-width="1" />
            </g>
            <!-- Soft Distant City / Landmark Skyline in Mist -->
            <path
              d="M0 450 L0 392 L54 392 L54 374 L92 374 L92 388 L142 388 L142 362 L176 362 L176 384 L236 384 L236 370 L278 370 L278 394 L350 394 L350 368 L392 368 L392 390 L460 390 L460 358 L496 358 L496 382 L560 382 L560 366 L602 366 L602 392 L676 392 L676 374 L728 374 L728 396 L800 396 L800 450 Z"
              fill="#192a80"
              opacity="0.22"
            />
            <rect x="0" y="340" width="800" height="110" :fill="'url(#rt-horizon-mist-' + theme.id + ')'" opacity="0.55" />
          </g>

          <!-- Delicate Bokeh Light Motes & Soft Starlight Sparkles -->
          <g fill="#ffffff" opacity="0.55" :filter="'url(#rt-blur-sm-' + theme.id + ')'">
            <circle cx="94" cy="96" r="10" opacity="0.24" />
            <circle cx="712" cy="76" r="14" opacity="0.22" />
            <circle cx="436" cy="52" r="8" opacity="0.28" />
            <circle cx="744" cy="242" r="12" opacity="0.2" />
          </g>
          <g fill="#fffbe0">
            <path d="M64 56 L66.5 64 L74.5 66.5 L66.5 69 L64 77 L61.5 69 L53.5 66.5 L61.5 64 Z" opacity="0.88" />
            <path d="M736 86 L738 92 L744 94 L738 96 L736 102 L734 96 L728 94 L734 92 Z" opacity="0.84" />
            <path d="M424 40 L425.6 45 L430.6 46.6 L425.6 48.2 L424 53.2 L422.4 48.2 L417.4 46.6 L422.4 45 Z" opacity="0.78" />
            <circle cx="152" cy="64" r="2" opacity="0.75" />
            <circle cx="586" cy="58" r="2.2" opacity="0.75" />
            <circle cx="754" cy="204" r="2" opacity="0.72" />
            <circle cx="312" cy="112" r="1.6" opacity="0.65" />
          </g>
        </svg>

        <!-- Smooth Edge-Darkening Atmospheric Vignette + Subtle Glass Sheen (No Black Frame / No Scanlines) -->
        <div class="rt-atmosphere" aria-hidden="true" />

        <!-- SPLIT CLOSE-UP CHARACTER + RETRO TYPOGRAPHY -->
        <div class="rt-composition" :class="`is-char-${theme.side}`">
          <div class="rt-char-zone">
            <svg class="rt-burst-rays" viewBox="0 0 64 64" aria-hidden="true">
              <polygon points="8,14 26,4 30,15 10,23" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.4" stroke-linejoin="round" />
              <polygon points="24,30 52,20 54,32 26,39" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.4" stroke-linejoin="round" />
              <polygon points="24,49 48,47 46,58 22,57" fill="#ffe64d" :stroke="theme.outline" stroke-width="2.4" stroke-linejoin="round" />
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
      </div>
    </article>

    <!-- Clean Centered Action Buttons Only (No Tabs; Hidden in Account Profile) -->
    <nav v-if="mode !== 'account'" class="rt-quiet-bar" aria-label="성향 결과 작업">
      <button type="button" class="rt-plan-cta" @click="emit('plan', '')">
        내 취향으로 여행 계획하기 →
      </button>
      <button type="button" class="rt-quiet-link" @click="emit('retake')">다시 테스트</button>
      <button v-if="mode === 'planner'" type="button" class="rt-quiet-link" @click="emit('save')">저장</button>
      <button type="button" class="rt-quiet-link" @click="emit('share')">공유</button>
    </nav>
  </section>
</template>

<style scoped>
.rt-stage {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 18px;
  width: min(820px, 100%);
  margin: 0 auto;
}

/* ─── FRAMELESS 16:9 RESULT CARD (NO BLACK OUTLINE / BEZEL) ─── */
.rt-card {
  width: 100%;
  border-radius: 26px;
  overflow: hidden;
  box-shadow:
    0 24px 52px -22px rgba(24, 42, 98, 0.34),
    0 8px 20px -10px rgba(24, 42, 98, 0.16);
  animation: rt-card-pop 380ms cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes rt-card-pop {
  0% { opacity: 0; transform: scale(0.96); }
  100% { opacity: 1; transform: scale(1); }
}

.rt-card-surface {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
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

/* Soft Edge-Darkening Vignette & Diffused Atmospheric Depth (Zero Grid / Zero Scanlines) */
.rt-atmosphere {
  position: absolute;
  inset: 0;
  z-index: 6;
  pointer-events: none;
  background:
    radial-gradient(ellipse at 50% 46%, rgba(255, 255, 255, 0.08) 0%, transparent 52%, rgba(15, 20, 56, 0.2) 82%, rgba(10, 14, 42, 0.42) 100%),
    linear-gradient(180deg, rgba(255, 255, 255, 0.14) 0%, transparent 18%, transparent 80%, rgba(14, 18, 52, 0.26) 100%);
  box-shadow:
    inset 0 0 36px rgba(14, 18, 54, 0.22),
    inset 0 1px 0 rgba(255, 255, 255, 0.38);
}

/* ─── SPLIT COMPOSITION ─── */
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
  filter: drop-shadow(0 12px 18px rgba(14, 16, 44, 0.32));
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

/* Retro Typography & Stepped Description Side */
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
  text-shadow: 2px 2px 0 var(--rt-outline);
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
  border: 3px solid var(--rt-box-border);
  background: var(--rt-box-bg);
  box-shadow:
    0 5px 0 var(--rt-box-shadow),
    0 10px 20px -10px rgba(15, 18, 44, 0.28);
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
  border: 2.5px solid var(--rt-tag-border);
  background: var(--rt-tag-bg);
  color: var(--rt-tag-text);
  font-size: 13.5px;
  font-weight: 900;
  box-shadow: 0 3px 0 var(--rt-box-shadow);
}

/* ─── QUIET CENTERED ACTION BAR BELOW RESULT CARD ─── */
.rt-quiet-bar {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 0 4px;
}

.rt-plan-cta {
  padding: 8px 18px;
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
  padding: 6px 12px;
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
  .rt-card-surface {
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
}
</style>
