export const COMMENT_DOT_EMOJIS = [
  { id: 'happy', label: '기쁨', bg: '#fff8d6', border: '#f59e0b', ink: '#92400e' },
  { id: 'love', label: '감동', bg: '#ffe4ef', border: '#ec4899', ink: '#9d174d' },
  { id: 'wow', label: '놀람', bg: '#e0f4ff', border: '#0ea5e9', ink: '#075985' },
  { id: 'think', label: '궁금', bg: '#f1e8ff', border: '#8b5cf6', ink: '#5b21b6' },
  { id: 'cool', label: '최고', bg: '#f1ffc4', border: '#65a30d', ink: '#365314' },
]

const VALID_IDS = new Set(COMMENT_DOT_EMOJIS.map(item => item.id))
const EMOJI_MAP = Object.fromEntries(COMMENT_DOT_EMOJIS.map(item => [item.id, item]))
const PREFIX_RE = /^\[dot:(happy|love|wow|think|cool)\]\s*/i

export function getCommentDotEmoji(id) {
  return EMOJI_MAP[id] || null
}

export function parseCommentDotEmoji(rawContent) {
  const raw = String(rawContent ?? '')
  const match = raw.match(PREFIX_RE)
  if (!match) return { emojiId: '', text: raw }
  const emojiId = match[1].toLowerCase()
  return {
    emojiId: VALID_IDS.has(emojiId) ? emojiId : '',
    text: raw.slice(match[0].length),
  }
}

export function encodeCommentDotEmoji(text, emojiId) {
  const clean = String(text ?? '').replace(PREFIX_RE, '').trim()
  if (!clean) return ''
  if (!emojiId || !VALID_IDS.has(emojiId)) return clean.slice(0, 2000)
  const prefix = `[dot:${emojiId}] `
  return prefix + clean.slice(0, 2000 - prefix.length)
}
