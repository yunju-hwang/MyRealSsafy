<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useOsTheme } from './theme'

const theme = useOsTheme()
const progress = ref(12)
let stepTimer = null
let doneTimer = null

function skip() {
  clearInterval(stepTimer)
  clearTimeout(doneTimer)
  theme.finishBoot()
}

function onKey(event) {
  if (event.key === 'Escape' || event.key === 'Enter' || event.key === ' ') {
    skip()
  }
}

onMounted(() => {
  stepTimer = setInterval(() => {
    progress.value = Math.min(100, progress.value + 22)
  }, 190)
  doneTimer = setTimeout(skip, 1250)
  window.addEventListener('keydown', onKey)
})

onBeforeUnmount(() => {
  clearInterval(stepTimer)
  clearTimeout(doneTimer)
  window.removeEventListener('keydown', onKey)
})
</script>

<template>
  <div
    class="crt-boot"
    role="dialog"
    aria-modal="true"
    aria-label="TRIPBIT OS 부팅 화면"
    @click="skip"
  >
    <div class="crt-boot__screen">
      <div class="crt-boot__scanlines" aria-hidden="true"/>
      <div class="crt-boot__content">
        <p class="crt-boot__sys os-mono">TRIPBIT OS // BIOS v2.0</p>
        <div class="crt-boot__hero" aria-hidden="true">WAKE<br>UP</div>
        <p class="crt-boot__sub os-mono">INITIALIZING COSMIC AQUA DESKTOP…</p>
        <div class="crt-boot__meter">
          <span :style="{ width: `${progress}%` }"/>
        </div>
        <button type="button" class="crt-boot__skip os-mono" @click.stop="skip">
          [ CLICK OR ESC TO ENTER ]
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.crt-boot {
  position: fixed;
  inset: 0;
  z-index: 2000;
  display: grid;
  place-items: center;
  padding: 20px;
  background: #04090b;
  cursor: pointer;
  animation: crt-in 180ms ease-out;
}

.crt-boot__screen {
  position: relative;
  width: min(560px, 100%);
  padding: 36px 28px 28px;
  border: 2px solid #2b6b64;
  border-radius: 26px;
  background: radial-gradient(circle at 50% 42%, #133b3b 0%, #07191b 65%, #030a0c 100%);
  box-shadow:
    inset 0 0 60px rgba(0, 0, 0, .75),
    0 0 40px rgba(84, 235, 206, .18);
  overflow: hidden;
  text-align: center;
}

.crt-boot__scanlines {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    repeating-linear-gradient(
      0deg,
      rgba(0, 0, 0, .28) 0 2px,
      rgba(120, 255, 235, .04) 2px 4px
    ),
    repeating-linear-gradient(
      90deg,
      rgba(90, 240, 220, .05) 0 2px,
      transparent 2px 5px
    );
}

.crt-boot__content {
  position: relative;
  z-index: 1;
  display: grid;
  justify-items: center;
  gap: 12px;
}

.crt-boot__sys {
  color: #7ee8d6;
  font-size: 11px;
  letter-spacing: .16em;
  opacity: .88;
}

.crt-boot__hero {
  font-family: var(--os-font-display);
  font-size: clamp(64px, 13vw, 104px);
  font-weight: 800;
  line-height: .88;
  letter-spacing: -0.04em;
  color: #a9fff0;
  text-shadow:
    0 0 18px rgba(102, 245, 218, .65),
    2px 0 0 rgba(86, 174, 255, .45),
    -2px 0 0 rgba(120, 255, 178, .35);
}

.crt-boot__sub {
  color: #8eead8;
  font-size: 12px;
  letter-spacing: .08em;
}

.crt-boot__meter {
  width: min(300px, 90%);
  height: 14px;
  padding: 2px;
  border: 1px solid #4fc9b8;
  background: rgba(3, 14, 16, .8);
}
.crt-boot__meter > span {
  display: block;
  height: 100%;
  background: repeating-linear-gradient(90deg, #7affdf 0 10px, transparent 10px 13px);
  transition: width 160ms linear;
}

.crt-boot__skip {
  margin-top: 4px;
  border: 0;
  background: transparent;
  color: #6bc4b5;
  font-size: 11px;
  letter-spacing: .08em;
}
.crt-boot__skip:hover { color: #bafff0; }

@keyframes crt-in {
  from { opacity: 0; }
  to { opacity: 1; }
}
</style>
