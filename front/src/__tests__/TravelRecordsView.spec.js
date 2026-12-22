import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { expect, it, vi } from 'vitest'
import TravelRecordsView from '../TravelRecordsView.vue'
import { useAuth } from '../stores/auth'

it('supports creating, reading, updating, and deleting travel diaries', async () => {
  localStorage.clear()
  const pinia = createPinia()
  const auth = useAuth(pinia)
  auth.member = { memberId: 42 }

  const request = vi.spyOn(auth, 'request').mockImplementation(async (path) => {
    if (path.startsWith('/records?')) return { content: [], totalPages: 0, hasNext: false }
    if (path.startsWith('/visits?')) return { content: [], totalPages: 0, hasNext: false }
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

    // Create a new diary with markdown syntax
    await view.findAll('button').find(b => b.text().includes('새 일기 쓰기')).trigger('click')
    await view.get('input[placeholder*="제주 성산일출봉"]').setValue('강릉 안목해변')
    await view.get('input[placeholder*="여행 일기 제목"]').setValue('바다 보며 커피 한 잔')
    await view.get('textarea[placeholder*="자유롭게 기록"]').setValue('## 아침 산책\n\n파도 소리가 정말 좋았던 하루였다.')
    await view.get('form.diary-form').trigger('submit')
    await flushPromises()

    expect(view.text()).toContain('바다 보며 커피 한 잔')
    expect(view.text()).toContain('강릉 안목해변')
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
