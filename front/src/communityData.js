import { reactive } from 'vue'
import { readLocal, writeLocal } from './planner/storage'

const postKey = 'enjoytrip.community.posts.v1'
const hiddenKey = 'enjoytrip.admin.hidden.v1'
export const communityPosts = reactive(readLocal(postKey, [
  { id: 'seed-walk', category: '질문', title: '주말에 걷기 좋은 여행지가 있나요?', body: '가볍게 떠나서 걸을 수 있는 국내 여행지를 추천해 주세요.', date: '', likes: 2, liked: false },
  { id: 'seed-jeju', category: '여행 후기', title: '제주에서 만난 일출', body: '이른 아침 성산일출봉에 올라 바다가 밝아지는 모습을 봤어요.', date: '', likes: 5, liked: false },
  { id: 'seed-seoul', category: '코스 추천', title: '경복궁에서 시작하는 반나절 산책', body: '경복궁을 둘러보고 서촌 골목까지 천천히 걸어보세요.', date: '', likes: 3, liked: false },
]))
export const hiddenPosts = reactive(readLocal(hiddenKey, []))

export function persistPosts() {
  return writeLocal(postKey, communityPosts)
}
export function deletePost(id) {
  const index = communityPosts.findIndex(post => post.id === id)
  if (index === -1 || !writeLocal(postKey, communityPosts.filter(post => post.id !== id))) return false
  communityPosts.splice(index, 1)
  if (hiddenPosts.includes(id)) toggleHiddenPost(id)
  return true
}
export function toggleHiddenPost(id) {
  const updated = hiddenPosts.includes(id) ? hiddenPosts.filter(value => value !== id) : [...hiddenPosts, id]
  if (!writeLocal(hiddenKey, updated)) return false
  hiddenPosts.splice(0, hiddenPosts.length, ...updated)
  return true
}
