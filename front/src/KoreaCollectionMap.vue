<script setup>
import { collectionRegions } from './collectionGeography'
import RegionDiorama from './RegionDiorama.vue'
import LandmarkGlyph from './LandmarkGlyph.vue'

defineProps({ collected: { type: Map, required: true }, selected: String })
defineEmits(['select'])

const models = { 서울: 'namsan', 부산: 'gwangan', 제주: 'hallasan' }
</script>

<template>
  <div class="collection-map">
    <svg class="collection-map-art" viewBox="0 0 540 360" aria-hidden="true">
      <defs>
        <linearGradient id="collection-terrain" x2=".4" y2="1"><stop stop-color="#376575"/><stop offset=".55" stop-color="#244c62"/><stop offset="1" stop-color="#122d48"/></linearGradient>
        <linearGradient id="collection-open" x2=".4" y2="1"><stop stop-color="#bef386"/><stop offset=".55" stop-color="#529e75"/><stop offset="1" stop-color="#255570"/></linearGradient>
        <radialGradient id="collection-base"><stop stop-color="#247d8840"/><stop offset="1" stop-color="#102239"/></radialGradient>
        <pattern id="collection-grid" width="36" height="20" patternTransform="skewX(-13)" patternUnits="userSpaceOnUse"><path d="M36 0H0v20" fill="none" stroke="#5de3d255" stroke-width="1"/></pattern>
        <filter id="collection-edge" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="0" dy="4" stdDeviation="4" flood-color="#53ffe1" flood-opacity=".25"/></filter>
        <clipPath id="collection-grid-clip"><ellipse cx="270" cy="259" rx="251" ry="92"/></clipPath>
      </defs>
      <ellipse cx="270" cy="271" rx="251" ry="81" fill="#091627" stroke="#3fbdaf" opacity=".73"/>
      <ellipse cx="270" cy="259" rx="251" ry="92" fill="url(#collection-base)" stroke="#7dffe3"/>
      <rect x="90" y="159" width="360" height="200" fill="url(#collection-grid)" clip-path="url(#collection-grid-clip)"/>
      <ellipse cx="270" cy="259" rx="210" ry="74" fill="none" stroke="#63d8dd" stroke-dasharray="4 6" opacity=".6"/>
      <ellipse cx="270" cy="259" rx="166" ry="54" fill="none" stroke="#43a8bb" opacity=".5"/>
      <g fill="#0d2c40" stroke="#426d83" stroke-width="2" transform="translate(0 9)">
        <path v-for="area in collectionRegions" :key="area.id" :d="area.d"/>
      </g>
      <g stroke="#99e8dc" stroke-width="1.35" stroke-linejoin="round" filter="url(#collection-edge)">
        <path v-for="area in collectionRegions" :key="area.id" :d="area.d"
          :fill="collected.has(area.id) ? 'url(#collection-open)' : 'url(#collection-terrain)'"
          :class="{ 'map-region-selected': selected === area.id }"/>
      </g>
      <g fill="none" stroke="#a1ded6" stroke-width="1" opacity=".28">
        <path d="M298 24q5 14 17 26t14 29l19 26m-50-62 11 13 11 34 14 14m17 27q15 20 15 52l-15 14m-16-55 10 19 4 20M205 203q27 6 46-5m-49 14q19 6 42 1m-47 35 9 8 15-3 16 10m55-27q18-11 35-8m-29 14q11-5 21-5"/>
      </g>
      <g fill="#3d7a8f" stroke="#8bc5d3">
        <ellipse cx="434" cy="127" rx="7" ry="5"/><ellipse cx="461" cy="139" rx="4" ry="3"/>
        <ellipse cx="166" cy="266" rx="5" ry="3"/><ellipse cx="162" cy="278" rx="6" ry="3"/><ellipse cx="255" cy="284" rx="5" ry="3"/>
      </g>
      <text x="446" y="116" fill="#a9d5e2" text-anchor="middle" font-size="11">울릉도·독도</text>
    </svg>
    <button v-for="area in collectionRegions" :key="area.id" type="button" class="collection-map-pin"
      :class="{ 'is-unlocked': collected.has(area.id) }"
      :style="{ left: area.x / 5.4 + '%', top: area.y / 3.6 + '%' }"
      :aria-pressed="selected === area.id"
      :title="area.id + ' · ' + (collected.get(area.id)?.map(item => item.name).join(', ') || '미수집')"
      @click="$emit('select', area.id)">
      <RegionDiorama v-if="collected.get(area.id)?.some(item => item.id === models[area.id])" :region="area.id"/>
      <LandmarkGlyph v-else-if="collected.has(area.id)" class="collection-map-glyph" :landmark="collected.get(area.id)[0].id"/>
      <span><i aria-hidden="true">{{ collected.has(area.id) ? '★' : '🔒' }}</i> {{ area.id }}</span>
      <small v-if="collected.has(area.id)">{{ collected.get(area.id)[0].name }}</small>
    </button>
  </div>
</template>
