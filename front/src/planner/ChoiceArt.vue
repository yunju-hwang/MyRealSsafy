<script setup>
defineProps({ symbol: { type: String, required: true }, tone: { type: Number, default: 0 } })
</script>

<template>
  <span class="tp-art" :data-tone="tone % 5" aria-hidden="true">
    <span class="tp-art-cloud"></span><span class="tp-art-base"></span><span class="tp-art-object">{{ symbol }}</span>
  </span>
</template>
