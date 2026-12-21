import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import JourneysView from '../JourneysView.vue'
import { savedTrips } from '../planner/storage'

it('adds a searched place, moves it to another day, and persists the edited trip', async () => {
  const previous = savedTrips.slice()
  savedTrips.splice(0, savedTrips.length, {
    title: '테스트 여행', region: '제주', start: '2099-12-15', days: [['성산일출봉'], []],
  })
  const view = mount(JourneysView, { global: { stubs: { RouterLink: true } } })
  const button = label => view.findAll('button').find(item => item.text().trim() === label)
  try {
    const folderToggle = view.get('.journey-folder-toggle')
    const folderContents = view.get('#journey-folder-contents')
    expect(folderToggle.attributes('aria-expanded')).toBe('true')
    expect(folderContents.element.style.display).toBe('')
    expect(view.findAll('.journey-subfolders .journey-subfolder')).toHaveLength(4)

    await folderToggle.trigger('click')
    expect(folderToggle.attributes('aria-expanded')).toBe('false')
    expect(folderContents.element.style.display).toBe('none')

    await folderToggle.trigger('click')
    expect(folderToggle.attributes('aria-expanded')).toBe('true')

    await view.get('[aria-label="전체 일정 1개"]').trigger('click')
    expect(view.get('[aria-current="location"]').text()).toBe('전체')
    expect(view.get('.journey-folder-file').text()).toContain('테스트 여행')
    expect(view.get('.journeys-status').text()).toMatch(/^D-/)

    await view.get('[aria-label="여행 완료 일정 0개"]').trigger('click')
    expect(view.get('[aria-current="location"]').text()).toBe('여행 완료')
    expect(view.text()).toContain('해당하는 여행 일정이 없어요.')

    await view.get('[aria-label="전체 일정 1개"]').trigger('click')
    expect(view.find('.journeys-preview').exists()).toBe(false)
    await view.get('.journey-folder-file').trigger('click')
    expect(view.find('.journeys-preview').exists()).toBe(true)
    expect(view.get('.doc-viewer__title').text()).toBe('테스트 여행')

    await button('일정 편집').trigger('click')
    await view.get('input[type="search"]').setValue('해운대')
    expect(view.findAll('.journeys-place')).toHaveLength(1)
    await view.get('.journeys-place').trigger('click')
    await button('선택한 날짜에 추가').trigger('click')
    await view.get('select[aria-label="해운대 날짜 이동"]').setValue('1')
    await view.get('#journeys-edit').trigger('submit')
    expect(savedTrips[0].days).toEqual([['성산일출봉'], ['해운대']])
    expect(view.get('.journeys-preview').text()).toContain('해운대')
  } finally {
    view.unmount()
    savedTrips.splice(0, savedTrips.length, ...previous)
  }
})

it('removes individual places and confirmed days only when the edit is saved', async () => {
  const previous = savedTrips.slice()
  const previousStorage = localStorage.getItem('enjoytrip.demo.trips.v1')
  savedTrips.splice(0, savedTrips.length, {
    title: '삭제 테스트', region: '제주', start: '2099-12-15', days: [['성산일출봉'], ['해운대'], ['경복궁']],
  })
  const view = mount(JourneysView, { global: { stubs: { RouterLink: true } } })
  const button = label => view.findAll('button').find(item => item.text().trim() === label)
  try {
    await view.get('[aria-label="전체 일정 1개"]').trigger('click')
    await view.get('.journey-folder-file').trigger('click')
    await button('일정 편집').trigger('click')
    await view.get('button[aria-label="성산일출봉 삭제"]').trigger('click')
    await view.get('button[aria-label="2일차 삭제"]').trigger('click')
    await button('취소').trigger('click')
    expect(view.text()).toContain('해운대')
    await view.get('button[aria-label="2일차 삭제"]').trigger('click')
    await button('일차 삭제 확인').trigger('click')
    expect(savedTrips[0].days).toEqual([['성산일출봉'], ['해운대'], ['경복궁']])
    await view.get('#journeys-edit').trigger('submit')
    expect(savedTrips[0].days).toEqual([[], ['경복궁']])
    expect(view.get('.journeys-preview').text()).toContain('12월 16일')
    expect(view.get('.journeys-preview').text()).not.toContain('해운대')
  } finally {
    view.unmount()
    savedTrips.splice(0, savedTrips.length, ...previous)
    if (previousStorage === null) localStorage.removeItem('enjoytrip.demo.trips.v1')
    else localStorage.setItem('enjoytrip.demo.trips.v1', previousStorage)
  }
})
