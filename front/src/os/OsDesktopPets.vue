<script setup>
import { ref } from 'vue'
import { useOsTheme } from './theme'
import OsPixelSprites from './OsPixelSprites.vue'

const theme = useOsTheme()

const catMoods = [
  { mood: 'heart', text: '오늘 어디로 떠날까?' },
  { mood: 'music', text: '물결 소리 좋다~ ♪' },
  { mood: 'question', text: 'AI 플래너 열어볼래?' },
  { mood: 'smile', text: '냐옹! 여행 준비 완료' },
]
const ghostMoods = [
  { mood: 'spark', text: '별빛 따라 여행 중…' },
  { mood: 'zzz', text: '여유로운 힐링 코스 어때?' },
  { mood: 'bang', text: '랜드마크 수집하러 가자!' },
  { mood: 'dots', text: '우주 테마도 눌러봐!' },
]

const catIdx = ref(0)
const ghostIdx = ref(0)
const catTalking = ref(false)
const ghostTalking = ref(false)
let catTimer = null
let ghostTimer = null

function pokeCat() {
  catIdx.value = (catIdx.value + 1) % catMoods.length
  catTalking.value = true
  clearTimeout(catTimer)
  catTimer = setTimeout(() => { catTalking.value = false }, 3000)
}

function pokeGhost() {
  ghostIdx.value = (ghostIdx.value + 1) % ghostMoods.length
  ghostTalking.value = true
  clearTimeout(ghostTimer)
  ghostTimer = setTimeout(() => { ghostTalking.value = false }, 3000)
}
</script>

<template>
  <div v-if="theme.petsVisible" class="os-pets" aria-label="데스크톱 픽셀 펫">
    <!-- Pixel Black Cat -->
    <button
      type="button"
      class="os-pet os-pet--cat"
      title="픽셀 고양이와 인사하기"
      aria-label="픽셀 고양이와 인사하기"
      @click="pokeCat"
    >
      <span v-if="catTalking" class="os-pet__say">
        <OsPixelSprites kind="bubble" :mood="catMoods[catIdx].mood" :size="22"/>
        <span>{{ catMoods[catIdx].text }}</span>
      </span>
      <OsPixelSprites kind="cat" :size="38"/>
    </button>

    <!-- Floating Pixel Ghost -->
    <button
      type="button"
      class="os-pet os-pet--ghost"
      title="픽셀 유령과 인사하기"
      aria-label="픽셀 유령과 인사하기"
      @click="pokeGhost"
    >
      <span v-if="ghostTalking" class="os-pet__say">
        <OsPixelSprites kind="bubble" :mood="ghostMoods[ghostIdx].mood === 'spark' ? 'heart' : ghostMoods[ghostIdx].mood" :size="22"/>
        <span>{{ ghostMoods[ghostIdx].text }}</span>
      </span>
      <OsPixelSprites kind="ghost" :size="38"/>
    </button>
  </div>
</template>

<style scoped>
.os-pets {
  position: fixed;
  left: 18px;
  bottom: calc(var(--os-dock-h) + 12px);
  z-index: 540;
  display: flex;
  align-items: flex-end;
  gap: 8px;
  pointer-events: none;
}

.os-pet {
  pointer-events: auto;
  position: relative;
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  padding: 2px;
  border: 0;
  background: transparent;
  filter: drop-shadow(0 3px 4px rgba(17, 34, 71, .22));
  transition: transform 140ms var(--os-ease);
}
.os-pet:hover { transform: translateY(-4px) scale(1.06); }
.os-pet:active { transform: translateY(0) scale(.95); }

.os-pet--cat { animation: pet-hop 5.5s ease-in-out infinite; }

.os-pet__say {
  position: absolute;
  bottom: calc(100% + 4px);
  left: 0;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 8px;
  border: 1.5px solid var(--os-line-dark);
  border-radius: 6px;
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: 2px 2px 0 rgba(17, 34, 71, .2);
}

@keyframes pet-hop {
  0%, 88%, 100% { transform: translateY(0); }
  92% { transform: translateY(-5px); }
  96% { transform: translateY(0); }
}

@media (max-width: 760px) {
  .os-pets { display: none; }
}
</style>
