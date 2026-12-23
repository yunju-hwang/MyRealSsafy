<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from './api'
import OsIcon from './os/OsIcon.vue'
import { useAuth } from './stores/auth'
import { formatTimeLineBreaks, parseAttractionDescription } from './utils/formatAttractionText'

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
const showFullStory = ref(false)

const formattedDesc = computed(() =>
  parseAttractionDescription(displayPlace.value?.description || ''),
)

const visibleParagraphs = computed(() => {
  const list = formattedDesc.value.paragraphs
  if (showFullStory.value || list.length <= 3) return list
  return list.slice(0, 3)
})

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
  if (props.fallbackPlace?.startDate && props.fallbackPlace?.endDate) {
    return `${props.fallbackPlace.startDate} ~ ${props.fallbackPlace.endDate}`
  }
  if (festivalMatch.value?.startDate && festivalMatch.value?.endDate) {
    return `${festivalMatch.value.startDate} ~ ${festivalMatch.value.endDate}`
  }
  if (parsedSchedule.value.dateRange) return parsedSchedule.value.dateRange
  return isFestivalType.value ? '상세 일정 홈페이지·현장 안내 참고' : ''
})

const eventTimeDisplay = computed(() => {
  if (detail.value?.operatingHours) return formatTimeLineBreaks(detail.value.operatingHours)
  if (detail.value?.useTime) return formatTimeLineBreaks(detail.value.useTime)
  if (detail.value?.playTime) return formatTimeLineBreaks(detail.value.playTime)
  if (parsedSchedule.value.timeRange) return formatTimeLineBreaks(parsedSchedule.value.timeRange)
  return isFestivalType.value ? '프로그램별 상이 (공식 안내 참고)' : ''
})

const displayPlace = computed(() => {
  if (detail.value) return detail.value
  if (!normalizedId.value && props.fallbackPlace) {
    return {
      id: props.fallbackPlace.id,
      attractionId: props.fallbackPlace.attractionId ?? null,
      name: props.fallbackPlace.name,
      typeId: props.fallbackPlace.typeId,
      typeName: props.fallbackPlace.typeName || props.fallbackPlace.type || props.fallbackPlace.kind || '관광지',
      regionName: props.fallbackPlace.region || '',
      address: props.fallbackPlace.address || '',
      detailAddress: '',
      latitude: props.fallbackPlace.latitude,
      longitude: props.fallbackPlace.longitude,
      telephone: props.fallbackPlace.telephone || '',
      homepageUrl: props.fallbackPlace.homepageUrl || '',
      description: props.fallbackPlace.description || '',
      environmentType: props.fallbackPlace.environmentType || '',
      startDate: props.fallbackPlace.startDate || '',
      endDate: props.fallbackPlace.endDate || '',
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
    showFullStory.value = false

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
              <p v-if="formattedDesc.lead" class="adm-lead-inline">{{ formattedDesc.lead }}</p>
            </div>
          </div>

          <div class="adm-info-grid" aria-label="핵심 이용 정보">
            <div class="adm-info-card adm-info-card--wide">
              <span class="adm-info-label"><OsIcon name="pin" :size="12" /> 주소</span>
              <strong class="adm-info-val">{{ [displayPlace.address, displayPlace.detailAddress].filter(Boolean).join(' ') || '정보 없음' }}</strong>
            </div>
            <div
              v-if="displayPlace.telephone || eventDateDisplay || eventTimeDisplay"
              class="adm-info-subgrid"
            >
              <div v-if="displayPlace.telephone" class="adm-info-card">
                <span class="adm-info-label">연락처</span>
                <strong class="adm-info-val os-mono">{{ displayPlace.telephone }}</strong>
              </div>
              <div v-if="eventDateDisplay" class="adm-info-card">
                <span class="adm-info-label"><OsIcon name="calendar" :size="12" /> 행사 기간</span>
                <strong class="adm-info-val os-mono">{{ eventDateDisplay }}</strong>
              </div>
              <div v-if="eventTimeDisplay" class="adm-info-card">
                <span class="adm-info-label">운영 시간</span>
                <strong class="adm-info-val">{{ eventTimeDisplay }}</strong>
              </div>
            </div>
            <div v-if="safeHomepageUrl" class="adm-info-card adm-info-card--wide">
              <span class="adm-info-label">공식 홈페이지</span>
              <a class="adm-info-link" :href="safeHomepageUrl" target="_blank" rel="noopener noreferrer">
                {{ safeHomepageUrl }}
              </a>
            </div>
            <div v-if="rewardPreview?.reward" class="adm-info-card adm-info-card--wide">
              <span class="adm-info-label"><OsIcon name="star" :size="12" /> 방문 보상</span>
              <div>
                <span class="os-badge" :class="rewardPreview.rewardAvailable ? 'os-badge--lime' : 'os-badge--green'">
                  {{ rewardPreview.reward.name }}{{ rewardPreview.rewardAvailable ? ' (첫 방문 지급)' : ' (획득 완료)' }}
                </span>
              </div>
            </div>
          </div>

          <section
            v-if="formattedDesc.facts.length || formattedDesc.highlights.length || formattedDesc.paragraphs.length"
            class="adm-guide"
            aria-label="관광지 소개"
          >

            <div v-if="formattedDesc.facts.length" class="adm-facts-grid">
              <div v-for="fact in formattedDesc.facts" :key="fact.label" class="adm-fact-chip">
                <span class="adm-fact-chip__label">{{ fact.label }}</span>
                <span class="adm-fact-chip__val">{{ fact.value }}</span>
              </div>
            </div>

            <ul v-if="formattedDesc.highlights.length" class="adm-highlights">
              <li v-for="(point, idx) in formattedDesc.highlights" :key="idx" class="adm-highlight-item">
                <span class="adm-highlight-dot" aria-hidden="true" />
                <span>{{ point }}</span>
              </li>
            </ul>

            <div v-if="formattedDesc.paragraphs.length" class="adm-story os-well">
              <div class="adm-story__head">
                <span class="os-kicker">PLACE GUIDE</span>
                <span class="os-meta">{{ formattedDesc.paragraphs.length }}개 문단으로 정리됨</span>
              </div>
              <div class="adm-story__paras">
                <p v-for="(para, idx) in visibleParagraphs" :key="idx">{{ para }}</p>
              </div>
              <button
                v-if="formattedDesc.paragraphs.length > 3"
                type="button"
                class="os-btn os-btn--sm adm-story__toggle"
                @click="showFullStory = !showFullStory"
              >
                {{ showFullStory ? '소개 접기' : `나머지 ${formattedDesc.paragraphs.length - 3}개 문단 더 보기` }}
              </button>
            </div>
          </section>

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
              <OsIcon name="star" :size="14" />
              <span>{{ detail.bookmarked ? '찜 취소' : '관광지 찜하기' }}</span>
            </button>
            <button
              v-if="showMapAction"
              type="button"
              class="os-btn"
              @click="emit('show-on-map', displayPlace)"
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

.adm-lead-inline {
  margin: 0;
  padding: 10px 12px;
  border: 1px solid var(--os-sky-300);
  border-left: 3.5px solid var(--os-blue-500);
  border-radius: var(--os-radius);
  background: linear-gradient(180deg, #f3f9ff 0%, #eaf4ff 100%);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.65;
  color: var(--os-ink);
  word-break: keep-all;
  white-space: pre-line;
}

.adm-info-grid {
  width: 100%;
  box-sizing: border-box;
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 8px;
}

.adm-info-subgrid {
  width: 100%;
  box-sizing: border-box;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 8px;
}

.adm-info-card {
  width: 100%;
  display: grid;
  gap: 4px;
  padding: 10px 13px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  background: var(--os-sky-25);
  min-width: 0;
  box-sizing: border-box;
}

.adm-info-card--wide {
  grid-column: 1 / -1;
}

.adm-info-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  font-weight: 700;
  color: var(--os-blue-600);
}

.adm-info-val {
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.55;
  color: var(--os-ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
  white-space: pre-line;
}

.adm-info-link {
  font-size: 12px;
  line-height: 1.45;
  word-break: break-all;
}

.adm-guide {
  display: grid;
  gap: 12px;
}

.adm-spotlight {
  display: grid;
  gap: 6px;
  padding: 13px 15px;
  border: 1px solid var(--os-sky-300);
  border-left: 4px solid var(--os-blue-500);
  border-radius: var(--os-radius);
  background: linear-gradient(180deg, #f3f9ff 0%, #eaf4ff 100%);
}

.adm-spotlight__kicker {
  color: var(--os-blue-600);
}

.adm-spotlight__text {
  font-size: 14px;
  font-weight: 600;
  line-height: 1.68;
  color: var(--os-ink);
  word-break: keep-all;
}

.adm-facts-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: 8px;
}

.adm-fact-chip {
  display: grid;
  gap: 3px;
  padding: 9px 11px;
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius-sm);
  background: var(--os-white);
}

.adm-fact-chip__label {
  font-size: 11px;
  font-weight: 700;
  color: var(--os-blue-600);
}

.adm-fact-chip__val {
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--os-ink-2);
  word-break: keep-all;
  white-space: pre-line;
}

.adm-highlights {
  list-style: none;
  display: grid;
  gap: 7px;
  padding: 11px 13px;
  border: 1px solid var(--os-lime-border);
  border-radius: var(--os-radius);
  background: rgba(246, 255, 214, 0.45);
}

.adm-highlight-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--os-ink);
  word-break: keep-all;
  white-space: pre-line;
}

.adm-highlight-dot {
  width: 6px;
  height: 6px;
  margin-top: 8px;
  border-radius: 50%;
  background: var(--os-blue-500);
  flex: none;
}

.adm-story {
  width: 100%;
  box-sizing: border-box;
  padding: 14px 16px;
  display: grid;
  gap: 10px;
}

.adm-story__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 8px;
  border-bottom: 1px dashed var(--os-line);
}

.adm-story__paras {
  display: grid;
  gap: 11px;
}

.adm-story__paras p {
  font-size: 13.5px;
  line-height: 1.78;
  letter-spacing: -0.005em;
  color: var(--os-ink-2);
  word-break: keep-all;
  overflow-wrap: anywhere;
  white-space: pre-line;
}

.adm-story__toggle {
  justify-self: start;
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
    padding: 8px;
  }
  .adm-modal {
    max-height: 92dvh;
  }
  .adm-top {
    grid-template-columns: 1fr;
  }
  .adm-info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
