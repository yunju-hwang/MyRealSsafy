<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  dragging: { type: Boolean, default: false },
  draggingLabel: { type: String, default: '' },
  deletedLabel: { type: String, default: '' },
  canUndo: { type: Boolean, default: false },
  contextLabel: { type: String, default: '항목' },
  alwaysOpen: { type: Boolean, default: false },
  guideText: { type: String, default: '' },
})

const emit = defineEmits(['drop-item', 'undo'])

const dockRef = ref(null)
const isHovered = ref(false)
const isOver = ref(false)
const isLaunching = ref(false)
const showTip = ref(false)
const guideDismissed = ref(false)
let dragDepth = 0
let launchTimer = null

const isHatchOpen = computed(() =>
  !isLaunching.value && (isHovered.value || props.alwaysOpen || isOver.value || props.dragging || showTip.value),
)

const stateClass = computed(() => {
  if (isLaunching.value) return 'is-launching'
  if (isOver.value) return 'is-over'
  if (props.dragging) return 'is-dragging'
  if (isHatchOpen.value) return 'is-open'
  return 'is-idle'
})

const bubbleText = computed(() => {
  if (props.deletedLabel) return props.deletedLabel
  if (isOver.value) return '놓으면 우주로 발사해요!'
  if (props.dragging) return props.draggingLabel ? `‘${props.draggingLabel}’ 여기로!` : '로켓 휴지통에 놓아주세요'
  if (isHovered.value || showTip.value) {
    return props.guideText || `삭제할 ${props.contextLabel}을(를) 끌어다 놓으세요`
  }
  if (props.alwaysOpen && !guideDismissed.value) {
    return props.guideText || `삭제할 ${props.contextLabel}을(를) 끌어다 놓으세요`
  }
  return ''
})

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
  const payload = event.dataTransfer?.getData('application/x-tripbit-trash')
    || event.dataTransfer?.getData('text/plain')
    || ''
  isLaunching.value = true
  clearTimeout(launchTimer)
  launchTimer = setTimeout(() => {
    isLaunching.value = false
  }, 950)
  emit('drop-item', payload)
}

function toggleTip() {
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
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handleOutsidePointerDown, true)
  clearTimeout(launchTimer)
})
</script>

<template>
  <aside
    ref="dockRef"
    class="rocket-trash"
    :class="stateClass"
    aria-label="삭제 휴지통"
    @dragenter="handleDragEnter"
    @dragover="handleDragOver"
    @dragleave="handleDragLeave"
    @drop="handleDrop"
  >
    <div v-if="bubbleText" class="rocket-trash__bubble" role="status" aria-live="polite">
      <span class="rocket-trash__text">{{ bubbleText }}</span>
      <button
        v-if="deletedLabel && canUndo"
        type="button"
        class="os-btn os-btn--primary os-btn--sm rocket-trash__undo"
        @click.stop="emit('undo')"
      >
        되돌리기
      </button>
    </div>

    <button
      type="button"
      class="rocket-trash__btn"
      :aria-label="contextLabel + ' 삭제 휴지통'"
      @mouseenter="isHovered = true"
      @mouseleave="isHovered = false"
      @click="toggleTip"
    >
      <svg class="rocket-trash__svg" viewBox="0 0 64 76" fill="none" aria-hidden="true">
        <!-- Pad shadow -->
        <ellipse class="rocket-trash__shadow" cx="32" cy="70" rx="18" ry="3" fill="#1d2742" fill-opacity="0.14"/>

        <!-- Exhaust flame (shown on launch or drag-over) -->
        <g class="rocket-trash__flame" shape-rendering="crispEdges">
          <path d="M26 58h12v5h-2v4h-3v4h-2v-4h-3v-4h-2z" fill="#ffa34f"/>
          <path d="M28 58h8v4h-2v4h-4v-4h-2z" fill="#ffd477"/>
          <rect x="30" y="59" width="4" height="3" fill="#ffffff"/>
        </g>

        <!-- Rocket body group (launches upward on drop) -->
        <g class="rocket-trash__craft">
          <!-- Side fins (pixel-cut retro style matching tripbit-rocket) -->
          <g shape-rendering="crispEdges">
            <path d="M18 39h-4v3h-3v4h-2v8h6v-3h4z" fill="#1d2742"/>
            <path d="M17 41h-3v3h-3v8h3v-3h3z" fill="#ffa34f"/>
            <path d="M46 39h4v3h3v4h2v8h-6v-3h-4z" fill="#1d2742"/>
            <path d="M47 41h3v3h3v8h-3v-3h-3z" fill="#ffa34f"/>
          </g>

          <!-- Main bin fuselage -->
          <g shape-rendering="crispEdges">
            <path d="M18 25h28v30h-3v4H21v-4h-3z" fill="#1d2742"/>
            <rect x="20" y="27" width="24" height="26" fill="#f6f9ff"/>
            <rect x="38" y="27" width="6" height="26" fill="#cadcf6"/>
            <!-- Nozzle base -->
            <rect x="23" y="53" width="18" height="4" fill="#8ea3c9"/>
            <rect x="25" y="54" width="14" height="2" fill="#4a5878"/>
          </g>

          <!-- Dark cavity revealed when hatch opens -->
          <rect class="rocket-trash__cavity" x="20" y="24" width="24" height="5" fill="#1d2742"/>

          <!-- Bin ribs + retro porthole -->
          <g shape-rendering="crispEdges">
            <!-- Porthole window -->
            <rect x="26" y="32" width="12" height="12" fill="#1d2742"/>
            <rect x="28" y="34" width="8" height="8" fill="#6f9be8"/>
            <rect x="29" y="35" width="3" height="3" fill="#ffffff"/>
            <!-- Subtle bin slot lines -->
            <rect x="23" y="47" width="4" height="4" fill="#a9c6f0"/>
            <rect x="30" y="47" width="4" height="4" fill="#a9c6f0"/>
            <rect x="37" y="47" width="4" height="4" fill="#a9c6f0"/>
          </g>

          <!-- Hinged nose cone / trash lid -->
          <g class="rocket-trash__cone" shape-rendering="crispEdges">
            <!-- Collar rim -->
            <rect x="16" y="21" width="32" height="6" fill="#1d2742"/>
            <rect x="18" y="23" width="28" height="2" fill="#ffa34f"/>
            <!-- Cone silhouette -->
            <path d="M30 4h4v3h3v3h3v4h3v4h2v4H19v-4h2v-4h3v-4h3V7h3z" fill="#1d2742"/>
            <path d="M30 7h4v3h3v4h3v4h2v3H22v-3h2v-4h3v-4h3z" fill="#ffa34f"/>
            <path d="M30 7h2v3h-2v4h-3v4h-2v3h-3v-3h2v-4h3v-4h3z" fill="#ffd477"/>
            <!-- Tiny antenna tip -->
            <rect x="31" y="2" width="2" height="3" fill="#1d2742"/>
          </g>
        </g>

        <!-- Pixel sparkles when open / over -->
        <g class="rocket-trash__stars" shape-rendering="crispEdges">
          <path d="M8 15h2v2h2v2h-2v2H8v-2H6v-2h2z" fill="#ffd477"/>
          <path d="M54 11h2v2h2v2h-2v2h-2v-2h-2v-2h2z" fill="#6f9be8"/>
        </g>
      </svg>
      <span class="rocket-trash__label">휴지통</span>
    </button>
  </aside>
</template>

<style scoped>
.rocket-trash {
  position: fixed;
  right: 18px;
  bottom: calc(var(--os-taskbar-h, 46px) + 12px);
  z-index: 40;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  pointer-events: auto;
}

.rocket-trash__bubble {
  position: absolute;
  right: 0;
  bottom: calc(100% + 8px);
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: max-content;
  max-width: 200px;
  padding: 6px 10px;
  border: 1px solid var(--os-ink);
  border-radius: var(--os-radius);
  background: var(--os-white);
  box-shadow: 0 2px 0 rgba(29, 39, 66, 0.16), var(--os-shadow-sm);
  color: var(--os-ink);
  font-size: var(--os-text-xs);
  font-weight: 600;
  line-height: 1.35;
  text-align: center;
  word-break: keep-all;
  animation: rocket-pop 160ms var(--os-ease);
}

.rocket-trash__bubble::after {
  content: '';
  position: absolute;
  right: 24px;
  top: 100%;
  width: 8px;
  height: 8px;
  border-right: 1px solid var(--os-ink);
  border-bottom: 1px solid var(--os-ink);
  background: var(--os-white);
  transform: translateY(-4px) rotate(45deg);
}

.rocket-trash__btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  width: 72px;
  padding: 6px 4px 5px;
  border: 1px solid transparent;
  border-radius: var(--os-radius);
  background: rgba(251, 252, 255, 0.78);
  backdrop-filter: blur(4px);
  color: var(--os-ink);
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast), box-shadow var(--os-fast);
}

.rocket-trash__btn:hover {
  background: var(--os-white);
  border-color: var(--os-sky-300);
  box-shadow: var(--os-shadow-sm);
  transform: translateY(-2px);
}

.rocket-trash.is-dragging .rocket-trash__btn {
  background: var(--os-sky-50);
  border: 1px dashed var(--os-blue-500);
  box-shadow: var(--os-shadow-sm);
}

.rocket-trash.is-over .rocket-trash__btn {
  background: var(--os-sky-100);
  border: 1px solid var(--os-blue-500);
  box-shadow: 0 0 0 3px rgba(61, 114, 224, 0.2);
  transform: translateY(-4px) scale(1.05);
}

.rocket-trash__svg {
  width: 54px;
  height: 64px;
  overflow: visible;
}

.rocket-trash__label {
  font-size: 10.5px;
  font-weight: 700;
  color: var(--os-ink-2);
  line-height: 1;
}

.rocket-trash__cone {
  transform-box: view-box;
  transform-origin: 18px 25px;
  transition: transform 220ms var(--os-ease);
}

.rocket-trash__cavity {
  opacity: 0;
  transition: opacity 160ms ease;
}

.rocket-trash.is-open .rocket-trash__cone,
.rocket-trash.is-dragging .rocket-trash__cone {
  transform: translate(-1px, -3px) rotate(-26deg);
}

.rocket-trash.is-over .rocket-trash__cone {
  transform: translate(-2px, -5px) rotate(-42deg);
}

.rocket-trash.is-open .rocket-trash__cavity,
.rocket-trash.is-dragging .rocket-trash__cavity,
.rocket-trash.is-over .rocket-trash__cavity {
  opacity: 1;
}

.rocket-trash__flame {
  opacity: 0;
  transform-box: fill-box;
  transform-origin: top center;
  transition: opacity 150ms ease;
}

.rocket-trash.is-over .rocket-trash__flame {
  opacity: 0.7;
  animation: rocket-flicker 240ms steps(2) infinite;
}

.rocket-trash.is-launching .rocket-trash__flame {
  opacity: 1;
  animation: rocket-flicker 120ms steps(2) infinite;
}

.rocket-trash.is-launching .rocket-trash__craft {
  animation: rocket-launch 780ms var(--os-ease);
}

.rocket-trash.is-launching .rocket-trash__shadow {
  animation: rocket-shadow-shrink 780ms var(--os-ease);
}

.rocket-trash__stars {
  opacity: 0;
  transition: opacity 200ms ease;
}

.rocket-trash.is-open .rocket-trash__stars,
.rocket-trash.is-over .rocket-trash__stars,
.rocket-trash.is-launching .rocket-trash__stars {
  opacity: 1;
}

@keyframes rocket-pop {
  from { opacity: 0; transform: translateY(4px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes rocket-flicker {
  0% { transform: scaleY(0.85); }
  100% { transform: scaleY(1.18); }
}

@keyframes rocket-launch {
  0% { transform: translateY(0); }
  22% { transform: translateY(3px); }
  55% { transform: translateY(-22px); }
  85% { transform: translateY(2px); }
  100% { transform: translateY(0); }
}

@keyframes rocket-shadow-shrink {
  0%, 100% { transform: scaleX(1); opacity: 0.14; }
  55% { transform: scaleX(0.45); opacity: 0.05; }
}

@media (max-width: 640px) {
  .rocket-trash {
    right: 10px;
    bottom: calc(var(--os-taskbar-h, 46px) + 8px);
  }
  .rocket-trash__btn {
    width: 60px;
    padding: 4px;
  }
  .rocket-trash__svg {
    width: 44px;
    height: 52px;
  }
}
</style>
