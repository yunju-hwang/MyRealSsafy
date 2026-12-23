<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { resolveMediaUrl } from './api'
import OsIcon from './os/OsIcon.vue'
import { useAuth } from './stores/auth'

const auth = useAuth()

const MAX_IMAGE_BYTES = 5 * 1024 * 1024
const ALLOWED_IMAGE_TYPES = new Set(['image/jpeg', 'image/png', 'image/gif', 'image/webp'])
const ALLOWED_IMAGE_EXT = /\.(jpe?g|png|gif|webp)$/i
const DEFAULT_IMAGE_WIDTH = 55

const props = defineProps({
  modelValue: { type: String, default: '' },
  imagesValue: { type: String, default: '' },
  title: { type: String, default: '' },
  titlePlaceholder: { type: String, default: '제목을 입력하세요...' },
  bodyPlaceholder: { type: String, default: '여행 이야기를 자유롭게 작성해 보세요... (이미지 복사·붙여넣기 및 드래그 지원)' },
  visibility: { type: String, default: 'PUBLIC' },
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

let segUid = 1
const normalizeAlign = align => (['left', 'center', 'right'].includes(align) ? align : 'left')
const makeTextSeg = (value = '', align = 'left') => ({
  id: 'seg-' + (segUid++),
  kind: 'text',
  value,
  align: normalizeAlign(align),
})
const makeImageSeg = ({ url, caption = '', widthPct = DEFAULT_IMAGE_WIDTH, customWidth = false, align = 'left' }) => ({
  id: 'seg-' + (segUid++),
  kind: 'image',
  url,
  caption,
  widthPct: clampWidth(widthPct),
  customWidth,
  align: normalizeAlign(align),
})

function clampWidth(val) {
  const num = Number(val)
  if (!Number.isFinite(num)) return DEFAULT_IMAGE_WIDTH
  return Math.round(Math.max(20, Math.min(100, num)))
}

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

function parseCaptionAndWidth(rawCaption) {
  let rest = String(rawCaption || '').trim()
  let widthPct = DEFAULT_IMAGE_WIDTH
  let customWidth = false
  let align = 'left'

  while (true) {
    const wMatch = rest.match(/^(.*?)\|w=(\d{2,3})$/)
    if (wMatch) {
      rest = wMatch[1].trim()
      widthPct = clampWidth(wMatch[2])
      customWidth = true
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

  return { caption: rest, widthPct, customWidth, align }
}

function parseContentToSegments(content, imagesText) {
  const lines = String(content || '').split('\n')
  const result = []
  let textBuffer = []
  let currentAlign = 'left'
  const inlineUrls = new Set()

  const flushText = (forceEmpty = false) => {
    const joined = textBuffer.join('\n').replace(/^\n+|\n+$/g, '')
    textBuffer = []
    if (!joined && !forceEmpty) return
    const prev = result[result.length - 1]
    if (prev && prev.kind === 'text' && normalizeAlign(prev.align) === currentAlign) {
      if (joined) prev.value = prev.value ? `${prev.value}\n\n${joined}` : joined
    } else {
      result.push(makeTextSeg(joined, currentAlign))
    }
  }

  for (const rawLine of lines) {
    const trimmed = rawLine.trim()
    const alignOpen = trimmed.match(/^:::align-(left|center|right)$/)
    if (alignOpen) {
      flushText()
      currentAlign = alignOpen[1]
      continue
    }
    if (trimmed === ':::' && currentAlign !== 'left') {
      flushText()
      currentAlign = 'left'
      continue
    }
    const match = rawLine.trimEnd().match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (match && isSafeImageUrl(match[2])) {
      flushText()
      inlineUrls.add(match[2])
      const meta = parseCaptionAndWidth(match[1])
      result.push(makeImageSeg({ url: match[2], ...meta }))
      continue
    }
    textBuffer.push(rawLine)
  }
  flushText()

  const extraUrls = String(imagesText || '')
    .split('\n')
    .map(u => u.trim())
    .filter(u => isSafeImageUrl(u) && !inlineUrls.has(u))
  for (const url of extraUrls) {
    result.push(makeImageSeg({ url, caption: '' }))
    result.push(makeTextSeg(''))
  }

  if (!result.length) return [makeTextSeg('')]
  if (result[0].kind !== 'text') result.unshift(makeTextSeg(''))
  if (result[result.length - 1].kind !== 'text') result.push(makeTextSeg(''))
  return result
}

function serializeSegments(list) {
  const parts = []
  const webUrls = []
  const seen = new Set()

  for (const seg of list) {
    if (seg.kind === 'image') {
      const url = String(seg.url || '').trim()
      if (!url || !isSafeImageUrl(url)) continue
      const cleanCap = String(seg.caption || '').replace(/[\[\]|]/g, '').trim() || '사진 설명'
      let capToken = cleanCap
      if (seg.customWidth) capToken += `|w=${clampWidth(seg.widthPct)}`
      if (seg.align && seg.align !== 'left') capToken += `|a=${seg.align}`
      parts.push(`![${capToken}](${url})`)
      if (isWebUrl(url) && !seen.has(url) && webUrls.length < 10) {
        seen.add(url)
        webUrls.push(url)
      }
    } else {
      const text = String(seg.value || '').replace(/^\n+|\n+$/g, '')
      if (text.trim()) {
        const align = normalizeAlign(seg.align)
        parts.push(align === 'left' ? text : `:::align-${align}\n${text}\n:::`)
      }
    }
  }

  return {
    content: parts.join('\n\n'),
    images: webUrls.join('\n'),
  }
}

const segments = ref(parseContentToSegments(props.modelValue, props.imagesValue))
const docCanvasRef = ref(null)
const quickFileInput = ref(null)
const textareaRefs = new Map()
const activeTextId = ref(segments.value.find(s => s.kind === 'text')?.id || '')
const lastSelection = ref({ start: 0, end: 0 })
const selectedImageId = ref('')
const uploading = ref(false)
const uploadError = ref('')
const showImageUrlBar = ref(false)
const showPreview = ref(false)
const imageUrlDraft = ref('')
const imageCaptionDraft = ref('')
const bodyHeight = ref(240)
const isResizingBody = ref(false)
const resizingImageId = ref('')
const draggingImageId = ref('')
const dropIndicator = ref(null) // { targetSegId, splitLine, place: 'before'|'after'|'split', topPx }
const movedImageId = ref('')
let movedImageTimer = null
let bodyResizeStartY = 0
let bodyResizeOriginHeight = 240
let imgResizeTarget = null
let imgResizeDirection = 1
let imgResizeStartX = 0
let imgResizeOriginPx = 0
let imgResizeContainerPx = 640
let internalSync = false

const hasAnyImage = computed(() => segments.value.some(s => s.kind === 'image'))
const hasMultipleBlocks = computed(() => segments.value.length > 1)

const currentAlign = computed(() => {
  if (selectedImageId.value) {
    const img = segments.value.find(s => s.kind === 'image' && s.id === selectedImageId.value)
    if (img) return normalizeAlign(img.align)
  }
  const seg = segments.value.find(s => s.kind === 'text' && s.id === activeTextId.value)
    || segments.value.find(s => s.kind === 'text')
  return normalizeAlign(seg?.align)
})

const ALIGN_LABELS = { left: '왼쪽 정렬', center: '가운데 정렬', right: '오른쪽 정렬' }
const ALIGN_ORDER = ['left', 'center', 'right']

const alignButtonTitle = computed(() => {
  const cur = currentAlign.value
  const next = ALIGN_ORDER[(ALIGN_ORDER.indexOf(cur) + 1) % ALIGN_ORDER.length]
  return `정렬: ${ALIGN_LABELS[cur]} (클릭 시 ${ALIGN_LABELS[next]})`
})

const previewBlocks = computed(() => {
  const serialized = serializeSegments(segments.value).content
  const lines = serialized.split('\n')
  const blocks = []
  let bullets = []
  let blockAlign = 'left'
  const flushBullets = () => {
    if (bullets.length) {
      blocks.push({ type: 'bullets', items: bullets, align: blockAlign })
      bullets = []
    }
  }
  for (const raw of lines) {
    const line = raw.trimEnd()
    const trimmed = line.trim()
    const alignOpen = trimmed.match(/^:::align-(left|center|right)$/)
    if (alignOpen) {
      flushBullets()
      blockAlign = alignOpen[1]
      continue
    }
    if (trimmed === ':::' && blockAlign !== 'left') {
      flushBullets()
      blockAlign = 'left'
      continue
    }
    if (!trimmed) {
      flushBullets()
      continue
    }
    const imgMatch = line.match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (imgMatch && isSafeImageUrl(imgMatch[2])) {
      flushBullets()
      const meta = parseCaptionAndWidth(imgMatch[1])
      blocks.push({ type: 'image', caption: meta.caption, widthPct: meta.widthPct, customWidth: meta.customWidth, align: meta.align, url: imgMatch[2] })
      continue
    }
    if (/^---+$/.test(trimmed)) {
      flushBullets()
      blocks.push({ type: 'divider' })
      continue
    }
    if (line.startsWith('## ')) {
      flushBullets()
      blocks.push({ type: 'heading', text: line.slice(3), align: blockAlign })
      continue
    }
    if (line.startsWith('> 💡 ')) {
      flushBullets()
      blocks.push({ type: 'callout', text: line.slice(4), align: blockAlign })
      continue
    }
    if (line.startsWith('> ')) {
      flushBullets()
      blocks.push({ type: 'quote', text: line.slice(2), align: blockAlign })
      continue
    }
    if (line.startsWith('- ')) {
      bullets.push(line.slice(2))
      continue
    }
    flushBullets()
    blocks.push({ type: 'paragraph', text: line, align: blockAlign })
  }
  flushBullets()
  return blocks
})

function setTextareaRef(id, el) {
  if (el) {
    textareaRefs.set(id, el)
    resizeTextareaEl(el)
  } else {
    textareaRefs.delete(id)
  }
}

function resizeTextareaEl(el) {
  if (!el || el.tagName !== 'TEXTAREA') return
  el.style.height = 'auto'
  const minH = hasMultipleBlocks.value ? 34 : Math.max(180, bodyHeight.value - 12)
  el.style.height = Math.max(minH, el.scrollHeight) + 'px'
}

function resizeAllTextareas() {
  nextTick(() => {
    for (const el of textareaRefs.values()) resizeTextareaEl(el)
  })
}

function rememberCursor(seg, event) {
  activeTextId.value = seg.id
  selectedImageId.value = ''
  const el = event?.target || textareaRefs.get(seg.id)
  if (el) {
    lastSelection.value = {
      start: el.selectionStart ?? seg.value.length,
      end: el.selectionEnd ?? seg.value.length,
    }
  }
}

function onTextInput(seg, event) {
  rememberCursor(seg, event)
  resizeTextareaEl(event?.target)
}

function syncUp() {
  internalSync = true
  const { content, images } = serializeSegments(segments.value)
  emit('update:modelValue', content)
  emit('update:imagesValue', images)
  nextTick(() => {
    internalSync = false
  })
}

watch(segments, syncUp, { deep: true })

watch(() => props.modelValue, nextVal => {
  if (internalSync) return
  const current = serializeSegments(segments.value).content
  if (String(nextVal || '') !== current) {
    segments.value = parseContentToSegments(nextVal, props.imagesValue)
    activeTextId.value = segments.value.find(s => s.kind === 'text')?.id || ''
    resizeAllTextareas()
  }
})

watch(bodyHeight, resizeAllTextareas)

function getActiveTextSegment() {
  const found = segments.value.find(s => s.kind === 'text' && s.id === activeTextId.value)
  if (found) return found
  const lastText = [...segments.value].reverse().find(s => s.kind === 'text')
  if (lastText) {
    activeTextId.value = lastText.id
    return lastText
  }
  const created = makeTextSeg('')
  segments.value.push(created)
  activeTextId.value = created.id
  return created
}

function focusTextSegment(seg, pos = null) {
  if (!seg) return
  activeTextId.value = seg.id
  nextTick(() => {
    const el = textareaRefs.get(seg.id)
    if (el) {
      resizeTextareaEl(el)
      el.focus()
      const targetPos = pos == null ? seg.value.length : Math.min(pos, seg.value.length)
      el.setSelectionRange(targetPos, targetPos)
      lastSelection.value = { start: targetPos, end: targetPos }
    }
  })
}

function focusCanvasEnd(event) {
  if (event.target.closest('textarea, input, button, figure')) return
  selectedImageId.value = ''
  const lastText = [...segments.value].reverse().find(s => s.kind === 'text')
  if (lastText) focusTextSegment(lastText)
}

function insertAtCursor(snippet, moveOffset = null) {
  const seg = getActiveTextSegment()
  const el = textareaRefs.get(seg.id)
  const current = seg.value
  const start = el ? el.selectionStart : Math.min(lastSelection.value.start, current.length)
  const end = el ? el.selectionEnd : Math.min(lastSelection.value.end, current.length)
  seg.value = current.slice(0, start) + snippet + current.slice(end)
  const cursorPos = start + (moveOffset == null ? snippet.length : moveOffset)
  focusTextSegment(seg, cursorPos)
}

function insertLineSyntax(prefix) {
  const seg = getActiveTextSegment()
  const el = textareaRefs.get(seg.id)
  const current = seg.value
  const start = el ? el.selectionStart : Math.min(lastSelection.value.start, current.length)
  const end = el ? el.selectionEnd : Math.min(lastSelection.value.end, current.length)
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
    seg.value = before + chunk + after
    focusTextSegment(seg, before.length + chunk.length)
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
  showPreview.value = false
  if (type === 'image') {
    showImageUrlBar.value = !showImageUrlBar.value
    return
  }
  if (type === 'heading') return insertLineSyntax('## ')
  if (type === 'callout') return insertLineSyntax('> 💡 ')
  if (type === 'quote') return insertLineSyntax('> ')
  if (type === 'bullet') return insertLineSyntax('- ')
  if (type === 'divider') {
    const seg = getActiveTextSegment()
    const el = textareaRefs.get(seg.id)
    const start = el ? el.selectionStart : seg.value.length
    const before = seg.value.slice(0, start)
    const leading = !before.trim() ? '' : before.endsWith('\n\n') ? '' : before.endsWith('\n') ? '\n' : '\n\n'
    insertAtCursor(`${leading}---\n\n`)
  }
}

function insertInlineImage(url, caption = '') {
  const safeCaption = String(caption || '').replace(/[\[\]|]/g, '').trim()
  const seg = getActiveTextSegment()
  const segIdx = segments.value.findIndex(s => s.id === seg.id)
  const el = textareaRefs.get(seg.id)
  const current = seg.value
  const start = el ? el.selectionStart : Math.min(lastSelection.value.start, current.length)
  const end = el ? el.selectionEnd : Math.min(lastSelection.value.end, current.length)
  const before = current.slice(0, start).replace(/\n+$/, '')
  const after = current.slice(end).replace(/^\n+/, '')

  const imgSeg = makeImageSeg({ url, caption: safeCaption })
  const nextTextSeg = makeTextSeg(after)
  seg.value = before
  segments.value.splice(segIdx + 1, 0, imgSeg, nextTextSeg)
  selectedImageId.value = imgSeg.id
  showPreview.value = false
  resizeAllTextareas()
  focusTextSegment(nextTextSeg, 0)
}

function cycleAlignment() {
  if (props.disabled || uploading.value) return
  uploadError.value = ''
  showPreview.value = false
  const nextAlign = ALIGN_ORDER[(ALIGN_ORDER.indexOf(currentAlign.value) + 1) % ALIGN_ORDER.length]

  if (selectedImageId.value) {
    const img = segments.value.find(s => s.kind === 'image' && s.id === selectedImageId.value)
    if (img) {
      img.align = nextAlign
      return
    }
  }

  const seg = getActiveTextSegment()
  const segIdx = segments.value.findIndex(s => s.id === seg.id)
  const el = textareaRefs.get(seg.id)
  const current = String(seg.value || '')
  const start = el ? el.selectionStart : Math.min(lastSelection.value.start, current.length)
  const end = el ? el.selectionEnd : Math.min(lastSelection.value.end, current.length)

  // If the textarea contains multiple blank-line paragraphs and user is inside a specific paragraph,
  // isolate that paragraph so it can be aligned independently.
  if (current.includes('\n\n') && !(start === 0 && end === current.length)) {
    const paraStartIdx = current.lastIndexOf('\n\n', Math.max(0, start - 1))
    const blockStart = paraStartIdx === -1 ? 0 : paraStartIdx + 2
    const paraEndIdx = current.indexOf('\n\n', end)
    const blockEnd = paraEndIdx === -1 ? current.length : paraEndIdx
    const before = current.slice(0, blockStart).replace(/\n+$/, '')
    const middle = current.slice(blockStart, blockEnd)
    const after = current.slice(blockEnd).replace(/^\n+/, '')

    if (before || after) {
      const replacement = []
      if (before) replacement.push(makeTextSeg(before, seg.align))
      const targetSeg = makeTextSeg(middle, nextAlign)
      replacement.push(targetSeg)
      if (after) replacement.push(makeTextSeg(after, seg.align))
      segments.value.splice(segIdx, 1, ...replacement)
      activeTextId.value = targetSeg.id
      resizeAllTextareas()
      focusTextSegment(targetSeg, Math.max(0, end - blockStart))
      return
    }
  }

  seg.align = nextAlign
  focusTextSegment(seg, end)
}

function removeImageSegment(index) {
  if (props.disabled) return
  const seg = segments.value[index]
  if (!seg || seg.kind !== 'image') return
  if (selectedImageId.value === seg.id) selectedImageId.value = ''
  segments.value.splice(index, 1)

  // Merge adjacent text segments seamlessly if they share alignment
  const prev = segments.value[index - 1]
  const next = segments.value[index]
  if (prev?.kind === 'text' && next?.kind === 'text' && normalizeAlign(prev.align) === normalizeAlign(next.align)) {
    const caret = prev.value.length
    if (prev.value && next.value) prev.value = `${prev.value}\n\n${next.value}`
    else prev.value = prev.value || next.value
    segments.value.splice(index, 1)
    resizeAllTextareas()
    focusTextSegment(prev, caret)
    return
  }

  if (!segments.value.length) {
    const fresh = makeTextSeg('')
    segments.value.push(fresh)
    focusTextSegment(fresh, 0)
  } else {
    resizeAllTextareas()
  }
}

function normalizeSegments() {
  const cleaned = []
  for (const seg of segments.value) {
    if (
      seg.kind === 'text'
      && cleaned.length
      && cleaned[cleaned.length - 1].kind === 'text'
      && normalizeAlign(cleaned[cleaned.length - 1].align) === normalizeAlign(seg.align)
    ) {
      const prev = cleaned[cleaned.length - 1]
      if (prev.value && seg.value) prev.value = `${prev.value}\n\n${seg.value}`
      else prev.value = prev.value || seg.value
    } else {
      cleaned.push(seg)
    }
  }
  // Ensure there is a text segment before/after and between consecutive images
  const withGaps = []
  for (let i = 0; i < cleaned.length; i++) {
    const cur = cleaned[i]
    if (cur.kind === 'image' && (withGaps.length === 0 || withGaps[withGaps.length - 1].kind === 'image')) {
      withGaps.push(makeTextSeg(''))
    }
    withGaps.push(cur)
  }
  if (!withGaps.length || withGaps[withGaps.length - 1].kind !== 'text') {
    withGaps.push(makeTextSeg(''))
  }
  segments.value = withGaps
}

function setImageAlign(seg, align) {
  if (props.disabled) return
  seg.align = align
  selectedImageId.value = seg.id
}

function onImageDragStart(seg, event) {
  if (props.disabled || resizingImageId.value) {
    event.preventDefault()
    return
  }
  draggingImageId.value = seg.id
  selectedImageId.value = seg.id
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-image', seg.id)
  }
}

function onImageDragEnd() {
  draggingImageId.value = ''
  dropIndicator.value = null
}

function computeCanvasOffsetY(el, ratio) {
  const canvasRect = docCanvasRef.value?.getBoundingClientRect()
  const elRect = el?.getBoundingClientRect()
  if (!canvasRect || !elRect) return 0
  return Math.max(0, Math.round(elRect.top - canvasRect.top + elRect.height * ratio))
}

function onTextDragOver(seg, event) {
  if (!draggingImageId.value) return
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  const el = event.currentTarget
  const rect = el.getBoundingClientRect()
  const relY = rect.height > 0 ? Math.max(0, Math.min(1, (event.clientY - rect.top) / rect.height)) : 0.5
  const lines = seg.value.split('\n')
  const splitLine = !seg.value.trim() ? 0 : Math.round(relY * lines.length)
  const ratio = !seg.value.trim() ? 0.5 : splitLine / Math.max(1, lines.length)
  dropIndicator.value = {
    targetSegId: seg.id,
    place: 'split',
    splitLine,
    topPx: computeCanvasOffsetY(el, ratio),
  }
}

function onImageTargetDragOver(seg, event) {
  if (!draggingImageId.value || draggingImageId.value === seg.id) return
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  const el = event.currentTarget
  const rect = el.getBoundingClientRect()
  const place = event.clientY < rect.top + rect.height / 2 ? 'before' : 'after'
  dropIndicator.value = {
    targetSegId: seg.id,
    place,
    splitLine: 0,
    topPx: computeCanvasOffsetY(el, place === 'before' ? 0 : 1),
  }
}

function commitImageMove(targetSegId, place, splitLine = 0) {
  const fromId = draggingImageId.value
  draggingImageId.value = ''
  dropIndicator.value = null
  if (!fromId || fromId === targetSegId) return

  const fromIdx = segments.value.findIndex(s => s.id === fromId && s.kind === 'image')
  if (fromIdx < 0) return
  const [moved] = segments.value.splice(fromIdx, 1)

  const targetIdx = segments.value.findIndex(s => s.id === targetSegId)
  if (targetIdx < 0) {
    segments.value.push(moved)
  } else {
    const target = segments.value[targetIdx]
    if (target.kind === 'text' && place === 'split') {
      const lines = target.value.split('\n')
      const clamped = Math.max(0, Math.min(lines.length, splitLine))
      const before = lines.slice(0, clamped).join('\n').replace(/\n+$/, '')
      const after = lines.slice(clamped).join('\n').replace(/^\n+/, '')
      target.value = before
      segments.value.splice(targetIdx + 1, 0, moved, makeTextSeg(after))
    } else {
      const insertAt = place === 'after' ? targetIdx + 1 : targetIdx
      segments.value.splice(insertAt, 0, moved)
    }
  }

  normalizeSegments()
  selectedImageId.value = moved.id
  clearTimeout(movedImageTimer)
  movedImageId.value = moved.id
  movedImageTimer = setTimeout(() => {
    movedImageId.value = ''
  }, 850)
  resizeAllTextareas()
}

function onTextDrop(seg, event) {
  if (!draggingImageId.value) return
  event.preventDefault()
  event.stopPropagation()
  const info = dropIndicator.value
  const splitLine = info?.targetSegId === seg.id ? info.splitLine : seg.value.split('\n').length
  commitImageMove(seg.id, 'split', splitLine)
}

function onImageTargetDrop(seg, event) {
  if (!draggingImageId.value) return
  event.preventDefault()
  event.stopPropagation()
  const info = dropIndicator.value
  const place = info?.targetSegId === seg.id ? info.place : 'after'
  commitImageMove(seg.id, place)
}

function onImageResizeMove(event) {
  if (!imgResizeTarget) return
  const rawDelta = (event.clientX - imgResizeStartX) * imgResizeDirection
  const factor = imgResizeTarget.align === 'center' ? 2 : 1
  const nextPx = imgResizeOriginPx + rawDelta * factor
  const nextPct = clampWidth((nextPx / Math.max(200, imgResizeContainerPx)) * 100)
  imgResizeTarget.widthPct = nextPct
  imgResizeTarget.customWidth = true
}

function stopImageResize() {
  if (!imgResizeTarget) return
  imgResizeTarget = null
  resizingImageId.value = ''
  window.removeEventListener('pointermove', onImageResizeMove)
  window.removeEventListener('pointerup', stopImageResize)
  window.removeEventListener('pointercancel', stopImageResize)
}

function startImageResize(seg, event, direction = 1) {
  if (props.disabled) return
  event.preventDefault()
  selectedImageId.value = seg.id
  resizingImageId.value = seg.id
  imgResizeTarget = seg
  imgResizeDirection = direction
  imgResizeStartX = event.clientX
  imgResizeContainerPx = docCanvasRef.value?.clientWidth || 640
  imgResizeOriginPx = (seg.widthPct / 100) * imgResizeContainerPx
  window.addEventListener('pointermove', onImageResizeMove)
  window.addEventListener('pointerup', stopImageResize)
  window.addEventListener('pointercancel', stopImageResize)
}

function submitImageUrl() {
  const url = imageUrlDraft.value.trim()
  if (!isSafeImageUrl(url)) {
    uploadError.value = '안전한 HTTP 또는 HTTPS 이미지 주소를 입력해 주세요.'
    return
  }
  uploadError.value = ''
  insertInlineImage(url, imageCaptionDraft.value)
  imageUrlDraft.value = ''
  imageCaptionDraft.value = ''
  showImageUrlBar.value = false
}

function triggerFileUpload() {
  if (props.disabled || uploading.value) return
  uploadError.value = ''
  quickFileInput.value?.click()
}

function validateImageFile(file) {
  if (!file) return '업로드할 사진 파일을 선택해 주세요.'
  const typeOk = file.type ? ALLOWED_IMAGE_TYPES.has(file.type) : ALLOWED_IMAGE_EXT.test(file.name || '')
  if (!typeOk) return 'JPEG, PNG, GIF, WEBP 형식의 이미지 파일만 업로드할 수 있어요.'
  if (file.size > MAX_IMAGE_BYTES) return '이미지 파일 크기는 최대 5MB까지 업로드할 수 있어요.'
  return ''
}

async function normalizePastedImage(file) {
  if (!file) return null
  const extFromType = { 'image/jpeg': 'jpg', 'image/png': 'png', 'image/gif': 'gif', 'image/webp': 'webp' }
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
    formData.append('visibility', props.visibility === 'PRIVATE' ? 'PRIVATE' : 'PUBLIC')
    const data = await auth.request('/media/images', { method: 'POST', body: formData })
    const uploadedUrl = String(data?.url || '').trim()
    if (!isSafeImageUrl(uploadedUrl)) {
      throw new Error('올바르지 않은 이미지 주소가 반환되었습니다.')
    }
    insertInlineImage(uploadedUrl, '')
    showImageUrlBar.value = false
  } catch (cause) {
    uploadError.value = cause.message || '사진 업로드에 실패했어요.'
  } finally {
    uploading.value = false
  }
}

async function importImageFromUrl(url) {
  if (props.disabled || uploading.value || !url) return
  uploading.value = true
  uploadError.value = ''
  try {
    const data = await auth.request('/media/images/from-url', {
      method: 'POST',
      body: { url, visibility: props.visibility === 'PRIVATE' ? 'PRIVATE' : 'PUBLIC' },
    })
    const uploadedUrl = String(data?.url || '').trim()
    if (!isSafeImageUrl(uploadedUrl)) {
      throw new Error('올바르지 않은 이미지 주소가 반환되었습니다.')
    }
    insertInlineImage(uploadedUrl, '')
    showImageUrlBar.value = false
  } catch (cause) {
    uploadError.value = cause.message || '사진 가져오기에 실패했어요.'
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

function onBodyPaste(seg, event) {
  if (props.disabled) return
  rememberCursor(seg, event)
  const clipboard = event.clipboardData
  if (!clipboard) return

  const pastedFile = extractClipboardImageFile(clipboard)
  if (pastedFile) {
    event.preventDefault()
    uploadImageFile(pastedFile)
    return
  }

  const pastedText = clipboard.getData?.('text/plain')?.trim() || clipboard.getData?.('text')?.trim() || ''
  if (pastedText.startsWith('data:image/')) {
    event.preventDefault()
    if (auth.member) importImageFromUrl(pastedText)
    return
  }
  if (isWebUrl(pastedText) && /\.(png|jpe?g|gif|webp|avif|svg)(\?.*)?$/i.test(pastedText)) {
    event.preventDefault()
    if (auth.member) importImageFromUrl(pastedText)
    else insertInlineImage(pastedText, '')
    return
  }

  if (!pastedText) {
    const html = clipboard.getData?.('text/html') || ''
    const imgMatch = html.match(/<img[^>]+src=["']((?:https?:\/\/|data:image\/)[^"'\s]+)["']/i)
    if (imgMatch) {
      const src = imgMatch[1]
      event.preventDefault()
      if (auth.member) {
        importImageFromUrl(src)
      } else if (isSafeImageUrl(src)) {
        insertInlineImage(src, '')
      }
    }
  }
}

function onBodyDrop(event) {
  if (props.disabled) return
  if (draggingImageId.value) {
    event.preventDefault()
    if (dropIndicator.value) {
      commitImageMove(dropIndicator.value.targetSegId, dropIndicator.value.place, dropIndicator.value.splitLine)
    } else {
      onImageDragEnd()
    }
    return
  }
  const files = Array.from(event.dataTransfer?.files || [])
  const imageFile = files.find(f => f.type?.startsWith('image/') || ALLOWED_IMAGE_EXT.test(f.name || ''))
  if (imageFile) {
    event.preventDefault()
    uploadImageFile(imageFile)
  }
}

function onBodyResizeMove(event) {
  if (!isResizingBody.value) return
  const next = bodyResizeOriginHeight + (event.clientY - bodyResizeStartY)
  bodyHeight.value = Math.round(Math.max(160, Math.min(920, next)))
}

function stopBodyResize() {
  if (!isResizingBody.value) return
  isResizingBody.value = false
  window.removeEventListener('pointermove', onBodyResizeMove)
  window.removeEventListener('pointerup', stopBodyResize)
  window.removeEventListener('pointercancel', stopBodyResize)
}

function startBodyResize(event) {
  if (props.disabled) return
  event.preventDefault()
  isResizingBody.value = true
  bodyResizeStartY = event.clientY
  bodyResizeOriginHeight = docCanvasRef.value?.getBoundingClientRect().height || bodyHeight.value
  window.addEventListener('pointermove', onBodyResizeMove)
  window.addEventListener('pointerup', stopBodyResize)
  window.addEventListener('pointercancel', stopBodyResize)
}

function resetBodyHeight() {
  bodyHeight.value = 240
}

onMounted(resizeAllTextareas)
onBeforeUnmount(() => {
  stopBodyResize()
  stopImageResize()
  clearTimeout(movedImageTimer)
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
          title="내 컴퓨터에서 사진 찾아 업로드 (JPEG·PNG·GIF·WEBP, 최대 5MB)"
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

        <!-- Text / Block Alignment Cycle Button (Left -> Center -> Right) -->
        <button
          type="button"
          class="os-btn os-btn--sm nb-icon-btn nb-align-btn"
          :class="{ 'is-active': currentAlign !== 'left' }"
          :data-align="currentAlign"
          :disabled="disabled || uploading"
          :title="alignButtonTitle"
          aria-label="텍스트 정렬"
          @click="cycleAlignment"
        >
          <svg v-if="currentAlign === 'center'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <path d="M2.5 4.5h13M5 9h8M3.5 13.5h11" />
          </svg>
          <svg v-else-if="currentAlign === 'right'" class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <path d="M2.5 4.5h13M6.5 9h9M4.5 13.5h11" />
          </svg>
          <svg v-else class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <path d="M2.5 4.5h13M2.5 9h9M2.5 13.5h11" />
          </svg>
        </button>

        <span class="nb-toolbar__sep" aria-hidden="true" />

        <!-- Live Rendered Preview Toggle -->
        <button
          type="button"
          class="os-btn os-btn--sm nb-icon-btn"
          :class="{ 'is-active': showPreview }"
          :title="showPreview ? '편집 화면으로 돌아가기' : '작성 중인 게시글 미리보기'"
          :aria-label="showPreview ? '편집 모드' : '미리보기'"
          :aria-pressed="showPreview"
          @click="showPreview = !showPreview"
        >
          <svg class="nb-svg" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M1.8 9s2.7-4.8 7.2-4.8S16.2 9 16.2 9s-2.7 4.8-7.2 4.8S1.8 9 1.8 9Z" />
            <circle cx="9" cy="9" r="2.1" />
          </svg>
        </button>
      </div>

      <input
        ref="quickFileInput"
        type="file"
        class="sr-only"
        accept="image/jpeg,image/png,image/gif,image/webp,.jpg,.jpeg,.png,.gif,.webp"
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

    <!-- Free-Writing Document Canvas with Inline Visual Resizable Images -->
    <div class="nb-page os-well">
      <input
        :value="title"
        class="nb-title-input"
        type="text"
        maxlength="200"
        required
        :readonly="disabled"
        aria-label="게시글 제목"
        :placeholder="titlePlaceholder"
        @input="emit('update:title', $event.target.value)"
      >

      <div class="nb-title-rule" aria-hidden="true" />

      <!-- Live Rendered Preview Mode -->
      <div v-if="showPreview" class="nb-live-preview" :style="{ minHeight: bodyHeight + 'px' }">
        <p v-if="!previewBlocks.length" class="os-meta">작성된 내용이 아직 없어요.</p>
        <template v-for="(blk, idx) in previewBlocks" :key="'p-' + idx">
          <h3 v-if="blk.type === 'heading'" class="nb-prev-h3" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</h3>
          <div v-else-if="blk.type === 'callout'" class="nb-prev-callout" :class="`is-text-${blk.align || 'left'}`">
            <span aria-hidden="true">💡</span>
            <p>{{ blk.text }}</p>
          </div>
          <blockquote v-else-if="blk.type === 'quote'" class="nb-prev-quote" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</blockquote>
          <ul v-else-if="blk.type === 'bullets'" class="nb-prev-list" :class="`is-text-${blk.align || 'left'}`">
            <li v-for="(li, liIdx) in blk.items" :key="liIdx">{{ li }}</li>
          </ul>
          <hr v-else-if="blk.type === 'divider'" class="nb-prev-divider">
          <figure
            v-else-if="blk.type === 'image'"
            class="nb-prev-figure"
            :class="`is-align-${blk.align || 'left'}`"
            :style="{ width: blk.widthPct + '%' }"
          >
            <img :src="resolveMediaUrl(blk.url)" :alt="blk.caption || '사진 설명'" loading="lazy">
            <figcaption v-if="blk.caption && blk.caption !== '사진 설명'">{{ blk.caption }}</figcaption>
          </figure>
          <p v-else class="nb-prev-p" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</p>
        </template>
      </div>

      <!-- Free-Writing Canvas (Seamless text + directly rendered movable & resizable inline images) -->
      <div
        v-else
        ref="docCanvasRef"
        class="nb-doc-canvas"
        :style="{ minHeight: bodyHeight + 'px' }"
        @click="focusCanvasEnd"
        @dragover.prevent
        @drop="onBodyDrop"
      >
        <div
          v-if="dropIndicator"
          class="nb-drop-line"
          :style="{ top: dropIndicator.topPx + 'px' }"
          aria-hidden="true"
        />

        <template v-for="(seg, idx) in segments" :key="seg.id">
          <!-- Free-writing text area -->
          <textarea
            v-if="seg.kind === 'text'"
            :ref="el => setTextareaRef(seg.id, el)"
            v-model="seg.value"
            rows="1"
            class="nb-body-textarea"
            :class="[{ 'is-compact': hasMultipleBlocks }, `is-text-${seg.align || 'left'}`]"
            :style="{ textAlign: seg.align || 'left' }"
            :data-align="seg.align || 'left'"
            :readonly="disabled"
            aria-label="게시글 본문"
            :placeholder="idx === 0 && !hasMultipleBlocks ? bodyPlaceholder : idx === segments.length - 1 ? '계속해서 내용을 입력하세요...' : ''"
            @focus="rememberCursor(seg, $event)"
            @click="rememberCursor(seg, $event)"
            @keyup="rememberCursor(seg, $event)"
            @select="rememberCursor(seg, $event)"
            @input="onTextInput(seg, $event)"
            @paste="onBodyPaste(seg, $event)"
            @dragover="onTextDragOver(seg, $event)"
            @drop="onTextDrop(seg, $event)"
          />

          <!-- Inline Visual Movable & Resizable Image right inside the body -->
          <figure
            v-else
            class="nb-inline-image nb-image-preview"
            :class="[
              `is-align-${seg.align || 'left'}`,
              {
                'is-selected': selectedImageId === seg.id,
                'is-resizing': resizingImageId === seg.id,
                'is-dragging': draggingImageId === seg.id,
                'is-just-moved': movedImageId === seg.id,
              },
            ]"
            :style="{ width: seg.widthPct + '%' }"
            @click.stop="selectedImageId = seg.id"
            @dragover="onImageTargetDragOver(seg, $event)"
            @drop="onImageTargetDrop(seg, $event)"
          >
            <div
              class="nb-img-frame"
              :draggable="!disabled && !resizingImageId"
              title="드래그해 본문 내 원하는 위치로 이동"
              @dragstart="onImageDragStart(seg, $event)"
              @dragend="onImageDragEnd"
            >
              <img
                :src="resolveMediaUrl(seg.url)"
                :alt="seg.caption || '사진 설명'"
                loading="lazy"
                draggable="false"
              >

              <!-- Hover-only icon alignment controls (Left / Center / Right) -->
              <div v-if="!disabled" class="nb-img-align-bar" role="group" aria-label="사진 위치 정렬" @mousedown.stop>
                <button
                  type="button"
                  class="nb-img-align-btn"
                  :class="{ 'is-active': (seg.align || 'left') === 'left' }"
                  title="왼쪽 정렬"
                  aria-label="사진 왼쪽 정렬"
                  @click.stop="setImageAlign(seg, 'left')"
                >
                  <svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                    <path d="M2 3.5h10M2 7h6.5M2 10.5h8.5" />
                  </svg>
                </button>
                <button
                  type="button"
                  class="nb-img-align-btn"
                  :class="{ 'is-active': seg.align === 'center' }"
                  title="가운데 정렬"
                  aria-label="사진 가운데 정렬"
                  @click.stop="setImageAlign(seg, 'center')"
                >
                  <svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                    <path d="M2 3.5h10M3.75 7h6.5M2.75 10.5h8.5" />
                  </svg>
                </button>
                <button
                  type="button"
                  class="nb-img-align-btn"
                  :class="{ 'is-active': seg.align === 'right' }"
                  title="오른쪽 정렬"
                  aria-label="사진 오른쪽 정렬"
                  @click.stop="setImageAlign(seg, 'right')"
                >
                  <svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                    <path d="M2 3.5h10M5.5 7h6.5M3.5 10.5h8.5" />
                  </svg>
                </button>
              </div>

              <button
                v-if="!disabled"
                type="button"
                class="nb-image-remove"
                title="사진 삭제"
                aria-label="사진 삭제"
                @click.stop="removeImageSegment(idx)"
              >
                ×
              </button>
              <span
                v-if="!disabled && (seg.align === 'center' || seg.align === 'right')"
                class="nb-img-handle nb-img-handle--w"
                draggable="false"
                role="slider"
                aria-label="사진 왼쪽 크기 조절"
                :aria-valuenow="seg.widthPct"
                aria-valuemin="20"
                aria-valuemax="100"
                title="좌우로 드래그해 사진 크기 조절"
                @dragstart.stop.prevent
                @pointerdown.stop="startImageResize(seg, $event, -1)"
              />
              <span
                v-if="!disabled && (seg.align !== 'right')"
                class="nb-img-handle nb-img-handle--e"
                draggable="false"
                role="slider"
                aria-label="사진 가로 크기 조절"
                :aria-valuenow="seg.widthPct"
                aria-valuemin="20"
                aria-valuemax="100"
                title="좌우로 드래그해 사진 크기 조절"
                @dragstart.stop.prevent
                @pointerdown.stop="startImageResize(seg, $event, 1)"
              />
              <span
                v-if="!disabled"
                class="nb-img-handle"
                :class="seg.align === 'right' ? 'nb-img-handle--sw' : 'nb-img-handle--se'"
                draggable="false"
                title="드래그해 사진 크기 조절"
                aria-hidden="true"
                @dragstart.stop.prevent
                @pointerdown.stop="startImageResize(seg, $event, seg.align === 'right' ? -1 : 1)"
              />
            </div>
          </figure>
        </template>
      </div>

      <!-- Vertical Drag Resize Handle for Editor Height -->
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

.nb-doc-canvas {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 8px;
  cursor: text;
}

.nb-drop-line {
  position: absolute;
  left: 0;
  right: 0;
  height: 3px;
  border-radius: 999px;
  background: linear-gradient(90deg, #38bdf8 0%, #6366f1 55%, #a855f7 100%);
  box-shadow: 0 0 10px rgba(56, 189, 248, 0.72);
  pointer-events: none;
  z-index: 12;
  transform: translateY(-1.5px);
}

.nb-body-textarea {
  width: 100%;
  border: 0 !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 2px !important;
  resize: none;
  overflow: hidden;
  font-family: inherit;
  font-size: 14.5px;
  line-height: 1.72;
  color: var(--os-ink);
}

.nb-body-textarea.is-compact {
  min-height: 34px;
}

.nb-body-textarea:focus {
  outline: none;
  box-shadow: none !important;
}

.nb-body-textarea::placeholder {
  color: #9cb2d4;
}

/* Inline Visual Movable & Resizable Image right inside the document */
.nb-inline-image {
  position: relative;
  margin: 4px 0;
  max-width: 100%;
  min-width: 150px;
  display: grid;
  gap: 6px;
  cursor: grab;
  user-select: none;
  transition: opacity var(--os-fast);
}

.nb-inline-image.is-align-left,
.nb-prev-figure.is-align-left {
  margin-left: 0;
  margin-right: auto;
}

.nb-inline-image.is-align-center,
.nb-prev-figure.is-align-center {
  margin-left: auto;
  margin-right: auto;
}

.nb-inline-image.is-align-right,
.nb-prev-figure.is-align-right {
  margin-left: auto;
  margin-right: 0;
}

.nb-inline-image.is-dragging {
  opacity: 0.42;
  cursor: grabbing;
}

.nb-inline-image.is-just-moved .nb-img-frame {
  animation: nb-img-drop-glow 850ms ease-out;
}

@keyframes nb-img-drop-glow {
  0% {
    box-shadow: 0 0 0 4px rgba(147, 197, 253, 0.7), 0 0 22px rgba(196, 181, 253, 0.65);
  }
  100% {
    box-shadow: none;
  }
}

.nb-img-frame {
  position: relative;
  border-radius: 10px;
  border: 2px solid transparent;
  overflow: hidden;
  background: #f8fbff;
  cursor: grab;
  transition: border-color var(--os-fast), box-shadow var(--os-fast);
}

.nb-img-frame:active {
  cursor: grabbing;
}

.nb-inline-image:hover .nb-img-frame,
.nb-inline-image.is-selected .nb-img-frame,
.nb-inline-image.is-resizing .nb-img-frame {
  border-color: var(--os-blue-400);
  box-shadow: 0 6px 18px rgba(47, 105, 228, 0.14);
}

.nb-img-frame img {
  display: block;
  width: 100%;
  height: auto;
  max-height: 460px;
  object-fit: contain;
}

.nb-img-align-bar {
  position: absolute;
  top: 8px;
  left: 8px;
  z-index: 5;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 2px;
  border-radius: 999px;
  background: rgba(20, 38, 79, 0.72);
  border: 1px solid rgba(255, 255, 255, 0.75);
  opacity: 0;
  transition: opacity var(--os-fast);
}

.nb-inline-image:hover .nb-img-align-bar,
.nb-inline-image.is-selected .nb-img-align-bar,
.nb-img-align-bar:focus-within {
  opacity: 1;
}

.nb-img-align-btn {
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: rgba(255, 255, 255, 0.86);
  display: inline-grid;
  place-items: center;
  cursor: pointer;
}

.nb-img-align-btn svg {
  width: 13px;
  height: 13px;
}

.nb-img-align-btn:hover {
  background: rgba(255, 255, 255, 0.2);
  color: #ffffff;
}

.nb-img-align-btn.is-active {
  background: var(--os-lime);
  color: var(--os-ink);
}

.nb-image-remove {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 5;
  width: 24px;
  height: 24px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.85);
  border-radius: 999px;
  background: rgba(20, 38, 79, 0.72);
  color: #ffffff;
  font-size: 14px;
  line-height: 1;
  display: inline-grid;
  place-items: center;
  cursor: pointer;
  opacity: 0;
  transition: opacity var(--os-fast), background var(--os-fast);
}

.nb-inline-image:hover .nb-image-remove,
.nb-inline-image.is-selected .nb-image-remove,
.nb-image-remove:focus-visible {
  opacity: 1;
}

.nb-image-remove:hover {
  background: #e11d48;
}

.nb-img-handle {
  position: absolute;
  z-index: 4;
  touch-action: none;
  opacity: 0;
  transition: opacity var(--os-fast), background var(--os-fast);
}

.nb-inline-image:hover .nb-img-handle,
.nb-inline-image.is-selected .nb-img-handle,
.nb-inline-image.is-resizing .nb-img-handle {
  opacity: 1;
}

.nb-img-handle--e,
.nb-img-handle--w {
  top: 50%;
  transform: translateY(-50%);
  width: 7px;
  height: 44px;
  max-height: 55%;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1.5px solid var(--os-blue-600);
  box-shadow: 0 2px 6px rgba(20, 38, 79, 0.25);
  cursor: ew-resize;
}

.nb-img-handle--e {
  right: 6px;
}

.nb-img-handle--w {
  left: 6px;
}

.nb-img-handle--e:hover,
.nb-img-handle--w:hover,
.nb-inline-image.is-resizing .nb-img-handle--e,
.nb-inline-image.is-resizing .nb-img-handle--w {
  background: var(--os-lime);
}

.nb-img-handle--se,
.nb-img-handle--sw {
  bottom: 6px;
  width: 15px;
  height: 15px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.94);
  border: 1.5px solid var(--os-blue-600);
  box-shadow: 0 2px 6px rgba(20, 38, 79, 0.24);
}

.nb-img-handle--se {
  right: 6px;
  cursor: nwse-resize;
}

.nb-img-handle--sw {
  left: 6px;
  cursor: nesw-resize;
}

.nb-img-handle--se::after {
  content: '';
  position: absolute;
  inset: 3px;
  border-right: 2px solid var(--os-blue-600);
  border-bottom: 2px solid var(--os-blue-600);
}

.nb-img-handle--sw::after {
  content: '';
  position: absolute;
  inset: 3px;
  border-left: 2px solid var(--os-blue-600);
  border-bottom: 2px solid var(--os-blue-600);
}

/* Live preview mode */
.nb-live-preview {
  display: grid;
  align-content: start;
  gap: 10px;
  padding: 6px 2px;
}

.nb-prev-h3 {
  font-size: 17px;
  font-weight: 800;
  color: var(--os-blue-700);
}

.nb-prev-p {
  white-space: pre-wrap;
  line-height: 1.7;
  color: var(--os-ink);
}

.nb-prev-callout {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 9px 12px;
  border: 1px solid var(--os-lime-border);
  border-radius: 8px;
  background: var(--os-lime-soft);
  font-weight: 600;
}

.nb-prev-quote {
  margin: 0;
  padding: 7px 12px;
  border-left: 3.5px solid var(--os-blue-500);
  background: var(--os-sky-25);
  border-radius: 0 6px 6px 0;
  color: var(--os-ink-2);
  font-style: italic;
}

.nb-prev-list {
  margin: 0;
  padding-left: 20px;
  display: grid;
  gap: 4px;
}

.nb-prev-divider {
  border: 0;
  border-top: 1.5px solid var(--os-line);
  margin: 4px 0;
}

.nb-prev-figure {
  margin: 0;
  max-width: 100%;
  display: grid;
  gap: 5px;
}

.nb-prev-figure img {
  width: 100%;
  height: auto;
  max-height: 460px;
  object-fit: contain;
  border-radius: 8px;
  border: 1px solid var(--os-line);
  background: #f8fbff;
}

.nb-prev-figure figcaption {
  font-size: 12px;
  color: var(--os-ink-3);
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

.nb-prev-callout.is-text-center {
  justify-content: center;
}

.nb-prev-callout.is-text-right {
  justify-content: flex-end;
}

.nb-prev-list.is-text-center,
.nb-prev-list.is-text-right {
  list-style-position: inside;
  padding-left: 0;
}

.nb-prev-quote.is-text-right {
  border-left: 0;
  border-right: 3.5px solid var(--os-blue-500);
  border-radius: 6px 0 0 6px;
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
