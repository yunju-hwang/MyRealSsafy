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
  'hot-places': { label: '핫플레이스', id: 'hotPlaceId', title: 'title', columns: ['memberId', 'isPublic', 'isHidden'] },
  visits: { label: '방문 인증', id: 'visitId', title: 'attractionName', columns: ['memberId', 'visitedAt', 'distanceMeters'],
    filters: [integer('memberId', '회원 번호'), integer('attractionId', '관광지 번호'), field('from', '시작 시각', 'datetime-local'), field('to', '종료 시각', 'datetime-local')] },
  'reward-histories': { label: '보상 지급', id: 'rewardHistoryId', title: 'objectName', columns: ['memberId', 'attractionName', 'grantedAt'],
    filters: [integer('memberId', '회원 번호'), integer('attractionId', '관광지 번호'), field('from', '시작 시각', 'datetime-local'), field('to', '종료 시각', 'datetime-local')] },
  attractions: { label: '관광지', id: 'attractionId', title: 'title', columns: ['regionId', 'typeId', 'indoorType', 'isActive'], filters: [
    text('keyword', '검색어', 100), field('isActive', '운영 상태', 'select', { choices: ['true', 'false'] }),
  ], fields: [
    { ...integer('contentId', '콘텐츠 번호', true), createOnly: true },
    integer('regionId', '지역 번호', true), integer('typeId', '관광지 유형 번호', true), text('title', '관광지 이름', 255, true),
    text('address', '주소', 500), field('latitude', '위도', 'number', { min: -90, max: 90, step: 'any', required: true }),
    field('longitude', '경도', 'number', { min: -180, max: 180, step: 'any', required: true }), body('description', '설명', 10000),
    select('indoorType', '실내외 분류', ['UNKNOWN', 'INDOOR', 'OUTDOOR', 'MIXED']), boolean('isActive', '활성', true),
  ] },
  objects: { label: '오브젝트', id: 'objectId', title: 'name', columns: ['objectCode', 'category', 'rarity', 'isActive'], fields: [
    text('objectCode', '오브젝트 코드', 50, true), text('name', '이름', 100, true), body('description', '설명', 10000),
    text('category', '분류', 30, true), select('rarity', '희귀도', ['COMMON', 'RARE', 'EPIC', 'LEGENDARY']),
    text('imageUrl', '이미지 주소', 500, true), integer('width', '가로 칸', true), integer('height', '세로 칸', true),
    boolean('isRotatable', '회전 허용'), boolean('isActive', '활성', true),
  ] },
  'reward-rules': { label: '보상 규칙', id: 'rewardId', title: 'conditionType', columns: ['objectId', 'attractionId', 'typeId', 'isActive'],
    fields: [integer('attractionId', '관광지 번호'), integer('typeId', '관광지 유형 번호'), integer('objectId', '오브젝트 번호', true),
      select('conditionType', '지급 조건', ['FIRST_VISIT']), boolean('isActive', '활성', true)] },
  notices: { label: '공지사항', id: 'noticeId', title: 'title', read: '/notices', columns: ['isPinned', 'viewCount'],
    fields: [text('title', '제목', 200, true), body('content', '공지 내용', 10000, true), boolean('isPinned', '공지 고정')] },
  documents: { label: 'AI 참고 문서', id: 'documentId', title: 'title', read: '/ai/documents', write: '/ai/documents', columns: ['chunkCount', 'createdAt'] },
}

export const adminLabels = {
  role: '역할', status: '상태', boardType: '게시판', memberId: '회원 번호', postId: '게시글 번호',
  isPublic: '공개', isHidden: '숨김', visitedAt: '인증 시각', distanceMeters: '거리(m)',
  attractionName: '관광지', grantedAt: '지급 시각', regionId: '지역 번호', typeId: '관광지 유형 번호',
  indoorType: '실내외 분류', isActive: '활성', objectCode: '오브젝트 코드', category: '분류',
  rarity: '희귀도', objectId: '오브젝트 번호', attractionId: '관광지 번호', isPinned: '고정',
  viewCount: '조회 수', chunkCount: '색인 조각', createdAt: '등록 시각',
}
