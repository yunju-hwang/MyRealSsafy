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

const uid = useId()
const dockRef = ref(null)
const isHovered = ref(false)
const isOver = ref(false)
const isPeeking = ref(false)
const justAte = ref(false)
const showTip = ref(false)
const clickedWhileOpen = ref(false)
const guideDismissed = ref(false)
let dragDepth = 0
let peekTimer = null
let closePeekTimer = null
let ateTimer = null
let tipTimer = null

const isMouthOpen = computed(() =>
  isHovered.value || props.alwaysOpen || isOver.value || props.dragging || isPeeking.value,
)
const mood = computed(() => {
  if (justAte.value) return 'happy'
  if (isOver.value) return 'excited'
  if (isHovered.value || props.dragging || props.alwaysOpen || isPeeking.value) return 'invite'
  return 'idle'
})

const bubbleText = computed(() => {
  if (props.deletedLabel) return props.deletedLabel
  if (isOver.value) return '여기에 놓으면 삭제돼요!'
  if (props.dragging) return '휴지통에 쏙 버려주세요!'
  if (isHovered.value) {
    return props.guideText || ('삭제할 ' + props.contextLabel + ' 여기에 버려요!')
  }
  if (props.alwaysOpen && !guideDismissed.value) {
    return props.guideText || ('삭제할 ' + props.contextLabel + ' 여기에 버려요!')
  }
  if (isPeeking.value || showTip.value) {
    return props.guideText || ('삭제할 ' + props.contextLabel + ' 여기에 버려요!')
  }
  return ''
})

function handleHoverStart() {
  isHovered.value = true
}

function handleHoverEnd() {
  isHovered.value = false
}

function triggerPeek() {
  if (props.alwaysOpen || props.dragging || isOver.value || justAte.value) return
  isPeeking.value = true
  clearTimeout(closePeekTimer)
  closePeekTimer = setTimeout(() => {
    isPeeking.value = false
  }, 1850)
}

function handleDragEnter(event) {
  event.preventDefault()
  dragDepth++
  isOver.value = true
  isPeeking.value = false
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
  isPeeking.value = false
  const payload = event.dataTransfer?.getData('application/x-tripbit-trash')
    || event.dataTransfer?.getData('text/plain')
    || ''
  justAte.value = true
  clearTimeout(ateTimer)
  ateTimer = setTimeout(() => {
    justAte.value = false
  }, 1150)
  emit('drop-item', payload)
}

function toggleTip() {
  clearTimeout(tipTimer)
  clearTimeout(closePeekTimer)
  if (props.alwaysOpen) {
    if (guideDismissed.value) {
      guideDismissed.value = false
      clickedWhileOpen.value = true
    } else {
      clickedWhileOpen.value = !clickedWhileOpen.value
      if (!clickedWhileOpen.value) guideDismissed.value = true
    }
    return
  }
  showTip.value = !showTip.value
  if (showTip.value) {
    isPeeking.value = true
  } else {
    isPeeking.value = false
  }
}

function handleOutsidePointerDown(event) {
  if (!dockRef.value || dockRef.value.contains(event.target)) return
  if (showTip.value || isPeeking.value) {
    showTip.value = false
    isPeeking.value = false
    clearTimeout(tipTimer)
    clearTimeout(closePeekTimer)
  }
  if (clickedWhileOpen.value) {
    clickedWhileOpen.value = false
    guideDismissed.value = true
  }
}

watch(() => props.alwaysOpen, () => {
  guideDismissed.value = false
  clickedWhileOpen.value = false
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
  clearInterval(peekTimer)
  clearTimeout(closePeekTimer)
  clearTimeout(ateTimer)
  clearTimeout(tipTimer)
})
</script>

<template>
  <aside
    ref="dockRef"
    class="cute-trash-dock"
    :class="['is-' + mood, { 'is-open': isMouthOpen, 'is-hovered': isHovered, 'has-dragging': dragging }]"
    aria-label="삭제 휴지통"
    @dragenter="handleDragEnter"
    @dragover="handleDragOver"
    @dragleave="handleDragLeave"
    @drop="handleDrop"
  >
    <div v-if="bubbleText" class="cute-trash-bubble" role="status" aria-live="polite">
      <span>{{ bubbleText }}</span>
      <button
        v-if="deletedLabel && canUndo"
        type="button"
        class="cute-trash-undo"
        @click.stop="emit('undo')"
      >
        되돌리기
      </button>
      <svg class="cute-trash-bubble-tail" viewBox="0 0 8 5" shape-rendering="crispEdges" aria-hidden="true">
        <rect x="2" y="0" width="4" height="1" fill="#ffffff"/>
        <rect x="2" y="1" width="3" height="1" fill="#ffffff"/>
        <rect x="2" y="2" width="2" height="1" fill="#ffffff"/>
        <rect x="2" y="3" width="1" height="1" fill="#ffffff"/>
        <rect x="1" y="0" width="1" height="5" fill="#121a2b"/>
        <rect x="2" y="4" width="1" height="1" fill="#121a2b"/>
        <rect x="3" y="3" width="1" height="1" fill="#121a2b"/>
        <rect x="4" y="2" width="1" height="1" fill="#121a2b"/>
        <rect x="5" y="1" width="1" height="1" fill="#121a2b"/>
        <rect x="6" y="0" width="1" height="1" fill="#121a2b"/>
      </svg>
    </div>

    <button
      type="button"
      class="cute-trash-character"
      :aria-label="contextLabel + ' 삭제 휴지통'"
      @mouseenter="handleHoverStart"
      @mouseleave="handleHoverEnd"
      @click="toggleTip"
    >
      <svg class="cute-trash-svg" viewBox="-16 -24 152 154" fill="none" aria-hidden="true">
        <defs>
          <linearGradient :id="uid + '-body'" x1="26" y1="54" x2="94" y2="112" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#ffffff"/>
            <stop offset="58%" stop-color="#f4f8ff"/>
            <stop offset="100%" stop-color="#dbe7fc"/>
          </linearGradient>
          <linearGradient :id="uid + '-blue'" x1="24" y1="44" x2="96" y2="120" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#8ec2ff"/>
            <stop offset="55%" stop-color="#699ef7"/>
            <stop offset="100%" stop-color="#4879df"/>
          </linearGradient>
          <linearGradient :id="uid + '-cuff'" x1="34" y1="104" x2="86" y2="120" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#7eb1fa"/>
            <stop offset="100%" stop-color="#4b7ce2"/>
          </linearGradient>
          <linearGradient :id="uid + '-cavity'" x1="60" y1="42" x2="60" y2="57" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#2c3a58"/>
            <stop offset="100%" stop-color="#536892"/>
          </linearGradient>
          <linearGradient :id="uid + '-gold'" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#fff07c"/>
            <stop offset="55%" stop-color="#ffd23f"/>
            <stop offset="100%" stop-color="#f5a51c"/>
          </linearGradient>
          <linearGradient :id="uid + '-lid'" x1="30" y1="14" x2="90" y2="56" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#ffffff"/>
            <stop offset="72%" stop-color="#f3f7ff"/>
            <stop offset="100%" stop-color="#dee9fc"/>
          </linearGradient>
          <linearGradient :id="uid + '-beret'" x1="34" y1="-10" x2="92" y2="24" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stop-color="#ffffff"/>
            <stop offset="68%" stop-color="#f6f9ff"/>
            <stop offset="100%" stop-color="#e3ecfb"/>
          </linearGradient>
        </defs>

        <!-- Soft Periwinkle Floor Shadow -->
        <ellipse class="trash-floor-shadow" cx="60" cy="121.5" rx="35" ry="5.5" fill="rgba(85, 130, 218, 0.14)"/>

        <!-- Left Rocket Wing Arm with Twin Yellow Stripes -->
        <g class="trash-wing-left">
          <path
            d="M32 72C17 79 8 94 5.5 106.5C5 109.8 8.8 111.5 13 109.5C19.5 106.5 27.5 101.5 34.5 96.5Z"
            :fill="`url(#${uid}-blue)`"
            stroke="#5682cc"
            stroke-width="1.65"
            stroke-linejoin="round"
          />
          <path d="M12.5 98.5C17 93 23 89.5 29 88" :stroke="`url(#${uid}-gold)`" stroke-width="3.6" stroke-linecap="round"/>
          <path d="M10.5 105.2C15.5 100.2 21.5 96.5 27.5 95" :stroke="`url(#${uid}-gold)`" stroke-width="3.4" stroke-linecap="round"/>
        </g>

        <!-- Right Rocket Wing Arm with Yellow Star Badge -->
        <g class="trash-wing-right">
          <path
            d="M88 72C103 79 112 94 114.5 106.5C115 109.8 111.2 111.5 107 109.5C100.5 106.5 92.5 101.5 85.5 96.5Z"
            :fill="`url(#${uid}-blue)`"
            stroke="#5682cc"
            stroke-width="1.65"
            stroke-linejoin="round"
          />
          <path
            class="trash-star-charm"
            d="M101.5 88.2L103.6 92.4L108.2 93.1L104.9 96.4L105.7 101L101.5 98.8L97.3 101L98.1 96.4L94.8 93.1L99.4 92.4Z"
            :fill="`url(#${uid}-gold)`"
            stroke="#de9116"
            stroke-width="1.15"
            stroke-linejoin="round"
          />
        </g>

        <!-- Ribbed Bottom Blue Cuff -->
        <path
          d="M34 105.5C34 108.5 45.6 111 60 111C74.4 111 86 108.5 86 105.5L84.8 114.8C84.8 118.4 73.7 121.2 60 121.2C46.3 121.2 35.2 118.4 35.2 114.8Z"
          :fill="`url(#${uid}-cuff)`"
          stroke="#537ec8"
          stroke-width="1.65"
          stroke-linejoin="round"
        />
        <g stroke="rgba(41, 76, 152, 0.34)" stroke-width="1.25" stroke-linecap="round">
          <line x1="41" y1="110" x2="41.4" y2="117.6"/>
          <line x1="47.5" y1="111.2" x2="47.7" y2="119.2"/>
          <line x1="53.8" y1="111.8" x2="53.9" y2="120"/>
          <line x1="60" y1="112" x2="60" y2="120.3"/>
          <line x1="66.2" y1="111.8" x2="66.1" y2="120"/>
          <line x1="72.5" y1="111.2" x2="72.3" y2="119.2"/>
          <line x1="79" y1="110" x2="78.6" y2="117.6"/>
        </g>

        <!-- Main Space Hoodie Torso Body -->
        <path
          d="M27.5 58C27.5 58 39 63 60 63C81 63 92.5 58 92.5 58L86.4 106C86.4 109.6 74.6 112.5 60 112.5C45.4 112.5 33.6 109.6 33.6 106Z"
          :fill="`url(#${uid}-body)`"
          stroke="#6b91ce"
          stroke-width="1.65"
          stroke-linejoin="round"
        />
        <!-- Side Blue Shoulder Trim Curves -->
        <path d="M29 63C34.5 65.5 36.5 72.5 34.5 81.5L31.5 79.5Z" :fill="`url(#${uid}-blue)`" opacity="0.88"/>
        <path d="M91 63C85.5 65.5 83.5 72.5 85.5 81.5L88.5 79.5Z" :fill="`url(#${uid}-blue)`" opacity="0.88"/>

        <!-- Front Periwinkle Kangaroo Pocket with Yellow Saturn Badge -->
        <path
          d="M44 82.5C50 84.8 70 84.8 76 82.5C78.5 88 80.5 92.5 81.2 104C76 106.5 68 107.8 60 107.8C52 107.8 44 106.5 38.8 104C39.5 92.5 41.5 88 44 82.5Z"
          :fill="`url(#${uid}-blue)`"
          stroke="#5581cb"
          stroke-width="1.5"
          stroke-linejoin="round"
        />
        <!-- Pocket Seam & Saturn Emblem -->
        <path d="M41.5 89.5C39.5 94 39.2 98.5 39.6 102" stroke="#456fb8" stroke-width="1.35" stroke-linecap="round"/>
        <path d="M78.5 89.5C80.5 94 80.8 98.5 80.4 102" stroke="#456fb8" stroke-width="1.35" stroke-linecap="round"/>
        <g transform="translate(60, 96)">
          <ellipse cx="0" cy="0" rx="10.2" ry="3.2" transform="rotate(-22)" fill="none" stroke="#ffe77a" stroke-width="2.1"/>
          <circle cx="0" cy="0" r="5.3" :fill="`url(#${uid}-gold)`" stroke="#de9116" stroke-width="1"/>
          <path d="M-9.2 2.4C-4.5 3.6 3.5 1.8 9.2 -2.4" fill="none" stroke="#fff3a8" stroke-width="1.8" stroke-linecap="round"/>
        </g>

        <!-- Blue Rim Collar & Open Concave Interior (Revealed when Lid Lifts!) -->
        <ellipse cx="60" cy="50" rx="34.5" ry="9" :fill="`url(#${uid}-blue)`" stroke="#5682cc" stroke-width="1.6"/>
        <ellipse cx="60" cy="50.5" rx="29.5" ry="6.8" :fill="`url(#${uid}-cavity)`"/>

        <!-- Thick Fluffy White Hoodie Neck Collar Framing Front of Cup -->
        <path
          d="M23 51.5C21.5 57.5 34.5 64 60 64C85.5 64 98.5 57.5 97 51.5C95.5 47.5 91.5 47.5 89.5 49.5C84 54.5 72.5 56.8 60 56.8C47.5 56.8 36 54.5 30.5 49.5C28.5 47.5 24.5 47.5 23 51.5Z"
          :fill="`url(#${uid}-body)`"
          stroke="#6b91ce"
          stroke-width="1.65"
          stroke-linejoin="round"
        />
        <!-- Center Blue Inner V-Neck Peek -->
        <path
          d="M50.5 63.2C54.5 64.2 65.5 64.2 69.5 63.2L60 70.5Z"
          :fill="`url(#${uid}-blue)`"
          stroke="#5682cc"
          stroke-width="1.35"
          stroke-linejoin="round"
        />

        <!-- Hoodie Drawstrings & Chubby Yellow Star Charms -->
        <g class="trash-drawstrings">
          <circle cx="48.5" cy="63" r="2.5" fill="#5e8ee2" stroke="#ffffff" stroke-width="1"/>
          <circle cx="71.5" cy="63" r="2.5" fill="#5e8ee2" stroke="#ffffff" stroke-width="1"/>
          <path d="M48.5 64V76" stroke="#ffffff" stroke-width="3.2" stroke-linecap="round"/>
          <path d="M48.5 64V76" stroke="#85a7de" stroke-width="1" stroke-linecap="round" opacity="0.55"/>
          <path d="M71.5 64V76" stroke="#ffffff" stroke-width="3.2" stroke-linecap="round"/>
          <path d="M71.5 64V76" stroke="#85a7de" stroke-width="1" stroke-linecap="round" opacity="0.55"/>
          <!-- Left Yellow Star Charm -->
          <path
            class="trash-star-charm"
            d="M48.5 72.5L50.4 76.4L54.7 77L51.6 80L52.3 84.3L48.5 82.3L44.7 84.3L45.4 80L42.3 77L46.6 76.4Z"
            :fill="`url(#${uid}-gold)`"
            stroke="#de9116"
            stroke-width="1.15"
            stroke-linejoin="round"
          />
          <!-- Right Yellow Star Charm -->
          <path
            class="trash-star-charm"
            d="M71.5 72.5L73.4 76.4L77.7 77L74.6 80L75.3 84.3L71.5 82.3L67.7 84.3L68.4 80L65.3 77L69.6 76.4Z"
            :fill="`url(#${uid}-gold)`"
            stroke="#de9116"
            stroke-width="1.15"
            stroke-linejoin="round"
          />
        </g>

        <!-- Lifted Dome Lid + Cute Face + Blue Headband + Cloud Beret + Saturn Pin -->
        <g class="trash-lid-group">
          <!-- Shaded Concave Lid Underside Crescent (Visible When Lifted!) -->
          <ellipse
            class="trash-lid-underside"
            cx="60"
            cy="50.5"
            rx="34.5"
            ry="8.8"
            fill="#5f749c"
            stroke="#4c6087"
            stroke-width="1.5"
          />

          <!-- Smooth Rounded White Dome Face Cap -->
          <path
            d="M24.5 50C24.5 31 40.5 21 60 21C79.5 21 95.5 31 95.5 50C95.5 53.6 79.6 56.4 60 56.4C40.4 56.4 24.5 53.6 24.5 50Z"
            :fill="`url(#${uid}-lid)`"
            stroke="#6b91ce"
            stroke-width="1.65"
            stroke-linejoin="round"
          />

          <!-- Cute Kawaii Face Expression on the Dome Lid -->
          <g class="trash-face">
            <!-- Rosy Coral Cheeks -->
            <ellipse cx="36" cy="44" rx="5.2" ry="2.6" fill="#f7b3aa" opacity="0.82"/>
            <ellipse cx="84" cy="44" rx="5.2" ry="2.6" fill="#f7b3aa" opacity="0.82"/>

            <!-- Left Glossy Dark-Navy Eye -->
            <g class="trash-eyes">
              <ellipse cx="46.2" cy="38.2" rx="4.2" ry="5.1" fill="#2d3958"/>
              <ellipse cx="46.2" cy="40.2" rx="2.7" ry="1.8" fill="#6b5c8a" opacity="0.72"/>
              <circle cx="44.7" cy="36" r="1.75" fill="#ffffff"/>
              <circle cx="47.8" cy="40.8" r="0.8" fill="#ffffff"/>
            </g>

            <!-- Right Eye: Glossy Oval when Closed, Cheerful Wink '<' when Open! -->
            <g v-if="isMouthOpen" class="trash-eye-wink">
              <path
                d="M78.5 33.8L70.2 38.4L78.5 43"
                stroke="#2d3958"
                stroke-width="2.65"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            </g>
            <g v-else class="trash-eyes">
              <ellipse cx="73.8" cy="38.2" rx="4.2" ry="5.1" fill="#2d3958"/>
              <ellipse cx="73.8" cy="40.2" rx="2.7" ry="1.8" fill="#6b5c8a" opacity="0.72"/>
              <circle cx="72.3" cy="36" r="1.75" fill="#ffffff"/>
              <circle cx="75.4" cy="40.8" r="0.8" fill="#ffffff"/>
            </g>

            <!-- Happy Open Smile with Coral Tongue -->
            <path
              d="M54.2 40.5C57.5 41.2 62.5 41.2 65.8 40.5C65.8 46.2 63.2 49.2 60 49.2C56.8 49.2 54.2 46.2 54.2 40.5Z"
              fill="#b84a4e"
              stroke="#4d5776"
              stroke-width="1.3"
              stroke-linejoin="round"
            />
            <path
              d="M55.8 46.4C57.6 44.6 62.4 44.6 64.2 46.4C63 48.3 61.5 49 60 49C58.5 49 57 48.3 55.8 46.4Z"
              fill="#ff8f8c"
            />
          </g>

          <!-- Tilted Fluffy White Cloud Beret + Blue Headband + Blue/Yellow Saturn Pin -->
          <g transform="rotate(11 60 22)">
            <!-- Puffy 3-Lobe White Cloud Beret -->
            <path
              d="M32 23C26.5 18.5 29.5 10.5 37 10.2C40 4 49 1.5 57.5 4.2C64 -1 76.5 0.5 81 8.5C89.5 9.2 92.5 18 87.5 23C78 27 42 27 32 23Z"
              :fill="`url(#${uid}-beret)`"
              stroke="#789cd6"
              stroke-width="1.6"
              stroke-linejoin="round"
            />
            <path d="M41 9.5C47 5.5 57 4.8 66 6.2" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" opacity="0.85"/>

            <!-- Curved Blue Headband Strap -->
            <path
              d="M27.5 25.5C38 19.5 81 19.5 91.5 25.5L89.2 30.2C79 25 40 25 29.8 30.2Z"
              :fill="`url(#${uid}-blue)`"
              stroke="#5682cc"
              stroke-width="1.55"
              stroke-linejoin="round"
            />

            <!-- Cute Blue Saturn Pin with Yellow Gold Ring on Headband -->
            <g transform="translate(80, 17.5)">
              <ellipse cx="0" cy="0" rx="10.2" ry="3.2" transform="rotate(-12)" fill="none" stroke="#ffd84d" stroke-width="2.3"/>
              <circle cx="0" cy="0" r="5" :fill="`url(#${uid}-blue)`" stroke="#4773be" stroke-width="1.15"/>
              <circle cx="-1.5" cy="-1.6" r="1.4" fill="#d9ecff" opacity="0.8"/>
              <path d="M-9.5 2C-4 3.4 4.2 1.8 9.5 -2" fill="none" stroke="#ffe87c" stroke-width="2" stroke-linecap="round"/>
            </g>
          </g>
        </g>

        <!-- Whimsical Yellow Speed Lines & 4-Point Sparkles -->
        <g class="trash-sparkles">
          <!-- Upper-Left 3 Speed Dashes -->
          <g class="trash-speed-lines">
            <path d="M2 16L13 21" :stroke="`url(#${uid}-gold)`" stroke-width="3.6" stroke-linecap="round"/>
            <path d="M-2 26L9 29" :stroke="`url(#${uid}-gold)`" stroke-width="3.4" stroke-linecap="round"/>
            <path d="M10 6L19 14" :stroke="`url(#${uid}-gold)`" stroke-width="3.2" stroke-linecap="round"/>
          </g>

          <!-- 4-Point Gold Star Sparkles -->
          <g class="trash-star-sparkles">
            <path
              d="M11 54L12.5 58.2L16.5 59.5L12.5 60.8L11 65L9.5 60.8L5.5 59.5L9.5 58.2Z"
              :fill="`url(#${uid}-gold)`"
              stroke="#de9116"
              stroke-width="0.9"
              stroke-linejoin="round"
            />
            <path
              d="M113 42L115 47.2L120 49L115 50.8L113 56L111 50.8L106 49L111 47.2Z"
              :fill="`url(#${uid}-gold)`"
              stroke="#de9116"
              stroke-width="0.95"
              stroke-linejoin="round"
            />
            <path
              d="M123 61L124.2 64.2L127.4 65.4L124.2 66.6L123 69.8L121.8 66.6L118.6 65.4L121.8 64.2Z"
              :fill="`url(#${uid}-gold)`"
              stroke="#de9116"
              stroke-width="0.8"
              stroke-linejoin="round"
            />
          </g>
        </g>
      </svg>
    </button>
  </aside>
</template>

<style scoped>
.cute-trash-dock {
  position: fixed;
  right: clamp(42px, 6.2vw, 94px);
  top: 52%;
  bottom: auto;
  transform: translateY(-50%);
  z-index: 35;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  pointer-events: auto;
}

/* Main-page 2D 8-bit Pixel-Art Speech Bubble (anchored above without shifting character) */
.cute-trash-bubble {
  --px: 3px;
  position: absolute;
  right: 2px;
  bottom: calc(100% + 8px);
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: max-content;
  max-width: 168px;
  padding: 4px 11px;
  border-radius: 0;
  background: transparent;
  border-style: solid;
  border-width: calc(var(--px) * 3);
  border-image-source: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='9' height='9' shape-rendering='crispEdges'%3E%3Crect x='2' y='1' width='5' height='7' fill='%23ffffff'/%3E%3Crect x='1' y='2' width='7' height='5' fill='%23ffffff'/%3E%3Crect x='2' y='0' width='5' height='1' fill='%23121a2b'/%3E%3Crect x='2' y='8' width='5' height='1' fill='%23121a2b'/%3E%3Crect x='0' y='2' width='1' height='5' fill='%23121a2b'/%3E%3Crect x='8' y='2' width='1' height='5' fill='%23121a2b'/%3E%3Crect x='1' y='1' width='1' height='1' fill='%23121a2b'/%3E%3Crect x='7' y='1' width='1' height='1' fill='%23121a2b'/%3E%3Crect x='1' y='7' width='1' height='1' fill='%23121a2b'/%3E%3Crect x='7' y='7' width='1' height='1' fill='%23121a2b'/%3E%3C/svg%3E");
  border-image-slice: 3 fill;
  border-image-repeat: stretch;
  box-shadow: none;
  color: #121a2b;
  font-size: 13px;
  font-weight: 900;
  letter-spacing: -0.02em;
  line-height: 1.3;
  text-align: center;
  word-break: keep-all;
  white-space: normal;
  image-rendering: pixelated;
  filter:
    drop-shadow(0 4px 0 rgba(250, 204, 60, 0.65))
    drop-shadow(0 5px 2px rgba(245, 192, 42, 0.24));
  animation: trash-bubble-pop 220ms steps(4, end);
}

.cute-trash-bubble-tail {
  position: absolute;
  right: 68px;
  top: calc(100% + var(--px) * 2);
  width: calc(var(--px) * 8);
  height: calc(var(--px) * 5);
  display: block;
  pointer-events: none;
  image-rendering: pixelated;
}

#app .site-main .cute-trash-undo,
#app .cute-trash-undo {
  padding: 2px 9px !important;
  min-height: 22px !important;
  border-radius: 999px !important;
  border: 0 !important;
  background: #3b82f6 !important;
  color: #ffffff !important;
  font-size: 11.5px !important;
  font-weight: 800;
  cursor: pointer;
}

#app .site-main .cute-trash-character,
#app .cute-trash-character {
  display: grid;
  place-items: center;
  width: 162px;
  height: 170px;
  padding: 4px !important;
  border-radius: 30px !important;
  border: 2px dashed transparent !important;
  background: transparent !important;
  box-shadow: none !important;
  cursor: pointer;
  transition: transform 240ms cubic-bezier(0.22, 1, 0.36, 1), border-color 200ms ease, background 200ms ease;
}

.cute-trash-character:hover {
  transform: translateY(-4px) scale(1.04);
}

.cute-trash-dock.has-dragging .cute-trash-character {
  border-color: rgba(59, 130, 246, 0.36) !important;
  background: rgba(235, 245, 255, 0.55) !important;
}

.cute-trash-dock.is-excited .cute-trash-character {
  transform: scale(1.1) translateY(-6px);
  border-color: rgba(59, 130, 246, 0.58) !important;
  background: rgba(227, 241, 255, 0.78) !important;
}

.cute-trash-dock.is-happy .cute-trash-character {
  animation: trash-gulp 480ms cubic-bezier(0.22, 1, 0.36, 1);
}

.cute-trash-svg {
  width: 152px;
  height: 160px;
  overflow: visible;
}

.trash-lid-group {
  transform-box: view-box;
  transform-origin: 60px 52px;
  transform: translateY(3px) rotate(0deg);
  transition: transform 340ms cubic-bezier(0.34, 1.56, 0.64, 1);
}

.trash-lid-underside {
  opacity: 0;
  transition: opacity 220ms ease;
}

.cute-trash-dock.is-open .trash-lid-group {
  transform: translateY(-16px) translateX(2px) rotate(-5deg);
}

.cute-trash-dock.is-open .trash-lid-underside {
  opacity: 1;
}

.cute-trash-dock.is-excited .trash-lid-group {
  transform: translateY(-20px) translateX(3px) rotate(-7deg);
}

.cute-trash-dock.is-happy .trash-lid-group {
  transform: translateY(4px) rotate(0deg);
}

.trash-eyes {
  transform-box: fill-box;
  transform-origin: center;
  animation: trash-blink 5.2s ease-in-out infinite;
}

.trash-wing-left {
  transform-box: fill-box;
  transform-origin: 92% 24%;
  animation: trash-wing-flap-left 1.65s ease-in-out infinite;
  transition: transform 240ms ease;
}

.trash-wing-right {
  transform-box: fill-box;
  transform-origin: 8% 24%;
  animation: trash-wing-flap-right 1.65s ease-in-out infinite;
  transition: transform 240ms ease;
}

.cute-trash-dock:is(.is-hovered, .is-open) .trash-wing-left {
  animation-duration: 1.05s;
}

.cute-trash-dock:is(.is-hovered, .is-open) .trash-wing-right {
  animation-duration: 1.05s;
}

.trash-speed-lines {
  transform-box: fill-box;
  transform-origin: bottom right;
  filter: drop-shadow(0 0 4px rgba(255, 206, 42, 0.72));
  animation: trash-lines-pop 1.25s ease-in-out infinite;
  transition: transform 240ms ease, filter 240ms ease;
}

.trash-star-sparkles,
.trash-star-charm {
  filter: none;
  animation: none;
  transition: filter 240ms ease;
}

.cute-trash-dock:is(.is-hovered, .is-open) .trash-speed-lines {
  filter: drop-shadow(0 0 6px rgba(255, 206, 42, 0.96));
  animation-duration: 0.95s;
}

.cute-trash-dock:is(.is-hovered, .is-open) .trash-star-sparkles {
  filter: drop-shadow(0 0 5px rgba(255, 212, 54, 0.85));
}

.trash-sparkles {
  transform-box: fill-box;
  transform-origin: center;
  transition: transform 280ms ease, opacity 280ms ease;
}

@keyframes trash-blink {
  0%, 92%, 100% { transform: scaleY(1); }
  96% { transform: scaleY(0.12); }
}

@keyframes trash-wing-idle-left {
  0%, 100% { transform: rotate(0deg); }
  50% { transform: rotate(2.6deg); }
}

@keyframes trash-wing-idle-right {
  0%, 100% { transform: rotate(0deg); }
  50% { transform: rotate(-2.6deg); }
}

@keyframes trash-wing-flap-left {
  0%, 100% { transform: rotate(0deg); }
  45% { transform: rotate(9deg) translateY(-1px); }
  75% { transform: rotate(-2.5deg); }
}

@keyframes trash-wing-flap-right {
  0%, 100% { transform: rotate(0deg); }
  45% { transform: rotate(-9deg) translateY(-1px); }
  75% { transform: rotate(2.5deg); }
}

@keyframes trash-lines-pop {
  0%, 100% { transform: translate(0, 0) scale(1); opacity: 0.9; }
  50% { transform: translate(-2px, -2px) scale(1.16); opacity: 1; }
}

@keyframes trash-stars-twinkle {
  0%, 100% { transform: scale(1) rotate(0deg); }
  50% { transform: scale(1.16) rotate(6deg); }
}

@keyframes trash-cord-bob {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-1.5px); }
}

@keyframes trash-gulp {
  0% { transform: scale(1.1, 0.9); }
  45% { transform: scale(0.95, 1.07); }
  100% { transform: scale(1); }
}

@keyframes trash-bubble-pop {
  from { opacity: 0; transform: translateY(6px) scale(0.94); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@media (max-width: 900px) {
  .cute-trash-dock {
    top: auto;
    right: 16px;
    bottom: 18px;
    transform: none;
  }
  .cute-trash-bubble {
    right: 0;
    bottom: calc(100% + 6px);
  }
}

@media (max-width: 720px) {
  .cute-trash-dock {
    top: auto;
    right: 16px;
    bottom: 18px;
    transform: none;
  }
  #app .site-main .cute-trash-character,
  #app .cute-trash-character {
    width: 96px;
    height: 104px;
  }
  .cute-trash-svg {
    width: 90px;
    height: 96px;
  }
  .cute-trash-bubble {
    font-size: 12px;
    padding: 4px 10px;
  }
  .cute-trash-bubble-tail {
    right: 34px;
  }
}
</style>
