import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi } from 'vitest'
import CollectionFigurine from '../CollectionFigurine.vue'
import CommunityView from '../CommunityView.vue'
import CuteTrashBin from '../CuteTrashBin.vue'
import DesktopView from '../DesktopView.vue'
import JourneysView from '../JourneysView.vue'
import LandmarkCollection from '../LandmarkCollection.vue'
import LandmarkObservatory from '../LandmarkObservatory.vue'
import NotionBlogEditor from '../NotionBlogEditor.vue'
import OsWindow from '../os/OsWindow.vue'
import ServerTrips from '../planner/ServerTrips.vue'
import AdminOperations from '../AdminOperations.vue'
import TripConditions from '../planner/TripConditions.vue'
import TravelRecordsView from '../TravelRecordsView.vue'
import TripiChat from '../TripiChat.vue'
import { appById } from '../os/apps'
import { REGION_LANDMARK_MAP } from '../collectionGeography'
import { initConditions } from '../planner/data'
import { savedTrips } from '../planner/storage'
import { useAuth } from '../stores/auth'

describe('My desktop UI refinements', () => {
  it('reorders stops smoothly with TransitionGroup inside JourneysView editor', async () => {
    const previous = savedTrips.slice()
    savedTrips.splice(0, savedTrips.length, {
      title: '제주 스르륵 여행',
      region: '제주',
      start: '2099-12-15',
      days: [['성산일출봉', '섭지코지', '우도']],
    })
    const view = mount(JourneysView, { global: { stubs: { RouterLink: true } } })
    const button = label => view.findAll('button').find(item => item.text().trim() === label)
    try {
      await view.get('[aria-label="전체 일정 1개"]').trigger('click')
      await view.get('.journey-folder-file').trigger('click')
      await button('일정 편집').trigger('click')

      const list = view.get('.doc-stop-list')
      expect(list.findAll('.doc-stop-item').map(el => el.get('.doc-stop-item__name').text())).toEqual([
        '1. 성산일출봉',
        '2. 섭지코지',
        '3. 우도',
      ])

      await view.get('button[aria-label="섭지코지 위로"]').trigger('click')
      expect(list.findAll('.doc-stop-item').map(el => el.get('.doc-stop-item__name').text())).toEqual([
        '1. 섭지코지',
        '2. 성산일출봉',
        '3. 우도',
      ])
      expect(list.find('.doc-stop-item.is-just-moved').text()).toContain('섭지코지')

      await view.get('button[aria-label="섭지코지 아래로"]').trigger('click')
      expect(list.findAll('.doc-stop-item').map(el => el.get('.doc-stop-item__name').text())).toEqual([
        '1. 성산일출봉',
        '2. 섭지코지',
        '3. 우도',
      ])
    } finally {
      view.unmount()
      savedTrips.splice(0, savedTrips.length, ...previous)
    }
  })

  it('renders pixel cat trash bin with paws, feet, dot message, and opens mouth while dragging', async () => {
    const view = mount(CuteTrashBin, {
      props: {
        dragging: false,
        contextLabel: '일정',
      },
    })
    try {
      const svg = view.get('.cute-trash__svg')
      expect(svg.attributes('shape-rendering')).toBe('crispEdges')
      expect(view.find('.cute-trash__tail').exists()).toBe(true)
      expect(view.find('.cute-trash__paw--left').exists()).toBe(false)
      expect(view.find('.cute-trash__feet').exists()).toBe(false)
      expect(view.find('.cute-trash__mouth--closed').exists()).toBe(true)
      expect(view.find('.cute-trash__label').exists()).toBe(false)
      expect(view.text()).not.toContain('냥 휴지통')
      expect(view.attributes('data-mouth-open')).toBe('false')

      await view.setProps({ dragging: true, draggingLabel: '부산 바다 여행' })
      expect(view.attributes('data-mouth-open')).toBe('true')
      expect(view.attributes('data-mouth-wide')).toBe('true')
      expect(view.findAll('.cute-trash__eye-dot')).toHaveLength(2)
      expect(view.find('.cute-trash__kirby-mouth.is-wide').exists()).toBe(true)
      const mouthRects = view.findAll('.cute-trash__kirby-mouth rect')
      expect(mouthRects.every(r => r.attributes('fill') === '#e53946')).toBe(true)
      expect(view.get('.cute-trash__bubble').text()).toContain('삭제할 일정을 끌어달라냥!')
      expect(view.find('.cute-trash__dot-tag').exists()).toBe(false)
      expect(view.find('.cute-trash__bubble-tail').exists()).toBe(true)
    } finally {
      view.unmount()
    }
  })

  it('cycles left -> center -> right -> left text alignment from the single BLOCKS alignment icon and renders aligned blocks', async () => {
    const pinia = createPinia()
    const wrapper = mount(NotionBlogEditor, {
      global: { plugins: [pinia] },
      props: {
        title: '정렬 테스트 글',
        modelValue: '가운데로 맞출 여행 문장입니다.',
      },
    })

    try {
      const alignBtn = wrapper.get('.nb-toolbar .nb-align-btn')
      expect(alignBtn.attributes('data-align')).toBe('left')
      expect(wrapper.get('textarea.nb-body-textarea').attributes('data-align')).toBe('left')

      // Click 1: left -> center
      await alignBtn.trigger('click')
      expect(alignBtn.attributes('data-align')).toBe('center')
      expect(wrapper.get('textarea.nb-body-textarea').attributes('data-align')).toBe('center')
      let emitted = wrapper.emitted('update:modelValue')
      expect(emitted.at(-1)[0]).toContain(':::align-center\n가운데로 맞출 여행 문장입니다.\n:::')

      // Check live preview reflects center alignment
      await wrapper.get('button[aria-label="미리보기"]').trigger('click')
      expect(wrapper.get('.nb-prev-p').classes()).toContain('is-text-center')

      // Click 2: center -> right
      await alignBtn.trigger('click')
      expect(alignBtn.attributes('data-align')).toBe('right')
      expect(wrapper.get('textarea.nb-body-textarea').attributes('data-align')).toBe('right')
      emitted = wrapper.emitted('update:modelValue')
      expect(emitted.at(-1)[0]).toContain(':::align-right\n가운데로 맞출 여행 문장입니다.\n:::')

      // Click 3: right -> left
      await alignBtn.trigger('click')
      expect(alignBtn.attributes('data-align')).toBe('left')
      emitted = wrapper.emitted('update:modelValue')
      expect(emitted.at(-1)[0]).toBe('가운데로 맞출 여행 문장입니다.')
    } finally {
      wrapper.unmount()
    }

    // Verify TravelRecordsView parses & renders aligned blocks properly
    localStorage.clear()
    const pinia2 = createPinia()
    const auth = useAuth(pinia2)
    auth.member = { memberId: 7 }
    const diaryRecord = {
      recordId: 77,
      memberId: 7,
      title: '정렬된 여행 일기',
      content: ':::align-center\n## 가운데 소제목\n\n가운데 문단\n:::\n\n:::align-right\n오른쪽 날짜 서명\n:::',
      contentFormat: 'MARKDOWN',
      visibility: 'PRIVATE',
      createdAt: '2026-12-23T10:00:00Z',
      photos: [],
    }
    const reqSpy = vi.spyOn(auth, 'request').mockImplementation(async path => {
      if (path.startsWith('/records?')) return { content: [diaryRecord], totalPages: 1, hasNext: false }
      if (path === '/records/77') return diaryRecord
      if (path.startsWith('/visits?')) return { content: [], totalPages: 0, hasNext: false }
      throw new Error('Unexpected: ' + path)
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/records', component: { render: () => null } }],
    })
    await router.push('/records?recordId=77')
    const diaryView = mount(TravelRecordsView, { global: { plugins: [pinia2, router] } })
    try {
      await flushPromises()
      expect(diaryView.get('.diary-blog-h3').classes()).toContain('is-text-center')
      const paragraphs = diaryView.findAll('.diary-blog-body .diary-content')
      expect(paragraphs[0].classes()).toContain('is-text-center')
      expect(paragraphs[1].classes()).toContain('is-text-right')
    } finally {
      diaryView.unmount()
      reqSpy.mockRestore()
    }
  })

  it('uses icon-only dot mood picker, right-aligned icon comment actions, and BLOCKS align button in CommunityView', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 9, nickname: '여행러', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/community', component: CommunityView },
        { path: '/login', component: { render: () => null } },
      ],
    })
    const post = {
      postId: 201,
      memberId: 9,
      nickname: '여행러',
      boardType: 'FREE',
      title: '커뮤니티 댓글 테스트',
      content: ':::align-center\n가운데 정렬된 본문\n:::',
      viewCount: 5,
      createdAt: '2026-12-23T09:00:00Z',
    }
    const comments = [
      {
        commentId: 601,
        memberId: 9,
        nickname: '여행러',
        content: '[dot:happy] 깔끔한 댓글 테스트!',
        createdAt: '2026-12-23T09:10:00Z',
      },
    ]
    const fetchSpy = vi.fn(async url => {
      const req = new URL(url, 'http://localhost:8081')
      if (req.pathname.endsWith('/posts/201/comments')) {
        return new Response(JSON.stringify({ success: true, data: { content: comments, totalPages: 1, hasNext: false } }))
      }
      return new Response(JSON.stringify({ success: true, data: { content: [post], totalPages: 1, hasNext: false } }))
    })
    vi.stubGlobal('fetch', fetchSpy)
    const reqSpy = vi.spyOn(auth, 'request').mockImplementation(async path => {
      if (path === '/posts/201') {
        return { post, imageUrls: [], likes: { liked: false, likeCount: 0 } }
      }
      throw new Error('Unexpected auth request: ' + path)
    })

    await router.push('/community?post=201')
    const view = mount(CommunityView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()

      // 1) Rendered aligned post content
      expect(view.get('.cm-blog-body .community-content').classes()).toContain('is-text-center')

      // 2) Dot mood picker buttons have no visible Korean text labels
      const dotButtons = view.findAll('.cm-dot-btn')
      expect(dotButtons).toHaveLength(5)
      for (const btn of dotButtons) {
        expect(btn.text().trim()).toBe('')
      }
      const pickerText = view.get('.cm-dot-picker').text()
      for (const label of ['기쁨', '감동', '놀람', '궁금', '최고']) {
        expect(pickerText).not.toContain(label)
      }

      // 3) Reply, Edit, Delete are icon-only buttons at the right side of the comment header
      const headActions = view.get('.cm-comment__head .cm-comment__actions')
      const replyBtn = headActions.get('button[aria-label="답글"]')
      const editBtn = headActions.get('button[aria-label="수정"]')
      const deleteBtn = headActions.get('button[aria-label="삭제"]')
      expect(replyBtn.text().trim()).toBe('')
      expect(editBtn.text().trim()).toBe('')
      expect(deleteBtn.text().trim()).toBe('')

      // 4) Opening compose form exposes the alignment button inside BLOCKS
      await view.findAll('button').find(b => b.text().includes('글쓰기')).trigger('click')
      await flushPromises()
      expect(view.find('.nb-toolbar .nb-align-btn').exists()).toBe(true)
    } finally {
      view.unmount()
      reqSpy.mockRestore()
      vi.unstubAllGlobals()
    }
  })

  it('adds ServerTrips visibility toggle, removes statusbar/text clutter, and routes OsWindow home button to /desktop', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 5, nickname: '여행러', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/desktop', component: { render: () => null } },
        { path: '/trips', component: ServerTrips },
        { path: '/planner', component: { render: () => null } },
        { path: '/login', component: { render: () => null } },
      ],
    })
    const planData = {
      planId: 55,
      title: '강릉 공개 테스트',
      startDate: '2026-12-25',
      endDate: '2026-12-26',
      travelerCount: 2,
      isOwner: true,
      isPublic: false,
      version: 1,
      days: [{ dayId: 1, travelDate: '2026-12-25', items: [] }],
    }
    const reqSpy = vi.spyOn(auth, 'request').mockImplementation(async (path, options) => {
      if (path === '/plans/55') return { ...planData }
      if (path === '/plans/55/visibility' && options?.method === 'PATCH') {
        expect(options.body).toEqual({ isPublic: true, expectedVersion: 1 })
        planData.isPublic = true
        planData.version = 2
        return { planId: 55, isPublic: true, version: 2 }
      }
      if (path.startsWith('/plans?page=')) {
        return { content: [planData], hasNext: false }
      }
      throw new Error('Unexpected path: ' + path)
    })

    await router.push('/trips?planId=55')
    const view = mount(ServerTrips, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      const visBtn = view.get('.server-trips__vis-btn')
      expect(visBtn.text()).toContain('일정 비공개')
      await visBtn.trigger('click')
      await flushPromises()
      expect(visBtn.text()).toContain('일정 공개 중')
      expect(view.text()).not.toContain('서버 여행 저장소')

      await router.push('/trips?server=1')
      await flushPromises()
      expect(view.get('th.server-trips__col-action').text().trim()).toBe('')
      expect(view.text()).not.toContain('서버 여행 저장소')
    } finally {
      view.unmount()
      reqSpy.mockRestore()
    }

    // OsWindow home icon button routes to /desktop (My desktop)
    const win = mount(OsWindow, {
      props: { app: { id: 'trips', title: '내 여행', icon: 'documents', size: 'full' } },
      global: { plugins: [router] },
    })
    try {
      const homeBtn = win.get('button[aria-label="내 여행 공간으로"]')
      await homeBtn.trigger('click')
      await flushPromises()
      expect(router.currentRoute.value.path).toBe('/desktop')
    } finally {
      win.unmount()
    }
  })

  it('refines TravelRecords toast & removes photo URL input, and updates Collection & Observatory UI', async () => {
    localStorage.clear()
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 12 }
    const rec = {
      recordId: 88,
      memberId: 12,
      title: '토스트 테스트 일기',
      content: '오늘의 여행 기록',
      contentFormat: 'MARKDOWN',
      visibility: 'PRIVATE',
      createdAt: '2026-12-23T10:00:00Z',
      photos: [],
    }
    const reqSpy = vi.spyOn(auth, 'request').mockImplementation(async path => {
      if (path.startsWith('/records?')) return { content: [rec], totalPages: 1, hasNext: false }
      if (path === '/records/88') return rec
      if (path.startsWith('/visits?')) return { content: [], totalPages: 0, hasNext: false }
      throw new Error('Unexpected: ' + path)
    })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/records', component: { render: () => null } },
        { path: '/collection', component: { render: () => null } },
      ],
    })
    await router.push('/records?recordId=88')
    const diary = mount(TravelRecordsView, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      expect(diary.text()).not.toContain('사진 주소 추가')
    } finally {
      diary.unmount()
      reqSpy.mockRestore()
    }

    await router.push('/collection')
    const collection = mount(LandmarkCollection, { global: { plugins: [createPinia(), router] } })
    try {
      await flushPromises()
      const firstSlot = collection.findAll('button.cabinet-slot')[0]
      expect(firstSlot.find('.slot-top .slot-caption .slot-region').exists()).toBe(true)
      expect(firstSlot.find('.slot-top .slot-caption .slot-name').exists()).toBe(true)
      await firstSlot.trigger('click')
      expect(collection.text()).not.toContain('기준 반경')
    } finally {
      collection.unmount()
    }

    const observatory = mount(LandmarkObservatory, { global: { plugins: [createPinia(), router] } })
    try {
      await flushPromises()
      expect(observatory.get('.sphere-hint-text').text().trim()).toBe('마우스 휠, 좌우 스와이프로 회전')
      expect(observatory.find('.atlas-stagger-head').exists()).toBe(true)
      expect(observatory.find('.atlas-stagger-footer').exists()).toBe(true)
      expect(observatory.text()).not.toContain('기준 반경')
      expect(observatory.text()).not.toContain('입체 구체를 좌우로 스와이프해')

      // All 18 individual region category chips shown; clicking pauses top-to-bottom wave, re-clicking resumes it
      const regionChips = observatory.findAll('.group-filters .group-chip')
      expect(regionChips).toHaveLength(18)
      expect(observatory.find('.atlas-wave-layer').exists()).toBe(true)

      const jejuChip = regionChips.find(btn => btn.text().trim() === '제주')
      await jejuChip.trigger('click')
      expect(jejuChip.attributes('aria-pressed')).toBe('true')
      expect(observatory.find('.atlas-wave-layer').exists()).toBe(false)

      await jejuChip.trigger('click')
      expect(jejuChip.attributes('aria-pressed')).toBe('false')
      expect(observatory.find('.atlas-wave-layer').exists()).toBe(true)
    } finally {
      observatory.unmount()
    }

    // DesktopView removes guide box and single-click hint text
    const desktop = mount(DesktopView, { global: { plugins: [createPinia(), router], stubs: { RouterLink: true } } })
    try {
      await flushPromises()
      expect(desktop.text()).not.toContain('더블클릭 없이 한 번 클릭으로 열립니다')
      expect(desktop.text()).not.toContain('공간 안내')
      expect(desktop.text()).not.toContain('폴더를 열어 저장된 여행 일정')
      expect(desktop.find('.my-space__trips').exists()).toBe(false)
      expect(desktop.text()).not.toContain('MY TRIP FILES')
      expect(desktop.text()).not.toContain('저장된 여행 일정')
    } finally {
      desktop.unmount()
    }
  })

  it('allows dragging and resizing the floating TRIPBOT chat window', async () => {
    const pinia = createPinia()
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    await router.push('/')
    const view = mount(TripiChat, { global: { plugins: [pinia, router], stubs: { RouterLink: true } } })
    try {
      await view.get('.tripi-launch').trigger('click')
      await flushPromises()

      const panel = view.get('#tripi-panel')
      vi.spyOn(panel.element, 'getBoundingClientRect').mockReturnValue({
        left: 800, top: 200, width: 360, height: 460, right: 1160, bottom: 660,
      })

      // Drag title bar to move window freely
      await view.get('.tripi-bar').trigger('pointerdown', { clientX: 900, clientY: 220 })
      window.dispatchEvent(new MouseEvent('pointermove', { clientX: 650, clientY: 140 }))
      window.dispatchEvent(new MouseEvent('pointerup'))
      await flushPromises()
      expect(panel.attributes('style')).toContain('left: 550px')
      expect(panel.attributes('style')).toContain('top: 120px')

      // Resize window via SE corner handle
      await view.get('.tripi-resize--se').trigger('pointerdown', { clientX: 910, clientY: 580 })
      window.dispatchEvent(new MouseEvent('pointermove', { clientX: 1010, clientY: 660 }))
      window.dispatchEvent(new MouseEvent('pointerup'))
      await flushPromises()
      expect(panel.attributes('style')).toContain('width: 460px')
      expect(panel.attributes('style')).toContain('height: 540px')
    } finally {
      view.unmount()
    }
  })

  it('renders crisp pixel-art SVGs for all 18 collection landmarks and matches them 1:1 in AI TripConditions', async () => {
    for (const [, landmark] of Object.entries(REGION_LANDMARK_MAP)) {
      const fig = mount(CollectionFigurine, { props: { id: landmark.id } })
      try {
        expect(fig.find('img').exists()).toBe(false)
        expect(fig.get('svg.figurine-svg').attributes('shape-rendering')).toBe('crispEdges')
      } finally {
        fig.unmount()
      }
    }

    const pinia = createPinia()
    const trip = initConditions({})
    const planner = mount(TripConditions, {
      props: {
        modelValue: trip,
        profile: { name: '탐험가', recommended: ['제주', '서울', '부산'], tags: [], priorities: [] },
      },
      global: { plugins: [pinia] },
    })
    try {
      // Expand all regions and check every region card matches My desktop REGION_LANDMARK_MAP
      const expandBtn = planner.findAll('button').find(b => b.text().includes('전국 지역 보기'))
      await expandBtn.trigger('click')
      const regionTiles = planner.findAll('.wiz-region-tile')
      expect(regionTiles.length).toBeGreaterThanOrEqual(17)
      for (const tile of regionTiles) {
        const regionName = tile.get('.wiz-tile-meta strong').text().trim()
        const expected = REGION_LANDMARK_MAP[regionName]
        expect(expected).toBeTruthy()
        expect(tile.get('.wiz-region-landmark').text()).toContain(expected.name)
        expect(tile.get('.figurine-root').attributes('data-landmark-id')).toBe(expected.id)
        expect(tile.find('img').exists()).toBe(false)
        expect(tile.get('svg.figurine-svg').attributes('shape-rendering')).toBe('crispEdges')
      }
    } finally {
      planner.unmount()
    }
  })

  it('uses unified full window size for My desktop and all its sub-pages (trips, records, collection)', () => {
    const sizes = ['my-space', 'trips', 'records', 'collection'].map(id => appById(id)?.size)
    expect(sizes).toEqual(['full', 'full', 'full', 'full'])
  })

  it('deletes a stop via cat trash drop in ServerTrips without window.confirm and shows cat speech bubble', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    auth.member = { memberId: 1, nickname: '여행자', role: 'USER' }

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/trips', component: ServerTrips },
        { path: '/desktop', component: { render: () => null } },
      ],
    })
    await router.push({ path: '/trips', query: { planId: '7' } })

    let items = [
      { itemId: 101, attractionId: 1, attractionName: '성산일출봉', visitOrder: 1, status: 'PLANNED' },
      { itemId: 102, attractionId: 2, attractionName: '우도', visitOrder: 2, status: 'PLANNED' },
    ]
    const confirmSpy = vi.spyOn(window, 'confirm').mockImplementation(() => {
      throw new Error('window.confirm must not be called when dropping on cat trash')
    })
    const alertSpy = vi.spyOn(window, 'alert').mockImplementation(() => {
      throw new Error('window.alert must not be called when dropping on cat trash')
    })
    vi.spyOn(auth, 'request').mockImplementation(async (path, options = {}) => {
      if (path.startsWith('/plans/7/items/101') && options.method === 'DELETE') {
        items = items.filter(it => it.itemId !== 101)
        return { version: 2 }
      }
      if (path === '/plans/7') {
        return {
          planId: 7,
          title: '제주 여행',
          regionName: '제주',
          startDate: '2026-06-01',
          endDate: '2026-06-02',
          status: 'CONFIRMED',
          isPublic: true,
          isOwner: true,
          version: 1,
          days: [{ dayId: 11, dayNumber: 1, travelDate: '2026-06-01', items: [...items] }],
        }
      }
      if (path.includes('/expenses')) return { items: [], totalAmount: 0 }
      return { content: [] }
    })
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      success: true,
      data: { attractionId: 1, name: '성산일출봉', address: '제주', latitude: 33.4584, longitude: 126.9425 },
    }), { status: 200, headers: { 'content-type': 'application/json' } })))

    const view = mount(ServerTrips, { global: { plugins: [pinia, router] } })
    try {
      await flushPromises()
      const stops = view.findAll('.server-trips__stop')
      expect(stops).toHaveLength(2)

      // Drag first stop and verify dragging over itself does NOT toggle is-drop-over
      await stops[0].trigger('dragstart')
      await stops[0].trigger('dragover')
      expect(stops[0].classes()).not.toContain('is-drop-over')

      // Drag over second stop; child-internal dragleave must NOT flicker is-drop-over off
      await stops[1].trigger('dragover')
      expect(stops[1].classes()).toContain('is-drop-over')
      const childSpan = stops[1].get('.server-trips__stop-name').element
      await stops[1].trigger('dragleave', { relatedTarget: childSpan })
      expect(stops[1].classes()).toContain('is-drop-over')

      // Drop onto CuteTrashBin -> no confirm/alert, deletes stop, shows cat bubble message
      await view.get('.cute-trash').trigger('drop')
      await flushPromises()

      expect(confirmSpy).not.toHaveBeenCalled()
      expect(alertSpy).not.toHaveBeenCalled()
      expect(view.get('.cute-trash__bubble').text()).toContain('성산일출봉')
      expect(view.findAll('.server-trips__stop')).toHaveLength(1)
    } finally {
      confirmSpy.mockRestore()
      alertSpy.mockRestore()
      view.unmount()
    }
  })

  it('signs in with the frontend-only dev admin account (tripadmin) and loads admin mock tabs without backend', async () => {
    const pinia = createPinia()
    const auth = useAuth(pinia)
    await auth.login({ loginId: 'tripadmin', password: 'tripadmin1234' })
    expect(auth.member?.role).toBe('ADMIN')
    expect(auth.member?.nickname).toBe('프론트 관리자')
    expect(auth.isPreviewSession).toBe(true)

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/admin', component: AdminOperations },
        { path: '/community', component: { render: () => null } },
      ],
    })
    await router.push('/admin')
    const view = mount(AdminOperations, { global: { plugins: [pinia, router] } })
    try {
      await view.findAll('button[role="tab"], button.ops-tab').find(b => b.text().includes('회원')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('프론트 관리자')
      expect(view.text()).toContain('제주를 걷는 여행자')

      await view.findAll('button[role="tab"], button.ops-tab').find(b => b.text().includes('게시글')).trigger('click')
      await flushPromises()
      const postLink = view.get('a.ops-title-link')
      expect(postLink.attributes('href')).toBe('/community?post=11')

      // Hiding a post displays a floating top popup toast (.ops-toast) instead of an inline banner
      vi.useFakeTimers()
      await view.findAll('button').find(b => b.text() === '숨기기').trigger('click')
      await flushPromises()
      expect(view.find('.ops-toast').exists()).toBe(true)
      expect(view.get('.ops-toast').text()).toContain('상태를 변경했어요.')
      expect(view.find('.ops-body .os-alert--ok').exists()).toBe(false)
      vi.advanceTimersByTime(3000)
      await flushPromises()
      expect(view.find('.ops-toast').exists()).toBe(false)
      vi.useRealTimers()

      await view.findAll('button[role="tab"], button.ops-tab').find(b => b.text().includes('공지사항')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('TRIPBIT OS 2.0 도트 랜드마크 수집 오픈')
      const noticeLink = view.get('a.ops-title-link')
      expect(noticeLink.attributes('href')).toBe('/community?notice=41')

      await view.findAll('button[role="tab"], button.ops-tab').find(b => b.text().includes('AI 참고 문서')).trigger('click')
      await flushPromises()
      expect(view.text()).toContain('2026-06-10')
      expect(view.text()).not.toContain('10:15')

      // Deleting a comment opens an in-app popup modal instead of window.confirm
      const confirmSpy = vi.spyOn(window, 'confirm').mockImplementation(() => {
        throw new Error('window.confirm must not be called for comment deletion')
      })
      try {
        await view.findAll('button[role="tab"], button.ops-tab').find(b => b.text().includes('댓글')).trigger('click')
        await flushPromises()
        const beforeCount = view.findAll('tbody tr').length
        await view.findAll('tbody button').find(b => b.text() === '삭제').trigger('click')
        await flushPromises()
        expect(confirmSpy).not.toHaveBeenCalled()
        expect(view.find('.ops-confirm-modal').exists()).toBe(true)
        await view.get('.ops-confirm-actions .os-btn--danger').trigger('click')
        await flushPromises()
        expect(view.find('.ops-confirm-modal').exists()).toBe(false)
        expect(view.findAll('tbody tr')).toHaveLength(beforeCount - 1)
        expect(view.get('.ops-toast').text()).toContain('삭제했어요.')
      } finally {
        confirmSpy.mockRestore()
      }
    } finally {
      auth.clear()
      view.unmount()
    }
  })
})
