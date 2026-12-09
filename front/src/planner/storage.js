import { reactive } from 'vue'
import { dateKey, plusDays } from './data'

export function readLocal(key, fallback) {
  try { return JSON.parse(localStorage.getItem(key)) ?? fallback }
  catch { return fallback }
}

export function writeLocal(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value))
    return true
  } catch { return false }
}

const tripKey = 'enjoytrip.demo.trips.v1'
export const savedTrips = reactive(readLocal(tripKey, [
  { title: '제주에서 보내는 주말', region: '제주', start: plusDays(dateKey(new Date()), 7), days: [['성산일출봉'], ['함덕해수욕장']] },
]))
export function commitTrips(trips) {
  if (!writeLocal(tripKey, trips)) return false
  savedTrips.splice(0, savedTrips.length, ...trips)
  return true
}
