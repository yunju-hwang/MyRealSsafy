import { ref } from 'vue'
import { readLocal, writeLocal } from './planner/storage'

const key = 'enjoytrip.local.page-views.v1'
const dateFormat = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit',
})
export const trackedPages = {
  '/': '홈', '/explore': '관광지 탐색', '/planner': '여행 플래너',
  '/trips': '나의 여행 일정', '/island': '나의 여행 공간', '/records': '여행 기록',
  '/community': '커뮤니티', '/account': '마이페이지',
}
export const pageViews = ref(readLocal(key, {}))
export const analyticsToday = () => dateFormat.format(new Date())

function recentDates(length) {
  const today = Date.parse(analyticsToday())
  return Array.from({ length }, (_, index) => new Date(today - (length - index - 1) * 86400000).toISOString().slice(0, 10))
}

export function trackPage(path) {
  if (!Object.hasOwn(trackedPages, path)) return
  const dates = new Set(recentDates(60))
  const current = readLocal(key, pageViews.value)
  const counts = Object.fromEntries(Object.entries(current).filter(([date]) => dates.has(date)))
  const day = analyticsToday()
  const pages = counts[day] ?? {}
  counts[day] = { ...pages, [path]: (pages[path] ?? 0) + 1 }
  pageViews.value = counts
  writeLocal(key, counts)
}

export function report(days, sample = false) {
  const dates = recentDates(days * 2)
  const totals = Object.fromEntries(Object.keys(trackedPages).map(path => [path, 0]))
  const series = dates.map((date, index) => {
    const visits = Object.keys(trackedPages).reduce((sum, path, rank) => {
      const count = sample ? Math.max(0, Math.round((75 - rank * 7) * (1 + .35 * Math.sin(index * 1.16 - rank) + index / (days * 3)))) : pageViews.value[date]?.[path] ?? 0
      if (index >= days) totals[path] += count
      return sum + count
    }, 0)
    return { date, visits }
  })
  return {
    series: series.slice(days),
    previousTotal: series.slice(0, days).reduce((total, day) => total + day.visits, 0),
    ranking: Object.entries(totals).map(([path, visits]) => ({ path, name: trackedPages[path], visits })).sort((a, b) => b.visits - a.visits),
  }
}
