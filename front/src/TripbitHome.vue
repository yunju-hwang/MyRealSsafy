<script setup>
import OrbitalScene from './OrbitalScene.vue'

defineEmits(['open-chat'])
</script>

<template>
  <div class="tripbit-home tripbit-home-interactive">
    <OrbitalScene @open-chat="$emit('open-chat')"/>
  </div>
</template>
