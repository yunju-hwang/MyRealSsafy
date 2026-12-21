<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import OsIcon from '@/os/OsIcon.vue'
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
watch([() => route.query.planId, () => route.query.suggestionId, page], async ([planId, suggestionId, currentPage], _, onCleanup) => {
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
        if (typeof suggestionId === 'string' && /^[1-9]\d*$/.test(suggestionId)) await openSuggestion(suggestionId)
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
  <section class="os-app server-trips" aria-label="서버에 저장한 여행 일정">
    <div class="os-toolbar">
      <RouterLink
        class="os-btn os-btn--sm"
        :to="route.query.planId ? '/trips?server=1' : '/trips'"
      >
        <OsIcon name="back" :size="13" />
        {{ route.query.planId ? '서버 일정 목록' : '내 여행' }}
      </RouterLink>
      <RouterLink
        v-if="!route.query.planId"
        class="os-btn os-btn--sm os-btn--ghost"
        :to="{ path: '/trips', query: { view: 'folders' } }"
      >
        이 브라우저의 여행 폴더
      </RouterLink>
      <span class="os-badge os-badge--blue">서버 저장소</span>
      <span v-if="plan" class="os-meta os-mono">#{{ route.query.planId }}</span>
      <div class="os-toolbar__spacer" />
      <RouterLink class="os-btn os-btn--sm" to="/planner">
        <OsIcon name="plus" :size="13" />
        새 일정 만들기
      </RouterLink>
    </div>

    <div class="os-content server-trips__body">
      <div v-if="loading" class="os-empty" role="status">
        <OsIcon name="documents" :size="40" />
        <p>저장한 여행을 불러오는 중이에요.</p>
      </div>

      <p v-else-if="error" class="os-alert" role="alert">{{ error }}</p>

      <div v-else-if="!auth.member" class="os-empty os-panel">
        <OsIcon name="lock" :size="36" />
        <p>서버에 저장한 여행 일정을 보려면 로그인이 필요해요.</p>
        <RouterLink class="os-btn os-btn--primary" :to="{ path: '/login', query: { next: route.fullPath } }">
          로그인하고 일정 보기
        </RouterLink>
      </div>

      <article v-else-if="plan" class="server-trips__doc">
        <header class="os-panel server-trips__doc-head">
          <div>
            <span class="os-kicker">SERVER PLAN</span>
            <h1 class="os-title">{{ plan.title }}</h1>
            <p class="os-meta os-mono">{{ plan.startDate }} ~ {{ plan.endDate }} · {{ plan.travelerCount }}명</p>
          </div>
          <span class="os-badge os-badge--green">{{ plan.days?.length ?? 0 }}일 일정</span>
        </header>

        <PlanManagement :key="plan.planId" :plan="plan" @updated="plan = $event" />
        <TripExpenses v-if="plan.isOwner" :key="plan.planId" :plan="plan" />

        <div class="server-trips__days">
          <fieldset v-for="(day, idx) in plan.days" :key="day.dayId" class="os-group">
            <legend>DAY {{ String(idx + 1).padStart(2, '0') }} · <span class="os-mono">{{ day.travelDate }}</span></legend>
            <ol v-if="day.items?.length" class="server-trips__stops">
              <li v-for="(item, itemIdx) in day.items" :key="item.itemId" class="server-trips__stop">
                <span class="server-trips__order os-mono">{{ itemIdx + 1 }}</span>
                <span class="server-trips__stop-name">{{ item.attractionName }}</span>
                <RouterLink
                  v-if="item.status !== 'VISITED'"
                  class="os-btn os-btn--sm server-trips__visit-link"
                  :to="{ path: '/records', query: { attractionId: item.attractionId, planItemId: item.itemId, tab: 'visits' }, hash: '#visit-check' }"
                >
                  방문 인증
                </RouterLink>
              </li>
            </ol>
            <p v-else class="os-meta">등록된 장소가 없어요.</p>
          </fieldset>
        </div>

        <section class="os-panel server-trips__suggestions" aria-label="날씨 일정 변경 제안">
          <div class="server-trips__suggestions-head">
            <span class="os-kicker">WEATHER SUGGESTIONS</span>
            <button type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions()">
              AI 날씨 변경 제안 보기
            </button>
          </div>
          <p v-if="suggestionBusy" class="os-meta" role="status">제안을 불러오거나 처리하고 있어요.</p>
          <p v-if="suggestionError" class="os-alert" role="alert">{{ suggestionError }}</p>
          <p v-if="suggestionNotice" class="os-alert os-alert--info" role="status">{{ suggestionNotice }}</p>
          <template v-if="suggestions">
            <p v-if="!suggestions.content.length" class="os-meta">승인 대기 중인 제안이 없어요.</p>
            <div v-else class="server-trips__suggestion-list">
              <button
                v-for="item in suggestions.content"
                :key="item.suggestionId"
                type="button"
                class="os-btn os-btn--sm"
                :disabled="suggestionBusy"
                @click="openSuggestion(item.suggestionId)"
              >
                {{ item.reason || '변경 비교 보기' }}
              </button>
            </div>
            <div v-if="suggestions.page || suggestions.hasNext" class="server-trips__pager">
              <button v-if="suggestions.page" type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page - 1)">이전</button>
              <button v-if="suggestions.hasNext" type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy" @click="loadSuggestions(suggestions.page + 1)">다음</button>
            </div>
          </template>
          <div v-if="suggestion" class="os-well server-trips__suggestion-detail">
            <p v-for="change in suggestion.changes" :key="change.itemId">
              {{ change.travelDate }} · {{ change.before?.name }} → {{ change.after?.name }}
            </p>
            <p v-for="forecast in suggestion.weatherEvidence" :key="forecast.attractionId" class="os-meta">
              방문 시간대 강수확률 {{ forecast.precipitationProbability }}%
            </p>
            <p v-if="!suggestion.applicable" class="os-alert">만료됐거나 일정이 변경돼 적용할 수 없어요.</p>
            <div class="server-trips__suggestion-actions">
              <button type="button" class="os-btn os-btn--sm os-btn--lime" :disabled="suggestionBusy || !suggestion.applicable" @click="decideSuggestion(true)">변경 승인</button>
              <button type="button" class="os-btn os-btn--sm" :disabled="suggestionBusy || suggestion.status !== 'PENDING'" @click="decideSuggestion(false)">제안 거절</button>
            </div>
          </div>
        </section>
      </article>

      <div v-else-if="plans" class="server-trips__list-wrap">
        <div class="server-trips__list-head">
          <h1 class="os-heading">서버에 저장한 여행</h1>
          <span class="os-meta os-mono">PAGE {{ page + 1 }}</span>
        </div>

        <PlanManagement />

        <div v-if="!plans.content.length" class="os-empty os-panel">
          <OsIcon name="folder" :size="40" />
          <p>저장한 여행이 없어요.</p>
        </div>

        <div v-else class="os-well">
          <table class="os-table">
            <thead>
              <tr>
                <th>일정 문서</th>
                <th>여행 기간</th>
                <th>열기</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in plans.content" :key="item.planId">
                <td>
                  <RouterLink class="server-trips__link" :to="{ path: '/trips', query: { planId: item.planId } }">
                    <OsIcon name="documents" :size="18" />
                    <span>{{ item.title }}</span>
                  </RouterLink>
                </td>
                <td class="os-mono os-meta">{{ item.startDate }} ~ {{ item.endDate }}</td>
                <td>
                  <RouterLink class="os-btn os-btn--sm" :to="{ path: '/trips', query: { planId: item.planId } }">
                    열기
                  </RouterLink>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div v-if="page || plans.hasNext" class="server-trips__pager">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">이전</button>
          <span class="os-meta os-mono">{{ page + 1 }}페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!plans.hasNext" @click="page++">다음</button>
        </div>
      </div>
    </div>

    <footer class="os-statusbar">
      <span>서버 여행 저장소</span>
      <span v-if="plans">목록 {{ plans.content.length }}개</span>
      <span v-else-if="plan">일차 {{ plan.days?.length ?? 0 }}일</span>
    </footer>
  </section>
</template>

<style scoped>
.server-trips__body {
  display: flex;
  flex-direction: column;
  gap: var(--os-s4);
}

.server-trips__doc {
  display: grid;
  gap: var(--os-s4);
}

.server-trips__doc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s3);
  padding: var(--os-s4);
  flex-wrap: wrap;
}

.server-trips__days {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: var(--os-s3);
}

.server-trips__stops {
  list-style: none;
  display: grid;
  gap: 6px;
}

.server-trips__stop {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-sky-25);
  font-size: var(--os-text-sm);
}

.server-trips__order {
  display: inline-grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border-radius: var(--os-radius-xs);
  background: var(--os-sky-200);
  color: var(--os-blue-700);
  font-size: var(--os-text-xs);
  font-weight: 700;
  flex: none;
}

.server-trips__list-wrap {
  display: grid;
  gap: var(--os-s3);
}

.server-trips__list-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--os-s2);
}

.server-trips__link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: var(--os-ink);
}

.server-trips__link:hover {
  color: var(--os-blue-600);
}

.server-trips__pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--os-s3);
}

.server-trips__stop-name {
  flex: 1;
  min-width: 0;
}

.server-trips__visit-link {
  flex: none;
}

.server-trips__suggestions {
  display: grid;
  gap: var(--os-s3);
  padding: var(--os-s4);
}

.server-trips__suggestions-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.server-trips__suggestion-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.server-trips__suggestion-detail {
  display: grid;
  gap: 6px;
  padding: var(--os-s3);
  font-size: var(--os-text-sm);
}

.server-trips__suggestion-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}
</style>
