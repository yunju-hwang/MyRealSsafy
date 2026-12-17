export const visitRadius = 200
export const accuracyLimit = 100
export const visitRewardsKey = 'enjoytrip.visit.rewards.v1'
export const demoRewardsKey = 'tripbit.observatory.demo.v1'

export function visitResultMessage(result) {
  if (result.state === 'denied') return '브라우저 설정에서 위치 권한을 허용해 주세요.'
  if (result.state === 'inaccurate') return 'GPS 오차가 ' + accuracyLimit + 'm를 넘어요. 위치를 다시 확인해 주세요.'
  if (result.state === 'too-far') return '인증 범위까지 약 ' + Math.ceil(result.distance - visitRadius) + 'm 남았어요.'
  if (result.state === 'within-range') return '방문 위치를 확인했어요.'
  return '현재 위치를 확인할 수 없어요. 다시 시도해 주세요.'
}

export const landmarks = [
  { id: 'hallasan', name: '한라산', icon: '⛰️', region: '제주', visit: { name: '백록담 정상 관측소 인근', latitude: 33.3614, longitude: 126.5359 } },
  { id: 'namsan', name: '남산타워', icon: '🗼', region: '서울', visit: { name: '남산 서울타워', latitude: 37.551389, longitude: 126.988234 } },
  {
    id: 'gwangan',
    name: '광안대교',
    icon: '🌉',
    region: '부산',
    // Demo reference point for Gwangalli Beach, not an official geofence.
    visit: { name: '광안리해수욕장', latitude: 35.15417, longitude: 129.12056 },
  },
  {
    id: 'harubang',
    name: '돌하르방',
    icon: '🗿',
    region: '제주',
    // Demo reference point for Seongsan Ilchulbong, not an official geofence.
    visit: { name: '성산일출봉', latitude: 33.4585, longitude: 126.942 },
  },
]

export function checkVisit(coords, target) {
  const { latitude, longitude, accuracy } = coords
  if (![latitude, longitude, accuracy].every(Number.isFinite) || Math.abs(latitude) > 90 || Math.abs(longitude) > 180 || accuracy <= 0) {
    return { state: 'unavailable' }
  }
  const radians = degrees => degrees * Math.PI / 180
  const latDelta = radians(target.latitude - latitude)
  const lngDelta = radians(target.longitude - longitude)
  const haversine = Math.sin(latDelta / 2) ** 2 +
    Math.cos(radians(latitude)) * Math.cos(radians(target.latitude)) * Math.sin(lngDelta / 2) ** 2
  const distance = 2 * 6371000 * Math.asin(Math.min(1, Math.sqrt(haversine)))
  const state = accuracy > accuracyLimit ? 'inaccurate' : distance > visitRadius ? 'too-far' : 'within-range'
  return { state, distance, accuracy }
}
