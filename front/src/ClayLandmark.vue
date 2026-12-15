<script setup>
import { useId } from 'vue'

defineProps({ id: { type: String, required: true } })
const uid = useId()
const paint = material => `url(#${uid}-${material})`
const materials = {
  grass: ['#e2edaa', '#6e8ba5', '#596474'],
  stone: ['#fff3e1', '#c9b8a9', '#827a86'],
  water: ['#c4edf0', '#76b6cf', '#537fad'],
  roof: ['#9aabc9', '#64738f', '#424966'],
  earth: ['#f9d39f', '#d39672', '#986559'],
}
</script>

<template>
  <svg viewBox="0 0 120 120" aria-hidden="true">
    <defs>
      <radialGradient v-for="(colors, material) in materials" :id="uid + '-' + material" :key="material" cx="28%" cy="18%" r="92%">
        <stop :stop-color="colors[0]"/>
        <stop offset=".52" :stop-color="colors[1]"/>
        <stop offset="1" :stop-color="colors[2]"/>
      </radialGradient>
      <linearGradient :id="uid + '-ripple'" x2="1" y2="0">
        <stop stop-color="#fff3d2" stop-opacity=".08"/>
        <stop offset=".5" stop-color="#fff3d2" stop-opacity=".67"/>
        <stop offset="1" stop-color="#fff3d2" stop-opacity=".10"/>
      </linearGradient>
    </defs>
    <ellipse cx="60" cy="101" rx="45" ry="12" fill="#353750" opacity=".26"/>
    <path d="M14 88c0-12 23-18 46-18s46 6 46 18v8c0 11-23 17-46 17s-46-6-46-17Z" :fill="paint('earth')"/>
    <ellipse cx="60" cy="87" rx="46" ry="17" :fill="paint(['suncheon', 'dodam', 'incheon-bridge'].includes(id) ? 'water' : 'grass')"/>
    <path d="M18 91q14-6 27 0t28 2 29-6M27 97q13-3 24 1t23 0 17-4"
      fill="none" :stroke="paint('ripple')" stroke-width="1.65" stroke-linecap="round"/>

    <g v-if="id === 'seorak' || id === 'dodam'">
      <path d="M19 88c9-9 13-29 23-29 7 0 10 13 15 20 6-13 8-39 20-39 9 0 14 31 24 46-12 15-66 17-82 2Z" :fill="paint('grass')"/>
      <path d="M34 88c9-13 14-44 22-56 4-7 11-7 15 1 8 16 12 39 21 52-13 14-43 17-58 3Z" :fill="paint(id === 'seorak' ? 'stone' : 'grass')"/>
      <path v-if="id === 'seorak'" d="M50 51c5-13 8-23 14-23 7 0 10 13 13 22-7 4-12 2-16-1-4 4-8 4-11 2Z" fill="#fff5e5"/>
      <path v-else d="M31 94q9 4 19 2m33 0 12-3" fill="none" stroke="#e0e5f2" stroke-width="2.5" stroke-linecap="round"/>
    </g>

    <g v-else-if="id === 'village' || id === 'hwaseong'">
      <path v-if="id === 'hwaseong'" d="M22 91V69h13v7h11v-7h28v7h11v-7h13v22Z" :fill="paint('stone')" stroke-linejoin="round"/>
      <rect x="33" y="55" width="54" height="35" rx="8" :fill="paint('earth')"/>
      <path d="M20 57c14-6 21-17 29-22q11-6 22 0c8 5 15 16 29 22 4 4 1 9-4 9H24c-5 0-8-5-4-9Z" :fill="paint('roof')"/>
      <path d="M27 60q17-4 25-19m41 19q-17-4-25-19" fill="none" stroke="#bec8dc" stroke-width="2" opacity=".52" stroke-linecap="round"/>
      <path d="M52 90V77a8 8 0 0 1 16 0v13" fill="#625064"/>
      <rect x="38" y="70" width="8" height="9" rx="3" fill="#ffe4aa"/>
      <rect x="74" y="70" width="8" height="9" rx="3" fill="#ffe4aa"/>
    </g>

    <g v-else-if="id === 'cheomseongdae'">
      <rect x="34" y="86" width="52" height="10" rx="5" :fill="paint('stone')"/>
      <path d="M42 88q8-19 5-53h26q-3 34 5 53Z" :fill="paint('earth')"/>
      <rect x="42" y="29" width="36" height="10" rx="5" :fill="paint('stone')"/>
      <path d="M47 51h26M46 70h28M44 79h32" stroke="#a87668" opacity=".45" stroke-width="2" stroke-linecap="round"/>
      <rect x="55" y="54" width="10" height="12" rx="3" fill="#6d5961"/>
    </g>

    <g v-else-if="id === 'muryeong'">
      <path d="M21 88c4-27 19-43 39-43s35 16 39 43c-17 14-60 15-78 0Z" :fill="paint('grass')"/>
      <path d="M42 93V77a18 18 0 0 1 36 0v16Z" :fill="paint('earth')"/>
      <path d="M49 93V78a11 11 0 0 1 22 0v15Z" fill="#665767"/>
      <path d="M42 82h7m22 0h7M45 70l6 4m18 0 6-4" stroke="#f6d9aa" stroke-width="2" stroke-linecap="round"/>
    </g>

    <g v-else-if="id === 'incheon-bridge'" stroke-linecap="round" stroke-linejoin="round">
      <path d="m24 90 74-18" stroke="#506887" stroke-width="11"/>
      <path d="m24 86 74-18" stroke="#f8e5cc" stroke-width="8"/>
      <path d="M46 82V49m35 24V39" stroke="#f9eddb" stroke-width="8"/>
      <path d="m46 51-19 34m19-34 16 26m19-36L64 77m17-36 15 29" stroke="#dfe8ef" stroke-width="3"/>
    </g>

    <g v-else>
      <path d="M21 90c10-14 14-29 29-25 17 4 25-3 49 13-8 17-56 24-78 12Z" :fill="paint('grass')"/>
      <path d="M34 95c18-11 37-6 43-12 5-6-5-9-14-10" fill="none" stroke="#bde9ed" stroke-width="6" stroke-linecap="round"/>
      <path d="M33 83q-4-12-9-16m12 15V62m4 21q3-12 8-16m33 18q-2-11-7-16m11 17 3-19m1 20q5-10 10-12" fill="none" stroke="#bb9364" stroke-width="3" stroke-linecap="round"/>
    </g>
  </svg>
</template>
