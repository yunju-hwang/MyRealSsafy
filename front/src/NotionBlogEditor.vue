<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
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

let uid = 1
const makeBlock = (type = 'paragraph', text = '', extra = {}) => ({
  id: 'blk-' + (uid++),
  type, // 'paragraph' | 'heading' | 'quote' | 'callout' | 'bullet' | 'image' | 'divider'
  text,
  url: extra.url || '',
  caption: extra.caption || '',
})

const blockMenuItems = [
  { type: 'paragraph', label: '본문 텍스트', hint: '일반 문단 작성', icon: 'edit' },
  { type: 'heading', label: '소제목', hint: '섹션 제목 강조', icon: 'list' },
  { type: 'image', label: '사진 블록', hint: '이미지 URL과 캡션 첨부', icon: 'explorer' },
  { type: 'callout', label: '여행 팁 박스', hint: '강조하고 싶은 추천 포인트', icon: 'sparkle' },
  { type: 'quote', label: '인용구', hint: '기억에 남는 한 줄', icon: 'info' },
  { type: 'bullet', label: '글머리 목록', hint: '체크포인트·코스 나열', icon: 'check' },
  { type: 'divider', label: '구분선', hint: '이야기 흐름 나누기', icon: 'minimize' },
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

function parseToBlocks(content, imagesText) {
  const lines = String(content || '').split('\n')
  const parsed = []
  const inlineUrls = new Set()

  for (const rawLine of lines) {
    const line = rawLine.trimEnd()
    if (!line.trim()) continue

    const imgMatch = line.match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (imgMatch && isSafeImageUrl(imgMatch[2])) {
      inlineUrls.add(imgMatch[2])
      parsed.push(makeBlock('image', '', { caption: imgMatch[1], url: imgMatch[2] }))
      continue
    }
    if (/^---+$/.test(line.trim())) {
      parsed.push(makeBlock('divider'))
      continue
    }
    if (line.startsWith('## ')) {
      parsed.push(makeBlock('heading', line.slice(3)))
      continue
    }
    if (line.startsWith('> 💡 ')) {
      parsed.push(makeBlock('callout', line.slice(4)))
      continue
    }
    if (line.startsWith('> ')) {
      parsed.push(makeBlock('quote', line.slice(2)))
      continue
    }
    if (line.startsWith('- ')) {
      parsed.push(makeBlock('bullet', line.slice(2)))
      continue
    }
    parsed.push(makeBlock('paragraph', line))
  }

  // Append any extra URLs from imagesValue that aren't already inline
  const extraUrls = String(imagesText || '')
    .split('\n')
    .map(u => u.trim())
    .filter(u => isSafeImageUrl(u) && !inlineUrls.has(u))
  for (const url of extraUrls) {
    parsed.push(makeBlock('image', '', { url }))
  }

  return parsed.length ? parsed : [makeBlock('paragraph', '')]
}

const blocks = ref(parseToBlocks(props.modelValue, props.imagesValue))
const activeBlockId = ref(blocks.value[0]?.id || '')
const slashMenuBlockId = ref('')
const uploading = ref(false)
const uploadError = ref('')
const quickFileInput = ref(null)
const pendingUploadBlockId = ref('')
const blocksPaneRef = ref(null)
const bodyHeight = ref(280)
const isResizingBody = ref(false)
let resizeStartY = 0
let resizeOriginHeight = 280
const blockInputs = new Map()
let internalSync = false

function onResizePointerMove(event) {
  if (!isResizingBody.value) return
  const next = resizeOriginHeight + (event.clientY - resizeStartY)
  bodyHeight.value = Math.round(Math.max(150, Math.min(920, next)))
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
  resizeOriginHeight = blocksPaneRef.value?.getBoundingClientRect().height || bodyHeight.value
  window.addEventListener('pointermove', onResizePointerMove)
  window.addEventListener('pointerup', stopBodyResize)
  window.addEventListener('pointercancel', stopBodyResize)
}

function resetBodyHeight() {
  bodyHeight.value = 280
}

function setInputRef(id, el) {
  if (el) blockInputs.set(id, el)
  else blockInputs.delete(id)
}

function serializeBlocks(list) {
  const contentLines = []
  const imageUrls = []
  const seen = new Set()

  for (const blk of list) {
    if (blk.type === 'divider') {
      contentLines.push('---')
    } else if (blk.type === 'heading') {
      if (blk.text.trim()) contentLines.push(`## ${blk.text.trim()}`)
    } else if (blk.type === 'callout') {
      if (blk.text.trim()) contentLines.push(`> 💡 ${blk.text.trim()}`)
    } else if (blk.type === 'quote') {
      if (blk.text.trim()) contentLines.push(`> ${blk.text.trim()}`)
    } else if (blk.type === 'bullet') {
      if (blk.text.trim()) contentLines.push(`- ${blk.text.trim()}`)
    } else if (blk.type === 'image') {
      const url = String(blk.url || '').trim()
      if (url && isSafeImageUrl(url)) {
        const cap = String(blk.caption || '').replace(/[\[\]]/g, '').trim() || '사진 설명'
        contentLines.push(`![${cap}](${url})`)
        if (isWebUrl(url) && !seen.has(url) && imageUrls.length < 10) {
          seen.add(url)
          imageUrls.push(url)
        }
      }
    } else {
      if (blk.text.trim()) contentLines.push(blk.text)
    }
  }

  return {
    content: contentLines.join('\n\n'),
    images: imageUrls.join('\n'),
  }
}

function triggerFileUpload(targetBlockId = '') {
  if (props.disabled || uploading.value) return
  uploadError.value = ''
  pendingUploadBlockId.value = targetBlockId
  quickFileInput.value?.click()
}

function validateImageFile(file) {
  if (!file) return '업로드할 사진 파일을 선택해 주세요.'
  const typeOk = file.type ? ALLOWED_IMAGE_TYPES.has(file.type) : ALLOWED_IMAGE_EXT.test(file.name || '')
  if (!typeOk) return 'JPEG, PNG, GIF 형식의 이미지 파일만 업로드할 수 있어요.'
  if (file.size > MAX_IMAGE_BYTES) return '이미지 파일 크기는 최대 5MB까지 업로드할 수 있어요.'
  return ''
}

async function handleImageFileSelected(event) {
  const input = event.target
  const file = input?.files?.[0]
  if (input) input.value = ''
  if (!file) return

  const validationError = validateImageFile(file)
  if (validationError) {
    uploadError.value = validationError
    return
  }

  uploading.value = true
  uploadError.value = ''
  try {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('visibility', 'PUBLIC')
    const data = await auth.request('/media/images', { method: 'POST', body: formData })
    const uploadedUrl = String(data?.url || '').trim()
    if (!isSafeImageUrl(uploadedUrl)) {
      throw new Error('올바르지 않은 이미지 주소가 반환되었습니다.')
    }

    const defaultCaption = String(file.name || '').replace(/\.[^.]+$/, '').replace(/[\[\]]/g, '').trim() || '사진 설명'
    const target = pendingUploadBlockId.value
      ? blocks.value.find(b => b.id === pendingUploadBlockId.value)
      : null

    if (target) {
      target.type = 'image'
      target.url = uploadedUrl
      if (!target.caption.trim()) target.caption = defaultCaption
      focusBlock(target.id)
    } else {
      const idx = blocks.value.findIndex(b => b.id === activeBlockId.value)
      const targetIdx = idx >= 0 ? idx : blocks.value.length - 1
      const current = blocks.value[targetIdx]
      if (current && current.type === 'paragraph' && !current.text.trim()) {
        current.type = 'image'
        current.url = uploadedUrl
        current.caption = defaultCaption
        focusBlock(current.id)
      } else {
        insertBlockAfter(targetIdx, 'image', { url: uploadedUrl, caption: defaultCaption })
      }
    }
  } catch (cause) {
    uploadError.value = cause.message || '사진 업로드에 실패했어요.'
  } finally {
    uploading.value = false
    pendingUploadBlockId.value = ''
  }
}

function emitSerialized() {
  internalSync = true
  const { content, images } = serializeBlocks(blocks.value)
  emit('update:modelValue', content)
  emit('update:imagesValue', images)
  nextTick(() => { internalSync = false })
}

watch(blocks, emitSerialized, { deep: true })

watch(() => props.modelValue, nextVal => {
  if (internalSync) return
  const current = serializeBlocks(blocks.value).content
  if (nextVal !== current) {
    blocks.value = parseToBlocks(nextVal, props.imagesValue)
    activeBlockId.value = blocks.value[0]?.id || ''
  }
})

function autoResize(event) {
  const el = event?.target
  if (!el || el.tagName !== 'TEXTAREA') return
  el.style.height = 'auto'
  el.style.height = Math.max(28, el.scrollHeight) + 'px'
}

function focusBlock(id) {
  activeBlockId.value = id
  nextTick(() => {
    const el = blockInputs.get(id)
    if (el) {
      el.focus()
      if (el.tagName === 'TEXTAREA') {
        el.style.height = 'auto'
        el.style.height = Math.max(28, el.scrollHeight) + 'px'
      }
    }
  })
}

function insertBlockAfter(index, type = 'paragraph', extra = {}) {
  const created = makeBlock(type, '', extra)
  blocks.value.splice(index + 1, 0, created)
  slashMenuBlockId.value = ''
  focusBlock(created.id)
}

function appendBlock(type = 'paragraph') {
  const idx = blocks.value.findIndex(b => b.id === activeBlockId.value)
  const targetIdx = idx >= 0 ? idx : blocks.value.length - 1
  const current = blocks.value[targetIdx]
  if (current && current.type === 'paragraph' && !current.text.trim() && type !== 'paragraph') {
    current.type = type
    slashMenuBlockId.value = ''
    focusBlock(current.id)
    return
  }
  insertBlockAfter(targetIdx, type)
}

function convertBlock(blk, nextType) {
  if (blk.text.trim() === '/') blk.text = ''
  blk.type = nextType
  slashMenuBlockId.value = ''
  focusBlock(blk.id)
}

function removeBlock(index) {
  if (blocks.value.length <= 1) {
    blocks.value[0] = makeBlock('paragraph', '')
    focusBlock(blocks.value[0].id)
    return
  }
  const prev = blocks.value[Math.max(0, index - 1)]
  blocks.value.splice(index, 1)
  slashMenuBlockId.value = ''
  if (prev) focusBlock(prev.id)
}

function moveBlock(index, delta) {
  const target = index + delta
  if (target < 0 || target >= blocks.value.length) return
  const [item] = blocks.value.splice(index, 1)
  blocks.value.splice(target, 0, item)
}

function onBlockInput(blk, event) {
  autoResize(event)
  if (blk.text === '/') {
    slashMenuBlockId.value = blk.id
  } else if (slashMenuBlockId.value === blk.id && !blk.text.startsWith('/')) {
    slashMenuBlockId.value = ''
  }
}

function onBlockKeydown(blk, index, event) {
  if (event.key === 'Escape' && slashMenuBlockId.value) {
    slashMenuBlockId.value = ''
    return
  }
  if (event.key === 'Enter' && !event.shiftKey) {
    if (blk.type === 'heading' || blk.type === 'bullet' || blk.type === 'quote' || blk.type === 'callout') {
      event.preventDefault()
      const nextType = blk.type === 'bullet' && blk.text.trim() ? 'bullet' : 'paragraph'
      insertBlockAfter(index, nextType)
      return
    }
    if (blk.type === 'paragraph') {
      event.preventDefault()
      insertBlockAfter(index, 'paragraph')
    }
  } else if (event.key === 'Backspace' && !blk.text && blocks.value.length > 1) {
    event.preventDefault()
    removeBlock(index)
  }
}

function onBlockPaste(blk, index, event) {
  const pasted = event.clipboardData?.getData('text')?.trim() || ''
  if (isWebUrl(pasted) && /\.(png|jpe?g|gif|webp|avif|svg)(\?.*)?$/i.test(pasted)) {
    event.preventDefault()
    if (!blk.text.trim() && blk.type === 'paragraph') {
      blk.type = 'image'
      blk.url = pasted
    } else {
      insertBlockAfter(index, 'image', { url: pasted })
    }
  }
}

function onDocClick(event) {
  if (slashMenuBlockId.value && !event.target.closest?.('.nb-slash-wrap')) {
    slashMenuBlockId.value = ''
  }
}

onMounted(() => document.addEventListener('click', onDocClick))
onBeforeUnmount(() => {
  document.removeEventListener('click', onDocClick)
  stopBodyResize()
})
</script>

<template>
  <div class="nb-editor">
    <!-- Notion-like Quick Block Toolbar -->
    <div class="nb-toolbar" role="toolbar" aria-label="블록 추가 도구">
      <span class="os-kicker nb-toolbar__label">BLOCKS</span>
      <button
        type="button"
        class="os-btn os-btn--lime os-btn--sm nb-tool-btn"
        :disabled="disabled || uploading"
        title="JPEG·PNG·GIF 최대 5MB 사진 업로드"
        @click="triggerFileUpload()"
      >
        <OsIcon name="plus" :size="12" />
        <span>{{ uploading ? '업로드 중…' : '사진 파일 업로드' }}</span>
      </button>
      <button
        v-for="item in blockMenuItems"
        :key="item.type"
        type="button"
        class="os-btn os-btn--sm nb-tool-btn"
        :disabled="disabled || uploading"
        :title="item.hint"
        @click="appendBlock(item.type)"
      >
        <OsIcon :name="item.icon" :size="12" />
        <span>{{ item.label }}</span>
      </button>
      <input
        ref="quickFileInput"
        type="file"
        class="sr-only"
        accept="image/jpeg,image/png,image/gif,.jpg,.jpeg,.png,.gif"
        aria-label="게시글 사진 파일 선택"
        @change="handleImageFileSelected"
      >
    </div>

    <p v-if="uploadError" class="os-alert" role="alert">
      <OsIcon name="info" :size="14" />
      <span>{{ uploadError }}</span>
    </p>

    <!-- Clean Notion Page Canvas -->
    <div class="nb-page os-well">
      <!-- Borderless Big Document Title -->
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

      <p class="nb-page-hint">
        Enter로 새 블록을 만들고, 빈 줄에 <code>/</code>를 입력하거나 위 버튼으로 소제목·사진·팁 박스를 자유롭게 배치해 보세요.
      </p>

      <!-- Interactive Blocks List (Vertically Resizable) -->
      <div
        ref="blocksPaneRef"
        class="nb-blocks"
        :style="{ height: bodyHeight + 'px' }"
      >
        <div
          v-for="(blk, index) in blocks"
          :key="blk.id"
          class="nb-block"
          :class="[`nb-block--${blk.type}`, { 'is-active': activeBlockId === blk.id }]"
          @focusin="activeBlockId = blk.id"
        >
          <!-- Left Gutter: + / Move / Delete Controls -->
          <div class="nb-gutter">
            <button
              type="button"
              class="nb-gutter-btn"
              title="아래에 블록 추가"
              aria-label="아래에 블록 추가"
              :disabled="disabled"
              @click="slashMenuBlockId = slashMenuBlockId === blk.id ? '' : blk.id"
            >
              +
            </button>
            <div class="nb-gutter-mini">
              <button type="button" class="nb-mini-btn" title="위로 이동" aria-label="블록 위로" :disabled="disabled || index === 0" @click="moveBlock(index, -1)">↑</button>
              <button type="button" class="nb-mini-btn" title="아래로 이동" aria-label="블록 아래로" :disabled="disabled || index === blocks.length - 1" @click="moveBlock(index, 1)">↓</button>
              <button type="button" class="nb-mini-btn is-del" title="블록 삭제" aria-label="블록 삭제" :disabled="disabled" @click="removeBlock(index)">×</button>
            </div>
          </div>

          <!-- Block Content Area -->
          <div class="nb-block-body nb-slash-wrap">
            <!-- Heading Block -->
            <input
              v-if="blk.type === 'heading'"
              :ref="el => setInputRef(blk.id, el)"
              v-model="blk.text"
              type="text"
              class="nb-input nb-input--heading"
              :readonly="disabled"
              placeholder="소제목을 입력하세요..."
              @keydown="onBlockKeydown(blk, index, $event)"
            >

            <!-- Callout Tip Block -->
            <div v-else-if="blk.type === 'callout'" class="nb-callout-box">
              <span class="nb-callout-icon" aria-hidden="true">💡</span>
              <textarea
                :ref="el => setInputRef(blk.id, el)"
                v-model="blk.text"
                rows="1"
                class="nb-input nb-input--callout"
                :readonly="disabled"
                placeholder="여행 꿀팁이나 추천 포인트를 적어보세요..."
                @input="onBlockInput(blk, $event)"
                @keydown="onBlockKeydown(blk, index, $event)"
              />
            </div>

            <!-- Quote Block -->
            <div v-else-if="blk.type === 'quote'" class="nb-quote-box">
              <textarea
                :ref="el => setInputRef(blk.id, el)"
                v-model="blk.text"
                rows="1"
                class="nb-input nb-input--quote"
                :readonly="disabled"
                placeholder="인용구나 인상 깊은 문장을 남겨보세요..."
                @input="onBlockInput(blk, $event)"
                @keydown="onBlockKeydown(blk, index, $event)"
              />
            </div>

            <!-- Bullet List Block -->
            <div v-else-if="blk.type === 'bullet'" class="nb-bullet-box">
              <span class="nb-bullet-dot" aria-hidden="true">•</span>
              <textarea
                :ref="el => setInputRef(blk.id, el)"
                v-model="blk.text"
                rows="1"
                class="nb-input nb-input--bullet"
                :readonly="disabled"
                placeholder="목록 항목 입력..."
                @input="onBlockInput(blk, $event)"
                @keydown="onBlockKeydown(blk, index, $event)"
              />
            </div>

            <!-- Divider Block -->
            <div v-else-if="blk.type === 'divider'" class="nb-divider-box">
              <hr class="nb-divider-line">
            </div>

            <!-- Image Block -->
            <div v-else-if="blk.type === 'image'" class="nb-image-box">
              <div class="nb-image-upload-row">
                <button
                  type="button"
                  class="os-btn os-btn--sm os-btn--lime"
                  :disabled="disabled || uploading"
                  @click="triggerFileUpload(blk.id)"
                >
                  <OsIcon name="plus" :size="12" />
                  <span>{{ uploading && pendingUploadBlockId === blk.id ? '사진 업로드 중…' : '파일 선택 업로드' }}</span>
                </button>
                <span class="os-meta nb-image-limit">JPEG · PNG · GIF · 최대 5MB</span>
              </div>
              <div class="nb-image-inputs">
                <input
                  :ref="el => setInputRef(blk.id, el)"
                  v-model="blk.url"
                  type="text"
                  maxlength="500"
                  class="os-input nb-image-url"
                  :readonly="disabled || uploading"
                  placeholder="사진 업로드 또는 이미지 주소 입력 (https://...)"
                >
                <input
                  v-model="blk.caption"
                  type="text"
                  maxlength="120"
                  class="os-input nb-image-caption"
                  :readonly="disabled || uploading"
                  placeholder="사진 설명 (예: 해운대 노을)"
                >
              </div>
              <figure v-if="isSafeImageUrl(blk.url)" class="nb-image-preview">
                <img :src="blk.url.trim()" :alt="blk.caption || '사진 설명'" loading="lazy">
                <figcaption v-if="blk.caption">{{ blk.caption }}</figcaption>
              </figure>
              <div v-else class="nb-image-empty">
                <OsIcon name="explorer" :size="24" />
                <span>사진 파일을 선택해 업로드하거나 안전한 이미지 주소를 입력하면 바로 미리보기 됩니다.</span>
              </div>
            </div>

            <!-- Paragraph Block (default) -->
            <textarea
              v-else
              :ref="el => setInputRef(blk.id, el)"
              v-model="blk.text"
              rows="1"
              class="nb-input nb-input--paragraph"
              :readonly="disabled"
              placeholder="이야기를 자유롭게 작성하세요... ('/' 입력 시 블록 메뉴)"
              @input="onBlockInput(blk, $event)"
              @keydown="onBlockKeydown(blk, index, $event)"
              @paste="onBlockPaste(blk, index, $event)"
            />

            <!-- Notion '/' Slash Command Popup -->
            <div v-if="slashMenuBlockId === blk.id" class="nb-slash-menu" role="menu" aria-label="블록 종류 선택">
              <p class="nb-slash-head os-kicker">블록 전환 · 추가</p>
              <button
                v-for="item in blockMenuItems"
                :key="'s-' + item.type"
                type="button"
                role="menuitem"
                class="nb-slash-item"
                @click="blk.text.trim() === '/' || !blk.text.trim() ? convertBlock(blk, item.type) : insertBlockAfter(index, item.type)"
              >
                <OsIcon :name="item.icon" :size="14" />
                <span class="nb-slash-copy">
                  <strong>{{ item.label }}</strong>
                  <small>{{ item.hint }}</small>
                </span>
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- Bottom Quick Add Bar -->
      <div class="nb-add-footer">
        <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="disabled" @click="appendBlock('paragraph')">
          + 문단 추가
        </button>
        <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="disabled || uploading" @click="triggerFileUpload()">
          + 사진 파일 올리기
        </button>
        <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="disabled" @click="appendBlock('heading')">
          + 소제목
        </button>
        <button type="button" class="os-btn os-btn--ghost os-btn--sm" :disabled="disabled" @click="appendBlock('callout')">
          + 여행 팁
        </button>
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
  flex-wrap: wrap;
  gap: 5px;
  padding: 6px 10px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
}

.nb-toolbar__label {
  margin-right: 4px;
}

.nb-tool-btn {
  min-height: 24px;
  padding: 0 8px;
  font-size: 11.5px;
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

.nb-page-hint {
  font-size: 11.5px;
  color: var(--os-ink-3);
  padding-bottom: 8px;
  border-bottom: 1px solid var(--os-line-soft);
}

.nb-page-hint code {
  padding: 1px 5px;
  border-radius: 4px;
  background: var(--os-sky-50);
  color: var(--os-blue-700);
  font-family: var(--os-font-mono);
  font-weight: 700;
}

.nb-blocks {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-height: 150px;
  overflow-y: auto;
  padding-right: 4px;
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

.nb-block {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 6px;
  align-items: start;
  padding: 3px 4px;
  border-radius: var(--os-radius);
  transition: background var(--os-fast);
}

.nb-block:hover,
.nb-block.is-active {
  background: rgba(243, 249, 255, 0.72);
}

.nb-gutter {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding-top: 3px;
  opacity: 0.42;
  transition: opacity var(--os-fast);
}

.nb-block:hover .nb-gutter,
.nb-block.is-active .nb-gutter {
  opacity: 1;
}

.nb-gutter-btn {
  width: 22px;
  height: 22px;
  padding: 0;
  border: 1px solid var(--os-line);
  border-radius: 4px;
  background: #ffffff;
  color: var(--os-blue-600);
  font-weight: 800;
  line-height: 1;
}

.nb-gutter-btn:hover {
  background: var(--os-lime-soft);
  border-color: var(--os-lime-border);
}

.nb-gutter-mini {
  display: flex;
  gap: 1px;
}

.nb-mini-btn {
  width: 14px;
  height: 14px;
  padding: 0;
  border: 0;
  border-radius: 3px;
  background: transparent;
  color: var(--os-ink-3);
  font-size: 10px;
  line-height: 1;
}

.nb-mini-btn:hover:not(:disabled) {
  background: var(--os-sky-100);
  color: var(--os-blue-700);
}

.nb-mini-btn.is-del:hover:not(:disabled) {
  background: var(--os-coral-soft);
  color: var(--os-coral-dark);
}

.nb-block-body {
  position: relative;
  min-width: 0;
}

.nb-input {
  width: 100%;
  border: 0 !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 4px 2px !important;
  resize: none;
  overflow: hidden;
  line-height: 1.65;
  color: var(--os-ink);
}

.nb-input:focus {
  box-shadow: none !important;
}

.nb-input--heading {
  font-size: 17px;
  font-weight: 800;
  color: var(--os-blue-700);
}

.nb-callout-box {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px 12px;
  border: 1px solid var(--os-lime-border);
  border-radius: 8px;
  background: var(--os-lime-soft);
}

.nb-callout-icon {
  font-size: 16px;
  line-height: 1.6;
  flex: none;
}

.nb-quote-box {
  padding: 4px 12px;
  border-left: 3.5px solid var(--os-blue-500);
  background: var(--os-sky-25);
  border-radius: 0 6px 6px 0;
}

.nb-input--quote {
  color: var(--os-ink-2);
  font-style: italic;
}

.nb-bullet-box {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding-left: 4px;
}

.nb-bullet-dot {
  color: var(--os-blue-500);
  font-weight: 900;
  font-size: 16px;
  line-height: 1.55;
  flex: none;
}

.nb-divider-box {
  padding: 10px 2px;
}

.nb-divider-line {
  border: 0;
  border-top: 1.5px solid var(--os-line);
  margin: 0;
}

.nb-image-box {
  display: grid;
  gap: 8px;
  padding: 10px;
  border: 1px dashed var(--os-line-strong);
  border-radius: 8px;
  background: var(--os-sky-25);
}

.nb-image-upload-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.nb-image-limit {
  font-size: 11px;
}

.nb-image-inputs {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  gap: 6px;
}

.nb-image-url,
.nb-image-caption {
  min-height: 30px;
  font-size: 12.5px;
}

.nb-image-preview {
  margin: 0;
  display: grid;
  gap: 5px;
}

.nb-image-preview img {
  width: 100%;
  max-height: 320px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--os-line);
  background: #ffffff;
}

.nb-image-preview figcaption {
  font-size: 12px;
  color: var(--os-ink-3);
  text-align: center;
}

.nb-image-empty {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border-radius: 6px;
  background: #ffffff;
  color: var(--os-ink-3);
  font-size: 12px;
}

/* Slash Command Popup */
.nb-slash-menu {
  position: absolute;
  left: 0;
  top: calc(100% + 4px);
  z-index: 40;
  width: 240px;
  padding: 6px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: 10px;
  background: #ffffff;
  box-shadow: var(--os-shadow-pop);
  display: grid;
  gap: 2px;
}

.nb-slash-head {
  padding: 2px 8px 4px;
}

.nb-slash-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--os-ink);
  text-align: left;
}

.nb-slash-item:hover {
  background: var(--os-lime-soft);
}

.nb-slash-copy {
  display: grid;
}

.nb-slash-copy strong {
  font-size: 12px;
  font-weight: 700;
}

.nb-slash-copy small {
  font-size: 10.5px;
  color: var(--os-ink-3);
}

.nb-add-footer {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  padding-top: 8px;
  border-top: 1px dashed var(--os-line);
}

@media (max-width: 640px) {
  .nb-page {
    padding: 12px;
  }
  .nb-block {
    grid-template-columns: 32px minmax(0, 1fr);
  }
  .nb-image-inputs {
    grid-template-columns: 1fr;
  }
}
</style>
