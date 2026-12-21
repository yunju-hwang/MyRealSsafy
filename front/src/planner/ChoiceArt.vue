<script setup>
defineProps({ symbol: { type: String, required: true }, tone: { type: Number, default: 0 } })
</script>

<template>
  <span class="tp-art" :data-tone="tone % 5" aria-hidden="true">
    <span class="tp-art-object">{{ symbol }}</span>
  </span>
</template>

<style scoped>
.tp-art {
  flex: none;
  display: inline-grid;
  place-items: center;
  width: var(--choice-art-size, 34px);
  height: var(--choice-art-size, 34px);
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-50);
  box-shadow: var(--os-bevel);
  line-height: 1;
}

.tp-art[data-tone='0'] {
  background: var(--os-sky-100);
  border-color: var(--os-sky-300);
}

.tp-art[data-tone='1'] {
  background: var(--os-mint-soft);
  border-color: #a9dcd0;
}

.tp-art[data-tone='2'] {
  background: var(--os-sun-soft);
  border-color: #ebd08c;
}

.tp-art[data-tone='3'] {
  background: var(--os-lilac-soft);
  border-color: #cbc4f5;
}

.tp-art[data-tone='4'] {
  background: var(--os-grass-soft);
  border-color: #b5dcb3;
}

.tp-art-object {
  font-size: calc(var(--choice-art-size, 34px) * 0.54);
  line-height: 1;
}
</style>
