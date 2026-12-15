<script setup>
defineProps({ landmark: { type: String, required: true }, locked: Boolean })
</script>

<template>
  <svg class="landmark-glyph" viewBox="0 0 24 24" shape-rendering="crispEdges" aria-hidden="true">
    <g v-if="locked">
      <path fill="#555d78" d="M8 5h8v2h2v5h2v9H4v-9h2V7h2zm1 3v4h6V8z"/>
      <path fill="#e1dfeb" d="M11 14h2v2h-1v3h-1z"/>
    </g>
    <g v-else-if="landmark === 'hallasan'">
      <path fill="#a6c967" d="M1 20h22v2H1z"/>
      <path fill="#6e9d57" d="M2 20v-3h3v-3h3v-3h2V7h4v4h3v3h3v3h2v3z"/>
      <path fill="#f1eadb" d="M10 7h4v4h2v2h-4v-2H9V9h1z"/>
      <path fill="#436c53" d="M13 14h4v3h3v3h-7z"/>
    </g>
    <g v-else-if="landmark === 'namsan'">
      <path fill="#fbc675" d="M11 2h2v6h-2zM6 8h12v3H6z"/>
      <path fill="#d48154" d="M9 11h6v9h3v2H6v-2h3z"/>
      <path fill="#ffe2ae" d="M11 12h2v8h-2zM7 9h10v1H7z"/>
    </g>
    <g v-else-if="landmark === 'gwangan'">
      <path fill="#6fbad8" d="M1 20h7v1h5v-1h10v2H1z"/>
      <path fill="#fbc675" d="M5 6h2v11H5zM17 6h2v11h-2zM1 15h22v3H1z"/>
      <path fill="#fff0dc" d="M2 12h2v-2h2v2h3v2h6v-2h3v-2h2v2h2v2h-4v2H6v-2H2z"/>
    </g>
    <g v-else-if="landmark === 'palace' || landmark === 'village'">
      <path fill="#297984" d="M3 10h18v3H3zm2-3h14v3H5zM8 4h8v3H8z"/>
      <path fill="#e1a971" d="M5 13h14v7H5z"/>
      <path fill="#8c4f56" d="M7 13h2v7H7zm8 0h2v7h-2zm-5 2h4v5h-4z"/>
    </g>
    <g v-else-if="landmark === 'beach' || landmark === 'peak'">
      <path fill="#4ebdca" d="M2 16h20v6H2z"/>
      <path v-if="landmark === 'peak'" fill="#659f62" d="M4 17l5-8h7l5 8z"/>
      <path v-else fill="#f0c57e" d="M3 17h5v2h7v3H3zm11-9h5v2h3v3H11v-3h3zm2 5h1v6h-1z"/>
    </g>
    <g v-else>
      <path fill="#a6a6bc" d="M7 5h10v2h2v5h-2v8h2v2H5v-2h2v-8H5V7h2z"/>
      <path fill="#dedbe1" d="M7 7h10v4H7zM9 14h6v2H9z"/>
      <path fill="#575e76" d="M8 10h2v2H8zm6 0h2v2h-2zm-3 1h2v4h-2z"/>
    </g>
  </svg>
</template>
