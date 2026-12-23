<script setup>
import { ref } from 'vue'
import { useOsTheme } from './theme'
import { useAudioStore } from '../stores/audio'
import OsPixelSprites from './OsPixelSprites.vue'

const theme = useOsTheme()
const audio = useAudioStore()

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
  audio.playSfx('pluck')
  catIdx.value = (catIdx.value + 1) % catMoods.length
  catTalking.value = true
  clearTimeout(catTimer)
  catTimer = setTimeout(() => { catTalking.value = false }, 3000)
}

function pokeGhost() {
  audio.playSfx('pluck')
  ghostIdx.value = (ghostIdx.value + 1) % ghostMoods.length
  ghostTalking.value = true
  clearTimeout(ghostTimer)
  ghostTimer = setTimeout(() => { ghostTalking.value = false }, 3000)
}
</script>

<template>
  <div v-if="theme.petsVisible" class="os-pets" aria-label="데스크톱 픽셀 펫">
    <!-- Pixel Black Cat (approaches ghost, gets startled, hops back in a loop) -->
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
      <span v-else class="os-pet__fx os-pet__fx--startle" aria-hidden="true">
        <OsPixelSprites kind="bubble" mood="bang" :size="22"/>
      </span>
      <OsPixelSprites kind="cat" :size="54"/>
    </button>

    <!-- Floating Pixel Ghost (waits calmly, lunges to scare cat, chuckles in a loop) -->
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
      <span v-else class="os-pet__fx os-pet__fx--boo os-mono" aria-hidden="true">BOO!</span>
      <OsPixelSprites kind="ghost" :size="54"/>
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
  gap: 28px;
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
  filter: drop-shadow(0 4px 6px rgba(17, 34, 71, .24));
  transition: filter 160ms var(--os-ease);
}
.os-pet:hover { filter: drop-shadow(0 6px 10px rgba(47, 105, 228, .38)); }

.os-pet--cat {
  transform-origin: center bottom;
  animation: pet-cat-story 6.8s ease-in-out infinite;
}

.os-pet--ghost {
  transform-origin: center bottom;
  animation: pet-ghost-story 6.8s ease-in-out infinite;
}

.os-pet__say {
  position: absolute;
  bottom: calc(100% + 6px);
  left: 0;
  z-index: 3;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 9px;
  border: 1.5px solid var(--os-line-dark);
  border-radius: 7px;
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: 2px 2px 0 rgba(17, 34, 71, .2);
}

.os-pet__fx {
  position: absolute;
  bottom: calc(100% + 2px);
  left: 50%;
  pointer-events: none;
  opacity: 0;
}

.os-pet__fx--startle {
  transform: translateX(-50%) scale(0.7);
  animation: pet-cat-bang 6.8s ease-out infinite;
}

.os-pet__fx--boo {
  padding: 2px 6px;
  border: 1.5px solid var(--os-line-dark);
  border-radius: 6px;
  background: #ffffff;
  color: #112247;
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.04em;
  white-space: nowrap;
  box-shadow: 2px 2px 0 rgba(17, 34, 71, .2);
  transform: translateX(-50%) scale(0.7);
  animation: pet-ghost-boo 6.8s ease-out infinite;
}

/*
 * 6.8s synchronized loop:
 *  0% - 36%: Cat sneaks/hops right toward Ghost
 * 36% - 52%: Ghost puffs up & lunges left ("BOO!")
 * 48% - 74%: Cat jumps straight up in shock ("!") and hops backwards left
 * 74% - 100%: Both settle down peacefully before repeating
 */
@keyframes pet-cat-story {
  0%, 6% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
  13% {
    transform: translate3d(7px, -4px, 0) rotate(2deg) scale(1);
  }
  18% {
    transform: translate3d(11px, 0, 0) rotate(0deg) scale(1);
  }
  25% {
    transform: translate3d(18px, -4px, 0) rotate(3deg) scale(1);
  }
  31% {
    transform: translate3d(22px, 0, 0) rotate(0deg) scale(1);
  }
  38%, 45% {
    transform: translate3d(24px, 0, 0) rotate(2deg) scale(1);
  }
  /* Startled jump! */
  50% {
    transform: translate3d(20px, -22px, 0) rotate(-13deg) scale(1.08, 1.12);
  }
  56% {
    transform: translate3d(8px, -16px, 0) rotate(-8deg) scale(1.04);
  }
  63% {
    transform: translate3d(-6px, 0, 0) rotate(4deg) scale(0.96, 0.92);
  }
  69% {
    transform: translate3d(-4px, -6px, 0) rotate(-3deg) scale(1.02);
  }
  75% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
  100% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
}

@keyframes pet-ghost-story {
  0%, 34% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
  38% {
    transform: translate3d(2px, 3px, 0) rotate(3deg) scale(0.94, 0.92);
  }
  /* Spooky lunge toward cat! */
  44% {
    transform: translate3d(-11px, -10px, 0) rotate(-8deg) scale(1.2);
  }
  49% {
    transform: translate3d(-13px, -12px, 0) rotate(7deg) scale(1.22);
  }
  55% {
    transform: translate3d(-9px, -8px, 0) rotate(-5deg) scale(1.14);
  }
  /* Settle back & little happy bob */
  68% {
    transform: translate3d(0, -3px, 0) rotate(2deg) scale(1.02);
  }
  76% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
  88% {
    transform: translate3d(0, -3px, 0) rotate(0deg) scale(1);
  }
  100% {
    transform: translate3d(0, 0, 0) rotate(0deg) scale(1);
  }
}

@keyframes pet-ghost-boo {
  0%, 40% {
    opacity: 0;
    transform: translate3d(-50%, 6px, 0) scale(0.6);
  }
  44%, 56% {
    opacity: 1;
    transform: translate3d(-50%, -2px, 0) scale(1.05);
  }
  62%, 100% {
    opacity: 0;
    transform: translate3d(-50%, -8px, 0) scale(0.85);
  }
}

@keyframes pet-cat-bang {
  0%, 46% {
    opacity: 0;
    transform: translate3d(-50%, 6px, 0) scale(0.5);
  }
  50%, 64% {
    opacity: 1;
    transform: translate3d(-50%, -4px, 0) scale(1.08);
  }
  71%, 100% {
    opacity: 0;
    transform: translate3d(-50%, -10px, 0) scale(0.85);
  }
}

@media (prefers-reduced-motion: reduce) {
  .os-pet--cat,
  .os-pet--ghost,
  .os-pet__fx--startle,
  .os-pet__fx--boo {
    animation: none;
  }
}

@media (max-width: 760px) {
  .os-pets { display: none; }
}
</style>
