import { commitTrips, savedTrips } from './storage'

export function courseSnapshot(trip) {
  return { title: trip.title, region: trip.region, days: trip.days.map(day => [...day]) }
}

export function readCourse(value) {
  try {
    const course = JSON.parse(value)
    if (!course || typeof course.title !== 'string' || !course.title.trim() || course.title.length > 100 ||
      typeof course.region !== 'string' || course.region.length > 40 ||
      !Array.isArray(course.days) || !course.days.length || course.days.length > 60 ||
      !course.days.every(day => Array.isArray(day) && day.length <= 60 &&
        day.every(name => typeof name === 'string' && name.trim() && name.length <= 100))) return null
    return courseSnapshot(course)
  } catch {
    return null
  }
}

export function copyCourse(course) {
  const trip = { ...courseSnapshot(course), start: '', plannerId: crypto.randomUUID() }
  return commitTrips([trip, ...savedTrips]) ? trip : null
}
