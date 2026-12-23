<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, resolveMediaUrl } from './api'
import NotionBlogEditor from './NotionBlogEditor.vue'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import { readLocal, writeLocal } from './planner/storage'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()

const LOCAL_DIARIES_KEY = 'tripbit.travel.diaries.v1'

const number = value => typeof value === 'string' && /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value)) ? Number(value) : null
const recordId = computed(() => number(route.query.recordId))
const localDiaryId = computed(() => typeof route.query.diaryId === 'string' && route.query.diaryId.trim() ? route.query.diaryId.trim() : null)

const page = ref(0)
const serverList = ref(null)
const serverVisits = ref([])
const localDiaries = ref(loadLocalDiaries())
const refresh = ref(0)
const loading = ref(false)
const listError = ref('')
const actionError = ref('')
const notice = ref('')
const busy = ref(false)

const record = ref(null)
const recordError = ref('')
const ownRecord = ref(false)
const draft = ref(null)
const photoUrl = ref('')
const privateBlobUrls = ref({})

function revokePrivateBlobs() {
  for (const blobUrl of Object.values(privateBlobUrls.value)) {
    try { URL.revokeObjectURL(blobUrl) } catch {}
  }
  privateBlobUrls.value = {}
}

onBeforeUnmount(revokePrivateBlobs)

function isPrivateMediaUrl(url) {
  const raw = String(url || '').trim()
  return raw.startsWith('/api/v1/media/private/')
    || (currentDiary.value?.visibility === 'PRIVATE' && raw.startsWith('/api/v1/media/'))
}

function displayDiaryImageUrl(url) {
  const raw = String(url || '').trim()
  if (privateBlobUrls.value[raw]) return privateBlobUrls.value[raw]
  return resolveMediaUrl(raw)
}

let context = 0

function diaryStorageKey() {
  const scope = auth.member?.memberId != null ? `member:${auth.member.memberId}` : 'guest'
  return `${LOCAL_DIARIES_KEY}:${scope}`
}

function loadLocalDiaries() {
  const stored = readLocal(diaryStorageKey(), [])
  return Array.isArray(stored) ? stored : []
}

function saveLocalDiaries(items) {
  localDiaries.value = items
  return writeLocal(diaryStorageKey(), items)
}

watch(() => auth.member?.memberId, () => {
  localDiaries.value = loadLocalDiaries()
}, { immediate: true })

watch([recordId, localDiaryId, () => auth.member?.memberId], () => {
  context++
  draft.value = null
  actionError.value = ''
  notice.value = ''
  photoUrl.value = ''
})

// Load server diaries and writable visits when logged in
watch([page, refresh, () => auth.member?.memberId], async ([index, , memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  serverList.value = null
  listError.value = ''
  loading.value = memberId != null
  if (memberId == null) {
    serverVisits.value = []
    return
  }
  try {
    const [recordsRes, visitsRes] = await Promise.allSettled([
      auth.request('/records?page=' + index + '&size=12'),
      auth.request('/visits?page=0&size=50'),
    ])
    if (!active) return
    if (recordsRes.status === 'fulfilled') {
      const result = recordsRes.value
      if (index > 0 && !result.content.length && index >= result.totalPages) {
        page.value = Math.max(0, result.totalPages - 1)
      } else {
        serverList.value = result
      }
    } else {
      listError.value = recordsRes.reason?.message || '여행 일기 목록을 불러오지 못했어요.'
    }
    if (visitsRes.status === 'fulfilled') {
      serverVisits.value = Array.isArray(visitsRes.value?.content) ? visitsRes.value.content : []
    }
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

// Load single server diary detail
watch([recordId, refresh, () => auth.member?.memberId], async ([id, , memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  record.value = null
  ownRecord.value = false
  recordError.value = ''
  if (!id) return
  try {
    const data = await (memberId == null ? api('/records/' + id) : auth.request('/records/' + id))
    if (!active) return
    record.value = data
    if (memberId != null) {
      if (data.visitId != null) {
        await auth.request('/visits/' + data.visitId).then(
          () => { if (active) ownRecord.value = true },
          () => {},
        )
      } else {
        ownRecord.value = data.memberId == null || Number(data.memberId) === Number(memberId)
      }
    }
  } catch (error) {
    if (active) recordError.value = error.message || '여행 일기를 불러오지 못했어요.'
  }
}, { immediate: true })

const activeLocalDiary = computed(() => {
  if (!localDiaryId.value) return null
  return localDiaries.value.find(item => item.diaryId === localDiaryId.value) || null
})

const currentDiary = computed(() => {
  if (recordId.value && record.value) {
    return { ...record.value, source: 'server', editable: ownRecord.value }
  }
  if (localDiaryId.value && activeLocalDiary.value) {
    return { ...activeLocalDiary.value, source: 'local', editable: true }
  }
  return null
})

const combinedDiaries = computed(() => {
  const serverItems = (serverList.value?.content || []).map(item => ({
    key: 'server-' + item.recordId,
    source: 'server',
    recordId: item.recordId,
    title: item.title,
    placeName: item.attractionName || '자유 여행 일기',
    visibility: item.visibility,
    createdAt: item.createdAt,
  }))
  const localItems = localDiaries.value.map(item => ({
    key: 'local-' + item.diaryId,
    source: 'local',
    diaryId: item.diaryId,
    title: item.title,
    placeName: item.attractionName || '자유 여행 일기',
    visibility: item.visibility || 'PRIVATE',
    createdAt: item.createdAt,
  }))
  return [...localItems, ...serverItems].sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')))
})

const writableVisits = computed(() => {
  const usedVisitIds = new Set((serverList.value?.content || []).map(r => r.visitId))
  return serverVisits.value.filter(v => !usedVisitIds.has(v.visitId))
})

let noticeTimer = null
function showNoticeToast(message) {
  notice.value = message
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => {
    notice.value = ''
  }, 2600)
}

async function run(action) {
  if (busy.value) return
  const current = context
  const active = () => context === current
  busy.value = true
  actionError.value = ''
  try {
    await action(active)
  } catch (error) {
    if (active()) actionError.value = error.message
  } finally {
    busy.value = false
  }
}

function isWebUrl(url) {
  try { return ['https:', 'http:'].includes(new URL(url).protocol) } catch { return false }
}

function isSafeImageUrl(value) {
  const raw = String(value || '').trim()
  if (!raw || raw.length > 500 || /[\s<>"'`]/.test(raw)) return false
  if (raw.startsWith('/')) {
    return !raw.startsWith('//') && !raw.includes('..')
  }
  return isWebUrl(raw)
}

function parseDiaryBlocks(rawContent) {
  const lines = String(rawContent || '').split('\n')
  const blocks = []
  let bullets = []
  let checklist = []
  let currentAlign = 'left'

  const flushBullets = () => {
    if (bullets.length) {
      blocks.push({ type: 'bullets', items: bullets, align: currentAlign })
      bullets = []
    }
  }

  const flushChecklist = () => {
    if (checklist.length) {
      blocks.push({ type: 'checklist', items: checklist, align: currentAlign })
      checklist = []
    }
  }

  const flushLists = () => {
    flushBullets()
    flushChecklist()
  }

  for (const raw of lines) {
    const line = raw.trimEnd()
    const trimmed = line.trim()
    const alignOpen = trimmed.match(/^:::align-(left|center|right)$/)
    if (alignOpen) {
      flushLists()
      currentAlign = alignOpen[1]
      continue
    }
    if (trimmed === ':::' && currentAlign !== 'left') {
      flushLists()
      currentAlign = 'left'
      continue
    }
    if (!trimmed) {
      flushLists()
      continue
    }
    const imgMatch = line.match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (imgMatch) {
      flushLists()
      if (isSafeImageUrl(imgMatch[2])) {
        let rest = (imgMatch[1] || '').trim()
        let widthPct = null
        let align = 'left'
        while (true) {
          const wMatch = rest.match(/^(.*?)\|w=(\d{2,3})$/)
          if (wMatch) {
            rest = wMatch[1].trim()
            widthPct = Math.max(20, Math.min(100, Number(wMatch[2])))
            continue
          }
          const aMatch = rest.match(/^(.*?)\|a=(left|center|right)$/)
          if (aMatch) {
            rest = aMatch[1].trim()
            align = aMatch[2]
            continue
          }
          break
        }
        blocks.push({ type: 'image', caption: rest, widthPct, align, url: imgMatch[2] })
      }
      continue
    }
    if (/^---+$/.test(trimmed)) {
      flushLists()
      blocks.push({ type: 'divider' })
      continue
    }
    if (line.startsWith('## ')) {
      flushLists()
      blocks.push({ type: 'heading', text: line.slice(3), align: currentAlign })
      continue
    }
    if (line.startsWith('> 💡 ')) {
      flushLists()
      blocks.push({ type: 'callout', text: line.slice(4), align: currentAlign })
      continue
    }
    if (line.startsWith('> ')) {
      flushLists()
      blocks.push({ type: 'quote', text: line.slice(2), align: currentAlign })
      continue
    }
    const checkMatch = line.match(/^- \[([ xX])\]\s+(.+)$/)
    if (checkMatch) {
      flushBullets()
      checklist.push({ checked: checkMatch[1].toLowerCase() === 'x', text: checkMatch[2] })
      continue
    }
    if (line.startsWith('- ')) {
      flushChecklist()
      bullets.push(line.slice(2))
      continue
    }
    flushLists()
    blocks.push({ type: 'paragraph', text: line, align: currentAlign })
  }
  flushLists()
  return blocks
}

const renderedDiaryBlocks = computed(() => parseDiaryBlocks(currentDiary.value?.content || ''))

const validPhotos = computed(() => (currentDiary.value?.photos || []).filter(item => isSafeImageUrl(item.imageUrl)))

watch([currentDiary, renderedDiaryBlocks, validPhotos, () => auth.member?.memberId], async ([diary, blocks, photos], _, onCleanup) => {
  let active = true
  revokePrivateBlobs()
  onCleanup(() => {
    active = false
    revokePrivateBlobs()
  })
  if (!diary || !auth.member) return
  const candidateUrls = [
    ...blocks.filter(b => b.type === 'image').map(b => b.url),
    ...photos.map(p => p.imageUrl),
  ].filter(url => isPrivateMediaUrl(url))
  const uniqueUrls = [...new Set(candidateUrls)]
  if (!uniqueUrls.length) return
  const nextMap = {}
  await Promise.all(uniqueUrls.map(async rawUrl => {
    try {
      const blob = await auth.fetchBlob(rawUrl)
      if (!active || !blob) return
      nextMap[rawUrl] = URL.createObjectURL(blob)
    } catch {}
  }))
  if (!active) {
    for (const blobUrl of Object.values(nextMap)) {
      try { URL.revokeObjectURL(blobUrl) } catch {}
    }
    return
  }
  privateBlobUrls.value = nextMap
}, { immediate: true })

const format = date => date ? new Date(date).toLocaleString('ko-KR') : ''

function openNewDiary() {
  actionError.value = ''
  notice.value = ''
  draft.value = {
    source: 'new',
    visitId: '',
    attractionName: '',
    title: '',
    content: '',
    images: '',
    memo: '',
    visibility: 'PRIVATE',
    initialPhotoUrl: '',
  }
}

function openEditDiary() {
  const item = currentDiary.value
  if (!item || !item.editable) return
  actionError.value = ''
  notice.value = ''
  draft.value = {
    source: item.source,
    recordId: item.recordId,
    diaryId: item.diaryId,
    visitId: item.visitId || '',
    attractionName: item.attractionName || '',
    title: item.title || '',
    content: item.content || '',
    images: '',
    visibility: item.visibility || 'PRIVATE',
  }
}

function generateAiDraft() {
  const current = draft.value
  if (!current?.visitId || !current.memo?.trim() || !auth.member) return
  return run(async active => {
    const result = await auth.request(`/visits/${current.visitId}/records/draft`, {
      method: 'POST',
      body: { memo: current.memo.trim() },
    })
    if (active() && draft.value === current) {
      if (result.title) current.title = result.title
      if (result.content) current.content = result.content
      showNoticeToast('AI 여행 일기 초안을 작성했어요.')
    }
  })
}

function saveDiary() {
  const current = draft.value
  if (!current) return
  const title = current.title.trim()
  const content = current.content.trim()
  if (!title || !content) {
    actionError.value = '제목과 내용을 입력해 주세요.'
    return
  }

  // Edit existing server diary
  if (current.source === 'server' && current.recordId) {
    return run(async active => {
      await auth.request('/records/' + current.recordId, {
        method: 'PATCH',
        body: { title, content, contentFormat: 'MARKDOWN', visibility: current.visibility },
      })
      if (!active()) return
      draft.value = null
      showNoticeToast('여행 일기를 수정했어요.')
      refresh.value++
    })
  }

  // Create new server diary linked to an existing visit
  if (current.source === 'new' && current.visitId && auth.member) {
    return run(async active => {
      const result = await auth.request(`/visits/${current.visitId}/records`, {
        method: 'POST',
        body: { title, content, contentFormat: 'MARKDOWN', visibility: current.visibility },
      })
      if (current.initialPhotoUrl?.trim() && isSafeImageUrl(current.initialPhotoUrl.trim())) {
        await auth.request(`/records/${result.recordId}/photos`, {
          method: 'POST',
          body: { imageUrl: current.initialPhotoUrl.trim(), displayOrder: 0 },
        }).catch(() => {})
      }
      if (!active()) return
      draft.value = null
      page.value = 0
      await router.push({ path: '/records', query: { recordId: result.recordId } })
      showNoticeToast('새 여행 일기를 저장했어요.')
      refresh.value++
    })
  }

  // Create new standalone free server diary (POST /records without visitId)
  if (current.source === 'new' && !current.visitId && auth.member) {
    return run(async active => {
      const result = await auth.request('/records', {
        method: 'POST',
        body: {
          title,
          content,
          contentFormat: 'MARKDOWN',
          visibility: current.visibility || 'PRIVATE',
        },
      })
      if (current.initialPhotoUrl?.trim() && isSafeImageUrl(current.initialPhotoUrl.trim())) {
        await auth.request(`/records/${result.recordId}/photos`, {
          method: 'POST',
          body: { imageUrl: current.initialPhotoUrl.trim(), displayOrder: 0 },
        }).catch(() => {})
      }
      if (!active()) return
      draft.value = null
      page.value = 0
      await router.push({ path: '/records', query: { recordId: result.recordId } })
      showNoticeToast('새 여행 일기를 저장했어요.')
      refresh.value++
    })
  }

  // Create or edit local standalone diary
  const now = new Date().toISOString()
  if (current.source === 'local' && current.diaryId) {
    const updated = localDiaries.value.map(item =>
      item.diaryId === current.diaryId
        ? {
            ...item,
            title,
            content,
            attractionName: current.attractionName.trim() || '자유 여행 일기',
            visibility: current.visibility,
            updatedAt: now,
          }
        : item,
    )
    if (!saveLocalDiaries(updated)) {
      actionError.value = '브라우저 저장 공간에 일기를 저장하지 못했어요.'
      return
    }
    draft.value = null
    showNoticeToast('여행 일기를 수정했어요.')
    return
  }

  const newDiaryId = typeof crypto !== 'undefined' && crypto.randomUUID
    ? crypto.randomUUID()
    : 'diary-' + Date.now()
  const photos = []
  if (current.initialPhotoUrl?.trim() && isWebUrl(current.initialPhotoUrl.trim())) {
    photos.push({ photoId: 'p-' + Date.now(), imageUrl: current.initialPhotoUrl.trim(), displayOrder: 0 })
  }
  const newItem = {
    diaryId: newDiaryId,
    attractionName: current.attractionName.trim() || '자유 여행 일기',
    title,
    content,
    visibility: current.visibility,
    createdAt: now,
    updatedAt: now,
    photos,
  }
  if (!saveLocalDiaries([newItem, ...localDiaries.value])) {
    actionError.value = '브라우저 저장 공간에 일기를 저장하지 못했어요.'
    return
  }
  draft.value = null
  showNoticeToast('새 여행 일기를 저장했어요.')
  router.push({ path: '/records', query: { diaryId: newDiaryId } })
}

function deleteDiary() {
  const item = currentDiary.value
  if (!item || !item.editable) return
  if (!window.confirm('이 여행 일기를 삭제할까요?')) return

  if (item.source === 'server') {
    const id = item.recordId
    return run(async active => {
      await auth.request('/records/' + id, { method: 'DELETE' })
      if (!active()) return
      await router.replace('/records')
      showNoticeToast('여행 일기를 삭제했어요.')
      refresh.value++
    })
  }

  const remaining = localDiaries.value.filter(entry => entry.diaryId !== item.diaryId)
  if (!saveLocalDiaries(remaining)) {
    actionError.value = '일기를 삭제하지 못했어요.'
    return
  }
  router.replace('/records')
  showNoticeToast('여행 일기를 삭제했어요.')
}

function photoAction(photoId) {
  const item = currentDiary.value
  if (!item || !item.editable) return
  if (photoId && !window.confirm('이 사진을 삭제할까요?')) return

  if (item.source === 'server') {
    return run(async active => {
      const path = `/records/${item.recordId}/photos`
      if (photoId) {
        await auth.request(path + '/' + photoId, { method: 'DELETE' })
      } else {
        if (!isSafeImageUrl(photoUrl.value.trim())) throw new Error('유효한 이미지 주소를 입력해 주세요.')
        await auth.request(path, {
          method: 'POST',
          body: { imageUrl: photoUrl.value.trim(), displayOrder: (item.photos || []).length },
        })
      }
      if (!active()) return
      photoUrl.value = ''
      refresh.value++
    })
  }

  // Local diary photo CRUD
  if (!photoId && !isSafeImageUrl(photoUrl.value.trim())) {
    actionError.value = '유효한 이미지 주소를 입력해 주세요.'
    return
  }
  const updated = localDiaries.value.map(entry => {
    if (entry.diaryId !== item.diaryId) return entry
    const currentPhotos = Array.isArray(entry.photos) ? entry.photos : []
    const nextPhotos = photoId
      ? currentPhotos.filter(p => p.photoId !== photoId)
      : [...currentPhotos, { photoId: 'p-' + Date.now(), imageUrl: photoUrl.value.trim(), displayOrder: currentPhotos.length }]
    return { ...entry, photos: nextPhotos, updatedAt: new Date().toISOString() }
  })
  saveLocalDiaries(updated)
  photoUrl.value = ''
  actionError.value = ''
}
</script>

<template>
  <div class="os-app diary-app">
    <!-- Top Diary Toolbar -->
    <header class="os-toolbar diary-toolbar">
      <div class="diary-brand">
        <OsIcon name="records" :size="18" />
        <strong>여행 일기</strong>
        <span class="os-badge os-badge--blue os-mono">{{ combinedDiaries.length }}편</span>
      </div>

      <span class="os-toolbar__spacer" />

      <RouterLink v-if="recordId || localDiaryId" class="os-btn os-btn--sm" to="/records">
        <OsIcon name="back" :size="13" />
        <span>일기 목록</span>
      </RouterLink>

      <button
        v-if="!draft"
        type="button"
        class="os-btn os-btn--lime os-btn--sm"
        :disabled="busy"
        @click="openNewDiary"
      >
        <OsIcon name="edit" :size="13" />
        <span>새 일기 쓰기</span>
      </button>

      <button
        type="button"
        class="os-btn os-btn--sm"
        :disabled="busy || loading"
        title="새로고침"
        @click="refresh++"
      >
        <OsIcon name="refresh" :size="13" />
        <span>새로고침</span>
      </button>
    </header>

    <!-- Feedback Banner (busy / error only) -->
    <div v-if="busy || actionError" class="diary-feedback">
      <p v-if="busy" class="os-alert os-alert--info" role="status">요청을 처리하는 중이에요.</p>
      <p v-if="actionError" class="os-alert" role="alert">{{ actionError }}</p>
    </div>

    <!-- Transient Toast Popup for Save/Edit/Delete Notices -->
    <Transition name="diary-toast-fade">
      <div v-if="notice" class="diary-toast" role="status" aria-live="polite">
        <OsIcon name="check" :size="14" />
        <span>{{ notice }}</span>
      </div>
    </Transition>

    <main class="os-content diary-main">
      <!-- Create / Edit Diary Composer -->
      <section v-if="draft" class="os-panel diary-composer" aria-label="여행 일기 작성">
        <div class="diary-section-head">
          <div>
            <span class="os-kicker">{{ draft.source === 'new' ? 'NEW DIARY' : 'EDIT DIARY' }}</span>
            <h2 class="os-heading">{{ draft.source === 'new' ? '새 여행 일기 쓰기' : '여행 일기 수정' }}</h2>
          </div>
          <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="busy" aria-label="작성 닫기" @click="draft = null">
            <OsIcon name="close" :size="14" />
          </button>
        </div>

        <form class="diary-form" @submit.prevent="saveDiary">
          <fieldset class="os-group diary-form-fields">
            <legend>일기 내용</legend>

            <label v-if="draft.source === 'new' && auth.member && writableVisits.length" class="os-field">
              <span>방문 기록 연결 (선택)</span>
              <select v-model="draft.visitId" class="os-select" :disabled="busy">
                <option value="">자유 여행 일기로 저장</option>
                <option v-for="v in writableVisits" :key="v.visitId" :value="String(v.visitId)">
                  {{ v.attractionName }} ({{ format(v.visitedAt) }})
                </option>
              </select>
            </label>

            <div v-if="draft.source === 'new' && draft.visitId" class="diary-ai-box os-well">
              <label class="os-field">
                <span>AI 초안에 사용할 방문 메모 (선택)</span>
                <textarea
                  v-model="draft.memo"
                  class="os-textarea"
                  rows="2"
                  maxlength="2000"
                  placeholder="인상 깊었던 풍경이나 먹었던 음식을 짧게 적으면 AI가 일기 초안을 만들어 드려요."
                  :readonly="busy"
                />
              </label>
              <button
                type="button"
                class="os-btn os-btn--lime os-btn--sm"
                :disabled="busy || !draft.memo?.trim()"
                @click="generateAiDraft"
              >
                <OsIcon name="sparkle" :size="13" />
                <span>AI 초안 작성</span>
              </button>
            </div>

            <div class="diary-meta-grid">
              <label v-if="draft.source === 'new' && !draft.visitId || draft.source === 'local'" class="os-field">
                <span>여행지 / 장소</span>
                <input
                  v-model="draft.attractionName"
                  class="os-input"
                  maxlength="100"
                  :readonly="busy"
                  placeholder="예: 제주 성산일출봉, 강릉 안목해변"
                >
              </label>

              <label class="os-field diary-vis-field">
                <span>공개 범위</span>
                <select v-model="draft.visibility" class="os-select" :disabled="busy">
                  <option value="PRIVATE">나만 보기</option>
                  <option value="PUBLIC">공개</option>
                </select>
              </label>
            </div>

            <p
              v-if="draft.visibility === 'PUBLIC' && String(draft.content || '').includes('/api/v1/media/private/')"
              class="os-alert os-alert--info"
              role="status"
            >
              비공개로 업로드된 사진은 공개 일기로 전환해도 다른 사용자에게 보이지 않아요. 공개 상태에서 사진을 다시 올려 교체해 주세요.
            </p>

            <NotionBlogEditor
              v-model="draft.content"
              v-model:title="draft.title"
              v-model:images-value="draft.images"
              :visibility="draft.visibility"
              title-placeholder="여행 일기 제목을 입력하세요"
              body-placeholder="그날의 여행 이야기와 느낌을 자유롭게 기록해 보세요... (이미지 복사·붙여넣기 및 드래그 지원)"
              :disabled="busy"
            />
          </fieldset>

          <div class="diary-form-actions">
            <button type="submit" class="os-btn os-btn--primary" :disabled="busy">
              <OsIcon name="check" :size="14" />
              <span>일기 저장</span>
            </button>
            <button type="button" class="os-btn" :disabled="busy" @click="draft = null">취소</button>
          </div>
        </form>
      </section>

      <!-- Single Diary Reader -->
      <section v-else-if="recordId || localDiaryId" class="os-panel diary-detail">
        <div class="diary-detail-bar">
          <RouterLink class="os-btn os-btn--sm" to="/records">
            <OsIcon name="back" :size="13" />
            <span>일기 목록</span>
          </RouterLink>
          <span class="os-toolbar__spacer" />
          <template v-if="currentDiary?.editable">
            <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="openEditDiary">
              <OsIcon name="edit" :size="13" />
              <span>일기 수정</span>
            </button>
            <button type="button" class="os-btn os-btn--danger os-btn--sm" :disabled="busy" @click="deleteDiary">
              <OsIcon name="trash" :size="13" />
              <span>일기 삭제</span>
            </button>
          </template>
        </div>

        <p v-if="recordError" class="os-alert" role="alert">{{ recordError }}</p>
        <div v-else-if="recordId && !record" class="os-empty" role="status">
          <OsIcon name="records" :size="36" />
          <p>일기를 불러오는 중이에요.</p>
        </div>
        <div v-else-if="!currentDiary" class="os-empty">
          <OsPixelSprites kind="ghost" :size="44" />
          <p>해당 여행 일기를 찾을 수 없어요.</p>
          <RouterLink class="os-btn os-btn--sm" to="/records">목록으로 돌아가기</RouterLink>
        </div>
        <template v-else>
          <div class="diary-detail-head">
            <div class="diary-detail-badges">
              <span class="os-badge os-badge--blue">{{ currentDiary.attractionName || '여행 일기' }}</span>
              <span class="os-badge" :class="currentDiary.visibility === 'PUBLIC' ? 'os-badge--green' : ''">
                {{ currentDiary.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}
              </span>
              <span class="os-mono os-meta">{{ format(currentDiary.createdAt) }}</span>
            </div>
            <h1 class="os-title">{{ currentDiary.title }}</h1>
          </div>

          <div class="os-well diary-body-well diary-blog-body">
            <p v-if="currentDiary.contentFormat === 'PLAIN_TEXT'" class="diary-content">{{ currentDiary.content }}</p>
            <template v-else v-for="(blk, idx) in renderedDiaryBlocks" :key="'db-' + idx">
              <h3 v-if="blk.type === 'heading'" class="diary-blog-h3" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</h3>
              <div v-else-if="blk.type === 'callout'" class="diary-blog-callout" :class="`is-text-${blk.align || 'left'}`">
                <span aria-hidden="true">💡</span>
                <p>{{ blk.text }}</p>
              </div>
              <blockquote v-else-if="blk.type === 'quote'" class="diary-blog-quote" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</blockquote>
              <ul v-else-if="blk.type === 'checklist'" class="diary-blog-checklist" :class="`is-text-${blk.align || 'left'}`">
                <li v-for="(ci, ciIdx) in blk.items" :key="ciIdx">
                  <input type="checkbox" :checked="ci.checked" disabled>
                  <span>{{ ci.text }}</span>
                </li>
              </ul>
              <ul v-else-if="blk.type === 'bullets'" class="diary-blog-list" :class="`is-text-${blk.align || 'left'}`">
                <li v-for="(li, liIdx) in blk.items" :key="liIdx">{{ li }}</li>
              </ul>
              <hr v-else-if="blk.type === 'divider'" class="diary-blog-divider">
              <figure
                v-else-if="blk.type === 'image'"
                class="diary-blog-figure"
                :class="`is-align-${blk.align || 'left'}`"
                :style="blk.widthPct ? { width: blk.widthPct + '%' } : undefined"
              >
                <img :src="displayDiaryImageUrl(blk.url)" :alt="blk.caption || '여행 일기 사진'" loading="lazy">
                <figcaption v-if="blk.caption && blk.caption !== '사진 설명'">{{ blk.caption }}</figcaption>
              </figure>
              <p v-else class="diary-content" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</p>
            </template>
          </div>

          <!-- Photo Album -->
          <section v-if="validPhotos.length" class="diary-photos">
            <span class="os-kicker">PHOTO ALBUM ({{ validPhotos.length }})</span>

            <div class="diary-photo-grid">
              <figure v-for="photo in validPhotos" :key="photo.photoId" class="os-panel diary-photo-card">
                <div class="diary-photo-frame">
                  <img :src="displayDiaryImageUrl(photo.imageUrl)" alt="여행 일기 사진" loading="lazy">
                </div>
                <figcaption v-if="currentDiary.editable" class="diary-photo-foot">
                  <button type="button" class="os-btn os-btn--danger os-btn--sm" :disabled="busy" @click="photoAction(photo.photoId)">
                    <OsIcon name="trash" :size="12" />
                    <span>사진 삭제</span>
                  </button>
                </figcaption>
              </figure>
            </div>
          </section>
        </template>
      </section>

      <!-- Diary List View -->
      <section v-else class="diary-browser" aria-label="내 여행 일기 목록">
        <div v-if="loading" class="os-empty os-panel" role="status">
          <OsIcon name="records" :size="36" />
          <p>여행 일기를 불러오는 중이에요.</p>
        </div>

        <div v-else-if="listError && !combinedDiaries.length" class="os-alert" role="alert">
          <span>{{ listError }}</span>
          <button type="button" class="os-btn os-btn--sm" @click="refresh++">다시 시도</button>
        </div>

        <div v-else-if="!combinedDiaries.length" class="os-empty os-panel">
          <OsPixelSprites kind="ghost" :size="44" />
          <p>아직 작성한 여행 일기가 없어요.</p>
          <button type="button" class="os-btn os-btn--primary" @click="openNewDiary">
            <OsIcon name="edit" :size="14" />
            <span>첫 여행 일기 쓰기</span>
          </button>
        </div>

        <div v-else class="diary-grid">
          <RouterLink
            v-for="item in combinedDiaries"
            :key="item.key"
            class="os-panel diary-card"
            :to="item.source === 'server'
              ? { path: '/records', query: { recordId: item.recordId } }
              : { path: '/records', query: { diaryId: item.diaryId } }"
          >
            <div class="diary-card__top">
              <span class="os-badge os-badge--blue">{{ item.placeName }}</span>
              <span class="os-badge" :class="item.visibility === 'PUBLIC' ? 'os-badge--green' : ''">
                {{ item.visibility === 'PUBLIC' ? '공개' : '나만 보기' }}
              </span>
            </div>
            <h2 class="diary-card__title">{{ item.title }}</h2>
            <p class="os-meta os-mono diary-card__date">{{ format(item.createdAt) }}</p>
          </RouterLink>
        </div>

        <nav v-if="serverList && (page > 0 || serverList.hasNext)" class="diary-pager" aria-label="여행 일기 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">이전</button>
          <span class="os-mono os-meta">{{ page + 1 }} 페이지</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!serverList.hasNext" @click="page++">다음</button>
        </nav>
      </section>
    </main>

    <footer class="os-statusbar">
      <span>여행 일기</span>
      <span class="os-mono">총 {{ combinedDiaries.length }}편</span>
    </footer>
  </div>
</template>

<style scoped>
.diary-app {
  background: var(--os-paper);
}

.diary-brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.diary-feedback {
  padding: 8px 14px 0;
  display: grid;
  gap: 6px;
}

.diary-toast {
  position: fixed;
  left: 50%;
  bottom: calc(var(--os-taskbar-h, 46px) + 22px);
  transform: translateX(-50%);
  z-index: 680;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 9px 16px;
  border: 1.5px solid #1d4ed8;
  border-radius: 999px;
  background: rgba(17, 34, 71, 0.94);
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 700;
  box-shadow: 0 12px 26px -8px rgba(17, 34, 71, 0.42);
  pointer-events: none;
}

.diary-toast-fade-enter-active,
.diary-toast-fade-leave-active {
  transition: opacity 220ms ease, transform 240ms cubic-bezier(0.22, 1, 0.36, 1);
}

.diary-toast-fade-enter-from,
.diary-toast-fade-leave-to {
  opacity: 0;
  transform: translate(-50%, 10px) scale(0.96);
}

.diary-main {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-bottom: 28px;
}

.diary-main > * {
  flex-shrink: 0;
}

.diary-meta-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 180px;
  gap: 10px;
  align-items: end;
}

.diary-composer,
.diary-detail {
  padding: 16px;
  display: grid;
  gap: 14px;
}

.diary-section-head,
.diary-detail-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.diary-form {
  display: grid;
  gap: 12px;
}

.diary-form-fields {
  display: grid;
  gap: 12px;
}

.diary-ai-box {
  padding: 10px 12px;
  display: grid;
  gap: 8px;
  justify-items: start;
}

.diary-vis-field {
  max-width: 220px;
}

.diary-form-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.diary-detail-head {
  display: grid;
  gap: 8px;
}

.diary-detail-badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.diary-body-well {
  padding: 18px 20px;
}

.diary-blog-body {
  display: grid;
  gap: 12px;
}

.diary-blog-h3 {
  font-size: 17px;
  font-weight: 800;
  color: var(--os-blue-700);
  margin-top: 4px;
}

.diary-blog-callout {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 14px;
  border: 1px solid var(--os-lime-border);
  border-radius: 8px;
  background: var(--os-lime-soft);
  color: var(--os-ink);
  font-weight: 600;
}

.diary-blog-quote {
  margin: 0;
  padding: 8px 14px;
  border-left: 3.5px solid var(--os-blue-500);
  border-radius: 0 6px 6px 0;
  background: var(--os-sky-25);
  color: var(--os-ink-2);
  font-style: italic;
}

.diary-blog-list {
  margin: 0;
  padding-left: 20px;
  display: grid;
  gap: 4px;
  color: var(--os-ink);
}

.diary-blog-divider {
  border: 0;
  border-top: 1.5px solid var(--os-line);
  margin: 4px 0;
}

.diary-blog-figure {
  margin: 0;
  display: grid;
  gap: 6px;
  max-width: 100%;
  width: min(560px, 100%);
}

.diary-blog-figure.is-align-left {
  margin-left: 0;
  margin-right: auto;
}

.diary-blog-figure.is-align-center {
  margin-left: auto;
  margin-right: auto;
}

.diary-blog-figure.is-align-right {
  margin-left: auto;
  margin-right: 0;
}

.diary-blog-figure img {
  width: 100%;
  height: auto;
  max-height: 480px;
  object-fit: contain;
  border-radius: 8px;
  border: 1px solid var(--os-line);
  background: #f8fbff;
}

.diary-blog-figure figcaption {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.diary-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.75;
  color: var(--os-ink);
}

.is-text-left {
  text-align: left;
}

.is-text-center {
  text-align: center;
}

.is-text-right {
  text-align: right;
}

.diary-blog-callout.is-text-center {
  justify-content: center;
}

.diary-blog-callout.is-text-right {
  justify-content: flex-end;
}

.diary-blog-list.is-text-center,
.diary-blog-list.is-text-right {
  list-style-position: inside;
  padding-left: 0;
}

.diary-blog-quote.is-text-right {
  border-left: 0;
  border-right: 3.5px solid var(--os-blue-500);
  border-radius: 6px 0 0 6px;
}

.diary-photos {
  display: grid;
  gap: 10px;
}

.diary-photo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 10px;
}

.diary-photo-card {
  margin: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.diary-photo-frame {
  aspect-ratio: 4 / 3;
  background: var(--os-sky-50);
  overflow: hidden;
}

.diary-photo-frame img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.diary-photo-foot {
  padding: 6px 8px;
  display: flex;
  justify-content: flex-end;
  border-top: 1px solid var(--os-line-soft);
}

.diary-photo-form {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.diary-photo-form .os-input {
  flex: 1 1 220px;
}

.diary-browser {
  display: grid;
  gap: 14px;
}

.diary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.diary-card {
  display: grid;
  align-content: start;
  gap: 8px;
  padding: 14px;
  color: var(--os-ink);
  text-decoration: none;
  transition: border-color var(--os-fast), background var(--os-fast), transform var(--os-fast);
}

.diary-card:hover {
  border-color: var(--os-blue-500);
  background: var(--os-sky-25);
  transform: translateY(-2px);
  text-decoration: none;
}

.diary-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  flex-wrap: wrap;
}

.diary-card__title {
  font-size: var(--os-text-md);
  color: var(--os-ink);
  line-height: 1.4;
}

.diary-card__date {
  font-size: var(--os-text-xs);
}

.diary-pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

@media (max-width: 600px) {
  .diary-grid {
    grid-template-columns: 1fr;
  }
}
</style>
