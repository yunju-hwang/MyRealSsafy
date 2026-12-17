<script setup>
import SpaceFolderArt from './SpaceFolderArt.vue'
import CuteTrashBin from './CuteTrashBin.vue'
const folders = [
  { label: '내 여행', to: { path: '/trips', query: { view: 'folders' } }, motif: 'planet' },
  { label: '여행 기록', to: '/records', motif: 'orbit' },
  { label: '수집한 랜드마크', to: '/collection', motif: 'constellation' },
]
</script>

<template>
  <section class="desktop-folders" aria-labelledby="desktop-title">
    <h1 id="desktop-title" class="site-sr-only">My desktop</h1>
    <ul class="desktop-folder-grid">
      <li v-for="{ label, to, motif } in folders" :key="label">
        <RouterLink class="desktop-folder" :to="to">
          <SpaceFolderArt :motif="motif"/>
          <span class="desktop-folder-label">{{ label }}</span>
        </RouterLink>
      </li>
    </ul>
    <CuteTrashBin context-label="항목"/>
  </section>
</template>

<style scoped>
.desktop-folders {
  width: min(100%, 760px);
  margin-inline: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: clamp(16px, 3vw, 32px) clamp(12px, 3vw, 24px);
}

.desktop-folder-grid {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  justify-items: center;
  align-items: stretch;
  gap: clamp(18px, 3.2vw, 40px);
  padding: 0;
  margin: 0 auto;
  list-style: none;
}

.desktop-folder-grid > li {
  width: 100%;
  display: flex;
  justify-content: center;
}

.desktop-folder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  width: 100%;
  height: 100%;
  padding: 26px 14px 20px;
  border: 1px solid transparent;
  border-radius: 22px;
  background: transparent;
  text-align: center;
  text-decoration: none;
  transition: transform 0.26s cubic-bezier(0.22, 1, 0.36, 1), background 0.24s ease, border-color 0.24s ease, box-shadow 0.24s ease;
}

.desktop-folder :deep(.desktop-folder-art) {
  width: min(100%, 174px);
}

.desktop-folder:hover,
.desktop-folder:focus-visible {
  transform: translateY(-5px);
  border-color: transparent;
  background: transparent;
  box-shadow: none;
  filter: brightness(1.04);
  outline: none;
}

.desktop-folder:hover :deep(.desktop-folder-art) {
  transform: scale(1.035);
}

.desktop-folder-label {
  color: #1c3154;
  font-size: clamp(.92rem, 1.35vw, 1.04rem);
  font-weight: 700;
  letter-spacing: -0.015em;
  overflow-wrap: anywhere;
  transition: color 0.22s ease;
}

.desktop-folder:hover .desktop-folder-label,
.desktop-folder:focus-visible .desktop-folder-label {
  color: #0e2244;
}

@media (max-width: 640px) {
  .desktop-folder-grid {
    grid-template-columns: minmax(0, 1fr);
    max-width: 220px;
  }
}
</style>
