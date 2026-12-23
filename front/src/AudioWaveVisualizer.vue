<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useAudioStore } from './stores/audio'

const audio = useAudioStore()
const canvasRef = ref(null)

let rafId = null
let resizeObserver = null
let phase = 0
let lastTime = 0
let energy = 1
let smoothT = 0.24

// Each stop blends 3 distinct harmonious colors (c1: primary aurora, c2: luminous highlight, c3: deep outer aura)
const PALETTE_STOPS = [
  {
    name: 'SAPPHIRE AURORA',
    bgA: [9, 14, 34],
    bgB: [17, 27, 56],
    c1: [56, 189, 248],   // vivid sky cyan
    c2: [125, 245, 255],  // crystal ice aqua
    c3: [108, 72, 238],   // deep indigo-violet outer crest
    dot: '#38bdf8',
  },
  {
    name: 'MINT LAGOON',
    bgA: [9, 20, 32],
    bgB: [16, 36, 52],
    c1: [38, 224, 198],   // lagoon mint
    c2: [110, 236, 255],  // bright aqua
    c3: [59, 130, 246],   // cobalt blue outer crest
    dot: '#2ef2d5',
  },
  {
    name: 'ORCHID PRISM',
    bgA: [16, 13, 36],
    bgB: [30, 22, 58],
    c1: [168, 92, 252],   // luminous orchid
    c2: [248, 128, 202],  // rose sakura glow
    c3: [56, 189, 248],   // electric cyan outer crest
    dot: '#f472b6',
  },
  {
    name: 'SUNSET VELVET',
    bgA: [22, 14, 32],
    bgB: [40, 22, 48],
    c1: [248, 118, 166],  // magenta rose
    c2: [255, 186, 112],  // warm apricot gold
    c3: [124, 88, 246],   // twilight violet outer crest
    dot: '#fb923c',
  },
  {
    name: 'STARLIGHT OASIS',
    bgA: [10, 20, 34],
    bgB: [19, 36, 56],
    c1: [56, 214, 236],   // starlight cyan
    c2: [212, 248, 126],  // soft neon lime-pearl
    c3: [132, 94, 247],   // cosmic purple outer crest
    dot: '#bef264',
  },
]

function lerp(a, b, f) {
  return a + (b - a) * f
}

function lerpRgb(c1, c2, f) {
  return [
    Math.round(lerp(c1[0], c2[0], f)),
    Math.round(lerp(c1[1], c2[1], f)),
    Math.round(lerp(c1[2], c2[2], f)),
  ]
}

function rgba(rgb, alpha) {
  return `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${alpha})`
}

function samplePalette(tNorm, prismMode) {
  const clamped = Math.min(1, Math.max(0, tNorm))
  const scaled = clamped * (PALETTE_STOPS.length - 1)
  const idx = Math.min(PALETTE_STOPS.length - 2, Math.floor(scaled))
  const frac = scaled - idx
  const a = PALETTE_STOPS[idx]
  const b = PALETTE_STOPS[idx + 1]

  let c1 = lerpRgb(a.c1, b.c1, frac)
  let c2 = lerpRgb(a.c2, b.c2, frac)
  let c3 = lerpRgb(a.c3, b.c3, frac)

  if (prismMode) {
    c1 = lerpRgb(c1, [246, 124, 198], 0.42)
    c2 = lerpRgb(c2, [255, 224, 134], 0.34)
    c3 = lerpRgb(c3, [92, 225, 246], 0.38)
  }

  return {
    bgA: lerpRgb(a.bgA, b.bgA, frac),
    bgB: lerpRgb(a.bgB, b.bgB, frac),
    c1,
    c2,
    c3,
  }
}

const activeThemeDot = computed(() => {
  const idx = Math.min(
    PALETTE_STOPS.length - 1,
    Math.round((audio.wavePosition / 100) * (PALETTE_STOPS.length - 1)),
  )
  return PALETTE_STOPS[idx].dot
})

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

  const targetT = Math.min(1, Math.max(0, audio.wavePosition / 100))
  smoothT += (targetT - smoothT) * Math.min(1, dt * 8)

  const targetEnergy = audio.isPlaying ? 1 : audio.isScrubbing ? 0.85 : 0.2
  energy += (targetEnergy - energy) * Math.min(1, dt * 4.5)

  const speedScale = 0.92 + smoothT * 0.38
  phase += dt * (audio.isPlaying ? 1.28 * speedScale : audio.isScrubbing ? 1.4 : 0.16)

  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  const w = canvas.clientWidth || 280
  const h = canvas.clientHeight || 84
  if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) {
    canvas.width = Math.round(w * dpr)
    canvas.height = Math.round(h * dpr)
  }

  ctx.save()
  ctx.scale(dpr, dpr)

  const isPrism = audio.waveMode === 'prism'
  const pal = samplePalette(smoothT, isPrism)

  // Deep midnight OLED backdrop (preserves the crisp contrast of the original waveform)
  const bg = ctx.createLinearGradient(0, 0, w, h)
  bg.addColorStop(0, rgba(pal.bgA, 1))
  bg.addColorStop(0.5, rgba(pal.bgB, 1))
  bg.addColorStop(1, rgba(pal.bgA, 1))
  ctx.fillStyle = bg
  ctx.fillRect(0, 0, w, h)

  const midY = h * 0.54
  const padX = 6
  const spanW = Math.max(1, w - padX * 2)
  const steps = 104

  // Slider gently shifts wave cadence & hill distribution while preserving the iconic Siri-ribbon feel
  const freqShift = lerp(0.92, 1.24, smoothT)
  const hillShift = (smoothT - 0.5) * 0.12

  // Weighty, calm horizontal center wave tapering to razor-sharp tips at both ends
  const coreWave = (u) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.38)
    const drift = Math.sin(u * 6.4 * freqShift - phase * 0.85) * 0.54
      + Math.sin(u * 12.6 * freqShift + phase * 1.22) * 0.28
      + Math.sin(u * 19.8 * freqShift - phase * 1.62) * 0.14
    return env * drift * h * 0.105 * energy
  }

  // Sculptural asymmetric multi-hill silk ribbon envelopes (restores the exact original crossing hills)
  const upperSpread = (u, layerPhase = 0) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.28)
    const h1 = Math.exp(-Math.pow((u - (0.31 + hillShift)) * 6.8, 2)) * (0.68 + 0.32 * Math.sin(phase * 1.35 + layerPhase))
    const h2 = Math.exp(-Math.pow((u - (0.56 - hillShift * 0.4)) * 7.6, 2)) * (0.68 + 0.32 * Math.cos(phase * 1.5 + layerPhase * 0.8))
    const h3 = Math.exp(-Math.pow((u - (0.76 - hillShift * 0.7)) * 8.2, 2)) * (0.68 + 0.32 * Math.sin(phase * 1.18 + 1.1 + layerPhase))
    const swell = 0.46
      + 0.28 * Math.sin(u * 7.8 * freqShift - phase * 0.92 + layerPhase)
      + 0.18 * Math.cos(u * 14.5 * freqShift + phase * 1.3 + layerPhase * 1.3)
      + 0.42 * h1 + 0.44 * h2 + 0.38 * h3
    return env * Math.max(0.14, swell) * h * 0.35 * energy
  }

  const lowerSpread = (u, layerPhase = 0) => {
    const env = Math.pow(Math.sin(Math.PI * u), 1.28)
    const h1 = Math.exp(-Math.pow((u - (0.35 - hillShift * 0.5)) * 7.2, 2)) * (0.68 + 0.32 * Math.cos(phase * 1.28 + layerPhase))
    const h2 = Math.exp(-Math.pow((u - (0.68 + hillShift * 0.6)) * 8.0, 2)) * (0.68 + 0.32 * Math.sin(phase * 1.58 + layerPhase * 0.9))
    const swell = 0.42
      + 0.26 * Math.cos(u * 7.4 * freqShift + phase * 0.88 + layerPhase)
      + 0.18 * Math.sin(u * 13.8 * freqShift - phase * 1.18 + layerPhase)
      + 0.42 * h1 + 0.44 * h2
    return env * Math.max(0.12, swell) * h * 0.31 * energy
  }

  ctx.globalCompositeOperation = 'lighter'

  // 1. Silky layered translucent wave veils (zero vertical bars; sculptural overlapping hills)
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

    const veilGrad = ctx.createLinearGradient(0, midY - h * 0.46 * scale, 0, midY + h * 0.42 * scale)
    for (const [offset, color] of stops) veilGrad.addColorStop(offset, color)
    ctx.fillStyle = veilGrad
    ctx.fill()
  }

  // Outer sweeping deep-accent silk wave (c3 violet/indigo -> c1 primary)
  drawDiffusedVeil(1.18, 0.0, [
    [0, rgba(pal.c3, 0.06)],
    [0.24, rgba(pal.c3, 0.34)],
    [0.5, rgba(pal.c1, 0.36)],
    [0.76, rgba(pal.c3, 0.3)],
    [1, rgba(pal.c3, 0.05)],
  ])

  // Mid crossing luminous aqua/color silk wave (c1 -> c2 -> c1)
  drawDiffusedVeil(0.84, 1.25 + smoothT * 0.7, [
    [0, rgba(pal.c1, 0.04)],
    [0.26, rgba(pal.c1, 0.36)],
    [0.5, rgba(pal.c2, 0.46)],
    [0.74, rgba(pal.c1, 0.3)],
    [1, rgba(pal.c1, 0.04)],
  ])

  // Inner bright silk ribbon hugging the core (c2 -> soft tinted pearl)
  const softPearl = lerpRgb([255, 255, 255], pal.c2, 0.32)
  drawDiffusedVeil(0.46, 2.35, [
    [0, rgba(pal.c2, 0)],
    [0.3, rgba(pal.c2, 0.28)],
    [0.5, rgba(softPearl, 0.48)],
    [0.7, rgba(pal.c2, 0.24)],
    [1, rgba(pal.c2, 0)],
  ])

  // 2. Smooth central ribbon trace (quadratic-bezier)
  const traceCore = () => {
    const pts = []
    for (let i = 0; i <= steps; i++) {
      const u = i / steps
      pts.push([padX + u * spanW, midY + coreWave(u)])
    }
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

  // Tri-color horizontal band along the grounded center spine
  const coreBandGrad = ctx.createLinearGradient(padX, 0, w - padX, 0)
  coreBandGrad.addColorStop(0, rgba(pal.c3, 0))
  coreBandGrad.addColorStop(0.14, rgba(pal.c1, 0.78))
  coreBandGrad.addColorStop(0.36, rgba(pal.c2, 0.92))
  coreBandGrad.addColorStop(0.55, rgba(softPearl, 0.92))
  coreBandGrad.addColorStop(0.76, rgba(pal.c1, 0.88))
  coreBandGrad.addColorStop(0.9, rgba(pal.c3, 0.72))
  coreBandGrad.addColorStop(1, rgba(pal.c3, 0))

  // Deep weighty wide bloom along center horizontal band
  ctx.save()
  traceCore()
  ctx.strokeStyle = coreBandGrad
  ctx.lineWidth = 10.5
  ctx.lineCap = 'round'
  ctx.globalAlpha = 0.3
  ctx.shadowColor = rgba(pal.c1, 0.9)
  ctx.shadowBlur = 16
  ctx.stroke()
  ctx.restore()

  // Grounded luminous mid ribbon
  ctx.save()
  traceCore()
  ctx.strokeStyle = coreBandGrad
  ctx.lineWidth = 4.2
  ctx.lineCap = 'round'
  ctx.globalAlpha = 0.86
  ctx.shadowColor = rgba(pal.c2, 0.95)
  ctx.shadowBlur = 9
  ctx.stroke()
  ctx.restore()

  // Crisp modulated luminous white core (gentle breathing highlight so colors remain vibrant)
  ctx.save()
  traceCore()
  const peakPos = 0.42 + 0.16 * Math.sin(phase * 0.65 + smoothT * 2.4)
  const sheen = ctx.createLinearGradient(padX, 0, w - padX, 0)
  sheen.addColorStop(0, 'rgba(255, 255, 255, 0)')
  sheen.addColorStop(0.18, rgba(softPearl, 0.46))
  sheen.addColorStop(peakPos, 'rgba(255, 255, 255, 0.82)')
  sheen.addColorStop(0.82, rgba(softPearl, 0.46))
  sheen.addColorStop(1, 'rgba(255, 255, 255, 0)')
  ctx.strokeStyle = sheen
  ctx.lineWidth = 2.0
  ctx.lineCap = 'round'
  ctx.stroke()
  ctx.restore()

  ctx.restore()
  rafId = window.requestAnimationFrame(drawFrame)
}

onMounted(() => {
  if (import.meta.env.MODE === 'test') return
  smoothT = audio.wavePosition / 100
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
  <div class="aw-stage" :class="[`is-${audio.waveMode}`, { 'is-paused': !audio.isPlaying }]">
    <canvas ref="canvasRef" class="aw-canvas" aria-hidden="true" />

    <div class="aw-hud">
      <span class="aw-live os-mono">
        <i
          class="aw-live__dot"
          :style="{ background: activeThemeDot, boxShadow: `0 0 8px ${activeThemeDot}` }"
          aria-hidden="true"
        />
        {{ audio.isPlaying ? (audio.autoplayPending ? 'TAP TO PLAY' : 'BGM ON') : 'PAUSED' }}
      </span>
      <div class="aw-hud__btns">
        <button
          type="button"
          class="aw-pill"
          :title="audio.waveMode === 'aurora' ? '프리즘 스펙트럼 모드로 전환' : '오로라 웨이브 모드로 전환'"
          @click.stop="audio.toggleWaveMode()"
        >
          {{ audio.waveMode === 'aurora' ? 'AURORA' : 'PRISM' }}
        </button>
        <button
          type="button"
          class="aw-pill aw-pill--play"
          data-audio-toggle="true"
          :aria-label="audio.isPlaying ? '배경음악 일시정지' : '배경음악 재생'"
          :title="audio.isPlaying ? '배경음악 정지' : '배경음악 재생'"
          @click.stop="audio.togglePlay()"
        >
          {{ audio.isPlaying ? '❚❚' : '▶' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.aw-stage {
  position: relative;
  height: 84px;
  border-radius: 12px;
  overflow: hidden;
  border: 1.5px solid #cbd5e1;
  background: radial-gradient(ellipse at 50% 54%, #1f2736 0%, #12161e 78%);
  box-shadow:
    inset 0 2px 10px rgba(0, 0, 0, 0.55),
    0 1px 0 #ffffff;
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
  color: #e0f7ff;
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.aw-live__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  animation: aw-pulse 2s ease-in-out infinite;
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
  background: linear-gradient(180deg, #ffffff 0%, #dce3ec 100%);
  border-color: #cbd5e1;
  color: #1e293b;
}

.aw-pill--play:hover {
  background: #ffffff;
  color: #0f172a;
}
</style>
