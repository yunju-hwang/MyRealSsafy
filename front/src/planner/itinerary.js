import { analyze, makeDays, poolFor } from './data'

const landmarks = [
  ['경복궁', '서울', '관광', '고궁의 건축과 산책로를 함께 둘러보는 코스.'],
  ['해운대', '부산', '휴식', '바닷가를 따라 여유롭게 걷는 코스.'],
  ['성산일출봉', '제주', '사진', '바다 위 화산 지형을 바라보는 전망 코스.'],
  ['전주 한옥마을', '전주', '미식', '한옥 골목과 지역 먹거리를 즐기는 코스.'],
  ['경포해변', '강원', '휴식', '바람을 맞으며 해안을 산책하는 코스.'],
  ['수원화성', '경기', '관광', '성곽을 따라 도시의 풍경을 만나는 코스.'],
  ['월정교', '경북', '사진', '전통 건축과 야경을 만나는 코스.'],
  ['순천만습지', '전남', '체험', '갈대밭 사이로 자연을 관찰하는 코스.'],
]

export const money = amount => new Intl.NumberFormat('ko-KR').format(amount) + '원'
export const durationLabel = days => days === 1 ? '당일치기' : (days - 1) + '박 ' + days + '일'
export const candidatesFor = region => poolFor(region, landmarks)

export function createItinerary(conditions, answers, variant) {
  const pool = candidatesFor(conditions.region)
  const profile = analyze(answers)
  return makeDays(pool, conditions, profile, variant, answers[3]?.[0]).map((day, index) => ({
    ...day,
    rain: index % 3 === 1,
  }))
}

export function distance(from, to) {
  return Math.hypot(from.x - to.x, from.y - to.y)
}

export function transferMinutes(from, to, transport) {
  const factor = { 도보: .85, 자전거: .5, 자가용: .28, 렌터카: .28 }[transport] ?? .46
  return Math.max(5, Math.ceil(distance(from, to) * factor))
}

export function optimizeStops(stops) {
  if (stops.length < 3) return [...stops]
  const remaining = [...stops.slice(1)]
  const ordered = [stops[0]]
  while (remaining.length) {
    remaining.sort((a, b) => distance(ordered.at(-1), a) - distance(ordered.at(-1), b))
    ordered.push(remaining.shift())
  }
  return ordered
}

export function copy(value) {
  return JSON.parse(JSON.stringify(value))
}
