<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useAuth } from '../stores/auth'
import OsIcon from '../os/OsIcon.vue'
import OsPixelSprites from '../os/OsPixelSprites.vue'

const props = defineProps({
  plan: { type: Object, required: true },
  autoLoad: { type: Boolean, default: false },
})
const auth = useAuth()
const overview = ref(null)
const draft = ref(null)
const busy = ref(false)
const error = ref('')
const notice = ref('')
const path = computed(() => `/plans/${props.plan.planId}/expenses`)
const items = computed(() =>
  (props.plan.days || []).flatMap(day => (day.items || []).map(item => ({ ...item, date: day.travelDate }))),
)
const expensesList = computed(() => (Array.isArray(overview.value?.expenses) ? overview.value.expenses : []))
const won = value => value == null ? '미설정' : new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 2 }).format(value) + '원'

function formatExpenseError(failure) {
  const baseMessage = failure?.message || '경비 정보를 불러오지 못했어요.'
  const status = failure?.status
  if (status === 401) return `[401] 로그인 세션이 만료되었거나 인증되지 않았어요. 다시 로그인해 주세요. (${baseMessage})`
  if (status === 403) return `[403] 본인이 저장한 서버 일정의 경비만 조회할 수 있어요. (${baseMessage})`
  if (status === 404) return `[404] 현재 연결된 서버에서 이 일정(#${props.plan.planId})을 찾을 수 없어요. (${baseMessage})`
  return status ? `[${status}] ${baseMessage}` : baseMessage
}

const budgetPercent = computed(() => {
  const budget = overview.value?.budget
  const actual = overview.value?.actualTotal ?? 0
  if (!budget || budget <= 0) return 0
  return Math.min(100, Math.max(0, Math.round((actual / budget) * 100)))
})

const overBudget = computed(() => {
  const budget = overview.value?.budget
  const actual = overview.value?.actualTotal ?? 0
  return budget != null && budget > 0 && actual > budget
})

let version = 0

watch(path, () => {
  version++
  overview.value = null
  draft.value = null
  notice.value = ''
  error.value = ''
  if (props.autoLoad) load()
})

onMounted(() => {
  if (props.autoLoad) load()
})

async function run(action) {
  if (busy.value) return
  const current = version
  const active = () => current === version
  busy.value = true
  error.value = ''
  notice.value = ''
  try { await action(active) }
  catch (failure) { if (active()) error.value = formatExpenseError(failure) }
  finally { busy.value = false }
}

function load() {
  return run(async active => {
    const response = await auth.request(path.value)
    if (active()) overview.value = response
  })
}

function edit(item = {}) {
  draft.value = { title: '', category: '', itemId: null, expenseDate: '', estimatedAmount: '', actualAmount: '', memo: '', ...item }
}

function save() {
  return run(async active => {
    const { expenseId, title, category, itemId, expenseDate, estimatedAmount, actualAmount, memo } = draft.value
    if (!title.trim() || !category.trim()) throw new Error('경비 이름과 분류를 입력해 주세요.')
    const endpoint = path.value
    await auth.request(expenseId ? `${endpoint}/${expenseId}` : endpoint, {
      method: expenseId ? 'PATCH' : 'POST',
      body: { title: title.trim(), category: category.trim(), itemId, expenseDate: expenseDate || null,
        estimatedAmount: estimatedAmount === '' ? null : estimatedAmount,
        actualAmount: actualAmount === '' ? null : actualAmount, memo: memo?.trim() || null },
    })
    if (!active()) return
    draft.value = null
    notice.value = '경비를 저장했어요.'
    const result = await auth.request(endpoint)
    if (active()) overview.value = result
  })
}

function remove(expenseId) {
  if (!window.confirm('이 경비를 삭제할까요?')) return
  return run(async active => {
    const endpoint = path.value
    await auth.request(`${endpoint}/${expenseId}`, { method: 'DELETE' })
    if (!active()) return
    if (draft.value?.expenseId === expenseId) draft.value = null
    notice.value = '경비를 삭제했어요.'
    const result = await auth.request(endpoint)
    if (active()) overview.value = result
  })
}
</script>

<template>
  <fieldset class="os-group exp-ledger" aria-label="여행 경비">
    <legend>BUDGET LEDGER · 여행 경비</legend>

    <div class="exp-head">
      <div class="exp-head__title">
        <OsIcon name="records" :size="18" />
        <h2 class="exp-title">여행 경비</h2>
        <span v-if="overview" class="os-badge os-badge--blue os-mono">
          {{ expensesList.length }}건
        </span>
      </div>
      <div class="exp-actions">
        <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="load">
          <OsIcon name="refresh" :size="13" />{{ overview ? '경비 새로고침' : '경비 불러오기' }}
        </button>
        <button v-if="overview && !draft" type="button" class="os-btn os-btn--sm os-btn--lime" :disabled="busy" @click="edit()">
          <OsIcon name="plus" :size="13" />경비 추가
        </button>
      </div>
    </div>

    <p v-if="busy" class="os-alert os-alert--info" role="status">경비를 처리하고 있어요.</p>
    <p v-if="error" class="os-alert error" role="alert">{{ error }}</p>
    <p v-if="notice" class="os-alert os-alert--ok" role="status">{{ notice }}</p>

    <template v-if="overview">
      <!-- KPI Strip -->
      <div class="os-well exp-kpis" role="region" aria-label="예산 요약">
        <div class="exp-kpi">
          <span class="exp-kpi__label">예산 </span>
          <strong class="exp-kpi__value os-mono">{{ won(overview.budget) }}</strong>
        </div>
        <div class="exp-kpi">
          <span class="exp-kpi__label">예상 </span>
          <strong class="exp-kpi__value os-mono">{{ won(overview.estimatedTotal) }}</strong>
        </div>
        <div class="exp-kpi">
          <span class="exp-kpi__label">지출 </span>
          <strong class="exp-kpi__value os-mono">{{ won(overview.actualTotal) }}</strong>
        </div>
        <div class="exp-kpi" :class="overBudget ? 'exp-kpi--over' : 'exp-kpi--remain'">
          <span class="exp-kpi__label">남은 예산 </span>
          <strong class="exp-kpi__value os-mono">{{ won(overview.remainingBudget) }}</strong>
        </div>
      </div>

      <!-- Budget Meter -->
      <div class="exp-meter">
        <div class="exp-meter__head">
          <span class="os-kicker">BUDGET USAGE</span>
          <div class="exp-meter__meta">
            <span class="os-badge" :class="overBudget ? 'os-badge--coral' : overview.budget ? 'os-badge--lime' : ''">
              {{ overBudget ? '예산 초과' : overview.budget ? `${budgetPercent}% 사용` : '예산 미설정' }}
            </span>
          </div>
        </div>
        <div class="os-progress" :aria-label="`예산 사용률 ${budgetPercent}%`">
          <span :style="{ width: budgetPercent + '%' }" :class="{ 'is-over': overBudget }" />
        </div>
      </div>

      <!-- Compact Add / Edit Form -->
      <form v-if="draft" class="os-panel exp-form" @submit.prevent="save">
        <div class="exp-form__head">
          <span class="os-kicker">{{ draft.expenseId ? 'EDIT ENTRY' : 'NEW ENTRY' }}</span>
          <strong class="exp-form__title">{{ draft.expenseId ? '경비 수정' : '경비 기록' }}</strong>
        </div>
        <div class="exp-form__grid">
          <label class="os-field">
            <span>경비 이름</span>
            <input v-model="draft.title" class="os-input" maxlength="100" required :readonly="busy">
          </label>
          <label class="os-field">
            <span>분류</span>
            <input v-model="draft.category" class="os-input" maxlength="30" placeholder="교통, 식비, 숙박 등" required :readonly="busy">
          </label>
          <label class="os-field">
            <span>예상 금액</span>
            <input v-model.number="draft.estimatedAmount" class="os-input os-mono" type="number" min="0" max="9999999999999.99" step="0.01" :readonly="busy">
          </label>
          <label class="os-field">
            <span>실제 지출</span>
            <input v-model.number="draft.actualAmount" class="os-input os-mono" type="number" min="0" max="9999999999999.99" step="0.01" :readonly="busy">
          </label>
          <label class="os-field">
            <span>지출일</span>
            <input v-model="draft.expenseDate" class="os-input os-mono" type="date" :readonly="busy">
          </label>
          <label class="os-field">
            <span>연결할 일정</span>
            <select v-model="draft.itemId" class="os-select" :disabled="busy">
              <option :value="null">연결 안 함</option>
              <option v-for="item in items" :key="item.itemId" :value="item.itemId">
                {{ item.date }} · {{ item.attractionName }}
              </option>
            </select>
          </label>
          <label class="os-field exp-form__full">
            <span>메모</span>
            <textarea v-model="draft.memo" class="os-textarea exp-memo" maxlength="500" :readonly="busy" />
          </label>
        </div>
        <div class="exp-actions">
          <button class="os-btn os-btn--primary os-btn--sm" :disabled="busy">저장</button>
          <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="draft = null">취소</button>
        </div>
      </form>

      <!-- Expense Ledger Table -->
      <div v-if="!expensesList.length" class="os-well os-empty exp-empty">
        <OsPixelSprites kind="ghost" :size="36" />
        <p>등록된 경비가 없어요.</p>
        <p class="os-meta">
          AI 일정의 항목별 예상 경비는 최신 백엔드에서 “내 여행에 담기”로 새로 저장한 일정부터 자동 등록돼요. 직접 경비를 기록하려면 위의 “경비 추가”를 눌러 주세요.
        </p>
      </div>

      <div v-else class="os-well exp-table-wrap">
        <table class="os-table exp-table">
          <thead>
            <tr>
              <th scope="col">항목</th>
              <th scope="col">분류</th>
              <th scope="col">지출일</th>
              <th scope="col">예상</th>
              <th scope="col">실제</th>
              <th scope="col">관리</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in expensesList" :key="item.expenseId">
              <td>
                <div class="exp-cell-title">
                  <strong>{{ item.title }}</strong>
                  <span v-if="item.memo" class="os-meta">{{ item.memo }}</span>
                </div>
              </td>
              <td>
                <span class="os-badge os-badge--blue">{{ item.category }}</span>
              </td>
              <td class="os-mono os-meta">{{ item.expenseDate || '—' }}</td>
              <td class="os-mono">{{ won(item.estimatedAmount) }}</td>
              <td class="os-mono exp-actual">{{ won(item.actualAmount) }}</td>
              <td>
                <div class="exp-row-actions">
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="edit(item)">수정</button>
                  <button type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="remove(item.expenseId)">삭제</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </fieldset>
</template>

<style scoped>
.exp-ledger {
  display: grid;
  gap: var(--os-s3);
}

.exp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.exp-head__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.exp-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.exp-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.exp-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  overflow: hidden;
}

.exp-kpi {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
  border-right: 1px solid var(--os-line-soft);
  background: var(--os-white);
}

.exp-kpi:last-child {
  border-right: 0;
}

.exp-kpi--remain {
  background: linear-gradient(180deg, rgba(245, 255, 184, .45), rgba(255, 255, 255, .92));
}

.exp-kpi--over {
  background: var(--os-coral-soft);
}

.exp-kpi__label {
  font-size: var(--os-text-xs);
  font-weight: 650;
  color: var(--os-ink-3);
}

.exp-kpi__value {
  font-size: var(--os-text-md);
  font-weight: 750;
  color: var(--os-ink);
  word-break: break-word;
}

.exp-kpi--over .exp-kpi__value {
  color: var(--os-coral-dark);
}

.exp-meter {
  display: grid;
  gap: 6px;
}

.exp-meter__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.exp-meter__meta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.os-progress > span.is-over {
  background: repeating-linear-gradient(90deg, #e04667 0 7px, #ff8ca4 7px 9px, transparent 9px 11px);
}

.exp-form {
  display: grid;
  gap: var(--os-s3);
  padding: 12px 14px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .98), rgba(238, 247, 255, .94));
}

.exp-form__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.exp-form__title {
  font-size: var(--os-text-sm);
}

.exp-form__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--os-s2) var(--os-s3);
}

.exp-form__full {
  grid-column: 1 / -1;
}

.exp-memo {
  min-height: 64px;
}

.exp-empty {
  padding: 24px 16px;
}

.exp-table-wrap {
  overflow-x: auto;
}

.exp-table {
  min-width: 520px;
}

.exp-cell-title {
  display: grid;
  gap: 2px;
}

.exp-actual {
  font-weight: 700;
  color: var(--os-blue-700);
}

.exp-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

@media (max-width: 720px) {
  .exp-kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .exp-kpi {
    border-bottom: 1px solid var(--os-line-soft);
  }
}

@media (max-width: 520px) {
  .exp-form__grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .exp-kpis {
    grid-template-columns: minmax(0, 1fr);
  }

  .exp-kpi {
    border-right: 0;
  }
}
</style>
