<template>
  <!--
    Y2K Cosmic-Aqua & Water-Ripple Wallpaper
    Combines luminous pastel lime-aqua daylight glow, organic water-ripple contours,
    cosmic 4-point star sparkles, and a subtle retro pixel dot matrix.
  -->
  <div class="os-wallpaper" aria-hidden="true">
    <svg class="os-wallpaper__svg" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice">
      <defs>
        <!-- Luminous Y2K pastel aqua-to-lime atmospheric canvas -->
        <linearGradient id="tb-base" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#e5f7c2"/>
          <stop offset="28%" stop-color="#e4f5ff"/>
          <stop offset="62%" stop-color="#d2ecff"/>
          <stop offset="100%" stop-color="#edf9c6"/>
        </linearGradient>

        <!-- Iridescent holographic & water-sheen pools -->
        <radialGradient id="tb-glow-aqua" cx="22%" cy="28%" r="44%">
          <stop offset="0%" stop-color="#76d7ff" stop-opacity=".55"/>
          <stop offset="55%" stop-color="#b4e4ff" stop-opacity=".22"/>
          <stop offset="100%" stop-color="#b4e4ff" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="tb-glow-lime" cx="76%" cy="20%" r="42%">
          <stop offset="0%" stop-color="#e9ff7a" stop-opacity=".58"/>
          <stop offset="55%" stop-color="#f2ffad" stop-opacity=".2"/>
          <stop offset="100%" stop-color="#f2ffad" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="tb-glow-cosmic" cx="64%" cy="76%" r="46%">
          <stop offset="0%" stop-color="#9cbcff" stop-opacity=".46"/>
          <stop offset="48%" stop-color="#c9b8ff" stop-opacity=".24"/>
          <stop offset="100%" stop-color="#c9b8ff" stop-opacity="0"/>
        </radialGradient>

        <!-- Translucent water-ripple ribbon gradients -->
        <linearGradient id="tb-wave-1" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#ffffff" stop-opacity=".75"/>
          <stop offset="35%" stop-color="#7bd4ff" stop-opacity=".45"/>
          <stop offset="70%" stop-color="#b2d4ff" stop-opacity=".5"/>
          <stop offset="100%" stop-color="#ffffff" stop-opacity=".7"/>
        </linearGradient>
        <linearGradient id="tb-wave-2" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#58b9ff" stop-opacity=".3"/>
          <stop offset="50%" stop-color="#ffffff" stop-opacity=".68"/>
          <stop offset="100%" stop-color="#d8ff7a" stop-opacity=".35"/>
        </linearGradient>

        <!-- Crisp pixel dot matrix -->
        <pattern id="tb-dots" width="18" height="18" patternUnits="userSpaceOnUse">
          <rect x="0" y="0" width="1.4" height="1.4" fill="#2f69e4" fill-opacity=".11"/>
        </pattern>
      </defs>

      <!-- Base luminous atmosphere -->
      <rect width="1440" height="900" fill="url(#tb-base)"/>
      <rect width="1440" height="900" fill="url(#tb-glow-aqua)"/>
      <rect width="1440" height="900" fill="url(#tb-glow-lime)"/>
      <rect width="1440" height="900" fill="url(#tb-glow-cosmic)"/>

      <!-- Flowing organic water-ripple caustic ribbons -->
      <g class="os-wave os-wave--1">
        <path
          d="M-80 230 C 180 140, 390 310, 680 220 C 960 130, 1180 290, 1520 190 L 1520 265 C 1180 355, 960 205, 680 290 C 390 375, 180 215, -80 300 Z"
          fill="url(#tb-wave-1)"
        />
        <path
          d="M-80 230 C 180 140, 390 310, 680 220 C 960 130, 1180 290, 1520 190"
          fill="none" stroke="#ffffff" stroke-width="2" stroke-opacity=".85"
        />
      </g>

      <g class="os-wave os-wave--2">
        <path
          d="M-100 620 C 210 520, 480 720, 810 610 C 1090 515, 1280 680, 1540 580 L 1540 900 L -100 900 Z"
          fill="url(#tb-wave-2)"
        />
        <path
          d="M-100 620 C 210 520, 480 720, 810 610 C 1090 515, 1280 680, 1540 580"
          fill="none" stroke="#ffffff" stroke-width="2.2" stroke-opacity=".88"
        />
      </g>

      <!-- Water-caustic organic highlight arcs -->
      <g fill="none" stroke="#ffffff" stroke-opacity=".68" stroke-linecap="round">
        <path d="M90 735 Q 240 675, 420 735 T 790 720 T 1180 755 T 1450 700" stroke-width="1.6"/>
        <path d="M-20 805 Q 190 750, 390 805 T 820 795 T 1260 820" stroke-width="1.2" stroke-opacity=".5"/>
        <ellipse cx="260" cy="520" rx="140" ry="36" stroke-width="1.2" stroke-opacity=".42"/>
        <ellipse cx="1140" cy="360" rx="170" ry="44" stroke-width="1.2" stroke-opacity=".42"/>
      </g>

      <!-- Cosmic orbital ring + pixel-crisp 4-point starbursts -->
      <g opacity=".75">
        <ellipse cx="720" cy="450" rx="540" ry="185" transform="rotate(-11 720 450)" fill="none" stroke="#4b82ea" stroke-width="1" stroke-dasharray="4 6" stroke-opacity=".35"/>
      </g>

      <!-- Scattered bright white stars & crisp pixel sparkles (hero reference feel!) -->
      <g class="os-stars" fill="#ffffff">
        <!-- Soft glowing starbursts -->
        <path d="M138 92 L143 108 L159 113 L143 118 L138 134 L133 118 L117 113 L133 108 Z" opacity=".95"/>
        <path d="M842 86 L846 99 L859 103 L846 107 L842 120 L838 107 L825 103 L838 99 Z" opacity=".92"/>
        <path d="M1310 148 L1315 162 L1329 167 L1315 172 L1310 186 L1305 172 L1291 167 L1305 162 Z" opacity=".9"/>
        <path d="M510 740 L514 752 L526 756 L514 760 L510 772 L506 760 L494 756 L506 752 Z" opacity=".88"/>
        <path d="M1040 725 L1044 736 L1055 740 L1044 744 L1040 755 L1036 744 L1025 740 L1036 736 Z" opacity=".9"/>

        <!-- Crisp 1-bit pixel stars -->
        <g shape-rendering="crispEdges">
          <path d="M298 140h2v6h6v2h-6v6h-2v-6h-6v-2h6z"/>
          <path d="M628 110h2v4h4v2h-4v4h-2v-4h-4v-2h4z" fill="#3d78ef" opacity=".45"/>
          <path d="M1118 96h2v6h6v2h-6v6h-2v-6h-6v-2h6z"/>
          <path d="M86 430h2v5h5v2h-5v5h-2v-5h-5v-2h5z"/>
          <path d="M1368 480h2v5h5v2h-5v5h-2v-5h-5v-2h5z"/>
          <path d="M950 560h2v4h4v2h-4v4h-2v-4h-4v-2h4z" fill="#2f69e4" opacity=".4"/>
          <rect x="440" y="162" width="4" height="4" opacity=".85"/>
          <rect x="748" y="128" width="3" height="3" opacity=".85"/>
          <rect x="1220" y="290" width="4" height="4" opacity=".8"/>
          <rect x="210" y="640" width="4" height="4" opacity=".85"/>
          <rect x="1340" y="710" width="4" height="4" opacity=".85"/>
        </g>
      </g>

      <!-- Subtle pixel dot-matrix texture -->
      <rect width="1440" height="900" fill="url(#tb-dots)"/>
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
  background: #dff2ff;
}
.os-wallpaper__svg {
  width: 100%;
  height: 100%;
  display: block;
}
.os-wave--1 { animation: tb-wave-drift 28s ease-in-out infinite; }
.os-wave--2 { animation: tb-wave-drift 36s ease-in-out infinite reverse; }
.os-stars { animation: tb-twinkle 7s ease-in-out infinite; }

@keyframes tb-wave-drift {
  0%, 100% { transform: translateX(0) translateY(0); }
  50% { transform: translateX(18px) translateY(-6px); }
}
@keyframes tb-twinkle {
  0%, 100% { opacity: .88; }
  50% { opacity: 1; }
}
</style>
