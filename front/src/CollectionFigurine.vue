<script>
let figSeq = 0
</script>

<script setup>
defineProps({ id: { type: String, required: true } })
const uid = 'f' + (++figSeq)
const base = import.meta.env.BASE_URL

const artwork = {
  namsan: 'namsan-3d.png',
  hwaseong: 'hwaseong-3d.png',
  'incheon-bridge': 'incheon-bridge-3d.png',
  seorak: 'seoraksan-3d.png',
  dodam: 'dodam-3d.png',
  muryeong: 'muryeong-3d.png',
  village: 'hanok-3d.png',
  suncheon: 'suncheon-3d.png',
  cheomseongdae: 'cheomseongdae-3d.png',
  gwangan: 'gwangan-3d.png',
  hallasan: 'hallasan-3d.png',
}
</script>

<template>
  <img
    v-if="artwork[id]"
    :src="base + 'landmarks/' + artwork[id]"
    alt=""
    class="figurine-img"
    loading="lazy"
    decoding="async"
  >

  <!-- 대전 한빛탑 -->
  <svg v-else-if="id === 'expo'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'base'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#a8d4f8"/>
        <stop offset="65%" stop-color="#3d72e0"/>
        <stop offset="100%" stop-color="#21479c"/>
      </radialGradient>
      <linearGradient :id="uid + 'body'" x1="15%" y1="0%" x2="88%" y2="0%">
        <stop offset="0%" stop-color="#ffffff"/>
        <stop offset="52%" stop-color="#e2ecfb"/>
        <stop offset="100%" stop-color="#8ea3c9"/>
      </linearGradient>
    </defs>
    <ellipse cx="60" cy="98" rx="40" ry="11" fill="#c6d3ea"/>
    <ellipse cx="60" cy="94" rx="40" ry="11" :fill="`url(#${uid}base)`" stroke="#1d2742" stroke-width="1.4"/>
    <path d="M41 93 L51 54 L69 54 L79 93 Q60 99 41 93 Z" :fill="`url(#${uid}body)`" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <ellipse cx="60" cy="54" rx="27" ry="8" fill="none" stroke="#2c5cc6" stroke-width="5.5"/>
    <path d="M51 54 L57 22 L63 22 L69 54 Z" :fill="`url(#${uid}body)`" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M33 54 A27 8 0 0 0 87 54" fill="none" stroke="#6f9be8" stroke-width="6" stroke-linecap="round"/>
    <line x1="60" y1="22" x2="60" y2="11" stroke="#1d2742" stroke-width="2.4" stroke-linecap="round"/>
    <circle cx="60" cy="11" r="4.5" fill="#f4b63f" stroke="#1d2742" stroke-width="1.3"/>
  </svg>

  <!-- 무등산 주상절리대 -->
  <svg v-else-if="id === 'mudeung'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="97" rx="43" ry="12" fill="#c6d3ea"/>
    <ellipse cx="60" cy="93" rx="43" ry="11.5" fill="#e3f3e1" stroke="#1d2742" stroke-width="1.4"/>
    <g stroke="#1d2742" stroke-width="1.3" stroke-linejoin="round">
      <polygon points="34,43 43,39 43,89 34,86" fill="#cadcf6"/>
      <polygon points="43,39 51,43 51,87 43,89" fill="#8ea3c9"/>
      <polygon points="34,43 43,39 51,43 43,47" fill="#eef4fd"/>
      <polygon points="48,22 60,17 60,92 48,89" fill="#cadcf6"/>
      <polygon points="60,17 72,22 72,89 60,92" fill="#6f9be8"/>
      <polygon points="48,22 60,17 72,22 60,27" fill="#ffffff"/>
      <polygon points="69,34 79,30 79,90 69,88" fill="#cadcf6"/>
      <polygon points="79,30 88,35 88,87 79,90" fill="#8ea3c9"/>
      <polygon points="69,34 79,30 88,35 79,39" fill="#eef4fd"/>
      <polygon points="24,62 33,58 33,93 24,90" fill="#a9c6f0"/>
      <polygon points="33,58 41,62 41,92 33,93" fill="#6f9be8"/>
      <polygon points="78,56 87,52 87,93 78,91" fill="#a9c6f0"/>
      <polygon points="87,52 95,56 95,90 87,93" fill="#6f9be8"/>
    </g>
    <circle cx="26" cy="87" r="6" fill="#5aa95f" stroke="#1d2742" stroke-width="1.2"/>
    <circle cx="93" cy="86" r="6.5" fill="#5aa95f" stroke="#1d2742" stroke-width="1.2"/>
  </svg>

  <!-- 대구 83타워 -->
  <svg v-else-if="id === 'tower83'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="98" rx="40" ry="11" fill="#c6d3ea"/>
    <ellipse cx="60" cy="94" rx="40" ry="11" fill="#e3f3e1" stroke="#1d2742" stroke-width="1.4"/>
    <path d="M48 93 L53 45 L67 45 L72 93 Q60 97 48 93 Z" fill="#ffffff" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M42 44 L46 31 L74 31 L78 44 Q60 50 42 44 Z" fill="#8c7ae6" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M45 39 Q60 44 75 39" fill="none" stroke="#ffffff" stroke-width="2.5" stroke-linecap="round"/>
    <path d="M55 31 L59 10 L61 10 L65 31 Z" fill="#eef4fd" stroke="#1d2742" stroke-width="1.3" stroke-linejoin="round"/>
    <circle cx="60" cy="10" r="3.4" fill="#df5f5f" stroke="#1d2742" stroke-width="1.2"/>
    <circle cx="33" cy="81" r="7.5" fill="#fde8e8" stroke="#1d2742" stroke-width="1.2"/>
    <circle cx="87" cy="80" r="8" fill="#fde8e8" stroke="#1d2742" stroke-width="1.2"/>
  </svg>

  <!-- 통영 거북선 -->
  <svg v-else-if="id === 'turtle-ship'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="98" rx="44" ry="12" fill="#c6d3ea"/>
    <ellipse cx="60" cy="93" rx="44" ry="11.5" fill="#cadcf6" stroke="#1d2742" stroke-width="1.4"/>
    <rect x="57" y="19" width="4.5" height="40" rx="1.5" fill="#8a5a00" stroke="#1d2742" stroke-width="1.2"/>
    <path d="M46 23 Q63 27 78 23 Q84 37 77 51 Q61 54 46 49 Q52 36 46 23 Z" fill="#df5f5f" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M31 73 Q36 47 62 47 Q88 47 92 73 Z" fill="#5aa95f" stroke="#1d2742" stroke-width="1.4"/>
    <g fill="#f4b63f" stroke="#1d2742" stroke-width=".8">
      <circle cx="47" cy="57" r="2.1"/><circle cx="58" cy="53" r="2.1"/><circle cx="70" cy="54" r="2.1"/><circle cx="80" cy="59" r="2.1"/>
      <circle cx="43" cy="65" r="2.1"/><circle cx="55" cy="63" r="2.1"/><circle cx="67" cy="63" r="2.1"/><circle cx="78" cy="65" r="2.1"/>
    </g>
    <path d="M26 71 L95 71 L87 89 Q60 93 34 89 Z" fill="#f4b63f" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M27 72 Q17 66 16 57 Q23 52 31 58 Q33 65 27 72 Z" fill="#ffe08a" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <circle cx="22.5" cy="59" r="1.4" fill="#1d2742"/>
  </svg>

  <!-- 울산 간절곶 소망우체통 -->
  <svg v-else-if="id === 'postbox'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <circle cx="82" cy="36" r="14" fill="#fff3d6" stroke="#f4b63f" stroke-width="1.5"/>
    <circle cx="82" cy="36" r="8" fill="#f4b63f"/>
    <ellipse cx="60" cy="98" rx="41" ry="11" fill="#c6d3ea"/>
    <ellipse cx="60" cy="94" rx="41" ry="11" fill="#e3f3e1" stroke="#1d2742" stroke-width="1.4"/>
    <path d="M39 41 L73 41 L73 88 Q56 94 39 88 Z" fill="#df5f5f" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M36 41 A20 18 0 0 1 76 41 Q56 46 36 41 Z" fill="#df5f5f" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <rect x="44" y="49" width="24" height="5" rx="2" fill="#1d2742"/>
    <rect x="49" y="44" width="14" height="8.5" rx="1" fill="#ffffff" stroke="#1d2742" stroke-width="1.1" transform="rotate(-6 56 48)"/>
    <rect x="45" y="64" width="22" height="12" rx="2" fill="#ffffff" stroke="#1d2742" stroke-width="1.2"/>
    <path d="M50 70 L56 67 L62 70 L56 73 Z" fill="#df5f5f"/>
  </svg>

  <!-- 정부세종청사 -->
  <svg v-else-if="id === 'sejong-gov'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="98" rx="44" ry="11.5" fill="#c6d3ea"/>
    <ellipse cx="60" cy="94" rx="44" ry="11" fill="#e3f3e1" stroke="#1d2742" stroke-width="1.4"/>
    <!-- Curved linked terraced complex -->
    <path d="M22 86 L22 60 Q40 50 58 60 L58 86 Z" fill="#ffffff" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M56 88 L56 54 Q76 42 98 54 L98 86 Z" fill="#eef6ff" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <!-- Signature sky-bridge connecting buildings -->
    <path d="M44 65 Q60 58 76 63 L76 70 Q60 65 44 72 Z" fill="#6f9be8" stroke="#1d2742" stroke-width="1.3"/>
    <!-- Rooftop garden ribbon -->
    <path d="M21 59 Q40 48 58 58 Q77 40 99 53" fill="none" stroke="#3db35c" stroke-width="5.5" stroke-linecap="round"/>
    <path d="M23 58 Q40 49 58 57 Q77 41 97 52" fill="none" stroke="#b9f27c" stroke-width="2" stroke-linecap="round"/>
    <!-- Glass facade windows -->
    <g fill="#6f9be8" opacity="0.85">
      <rect x="28" y="67" width="8" height="5" rx="1"/>
      <rect x="28" y="75" width="8" height="5" rx="1"/>
      <rect x="64" y="69" width="10" height="5" rx="1"/>
      <rect x="78" y="67" width="12" height="5" rx="1"/>
      <rect x="64" y="77" width="10" height="5" rx="1"/>
      <rect x="78" y="76" width="12" height="5" rx="1"/>
    </g>
    <!-- Rooftop trees -->
    <circle cx="34" cy="52" r="4.5" fill="#5aa95f" stroke="#1d2742" stroke-width="1.1"/>
    <circle cx="77" cy="45" r="5" fill="#5aa95f" stroke="#1d2742" stroke-width="1.1"/>
  </svg>

  <!-- 세종호수공원 -->
  <svg v-else-if="id === 'sejong-lake'" viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="98" rx="44" ry="12" fill="#c6d3ea"/>
    <ellipse cx="60" cy="93" rx="44" ry="11.5" fill="#9cd3ff" stroke="#1d2742" stroke-width="1.4"/>
    <path d="M24 91 Q60 76 96 91" fill="none" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" opacity=".8"/>
    <path d="M30 82 Q60 40 90 82 Z" fill="#eef6ff" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M38 82 Q60 52 82 82 Z" fill="#6f9be8" stroke="#1d2742" stroke-width="1.3" stroke-linejoin="round"/>
    <path d="M22 86 Q60 68 98 86" fill="none" stroke="#2c5cc6" stroke-width="3" stroke-linecap="round"/>
    <circle cx="30" cy="84" r="6" fill="#5aa95f" stroke="#1d2742" stroke-width="1.2"/>
    <circle cx="91" cy="83" r="6.5" fill="#5aa95f" stroke="#1d2742" stroke-width="1.2"/>
  </svg>

  <!-- 울릉도/독도 등대 -->
  <svg v-else viewBox="0 0 120 120" class="figurine-svg" aria-hidden="true">
    <ellipse cx="60" cy="98" rx="44" ry="12" fill="#c6d3ea"/>
    <ellipse cx="60" cy="93" rx="44" ry="11.5" fill="#cadcf6" stroke="#1d2742" stroke-width="1.4"/>
    <polygon points="64,27 108,16 108,38" fill="#fff3d6" opacity="0.85"/>
    <polygon points="56,27 14,16 14,38" fill="#fff3d6" opacity="0.85"/>
    <path d="M18 92 L29 63 L39 59 L49 91 Z" fill="#8ea3c9" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M44 94 L52 58 L78 58 L95 92 Q70 98 44 94 Z" fill="#8ea3c9" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <path d="M54 60 L57 31 L69 31 L72 60 Q63 63 54 60 Z" fill="#ffffff" stroke="#1d2742" stroke-width="1.4" stroke-linejoin="round"/>
    <rect x="53" y="30" width="20" height="4" rx="1.5" fill="#df5f5f" stroke="#1d2742" stroke-width="1.2"/>
    <rect x="57" y="21" width="12" height="9" rx="1" fill="#f4b63f" stroke="#1d2742" stroke-width="1.3"/>
    <path d="M55 22 A8 7 0 0 1 71 22 Z" fill="#df5f5f" stroke="#1d2742" stroke-width="1.3"/>
    <rect x="61" y="49" width="4.5" height="9" rx="1.5" fill="#21479c"/>
  </svg>
</template>

<style scoped>
.figurine-img,
.figurine-svg {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
}
</style>
