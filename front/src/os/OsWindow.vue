<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import OsIcon from './OsIcon.vue'

const props = defineProps({
  app: { type: Object, required: true },
  maximized: { type: Boolean, default: false },
  statusText: { type: String, default: '' },
})

const emit = defineEmits(['minimize', 'toggle-maximize', 'close'])

const route = useRoute()
const router = useRouter()
const bodyRef = ref(null)

const address = computed(() => {
  const path = route.path === '/' ? '' : route.path
  return `tripbit://${props.app.id}${path}`
})

const sizeClass = computed(() => {
  if (props.maximized) return 'os-window--max'
  return `os-window--${props.app.size || 'full'}`
})

watch(() => route.path, () => {
  if (bodyRef.value) bodyRef.value.scrollTop = 0
})

function goBack() { router.back() }
function goDesktop() { router.push('/') }

defineExpose({
  scrollTop() {
    if (bodyRef.value) bodyRef.value.scrollTop = 0
  },
})
</script>

<template>
  <section
    class="os-window"
    :class="sizeClass"
    role="region"
    :aria-label="app.title"
  >
    <!-- Y2K Glossy Cobalt-Aqua Title Bar with Jewel Controls -->
    <header class="os-window__titlebar" @dblclick="emit('toggle-maximize')">
      <div class="os-window__brand">
        <OsIcon :name="app.icon" :size="18"/>
        <span class="os-window__title">{{ app.title }}</span>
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
          v-if="app.size !== 'compact'"
          type="button"
          class="os-winbtn os-winbtn--max"
          :title="maximized ? '이전 크기로' : '최대화'"
          :aria-label="maximized ? '이전 크기로' : '창 최대화'"
          @click="emit('toggle-maximize')"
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
        <button type="button" class="os-addrbtn" title="바탕화면으로" aria-label="바탕화면으로" @click="goDesktop">
          <OsIcon name="up" :size="13"/>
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
      <span>{{ statusText || app.hint || 'TRIPBIT OS 준비됨' }}</span>
      <span class="os-window__status-right os-mono">TRIPBIT OS · COSMIC AQUA</span>
    </footer>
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

/* Glossy Aqua Titlebar */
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

.os-window__brand {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.os-window__title {
  font-size: 13px;
  font-weight: 700;
  letter-spacing: -0.01em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.os-window__controls {
  display: flex;
  align-items: center;
  gap: 5px;
  flex: none;
}

.os-winbtn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, .75);
  border-radius: 5px;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .65), 0 1px 2px rgba(17, 34, 71, .24);
  transition: filter var(--os-fast), transform var(--os-fast);
}
.os-winbtn--min {
  background: linear-gradient(180deg, #f9ffba 0%, #dcf74a 100%);
  color: var(--os-ink);
}
.os-winbtn--max {
  background: linear-gradient(180deg, #c2f4ff 0%, #52c6f7 100%);
  color: var(--os-ink);
}
.os-winbtn--close {
  background: linear-gradient(180deg, #ffa4b6 0%, #f05576 100%);
  color: var(--os-white);
}
.os-winbtn:hover { filter: brightness(1.08); }
.os-winbtn:active { transform: translateY(1px); }

/* Frosted Aqua Address bar */
.os-window__addrbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  flex: none;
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
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 7px;
  height: 25px;
  padding: 0 10px;
  border: 1px solid var(--os-line-strong);
  border-radius: 999px;
  background: var(--os-white);
  box-shadow: var(--os-bevel-in);
  color: var(--os-ink-2);
  font-size: 12px;
  overflow: hidden;
}
.os-window__address > span {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.os-window__addr-sparkle { color: var(--os-blue-400); flex: none; }

/* Body */
.os-window__body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: auto;
  background: var(--os-paper);
}

.os-window__status { flex: none; justify-content: space-between; }
.os-window__status-right::before { display: none !important; }

@keyframes os-win-in {
  from { opacity: 0; transform: translateY(8px) scale(.99); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@media (max-width: 720px) {
  .os-window--full,
  .os-window--medium {
    width: 100%;
    height: 100%;
    border-radius: 6px;
  }
}
</style>
