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

function splitIntoSentences(text) {
  const cleaned = text.replace(/\s+/g, ' ').trim()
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
 * 핵심 한 줄 요약, 주요 이용 정보 카드(facts), 하이라이트 불릿, 읽기 편한 문단으로 정리합니다.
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
      const value = factMatch[2].trim()
      if (value && !seenFactKeys.has(label)) {
        seenFactKeys.add(label)
        facts.push({ label, value })
      }
      continue
    }

    const bulletMatch = line.match(/^(?:[•●▪▸▶○※]|\*|-)\s+(.+)$/)
    if (bulletMatch && bulletMatch[1].length <= 140) {
      highlights.push(bulletMatch[1].trim())
      continue
    }

    narrativeLines.push(line)
  }

  // 긴 문단이 한 줄로 뭉쳐 있으면 2문장 단위로 읽기 좋게 분리
  const rawParagraphs = []
  for (const block of narrativeLines) {
    if (block.length > 170) {
      rawParagraphs.push(...groupSentences(splitIntoSentences(block), 165))
    } else {
      rawParagraphs.push(block)
    }
  }

  let lead = ''
  let paragraphs = rawParagraphs

  if (rawParagraphs.length > 0) {
    const firstSentences = splitIntoSentences(rawParagraphs[0])
    if (firstSentences.length > 1 && firstSentences[0].length <= 135) {
      lead = firstSentences[0]
      const restOfFirst = firstSentences.slice(1).join(' ').trim()
      paragraphs = restOfFirst ? [restOfFirst, ...rawParagraphs.slice(1)] : rawParagraphs.slice(1)
    } else if (rawParagraphs[0].length <= 145) {
      lead = rawParagraphs[0]
      paragraphs = rawParagraphs.slice(1)
    } else {
      lead = rawParagraphs[0].slice(0, 120).trim() + '…'
      paragraphs = rawParagraphs
    }
  }

  const totalChars = clean.length
  return {
    lead,
    facts: facts.slice(0, 8),
    highlights: highlights.slice(0, 8),
    paragraphs,
    isLong: paragraphs.length > 3 || totalChars > 360,
  }
}
