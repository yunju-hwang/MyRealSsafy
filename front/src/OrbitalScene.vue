<script setup>
import { RouterLink } from 'vue-router'
import './orbital-scene.css'

defineEmits(['open-chat'])

const base = import.meta.env.BASE_URL
const asset = name => `${base}collage/${name}`

const stations = [
  {
    id: 'rocket',
    label: 'AI 항로 설계소',
    to: '/planner',
    image: asset('rocket-clay.png'),
    bubbleBelow: false,
  },
  {
    id: 'crew',
    label: '여행 기록',
    to: '/records',
    bubbleBelow: false,
  },
  {
    id: 'earth',
    label: '관광지 탐색',
    to: '/explore',
    image: asset('earth-orbit.png'),
    bubbleBelow: true,
  },
  {
    id: 'dome',
    label: '랜드마크',
    to: '/island',
    image: asset('observatory-collage.png'),
    bubbleBelow: false,
  },
  {
    id: 'robot',
    label: 'TRIPBOT',
    image: asset('tripbot-collage.png'),
    bubbleBelow: false,
  },
]

const stars = [
  { id: 'gold-lg', src: asset('star-gold-lg.png'), cls: 'star-gold-lg' },
  { id: 'gold-sm', src: asset('star-gold-sm.png'), cls: 'star-gold-sm' },
  { id: 'cream', src: asset('star-cream.png'), cls: 'star-cream' },
  { id: 'orange', src: asset('star-orange.png'), cls: 'star-orange' },
  { id: 'sky-pair', src: asset('star-sky-pair.png'), cls: 'star-sky-pair' },
]

const sparkles = [
  { id: 's1', x: '11%', y: '14%', size: 12, delay: '0s', dur: '2.3s', tone: 'gold' },
  { id: 's2', x: '33%', y: '12%', size: 9, delay: '-0.9s', dur: '2.8s', tone: 'cream' },
  { id: 's3', x: '62%', y: '8%', size: 10, delay: '-1.6s', dur: '2.5s', tone: 'sky' },
  { id: 's4', x: '76%', y: '15%', size: 13, delay: '-0.4s', dur: '3.1s', tone: 'gold' },
  { id: 's5', x: '95%', y: '19%', size: 9, delay: '-2.1s', dur: '2.4s', tone: 'cream' },
  { id: 's6', x: '16%', y: '56%', size: 11, delay: '-1.3s', dur: '2.9s', tone: 'sky' },
  { id: 's7', x: '35%', y: '30%', size: 8, delay: '-0.7s', dur: '2.2s', tone: 'cream' },
  { id: 's8', x: '68%', y: '34%', size: 11, delay: '-1.9s', dur: '2.7s', tone: 'gold' },
  { id: 's9', x: '73%', y: '54%', size: 12, delay: '-0.5s', dur: '2.4s', tone: 'sky' },
  { id: 's10', x: '32%', y: '67%', size: 10, delay: '-1.5s', dur: '3.0s', tone: 'gold' },
  { id: 's11', x: '66%', y: '69%', size: 9, delay: '-2.4s', dur: '2.6s', tone: 'cream' },
  { id: 's12', x: '94%', y: '36%', size: 10, delay: '-1.1s', dur: '2.3s', tone: 'gold' },
  { id: 's13', x: '6%', y: '27%', size: 10, delay: '-0.2s', dur: '2.7s', tone: 'cream' },
  { id: 's14', x: '42%', y: '26%', size: 8, delay: '-1.8s', dur: '2.1s', tone: 'sky' },
]
</script>

<template>
  <section class="orbital-scene collage-scene" aria-labelledby="orbital-title">
    <!-- Layer 0: Large Subtle Diagonal Wave Space Backdrop -->
    <div class="collage-sky-layer" aria-hidden="true">
      <svg class="collage-sky-waves" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="sky-wave-base" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#f7f9fc"/>
            <stop offset="52%" stop-color="#ffffff"/>
            <stop offset="100%" stop-color="#eff2f7"/>
          </linearGradient>
          <linearGradient id="sky-wave-band-a" x1="0%" y1="100%" x2="100%" y2="0%">
            <stop offset="0%" stop-color="#dde3ed" stop-opacity="0.52"/>
            <stop offset="48%" stop-color="#eaeff6" stop-opacity="0.42"/>
            <stop offset="100%" stop-color="#ffffff" stop-opacity="0.1"/>
          </linearGradient>
          <linearGradient id="sky-wave-band-b" x1="12%" y1="95%" x2="92%" y2="5%">
            <stop offset="0%" stop-color="#e5eaf3" stop-opacity="0.16"/>
            <stop offset="50%" stop-color="#d8dfe9" stop-opacity="0.46"/>
            <stop offset="100%" stop-color="#eef2f7" stop-opacity="0.22"/>
          </linearGradient>
          <linearGradient id="sky-wave-band-c" x1="0%" y1="100%" x2="100%" y2="0%">
            <stop offset="0%" stop-color="#ffffff" stop-opacity="0.72"/>
            <stop offset="55%" stop-color="#e2e7f0" stop-opacity="0.38"/>
            <stop offset="100%" stop-color="#d6dde8" stop-opacity="0.48"/>
          </linearGradient>
          <linearGradient id="sky-wave-sheen" x1="0%" y1="100%" x2="100%" y2="0%">
            <stop offset="0%" stop-color="#cfd6e3" stop-opacity="0"/>
            <stop offset="45%" stop-color="#cfd6e3" stop-opacity="0.35"/>
            <stop offset="100%" stop-color="#ffffff" stop-opacity="0"/>
          </linearGradient>
        </defs>

        <rect width="1440" height="900" fill="url(#sky-wave-base)"/>

        <!-- Broad Diagonal Sweeping Wave 1 (Top-Left to Bottom-Center wrap) -->
        <path
          d="M-160 640 C 140 500, 380 610, 680 390 C 960 185, 1180 245, 1580 -80 L 1580 180 C 1220 450, 980 370, 700 585 C 400 815, 160 725, -160 910 Z"
          fill="url(#sky-wave-band-a)"
        />

        <!-- Broad Diagonal Sweeping Wave 2 (Full Center Diagonal S-Curve) -->
        <path
          d="M-120 880 C 210 700, 440 770, 770 500 C 1070 255, 1270 300, 1580 55 L 1580 340 C 1290 565, 1050 515, 760 745 C 470 975, 220 920, -120 1050 Z"
          fill="url(#sky-wave-band-b)"
        />

        <!-- Broad Diagonal Sweeping Wave 3 (Upper Corner to Lower Diagonal Silk Fold) -->
        <path
          d="M-120 350 C 190 220, 420 310, 720 110 C 960 -50, 1180 -20, 1490 -160 L 1560 40 C 1260 175, 1020 130, 750 320 C 450 530, 210 435, -120 590 Z"
          fill="url(#sky-wave-band-c)"
        />

        <!-- Delicate Luminous Diagonal Wave Crests -->
        <path
          d="M-120 690 C 190 545, 420 650, 730 420 C 1010 215, 1230 270, 1560 -20"
          fill="none"
          stroke="url(#sky-wave-sheen)"
          stroke-width="3"
        />
        <path
          d="M-100 845 C 240 675, 480 745, 810 485 C 1090 265, 1300 315, 1580 90"
          fill="none"
          stroke="rgba(255,255,255,0.85)"
          stroke-width="2.5"
        />
      </svg>
    </div>

    <!-- Layer 1: Cut-Paper Space Props -->
    <img class="collage-prop prop-saturn" :src="asset('saturn-collage.png')" alt="" aria-hidden="true">

    <!-- Paper-Cut Sparkle Stars -->
    <img
      v-for="star in stars"
      :key="star.id"
      class="collage-star"
      :class="star.cls"
      :src="star.src"
      alt=""
      aria-hidden="true"
    >
    <!-- Twinkling Starlight Micro-Sparkles -->
    <span
      v-for="sp in sparkles"
      :key="sp.id"
      class="collage-sky-sparkle"
      :class="'is-' + sp.tone"
      :style="{
        left: sp.x,
        top: sp.y,
        width: sp.size + 'px',
        height: sp.size + 'px',
        '--sparkle-delay': sp.delay,
        '--sparkle-dur': sp.dur,
      }"
      aria-hidden="true"
    ></span>

    <!-- Layer 3: Torn-Paper Hero Title Lockup -->
    <h1 id="orbital-title" class="collage-title">
      <img class="collage-title-art" :src="asset('title-banner.png')" alt="TRIPBIT — AI TRAVEL & COLLECT">
      <span class="site-sr-only">TRIPBIT AI TRAVEL &amp; COLLECT</span>
    </h1>

    <!-- Layer 4: 5 Live Interactive Vue Navigation Stations -->
    <component
      v-for="station in stations"
      :key="station.id"
      :is="station.to ? RouterLink : 'button'"
      :to="station.to"
      :type="station.to ? undefined : 'button'"
      class="orbital-station"
      :class="['station-' + station.id, { 'has-bubble-below': station.bubbleBelow }]"
      @click="station.to || $emit('open-chat')"
    >
      <span v-if="!station.bubbleBelow" class="collage-bubble">
        <span>{{ station.label }}</span>
        <svg class="collage-bubble-tail" viewBox="0 0 8 5" shape-rendering="crispEdges" aria-hidden="true">
          <rect x="2" y="0" width="4" height="1" fill="#ffffff"/>
          <rect x="2" y="1" width="3" height="1" fill="#ffffff"/>
          <rect x="2" y="2" width="2" height="1" fill="#ffffff"/>
          <rect x="2" y="3" width="1" height="1" fill="#ffffff"/>
          <rect x="1" y="0" width="1" height="5" fill="#121a2b"/>
          <rect x="2" y="4" width="1" height="1" fill="#121a2b"/>
          <rect x="3" y="3" width="1" height="1" fill="#121a2b"/>
          <rect x="4" y="2" width="1" height="1" fill="#121a2b"/>
          <rect x="5" y="1" width="1" height="1" fill="#121a2b"/>
          <rect x="6" y="0" width="1" height="1" fill="#121a2b"/>
        </svg>
      </span>

      <span v-if="station.id === 'crew'" class="collage-station-art clay-crew-art" aria-hidden="true">
        <img :src="asset('astronaut-clay.png')" alt="">
        <img class="clay-cat-art" :src="asset('cat-clay.png')" alt="">
      </span>
      <span v-else-if="station.id === 'rocket'" class="collage-station-art clay-rocket-art" aria-hidden="true">
        <i></i><img :src="station.image" alt="">
      </span>
      <span v-else-if="station.id === 'earth'" class="collage-station-art collage-earth-art" aria-hidden="true">
        <img class="collage-earth-paper" :src="station.image" alt="">
        <svg class="collage-earth-orbit-patch" viewBox="0 0 418 234" aria-hidden="true">
          <path d="M 326 111 Q 373 95 406 74" fill="none" stroke="#eee5d2" stroke-width="3.2" stroke-linecap="round"/>
        </svg>
        <img class="collage-earth-occluder" :src="station.image" alt="">
        <span class="collage-earth-track"><img :src="asset('mini-satellite.png')" alt=""></span>
      </span>
      <img v-else class="collage-station-art" :src="station.image" alt="">

      <span v-if="station.bubbleBelow" class="collage-bubble is-below">
        <svg class="collage-bubble-tail is-up" viewBox="0 0 8 5" shape-rendering="crispEdges" aria-hidden="true">
          <rect x="2" y="0" width="4" height="1" fill="#ffffff"/>
          <rect x="2" y="1" width="3" height="1" fill="#ffffff"/>
          <rect x="2" y="2" width="2" height="1" fill="#ffffff"/>
          <rect x="2" y="3" width="1" height="1" fill="#ffffff"/>
          <rect x="1" y="0" width="1" height="5" fill="#121a2b"/>
          <rect x="2" y="4" width="1" height="1" fill="#121a2b"/>
          <rect x="3" y="3" width="1" height="1" fill="#121a2b"/>
          <rect x="4" y="2" width="1" height="1" fill="#121a2b"/>
          <rect x="5" y="1" width="1" height="1" fill="#121a2b"/>
          <rect x="6" y="0" width="1" height="1" fill="#121a2b"/>
        </svg>
        <span>{{ station.label }}</span>
      </span>
    </component>
  </section>
</template>
