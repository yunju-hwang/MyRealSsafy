<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  dragging: { type: Boolean, default: false },
  draggingLabel: { type: String, default: '' },
  deletedLabel: { type: String, default: '' },
  canUndo: { type: Boolean, default: false },
  contextLabel: { type: String, default: '일정' },
  alwaysOpen: { type: Boolean, default: false },
  guideText: { type: String, default: '' },
})

const emit = defineEmits(['drop-item', 'undo'])

const dockRef = ref(null)
const isHovered = ref(false)
const isOver = ref(false)
const isChomping = ref(false)
const showTip = ref(false)
const guideDismissed = ref(false)
const isPeriodicPeek = ref(false)

let dragDepth = 0
let chompTimer = null
let initialPeekTimer = null
let periodicInterval = null
let peekCloseTimer = null

const isMouthWide = computed(() =>
  !isChomping.value && (props.dragging || isOver.value),
)

const isMouthOpen = computed(() =>
  !isChomping.value && (
    isMouthWide.value
    || isHovered.value
    || isPeriodicPeek.value
    || showTip.value
    || (props.alwaysOpen && !guideDismissed.value)
  ),
)

const stateClass = computed(() => {
  if (isChomping.value) return 'is-chomping'
  if (isOver.value) return 'is-over'
  if (props.dragging) return 'is-dragging'
  if (isMouthOpen.value) return 'is-open'
  return 'is-sleepy'
})

const bubbleText = computed(() => {
  if (props.deletedLabel) return props.deletedLabel
  if (isOver.value) return '아~ 입 크게 벌렸냥! 놓으면 쏙!'
  if (props.dragging) {
    return props.draggingLabel
      ? `‘${props.draggingLabel}’ 삭제할 일정을 끌어달라냥!`
      : '삭제할 일정을 끌어달라냥!'
  }
  if (isHovered.value || showTip.value || isPeriodicPeek.value) {
    return props.guideText || '삭제할 일정을 끌어달라냥!'
  }
  if (props.alwaysOpen && !guideDismissed.value) {
    return props.guideText || '삭제할 일정을 끌어달라냥!'
  }
  return ''
})

function triggerPeriodicPeek() {
  if (isChomping.value || isHovered.value || isOver.value || props.dragging || props.deletedLabel || showTip.value) {
    return
  }
  isPeriodicPeek.value = true
  clearTimeout(peekCloseTimer)
  peekCloseTimer = setTimeout(() => {
    isPeriodicPeek.value = false
  }, 3200)
}

function handleDragEnter(event) {
  event.preventDefault()
  dragDepth++
  isOver.value = true
}

function handleDragOver(event) {
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  isOver.value = true
}

function handleDragLeave() {
  dragDepth = Math.max(0, dragDepth - 1)
  if (dragDepth === 0) isOver.value = false
}

function handleDrop(event) {
  event.preventDefault()
  dragDepth = 0
  isOver.value = false
  showTip.value = false
  isPeriodicPeek.value = false
  const payload = event.dataTransfer?.getData('application/x-tripbit-trash')
    || event.dataTransfer?.getData('text/plain')
    || ''
  isChomping.value = true
  clearTimeout(chompTimer)
  chompTimer = setTimeout(() => {
    isChomping.value = false
  }, 640)
  emit('drop-item', payload)
}

function toggleTip() {
  isPeriodicPeek.value = false
  if (props.alwaysOpen) {
    guideDismissed.value = !guideDismissed.value
    return
  }
  showTip.value = !showTip.value
}

function handleOutsidePointerDown(event) {
  if (!dockRef.value || dockRef.value.contains(event.target)) return
  if (showTip.value) showTip.value = false
  if (props.alwaysOpen && !guideDismissed.value) guideDismissed.value = true
}

watch(() => props.alwaysOpen, () => {
  guideDismissed.value = false
})

watch(() => props.dragging, active => {
  if (!active) {
    dragDepth = 0
    isOver.value = false
  }
})

onMounted(() => {
  document.addEventListener('pointerdown', handleOutsidePointerDown, true)
  initialPeekTimer = setTimeout(() => {
    triggerPeriodicPeek()
    periodicInterval = setInterval(triggerPeriodicPeek, 8200)
  }, 2200)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handleOutsidePointerDown, true)
  clearTimeout(chompTimer)
  clearTimeout(initialPeekTimer)
  clearTimeout(peekCloseTimer)
  clearInterval(periodicInterval)
})
</script>

<template>
  <aside
    ref="dockRef"
    class="cute-trash"
    :class="stateClass"
    :data-mouth-open="String(isMouthOpen)"
    :data-mouth-wide="String(isMouthWide)"
    aria-label="삭제 휴지통"
    @dragenter="handleDragEnter"
    @dragover="handleDragOver"
    @dragleave="handleDragLeave"
    @drop="handleDrop"
  >
    <div v-if="bubbleText" class="cute-trash__bubble" role="status" aria-live="polite">
      <span class="cute-trash__text">{{ bubbleText }}</span>
      <button
        v-if="deletedLabel && canUndo"
        type="button"
        class="os-btn os-btn--primary os-btn--sm cute-trash__undo"
        @click.stop="emit('undo')"
      >
        되돌리기
      </button>
      <svg
        class="cute-trash__bubble-tail"
        viewBox="0 0 10 8"
        width="20"
        height="16"
        fill="none"
        shape-rendering="crispEdges"
        aria-hidden="true"
      >
        <!-- White bridge opening a seamless gap through the bottom black border -->
        <rect x="2" y="0" width="6" height="1" fill="#ffffff" />
        <rect x="2" y="1" width="5" height="1" fill="#ffffff" />
        <rect x="2" y="2" width="4" height="1" fill="#ffffff" />
        <rect x="2" y="3" width="3" height="1" fill="#ffffff" />
        <rect x="2" y="4" width="2" height="1" fill="#ffffff" />
        <rect x="2" y="5" width="1" height="1" fill="#ffffff" />
        <!-- Crisp black stepped pixel tail outline -->
        <rect x="1" y="0" width="1" height="7" fill="#0d1324" />
        <rect x="2" y="6" width="1" height="1" fill="#0d1324" />
        <rect x="3" y="5" width="1" height="1" fill="#0d1324" />
        <rect x="4" y="4" width="1" height="1" fill="#0d1324" />
        <rect x="5" y="3" width="1" height="1" fill="#0d1324" />
        <rect x="6" y="2" width="1" height="1" fill="#0d1324" />
        <rect x="7" y="1" width="1" height="1" fill="#0d1324" />
        <rect x="8" y="0" width="1" height="1" fill="#0d1324" />
      </svg>
    </div>

    <button
      type="button"
      class="cute-trash__btn"
      :aria-label="contextLabel + ' 삭제 휴지통'"
      @mouseenter="isHovered = true"
      @mouseleave="isHovered = false"
      @click="toggleTip"
    >
      <!-- Minimalist Lying-Down Black Pixel Loaf Cat (No Legs, Expressive Tail, Pure White Dot Eyes, Solid Red Oval Mouth) -->
      <svg
        class="cute-trash__svg"
        viewBox="0 0 40 30"
        fill="none"
        shape-rendering="crispEdges"
        aria-hidden="true"
      >
        <!-- Subtle ground shadow -->
        <rect x="4" y="27" width="23" height="2" fill="#0d1324" fill-opacity="0.18" />

        <g class="cute-trash__unit">
          <!-- Gentle floating z Z pair when sleepy -->
          <g v-if="!isMouthOpen && !isChomping" class="cute-trash__zzz" fill="#1d4ed8">
            <!-- Smaller lower z (spaced cleanly away from cat) -->
            <g class="cute-trash__z-sm">
              <rect x="25" y="5" width="3" height="1" />
              <rect x="26" y="6" width="1" height="1" />
              <rect x="25" y="7" width="3" height="1" />
            </g>
            <!-- Larger upper Z (wider diagonal spacing from small z) -->
            <g class="cute-trash__z-lg">
              <rect x="32" y="-2" width="4" height="1" />
              <rect x="34" y="-1" width="1" height="1" />
              <rect x="33" y="0" width="1" height="1" />
              <rect x="32" y="1" width="4" height="1" />
            </g>
          </g>

          <!-- Prominent, Expressive Curving Pixel Tail on Right -->
          <g class="cute-trash__tail">
            <rect x="26" y="22" width="6" height="3" fill="#0d1324" />
            <rect x="31" y="20" width="5" height="3" fill="#0d1324" />
            <rect x="34" y="17" width="4" height="4" fill="#0d1324" />
            <rect x="36" y="15" width="3" height="3" fill="#0d1324" />
          </g>

          <!-- Pointy Pixel Cat Ears (with Crisp White Inner Accents) -->
          <rect x="5" y="4" width="2" height="6" fill="#0d1324" />
          <rect x="7" y="5" width="2" height="5" fill="#0d1324" />
          <rect x="9" y="7" width="2" height="3" fill="#0d1324" />
          <rect x="6" y="6" width="2" height="3" fill="#ffffff" />

          <rect x="19" y="4" width="2" height="6" fill="#0d1324" />
          <rect x="17" y="5" width="2" height="5" fill="#0d1324" />
          <rect x="15" y="7" width="2" height="3" fill="#0d1324" />
          <rect x="18" y="6" width="2" height="3" fill="#ffffff" />

          <!-- Cozy Flat-Bottomed Lying-Down Cat Body (No Visible Legs!) -->
          <rect x="4" y="9" width="18" height="17" fill="#0d1324" />
          <rect x="2" y="12" width="21" height="12" fill="#0d1324" />
          <rect x="3" y="10" width="20" height="15" fill="#0d1324" />
          <rect x="22" y="13" width="3" height="13" fill="#0d1324" />
          <rect x="24" y="16" width="3" height="10" fill="#0d1324" />
          <rect x="5" y="25" width="21" height="2" fill="#0d1324" />

          <!-- Minimalist Pixel Eyes: Sleepy Flat White Bars -> Pure White Dot Eyes -->
          <template v-if="isChomping">
            <rect x="6" y="14" width="1" height="1" fill="#ffffff" />
            <rect x="7" y="13" width="2" height="1" fill="#ffffff" />
            <rect x="9" y="14" width="1" height="1" fill="#ffffff" />
            <rect x="14" y="14" width="1" height="1" fill="#ffffff" />
            <rect x="15" y="13" width="2" height="1" fill="#ffffff" />
            <rect x="17" y="14" width="1" height="1" fill="#ffffff" />
          </template>
          <template v-else-if="isMouthOpen">
            <!-- Pure crisp solid white pixel dots (no creepy realistic pupil) -->
            <rect x="7" y="12" width="3" height="3" fill="#ffffff" class="cute-trash__eye-dot" />
            <rect x="15" y="12" width="3" height="3" fill="#ffffff" class="cute-trash__eye-dot" />
          </template>
          <template v-else>
            <!-- Sleepy flat horizontal white pixel eyes (━  ━) -->
            <rect x="6" y="13" width="4" height="2" fill="#ffffff" />
            <rect x="15" y="13" width="4" height="2" fill="#ffffff" />
          </template>

          <!-- Subtle closed marker when sleepy -->
          <g v-if="!isMouthOpen" class="cute-trash__mouth cute-trash__mouth--closed" />

          <!-- Uniform Solid Red Kirby-Style Expanding Pixel Oval Mouth -->
          <g
            class="cute-trash__kirby-mouth"
            :class="{
              'is-talking': isMouthOpen && !isMouthWide,
              'is-wide': isMouthWide,
              'cute-trash__mouth--open': isMouthOpen && !isMouthWide,
              'cute-trash__mouth--wide': isMouthWide,
            }"
          >
            <rect x="9" y="16" width="7" height="9" fill="#e53946" />
            <rect x="8" y="17" width="9" height="7" fill="#e53946" />
            <rect x="7" y="19" width="11" height="3" fill="#e53946" />
          </g>
        </g>
      </svg>
    </button>
  </aside>
</template>

<style scoped>
.cute-trash {
  position: fixed;
  right: 18px;
  bottom: calc(var(--os-taskbar-h, 46px) + 12px);
  z-index: 40;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  pointer-events: auto;
  background: transparent;
}

/* Pure Monochrome Stepped 8-bit Pixel Speech Bubble (Full Black Stepped Outline + White Fill) */
.cute-trash__bubble {
  position: absolute;
  right: 8px;
  bottom: calc(100% + 16px);
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: max-content;
  max-width: 240px;
  padding: 5px 11px;
  border: 0;
  border-radius: 0;
  background: #ffffff;
  box-shadow:
    /* Inner white fill extending 2px on each straight side (leaving 4 notched corners) */
    0 -2px 0 0 #ffffff,
    0 2px 0 0 #ffffff,
    -2px 0 0 0 #ffffff,
    2px 0 0 0 #ffffff,
    /* 4 diagonal corner stair pixels */
    -2px -2px 0 0 #0d1324,
    2px -2px 0 0 #0d1324,
    -2px 2px 0 0 #0d1324,
    2px 2px 0 0 #0d1324,
    /* Full 4-side black pixel border flush outside the white fill */
    0 -4px 0 0 #0d1324,
    0 4px 0 0 #0d1324,
    -4px 0 0 0 #0d1324,
    4px 0 0 0 #0d1324;
  color: #0d1324;
  font-family: var(--os-font-mono, ui-monospace, SFMono-Regular, Menlo, monospace);
  font-size: 11.5px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.4;
  text-align: center;
  word-break: keep-all;
  animation: trash-pixel-pop 160ms steps(4, end);
}

.cute-trash__bubble-tail {
  position: absolute;
  right: 22px;
  top: calc(100% + 2px);
  display: block;
  image-rendering: pixelated;
  pointer-events: none;
}

/* Steady button size — body NEVER grows or jumps! */
.cute-trash__btn {
  display: grid;
  place-items: center;
  width: 86px;
  height: 66px;
  padding: 2px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  box-shadow: none;
  color: var(--os-ink);
  cursor: pointer;
}

.cute-trash__btn:hover {
  background: transparent;
}

.cute-trash__svg {
  width: 82px;
  height: 62px;
  image-rendering: pixelated;
  overflow: visible;
}

/* Uniform solid red Kirby-style oval mouth smoothly expands while the cat body stays completely steady */
.cute-trash__kirby-mouth {
  transform-box: view-box;
  transform-origin: 12.5px 20.5px;
  transform: scale(0.05);
  opacity: 0;
  transition: transform 240ms cubic-bezier(0.22, 1, 0.36, 1), opacity 160ms ease;
}

.cute-trash__kirby-mouth.is-talking {
  transform: scale(0.62);
  opacity: 1;
}

.cute-trash__kirby-mouth.is-wide {
  transform: scale(1);
  opacity: 1;
}

.cute-trash.is-over .cute-trash__kirby-mouth.is-wide {
  transform: scale(1.16);
  opacity: 1;
}

.cute-trash__z-sm {
  animation: cat-zzz-float 2.8s steps(6, end) infinite;
}

.cute-trash__z-lg {
  animation: cat-zzz-float 2.8s steps(6, end) 0.7s infinite;
}

.cute-trash__tail {
  transform-box: fill-box;
  transform-origin: left bottom;
  animation: cat-tail-sway 2.2s steps(3, end) infinite;
}

@keyframes trash-pixel-pop {
  from { opacity: 0; transform: translateY(4px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes cat-zzz-float {
  0% { opacity: 0.15; transform: translate(0, 1px); }
  45% { opacity: 0.92; transform: translate(4px, -4px); }
  100% { opacity: 0.1; transform: translate(8px, -9px); }
}

@keyframes cat-tail-sway {
  0%, 100% { transform: rotate(0deg); }
  50% { transform: rotate(-6deg) translateY(-1px); }
}

@media (max-width: 640px) {
  .cute-trash {
    right: 10px;
    bottom: calc(var(--os-taskbar-h, 46px) + 8px);
  }
  .cute-trash__btn {
    width: 72px;
    height: 56px;
  }
  .cute-trash__svg {
    width: 68px;
    height: 52px;
  }
}
</style>
