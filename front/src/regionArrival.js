import { collectionCatalog, REGION_LANDMARK_MAP } from './collectionGeography'

const REGION_CODE_TO_LANDMARK_ID = {
  11: 'namsan',
  12: 'suncheon',
  26: 'gwangan',
  27: 'tower83',
  28: 'incheon-bridge',
  30: 'expo',
  31: 'postbox',
  36: 'sejong-gov',
  36110: 'sejong-gov',
  41: 'hwaseong',
  43: 'dodam',
  44: 'muryeong',
  47: 'cheomseongdae',
  48: 'turtle-ship',
  50: 'hallasan',
  51: 'seorak',
  52: 'village',
}

const NAME_ALIASES = [
  ['경복궁', 'namsan'],
  ['남산', 'namsan'],
  ['광안대교', 'gwangan'],
  ['해운대', 'gwangan'],
  ['한라산', 'hallasan'],
  ['성산일출봉', 'hallasan'],
  ['수원 화성', 'hwaseong'],
  ['수원화성', 'hwaseong'],
  ['인천대교', 'incheon-bridge'],
  ['설악산', 'seorak'],
  ['도담삼봉', 'dodam'],
  ['무령왕릉', 'muryeong'],
  ['한빛탑', 'expo'],
  ['정부세종청사', 'sejong-gov'],
  ['세종청사', 'sejong-gov'],
  ['세종', 'sejong-gov'],
  ['한옥마을', 'village'],
  ['순천만', 'suncheon'],
  ['무등산', 'mudeung'],
  ['첨성대', 'cheomseongdae'],
  ['83타워', 'tower83'],
  ['거북선', 'turtle-ship'],
  ['소망우체통', 'postbox'],
  ['간절곶', 'postbox'],
  ['독도', 'dokdo-light'],
]

const LANDMARK_ENTRIES = Object.values(REGION_LANDMARK_MAP)
const CATALOG_NAME_TO_ID = new Map(collectionCatalog.map(item => [item.name, item.id]))

export function resolveLandmarkId(rewardOrItem) {
  if (!rewardOrItem) return null
  const regionCode = rewardOrItem.regionCode != null ? String(rewardOrItem.regionCode).trim() : ''
  if (regionCode && REGION_CODE_TO_LANDMARK_ID[regionCode]) {
    return REGION_CODE_TO_LANDMARK_ID[regionCode]
  }
  const rawName = String(rewardOrItem.name || '').trim()
  if (!rawName) return null
  const exact = LANDMARK_ENTRIES.find(item => item.name === rawName)
  if (exact) return exact.id
  for (const [keyword, landmarkId] of NAME_ALIASES) {
    if (rawName.includes(keyword)) return landmarkId
  }
  const catalogId = CATALOG_NAME_TO_ID.get(rawName)
  if (catalogId && LANDMARK_ENTRIES.some(item => item.id === catalogId)) return catalogId
  return null
}

export async function fetchServerInventory(auth) {
  const items = []
  const seenObjectIds = new Set()
  let page = 0
  let result
  do {
    result = await auth.request(`/inventory/objects?page=${page++}&size=100`)
    for (const item of result?.content || []) {
      const key = item.memberObjectId ?? `${item.objectId}-${item.name}`
      if (seenObjectIds.has(key)) continue
      seenObjectIds.add(key)
      items.push(item)
    }
  } while (result?.hasNext)

  const landmarkIds = new Set()
  for (const item of items) {
    const id = resolveLandmarkId(item)
    if (id) landmarkIds.add(id)
  }
  return { items, landmarkIds }
}

function buildArrivalBody(position) {
  const { latitude, longitude, accuracy } = position.coords
  const now = Date.now()
  const rawTimestamp = Number.isFinite(position.timestamp) ? position.timestamp : now
  const clampedTimestamp = rawTimestamp > now || now - rawTimestamp > 55000 ? now : rawTimestamp
  return {
    latitude,
    longitude,
    accuracy,
    measuredAt: new Date(clampedTimestamp).toISOString(),
  }
}

export function checkRegionArrivalAvailability(auth, position) {
  return auth.request('/visits/region-arrivals/availability', {
    method: 'POST',
    body: buildArrivalBody(position),
  })
}

export function verifyRegionArrival(auth, position) {
  return auth.request('/visits/region-arrivals', {
    method: 'POST',
    body: buildArrivalBody(position),
  })
}
