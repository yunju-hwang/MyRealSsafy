<script setup>
defineProps({ kind: { type: String, required: true }, badge: Boolean })
</script>

<template>
  <svg class="orbital-object" :viewBox="badge ? '43 24 134 113' : kind === 'crew' ? '15 0 199 153' : '0 0 220 160'" aria-hidden="true" focusable="false">
    <defs v-if="badge">
      <linearGradient id="clay-badge-ivory" x2=".8" y2="1"><stop stop-color="#fffdf6"/><stop offset="1" stop-color="#8d9fba"/></linearGradient>
      <radialGradient id="clay-badge-glass"><stop stop-color="#96f5ff"/><stop offset="1" stop-color="#3479a8"/></radialGradient>
    </defs>

    <!-- ====================================================================
         1. ROCKET — High-Detail 3D Spaceship + Billowing Cloud Exhaust Puffs
         ==================================================================== -->
    <g v-if="kind === 'rocket'" transform="translate(116 74) rotate(-44)" stroke-linejoin="round">
      <defs>
        <radialGradient id="rocket-puff-warm" cx="42%" cy="38%" r="65%">
          <stop offset="0%" stop-color="#fffdf2"/>
          <stop offset="44%" stop-color="#ffe0ad"/>
          <stop offset="78%" stop-color="#f0a8cc" stop-opacity="0.72"/>
          <stop offset="100%" stop-color="#9c7ae0" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="rocket-puff-soft" cx="40%" cy="36%" r="68%">
          <stop offset="0%" stop-color="#ffffff"/>
          <stop offset="52%" stop-color="#e8e4ff" stop-opacity="0.86"/>
          <stop offset="100%" stop-color="#a2b8f5" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="rocket-flame-outer" x1="100%" y1="50%" x2="0%" y2="50%">
          <stop offset="0%" stop-color="#fff6bd"/>
          <stop offset="45%" stop-color="#ff9d4d"/>
          <stop offset="100%" stop-color="#ff4d6d" stop-opacity="0.15"/>
        </linearGradient>
        <linearGradient id="rocket-nozzle" x1="0%" y1="0%" x2="0%" y2="100%">
          <stop offset="0%" stop-color="#d2dce8"/>
          <stop offset="50%" stop-color="#6c7c96"/>
          <stop offset="100%" stop-color="#2e3b54"/>
        </linearGradient>
        <linearGradient id="rocket-ceramic" x2="0" y2="1">
          <stop stop-color="#fff3dc"/><stop offset=".25" stop-color="#fffdf4"/>
          <stop offset=".48" stop-color="#e8e4e5"/><stop offset=".8" stop-color="#9baed1"/>
          <stop offset="1" stop-color="#596b99"/>
        </linearGradient>
        <radialGradient id="rocket-belly" cx="39%" cy="18%" r="90%">
          <stop stop-color="#fff9e5"/><stop offset=".44" stop-color="#f5eadb"/>
          <stop offset=".73" stop-color="#9baad0"/><stop offset="1" stop-color="#53638c"/>
        </radialGradient>
        <radialGradient id="rocket-enamel" cx="37%" cy="18%" r="83%">
          <stop stop-color="#ffd0a1"/><stop offset=".32" stop-color="#f99077"/>
          <stop offset=".69" stop-color="#c84d61"/><stop offset="1" stop-color="#742e56"/>
        </radialGradient>
      </defs>

      <!-- Billowing Cloud-Like Rocket Smoke Puffs (뭉게뭉게 생기고 사라지는 구름 연기) -->
      <g class="rocket-exhaust-clouds">
        <circle class="rocket-puff rocket-puff-1" cx="-58" cy="0" r="14" fill="url(#rocket-puff-warm)"/>
        <circle class="rocket-puff rocket-puff-2" cx="-56" cy="-5" r="15" fill="url(#rocket-puff-soft)"/>
        <circle class="rocket-puff rocket-puff-3" cx="-56" cy="5" r="14" fill="url(#rocket-puff-warm)"/>
        <circle class="rocket-puff rocket-puff-4" cx="-59" cy="-2" r="16" fill="url(#rocket-puff-soft)"/>
        <circle class="rocket-puff rocket-puff-5" cx="-57" cy="3" r="13" fill="url(#rocket-puff-warm)"/>
        <circle class="rocket-puff rocket-puff-6" cx="-58" cy="-4" r="15" fill="url(#rocket-puff-soft)"/>
        <circle class="rocket-puff rocket-puff-7" cx="-58" cy="2" r="14" fill="url(#rocket-puff-warm)"/>
      </g>

      <!-- Glowing Plasma Thruster Core & Ember Sparks -->
      <g class="orbital-flame">
        <path d="M-47-12 Q-76-18 -102 0 Q-76 18 -47 12 Z" fill="url(#rocket-flame-outer)"/>
        <path d="M-48-7 Q-72-10 -89 0 Q-72 10 -48 7 Z" fill="#fff6be"/>
        <path d="M-49-4 Q-64-5 -75 0 Q-64 5 -49 4 Z" fill="#ffffff"/>
      </g>
      <g class="rocket-sparks">
        <circle class="rocket-spark spark-1" cx="-56" cy="-5" r="2.1" fill="#fff5b8"/>
        <circle class="rocket-spark spark-2" cx="-58" cy="4" r="1.8" fill="#ffbe78"/>
        <circle class="rocket-spark spark-3" cx="-55" cy="0" r="2.2" fill="#9ef7ff"/>
        <circle class="rocket-spark spark-4" cx="-57" cy="-3" r="1.6" fill="#ffd4f0"/>
      </g>

      <!-- Swept Aerodynamic Side Fins with Highlights -->
      <path d="M-49-11 q13-31 48-27 3 3-2 8 l-24 21 z" fill="url(#clay-red)" stroke="#a3394c" stroke-width="1"/>
      <path d="M-41-17 q11-16 32-17" fill="none" stroke="#ffd2c4" stroke-width="2" stroke-linecap="round" opacity="0.65"/>
      <path d="M-49 11 q13 31 48 27 3-3-2-8 L-27 8 z" fill="url(#clay-red)" stroke="#a3394c" stroke-width="1"/>
      <path d="M-41 17 q11 16 32 17" fill="none" stroke="#ff9488" stroke-width="1.6" stroke-linecap="round" opacity="0.45"/>

      <!-- Flared Metallic Nozzle Bell -->
      <path d="M-61-12 L-46-15 L-46 15 L-61 12 Q-64 0 -61-12 Z" fill="url(#rocket-nozzle)" stroke="#92a4be" stroke-width="1"/>
      <path d="M-56-13 v26 M-51-14 v28" stroke="#c8d8ee" stroke-opacity="0.42" stroke-width="1"/>
      <ellipse cx="-60" cy="0" rx="2.5" ry="10.5" fill="#ffd98a" opacity="0.85"/>

      <!-- Sculpted 3D Ceramic Hull -->
      <path d="M-48-19 Q2-40 62-15 86 0 62 15 2 40-48 19 Q-55 0-48-19 Z" fill="url(#rocket-ceramic)" stroke="#8e9fba" stroke-width="0.9"/>
      <path d="M-48 2Q-4 13 49 7L46 20Q-6 34-48 19Q-51 13-48 2Z" fill="url(#rocket-belly)" opacity=".76"/>
      <path d="M-46 13Q-2 27 43 15M-47 16q13 5 29 6" fill="none" stroke="#c5dbff" stroke-width="2" stroke-linecap="round" opacity=".77"/>
      <!-- Crimson Nose Cone & Gold Collar -->
      <path d="M46-21 Q64-17 77-5 83 0 77 5 64 17 46 21 Q51 0 46-21 Z" fill="url(#rocket-enamel)"/>
      <path d="M52-15 Q66-10 74-2" fill="none" stroke="#ffd6c8" stroke-width="2.4" stroke-linecap="round" opacity="0.62"/>
      <path d="M46-21 Q50 0 46 21" fill="none" stroke="url(#clay-gold)" stroke-width="4.5" stroke-linecap="round"/>

      <!-- Nose Antenna Spire & Glowing Beacon Pearl -->
      <line x1="80" y1="0" x2="91" y2="0" stroke="#e8eff8" stroke-width="2.2" stroke-linecap="round"/>
      <circle cx="92" cy="0" r="3" fill="#8efaff"/>
      <circle cx="91.2" cy="-0.8" r="1" fill="#ffffff"/>

      <!-- Upper Hull Specular Sheen & Panel Seams -->
      <path d="M-42-14 Q-12-24 22-21" stroke="#ffffff" stroke-width="3" fill="none" stroke-linecap="round" opacity="0.78"/>
      <path d="M-12-24 q6 24 0 48 M-34-21 q5 21 0 42" fill="none" stroke="#8595b0" stroke-width="1" opacity="0.46"/>

      <!-- Double-Beveled Brass Porthole Window + Star Reflection -->
      <ellipse cx="18" cy="2.2" rx="19" ry="17.5" fill="#485275" opacity=".32"/>
      <circle cx="17" cy="0" r="17" fill="url(#clay-gold)" stroke="#9e6742" stroke-width="1.2"/>
      <circle cx="17" cy="0" r="12.8" fill="url(#clay-glass)"/>
      <path d="M7 4a11 11 0 0 0 17 5" fill="none" stroke="#a0e9ee" stroke-width="1.6" opacity=".65"/>
      <ellipse cx="13.5" cy="-5.5" rx="5.5" ry="2.6" fill="#ffffff" opacity="0.74" transform="rotate(-18 13.5 -5.5)"/>
      <circle cx="22" cy="4.5" r="1.8" fill="#c8fbff" opacity="0.8"/>
      <!-- Porthole Micro-Bolts -->
      <g fill="#7c4e30">
        <circle cx="17" cy="-14.8" r="1.1"/><circle cx="17" cy="14.8" r="1.1"/>
        <circle cx="2.2" cy="0" r="1.1"/><circle cx="31.8" cy="0" r="1.1"/>
      </g>

      <!-- Sculpted Center Ventral Fin & Hull Rivets -->
      <ellipse cx="-24" cy="14" rx="23" ry="6.5" fill="url(#clay-red)" stroke="#a3394c" stroke-width="0.9" transform="rotate(-11 -24 14)"/>
      <path d="M-40 15 Q-24 10 -8 12" fill="none" stroke="#ffbfb2" stroke-width="1.4" opacity="0.6"/>
      <g fill="#95a4bd">
        <circle cx="-39" cy="-12" r="1.4"/><circle cx="-18" cy="-20" r="1.4"/>
        <circle cx="37" cy="-17" r="1.4"/><circle cx="-18" cy="19" r="1.4"/>
      </g>
    </g>

    <!-- ====================================================================
         2. EARTH — Splendid Rotating Jewel Planet, Aurora & Fast Dual Satellites
         ==================================================================== -->
    <g v-else-if="kind === 'earth'">
      <defs>
        <radialGradient id="orbital-ocean" cx="34%" cy="24%" r="78%">
          <stop offset="0%" stop-color="#84ecff"/>
          <stop offset="32%" stop-color="#35a6f5"/>
          <stop offset="68%" stop-color="#1b58b8"/>
          <stop offset="100%" stop-color="#0b184d"/>
        </radialGradient>
        <radialGradient id="orbital-earth-halo">
          <stop offset="68%" stop-color="#5cf2ff" stop-opacity="0"/>
          <stop offset="84%" stop-color="#62e8ff" stop-opacity="0.34"/>
          <stop offset="94%" stop-color="#9e8cff" stop-opacity="0.22"/>
          <stop offset="100%" stop-color="#9e8cff" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="orbital-earth-shade" cx="30%" cy="18%" r="82%">
          <stop offset="44%" stop-color="#0d174a" stop-opacity="0"/>
          <stop offset="76%" stop-color="#0b1345" stop-opacity="0.46"/>
          <stop offset="100%" stop-color="#060928" stop-opacity="0.86"/>
        </radialGradient>
        <linearGradient id="earth-land-grad" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#aef598"/>
          <stop offset="45%" stop-color="#58cf8b"/>
          <stop offset="100%" stop-color="#228a72"/>
        </linearGradient>
        <linearGradient id="earth-aurora" x1="0%" y1="0%" x2="100%" y2="0%">
          <stop offset="0%" stop-color="#5cffd4" stop-opacity="0"/>
          <stop offset="28%" stop-color="#5cffd4" stop-opacity="0.82"/>
          <stop offset="62%" stop-color="#7cd4ff" stop-opacity="0.72"/>
          <stop offset="100%" stop-color="#d48cff" stop-opacity="0"/>
        </linearGradient>
        <clipPath id="orbital-globe"><circle cx="110" cy="80" r="70"/></clipPath>

        <!-- Detailed Multi-Layered Continents for Seamless 280px Loop -->
        <g id="orbital-continents-rich">
          <!-- Main Continents -->
          <path
            d="m16 36 28-14 25 5 9 13 21-4 17 13-10 14-31-2-15 12-4 21-22-11-12-19-16-6zm57 44 20-8 21 13 8 22-15 22-13 9-7-21-16-14zm70-30 14-16 32-5 16 12 19-8 34 15-17 16-28-3-8 14-24 6-6-12-23-2zm31 26 24 6 6 16-14 24-12-5-11-25zm52 34 20-7 22 12-13 13-25-4z"
            fill="url(#earth-land-grad)"
            stroke="#7ef0b4"
            stroke-opacity="0.65"
            stroke-width="1.4"
          />
          <!-- Warm Desert / Sunlit Highland Topography -->
          <path
            d="m36 33 17 3 9 9-12 7-18-5zm130 13 24-4 15 10-16 9-22-5zm14 44 12 4 3 12-11 8-8-14z"
            fill="#f2d68a"
            opacity="0.68"
          />
          <!-- Twinkling City Light Clusters -->
          <g fill="#fff0a6" opacity="0.88">
            <circle cx="52" cy="46" r="1.4"/><circle cx="58" cy="50" r="1.1"/><circle cx="88" cy="92" r="1.3"/>
            <circle cx="172" cy="46" r="1.5"/><circle cx="180" cy="52" r="1.2"/><circle cx="195" cy="58" r="1.3"/>
            <circle cx="190" cy="96" r="1.3"/><circle cx="242" cy="116" r="1.2"/>
          </g>
        </g>

        <!-- Fluffy Swirling Planetary Cloud Bands (280px Seamless Loop) -->
        <g id="orbital-clouds-rich" fill="#f0fcff">
          <path d="M18 44 Q52 30 88 43 T156 41 M62 104 Q92 94 114 106 T174 102 M162 72 Q192 62 222 69 M34 124 Q62 135 94 132" stroke="#eefcff" stroke-width="4.2" stroke-linecap="round" opacity="0.54" fill="none"/>
          <path d="M44 57 q7-12 16-6 8-9 16-2 6 1 11 7 -15 9 -43 1 Z" opacity="0.72"/>
          <path d="M132 108 q7-9 14-4 9-9 18 1 9-1 14 5 -19 7 -46-2 Z" opacity="0.66"/>
          <path d="M204 54 q6-8 14-4 7-7 14 1 6 0 10 4 -15 6 -38-1 Z" opacity="0.62"/>
        </g>
      </defs>

      <!-- Radiant Multi-Color Atmospheric Glow Halo -->
      <circle cx="110" cy="80" r="84" fill="url(#orbital-earth-halo)" class="orbital-atmosphere"/>
      <!-- Subtle Inclined Satellite Orbit Rings Behind/Around Earth -->
      <ellipse cx="110" cy="80" rx="86" ry="30" transform="rotate(-22 110 80)" fill="none" stroke="#8cf4ff" stroke-opacity="0.34" stroke-width="1.1" stroke-dasharray="4 6"/>
      <ellipse cx="110" cy="80" rx="82" ry="26" transform="rotate(28 110 80)" fill="none" stroke="#ffd8a6" stroke-opacity="0.28" stroke-width="1" stroke-dasharray="3 7"/>

      <!-- Crisp Luminous Atmospheric Edge Ring -->
      <circle cx="110" cy="80" r="72" fill="none" stroke="#8cf0ff" stroke-opacity="0.82" stroke-width="2.6"/>
      <circle cx="110" cy="80" r="70" fill="url(#orbital-ocean)"/>

      <!-- Rotating Globe Interior (Clipped to Sphere) -->
      <g clip-path="url(#orbital-globe)">
        <!-- Rotating Multi-Tone Continents -->
        <g class="orbital-continents">
          <use href="#orbital-continents-rich" x="-280"/>
          <use href="#orbital-continents-rich"/>
          <use href="#orbital-continents-rich" x="280"/>
        </g>

        <!-- Polar Ice Caps -->
        <ellipse cx="110" cy="14" rx="44" ry="10" fill="#e8fbff" opacity="0.78"/>
        <ellipse cx="110" cy="147" rx="40" ry="8" fill="#d8f4ff" opacity="0.62"/>

        <!-- Independent Faster Swirling Cloud Parallax Layer -->
        <g class="orbital-clouds">
          <use href="#orbital-clouds-rich" x="-280"/>
          <use href="#orbital-clouds-rich"/>
          <use href="#orbital-clouds-rich" x="280"/>
        </g>

        <!-- Shimmering Northern Aurora Borealis Ribbon -->
        <path class="earth-aurora-ribbon" d="M62 28 Q94 14 126 24 T162 22" fill="none" stroke="url(#earth-aurora)" stroke-width="5.5" stroke-linecap="round"/>

        <!-- Spherical Twilight Shading -->
        <circle cx="110" cy="80" r="70" fill="url(#orbital-earth-shade)"/>
      </g>

      <!-- Glass-Jewel Specular Rim Highlight -->
      <path d="M46 70 a68 68 0 0 1 96-52" stroke="#e2f8ff" stroke-width="2.4" stroke-linecap="round" opacity="0.76" fill="none"/>

      <!-- Primary Fast Orbiting Solar Satellite (9s) -->
      <g class="orbital-satellite-orbit">
        <g transform="translate(184 36) rotate(32)">
          <!-- Left & Right Gridded Solar Wings -->
          <rect x="-21" y="-5" width="14" height="10" rx="2" fill="#2c63b5" stroke="#b8e2ff" stroke-width="1"/>
          <path d="M-16-5 v10 M-11-5 v10 M-21 0 h14" stroke="#8cc8ff" stroke-width="0.7" opacity="0.8"/>
          <rect x="7" y="-5" width="14" height="10" rx="2" fill="#2c63b5" stroke="#b8e2ff" stroke-width="1"/>
          <path d="M12-5 v10 M17-5 v10 M7 0 h14" stroke="#8cc8ff" stroke-width="0.7" opacity="0.8"/>
          <!-- Golden Hexagonal Core + Dish + Blinking Telemetry Beacon -->
          <rect x="-6.5" y="-6.5" width="13" height="13" rx="4" fill="url(#clay-gold)" stroke="#fff0b8" stroke-width="0.9"/>
          <line x1="0" y1="-6.5" x2="0" y2="-11.5" stroke="#e4f6ff" stroke-width="1.3"/>
          <circle cx="0" cy="-12" r="2.2" fill="#6effda" class="orbital-star"/>
        </g>
      </g>

      <!-- Secondary Fast Counter-Orbiting Pearl Probe (6.4s) -->
      <g class="orbital-satellite-orbit-2">
        <g transform="translate(36 116)">
          <path d="M0 0 Q-14 -8 -22 -14" fill="none" stroke="#86f5ff" stroke-width="2.2" stroke-linecap="round" opacity="0.68"/>
          <circle r="4.6" fill="#fff6d4" stroke="#76ecff" stroke-width="1.3"/>
          <circle cx="-1.2" cy="-1.2" r="1.5" fill="#ffffff"/>
        </g>
      </g>
    </g>

    <!-- ====================================================================
         3. CREW — High-Detail Astronaut & Bubble-Helmet Space Cat Companion
         ==================================================================== -->
    <g v-else-if="kind === 'crew'" stroke="#687396" stroke-width="1.4" stroke-linejoin="round">
      <defs>
        <linearGradient id="suit-pack" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#e3ebf6"/>
          <stop offset="100%" stop-color="#7c8da8"/>
        </linearGradient>
        <linearGradient id="suit-stripe-blue" x1="0%" y1="0%" x2="100%" y2="0%">
          <stop offset="0%" stop-color="#6ad4ff"/>
          <stop offset="100%" stop-color="#3578c4"/>
        </linearGradient>
        <radialGradient id="cat-bubble" cx="30%" cy="26%" r="72%">
          <stop offset="0%" stop-color="#ffffff" stop-opacity="0.52"/>
          <stop offset="55%" stop-color="#9cf2ff" stop-opacity="0.14"/>
          <stop offset="100%" stop-color="#60b8e8" stop-opacity="0.34"/>
        </radialGradient>
        <radialGradient id="crew-porcelain" cx="31%" cy="22%" r="80%">
          <stop stop-color="#fffef4"/><stop offset=".45" stop-color="#ebe6e8"/>
          <stop offset=".77" stop-color="#b3bad9"/><stop offset="1" stop-color="#69799f"/>
        </radialGradient>
        <radialGradient id="cat-porcelain" cx="33%" cy="28%" r="77%">
          <stop stop-color="#fffdf2"/><stop offset=".48" stop-color="#f5e5da"/>
          <stop offset=".79" stop-color="#c9b6d0"/><stop offset="1" stop-color="#8a83ad"/>
        </radialGradient>
        <radialGradient id="sculpted-glove" cx="27%" cy="19%" r="83%">
          <stop stop-color="#fff9ec"/><stop offset=".32" stop-color="#f3e4db"/>
          <stop offset=".65" stop-color="#bdbbd4"/><stop offset=".87" stop-color="#929dc0"/><stop offset="1" stop-color="#66769c"/>
        </radialGradient>
        <linearGradient id="crew-visor" x2=".9" y2="1">
          <stop stop-color="#b5ecff" stop-opacity=".55"/><stop offset=".34" stop-color="#c8eeff" stop-opacity="0"/>
          <stop offset=".68" stop-color="#a6caff" stop-opacity="0"/><stop offset="1" stop-color="#8ea8db" stop-opacity=".33"/>
        </linearGradient>
      </defs>

      <!-- Ground Soft Cast Shadow -->
      <ellipse cx="107" cy="143" rx="95" ry="12" fill="#0d222a" stroke="none" opacity="0.62"/>

      <!-- HIGH-DETAIL ASTRONAUT (ADORABLY HUDDLED HUGGING KNEES) -->
      <g class="orbital-astronaut">
        <!-- PLSS Life-Support Backpack + Comms Antenna -->
        <rect x="34" y="78" width="80" height="46" rx="15" fill="url(#suit-pack)"/>
        <line x1="42" y1="78" x2="38" y2="55" stroke="#b6c8e0" stroke-width="2.2" stroke-linecap="round"/>
        <circle cx="38" cy="53" r="2.8" fill="#6effd4" stroke="none" class="orbital-star"/>

        <!-- Compact Seated Torso Suit -->
        <path d="M48 84 q-16 10-15 36 1 21 20 22 h42 q19-1 20-22 1-26-15-36 Z" fill="url(#crew-porcelain)"/>
        <path d="M39 125q9 14 26 14m18 0q21-1 28-13" fill="none" stroke="#7585b0" opacity=".52" stroke-width="2"/>

        <!-- Corrugated Side Oxygen Hoses -->
        <path d="M49 95 Q42 103 52 109" fill="none" stroke="#9aa8c4" stroke-width="2.6" stroke-linecap="round"/>
        <path d="M99 95 Q106 103 96 109" fill="none" stroke="#9aa8c4" stroke-width="2.6" stroke-linecap="round"/>

        <!-- Metallic Gold-Titanium Collar Neck Ring -->
        <ellipse cx="74" cy="87" rx="28" ry="7" fill="url(#clay-gold)" stroke="#9e6d47" stroke-width="1.2"/>

        <!-- Compact Chest Control Module (Peeking Between Helmet & Pulled-Up Knees) -->
        <rect x="59" y="92" width="30" height="19" rx="5" fill="#e8e2db" stroke="#7d89a8" stroke-width="1.2"/>
        <rect x="62.5" y="95.5" width="14" height="8.5" rx="2" fill="#132b46" stroke="#6aa0c8" stroke-width="0.8"/>
        <path d="M64 100.5 l2.5-2.5 2.5 3 2.5-3.8 3.2 2.4" fill="none" stroke="#68ffda" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/>
        <circle cx="82.5" cy="97.5" r="1.8" fill="#52ffba" stroke="none"/>
        <circle cx="82.5" cy="102" r="1.8" fill="#64d2ff" stroke="none"/>
        <circle cx="82.5" cy="106.5" r="1.8" fill="#ff8f78" stroke="none"/>

        <!-- Mission Patch Shield on Upper Left Chest -->
        <path d="M51 91 l4.8 2 -0.8 6 -4.8 2 -4.4-3.2 0.8-5.2 z" fill="#465896" stroke="#ffd88a" stroke-width="0.9"/>
        <circle cx="50.4" cy="96" r="1.8" fill="#ffe499" stroke="none"/>

        <!-- Pulled-Up Chubby Spacesuit Knees (무릎 세우고 앉기) -->
        <g class="astronaut-knees">
          <!-- Left Pulled-Up Knee -->
          <ellipse cx="56" cy="117" rx="14" ry="20" fill="url(#crew-porcelain)" transform="rotate(-7 56 117)"/>
          <path d="M46 109 q9-5 19-1" fill="none" stroke="url(#suit-stripe-blue)" stroke-width="2.8" stroke-linecap="round"/>
          <path d="M47 115 q9-3 18 0" fill="none" stroke="#9aa8c4" stroke-width="1.2" opacity="0.65"/>
          <!-- Right Pulled-Up Knee -->
          <ellipse cx="92" cy="117" rx="14" ry="20" fill="url(#crew-porcelain)" transform="rotate(7 92 117)"/>
          <path d="M83 108 q10-4 19 1" fill="none" stroke="url(#suit-stripe-blue)" stroke-width="2.8" stroke-linecap="round"/>
          <path d="M83 115 q9-3 18 0" fill="none" stroke="#9aa8c4" stroke-width="1.2" opacity="0.65"/>
        </g>

        <!-- Tiny Adorably Huddled Inward-Tucked Moon Boots (옹졸하게 모은 작은 발) -->
        <g class="astronaut-tiny-boots">
          <g transform="rotate(-9 61 137)">
            <ellipse cx="61" cy="137" rx="12" ry="8.2" fill="url(#sculpted-glove)"/>
            <path d="M53 140q7 1 12 0m-8 3h8" fill="none" stroke="#fff5e0" opacity=".6" stroke-linecap="round"/>
            <path d="M52 139.5 q9 3.6 18 0" fill="none" stroke="url(#clay-red)" stroke-width="2.8" stroke-linecap="round"/>
            <path d="M54 143 q7 2.4 14 0" fill="none" stroke="#4c5978" stroke-width="2" stroke-linecap="round"/>
          </g>
          <g transform="rotate(9 87 137)">
            <ellipse cx="87" cy="137" rx="12" ry="8.2" fill="url(#sculpted-glove)"/>
            <path d="M78 139.5 q9 3.6 18 0" fill="none" stroke="url(#clay-red)" stroke-width="2.8" stroke-linecap="round"/>
            <path d="M80 143 q7 2.4 14 0" fill="none" stroke="#4c5978" stroke-width="2" stroke-linecap="round"/>
          </g>
        </g>

        <!-- Cozy Hugging Arms Wrapping Tightly Around Both Knees + Tiny Clasped Gloves -->
        <g class="astronaut-hug-arms">
          <!-- Left Wrapping Arm -->
          <path
            d="M45 94 Q32 104 37 118 Q44 128 69 124 Q74 122 72 116 Q66 112 52 114 Q46 108 50 98 Z"
            fill="url(#clay-ivory)"
          />
          <path d="M57 114 l3 10" stroke="url(#clay-red)" stroke-width="2.8" stroke-linecap="round"/>
          <!-- Right Wrapping Arm -->
          <path
            d="M103 94 Q116 104 111 118 Q104 128 79 124 Q74 122 76 116 Q82 112 96 114 Q102 108 98 98 Z"
            fill="url(#clay-ivory)"
          />
          <path d="M91 114 l-3 10" stroke="url(#suit-stripe-blue)" stroke-width="2.8" stroke-linecap="round"/>
          <!-- Tiny Adorable Clasped Mitten Hands Over Knees -->
          <ellipse cx="69" cy="119" rx="8.2" ry="6.1" fill="url(#sculpted-glove)" transform="rotate(-12 69 119)"/>
          <ellipse cx="79" cy="119" rx="8.2" ry="6.1" fill="url(#sculpted-glove)" transform="rotate(12 79 119)"/>
          <path d="M74 115 v8" stroke="#8593b2" stroke-width="1.2" stroke-linecap="round"/>
          <!-- Tiny Floating Sparkle Star Right Beside the Cozy Hug -->
          <path class="orbital-star" d="M23 92 l1.8 4.8 4.8 1.8 -4.8 1.8 -1.8 4.8 -1.8-4.8 -4.8-1.8 4.8-1.8 z" fill="#ffe896" stroke="none"/>
        </g>

        <!-- Detailed Helmet & Expressive Character Face -->
        <g class="orbital-helmet">
          <!-- Side Comms Ear-Pods with Glowing Cyan Indicators -->
          <rect x="19" y="42" width="11" height="22" rx="5" fill="url(#clay-gold)"/>
          <circle cx="24" cy="53" r="2.6" fill="#70f5ff" stroke="none"/>
          <rect x="118" y="42" width="11" height="22" rx="5" fill="url(#clay-gold)"/>
          <circle cx="124" cy="53" r="2.6" fill="#70f5ff" stroke="none"/>

          <!-- Outer Sculpted Helmet Shell -->
          <ellipse cx="74" cy="51" rx="50" ry="47" fill="url(#crew-porcelain)"/>
          <!-- Gold Visor Seal Ring -->
          <ellipse cx="74" cy="54" rx="42.5" ry="39.5" fill="none" stroke="url(#clay-gold)" stroke-width="2.6"/>
          <!-- Helmet Interior Backdrop -->
          <ellipse cx="74" cy="54" rx="40.5" ry="37.5" fill="#2c2e48"/>
          <!-- Warm Sculpted Face -->
          <ellipse cx="74" cy="61" rx="34.5" ry="27" fill="url(#clay-skin)" stroke="none"/>
          <!-- Detailed Layered Hair Bangs + Highlight Strands -->
          <path d="M39 66 q-6-31 17-45 23-14 48 4 11 11 6 31 -5-15-17-19 -4 13-21 14 l2-10 q-13 18-29 15 l-3 12 Z" fill="#4f3634" stroke="none"/>
          <path d="M51 30 q12-10 31-7 M64 35 q11-4 22 1" fill="none" stroke="#8c6258" stroke-width="2.6" stroke-linecap="round" opacity="0.72"/>

          <!-- Expressive Sparkling Eyes + Rosy Cheeks + Cute Smile -->
          <g class="orbital-eyes" stroke="none">
            <ellipse cx="60.5" cy="63.5" rx="5.2" ry="7.2" fill="#322128"/>
            <ellipse cx="88.5" cy="63.5" rx="5.2" ry="7.2" fill="#322128"/>
            <circle cx="62" cy="60.5" r="2.2" fill="#ffffff"/>
            <circle cx="58.8" cy="66" r="1.1" fill="#c8f6ff"/>
            <circle cx="90" cy="60.5" r="2.2" fill="#ffffff"/>
            <circle cx="86.8" cy="66" r="1.1" fill="#c8f6ff"/>
          </g>
          <ellipse cx="51" cy="70" rx="5.2" ry="3" fill="#ff8f8a" opacity="0.46" stroke="none"/>
          <ellipse cx="98" cy="70" rx="5.2" ry="3" fill="#ff8f8a" opacity="0.46" stroke="none"/>
          <path d="M68.5 73.5 q5.5 5.5 11 0" fill="none" stroke="#9e534a" stroke-width="2" stroke-linecap="round"/>

          <!-- Tiny Comms Mic Boom -->
          <path d="M38 68 Q45 77 56 76" fill="none" stroke="#8094b4" stroke-width="2" stroke-linecap="round"/>
          <circle cx="57" cy="76" r="2.4" fill="#3b4c68" stroke="none"/>

          <!-- Glossy Curved Bubble Glass Reflections -->
          <ellipse cx="74" cy="54" rx="40.5" ry="37.5" fill="url(#crew-visor)" stroke="none"/>
          <path d="M41 36 q9-17 29-19" stroke="#ffffff" stroke-width="4.2" opacity="0.68" fill="none" stroke-linecap="round"/>
          <path d="M98 30 q9 7 12 18" stroke="#b4f4ff" stroke-width="2.2" opacity="0.48" fill="none" stroke-linecap="round"/>
          <path d="M43 79q20 18 45 11" stroke="#e0e7fd" stroke-width="2" opacity=".49" fill="none" stroke-linecap="round"/>
        </g>
      </g>

      <!-- HIGH-DETAIL SPACE CAT COMPANION WITH MINI BUBBLE HELMET -->
      <g fill="url(#cat-porcelain)">
        <path class="orbital-tail" d="M167 134 q36 12 40-9 2-9-7-10 -6-1-7 7 -3 8-25 0 z"/>
        <path d="M144 102q-15 10-16 25-1 14 24 15h19q18-3 14-17-2-13-14-22Z"/>
        <ellipse cx="151" cy="124" rx="13" ry="10" fill="#fff3dc" stroke="none" opacity=".31"/>
        <!-- Cute Little Paws -->
        <ellipse cx="145" cy="138" rx="6.5" ry="4.5"/>
        <ellipse cx="168" cy="138" rx="6.5" ry="4.5"/>
        <path d="M135 128q6 8 15 8m14 0q8-2 11-8" fill="none" stroke="#a28faf" opacity=".58" stroke-linecap="round"/>
        <!-- Cat Head & Ears -->
        <path d="m132 97 2-25 17 14 13-1 14-14 4 24 q11 12-1 20 -23 11-48-3 -8-7-1-15 z"/>
        <path d="m137 81 1 13 9-5 zm37 1-10 8 12 3 z" fill="#f2a2b0" stroke="none"/>
        <ellipse cx="158.5" cy="106" rx="10.5" ry="5" fill="#fff4e6" opacity=".68" stroke="none"/>
        <path d="M135 105l-6-2m7 5-7 1m51-4 6-2m-6 5 7 1" fill="none" stroke="#776f91" stroke-width=".8" opacity=".8" stroke-linecap="round"/>
        <!-- Sparkling Cat Eyes & Blush -->
        <g stroke="none">
          <ellipse cx="148" cy="100.5" rx="4" ry="5" fill="#382934"/>
          <ellipse cx="169" cy="100.5" rx="4" ry="5" fill="#382934"/>
          <circle cx="149.2" cy="98.8" r="1.5" fill="#ffffff"/>
          <circle cx="170.2" cy="98.8" r="1.5" fill="#ffffff"/>
          <ellipse cx="141" cy="106" rx="3.8" ry="2.2" fill="#ff9ca8" opacity="0.52"/>
          <ellipse cx="176" cy="106" rx="3.8" ry="2.2" fill="#ff9ca8" opacity="0.52"/>
          <path d="m155 104.5 7 0 -3.5 3.8 z" fill="#e68c94"/>
        </g>
        <!-- Translucent Mini Space Bubble Helmet Over Cat -->
        <circle cx="158" cy="94" r="32" fill="url(#cat-bubble)" stroke="#c6f5ff" stroke-opacity="0.72" stroke-width="1.6"/>
        <path d="M136 78 q8-11 22-12" fill="none" stroke="#ffffff" stroke-width="2.8" stroke-linecap="round" opacity="0.75"/>
        <!-- Coral Space Collar & Glowing Gold Star Bell -->
        <path d="M139 118 q19 8 38 0" fill="none" stroke="url(#clay-red)" stroke-width="3.6" stroke-linecap="round"/>
        <circle cx="158" cy="123" r="4.5" fill="url(#clay-gold)" stroke="#9c6234" stroke-width="1"/>
        <circle cx="156.8" cy="121.8" r="1.3" fill="#ffffff" stroke="none"/>
      </g>
    </g>

    <!-- ====================================================================
         4. DOME — Upgraded Landmark Observatory with Glowing Telescope & Radar
         ==================================================================== -->
    <g v-else-if="kind === 'dome'" stroke="#687696" stroke-width="1.5" stroke-linejoin="round">
      <ellipse cx="111" cy="145" rx="92" ry="12" fill="#0f252e" stroke="none" opacity="0.62"/>
      <!-- Observatory Base & Ribbed Dome -->
      <path d="M36 132 V98 q0-52 74-53 73 1 73 53 v34 l-12 11 H51 z" fill="url(#clay-ivory)"/>
      <path d="M68 97 q0-42 42-52 36 12 39 52 M110 45 v52" fill="none" stroke="#7d84b8" stroke-width="1.5"/>
      <path d="M52 70 q24-22 58-22" fill="none" stroke="#ffffff" stroke-width="3" opacity="0.58" stroke-linecap="round"/>
      <!-- Metallic Violet-Blue Collar Ring -->
      <rect x="28" y="93" width="164" height="14" rx="5" fill="#6f79b8"/>
      <line x1="36" y1="98" x2="184" y2="98" stroke="#c8d6ff" stroke-opacity="0.5" stroke-width="1.5"/>
      <!-- Landing Struts -->
      <path d="M39 134 v11 m-12 0 h24 m128-6 v11 m-9 0 h20" stroke="#6e7894" stroke-width="3"/>
      <!-- Luminous Solar Array Wings -->
      <path d="m10 125 32-8 -3 18 -33 8 z m157 3 39 7 8 14 -41-7 z" fill="#326ca6" stroke="#b6e2f8" stroke-width="1.8"/>
      <path d="m17 123 -4 18 m13-20 -4 18 m13-20 -4 18 M9 134 l32-8 m136 4 7 14 m4-12 7 14 m4-12 7 14 m-36-12 40 7" stroke="#9ad6fa" stroke-width="0.9"/>
      <!-- Warm Glowing Arched Portal & Windows -->
      <g class="orbital-windows" fill="url(#clay-gold)">
        <path d="M94 139 v-16 a15 15 0 0 1 30 0 v16 z"/>
        <rect x="49" y="111" width="21" height="17" rx="7"/>
        <rect x="147" y="111" width="21" height="17" rx="7"/>
      </g>
      <!-- Sculpted Brass & Sapphire Observatory Telescope -->
      <g transform="rotate(-32 90 62)">
        <rect x="78" y="20" width="26" height="49" rx="8" fill="url(#clay-ivory)"/>
        <rect x="78" y="34" width="26" height="6" fill="url(#clay-gold)" stroke="none"/>
        <ellipse cx="91" cy="21" rx="15.5" ry="9.2" fill="#5e7ea4"/>
        <ellipse cx="91" cy="21" rx="10.5" ry="5.8" fill="url(#clay-glass)"/>
        <ellipse cx="87" cy="19" rx="3.8" ry="1.8" fill="#ffffff" stroke="none" opacity="0.82"/>
      </g>
      <!-- Rotating Radar Dish & Multi-Arc Radio Waves -->
      <g transform="translate(63 43) scale(.78)">
        <g class="orbital-dish">
          <path d="m154 79 3-21 11-2" stroke="#6b6794" fill="none" stroke-width="5"/>
          <path d="M140 45 q19 20 48-1 -7 28-27 26 Q147 67 140 45 z" fill="url(#clay-ivory)"/>
          <path d="m164 61 11-21" fill="none"/>
          <circle cx="175" cy="40" r="4.5" fill="#ffe698"/>
          <path class="orbital-signal" d="M184 40 q7 5 8 12 m-3-17 q10 6 12 17 m-2-23 q14 8 16 23" fill="none" stroke="#8effdf" stroke-width="2.2" stroke-linecap="round"/>
        </g>
      </g>
    </g>

    <!-- ====================================================================
         5. ROBOT — Upgraded TRIPBOT Companion with Thruster Puffs & Holo Core
         ==================================================================== -->
    <g v-else transform="translate(46 11)" stroke="#6c82a0" stroke-width="1.5" stroke-linejoin="round">
      <g v-if="!badge">
        <!-- Soft Hover Thruster Cloud & Flame -->
        <circle class="robot-puff robot-puff-1" cx="64" cy="129" r="9" fill="#b4f8ff" stroke="none" opacity="0.5"/>
        <circle class="robot-puff robot-puff-2" cx="64" cy="133" r="11" fill="#ffe8a8" stroke="none" opacity="0.45"/>
        <path class="orbital-flame" d="M49 117 q-4 18 15 32 17-16 14-32 z" fill="url(#clay-gold)" stroke="none"/>
        <path class="orbital-flame" d="M55 118 q-2 11 9 20 10-10 8-20 z" fill="#ffffff" stroke="none" opacity="0.85"/>

        <!-- Animated Waving Left Arm & Right Arm -->
        <path class="orbital-wave" d="M46 103 Q27 109 14 97 l-4-11 q-5-8-11-1 -5 9 4 20 16 20 43 13 Z" fill="url(#clay-ivory)"/>
        <path d="M85 101 q23 0 32 29 -4 9-12 6 l-21-15 z" fill="url(#clay-ivory)"/>

        <!-- Torso & Glowing Holographic Energy Core -->
        <rect x="40" y="91" width="49" height="40" rx="18" fill="url(#clay-ivory)"/>
        <rect x="51" y="102" width="27" height="17" rx="6" fill="#122b48" stroke="#6fd6f0" stroke-width="1.2"/>
        <rect x="55" y="108" width="5" height="7" rx="1.5" fill="#5cffcc" stroke="none"/>
        <rect x="62" y="105" width="5" height="10" rx="1.5" fill="#6ee2ff" stroke="none"/>
        <rect x="69" y="109" width="5" height="6" rx="1.5" fill="#ffd87a" stroke="none"/>
      </g>

      <!-- Glowing Antenna Orb -->
      <path d="M64 45 V22" stroke="#b6d8ea" stroke-width="3" stroke-linecap="round"/>
      <circle cx="64" cy="18" r="7.2" fill="#8ef5ff" stroke="none" opacity="0.34" class="orbital-star"/>
      <circle cx="64" cy="18" r="5.5" fill="#92f2ff"/>
      <circle cx="62.2" cy="16.4" r="1.8" fill="#ffffff" stroke="none"/>

      <!-- Ear Pods & Rounded Ceramic Head -->
      <ellipse cx="20" cy="68" rx="11" ry="17" :fill="badge ? 'url(#clay-badge-glass)' : 'url(#clay-glass)'"/>
      <ellipse cx="107" cy="68" rx="11" ry="17" :fill="badge ? 'url(#clay-badge-glass)' : 'url(#clay-glass)'"/>
      <rect x="18" y="39" width="92" height="62" rx="24" :fill="badge ? 'url(#clay-badge-ivory)' : 'url(#clay-ivory)'"/>
      <rect x="28" y="47" width="72" height="45" rx="17" fill="#102844"/>
      <path d="M36 56 q16-9 44-5" fill="none" stroke="#b8e8ff" opacity="0.4" stroke-width="3.2" stroke-linecap="round"/>

      <!-- Expressive Blinking Cyan Eyes + Rosy LED Cheeks + Smile -->
      <g class="orbital-eyes" stroke="none">
        <ellipse cx="49" cy="67" rx="6.2" ry="8.2" fill="#8ff4ff"/>
        <ellipse cx="79" cy="67" rx="6.2" ry="8.2" fill="#8ff4ff"/>
        <circle cx="51" cy="64" r="2.1" fill="#ffffff"/>
        <circle cx="81" cy="64" r="2.1" fill="#ffffff"/>
      </g>
      <ellipse cx="39" cy="76" rx="4.2" ry="2.2" fill="#ff94c2" opacity="0.45" stroke="none"/>
      <ellipse cx="89" cy="76" rx="4.2" ry="2.2" fill="#ff94c2" opacity="0.45" stroke="none"/>
      <path d="M58.5 77.5 q5.5 6.8 11.5 0" stroke="#8ff4ff" stroke-width="2.5" fill="none" stroke-linecap="round"/>
    </g>
  </svg>
</template>
