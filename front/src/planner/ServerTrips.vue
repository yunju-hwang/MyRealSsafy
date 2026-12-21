<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAuth } from '../stores/auth'
import TripExpenses from './TripExpenses.vue'
import PlanManagement from './PlanManagement.vue'

const route = useRoute()
const auth = useAuth()
const plan = ref(null)
const plans = ref(null)
const loading = ref(false)
const error = ref('')
const page = ref(0)
const suggestions = ref(null)
const suggestion = ref(null)
const suggestionBusy = ref(false)
const suggestionNotice = ref('')
const suggestionError = ref('')
let suggestionScope = 0

watch(() => [route.query.planId, auth.member?.memberId], () => {
  suggestionScope++
  suggestions.value = null
  suggestion.value = null
  suggestionNotice.value = ''
  suggestionError.value = ''
  suggestionBusy.value = false
}, { flush: 'sync' })

async function withSuggestion(action) {
  if (suggestionBusy.value || !plan.value) return
  const scope = suggestionScope
  const active = () => scope === suggestionScope
  suggestionBusy.value = true
  suggestionError.value = ''
  suggestionNotice.value = ''
  try {
    await action(active)
  } catch (failure) {
    if (active()) suggestionError.value = failure.message
  } finally {
    if (active()) suggestionBusy.value = false
  }
}

function loadSuggestions(page = 0) {
  return withSuggestion(async active => {
    const result = await auth.request(`/ai/plan-suggestions?planId=${plan.value.planId}&status=PENDING&suggestionType=WEATHER_CHANGE&page=${page}`)
    if (!active()) return
    suggestions.value = result
    suggestion.value = null
  })
}

function openSuggestion(id) {
  return withSuggestion(async active => {
    const result = await auth.request(`/ai/plan-suggestions/${id}`)
    if (active()) suggestion.value = result
  })
}

function decideSuggestion(approve) {
  if (suggestion.value?.status !== 'PENDING' || (approve && !suggestion.value.applicable)) return
  return withSuggestion(async active => {
    const id = suggestion.value.suggestionId
    const planId = plan.value.planId
    await auth.request(`/ai/plan-suggestions/${id}/${approve ? 'approve' : 'reject'}`, {
      method: 'POST', ...(approve ? { body: { expectedVersion: suggestion.value.baseVersion } } : {}),
    })
    if (!active()) return
    suggestion.value = null
    if (suggestions.value) {
      suggestions.value = { ...suggestions.value, content: suggestions.value.content.filter(item => item.suggestionId !== id) }
    }
    suggestionNotice.value = approve ? '변경을 승인했어요.' : '변경 제안을 거절했어요.'
    if (approve) {
      const updated = await auth.request(`/plans/${planId}`)
      if (active()) plan.value = updated
    }
  })
}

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
      if (active) {
        plan.value = result
        const id = route.query.suggestionId
        if (typeof id === 'string' && /^[1-9]\d*$/.test(id)) await openSuggestion(id)
      }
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
    <div class="actions">
      <RouterLink :to="route.query.planId ? '/trips?server=1' : '/desktop'">← {{ route.query.planId ? '서버 일정 목록' : 'My desktop' }}</RouterLink>
      <RouterLink v-if="!route.query.planId" :to="{ path: '/trips', query: { view: 'folders' } }">이 브라우저의 여행 폴더</RouterLink>
    </div>
    <p v-if="loading" role="status">저장한 여행을 불러오는 중이에요.</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <RouterLink v-else-if="!auth.member" :to="{ path: '/login', query: { next: route.fullPath } }">로그인하고 일정 보기</RouterLink>
    <template v-else-if="plan">
      <h1>{{ plan.title }}</h1>
      <p>{{ plan.startDate }} ~ {{ plan.endDate }} · {{ plan.travelerCount }}명</p>
      <PlanManagement :key="plan.planId" :plan="plan" @updated="plan = $event"/>
      <TripExpenses v-if="plan.isOwner" :key="plan.planId" :plan="plan"/>
      <section v-for="day in plan.days" :key="day.dayId">
        <h2>{{ day.travelDate }}</h2>
        <ol><li v-for="item in day.items" :key="item.itemId">
          {{ item.attractionName }}
          <RouterLink v-if="item.status !== 'VISITED'" :to="{ path: '/records', query: { attractionId: item.attractionId, planItemId: item.itemId, tab: 'visits' }, hash: '#visit-check' }">방문 인증</RouterLink>
        </li></ol>
      </section>
      <section class="stack" aria-label="날씨 일정 변경 제안">
        <button type="button" :disabled="suggestionBusy" @click="loadSuggestions()">AI 날씨 변경 제안 보기</button>
        <p v-if="suggestionBusy" role="status">제안을 불러오거나 처리하고 있어요.</p>
        <p v-if="suggestionError" role="alert">{{ suggestionError }}</p>
        <p v-if="suggestionNotice" role="status">{{ suggestionNotice }}</p>
        <template v-if="suggestions">
          <p v-if="!suggestions.content.length">승인 대기 중인 제안이 없어요.</p>
          <button v-for="item in suggestions.content" :key="item.suggestionId" type="button"
            :disabled="suggestionBusy" @click="openSuggestion(item.suggestionId)">{{ item.reason || '변경 비교 보기' }}</button>
          <div class="actions">
            <button v-if="suggestions.page" type="button" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page - 1)">이전</button>
            <button v-if="suggestions.hasNext" type="button" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page + 1)">다음</button>
          </div>
        </template>
        <div v-if="suggestion" class="panel stack">
          <p v-for="change in suggestion.changes" :key="change.itemId">
            {{ change.travelDate }} · {{ change.before?.name }} → {{ change.after?.name }}
          </p>
          <p v-for="forecast in suggestion.weatherEvidence" :key="forecast.attractionId">
            방문 시간대 강수확률 {{ forecast.precipitationProbability }}%
          </p>
          <p v-if="!suggestion.applicable">만료됐거나 일정이 변경돼 적용할 수 없어요.</p>
          <div class="actions">
            <button type="button" :disabled="suggestionBusy || !suggestion.applicable" @click="decideSuggestion(true)">변경 승인</button>
            <button type="button" :disabled="suggestionBusy || suggestion.status !== 'PENDING'" @click="decideSuggestion(false)">제안 거절</button>
          </div>
        </div>
      </section>
    </template>
    <template v-else-if="plans">
      <h1>서버에 저장한 여행</h1>
      <PlanManagement/>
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
