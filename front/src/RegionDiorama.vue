<script setup>
import { useId } from 'vue'

defineProps({ region: { type: String, required: true } })
const id = useId()
const paint = name => 'url(#' + id + '-' + name + ')'
</script>

<template>
  <svg class="region-diorama" viewBox="0 0 180 98" aria-hidden="true">
    <defs>
      <linearGradient :id="id + '-sea'" x2="0" y2="1"><stop stop-color="#87e5f5"/><stop offset=".5" stop-color="#378dc2"/><stop offset="1" stop-color="#223d79"/></linearGradient>
      <linearGradient :id="id + '-land'" x2=".8" y2="1"><stop stop-color="#c9e88b"/><stop offset=".55" stop-color="#558b65"/><stop offset="1" stop-color="#25464c"/></linearGradient>
      <linearGradient :id="id + '-gold'" x2="1" y2="1"><stop stop-color="#fff1b7"/><stop offset="1" stop-color="#bd7b61"/></linearGradient>
    </defs>
    <ellipse cx="90" cy="82" rx="76" ry="13" fill="#01040c" opacity=".45"/>
    <path :fill="paint('sea')" d="M15 66Q15 53 90 53t75 13v12q0 13-75 13T15 78Z"/>
    <ellipse cx="90" cy="66" rx="75" ry="14" fill="#65c8db"/>
    <g v-if="region === '제주'">
      <path :fill="paint('land')" d="M24 65Q40 58 57 54L76 28Q81 23 96 24L110 27 134 54 151 64Q121 78 24 65Z"/>
      <path d="m75 29 10-6 15 2 10 4-11 4-9-3-9 5Z" fill="#edf5e1"/>
      <path d="M122 64q-5-13 1-25" fill="none" stroke="#d49c69" stroke-width="4"/>
      <path d="M123 40q-16 2-18 7 1-13 16-11-11-9-6-13 6 2 10 12 8-11 16-6-8 2-13 9 11-3 17 4-12-3-22-2Z" fill="#9de282"/>
    </g>
    <g v-else-if="region === '서울'">
      <path :fill="paint('land')" d="M24 67q17-19 45-15 18-17 38-15 9 12 47 29-27 14-130 1Z"/>
      <path d="M44 60V37h21v23m-19-22 6-5h20v24l-7 5m59-5V34h19v26m-17-25 6-6h17v28l-6 4" fill="#6385ad" stroke="#abcfdf"/>
      <path d="M89 57 92 28h8l4 29" fill="#fff5dd" stroke="#8b7184"/>
      <rect x="85" y="21" width="21" height="10" rx="4" :fill="paint('gold')"/>
      <path d="M96 21V8" stroke="#ffd497" stroke-width="3" stroke-linecap="round"/>
    </g>
    <g v-else>
      <path d="M26 64q9 8 21 2m84-1q10 8 21 1M46 76q19 5 28-1m34 4q15 3 27-3" fill="none" stroke="#ddfcff" stroke-width="2" opacity=".7"/>
      <path d="M35 57 150 42l4 7L39 64Z" fill="#5175aa" stroke="#bddeed"/>
      <path d="M56 63V27h9v35m56-9V19h9v32" fill="#edf8ef" stroke="#7098af"/>
      <path d="M39 56q13-4 22-29 28 45 65-8 9 25 26 26M74 44v8m12-1v4m14-8v5m12-15v13" fill="none" stroke="#ffe6a4" stroke-width="2"/>
    </g>
  </svg>
</template>
