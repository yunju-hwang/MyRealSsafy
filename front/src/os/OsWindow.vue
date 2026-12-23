<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import OsIcon from './OsIcon.vue'
import OsPixelSprites from './OsPixelSprites.vue'

const props = defineProps({
  app: { type: Object, required: true },
  maximized: { type: Boolean, default: false },
  statusText: { type: String, default: '' },
})

const emit = defineEmits(['minimize', 'toggle-maximize', 'close'])

const route = useRoute()
const router = useRouter()
const windowEl = ref(null)
const bodyRef = ref(null)

/* Interactive drag & resize state for non-maximized program windows */
const dragX = ref(0)
const dragY = ref(0)
const dragging = ref(false)
const resizing = ref(false)
const customWidth = ref(null)
const customHeight = ref(null)

let startClientX = 0
let startClientY = 0
let originX = 0
let originY = 0
let resizeMode = ''
let originWidth = 0
let originHeight = 0

const address = computed(() => {
  const path = route.path === '/' ? '' : route.path
  return `tripbit://${props.app.id}${path}`
})

const sizeClass = computed(() => {
  if (props.maximized) return 'os-window--max'
  return `os-window--${props.app.size || 'full'}`
})

const windowStyle = computed(() => {
  if (props.maximized) return undefined
  const style = {}
  if (dragX.value !== 0 || dragY.value !== 0) {
    style.transform = `translate3d(${dragX.value}px, ${dragY.value}px, 0)`
  }
  if (customWidth.value != null) {
    style.width = `${customWidth.value}px`
    style.maxWidth = '100%'
  }
  if (customHeight.value != null) {
    style.height = `${customHeight.value}px`
    style.maxHeight = '100%'
  }
  return Object.keys(style).length ? style : undefined
})

function clampSize(width, height) {
  const stage = windowEl.value?.parentElement
  const maxW = Math.max(420, (stage?.clientWidth || window.innerWidth) - 8)
  const maxH = Math.max(320, (stage?.clientHeight || window.innerHeight - 110) - 8)
  return {
    w: Math.round(Math.max(380, Math.min(maxW, width))),
    h: Math.round(Math.max(300, Math.min(maxH, height))),
  }
}

function stepWindowSize(direction) {
  if (props.maximized) {
    if (direction < 0) {
      emit('toggle-maximize')
      const stage = windowEl.value?.parentElement
      const baseW = (stage?.clientWidth || window.innerWidth) * 0.78
      const baseH = (stage?.clientHeight || window.innerHeight - 110) * 0.82
      const { w, h } = clampSize(baseW, baseH)
      customWidth.value = w
      customHeight.value = h
    }
    return
  }
  const rect = windowEl.value?.getBoundingClientRect()
  const curW = customWidth.value ?? rect?.width ?? 920
  const curH = customHeight.value ?? rect?.height ?? 620
  const stage = windowEl.value?.parentElement
  const maxW = (stage?.clientWidth || window.innerWidth) - 8
  const maxH = (stage?.clientHeight || window.innerHeight - 110) - 8

  if (direction > 0 && curW >= maxW - 40 && curH >= maxH - 40) {
    handleToggleMaximize()
    return
  }
  const { w, h } = clampSize(curW + direction * 150, curH + direction * 95)
  customWidth.value = w
  customHeight.value = h
}

function onResizeMove(event) {
  if (!resizing.value) return
  const dx = event.clientX - startClientX
  const dy = event.clientY - startClientY
  const nextW = resizeMode.includes('e') ? originWidth + dx : originWidth
  const nextH = resizeMode.includes('s') ? originHeight + dy : originHeight
  const { w, h } = clampSize(nextW, nextH)
  if (resizeMode.includes('e')) customWidth.value = w
  if (resizeMode.includes('s')) customHeight.value = h
}

function stopResize() {
  resizing.value = false
  resizeMode = ''
  window.removeEventListener('pointermove', onResizeMove)
  window.removeEventListener('pointerup', stopResize)
}

function startResize(mode, event) {
  if (props.maximized) return
  const rect = windowEl.value?.getBoundingClientRect()
  if (!rect) return
  event.preventDefault()
  resizing.value = true
  resizeMode = mode
  startClientX = event.clientX
  startClientY = event.clientY
  originWidth = rect.width
  originHeight = rect.height
  window.addEventListener('pointermove', onResizeMove)
  window.addEventListener('pointerup', stopResize)
}

function onDragMove(event) {
  if (!dragging.value) return
  const nextX = originX + (event.clientX - startClientX)
  const nextY = originY + (event.clientY - startClientY)
  const stage = windowEl.value?.parentElement
  const stageW = stage?.clientWidth || window.innerWidth
  const stageH = stage?.clientHeight || (window.innerHeight - 102)
  const winW = windowEl.value?.offsetWidth || stageW
  const winH = windowEl.value?.offsetHeight || stageH
  const extraX = Math.max(0, (stageW - winW) / 2)
  const overflowX = Math.max(240, winW - 140)
  const maxX = Math.round(extraX + overflowX)
  const minY = -Math.max(80, Math.round((stageH - winH) / 2))
  const maxY = Math.max(180, Math.round(stageH - 64))
  dragX.value = Math.max(-maxX, Math.min(maxX, nextX))
  dragY.value = Math.max(minY, Math.min(maxY, nextY))
}

function stopDrag() {
  dragging.value = false
  window.removeEventListener('pointermove', onDragMove)
  window.removeEventListener('pointerup', stopDrag)
}

function startDrag(event) {
  if (props.maximized) return
  if (event.target.closest('button')) return
  dragging.value = true
  startClientX = event.clientX
  startClientY = event.clientY
  originX = dragX.value
  originY = dragY.value
  window.addEventListener('pointermove', onDragMove)
  window.addEventListener('pointerup', stopDrag)
}

function handleToggleMaximize() {
  dragX.value = 0
  dragY.value = 0
  customWidth.value = null
  customHeight.value = null
  emit('toggle-maximize')
}

watch(() => route.path, () => {
  dragX.value = 0
  dragY.value = 0
  if (bodyRef.value) bodyRef.value.scrollTop = 0
})

onBeforeUnmount(() => {
  stopDrag()
  stopResize()
})

function goBack() { router.back() }
function goDesktop() { router.push('/desktop') }

defineExpose({
  scrollTop() {
    if (bodyRef.value) bodyRef.value.scrollTop = 0
  },
})
</script>

<template>
  <section
    ref="windowEl"
    class="os-window"
    :class="[sizeClass, { 'is-dragging': dragging, 'is-resizing': resizing }]"
    :style="windowStyle"
    role="region"
    :aria-label="app.title"
  >
    <!-- Draggable Y2K Glossy Cobalt-Aqua Title Bar with Jewel Controls -->
    <header
      class="os-window__titlebar"
      :class="{ 'is-draggable': !maximized }"
      @pointerdown="startDrag"
      @dblclick="handleToggleMaximize"
    >
      <div class="os-window__brand">
        <OsIcon :name="app.icon" :size="18"/>
        <span class="os-window__title">{{ app.title }}</span>
        <OsPixelSprites kind="starburst" :size="16" class="os-window__star"/>
      </div>

      <div class="os-window__controls" role="group" aria-label="창 제어">
        <button
          type="button"
          class="os-winbtn os-winbtn--min"
          title="최소화"
          aria-label="창 최소화"
          @click="emit('minimize')"
        >
          <OsIcon name="minimize" :size="11"/>
        </button>
        <button
          type="button"
          class="os-winbtn os-winbtn--max"
          :title="maximized ? '이전 크기로' : '최대화'"
          :aria-label="maximized ? '이전 크기로' : '창 최대화'"
          @click="handleToggleMaximize"
        >
          <OsIcon :name="maximized ? 'restore' : 'maximize'" :size="11"/>
        </button>
        <button
          type="button"
          class="os-winbtn os-winbtn--close"
          title="닫기"
          aria-label="창 닫기"
          @click="emit('close')"
        >
          <OsIcon name="close" :size="11"/>
        </button>
      </div>
    </header>

    <!-- Frosted Aqua Address Strip -->
    <div v-if="app.size !== 'compact'" class="os-window__addrbar">
      <div class="os-window__navbtns">
        <button type="button" class="os-addrbtn" title="뒤로" aria-label="뒤로" @click="goBack">
          <OsIcon name="back" :size="13"/>
        </button>
        <button type="button" class="os-addrbtn" title="내 여행 공간(My desktop)으로" aria-label="내 여행 공간으로" @click="goDesktop">
          <OsIcon name="home" :size="13"/>
        </button>
      </div>
      <div class="os-window__address" :title="address">
        <OsIcon :name="app.icon" :size="14"/>
        <span class="os-mono">{{ address }}</span>
        <OsIcon name="sparkle" :size="12" class="os-window__addr-sparkle"/>
      </div>
    </div>

    <!-- Scrollable window content -->
    <div ref="bodyRef" class="os-window__body">
      <slot/>
    </div>

    <!-- Bottom status bar -->
    <footer v-if="app.size !== 'compact'" class="os-statusbar os-window__status">
      <span>{{ statusText || app.hint || '' }}</span>
      <span class="os-window__status-right os-mono">TRIPBIT OS 2.0</span>
    </footer>

    <!-- Interactive Drag Resize Handles (Right, Bottom, Bottom-Right Corner) -->
    <template v-if="!maximized">
      <div class="os-resize os-resize--e" aria-hidden="true" @pointerdown="startResize('e', $event)"/>
      <div class="os-resize os-resize--s" aria-hidden="true" @pointerdown="startResize('s', $event)"/>
      <div
        class="os-resize os-resize--se"
        title="드래그해 창 크기 조절"
        aria-hidden="true"
        @pointerdown="startResize('se', $event)"
      />
    </template>
  </section>
</template>

<style scoped>
.os-window {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 0;
  border: 1.5px solid var(--os-line-strong);
  border-radius: var(--os-radius-win);
  background: var(--os-paper);
  backdrop-filter: blur(16px);
  box-shadow: var(--os-shadow);
  overflow: hidden;
  animation: os-win-in var(--os-mid) var(--os-ease);
}
.os-window.is-dragging,
.os-window.is-resizing {
  box-shadow: 0 26px 52px -14px rgba(17, 34, 71, .42);
  user-select: none;
}

.os-window--full {
  width: min(1240px, 100%);
  height: 100%;
  margin: 0 auto;
}
.os-window--medium {
  width: min(920px, 100%);
  height: min(680px, 100%);
  margin: auto;
}
.os-window--compact {
  width: min(460px, 100%);
  max-height: 100%;
  margin: auto;
}
.os-window--max {
  width: 100%;
  height: 100%;
  border-radius: 4px;
}

.os-window__titlebar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  height: var(--os-titlebar-h);
  padding: 0 8px 0 11px;
  flex: none;
  background: var(--os-titlebar-bg);
  color: var(--os-white);
  border-bottom: 1px solid var(--os-blue-700);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .58);
  text-shadow: 0 1px 2px rgba(17, 34, 71, .38);
  user-select: none;
}
.os-window__titlebar.is-draggable { cursor: grab; }
.os-window.is-dragging .os-window__titlebar { cursor: grabbing; }

.os-window__brand { display: flex; align-items: center; gap: 8px; min-width: 0; }
.os-window__title {
  font-size: 13px; font-weight: 700; letter-spacing: -0.01em;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.os-window__star { opacity: .92; flex: none; }

.os-window__controls { display: flex; align-items: center; gap: 5px; flex: none; }

.os-winbtn {
  display: inline-flex; align-items: center; justify-content: center;
  width: 22px; height: 22px; padding: 0;
  border: 1px solid rgba(255, 255, 255, .75); border-radius: 5px;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .65), 0 1px 2px rgba(17, 34, 71, .24);
  transition: filter var(--os-fast), transform var(--os-fast);
}
.os-winbtn--size { background: linear-gradient(180deg, #ffffff 0%, #dcebff 100%); color: var(--os-blue-700); }
.os-winbtn__glyph { font-size: 13px; font-weight: 800; line-height: 1; }
.os-winbtn--min { background: linear-gradient(180deg, #f9ffba 0%, #dcf74a 100%); color: var(--os-ink); }
.os-winbtn--max { background: linear-gradient(180deg, #c2f4ff 0%, #52c6f7 100%); color: var(--os-ink); }
.os-winbtn--close { background: linear-gradient(180deg, #ffa4b6 0%, #f05576 100%); color: var(--os-white); }
.os-winbtn:hover { filter: brightness(1.08); }
.os-winbtn:active { transform: translateY(1px); }

.os-resize {
  position: absolute;
  z-index: 20;
}
.os-resize--e {
  top: var(--os-titlebar-h);
  right: 0;
  bottom: 14px;
  width: 6px;
  cursor: ew-resize;
}
.os-resize--s {
  left: 8px;
  right: 14px;
  bottom: 0;
  height: 6px;
  cursor: ns-resize;
}
.os-resize--se {
  right: 0;
  bottom: 0;
  width: 16px;
  height: 16px;
  cursor: nwse-resize;
  background:
    linear-gradient(135deg, transparent 45%, var(--os-line-strong) 45%, var(--os-line-strong) 54%, transparent 54%),
    linear-gradient(135deg, transparent 66%, var(--os-line-strong) 66%, var(--os-line-strong) 75%, transparent 75%);
}

.os-window__addrbar {
  display: flex; align-items: center; gap: 8px; padding: 6px 10px; flex: none;
  background: linear-gradient(180deg, #f3f9ff 0%, #e1efff 100%);
  border-bottom: 1px solid var(--os-line);
}
.os-window__navbtns { display: flex; align-items: center; gap: 4px; }
.os-addrbtn {
  display: inline-flex; align-items: center; justify-content: center;
  width: 24px; height: 24px; padding: 0;
  border: 1px solid var(--os-line-strong); border-radius: 5px;
  background: var(--os-btn-gloss); box-shadow: var(--os-bevel);
  color: var(--os-blue-700);
}
.os-addrbtn:hover { border-color: var(--os-blue-500); background: var(--os-lime-soft); }
.os-window__address {
  flex: 1; min-width: 0; display: flex; align-items: center; gap: 7px;
  height: 25px; padding: 0 10px;
  border: 1px solid var(--os-line-strong); border-radius: 999px;
  background: var(--os-white); box-shadow: var(--os-bevel-in);
  color: var(--os-ink-2); font-size: 12px; overflow: hidden;
}
.os-window__address > span { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.os-window__addr-sparkle { color: var(--os-blue-400); flex: none; }

.os-window__body {
  flex: 1; min-height: 0; display: flex; flex-direction: column;
  overflow: auto; background: var(--os-paper);
}

.os-window__status { flex: none; justify-content: space-between; }
.os-window__status-right::before { display: none !important; }

@keyframes os-win-in {
  from { opacity: 0; transform: translateY(8px) scale(.99); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@media (max-width: 720px) {
  .os-window,
  .os-window--full,
  .os-window--medium,
  .os-window--compact {
    width: 100% !important;
    height: 100% !important;
    max-width: 100%;
    max-height: 100%;
    transform: none !important;
    border-radius: 6px;
  }
  .os-resize { display: none; }
}
</style>
