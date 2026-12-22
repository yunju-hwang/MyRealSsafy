const FACT_LABELS = [
  '이용시간',
  '운영시간',
  '관람시간',
  '개방시간',
  '행사시간',
  '공연시간',
  '휴무일',
  '쉬는날',
  '휴관일',
  '입장료',
  '이용요금',
  '관람료',
  '체험요금',
  '주차',
  '주차시설',
  '주차요금',
  '문의',
  '문의 및 안내',
  '연락처',
  '규모',
  '소요시간',
  '체험안내',
  '주요시설',
  '편의시설',
  '반려동물',
  '유모차',
  '신용카드',
  '홈페이지',
]

function decodeHtml(raw) {
  return String(raw || '')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|div|li|tr|h[1-6])>/gi, '\n')
    .replace(/<li[^>]*>/gi, '• ')
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/\r\n?/g, '\n')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n[ \t]+/g, '\n')
    .replace(/[ \t]{2,}/g, ' ')
    .trim()
}

const TIME_SEGMENT_LEADERS = [
  '운영\\s*시간',
  '이용\\s*시간',
  '관람\\s*시간',
  '개방\\s*시간',
  '개장\\s*시간',
  '폐장\\s*시간',
  '행사\\s*시간',
  '공연\\s*시간',
  '체험\\s*시간',
  '점심\\s*시간',
  '브레이크\\s*타임',
  '입장\\s*마감',
  '매표\\s*마감',
  '라스트\\s*오더',
  '정기\\s*휴무',
  '휴무일?',
  '휴관일?',
  '평일',
  '주말',
  '공휴일',
  '월~금',
  '월~일',
  '화~금',
  '화~일',
  '토[·,\\/~]일',
  '월요일',
  '화요일',
  '수요일',
  '목요일',
  '금요일',
  '토요일',
  '일요일',
  '하절기',
  '동절기',
  '춘추절기',
  '성수기',
  '비수기',
  '주간',
  '야간',
  '\\d+부',
  '\\d+회차?',
  '\\d+일차',
  '\\d{1,2}월\\s*[~\\-–]\\s*\\d{1,2}월',
]

const TIME_LEADER_RE = new RegExp(
  `(?<=[^\\n\\(\\[])(?:\\s*[/|;,]\\s*|\\s+)(?=(?:${TIME_SEGMENT_LEADERS.join('|')})(?:\\s*[:：\\-–~(\\[]|\\s+\\d|\\s+(?:오전|오후|매주|매월|연중|무휴|휴무|휴관|운영|관람|개방|평일|주말|공휴일|하절기|동절기|월요일|화요일|수요일|목요일|금요일|토요일|일요일)))`,
  'g',
)

const CONSECUTIVE_CLOCK_RE = /(?<=\d{1,2}\s*[:시]\s*\d{0,2}분?)\s*(?:[/|;,]\s*|\s+)(?=(?:오전|오후)?\s*\d{1,2}\s*[:시]\s*\d{0,2}분?\s*[~\-–])/g

const SLASH_BETWEEN_TIMES_RE = /(?<=\d{1,2}:\d{2})\s*[/|]\s*(?=[^\s])/g

export function formatTimeLineBreaks(raw = '') {
  const source = String(raw || '').trim()
  if (!source) return ''
  return source
    .replace(TIME_LEADER_RE, '\n')
    .replace(CONSECUTIVE_CLOCK_RE, '\n')
    .replace(SLASH_BETWEEN_TIMES_RE, '\n')
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n[ \t]+/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

function splitIntoSentences(text) {
  const cleaned = text.replace(/[ \t]+/g, ' ').trim()
  if (!cleaned) return []
  const parts = cleaned.split(/(?<=[.!?]|다\.|요\.)\s+/)
  return parts.map(s => s.trim()).filter(Boolean)
}

function groupSentences(sentences, maxChars = 150) {
  const paragraphs = []
  let buf = ''
  for (const sentence of sentences) {
    if (!buf) {
      buf = sentence
    } else if (buf.length + 1 + sentence.length <= maxChars) {
      buf = `${buf} ${sentence}`
    } else {
      paragraphs.push(buf)
      buf = sentence
    }
  }
  if (buf) paragraphs.push(buf)
  return paragraphs
}

/**
 * TourAPI 등에서 내려오는 뭉개진 상세 텍스트를
 * 핵심 한 줄 요약, 주요 이용 정보 카드(facts), 하이라이트 불릿, 시간 기준 줄바꿈이 적용된 문단으로 정리합니다.
 */
export function parseAttractionDescription(rawText = '') {
  const clean = decodeHtml(rawText)
  if (!clean) {
    return {
      lead: '',
      facts: [],
      highlights: [],
      paragraphs: [],
      isLong: false,
    }
  }

  const lines = clean
    .split('\n')
    .map(line => line.trim())
    .filter(Boolean)

  const facts = []
  const highlights = []
  const narrativeLines = []
  const seenFactKeys = new Set()

  const factPattern = new RegExp(`^[•\\-*○▶※\\s]*(${FACT_LABELS.join('|')})\\s*[:：\\-]\\s*(.+)$`)

  for (const line of lines) {
    const factMatch = line.match(factPattern)
    if (factMatch) {
      const label = factMatch[1].trim()
      const value = formatTimeLineBreaks(factMatch[2].trim())
      if (value && !seenFactKeys.has(label)) {
        seenFactKeys.add(label)
        facts.push({ label, value })
      }
      continue
    }

    const bulletMatch = line.match(/^(?:[•●▪▸▶○※]|\*|-)\s+(.+)$/)
    if (bulletMatch && bulletMatch[1].length <= 140) {
      highlights.push(formatTimeLineBreaks(bulletMatch[1].trim()))
      continue
    }

    narrativeLines.push(line)
  }

  // 긴 문단이 한 줄로 뭉쳐 있으면 2문장 단위로 읽기 좋게 분리하고, 시간/운영 일정 구간별로 줄바꿈 적용
  const rawParagraphs = []
  for (const block of narrativeLines) {
    const timeFormatted = formatTimeLineBreaks(block)
    if (timeFormatted.includes('\n')) {
      rawParagraphs.push(timeFormatted)
    } else if (timeFormatted.length > 170) {
      rawParagraphs.push(...groupSentences(splitIntoSentences(timeFormatted), 165).map(formatTimeLineBreaks))
    } else {
      rawParagraphs.push(timeFormatted)
    }
  }

  let lead = ''
  let paragraphs = rawParagraphs

  if (rawParagraphs.length > 0) {
    const firstBlock = rawParagraphs[0]
    if (firstBlock.includes('\n')) {
      const firstLines = firstBlock.split('\n')
      lead = firstLines[0]
      const restFirst = firstLines.slice(1).join('\n').trim()
      paragraphs = restFirst ? [restFirst, ...rawParagraphs.slice(1)] : rawParagraphs.slice(1)
    } else {
      const firstSentences = splitIntoSentences(firstBlock)
      if (firstSentences.length > 1 && firstSentences[0].length <= 135) {
        lead = firstSentences[0]
        const restOfFirst = firstSentences.slice(1).join(' ').trim()
        paragraphs = restOfFirst ? [formatTimeLineBreaks(restOfFirst), ...rawParagraphs.slice(1)] : rawParagraphs.slice(1)
      } else if (firstBlock.length <= 145) {
        lead = firstBlock
        paragraphs = rawParagraphs.slice(1)
      } else {
        lead = firstBlock.slice(0, 120).trim() + '…'
        paragraphs = rawParagraphs
      }
    }
  }

  const totalChars = clean.length
  return {
    lead: formatTimeLineBreaks(lead),
    facts: facts.slice(0, 8),
    highlights: highlights.slice(0, 8),
    paragraphs,
    isLong: paragraphs.length > 3 || totalChars > 360,
  }
}
