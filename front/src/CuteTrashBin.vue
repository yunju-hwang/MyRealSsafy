<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'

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

const svgUid = useId()
const dockRef = ref(null)
const isHovered = ref(false)
const isOver = ref(false)
const isLaunching = ref(false)
const showTip = ref(false)
const guideDismissed = ref(false)
const isPeriodicPeek = ref(false)
const peekMessageIdx = ref(0)

const periodicMessages = [
  '안 쓰는 파일은 여기로 쏙! ✨',
  '뚜껑 열어두고 기다리는 중~ 🚀',
  '삭제할 항목을 끌어다 놓아주세요!',
  '우주 휴지통이 깔끔하게 정리해 드릴게요!',
]

let dragDepth = 0
let launchTimer = null
let initialPeekTimer = null
let periodicInterval = null
let peekCloseTimer = null

const isHatchOpen = computed(() =>
  !isLaunching.value && (
    isHovered.value
    || isPeriodicPeek.value
    || props.alwaysOpen
    || isOver.value
    || props.dragging
    || showTip.value
  ),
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
  if (isOver.value) return '놓으면 우주로 슝~ 발사해요!'
  if (props.dragging) return props.draggingLabel ? `‘${props.draggingLabel}’ 여기로!` : '우주 휴지통에 놓아주세요'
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
  if (isLaunching.value || isHovered.value || isOver.value || props.dragging || props.deletedLabel || showTip.value) {
    return
  }
  isPeriodicPeek.value = true
  clearTimeout(peekCloseTimer)
  peekCloseTimer = setTimeout(() => {
    isPeriodicPeek.value = false
    peekMessageIdx.value = (peekMessageIdx.value + 1) % periodicMessages.length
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
  isLaunching.value = true
  clearTimeout(launchTimer)
  launchTimer = setTimeout(() => {
    isLaunching.value = false
  }, 950)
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
    periodicInterval = setInterval(triggerPeriodicPeek, 7000)
  }, 1800)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handleOutsidePointerDown, true)
  clearTimeout(launchTimer)
  clearTimeout(initialPeekTimer)
  clearTimeout(peekCloseTimer)
  clearInterval(periodicInterval)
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
      <svg class="rocket-trash__svg" viewBox="0 0 120 132" fill="none" aria-hidden="true">
        <defs>
          <linearGradient :id="`${svgUid}-blue`" x1="20%" y1="0%" x2="85%" y2="100%">
            <stop offset="0%" stop-color="#98c4ff" />
            <stop offset="55%" stop-color="#6da0f2" />
            <stop offset="100%" stop-color="#4e7fd6" />
          </linearGradient>
          <linearGradient :id="`${svgUid}-body`" x1="15%" y1="0%" x2="85%" y2="100%">
            <stop offset="0%" stop-color="#ffffff" />
            <stop offset="72%" stop-color="#f2f6ff" />
            <stop offset="100%" stop-color="#dfe9fb" />
          </linearGradient>
          <linearGradient :id="`${svgUid}-lid`" x1="25%" y1="0%" x2="75%" y2="100%">
            <stop offset="0%" stop-color="#ffffff" />
            <stop offset="70%" stop-color="#f6f7fb" />
            <stop offset="100%" stop-color="#e4e8f4" />
          </linearGradient>
          <linearGradient :id="`${svgUid}-cavity`" x1="0%" y1="0%" x2="0%" y2="100%">
            <stop offset="0%" stop-color="#3f4d73" />
            <stop offset="100%" stop-color="#5d6d96" />
          </linearGradient>
          <linearGradient :id="`${svgUid}-gold`" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#ffe784" />
            <stop offset="60%" stop-color="#ffd04f" />
            <stop offset="100%" stop-color="#f5b32e" />
          </linearGradient>
          <filter :id="`${svgUid}-soft`" x="-12%" y="-12%" width="124%" height="124%">
            <feDropShadow dx="0" dy="3" stdDeviation="2.6" flood-color="#35589a" flood-opacity="0.18" />
          </filter>
        </defs>

        <!-- Soft transparent-friendly ground shadow -->
        <ellipse class="rocket-trash__shadow" cx="60" cy="123" rx="34" ry="5.5" fill="#6b8ed6" fill-opacity="0.2" />

        <!-- Exhaust flame on drop/launch -->
        <g class="rocket-trash__flame">
          <path d="M48 112c2 10 8 15 12 18 4-3 10-8 12-18H48Z" fill="#ffae4c" />
          <path d="M53 112c1.5 6.5 4.5 10 7 12 2.5-2 5.5-5.5 7-12H53Z" fill="#ffe47a" />
        </g>

        <g class="rocket-trash__craft" :filter="`url(#${svgUid}-soft)`">
          <!-- Left rocket fin -->
          <path
            d="M32 76C17 79 9 91 8 103c-.3 3.5 2.7 5.5 5.8 4.1 6.2-2.7 13.5-5.8 19.8-5.6L32 76Z"
            :fill="`url(#${svgUid}-blue)`"
            stroke="#537ac9"
            stroke-width="1.6"
            stroke-linejoin="round"
          />
          <!-- Left fin yellow stripes -->
          <path d="M15 92.5c3.8-1.4 7.7-2 11.4-1.8" stroke="#ffd85e" stroke-width="3.2" stroke-linecap="round" />
          <path d="M13.5 98.5c4.2-1.5 8.5-2.1 12.6-1.9" stroke="#ffd85e" stroke-width="3.2" stroke-linecap="round" />

          <!-- Right rocket fin -->
          <path
            d="M88 76c15 3 23 15 24 27 .3 3.5-2.7 5.5-5.8 4.1-6.2-2.7-13.5-5.8-19.8-5.6L88 76Z"
            :fill="`url(#${svgUid}-blue)`"
            stroke="#537ac9"
            stroke-width="1.6"
            stroke-linejoin="round"
          />
          <!-- Right fin star -->
          <path
            d="M99 90.5l1.9 3.6 4 .7-2.8 2.9.6 4-3.7-1.8-3.7 1.8.6-4-2.8-2.9 4-.7 1.9-3.6Z"
            :fill="`url(#${svgUid}-gold)`"
            stroke="#df9d23"
            stroke-width="1"
            stroke-linejoin="round"
          />

          <!-- Bottom ribbed hoodie hem -->
          <path
            d="M38 106h44l-2.8 10.5c-.9 2.7-3.4 4.5-6.4 4.5H47.2c-3 0-5.5-1.8-6.4-4.5L38 106Z"
            :fill="`url(#${svgUid}-blue)`"
            stroke="#4c74c2"
            stroke-width="1.6"
            stroke-linejoin="round"
          />
          <path d="M46 108v11M53 108v12M60 108v12M67 108v12M74 108v11" stroke="#4c74c2" stroke-opacity="0.38" stroke-width="1.3" stroke-linecap="round" />

          <!-- Main hoodie fuselage -->
          <path
            d="M29 66c0-5 14-9 31-9s31 4 31 9l-5.5 39c-.7 4.4-4.5 7.5-9 7.5H43.5c-4.5 0-8.3-3.1-9-7.5L29 66Z"
            :fill="`url(#${svgUid}-body)`"
            stroke="#b4c8ec"
            stroke-width="1.6"
          />
          <!-- Side blue hoodie sleeves/panels -->
          <path
            d="M29.5 68c4.5 1.8 9 3.6 11.2 10.5l-4.2 29.8c-1.8-1-2.8-2.8-3.1-5L29.5 68Z"
            :fill="`url(#${svgUid}-blue)`"
            fill-opacity="0.72"
          />
          <path
            d="M90.5 68c-4.5 1.8-9 3.6-11.2 10.5l4.2 29.8c1.8-1 2.8-2.8 3.1-5L90.5 68Z"
            :fill="`url(#${svgUid}-blue)`"
            fill-opacity="0.72"
          />

          <!-- Front kangaroo pocket -->
          <path
            d="M45 91h30c2.2 0 4 1.5 4.4 3.7l1.8 10.8c.3 2-1.2 3.8-3.3 3.8H42.1c-2.1 0-3.6-1.8-3.3-3.8l1.8-10.8c.4-2.2 2.2-3.7 4.4-3.7Z"
            :fill="`url(#${svgUid}-blue)`"
            stroke="#5a86d6"
            stroke-width="1.4"
          />
          <!-- Yellow ringed Saturn on pocket -->
          <ellipse cx="60" cy="100.5" rx="9.5" ry="3.2" transform="rotate(-16 60 100.5)" stroke="#f6bc3b" stroke-width="2" fill="none" />
          <circle cx="60" cy="100.5" r="5" :fill="`url(#${svgUid}-gold)`" stroke="#df9d23" stroke-width="1" />
          <path d="M51.5 103c4.2 1.1 11.2-.8 17-4.4" stroke="#ffe784" stroke-width="1.8" stroke-linecap="round" />

          <!-- Dark interior cavity (visible when lid opens) -->
          <ellipse class="rocket-trash__cavity" cx="60" cy="65" rx="26.5" ry="8.5" :fill="`url(#${svgUid}-cavity)`" />

          <!-- Fluffy white hoodie collar rim -->
          <path
            d="M27 65c0-6.2 14.8-10.5 33-10.5S93 58.8 93 65c0 4.8-3.5 7.6-10.2 8.8-8.2 1.4-14.2 2.4-19.5 6.8a5 5 0 0 1-6.6 0c-5.3-4.4-11.3-5.4-19.5-6.8C30.5 72.6 27 69.8 27 65Z"
            :fill="`url(#${svgUid}-body)`"
            stroke="#c1d3f2"
            stroke-width="1.5"
          />
          <ellipse cx="60" cy="64.2" rx="25" ry="6.2" :fill="`url(#${svgUid}-cavity)`" />

          <!-- Hoodie drawstrings with star charms -->
          <path d="M50 74.5v10.5" stroke="#ffffff" stroke-width="3.4" stroke-linecap="round" />
          <path d="M50 74.5v10.5" stroke="#bfd1f0" stroke-width="1.1" stroke-linecap="round" />
          <path d="M70 74.5v10.5" stroke="#ffffff" stroke-width="3.4" stroke-linecap="round" />
          <path d="M70 74.5v10.5" stroke="#bfd1f0" stroke-width="1.1" stroke-linecap="round" />
          <path
            d="M50 82l1.6 3.1 3.4.5-2.4 2.4.5 3.4-3.1-1.6-3.1 1.6.5-3.4-2.4-2.4 3.4-.5L50 82Z"
            :fill="`url(#${svgUid}-gold)`"
            stroke="#df9d23"
            stroke-width="0.9"
          />
          <path
            d="M70 82l1.6 3.1 3.4.5-2.4 2.4.5 3.4-3.1-1.6-3.1 1.6.5-3.4-2.4-2.4 3.4-.5L70 82Z"
            :fill="`url(#${svgUid}-gold)`"
            stroke="#df9d23"
            stroke-width="0.9"
          />

          <!-- Hinged Cute Character Lid (tilts open!) -->
          <g class="rocket-trash__lid">
            <!-- Underside depth ellipse of lid -->
            <ellipse cx="60" cy="60.5" rx="29.5" ry="8.5" fill="#5e6d92" />

            <!-- Fluffy cloud-puff space hat -->
            <path
              d="M44 35c-1.5-8.5 5.2-17.5 14.5-18.8 7.6-1.1 14 2.6 17.5 7.4 6.5-.8 13.5 3.5 14.8 10.6 1 5.6-2 11.4-7.4 13.5l-38-1.5C43 43.2 44.6 38.8 44 35Z"
              :fill="`url(#${svgUid}-lid)`"
              stroke="#cbd7ec"
              stroke-width="1.4"
            />
            <!-- Sky-blue hatband -->
            <path
              d="M47 36.2c9.5-2.6 21.5-1.2 31.5 3.4l-1.5 4.6c-9.8-4.5-21.3-5.8-30.5-3.4l.5-4.6Z"
              :fill="`url(#${svgUid}-blue)`"
            />
            <!-- Mini blue ringed Saturn on hatband -->
            <ellipse cx="73" cy="36.2" rx="7.2" ry="2.4" transform="rotate(14 73 36.2)" stroke="#f6c445" stroke-width="1.8" fill="none" />
            <circle cx="73" cy="36.2" r="3.9" :fill="`url(#${svgUid}-blue)`" stroke="#4d78c9" stroke-width="1" />

            <!-- Main white domed lid face -->
            <path
              d="M30.5 59.5C32 42 46 33.5 61 35c14.5 1.4 27 11 28.5 25.5-11 4.2-48 4.2-59-1Z"
              :fill="`url(#${svgUid}-lid)`"
              stroke="#c9d5ea"
              stroke-width="1.5"
            />

            <!-- Cute winking face -->
            <!-- Left shiny eye -->
            <ellipse cx="50" cy="46.5" rx="3.4" ry="4.5" transform="rotate(-10 50 46.5)" fill="#3b4363" />
            <circle cx="49" cy="44.8" r="1.4" fill="#ffffff" />
            <circle cx="51" cy="48.5" r="0.8" fill="#ffd49c" />

            <!-- Right winking eye -->
            <path d="M72.5 44.2l-5.8 2.8 5.4 3.4" stroke="#3b4363" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" />

            <!-- Rosy blush cheeks -->
            <ellipse cx="42" cy="51.5" rx="3.6" ry="2.1" fill="#f7b2a8" fill-opacity="0.72" />
            <ellipse cx="75.5" cy="54" rx="3.8" ry="2.2" fill="#f7b2a8" fill-opacity="0.72" />

            <!-- Happy smile -->
            <path d="M56.5 48.2c2.2 1.2 5.4 1.3 7.4.1-.3 3.7-2.2 5.6-4.1 5.5-2-.1-3.6-2.1-3.3-5.6Z" fill="#d9715d" />
            <path d="M57.6 51.6c1.5-.8 3.6-.7 4.9.1-.8 1.4-2 2.1-3 2-1 0-1.7-.9-1.9-2.1Z" fill="#ff9e8e" />
          </g>
        </g>

        <!-- Cheerful sparkles & pop rays when lid opens -->
        <g class="rocket-trash__stars">
          <path d="M26 24l4.5 5.2" stroke="#ffd454" stroke-width="3.2" stroke-linecap="round" />
          <path d="M18.5 34l6.5 2.4" stroke="#ffd454" stroke-width="3.2" stroke-linecap="round" />
          <path d="M19 45l5.5-1.2" stroke="#ffd454" stroke-width="3.2" stroke-linecap="round" />
          <path d="M18 67l2.2 4.6 4.6 2.2-4.6 2.2-2.2 4.6-2.2-4.6-4.6-2.2 4.6-2.2L18 67Z" fill="#ffd85e" />
          <path d="M101 58l2.2 4.6 4.6 2.2-4.6 2.2-2.2 4.6-2.2-4.6-4.6-2.2 4.6-2.2L101 58Z" fill="#ffd85e" />
          <circle cx="95" cy="74" r="2.2" fill="#ffe68c" />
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
  background: transparent;
}

.rocket-trash__bubble {
  position: absolute;
  right: 2px;
  bottom: calc(100% + 6px);
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: max-content;
  max-width: 220px;
  padding: 7px 12px;
  border: 1.5px solid var(--os-blue-400);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 8px 20px -6px rgba(47, 105, 228, 0.25);
  color: var(--os-ink);
  font-size: var(--os-text-xs);
  font-weight: 700;
  line-height: 1.38;
  text-align: center;
  word-break: keep-all;
  animation: rocket-pop 200ms var(--os-ease);
}

.rocket-trash__bubble::after {
  content: '';
  position: absolute;
  right: 28px;
  top: 100%;
  width: 9px;
  height: 9px;
  border-right: 1.5px solid var(--os-blue-400);
  border-bottom: 1.5px solid var(--os-blue-400);
  background: rgba(255, 255, 255, 0.96);
  transform: translateY(-4.5px) rotate(45deg);
}

.rocket-trash__btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  width: 86px;
  padding: 2px;
  border: 0;
  border-radius: 16px;
  background: transparent;
  box-shadow: none;
  color: var(--os-ink);
  cursor: pointer;
  transition: transform 200ms var(--os-ease), filter 200ms var(--os-ease);
}

.rocket-trash__btn:hover {
  background: transparent;
  transform: translateY(-3px) scale(1.04);
  filter: drop-shadow(0 8px 14px rgba(62, 114, 214, 0.22));
}

.rocket-trash.is-dragging .rocket-trash__btn {
  background: transparent;
  transform: scale(1.06);
  filter: drop-shadow(0 0 12px rgba(72, 144, 255, 0.45));
}

.rocket-trash.is-over .rocket-trash__btn {
  background: transparent;
  transform: translateY(-5px) scale(1.1);
  filter: drop-shadow(0 0 18px rgba(72, 144, 255, 0.65));
}

.rocket-trash__svg {
  width: 78px;
  height: 86px;
  overflow: visible;
}

.rocket-trash__label {
  font-size: 11px;
  font-weight: 700;
  color: var(--os-ink-2);
  text-shadow: 0 1px 4px rgba(255, 255, 255, 0.9);
  line-height: 1;
}

.rocket-trash__lid {
  transform-box: view-box;
  transform-origin: 86px 60px;
  transition: transform 320ms cubic-bezier(0.22, 1, 0.36, 1);
}

.rocket-trash__cavity {
  opacity: 0;
  transition: opacity 220ms ease;
}

.rocket-trash.is-open .rocket-trash__lid,
.rocket-trash.is-dragging .rocket-trash__lid {
  transform: translate(1px, -7px) rotate(14deg);
}

.rocket-trash.is-over .rocket-trash__lid {
  transform: translate(3px, -11px) rotate(24deg);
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
  opacity: 0.72;
  animation: rocket-flicker 220ms ease-in-out infinite alternate;
}

.rocket-trash.is-launching .rocket-trash__flame {
  opacity: 1;
  animation: rocket-flicker 110ms ease-in-out infinite alternate;
}

.rocket-trash.is-launching .rocket-trash__craft {
  animation: rocket-launch 780ms var(--os-ease);
}

.rocket-trash.is-launching .rocket-trash__shadow {
  animation: rocket-shadow-shrink 780ms var(--os-ease);
}

.rocket-trash__stars {
  opacity: 0;
  transform-box: view-box;
  transform-origin: 60px 55px;
  transition: opacity 240ms ease, transform 260ms var(--os-ease);
  transform: scale(0.86);
}

.rocket-trash.is-open .rocket-trash__stars,
.rocket-trash.is-over .rocket-trash__stars,
.rocket-trash.is-launching .rocket-trash__stars {
  opacity: 1;
  transform: scale(1);
}

@keyframes rocket-pop {
  from { opacity: 0; transform: translateY(6px) scale(0.95); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@keyframes rocket-flicker {
  0% { transform: scaleY(0.86); }
  100% { transform: scaleY(1.16); }
}

@keyframes rocket-launch {
  0% { transform: translateY(0); }
  22% { transform: translateY(3px); }
  55% { transform: translateY(-24px); }
  85% { transform: translateY(2px); }
  100% { transform: translateY(0); }
}

@keyframes rocket-shadow-shrink {
  0%, 100% { transform: scaleX(1); opacity: 0.2; }
  55% { transform: scaleX(0.45); opacity: 0.06; }
}

@media (max-width: 640px) {
  .rocket-trash {
    right: 10px;
    bottom: calc(var(--os-taskbar-h, 46px) + 8px);
  }
  .rocket-trash__btn {
    width: 68px;
  }
  .rocket-trash__svg {
    width: 60px;
    height: 68px;
  }
}
</style>
