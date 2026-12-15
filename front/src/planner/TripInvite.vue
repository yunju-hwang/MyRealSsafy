<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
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
  <details ref="menu" class="trip-invite-menu" @keydown.esc="close">
    <summary class="trip-invite-trigger">
      <svg viewBox="0 0 20 20" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M8.5 11.5 11.5 8.5M7 9.5l-1.8 1.8a2.8 2.8 0 1 0 4 4L11 13.5m2-3 1.8-1.8a2.8 2.8 0 1 0-4-4L9 6.5"/>
      </svg>
      친구 초대
    </summary>
    <div class="trip-invite-popover stack">
      <div class="trip-invite-head">
        <strong>친구 초대 링크</strong>
        <button type="button" class="trip-invite-close" aria-label="친구 초대 닫기" @click="close">×</button>
      </div>
      <p>링크를 받은 친구는 이 여행 코스 사본을 가져와 내 일정에서 함께 편집할 수 있어요.</p>
      <p v-if="['127.0.0.1', 'localhost'].includes(windowHost)" class="trip-invite-note">로컬 주소는 이 PC에서만 열립니다. 배포 주소에서 공유해 주세요.</p>
      <label class="field">공유 링크<input :value="link" readonly @focus="$event.target.select()"></label>
      <button type="button" class="primary" @click="share">초대 링크 복사·공유</button>
      <label class="field">친구 아이디로 초대<input v-model.trim="friendId" placeholder="친구 아이디 입력" maxlength="50"></label>
      <button type="button" class="secondary" :disabled="!friendId" @click="notice = '아이디 초대는 서버 연결 후 보낼 수 있어요.'">아이디 초대 확인</button>
      <p v-if="notice" class="trip-invite-status" role="status">{{ notice }}</p>
    </div>
  </details>
</template>

<style scoped>
.trip-invite-menu {
  position: relative;
}
.trip-invite-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 40px;
  padding: 8px 14px;
  border-radius: 11px;
  border: 1px solid var(--tb-border);
  background: var(--tb-surface-soft);
  color: var(--tb-ink);
  font-size: 13.5px;
  font-weight: 700;
  white-space: nowrap;
  list-style: none;
  cursor: pointer;
  transition: background 160ms ease, border-color 160ms ease, color 160ms ease;
}
.trip-invite-trigger::-webkit-details-marker { display: none; }
.trip-invite-trigger:hover,
.trip-invite-menu[open] > .trip-invite-trigger {
  background: var(--tb-surface-soft);
  border-color: var(--tb-border);
  color: var(--tb-ink);
}
.trip-invite-popover {
  position: absolute;
  right: 0;
  top: calc(100% + 8px);
  z-index: 30;
  width: min(330px, calc(100vw - 40px));
  padding: 16px;
  border-radius: 18px;
  border: 1px solid var(--tb-border);
  background: var(--tb-surface-soft);
  backdrop-filter: blur(14px);
  box-shadow: var(--tb-shadow-sm);
  gap: 10px;
}
.trip-invite-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.trip-invite-head strong {
  font-size: 14.5px;
  font-weight: 800;
  color: var(--tb-ink);
}
.trip-invite-close {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--tb-ink);
  background: var(--tb-surface-soft);
  font-size: 18px;
  line-height: 1;
}
.trip-invite-close:hover { background: var(--tb-surface-soft); color: var(--tb-ink); }
.trip-invite-popover p {
  font-size: 12.5px;
  color: var(--tb-ink);
  line-height: 1.5;
}
.trip-invite-note {
  padding: 7px 10px;
  border-radius: 10px;
  background: var(--tb-surface-soft);
  border: 1px solid var(--tb-border);
  color: var(--tb-ink);
}
.trip-invite-popover > button { width: 100%; }
.trip-invite-status {
  padding: 8px 10px;
  border-radius: 10px;
  background: var(--tb-surface-soft);
  color: var(--tb-ink);
  font-weight: 700;
}
</style>
