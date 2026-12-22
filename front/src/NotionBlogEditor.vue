<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import OsIcon from './os/OsIcon.vue'
import { useAuth } from './stores/auth'

const auth = useAuth()

const MAX_IMAGE_BYTES = 5 * 1024 * 1024
const ALLOWED_IMAGE_TYPES = new Set(['image/jpeg', 'image/png', 'image/gif'])
const ALLOWED_IMAGE_EXT = /\.(jpe?g|png|gif)$/i

const props = defineProps({
  modelValue: { type: String, default: '' },
  imagesValue: { type: String, default: '' },
  title: { type: String, default: '' },
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'update:imagesValue', 'update:title'])

const formatTools = [
  { type: 'heading', label: '소제목', hint: '소제목 삽입 (##)' },
  { type: 'image', label: '사진 삽입', hint: '사진 삽입 (내 컴퓨터에서 찾기 또는 이미지 주소)' },
  { type: 'callout', label: '여행 팁', hint: '여행 팁 강조 박스 삽입' },
  { type: 'quote', label: '인용구', hint: '인용구 삽입' },
  { type: 'bullet', label: '글머리 목록', hint: '글머리 목록 삽입' },
  { type: 'divider', label: '구분선', hint: '구분선 삽입' },
]

function isWebUrl(value) {
  try {
    return ['http:', 'https:'].includes(new URL(String(value || '').trim()).protocol)
  } catch {
    return false
  }
}

function isSafeImageUrl(value) {
  const raw = String(value || '').trim()
  if (!raw || raw.length > 500 || /[\s<>"'`]/.test(raw)) return false
  if (raw.startsWith('/')) {
    return !raw.startsWith('//') && !raw.includes('..')
  }
  return isWebUrl(raw)
}

function parseInlineImages(content) {
  const list = []
  const lines = String(content || '').split('\n')
  for (let i = 0; i < lines.length; i++) {
    const match = lines[i].trimEnd().match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (match && isSafeImageUrl(match[2])) {
      list.push({ caption: match[1] || '사진 설명', url: match[2], lineIndex: i })
    }
  }
  return list
}

const bodyText = ref(String(props.modelValue || ''))
const extraImageUrls = ref(
  String(props.imagesValue || '')
    .split('\n')
    .map(u => u.trim())
    .filter(u => isWebUrl(u)),
)
const bodyTextareaRef = ref(null)
const quickFileInput = ref(null)
const uploading = ref(false)
const uploadError = ref('')
const showImageUrlBar = ref(false)
const imageUrlDraft = ref('')
const imageCaptionDraft = ref('')
const bodyHeight = ref(300)
const isResizingBody = ref(false)
let resizeStartY = 0
let resizeOriginHeight = 300
let internalSync = false

const previewImages = computed(() => {
  const inline = parseInlineImages(bodyText.value)
  const seen = new Set(inline.map(item => item.url))
  const combined = [...inline]
  for (const url of extraImageUrls.value) {
    if (isSafeImageUrl(url) && !seen.has(url)) {
      seen.add(url)
      combined.push({ caption: '첨부 사진', url, lineIndex: -1 })
    }
  }
  return combined
})

function collectWebImages(content, extras) {
  const urls = []
  const seen = new Set()
  for (const item of parseInlineImages(content)) {
    if (isWebUrl(item.url) && !seen.has(item.url) && urls.length < 10) {
      seen.add(item.url)
      urls.push(item.url)
    }
  }
  for (const url of extras) {
    if (isWebUrl(url) && !seen.has(url) && urls.length < 10) {
      seen.add(url)
      urls.push(url)
    }
  }
  return urls.join('\n')
}

function syncUp() {
  internalSync = true
  emit('update:modelValue', bodyText.value)
  emit('update:imagesValue', collectWebImages(bodyText.value, extraImageUrls.value))
  nextTick(() => {
    internalSync = false
  })
}

watch(bodyText, syncUp)

watch(() => props.modelValue, nextVal => {
  if (internalSync) return
  const normalized = String(nextVal || '')
  if (normalized !== bodyText.value) {
    bodyText.value = normalized
  }
})

watch(() => props.imagesValue, nextVal => {
  if (internalSync) return
  const inlineSet = new Set(parseInlineImages(bodyText.value).map(item => item.url))
  extraImageUrls.value = String(nextVal || '')
    .split('\n')
    .map(u => u.trim())
    .filter(u => isWebUrl(u) && !inlineSet.has(u))
})

function onResizePointerMove(event) {
  if (!isResizingBody.value) return
  const next = resizeOriginHeight + (event.clientY - resizeStartY)
  bodyHeight.value = Math.round(Math.max(160, Math.min(920, next)))
}

function stopBodyResize() {
  if (!isResizingBody.value) return
  isResizingBody.value = false
  window.removeEventListener('pointermove', onResizePointerMove)
  window.removeEventListener('pointerup', stopBodyResize)
  window.removeEventListener('pointercancel', stopBodyResize)
}

function startBodyResize(event) {
  if (props.disabled) return
  event.preventDefault()
  isResizingBody.value = true
  resizeStartY = event.clientY
  resizeOriginHeight = bodyTextareaRef.value?.getBoundingClientRect().height || bodyHeight.value
  window.addEventListener('pointermove', onResizePointerMove)
  window.addEventListener('pointerup', stopBodyResize)
  window.addEventListener('pointercancel', stopBodyResize)
}

function resetBodyHeight() {
  bodyHeight.value = 300
}

function insertAtCursor(snippet, moveOffset = null) {
  const el = bodyTextareaRef.value
  const current = bodyText.value
  const start = el ? el.selectionStart : current.length
  const end = el ? el.selectionEnd : current.length
  const before = current.slice(0, start)
  const after = current.slice(end)
  bodyText.value = before + snippet + after
  const cursorPos = start + (moveOffset == null ? snippet.length : moveOffset)
  nextTick(() => {
    if (bodyTextareaRef.value) {
      bodyTextareaRef.value.focus()
      bodyTextareaRef.value.setSelectionRange(cursorPos, cursorPos)
    }
  })
}

function insertLineSyntax(prefix) {
  const el = bodyTextareaRef.value
  const current = bodyText.value
  const start = el ? el.selectionStart : current.length
  const end = el ? el.selectionEnd : current.length
  const before = current.slice(0, start)
  const selected = current.slice(start, end)
  const after = current.slice(end)

  if (selected) {
    const formatted = selected
      .split('\n')
      .map(line => (line.trim() ? `${prefix}${line}` : line))
      .join('\n')
    const needsLeadingNewline = before.length > 0 && !before.endsWith('\n')
    const chunk = (needsLeadingNewline ? '\n' : '') + formatted
    bodyText.value = before + chunk + after
    const pos = before.length + chunk.length
    nextTick(() => {
      if (bodyTextareaRef.value) {
        bodyTextareaRef.value.focus()
        bodyTextareaRef.value.setSelectionRange(pos, pos)
      }
    })
    return
  }

  const lineStart = before.lastIndexOf('\n') + 1
  const currentLineBeforeCursor = before.slice(lineStart)
  const needsNewline = currentLineBeforeCursor.trim().length > 0
  const snippet = (needsNewline ? '\n' : '') + prefix
  insertAtCursor(snippet)
}

function applyTool(type) {
  if (props.disabled || uploading.value) return
  uploadError.value = ''
  if (type === 'image') {
    showImageUrlBar.value = !showImageUrlBar.value
    return
  }
  if (type === 'heading') return insertLineSyntax('## ')
  if (type === 'callout') return insertLineSyntax('> 💡 ')
  if (type === 'quote') return insertLineSyntax('> ')
  if (type === 'bullet') return insertLineSyntax('- ')
  if (type === 'divider') {
    const current = bodyText.value
    const el = bodyTextareaRef.value
    const start = el ? el.selectionStart : current.length
    const before = current.slice(0, start)
    const leading = !before.trim() ? '' : before.endsWith('\n\n') ? '' : before.endsWith('\n') ? '\n' : '\n\n'
    insertAtCursor(`${leading}---\n\n`)
  }
}

function insertMarkdownImage(url, caption) {
  const safeCaption = String(caption || '').replace(/[\[\]]/g, '').trim() || '사진 설명'
  const current = bodyText.value
  const el = bodyTextareaRef.value
  const start = el ? el.selectionStart : current.length
  const before = current.slice(0, start)
  const leading = !before ? '' : before.endsWith('\n\n') ? '' : before.endsWith('\n') ? '\n' : '\n\n'
  insertAtCursor(`${leading}![${safeCaption}](${url})\n`)
}

function submitImageUrl() {
  const url = imageUrlDraft.value.trim()
  if (!isSafeImageUrl(url)) {
    uploadError.value = '안전한 HTTP 또는 HTTPS 이미지 주소를 입력해 주세요.'
    return
  }
  uploadError.value = ''
  insertMarkdownImage(url, imageCaptionDraft.value)
  imageUrlDraft.value = ''
  imageCaptionDraft.value = ''
  showImageUrlBar.value = false
}

function removePreviewImage(img) {
  if (props.disabled) return
  if (img.lineIndex >= 0) {
    const lines = bodyText.value.split('\n')
    if (lines[img.lineIndex]?.includes(`(${img.url})`)) {
      lines.splice(img.lineIndex, 1)
      bodyText.value = lines.join('\n').replace(/\n{3,}/g, '\n\n').trim()
    }
  }
  extraImageUrls.value = extraImageUrls.value.filter(u => u !== img.url)
  syncUp()
}

function triggerFileUpload() {
  if (props.disabled || uploading.value) return
  uploadError.value = ''
  quickFileInput.value?.click()
}

function validateImageFile(file) {
  if (!file) return '업로드할 사진 파일을 선택해 주세요.'
  const typeOk = file.type ? ALLOWED_IMAGE_TYPES.has(file.type) : ALLOWED_IMAGE_EXT.test(file.name || '')
  if (!typeOk) return 'JPEG, PNG, GIF 형식의 이미지 파일만 업로드할 수 있어요.'
  if (file.size > MAX_IMAGE_BYTES) return '이미지 파일 크기는 최대 5MB까지 업로드할 수 있어요.'
  return ''
}

async function normalizePastedImage(file) {
  if (!file) return null
  const extFromType = { 'image/jpeg': 'jpg', 'image/png': 'png', 'image/gif': 'gif' }
  if (ALLOWED_IMAGE_TYPES.has(file.type)) {
    if (file.name) return file
    const ext = extFromType[file.type] || 'png'
    return new File([file], `pasted-image.${ext}`, { type: file.type })
  }
  if (file.type?.startsWith('image/') && typeof createImageBitmap === 'function' && typeof document !== 'undefined') {
    try {
      const bitmap = await createImageBitmap(file)
      const canvas = document.createElement('canvas')
      canvas.width = bitmap.width
      canvas.height = bitmap.height
      const ctx = canvas.getContext('2d')
      if (ctx) {
        ctx.drawImage(bitmap, 0, 0)
        const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/png'))
        bitmap.close?.()
        if (blob) {
          const baseName = String(file.name || 'pasted-image').replace(/\.[^.]+$/, '') || 'pasted-image'
          return new File([blob], `${baseName}.png`, { type: 'image/png' })
        }
      }
    } catch {
      // Fall back to regular validation message
    }
  }
  return file
}

async function uploadImageFile(file) {
  if (props.disabled || uploading.value || !file) return
  const normalized = await normalizePastedImage(file)
  const validationError = validateImageFile(normalized)
  if (validationError) {
    uploadError.value = validationError
    return
  }

  uploading.value = true
  uploadError.value = ''
  try {
    const formData = new FormData()
    formData.append('file', normalized)
    formData.append('visibility', 'PUBLIC')
    const data = await auth.request('/media/images', { method: 'POST', body: formData })
    const uploadedUrl = String(data?.url || '').trim()
    if (!isSafeImageUrl(uploadedUrl)) {
      throw new Error('올바르지 않은 이미지 주소가 반환되었습니다.')
    }
    const defaultCaption = String(normalized.name || '').replace(/\.[^.]+$/, '').replace(/[\[\]]/g, '').trim() || '사진 설명'
    insertMarkdownImage(uploadedUrl, defaultCaption)
    showImageUrlBar.value = false
  } catch (cause) {
    uploadError.value = cause.message || '사진 업로드에 실패했어요.'
  } finally {
    uploading.value = false
  }
}

async function handleImageFileSelected(event) {
  const input = event.target
  const file = input?.files?.[0]
  if (input) input.value = ''
  if (!file) return
  await uploadImageFile(file)
}

function extractClipboardImageFile(clipboardData) {
  const items = Array.from(clipboardData?.items || [])
  for (const item of items) {
    if (item.kind === 'file' && item.type?.startsWith('image/')) {
      const f = item.getAsFile?.()
      if (f) return f
    }
  }
  const files = Array.from(clipboardData?.files || [])
  return files.find(f => f.type?.startsWith('image/') || ALLOWED_IMAGE_EXT.test(f.name || '')) || null
}

function onBodyPaste(event) {
  if (props.disabled) return
  const clipboard = event.clipboardData
  if (!clipboard) return

  const pastedFile = extractClipboardImageFile(clipboard)
  if (pastedFile) {
    event.preventDefault()
    uploadImageFile(pastedFile)
    return
  }

  const pastedText = clipboard.getData?.('text/plain')?.trim() || clipboard.getData?.('text')?.trim() || ''
  if (isWebUrl(pastedText) && /\.(png|jpe?g|gif|webp|avif|svg)(\?.*)?$/i.test(pastedText)) {
    event.preventDefault()
    insertMarkdownImage(pastedText, '사진 설명')
    return
  }

  if (!pastedText) {
    const html = clipboard.getData?.('text/html') || ''
    const imgMatch = html.match(/<img[^>]+src=["'](https?:\/\/[^"'\s]+)["']/i)
    if (imgMatch && isSafeImageUrl(imgMatch[1])) {
      event.preventDefault()
      insertMarkdownImage(imgMatch[1], '사진 설명')
    }
  }
}

function onBodyDrop(event) {
  if (props.disabled) return
  const files = Array.from(event.dataTransfer?.files || [])
  const imageFile = files.find(f => f.type?.startsWith('image/') || ALLOWED_IMAGE_EXT.test(f.name || ''))
  if (imageFile) {
    event.preventDefault()
    uploadImageFile(imageFile)
  }
}

onBeforeUnmount(() => {
  stopBodyResize()
})
</script>

<template>
  <div class="nb-editor">
    <!-- Intuitive Icon-Only Toolbar -->
    <div class="nb-toolbar" role="toolbar" aria-label="본문 서식 및 미디어 도구">
      <span class="os-kicker nb-toolbar__label">BLOCKS</span>

      <div class="nb-toolbar__actions">
        <!-- Photo File Upload Icon Button -->
        <button
          type="button"
          class="os-btn os-btn--lime os-btn--sm nb-icon-btn"
          :disabled="disabled || uploading"
          title="내 컴퓨터에서 사진 찾아 업로드 (JPEG·PNG·GIF, 최대 5MB)"
          aria-label="사진 파일 업로드"
          @click="triggerFileUpload"
        >
          <svg v-if="uploading" class="nb-svg nb-svg--spin" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true">
            <path d="M15 9a6 6 0 1 1-1.76-4.24" />
          </svg>
          <svg v-else class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="2.2" y="3.2" width="11.2" height="10.2" rx="1.8" />
            <circle cx="5.7" cy="6.6" r="1.1" fill="currentColor" stroke="none" />
            <path d="m2.8 11.4 2.8-2.6 2.3 2.1 1.7-1.5 2.4 2.4" />
            <path d="M14.5 16v-4.8M12.6 13.1l1.9-1.9 1.9 1.9" />
          </svg>
        </button>

        <span class="nb-toolbar__sep" aria-hidden="true" />

        <!-- Formatting & Media Icon Buttons -->
        <button
          v-for="tool in formatTools"
          :key="tool.type"
          type="button"
          class="os-btn os-btn--sm nb-icon-btn"
          :class="{ 'is-active': tool.type === 'image' && showImageUrlBar }"
          :disabled="disabled || uploading"
          :title="tool.hint"
          :aria-label="tool.label"
          @click="applyTool(tool.type)"
        >
          <!-- Heading (H2) -->
          <svg v-if="tool.type === 'heading'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M3 4v10M9.5 4v10M3 9h6.5" />
            <path d="M12.2 10.6c0-1 .8-1.6 1.7-1.6 1 0 1.6.6 1.6 1.4 0 .7-.4 1.2-1.2 1.8L12 14h3.6" stroke-width="1.5" />
          </svg>

          <!-- Image Insert (File or URL) -->
          <svg v-else-if="tool.type === 'image'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="2.2" y="3.2" width="13.6" height="11.6" rx="1.8" />
            <circle cx="6.2" cy="7" r="1.2" fill="currentColor" stroke="none" />
            <path d="m3 12.8 3.6-3.4 2.7 2.5 2.1-1.9 3.6 3.2" />
          </svg>

          <!-- Travel Tip / Callout (Lightbulb) -->
          <svg v-else-if="tool.type === 'callout'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M9 2.2a4.6 4.6 0 0 0-2.6 8.4c.5.4.8 1 .8 1.6v.4h3.6v-.4c0-.6.3-1.2.8-1.6A4.6 4.6 0 0 0 9 2.2Z" />
            <path d="M7.2 14.6h3.6M7.9 16.4h2.2" />
          </svg>

          <!-- Quote -->
          <svg v-else-if="tool.type === 'quote'" class="nb-svg" viewBox="0 0 18 18" fill="currentColor" aria-hidden="true">
            <path d="M3.2 9.4c0-2.6 1.6-4.5 4-5.2l.5 1.3c-1.5.5-2.3 1.5-2.5 2.9H7c.6 0 1 .4 1 1v3.4c0 .6-.4 1-1 1H4.2c-.6 0-1-.4-1-1V9.4Zm6.8 0c0-2.6 1.6-4.5 4-5.2l.5 1.3c-1.5.5-2.3 1.5-2.5 2.9h1.8c.6 0 1 .4 1 1v3.4c0 .6-.4 1-1 1H11c-.6 0-1-.4-1-1V9.4Z" />
          </svg>

          <!-- Bullet List -->
          <svg v-else-if="tool.type === 'bullet'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <circle cx="3.4" cy="4.8" r="1.1" fill="currentColor" stroke="none" />
            <circle cx="3.4" cy="9" r="1.1" fill="currentColor" stroke="none" />
            <circle cx="3.4" cy="13.2" r="1.1" fill="currentColor" stroke="none" />
            <path d="M6.8 4.8h8.2M6.8 9h8.2M6.8 13.2h8.2" />
          </svg>

          <!-- Divider -->
          <svg v-else class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <path d="M4.5 5h9" stroke-opacity="0.35" stroke-width="1.4" />
            <path d="M2.2 9h13.6" stroke-width="2" />
            <path d="M4.5 13h9" stroke-opacity="0.35" stroke-width="1.4" />
          </svg>
        </button>
      </div>

      <input
        ref="quickFileInput"
        type="file"
        class="sr-only"
        accept="image/jpeg,image/png,image/gif,.jpg,.jpeg,.png,.gif"
        aria-label="게시글 사진 파일 선택"
        @change="handleImageFileSelected"
      >
    </div>

    <!-- Image Insert Bar (Browse Computer File or Paste Image URL) -->
    <div v-if="showImageUrlBar" class="nb-url-bar">
      <button
        type="button"
        class="os-btn os-btn--lime os-btn--sm nb-browse-btn"
        :disabled="disabled || uploading"
        @click="triggerFileUpload"
      >
        <OsIcon name="folder" :size="13" />
        <span>{{ uploading ? '업로드 중…' : '내 컴퓨터에서 찾기' }}</span>
      </button>
      <input
        v-model="imageUrlDraft"
        type="text"
        maxlength="500"
        class="os-input nb-url-input"
        :disabled="disabled || uploading"
        placeholder="또는 이미지 주소 입력 (https://...)"
        @keydown.enter.prevent="submitImageUrl"
      >
      <input
        v-model="imageCaptionDraft"
        type="text"
        maxlength="120"
        class="os-input nb-caption-input"
        :disabled="disabled || uploading"
        placeholder="사진 설명 (선택)"
        @keydown.enter.prevent="submitImageUrl"
      >
      <button type="button" class="os-btn os-btn--primary os-btn--sm" :disabled="disabled || uploading" @click="submitImageUrl">
        삽입
      </button>
      <button type="button" class="os-btn os-btn--ghost os-btn--sm" @click="showImageUrlBar = false">
        닫기
      </button>
    </div>

    <p v-if="uploading" class="os-alert os-alert--info" role="status">
      <OsIcon name="sparkle" :size="14" />
      <span>사진을 업로드해 본문에 삽입하는 중이에요…</span>
    </p>

    <p v-if="uploadError" class="os-alert" role="alert">
      <OsIcon name="info" :size="14" />
      <span>{{ uploadError }}</span>
    </p>

    <!-- Free-Writing Clean Document Canvas -->
    <div class="nb-page os-well">
      <input
        :value="title"
        class="nb-title-input"
        type="text"
        maxlength="200"
        required
        :readonly="disabled"
        aria-label="게시글 제목"
        placeholder="제목을 입력하세요..."
        @input="emit('update:title', $event.target.value)"
      >

      <div class="nb-title-rule" aria-hidden="true" />

      <textarea
        ref="bodyTextareaRef"
        v-model="bodyText"
        class="nb-body-textarea"
        :style="{ height: bodyHeight + 'px' }"
        :readonly="disabled"
        aria-label="게시글 본문"
        placeholder="여행 이야기를 자유롭게 작성해 보세요... (이미지 복사·붙여넣기 지원)"
        @paste="onBodyPaste"
        @dragover.prevent
        @drop="onBodyDrop"
      />

      <!-- Attached / Inline Image Previews -->
      <div v-if="previewImages.length" class="nb-image-strip" aria-label="첨부된 사진 미리보기">
        <figure v-for="(img, idx) in previewImages" :key="img.url + '-' + idx" class="nb-image-preview">
          <img :src="img.url" :alt="img.caption || '사진 설명'" loading="lazy">
          <figcaption v-if="img.caption">{{ img.caption }}</figcaption>
          <button
            type="button"
            class="nb-image-remove"
            title="사진 제거"
            aria-label="사진 제거"
            :disabled="disabled"
            @click="removePreviewImage(img)"
          >
            ×
          </button>
        </figure>
      </div>

      <!-- Vertical Drag Resize Handle -->
      <div
        class="nb-resize-handle"
        :class="{ 'is-resizing': isResizingBody }"
        role="separator"
        aria-orientation="horizontal"
        aria-label="본문 입력 영역 높이 조절 (위아래로 드래그)"
        title="위아래로 끌어당겨 본문 높이를 조절하세요 (더블클릭 시 기본 크기)"
        @pointerdown="startBodyResize"
        @dblclick="resetBodyHeight"
      >
        <span class="nb-resize-grip" aria-hidden="true" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.nb-editor {
  display: grid;
  gap: 8px;
}

.nb-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 7px 12px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
}

.nb-toolbar__label {
  margin-right: 4px;
}

.nb-toolbar__actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 10px;
}

.nb-toolbar__sep {
  width: 1px;
  height: 18px;
  margin: 0 2px;
  background: var(--os-line);
}

.nb-icon-btn {
  width: 32px;
  height: 30px;
  min-height: 30px;
  padding: 0;
  display: inline-grid;
  place-items: center;
  border-radius: 7px;
}

.nb-icon-btn.is-active {
  background: var(--os-sky-100);
  border-color: var(--os-blue-400);
  color: var(--os-blue-700);
}

.nb-svg {
  width: 16px;
  height: 16px;
  display: block;
}

.nb-svg--spin {
  animation: nb-spin 0.85s linear infinite;
}

@keyframes nb-spin {
  to { transform: rotate(360deg); }
}

.nb-url-bar {
  display: grid;
  grid-template-columns: auto minmax(0, 1.4fr) minmax(0, 1fr) auto auto;
  gap: 6px;
  align-items: center;
  padding: 8px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: #f7fbff;
}

.nb-browse-btn {
  white-space: nowrap;
}

.nb-url-input,
.nb-caption-input {
  min-height: 30px;
  font-size: 12.5px;
}

.nb-page {
  padding: 18px 20px 14px;
  background: #ffffff;
  display: grid;
  gap: 10px;
}

.nb-title-input {
  width: 100%;
  border: 0 !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 4px 0 !important;
  font-size: 22px;
  font-weight: 800;
  color: var(--os-ink);
  letter-spacing: -0.02em;
}

.nb-title-input:focus {
  box-shadow: none !important;
}

.nb-title-input::placeholder {
  color: #9cb2d4;
}

.nb-title-rule {
  height: 1px;
  background: var(--os-line-soft);
}

.nb-body-textarea {
  width: 100%;
  min-height: 160px;
  border: 0 !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 4px 2px !important;
  resize: none;
  overflow-y: auto;
  font-family: inherit;
  font-size: 14.5px;
  line-height: 1.72;
  color: var(--os-ink);
}

.nb-body-textarea:focus {
  outline: none;
  box-shadow: none !important;
}

.nb-body-textarea::placeholder {
  color: #9cb2d4;
}

.nb-image-strip {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 10px;
  padding-top: 8px;
  border-top: 1px dashed var(--os-line);
}

.nb-image-preview {
  position: relative;
  margin: 0;
  display: grid;
  gap: 4px;
  padding: 6px;
  border: 1px solid var(--os-line);
  border-radius: 8px;
  background: #f9fcff;
}

.nb-image-preview img {
  width: 100%;
  height: 112px;
  object-fit: cover;
  border-radius: 6px;
  background: #ffffff;
}

.nb-image-preview figcaption {
  font-size: 11.5px;
  color: var(--os-ink-3);
  text-align: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nb-image-remove {
  position: absolute;
  top: 10px;
  right: 10px;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.85);
  border-radius: 999px;
  background: rgba(20, 38, 79, 0.72);
  color: #ffffff;
  font-size: 13px;
  line-height: 1;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.nb-image-remove:hover:not(:disabled) {
  background: #e11d48;
}

.nb-resize-handle {
  display: grid;
  place-items: center;
  height: 18px;
  margin: 2px -20px -14px;
  border-top: 1px solid var(--os-line-soft);
  border-radius: 0 0 var(--os-radius) var(--os-radius);
  background: linear-gradient(180deg, #fafdff 0%, #eef6ff 100%);
  cursor: ns-resize;
  touch-action: none;
  user-select: none;
  transition: background var(--os-fast), border-color var(--os-fast);
}

.nb-resize-handle:hover,
.nb-resize-handle.is-resizing {
  background: linear-gradient(180deg, #eef7ff 0%, #dceeff 100%);
  border-top-color: var(--os-blue-400);
}

.nb-resize-grip {
  width: 44px;
  height: 4px;
  border-radius: 999px;
  background: var(--os-sky-300);
  transition: background var(--os-fast), width var(--os-fast);
}

.nb-resize-handle:hover .nb-resize-grip,
.nb-resize-handle.is-resizing .nb-resize-grip {
  width: 60px;
  background: var(--os-blue-500);
}

@media (max-width: 640px) {
  .nb-page {
    padding: 12px;
  }
  .nb-url-bar {
    grid-template-columns: 1fr;
  }
  .nb-resize-handle {
    margin: 2px -12px -12px;
  }
}
</style>
