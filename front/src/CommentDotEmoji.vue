<script setup>
defineProps({
  kind: { type: String, required: true },
  size: { type: Number, default: 24 },
})
</script>

<template>
  <svg
    class="dot-emoji"
    :width="size"
    :height="size"
    viewBox="0 0 12 12"
    shape-rendering="crispEdges"
    aria-hidden="true"
  >
    <!-- HAPPY: sunny pixel smile -->
    <template v-if="kind === 'happy'">
      <rect x="3" y="1" width="6" height="1" fill="#232946"/>
      <rect x="2" y="2" width="1" height="1" fill="#232946"/>
      <rect x="9" y="2" width="1" height="1" fill="#232946"/>
      <rect x="1" y="3" width="1" height="6" fill="#232946"/>
      <rect x="10" y="3" width="1" height="6" fill="#232946"/>
      <rect x="2" y="9" width="1" height="1" fill="#232946"/>
      <rect x="9" y="9" width="1" height="1" fill="#232946"/>
      <rect x="3" y="10" width="6" height="1" fill="#232946"/>
      <!-- Face fill -->
      <rect x="3" y="2" width="6" height="8" fill="#ffe156"/>
      <rect x="2" y="3" width="8" height="6" fill="#ffe156"/>
      <rect x="3" y="2" width="2" height="1" fill="#fff4a8"/>
      <!-- Happy ^ ^ eyes -->
      <rect x="3" y="4" width="2" height="1" fill="#232946"/>
      <rect x="3" y="5" width="1" height="1" fill="#232946"/>
      <rect x="7" y="4" width="2" height="1" fill="#232946"/>
      <rect x="8" y="5" width="1" height="1" fill="#232946"/>
      <!-- Rosy pixel cheeks -->
      <rect x="2" y="6" width="1" height="1" fill="#ff8fab"/>
      <rect x="9" y="6" width="1" height="1" fill="#ff8fab"/>
      <!-- Smile -->
      <rect x="4" y="7" width="1" height="1" fill="#232946"/>
      <rect x="5" y="8" width="2" height="1" fill="#232946"/>
      <rect x="7" y="7" width="1" height="1" fill="#232946"/>
    </template>

    <!-- LOVE: pink pixel heart eyes -->
    <template v-else-if="kind === 'love'">
      <rect x="3" y="1" width="6" height="1" fill="#3a1936"/>
      <rect x="2" y="2" width="1" height="1" fill="#3a1936"/>
      <rect x="9" y="2" width="1" height="1" fill="#3a1936"/>
      <rect x="1" y="3" width="1" height="6" fill="#3a1936"/>
      <rect x="10" y="3" width="1" height="6" fill="#3a1936"/>
      <rect x="2" y="9" width="1" height="1" fill="#3a1936"/>
      <rect x="9" y="9" width="1" height="1" fill="#3a1936"/>
      <rect x="3" y="10" width="6" height="1" fill="#3a1936"/>
      <!-- Face fill -->
      <rect x="3" y="2" width="6" height="8" fill="#ffd6e7"/>
      <rect x="2" y="3" width="8" height="6" fill="#ffd6e7"/>
      <rect x="3" y="2" width="2" height="1" fill="#fff0f6"/>
      <!-- Left heart eye -->
      <rect x="2" y="4" width="1" height="1" fill="#e11d74"/>
      <rect x="4" y="4" width="1" height="1" fill="#e11d74"/>
      <rect x="2" y="5" width="3" height="1" fill="#e11d74"/>
      <rect x="3" y="6" width="1" height="1" fill="#e11d74"/>
      <!-- Right heart eye -->
      <rect x="7" y="4" width="1" height="1" fill="#e11d74"/>
      <rect x="9" y="4" width="1" height="1" fill="#e11d74"/>
      <rect x="7" y="5" width="3" height="1" fill="#e11d74"/>
      <rect x="8" y="6" width="1" height="1" fill="#e11d74"/>
      <!-- Sweet smile -->
      <rect x="5" y="8" width="2" height="1" fill="#3a1936"/>
      <rect x="4" y="7" width="1" height="1" fill="#ff7aa8"/>
      <rect x="7" y="7" width="1" height="1" fill="#ff7aa8"/>
    </template>

    <!-- WOW: sky-blue surprised pixel face -->
    <template v-else-if="kind === 'wow'">
      <rect x="3" y="1" width="6" height="1" fill="#16305c"/>
      <rect x="2" y="2" width="1" height="1" fill="#16305c"/>
      <rect x="9" y="2" width="1" height="1" fill="#16305c"/>
      <rect x="1" y="3" width="1" height="6" fill="#16305c"/>
      <rect x="10" y="3" width="1" height="6" fill="#16305c"/>
      <rect x="2" y="9" width="1" height="1" fill="#16305c"/>
      <rect x="9" y="9" width="1" height="1" fill="#16305c"/>
      <rect x="3" y="10" width="6" height="1" fill="#16305c"/>
      <!-- Face fill -->
      <rect x="3" y="2" width="6" height="8" fill="#bae6fd"/>
      <rect x="2" y="3" width="8" height="6" fill="#bae6fd"/>
      <rect x="3" y="2" width="2" height="1" fill="#eef9ff"/>
      <!-- Wide eyes with pixel shine -->
      <rect x="3" y="4" width="2" height="2" fill="#16305c"/>
      <rect x="3" y="4" width="1" height="1" fill="#ffffff"/>
      <rect x="7" y="4" width="2" height="2" fill="#16305c"/>
      <rect x="7" y="4" width="1" height="1" fill="#ffffff"/>
      <!-- O mouth -->
      <rect x="5" y="7" width="2" height="2" fill="#16305c"/>
      <rect x="5" y="7" width="1" height="1" fill="#38bdf8"/>
    </template>

    <!-- THINK: lavender curious pixel face -->
    <template v-else-if="kind === 'think'">
      <rect x="3" y="1" width="6" height="1" fill="#2e1a47"/>
      <rect x="2" y="2" width="1" height="1" fill="#2e1a47"/>
      <rect x="9" y="2" width="1" height="1" fill="#2e1a47"/>
      <rect x="1" y="3" width="1" height="6" fill="#2e1a47"/>
      <rect x="10" y="3" width="1" height="6" fill="#2e1a47"/>
      <rect x="2" y="9" width="1" height="1" fill="#2e1a47"/>
      <rect x="9" y="9" width="1" height="1" fill="#2e1a47"/>
      <rect x="3" y="10" width="6" height="1" fill="#2e1a47"/>
      <!-- Face fill -->
      <rect x="3" y="2" width="6" height="8" fill="#e9d5ff"/>
      <rect x="2" y="3" width="8" height="6" fill="#e9d5ff"/>
      <rect x="3" y="2" width="2" height="1" fill="#f7efff"/>
      <!-- Raised brow & side-glancing eyes -->
      <rect x="3" y="3" width="2" height="1" fill="#6d28d9"/>
      <rect x="4" y="5" width="1" height="1" fill="#2e1a47"/>
      <rect x="8" y="5" width="1" height="1" fill="#2e1a47"/>
      <rect x="3" y="5" width="1" height="1" fill="#ffffff"/>
      <rect x="7" y="5" width="1" height="1" fill="#ffffff"/>
      <!-- Tilted thinking mouth -->
      <rect x="4" y="8" width="2" height="1" fill="#2e1a47"/>
      <rect x="6" y="7" width="2" height="1" fill="#2e1a47"/>
    </template>

    <!-- COOL: TRIPBIT lime shades pixel face -->
    <template v-else>
      <rect x="3" y="1" width="6" height="1" fill="#1e293b"/>
      <rect x="2" y="2" width="1" height="1" fill="#1e293b"/>
      <rect x="9" y="2" width="1" height="1" fill="#1e293b"/>
      <rect x="1" y="3" width="1" height="6" fill="#1e293b"/>
      <rect x="10" y="3" width="1" height="6" fill="#1e293b"/>
      <rect x="2" y="9" width="1" height="1" fill="#1e293b"/>
      <rect x="9" y="9" width="1" height="1" fill="#1e293b"/>
      <rect x="3" y="10" width="6" height="1" fill="#1e293b"/>
      <!-- Face fill -->
      <rect x="3" y="2" width="6" height="8" fill="#e2ff6e"/>
      <rect x="2" y="3" width="8" height="6" fill="#e2ff6e"/>
      <rect x="3" y="2" width="2" height="1" fill="#f6ffc2"/>
      <!-- Pixel sunglasses -->
      <rect x="2" y="4" width="8" height="1" fill="#0f172a"/>
      <rect x="2" y="5" width="3" height="1" fill="#0f172a"/>
      <rect x="7" y="5" width="3" height="1" fill="#0f172a"/>
      <rect x="3" y="4" width="1" height="1" fill="#ffffff"/>
      <rect x="8" y="4" width="1" height="1" fill="#ffffff"/>
      <!-- Confident smirk -->
      <rect x="4" y="8" width="3" height="1" fill="#1e293b"/>
      <rect x="7" y="7" width="1" height="1" fill="#1e293b"/>
    </template>
  </svg>
</template>

<style scoped>
.dot-emoji {
  display: inline-block;
  flex: none;
  image-rendering: pixelated;
}
</style>
