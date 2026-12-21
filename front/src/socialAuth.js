export const socialProviders = { KAKAO: '카카오', NAVER: '네이버' }

export function openAuthorization(value) {
  const url = new URL(value)
  if (url.protocol !== 'https:' || !['kauth.kakao.com', 'nid.naver.com'].includes(url.hostname) || url.username || url.password) {
    throw new Error('소셜 인증 주소가 올바르지 않습니다.')
  }
  window.location.assign(url.href)
}
