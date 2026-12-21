<script setup>
import { computed, ref, watch } from 'vue'
import { useAuth } from '../stores/auth'

const props = defineProps({ plan: { type: Object, required: true } })
const auth = useAuth()
const overview = ref(null)
const draft = ref(null)
const busy = ref(false)
const error = ref('')
const notice = ref('')
const path = computed(() => `/plans/${props.plan.planId}/expenses`)
const items = computed(() => props.plan.days.flatMap(day => day.items.map(item => ({ ...item, date: day.travelDate }))))
const won = value => value == null ? '미설정' : new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 2 }).format(value) + '원'
let version = 0

watch(path, () => {
  version++
  overview.value = null
  draft.value = null
  notice.value = ''
  error.value = ''
})

async function run(action) {
  if (busy.value) return
  const current = version
  const active = () => current === version
  busy.value = true
  error.value = ''
  notice.value = ''
  try { await action(active) }
  catch (failure) { if (active()) error.value = failure.message }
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
  <section class="stack" aria-label="여행 경비">
    <h2>여행 경비</h2>
    <button type="button" class="secondary" :disabled="busy" @click="load">{{ overview ? '경비 새로고침' : '경비 불러오기' }}</button>
    <p v-if="busy" role="status">경비를 처리하고 있어요.</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" role="status">{{ notice }}</p>
    <template v-if="overview">
      <p>예산 {{ won(overview.budget) }} · 예상 {{ won(overview.estimatedTotal) }} · 지출 {{ won(overview.actualTotal) }} · 남은 예산 {{ won(overview.remainingBudget) }}</p>
      <button v-if="!draft" type="button" class="secondary" :disabled="busy" @click="edit()">경비 추가</button>
      <form v-if="draft" class="panel stack" @submit.prevent="save">
        <label class="field">경비 이름<input v-model="draft.title" maxlength="100" required :readonly="busy"></label>
        <label class="field">분류<input v-model="draft.category" maxlength="30" placeholder="교통, 식비, 숙박 등" required :readonly="busy"></label>
        <label class="field">예상 금액<input v-model.number="draft.estimatedAmount" type="number" min="0" max="9999999999999.99" step="0.01" :readonly="busy"></label>
        <label class="field">실제 지출<input v-model.number="draft.actualAmount" type="number" min="0" max="9999999999999.99" step="0.01" :readonly="busy"></label>
        <label class="field">지출일<input v-model="draft.expenseDate" type="date" :readonly="busy"></label>
        <label class="field">연결할 일정<select v-model="draft.itemId" :disabled="busy"><option :value="null">연결 안 함</option>
          <option v-for="item in items" :key="item.itemId" :value="item.itemId">{{ item.date }} · {{ item.attractionName }}</option></select></label>
        <label class="field">메모<textarea v-model="draft.memo" maxlength="500" :readonly="busy"></textarea></label>
        <div class="actions"><button class="primary" :disabled="busy">저장</button><button type="button" :disabled="busy" @click="draft = null">취소</button></div>
      </form>
      <p v-if="!overview.expenses.length">등록한 경비가 없어요.</p>
      <article v-for="item in overview.expenses" :key="item.expenseId" class="panel stack">
        <h3>{{ item.title }}</h3><p>{{ item.category }} · 예상 {{ won(item.estimatedAmount) }} · 실제 {{ won(item.actualAmount) }}</p>
        <p v-if="item.expenseDate || item.memo">{{ [item.expenseDate, item.memo].filter(Boolean).join(' · ') }}</p>
        <div class="actions">
          <button type="button" class="secondary" :disabled="busy" @click="edit(item)">수정</button>
          <button type="button" class="secondary" :disabled="busy" @click="remove(item.expenseId)">삭제</button>
        </div>
      </article>
    </template>
  </section>
</template>
