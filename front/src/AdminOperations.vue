<script setup>
import { computed, ref, watch } from 'vue'
import { api } from './api'
import { useAuth } from './stores/auth'
import { adminLabels, adminResources } from './adminResources'

const auth = useAuth()
const resource = ref('')
const config = computed(() => adminResources[resource.value])
const path = computed(() => config.value?.write || '/admin/' + resource.value)
const rows = ref(null)
const page = ref(0)
const filters = ref({})
const applied = ref({})
const refresh = ref(0)
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const actionError = ref('')
const notice = ref('')
const form = ref(null)
const member = ref(null)
const memberStatus = ref('')
const sync = ref({ province: '', typeId: '', page: 1, size: 20 })
const documentTitle = ref('')
const documentFile = ref(null)
const fileInput = ref(null)
let context = 0

watch(resource, () => {
  context++
  page.value = 0
  filters.value = {}
  applied.value = {}
  form.value = null
  member.value = null
  actionError.value = ''
  notice.value = ''
}, { flush: 'sync' })
watch([resource, page, applied, refresh], async ([section, index, ownFilters], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  rows.value = null
  error.value = ''
  loading.value = Boolean(section)
  if (!section) return
  try {
    const resource = adminResources[section]
    const params = new URLSearchParams({ page: index, size: 12 })
    for (const [key, value] of Object.entries(ownFilters)) {
      if (value !== '' && value != null) params.set(key, ['from', 'to'].includes(key) ? new Date(value).toISOString() : value)
    }
    const response = section === 'documents' ? await auth.request('/ai/documents')
      : section === 'notices' ? await api('/notices?' + params)
        : await auth.request(`/admin/${section}?${params}`)
    if (!active) return
    if (Array.isArray(response)) rows.value = { content: response, hasNext: false }
    else if (index > 0 && !response.content.length && index >= response.totalPages) page.value = Math.max(0, response.totalPages - 1)
    else rows.value = response
  } catch (failure) {
    if (active) error.value = failure.message
  } finally { if (active) loading.value = false }
})

function applyFilters() {
  page.value = 0
  applied.value = { ...filters.value }
}

async function run(task) {
  if (busy.value || auth.member?.role !== 'ADMIN') return
  const current = context
  const active = () => current === context
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try { await task(active) }
  catch (failure) { if (active()) actionError.value = failure.message }
  finally { busy.value = false }
}

function edit(row) {
  const id = row?.[config.value.id]
  function show(data) {
    form.value = { id, values: Object.fromEntries(config.value.fields.map(item => [item.key, data?.[item.key] ?? item.value ?? ''])) }
  }
  if (id && resource.value === 'notices') {
    return run(async active => {
      const data = await api('/notices/' + id)
      if (active()) show(data)
    })
  }
  actionError.value = ''
  show(row)
}

function save() {
  if (!form.value) return
  return run(async active => {
    const { id, values } = form.value
    const body = {}
    for (const item of config.value.fields) {
      if (id && item.createOnly) continue
      const value = values[item.key]
      if (value === '' || value == null) continue
      body[item.key] = typeof value === 'string' ? value.trim() : value
    }
    await auth.request(id ? `${path.value}/${id}` : path.value, { method: id ? 'PATCH' : 'POST', body })
    if (!active()) return
    form.value = null
    notice.value = '저장했어요.'
    refresh.value++
  })
}

function patchRow(row, suffix, body) {
  return run(async active => {
    await auth.request(`${path.value}/${row[config.value.id]}/${suffix}`, { method: 'PATCH', body })
    if (active()) { notice.value = '상태를 변경했어요.'; refresh.value++ }
  })
}

function remove(row) {
  if (!window.confirm('이 항목을 삭제할까요?')) return
  return run(async active => {
    await auth.request(`${path.value}/${row[config.value.id]}`, { method: 'DELETE' })
    if (active()) { notice.value = '삭제했어요.'; refresh.value++ }
  })
}

function openMember(id) {
  return run(async active => {
    const result = await auth.request('/admin/members/' + id)
    if (active()) { member.value = result; memberStatus.value = result.status }
  })
}

function setMemberStatus() {
  if (memberStatus.value === member.value?.status || !window.confirm('이 회원의 상태를 변경할까요?')) return
  return run(async active => {
    const result = await auth.request(`/admin/members/${member.value.memberId}/status`, {
      method: 'PATCH', body: { status: memberStatus.value },
    })
    if (active()) {
      member.value = result
      memberStatus.value = result.status
      refresh.value++
      notice.value = '회원 상태를 변경했어요.'
    }
  })
}

function syncAttractions() {
  return run(async active => {
    const { province, typeId, page, size } = sync.value
    const result = await auth.request('/admin/attractions/sync', { method: 'POST', body: { province, typeId: typeId || null, page, size } })
    if (active()) {
      notice.value = `가져온 항목 ${result.received}건 · 추가 ${result.inserted}건 · 갱신 ${result.updated}건 · 실패 ${result.failed}건`
      refresh.value++
    }
  })
}

function upload() {
  if (!documentFile.value || !documentTitle.value.trim()) return
  return run(async active => {
    const attachment = new FormData()
    attachment.append('title', documentTitle.value.trim())
    attachment.append('file', documentFile.value)
    await auth.request('/ai/documents', { method: 'POST', body: attachment })
    if (!active()) return
    documentTitle.value = ''
    documentFile.value = null
    if (fileInput.value) fileInput.value.value = ''
    refresh.value++
    notice.value = '참고 문서를 색인했어요.'
  })
}

function format(value) {
  if (value == null) return '—'
  if (typeof value === 'boolean') return value ? '예' : '아니요'
  return value
}
</script>

<template>
  <section class="panel stack" aria-label="서버 운영 도구">
    <h2>서버 운영 도구</h2>
    <nav class="actions" aria-label="관리 항목">
      <button v-for="(item, key) in adminResources" :key="key" type="button" class="secondary"
        :aria-pressed="resource === key" :disabled="busy" @click="resource = key">{{ item.label }}</button>
    </nav>
    <template v-if="config">
      <h3>{{ config.label }}</h3>
      <form v-if="config.filters?.length" class="actions" @submit.prevent="applyFilters">
        <label v-for="item in config.filters" :key="item.key" class="field">{{ item.label }}
          <select v-if="item.kind === 'select'" v-model="filters[item.key]">
            <option value="">전체</option><option v-for="choice in item.choices" :key="choice" :value="choice">{{ choice }}</option>
          </select>
          <input v-else v-model="filters[item.key]" :type="item.kind" :min="item.min" :maxlength="item.max">
        </label>
        <button class="secondary" :disabled="busy">조회</button>
      </form>
      <p v-if="loading || busy" role="status">요청을 처리하는 중이에요.</p>
      <p v-if="error || actionError" role="alert">{{ error || actionError }} <button v-if="error" type="button" @click="refresh++">다시 시도</button></p>
      <p v-if="notice" role="status">{{ notice }}</p>
      <button v-if="config.fields && !form" type="button" class="primary" :disabled="busy" @click="edit()">등록</button>
      <form v-if="form" class="panel stack" @submit.prevent="save">
        <h4>{{ form.id ? '수정' : '등록' }}</h4>
        <p v-if="resource === 'reward-rules'">관광지 번호 또는 관광지 유형 번호 중 하나를 입력하세요.</p>
        <template v-for="item in config.fields" :key="item.key">
          <label v-if="!form.id || !item.createOnly" class="field">{{ item.label }}
            <textarea v-if="item.kind === 'textarea'" v-model="form.values[item.key]" :maxlength="item.max" :required="item.required" :readonly="busy"></textarea>
            <select v-else-if="item.kind === 'select'" v-model="form.values[item.key]" :disabled="busy">
              <option v-for="choice in item.choices" :key="choice" :value="choice">{{ choice }}</option>
            </select>
            <input v-else-if="item.kind === 'number'" v-model.number="form.values[item.key]" type="number" :min="item.min" :max="item.max" :step="item.step" :required="item.required" :readonly="busy">
            <input v-else-if="item.kind === 'checkbox'" v-model="form.values[item.key]" type="checkbox" :disabled="busy">
            <input v-else v-model="form.values[item.key]" :maxlength="item.max" :required="item.required" :readonly="busy">
          </label>
        </template>
        <div class="actions"><button class="primary" :disabled="busy">저장</button><button type="button" :disabled="busy" @click="form = null">취소</button></div>
      </form>
      <details v-if="resource === 'attractions'">
        <summary>TourAPI 관광지 동기화</summary>
        <form class="stack" @submit.prevent="syncAttractions">
          <label class="field">시도 코드<input v-model="sync.province" pattern="[0-9]{2}" maxlength="2" required></label>
          <label class="field">관광지 유형 번호<input v-model.number="sync.typeId" type="number" min="1"></label>
          <label class="field">페이지<input v-model.number="sync.page" type="number" min="1" required></label>
          <label class="field">페이지 크기<input v-model.number="sync.size" type="number" min="1" max="100" required></label>
          <button class="secondary" :disabled="busy">한 페이지 동기화</button>
        </form>
      </details>
      <form v-if="resource === 'documents'" class="stack" @submit.prevent="upload">
        <label class="field">문서 제목<input v-model="documentTitle" maxlength="150" required></label>
        <label class="field">참고 문서 (.txt, .md)<input ref="fileInput" type="file" accept=".txt,.md" required @change="documentFile = $event.target.files[0]"></label>
        <button class="secondary" :disabled="busy">문서 색인</button>
      </form>
      <form v-if="member" class="panel stack" @submit.prevent="setMemberStatus">
        <h4>{{ member.nickname }} (#{{ member.memberId }})</h4><p>{{ member.role }} · {{ member.status }}</p>
        <label class="field">회원 상태<select v-model="memberStatus" :disabled="busy || member.role !== 'USER' || member.status === 'WITHDRAWN'">
          <option v-if="member.status === 'WITHDRAWN'" value="WITHDRAWN">WITHDRAWN</option>
          <option v-for="status in ['ACTIVE', 'SUSPENDED']" :key="status" :value="status">{{ status }}</option>
        </select></label>
        <button class="secondary" :disabled="busy || memberStatus === member.status || member.memberId === auth.member?.memberId">상태 변경</button>
      </form>
      <p v-if="rows && !rows.content.length">조회된 항목이 없어요.</p>
      <article v-for="row in rows?.content" :key="row[config.id]" class="panel stack">
        <h4>#{{ row[config.id] }} · {{ row[config.title] }}</h4>
        <p>{{ config.columns.map(key => adminLabels[key] + ' ' + format(row[key])).join(' · ') }}</p>
        <div class="actions">
          <button v-if="config.fields" type="button" class="secondary" :disabled="busy" @click="edit(row)">수정</button>
          <button v-if="resource === 'members'" type="button" class="secondary" :disabled="busy" @click="openMember(row.memberId)">상세·상태 변경</button>
          <button v-if="resource === 'posts'" type="button" class="secondary" :disabled="busy" @click="patchRow(row, 'status', { status: row.status === 'HIDDEN' ? 'ACTIVE' : 'HIDDEN' })">{{ row.status === 'HIDDEN' ? '다시 공개' : '숨기기' }}</button>
          <button v-if="resource === 'hot-places'" type="button" class="secondary" :disabled="busy" @click="patchRow(row, 'hidden', { hidden: !row.isHidden })">{{ row.isHidden ? '숨김 해제' : '숨기기' }}</button>
          <button v-if="resource === 'attractions'" type="button" class="secondary" :disabled="busy" @click="patchRow(row, 'active', { status: row.isActive ? 'INACTIVE' : 'ACTIVE' })">{{ row.isActive ? '비활성화' : '활성화' }}</button>
          <button v-if="['comments', 'notices', 'documents'].includes(resource)" type="button" class="secondary" :disabled="busy" @click="remove(row)">삭제</button>
        </div>
      </article>
      <nav v-if="page || rows?.hasNext" class="actions" aria-label="관리 목록 페이지">
        <button type="button" class="secondary" :disabled="!page || busy" @click="page--">이전</button>
        <button type="button" class="secondary" :disabled="!rows?.hasNext || busy" @click="page++">다음</button>
      </nav>
    </template>
  </section>
</template>
