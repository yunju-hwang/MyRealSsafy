<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'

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

const svgUid = useId()
const dockRef = ref(null)
const isHovered = ref(false)
const isOver = ref(false)
const isChomping = ref(false)
const showTip = ref(false)
const guideDismissed = ref(false)
const isPeriodicPeek = ref(false)
const peekMessageIdx = ref(0)

const periodicMessages = [
  '안 쓰는 일정은 여기로 쏙!',
  '여기로 끌어다 놓으면 정리돼요',
  '뚜껑 열고 기다리는 중이에요',
]

let dragDepth = 0
let chompTimer = null
let initialPeekTimer = null
let periodicInterval = null
let peekCloseTimer = null

const isHatchOpen = computed(() =>
  !isChomping.value && (
    isHovered.value
    || isPeriodicPeek.value
    || props.alwaysOpen
    || isOver.value
    || props.dragging
    || showTip.value
  ),
)

const stateClass = computed(() => {
  if (isChomping.value) return 'is-chomping'
  if (isOver.value) return 'is-over'
  if (props.dragging) return 'is-dragging'
  if (isHatchOpen.value) return 'is-open'
  return 'is-idle'
})

const bubbleText = computed(() => {
  if (props.deletedLabel) return props.deletedLabel
  if (isOver.value) return '놓으면 휴지통에 쏙 버려요!'
  if (props.dragging) return props.draggingLabel ? `‘${props.draggingLabel}’ 여기로!` : '여기로 끌어다 놓으세요'
  if (isHovered.value || showTip.value) {
    return props.guideText || `삭제할 ${props.contextLabel}을(를) 끌어다 놓으세요`
  }
  if (isPeriodicPeek.value) {
    return periodicMessages[peekMessageIdx.value % periodicMessages.length]
  }
  if (props.alwaysOpen && !guideDismissed.value) {
    return props.guideText || `삭제할 ${props.contextLabel}을(를) 끌어다 놓으세요`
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
    peekMessageIdx.value = (peekMessageIdx.value + 1) % periodicMessages.length
  }, 3000)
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
  }, 680)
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
    periodicInterval = setInterval(triggerPeriodicPeek, 8000)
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
    </div>

    <button
      type="button"
      class="cute-trash__btn"
      :aria-label="contextLabel + ' 삭제 휴지통'"
      @mouseenter="isHovered = true"
      @mouseleave="isHovered = false"
      @click="toggleTip"
    >
      <svg class="cute-trash__svg" viewBox="0 0 96 104" fill="none" aria-hidden="true">
        <defs>
          <linearGradient :id="`${svgUid}-body`" x1="20%" y1="0%" x2="80%" y2="100%">
            <stop offset="0%" stop-color="#ffffff" />
            <stop offset="55%" stop-color="#eef6ff" />
            <stop offset="100%" stop-color="#d6e8ff" />
          </linearGradient>
          <linearGradient :id="`${svgUid}-lid`" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#7db7ff" />
            <stop offset="100%" stop-color="#4d85ea" />
          </linearGradient>
          <filter :id="`${svgUid}-shadow`" x="-14%" y="-14%" width="128%" height="132%">
            <feDropShadow dx="0" dy="3" stdDeviation="2.5" flood-color="#2852a8" flood-opacity="0.16" />
          </filter>
        </defs>

        <!-- Soft ground shadow -->
        <ellipse class="cute-trash__ground" cx="48" cy="95" rx="26" ry="4.5" fill="#4f7bd9" fill-opacity="0.16" />

        <g class="cute-trash__unit" :filter="`url(#${svgUid}-shadow)`">
          <!-- Inner cavity (visible when lid opens) -->
          <ellipse class="cute-trash__cavity" cx="48" cy="36" rx="23" ry="5.5" fill="#334d82" />

          <!-- Minimalist rounded bin body -->
          <path
            d="M23 36h50l-4.2 47.2c-.5 5-4.7 8.8-9.8 8.8H37c-5.1 0-9.3-3.8-9.8-8.8L23 36Z"
            :fill="`url(#${svgUid}-body)`"
            stroke="#5a8ae6"
            stroke-width="2.2"
            stroke-linejoin="round"
          />

          <!-- Top rim highlight -->
          <path d="M25.5 39h45" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-opacity="0.9" />

          <!-- Subtle lower vertical grooves -->
          <line x1="36" y1="73" x2="36.8" y2="83" stroke="#9cc0f7" stroke-width="2" stroke-linecap="round" />
          <line x1="48" y1="73" x2="48" y2="83" stroke="#9cc0f7" stroke-width="2" stroke-linecap="round" />
          <line x1="60" y1="73" x2="59.2" y2="83" stroke="#9cc0f7" stroke-width="2" stroke-linecap="round" />

          <!-- Cute Minimal Kawaii Face -->
          <!-- Eyes -->
          <template v-if="isChomping">
            <path d="M35 55l3.5-2.6 3.5 2.6" stroke="#223763" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M54 55l3.5-2.6 3.5 2.6" stroke="#223763" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round" />
          </template>
          <template v-else>
            <circle cx="38.5" cy="54.5" r="3" fill="#223763" />
            <circle cx="37.6" cy="53.4" r="1.1" fill="#ffffff" />
            <circle cx="57.5" cy="54.5" r="3" fill="#223763" />
            <circle cx="56.6" cy="53.4" r="1.1" fill="#ffffff" />
          </template>

          <!-- Rosy cheeks -->
          <ellipse cx="32.5" cy="59" rx="3.4" ry="2" fill="#ffa3b5" fill-opacity="0.68" />
          <ellipse cx="63.5" cy="59" rx="3.4" ry="2" fill="#ffa3b5" fill-opacity="0.68" />

          <!-- Mouth: excited O when dragging over, sweet smile otherwise -->
          <circle v-if="isOver" cx="48" cy="60.5" r="3.2" fill="#ff7d97" stroke="#223763" stroke-width="1.6" />
          <path v-else d="M44.5 59.5c1.1 2.2 5.9 2.2 7 0" stroke="#223763" stroke-width="2" stroke-linecap="round" />

          <!-- Clean Hinged Lid with TRIPBIT Lime Handle -->
          <g class="cute-trash__lid">
            <!-- Signature pastel-lime pill handle -->
            <rect x="40" y="18" width="16" height="6.5" rx="3.25" fill="#e9ff6e" stroke="#3e6fd1" stroke-width="2" />
            <!-- Smooth pastel-cobalt lid cap -->
            <path
              d="M19 32.5c0-4.4 3.6-8 8-8h42c4.4 0 8 3.6 8 8v1.5c0 1.4-1.1 2.5-2.5 2.5h-53c-1.4 0-2.5-1.1-2.5-2.5v-1.5Z"
              :fill="`url(#${svgUid}-lid)`"
              stroke="#3b6bd0"
              stroke-width="2.1"
              stroke-linejoin="round"
            />
            <!-- Gloss highlight -->
            <path d="M27 29.2h20" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-opacity="0.55" />
          </g>
        </g>
      </svg>
      <span class="cute-trash__label">휴지통</span>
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

.cute-trash__bubble {
  position: absolute;
  right: 4px;
  bottom: calc(100% + 6px);
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: max-content;
  max-width: 210px;
  padding: 6px 11px;
  border: 1.5px solid var(--os-blue-400);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 8px 20px -8px rgba(47, 105, 228, 0.24);
  color: var(--os-ink);
  font-size: var(--os-text-xs);
  font-weight: 700;
  line-height: 1.38;
  text-align: center;
  word-break: keep-all;
  animation: trash-bubble-in 180ms var(--os-ease);
}

.cute-trash__bubble::after {
  content: '';
  position: absolute;
  right: 22px;
  top: 100%;
  width: 8px;
  height: 8px;
  border-right: 1.5px solid var(--os-blue-400);
  border-bottom: 1.5px solid var(--os-blue-400);
  background: rgba(255, 255, 255, 0.95);
  transform: translateY(-4px) rotate(45deg);
}

.cute-trash__btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  width: 74px;
  padding: 2px;
  border: 0;
  border-radius: 14px;
  background: transparent;
  box-shadow: none;
  color: var(--os-ink);
  cursor: pointer;
  transition: transform 200ms var(--os-ease), filter 200ms var(--os-ease);
}

.cute-trash__btn:hover {
  background: transparent;
  transform: translateY(-3px) scale(1.04);
}

.cute-trash.is-dragging .cute-trash__btn {
  transform: scale(1.06);
  filter: drop-shadow(0 0 10px rgba(72, 144, 255, 0.4));
}

.cute-trash.is-over .cute-trash__btn {
  transform: translateY(-4px) scale(1.12);
  filter: drop-shadow(0 0 16px rgba(72, 144, 255, 0.62));
}

.cute-trash__svg {
  width: 66px;
  height: 72px;
  overflow: visible;
}

.cute-trash__label {
  font-size: 11px;
  font-weight: 700;
  color: var(--os-ink-2);
  text-shadow: 0 1px 4px rgba(255, 255, 255, 0.9);
  line-height: 1;
}

.cute-trash__lid {
  transform-box: view-box;
  transform-origin: 73px 34px;
  transition: transform 280ms cubic-bezier(0.22, 1, 0.36, 1);
}

.cute-trash__cavity {
  opacity: 0;
  transition: opacity 200ms ease;
}

.cute-trash.is-open .cute-trash__lid,
.cute-trash.is-dragging .cute-trash__lid {
  transform: translate(1px, -5px) rotate(16deg);
}

.cute-trash.is-over .cute-trash__lid {
  transform: translate(2px, -8px) rotate(28deg);
}

.cute-trash.is-open .cute-trash__cavity,
.cute-trash.is-dragging .cute-trash__cavity,
.cute-trash.is-over .cute-trash__cavity {
  opacity: 1;
}

.cute-trash.is-chomping .cute-trash__unit {
  animation: trash-chomp 540ms cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes trash-bubble-in {
  from { opacity: 0; transform: translateY(5px) scale(0.95); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@keyframes trash-chomp {
  0% { transform: scale(1); }
  30% { transform: scale(1.12, 0.88) translateY(3px); }
  62% { transform: scale(0.95, 1.07) translateY(-4px); }
  100% { transform: scale(1); }
}

@media (max-width: 640px) {
  .cute-trash {
    right: 10px;
    bottom: calc(var(--os-taskbar-h, 46px) + 8px);
  }
  .cute-trash__btn {
    width: 62px;
  }
  .cute-trash__svg {
    width: 54px;
    height: 60px;
  }
}
</style>
