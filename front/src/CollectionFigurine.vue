<script>
let figSeq = 0
</script>

<script setup>
import ClayLandmark from './ClayLandmark.vue'

defineProps({ id: { type: String, required: true } })
const uid = 'f' + (++figSeq)
const base = import.meta.env.BASE_URL
const images = {
  hallasan: 'hallasan',
  namsan: 'namsan',
  gwangan: 'gwangan',
}
const sculpted = new Set(['village', 'cheomseongdae', 'seorak', 'hwaseong', 'incheon-bridge', 'dodam', 'muryeong', 'suncheon'])
</script>

<template>
  <img v-if="images[id]" :class="{ 'landmark-clay-hallasan': id === 'hallasan' }" :src="base + 'landmarks/' + images[id] + '-clay.png'" alt="">
  <ClayLandmark v-else-if="sculpted.has(id)" :id="id"/>

  <!-- 대전 한빛탑: 3D Clay Futuristic Spire & Luminous Cyan Halo -->
  <svg v-else-if="id === 'expo'" viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'base'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#6ef5e8"/>
        <stop offset="65%" stop-color="#22688a"/>
        <stop offset="100%" stop-color="#102c48"/>
      </radialGradient>
      <linearGradient :id="uid + 'body'" x1="15%" y1="0%" x2="88%" y2="0%">
        <stop offset="0%" stop-color="#ffffff"/>
        <stop offset="48%" stop-color="#d8eefc"/>
        <stop offset="100%" stop-color="#7fa4c8"/>
      </linearGradient>
      <linearGradient :id="uid + 'ring'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#b8ffff"/>
        <stop offset="50%" stop-color="#2ee4ff"/>
        <stop offset="100%" stop-color="#1478b8"/>
      </linearGradient>
      <radialGradient :id="uid + 'orb'" cx="35%" cy="30%" r="70%">
        <stop offset="0%" stop-color="#fff9c4"/>
        <stop offset="55%" stop-color="#ffcf54"/>
        <stop offset="100%" stop-color="#d47a18"/>
      </radialGradient>
    </defs>
    <!-- 3D Pedestal -->
    <ellipse cx="60" cy="99" rx="42" ry="13" fill="#091a2e"/>
    <ellipse cx="60" cy="94" rx="42" ry="12.5" :fill="`url(#${uid}base)`" stroke="#98fff5" stroke-opacity="0.55" stroke-width="1.2"/>
    <ellipse cx="60" cy="94" rx="31" ry="8.5" fill="none" stroke="#a6fff8" stroke-opacity="0.5" stroke-width="1.2"/>
    <!-- Lower Conical Tower -->
    <path d="M40 93 L51 54 L69 54 L80 93 Q60 100 40 93 Z" :fill="`url(#${uid}body)`"/>
    <path d="M56 58 L54 91 M64 58 L66 91" stroke="#36d8ff" stroke-width="2" stroke-linecap="round" opacity="0.72"/>
    <!-- Back Ring Arc -->
    <ellipse cx="60" cy="54" rx="28" ry="8.5" fill="none" stroke="#1b82b8" stroke-width="6"/>
    <!-- Upper Spire -->
    <path d="M51 54 L57 22 L63 22 L69 54 Z" :fill="`url(#${uid}body)`"/>
    <!-- Front Luminous Observation Ring Halo -->
    <path d="M32 54 A28 8.5 0 0 0 88 54" fill="none" :stroke="`url(#${uid}ring)`" stroke-width="7.5" stroke-linecap="round"/>
    <path d="M35 54 A25 7 0 0 0 85 54" fill="none" stroke="#e4ffff" stroke-width="2" stroke-linecap="round" opacity="0.9"/>
    <!-- Golden Spire Tip & Glowing Orb -->
    <line x1="60" y1="22" x2="60" y2="11" stroke="#ffd86e" stroke-width="3" stroke-linecap="round"/>
    <circle cx="60" cy="11" r="4.8" :fill="`url(#${uid}orb)`"/>
    <circle cx="58.5" cy="9.5" r="1.5" fill="#ffffff" opacity="0.9"/>
  </svg>

  <!-- 무등산 주상절리대: 3D Hexagonal Basalt Columns & Mossy Ridge -->
  <svg v-else-if="id === 'mudeung'" viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'grass'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#95b7e9"/>
        <stop offset="65%" stop-color="#354f86"/>
        <stop offset="100%" stop-color="#14453d"/>
      </radialGradient>
      <linearGradient :id="uid + 'rockL'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#9cb5cc"/>
        <stop offset="100%" stop-color="#536d85"/>
      </linearGradient>
      <linearGradient :id="uid + 'rockR'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#4e647a"/>
        <stop offset="100%" stop-color="#243447"/>
      </linearGradient>
      <linearGradient :id="uid + 'cap'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#ffe7a8"/>
        <stop offset="100%" stop-color="#9cb5cc"/>
      </linearGradient>
    </defs>
    <!-- 3D Pedestal -->
    <ellipse cx="60" cy="98" rx="45" ry="13.5" fill="#0d2926"/>
    <ellipse cx="60" cy="93" rx="45" ry="13" :fill="`url(#${uid}grass)`"/>
    <!-- Sculpted Basalt Hexagonal Columns (Back to Front) -->
    <!-- Left Tall Pillar -->
    <polygon points="34,42 43,38 43,89 34,86" :fill="`url(#${uid}rockL)`"/>
    <polygon points="43,38 51,42 51,87 43,89" :fill="`url(#${uid}rockR)`"/>
    <polygon points="34,42 43,38 51,42 43,46" :fill="`url(#${uid}cap)`"/>
    <!-- Center Hero Pillar -->
    <polygon points="48,22 60,17 60,92 48,89" :fill="`url(#${uid}rockL)`"/>
    <polygon points="60,17 72,22 72,89 60,92" :fill="`url(#${uid}rockR)`"/>
    <polygon points="48,22 60,17 72,22 60,27" :fill="`url(#${uid}cap)`"/>
    <!-- Right Tall Pillar -->
    <polygon points="69,34 79,30 79,90 69,88" :fill="`url(#${uid}rockL)`"/>
    <polygon points="79,30 88,35 88,87 79,90" :fill="`url(#${uid}rockR)`"/>
    <polygon points="69,34 79,30 88,35 79,39" :fill="`url(#${uid}cap)`"/>
    <!-- Front Short Pillar Left -->
    <polygon points="24,62 33,58 33,93 24,90" :fill="`url(#${uid}rockL)`"/>
    <polygon points="33,58 41,62 41,92 33,93" :fill="`url(#${uid}rockR)`"/>
    <polygon points="24,62 33,58 41,62 33,66" :fill="`url(#${uid}cap)`"/>
    <!-- Front Short Pillar Right -->
    <polygon points="78,56 87,52 87,93 78,91" :fill="`url(#${uid}rockL)`"/>
    <polygon points="87,52 95,56 95,90 87,93" :fill="`url(#${uid}rockR)`"/>
    <polygon points="78,56 87,52 95,56 87,60" :fill="`url(#${uid}cap)`"/>
    <!-- Cute Miniature Clay Pine Trees -->
    <ellipse cx="26" cy="88" rx="7" ry="9" fill="#385ea7"/>
    <ellipse cx="24" cy="85" rx="4" ry="5" fill="#7aa0e4"/>
    <ellipse cx="93" cy="87" rx="7.5" ry="9.5" fill="#2d4c8c"/>
    <ellipse cx="91" cy="84" rx="4" ry="5" fill="#7aa0e4"/>
  </svg>

  <!-- 대구 83타워: 3D Octagonal Tower with Neon Magenta-Mint Pod & Sakura Trees -->
  <svg v-else-if="id === 'tower83'" viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'park'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#92b0e8"/>
        <stop offset="65%" stop-color="#334a7f"/>
        <stop offset="100%" stop-color="#133d3a"/>
      </radialGradient>
      <linearGradient :id="uid + 'shaft'" x1="15%" y1="0%" x2="88%" y2="0%">
        <stop offset="0%" stop-color="#ffffff"/>
        <stop offset="52%" stop-color="#e3defa"/>
        <stop offset="100%" stop-color="#8b82b8"/>
      </linearGradient>
      <linearGradient :id="uid + 'pod'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#ff9ce6"/>
        <stop offset="52%" stop-color="#a864ff"/>
        <stop offset="100%" stop-color="#4e34a8"/>
      </linearGradient>
      <radialGradient :id="uid + 'sakura'" cx="35%" cy="30%" r="65%">
        <stop offset="0%" stop-color="#ffe0f2"/>
        <stop offset="60%" stop-color="#ff8ec8"/>
        <stop offset="100%" stop-color="#d45096"/>
      </radialGradient>
    </defs>
    <!-- 3D Pedestal -->
    <ellipse cx="60" cy="99" rx="42" ry="13" fill="#0d2629"/>
    <ellipse cx="60" cy="94" rx="42" ry="12.5" :fill="`url(#${uid}park)`"/>
    <!-- Octagonal Tapered Shaft -->
    <path d="M47 93 L53 45 L67 45 L73 93 Q60 98 47 93 Z" :fill="`url(#${uid}shaft)`"/>
    <path d="M58 48 L57 92 M62 48 L63 92" stroke="#b98cff" stroke-width="1.6" opacity="0.65"/>
    <!-- Glowing Multi-Tiered Observation Pod -->
    <path d="M41 44 L45 31 L75 31 L79 44 Q60 51 41 44 Z" :fill="`url(#${uid}pod)`"/>
    <ellipse cx="60" cy="31" rx="15" ry="4.5" fill="#ffc6f0"/>
    <!-- Illuminated Window Band -->
    <path d="M44 40 Q60 45 76 40" fill="none" stroke="#98b3f5" stroke-width="3.2" stroke-linecap="round"/>
    <!-- Spire -->
    <path d="M55 31 L59 10 L61 10 L65 31 Z" :fill="`url(#${uid}shaft)`"/>
    <circle cx="60" cy="9" r="3.6" fill="#ff9ee8"/>
    <circle cx="60" cy="9" r="1.6" fill="#ffffff"/>
    <!-- Cute Sakura Cherry Blossom Clay Trees -->
    <rect x="31" y="83" width="3.5" height="9" rx="1.5" fill="#6b483d"/>
    <circle cx="33" cy="79" r="8.5" :fill="`url(#${uid}sakura)`"/>
    <circle cx="28" cy="82" r="5.5" :fill="`url(#${uid}sakura)`"/>
    <rect x="85" y="82" width="3.5" height="10" rx="1.5" fill="#6b483d"/>
    <circle cx="87" cy="77" r="9" :fill="`url(#${uid}sakura)`"/>
    <circle cx="92" cy="81" r="5.5" :fill="`url(#${uid}sakura)`"/>
  </svg>

  <!-- 통영 거북선: 3D Joseon Turtle Ship with Golden Dragon Prow & Crimson Sail -->
  <svg v-else-if="id === 'turtle-ship'" viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'sea'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#6ef2ff"/>
        <stop offset="65%" stop-color="#1982b8"/>
        <stop offset="100%" stop-color="#0b3863"/>
      </radialGradient>
      <linearGradient :id="uid + 'hull'" x1="0%" y1="0%" x2="0%" y2="100%">
        <stop offset="0%" stop-color="#d4894a"/>
        <stop offset="100%" stop-color="#6e3a18"/>
      </linearGradient>
      <linearGradient :id="uid + 'shell'" x1="15%" y1="0%" x2="85%" y2="100%">
        <stop offset="0%" stop-color="#849ccc"/>
        <stop offset="55%" stop-color="#34446d"/>
        <stop offset="100%" stop-color="#143a3d"/>
      </linearGradient>
      <linearGradient :id="uid + 'sail'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#ff786e"/>
        <stop offset="100%" stop-color="#b5222c"/>
      </linearGradient>
      <linearGradient :id="uid + 'gold'" x1="0%" y1="0%" x2="100%" y2="100%">
        <stop offset="0%" stop-color="#fff2a6"/>
        <stop offset="55%" stop-color="#f5b83d"/>
        <stop offset="100%" stop-color="#a86414"/>
      </linearGradient>
    </defs>
    <!-- 3D Ocean Wave Pedestal -->
    <ellipse cx="60" cy="98" rx="46" ry="13.5" fill="#072545"/>
    <ellipse cx="60" cy="93" rx="46" ry="13" :fill="`url(#${uid}sea)`"/>
    <path d="M24 94 Q38 89 52 94 T84 93 T98 92" fill="none" stroke="#ccfaff" stroke-width="2" stroke-linecap="round" opacity="0.72"/>
    <!-- Mast & Billowing Crimson Sail -->
    <rect x="57" y="18" width="4.5" height="44" rx="2" fill="#824620"/>
    <path d="M46 22 Q63 26 78 22 Q85 37 77 52 Q61 55 46 50 Q52 36 46 22 Z" :fill="`url(#${uid}sail)`" stroke="#ffd878" stroke-width="1.6"/>
    <path d="M51 31 Q64 34 78 31 M50 41 Q64 44 77 41" stroke="#ffd878" stroke-width="1.2" opacity="0.75"/>
    <!-- Armored Spiked Turtle Shell Dome -->
    <path d="M31 73 Q36 46 62 46 Q89 46 93 73 Z" :fill="`url(#${uid}shell)`" stroke="#a6bcea" stroke-opacity="0.45" stroke-width="1.3"/>
    <!-- Golden Spikes on Shell -->
    <g fill="#ffe184">
      <circle cx="47" cy="56" r="2.2"/><circle cx="58" cy="52" r="2.3"/><circle cx="70" cy="53" r="2.2"/><circle cx="80" cy="58" r="2.1"/>
      <circle cx="42" cy="64" r="2.1"/><circle cx="54" cy="62" r="2.2"/><circle cx="66" cy="62" r="2.2"/><circle cx="78" cy="64" r="2.1"/>
    </g>
    <!-- Wooden Hull -->
    <path d="M25 71 L96 71 L87 89 Q60 94 34 89 Z" :fill="`url(#${uid}hull)`" stroke="#f5b878" stroke-opacity="0.45" stroke-width="1.2"/>
    <!-- Oars -->
    <g stroke="#e8a768" stroke-width="2.4" stroke-linecap="round">
      <line x1="42" y1="81" x2="36" y2="93"/><line x1="53" y1="82" x2="48" y2="94"/>
      <line x1="65" y1="82" x2="61" y2="94"/><line x1="77" y1="81" x2="74" y2="93"/>
    </g>
    <!-- Iconic Golden Dragon Head Prow -->
    <path d="M27 72 Q17 66 15 57 Q22 52 31 58 Q33 65 27 72 Z" :fill="`url(#${uid}gold)`"/>
    <circle cx="22" cy="58.5" r="1.6" fill="#2b1206"/>
    <path d="M15 61 Q9 62 11 56" fill="none" stroke="#ff7a45" stroke-width="2.4" stroke-linecap="round"/>
  </svg>

  <!-- 울산 간절곶 소망우체통: 3D Giant Glossy Crimson Postbox & Sunrise Halo -->
  <svg v-else-if="id === 'postbox'" viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'sun'" cx="50%" cy="50%" r="55%">
        <stop offset="0%" stop-color="#fff4b8"/>
        <stop offset="55%" stop-color="#ffaa4c"/>
        <stop offset="100%" stop-color="#ff6b4a" stop-opacity="0"/>
      </radialGradient>
      <radialGradient :id="uid + 'cliff'" cx="45%" cy="35%" r="60%">
        <stop offset="0%" stop-color="#94b4e7"/>
        <stop offset="62%" stop-color="#354f86"/>
        <stop offset="100%" stop-color="#144440"/>
      </radialGradient>
      <linearGradient :id="uid + 'red'" x1="15%" y1="0%" x2="90%" y2="0%">
        <stop offset="0%" stop-color="#ff7a70"/>
        <stop offset="38%" stop-color="#e8353c"/>
        <stop offset="100%" stop-color="#8c141d"/>
      </linearGradient>
    </defs>
    <!-- Rising Golden Sunrise Halo -->
    <circle cx="80" cy="40" r="24" :fill="`url(#${uid}sun)`"/>
    <circle cx="80" cy="40" r="11" fill="#ffe68c"/>
    <!-- 3D Coastal Grass Pedestal -->
    <ellipse cx="60" cy="99" rx="43" ry="13" fill="#0d2930"/>
    <ellipse cx="60" cy="94" rx="43" ry="12.5" :fill="`url(#${uid}cliff)`"/>
    <!-- Small Ocean Splash Rim on Right -->
    <path d="M74 102 Q90 99 101 93" fill="none" stroke="#76f0ff" stroke-width="3" stroke-linecap="round"/>
    <!-- Postbox Shadow -->
    <ellipse cx="56" cy="93" rx="19" ry="6" fill="#0e1524" opacity="0.6"/>
    <!-- Cylindrical Glossy Red Body -->
    <path d="M38 40 L74 40 L74 88 Q56 95 38 88 Z" :fill="`url(#${uid}red)`"/>
    <!-- Specular Gloss Gleam -->
    <rect x="43" y="42" width="5" height="42" rx="2.5" fill="#ffffff" opacity="0.28"/>
    <!-- Round Red Dome Cap -->
    <path d="M35 41 A21 19 0 0 1 77 41 Q56 47 35 41 Z" :fill="`url(#${uid}red)`"/>
    <ellipse cx="48" cy="30" rx="6" ry="3.2" fill="#ffc4be" opacity="0.55" transform="rotate(-24 48 30)"/>
    <!-- Silver/White Mail Slot + Cute Peeking Wish Letter -->
    <rect x="44" y="49" width="24" height="5.5" rx="2.5" fill="#2a0a0e" stroke="#ffbfb8" stroke-width="1.2"/>
    <rect x="49" y="44" width="14" height="9" rx="1.5" fill="#fffdf5" stroke="#d8c8a8" stroke-width="1" transform="rotate(-6 56 48)"/>
    <path d="M49 45 L56 50 L63 44" fill="none" stroke="#e8584a" stroke-width="1.1"/>
    <!-- Golden Decorative Emblem -->
    <rect x="44" y="64" width="24" height="12" rx="3" fill="#fff5e6" opacity="0.92"/>
    <path d="M49 70 L56 67 L63 70 L56 73 Z" fill="#e8353c"/>
  </svg>

  <!-- 울릉도/독도 등대: 3D Twin Volcanic Islets & Crisp White Beacon Lighthouse -->
  <svg v-else viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient :id="uid + 'ocean'" cx="48%" cy="40%" r="60%">
        <stop offset="0%" stop-color="#5eeeff"/>
        <stop offset="62%" stop-color="#196fa8"/>
        <stop offset="100%" stop-color="#09294d"/>
      </radialGradient>
      <linearGradient :id="uid + 'rock'" x1="15%" y1="0%" x2="85%" y2="100%">
        <stop offset="0%" stop-color="#6b8096"/>
        <stop offset="60%" stop-color="#3a4c61"/>
        <stop offset="100%" stop-color="#1d2938"/>
      </linearGradient>
      <linearGradient :id="uid + 'lh'" x1="10%" y1="0%" x2="90%" y2="0%">
        <stop offset="0%" stop-color="#ffffff"/>
        <stop offset="55%" stop-color="#e3f0f8"/>
        <stop offset="100%" stop-color="#96b2c9"/>
      </linearGradient>
      <linearGradient :id="uid + 'beam'" x1="0%" y1="50%" x2="100%" y2="50%">
        <stop offset="0%" stop-color="#ffe98a" stop-opacity="0.78"/>
        <stop offset="100%" stop-color="#ffe98a" stop-opacity="0"/>
      </linearGradient>
    </defs>
    <!-- 3D Deep Ocean Pedestal -->
    <ellipse cx="60" cy="99" rx="46" ry="13.5" fill="#061d38"/>
    <ellipse cx="60" cy="94" rx="46" ry="13" :fill="`url(#${uid}ocean)`"/>
    <ellipse cx="60" cy="94" rx="34" ry="9" fill="none" stroke="#b8f8ff" stroke-opacity="0.45" stroke-width="1.3"/>
    <!-- Warm Golden Beacon Light Beams -->
    <polygon points="62,27 110,14 110,40" :fill="`url(#${uid}beam)`"/>
    <polygon points="56,27 12,16 12,38" :fill="`url(#${uid}beam)`" transform="rotate(180 34 27)"/>
    <!-- Seodo (Left Twin Volcanic Islet) -->
    <path d="M18 93 L29 62 L39 58 L49 92 Z" :fill="`url(#${uid}rock)`"/>
    <path d="M27 65 Q34 58 41 64 L39 70 Q32 67 27 70 Z" fill="#597cbc"/>
    <!-- Dongdo (Right Main Volcanic Islet) -->
    <path d="M44 95 L52 57 L78 57 L96 93 Q70 99 44 95 Z" :fill="`url(#${uid}rock)`"/>
    <path d="M51 60 Q65 53 79 60 L77 67 Q64 63 51 67 Z" fill="#5e84ca"/>
    <!-- Crisp White Octagonal Dokdo Lighthouse -->
    <path d="M54 60 L57 31 L69 31 L72 60 Q63 63 54 60 Z" :fill="`url(#${uid}lh)`"/>
    <rect x="53" y="30" width="20" height="4" rx="2" fill="#e63e45"/>
    <!-- Glowing Golden Lantern Chamber -->
    <rect x="57" y="21" width="12" height="9" rx="1.5" fill="#fff29e" stroke="#ffbc42" stroke-width="1.3"/>
    <!-- Red Dome Cap -->
    <path d="M55 22 A8 7 0 0 1 71 22 Z" fill="#e63e45"/>
    <circle cx="63" cy="14" r="2.2" fill="#ffe68c"/>
    <!-- Door & Window -->
    <rect x="61" y="49" width="4.5" height="9" rx="2" fill="#23435e"/>
    <circle cx="63.2" cy="40" r="2.1" fill="#46c8ff"/>
  </svg>
</template>
