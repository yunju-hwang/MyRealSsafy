import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import TravelRecordsView from '../TravelRecordsView.vue'
import { useAuth } from '../stores/auth'

it('supports creating, reading, updating, and deleting standalone markdown travel diaries via /records', async () => {
  localStorage.clear()
  const pinia = createPinia()
  const auth = useAuth(pinia)
  auth.member = { memberId: 42 }

  const stored = []
  let seq = 100
  const request = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
    if (path.startsWith('/records?')) {
      return { content: [...stored], totalPages: stored.length ? 1 : 0, hasNext: false }
    }
    if (path.startsWith('/visits?')) return { content: [], totalPages: 0, hasNext: false }
    if (path === '/records' && options?.method === 'POST') {
      expect(options.body).toEqual({
        title: '바다 보며 커피 한 잔',
        content: '## 아침 산책\n\n파도 소리가 정말 좋았던 하루였다.',
        contentFormat: 'MARKDOWN',
        visibility: 'PRIVATE',
      })
      const created = {
        recordId: ++seq,
        memberId: 42,
        visitId: null,
        attractionId: null,
        attractionName: null,
        ...options.body,
        createdAt: '2026-12-22T09:00:00Z',
        photos: [],
      }
      stored.unshift(created)
      return created
    }
    const singleMatch = path.match(/^\/records\/(\d+)$/)
    if (singleMatch) {
      const id = Number(singleMatch[1])
      const idx = stored.findIndex(item => item.recordId === id)
      if (!options?.method || options.method === 'GET') return stored[idx]
      if (options.method === 'PATCH') {
        expect(options.body.contentFormat).toBe('MARKDOWN')
        stored[idx] = { ...stored[idx], ...options.body }
        return stored[idx]
      }
      if (options.method === 'DELETE') {
        stored.splice(idx, 1)
        return null
      }
    }
    throw new Error('Unexpected API: ' + path)
  })
  const confirmSpy = vi.spyOn(window, 'confirm').mockReturnValue(true)

  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/records', component: { render: () => null } }],
  })
  await router.push('/records')
  const view = mount(TravelRecordsView, { global: { plugins: [pinia, router] } })
  try {
    await flushPromises()
    expect(view.text()).toContain('여행 일기')

    // Create a new standalone server diary with markdown syntax
    await view.findAll('button').find(b => b.text().includes('새 일기 쓰기')).trigger('click')
    await view.get('input[placeholder*="여행 일기 제목"]').setValue('바다 보며 커피 한 잔')
    await view.get('textarea[placeholder*="자유롭게 기록"]').setValue('## 아침 산책\n\n파도 소리가 정말 좋았던 하루였다.')
    await view.get('form.diary-form').trigger('submit')
    await flushPromises()

    expect(view.text()).toContain('바다 보며 커피 한 잔')
    expect(view.get('.diary-blog-h3').text()).toBe('아침 산책')

    // Update the diary
    await view.findAll('button').find(b => b.text().includes('일기 수정')).trigger('click')
    await view.get('input[placeholder*="여행 일기 제목"]').setValue('강릉 안목해변 일출 기록')
    await view.get('form.diary-form').trigger('submit')
    await flushPromises()
    expect(view.text()).toContain('강릉 안목해변 일출 기록')

    // Delete the diary
    await view.findAll('button').find(b => b.text().includes('일기 삭제')).trigger('click')
    await flushPromises()
    expect(view.text()).toContain('아직 작성한 여행 일기가 없어요.')
  } finally {
    view.unmount()
    request.mockRestore()
    confirmSpy.mockRestore()
    localStorage.clear()
  }
})
