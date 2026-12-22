<script setup>
import { computed, ref, watch } from 'vue'
import OsIcon from '@/os/OsIcon.vue'
import CuteTrashBin from './CuteTrashBin.vue'
import { useAuth } from './stores/auth'
import { commitTrips, savedTrips } from './planner/storage'

const folders = [
  {
    id: 'trips',
    label: '내 여행',
    to: { path: '/trips', query: { server: '1' } },
    icon: 'folder',
    badgeIcon: 'documents',
    hint: '저장한 여행 일정을 폴더별로 정리하고 편집해요.',
  },
  {
    id: 'records',
    label: '여행 일기',
    to: '/records',
    icon: 'folder',
    badgeIcon: 'records',
    hint: '다녀온 여행의 추억을 일기로 작성하고 관리해요.',
  },
  {
    id: 'collection',
    label: '수집한 랜드마크',
    to: '/collection',
    icon: 'folder',
    badgeIcon: 'collection',
    hint: '방문 인증으로 모은 전국 랜드마크 수집함이에요.',
  },
]

const auth = useAuth()
const viewMode = ref('icons')
const activeId = ref(null)
const serverPlans = ref([])
const draggingTrip = ref(null)
const deletedLabel = ref('')
let deletedTimer = null

watch(() => auth.member?.memberId, async (memberId, _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  if (memberId == null || import.meta.env.MODE === 'test') {
    serverPlans.value = []
    return
  }
  try {
    const res = await auth.request('/plans?page=0&size=8')
    if (active) serverPlans.value = Array.isArray(res?.content) ? res.content : []
  } catch {
    if (active) serverPlans.value = []
  }
}, { immediate: true })

const desktopTrips = computed(() => {
  const remote = serverPlans.value.map(plan => ({
    key: `plan:${plan.planId}`,
    kind: 'server',
    id: plan.planId,
    title: plan.title,
    meta: plan.startDate && plan.endDate ? `${plan.startDate} ~ ${plan.endDate}` : '서버 일정',
    to: { path: '/trips', query: { planId: plan.planId } },
  }))
  const local = savedTrips.map((trip, idx) => ({
    key: `local:${trip.plannerId ?? idx}`,
    kind: 'local',
    localIndex: idx,
    title: trip.title,
    meta: trip.region || '로컬 일정',
    to: trip.plannerId ? { path: '/trips', query: { trip: trip.plannerId } } : '/trips',
  }))
  return [...remote, ...local].slice(0, 8)
})

const activeFolder = computed(() => folders.find(f => f.id === activeId.value) ?? null)
const tripCount = computed(() => serverPlans.value.length + savedTrips.length)

function onTripDragStart(item, event) {
  draggingTrip.value = item
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('application/x-tripbit-trash', item.key)
    event.dataTransfer.setData('text/plain', item.key)
  }
}

function onTripDragEnd() {
  draggingTrip.value = null
}

function showDeletedToast(text) {
  deletedLabel.value = text
  clearTimeout(deletedTimer)
  deletedTimer = setTimeout(() => { deletedLabel.value = '' }, 3200)
}

async function handleTrashDrop(payload) {
  const key = payload || draggingTrip.value?.key || ''
  const target = desktopTrips.value.find(item => item.key === key) || draggingTrip.value
  draggingTrip.value = null
  if (!target) return
  if (target.kind === 'server') {
    try {
      await auth.request(`/plans/${target.id}`, { method: 'DELETE' })
      serverPlans.value = serverPlans.value.filter(plan => plan.planId !== target.id)
      showDeletedToast(`‘${target.title}’ 일정을 삭제했어요.`)
    } catch (cause) {
      showDeletedToast(cause?.message || '일정을 삭제하지 못했어요.')
    }
    return
  }
  const next = savedTrips.filter((_, idx) => idx !== target.localIndex)
  if (commitTrips(next)) {
    showDeletedToast(`‘${target.title}’ 일정을 삭제했어요.`)
  } else {
    showDeletedToast('일정을 삭제하지 못했어요.')
  }
}
</script>

<template>
  <section class="os-app my-space" aria-labelledby="desktop-title">
    <h1 id="desktop-title" class="sr-only">내 여행 공간</h1>

    <div class="os-toolbar">
      <div class="my-space__path">
        <OsIcon name="computer" :size="16" />
        <span class="os-mono">C:\TRIPBIT\내 여행 공간</span>
      </div>
      <div class="os-toolbar__spacer" />
      <div class="my-space__view-toggle" role="group" aria-label="보기 방식">
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'icons'"
          @click="viewMode = 'icons'"
        >
          <OsIcon name="grid" :size="13" />
          큰 아이콘
        </button>
        <button
          type="button"
          class="os-btn os-btn--sm"
          :aria-pressed="viewMode === 'list'"
          @click="viewMode = 'list'"
        >
          <OsIcon name="list" :size="13" />
          자세히
        </button>
      </div>
      <RouterLink class="os-btn os-btn--primary os-btn--sm" to="/planner">
        <OsIcon name="plus" :size="13" />
        새 일정
      </RouterLink>
    </div>

    <div class="os-content my-space__body">
      <div class="my-space__canvas os-well">
        <ul v-if="viewMode === 'icons'" class="my-space__grid">
          <li v-for="folder in folders" :key="folder.id" class="my-space__cell">
            <RouterLink
              class="desktop-folder"
              :to="folder.to"
              @mouseenter="activeId = folder.id"
              @focus="activeId = folder.id"
              @mouseleave="activeId = null"
              @blur="activeId = null"
            >
              <span class="my-space__icon-stack" aria-hidden="true">
                <OsIcon :name="folder.icon" :size="60" />
                <span class="my-space__icon-badge">
                  <OsIcon :name="folder.badgeIcon" :size="20" />
                </span>
              </span>
              <span class="my-space__label">{{ folder.label }}</span>
            </RouterLink>
          </li>
        </ul>

        <table v-else class="os-table my-space__table">
          <thead>
            <tr>
              <th>이름</th>
              <th>종류</th>
              <th>설명</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="folder in folders"
              :key="folder.id"
              @mouseenter="activeId = folder.id"
              @mouseleave="activeId = null"
            >
              <td>
                <RouterLink class="desktop-folder my-space__row-link" :to="folder.to">
                  <OsIcon :name="folder.icon" :size="20" />
                  <span>{{ folder.label }}</span>
                </RouterLink>
              </td>
              <td class="os-meta">시스템 폴더</td>
              <td class="os-muted">{{ folder.hint }}</td>
            </tr>
          </tbody>
        </table>

        <!-- Draggable Saved Trips on Desktop (drag to trash bin to delete) -->
        <div v-if="desktopTrips.length" class="my-space__trips" aria-label="저장된 여행 일정 바로가기">
          <div class="my-space__trips-head">
            <span class="os-kicker">MY TRIP FILES</span>
            <span class="os-meta">일정을 오른쪽 아래 휴지통으로 끌어다 놓으면 삭제할 수 있어요</span>
          </div>
          <ul class="my-space__trip-list">
            <li
              v-for="item in desktopTrips"
              :key="item.key"
              class="my-space__trip-item"
              :class="{ 'is-dragging': draggingTrip?.key === item.key }"
              draggable="true"
              @dragstart="onTripDragStart(item, $event)"
              @dragend="onTripDragEnd"
            >
              <RouterLink class="my-space__trip-link" :to="item.to" draggable="false">
                <OsIcon name="documents" :size="18" />
                <span class="my-space__trip-copy">
                  <strong>{{ item.title }}</strong>
                  <small class="os-meta os-mono">{{ item.meta }}</small>
                </span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </div>

      <fieldset class="os-group my-space__guide">
        <legend>공간 안내</legend>
        <p v-if="activeFolder" class="my-space__hint">
          <strong>{{ activeFolder.label }}</strong> — {{ activeFolder.hint }}
        </p>
        <p v-else class="my-space__hint">
          폴더를 열어 저장된 여행 일정({{ tripCount }}개), 여행 일기, 수집한 랜드마크를 바로 관리할 수 있어요.
        </p>
      </fieldset>
    </div>

    <footer class="os-statusbar">
      <span>폴더 {{ folders.length }}개</span>
      <span>저장된 여행 일정 <strong class="os-mono">{{ tripCount }}</strong>개</span>
      <span class="os-meta">더블클릭 없이 한 번 클릭으로 열립니다</span>
    </footer>

    <CuteTrashBin
      context-label="일정"
      :dragging="Boolean(draggingTrip)"
      :dragging-label="draggingTrip?.title || ''"
      :deleted-label="deletedLabel"
      @drop-item="handleTrashDrop"
    />
  </section>
</template>

<style scoped>
.my-space__path {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 8px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  color: var(--os-ink-2);
  font-size: var(--os-text-xs);
}

.my-space__view-toggle {
  display: inline-flex;
  gap: 4px;
}

.my-space__body {
  display: flex;
  flex-direction: column;
  gap: var(--os-s4);
  flex: 1;
}

.my-space__canvas {
  flex: 1;
  min-height: 220px;
  padding: var(--os-s5);
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.my-space__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--os-s4);
  list-style: none;
  max-width: 620px;
  width: 100%;
  margin: 0 auto;
}

.my-space__cell {
  display: flex;
  justify-content: center;
}

.desktop-folder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  padding: 18px 12px 14px;
  border: 1px solid transparent;
  border-radius: var(--os-radius);
  color: var(--os-ink);
  text-decoration: none;
  text-align: center;
  transition: background var(--os-fast), border-color var(--os-fast), transform var(--os-fast);
}

.desktop-folder:hover,
.desktop-folder:focus-visible {
  background: var(--os-sky-100);
  border-color: var(--os-sky-300);
  text-decoration: none;
  transform: translateY(-2px);
}

.my-space__icon-stack {
  position: relative;
  display: inline-grid;
  place-items: center;
  width: 64px;
  height: 64px;
}

.my-space__icon-badge {
  position: absolute;
  right: -2px;
  bottom: 0;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 1px solid var(--os-line-strong);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
  box-shadow: var(--os-shadow-sm);
}

.my-space__label {
  font-size: var(--os-text-md);
  font-weight: 700;
  color: var(--os-ink);
  word-break: keep-all;
}

.desktop-folder:hover .my-space__label {
  color: var(--os-blue-700);
}

.my-space__table {
  align-self: stretch;
}

.my-space__row-link {
  flex-direction: row;
  justify-content: flex-start;
  width: auto;
  padding: 2px 6px;
  gap: 8px;
  font-weight: 600;
}

.my-space__row-link:hover {
  transform: none;
}

.my-space__hint {
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
}

.my-space__trips {
  margin-top: var(--os-s4);
  padding-top: var(--os-s3);
  border-top: 1px dashed var(--os-line);
  display: grid;
  gap: 8px;
}

.my-space__trips-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px;
}

.my-space__trip-list {
  list-style: none;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: 8px;
}

.my-space__trip-item {
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-white);
  cursor: grab;
  transition: transform var(--os-fast), border-color var(--os-fast), box-shadow var(--os-fast), opacity var(--os-fast);
}

.my-space__trip-item:hover {
  border-color: var(--os-blue-400);
  box-shadow: var(--os-shadow-sm);
  transform: translateY(-1px);
}

.my-space__trip-item:active {
  cursor: grabbing;
}

.my-space__trip-item.is-dragging {
  opacity: 0.45;
  transform: scale(0.97);
}

.my-space__trip-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  color: var(--os-ink);
  text-decoration: none;
}

.my-space__trip-copy {
  display: grid;
  min-width: 0;
}

.my-space__trip-copy strong {
  font-size: var(--os-text-xs);
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.my-space__trip-copy small {
  font-size: 10.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 560px) {
  .my-space__grid {
    grid-template-columns: 1fr;
    max-width: 240px;
  }
}
</style>
