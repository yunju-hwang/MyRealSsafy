<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import { useAuth } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const boards = { FREE: '자유', REVIEW: '여행 후기', COURSE: '코스 추천', ISLAND: '여행섬', QNA: '질문' }
const van = import.meta.env.BASE_URL + 'collage/community-travel-van.png'
const board = ref('')
const keyword = ref('')
const search = ref('')
const page = ref(0)
const list = ref(null)
const detail = ref(null)
const selectedId = computed(() => typeof route.query.post === 'string' && /^[1-9]\d*$/.test(route.query.post) ? route.query.post : null)
const comments = ref(null)
const commentPage = ref(0)
const commentText = ref('')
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
const sharedIsland = ref(null)
const moderation = ref(false)
const admin = computed(() => auth.member?.role === 'ADMIN')
const isAuthor = computed(() => auth.member?.memberId === detail.value?.post.memberId && Boolean(auth.member))
const refreshList = ref(0)
const refreshDetail = ref(0)
const refreshComments = ref(0)

function login(query = {}, course = null) {
  const next = router.resolve({ path: '/community', query: { ...route.query, ...query } }).fullPath
  return router.push({ path: '/login', query: { next }, state: { courseDraft: course } })
}

watch([board, search, moderation], () => { page.value = 0 }, { flush: 'sync' })
watch([board, search, page, moderation, refreshList], async ([type, term, index, manage], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  loading.value = true
  listError.value = ''
  list.value = null
  try {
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

function resetComment() {
  commentText.value = ''
  editingComment.value = null
  replyTo.value = null
}

watch(selectedId, () => {
  commentPage.value = 0
  detailError.value = ''
  actionError.value = ''
  sharedIsland.value = null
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

function openPost(id) {
  return router.push({ path: '/community', query: { post: id } })
}

function makeDraft(course) {
  return { boardType: course ? 'COURSE' : 'FREE', title: course?.title || '',
    content: course?.days?.map((day, index) => `DAY ${index + 1} · ${day.join(' → ')}`).join('\n') || '',
    planId: '', islandId: '', images: '' }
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
  draft.value = { ...post, originalPlanId: post.planId, originalIslandId: post.islandId, images: imageUrls.join('\n') }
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

async function showIsland(id) {
  if (sharedIsland.value?.islandId === id) {
    sharedIsland.value = null
    return
  }
  const post = selectedId.value
  actionError.value = ''
  try {
    const island = await api('/islands/' + id)
    if (selectedId.value === post) sharedIsland.value = island
  } catch (error) {
    if (selectedId.value === post) actionError.value = error.message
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
    const body = { boardType: input.boardType, title: input.title.trim(), content: input.content.trim(), imageUrls }
    if (input.planId && input.planId !== input.originalPlanId) body.planId = Number(input.planId)
    if (input.islandId && Number(input.islandId) !== input.originalIslandId) body.islandId = Number(input.islandId)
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
  const content = commentText.value.trim()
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

function formatDate(value) {
  return value ? new Date(value).toLocaleDateString('ko-KR') : ''
}
</script>

<template>
  <div class="remaining-page mission-community">
    <header class="console-band console-feed-banner community-road-banner">
      <div><h1>커뮤니티</h1><p>여행 후기와 코스를 나누고 궁금한 점을 물어보세요.</p></div>
      <img class="community-travel-van" :src="van" width="450" height="300" alt="">
    </header>
    <section class="panel stack" aria-label="여행 게시판">
      <div class="actions">
        <RouterLink v-if="selectedId" class="secondary" to="/community">게시글 목록</RouterLink>
        <RouterLink v-else class="secondary" to="/hot-places">핫플레이스</RouterLink>
        <RouterLink v-if="!selectedId" class="secondary" to="/tourism-updates">공지·관광 소식</RouterLink>
        <button v-if="!draft" type="button" class="primary" @click="startDraft()">글쓰기</button>
        <button v-if="admin && !selectedId" type="button" class="secondary" :aria-pressed="moderation" @click="moderation = !moderation">
          {{ moderation ? '일반 게시판' : '게시글 관리' }}
        </button>
      </div>
      <p v-if="actionError" role="alert">{{ actionError }}</p>
      <form v-if="draft" class="stack" @submit.prevent="savePost">
        <h2>{{ draft.postId ? '게시글 수정' : '게시글 작성' }}</h2>
        <label class="field">게시판<select v-model="draft.boardType" :disabled="busy"><option v-for="(label, key) in boards" :key="key" :value="key">{{ label }}</option></select></label>
        <label class="field">제목<input v-model="draft.title" maxlength="200" required :readonly="busy"></label>
        <label class="field">내용<textarea v-model="draft.content" maxlength="10000" rows="6" required :readonly="busy"></textarea></label>
        <details>
          <summary>이미지와 공개 리소스 첨부</summary>
          <div class="stack">
            <label class="field">이미지 주소 (한 줄에 하나)<textarea v-model="draft.images" rows="3" :readonly="busy"></textarea></label>
            <button type="button" class="secondary" :disabled="busy" @click="loadPlans">내 공개 여행 일정 불러오기</button>
            <label v-if="publicPlans.length" class="field">공개 여행 일정
              <select v-model="draft.planId" :disabled="busy">
                <option :value="draft.originalPlanId || ''">{{ draft.originalPlanId ? '기존 일정 유지' : '첨부 안 함' }}</option>
                <option v-for="item in publicPlans" :key="item.planId" :value="item.planId">{{ item.title }}</option>
              </select>
            </label>
            <p v-if="draft.postId && draft.planId">연결된 일정 #{{ draft.planId }}</p>
            <label class="field">내 공개 여행섬 번호<input v-model="draft.islandId" type="number" min="1" step="1" :readonly="busy"></label>
            <p v-if="attachmentsError" role="status">{{ attachmentsError }}</p>
          </div>
        </details>
        <div class="actions"><button class="primary" :disabled="busy">저장</button><button type="button" class="secondary" :disabled="busy" @click="draft = null">취소</button></div>
      </form>
      <template v-if="selectedId">
        <p v-if="detailError" role="alert">{{ detailError }}</p>
        <p v-else-if="!detail" role="status">게시글을 불러오는 중이에요.</p>
        <article v-else class="stack">
          <p>{{ boards[detail.post.boardType] }} · {{ detail.post.nickname }} · {{ formatDate(detail.post.createdAt) }} · 조회 {{ detail.post.viewCount }}</p>
          <h2>{{ detail.post.title }}</h2>
          <p class="community-content">{{ detail.post.content }}</p>
          <img v-for="(url, index) in detail.imageUrls.filter(webUrl)" :key="index" class="community-attachment" :src="url" alt="" loading="lazy">
          <div class="actions">
            <RouterLink v-if="detail.post.planId" class="secondary" :to="{ path: '/trips', query: { planId: detail.post.planId } }">첨부 일정 보기</RouterLink>
            <button v-if="detail.post.islandId" type="button" class="secondary" :aria-expanded="Boolean(sharedIsland)"
              @click="showIsland(detail.post.islandId)">첨부 여행섬 보기</button>
            <button type="button" class="secondary" :aria-pressed="detail.likes.liked" :disabled="busy" @click="like">좋아요 {{ detail.likes.likeCount }}</button>
            <template v-if="isAuthor"><button type="button" class="secondary" :disabled="busy" @click="editPost">수정</button><button type="button" class="secondary" :disabled="busy" @click="deletePost">삭제</button></template>
          </div>
          <section v-if="sharedIsland" class="panel stack">
            <h3>{{ sharedIsland.name }}</h3>
            <p v-if="sharedIsland.description">{{ sharedIsland.description }}</p>
            <ul v-if="sharedIsland.placements.length"><li v-for="item in sharedIsland.placements" :key="item.placementId">{{ item.name }}</li></ul>
          </section>
          <section class="stack" aria-label="댓글">
            <h3>{{ detail.post.boardType === 'QNA' ? '답변' : '댓글' }}</h3>
            <p v-if="commentsError" role="alert">{{ commentsError }}</p>
            <p v-else-if="!comments" role="status">댓글을 불러오는 중이에요.</p>
            <p v-else-if="!comments.content.length">아직 댓글이 없어요.</p>
            <div v-for="item in comments?.content" :key="item.commentId" class="panel stack" :class="{ 'community-reply': item.parentCommentId }">
              <p>{{ item.parentCommentId ? '답글 · ' : '' }}{{ item.nickname }} · {{ formatDate(item.createdAt) }} <strong v-if="item.accepted">채택된 답변</strong></p>
              <p class="community-content">{{ item.content }}</p>
              <div v-if="auth.member" class="actions">
                <button v-if="!item.parentCommentId" type="button" class="secondary" :disabled="busy" @click="resetComment(); replyTo = item">답글</button>
                <button v-if="auth.member.memberId === item.memberId" type="button" class="secondary" :disabled="busy" @click="resetComment(); editingComment = item.commentId; commentText = item.content">수정</button>
                <button v-if="admin || auth.member.memberId === item.memberId" type="button" class="secondary" :disabled="busy" @click="commentAction(item)">삭제</button>
                <button v-if="isAuthor && detail.post.boardType === 'QNA' && !item.parentCommentId && !item.accepted" type="button" class="secondary" :disabled="busy" @click="commentAction(item, true)">답변 채택</button>
              </div>
            </div>
            <div v-if="comments?.totalPages > 1" class="actions">
              <button type="button" class="secondary" :disabled="!commentPage" @click="commentPage--">이전 댓글</button>
              <button type="button" class="secondary" :disabled="!comments.hasNext" @click="commentPage++">다음 댓글</button>
            </div>
            <form v-if="auth.member" class="stack" @submit.prevent="saveComment">
              <label class="field">{{ editingComment ? '댓글 수정' : replyTo ? replyTo.nickname + '님에게 답글' : '댓글 작성' }}
                <textarea v-model="commentText" required maxlength="2000" :readonly="busy"></textarea>
              </label>
              <div class="actions"><button class="primary" :disabled="busy || !commentText.trim()">저장</button><button v-if="editingComment || replyTo" type="button" class="secondary" :disabled="busy" @click="resetComment">취소</button></div>
            </form>
            <button v-else type="button" class="secondary" @click="login()">로그인하고 댓글 쓰기</button>
          </section>
        </article>
      </template>
      <template v-else>
        <template v-if="!moderation">
          <nav class="remaining-tabs community-filter-bar" aria-label="게시글 분류">
            <button type="button" :aria-pressed="!board" @click="board = ''">전체</button>
            <button v-for="(label, key) in boards" :key="key" type="button" :aria-pressed="board === key" @click="board = key">{{ label }}</button>
          </nav>
          <form class="actions" role="search" @submit.prevent="search = keyword.trim()">
            <input v-model="keyword" type="search" maxlength="100" aria-label="게시글 검색어" placeholder="제목 또는 내용 검색">
            <button type="submit" class="secondary">검색</button>
          </form>
        </template>
        <p v-if="loading" role="status">게시글을 불러오는 중이에요.</p>
        <p v-else-if="listError" role="alert">{{ listError }} <button type="button" @click="refreshList++">다시 시도</button></p>
        <p v-else-if="!list?.content.length">게시글이 없어요.</p>
        <article v-for="item in list?.content" :key="item.postId" class="panel stack">
          <button v-if="item.status !== 'HIDDEN'" type="button" class="console-dispatch" @click="openPost(item.postId)">
            <span><strong>{{ item.title }}</strong><small>{{ boards[item.boardType] }} · {{ item.nickname || formatDate(item.createdAt) }}</small></span>
          </button>
          <strong v-else>{{ item.title }} · 숨김</strong>
          <div v-if="moderation" class="actions" aria-label="게시글 관리">
            <button type="button" class="secondary" :disabled="busy" @click="changeVisibility(item)">{{ item.status === 'HIDDEN' ? '다시 공개' : '숨기기' }}</button>
          </div>
        </article>
        <nav v-if="list?.totalPages > 1" class="actions" aria-label="게시글 페이지">
          <button type="button" class="secondary" :disabled="!page" @click="page--">이전</button><span>{{ page + 1 }} / {{ list.totalPages }}</span>
          <button type="button" class="secondary" :disabled="!list.hasNext" @click="page++">다음</button>
        </nav>
      </template>
    </section>
  </div>
</template>

<style scoped>
.community-content { white-space: pre-wrap; overflow-wrap: anywhere; }
.community-reply { margin-inline-start: 1rem; }
.community-attachment { max-width: 100%; max-height: 28rem; object-fit: contain; }
.console-dispatch { width: 100%; text-align: left; }
.console-dispatch small { display: block; }
</style>
