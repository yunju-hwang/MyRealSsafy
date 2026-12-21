<script setup>
/**
 * Original crisp pixel-art sprites & retro accents for TRIPBIT OS 2.0:
 *  - kind="cat":       crisp black pixel cat
 *  - kind="ghost":     floating pixel ghost with hovering shadow
 *  - kind="chibi":     cat-ear beanie pixel traveler minimi
 *  - kind="bubble":    crisp black-outlined pixel speech bubble (mood: heart|drop|question|dots|smile|zzz|bang|music)
 *  - kind="starburst": risograph pink-yellow halftone starburst key-point accent
 */
import { computed } from 'vue'

const props = defineProps({
  kind: { type: String, required: true },
  mood: { type: String, default: 'heart' },
  size: { type: [Number, String], default: 40 },
  label: { type: String, default: '' },
})

const bubbleInner = {
  heart: `
    <path fill="#f04f73" d="M10 8h3v1h2v1h2V9h2V8h3v1h1v4h-1v2h-2v2h-2v2h-2v1h-2v-1h-2v-2h-2v-2H9v-2H8V9h1z"/>
    <rect x="17" y="10" width="2" height="2" fill="#ffd95e"/>
    <rect x="19" y="11" width="1" height="2" fill="#ff9e44"/>`,
  drop: `
    <path fill="#2580f5" d="M15 7h2v2h1v2h2v3h1v3h-1v2h-2v1h-4v-1h-2v-2h-1v-3h1v-3h2V9h1z"/>
    <rect x="13" y="12" width="2" height="4" fill="#82dcff"/>
    <rect x="17" y="15" width="2" height="2" fill="#ffffff"/>`,
  question: `
    <path fill="#112247" d="M12 7h7v2h2v4h-2v2h-3v2h-2v-4h3v-2h2V9h-5v2h-2V9h1zm2 11h3v3h-3z"/>`,
  dots: `
    <rect x="8" y="12" width="3" height="3" fill="#112247"/>
    <rect x="14" y="12" width="3" height="3" fill="#112247"/>
    <rect x="20" y="12" width="3" height="3" fill="#112247"/>`,
  smile: `
    <rect x="11" y="9" width="2" height="4" fill="#112247"/>
    <rect x="19" y="9" width="2" height="4" fill="#112247"/>
    <rect x="8" y="13" width="2" height="2" fill="#ff9eb8"/>
    <rect x="22" y="13" width="2" height="2" fill="#ff9eb8"/>
    <path fill="#112247" d="M10 16h2v1h3v-1h2v1h3v-1h2v2h-2v1h-3v-1h-2v1h-3v-1h-2z"/>`,
  zzz: `
    <path fill="#112247" d="M10 8h6v2h-2v1h-1v1h-1v1h4v2h-6v-2h2v-1h1v-1h1v-1h-4zm8 4h6v2h-2v1h-1v1h-1v1h4v2h-6v-2h2v-1h1v-1h1v-1h-4z"/>`,
  bang: `
    <rect x="14" y="7" width="4" height="8" fill="#112247"/>
    <rect x="14" y="17" width="4" height="3" fill="#112247"/>`,
  music: `
    <path fill="#112247" d="M16 7h4v3h2v2h-4v7h-1v2h-4v-1h-2v-3h2v-1h3z"/>
    <rect x="13" y="17" width="2" height="2" fill="#e9ff6e"/>`,
}

const viewBox = computed(() => {
  if (props.kind === 'chibi') return '0 0 32 40'
  if (props.kind === 'starburst') return '0 0 48 48'
  return '0 0 32 32'
})
</script>

<template>
  <svg
    class="px-sprite"
    :class="`px-sprite--${kind}`"
    :width="size"
    :height="kind === 'chibi' ? Math.round(Number(size) * 1.25) : size"
    :viewBox="viewBox"
    fill="none"
    :role="label ? 'img' : undefined"
    :aria-label="label || undefined"
    :aria-hidden="label ? undefined : 'true'"
    focusable="false"
  >
    <!-- 1. Crisp Black Pixel Cat -->
    <g v-if="kind === 'cat'" shape-rendering="crispEdges">
      <path
        fill="#0d1324"
        d="M9 4h3v7h2V8h3v2h5V8h3v3h1v8h-1v2h2v3h-3v-1h-2v-1h-2v4h-3v-4h-3v2h-2v3H7v-4h1v-5h1z"
      />
      <rect x="18" y="13" width="2" height="3" fill="#ffffff"/>
      <rect x="22" y="13" width="2" height="3" fill="#ffffff"/>
    </g>

    <!-- 2. Floating Pixel Ghost -->
    <g v-else-if="kind === 'ghost'" shape-rendering="crispEdges">
      <!-- Hovering shadow -->
      <path fill="#3d4966" fill-opacity=".42" d="M10 27h12v1h2v2h-2v1H10v-1H8v-2h2z"/>
      <!-- Outline -->
      <path fill="#5d6882" d="M12 4h8v1h2v2h1v3h1v8h1v3h1v2h-9v-1h-1v1H9v-3H8v-5H6v-4h2V9h2V7h1V5h1z"/>
      <!-- Body fill -->
      <path fill="#ffffff" d="M12 5h7v1h2v2h1v3h1v7h1v3h1v1h-7v-2h-2v2h-6v-3H9v-5H7v-3h2v-1h2V7h1z"/>
      <!-- Soft right-side silver shading -->
      <path fill="#d2dae8" d="M18 5h1v1h2v2h1v3h1v7h1v3h1v1h-6v-8h-1V9h1V7h-1z"/>
      <path fill="#d2dae8" d="M9 14h2v7H9z"/>
      <!-- Eyes & tiny mouth -->
      <rect x="11" y="9" width="2" height="3" fill="#111829"/>
      <rect x="15" y="9" width="2" height="3" fill="#111829"/>
      <rect x="13" y="13" width="2" height="1" fill="#111829"/>
    </g>

    <!-- 3. Retro Pixel Traveler Minimi (Cat-ear Beanie + Red Jacket) -->
    <g v-else-if="kind === 'chibi'" shape-rendering="crispEdges">
      <!-- Cat-ear beanie outline & fill -->
      <path fill="#111521" d="M7 3h3v2h2v2h8V5h2V3h3v13h-1v3h-2v2H10v-2H8v-3H7z"/>
      <path fill="#272c3d" d="M8 5h2v2h2v1h8V7h2V5h2v8H8z"/>
      <rect x="8" y="11" width="16" height="3" fill="#1b1f2e"/>
      <rect x="10" y="11" width="1" height="3" fill="#3a4157"/>
      <rect x="14" y="11" width="1" height="3" fill="#3a4157"/>
      <rect x="18" y="11" width="1" height="3" fill="#3a4157"/>
      <rect x="22" y="11" width="1" height="3" fill="#3a4157"/>
      <!-- Hair bangs & face -->
      <rect x="9" y="14" width="14" height="8" fill="#ffe1c6"/>
      <path fill="#241918" d="M8 14h16v2h-3v1h-2v-1h-3v2h-2v-2h-3v1H8z"/>
      <rect x="11" y="17" width="2" height="2" fill="#181214"/>
      <rect x="19" y="17" width="2" height="2" fill="#181214"/>
      <rect x="10" y="19" width="2" height="1" fill="#ff9eb5"/>
      <rect x="20" y="19" width="2" height="1" fill="#ff9eb5"/>
      <rect x="15" y="20" width="2" height="1" fill="#c96b78"/>
      <!-- Red retro jacket + white inner tee -->
      <rect x="8" y="22" width="16" height="9" fill="#111521"/>
      <rect x="9" y="23" width="4" height="7" fill="#d93245"/>
      <rect x="19" y="23" width="4" height="7" fill="#d93245"/>
      <rect x="13" y="23" width="6" height="7" fill="#ffffff"/>
      <rect x="15" y="25" width="2" height="3" fill="#3b4f78"/>
      <rect x="20" y="25" width="1" height="3" fill="#ffd95e"/>
      <!-- Wide dark pants & sneakers -->
      <rect x="9" y="30" width="14" height="7" fill="#111521"/>
      <rect x="10" y="31" width="5" height="5" fill="#2b3142"/>
      <rect x="17" y="31" width="5" height="5" fill="#2b3142"/>
      <rect x="9" y="36" width="6" height="2" fill="#dce4f2"/>
      <rect x="17" y="36" width="6" height="2" fill="#dce4f2"/>
    </g>

    <!-- 4. Crisp Pixel Speech Bubble -->
    <g v-else-if="kind === 'bubble'" shape-rendering="crispEdges">
      <path
        fill="#112247"
        d="M8 3h16v2h3v2h2v10h-2v2h-3v2h-5v2h-2v2h-2v-2h-2v-2H8v-2H5v-2H3V7h2V5h3z"
      />
      <path
        fill="#ffffff"
        d="M8 5h16v2h3v10h-3v2h-6v2h-2v2h-1v-2h-2v-2H8v-2H5V7h3z"
      />
      <g v-html="bubbleInner[mood] || bubbleInner.heart"/>
    </g>

    <!-- 5. Pink-Yellow Halftone Starburst Key Point -->
    <g v-else-if="kind === 'starburst'">
      <defs>
        <radialGradient id="px-star-glow" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#fff8d1"/>
          <stop offset="45%" stop-color="#ffd966"/>
          <stop offset="78%" stop-color="#ff6b9e"/>
          <stop offset="100%" stop-color="#ff4d8d" stop-opacity="0"/>
        </radialGradient>
        <pattern id="px-halftone" width="4" height="4" patternUnits="userSpaceOnUse">
          <circle cx="1.5" cy="1.5" r=".75" fill="#ff3b7f" fill-opacity=".35"/>
        </pattern>
      </defs>
      <circle cx="24" cy="24" r="22" fill="url(#px-star-glow)"/>
      <path
        d="M24 3 L29 17 L44 19 L32 28 L36 43 L24 34 L12 43 L16 28 L4 19 L19 17 Z"
        fill="#fff8be" stroke="#ff5c93" stroke-width="2" stroke-linejoin="round"
      />
      <path
        d="M24 3 L29 17 L44 19 L32 28 L36 43 L24 34 L12 43 L16 28 L4 19 L19 17 Z"
        fill="url(#px-halftone)"
      />
      <path
        d="M24 12 L27 20 L35 21 L29 26 L31 34 L24 29 L17 34 L19 26 L13 21 L21 20 Z"
        fill="#ff7aa8" fill-opacity=".75"
      />
    </g>
  </svg>
</template>

<style scoped>
.px-sprite {
  flex: none;
  display: inline-block;
  vertical-align: middle;
}
.px-sprite--ghost {
  animation: px-float 2.8s ease-in-out infinite;
}
@keyframes px-float {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-3px); }
}
</style>
