<script setup>
/**
 * TRIPBIT OS icon set — Crisp Pixel-Art Retro Icons (32×32) + Clean Control Glyphs (16×16).
 * Includes Y2K cyber-aqua & pixel-sprite motifs (pixel cat, pixel speech bubbles, iridescent CD,
 * classic globe+magnifier, pixel folder, rocket trash bin, starburst logo).
 */
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, required: true },
  size: { type: [Number, String], default: 32 },
  label: { type: String, default: '' },
})

const K = '#14264f'
const app = {
  computer: `
    <g shape-rendering="crispEdges">
      <rect x="4" y="3" width="24" height="17" fill="${K}"/>
      <rect x="5" y="4" width="22" height="15" fill="#eaf3ff"/>
      <rect x="6" y="5" width="20" height="12" fill="${K}"/>
      <rect x="7" y="6" width="18" height="10" fill="#4692ff"/>
      <rect x="8" y="7" width="8" height="3" fill="#9ee5ff"/>
      <rect x="19" y="7" width="3" height="3" fill="#e9ff6e"/>
      <rect x="7" y="13" width="18" height="3" fill="#63e0ff"/>
      <rect x="2" y="21" width="28" height="7" fill="${K}"/>
      <rect x="3" y="22" width="26" height="5" fill="#d9e8ff"/>
      <rect x="3" y="22" width="26" height="1" fill="#ffffff"/>
      <rect x="5" y="24" width="3" height="2" fill="#e9ff6e"/>
      <rect x="18" y="24" width="9" height="1" fill="${K}"/>
      <rect x="12" y="20" width="8" height="2" fill="#8fb8f5"/>
    </g>`,

  folder: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M3 6h10v2h2v2h14v17H3z"/>
      <path fill="#f1ff87" d="M4 7h8v2h2v2h14v15H4z"/>
      <rect x="4" y="11" width="24" height="1" fill="${K}"/>
      <rect x="4" y="12" width="24" height="2" fill="#ffffff"/>
      <rect x="4" y="24" width="24" height="2" fill="#c7e83a"/>
      <rect x="26" y="12" width="2" height="14" fill="#c7e83a"/>
    </g>`,

  'folder-open': `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M3 6h10v2h2v2h12v4h3v2l-3 11H3z"/>
      <path fill="#d7f553" d="M4 7h8v2h2v2h12v3H8v11H4z"/>
      <path fill="#f3ff99" d="M7 15h21l-2 11H5z"/>
      <rect x="7" y="15" width="21" height="2" fill="#ffffff"/>
    </g>`,

  explorer: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M10 3h9v2h3v3h2v9h-2v3h-3v2h-9v-2H7v-3H5V8h2V5h3z"/>
      <path fill="#2f74f2" d="M10 4h9v2h3v3h1v8h-1v3h-3v1h-9v-1H7v-3H6V9h1V6h3z"/>
      <path fill="#7ee1ff" d="M10 5h5v2h-3v2H8V6h2z"/>
      <path fill="#b7ff66" d="M12 6h5v2h3v3h-3v2h-3v-2h-2zm-4 6h4v4h3v3h-4v-2H8z"/>
      <rect x="17" y="15" width="7" height="7" fill="${K}"/>
      <rect x="18" y="16" width="5" height="5" fill="#d3f7ff"/>
      <rect x="19" y="17" width="2" height="2" fill="#ffffff"/>
      <path fill="${K}" d="M23 21h3v2h2v2h2v3h-3v-2h-2v-2h-2z"/>
      <path fill="#f05a78" d="M24 22h2v2h2v2h1v1h-2v-2h-2v-2h-1z"/>
    </g>`,

  planner: `
    <g shape-rendering="crispEdges">
      <rect x="3" y="8" width="17" height="20" fill="${K}"/>
      <rect x="4" y="9" width="15" height="18" fill="#ffffff"/>
      <rect x="4" y="9" width="15" height="3" fill="#2f69e4"/>
      <rect x="6" y="14" width="9" height="2" fill="#70b6ff"/>
      <rect x="6" y="18" width="7" height="2" fill="#9ccaff"/>
      <rect x="6" y="22" width="10" height="2" fill="#e9ff6e"/>
      <path fill="${K}" d="M22 3h6v6h-2v3h-2v3h-3v2h-4v-4h2v-3h3V7h2z"/>
      <path fill="#ffffff" d="M23 4h4v4h-2v3h-2v3h-3v1h-2v-2h2v-3h3V7h2z"/>
      <rect x="23" y="6" width="2" height="2" fill="#38c9f5"/>
      <rect x="14" y="13" width="3" height="3" fill="#f05a78"/>
      <rect x="13" y="16" width="3" height="3" fill="#e9ff6e"/>
    </g>`,

  persona: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M10 4h12v2h3v3h2v12h-2v3h-3v2H10v-2H7v-3H5V9h2V6h3z"/>
      <path fill="#e3f0ff" d="M10 5h12v2h3v3h1v10h-1v3h-3v1H10v-1H7v-3H6V10h1V7h3z"/>
      <rect x="10" y="6" width="4" height="4" fill="#5ce8ff"/>
      <rect x="14" y="6" width="4" height="3" fill="#b49aff"/>
      <rect x="18" y="18" width="5" height="4" fill="#9eff72"/>
      <rect x="15" y="20" width="4" height="3" fill="#f2ff7a"/>
      <rect x="13" y="12" width="6" height="6" fill="${K}"/>
      <rect x="14" y="13" width="4" height="4" fill="#ffffff"/>
      <path fill="${K}" d="M23 3h2v2h2v2h-2v2h-2V7h-2V5h2z"/>
      <rect x="23" y="5" width="2" height="2" fill="#e9ff6e"/>
    </g>`,

  documents: `
    <g shape-rendering="crispEdges">
      <rect x="8" y="3" width="18" height="22" fill="${K}"/>
      <rect x="9" y="4" width="16" height="20" fill="#e3f1ff"/>
      <rect x="5" y="7" width="18" height="22" fill="${K}"/>
      <rect x="6" y="8" width="16" height="20" fill="#ffffff"/>
      <rect x="6" y="8" width="16" height="4" fill="#2f69e4"/>
      <rect x="8" y="9" width="2" height="2" fill="#e9ff6e"/>
      <rect x="18" y="9" width="2" height="2" fill="#ffffff"/>
      <rect x="8" y="14" width="3" height="3" fill="#e9ff6e"/>
      <rect x="13" y="14" width="3" height="3" fill="#70b6ff"/>
      <rect x="18" y="14" width="2" height="3" fill="#70b6ff"/>
      <rect x="8" y="19" width="3" height="3" fill="#70b6ff"/>
      <rect x="13" y="19" width="3" height="3" fill="#38c9f5"/>
      <rect x="8" y="24" width="10" height="2" fill="#d5e8ff"/>
    </g>`,

  collection: `
    <g shape-rendering="crispEdges">
      <rect x="4" y="4" width="24" height="24" fill="${K}"/>
      <rect x="5" y="5" width="22" height="22" fill="#f2f9ff"/>
      <rect x="5" y="12" width="22" height="1" fill="${K}"/>
      <rect x="5" y="19" width="22" height="1" fill="${K}"/>
      <rect x="12" y="5" width="1" height="22" fill="${K}"/>
      <rect x="19" y="5" width="1" height="22" fill="${K}"/>
      <rect x="7" y="7" width="4" height="4" fill="#e9ff6e"/>
      <rect x="14" y="7" width="4" height="4" fill="#38c9f5"/>
      <rect x="21" y="7" width="4" height="4" fill="#a78bfa"/>
      <rect x="7" y="14" width="4" height="4" fill="#2f69e4"/>
      <rect x="14" y="14" width="4" height="4" fill="#f05a78"/>
      <rect x="21" y="21" width="4" height="4" fill="#5ce8ff"/>
    </g>`,

  island: `
    <g shape-rendering="crispEdges">
      <rect x="2" y="21" width="28" height="7" fill="#38c9f5"/>
      <rect x="4" y="23" width="7" height="1" fill="#ffffff"/>
      <rect x="17" y="25" width="9" height="1" fill="#ffffff"/>
      <path fill="${K}" d="M8 16h16v2h2v4H6v-4h2z"/>
      <path fill="#f4ff99" d="M9 17h14v2h2v2H7v-2h2z"/>
      <rect x="15" y="9" width="2" height="9" fill="${K}"/>
      <path fill="${K}" d="M9 6h14v4H9z"/>
      <rect x="10" y="7" width="12" height="2" fill="#5ce89c"/>
      <rect x="12" y="5" width="8" height="2" fill="#a2ff7a"/>
    </g>`,

  records: `
    <g shape-rendering="crispEdges">
      <rect x="5" y="3" width="21" height="26" fill="${K}"/>
      <rect x="6" y="4" width="4" height="24" fill="#2f69e4"/>
      <rect x="10" y="4" width="15" height="24" fill="#ffffff"/>
      <rect x="12" y="8" width="10" height="2" fill="#7eb4ff"/>
      <rect x="12" y="12" width="8" height="2" fill="#e9ff6e"/>
      <rect x="15" y="16" width="6" height="6" fill="${K}"/>
      <rect x="16" y="17" width="4" height="4" fill="#f05a78"/>
      <rect x="17" y="18" width="2" height="2" fill="#ffffff"/>
      <rect x="17" y="22" width="2" height="4" fill="${K}"/>
    </g>`,

  community: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M4 5h18v2h2v10h-2v2h-9v2h-2v2H9v-4H4v-2H2V7h2z"/>
      <path fill="#f4ff9c" d="M4 7h18v10H9v3H8v-3H4z"/>
      <rect x="7" y="11" width="2" height="2" fill="#f05a78"/>
      <rect x="11" y="11" width="2" height="2" fill="#2f69e4"/>
      <rect x="15" y="11" width="2" height="2" fill="${K}"/>
      <path fill="${K}" d="M16 15h12v2h2v8h-2v2h-3v2h-2v-2h-7v-2h-2v-8h2z"/>
      <path fill="#ffffff" d="M16 17h12v8H16z"/>
      <rect x="19" y="20" width="2" height="2" fill="#2f69e4"/>
      <rect x="23" y="20" width="2" height="2" fill="#38c9f5"/>
    </g>`,

  /* Pixel cat-robot buddy (blending user's pixel cat + TRIPBOT!) */
  assistant: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M6 5h3v3h2v2h10V8h2V5h3v17h-2v3H8v-3H6z"/>
      <path fill="#ffffff" d="M7 7h2v3h2v1h10v-1h2V7h2v14h-2v3H9v-3H7z"/>
      <rect x="9" y="12" width="14" height="7" fill="${K}"/>
      <rect x="11" y="14" width="2" height="3" fill="#e9ff6e"/>
      <rect x="19" y="14" width="2" height="3" fill="#e9ff6e"/>
      <rect x="14" y="16" width="4" height="1" fill="#5ce8ff"/>
      <rect x="8" y="20" width="2" height="1" fill="#ff9eb5"/>
      <rect x="22" y="20" width="2" height="1" fill="#ff9eb5"/>
    </g>`,

  /* Cute black pixel cat sprite (direct nod to sample 1!) */
  'pixel-cat': `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M10 6h2v6h2v-3h2v2h6V9h2v3h1v8h-2v2h2v3h-3v-2h-2v3h-3v-3h-3v2h-3v-2H8v3H6v-5h2v-5h2z"/>
      <rect x="17" y="13" width="2" height="3" fill="#ffffff"/>
      <rect x="21" y="13" width="2" height="3" fill="#ffffff"/>
    </g>`,

  account: `
    <g shape-rendering="crispEdges">
      <rect x="3" y="5" width="26" height="22" fill="${K}"/>
      <rect x="4" y="6" width="24" height="20" fill="#ffffff"/>
      <rect x="4" y="6" width="24" height="4" fill="#2f69e4"/>
      <rect x="7" y="12" width="6" height="6" fill="#70b6ff"/>
      <rect x="6" y="19" width="8" height="5" fill="#2f69e4"/>
      <rect x="17" y="13" width="8" height="2" fill="#e9ff6e"/>
      <rect x="17" y="17" width="6" height="2" fill="#87b8ff"/>
      <rect x="17" y="21" width="8" height="2" fill="#d5e8ff"/>
    </g>`,

  admin: `
    <g shape-rendering="crispEdges">
      <rect x="3" y="4" width="26" height="24" fill="${K}"/>
      <rect x="4" y="5" width="24" height="22" fill="#ffffff"/>
      <rect x="4" y="5" width="24" height="4" fill="#2f69e4"/>
      <rect x="7" y="17" width="4" height="7" fill="#70b6ff"/>
      <rect x="14" y="12" width="4" height="12" fill="#2f69e4"/>
      <rect x="21" y="14" width="4" height="10" fill="#d7f544"/>
    </g>`,

  key: `
    <g shape-rendering="crispEdges">
      <rect x="4" y="10" width="11" height="11" fill="${K}"/>
      <rect x="5" y="11" width="9" height="9" fill="#e9ff6e"/>
      <rect x="7" y="13" width="4" height="4" fill="#ffffff"/>
      <rect x="15" y="14" width="13" height="4" fill="${K}"/>
      <rect x="15" y="15" width="12" height="2" fill="#e9ff6e"/>
      <rect x="22" y="18" width="2" height="3" fill="${K}"/>
      <rect x="26" y="18" width="2" height="3" fill="${K}"/>
    </g>`,

  'trash-rocket': `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M14 2h4v2h2v3h2v4h2v15h-2v2H10v-2H8V11h2V7h2V4h2z"/>
      <path fill="#ffffff" d="M14 4h4v3h2v3h-8V7h2z"/>
      <rect x="15" y="6" width="2" height="2" fill="#38c9f5"/>
      <rect x="9" y="10" width="14" height="2" fill="#f05a78"/>
      <rect x="10" y="12" width="12" height="13" fill="#e7f3ff"/>
      <rect x="12" y="14" width="2" height="9" fill="#70b6ff"/>
      <rect x="15" y="14" width="2" height="9" fill="#70b6ff"/>
      <rect x="18" y="14" width="2" height="9" fill="#70b6ff"/>
      <rect x="6" y="18" width="3" height="6" fill="#f05a78"/>
      <rect x="23" y="18" width="3" height="6" fill="#f05a78"/>
      <rect x="13" y="26" width="6" height="3" fill="#e9ff6e"/>
    </g>`,

  desktop: `
    <g shape-rendering="crispEdges">
      <rect x="3" y="5" width="26" height="21" fill="${K}"/>
      <rect x="4" y="6" width="24" height="19" fill="#73c6ff"/>
      <rect x="4" y="18" width="24" height="7" fill="#d9ff73"/>
      <rect x="6" y="8" width="4" height="4" fill="#ffffff"/>
      <rect x="6" y="13" width="4" height="4" fill="#f4ff9c"/>
      <rect x="14" y="9" width="11" height="8" fill="#ffffff"/>
      <rect x="14" y="9" width="11" height="2" fill="#2f69e4"/>
    </g>`,

  notfound: `
    <g shape-rendering="crispEdges">
      <rect x="3" y="5" width="26" height="22" fill="${K}"/>
      <rect x="4" y="6" width="24" height="20" fill="#ffffff"/>
      <rect x="4" y="6" width="24" height="4" fill="#f05a78"/>
      <path fill="#f05a78" d="M12 13h2v2h4v-2h2v2h-2v2h-2v2h2v2h2v2h-2v-2h-4v2h-2v-2h2v-2h2v-2h-2v-2h-2z"/>
    </g>`,

  /* Pixel Starburst Logo (cosmic TRIPBIT OS mark) */
  logo: `
    <g shape-rendering="crispEdges">
      <path fill="${K}" d="M14 2h4v6h2v2h2v2h8v4h-8v2h-2v2h-2v8h-4v-8h-2v-2h-2v-2H2v-4h8v-2h2v-2h2z"/>
      <path fill="#e9ff6e" d="M15 4h2v7h2v2h9v2h-9v2h-2v9h-2v-9h-2v-2H4v-2h9v-2h2z"/>
      <rect x="14" y="14" width="4" height="4" fill="#ffffff"/>
    </g>`,
}

const glyph = {
  search: '<circle cx="7" cy="7" r="4.5"/><path d="m10.5 10.5 3.5 3.5"/>',
  close: '<path d="m4 4 8 8m0-8-8 8"/>',
  minimize: '<path d="M4 12h8"/>',
  maximize: '<rect x="3.5" y="3.5" width="9" height="9"/><path d="M3.5 5.5h9"/>',
  restore: '<rect x="3.5" y="6" width="7" height="6.5"/><path d="M6 6V3.5h6.5V10H10.5"/>',
  back: '<path d="M10 3.5 5.5 8l4.5 4.5"/>',
  forward: '<path d="m6 3.5 4.5 4.5L6 12.5"/>',
  up: '<path d="M8 13V3.5M4 7.5l4-4 4 4"/>',
  home: '<path d="M2.5 7.5 8 3l5.5 4.5"/><path d="M4 6.5V13h3V9.5h2V13h3V6.5"/>',
  refresh: '<path d="M13 8a5 5 0 1 1-1.5-3.6M13 2.5V5h-2.5"/>',
  plus: '<path d="M8 3v10M3 8h10"/>',
  check: '<path d="m3 8.5 3.2 3L13 4.5"/>',
  chevron: '<path d="m6 4 4 4-4 4"/>',
  'chevron-down': '<path d="m4 6 4 4 4-4"/>',
  'chevron-up': '<path d="m4 10 4-4 4 4"/>',
  pin: '<path d="M8 14.5s4.5-3.9 4.5-7.5a4.5 4.5 0 0 0-9 0c0 3.6 4.5 7.5 4.5 7.5Z"/><circle cx="8" cy="7" r="1.6"/>',
  calendar: '<rect x="2.5" y="3.5" width="11" height="10" rx="1"/><path d="M2.5 6.5h11M5.5 2v3M10.5 2v3"/>',
  user: '<circle cx="8" cy="5.5" r="2.8"/><path d="M2.8 14c.6-3 2.7-4.5 5.2-4.5s4.6 1.5 5.2 4.5"/>',
  power: '<path d="M8 2v6M4.6 4.2a5 5 0 1 0 6.8 0"/>',
  info: '<circle cx="8" cy="8" r="6"/><path d="M8 7.2V11M8 5v.2"/>',
  help: '<circle cx="8" cy="8" r="6"/><path d="M6.3 6.3a1.8 1.8 0 1 1 2.5 1.7c-.6.3-.8.7-.8 1.3M8 11.3v.2"/>',
  star: '<path d="m8 2.5 1.7 3.5 3.8.5-2.8 2.7.7 3.8L8 11.2 4.6 13l.7-3.8-2.8-2.7 3.8-.5Z"/>',
  heart: '<path d="M8 13.5S2.5 10.2 2.5 6.2A2.8 2.8 0 0 1 8 4.8a2.8 2.8 0 0 1 5.5 1.4c0 4-5.5 7.3-5.5 7.3Z"/>',
  trash: '<path d="M3 4.5h10M6.5 4.5V3h3v1.5M4.5 4.5l.7 9h5.6l.7-9"/>',
  edit: '<path d="m10.5 3 2.5 2.5-7 7H3.5V10Z"/>',
  grid: '<rect x="2.5" y="2.5" width="4.5" height="4.5"/><rect x="9" y="2.5" width="4.5" height="4.5"/><rect x="2.5" y="9" width="4.5" height="4.5"/><rect x="9" y="9" width="4.5" height="4.5"/>',
  list: '<path d="M5.5 4h8M5.5 8h8M5.5 12h8M2.5 4h.5M2.5 8h.5M2.5 12h.5"/>',
  map: '<path d="m2.5 4 3.5-1.5 4 1.5 3.5-1.5v9.5L10 13.5 6 12l-3.5 1.5Z"/><path d="M6 2.5V12M10 4v9.5"/>',
  send: '<path d="m2.5 8 11-5-4 11-2-4.5Z"/><path d="m7.5 9.5 3-3"/>',
  sparkle: '<path d="M8 1.5v3.5M8 11v3.5M1.5 8H5M11 8h3.5M3.8 3.8l2 2M10.2 10.2l2 2M3.8 12.2l2-2M10.2 5.8l2-2"/>',
  bell: '<path d="M4 11V7.5a4 4 0 0 1 8 0V11l1 1.5H3Z"/><path d="M6.5 14h3"/>',
  menu: '<path d="M2.5 4h11M2.5 8h11M2.5 12h11"/>',
  location: '<circle cx="8" cy="8" r="4.5"/><circle cx="8" cy="8" r="1.2"/><path d="M8 1.5v2M8 12.5v2M1.5 8h2M12.5 8h2"/>',
  share: '<circle cx="4" cy="8" r="1.8"/><circle cx="12" cy="4" r="1.8"/><circle cx="12" cy="12" r="1.8"/><path d="m5.6 7.1 4.8-2.3M5.6 8.9l4.8 2.3"/>',
  download: '<path d="M8 2.5v8M4.5 7 8 10.5 11.5 7M3 13.5h10"/>',
  lock: '<rect x="3.5" y="7" width="9" height="6.5" rx="1"/><path d="M5.5 7V5a2.5 2.5 0 0 1 5 0v2"/>',
  filter: '<path d="M2.5 3.5h11L9.5 8.5v4l-3 1.5v-5.5Z"/>',
  drag: '<path d="M6 4h.01M10 4h.01M6 8h.01M10 8h.01M6 12h.01M10 12h.01"/>',
  clock: '<circle cx="8" cy="8" r="6"/><path d="M8 4.5V8l2.5 1.5"/>',
  route: '<circle cx="4" cy="12" r="1.8"/><circle cx="12" cy="4" r="1.8"/><path d="M5.8 12H10a2 2 0 0 0 0-4H6a2 2 0 0 1 0-4h4.2"/>',
}

const isApp = computed(() => props.name in app)
const markup = computed(() => (isApp.value ? app[props.name] : glyph[props.name]) ?? glyph.info)
</script>

<template>
  <svg
    class="os-icon"
    :class="isApp ? 'os-icon--app' : 'os-icon--glyph'"
    :width="size" :height="size"
    :viewBox="isApp ? '0 0 32 32' : '0 0 16 16'"
    fill="none"
    :stroke="isApp ? undefined : 'currentColor'"
    :stroke-width="isApp ? undefined : 1.7"
    stroke-linecap="round" stroke-linejoin="round"
    :role="label ? 'img' : undefined"
    :aria-label="label || undefined"
    :aria-hidden="label ? undefined : 'true'"
    focusable="false"
  >
    <g v-html="markup"/>
  </svg>
</template>

<style scoped>
.os-icon { flex: none; display: inline-block; vertical-align: middle; }
</style>
