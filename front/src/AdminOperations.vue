<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { api } from './api'
import { useAuth } from './stores/auth'
import { adminLabels, adminResources } from './adminResources'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'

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
const confirmModal = ref(null)
let noticeTimer = null

function clearNoticeToast() {
  if (noticeTimer) {
    clearTimeout(noticeTimer)
    noticeTimer = null
  }
  notice.value = ''
}

function showNoticeToast(text, duration = 2600) {
  clearNoticeToast()
  notice.value = text
  noticeTimer = setTimeout(() => {
    notice.value = ''
    noticeTimer = null
  }, duration)
}

onBeforeUnmount(() => {
  if (noticeTimer) clearTimeout(noticeTimer)
})
const form = ref(null)
const member = ref(null)
const memberStatus = ref('')
const documentTitle = ref('')
const documentFile = ref(null)
const fileInput = ref(null)
let context = 0

const badgeColumns = new Set(['role', 'status', 'boardType', 'isPublic', 'isHidden', 'indoorType', 'isActive', 'rarity', 'isPinned'])

watch(resource, () => {
  context++
  page.value = 0
  filters.value = {}
  applied.value = {}
  form.value = null
  member.value = null
  confirmModal.value = null
  actionError.value = ''
  clearNoticeToast()
}, { flush: 'sync' })
watch([resource, page, applied, refresh], async ([section, index, ownFilters], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  rows.value = null
  error.value = ''
  loading.value = Boolean(section)
  if (!section) return
  try {
    const params = new URLSearchParams({ page: index, size: 12 })
    for (const [key, value] of Object.entries(ownFilters)) {
      if (value !== '' && value != null) params.set(key, ['from', 'to'].includes(key) ? new Date(value).toISOString() : value)
    }
    const response = section === 'documents' ? await auth.request('/ai/documents')
      : section === 'notices' ? (auth.isPreviewSession ? await auth.request('/notices?' + params) : await api('/notices?' + params))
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
  clearNoticeToast()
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
      const data = auth.isPreviewSession ? await auth.request('/notices/' + id) : await api('/notices/' + id)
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
    showNoticeToast('저장했어요.')
    refresh.value++
  })
}

function patchRow(row, suffix, body) {
  return run(async active => {
    await auth.request(`${path.value}/${row[config.value.id]}/${suffix}`, { method: 'PATCH', body })
    if (active()) { showNoticeToast('상태를 변경했어요.'); refresh.value++ }
  })
}

function closeConfirmModal() {
  if (busy.value) return
  confirmModal.value = null
}

async function acceptConfirmModal() {
  const modal = confirmModal.value
  if (!modal || busy.value) return
  confirmModal.value = null
  await modal.onConfirm()
}

function remove(row) {
  const label = config.value?.label || '항목'
  const preview = String(row?.[config.value?.title] || '').trim()
  confirmModal.value = {
    title: `${label} 삭제`,
    message: `이 ${label}을(를) 삭제할까요?`,
    preview: preview.length > 60 ? preview.slice(0, 60) + '…' : preview,
    confirmLabel: '삭제',
    danger: true,
    onConfirm: () => run(async active => {
      await auth.request(`${path.value}/${row[config.value.id]}`, { method: 'DELETE' })
      if (active()) { showNoticeToast('삭제했어요.'); refresh.value++ }
    }),
  }
}

function openMember(id) {
  return run(async active => {
    const result = await auth.request('/admin/members/' + id)
    if (active()) { member.value = result; memberStatus.value = result.status }
  })
}

function setMemberStatus() {
  if (memberStatus.value === member.value?.status) return
  const targetMember = member.value
  const nextStatus = memberStatus.value
  confirmModal.value = {
    title: '회원 상태 변경',
    message: `'${targetMember.nickname}' 회원의 상태를 ${nextStatus}(으)로 변경할까요?`,
    preview: '',
    confirmLabel: '상태 변경',
    danger: nextStatus === 'SUSPENDED',
    onConfirm: () => run(async active => {
      const result = await auth.request(`/admin/members/${targetMember.memberId}/status`, {
        method: 'PATCH', body: { status: nextStatus },
      })
      if (active()) {
        member.value = result
        memberStatus.value = result.status
        refresh.value++
        showNoticeToast('회원 상태를 변경했어요.')
      }
    }),
  }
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
    showNoticeToast('참고 문서를 색인했어요.')
  })
}

function rowLink(row) {
  if (resource.value === 'posts' && row?.postId) {
    return { path: '/community', query: { post: String(row.postId) } }
  }
  if (resource.value === 'notices' && row?.noticeId) {
    return { path: '/community', query: { notice: String(row.noticeId) } }
  }
  return null
}

function format(value, key = '') {
  if (value == null) return '—'
  if (typeof value === 'boolean') return value ? '예' : '아니요'
  if (key === 'createdAt') {
    const raw = String(value).trim()
    const ymdMatch = raw.match(/^(\d{4})[-./](\d{2})[-./](\d{2})/)
    if (ymdMatch) return `${ymdMatch[1]}-${ymdMatch[2]}-${ymdMatch[3]}`
    const parsed = new Date(raw)
    if (!Number.isNaN(parsed.getTime())) {
      return `${parsed.getFullYear()}-${String(parsed.getMonth() + 1).padStart(2, '0')}-${String(parsed.getDate()).padStart(2, '0')}`
    }
  }
  return value
}

function badgeTone(key, value) {
  if (value == null) return ''
  if (key === 'isHidden') return value ? 'os-badge--coral' : 'os-badge--green'
  if (key === 'isActive' || key === 'isPublic') return value ? 'os-badge--green' : 'os-badge--coral'
  if (key === 'isPinned') return value ? 'os-badge--lime' : ''
  if (value === 'ACTIVE') return 'os-badge--green'
  if (value === 'HIDDEN' || value === 'SUSPENDED' || value === 'WITHDRAWN') return 'os-badge--coral'
  if (value === 'ADMIN' || value === 'RARE') return 'os-badge--blue'
  if (value === 'LEGENDARY' || value === 'EPIC') return 'os-badge--lime'
  return 'os-badge--blue'
}
</script>

<template>
  <section class="os-panel ops-console" aria-label="서버 운영 도구">
    <Transition name="ops-toast-fade">
      <div v-if="notice" class="ops-toast" role="status" aria-live="polite">
        <OsIcon name="check" :size="14" />
        <span>{{ notice }}</span>
      </div>
    </Transition>

    <header class="ops-head">
      <div class="ops-head__left">
        <OsIcon name="admin" :size="18" />
        <div class="ops-head__titles">
          <span class="os-kicker">SYSTEM OPERATIONS CONSOLE</span>
          <h2 class="ops-title">서버 운영 도구</h2>
        </div>
      </div>
      <span class="os-badge" :class="config ? 'os-badge--lime' : 'os-badge--blue'">
        {{ config ? config.label : '모듈 선택 대기' }}
      </span>
    </header>

    <nav class="os-tabs ops-tabs" aria-label="관리 항목">
      <button
        v-for="(item, key) in adminResources"
        :key="key"
        type="button"
        class="os-tab ops-tab"
        :class="{ 'is-active': resource === key }"
        :aria-pressed="resource === key"
        :disabled="busy"
        @click="resource = key"
      >{{ item.label }}</button>
    </nav>

    <div v-if="!config" class="os-empty ops-idle">
      <OsPixelSprites kind="ghost" :size="36" />
      <p>위 운영 탭에서 항목을 선택하면 실시간 서버 데이터를 조회하고 제어할 수 있어요.</p>
    </div>

    <div v-else class="ops-body">
      <div class="ops-bar">
        <div class="ops-bar__left">
          <h3 class="ops-section-title">{{ config.label }}</h3>
          <span v-if="rows" class="os-badge os-badge--blue os-mono">
            {{ rows.content.length }}건 · P{{ page + 1 }}
          </span>
        </div>
        <div class="ops-actions">
          <button
            v-if="config.fields && !form"
            type="button"
            class="os-btn os-btn--primary os-btn--sm"
            :disabled="busy"
            @click="edit()"
          >
            <OsIcon name="plus" :size="13" />등록
          </button>
          <button type="button" class="os-btn os-btn--sm" :disabled="busy || loading" @click="refresh++">
            <OsIcon name="refresh" :size="13" />새로고침
          </button>
        </div>
      </div>

      <!-- 필터 영역 -->
      <fieldset v-if="config.filters?.length" class="os-group ops-filter-group">
        <legend>필터 조회</legend>
        <form class="ops-filter-form" @submit.prevent="applyFilters">
          <label v-for="item in config.filters" :key="item.key" class="os-field ops-filter-field">
            <span>{{ item.label }}</span>
            <select v-if="item.kind === 'select'" v-model="filters[item.key]" class="os-select">
              <option value="">전체</option>
              <option v-for="choice in item.choices" :key="choice" :value="choice">{{ choice }}</option>
            </select>
            <input
              v-else
              v-model="filters[item.key]"
              class="os-input"
              :type="item.kind"
              :min="item.min"
              :maxlength="item.max"
            >
          </label>
          <button class="os-btn os-btn--sm ops-filter-btn" :disabled="busy">조회</button>
        </form>
      </fieldset>

      <!-- 상태 피드백 -->
      <p v-if="loading || busy" class="os-alert os-alert--info" role="status">요청을 처리하는 중이에요.</p>
      <div v-if="error || actionError" class="os-alert ops-alert" role="alert">
        <span class="ops-alert__text">{{ error || actionError }}</span>
        <button v-if="error" type="button" class="os-btn os-btn--sm" @click="refresh++">다시 시도</button>
      </div>

      <!-- 등록 / 수정 폼 -->
      <fieldset v-if="form" class="os-group ops-editor-group">
        <legend>{{ config.label }} · {{ form.id ? '수정' : '등록' }}</legend>
        <form class="ops-form" @submit.prevent="save">
          <h4 class="ops-form__heading">{{ form.id ? '수정' : '등록' }}</h4>
          <div class="ops-form-grid">
            <template v-for="item in config.fields" :key="item.key">
              <label
                v-if="!form.id || !item.createOnly"
                :class="[
                  item.kind === 'checkbox' ? 'os-check ops-check-cell' : 'os-field',
                  item.kind === 'textarea' ? 'ops-field-full' : '',
                ]"
              >
                <input
                  v-if="item.kind === 'checkbox'"
                  v-model="form.values[item.key]"
                  type="checkbox"
                  :disabled="busy"
                >
                <span>{{ item.label }}</span>
                <textarea
                  v-if="item.kind === 'textarea'"
                  v-model="form.values[item.key]"
                  class="os-textarea"
                  :maxlength="item.max"
                  :required="item.required"
                  :readonly="busy"
                />
                <select
                  v-else-if="item.kind === 'select'"
                  v-model="form.values[item.key]"
                  class="os-select"
                  :disabled="busy"
                >
                  <option v-for="choice in item.choices" :key="choice" :value="choice">{{ choice }}</option>
                </select>
                <input
                  v-else-if="item.kind === 'number'"
                  v-model.number="form.values[item.key]"
                  class="os-input os-mono"
                  type="number"
                  :min="item.min"
                  :max="item.max"
                  :step="item.step"
                  :required="item.required"
                  :readonly="busy"
                >
                <input
                  v-else-if="item.kind !== 'checkbox'"
                  v-model="form.values[item.key]"
                  class="os-input"
                  :maxlength="item.max"
                  :required="item.required"
                  :readonly="busy"
                >
              </label>
            </template>
          </div>
          <div class="ops-actions">
            <button class="os-btn os-btn--primary os-btn--sm" :disabled="busy">저장</button>
            <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="form = null">취소</button>
          </div>
        </form>
      </fieldset>

      <!-- AI RAG 문서 색인 -->
      <fieldset v-if="resource === 'documents'" class="os-group">
        <legend>AI 참고 문서 색인</legend>
        <form class="ops-form" @submit.prevent="upload">
          <div class="ops-form-grid">
            <label class="os-field">
              <span>문서 제목</span>
              <input v-model="documentTitle" class="os-input" maxlength="150" required>
            </label>
            <label class="os-field">
              <span>참고 문서 (.txt, .md)</span>
              <input ref="fileInput" class="os-input" type="file" accept=".txt,.md" required @change="documentFile = $event.target.files[0]">
            </label>
          </div>
          <div class="ops-actions">
            <button class="os-btn os-btn--lime os-btn--sm" :disabled="busy">문서 색인</button>
          </div>
        </form>
      </fieldset>

      <!-- 회원 상세 및 상태 제어 -->
      <fieldset v-if="member" class="os-group ops-member-group">
        <legend>회원 상세 · 상태 제어</legend>
        <form class="ops-form" @submit.prevent="setMemberStatus">
          <div class="ops-member-head">
            <h4>{{ member.nickname }} <span class="os-mono os-meta">(#{{ member.memberId }})</span></h4>
            <div class="ops-actions">
              <span class="os-badge" :class="badgeTone('role', member.role)">{{ member.role }}</span>
              <span class="os-badge" :class="badgeTone('status', member.status)">{{ member.status }}</span>
            </div>
          </div>
          <div class="ops-member-controls">
            <label class="os-field ops-member-select">
              <span>회원 상태</span>
              <select
                v-model="memberStatus"
                class="os-select"
                :disabled="busy || member.role !== 'USER' || member.status === 'WITHDRAWN'"
              >
                <option v-if="member.status === 'WITHDRAWN'" value="WITHDRAWN">WITHDRAWN</option>
                <option v-for="status in ['ACTIVE', 'SUSPENDED']" :key="status" :value="status">{{ status }}</option>
              </select>
            </label>
            <button
              class="os-btn os-btn--primary os-btn--sm"
              :disabled="busy || memberStatus === member.status || member.memberId === auth.member?.memberId"
            >상태 변경</button>
          </div>
        </form>
      </fieldset>

      <!-- 데이터 테이블 / 빈 상태 -->
      <div v-if="rows && !rows.content.length" class="os-well os-empty ops-empty">
        <OsPixelSprites kind="ghost" :size="36" />
        <p>조회된 항목이 없어요.</p>
      </div>

      <div v-else-if="rows?.content?.length" class="os-well ops-table-wrap">
        <table class="os-table ops-table">
          <thead>
            <tr>
              <th scope="col">ID</th>
              <th scope="col">항목</th>
              <th v-for="key in config.columns" :key="key" scope="col">{{ adminLabels[key] }}</th>
              <th scope="col">작업</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows.content" :key="row[config.id]">
              <td class="os-mono os-meta">#{{ row[config.id] }}</td>
              <td class="ops-cell-title">
                <RouterLink v-if="rowLink(row)" :to="rowLink(row)" class="ops-title-link">
                  {{ row[config.title] ?? '—' }}
                </RouterLink>
                <template v-else>{{ row[config.title] ?? '—' }}</template>
              </td>
              <td v-for="key in config.columns" :key="key">
                <span v-if="badgeColumns.has(key)" class="os-badge" :class="badgeTone(key, row[key])">
                  {{ format(row[key], key) }}
                </span>
                <span v-else class="os-mono">{{ format(row[key], key) }}</span>
              </td>
              <td>
                <div class="ops-row-actions">
                  <button v-if="config.fields" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="edit(row)">수정</button>
                  <button v-if="resource === 'members'" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="openMember(row.memberId)">상세·상태 변경</button>
                  <button
                    v-if="resource === 'posts'"
                    type="button"
                    class="os-btn os-btn--sm"
                    :class="row.status === 'HIDDEN' ? '' : 'os-btn--danger'"
                    :disabled="busy"
                    @click="patchRow(row, 'status', { status: row.status === 'HIDDEN' ? 'ACTIVE' : 'HIDDEN' })"
                  >{{ row.status === 'HIDDEN' ? '다시 공개' : '숨기기' }}</button>
                  <button
                    v-if="['comments', 'notices', 'documents'].includes(resource)"
                    type="button"
                    class="os-btn os-btn--sm os-btn--danger"
                    :disabled="busy"
                    @click="remove(row)"
                  >삭제</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 페이지네이션 -->
      <nav v-if="page || rows?.hasNext" class="ops-pager" aria-label="관리 목록 페이지">
        <button type="button" class="os-btn os-btn--sm" :disabled="!page || busy" @click="page--">이전</button>
        <span class="os-meta os-mono">{{ page + 1 }} 페이지</span>
        <button type="button" class="os-btn os-btn--sm" :disabled="!rows?.hasNext || busy" @click="page++">다음</button>
      </nav>
    </div>

    <!-- 확인 팝업 모달 (삭제 · 상태 변경) -->
    <div
      v-if="confirmModal"
      class="ops-confirm-backdrop"
      role="presentation"
      @click.self="closeConfirmModal"
      @keydown.esc="closeConfirmModal"
    >
      <section class="os-subwindow ops-confirm-modal" role="dialog" aria-modal="true" :aria-label="confirmModal.title">
        <header class="os-subwindow__bar ops-confirm-bar">
          <div class="ops-confirm-bar__title">
            <OsIcon name="info" :size="14" />
            <span>{{ confirmModal.title }}</span>
          </div>
          <button
            type="button"
            class="os-btn os-btn--ghost os-btn--sm ops-confirm-close"
            aria-label="팝업 닫기"
            @click="closeConfirmModal"
          >
            <OsIcon name="close" :size="13" />
          </button>
        </header>
        <div class="os-subwindow__body ops-confirm-body">
          <p class="ops-confirm-msg">{{ confirmModal.message }}</p>
          <p v-if="confirmModal.preview" class="os-well ops-confirm-preview">{{ confirmModal.preview }}</p>
          <div class="ops-confirm-actions">
            <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="closeConfirmModal">취소</button>
            <button
              type="button"
              class="os-btn os-btn--sm"
              :class="confirmModal.danger ? 'os-btn--danger' : 'os-btn--primary'"
              :disabled="busy"
              @click="acceptConfirmModal"
            >
              {{ confirmModal.confirmLabel }}
            </button>
          </div>
        </div>
      </section>
    </div>
  </section>
</template>

<style scoped>
.ops-console {
  overflow: hidden;
}

.ops-toast {
  position: fixed;
  top: calc(var(--os-topbar-h, 38px) + 14px);
  left: 50%;
  transform: translateX(-50%);
  z-index: 760;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 10px 18px;
  border-radius: 999px;
  border: 1px solid rgba(114, 212, 160, 0.72);
  background: rgba(16, 44, 72, 0.94);
  color: #f4fbff;
  font-size: 13px;
  font-weight: 700;
  box-shadow: 0 12px 28px rgba(10, 26, 52, 0.28);
  backdrop-filter: blur(8px);
  pointer-events: none;
}

.ops-toast-fade-enter-active,
.ops-toast-fade-leave-active {
  transition: opacity 220ms ease, transform 220ms ease;
}

.ops-toast-fade-enter-from,
.ops-toast-fade-leave-to {
  opacity: 0;
  transform: translate(-50%, -10px);
}

.ops-confirm-backdrop {
  position: fixed;
  inset: 0;
  z-index: 750;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(17, 34, 71, 0.42);
  backdrop-filter: blur(4px);
}

.ops-confirm-modal {
  width: min(380px, 100%);
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.ops-confirm-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.ops-confirm-bar__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.ops-confirm-close {
  color: var(--os-white);
  min-height: 22px;
  padding: 0 5px;
}

.ops-confirm-body {
  display: grid;
  gap: 12px;
  padding: 16px;
  background: var(--os-paper);
}

.ops-confirm-msg {
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-ink);
  line-height: 1.5;
  word-break: keep-all;
}

.ops-confirm-preview {
  padding: 8px 10px;
  font-size: var(--os-text-xs);
  color: var(--os-ink-2);
  word-break: break-word;
}

.ops-confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.ops-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s3);
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line);
  background: linear-gradient(180deg, rgba(246, 251, 255, .98), rgba(226, 240, 255, .92));
  flex-wrap: wrap;
}

.ops-head__left {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.ops-head__titles {
  display: grid;
  gap: 1px;
}

.ops-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.ops-tabs {
  flex-wrap: wrap;
  row-gap: 4px;
  padding-top: 6px;
}

.ops-tab {
  min-height: 29px;
  padding: 0 11px;
  font-size: var(--os-text-xs);
}

.ops-idle {
  padding: 28px 16px;
}

.ops-body {
  display: grid;
  gap: var(--os-s3);
  padding: 14px;
  background: var(--os-white);
}

.ops-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.ops-bar__left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.ops-section-title {
  font-size: var(--os-text-md);
  font-weight: 700;
}

.ops-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.ops-filter-group {
  background: var(--os-sky-25);
}

.ops-filter-form {
  display: flex;
  align-items: flex-end;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.ops-filter-field {
  flex: 1 1 150px;
  min-width: 130px;
}

.ops-filter-btn {
  min-height: 34px;
}

.ops-alert {
  align-items: center;
  flex-wrap: wrap;
}

.ops-alert__text {
  flex: 1;
  min-width: 0;
}

.ops-editor-group {
  background: linear-gradient(180deg, rgba(255, 255, 255, .98), rgba(238, 247, 255, .94));
}

.ops-form {
  display: grid;
  gap: var(--os-s3);
}

.ops-form__heading {
  font-size: var(--os-text-sm);
  color: var(--os-blue-700);
}

.ops-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--os-s2) var(--os-s3);
}

.ops-field-full {
  grid-column: 1 / -1;
}

.ops-check-cell {
  align-self: end;
  min-height: 34px;
  padding: 4px 8px;
  border: 1px solid var(--os-line-soft);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
}

.ops-sync__summary {
  cursor: pointer;
  font-size: var(--os-text-sm);
  font-weight: 700;
  color: var(--os-blue-700);
}

.ops-sync__form {
  display: grid;
  gap: var(--os-s3);
  margin-top: var(--os-s3);
}

.ops-member-group {
  background: var(--os-sky-25);
}

.ops-member-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.ops-member-controls {
  display: flex;
  align-items: flex-end;
  gap: var(--os-s2);
  flex-wrap: wrap;
}

.ops-member-select {
  flex: 0 1 220px;
  min-width: 160px;
}

.ops-empty {
  padding: 26px 16px;
}

.ops-table-wrap {
  overflow-x: auto;
}

.ops-table {
  min-width: 540px;
}

.ops-cell-title {
  font-weight: 600;
  max-width: 280px;
  word-break: break-word;
}

.ops-title-link {
  color: var(--os-blue-700);
  text-decoration: none;
}

.ops-title-link:hover {
  text-decoration: underline;
  color: var(--os-blue-500);
}

.ops-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.ops-pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--os-s3);
}

@media (max-width: 600px) {
  .ops-body {
    padding: 10px;
  }

  .ops-form-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .ops-filter-field {
    flex: 1 1 100%;
  }
}
</style>
