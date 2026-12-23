/**
 * Frontend-only development mock store for the preview ADMIN account.
 * Used exclusively when `import.meta.env.DEV` and logged in with a local dev preview admin session.
 * Never affects production builds or real backend requests.
 */

const state = {
  nextId: 100,
  members: [
    { memberId: 1, loginId: 'tripadmin', nickname: '프론트 관리자', email: 'tripadmin@tripbit.local', role: 'ADMIN', status: 'ACTIVE', createdAt: '2026-03-01 09:00' },
    { memberId: 2, loginId: 'jeju_walker', nickname: '제주를 걷는 여행자', email: 'jeju@example.test', role: 'USER', status: 'ACTIVE', createdAt: '2026-04-12 14:22' },
    { memberId: 3, loginId: 'busan_wave', nickname: '광안리 노을러', email: 'busan@example.test', role: 'USER', status: 'ACTIVE', createdAt: '2026-05-03 18:40' },
    { memberId: 4, loginId: 'hanok_snap', nickname: '전주 필름카메라', email: 'hanok@example.test', role: 'USER', status: 'SUSPENDED', createdAt: '2026-05-19 11:05' },
  ],
  posts: [
    { postId: 11, title: '제주 동쪽 2박 3일 감성 바다 코스', boardType: 'COURSE', memberId: 2, nickname: '제주를 걷는 여행자', status: 'ACTIVE' },
    { postId: 12, title: '부산 광안대교 야경 + 밀면 맛집 정리', boardType: 'REVIEW', memberId: 3, nickname: '광안리 노을러', status: 'ACTIVE' },
    { postId: 13, title: '전주 한옥마을 도보 당일치기 동선', boardType: 'COURSE', memberId: 4, nickname: '전주 필름카메라', status: 'HIDDEN' },
  ],
  comments: [
    { commentId: 21, postId: 11, memberId: 3, content: '성산일출봉 일출 시간 팁 정말 유용했어요!' },
    { commentId: 22, postId: 12, memberId: 2, content: '광안리 드론쇼 시간까지 맞춰 가봐야겠네요.' },
    { commentId: 23, postId: 11, memberId: 4, content: '카페 동선이 여유로워서 부모님과 가기 좋겠어요.' },
  ],
  objects: [
    { objectId: 31, objectCode: 'LM_NAMSAN', name: '남산 서울타워', description: '서울 대표 도트 랜드마크', category: 'LANDMARK', rarity: 'RARE', imageUrl: '/landmarks/namsan-3d.png', width: 2, height: 2, isRotatable: false, isActive: true },
    { objectId: 32, objectCode: 'LM_HALLASAN', name: '한라산 백록담', description: '제주 대표 도트 랜드마크', category: 'LANDMARK', rarity: 'EPIC', imageUrl: '/landmarks/hallasan-3d.png', width: 2, height: 2, isRotatable: false, isActive: true },
    { objectId: 33, objectCode: 'LM_GWANGAN', name: '광안대교', description: '부산 대표 도트 랜드마크', category: 'LANDMARK', rarity: 'LEGENDARY', imageUrl: '/landmarks/gwangan-3d.png', width: 2, height: 2, isRotatable: false, isActive: true },
  ],
  notices: [
    { noticeId: 41, title: '[안내] TRIPBIT OS 2.0 도트 랜드마크 수집 오픈', content: '전국 18개 지역 방문 인증으로 픽셀 랜드마크를 수집해 보세요.', isPinned: true, viewCount: 184 },
    { noticeId: 42, title: '[점검] AI 여행 플래너 실시간 교통 추천 업데이트', content: 'KTX 및 고속·시외버스 시간표 추천 기능이 개선되었습니다.', isPinned: false, viewCount: 92 },
  ],
  documents: [
    { documentId: 51, title: '2026 대한민국 지역별 대표 관광지 가이드.pdf', chunkCount: 42, createdAt: '2026-06-10 10:15' },
    { documentId: 52, title: '제주·부산 대중교통 환승 최적화 매뉴얼.txt', chunkCount: 19, createdAt: '2026-06-18 16:40' },
  ],
}

function paginate(items, params) {
  const page = Math.max(0, Number(params.get('page') || 0))
  const size = Math.max(1, Number(params.get('size') || 12))
  const start = page * size
  const content = items.slice(start, start + size)
  const totalPages = Math.max(1, Math.ceil(items.length / size))
  return {
    content,
    page,
    size,
    totalElements: items.length,
    totalPages,
    hasNext: page + 1 < totalPages,
  }
}

export function handleDevAdminMockRequest(rawPath, options = {}, currentMember = null) {
  const method = String(options?.method || 'GET').toUpperCase()
  const body = options?.body
  const url = new URL(rawPath, 'http://tripbit.local')
  const pathname = url.pathname
  const params = url.searchParams

  if (pathname === '/members/me' && method === 'GET') {
    return { ...currentMember }
  }
  if (pathname === '/auth/social/connections' && method === 'GET') {
    return { providers: [] }
  }
  if (pathname === '/notifications/unread-count' && method === 'GET') {
    return { unreadCount: 0 }
  }
  if (pathname === '/notifications' && method === 'GET') {
    return paginate([], params)
  }

  // Members
  if (pathname === '/admin/members' && method === 'GET') {
    const status = params.get('status')
    const filtered = status ? state.members.filter(m => m.status === status) : state.members
    return paginate(filtered, params)
  }
  const memberDetail = pathname.match(/^\/admin\/members\/(\d+)$/)
  if (memberDetail && method === 'GET') {
    const found = state.members.find(m => m.memberId === Number(memberDetail[1]))
    if (!found) throw new Error('회원을 찾을 수 없습니다.')
    return { ...found }
  }
  const memberStatus = pathname.match(/^\/admin\/members\/(\d+)\/status$/)
  if (memberStatus && method === 'PATCH') {
    const found = state.members.find(m => m.memberId === Number(memberStatus[1]))
    if (!found) throw new Error('회원을 찾을 수 없습니다.')
    found.status = body?.status || found.status
    return { ...found }
  }

  // Posts
  if (pathname === '/admin/posts' && method === 'GET') {
    return paginate(state.posts, params)
  }
  const postMatch = pathname.match(/^\/admin\/posts\/(\d+)(?:\/(.+))?$/)
  if (postMatch) {
    const id = Number(postMatch[1])
    if (method === 'DELETE') {
      state.posts = state.posts.filter(p => p.postId !== id)
      return null
    }
    if (method === 'PATCH') {
      const target = state.posts.find(p => p.postId === id)
      if (target && body) Object.assign(target, body)
      return target ? { ...target } : null
    }
  }

  // Comments
  if (pathname === '/admin/comments' && method === 'GET') {
    const postId = params.get('postId')
    const filtered = postId ? state.comments.filter(c => String(c.postId) === String(postId)) : state.comments
    return paginate(filtered, params)
  }
  const commentMatch = pathname.match(/^\/admin\/comments\/(\d+)$/)
  if (commentMatch && method === 'DELETE') {
    const id = Number(commentMatch[1])
    state.comments = state.comments.filter(c => c.commentId !== id)
    return null
  }

  // Objects
  if (pathname === '/admin/objects' && method === 'GET') {
    return paginate(state.objects, params)
  }
  if (pathname === '/admin/objects' && method === 'POST') {
    const created = { objectId: ++state.nextId, ...body }
    state.objects.unshift(created)
    return { ...created }
  }
  const objectMatch = pathname.match(/^\/admin\/objects\/(\d+)$/)
  if (objectMatch) {
    const id = Number(objectMatch[1])
    if (method === 'PATCH') {
      const target = state.objects.find(o => o.objectId === id)
      if (target && body) Object.assign(target, body)
      return target ? { ...target } : null
    }
    if (method === 'DELETE') {
      state.objects = state.objects.filter(o => o.objectId !== id)
      return null
    }
  }

  // Notices
  if ((pathname === '/notices' || pathname === '/admin/notices') && method === 'GET') {
    return paginate(state.notices, params)
  }
  const noticeDetail = pathname.match(/^\/(?:admin\/)?notices\/(\d+)$/)
  if (noticeDetail && method === 'GET') {
    const found = state.notices.find(n => n.noticeId === Number(noticeDetail[1]))
    if (!found) throw new Error('공지사항을 찾을 수 없습니다.')
    return { ...found }
  }
  if (pathname === '/admin/notices' && method === 'POST') {
    const created = { noticeId: ++state.nextId, viewCount: 0, isPinned: false, ...body }
    state.notices.unshift(created)
    return { ...created }
  }
  if (noticeDetail && method === 'PATCH') {
    const found = state.notices.find(n => n.noticeId === Number(noticeDetail[1]))
    if (found && body) Object.assign(found, body)
    return found ? { ...found } : null
  }
  if (noticeDetail && method === 'DELETE') {
    const id = Number(noticeDetail[1])
    state.notices = state.notices.filter(n => n.noticeId !== id)
    return null
  }

  // AI Documents
  if (pathname === '/ai/documents' && method === 'GET') {
    return [...state.documents]
  }
  if (pathname === '/ai/documents' && method === 'POST') {
    const title = body instanceof FormData ? String(body.get('title') || '새 참고 문서') : String(body?.title || '새 참고 문서')
    const now = new Date()
    const createdAt = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')} ${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
    const created = { documentId: ++state.nextId, title, chunkCount: 12, createdAt }
    state.documents.unshift(created)
    return { ...created }
  }
  const docMatch = pathname.match(/^\/ai\/documents\/(\d+)$/)
  if (docMatch && method === 'DELETE') {
    const id = Number(docMatch[1])
    state.documents = state.documents.filter(d => d.documentId !== id)
    return null
  }

  return undefined
}
