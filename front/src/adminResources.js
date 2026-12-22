const field = (key, label, kind = 'text', options = {}) => ({ key, label, kind, ...options })
const text = (key, label, max, required = false) => field(key, label, 'text', { max, required })
const integer = (key, label, required = false) => field(key, label, 'number', { min: 1, required })
const boolean = (key, label, value = false) => field(key, label, 'checkbox', { value })
const select = (key, label, choices) => field(key, label, 'select', { choices, value: choices[0] })
const body = (key, label, max, required = false) => field(key, label, 'textarea', { max, required })

export const adminResources = {
  members: { label: '회원', id: 'memberId', title: 'nickname', columns: ['role', 'status'], filters: [
    field('status', '상태', 'select', { choices: ['ACTIVE', 'SUSPENDED', 'WITHDRAWN'] }),
  ] },
  posts: { label: '게시글', id: 'postId', title: 'title', columns: ['boardType', 'memberId', 'status'] },
  comments: { label: '댓글', id: 'commentId', title: 'content', columns: ['postId', 'memberId'], filters: [integer('postId', '게시글 번호')] },
  objects: { label: '오브젝트', id: 'objectId', title: 'name', columns: ['objectCode', 'category', 'rarity', 'isActive'], fields: [
    text('objectCode', '오브젝트 코드', 50, true), text('name', '이름', 100, true), body('description', '설명', 10000),
    text('category', '분류', 30, true), select('rarity', '희귀도', ['COMMON', 'RARE', 'EPIC', 'LEGENDARY']),
    text('imageUrl', '이미지 주소', 500, true), integer('width', '가로 칸', true), integer('height', '세로 칸', true),
    boolean('isRotatable', '회전 허용'), boolean('isActive', '활성', true),
  ] },
  notices: { label: '공지사항', id: 'noticeId', title: 'title', read: '/notices', columns: ['isPinned', 'viewCount'],
    fields: [text('title', '제목', 200, true), body('content', '공지 내용', 10000, true), boolean('isPinned', '공지 고정')] },
  documents: { label: 'AI 참고 문서', id: 'documentId', title: 'title', read: '/ai/documents', write: '/ai/documents', columns: ['chunkCount', 'createdAt'] },
}

export const adminLabels = {
  role: '역할', status: '상태', boardType: '게시판', memberId: '회원 번호', postId: '게시글 번호',
  isActive: '활성', objectCode: '오브젝트 코드', category: '분류',
  rarity: '희귀도', isPinned: '고정',
  viewCount: '조회 수', chunkCount: '색인 조각', createdAt: '등록 시각',
}
