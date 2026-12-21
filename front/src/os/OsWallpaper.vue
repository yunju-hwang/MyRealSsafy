<script setup>
import { useOsTheme } from './theme'

const theme = useOsTheme()
</script>

<template>
  <!--
    Multi-theme TRIPBIT OS 2.0 Wallpaper:
      1. water:  Sunlit swimming-pool aqua caustics + luminous pastel lime sheen + pixel sparkles
      2. cosmic: Swirling starry nebula ribbons (cobalt, magenta, gold, aqua) + 8-point stars
      3. crt:    Retro midnight CRT scanlines + 1-bit pixel starburst highway + mint phosphor glow
  -->
  <div class="os-wallpaper" :class="`os-wallpaper--${theme.wallpaper}`" aria-hidden="true">
    <!-- THEME 1: SUNLIT WATER CAUSTICS -->
    <svg v-if="theme.wallpaper === 'water'" class="os-wallpaper__svg" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice">
      <defs>
        <linearGradient id="w-base" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#89dbff"/>
          <stop offset="35%" stop-color="#48bef8"/>
          <stop offset="72%" stop-color="#6dd4ff"/>
          <stop offset="100%" stop-color="#ccf6d8"/>
        </linearGradient>
        <radialGradient id="w-sun" cx="78%" cy="18%" r="42%">
          <stop offset="0%" stop-color="#ffffff" stop-opacity=".85"/>
          <stop offset="38%" stop-color="#eeff9c" stop-opacity=".42"/>
          <stop offset="100%" stop-color="#eeff9c" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="w-pool" cx="22%" cy="68%" r="48%">
          <stop offset="0%" stop-color="#2ca3f2" stop-opacity=".52"/>
          <stop offset="60%" stop-color="#6ed8ff" stop-opacity=".18"/>
          <stop offset="100%" stop-color="#6ed8ff" stop-opacity="0"/>
        </radialGradient>
        <pattern id="w-dots" width="18" height="18" patternUnits="userSpaceOnUse">
          <rect x="0" y="0" width="1.3" height="1.3" fill="#ffffff" fill-opacity=".2"/>
        </pattern>
      </defs>

      <rect width="1440" height="900" fill="url(#w-base)"/>
      <rect width="1440" height="900" fill="url(#w-sun)"/>
      <rect width="1440" height="900" fill="url(#w-pool)"/>

      <!-- Layered organic swimming-pool water caustic cells -->
      <g class="os-wave os-wave--1" fill="none" stroke-linecap="round">
        <path d="M-40 160 C 120 70, 290 210, 460 130 C 640 45, 790 230, 990 150 C 1180 75, 1320 200, 1500 120" stroke="#ffffff" stroke-width="5" stroke-opacity=".55"/>
        <path d="M-40 160 C 120 70, 290 210, 460 130 C 640 45, 790 230, 990 150 C 1180 75, 1320 200, 1500 120" stroke="#e9ff99" stroke-width="1.5" stroke-opacity=".65"/>

        <path d="M-60 410 C 140 310, 320 490, 540 380 C 760 270, 950 470, 1180 370 C 1320 310, 1410 380, 1520 340" stroke="#ffffff" stroke-width="6" stroke-opacity=".48"/>
        <path d="M-60 680 C 170 570, 390 760, 650 640 C 900 520, 1120 720, 1480 610" stroke="#ffffff" stroke-width="7" stroke-opacity=".52"/>

        <!-- Translucent caustic cellular loops -->
        <path d="M120 210 Q 260 130, 410 220 Q 340 350, 180 330 Q 80 300, 120 210 Z" fill="#b7eeff" fill-opacity=".28" stroke="#ffffff" stroke-width="2.5" stroke-opacity=".75"/>
        <path d="M520 140 Q 710 85, 860 190 Q 780 320, 610 295 Q 480 250, 520 140 Z" fill="#ffffff" fill-opacity=".18" stroke="#ffffff" stroke-width="2.2" stroke-opacity=".7"/>
        <path d="M980 230 Q 1160 150, 1340 260 Q 1260 410, 1060 390 Q 920 340, 980 230 Z" fill="#d8ffbf" fill-opacity=".18" stroke="#ffffff" stroke-width="2.4" stroke-opacity=".7"/>
        <path d="M240 520 Q 430 430, 620 545 Q 520 695, 310 665 Q 170 615, 240 520 Z" fill="#a8e8ff" fill-opacity=".24" stroke="#ffffff" stroke-width="2.6" stroke-opacity=".78"/>
        <path d="M770 480 Q 980 400, 1170 530 Q 1080 680, 860 650 Q 710 595, 770 480 Z" fill="#ffffff" fill-opacity=".16" stroke="#ffffff" stroke-width="2.2" stroke-opacity=".68"/>
      </g>

      <!-- Crisp 4-point water glint sparkles & pixel stars -->
      <g class="os-stars" fill="#ffffff">
        <path d="M210 175 L215 190 L230 195 L215 200 L210 215 L205 200 L190 195 L205 190 Z"/>
        <path d="M842 126 L847 141 L862 146 L847 151 L842 166 L837 151 L822 146 L837 141 Z"/>
        <path d="M1260 220 L1264 232 L1276 236 L1264 240 L1260 252 L1256 240 L1244 236 L1256 232 Z"/>
        <path d="M518 618 L522 630 L534 634 L522 638 L518 650 L514 638 L502 634 L514 630 Z"/>
        <g shape-rendering="crispEdges">
          <path d="M380 112h2v5h5v2h-5v5h-2v-5h-5v-2h5z" fill="#e9ff6e"/>
          <path d="M1080 116h2v5h5v2h-5v5h-2v-5h-5v-2h5z"/>
          <path d="M1350 470h2v5h5v2h-5v5h-2v-5h-5v-2h5z" fill="#e9ff6e"/>
          <rect x="640" y="96" width="4" height="4"/>
          <rect x="1150" y="690" width="4" height="4"/>
        </g>
      </g>

      <rect width="1440" height="900" fill="url(#w-dots)"/>
    </svg>

    <!-- THEME 2: SWIRLING COSMIC STARLIGHT NEBULA -->
    <svg v-else-if="theme.wallpaper === 'cosmic'" class="os-wallpaper__svg" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice">
      <defs>
        <radialGradient id="c-core" cx="52%" cy="48%" r="62%">
          <stop offset="0%" stop-color="#fff9d6"/>
          <stop offset="22%" stop-color="#ffb8d2"/>
          <stop offset="52%" stop-color="#5a65d8"/>
          <stop offset="82%" stop-color="#1b2b6e"/>
          <stop offset="100%" stop-color="#0d1742"/>
        </radialGradient>
        <linearGradient id="c-ribbon-1" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#ff6ca8" stop-opacity=".72"/>
          <stop offset="50%" stop-color="#ffd966" stop-opacity=".68"/>
          <stop offset="100%" stop-color="#48d1ff" stop-opacity=".7"/>
        </linearGradient>
        <linearGradient id="c-ribbon-2" x1="1" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#9e7bff" stop-opacity=".7"/>
          <stop offset="50%" stop-color="#5eead4" stop-opacity=".55"/>
          <stop offset="100%" stop-color="#ff7aa8" stop-opacity=".68"/>
        </linearGradient>
      </defs>

      <rect width="1440" height="900" fill="url(#c-core)"/>

      <!-- Swirling nebula ribbons radiating from center -->
      <g class="os-wave os-wave--1" fill="none" stroke-linecap="round">
        <path d="M720 440 C 560 320, 320 260, -60 120" stroke="url(#c-ribbon-1)" stroke-width="56" stroke-opacity=".65"/>
        <path d="M720 440 C 900 300, 1120 200, 1500 80" stroke="url(#c-ribbon-2)" stroke-width="52" stroke-opacity=".6"/>
        <path d="M720 440 C 520 560, 290 660, -60 840" stroke="url(#c-ribbon-2)" stroke-width="64" stroke-opacity=".55"/>
        <path d="M720 440 C 920 580, 1140 680, 1500 840" stroke="url(#c-ribbon-1)" stroke-width="62" stroke-opacity=".62"/>
        <path d="M720 440 C 660 220, 790 120, 740 -40" stroke="#ffe17d" stroke-width="44" stroke-opacity=".48"/>
      </g>

      <!-- Golden 8-point & 4-point cosmic stars -->
      <g class="os-stars">
        <path d="M240 210 L250 242 L282 252 L250 262 L240 294 L230 262 L198 252 L230 242 Z" fill="#ffe169"/>
        <path d="M1140 240 L1152 276 L1188 288 L1152 300 L1140 336 L1128 300 L1092 288 L1128 276 Z" fill="#ffe169"/>
        <path d="M340 680 L348 706 L374 714 L348 722 L340 748 L332 722 L306 714 L332 706 Z" fill="#fff4a8"/>
        <path d="M1220 670 L1230 700 L1260 710 L1230 720 L1220 750 L1210 720 L1180 710 L1210 700 Z" fill="#ffe169"/>
        <g shape-rendering="crispEdges" fill="#ffffff">
          <rect x="140" y="120" width="4" height="4"/>
          <rect x="480" y="130" width="4" height="4" fill="#e9ff6e"/>
          <rect x="920" y="110" width="5" height="5"/>
          <rect x="1310" y="160" width="4" height="4"/>
          <rect x="180" y="540" width="4" height="4" fill="#ff9ec4"/>
          <rect x="1020" y="590" width="4" height="4"/>
          <rect x="640" y="790" width="5" height="5" fill="#7ce8ff"/>
        </g>
      </g>
    </svg>

    <!-- THEME 3: RETRO CRT PHOSPHOR NIGHT HORIZON -->
    <svg v-else class="os-wallpaper__svg" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice">
      <defs>
        <radialGradient id="crt-glow" cx="50%" cy="56%" r="54%">
          <stop offset="0%" stop-color="#174c54"/>
          <stop offset="55%" stop-color="#0a1f29"/>
          <stop offset="100%" stop-color="#050a10"/>
        </radialGradient>
        <pattern id="crt-scan" width="4" height="4" patternUnits="userSpaceOnUse">
          <rect width="4" height="2" fill="#000000" fill-opacity=".28"/>
        </pattern>
      </defs>

      <rect width="1440" height="900" fill="url(#crt-glow)"/>

      <!-- 1-bit pixel night highway & descending starburst trail (direct nod to sample 12!) -->
      <g shape-rendering="crispEdges">
        <!-- Horizon skyline pixels -->
        <rect x="0" y="560" width="1440" height="2" fill="#5ce8d4" fill-opacity=".3"/>
        <rect x="110" y="554" width="6" height="6" fill="#9efff0"/>
        <rect x="128" y="556" width="4" height="4" fill="#9efff0"/>
        <rect x="1040" y="552" width="8" height="8" fill="#9efff0"/>
        <rect x="1056" y="548" width="10" height="12" fill="#e9ff6e"/>
        <rect x="1074" y="554" width="6" height="6" fill="#9efff0"/>
        <rect x="1120" y="556" width="8" height="4" fill="#5ce8d4"/>

        <!-- Perspective pixel road lines -->
        <line x1="720" y1="564" x2="120" y2="900" stroke="#9efff0" stroke-width="2" stroke-dasharray="18 14"/>
        <line x1="720" y1="564" x2="540" y2="900" stroke="#5ce8d4" stroke-width="2" stroke-dasharray="10 10"/>
        <line x1="720" y1="564" x2="1080" y2="900" stroke="#9efff0" stroke-width="2" stroke-dasharray="8 8"/>
      </g>

      <!-- Descending 1-bit pixel starbursts -->
      <g class="os-stars" stroke="#ffffff" stroke-linecap="square">
        <g transform="translate(180 210)">
          <line x1="0" y1="-44" x2="0" y2="44" stroke-width="2"/>
          <line x1="-44" y1="0" x2="44" y2="0" stroke-width="2"/>
          <line x1="-22" y1="-22" x2="22" y2="22" stroke-width="1.5"/>
          <line x1="22" y1="-22" x2="-22" y2="22" stroke-width="1.5"/>
          <circle r="6" fill="#e9ff6e" stroke="none"/>
        </g>
        <g transform="translate(330 305) scale(.72)">
          <line x1="0" y1="-44" x2="0" y2="44" stroke-width="2"/>
          <line x1="-44" y1="0" x2="44" y2="0" stroke-width="2"/>
          <line x1="-22" y1="-22" x2="22" y2="22" stroke-width="1.5"/>
          <line x1="22" y1="-22" x2="-22" y2="22" stroke-width="1.5"/>
          <circle r="5" fill="#9efff0" stroke="none"/>
        </g>
        <g transform="translate(450 385) scale(.52)">
          <line x1="0" y1="-44" x2="0" y2="44" stroke-width="2"/>
          <line x1="-44" y1="0" x2="44" y2="0" stroke-width="2"/>
          <circle r="5" fill="#ffffff" stroke="none"/>
        </g>
        <g transform="translate(540 448) scale(.35)">
          <line x1="0" y1="-44" x2="0" y2="44" stroke-width="2"/>
          <line x1="-44" y1="0" x2="44" y2="0" stroke-width="2"/>
        </g>
        <g transform="translate(608 494) scale(.22)">
          <line x1="0" y1="-44" x2="0" y2="44" stroke-width="2"/>
          <line x1="-44" y1="0" x2="44" y2="0" stroke-width="2"/>
        </g>
      </g>

      <!-- CRT scanline mask -->
      <rect width="1440" height="900" fill="url(#crt-scan)"/>
    </svg>
  </div>
</template>

<style scoped>
.os-wallpaper {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;
  background: #67c9fa;
  transition: background 240ms ease;
}
.os-wallpaper--cosmic { background: #16235c; }
.os-wallpaper--crt { background: #050a10; }

.os-wallpaper__svg {
  width: 100%;
  height: 100%;
  display: block;
}
.os-wave--1 { animation: tb-wave-drift 26s ease-in-out infinite; }
.os-stars { animation: tb-twinkle 6s ease-in-out infinite; }

@keyframes tb-wave-drift {
  0%, 100% { transform: translateX(0) translateY(0); }
  50% { transform: translateX(16px) translateY(-6px); }
}
@keyframes tb-twinkle {
  0%, 100% { opacity: .88; }
  50% { opacity: 1; }
}
</style>
