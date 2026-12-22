export const landmarkLayoutKey = 'enjoytrip.island.v1'

export const collectionCatalog = [
  { id: 'palace', name: '경복궁', region: '서울' },
  { id: 'beach', name: '해운대', region: '부산' },
  { id: 'village', name: '전주 한옥마을', region: '전주' },
  { id: 'peak', name: '성산일출봉', region: '제주' },
  { id: 'cheomseongdae', name: '경주 첨성대', region: '경북', visit: { name: '경주 첨성대', latitude: 35.83528, longitude: 129.21917 } },
  { id: 'incheon-bridge', name: '인천대교', region: '인천' },
  { id: 'seorak', name: '설악산', region: '강원' },
  { id: 'hand', name: '포항 상생의손', region: '경북' },
  { id: 'hwaseong', name: '수원 화성', region: '경기' },
  { id: 'expo', name: '한빛탑', region: '대전' },
  { id: 'daewangam', name: '대왕암공원', region: '울산' },
  { id: 'suncheon', name: '순천만 습지', region: '전남' },
  { id: 'sejong-gov', name: '정부세종청사', region: '세종' },
  { id: 'sejong-lake', name: '세종호수공원', region: '세종' },
]

export const regionKey = region => region === '전주' ? '전북' : region

export const REGION_LANDMARK_MAP = {
  서울: { id: 'namsan', name: '남산 서울타워', gridX: 2, gridY: 2, label: '서울', group: '수도권' },
  경기: { id: 'hwaseong', name: '수원 화성', gridX: 2, gridY: 3, label: '경기도', group: '수도권' },
  인천: { id: 'incheon-bridge', name: '인천대교', gridX: 1, gridY: 2, label: '인천', group: '수도권' },
  강원: { id: 'seorak', name: '설악산', gridX: 5, gridY: 1, label: '강원도', group: '강원·충청' },
  충북: { id: 'dodam', name: '단양 도담삼봉', gridX: 4, gridY: 3, label: '충청북도', group: '강원·충청' },
  충남: { id: 'muryeong', name: '공주 무령왕릉', gridX: 2, gridY: 4, label: '충청남도', group: '강원·충청' },
  세종: { id: 'sejong-gov', name: '정부세종청사', gridX: 3, gridY: 3, label: '세종', group: '강원·충청' },
  대전: { id: 'expo', name: '대전 한빛탑', gridX: 3, gridY: 4, label: '대전', group: '강원·충청' },
  전북: { id: 'village', name: '전주 한옥마을', gridX: 2, gridY: 6, label: '전라북도', group: '전라·제주' },
  전남: { id: 'suncheon', name: '순천만 습지', gridX: 2, gridY: 8, label: '전라남도', group: '전라·제주' },
  광주: { id: 'mudeung', name: '무등산 주상절리대', gridX: 2, gridY: 7, label: '광주', group: '전라·제주' },
  경북: { id: 'cheomseongdae', name: '경주 첨성대', gridX: 6, gridY: 4, label: '경상북도', group: '경상·독도' },
  대구: { id: 'tower83', name: '대구 83타워', gridX: 6, gridY: 5, label: '대구', group: '경상·독도' },
  경남: { id: 'turtle-ship', name: '통영 거북선', gridX: 5, gridY: 7, label: '경상남도', group: '경상·독도' },
  울산: { id: 'postbox', name: '간절곶 소망우체통', gridX: 7, gridY: 6, label: '울산', group: '경상·독도' },
  부산: { id: 'gwangan', name: '광안대교', gridX: 7, gridY: 7, label: '부산', group: '경상·독도' },
  제주: { id: 'hallasan', name: '한라산', gridX: 1, gridY: 9, label: '제주도', group: '전라·제주' },
  독도: { id: 'dokdo-light', name: '독도 등대', gridX: 9, gridY: 2, label: '울릉도/독도', group: '경상·독도' },
}

export const collectionSlot = ({ gridX, gridY }) => gridY * 10 + gridX + 1

// Visitor-side reference points for the 200 m geofence, especially for bridges and islands.
export const collectionVisitPoints = {
  hwaseong: { name: '수원화성 장안문', latitude: 37.288851, longitude: 127.014309 },
  'incheon-bridge': { name: '인천대교 기념관', latitude: 37.4692193, longitude: 126.5151382 },
  seorak: { name: '설악산 권금성 일대', latitude: 38.1609, longitude: 128.485553 },
  dodam: { name: '단양 도담삼봉 전망 구역', latitude: 37.00009, longitude: 128.34383 },
  muryeong: { name: '공주 무령왕릉과 왕릉원', latitude: 36.46214, longitude: 127.11394 },
  'sejong-gov': { name: '정부세종청사 옥상정원', latitude: 36.5041, longitude: 127.2654 },
  expo: { name: '대전 한빛탑', latitude: 36.37664, longitude: 127.38806 },
  village: { name: '전주 한옥마을 경기전', latitude: 35.81566, longitude: 127.1498 },
  suncheon: { name: '순천만습지 자연생태관', latitude: 34.84587005, longitude: 127.526021 },
  mudeung: { name: '무등산 입석대', latitude: 35.1115264, longitude: 127.011777 },
  tower83: { name: '대구 83타워', latitude: 35.85316, longitude: 128.56642 },
  'turtle-ship': { name: '통영 강구안 거북선 관람 구역', latitude: 34.843809, longitude: 128.42413 },
  postbox: { name: '간절곶 소망우체통 인근', latitude: 35.3625312, longitude: 129.3591079 },
  'dokdo-light': { name: '독도 동도 방문 구역', latitude: 37.240778, longitude: 131.869556 },
}

/**
 * Applies a clean, subtle fillet curve to each polygon vertex so the map outline
 * stays crisp and accurate without overly blobby curves or border gaps.
 */
function smoothClosedSubpath(coords, maxRadius = 2.6, ratio = 0.2) {
  const n = coords.length
  if (n < 3) return ''
  const fmt = v => Number(v.toFixed(1))
  const segments = []

  for (let i = 0; i < n; i++) {
    const prev = coords[(i - 1 + n) % n]
    const curr = coords[i]
    const next = coords[(i + 1) % n]

    const dx1 = prev[0] - curr[0]
    const dy1 = prev[1] - curr[1]
    const len1 = Math.hypot(dx1, dy1)

    const dx2 = next[0] - curr[0]
    const dy2 = next[1] - curr[1]
    const len2 = Math.hypot(dx2, dy2)

    if (len1 < 0.5 || len2 < 0.5) {
      segments.push({ a: curr, ctrl: null, b: curr })
      continue
    }

    const r = Math.min(maxRadius, len1 * ratio, len2 * ratio)
    const a = [curr[0] + (dx1 / len1) * r, curr[1] + (dy1 / len1) * r]
    const b = [curr[0] + (dx2 / len2) * r, curr[1] + (dy2 / len2) * r]
    segments.push({ a, ctrl: curr, b })
  }

  let out = `M${fmt(segments[0].a[0])} ${fmt(segments[0].a[1])}`
  for (let i = 0; i < n; i++) {
    const seg = segments[i]
    if (i > 0) out += ` L${fmt(seg.a[0])} ${fmt(seg.a[1])}`
    if (seg.ctrl) {
      out += ` Q${fmt(seg.ctrl[0])} ${fmt(seg.ctrl[1])} ${fmt(seg.b[0])} ${fmt(seg.b[1])}`
    }
  }
  return out + ' Z'
}

function toCurvedPath(rawPath) {
  return rawPath
    .split('Z')
    .map(part => part.replace(/^M/i, '').trim())
    .filter(Boolean)
    .map(part => {
      const nums = part.split(/\s+/).map(Number)
      const pts = []
      for (let i = 0; i + 1 < nums.length; i += 2) pts.push([nums[i], nums[i + 1]])
      return smoothClosedSubpath(pts)
    })
    .join(' ')
}

const rawRegions = [
  { id: '경기', x: 126, y: 55, d: 'M215 33 259 25 274 42 274 53 282 62 272 76 275 89 270 103 236 125 219 117 206 119 195 110 196 78Z' },
  { id: '서울', x: 141, y: 91, d: 'M215 76 235 70 250 81 236 98 215 91Z' },
  { id: '인천', x: 137, y: 124, d: 'M191 76 200 79 206 98 191 105 181 98Z' },
  { id: '강원', x: 381, y: 49, d: 'M259 25 272 24 283 20 299 14 305 25 313 32 319 45 332 47 337 57 341 67 348 77 351 88 358 97 363 110 352 115 342 114 331 127 318 121 312 115 300 118 289 111 270 103 275 89 272 76 282 62 274 53 274 42Z' },
  { id: '충북', x: 387, y: 102, d: 'M270 103 289 111 300 118 312 115 318 121 331 127 300 151 281 182 257 168 262 143 236 125Z' },
  { id: '충남', x: 136, y: 160, d: 'M195 110 206 119 219 117 236 125 247 133 262 143 257 168 248 172 237 188 221 181 209 185 193 184 197 173 193 167 199 163 185 161 181 152 172 155 176 147 167 139 176 135 181 143 188 140 184 130 191 128Z' },
  { id: '세종', x: 228, y: 150, d: 'M228 140 245 141 244 157 227 158Z' },
  { id: '대전', x: 238, y: 179, d: 'M239 162 253 163 257 177 242 183Z' },
  { id: '경북', x: 396, y: 149, d: 'M331 127 342 114 352 115 363 110 378 160 373 204 349 216 305 205 281 182 300 151Z' },
  { id: '전북', x: 138, y: 202, d: 'M193 184 209 185 221 181 237 188 248 172 257 168 281 182 277 192 277 201 272 211 257 219 246 231 224 226 212 229 200 225 180 207Z' },
  { id: '대구', x: 326, y: 196, d: 'M319 181 336 178 345 191 332 202 318 195Z' },
  { id: '전남', x: 139, y: 273, d: 'M200 225 212 229 224 226 246 231 257 219 272 211 279 239 271 246 269 257 261 273 255 264 249 275 243 287 235 283 235 276 221 275 217 282 208 279 210 290 202 291 197 281 191 284 190 275 183 284 174 277 178 270 174 266 183 259 178 256 181 250 176 241 185 237 192 240Z' },
  { id: '광주', x: 221, y: 244, d: 'M210 235 226 233 232 244 217 251 207 245Z' },
  { id: '경남', x: 314, y: 243, d: 'M272 211 277 201 277 192 281 182 290 192 295 192 305 205 318 208 331 206 349 216 357 207 373 204 370 215 364 237 352 240 351 249 345 258 337 251 326 253 324 263 314 253 305 257 302 253 297 266 290 269 283 259 277 269 261 273 269 257 271 246 279 239Z' },
  { id: '울산', x: 398, y: 211, d: 'M361 209 376 207 371 224 359 228Z' },
  { id: '부산', x: 399, y: 255, d: 'M349 233 365 230 356 246 343 253 339 244Z' },
  { id: '제주', x: 268, y: 317, d: 'M182 325 186 319 195 317 205 311 217 311 222 307 234 309 240 315 236 321 225 327 216 327 207 331 194 331 188 328 183 329Z' },
  { id: '독도', x: 462, y: 92, d: 'M426 128 433 123 444 126 443 133 433 136 427 133ZM457 139 464 136 470 139 466 144 459 144Z' },
]

// Smooth organic curved regional paths in the SVG viewBox.
export const collectionRegions = rawRegions.map(region => ({
  ...region,
  d: toCurvedPath(region.d),
}))
