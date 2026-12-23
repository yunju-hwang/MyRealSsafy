<script setup>
/**
 * Cute 16x16 retro pixel/dot-art icons for the TRIPBIT travel persona quiz.
 * Rendered frameless (no surrounding square box) with crisp pixel edges.
 */
import { computed } from 'vue'

const props = defineProps({
  symbol: { type: String, required: true },
  size: { type: [Number, String], default: 38 },
})

const O = '#182952' // crisp pixel navy outline

const glyphs = {
  // Q1: 누구와?
  '🎒': `
    <rect x="6" y="2" width="4" height="1" fill="${O}"/>
    <rect x="5" y="3" width="1" height="2" fill="${O}"/><rect x="10" y="3" width="1" height="2" fill="${O}"/>
    <rect x="4" y="4" width="8" height="1" fill="${O}"/>
    <rect x="3" y="5" width="10" height="8" fill="#5da9ff"/>
    <rect x="3" y="5" width="1" height="8" fill="${O}"/><rect x="12" y="5" width="1" height="8" fill="${O}"/>
    <rect x="4" y="13" width="8" height="1" fill="${O}"/>
    <rect x="5" y="6" width="6" height="2" fill="#9dd5ff"/>
    <rect x="5" y="9" width="6" height="3" fill="#e9ff6e"/>
    <rect x="5" y="8" width="6" height="1" fill="${O}"/>
    <rect x="7" y="9" width="2" height="1" fill="${O}"/>`,
  '💞': `
    <path fill="#ff6b9d" d="M3 4h3v1h1v1h2V5h1V4h3v1h1v3h-1v2h-2v2H9v1H7v-1H5v-2H3V8H2V5h1z"/>
    <path fill="${O}" d="M3 3h3v1H3zm7 0h3v1h-3zM2 4h1v1H2zm4 0h1v1H6zm3 0h1v1H9zm4 0h1v1h-1zM1 5h1v3H1zm13 0h1v3h-1zM7 5h2v1H7zM2 8h1v2H2zm11 0h1v2h-1zM3 10h2v1H3zm8 0h2v1h-2zM5 11h2v1H5zm4 0h2v1H9zM7 12h2v1H7z"/>
    <rect x="4" y="5" width="2" height="1" fill="#ffd9e8"/>
    <rect x="11" y="5" width="1" height="2" fill="#ffe66d"/>`,
  '🧑‍🤝‍🧑': `
    <rect x="3" y="3" width="4" height="4" fill="#ffe0bd"/>
    <rect x="9" y="3" width="4" height="4" fill="#ffe0bd"/>
    <rect x="3" y="2" width="4" height="1" fill="${O}"/><rect x="9" y="2" width="4" height="1" fill="${O}"/>
    <rect x="4" y="4" width="1" height="1" fill="${O}"/><rect x="6" y="4" width="1" height="1" fill="${O}"/>
    <rect x="10" y="4" width="1" height="1" fill="${O}"/><rect x="12" y="4" width="1" height="1" fill="${O}"/>
    <rect x="2" y="7" width="6" height="5" fill="#5da9ff"/>
    <rect x="8" y="7" width="6" height="5" fill="#ff8ab5"/>
    <rect x="7" y="9" width="2" height="1" fill="#ffe0bd"/>
    <rect x="3" y="12" width="2" height="2" fill="${O}"/><rect x="5" y="12" width="2" height="2" fill="${O}"/>
    <rect x="9" y="12" width="2" height="2" fill="${O}"/><rect x="11" y="12" width="2" height="2" fill="${O}"/>`,
  '🏡': `
    <path fill="#ff7c98" d="M7 2h2v1h2v1h2v2h1v1H2V6h1V4h2V3h2z"/>
    <path fill="${O}" d="M7 1h2v1H7zM5 2h2v1H5zm4 0h2v1H9zM3 3h2v1H3zm8 0h2v1h-2zM2 4h1v2H2zm11 0h1v2h-1z"/>
    <rect x="3" y="7" width="10" height="6" fill="#fff8de"/>
    <rect x="3" y="7" width="1" height="6" fill="${O}"/><rect x="12" y="7" width="1" height="6" fill="${O}"/>
    <rect x="3" y="13" width="10" height="1" fill="${O}"/>
    <rect x="7" y="9" width="2" height="4" fill="#c98552"/>
    <rect x="4" y="8" width="2" height="2" fill="#7ce8ff"/>
    <rect x="10" y="8" width="2" height="2" fill="#7ce8ff"/>`,
  '☕': `
    <rect x="5" y="2" width="1" height="2" fill="#9ac5ff"/>
    <rect x="8" y="1" width="1" height="3" fill="#9ac5ff"/>
    <rect x="10" y="2" width="1" height="2" fill="#9ac5ff"/>
    <rect x="3" y="5" width="9" height="7" fill="#ffffff"/>
    <rect x="4" y="6" width="7" height="2" fill="#9c6142"/>
    <rect x="3" y="5" width="9" height="1" fill="${O}"/>
    <rect x="3" y="5" width="1" height="7" fill="${O}"/>
    <rect x="11" y="5" width="1" height="7" fill="${O}"/>
    <rect x="12" y="6" width="2" height="1" fill="${O}"/><rect x="13" y="7" width="1" height="3" fill="${O}"/><rect x="12" y="10" width="2" height="1" fill="${O}"/>
    <rect x="2" y="12" width="11" height="2" fill="#d9ecff"/>
    <rect x="3" y="13" width="9" height="1" fill="${O}"/>`,
  '🐕': `
    <rect x="3" y="4" width="2" height="4" fill="#c98552"/>
    <rect x="11" y="4" width="2" height="4" fill="#c98552"/>
    <rect x="4" y="4" width="8" height="7" fill="#ffd28a"/>
    <rect x="5" y="3" width="6" height="1" fill="${O}"/>
    <rect x="6" y="6" width="1" height="2" fill="${O}"/><rect x="9" y="6" width="1" height="2" fill="${O}"/>
    <rect x="7" y="8" width="2" height="1" fill="${O}"/>
    <rect x="7" y="9" width="2" height="2" fill="#ff7c98"/>
    <rect x="5" y="11" width="6" height="3" fill="#ffe4b5"/>
    <rect x="5" y="11" width="6" height="1" fill="#ff6b9d"/>
    <rect x="5" y="14" width="2" height="1" fill="${O}"/><rect x="9" y="14" width="2" height="1" fill="${O}"/>`,
  '🚌': `
    <rect x="2" y="4" width="12" height="8" fill="#ffd95e"/>
    <rect x="3" y="3" width="10" height="1" fill="${O}"/>
    <rect x="2" y="4" width="1" height="8" fill="${O}"/><rect x="13" y="4" width="1" height="8" fill="${O}"/>
    <rect x="3" y="5" width="3" height="3" fill="#8ce8ff"/>
    <rect x="7" y="5" width="3" height="3" fill="#8ce8ff"/>
    <rect x="11" y="5" width="2" height="3" fill="#8ce8ff"/>
    <rect x="3" y="9" width="10" height="1" fill="#ff7c98"/>
    <rect x="2" y="12" width="12" height="1" fill="${O}"/>
    <rect x="4" y="12" width="2" height="2" fill="${O}"/><rect x="10" y="12" width="2" height="2" fill="${O}"/>`,
  '🧭': `
    <path fill="#7ce8ff" d="M5 2h6v1h2v2h1v6h-1v2h-2v1H5v-1H3v-2H2V5h1V3h2z"/>
    <path fill="${O}" d="M5 1h6v1H5zM3 2h2v1H3zm8 0h2v1h-2zM2 3h1v2H2zm11 0h1v2h-1zM1 5h1v6H1zm13 0h1v6h-1zM2 11h1v2H2zm11 0h1v2h-1zM3 13h2v1H3zm8 0h2v1h-2zM5 14h6v1H5z"/>
    <rect x="4" y="4" width="8" height="8" fill="#ffffff"/>
    <path fill="#ff5c8a" d="M9 5h2v2H9v1H8V6h1z"/>
    <path fill="#3b82f6" d="M7 8h1v2H6v1H5V9h2z"/>
    <rect x="7" y="7" width="2" height="2" fill="${O}"/>`,
  '🧸': `
    <rect x="3" y="2" width="3" height="3" fill="#d99a64"/>
    <rect x="10" y="2" width="3" height="3" fill="#d99a64"/>
    <rect x="4" y="3" width="1" height="1" fill="#ffbed4"/>
    <rect x="11" y="3" width="1" height="1" fill="#ffbed4"/>
    <rect x="4" y="4" width="8" height="6" fill="#e6a972"/>
    <rect x="6" y="6" width="1" height="1" fill="${O}"/><rect x="9" y="6" width="1" height="1" fill="${O}"/>
    <rect x="6" y="7" width="4" height="2" fill="#fff0d6"/>
    <rect x="7" y="7" width="2" height="1" fill="${O}"/>
    <rect x="5" y="10" width="6" height="4" fill="#d99a64"/>
    <rect x="6" y="11" width="4" height="2" fill="#ffe66d"/>
    <rect x="3" y="10" width="2" height="2" fill="#e6a972"/><rect x="11" y="10" width="2" height="2" fill="#e6a972"/>`,

  // Q2: 기대하는 것
  '🌿': `
    <rect x="7" y="7" width="2" height="7" fill="#34a853"/>
    <path fill="#7ee86b" d="M3 4h4v1h1v3H5V7H3z"/>
    <path fill="#52cf66" d="M8 5h4v1h1v2h-2v1H8z"/>
    <rect x="4" y="5" width="2" height="1" fill="#e9ff6e"/>
    <rect x="5" y="13" width="6" height="1" fill="${O}"/>`,
  '🍜': `
    <rect x="5" y="2" width="1" height="3" fill="#c98552"/><rect x="7" y="2" width="1" height="3" fill="#c98552"/>
    <rect x="9" y="3" width="3" height="1" fill="#ff9d5c"/>
    <rect x="3" y="5" width="10" height="2" fill="#ffe66d"/>
    <path fill="#ff7096" d="M2 7h12v3h-1v2h-2v1H5v-1H3v-2H2z"/>
    <rect x="2" y="7" width="12" height="1" fill="${O}"/>
    <rect x="4" y="9" width="8" height="1" fill="#ffffff"/>
    <rect x="5" y="13" width="6" height="1" fill="${O}"/>`,
  '🧗': `
    <path fill="#78b7ff" d="M7 3h2v2h1v2h2v3h1v3H3v-3h1V7h2V5h1z"/>
    <path fill="#ffffff" d="M7 3h2v2h1v1H6V5h1z"/>
    <rect x="8" y="1" width="1" height="3" fill="${O}"/>
    <rect x="9" y="1" width="3" height="2" fill="#ff5c8a"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>`,
  '📸': `
    <rect x="5" y="3" width="4" height="2" fill="#a5c8ff"/>
    <rect x="2" y="5" width="12" height="8" fill="#ffffff"/>
    <rect x="2" y="5" width="12" height="1" fill="${O}"/><rect x="2" y="12" width="12" height="1" fill="${O}"/>
    <rect x="2" y="5" width="1" height="8" fill="${O}"/><rect x="13" y="5" width="1" height="8" fill="${O}"/>
    <rect x="3" y="7" width="10" height="3" fill="#7ce8ff"/>
    <rect x="6" y="6" width="4" height="5" fill="${O}"/>
    <rect x="7" y="7" width="2" height="3" fill="#3b82f6"/>
    <rect x="7" y="7" width="1" height="1" fill="#e9ff6e"/>
    <rect x="11" y="6" width="1" height="1" fill="#ff5c8a"/>`,
  '🏯': `
    <path fill="#4b82ea" d="M3 4h10v1h2v1H1V5h2z"/>
    <rect x="5" y="2" width="6" height="2" fill="#2f69e4"/>
    <rect x="4" y="6" width="8" height="3" fill="#fff5d6"/>
    <rect x="2" y="9" width="12" height="1" fill="#4b82ea"/>
    <rect x="3" y="10" width="10" height="3" fill="#ff9e80"/>
    <rect x="7" y="10" width="2" height="3" fill="${O}"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>`,
  '🛍️': `
    <rect x="6" y="2" width="4" height="1" fill="${O}"/>
    <rect x="5" y="3" width="1" height="2" fill="${O}"/><rect x="10" y="3" width="1" height="2" fill="${O}"/>
    <rect x="3" y="5" width="10" height="9" fill="#ff85b3"/>
    <rect x="3" y="5" width="10" height="1" fill="${O}"/><rect x="3" y="13" width="10" height="1" fill="${O}"/>
    <rect x="3" y="5" width="1" height="9" fill="${O}"/><rect x="12" y="5" width="1" height="9" fill="${O}"/>
    <path fill="#e9ff6e" d="M7 7h2v1h1v2H9v1H7v-1H6V8h1z"/>`,
  '🌄': `
    <rect x="2" y="3" width="12" height="10" fill="#a8e6ff"/>
    <rect x="6" y="5" width="4" height="4" fill="#ffe66d"/>
    <path fill="#6ed888" d="M2 10h4v-1h2v1h3v-2h3v5H2z"/>
    <path fill="#48b878" d="M2 11h6v2H2z"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>`,
  '🚣': `
    <rect x="7" y="3" width="2" height="2" fill="#ffe0bd"/>
    <rect x="6" y="5" width="4" height="3" fill="#ff7c98"/>
    <path fill="#ffd95e" d="M3 8h10v2H4z"/>
    <path fill="#38bdf8" d="M2 11h3v1h2v-1h3v1h2v-1h2v2H2z"/>
    <rect x="9" y="7" width="3" height="1" fill="${O}"/><rect x="11" y="8" width="1" height="3" fill="${O}"/>`,
  '🗼': `
    <rect x="7" y="1" width="2" height="3" fill="#ff6b9d"/>
    <rect x="6" y="4" width="4" height="2" fill="#ffffff"/>
    <rect x="5" y="6" width="6" height="2" fill="#5da9ff"/>
    <rect x="6" y="8" width="4" height="2" fill="#ffffff"/>
    <rect x="5" y="10" width="6" height="3" fill="#5da9ff"/>
    <rect x="7" y="11" width="2" height="2" fill="#fff5d6"/>
    <rect x="3" y="13" width="10" height="1" fill="${O}"/>`,

  // Q3: 소비 스타일
  '🪙': `
    <path fill="#ffd94a" d="M5 2h6v1h2v2h1v6h-1v2h-2v1H5v-1H3v-2H2V5h1V3h2z"/>
    <path fill="${O}" d="M5 1h6v1H5zM3 2h2v1H3zm8 0h2v1h-2zM2 3h1v2H2zm11 0h1v2h-1zM1 5h1v6H1zm13 0h1v6h-1zM2 11h1v2H2zm11 0h1v2h-1zM3 13h2v1H3zm8 0h2v1h-2zM5 14h6v1H5z"/>
    <rect x="5" y="4" width="6" height="8" fill="#fff394"/>
    <rect x="7" y="5" width="2" height="6" fill="#e59a16"/>`,
  '🧺': `
    <rect x="5" y="3" width="6" height="1" fill="${O}"/>
    <rect x="4" y="4" width="1" height="3" fill="${O}"/><rect x="11" y="4" width="1" height="3" fill="${O}"/>
    <rect x="2" y="7" width="12" height="6" fill="#e6b072"/>
    <rect x="2" y="7" width="12" height="1" fill="${O}"/><rect x="3" y="13" width="10" height="1" fill="${O}"/>
    <rect x="4" y="9" width="2" height="2" fill="#c98552"/><rect x="7" y="9" width="2" height="2" fill="#c98552"/><rect x="10" y="9" width="2" height="2" fill="#c98552"/>
    <rect x="5" y="5" width="2" height="2" fill="#ff6b9d"/><rect x="9" y="5" width="2" height="2" fill="#7ee86b"/>`,
  '🎟️': `
    <rect x="2" y="4" width="12" height="8" fill="#ff9eb8"/>
    <rect x="2" y="4" width="12" height="1" fill="${O}"/><rect x="2" y="11" width="12" height="1" fill="${O}"/>
    <rect x="2" y="7" width="1" height="2" fill="#ffffff"/><rect x="13" y="7" width="1" height="2" fill="#ffffff"/>
    <rect x="5" y="6" width="6" height="4" fill="#fff8de"/>
    <rect x="7" y="7" width="2" height="2" fill="#ff5c8a"/>`,
  '💎': `
    <path fill="#7ce8ff" d="M4 3h8l2 3-6 8-6-8z"/>
    <path fill="#d6fbff" d="M5 4h6v2H5z"/>
    <path fill="#38bdf8" d="M8 6h5l-5 7z"/>
    <path fill="${O}" d="M4 2h8v1H4zM3 3h1v1H3zm9 0h1v1h-1zM2 4h1v2H2zm11 0h1v2h-1zM3 6h1v2H3zm9 0h1v2h-1zM4 8h1v2H4zm7 0h1v2h-1zM5 10h1v2H5zm5 0h1v2h-1zM6 12h1v1H6zm3 0h1v1H9zM7 13h2v1H7z"/>`,
  '🍽️': `
    <rect x="2" y="4" width="1" height="8" fill="${O}"/><rect x="3" y="4" width="1" height="3" fill="${O}"/>
    <rect x="13" y="4" width="1" height="8" fill="${O}"/>
    <path fill="#ffffff" d="M6 4h4v1h2v6h-2v1H6v-1H4V5h2z"/>
    <path fill="#d2e4ff" d="M6 6h4v4H6z"/>
    <rect x="7" y="7" width="2" height="2" fill="#ff7c98"/>`,
  '🛏️': `
    <rect x="2" y="5" width="2" height="8" fill="#8b69e0"/>
    <rect x="12" y="8" width="2" height="5" fill="#8b69e0"/>
    <rect x="4" y="6" width="3" height="2" fill="#ffffff"/>
    <rect x="4" y="8" width="8" height="3" fill="#7ce8ff"/>
    <rect x="2" y="11" width="12" height="1" fill="${O}"/>`,
  '🎡': `
    <path fill="none" stroke="#5da9ff" stroke-width="1.4" d="M8 2a5 5 0 1 0 0 10 5 5 0 1 0 0-10"/>
    <rect x="7" y="1" width="2" height="2" fill="#ff6b9d"/>
    <rect x="12" y="6" width="2" height="2" fill="#e9ff6e"/>
    <rect x="2" y="6" width="2" height="2" fill="#7ce8ff"/>
    <rect x="7" y="6" width="2" height="2" fill="${O}"/>
    <rect x="5" y="12" width="1" height="2" fill="${O}"/><rect x="10" y="12" width="1" height="2" fill="${O}"/>
    <rect x="4" y="14" width="8" height="1" fill="${O}"/>`,
  '🏷️': `
    <path fill="#e9ff6e" d="M3 3h5l5 5-5 5-5-5z"/>
    <rect x="5" y="5" width="2" height="2" fill="${O}"/>
    <path fill="${O}" d="M3 2h5v1H3zM2 3h1v5H2zm6 0h1v1H8zm1 1h1v1H9zm1 1h1v1h-1zm1 1h1v1h-1zm1 1h1v2h-1zm-1 2h1v1h-1zm-1 1h1v1h-1zm-1 1h1v1H9zm-1 1h1v1H8zm-2-1h2v1H6zm-1-1h1v1H5zm-1-1h1v1H4zm-1-1h1v1H3z"/>`,
  '📝': `
    <rect x="3" y="2" width="9" height="12" fill="#fffdf2"/>
    <rect x="3" y="2" width="9" height="1" fill="${O}"/><rect x="3" y="13" width="9" height="1" fill="${O}"/>
    <rect x="3" y="2" width="1" height="12" fill="${O}"/><rect x="11" y="2" width="1" height="12" fill="${O}"/>
    <rect x="5" y="5" width="5" height="1" fill="#5da9ff"/>
    <rect x="5" y="7" width="4" height="1" fill="#5da9ff"/>
    <rect x="5" y="9" width="5" height="1" fill="#5da9ff"/>
    <rect x="11" y="6" width="2" height="5" fill="#ffd94a"/><rect x="11" y="11" width="1" height="1" fill="${O}"/>`,

  // Q4: 속도
  '🍃': `
    <path fill="#7ee86b" d="M4 4h6v2h2v3h-2v2H6V9H4z"/>
    <rect x="6" y="6" width="4" height="1" fill="#e9ff6e"/>
    <rect x="3" y="11" width="3" height="1" fill="#34a853"/>
    <rect x="11" y="4" width="2" height="1" fill="#8ce8ff"/>
    <rect x="12" y="6" width="2" height="1" fill="#8ce8ff"/>`,
  '🚶': `
    <rect x="4" y="5" width="4" height="4" fill="#5da9ff"/>
    <rect x="3" y="9" width="10" height="3" fill="#ff7c98"/>
    <rect x="3" y="12" width="10" height="1" fill="#ffffff"/>
    <rect x="3" y="13" width="10" height="1" fill="${O}"/>
    <rect x="8" y="8" width="3" height="1" fill="#ffffff"/>`,
  '⚡': `
    <path fill="#ffe64d" d="M8 1h4L9 6h4l-7 9 2-6H4z"/>
    <path fill="${O}" d="M8 1h4v1H8zM7 2h1v2H7zM6 4h1v2H6zM4 6h2v1H4zm5 0h4v1H9zM4 7h1v2H4zm8 0h1v2h-1zM5 9h3v1H5zm5 0h2v1h-2zM7 10h1v2H7zm2 0h1v2H9zM6 12h1v2H6zm2 0h1v1H8zM6 14h2v1H6z"/>`,
  '🌤️': `
    <rect x="8" y="2" width="4" height="4" fill="#ffe64d"/>
    <rect x="9" y="1" width="2" height="1" fill="#ff9e44"/>
    <rect x="13" y="3" width="1" height="2" fill="#ff9e44"/>
    <path fill="#ffffff" d="M4 6h5v1h3v1h1v4H3V8h1z"/>
    <path fill="#b8e4ff" d="M4 11h8v1H4z"/>
    <rect x="3" y="12" width="10" height="1" fill="${O}"/>`,
  '🌅': `
    <rect x="5" y="4" width="6" height="5" fill="#ff9e44"/>
    <rect x="6" y="5" width="4" height="3" fill="#ffe66d"/>
    <rect x="7" y="1" width="2" height="2" fill="#ffe66d"/>
    <rect x="2" y="6" width="2" height="1" fill="#ffe66d"/>
    <rect x="12" y="6" width="2" height="1" fill="#ffe66d"/>
    <rect x="2" y="9" width="12" height="2" fill="#5da9ff"/>
    <rect x="4" y="11" width="8" height="2" fill="#7ce8ff"/>
    <rect x="6" y="10" width="4" height="1" fill="#ffe66d"/>`,
  '🗓️': `
    <rect x="2" y="4" width="12" height="10" fill="#ffffff"/>
    <rect x="2" y="4" width="12" height="3" fill="#ff6b9d"/>
    <rect x="4" y="2" width="2" height="3" fill="${O}"/><rect x="10" y="2" width="2" height="3" fill="${O}"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>
    <rect x="4" y="8" width="2" height="2" fill="#5da9ff"/>
    <rect x="7" y="8" width="2" height="2" fill="#e9ff6e"/>
    <rect x="10" y="8" width="2" height="2" fill="#5da9ff"/>
    <rect x="4" y="11" width="2" height="1" fill="#cbd5e1"/>
    <rect x="7" y="11" width="2" height="1" fill="#cbd5e1"/>`,

  // Q5: 장소
  '🌊': `
    <path fill="#38bdf8" d="M2 7h3V5h4v1h2v2H9v1h5v4H2z"/>
    <path fill="#ffffff" d="M5 5h4v1H6v1H5z"/>
    <rect x="3" y="10" width="4" height="1" fill="#b8f4ff"/>
    <rect x="9" y="11" width="4" height="1" fill="#b8f4ff"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>`,
  '⛰️': `
    <path fill="#52cf66" d="M6 4h2v2h2v2h2v5H2V9h2V7h2z"/>
    <path fill="#7ee86b" d="M9 6h2v2h2v5H8V8h1z"/>
    <rect x="6" y="4" width="2" height="2" fill="#ffffff"/>
    <rect x="2" y="13" width="12" height="1" fill="${O}"/>`,
  '🌃': `
    <rect x="2" y="2" width="12" height="11" fill="#233378"/>
    <rect x="10" y="3" width="3" height="3" fill="#ffe66d"/>
    <rect x="4" y="4" width="1" height="1" fill="#ffffff"/>
    <rect x="7" y="3" width="1" height="1" fill="#e9ff6e"/>
    <rect x="3" y="7" width="3" height="6" fill="#4f64b8"/>
    <rect x="7" y="6" width="3" height="7" fill="#6379d4"/>
    <rect x="11" y="8" width="2" height="5" fill="#4f64b8"/>
    <rect x="4" y="8" width="1" height="1" fill="#ffe66d"/><rect x="8" y="8" width="1" height="1" fill="#7ce8ff"/>
    <rect x="8" y="10" width="1" height="1" fill="#ffe66d"/>`,

  // Q6: 계획
  '📍': `
    <path fill="#ff5c8a" d="M6 2h4v1h2v4h-1v2H9v2H7V9H5V7H4V3h2z"/>
    <rect x="7" y="4" width="2" height="2" fill="#ffffff"/>
    <rect x="7" y="11" width="2" height="3" fill="${O}"/>
    <rect x="5" y="14" width="6" height="1" fill="#a8d4ff"/>`,
  '🗺️': `
    <rect x="2" y="3" width="4" height="10" fill="#a8e6ff"/>
    <rect x="6" y="4" width="4" height="10" fill="#d9f99d"/>
    <rect x="10" y="3" width="4" height="10" fill="#a8e6ff"/>
    <rect x="3" y="6" width="2" height="2" fill="#ff6b9d"/>
    <rect x="7" y="8" width="2" height="1" fill="${O}"/>
    <rect x="11" y="5" width="2" height="2" fill="#ffe66d"/>`,
  '🚆': `
    <rect x="4" y="2" width="8" height="10" fill="#e2ecff"/>
    <rect x="5" y="2" width="6" height="1" fill="${O}"/>
    <rect x="5" y="4" width="6" height="3" fill="#38bdf8"/>
    <rect x="4" y="8" width="8" height="1" fill="#2f69e4"/>
    <rect x="5" y="10" width="2" height="1" fill="#ffe66d"/><rect x="9" y="10" width="2" height="1" fill="#ffe66d"/>
    <rect x="3" y="13" width="10" height="1" fill="${O}"/>`,
  '🤝': `
    <rect x="2" y="6" width="5" height="4" fill="#ffe0bd"/>
    <rect x="9" y="6" width="5" height="4" fill="#ffd29d"/>
    <rect x="6" y="7" width="4" height="3" fill="#ff9eb8"/>
    <rect x="7" y="3" width="2" height="2" fill="#ff5c8a"/>
    <rect x="6" y="4" width="4" height="1" fill="#ff5c8a"/>`,
  '☔': `
    <path fill="#8b69e0" d="M6 3h4v1h3v2h1v2H2V6h1V4h3z"/>
    <rect x="7" y="2" width="2" height="1" fill="${O}"/>
    <rect x="7" y="8" width="2" height="5" fill="${O}"/>
    <rect x="5" y="12" width="2" height="1" fill="${O}"/>
    <rect x="3" y="10" width="1" height="2" fill="#38bdf8"/>
    <rect x="12" y="10" width="1" height="2" fill="#38bdf8"/>`,
  '🛣️': `
    <path fill="#64748b" d="M6 3h4l3 11H3z"/>
    <rect x="7" y="4" width="2" height="2" fill="#ffe66d"/>
    <rect x="7" y="8" width="2" height="2" fill="#ffe66d"/>
    <rect x="7" y="12" width="2" height="2" fill="#ffe66d"/>`,
  '💬': `
    <path fill="#ffffff" d="M3 3h10v1h1v6h-1v1H7l-2 2v-2H3v-1H2V4h1z"/>
    <path fill="${O}" d="M3 2h10v1H3zM2 3h1v1H2zm11 0h1v1h-1zM1 4h1v6H1zm13 0h1v6h-1zM2 10h1v1H2zm11 0h1v1h-1zM3 11h2v1H3zm4 0h6v1H7zM5 12h2v1H5z"/>
    <rect x="5" y="6" width="1" height="2" fill="#2f69e4"/>
    <rect x="7" y="6" width="2" height="2" fill="#ff6b9d"/>
    <rect x="10" y="6" width="1" height="2" fill="#2f69e4"/>`,

  // Q7: 음식
  '🍚': `
    <path fill="#ffffff" d="M4 5h8v2H4z"/>
    <rect x="5" y="4" width="6" height="1" fill="#ffffff"/>
    <path fill="#5da9ff" d="M2 7h12v3h-1v2h-2v1H5v-1H3v-2H2z"/>
    <rect x="2" y="7" width="12" height="1" fill="${O}"/>
    <rect x="5" y="13" width="6" height="1" fill="${O}"/>`,
  '🍢': `
    <rect x="7" y="1" width="2" height="14" fill="#c98552"/>
    <rect x="5" y="3" width="6" height="3" fill="#ff9eb8"/>
    <rect x="5" y="7" width="6" height="3" fill="#fff5d6"/>
    <rect x="5" y="11" width="6" height="2" fill="#7ee86b"/>`,
  '🥘': `
    <rect x="2" y="7" width="12" height="5" fill="#ff7c5c"/>
    <rect x="1" y="7" width="2" height="2" fill="${O}"/><rect x="13" y="7" width="2" height="2" fill="${O}"/>
    <rect x="4" y="6" width="8" height="2" fill="#ffe66d"/>
    <rect x="5" y="4" width="2" height="2" fill="#ff5c8a"/><rect x="9" y="4" width="2" height="2" fill="#7ee86b"/>
    <rect x="4" y="12" width="8" height="1" fill="${O}"/>`,
  '🍰': `
    <path fill="#fff8de" d="M3 7h10v6H3z"/>
    <rect x="3" y="7" width="10" height="2" fill="#ff9eb8"/>
    <rect x="3" y="10" width="10" height="1" fill="#ff6b9d"/>
    <rect x="6" y="4" width="4" height="3" fill="#ff4d6d"/>
    <rect x="7" y="3" width="2" height="1" fill="#52cf66"/>
    <rect x="3" y="13" width="10" height="1" fill="${O}"/>`,
  '🥂': `
    <rect x="3" y="3" width="4" height="5" fill="#ffe66d"/>
    <rect x="9" y="3" width="4" height="5" fill="#ffe66d"/>
    <rect x="4" y="8" width="2" height="4" fill="#94a3b8"/>
    <rect x="10" y="8" width="2" height="4" fill="#94a3b8"/>
    <rect x="3" y="12" width="4" height="1" fill="${O}"/><rect x="9" y="12" width="4" height="1" fill="${O}"/>
    <rect x="7" y="1" width="2" height="2" fill="#7ce8ff"/>`,
  '🥙': `
    <path fill="#f5c678" d="M3 5h10v7H3z"/>
    <rect x="4" y="4" width="8" height="2" fill="#7ee86b"/>
    <rect x="5" y="5" width="3" height="2" fill="#ff5c8a"/>
    <rect x="9" y="5" width="2" height="2" fill="#ffe66d"/>
    <rect x="3" y="12" width="10" height="1" fill="${O}"/>`,
  '🌽': `
    <rect x="6" y="2" width="4" height="9" fill="#ffe64d"/>
    <rect x="7" y="4" width="1" height="1" fill="#f59e0b"/><rect x="8" y="6" width="1" height="1" fill="#f59e0b"/>
    <path fill="#52cf66" d="M4 7h2v5h4V7h2v6H4z"/>
    <rect x="6" y="13" width="4" height="1" fill="${O}"/>`,

  // Q8: 포기할 수 없는 것
  '🥾': `
    <rect x="4" y="4" width="5" height="6" fill="#c98552"/>
    <rect x="4" y="9" width="9" height="3" fill="#b36b38"/>
    <rect x="3" y="12" width="10" height="2" fill="${O}"/>
    <rect x="7" y="6" width="2" height="1" fill="#ffe66d"/>
    <rect x="7" y="8" width="2" height="1" fill="#ffe66d"/>`,

  // Planner transport & mood extras
  '🚙': `
    <rect x="4" y="4" width="7" height="3" fill="#5da9ff"/>
    <rect x="5" y="5" width="2" height="2" fill="#d6fbff"/><rect x="8" y="5" width="2" height="2" fill="#d6fbff"/>
    <rect x="2" y="7" width="12" height="4" fill="#3b82f6"/>
    <rect x="2" y="8" width="1" height="2" fill="#ffe66d"/><rect x="13" y="8" width="1" height="2" fill="#ff6b9d"/>
    <rect x="2" y="11" width="12" height="1" fill="${O}"/>
    <rect x="4" y="11" width="2" height="2" fill="${O}"/><rect x="10" y="11" width="2" height="2" fill="${O}"/>`,
  '🚗': `
    <rect x="4" y="5" width="8" height="3" fill="#ff7c98"/>
    <rect x="5" y="6" width="2" height="2" fill="#d6fbff"/><rect x="9" y="6" width="2" height="2" fill="#d6fbff"/>
    <rect x="2" y="8" width="12" height="3" fill="#ff5c8a"/>
    <rect x="2" y="9" width="1" height="1" fill="#ffe66d"/><rect x="13" y="9" width="1" height="1" fill="#ffe66d"/>
    <rect x="2" y="11" width="12" height="1" fill="${O}"/>
    <rect x="4" y="11" width="2" height="2" fill="${O}"/><rect x="10" y="11" width="2" height="2" fill="${O}"/>`,
  '🚲': `
    <rect x="5" y="4" width="3" height="1" fill="${O}"/>
    <rect x="10" y="4" width="2" height="1" fill="${O}"/>
    <rect x="6" y="5" width="1" height="4" fill="#38bdf8"/>
    <rect x="10" y="5" width="1" height="4" fill="#38bdf8"/>
    <rect x="6" y="6" width="5" height="1" fill="#38bdf8"/>
    <rect x="5" y="8" width="5" height="1" fill="#2f69e4"/>
    <path fill="${O}" d="M2 9h3v1H2zm0 3h3v1H2zm-1-2h1v2H1zm4 0h1v2H5z"/>
    <path fill="${O}" d="M10 9h3v1h-3zm0 3h3v1h-3zm-1-2h1v2H9zm4 0h1v2h-1z"/>
    <rect x="3" y="10" width="1" height="2" fill="#e9ff6e"/><rect x="11" y="10" width="1" height="2" fill="#e9ff6e"/>`,
}

const activeSvg = computed(() => {
  if (props.symbol === '📷') return glyphs['📸']
  return glyphs[props.symbol] || `
    <path fill="#ffe66d" d="M7 2h2v3h3v2H9v3H7V7H4V5h3z"/>
    <rect x="7" y="5" width="2" height="2" fill="#ffffff"/>`
})
</script>

<template>
  <svg
    class="quiz-px-icon"
    :width="size"
    :height="size"
    viewBox="0 0 16 16"
    fill="none"
    shape-rendering="crispEdges"
    aria-hidden="true"
    focusable="false"
    v-html="activeSvg"
  />
</template>

<style scoped>
.quiz-px-icon {
  display: block;
  flex: none;
  image-rendering: pixelated;
  filter: drop-shadow(0 2px 0 rgba(24, 41, 82, 0.14));
  transition: transform 160ms cubic-bezier(0.22, 1, 0.36, 1);
}
</style>
