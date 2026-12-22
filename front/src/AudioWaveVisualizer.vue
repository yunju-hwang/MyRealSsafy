<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

const canvasRef = ref(null)
const playing = ref(true)
const mode = ref('aurora') // 'aurora' (cyan-violet) | 'prism' (pastel neon spectrum)

let rafId = null
let resizeObserver = null
let phase = 0
let lastTime = 0
let energy = 1

function togglePlay() {
  playing.value = !playing.value
}

function toggleMode() {
  mode.value = mode.value === 'aurora' ? 'prism' : 'aurora'
}

function drawFrame(now) {
  const canvas = canvasRef.value
  if (!canvas) return
  let ctx = null
  try {
    ctx = canvas.getContext('2d')
  } catch {
    return
  }
  if (!ctx) return

  const dt = lastTime ? Math.min(0.05, (now - lastTime) / 1000) : 0.016
  lastTime = now

  const targetEnergy = playing.value ? 1 : 0.16
  energy += (targetEnergy - energy) * Math.min(1, dt * 4.5)
  phase += dt * (playing.value ? 1.32 : 0.18)

  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  const w = canvas.clientWidth || 280
  const h = canvas.clientHeight || 84
  if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) {
    canvas.width = Math.round(w * dpr)
    canvas.height = Math.round(h * dpr)
  }

  ctx.save()
  ctx.scale(dpr, dpr)

  const isAurora = mode.value === 'aurora'

  // Deep calm cosmic midnight backdrop
  const bg = ctx.createLinearGradient(0, 0, w, h)
  if (isAurora) {
    bg.addColorStop(0, '#05081d')
    bg.addColorStop(0.5, '#0a1236')
    bg.addColorStop(1, '#05081d')
  } else {
    bg.addColorStop(0, '#0b081f')
    bg.addColorStop(0.5, '#150f34')
    bg.addColorStop(1, '#090b24')
  }
  ctx.fillStyle = bg
  ctx.fillRect(0, 0, w, h)

  const midY = h * 0.54
  const padX = 8
  const spanW = Math.max(1, w - padX * 2)

  // Calm, weighty horizontal center wave (gentle breathing movement)
  const coreWave = (u) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.35)
    const drift = Math.sin(u * 6.4 - phase * 0.85) * 0.52
      + Math.sin(u * 13.0 + phase * 1.25) * 0.28
      + Math.sin(u * 21.0 - phase * 1.7) * 0.14
    return env * drift * h * 0.11 * energy
  }

  // Soft upper/lower diffusing aura envelope
  const upperSpread = (u, layerPhase = 0) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.25)
    const swell = 0.52
      + 0.28 * Math.sin(u * 8.2 - phase * 0.95 + layerPhase)
      + 0.2 * Math.cos(u * 15.5 + phase * 1.35 + layerPhase * 1.4)
      + 0.34 * Math.exp(-Math.pow((u - 0.28) * 7.5, 2)) * (0.65 + 0.35 * Math.sin(phase * 1.4))
      + 0.42 * Math.exp(-Math.pow((u - 0.56) * 8.5, 2)) * (0.65 + 0.35 * Math.cos(phase * 1.6))
      + 0.32 * Math.exp(-Math.pow((u - 0.78) * 9.0, 2)) * (0.65 + 0.35 * Math.sin(phase * 1.2 + 1.1))
    return env * Math.max(0.18, swell) * h * 0.34 * energy
  }

  const lowerSpread = (u, layerPhase = 0) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.25)
    const swell = 0.46
      + 0.26 * Math.cos(u * 7.6 + phase * 0.9 + layerPhase)
      + 0.2 * Math.sin(u * 14.8 - phase * 1.2 + layerPhase)
      + 0.36 * Math.exp(-Math.pow((u - 0.34) * 8.0, 2)) * (0.65 + 0.35 * Math.cos(phase * 1.3))
      + 0.44 * Math.exp(-Math.pow((u - 0.68) * 9.0, 2)) * (0.65 + 0.35 * Math.sin(phase * 1.7))
    return env * Math.max(0.16, swell) * h * 0.3 * energy
  }

  ctx.globalCompositeOperation = 'lighter'

  const steps = 96

  // 1. Pure silky gradient veils diffusing UPWARD & DOWNWARD (zero vertical bars)
  const drawDiffusedVeil = (scale, layerPhase, stops) => {
    ctx.beginPath()
    for (let i = 0; i <= steps; i++) {
      const u = i / steps
      const x = padX + u * spanW
      const y = midY + coreWave(u) - upperSpread(u, layerPhase) * scale
      if (i === 0) ctx.moveTo(x, y)
      else ctx.lineTo(x, y)
    }
    for (let i = steps; i >= 0; i--) {
      const u = i / steps
      const x = padX + u * spanW
      const y = midY + coreWave(u) + lowerSpread(u, layerPhase) * scale
      ctx.lineTo(x, y)
    }
    ctx.closePath()

    const veilGrad = ctx.createLinearGradient(0, midY - h * 0.44 * scale, 0, midY + h * 0.4 * scale)
    for (const [offset, color] of stops) veilGrad.addColorStop(offset, color)
    ctx.fillStyle = veilGrad
    ctx.fill()
  }

  if (isAurora) {
    // Outer violet-cobalt aura veil diffusing softly up & down
    drawDiffusedVeil(1.16, 0.0, [
      [0, 'rgba(99, 102, 241, 0)'],
      [0.24, 'rgba(124, 58, 237, 0.28)'],
      [0.5, 'rgba(56, 189, 248, 0.34)'],
      [0.76, 'rgba(99, 102, 241, 0.24)'],
      [1, 'rgba(99, 102, 241, 0)'],
    ])
    // Mid aqua-mint gradient wave veil
    drawDiffusedVeil(0.84, 1.15, [
      [0, 'rgba(46, 242, 213, 0)'],
      [0.26, 'rgba(56, 201, 245, 0.32)'],
      [0.5, 'rgba(165, 243, 252, 0.42)'],
      [0.74, 'rgba(46, 242, 213, 0.26)'],
      [1, 'rgba(46, 242, 213, 0)'],
    ])
    // Inner luminous white gradient wave veil softly radiating from center
    drawDiffusedVeil(0.52, 2.1, [
      [0, 'rgba(255, 255, 255, 0)'],
      [0.3, 'rgba(224, 248, 255, 0.28)'],
      [0.5, 'rgba(255, 255, 255, 0.46)'],
      [0.7, 'rgba(224, 248, 255, 0.24)'],
      [1, 'rgba(255, 255, 255, 0)'],
    ])
  } else {
    // Outer prism violet-pink veil
    drawDiffusedVeil(1.16, 0.0, [
      [0, 'rgba(217, 70, 239, 0)'],
      [0.24, 'rgba(255, 72, 165, 0.28)'],
      [0.5, 'rgba(255, 224, 102, 0.34)'],
      [0.76, 'rgba(139, 92, 246, 0.26)'],
      [1, 'rgba(99, 102, 241, 0)'],
    ])
    // Mid pastel sky-gold veil
    drawDiffusedVeil(0.84, 1.15, [
      [0, 'rgba(56, 232, 255, 0)'],
      [0.26, 'rgba(255, 130, 196, 0.3)'],
      [0.5, 'rgba(255, 246, 179, 0.4)'],
      [0.74, 'rgba(72, 224, 255, 0.28)'],
      [1, 'rgba(56, 232, 255, 0)'],
    ])
    // Inner luminous white gradient wave veil
    drawDiffusedVeil(0.52, 2.1, [
      [0, 'rgba(255, 255, 255, 0)'],
      [0.3, 'rgba(255, 250, 240, 0.28)'],
      [0.5, 'rgba(255, 255, 255, 0.48)'],
      [0.7, 'rgba(255, 250, 240, 0.24)'],
      [1, 'rgba(255, 255, 255, 0)'],
    ])
  }

  // 2. Weighty, serene horizontal luminous core band (with soft white center gradient)
  const horizAura = ctx.createRadialGradient(w * 0.5, midY, 2, w * 0.5, midY, w * 0.48)
  if (isAurora) {
    horizAura.addColorStop(0, 'rgba(255, 255, 255, 0.34)')
    horizAura.addColorStop(0.28, 'rgba(46, 242, 213, 0.26)')
    horizAura.addColorStop(0.62, 'rgba(56, 201, 245, 0.12)')
    horizAura.addColorStop(1, 'rgba(56, 201, 245, 0)')
  } else {
    horizAura.addColorStop(0, 'rgba(255, 255, 255, 0.36)')
    horizAura.addColorStop(0.28, 'rgba(255, 228, 118, 0.26)')
    horizAura.addColorStop(0.62, 'rgba(255, 86, 172, 0.12)')
    horizAura.addColorStop(1, 'rgba(99, 102, 241, 0)')
  }
  ctx.fillStyle = horizAura
  ctx.fillRect(padX, midY - 16, spanW, 32)

  // Smooth core path
  const pts = []
  for (let i = 0; i <= steps; i++) {
    const u = i / steps
    pts.push([padX + u * spanW, midY + coreWave(u)])
  }

  const traceCore = () => {
    ctx.beginPath()
    ctx.moveTo(pts[0][0], pts[0][1])
    for (let i = 1; i < pts.length - 1; i++) {
      const xc = (pts[i][0] + pts[i + 1][0]) * 0.5
      const yc = (pts[i][1] + pts[i + 1][1]) * 0.5
      ctx.quadraticCurveTo(pts[i][0], pts[i][1], xc, yc)
    }
    const last = pts[pts.length - 1]
    ctx.lineTo(last[0], last[1])
  }

  const coreBandGrad = ctx.createLinearGradient(padX, 0, w - padX, 0)
  if (isAurora) {
    coreBandGrad.addColorStop(0, 'rgba(56, 189, 248, 0)')
    coreBandGrad.addColorStop(0.14, 'rgba(56, 201, 245, 0.72)')
    coreBandGrad.addColorStop(0.45, 'rgba(46, 242, 213, 0.92)')
    coreBandGrad.addColorStop(0.72, 'rgba(94, 234, 212, 0.88)')
    coreBandGrad.addColorStop(0.88, 'rgba(56, 189, 248, 0.65)')
    coreBandGrad.addColorStop(1, 'rgba(139, 92, 246, 0)')
  } else {
    coreBandGrad.addColorStop(0, 'rgba(255, 86, 172, 0)')
    coreBandGrad.addColorStop(0.18, 'rgba(255, 86, 172, 0.82)')
    coreBandGrad.addColorStop(0.48, 'rgba(255, 232, 118, 0.92)')
    coreBandGrad.addColorStop(0.72, 'rgba(72, 232, 255, 0.86)')
    coreBandGrad.addColorStop(0.88, 'rgba(192, 132, 252, 0.72)')
    coreBandGrad.addColorStop(1, 'rgba(192, 132, 252, 0)')
  }

  // Deep weighty wide bloom along center horizontal band
  ctx.save()
  traceCore()
  ctx.strokeStyle = coreBandGrad
  ctx.lineWidth = 11
  ctx.lineCap = 'round'
  ctx.globalAlpha = 0.28
  ctx.shadowColor = isAurora ? '#2ef2d5' : '#ff7ec3'
  ctx.shadowBlur = 16
  ctx.stroke()
  ctx.restore()

  // Grounded mid luminous ribbon
  ctx.save()
  traceCore()
  ctx.strokeStyle = coreBandGrad
  ctx.lineWidth = 4.2
  ctx.lineCap = 'round'
  ctx.globalAlpha = 0.82
  ctx.shadowColor = isAurora ? '#38c9f5' : '#ffe680'
  ctx.shadowBlur = 8
  ctx.stroke()
  ctx.restore()

  // Subtle soft-white inner sheen
  ctx.save()
  traceCore()
  const sheen = ctx.createLinearGradient(padX, 0, w - padX, 0)
  sheen.addColorStop(0, 'rgba(255, 255, 255, 0)')
  sheen.addColorStop(0.2, 'rgba(255, 255, 255, 0.55)')
  sheen.addColorStop(0.5, 'rgba(255, 255, 255, 0.78)')
  sheen.addColorStop(0.8, 'rgba(255, 255, 255, 0.55)')
  sheen.addColorStop(1, 'rgba(255, 255, 255, 0)')
  ctx.strokeStyle = sheen
  ctx.lineWidth = 1.6
  ctx.lineCap = 'round'
  ctx.stroke()
  ctx.restore()

  ctx.restore()
  rafId = window.requestAnimationFrame(drawFrame)
}

onMounted(() => {
  if (import.meta.env.MODE === 'test') return
  const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  if (reduced) playing.value = false
  rafId = window.requestAnimationFrame(drawFrame)
  if (typeof ResizeObserver !== 'undefined' && canvasRef.value) {
    resizeObserver = new ResizeObserver(() => {
      if (!rafId) drawFrame(performance.now())
    })
    resizeObserver.observe(canvasRef.value)
  }
})

onBeforeUnmount(() => {
  if (rafId != null) window.cancelAnimationFrame(rafId)
  resizeObserver?.disconnect()
})
</script>

<template>
  <div class="aw-stage" :class="[`is-${mode}`, { 'is-paused': !playing }]">
    <canvas ref="canvasRef" class="aw-canvas" aria-hidden="true" />

    <div class="aw-hud">
      <span class="aw-live os-mono">
        <i class="aw-live__dot" aria-hidden="true" />
        {{ playing ? 'LIVE WAVE' : 'PAUSED' }}
      </span>
      <div class="aw-hud__btns">
        <button
          type="button"
          class="aw-pill"
          :title="mode === 'aurora' ? '프리즘 스펙트럼 모드로 전환' : '오로라 웨이브 모드로 전환'"
          @click.stop="toggleMode"
        >
          {{ mode === 'aurora' ? 'AURORA' : 'PRISM' }}
        </button>
        <button
          type="button"
          class="aw-pill aw-pill--play"
          :aria-label="playing ? '오디오 웨이브 일시정지' : '오디오 웨이브 재생'"
          @click.stop="togglePlay"
        >
          {{ playing ? '❚❚' : '▶' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.aw-stage {
  position: relative;
  height: 84px;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid rgba(114, 224, 255, 0.34);
  background: radial-gradient(ellipse at 50% 54%, #101a4a 0%, #05081d 76%);
  box-shadow:
    inset 0 0 20px rgba(46, 242, 213, 0.1),
    inset 0 1px 0 rgba(255, 255, 255, 0.16),
    0 6px 16px -8px rgba(4, 9, 32, 0.65);
}

.aw-canvas {
  display: block;
  width: 100%;
  height: 100%;
}

.aw-hud {
  position: absolute;
  inset: 6px 8px auto 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  pointer-events: none;
}

.aw-live {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 6px;
  border-radius: 999px;
  background: rgba(6, 12, 36, 0.58);
  border: 1px solid rgba(124, 232, 255, 0.25);
  color: #a5f3fc;
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.aw-live__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #2ef2d5;
  box-shadow: 0 0 8px #2ef2d5;
  animation: aw-pulse 2s ease-in-out infinite;
}

.is-prism .aw-live__dot {
  background: #ffe680;
  box-shadow: 0 0 8px #ff56ac;
}

.is-paused .aw-live__dot {
  animation: none;
  opacity: 0.45;
}

@keyframes aw-pulse {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.45; transform: scale(0.8); }
}

.aw-hud__btns {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  pointer-events: auto;
}

.aw-pill {
  height: 20px;
  padding: 0 7px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  background: rgba(11, 20, 56, 0.68);
  color: #dff6ff;
  font-family: var(--os-font-mono);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.04em;
  line-height: 1;
  transition: background var(--os-fast), border-color var(--os-fast), color var(--os-fast);
}

.aw-pill:hover {
  background: rgba(46, 242, 213, 0.22);
  border-color: #67e8f9;
  color: #ffffff;
}

.aw-pill--play {
  min-width: 24px;
  padding: 0 6px;
  background: rgba(233, 255, 110, 0.92);
  border-color: #d9f94d;
  color: #112247;
}

.aw-pill--play:hover {
  background: #e9ff6e;
  color: #112247;
}
</style>
