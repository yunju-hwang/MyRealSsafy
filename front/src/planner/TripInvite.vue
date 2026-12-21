<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
import { courseSnapshot } from './courseSharing'

const props = defineProps({ course: Object })
const router = useRouter()
const menu = ref(null)
const windowHost = window.location.hostname
const friendId = ref('')
const notice = ref('')

const link = computed(() => {
  const target = props.course
    ? { path: '/trips', hash: '#course=' + encodeURIComponent(JSON.stringify(courseSnapshot(props.course))) }
    : { path: '/planner' }
  return new URL(router?.resolve(target).href ?? target.path + (target.hash ?? ''), window.location.href).href
})

function close() {
  if (menu.value) menu.value.open = false
}

function handleOutside(event) {
  if (menu.value?.open && !menu.value.contains(event.target)) close()
}

onMounted(() => document.addEventListener('pointerdown', handleOutside))
onBeforeUnmount(() => document.removeEventListener('pointerdown', handleOutside))

async function share() {
  notice.value = ''
  try {
    if (navigator.share) await navigator.share({ title: '같이 여행 계획하기', url: link.value })
    else {
      await navigator.clipboard.writeText(link.value)
      notice.value = '초대 링크를 복사했어요. 친구에게 바로 보낼 수 있어요.'
    }
  } catch (error) {
    if (error.name !== 'AbortError') notice.value = '아래 링크를 직접 복사해 주세요.'
  }
}
</script>

<template>
  <details ref="menu" class="trip-invite" @keydown.esc="close">
    <summary class="os-btn os-btn--sm trip-invite__trigger">
      <OsIcon name="share" :size="13" />
      친구 초대
    </summary>
    <div class="os-subwindow trip-invite__popover">
      <div class="os-subwindow__bar">
        <span>친구 초대 링크</span>
        <button type="button" class="trip-invite__close" aria-label="친구 초대 닫기" @click="close">
          <OsIcon name="close" :size="12" />
        </button>
      </div>
      <div class="os-subwindow__body trip-invite__body">
        <p class="os-meta">링크를 받은 친구는 이 여행 코스 사본을 가져와 내 일정에서 함께 편집할 수 있어요.</p>
        <p v-if="['127.0.0.1', 'localhost'].includes(windowHost)" class="os-alert os-alert--info">
          로컬 주소는 이 PC에서만 열립니다. 배포 주소에서 공유해 주세요.
        </p>
        <label class="os-field">
          공유 링크
          <input class="os-input os-mono" :value="link" readonly @focus="$event.target.select()">
        </label>
        <button type="button" class="os-btn os-btn--primary os-btn--block" @click="share">
          초대 링크 복사·공유
        </button>
        <label class="os-field">
          친구 아이디로 초대
          <input v-model.trim="friendId" class="os-input" placeholder="친구 아이디 입력" maxlength="50">
        </label>
        <button
          type="button"
          class="os-btn os-btn--block"
          :disabled="!friendId"
          @click="notice = '아이디 초대는 서버 연결 후 보낼 수 있어요.'"
        >
          아이디 초대 확인
        </button>
        <p v-if="notice" class="os-alert os-alert--ok" role="status">{{ notice }}</p>
      </div>
    </div>
  </details>
</template>

<style scoped>
.trip-invite {
  position: relative;
  display: inline-block;
}

.trip-invite__trigger {
  list-style: none;
  cursor: pointer;
}

.trip-invite__trigger::-webkit-details-marker {
  display: none;
}

.trip-invite[open] > .trip-invite__trigger {
  background: var(--os-sky-200);
  border-color: var(--os-blue-500);
}

.trip-invite__popover {
  position: absolute;
  right: 0;
  top: calc(100% + 6px);
  z-index: 50;
  width: min(320px, calc(100vw - 32px));
}

.trip-invite__close {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.45);
  border-radius: var(--os-radius-xs);
  background: rgba(255, 255, 255, 0.16);
  color: var(--os-white);
}

.trip-invite__close:hover {
  background: rgba(255, 255, 255, 0.3);
}

.trip-invite__body {
  display: grid;
  gap: 10px;
}
</style>
