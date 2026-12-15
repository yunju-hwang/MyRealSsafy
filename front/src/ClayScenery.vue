<script setup>
import { useId } from 'vue'

defineProps({ kind: { type: String, required: true } })
const id = useId()
const paint = name => 'url(#' + id + '-' + name + ')'
</script>

<template>
  <g aria-hidden="true">
    <defs>
      <linearGradient :id="id + '-leaf'" x2="1" y2="1">
        <stop stop-color="#d6f4a4"/><stop offset=".54" stop-color="#84bf83"/><stop offset="1" stop-color="#427b73"/>
      </linearGradient>
      <linearGradient :id="id + '-peach'" x2=".85" y2="1">
        <stop stop-color="#ffe6bc"/><stop offset=".53" stop-color="#eba2a1"/><stop offset="1" stop-color="#9a6aa3"/>
      </linearGradient>
      <linearGradient :id="id + '-stone'" x2=".9" y2="1">
        <stop stop-color="#e1dcff"/><stop offset=".52" stop-color="#a89dcf"/><stop offset="1" stop-color="#594f8a"/>
      </linearGradient>
    </defs>
    <ellipse cy="1" rx="15" ry="4" fill="#112337" opacity=".34"/>
    <g v-if="kind === 'tree'">
      <path d="M-2 0h5l-1-15h-4z" fill="#aa766a"/>
      <path d="M-12-10q-3-4 5-12-3-2 4-10 3-4 6 0 7 8 4 10 9 8 5 12-6 6-24 0Z" :fill="paint('leaf')"/>
      <path d="M-3-29q-4 6-4 9m-3 8q4 2 8 2" fill="none" stroke="#f0ffc7" opacity=".6" stroke-width="1.4" stroke-linecap="round"/>
    </g>
    <g v-else-if="kind === 'mushroom'">
      <path d="M-4-12h9l1 9q-6 7-12 0Z" fill="#fef0db"/>
      <path d="M-14-12q1-13 14-13t14 13q-3 6-28 0Z" :fill="paint('peach')"/>
      <circle cx="-5" cy="-19" r="2.4" fill="#fff1d4"/><circle cx="5" cy="-17" r="1.5" fill="#fff1d4"/>
    </g>
    <g v-else-if="kind === 'crystal'">
      <path d="M-11-4-13-14-5-12 0-26 8-18 6-9 13-15 11-3 3 1Z" :fill="paint('stone')"/>
      <path d="M0-26 3-8 8-18M-13-14l7 10m17-9-5 10" fill="none" stroke="#f2e7ff" opacity=".72" stroke-linecap="round"/>
    </g>
    <g v-else>
      <path d="M0 0q4-11 1-17m0 13q8-9 12-7" fill="none" stroke="#83ba83" stroke-width="2"/>
      <path d="M0-27q3 0 5 6 8 1 5 4l-5 4q1 8-3 5l-4-3q-8 2-6-2l2-4q-4-5 0-6l4 1z" fill="#ffd996"/>
      <circle cy="-18" r="2" fill="#fff4c9"/>
    </g>
  </g>
</template>
