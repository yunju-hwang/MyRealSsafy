<script setup>
import { computed } from 'vue'

const props = defineProps({
  id: { type: String, required: true }, // romance | drifter | gourmet | luxury | explorer | collector | shutter | planner | smart
  label: { type: String, default: '' },
})

const uid = computed(() => `pm-${props.id}`)

// Palette & geometry specs per persona (9 completely distinct close-up characters, zero whiskers/snout bumps)
const specs = {
  romance: {
    faceLight: '#d8c4ff', faceMid: '#a78bf5', faceDark: '#6b4ec4', rim: '#f3ebff',
    cheek: '#ff90c8', pupil: '#271a59', eyeGlow: '#fff8c4',
    pawLight: '#cfb8ff', pawDark: '#7a5cd1',
  },
  drifter: {
    faceLight: '#9bf7e4', faceMid: '#4ed9be', faceDark: '#1c9a86', rim: '#dcfff7',
    cheek: '#ff96b8', pupil: '#1d2458', eyeGlow: '#fffbe0',
    pawLight: '#8af2dc', pawDark: '#26a892',
  },
  gourmet: {
    faceLight: '#ffc880', faceMid: '#ff8a3d', faceDark: '#c94c14', rim: '#fff0d1',
    cheek: '#ff5d78', pupil: '#3a1828', eyeGlow: '#fff36e',
    pawLight: '#ffb866', pawDark: '#d45a1e',
  },
  luxury: {
    faceLight: '#f3c2ff', faceMid: '#c46be8', faceDark: '#772ba8', rim: '#fff0ff',
    cheek: '#ff70b8', pupil: '#2b124d', eyeGlow: '#ffe873',
    pawLight: '#e5a8ff', pawDark: '#8736b8',
  },
  explorer: {
    faceLight: '#fff394', faceMid: '#ffd230', faceDark: '#d98e08', rim: '#fffbe0',
    cheek: '#ff8578', pupil: '#301d5c', eyeGlow: '#fff778',
    pawLight: '#ffe875', pawDark: '#d99010',
  },
  collector: {
    faceLight: '#96f0ff', faceMid: '#24c4ff', faceDark: '#0e6fd4', rim: '#e0fbff',
    cheek: '#ff7eb6', pupil: '#1a2485', eyeGlow: '#ffffff',
    pawLight: '#7ce8ff', pawDark: '#167be0',
  },
  shutter: {
    faceLight: '#ffd2c2', faceMid: '#ff8a7a', faceDark: '#cc444b', rim: '#fff0eb',
    cheek: '#ff5c8a', pupil: '#3b1834', eyeGlow: '#fff59c',
    pawLight: '#ffb8aa', pawDark: '#d65056',
  },
  planner: {
    faceLight: '#c4ecff', faceMid: '#5ab4ff', faceDark: '#1f64c9', rim: '#effaff',
    cheek: '#7de8ff', pupil: '#142669', eyeGlow: '#e9ff6e',
    pawLight: '#a6e0ff', pawDark: '#246fd6',
  },
  smart: {
    faceLight: '#d8fca6', faceMid: '#80dc54', faceDark: '#31942c', rim: '#f2ffd9',
    cheek: '#ff96a6', pupil: '#193d32', eyeGlow: '#fff670',
    pawLight: '#bef584', pawDark: '#3ba334',
  },
}

const s = computed(() => specs[props.id] || specs.drifter)
</script>

<template>
  <svg
    class="pm-art"
    viewBox="0 0 420 400"
    role="img"
    :aria-label="label || id"
    xmlns="http://www.w3.org/2000/svg"
  >
    <defs>
      <!-- Tactile 3D Plush/Clay Lighting Gradients -->
      <radialGradient :id="`${uid}-face`" cx="38%" cy="32%" r="68%" fx="34%" fy="26%">
        <stop offset="0%" :stop-color="s.faceLight" />
        <stop offset="56%" :stop-color="s.faceMid" />
        <stop offset="100%" :stop-color="s.faceDark" />
      </radialGradient>

      <radialGradient :id="`${uid}-paw`" cx="35%" cy="30%" r="70%">
        <stop offset="0%" :stop-color="s.pawLight" />
        <stop offset="65%" :stop-color="s.faceMid" />
        <stop offset="100%" :stop-color="s.pawDark" />
      </radialGradient>

      <radialGradient :id="`${uid}-eye-white`" cx="45%" cy="35%" r="65%">
        <stop offset="0%" stop-color="#ffffff" />
        <stop offset="82%" stop-color="#f4f6ff" />
        <stop offset="100%" stop-color="#dce2f5" />
      </radialGradient>

      <linearGradient :id="`${uid}-gold`" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="#fff8ad" />
        <stop offset="55%" stop-color="#ffd53d" />
        <stop offset="100%" stop-color="#e09412" />
      </linearGradient>

      <linearGradient :id="`${uid}-cream`" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#fffdf4" />
        <stop offset="68%" stop-color="#f4ebd0" />
        <stop offset="100%" stop-color="#d4c6a3" />
      </linearGradient>

      <linearGradient :id="`${uid}-navy`" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#3b438c" />
        <stop offset="60%" stop-color="#222761" />
        <stop offset="100%" stop-color="#13163d" />
      </linearGradient>

      <linearGradient :id="`${uid}-purple-hat`" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#5d42a6" />
        <stop offset="58%" stop-color="#3d2778" />
        <stop offset="100%" stop-color="#25164f" />
      </linearGradient>

      <linearGradient :id="`${uid}-leather`" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="#9c6142" />
        <stop offset="55%" stop-color="#6e3e28" />
        <stop offset="100%" stop-color="#452315" />
      </linearGradient>

      <linearGradient :id="`${uid}-goggle-lens`" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="#b8f2ff" />
        <stop offset="48%" stop-color="#3da4f7" />
        <stop offset="100%" stop-color="#1c56c7" />
      </linearGradient>

      <filter :id="`${uid}-shadow`" x="-20%" y="-20%" width="140%" height="145%">
        <feDropShadow dx="0" dy="8" stdDeviation="8" flood-color="#111636" flood-opacity="0.34" />
      </filter>

      <filter :id="`${uid}-soft-blur`" x="-30%" y="-30%" width="160%" height="160%">
        <feGaussianBlur stdDeviation="7" />
      </filter>
    </defs>

    <!-- ════════════════════════════════════════════════════════════════
         1. ROMANCE — Dreamy Sleepy Purple Cat in Horned Beanie + Star Headphones
         ════════════════════════════════════════════════════════════════ -->
    <g v-if="id === 'romance'" :filter="`url(#${uid}-shadow)`">
      <!-- Side Star Headphones -->
      <rect x="34" y="186" width="54" height="96" rx="26" :fill="`url(#${uid}-cream)`" stroke="#2c1b5c" stroke-width="5" />
      <rect x="332" y="186" width="54" height="96" rx="26" :fill="`url(#${uid}-cream)`" stroke="#2c1b5c" stroke-width="5" />
      <ellipse cx="52" cy="234" rx="18" ry="30" fill="#8b69e0" stroke="#2c1b5c" stroke-width="4" />
      <ellipse cx="368" cy="234" rx="18" ry="30" fill="#8b69e0" stroke="#2c1b5c" stroke-width="4" />
      <path d="M52 221l3 9 9 3-9 3-3 9-3-9-9-3 9-3z" fill="#fff7b0" />
      <path d="M368 221l3 9 9 3-9 3-3 9-3-9-9-3 9-3z" fill="#fff7b0" />

      <!-- Plush Round Head -->
      <ellipse cx="210" cy="252" rx="146" ry="126" :fill="`url(#${uid}-face)`" stroke="#2c1b5c" stroke-width="6" />
      <!-- Soft Rim Highlight -->
      <path d="M96 200c20-34 62-56 114-56 50 0 92 20 112 52" fill="none" :stroke="s.rim" stroke-width="8" stroke-linecap="round" opacity="0.35" />

      <!-- Chunky Horned Knit Beanie -->
      <path d="M92 146c-12-30-4-62 12-72 16 12 24 34 26 54z" :fill="`url(#${uid}-cream)`" stroke="#2c1b5c" stroke-width="5" stroke-linejoin="round" />
      <path d="M328 146c12-30 4-62-12-72-16 12-24 34-26 54z" :fill="`url(#${uid}-cream)`" stroke="#2c1b5c" stroke-width="5" stroke-linejoin="round" />
      <path d="M76 178c6-78 58-130 134-130s128 52 134 130c-44 26-224 26-268 0Z" :fill="`url(#${uid}-purple-hat)`" stroke="#2c1b5c" stroke-width="6" stroke-linejoin="round" />
      <!-- Ribbed Beanie Fold Cuff -->
      <path d="M68 188c10-28 58-42 142-42s132 14 142 42c6 18-6 36-26 40-72-14-160-14-232 0-20-4-32-22-26-40Z" :fill="`url(#${uid}-purple-hat)`" stroke="#2c1b5c" stroke-width="6" />
      <!-- Knit Rib Lines -->
      <g stroke="#24154a" stroke-width="3.5" opacity="0.55" stroke-linecap="round">
        <line x1="112" y1="158" x2="106" y2="210" />
        <line x1="154" y1="150" x2="152" y2="206" />
        <line x1="266" y1="150" x2="268" y2="206" />
        <line x1="308" y1="158" x2="314" y2="210" />
      </g>
      <!-- Iconic Swirl 'G' Charm -->
      <path d="M224 166c-16-8-34 6-34 24 0 18 14 28 28 24 10-3 14-14 10-22h-14" fill="none" stroke="#fffdf4" stroke-width="8" stroke-linecap="round" stroke-linejoin="round" />

      <!-- Airbrushed Cheeks (Clean, No Whiskers) -->
      <ellipse cx="102" cy="296" rx="22" ry="12" :fill="s.cheek" opacity="0.45" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="318" cy="296" rx="22" ry="12" :fill="s.cheek" opacity="0.45" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Huge Sleepy Half-Lidded Eyes -->
      <ellipse cx="154" cy="264" rx="46" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#2c1b5c" stroke-width="5" />
      <ellipse cx="266" cy="264" rx="46" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#2c1b5c" stroke-width="5" />
      <ellipse cx="158" cy="274" rx="27" ry="30" :fill="s.pupil" />
      <ellipse cx="262" cy="274" rx="27" ry="30" :fill="s.pupil" />
      <circle cx="147" cy="266" r="7" fill="#ffffff" opacity="0.88" />
      <circle cx="251" cy="266" r="7" fill="#ffffff" opacity="0.88" />
      <!-- Relaxed Sleepy Eyelids -->
      <path d="M107 262c0-32 22-52 47-52s47 20 47 52H107Z" :fill="`url(#${uid}-face)`" stroke="#2c1b5c" stroke-width="5" stroke-linejoin="round" />
      <path d="M219 262c0-32 22-52 47-52s47 20 47 52H219Z" :fill="`url(#${uid}-face)`" stroke="#2c1b5c" stroke-width="5" stroke-linejoin="round" />

      <!-- Clean Calm Little Smile (Zero Snout Bumps!) -->
      <path d="M196 322q14 10 28 0" fill="none" stroke="#2c1b5c" stroke-width="5.5" stroke-linecap="round" />

      <!-- Cozy Resting Round Paws -->
      <ellipse cx="116" cy="368" rx="64" ry="44" :fill="`url(#${uid}-paw)`" stroke="#2c1b5c" stroke-width="6" />
      <ellipse cx="304" cy="368" rx="64" ry="44" :fill="`url(#${uid}-paw)`" stroke="#2c1b5c" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         2. DRIFTER — Winking Mint Explorer in Saturn Bucket Hat + Neck Headphones
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'drifter'" :filter="`url(#${uid}-shadow)`">
      <!-- Plush Round Head -->
      <ellipse cx="210" cy="242" rx="146" ry="128" :fill="`url(#${uid}-face)`" stroke="#154745" stroke-width="6" />
      <path d="M98 188c24-36 66-54 112-54s88 18 112 54" fill="none" :stroke="s.rim" stroke-width="8" stroke-linecap="round" opacity="0.4" />

      <!-- Cream Explorer Bucket Hat with Aqua Saturn Patch -->
      <path d="M34 188c16-48 82-72 176-72s160 24 176 72c10 28-14 48-56 44-70-26-170-26-240 0-42 4-66-16-56-44Z" :fill="`url(#${uid}-cream)`" stroke="#154745" stroke-width="6" stroke-linejoin="round" />
      <path d="M84 156c10-76 58-114 126-114s116 38 126 114c-64-18-188-18-252 0Z" :fill="`url(#${uid}-cream)`" stroke="#154745" stroke-width="6" stroke-linejoin="round" />
      <!-- Hat Band -->
      <path d="M84 156c64-18 188-18 252 0l-4 22c-64-18-180-18-244 0Z" fill="#32ccb8" stroke="#154745" stroke-width="4.5" />
      <!-- Cute Saturn Badge on Hat -->
      <ellipse cx="212" cy="96" rx="34" ry="11" fill="none" stroke="#154745" stroke-width="5" transform="rotate(-16 212 96)" />
      <circle cx="212" cy="96" r="20" fill="#46e0cc" stroke="#154745" stroke-width="4.5" />
      <ellipse cx="212" cy="96" rx="34" ry="10" fill="none" stroke="#7cf7e4" stroke-width="3.5" stroke-dasharray="48 48" transform="rotate(-16 212 96)" />
      <path d="M212 88l2 6 6 2-6 2-2 6-2-6-6-2 6-2z" fill="#fff8b0" />

      <!-- Clean Airbrushed Cheeks -->
      <ellipse cx="102" cy="276" rx="22" ry="12" :fill="s.cheek" opacity="0.48" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="318" cy="276" rx="22" ry="12" :fill="s.cheek" opacity="0.48" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Huge Starry Left Eye + Playful Winking Right Eye -->
      <ellipse cx="152" cy="244" rx="46" ry="54" :fill="`url(#${uid}-eye-white)`" stroke="#154745" stroke-width="5" />
      <ellipse cx="158" cy="246" rx="30" ry="38" :fill="s.pupil" />
      <path d="M158 220l6 19 19 6-19 6-6 19-6-19-19-6 19-6z" :fill="s.eyeGlow" />
      <circle cx="174" cy="226" r="5" fill="#ffffff" />

      <!-- Winking Eye -->
      <ellipse cx="268" cy="244" rx="46" ry="54" :fill="`url(#${uid}-eye-white)`" stroke="#154745" stroke-width="5" />
      <path d="M286 224l-36 20 36 20" fill="none" :stroke="s.pupil" stroke-width="11" stroke-linecap="round" stroke-linejoin="round" />

      <!-- Clean Cheerful Smile (No Snout Bumps!) -->
      <path d="M192 302q18 18 36 0" fill="none" stroke="#154745" stroke-width="6" stroke-linecap="round" />

      <!-- Neck Star Headphones + Puffy Round Paws -->
      <circle cx="156" cy="364" r="38" :fill="`url(#${uid}-cream)`" stroke="#154745" stroke-width="5" />
      <circle cx="156" cy="364" r="24" fill="#2cc2ad" stroke="#154745" stroke-width="4" />
      <path d="M156 350l4 10 10 4-10 4-4 10-4-10-10-4 10-4z" fill="#ffe866" />
      <circle cx="264" cy="364" r="38" :fill="`url(#${uid}-cream)`" stroke="#154745" stroke-width="5" />
      <circle cx="264" cy="364" r="24" fill="#2cc2ad" stroke="#154745" stroke-width="4" />
      <path d="M264 350l4 10 10 4-10 4-4 10-4-10-10-4 10-4z" fill="#ffe866" />
      <circle cx="96" cy="340" r="46" :fill="`url(#${uid}-paw)`" stroke="#154745" stroke-width="6" />
      <circle cx="324" cy="340" r="46" :fill="`url(#${uid}-paw)`" stroke="#154745" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         3. GOURMET — Excited Tangerine Buddy in Star Baseball Cap + Open Happy Mouth
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'gourmet'" :filter="`url(#${uid}-shadow)`">
      <!-- Headphones -->
      <rect x="38" y="180" width="52" height="92" rx="26" :fill="`url(#${uid}-cream)`" stroke="#571f2e" stroke-width="5" />
      <rect x="330" y="180" width="52" height="92" rx="26" :fill="`url(#${uid}-cream)`" stroke="#571f2e" stroke-width="5" />
      <circle cx="56" cy="226" r="20" fill="#ff8f3d" stroke="#571f2e" stroke-width="4" />
      <circle cx="364" cy="226" r="20" fill="#ff8f3d" stroke="#571f2e" stroke-width="4" />
      <path d="M56 215l3 8 8 3-8 3-3 8-3-8-8-3 8-3z" fill="#fff7b0" />
      <path d="M364 215l3 8 8 3-8 3-3 8-3-8-8-3 8-3z" fill="#fff7b0" />

      <!-- Plush Round Orange Head -->
      <ellipse cx="210" cy="244" rx="146" ry="128" :fill="`url(#${uid}-face)`" stroke="#571f2e" stroke-width="6" />

      <!-- Star Baseball Cap -->
      <path d="M78 164c8-78 60-124 132-124s124 46 132 124Z" :fill="`url(#${uid}-cream)`" stroke="#571f2e" stroke-width="6" stroke-linejoin="round" />
      <path d="M270 46c44 16 70 58 72 118h-62c-2-52-18-92-42-118h32Z" fill="#a83b4a" stroke="#571f2e" stroke-width="5" />
      <!-- Curved Cap Visor -->
      <path d="M54 174c34-44 106-60 176-44 48 11 86 30 112 48-68-14-184-16-288-4Z" fill="#ff6d2e" stroke="#571f2e" stroke-width="6" stroke-linejoin="round" />
      <!-- Big Yellow Star Patch -->
      <path d="M210 66l9 20 22 3-16 15 4 22-19-10-19 10 4-22-16-15 22-3z" :fill="`url(#${uid}-gold)`" stroke="#571f2e" stroke-width="4.5" stroke-linejoin="round" />

      <!-- Cheeks -->
      <ellipse cx="100" cy="276" rx="22" ry="12" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="320" cy="276" rx="22" ry="12" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />

      <!-- TWO Huge Sparkling Star Eyes -->
      <ellipse cx="152" cy="240" rx="46" ry="54" :fill="`url(#${uid}-eye-white)`" stroke="#571f2e" stroke-width="5" />
      <ellipse cx="268" cy="240" rx="46" ry="54" :fill="`url(#${uid}-eye-white)`" stroke="#571f2e" stroke-width="5" />
      <ellipse cx="154" cy="244" rx="30" ry="38" :fill="s.pupil" />
      <ellipse cx="266" cy="244" rx="30" ry="38" :fill="s.pupil" />
      <path d="M154 218l6 19 19 6-19 6-6 19-6-19-19-6 19-6z" :fill="s.eyeGlow" />
      <path d="M266 218l6 19 19 6-19 6-6 19-6-19-19-6 19-6z" :fill="s.eyeGlow" />

      <!-- Wide Excited Happy Open Mouth -->
      <ellipse cx="210" cy="306" rx="20" ry="24" fill="#9c243b" stroke="#571f2e" stroke-width="5" />
      <ellipse cx="210" cy="316" rx="13" ry="9" fill="#ff738f" />

      <!-- Excited Raised Paws -->
      <circle cx="110" cy="354" r="46" :fill="`url(#${uid}-paw)`" stroke="#571f2e" stroke-width="6" />
      <circle cx="310" cy="354" r="46" :fill="`url(#${uid}-paw)`" stroke="#571f2e" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         4. LUXURY — Chic Violet Plush in Royal Crown Beret + Pearl Gold Headphones
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'luxury'" :filter="`url(#${uid}-shadow)`">
      <!-- Pearl Gold Headphones -->
      <rect x="34" y="182" width="52" height="92" rx="26" :fill="`url(#${uid}-cream)`" stroke="#311554" stroke-width="5" />
      <rect x="334" y="182" width="52" height="92" rx="26" :fill="`url(#${uid}-cream)`" stroke="#311554" stroke-width="5" />
      <circle cx="52" cy="228" r="20" :fill="`url(#${uid}-gold)`" stroke="#311554" stroke-width="4" />
      <circle cx="368" cy="228" r="20" :fill="`url(#${uid}-gold)`" stroke="#311554" stroke-width="4" />

      <!-- Plush Round Head -->
      <ellipse cx="210" cy="248" rx="146" ry="126" :fill="`url(#${uid}-face)`" stroke="#311554" stroke-width="6" />

      <!-- Tilted Royal Velvet Beret + Gold Crown Pin -->
      <path d="M62 174c-4-74 68-126 164-120 84 6 142 52 130 116-10 30-56 32-144 16-74-14-148 10-150-12Z" :fill="`url(#${uid}-purple-hat)`" stroke="#311554" stroke-width="6" stroke-linejoin="round" />
      <!-- Gold Crown Brooch -->
      <path d="M222 104l10-22 16 14 14-20 12 24 16-12-4 28h-60z" :fill="`url(#${uid}-gold)`" stroke="#311554" stroke-width="4.5" stroke-linejoin="round" />

      <!-- Cheeks -->
      <ellipse cx="102" cy="284" rx="22" ry="12" :fill="s.cheek" opacity="0.5" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="318" cy="284" rx="22" ry="12" :fill="s.cheek" opacity="0.5" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Chic Sparkling Eyes -->
      <ellipse cx="152" cy="248" rx="45" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#311554" stroke-width="5" />
      <ellipse cx="268" cy="248" rx="45" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#311554" stroke-width="5" />
      <ellipse cx="156" cy="252" rx="28" ry="34" :fill="s.pupil" />
      <ellipse cx="264" cy="252" rx="28" ry="34" :fill="s.pupil" />
      <path d="M156 230l5 16 16 5-16 5-5 16-5-16-16-5 16-5z" :fill="s.eyeGlow" />
      <path d="M264 230l5 16 16 5-16 5-5 16-5-16-16-5 16-5z" :fill="s.eyeGlow" />
      <!-- Subtle Chic Upper Lid -->
      <path d="M107 234c18-16 74-16 90 0" fill="none" stroke="#311554" stroke-width="6" stroke-linecap="round" />
      <path d="M223 234c18-16 74-16 90 0" fill="none" stroke="#311554" stroke-width="6" stroke-linecap="round" />

      <!-- Confident Proud Smile -->
      <path d="M190 308q22 14 40-4" fill="none" stroke="#311554" stroke-width="5.5" stroke-linecap="round" />

      <!-- Posed Paws -->
      <circle cx="114" cy="356" r="46" :fill="`url(#${uid}-paw)`" stroke="#311554" stroke-width="6" />
      <circle cx="308" cy="340" r="46" :fill="`url(#${uid}-paw)`" stroke="#311554" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         5. EXPLORER — Sunny Yellow Aviator Pilot in Fleece Goggle Helmet
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'explorer'" :filter="`url(#${uid}-shadow)`">
      <!-- Leather Aviator Helmet Shell -->
      <path d="M52 246C52 124 114 44 210 44s158 80 158 202v84c0 24-22 36-46 28l-14-6H112l-14 6c-24 8-46-4-46-28v-84Z" :fill="`url(#${uid}-leather)`" stroke="#361a14" stroke-width="6" stroke-linejoin="round" />

      <!-- Plush Round Yellow Face Inside Helmet -->
      <ellipse cx="212" cy="252" rx="132" ry="118" :fill="`url(#${uid}-face)`" stroke="#361a14" stroke-width="5.5" />

      <!-- Fluffy Cream Fleece Trim -->
      <path d="M84 188c34-36 86-54 126-54s92 18 126 54c10 10 4 28-10 26-34-26-74-38-116-38s-82 12-116 38c-14 2-20-16-10-26Z" :fill="`url(#${uid}-cream)`" stroke="#361a14" stroke-width="5" />

      <!-- Big Glossy Sky-Blue Flight Goggles on Forehead -->
      <rect x="92" y="64" width="106" height="74" rx="34" fill="#d8e0f2" stroke="#361a14" stroke-width="5.5" />
      <rect x="222" y="64" width="106" height="74" rx="34" fill="#d8e0f2" stroke="#361a14" stroke-width="5.5" />
      <rect x="192" y="92" width="36" height="18" rx="6" fill="#5e3626" stroke="#361a14" stroke-width="4" />
      <rect x="106" y="76" width="78" height="50" rx="22" :fill="`url(#${uid}-goggle-lens)`" stroke="#361a14" stroke-width="4" />
      <rect x="236" y="76" width="78" height="50" rx="22" :fill="`url(#${uid}-goggle-lens)`" stroke="#361a14" stroke-width="4" />
      <path d="M122 88l18 26M142 84l16 24M252 88l18 26M272 84l16 24" stroke="#ffffff" stroke-width="5" stroke-linecap="round" opacity="0.65" />

      <!-- Pilot Star Headset + Boom Mic -->
      <ellipse cx="64" cy="244" rx="28" ry="42" :fill="`url(#${uid}-cream)`" stroke="#361a14" stroke-width="5" />
      <circle cx="58" cy="244" r="18" fill="#46c9e8" stroke="#361a14" stroke-width="4" />
      <path d="M58 234l3 7 7 3-7 3-3 7-3-7-7-3 7-3z" fill="#ffe866" />
      <path d="M62 280c4 36 28 54 68 56" fill="none" stroke="#d8c8a8" stroke-width="8" stroke-linecap="round" />
      <circle cx="134" cy="336" r="12" fill="#5c4b5e" stroke="#361a14" stroke-width="4" />

      <!-- Cheeks -->
      <ellipse cx="110" cy="284" rx="20" ry="11" :fill="s.cheek" opacity="0.5" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="312" cy="284" rx="20" ry="11" :fill="s.cheek" opacity="0.5" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Huge Starry Excited Eyes -->
      <ellipse cx="160" cy="246" rx="44" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#361a14" stroke-width="5" />
      <ellipse cx="264" cy="246" rx="44" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#361a14" stroke-width="5" />
      <ellipse cx="164" cy="248" rx="28" ry="36" :fill="s.pupil" />
      <ellipse cx="260" cy="248" rx="28" ry="36" :fill="s.pupil" />
      <path d="M164 224l6 18 18 6-18 6-6 18-6-18-18-6 18-6z" :fill="s.eyeGlow" />
      <path d="M260 224l6 18 18 6-18 6-6 18-6-18-18-6 18-6z" :fill="s.eyeGlow" />

      <!-- Big Laughing Smile -->
      <path d="M188 302h48c-2 26-14 38-24 38s-22-12-24-38Z" fill="#a82644" stroke="#361a14" stroke-width="5" stroke-linejoin="round" />
      <ellipse cx="212" cy="328" rx="14" ry="8" fill="#ff7c98" />

      <!-- Cute Round Paws -->
      <circle cx="118" cy="364" r="42" :fill="`url(#${uid}-paw)`" stroke="#361a14" stroke-width="6" />
      <circle cx="304" cy="364" r="42" :fill="`url(#${uid}-paw)`" stroke="#361a14" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         6. COLLECTOR — Electric Cyan Buddy in Navy 'G' Beret + Glowing Headphones
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'collector'" :filter="`url(#${uid}-shadow)`">
      <!-- Cobalt-Yellow Star Headphones -->
      <rect x="30" y="182" width="54" height="98" rx="27" fill="#dcebff" stroke="#162473" stroke-width="5" />
      <rect x="336" y="182" width="54" height="98" rx="27" fill="#dcebff" stroke="#162473" stroke-width="5" />
      <ellipse cx="48" cy="231" rx="20" ry="32" fill="#2554e8" stroke="#162473" stroke-width="4" />
      <ellipse cx="372" cy="231" rx="20" ry="32" fill="#2554e8" stroke="#162473" stroke-width="4" />
      <path d="M48 218l4 10 10 3-10 3-4 10-4-10-10-3 10-3z" fill="#fff578" />
      <path d="M372 218l4 10 10 3-10 3-4 10-4-10-10-3 10-3z" fill="#fff578" />

      <!-- Plush Round Cyan Head -->
      <ellipse cx="210" cy="248" rx="146" ry="126" :fill="`url(#${uid}-face)`" stroke="#162473" stroke-width="6" />

      <!-- Deep Navy Captain Beret with Glowing Cyan Swirl -->
      <path d="M58 176c4-76 66-130 154-130s150 54 152 128c2 22-18 34-44 26-70-22-150-22-220 0-26 8-44-4-42-24Z" :fill="`url(#${uid}-navy)`" stroke="#162473" stroke-width="6" stroke-linejoin="round" />
      <path d="M220 82c-20-10-44 8-44 32 0 22 18 34 36 28 12-4 18-16 12-26h-18" fill="none" stroke="#8ff7ff" stroke-width="10" stroke-linecap="round" stroke-linejoin="round" />

      <!-- Rosy Cheeks -->
      <ellipse cx="96" cy="282" rx="22" ry="12" :fill="s.cheek" opacity="0.65" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="324" cy="282" rx="22" ry="12" :fill="s.cheek" opacity="0.65" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Giant Sparkling Royal-Blue Eyes -->
      <ellipse cx="152" cy="246" rx="47" ry="55" :fill="`url(#${uid}-eye-white)`" stroke="#162473" stroke-width="5" />
      <ellipse cx="268" cy="246" rx="47" ry="55" :fill="`url(#${uid}-eye-white)`" stroke="#162473" stroke-width="5" />
      <ellipse cx="156" cy="248" rx="31" ry="39" :fill="s.pupil" />
      <ellipse cx="264" cy="248" rx="31" ry="39" :fill="s.pupil" />
      <path d="M156 220l7 21 21 7-21 7-7 21-7-21-21-7 21-7z" :fill="s.eyeGlow" />
      <path d="M264 220l7 21 21 7-21 7-7 21-7-21-21-7 21-7z" :fill="s.eyeGlow" />

      <!-- Enthusiastic Open Smile -->
      <path d="M188 302h44c-2 26-12 38-22 38s-20-12-22-38Z" fill="#b82458" stroke="#162473" stroke-width="5" stroke-linejoin="round" />
      <ellipse cx="210" cy="328" rx="13" ry="8" fill="#ff78a8" />

      <!-- Raised Happy Paws -->
      <circle cx="106" cy="356" r="48" :fill="`url(#${uid}-paw)`" stroke="#162473" stroke-width="6" />
      <circle cx="314" cy="356" r="48" :fill="`url(#${uid}-paw)`" stroke="#162473" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         7. SHUTTER — Coral-Peach Photographer in Mint Beret Holding Retro Camera
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'shutter'" :filter="`url(#${uid}-shadow)`">
      <!-- Mint Star Headphones -->
      <rect x="36" y="182" width="52" height="90" rx="26" fill="#d8fff1" stroke="#4f1c33" stroke-width="5" />
      <rect x="332" y="182" width="52" height="90" rx="26" fill="#d8fff1" stroke="#4f1c33" stroke-width="5" />
      <circle cx="54" cy="227" r="18" fill="#5ce0c0" stroke="#4f1c33" stroke-width="4" />
      <circle cx="366" cy="227" r="18" fill="#5ce0c0" stroke="#4f1c33" stroke-width="4" />

      <!-- Plush Round Peach Head -->
      <ellipse cx="210" cy="242" rx="146" ry="126" :fill="`url(#${uid}-face)`" stroke="#4f1c33" stroke-width="6" />

      <!-- Pastel Mint Beret with Sunny Star Pin -->
      <path d="M64 166c10-76 72-122 152-120 76 2 134 46 138 118-48-22-176-26-290 2Z" fill="#7cf0d0" stroke="#4f1c33" stroke-width="6" stroke-linejoin="round" />
      <path d="M286 92l6 14 15 2-11 10 3 15-13-7-13 7 3-15-11-10 15-2z" :fill="`url(#${uid}-gold)`" stroke="#4f1c33" stroke-width="3.5" stroke-linejoin="round" />

      <!-- Cheeks -->
      <ellipse cx="102" cy="272" rx="22" ry="12" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="318" cy="272" rx="22" ry="12" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Sparkling Eye + Cheeky Wink -->
      <ellipse cx="152" cy="238" rx="45" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#4f1c33" stroke-width="5" />
      <ellipse cx="156" cy="240" rx="29" ry="36" :fill="s.pupil" />
      <path d="M156 216l6 18 18 6-18 6-6 18-6-18-18-6 18-6z" :fill="s.eyeGlow" />
      <ellipse cx="268" cy="238" rx="45" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#4f1c33" stroke-width="5" />
      <path d="M244 244q24-26 48 0" fill="none" :stroke="s.pupil" stroke-width="10" stroke-linecap="round" />

      <!-- Bright Cheerful Grin -->
      <path d="M192 290q18 16 36 0" fill="none" stroke="#4f1c33" stroke-width="5.5" stroke-linecap="round" />

      <!-- Cute Chunky Retro Camera held between Paws -->
      <rect x="140" y="318" width="140" height="76" rx="18" :fill="`url(#${uid}-cream)`" stroke="#4f1c33" stroke-width="5.5" />
      <rect x="140" y="344" width="140" height="32" fill="#70e8c8" stroke="#4f1c33" stroke-width="4" />
      <rect x="162" y="308" width="32" height="14" rx="5" fill="#ff738f" stroke="#4f1c33" stroke-width="4" />
      <circle cx="212" cy="356" r="28" fill="#ffffff" stroke="#4f1c33" stroke-width="5" />
      <circle cx="212" cy="356" r="18" fill="#2c2459" />
      <circle cx="206" cy="350" r="5" fill="#7cf7ff" />
      <circle cx="116" cy="358" r="40" :fill="`url(#${uid}-paw)`" stroke="#4f1c33" stroke-width="6" />
      <circle cx="304" cy="358" r="40" :fill="`url(#${uid}-paw)`" stroke="#4f1c33" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         8. PLANNER — Cool Ice-Blue Strategist in Cyber Visor Cap + Radar Antenna
         ════════════════════════════════════════════════════════════════ -->
    <g v-else-if="id === 'planner'" :filter="`url(#${uid}-shadow)`">
      <!-- Silver-White Headphones + Glowing Lime Radar Antenna -->
      <line x1="364" y1="184" x2="386" y2="114" stroke="#162a6e" stroke-width="7" stroke-linecap="round" />
      <circle cx="388" cy="108" r="14" fill="#e9ff6e" stroke="#162a6e" stroke-width="4.5" />
      <rect x="34" y="182" width="52" height="94" rx="26" fill="#f0f6ff" stroke="#162a6e" stroke-width="5" />
      <rect x="334" y="182" width="52" height="94" rx="26" fill="#f0f6ff" stroke="#162a6e" stroke-width="5" />
      <circle cx="52" cy="229" r="19" fill="#3b82f6" stroke="#162a6e" stroke-width="4" />
      <circle cx="368" cy="229" r="19" fill="#3b82f6" stroke="#162a6e" stroke-width="4" />

      <!-- Plush Round Ice-Blue Head -->
      <ellipse cx="210" cy="248" rx="146" ry="126" :fill="`url(#${uid}-face)`" stroke="#162a6e" stroke-width="6" />

      <!-- Sleek Navy-Aqua Cyber Visor Cap -->
      <path d="M74 166c10-76 62-122 136-122s126 46 136 122Z" :fill="`url(#${uid}-navy)`" stroke="#162a6e" stroke-width="6" stroke-linejoin="round" />
      <path d="M60 168c54-20 246-20 300 0 8 20-8 34-34 30-74-18-158-18-232 0-26 4-42-10-34-30Z" fill="#44d4ff" stroke="#162a6e" stroke-width="5.5" />
      <!-- Neon Lime Lightning Star Emblem -->
      <path d="M210 74l6 17 17 6-17 6-6 17-6-17-17-6 17-6z" fill="#e9ff6e" stroke="#162a6e" stroke-width="3.5" stroke-linejoin="round" />

      <!-- Cool Focused Nonchalant Eyes -->
      <ellipse cx="152" cy="252" rx="45" ry="50" :fill="`url(#${uid}-eye-white)`" stroke="#162a6e" stroke-width="5" />
      <ellipse cx="268" cy="252" rx="45" ry="50" :fill="`url(#${uid}-eye-white)`" stroke="#162a6e" stroke-width="5" />
      <ellipse cx="158" cy="258" rx="27" ry="32" :fill="s.pupil" />
      <ellipse cx="262" cy="258" rx="27" ry="32" :fill="s.pupil" />
      <path d="M158 238l5 14 14 5-14 5-5 14-5-14-14-5 14-5z" :fill="s.eyeGlow" />
      <path d="M262 238l5 14 14 5-14 5-5 14-5-14-14-5 14-5z" :fill="s.eyeGlow" />
      <!-- Cool Straight Upper Lids -->
      <path d="M106 238c0-26 20-38 46-38s46 12 46 38H106Z" :fill="`url(#${uid}-face)`" stroke="#162a6e" stroke-width="5" />
      <path d="M222 238c0-26 20-38 46-38s46 12 46 38H222Z" :fill="`url(#${uid}-face)`" stroke="#162a6e" stroke-width="5" />

      <!-- Confident Calm Smirk -->
      <path d="M192 314q18 10 38-4" fill="none" stroke="#162a6e" stroke-width="5.5" stroke-linecap="round" />

      <!-- Paws -->
      <circle cx="116" cy="364" r="44" :fill="`url(#${uid}-paw)`" stroke="#162a6e" stroke-width="6" />
      <circle cx="304" cy="364" r="44" :fill="`url(#${uid}-paw)`" stroke="#162a6e" stroke-width="6" />
    </g>

    <!-- ════════════════════════════════════════════════════════════════
         9. SMART — Pistachio Buddy in Sunny Frog-Hood Hat + Gold Star Headphones
         ════════════════════════════════════════════════════════════════ -->
    <g v-else :filter="`url(#${uid}-shadow)`">
      <!-- Sunny Yellow Frog-Hood Outer Shell + Cute Top Frog Eyes -->
      <circle cx="130" cy="84" r="42" :fill="`url(#${uid}-gold)`" stroke="#184737" stroke-width="6" />
      <circle cx="290" cy="84" r="42" :fill="`url(#${uid}-gold)`" stroke="#184737" stroke-width="6" />
      <circle cx="130" cy="82" r="24" fill="#ffffff" stroke="#184737" stroke-width="4.5" />
      <circle cx="290" cy="82" r="24" fill="#ffffff" stroke="#184737" stroke-width="4.5" />
      <circle cx="134" cy="82" r="12" fill="#184737" />
      <circle cx="286" cy="82" r="12" fill="#184737" />
      <circle cx="129" cy="77" r="4" fill="#ffffff" />
      <circle cx="281" cy="77" r="4" fill="#ffffff" />

      <ellipse cx="210" cy="236" rx="164" ry="148" :fill="`url(#${uid}-gold)`" stroke="#184737" stroke-width="6" />

      <!-- Mint-Gold Headphones -->
      <rect x="26" y="196" width="44" height="86" rx="22" fill="#46d4b8" stroke="#184737" stroke-width="5" />
      <rect x="350" y="196" width="44" height="86" rx="22" fill="#46d4b8" stroke="#184737" stroke-width="5" />

      <!-- Plush Round Pistachio Face Inside Frog Hood -->
      <ellipse cx="210" cy="252" rx="134" ry="116" :fill="`url(#${uid}-face)`" stroke="#184737" stroke-width="5.5" />

      <!-- Cheeks -->
      <ellipse cx="108" cy="282" rx="20" ry="11" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />
      <ellipse cx="312" cy="282" rx="20" ry="11" :fill="s.cheek" opacity="0.52" :filter="`url(#${uid}-soft-blur)`" />

      <!-- Big Sparkling Star Eye + Mischievous Wink -->
      <ellipse cx="156" cy="246" rx="44" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#184737" stroke-width="5" />
      <ellipse cx="160" cy="248" rx="28" ry="36" :fill="s.pupil" />
      <path d="M160 224l6 18 18 6-18 6-6 18-6-18-18-6 18-6z" :fill="s.eyeGlow" />
      <ellipse cx="264" cy="246" rx="44" ry="52" :fill="`url(#${uid}-eye-white)`" stroke="#184737" stroke-width="5" />
      <path d="M242 252q22-24 44 0" fill="none" :stroke="s.pupil" stroke-width="10" stroke-linecap="round" />

      <!-- Cheerful Clean Smile -->
      <path d="M190 304q20 18 40 0" fill="none" stroke="#184737" stroke-width="6" stroke-linecap="round" />

      <!-- Paws + Gold Coin Medallion -->
      <circle cx="116" cy="364" r="44" :fill="`url(#${uid}-paw)`" stroke="#184737" stroke-width="6" />
      <circle cx="304" cy="364" r="44" :fill="`url(#${uid}-paw)`" stroke="#184737" stroke-width="6" />
      <circle cx="210" cy="366" r="22" :fill="`url(#${uid}-gold)`" stroke="#184737" stroke-width="4.5" />
      <path d="M210 355l3 8 8 3-8 3-3 8-3-8-8-3 8-3z" fill="#fffdf4" />
    </g>
  </svg>
</template>

<style scoped>
.pm-art {
  display: block;
  width: 100%;
  height: 100%;
  overflow: visible;
}
</style>
