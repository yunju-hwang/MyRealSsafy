<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, resolveMediaUrl } from './api'
import { useAuth } from './stores/auth'
import OsIcon from './os/OsIcon.vue'
import OsPixelSprites from './os/OsPixelSprites.vue'
import TravelMap from './TravelMap.vue'
import NotionBlogEditor from './NotionBlogEditor.vue'
import CommentDotEmoji from './CommentDotEmoji.vue'
import {
  COMMENT_DOT_EMOJIS,
  encodeCommentDotEmoji,
  getCommentDotEmoji,
  parseCommentDotEmoji,
} from './commentDotEmojis'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const boards = { FREE: '자유', REVIEW: '여행 후기', COURSE: '코스 추천', QNA: '질문' }
const boardLabel = type => boards[type] || '커뮤니티'
const boardBadge = {
  FREE: 'os-badge--blue',
  REVIEW: 'os-badge--green',
  COURSE: 'os-badge--lime',
  QNA: 'os-badge--coral',
}
const board = ref('')
const activityTab = ref('all') // 'all' | 'my-posts' | 'my-comments'
const myComments = ref(null)
const contentRef = ref(null)
const keyword = ref('')
const search = ref('')
const page = ref(0)
const list = ref(null)
const detail = ref(null)
const selectedId = computed(() => typeof route.query.post === 'string' && /^[1-9]\d*$/.test(route.query.post) ? route.query.post : null)
const selectedNoticeId = computed(() => typeof route.query.notice === 'string' && /^[1-9]\d*$/.test(route.query.notice) ? route.query.notice : null)
const notices = ref([])
const noticesLoading = ref(false)
const noticeDetail = ref(null)
const noticeDetailError = ref('')
const comments = ref(null)
const commentPage = ref(0)
const commentText = ref('')
const commentEmoji = ref('')
const replyTo = ref(null)
const editingComment = ref(null)
const draft = ref(null)
const loading = ref(false)
const busy = ref(false)
const listError = ref('')
const detailError = ref('')
const commentsError = ref('')
const actionError = ref('')
const attachmentsError = ref('')
const publicPlans = ref([])
const attachedPlan = ref(null)
const attachedPlanLoading = ref(false)
const attachedPlanError = ref('')
const attachedPlanDayIdx = ref(0)
const attachedMapStops = ref([])
const attachedSelectedStop = ref('')
const attachedCoordCache = new Map()
const moderation = ref(false)
const admin = computed(() => auth.member?.role === 'ADMIN')
const isAuthor = computed(() => auth.member?.memberId === detail.value?.post.memberId && Boolean(auth.member))
const refreshList = ref(0)
const refreshDetail = ref(0)
const refreshComments = ref(0)
const refreshNoticeDetail = ref(0)

function login(query = {}, course = null) {
  const next = router.resolve({ path: '/community', query: { ...route.query, ...query } }).fullPath
  return router.push({ path: '/login', query: { next }, state: { courseDraft: course } })
}

watch([board, activityTab, search, moderation], () => {
  page.value = 0
  if (contentRef.value) contentRef.value.scrollTop = 0
}, { flush: 'sync' })

function isOwnRecord(item) {
  if (!auth.member || !item) return false
  if (item.memberId != null && auth.member.memberId != null) {
    return Number(item.memberId) === Number(auth.member.memberId)
  }
  return Boolean(auth.member.nickname && item.nickname === auth.member.nickname)
}

async function fetchAllRecentPosts(term = '', maxPages = 5) {
  const collected = []
  let idx = 0
  let hasNext = true
  while (hasNext && idx < maxPages) {
    const params = new URLSearchParams({ page: idx, size: 100 })
    if (term) params.set('keyword', term)
    const res = await api('/posts?' + params)
    const items = Array.isArray(res?.content) ? res.content : []
    collected.push(...items)
    hasNext = Boolean(res?.hasNext && items.length)
    idx++
  }
  return collected
}

watch([board, activityTab, search, page, moderation, () => auth.member?.memberId, refreshList], async ([type, tab, term, index, manage], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  loading.value = true
  listError.value = ''
  list.value = null
  myComments.value = null
  try {
    if (!manage && tab === 'my-posts') {
      if (!auth.member) {
        if (active) list.value = { content: [], totalPages: 0, hasNext: false }
        return
      }
      const allPosts = await fetchAllRecentPosts(term, 5)
      if (!active) return
      const mine = allPosts.filter(isOwnRecord)
      const pageSize = 8
      const totalPages = Math.ceil(mine.length / pageSize)
      const safePage = totalPages > 0 ? Math.min(index, totalPages - 1) : 0
      if (safePage !== index) {
        page.value = safePage
        return
      }
      list.value = {
        content: mine.slice(safePage * pageSize, (safePage + 1) * pageSize),
        totalPages,
        hasNext: safePage + 1 < totalPages,
        totalElements: mine.length,
      }
      return
    }

    if (!manage && tab === 'my-comments') {
      if (!auth.member) {
        if (active) myComments.value = { content: [], totalPages: 0, hasNext: false }
        return
      }
      const recentPosts = await fetchAllRecentPosts('', 2)
      if (!active) return
      const targets = recentPosts.slice(0, 40)
      const found = []
      const chunkSize = 8
      for (let i = 0; i < targets.length; i += chunkSize) {
        const chunk = targets.slice(i, i + chunkSize)
        const settled = await Promise.allSettled(
          chunk.map(async post => {
            const res = await api(`/posts/${post.postId}/comments?page=0&size=100`)
            const items = Array.isArray(res?.content) ? res.content : []
            return items
              .filter(isOwnRecord)
              .map(comment => ({
                ...comment,
                postId: post.postId,
                postTitle: post.title,
                postBoardType: post.boardType,
              }))
          }),
        )
        if (!active) return
        for (const res of settled) {
          if (res.status === 'fulfilled') found.push(...res.value)
        }
      }
      const lowered = term.toLowerCase()
      const filtered = lowered
        ? found.filter(entry =>
            parseCommentDotEmoji(entry.content).text.toLowerCase().includes(lowered)
            || String(entry.postTitle || '').toLowerCase().includes(lowered),
          )
        : found
      filtered.sort((a, b) => {
        const ta = a.createdAt ? Date.parse(a.createdAt) : 0
        const tb = b.createdAt ? Date.parse(b.createdAt) : 0
        if (tb !== ta) return tb - ta
        return Number(b.commentId || 0) - Number(a.commentId || 0)
      })
      const pageSize = 8
      const totalPages = Math.ceil(filtered.length / pageSize)
      const safePage = totalPages > 0 ? Math.min(index, totalPages - 1) : 0
      if (safePage !== index) {
        page.value = safePage
        return
      }
      myComments.value = {
        content: filtered.slice(safePage * pageSize, (safePage + 1) * pageSize),
        totalPages,
        hasNext: safePage + 1 < totalPages,
        totalElements: filtered.length,
      }
      return
    }

    const params = new URLSearchParams({ page: index, size: 8 })
    if (type && !manage) params.set('boardType', type)
    if (term && !manage) params.set('keyword', term)
    const result = await (manage ? auth.request('/admin/posts?' + params) : api('/posts?' + params))
    if (!active) return
    if (index > 0 && !result.content.length && index >= result.totalPages) {
      page.value = Math.max(0, result.totalPages - 1)
      return
    }
    list.value = result
  } catch (error) {
    if (active) listError.value = error.message
  } finally {
    if (active) loading.value = false
  }
}, { immediate: true })

function selectBoard(nextBoard) {
  activityTab.value = 'all'
  board.value = nextBoard
}

function selectActivityTab(nextTab) {
  activityTab.value = nextTab
  if (nextTab !== 'all') board.value = ''
}

function resetComment() {
  commentText.value = ''
  commentEmoji.value = ''
  editingComment.value = null
  replyTo.value = null
}

function toggleCommentEmoji(id) {
  commentEmoji.value = commentEmoji.value === id ? '' : id
}

function startEditComment(item) {
  resetComment()
  const parsed = parseCommentDotEmoji(item.content)
  editingComment.value = item.commentId
  commentEmoji.value = parsed.emojiId
  commentText.value = parsed.text
}

watch(selectedId, () => {
  commentPage.value = 0
  detailError.value = ''
  actionError.value = ''
  attachedPlan.value = null
  attachedPlanError.value = ''
  attachedPlanDayIdx.value = 0
  attachedMapStops.value = []
  attachedSelectedStop.value = ''
  resetComment()
})
watch([selectedId, () => auth.member?.memberId, refreshDetail], async ([id, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  detail.value = null
  detailError.value = ''
  if (!id) return
  try {
    const result = await (memberId == null ? api('/posts/' + id) : auth.request('/posts/' + id))
    if (active) detail.value = result
  } catch (error) {
    if (active) detailError.value = error.message
  }
}, { immediate: true })
watch([selectedId, commentPage, refreshComments], async ([id, index], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  comments.value = null
  commentsError.value = ''
  if (!id) return
  try {
    const result = await api(`/posts/${id}/comments?page=${index}&size=20`)
    if (!active) return
    if (index > 0 && !result.content.length && index >= result.totalPages) {
      commentPage.value = Math.max(0, result.totalPages - 1)
      return
    }
    comments.value = result
  } catch (error) {
    if (active) commentsError.value = error.message
  }
}, { immediate: true })

watch([selectedId, selectedNoticeId, moderation, refreshList], async ([postId, noticeId, manage], _, onCleanup) => {
  if (import.meta.env.MODE === 'test' || postId || noticeId || manage) return
  let active = true
  onCleanup(() => { active = false })
  noticesLoading.value = true
  try {
    const result = await api('/notices?page=0&size=5')
    if (active) notices.value = Array.isArray(result?.content) ? result.content : []
  } catch {
    if (active) notices.value = []
  } finally {
    if (active) noticesLoading.value = false
  }
}, { immediate: true })

watch([selectedNoticeId, refreshNoticeDetail], async ([id], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  noticeDetail.value = null
  noticeDetailError.value = ''
  if (!id) return
  try {
    const result = await api('/notices/' + id)
    if (active) noticeDetail.value = result
  } catch (error) {
    if (active) noticeDetailError.value = error.message
  }
}, { immediate: true })

function openPost(id) {
  return router.push({ path: '/community', query: { post: id } })
}

function openNotice(id) {
  return router.push({ path: '/community', query: { notice: id } })
}

watch([() => detail.value?.post?.planId, () => auth.member?.memberId], async ([planId, memberId], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  attachedPlan.value = null
  attachedPlanError.value = ''
  attachedPlanDayIdx.value = 0
  attachedMapStops.value = []
  attachedSelectedStop.value = ''
  if (!planId) return
  attachedPlanLoading.value = true
  try {
    const result = await (memberId == null ? api('/plans/' + planId) : auth.request('/plans/' + planId))
    if (active) attachedPlan.value = result
  } catch (error) {
    if (active) {
      attachedPlanError.value = error?.status === 403
        ? '이 일정을 볼 권한이 없어요.'
        : (error.message || '첨부된 여행 일정을 불러오지 못했어요.')
    }
  } finally {
    if (active) attachedPlanLoading.value = false
  }
}, { immediate: true })

const activeAttachedDay = computed(() => attachedPlan.value?.days?.[attachedPlanDayIdx.value] || null)

watch([() => attachedPlan.value?.planId, activeAttachedDay], async ([planId, day], _, onCleanup) => {
  attachedMapStops.value = []
  attachedSelectedStop.value = ''
  if (!planId || !day?.items?.length) return
  let active = true
  onCleanup(() => { active = false })
  const results = await Promise.allSettled(
    day.items.map(async item => {
      const key = String(item.attractionId)
      if (attachedCoordCache.has(key)) return { item, detail: attachedCoordCache.get(key) }
      const fetched = await api('/attractions/' + key)
      attachedCoordCache.set(key, fetched)
      return { item, detail: fetched }
    }),
  )
  if (!active) return
  const resolved = results.flatMap(res =>
    res.status === 'fulfilled'
      && Number.isFinite(Number(res.value.detail?.latitude))
      && Number.isFinite(Number(res.value.detail?.longitude))
      ? [res.value]
      : [],
  )
  if (!resolved.length) return
  const lats = resolved.map(r => Number(r.detail.latitude))
  const lngs = resolved.map(r => Number(r.detail.longitude))
  const north = Math.max(...lats)
  const west = Math.min(...lngs)
  const height = north - Math.min(...lats)
  const width = Math.max(...lngs) - west
  attachedMapStops.value = resolved.map(({ item, detail: d }) => ({
    id: String(item.itemId),
    name: item.attractionName || d.name,
    description: d.address || '',
    thumbnailUrl: d.imageUrls?.[0] || d.thumbnailUrl || '',
    latitude: Number(d.latitude),
    longitude: Number(d.longitude),
    x: width ? 12 + ((Number(d.longitude) - west) / width) * 76 : 50,
    y: height ? 15 + ((north - Number(d.latitude)) / height) * 70 : 50,
  }))
  attachedSelectedStop.value = attachedMapStops.value[0]?.id || ''
}, { immediate: true })

function makeDraft(course) {
  return {
    boardType: course ? 'COURSE' : 'FREE',
    title: course?.title || '',
    content: course?.days?.map((day, index) => `DAY ${index + 1} · ${day.join(' → ')}`).join('\n') || '',
    planId: course?.planId ? String(course.planId) : '',
    planTitle: course?.planId ? (course.title || `일정 #${course.planId}`) : '',
    images: '',
  }
}

function startDraft(course = null) {
  if (!auth.member) return login({ compose: '1' }, course)
  actionError.value = ''
  attachmentsError.value = ''
  draft.value = makeDraft(course)
}

watch([() => route.fullPath, () => auth.member?.memberId], () => {
  const course = router.options.history.state.courseDraft
  if (course || (route.query.compose === '1' && auth.member)) {
    if (!auth.member) {
      login({ compose: '1' }, course)
      return
    }
    startDraft(course)
    const { compose, ...query } = route.query
    if (compose) router.replace({ path: route.path, query, state: { courseDraft: null } })
    else router.options.history.replace(route.fullPath, { courseDraft: null })
  }
}, { immediate: true })
watch(() => auth.member?.memberId, (id, previous) => {
  if (previous == null) return
  draft.value = null
  publicPlans.value = []
  resetComment()
  if (!admin.value) moderation.value = false
})

function editPost() {
  const { post, imageUrls } = detail.value
  actionError.value = ''
  attachmentsError.value = ''
  draft.value = {
    ...post,
    boardType: Object.hasOwn(boards, post.boardType) ? post.boardType : 'FREE',
    originalPlanId: post.planId,
    images: imageUrls.join('\n'),
  }
}

function editNotice() {
  if (!noticeDetail.value) return
  actionError.value = ''
  attachmentsError.value = ''
  draft.value = {
    noticeId: noticeDetail.value.noticeId,
    isPinned: noticeDetail.value.isPinned ?? true,
    boardType: 'FREE',
    title: noticeDetail.value.title || '',
    content: noticeDetail.value.content || '',
    planId: '',
    planTitle: '',
    images: '',
  }
}

function deleteNotice() {
  if (!noticeDetail.value || !window.confirm('이 공지사항을 삭제할까요?')) return
  const id = noticeDetail.value.noticeId
  return runAction(async active => {
    await auth.request('/admin/notices/' + id, { method: 'DELETE' })
    if (!active()) return
    notices.value = notices.value.filter(item => item.noticeId !== id)
    refreshList.value++
    if (selectedNoticeId.value === String(id)) await router.replace('/community')
  })
}

async function runAction(action) {
  if (!auth.member) return login()
  if (busy.value) return
  const memberId = auth.member.memberId
  const active = () => auth.member?.memberId === memberId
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

async function loadPlans() {
  attachmentsError.value = ''
  try {
    const available = []
    let index = 0
    let result
    do {
      result = await auth.request(`/plans?page=${index++}&size=100`)
      available.push(...result.content.filter(item => item.isPublic))
    } while (result.hasNext)
    publicPlans.value = available
    if (!available.length) attachmentsError.value = '첨부할 공개 여행 일정이 없어요.'
  } catch (error) {
    attachmentsError.value = error.message
  }
}

function savePost() {
  return runAction(async active => {
    const input = draft.value
    if (!input) return
    const imageUrls = input.images.split('\n').map(url => url.trim()).filter(Boolean)
    if (!input.title.trim() || !input.content.trim()) throw new Error('제목과 내용을 입력해 주세요.')
    if (imageUrls.length > 10 || imageUrls.some(url => url.length > 500 || !webUrl(url))) {
      throw new Error('이미지는 HTTP 또는 HTTPS 주소로 최대 10개 입력해 주세요.')
    }

    // 관리자가 커뮤니티에서 새 글을 작성하거나 공지를 수정하면 상단 공지사항으로 자동 등록/반영
    if (admin.value && (input.noticeId || !input.postId)) {
      const extraImages = imageUrls.filter(url => !input.content.includes(url))
      const noticeContent = extraImages.length
        ? `${input.content.trim()}\n\n${extraImages.map(url => `![사진](${url})`).join('\n')}`
        : input.content.trim()
      const createdOrUpdated = await auth.request(
        input.noticeId ? `/admin/notices/${input.noticeId}` : '/admin/notices',
        {
          method: input.noticeId ? 'PATCH' : 'POST',
          body: {
            title: input.title.trim(),
            content: noticeContent.slice(0, 10000),
            isPinned: input.noticeId ? Boolean(input.isPinned) : true,
          },
        },
      )
      if (!active()) return
      draft.value = null
      activityTab.value = 'all'
      moderation.value = false
      if (createdOrUpdated?.noticeId != null) {
        notices.value = [
          createdOrUpdated,
          ...notices.value.filter(item => item.noticeId !== createdOrUpdated.noticeId),
        ].slice(0, 5)
      }
      refreshList.value++
      if (input.noticeId && selectedNoticeId.value === String(input.noticeId)) {
        refreshNoticeDetail.value++
      } else if (selectedId.value || selectedNoticeId.value) {
        await router.push('/community')
      }
      return
    }

    const body = { boardType: input.boardType, title: input.title.trim(), content: input.content.trim(), imageUrls }
    if (input.planId && Number(input.planId) !== Number(input.originalPlanId)) body.planId = Number(input.planId)
    const result = await auth.request(input.postId ? '/posts/' + input.postId : '/posts',
      { method: input.postId ? 'PATCH' : 'POST', body })
    if (!active()) return
    draft.value = null
    refreshList.value++
    if (selectedId.value === String(result.post.postId)) refreshDetail.value++
    else await openPost(result.post.postId)
  })
}

function deletePost() {
  if (!window.confirm('이 게시글을 삭제할까요?')) return
  const id = selectedId.value
  return runAction(async active => {
    await auth.request('/posts/' + id, { method: 'DELETE' })
    if (!active()) return
    refreshList.value++
    if (selectedId.value === id) await router.replace('/community')
  })
}

function changeVisibility(item) {
  return runAction(async active => {
    await auth.request(`/admin/posts/${item.postId}/status`, {
      method: 'PATCH', body: { status: item.status === 'HIDDEN' ? 'ACTIVE' : 'HIDDEN' },
    })
    if (active()) refreshList.value++
  })
}

function like() {
  const current = detail.value
  return runAction(async active => {
    const likes = await auth.request(`/posts/${current.post.postId}/likes/me`,
      { method: current.likes.liked ? 'DELETE' : 'PUT' })
    if (active() && detail.value === current) detail.value = { ...current, likes }
  })
}

function saveComment() {
  const content = encodeCommentDotEmoji(commentText.value, commentEmoji.value)
  if (!content) return
  const id = selectedId.value
  const editing = editingComment.value
  return runAction(async active => {
    await auth.request(editing ? '/comments/' + editing : `/posts/${id}/comments`, {
      method: editing ? 'PATCH' : 'POST',
      body: editing ? { content } : { content, parentCommentId: replyTo.value?.commentId ?? null },
    })
    if (!active() || id !== selectedId.value) return
    resetComment()
    refreshComments.value++
    if (activityTab.value === 'my-comments') refreshList.value++
  })
}

function commentAction(item, accept = false) {
  const id = selectedId.value
  if (!accept && !window.confirm('이 댓글을 삭제할까요?')) return
  return runAction(async active => {
    if (accept) await auth.request(`/posts/${id}/accepted-answer`, {
      method: 'PATCH', body: { commentId: item.commentId },
    })
    else await auth.request('/comments/' + item.commentId, { method: 'DELETE' })
    if (active() && id === selectedId.value) refreshComments.value++
  })
}

function webUrl(value) {
  try { return ['http:', 'https:'].includes(new URL(value).protocol) } catch { return false }
}

function isSafeImageUrl(value) {
  const raw = String(value || '').trim()
  if (!raw || raw.length > 500 || /[\s<>"'`]/.test(raw)) return false
  if (raw.startsWith('/')) {
    return !raw.startsWith('//') && !raw.includes('..')
  }
  return webUrl(raw)
}

function parseBlogBlocks(rawContent) {
  const lines = String(rawContent || '').split('\n')
  const blocks = []
  let bullets = []
  let currentAlign = 'left'

  const flushBullets = () => {
    if (bullets.length) {
      blocks.push({ type: 'bullets', items: bullets, align: currentAlign })
      bullets = []
    }
  }

  for (const raw of lines) {
    const line = raw.trimEnd()
    const trimmed = line.trim()
    const alignOpen = trimmed.match(/^:::align-(left|center|right)$/)
    if (alignOpen) {
      flushBullets()
      currentAlign = alignOpen[1]
      continue
    }
    if (trimmed === ':::' && currentAlign !== 'left') {
      flushBullets()
      currentAlign = 'left'
      continue
    }
    if (!trimmed) {
      flushBullets()
      continue
    }
    const imgMatch = line.match(/^!\[([^\]]*)\]\(([^\s)]+)\)\s*$/)
    if (imgMatch) {
      flushBullets()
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
      flushBullets()
      blocks.push({ type: 'divider' })
      continue
    }
    if (line.startsWith('## ')) {
      flushBullets()
      blocks.push({ type: 'heading', text: line.slice(3), align: currentAlign })
      continue
    }
    if (line.startsWith('> 💡 ')) {
      flushBullets()
      blocks.push({ type: 'callout', text: line.slice(4), align: currentAlign })
      continue
    }
    if (line.startsWith('> ')) {
      flushBullets()
      blocks.push({ type: 'quote', text: line.slice(2), align: currentAlign })
      continue
    }
    if (line.startsWith('- ')) {
      bullets.push(line.slice(2))
      continue
    }
    flushBullets()
    blocks.push({ type: 'paragraph', text: line, align: currentAlign })
  }
  flushBullets()
  return blocks
}

const renderedPostBlocks = computed(() => parseBlogBlocks(detail.value?.post?.content || ''))
const renderedNoticeBlocks = computed(() => parseBlogBlocks(noticeDetail.value?.content || ''))

const extraGalleryImages = computed(() => {
  const all = (detail.value?.imageUrls || []).filter(isSafeImageUrl)
  const inlineUrls = new Set(renderedPostBlocks.value.filter(b => b.type === 'image').map(b => b.url))
  return all.filter(url => !inlineUrls.has(url))
})

function formatDate(value) {
  return value ? new Date(value).toLocaleDateString('ko-KR') : ''
}
</script>

<template>
  <div class="os-app cm-app">
    <div class="os-toolbar cm-toolbar">
      <button v-if="draft" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="draft = null">
        <OsIcon name="back" :size="14"/>
        <span>게시글 목록</span>
      </button>
      <RouterLink v-else-if="selectedId || selectedNoticeId" class="os-btn os-btn--sm" to="/community">
        <OsIcon name="back" :size="14"/>
        <span>게시글 목록</span>
      </RouterLink>
      <div v-else class="cm-toolbar__title">
        <OsIcon name="community" :size="16"/>
        <strong>커뮤니티 게시판</strong>
      </div>

      <span class="os-toolbar__spacer"/>

      <button
        v-if="admin && !draft && !selectedId && !selectedNoticeId"
        type="button"
        class="os-btn os-btn--sm"
        :aria-pressed="moderation"
        @click="moderation = !moderation"
      >
        <OsIcon name="lock" :size="13"/>
        <span>{{ moderation ? '일반 게시판' : '게시글 관리' }}</span>
      </button>
      <button
        v-if="!draft"
        type="button"
        class="os-btn os-btn--lime os-btn--sm"
        @click="startDraft()"
      >
        <OsIcon name="edit" :size="13"/>
        <span>글쓰기</span>
      </button>
    </div>

    <nav v-if="!draft && !selectedId && !selectedNoticeId && !moderation" class="os-tabs cm-tabs" aria-label="게시글 분류">
      <button
        type="button"
        class="os-tab"
        :class="{ 'is-active': activityTab === 'all' && !board }"
        :aria-pressed="activityTab === 'all' && !board"
        @click="selectBoard('')"
      >
        전체
      </button>
      <button
        v-for="(label, key) in boards"
        :key="key"
        type="button"
        class="os-tab"
        :class="{ 'is-active': activityTab === 'all' && board === key }"
        :aria-pressed="activityTab === 'all' && board === key"
        @click="selectBoard(key)"
      >
        {{ label }}
      </button>
      <span class="cm-tabs__divider" aria-hidden="true" />
      <button
        type="button"
        class="os-tab cm-tab-mine"
        :class="{ 'is-active': activityTab === 'my-posts' }"
        :aria-pressed="activityTab === 'my-posts'"
        @click="selectActivityTab('my-posts')"
      >
        내 글 보기
      </button>
      <button
        type="button"
        class="os-tab cm-tab-mine"
        :class="{ 'is-active': activityTab === 'my-comments' }"
        :aria-pressed="activityTab === 'my-comments'"
        @click="selectActivityTab('my-comments')"
      >
        내 댓글 보기
      </button>
    </nav>

    <section ref="contentRef" class="os-content cm-content" aria-label="여행 게시판">
      <p v-if="actionError" class="os-alert" role="alert">
        <OsIcon name="info" :size="15"/>
        <span>{{ actionError }}</span>
      </p>

      <!-- Notion-Style Blog Compose / Edit Form -->
      <form v-if="draft" class="os-panel cm-compose" @submit.prevent="savePost">
        <div class="cm-compose__head">
          <OsIcon name="edit" :size="16"/>
          <h2>
            {{ draft.noticeId ? '공지사항 수정' : draft.postId ? '게시글 수정' : admin ? '새 공지사항 작성' : '새 블로그 게시글 작성' }}
          </h2>
          <span v-if="admin && !draft.postId" class="os-badge os-badge--lime">상단 공지 자동 등록</span>
          <span v-else class="os-badge os-badge--lime">NOTION STYLE</span>
          <label v-if="!admin || draft.postId" class="cm-compose__board-pick">
            <span class="sr-only">게시판 선택</span>
            <select v-model="draft.boardType" class="os-select cm-compose__board-select" :disabled="busy" aria-label="게시판">
              <option v-for="(label, key) in boards" :key="key" :value="key">{{ label }}</option>
            </select>
          </label>
        </div>

        <div class="cm-compose__body">
          <p v-if="admin && !draft.postId" class="os-alert os-alert--info" role="status">
            <OsIcon name="bell" :size="14"/>
            <span>관리자 계정으로 작성한 글은 커뮤니티 상단 공지사항에 자동으로 등록됩니다.</span>
          </p>

          <NotionBlogEditor
            v-model="draft.content"
            v-model:title="draft.title"
            v-model:images-value="draft.images"
            :disabled="busy"
          />

          <details v-if="!admin || draft.postId" class="os-well cm-details" :open="Boolean(draft.planId)">
            <summary class="cm-details__summary">
              <OsIcon name="map" :size="14"/>
              <span>여행 일정 지도 첨부</span>
            </summary>
            <div class="cm-details__body">
              <div v-if="draft.planId" class="os-alert os-alert--ok cm-plan-attached-pill">
                <OsIcon name="map" :size="14"/>
                <span>{{ draft.planTitle || `여행 일정 #${draft.planId}` }} (일정과 카카오 지도가 게시글에 함께 첨부됩니다)</span>
                <button type="button" class="os-btn os-btn--ghost os-btn--sm" @click="draft.planId = ''; draft.planTitle = ''">첨부 해제</button>
              </div>
              <div>
                <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="loadPlans">
                  <OsIcon name="calendar" :size="13"/>
                  <span>내 공개 여행 일정 불러오기</span>
                </button>
              </div>
              <label v-if="publicPlans.length" class="os-field">
                <span>공개 여행 일정</span>
                <select v-model="draft.planId" class="os-select" :disabled="busy">
                  <option :value="draft.originalPlanId || ''">{{ draft.originalPlanId ? '기존 일정 유지' : '첨부 안 함' }}</option>
                  <option v-for="item in publicPlans" :key="item.planId" :value="String(item.planId)">{{ item.title }}</option>
                </select>
              </label>
              <p v-if="attachmentsError" class="os-alert os-alert--info" role="status">{{ attachmentsError }}</p>
            </div>
          </details>

          <div class="cm-actions">
            <button class="os-btn os-btn--primary" :disabled="busy">
              <OsIcon name="check" :size="14"/>
              <span>{{ admin && !draft.postId ? '공지사항 등록' : '게시글 발행' }}</span>
            </button>
            <button type="button" class="os-btn" :disabled="busy" @click="draft = null">취소</button>
          </div>
        </div>
      </form>

      <!-- Notice Detail View -->
      <template v-else-if="selectedNoticeId">
        <p v-if="noticeDetailError" class="os-alert" role="alert">
          <OsIcon name="info" :size="15"/>
          <span>{{ noticeDetailError }}</span>
        </p>
        <div v-else-if="!noticeDetail" class="os-well os-empty" role="status">
          <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
          <p>공지사항을 불러오는 중이에요.</p>
        </div>
        <article v-else class="os-panel cm-article">
          <header class="cm-article__head">
            <div class="cm-article__meta">
              <span class="os-badge" :class="noticeDetail.isPinned ? 'os-badge--lime' : 'os-badge--blue'">
                {{ noticeDetail.isPinned ? '필독 공지' : '공지사항' }}
              </span>
              <span class="os-meta">
                <span class="os-mono">{{ formatDate(noticeDetail.createdAt) }}</span> · 조회 <span class="os-mono">{{ noticeDetail.viewCount }}</span>
              </span>
            </div>
            <h2 class="cm-article__title">{{ noticeDetail.title }}</h2>
          </header>
          <div class="cm-article__body cm-blog-body">
            <template v-for="(blk, idx) in renderedNoticeBlocks" :key="'nb-' + idx">
              <h3 v-if="blk.type === 'heading'" class="cm-blog-h3" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</h3>
              <div v-else-if="blk.type === 'callout'" class="cm-blog-callout" :class="`is-text-${blk.align || 'left'}`">
                <span aria-hidden="true">💡</span>
                <p>{{ blk.text }}</p>
              </div>
              <blockquote v-else-if="blk.type === 'quote'" class="cm-blog-quote" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</blockquote>
              <ul v-else-if="blk.type === 'bullets'" class="cm-blog-list" :class="`is-text-${blk.align || 'left'}`">
                <li v-for="(li, liIdx) in blk.items" :key="liIdx">{{ li }}</li>
              </ul>
              <hr v-else-if="blk.type === 'divider'" class="cm-blog-divider">
              <figure
                v-else-if="blk.type === 'image'"
                class="cm-blog-figure"
                :class="`is-align-${blk.align || 'left'}`"
                :style="blk.widthPct ? { width: blk.widthPct + '%' } : undefined"
              >
                <img class="community-attachment" :src="resolveMediaUrl(blk.url)" :alt="blk.caption || ''" loading="lazy">
                <figcaption v-if="blk.caption && blk.caption !== '사진 설명'">{{ blk.caption }}</figcaption>
              </figure>
              <p v-else class="community-content" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</p>
            </template>
          </div>
          <footer v-if="admin" class="cm-article__foot">
            <div class="cm-actions">
              <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="editNotice">
                <OsIcon name="edit" :size="13"/>
                <span>공지 수정</span>
              </button>
              <button type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="deleteNotice">
                <OsIcon name="trash" :size="13"/>
                <span>공지 삭제</span>
              </button>
            </div>
          </footer>
        </article>
      </template>

      <!-- Detail View -->
      <template v-else-if="selectedId">
        <p v-if="detailError" class="os-alert" role="alert">
          <OsIcon name="info" :size="15"/>
          <span>{{ detailError }}</span>
        </p>
        <div v-else-if="!detail" class="os-well os-empty" role="status">
          <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
          <p>게시글을 불러오는 중이에요.</p>
        </div>
        <article v-else class="cm-detail">
          <div class="os-panel cm-article">
            <header class="cm-article__head">
              <div class="cm-article__meta">
                <span class="os-badge" :class="boardBadge[detail.post.boardType] || 'os-badge--blue'">
                  {{ boardLabel(detail.post.boardType) }}
                </span>
                <span class="os-meta">
                  {{ detail.post.nickname }} · <span class="os-mono">{{ formatDate(detail.post.createdAt) }}</span> · 조회 <span class="os-mono">{{ detail.post.viewCount }}</span>
                </span>
              </div>
              <h2 class="cm-article__title">{{ detail.post.title }}</h2>
            </header>

            <div class="cm-article__body cm-blog-body">
              <template v-for="(blk, idx) in renderedPostBlocks" :key="'b-' + idx">
                <h3 v-if="blk.type === 'heading'" class="cm-blog-h3" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</h3>
                <div v-else-if="blk.type === 'callout'" class="cm-blog-callout" :class="`is-text-${blk.align || 'left'}`">
                  <span aria-hidden="true">💡</span>
                  <p>{{ blk.text }}</p>
                </div>
                <blockquote v-else-if="blk.type === 'quote'" class="cm-blog-quote" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</blockquote>
                <ul v-else-if="blk.type === 'bullets'" class="cm-blog-list" :class="`is-text-${blk.align || 'left'}`">
                  <li v-for="(li, liIdx) in blk.items" :key="liIdx">{{ li }}</li>
                </ul>
                <hr v-else-if="blk.type === 'divider'" class="cm-blog-divider">
                <figure
                  v-else-if="blk.type === 'image'"
                  class="cm-blog-figure"
                  :class="`is-align-${blk.align || 'left'}`"
                  :style="blk.widthPct ? { width: blk.widthPct + '%' } : undefined"
                >
                  <img class="community-attachment" :src="resolveMediaUrl(blk.url)" :alt="blk.caption || ''" loading="lazy">
                  <figcaption v-if="blk.caption && blk.caption !== '사진 설명'">{{ blk.caption }}</figcaption>
                </figure>
                <p v-else class="community-content" :class="`is-text-${blk.align || 'left'}`">{{ blk.text }}</p>
              </template>
              <div v-if="extraGalleryImages.length" class="cm-gallery">
                <figure v-for="(url, index) in extraGalleryImages" :key="index" class="os-well cm-gallery__item">
                  <img class="community-attachment" :src="resolveMediaUrl(url)" alt="" loading="lazy">
                </figure>
              </div>
            </div>

            <footer class="cm-article__foot">
              <div class="cm-actions">
                <RouterLink
                  v-if="detail.post.planId"
                  class="os-btn os-btn--sm"
                  :to="{ path: '/trips', query: { planId: detail.post.planId } }"
                >
                  <OsIcon name="calendar" :size="13"/>
                  <span>첨부 일정 보기</span>
                </RouterLink>
                <button
                  type="button"
                  class="os-btn os-btn--sm"
                  :aria-pressed="detail.likes.liked"
                  :disabled="busy"
                  @click="like"
                >
                  <OsIcon name="heart" :size="13"/>
                  <span>좋아요 {{ detail.likes.likeCount }}</span>
                </button>
                <template v-if="isAuthor">
                  <button type="button" class="os-btn os-btn--sm" :disabled="busy" @click="editPost">
                    <OsIcon name="edit" :size="13"/>
                    <span>수정</span>
                  </button>
                  <button type="button" class="os-btn os-btn--sm os-btn--danger" :disabled="busy" @click="deletePost">
                    <OsIcon name="trash" :size="13"/>
                    <span>삭제</span>
                  </button>
                </template>
              </div>
            </footer>
          </div>

          <!-- Attached Travel Plan & Interactive Kakao Map -->
          <section v-if="detail.post.planId" class="os-panel cm-attached-plan" aria-label="첨부 여행 일정 및 지도">
            <header class="cm-attached-plan__head">
              <div class="cm-attached-plan__title">
                <OsIcon name="map" :size="16"/>
                <strong>{{ attachedPlan?.title || '첨부된 여행 일정 지도' }}</strong>
                <span v-if="attachedPlan" class="os-badge os-badge--blue os-mono">
                  {{ attachedPlan.startDate }} ~ {{ attachedPlan.endDate }}
                </span>
              </div>
              <RouterLink class="os-btn os-btn--sm" :to="{ path: '/trips', query: { planId: detail.post.planId } }">
                전체 일정 열기 →
              </RouterLink>
            </header>

            <div v-if="attachedPlanLoading" class="os-empty cm-empty--compact" role="status">
              <p>첨부된 여행 일정 지도를 불러오는 중이에요...</p>
            </div>
            <div v-else-if="attachedPlanError" class="cm-attached-plan__notice">
              <p class="os-meta">{{ attachedPlanError }}</p>
            </div>
            <div v-else-if="attachedPlan?.days?.length" class="cm-attached-plan__body">
              <div class="os-tabs cm-attached-plan__tabs" role="tablist" aria-label="첨부 일정 일차">
                <button
                  v-for="(day, idx) in attachedPlan.days"
                  :key="day.dayId"
                  type="button"
                  role="tab"
                  class="os-tab"
                  :class="{ 'is-active': attachedPlanDayIdx === idx }"
                  :aria-selected="attachedPlanDayIdx === idx"
                  @click="attachedPlanDayIdx = idx"
                >
                  <span class="os-mono">DAY {{ idx + 1 }}</span>
                </button>
              </div>
              <div class="cm-attached-plan__grid">
                <ol v-if="activeAttachedDay?.items?.length" class="cm-attached-plan__stops">
                  <li v-for="(item, idx) in activeAttachedDay.items" :key="item.itemId">
                    <button
                      type="button"
                      class="os-row cm-attached-stop"
                      :class="{ 'is-selected': attachedSelectedStop === String(item.itemId) }"
                      @click="attachedSelectedStop = String(item.itemId)"
                    >
                      <span class="cm-attached-order os-mono">{{ idx + 1 }}</span>
                      <span>{{ item.attractionName }}</span>
                    </button>
                  </li>
                </ol>
                <p v-else class="os-meta">등록된 장소가 없어요.</p>
                <TravelMap
                  v-model="attachedSelectedStop"
                  :stops="attachedMapStops"
                  route
                  map-label="공유된 여행 일정 지도"
                />
              </div>
            </div>
          </section>

          <section class="os-panel cm-comments" aria-label="댓글">
            <div class="cm-comments__head">
              <OsIcon name="community" :size="20"/>
              <h3>{{ detail.post.boardType === 'QNA' ? '답변' : '댓글' }}</h3>
              <span v-if="comments" class="os-badge os-mono">{{ comments.content.length }}</span>
            </div>

            <div class="cm-comments__body">
              <p v-if="commentsError" class="os-alert" role="alert">{{ commentsError }}</p>
              <div v-else-if="!comments" class="os-empty cm-empty--compact" role="status">
                <OsPixelSprites kind="bubble" mood="dots" :size="36"/>
                <p>댓글을 불러오는 중이에요.</p>
              </div>
              <div v-else-if="!comments.content.length" class="os-well os-empty cm-empty--compact">
                <OsPixelSprites kind="ghost" :size="44"/>
                <p>아직 댓글이 없어요.</p>
              </div>

              <div v-else class="cm-comment-list">
                <div
                  v-for="item in comments.content"
                  :key="item.commentId"
                  class="os-well cm-comment"
                  :class="{ 'community-reply': item.parentCommentId, 'is-accepted': item.accepted }"
                >
                  <div class="cm-comment__head">
                    <div class="cm-comment__meta">
                      <span
                        v-if="parseCommentDotEmoji(item.content).emojiId"
                        class="cm-comment__dot-pill"
                        :style="{
                          background: getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.bg,
                          borderColor: getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.border,
                          color: getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.ink,
                        }"
                        :title="getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.label"
                        :aria-label="getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.label"
                      >
                        <CommentDotEmoji :kind="parseCommentDotEmoji(item.content).emojiId" :size="20" />
                      </span>
                      <span v-if="item.parentCommentId" class="os-badge">답글</span>
                      <strong class="cm-comment__author">{{ item.nickname }}</strong>
                      <span class="os-meta os-mono">{{ formatDate(item.createdAt) }}</span>
                      <strong v-if="item.accepted" class="os-badge os-badge--lime">채택된 답변</strong>
                    </div>

                    <div v-if="auth.member" class="cm-comment__actions" role="group" aria-label="댓글 작업">
                      <button
                        v-if="!item.parentCommentId"
                        type="button"
                        class="os-btn os-btn--sm cm-comment__icon-btn"
                        title="답글"
                        aria-label="답글"
                        :disabled="busy"
                        @click="resetComment(); replyTo = item"
                      >
                        <svg class="cm-comment__svg" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                          <path d="M6.2 4.2 2.5 7.5l3.7 3.3" />
                          <path d="M3 7.5h6.5a4 4 0 0 1 4 4v.8" />
                        </svg>
                      </button>
                      <button
                        v-if="auth.member.memberId === item.memberId"
                        type="button"
                        class="os-btn os-btn--sm cm-comment__icon-btn"
                        title="수정"
                        aria-label="수정"
                        :disabled="busy"
                        @click="startEditComment(item)"
                      >
                        <OsIcon name="edit" :size="13"/>
                      </button>
                      <button
                        v-if="admin || auth.member.memberId === item.memberId"
                        type="button"
                        class="os-btn os-btn--sm os-btn--danger cm-comment__icon-btn"
                        title="삭제"
                        aria-label="삭제"
                        :disabled="busy"
                        @click="commentAction(item)"
                      >
                        <OsIcon name="trash" :size="13"/>
                      </button>
                      <button
                        v-if="isAuthor && detail.post.boardType === 'QNA' && !item.parentCommentId && !item.accepted"
                        type="button"
                        class="os-btn os-btn--sm os-btn--lime cm-comment__accept-btn"
                        title="답변 채택"
                        aria-label="답변 채택"
                        :disabled="busy"
                        @click="commentAction(item, true)"
                      >
                        <OsIcon name="check" :size="12"/>
                        <span>채택</span>
                      </button>
                    </div>
                  </div>
                  <p class="community-content">{{ parseCommentDotEmoji(item.content).text }}</p>
                </div>
              </div>

              <div v-if="comments?.totalPages > 1" class="cm-pagination">
                <button type="button" class="os-btn os-btn--sm" :disabled="!commentPage" @click="commentPage--">이전 댓글</button>
                <span class="os-badge os-mono">{{ commentPage + 1 }} / {{ comments.totalPages }}</span>
                <button type="button" class="os-btn os-btn--sm" :disabled="!comments.hasNext" @click="commentPage++">다음 댓글</button>
              </div>

              <form v-if="auth.member" class="os-group cm-comment-form" @submit.prevent="saveComment">
                <div class="cm-dot-picker" role="group" aria-label="댓글 도트 표정 선택">
                  <span class="cm-dot-picker__label os-mono">DOT MOOD</span>
                  <div class="cm-dot-picker__list">
                    <button
                      v-for="mood in COMMENT_DOT_EMOJIS"
                      :key="mood.id"
                      type="button"
                      class="cm-dot-btn"
                      :class="{ 'is-selected': commentEmoji === mood.id }"
                      :style="commentEmoji === mood.id ? { background: mood.bg, borderColor: mood.border, color: mood.ink } : undefined"
                      :aria-pressed="commentEmoji === mood.id"
                      :aria-label="`도트 표정 ${mood.label}`"
                      :title="mood.label"
                      :disabled="busy"
                      @click="toggleCommentEmoji(mood.id)"
                    >
                      <CommentDotEmoji :kind="mood.id" :size="24" />
                    </button>
                  </div>
                </div>
                <label class="os-field">
                  <span>{{ editingComment ? '댓글 수정' : replyTo ? replyTo.nickname + '님에게 답글' : '댓글 작성' }}</span>
                  <textarea v-model="commentText" class="os-textarea" required maxlength="2000" rows="3" :readonly="busy"></textarea>
                </label>
                <div class="cm-actions">
                  <button class="os-btn os-btn--primary os-btn--sm" :disabled="busy || !commentText.trim()">
                    <OsIcon name="send" :size="13"/>
                    <span>저장</span>
                  </button>
                  <button v-if="editingComment || replyTo" type="button" class="os-btn os-btn--sm" :disabled="busy" @click="resetComment">
                    취소
                  </button>
                </div>
              </form>
              <div v-else class="cm-login-prompt">
                <button type="button" class="os-btn os-btn--primary os-btn--sm" @click="login()">
                  <OsIcon name="user" :size="13"/>
                  <span>로그인하고 댓글 쓰기</span>
                </button>
              </div>
            </div>
          </section>
        </article>
      </template>

      <!-- List View -->
      <template v-else>
        <!-- Pinned / Recent Notices at the very top -->
        <section v-if="!moderation && activityTab === 'all' && (noticesLoading || notices.length)" class="os-panel cm-notices" aria-label="공지사항">
          <header class="cm-notices__head">
            <div class="cm-notices__title">
              <OsIcon name="bell" :size="15"/>
              <strong>공지사항</strong>
              <span v-if="notices.length" class="os-badge os-badge--lime os-mono">{{ notices.length }}</span>
            </div>
          </header>
          <p v-if="noticesLoading && !notices.length" class="os-meta cm-notices__loading" role="status">공지사항을 불러오는 중이에요...</p>
          <div v-else class="cm-notices__list">
            <button
              v-for="item in notices"
              :key="item.noticeId"
              type="button"
              class="os-row cm-notice-row"
              @click="openNotice(item.noticeId)"
            >
              <span class="os-badge" :class="item.isPinned ? 'os-badge--lime' : 'os-badge--blue'">
                {{ item.isPinned ? '고정' : '공지' }}
              </span>
              <span class="cm-dispatch-body">
                <strong class="cm-dispatch-title">{{ item.title }}</strong>
                <small class="os-meta os-mono">{{ formatDate(item.createdAt) }} · 조회 {{ item.viewCount }}</small>
              </span>
              <OsIcon name="chevron" :size="14" class="cm-dispatch-arrow"/>
            </button>
          </div>
        </section>

        <div class="os-panel cm-banner">
          <div class="cm-banner__copy">
            <span class="os-kicker">
              {{ activityTab === 'my-posts' ? 'MY ACTIVITY // POSTS' : activityTab === 'my-comments' ? 'MY ACTIVITY // COMMENTS' : 'TRIPBIT BBS // COMMUNITY' }}
            </span>
            <h1>
              {{ activityTab === 'my-posts' ? '내가 쓴 글' : activityTab === 'my-comments' ? '내가 쓴 댓글' : '커뮤니티' }}
            </h1>
            <p class="os-meta">
              {{ activityTab === 'my-posts'
                ? '커뮤니티에 작성한 내 게시글을 한눈에 모아볼 수 있어요.'
                : activityTab === 'my-comments'
                  ? '내가 남긴 댓글을 확인하고 해당 게시글로 바로 이동할 수 있어요.'
                  : '여행 후기와 코스를 나누고 궁금한 점을 물어보세요.' }}
            </p>
          </div>
        </div>

        <form v-if="!moderation" class="cm-search-bar" role="search" @submit.prevent="search = keyword.trim()">
          <div class="os-search cm-search-input">
            <OsIcon name="search" :size="15"/>
            <input
              v-model="keyword"
              class="os-input"
              type="search"
              maxlength="100"
              aria-label="게시글 검색어"
              :placeholder="activityTab === 'my-comments' ? '내 댓글 또는 게시글 제목 검색' : '제목 또는 내용 검색'"
            >
          </div>
          <button type="submit" class="os-btn os-btn--primary">검색</button>
        </form>

        <p v-else class="os-alert os-alert--info" role="status">
          <OsIcon name="lock" :size="15"/>
          <span>관리자 모드 · 게시글 공개 상태를 전환할 수 있어요.</span>
        </p>

        <div v-if="!moderation && activityTab !== 'all' && !auth.member" class="os-well os-empty">
          <OsPixelSprites kind="ghost" :size="44"/>
          <p>{{ activityTab === 'my-posts' ? '로그인하면 내가 쓴 글을 모아볼 수 있어요.' : '로그인하면 내가 쓴 댓글을 모아볼 수 있어요.' }}</p>
          <button type="button" class="os-btn os-btn--primary os-btn--sm" @click="login()">
            <OsIcon name="user" :size="13"/>
            <span>로그인하기</span>
          </button>
        </div>

        <div v-else-if="loading" class="os-well os-empty" role="status">
          <OsPixelSprites kind="bubble" mood="dots" :size="40"/>
          <p>{{ activityTab === 'my-comments' ? '내 댓글을 불러오는 중이에요.' : '게시글을 불러오는 중이에요.' }}</p>
        </div>

        <div v-else-if="listError" class="os-alert" role="alert">
          <OsIcon name="info" :size="15"/>
          <span class="cm-error-text">{{ listError }}</span>
          <button type="button" class="os-btn os-btn--sm" @click="refreshList++">다시 시도</button>
        </div>

        <!-- My Comments List -->
        <template v-else-if="!moderation && activityTab === 'my-comments'">
          <div v-if="!myComments?.content?.length" class="os-well os-empty">
            <OsPixelSprites kind="ghost" :size="44"/>
            <p>작성한 댓글이 없어요.</p>
          </div>

          <div v-else class="os-well cm-list-well">
            <article v-for="item in myComments.content" :key="item.commentId" class="cm-post-entry">
              <button
                type="button"
                class="os-row console-dispatch cm-my-comment-row"
                @click="openPost(item.postId)"
              >
                <span
                  v-if="parseCommentDotEmoji(item.content).emojiId"
                  class="cm-my-comment-emoji"
                  :title="getCommentDotEmoji(parseCommentDotEmoji(item.content).emojiId)?.label"
                >
                  <CommentDotEmoji :kind="parseCommentDotEmoji(item.content).emojiId" :size="24" />
                </span>
                <span class="os-badge" :class="boardBadge[item.postBoardType] || 'os-badge--blue'">
                  {{ boardLabel(item.postBoardType) }}
                </span>
                <span class="cm-dispatch-body">
                  <strong class="cm-dispatch-title">{{ parseCommentDotEmoji(item.content).text }}</strong>
                  <small class="os-meta">
                    원글: {{ item.postTitle }} · {{ formatDate(item.createdAt) }}
                  </small>
                </span>
                <OsIcon name="chevron" :size="14" class="cm-dispatch-arrow"/>
              </button>
            </article>
          </div>

          <nav v-if="myComments?.totalPages > 1" class="cm-pagination" aria-label="내 댓글 페이지">
            <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
              <OsIcon name="back" :size="12"/>
              <span>이전</span>
            </button>
            <span class="os-badge os-mono">{{ page + 1 }} / {{ myComments.totalPages }}</span>
            <button type="button" class="os-btn os-btn--sm" :disabled="!myComments.hasNext" @click="page++">
              <span>다음</span>
              <OsIcon name="forward" :size="12"/>
            </button>
          </nav>
        </template>

        <div v-else-if="!list?.content.length" class="os-well os-empty">
          <OsPixelSprites kind="ghost" :size="44"/>
          <p>{{ activityTab === 'my-posts' ? '작성한 게시글이 없어요.' : '게시글이 없어요.' }}</p>
        </div>

        <div v-else class="os-well cm-list-well">
          <article v-for="item in list.content" :key="item.postId" class="cm-post-entry">
            <button
              v-if="item.status !== 'HIDDEN'"
              type="button"
              class="os-row console-dispatch"
              @click="openPost(item.postId)"
            >
              <span class="os-badge" :class="boardBadge[item.boardType] || 'os-badge--blue'">
                {{ boardLabel(item.boardType) }}
              </span>
              <span class="cm-dispatch-body">
                <strong class="cm-dispatch-title">{{ item.title }}</strong>
                <small class="os-meta">{{ boardLabel(item.boardType) }} · {{ item.nickname || formatDate(item.createdAt) }}</small>
              </span>
              <OsIcon name="chevron" :size="14" class="cm-dispatch-arrow"/>
            </button>
            <div v-else class="os-row cm-hidden-row">
              <span class="os-badge os-badge--coral">숨김</span>
              <strong>{{ item.title }} · 숨김</strong>
            </div>

            <div v-if="moderation" class="cm-mod-actions" aria-label="게시글 관리">
              <button
                type="button"
                class="os-btn os-btn--sm"
                :class="item.status === 'HIDDEN' ? 'os-btn--lime' : 'os-btn--danger'"
                :disabled="busy"
                @click="changeVisibility(item)"
              >
                {{ item.status === 'HIDDEN' ? '다시 공개' : '숨기기' }}
              </button>
            </div>
          </article>
        </div>

        <nav v-if="list?.totalPages > 1" class="cm-pagination" aria-label="게시글 페이지">
          <button type="button" class="os-btn os-btn--sm" :disabled="!page" @click="page--">
            <OsIcon name="back" :size="12"/>
            <span>이전</span>
          </button>
          <span class="os-badge os-mono">{{ page + 1 }} / {{ list.totalPages }}</span>
          <button type="button" class="os-btn os-btn--sm" :disabled="!list.hasNext" @click="page++">
            <span>다음</span>
            <OsIcon name="forward" :size="12"/>
          </button>
        </nav>
      </template>
    </section>

    <footer class="os-statusbar">
      <span>
        {{ moderation
          ? '관리자 모드'
          : selectedNoticeId
            ? `공지 #${selectedNoticeId}`
            : selectedId
              ? `게시글 #${selectedId}`
              : activityTab === 'my-posts'
                ? '내 글 보기'
                : activityTab === 'my-comments'
                  ? '내 댓글 보기'
                  : `분류: ${board ? boards[board] : '전체'}` }}
      </span>
      <span v-if="!selectedId && !selectedNoticeId && activityTab === 'my-comments' && myComments" class="os-mono">{{ myComments.content.length }}건 표시</span>
      <span v-else-if="!selectedId && !selectedNoticeId && list" class="os-mono">{{ list.content.length }}건 표시</span>
      <span class="os-mono">{{ auth.member ? auth.member.nickname : '게스트' }}</span>
    </footer>
  </div>
</template>

<style scoped>
.cm-app {
  height: 100%;
  min-height: 0;
  overflow: hidden;
}

.cm-toolbar {
  flex: none;
}

.cm-tabs {
  flex: none;
  padding: 6px 12px 0;
  min-height: 38px;
  overflow-x: auto;
  flex-wrap: nowrap;
  z-index: 4;
}

.cm-tabs .os-tab {
  top: 0;
  flex: none;
  min-height: 32px;
  margin-bottom: -1px;
}

.cm-tabs__divider {
  width: 1px;
  height: 18px;
  margin: 0 6px;
  align-self: center;
  background: var(--os-line-strong);
  flex: none;
}

.cm-tab-mine {
  font-weight: 700;
}

.cm-dot-picker {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 8px;
  margin-bottom: 8px;
  border-bottom: 1px dashed var(--os-line);
}

.cm-dot-picker__label {
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: 0.06em;
  color: var(--os-blue-700);
}

.cm-dot-picker__list {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.cm-dot-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  padding: 4px;
  border: 1.5px solid var(--os-line);
  border-radius: 6px;
  background: var(--os-white);
  color: var(--os-ink-2);
  box-shadow: 0 2px 0 rgba(24, 58, 138, 0.08);
  transition: transform 120ms ease, border-color 120ms ease, background 120ms ease;
}

.cm-dot-btn:hover {
  border-color: var(--os-blue-400);
  background: var(--os-sky-25);
  transform: translateY(-1px);
}

.cm-dot-btn.is-selected {
  transform: translateY(-1px);
  box-shadow: 0 2px 0 rgba(15, 23, 42, 0.16);
}

.cm-comment__dot-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 2px;
  border: 1.5px solid var(--os-line);
  border-radius: 6px;
  line-height: 1;
}

.cm-my-comment-emoji {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: 1px solid var(--os-line);
  border-radius: 6px;
  background: var(--os-white);
  flex: none;
}

.cm-app > .os-statusbar {
  flex: none;
}

.cm-compose__board-pick {
  margin-left: auto;
}

.cm-compose__board-select {
  width: auto;
  min-width: 112px;
  min-height: 28px;
  padding: 3px 8px;
  font-size: var(--os-text-xs);
}

.cm-blog-body {
  display: grid;
  gap: 12px;
}

.cm-blog-h3 {
  font-size: 17px;
  font-weight: 800;
  color: var(--os-blue-700);
  margin-top: 6px;
}

.cm-blog-callout {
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

.cm-blog-quote {
  margin: 0;
  padding: 8px 14px;
  border-left: 3.5px solid var(--os-blue-500);
  border-radius: 0 6px 6px 0;
  background: var(--os-sky-25);
  color: var(--os-ink-2);
  font-style: italic;
}

.cm-blog-list {
  margin: 0;
  padding-left: 20px;
  display: grid;
  gap: 4px;
  color: var(--os-ink);
}

.cm-blog-divider {
  border: 0;
  border-top: 1.5px solid var(--os-line);
  margin: 4px 0;
}

.cm-blog-figure {
  margin: 0;
  display: grid;
  gap: 6px;
  max-width: 100%;
  width: min(560px, 100%);
}

.cm-blog-figure.is-align-left {
  margin-left: 0;
  margin-right: auto;
}

.cm-blog-figure.is-align-center {
  margin-left: auto;
  margin-right: auto;
}

.cm-blog-figure.is-align-right {
  margin-left: auto;
  margin-right: 0;
}

.cm-blog-figure img {
  width: 100%;
  height: auto;
  max-height: 480px;
  object-fit: contain;
  border-radius: 8px;
  border: 1px solid var(--os-line);
  background: #f8fbff;
}

.cm-blog-figure figcaption {
  font-size: var(--os-text-xs);
  color: var(--os-ink-3);
}

.cm-toolbar__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--os-text-sm);
  color: var(--os-blue-700);
}

.cm-notices {
  overflow: hidden;
  border-color: var(--os-blue-400);
}

.cm-notices__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-bottom: 1px solid var(--os-line);
  background: linear-gradient(180deg, rgba(240, 248, 255, .98) 0%, rgba(220, 238, 255, .92) 100%);
}

.cm-notices__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--os-text-sm);
  color: var(--os-blue-700);
}

.cm-notices__loading {
  padding: 10px 12px;
}

.cm-notices__list {
  display: grid;
  background: var(--os-white);
}

.cm-notice-row {
  border-bottom: 1px solid var(--os-line-soft);
}

.cm-notice-row:last-child {
  border-bottom: 0;
}

.cm-content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-bottom: 28px;
}

.cm-content > * {
  flex-shrink: 0;
}

.cm-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 16px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .96) 0%, rgba(231, 243, 255, .9) 100%);
}

.cm-banner__copy {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.cm-banner__copy h1 {
  font-size: var(--os-text-xl);
}

.cm-search-bar {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cm-search-input {
  flex: 1;
  min-width: 0;
}

.cm-error-text {
  flex: 1;
}

.cm-list-well {
  overflow: hidden;
}

.cm-post-entry {
  display: flex;
  align-items: center;
  border-bottom: 1px solid var(--os-line-soft);
}

.cm-post-entry:last-child {
  border-bottom: 0;
}

.console-dispatch {
  flex: 1;
  min-width: 0;
  border-bottom: 0;
}

.cm-dispatch-body {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}

.cm-dispatch-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--os-text-md);
}

.cm-dispatch-arrow {
  color: var(--os-ink-3);
}

.cm-hidden-row {
  flex: 1;
  min-width: 0;
  border-bottom: 0;
  color: var(--os-ink-3);
}

.cm-mod-actions {
  padding: 0 12px 0 6px;
  flex: none;
}

.cm-compose {
  overflow: visible;
}

.cm-compose__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.cm-compose__head h2 {
  font-size: var(--os-text-md);
}

.cm-compose__body {
  display: grid;
  gap: 12px;
  padding: 14px;
}

.cm-group {
  display: grid;
  gap: 10px;
}

.cm-details {
  padding: 8px 12px;
}

.cm-details__summary {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  font-size: var(--os-text-sm);
  font-weight: 650;
  color: var(--os-blue-700);
}

.cm-details__body {
  display: grid;
  gap: 10px;
  padding-top: 10px;
}

.cm-detail {
  display: grid;
  gap: 14px;
}

.cm-article {
  overflow: hidden;
}

.cm-article__head {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.cm-article__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.cm-article__title {
  font-size: var(--os-text-xl);
}

.cm-article__body {
  display: grid;
  gap: 14px;
  padding: 16px;
}

.community-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.65;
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

.cm-blog-callout.is-text-center {
  justify-content: center;
}

.cm-blog-callout.is-text-right {
  justify-content: flex-end;
}

.cm-blog-list.is-text-center,
.cm-blog-list.is-text-right {
  list-style-position: inside;
  padding-left: 0;
}

.cm-blog-quote.is-text-right {
  border-left: 0;
  border-right: 3.5px solid var(--os-blue-500);
  border-radius: 6px 0 0 6px;
}

.cm-gallery {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 10px;
}

.cm-gallery__item {
  margin: 0;
  padding: 6px;
  display: grid;
  place-items: center;
  background: var(--os-sky-25);
}

.community-attachment {
  max-width: 100%;
  max-height: 28rem;
  object-fit: contain;
  border-radius: var(--os-radius-xs);
}

.cm-article__foot {
  padding: 10px 16px;
  border-top: 1px solid var(--os-line-soft);
  background: var(--os-sky-25);
}

.cm-island {
  display: grid;
  gap: 8px;
}

.cm-island__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  list-style: none;
}

.cm-comments {
  overflow: hidden;
}

.cm-comments__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.cm-comments__head h3 {
  font-size: var(--os-text-md);
}

.cm-comments__body {
  display: grid;
  gap: 12px;
  padding: 14px;
}

.cm-comment-list {
  display: grid;
  gap: 8px;
}

.cm-comment {
  display: grid;
  gap: 6px;
  padding: 10px 12px;
}

.cm-comment__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.cm-comment__actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  flex: none;
}

.cm-comment__icon-btn {
  width: 26px;
  height: 26px;
  min-height: 26px;
  padding: 0;
  display: inline-grid;
  place-items: center;
  border-radius: 6px;
}

.cm-comment__svg {
  width: 13px;
  height: 13px;
  display: block;
}

.cm-comment__accept-btn {
  min-height: 26px;
  padding: 0 7px;
  font-size: 11px;
}

.cm-comment.is-accepted {
  border-color: var(--os-lime-border);
  background: linear-gradient(180deg, rgba(245, 255, 184, .45) 0%, var(--os-white) 100%);
}

.community-reply {
  margin-inline-start: 20px;
  border-left: 3px solid var(--os-sky-300);
}

.cm-comment__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.cm-comment__author {
  font-size: var(--os-text-sm);
}

.cm-comment-form {
  display: grid;
  gap: 10px;
}

.cm-login-prompt {
  display: flex;
  justify-content: flex-start;
}

.cm-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.cm-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}

.cm-plan-attached-pill {
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
}

.cm-attached-plan {
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.cm-attached-plan__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 14px;
  border-bottom: 1px solid var(--os-line);
  background: var(--os-sky-25);
}

.cm-attached-plan__title {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  color: var(--os-ink);
}

.cm-attached-plan__notice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 14px;
}

.cm-attached-plan__tabs {
  overflow-x: auto;
  flex-wrap: nowrap;
}

.cm-attached-plan__grid {
  display: grid;
  grid-template-columns: minmax(210px, 0.85fr) minmax(0, 1.35fr);
  gap: 12px;
  padding: 12px 14px;
  align-items: start;
}

.cm-attached-plan__stops {
  list-style: none;
  display: grid;
  gap: 4px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  overflow: hidden;
}

.cm-attached-stop {
  padding: 8px 10px;
  font-size: var(--os-text-sm);
}

.cm-attached-order {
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

@media (max-width: 780px) {
  .cm-attached-plan__grid {
    grid-template-columns: 1fr;
  }
}

.cm-empty--compact {
  padding: 24px 16px;
}

@media (max-width: 560px) {
  .cm-content {
    padding: 12px;
  }

  .cm-post-entry {
    flex-wrap: wrap;
  }

  .cm-mod-actions {
    width: 100%;
    padding: 0 12px 10px;
    display: flex;
    justify-content: flex-end;
  }

  .community-reply {
    margin-inline-start: 10px;
  }
}
</style>
