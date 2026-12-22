<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import { useAuth } from './stores/auth'

const props = defineProps({
  open: { type: Boolean, default: false },
  attractionId: { type: [String, Number], default: '' },
  fallbackPlace: { type: Object, default: null },
  typeNames: { type: Object, default: null },
  showMapAction: { type: Boolean, default: false },
})

const emit = defineEmits(['close', 'bookmark-changed', 'show-on-map'])

const route = useRoute()
const router = useRouter()
const auth = useAuth()

const detail = ref(null)
const loading = ref(false)
const error = ref('')
const activePhotoIndex = ref(0)
const rewardPreview = ref(null)
const festivalMatch = ref(null)
const bookmarkBusy = ref(false)
const bookmarkError = ref('')

const normalizedId = computed(() => {
  const value = String(props.attractionId || '').trim()
  return /^[1-9]\d*$/.test(value) ? value : ''
})

const ymd = date => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(date)

function extractScheduleInfo(text = '') {
  const source = String(text || '')
  if (!source) return { dateRange: '', timeRange: '' }

  const dateMatch = source.match(
    /(\d{4}[.\-/년]\s*\d{1,2}[.\-/월]\s*\d{1,2}일?\s*[~\-–]\s*(?:\d{4}[.\-/년]\s*)?\d{1,2}[.\-/월]\s*\d{1,2}일?)/,
  )
  const timeMatch = source.match(
    /(?:(?:운영|이용|관람|공연|행사|개방)\s*시간\s*[:：]?\s*)?((?:오전|오후)?\s*\d{1,2}\s*[:시]\s*\d{0,2}분?\s*[~\-–]\s*(?:오전|오후)?\s*\d{1,2}\s*[:시]\s*\d{0,2}분?)/,
  )

  return {
    dateRange: dateMatch ? dateMatch[1].replace(/\s+/g, ' ').trim() : '',
    timeRange: timeMatch ? timeMatch[1].replace(/\s+/g, ' ').trim() : '',
  }
}

const isFestivalType = computed(() => {
  const typeLabel = detail.value?.typeName || props.typeNames?.get?.(detail.value?.typeId) || props.fallbackPlace?.type || ''
  return /축제|행사|공연/.test(typeLabel) || detail.value?.typeId === 15
})

const parsedSchedule = computed(() => extractScheduleInfo(detail.value?.description || props.fallbackPlace?.description || ''))

const eventDateDisplay = computed(() => {
  if (detail.value?.eventStartDate && detail.value?.eventEndDate) {
    return `${detail.value.eventStartDate} ~ ${detail.value.eventEndDate}`
  }
  if (detail.value?.startDate && detail.value?.endDate) {
    return `${detail.value.startDate} ~ ${detail.value.endDate}`
  }
  if (festivalMatch.value?.startDate && festivalMatch.value?.endDate) {
    return `${festivalMatch.value.startDate} ~ ${festivalMatch.value.endDate}`
  }
  if (parsedSchedule.value.dateRange) return parsedSchedule.value.dateRange
  return isFestivalType.value ? '상세 일정 홈페이지·현장 안내 참고' : ''
})

const eventTimeDisplay = computed(() => {
  if (detail.value?.operatingHours) return detail.value.operatingHours
  if (detail.value?.useTime) return detail.value.useTime
  if (detail.value?.playTime) return detail.value.playTime
  if (parsedSchedule.value.timeRange) return parsedSchedule.value.timeRange
  return isFestivalType.value ? '프로그램별 상이 (공식 안내 참고)' : ''
})

const displayPlace = computed(() => {
  if (detail.value) return detail.value
  if (!normalizedId.value && props.fallbackPlace) {
    return {
      name: props.fallbackPlace.name,
      typeName: props.fallbackPlace.type || props.fallbackPlace.kind || '관광지',
      regionName: props.fallbackPlace.region || '',
      address: props.fallbackPlace.address || '',
      detailAddress: '',
      telephone: props.fallbackPlace.telephone || '',
      homepageUrl: props.fallbackPlace.homepageUrl || '',
      description: props.fallbackPlace.description || '',
      environmentType: props.fallbackPlace.environmentType || '',
      imageUrls: props.fallbackPlace.thumbnailUrl ? [props.fallbackPlace.thumbnailUrl] : [],
      bookmarked: false,
      localOnly: true,
    }
  }
  return null
})

const detailImages = computed(() => {
  const urls = Array.isArray(displayPlace.value?.imageUrls) ? displayPlace.value.imageUrls.filter(Boolean) : []
  if (urls.length) return urls
  return props.fallbackPlace?.thumbnailUrl ? [props.fallbackPlace.thumbnailUrl] : []
})

const safeHomepageUrl = computed(() => {
  const raw = displayPlace.value?.homepageUrl
  if (!raw) return ''
  const hrefMatch = raw.match(/href\s*=\s*["']([^"']+)["']/i)
  const candidate = (hrefMatch ? hrefMatch[1] : raw).trim()
  try {
    const parsed = new URL(candidate)
    return ['http:', 'https:'].includes(parsed.protocol) ? parsed.href : ''
  } catch {
    return ''
  }
})

const environmentLabel = computed(() => {
  const env = displayPlace.value?.environmentType
  if (env === 'INDOOR') return '실내'
  if (env === 'OUTDOOR') return '실외'
  if (env === 'BOTH') return '실내·실외'
  return ''
})

watch(
  [() => props.open, normalizedId, () => auth.member?.memberId],
  async ([isOpen, id, memberId], _, onCleanup) => {
    let active = true
    onCleanup(() => { active = false })
    detail.value = null
    error.value = ''
    rewardPreview.value = null
    festivalMatch.value = null
    bookmarkError.value = ''
    activePhotoIndex.value = 0

    if (!isOpen || !id) {
      loading.value = false
      return
    }

    loading.value = true
    try {
      const data = await (memberId == null ? api('/attractions/' + id) : auth.request('/attractions/' + id))
      if (!active) return
      detail.value = data

      if (memberId != null && import.meta.env.MODE !== 'test') {
        auth.request(`/attractions/${id}/reward`)
          .then(r => { if (active) rewardPreview.value = r })
          .catch(() => {})
      }

      const typeLabel = data?.typeName || props.typeNames?.get?.(data?.typeId) || ''
      if (import.meta.env.MODE !== 'test' && (/축제|행사|공연/.test(typeLabel) || data?.typeId === 15)) {
        const params = new URLSearchParams({
          startDate: ymd(new Date()),
          endDate: ymd(new Date(Date.now() + 89 * 86400000)),
          page: '0',
          size: '30',
        })
        if (data?.regionId) params.set('regionId', String(data.regionId))
        api('/festivals?' + params)
          .then(res => {
            if (!active || !Array.isArray(res?.content)) return
            const cleanTitle = String(data.name || '').replace(/\s+/g, '')
            const hit = res.content.find(item => {
              const t = String(item.title || '').replace(/\s+/g, '')
              return t && cleanTitle && (t.includes(cleanTitle) || cleanTitle.includes(t))
            })
            if (hit) festivalMatch.value = hit
          })
          .catch(() => {})
      }
    } catch (failure) {
      if (active) error.value = failure.message || '관광지 상세 정보를 불러오지 못했어요.'
    } finally {
      if (active) loading.value = false
    }
  },
  { immediate: true },
)

async function toggleBookmark() {
  if (!auth.member) return router.push({ path: '/login', query: { next: route.fullPath } })
  const current = detail.value
  if (!current || bookmarkBusy.value) return
  bookmarkBusy.value = true
  bookmarkError.value = ''
  try {
    await auth.request(`/attractions/${current.attractionId}/bookmark`, {
      method: current.bookmarked ? 'DELETE' : 'POST',
    })
    if (detail.value === current) {
      detail.value = { ...current, bookmarked: !current.bookmarked }
      emit('bookmark-changed', { attractionId: current.attractionId, bookmarked: !current.bookmarked })
    }
  } catch (failure) {
    if (detail.value === current) bookmarkError.value = failure.message
  } finally {
    bookmarkBusy.value = false
  }
}

function onKeydown(event) {
  if (event.key === 'Escape' && props.open) emit('close')
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div
    v-if="open && (normalizedId || fallbackPlace)"
    class="adm-backdrop"
    role="presentation"
    @click.self="emit('close')"
  >
    <section
      class="os-subwindow adm-modal"
      role="dialog"
      aria-modal="true"
      aria-labelledby="attraction-modal-title"
    >
      <header class="os-subwindow__bar adm-bar">
        <div class="adm-bar-title">
          <OsIcon name="explorer" :size="14" />
          <span id="attraction-modal-title">{{ displayPlace?.name || fallbackPlace?.name || '관광지 상세 정보' }}</span>
        </div>
        <button
          type="button"
          class="os-btn os-btn--ghost os-btn--sm adm-close"
          aria-label="상세 팝업 닫기"
          @click="emit('close')"
        >
          <OsIcon name="close" :size="13" />
        </button>
      </header>

      <div class="os-subwindow__body adm-body">
        <div v-if="loading" class="os-empty adm-state" role="status">
          <OsIcon name="explorer" :size="36" />
          <p>관광지 상세 정보를 불러오는 중이에요...</p>
        </div>

        <div v-else-if="error" class="os-alert" role="alert">
          <span>{{ error }}</span>
          <button type="button" class="os-btn os-btn--sm" @click="emit('close')">닫기</button>
        </div>

        <template v-else-if="displayPlace">
          <div class="adm-top">
            <div class="adm-media os-well">
              <img
                v-if="detailImages.length"
                :src="detailImages[activePhotoIndex] || detailImages[0]"
                :alt="displayPlace.name"
              >
              <div v-else class="adm-preview-empty" aria-hidden="true">
                <OsIcon name="explorer" :size="44" />
              </div>
              <div v-if="detailImages.length > 1" class="adm-thumbs">
                <button
                  v-for="(url, idx) in detailImages"
                  :key="url + idx"
                  type="button"
                  class="adm-thumb"
                  :class="{ 'is-active': idx === activePhotoIndex }"
                  :aria-label="`사진 ${idx + 1}`"
                  @click="activePhotoIndex = idx"
                >
                  <img :src="url" alt="" loading="lazy">
                </button>
              </div>
            </div>

            <div class="adm-summary">
              <div class="adm-badges">
                <span class="os-badge os-badge--blue">{{ displayPlace.typeName || typeNames?.get?.(displayPlace.typeId) || '관광지' }}</span>
                <span v-if="displayPlace.regionName" class="os-badge">{{ displayPlace.regionName }}</span>
                <span v-if="environmentLabel" class="os-badge os-badge--green">{{ environmentLabel }}</span>
              </div>
              <h2 class="adm-name">{{ displayPlace.name }}</h2>

              <fieldset class="os-group adm-group">
                <legend>상세 정보</legend>
                <dl class="adm-dl">
                  <div>
                    <dt>주소</dt>
                    <dd>{{ [displayPlace.address, displayPlace.detailAddress].filter(Boolean).join(' ') || '정보 없음' }}</dd>
                  </div>
                  <div v-if="displayPlace.telephone">
                    <dt>연락처</dt>
                    <dd class="os-mono">{{ displayPlace.telephone }}</dd>
                  </div>
                  <div v-if="eventDateDisplay">
                    <dt>행사 기간</dt>
                    <dd class="os-mono">{{ eventDateDisplay }}</dd>
                  </div>
                  <div v-if="eventTimeDisplay">
                    <dt>운영 시간</dt>
                    <dd>{{ eventTimeDisplay }}</dd>
                  </div>
                  <div v-if="safeHomepageUrl">
                    <dt>홈페이지</dt>
                    <dd>
                      <a :href="safeHomepageUrl" target="_blank" rel="noopener noreferrer">{{ safeHomepageUrl }}</a>
                    </dd>
                  </div>
                  <div v-if="rewardPreview?.reward">
                    <dt>방문 보상</dt>
                    <dd>
                      <span class="os-badge" :class="rewardPreview.rewardAvailable ? 'os-badge--lime' : 'os-badge--green'">
                        {{ rewardPreview.reward.name }}{{ rewardPreview.rewardAvailable ? ' (첫 방문 지급)' : ' (획득 완료)' }}
                      </span>
                    </dd>
                  </div>
                </dl>
              </fieldset>
            </div>
          </div>

          <div v-if="displayPlace.description" class="adm-desc os-well">
            <span class="os-kicker">DESCRIPTION</span>
            <p>{{ displayPlace.description }}</p>
          </div>

          <p v-if="bookmarkError" class="os-alert" role="alert">{{ bookmarkError }}</p>

          <footer class="adm-actions">
            <button
              v-if="detail"
              type="button"
              class="os-btn"
              :class="{ 'os-btn--lime': detail.bookmarked }"
              :disabled="bookmarkBusy"
              :aria-pressed="Boolean(detail.bookmarked)"
              @click="toggleBookmark"
            >
              <OsIcon name="heart" :size="14" />
              <span>{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</span>
            </button>
            <button
              v-if="showMapAction"
              type="button"
              class="os-btn"
              @click="emit('show-on-map')"
            >
              <OsIcon name="map" :size="14" />
              <span>지도에서 보기</span>
            </button>
            <button type="button" class="os-btn os-btn--ghost adm-done" @click="emit('close')">
              닫기
            </button>
          </footer>
        </template>
      </div>
    </section>
  </div>
</template>

<style scoped>
.adm-backdrop {
  position: fixed;
  inset: 0;
  z-index: 760;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(17, 34, 71, 0.44);
  backdrop-filter: blur(4px);
}

.adm-modal {
  width: min(740px, 100%);
  max-height: min(86vh, 720px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: var(--os-shadow-pop);
}

.adm-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex: none;
}

.adm-bar-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.adm-close {
  color: var(--os-white);
  padding: 0 5px;
  min-height: 22px;
}

.adm-body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.adm-state {
  min-height: 180px;
}

.adm-top {
  display: grid;
  grid-template-columns: minmax(220px, 0.95fr) minmax(0, 1.15fr);
  gap: 14px;
  align-items: start;
}

.adm-media {
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: var(--os-sky-50);
}

.adm-media > img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.adm-preview-empty {
  width: 100%;
  aspect-ratio: 4 / 3;
  display: grid;
  place-items: center;
  color: var(--os-ink-3);
}

.adm-thumbs {
  display: flex;
  gap: 4px;
  padding: 6px;
  overflow-x: auto;
  background: var(--os-white);
  border-top: 1px solid var(--os-line-soft);
}

.adm-thumb {
  width: 48px;
  height: 36px;
  padding: 0;
  border: 1.5px solid var(--os-line);
  border-radius: var(--os-radius-xs);
  overflow: hidden;
  background: var(--os-sky-50);
  flex: none;
}

.adm-thumb.is-active {
  border-color: var(--os-blue-500);
  box-shadow: 0 0 0 1px var(--os-blue-500);
}

.adm-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.adm-summary {
  display: grid;
  gap: 10px;
  min-width: 0;
}

.adm-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.adm-name {
  font-size: var(--os-text-xl);
  color: var(--os-ink);
  line-height: 1.3;
}

.adm-group {
  padding: 10px 12px;
}

.adm-dl {
  margin: 0;
  display: grid;
  gap: 7px;
  font-size: var(--os-text-xs);
}

.adm-dl > div {
  display: grid;
  grid-template-columns: 62px minmax(0, 1fr);
  gap: 8px;
  align-items: baseline;
}

.adm-dl dt {
  color: var(--os-ink-3);
  font-weight: 600;
}

.adm-dl dd {
  margin: 0;
  color: var(--os-ink);
  word-break: break-word;
}

.adm-desc {
  padding: 12px;
  display: grid;
  gap: 6px;
}

.adm-desc p {
  font-size: var(--os-text-sm);
  line-height: 1.65;
  color: var(--os-ink-2);
  white-space: pre-line;
}

.adm-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding-top: 4px;
  border-top: 1px solid var(--os-line-soft);
}

.adm-done {
  margin-left: auto;
}

@media (max-width: 680px) {
  .adm-backdrop {
    padding: 10px;
  }
  .adm-top {
    grid-template-columns: 1fr;
  }
}
</style>
