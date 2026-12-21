<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './stores/auth'
import { useNotifications } from './stores/notifications'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'

const router = useRouter()
const auth = useAuth()
const notifications = useNotifications()
const page = ref(0)
const refresh = ref(0)
const inbox = ref(null)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const actionError = ref('')
const targetLabels = {
  POST: '커뮤니티',
  REWARD_HISTORY: '리워드',
  AI_PLAN_SUGGESTION: 'AI 일정 제안',
}

watch([page, refresh, () => auth.member?.memberId], async ([index, _, memberId], previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  inbox.value = null
  error.value = ''
  loading.value = memberId != null
  if (!loading.value) return
  try {
    const result = await auth.request(`/notifications?page=${index}&size=20`)
    if (active) {
      inbox.value = result
      notifications.setCount(result?.unreadCount ?? 0)
    }
  } catch (failure) {
    if (active) error.value = failure.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

async function change(item, open = false) {
  if (busy.value || !auth.member) return
  const memberId = auth.member.memberId
  busy.value = true
  actionError.value = ''
  try {
    if (!item || !item.read) {
      const suffix = item ? `/${item.notificationId}/read` : '/read-all'
      await auth.request('/notifications' + suffix, { method: 'PATCH' })
      if (auth.member?.memberId !== memberId) return
      refresh.value++
    }
    if (!open) return
    if (item.targetType === 'POST' && item.targetId) {
      await router.push({ path: '/community', query: { post: item.targetId } })
    } else if (item.targetType === 'REWARD_HISTORY') {
      await router.push({ path: '/records', query: { tab: 'rewards' } })
    } else if (item.targetType === 'AI_PLAN_SUGGESTION' && item.targetId) {
      const suggestion = await auth.request('/ai/plan-suggestions/' + item.targetId)
      if (auth.member?.memberId === memberId && suggestion.planId) {
        await router.push({ path: '/trips', query: { planId: suggestion.planId, suggestionId: item.targetId } })
      }
    }
  } catch (failure) {
    if (auth.member?.memberId === memberId) actionError.value = failure.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="os-app nt-app">
    <div class="os-toolbar nt-toolbar">
      <div class="nt-toolbar__head">
        <OsIcon name="bell" :size="16"/>
        <h1 class="nt-title">알림</h1>
        <span v-if="inbox" class="os-badge" :class="inbox.unreadCount ? 'os-badge--lime' : 'os-badge--blue'">
          읽지 않은 알림 {{ inbox.unreadCount }}개
        </span>
      </div>

      <span class="os-toolbar__spacer"/>

      <template v-if="auth.member">
        <button
          type="button"
          class="os-btn os-btn--sm"
          :disabled="loading || busy"
          @click="refresh++"
        >
          <OsIcon name="refresh" :size="13"/>
          <span>새로고침</span>
        </button>
        <button
          v-if="inbox"
          type="button"
          class="os-btn os-btn--sm os-btn--primary"
          :disabled="busy || !inbox.unreadCount"
          @click="change()"
        >
          <OsIcon name="check" :size="13"/>
          <span>모두 읽음</span>
        </button>
      </template>
    </div>

    <section class="os-content nt-content" aria-label="알림함">
      <p v-if="actionError" class="os-alert error" role="alert">
        <OsIcon name="info" :size="15"/>
        <span>{{ actionError }}</span>
      </p>

      <div v-if="!auth.member" class="os-well os-empty nt-guest">
        <OsPixelSprites kind="ghost" :size="44"/>
        <p>커뮤니티 댓글, 리워드, AI 일정 제안 알림을 확인하려면 로그인해 주세요.</p>
        <RouterLink class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: '/notifications' } }">
          <OsIcon name="user" :size="14"/>
          <span>로그인하고 알림 보기</span>
        </RouterLink>
      </div>

      <div v-else-if="loading" class="os-well os-empty" role="status">
        <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
        <p>알림을 불러오는 중이에요.</p>
      </div>

      <div v-else-if="error" class="os-alert" role="alert">
        <OsIcon name="info" :size="15"/>
        <span class="nt-error-text">{{ error }}</span>
        <button type="button" class="os-btn os-btn--sm" @click="refresh++">다시 시도</button>
      </div>

      <template v-else-if="inbox">
        <div v-if="!inbox.content.length" class="os-well os-empty">
          <OsPixelSprites kind="ghost" :size="44"/>
          <p>아직 받은 알림이 없어요.</p>
        </div>

        <div v-else class="os-well nt-list">
          <article
            v-for="item in inbox.content"
            :key="item.notificationId"
            class="nt-item"
            :class="{ 'is-unread': !item.read }"
          >
            <div class="nt-item__main">
              <div class="nt-item__meta">
                <span v-if="targetLabels[item.targetType]" class="os-badge os-badge--blue">
                  {{ targetLabels[item.targetType] }}
                </span>
                <span class="os-badge" :class="item.read ? '' : 'os-badge--lime'">
                  {{ item.read ? '읽음' : '읽지 않음' }}
                </span>
                <span class="os-meta os-mono">
                  {{ new Date(item.createdAt).toLocaleString('ko-KR') }} · {{ item.read ? '읽음' : '읽지 않음' }}
                </span>
              </div>
              <h2 class="nt-item__title">{{ item.title }}</h2>
              <p v-if="item.content" class="nt-item__body">{{ item.content }}</p>
            </div>

            <div class="nt-item__actions">
              <button
                v-if="item.targetType"
                type="button"
                class="os-btn os-btn--sm os-btn--lime"
                :disabled="busy"
                @click="change(item, true)"
              >
                <OsIcon name="forward" :size="13"/>
                <span>관련 내용 보기</span>
              </button>
              <button
                v-if="!item.read"
                type="button"
                class="os-btn os-btn--sm"
                :disabled="busy"
                @click="change(item)"
              >
                <OsIcon name="check" :size="13"/>
                <span>읽음 처리</span>
              </button>
            </div>
          </article>
        </div>

        <nav v-if="inbox.totalPages > 1" class="nt-pagination" aria-label="알림 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
            <OsIcon name="back" :size="12"/>
            <span>이전</span>
          </button>
          <span class="os-badge os-mono">{{ page + 1 }} / {{ inbox.totalPages }}</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!inbox.hasNext" @click="page++">
            <span>다음</span>
            <OsIcon name="forward" :size="12"/>
          </button>
        </nav>
      </template>
    </section>

    <footer class="os-statusbar">
      <span>{{ auth.member ? `${auth.member.nickname}님의 알림함` : '로그온 필요' }}</span>
      <span v-if="inbox" class="os-mono">{{ inbox.content.length }}건 표시</span>
      <span v-if="inbox" class="os-mono">읽지 않음 {{ inbox.unreadCount }}건</span>
    </footer>
  </div>
</template>

<style scoped>
.nt-toolbar__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.nt-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.nt-content {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.nt-error-text {
  flex: 1;
}

.nt-guest {
  padding: 44px 20px;
}

.nt-list {
  overflow: hidden;
}

.nt-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 13px 16px;
  border-bottom: 1px solid var(--os-line-soft);
  transition: background var(--os-fast);
}

.nt-item:last-child {
  border-bottom: 0;
}

.nt-item:hover {
  background: var(--os-sky-25);
}

.nt-item.is-unread {
  background: linear-gradient(90deg, rgba(233, 255, 110, .28) 0%, rgba(231, 243, 255, .45) 45%, rgba(255, 255, 255, .95) 100%);
  box-shadow: inset 3px 0 0 var(--os-blue-500);
}

.nt-item__main {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 4px;
}

.nt-item__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.nt-item__title {
  font-size: var(--os-text-md);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.nt-item__body {
  color: var(--os-ink-2);
  font-size: var(--os-text-sm);
  overflow-wrap: anywhere;
}

.nt-item__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  flex: none;
}

.nt-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

@media (max-width: 600px) {
  .nt-content {
    padding: 12px;
  }

  .nt-item {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
    padding: 12px;
  }

  .nt-item__actions {
    justify-content: flex-end;
  }
}
</style>
