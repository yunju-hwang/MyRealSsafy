<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from './stores/auth'

const router = useRouter()
const auth = useAuth()
const page = ref(0)
const refresh = ref(0)
const inbox = ref(null)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const actionError = ref('')

watch([page, refresh, () => auth.member?.memberId], async ([index, _, memberId], previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  inbox.value = null
  error.value = ''
  loading.value = memberId != null
  if (!loading.value) return
  try {
    const result = await auth.request(`/notifications?page=${index}&size=20`)
    if (active) inbox.value = result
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
  <section class="panel stack">
    <h1>알림</h1>
    <RouterLink v-if="!auth.member" :to="{ path: '/login', query: { next: '/notifications' } }">로그인하고 알림 보기</RouterLink>
    <p v-else-if="loading" role="status">알림을 불러오는 중이에요.</p>
    <p v-else-if="error" role="alert">{{ error }} <button type="button" @click="refresh++">다시 시도</button></p>
    <template v-else-if="inbox">
      <div class="actions">
        <p>읽지 않은 알림 {{ inbox.unreadCount }}개</p>
        <button type="button" class="secondary" :disabled="busy || !inbox.unreadCount" @click="change()">모두 읽음</button>
      </div>
      <p v-if="!inbox.content.length">아직 받은 알림이 없어요.</p>
      <article v-for="item in inbox.content" :key="item.notificationId" class="panel stack">
        <h2>{{ item.title }}</h2>
        <p v-if="item.content">{{ item.content }}</p>
        <p>{{ new Date(item.createdAt).toLocaleString('ko-KR') }} · {{ item.read ? '읽음' : '읽지 않음' }}</p>
        <div class="actions">
          <button v-if="item.targetType" type="button" class="secondary" :disabled="busy" @click="change(item, true)">관련 내용 보기</button>
          <button v-if="!item.read" type="button" class="secondary" :disabled="busy" @click="change(item)">읽음 처리</button>
        </div>
      </article>
      <nav v-if="inbox.totalPages > 1" class="actions" aria-label="알림 페이지">
        <button type="button" class="secondary" :disabled="!page" @click="page--">이전</button>
        <button type="button" class="secondary" :disabled="!inbox.hasNext" @click="page++">다음</button>
      </nav>
    </template>
    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
  </section>
</template>
