<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAuth } from '../stores/auth'

const route = useRoute()
const auth = useAuth()
const plan = ref(null)
const plans = ref(null)
const loading = ref(false)
const error = ref('')
const page = ref(0)

watch(() => route.query.planId, () => { page.value = 0 }, { flush: 'sync' })
watch([() => route.query.planId, page], async ([planId, currentPage], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  plan.value = null
  plans.value = null
  error.value = ''
  loading.value = true
  try {
    if (!auth.member) await auth.restore()
    if (!active || !auth.member) return
    if (planId == null) {
      const result = await auth.request('/plans?page=' + currentPage)
      if (active) plans.value = result
    } else {
      if (typeof planId !== 'string' || !/^[1-9]\d*$/.test(planId)) throw new Error('일정 번호가 올바르지 않아요.')
      const result = await auth.request('/plans/' + planId)
      if (active) plan.value = result
    }
  } catch (cause) {
    if (active) error.value = cause.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <section class="panel stack" aria-label="서버에 저장한 여행 일정">
    <RouterLink :to="route.query.planId ? '/trips?server=1' : '/trips'">← {{ route.query.planId ? '서버 일정 목록' : '내 여행' }}</RouterLink>
    <p v-if="loading" role="status">저장한 여행을 불러오는 중이에요.</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <RouterLink v-else-if="!auth.member" :to="{ path: '/login', query: { next: route.fullPath } }">로그인하고 일정 보기</RouterLink>
    <template v-else-if="plan">
      <h1>{{ plan.title }}</h1>
      <p>{{ plan.startDate }} ~ {{ plan.endDate }} · {{ plan.travelerCount }}명</p>
      <section v-for="day in plan.days" :key="day.dayId">
        <h2>{{ day.travelDate }}</h2>
        <ol><li v-for="item in day.items" :key="item.itemId">{{ item.attractionName }}</li></ol>
      </section>
    </template>
    <template v-else-if="plans">
      <h1>서버에 저장한 여행</h1>
      <p v-if="!plans.content.length">저장한 여행이 없어요.</p>
      <ul v-else>
        <li v-for="item in plans.content" :key="item.planId">
          <RouterLink :to="{ path: '/trips', query: { planId: item.planId } }">{{ item.title }}</RouterLink>
          <p>{{ item.startDate }} ~ {{ item.endDate }}</p>
        </li>
      </ul>
      <div v-if="page || plans.hasNext" class="actions">
        <button type="button" :disabled="!page" @click="page--">이전</button>
        <button type="button" :disabled="!plans.hasNext" @click="page++">다음</button>
      </div>
    </template>
  </section>
</template>
