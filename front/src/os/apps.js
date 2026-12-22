/**
 * TRIPBIT OS application registry.
 * Each route is an "application" that opens in a program window.
 *  - id:     window id (used by the window manager & taskbar)
 *  - path:   route path that opens the app
 *  - title:  window / taskbar title
 *  - label:  desktop icon caption
 *  - icon:   OsIcon app icon name
 *  - size:   'full' | 'medium' | 'compact' — default window size
 *  - desktop: show as a desktop icon
 *  - group:  start-menu section
 */
export const apps = [
  { id: 'my-space', path: '/desktop', title: '내 여행 공간', label: '내 여행 공간', icon: 'computer', size: 'medium', desktop: true, group: 'personal', hint: '여행 문서·기록·수집품 폴더' },
  { id: 'explore', path: '/explore', title: '여행 탐색기', label: '여행 탐색기', icon: 'explorer', size: 'full', desktop: true, group: 'main', hint: '관광지 검색과 지도' },
  { id: 'planner', path: '/planner', title: 'AI 여행 플래너', label: 'AI 플래너', icon: 'planner', size: 'full', desktop: true, group: 'main', hint: '조건을 고르면 AI가 일정을 설계' },
  { id: 'persona', path: '/travel-test', title: '여행 성향 진단', label: '성향 진단', icon: 'persona', size: 'full', desktop: true, group: 'main', hint: '8문항으로 알아보는 여행 유형' },
  { id: 'trips', path: '/trips', title: '여행 문서', label: '여행 문서', icon: 'documents', size: 'full', desktop: true, group: 'personal', hint: '내 여행 일정 폴더' },
  { id: 'collection', path: '/collection', title: '수집품 보관함', label: '수집품 보관함', icon: 'collection', size: 'full', desktop: true, group: 'personal', hint: '방문 인증으로 모은 랜드마크와 여행 지도' },
  { id: 'island', path: '/island', title: '수집품 보관함', label: '수집품 보관함', icon: 'collection', size: 'full', desktop: false, group: 'hidden', hint: '수집한 랜드마크 보관함과 여행 지도' },
  { id: 'records', path: '/records', title: '여행 일기', label: '여행 일기', icon: 'records', size: 'full', desktop: true, group: 'personal', hint: '나만의 여행 일기 작성 및 관리' },
  { id: 'community', path: '/community', title: '커뮤니티', label: '커뮤니티', icon: 'community', size: 'full', desktop: true, group: 'main', hint: '여행자 게시판과 코스 공유' },
  { id: 'hot-places', path: '/hot-places', title: '핫플레이스', label: '핫플레이스', icon: 'explorer', size: 'full', desktop: false, group: 'hidden', hint: '추천 핫플레이스 등록·조회' },
  { id: 'tourism-updates', path: '/tourism-updates', title: '관광 소식 · 축제', label: '관광 소식', icon: 'documents', size: 'full', desktop: false, group: 'main', hint: '지역 관광 뉴스와 축제 일정' },
  { id: 'notifications', path: '/notifications', title: '알림함', label: '알림함', icon: 'community', size: 'medium', desktop: false, group: 'system', hint: 'AI 제안·보상·커뮤니티 알림' },
  { id: 'account', path: '/account', title: '제어판 · 내 계정', label: '제어판', icon: 'account', size: 'medium', desktop: false, group: 'system', hint: '프로필·취향·보안 설정' },
  { id: 'admin', path: '/admin', title: '시스템 모니터', label: '시스템 모니터', icon: 'admin', size: 'full', desktop: false, group: 'system', admin: true, hint: '관리자 대시보드' },
  { id: 'login', path: '/login', title: 'TRIPBIT 로그온', label: '로그인', icon: 'key', size: 'compact', desktop: false, group: 'auth' },
  { id: 'signup', path: '/signup', title: '새 사용자 계정 만들기', label: '회원가입', icon: 'key', size: 'compact', desktop: false, group: 'auth' },
  { id: 'forgot', path: '/forgot-password', title: '비밀번호 찾기', label: '비밀번호 찾기', icon: 'key', size: 'compact', desktop: false, group: 'auth' },
  { id: 'reset', path: '/reset-password', title: '비밀번호 재설정', label: '비밀번호 재설정', icon: 'key', size: 'compact', desktop: false, group: 'auth' },
  { id: 'terms', path: '/terms', title: '필수 약관 · 개인정보 처리방침', label: '이용약관', icon: 'documents', size: 'medium', desktop: false, group: 'system', hint: '서비스 이용약관 및 개인정보 처리방침' },
]

export const notFoundApp = { id: 'not-found', path: '', title: '찾을 수 없음', label: '오류', icon: 'notfound', size: 'compact' }

const byPath = new Map(apps.map(app => [app.path, app]))
const byId = new Map(apps.map(app => [app.id, app]))

/** Resolve the app for a route. Returns null for the bare desktop ('/'). */
export function appForRoute(route) {
  if (route.path === '/') return null
  if (route.name === 'not-found') return notFoundApp
  return byPath.get(route.path) ?? notFoundApp
}

export function appById(id) {
  return byId.get(id) ?? (id === notFoundApp.id ? notFoundApp : null)
}

export const authPaths = ['/login', '/signup', '/forgot-password', '/reset-password']
