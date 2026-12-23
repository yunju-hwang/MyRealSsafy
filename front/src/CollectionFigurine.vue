<script setup>
defineProps({ id: { type: String, required: true } })
</script>

<template>
  <span class="figurine-root" :data-landmark-id="id">
    <!-- 1. 서울 · 남산 서울타워 -->
    <svg v-if="id === 'namsan'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Namsan green hilltop pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#4ade80" />
      <rect x="6" y="24" width="20" height="2" fill="#22c55e" />
      <rect x="5" y="27" width="22" height="2" fill="#15803d" />
      <!-- Autumn/blossom hillside trees -->
      <rect x="4" y="22" width="4" height="3" fill="#152347" />
      <rect x="5" y="23" width="2" height="2" fill="#fb923c" />
      <rect x="24" y="22" width="4" height="3" fill="#152347" />
      <rect x="25" y="23" width="2" height="2" fill="#f472b6" />
      <!-- Tower base pavilion -->
      <rect x="10" y="21" width="12" height="4" fill="#152347" />
      <rect x="11" y="22" width="10" height="3" fill="#dbeafe" />
      <rect x="16" y="22" width="5" height="3" fill="#93c5fd" />
      <!-- Slender 3D ivory-blue shaft -->
      <rect x="13" y="13" width="6" height="9" fill="#152347" />
      <rect x="14" y="14" width="2" height="8" fill="#ffffff" />
      <rect x="16" y="14" width="2" height="8" fill="#bfdbfe" />
      <!-- Iconic N Seoul Tower observation pod -->
      <rect x="9" y="8" width="14" height="6" fill="#152347" />
      <rect x="10" y="9" width="12" height="4" fill="#3b82f6" />
      <rect x="10" y="9" width="6" height="2" fill="#7dd3fc" />
      <rect x="10" y="11" width="12" height="1" fill="#e9ff6e" />
      <rect x="11" y="7" width="10" height="2" fill="#ef4444" />
      <!-- Red & white broadcast spire -->
      <rect x="15" y="1" width="2" height="6" fill="#152347" />
      <rect x="15" y="2" width="2" height="2" fill="#ef4444" />
      <rect x="15" y="4" width="2" height="2" fill="#ffffff" />
      <rect x="15" y="1" width="2" height="1" fill="#fde047" />
    </svg>

    <!-- 2. 경기 · 수원 화성 (장안문) -->
    <svg v-else-if="id === 'hwaseong'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Grassy pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#4ade80" />
      <rect x="5" y="27" width="22" height="2" fill="#16a34a" />
      <!-- Stacked stone fortress wall with central arch -->
      <rect x="4" y="17" width="24" height="9" fill="#152347" />
      <rect x="5" y="18" width="22" height="7" fill="#cbd5e1" />
      <rect x="18" y="18" width="9" height="7" fill="#94a3b8" />
      <!-- Stone brick accents -->
      <rect x="6" y="20" width="4" height="1" fill="#94a3b8" />
      <rect x="21" y="21" width="4" height="1" fill="#64748b" />
      <!-- Central arched gate opening -->
      <rect x="13" y="20" width="6" height="6" fill="#152347" />
      <rect x="14" y="19" width="4" height="2" fill="#152347" />
      <rect x="14" y="21" width="4" height="4" fill="#334155" />
      <!-- Crimson wooden pavilion body -->
      <rect x="8" y="12" width="16" height="6" fill="#152347" />
      <rect x="9" y="13" width="14" height="4" fill="#dc2626" />
      <rect x="11" y="14" width="3" height="2" fill="#fef3c7" />
      <rect x="18" y="14" width="3" height="2" fill="#fef3c7" />
      <!-- Sweeping 2-tier slate tiled Korean roof -->
      <rect x="5" y="11" width="22" height="3" fill="#152347" />
      <rect x="6" y="11" width="20" height="2" fill="#475569" />
      <rect x="8" y="12" width="16" height="1" fill="#22c55e" />
      <rect x="7" y="7" width="18" height="4" fill="#152347" />
      <rect x="8" y="8" width="16" height="2" fill="#64748b" />
      <rect x="10" y="6" width="12" height="2" fill="#334155" />
      <rect x="11" y="5" width="10" height="1" fill="#e2e8f0" />
    </svg>

    <!-- 3. 인천 · 인천대교 -->
    <svg v-else-if="id === 'incheon-bridge'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Warm West Sea sunset glow -->
      <rect x="13" y="4" width="6" height="6" fill="#fef08a" />
      <rect x="14" y="5" width="4" height="4" fill="#fb923c" />
      <!-- Deep sparkling sea pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="6" y="25" width="7" height="1" fill="#e0f2fe" />
      <rect x="19" y="26" width="6" height="1" fill="#bae6fd" />
      <rect x="5" y="27" width="22" height="2" fill="#1d4ed8" />
      <!-- Twin cable-stayed white pylons -->
      <rect x="8" y="6" width="4" height="20" fill="#152347" />
      <rect x="9" y="7" width="2" height="18" fill="#ffffff" />
      <rect x="10" y="7" width="1" height="18" fill="#cbd5e1" />
      <rect x="20" y="6" width="4" height="20" fill="#152347" />
      <rect x="21" y="7" width="2" height="18" fill="#ffffff" />
      <rect x="22" y="7" width="1" height="18" fill="#cbd5e1" />
      <!-- Diagonal steel stay cables -->
      <rect x="6" y="12" width="2" height="2" fill="#93c5fd" />
      <rect x="4" y="15" width="2" height="2" fill="#93c5fd" />
      <rect x="12" y="11" width="2" height="2" fill="#bae6fd" />
      <rect x="14" y="14" width="4" height="2" fill="#bae6fd" />
      <rect x="18" y="11" width="2" height="2" fill="#bae6fd" />
      <rect x="24" y="12" width="2" height="2" fill="#93c5fd" />
      <rect x="26" y="15" width="2" height="2" fill="#93c5fd" />
      <!-- Crisp elevated bridge deck -->
      <rect x="2" y="17" width="28" height="4" fill="#152347" />
      <rect x="3" y="18" width="26" height="2" fill="#e2e8f0" />
      <rect x="3" y="19" width="26" height="1" fill="#64748b" />
      <rect x="7" y="18" width="3" height="1" fill="#fde047" />
      <rect x="15" y="18" width="3" height="1" fill="#fde047" />
      <rect x="23" y="18" width="3" height="1" fill="#fde047" />
    </svg>

    <!-- 4. 강원 · 설악산 (울산바위) -->
    <svg v-else-if="id === 'seorak'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Forest pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#22c55e" />
      <rect x="5" y="27" width="22" height="2" fill="#15803d" />
      <!-- Dramatic jagged Ulsanbawi granite peaks -->
      <!-- Left peak -->
      <rect x="4" y="13" width="8" height="13" fill="#152347" />
      <rect x="6" y="10" width="5" height="4" fill="#152347" />
      <rect x="5" y="14" width="3" height="11" fill="#f8fafc" />
      <rect x="8" y="14" width="3" height="11" fill="#94a3b8" />
      <rect x="7" y="11" width="3" height="3" fill="#ffffff" />
      <!-- Tall center peak -->
      <rect x="11" y="7" width="10" height="19" fill="#152347" />
      <rect x="13" y="4" width="6" height="4" fill="#152347" />
      <rect x="12" y="8" width="4" height="17" fill="#f8fafc" />
      <rect x="16" y="8" width="4" height="17" fill="#64748b" />
      <rect x="14" y="5" width="2" height="3" fill="#ffffff" />
      <rect x="16" y="5" width="2" height="3" fill="#cbd5e1" />
      <!-- Right peak -->
      <rect x="20" y="11" width="8" height="15" fill="#152347" />
      <rect x="22" y="8" width="5" height="4" fill="#152347" />
      <rect x="21" y="12" width="3" height="13" fill="#e2e8f0" />
      <rect x="24" y="12" width="3" height="13" fill="#475569" />
      <rect x="23" y="9" width="3" height="3" fill="#ffffff" />
      <!-- Vivid Seoraksan autumn foliage pixel trees -->
      <rect x="3" y="20" width="5" height="5" fill="#152347" />
      <rect x="4" y="21" width="3" height="3" fill="#ef4444" />
      <rect x="4" y="21" width="2" height="1" fill="#fb923c" />
      <rect x="12" y="21" width="5" height="4" fill="#152347" />
      <rect x="13" y="22" width="3" height="2" fill="#facc15" />
      <rect x="24" y="20" width="5" height="5" fill="#152347" />
      <rect x="25" y="21" width="3" height="3" fill="#f97316" />
      <rect x="25" y="21" width="2" height="1" fill="#fde047" />
    </svg>

    <!-- 5. 충북 · 단양 도담삼봉 -->
    <svg v-else-if="id === 'dodam'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Sparkling Namhangang river base -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="6" y="25" width="8" height="1" fill="#e0f2fe" />
      <rect x="20" y="26" width="6" height="1" fill="#bae6fd" />
      <rect x="5" y="27" width="22" height="2" fill="#0284c7" />
      <!-- Left limestone peak -->
      <rect x="4" y="16" width="7" height="10" fill="#152347" />
      <rect x="5" y="17" width="3" height="8" fill="#cbd5e1" />
      <rect x="8" y="17" width="2" height="8" fill="#64748b" />
      <rect x="6" y="15" width="4" height="2" fill="#22c55e" />
      <!-- Tall central peak + tiny Samdojeong pavilion -->
      <rect x="11" y="10" width="10" height="16" fill="#152347" />
      <rect x="12" y="11" width="4" height="14" fill="#e2e8f0" />
      <rect x="16" y="11" width="4" height="14" fill="#64748b" />
      <rect x="13" y="10" width="6" height="2" fill="#4ade80" />
      <!-- Samdojeong traditional pavilion on top -->
      <rect x="13" y="6" width="6" height="4" fill="#152347" />
      <rect x="14" y="7" width="4" height="3" fill="#dc2626" />
      <rect x="12" y="5" width="8" height="2" fill="#152347" />
      <rect x="13" y="5" width="6" height="1" fill="#475569" />
      <rect x="14" y="4" width="4" height="1" fill="#94a3b8" />
      <!-- Right limestone peak -->
      <rect x="21" y="17" width="7" height="9" fill="#152347" />
      <rect x="22" y="18" width="3" height="7" fill="#cbd5e1" />
      <rect x="25" y="18" width="2" height="7" fill="#475569" />
      <rect x="23" y="16" width="4" height="2" fill="#22c55e" />
    </svg>

    <!-- 6. 충남 · 공주 무령왕릉 -->
    <svg v-else-if="id === 'muryeong'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Royal lawn pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#4ade80" />
      <rect x="5" y="27" width="22" height="2" fill="#15803d" />
      <!-- Grassy royal dome tumulus mound -->
      <rect x="5" y="16" width="22" height="10" fill="#152347" />
      <rect x="7" y="13" width="18" height="4" fill="#152347" />
      <rect x="10" y="11" width="12" height="3" fill="#152347" />
      <rect x="6" y="17" width="20" height="8" fill="#22c55e" />
      <rect x="8" y="14" width="16" height="4" fill="#4ade80" />
      <rect x="11" y="12" width="10" height="3" fill="#86efac" />
      <rect x="20" y="16" width="6" height="9" fill="#16a34a" />
      <!-- Arched Baekje brick tomb entrance -->
      <rect x="11" y="18" width="10" height="8" fill="#152347" />
      <rect x="12" y="19" width="8" height="6" fill="#94a3b8" />
      <rect x="14" y="20" width="4" height="5" fill="#1e293b" />
      <rect x="15" y="19" width="2" height="1" fill="#1e293b" />
      <!-- Golden Baekje royal crown ornament shining above -->
      <rect x="13" y="4" width="6" height="5" fill="#152347" />
      <rect x="14" y="5" width="4" height="3" fill="#facc15" />
      <rect x="13" y="3" width="2" height="2" fill="#fde047" />
      <rect x="15" y="2" width="2" height="3" fill="#fef08a" />
      <rect x="17" y="3" width="2" height="2" fill="#fde047" />
      <!-- Flanking pine trees -->
      <rect x="3" y="20" width="4" height="5" fill="#152347" />
      <rect x="4" y="21" width="2" height="3" fill="#16a34a" />
      <rect x="25" y="20" width="4" height="5" fill="#152347" />
      <rect x="26" y="21" width="2" height="3" fill="#15803d" />
    </svg>

    <!-- 7. 전북 · 전주 한옥마을 -->
    <svg v-else-if="id === 'village'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Warm stone courtyard base -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#fde68a" />
      <rect x="5" y="27" width="22" height="2" fill="#d97706" />
      <!-- Hanok warm timber walls & cream hanji doors -->
      <rect x="6" y="15" width="20" height="11" fill="#152347" />
      <rect x="7" y="16" width="18" height="9" fill="#b45309" />
      <rect x="9" y="17" width="5" height="7" fill="#fffbeb" />
      <rect x="18" y="17" width="5" height="7" fill="#fffbeb" />
      <rect x="11" y="17" width="1" height="7" fill="#92400e" />
      <rect x="20" y="17" width="1" height="7" fill="#92400e" />
      <rect x="9" y="20" width="5" height="1" fill="#92400e" />
      <rect x="18" y="20" width="5" height="1" fill="#92400e" />
      <!-- Warm lantern glow in center doorway -->
      <rect x="15" y="18" width="2" height="3" fill="#fde047" />
      <!-- Iconic curved charcoal-slate giwa tiled roof -->
      <rect x="3" y="12" width="26" height="4" fill="#152347" />
      <rect x="6" y="9" width="20" height="4" fill="#152347" />
      <rect x="10" y="7" width="12" height="3" fill="#152347" />
      <rect x="4" y="13" width="24" height="2" fill="#334155" />
      <rect x="7" y="10" width="18" height="3" fill="#475569" />
      <rect x="11" y="8" width="10" height="2" fill="#64748b" />
      <!-- Roof ridge highlight -->
      <rect x="11" y="7" width="10" height="1" fill="#cbd5e1" />
      <!-- Upturned corner eaves -->
      <rect x="2" y="11" width="2" height="2" fill="#152347" />
      <rect x="28" y="11" width="2" height="2" fill="#152347" />
    </svg>

    <!-- 8. 전남 · 순천만 습지 -->
    <svg v-else-if="id === 'suncheon'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Warm Suncheon sunset orb -->
      <rect x="20" y="4" width="7" height="7" fill="#fef08a" />
      <rect x="21" y="5" width="5" height="5" fill="#fb923c" />
      <rect x="22" y="6" width="3" height="3" fill="#f97316" />
      <!-- Wetland S-curve turquoise water pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="5" y="27" width="22" height="2" fill="#0284c7" />
      <!-- Golden reed islands & winding tidal creek -->
      <rect x="3" y="17" width="26" height="9" fill="#152347" />
      <rect x="4" y="18" width="24" height="7" fill="#0ea5e9" />
      <!-- Left golden reed marsh -->
      <rect x="4" y="16" width="11" height="7" fill="#eab308" />
      <rect x="5" y="14" width="8" height="3" fill="#facc15" />
      <rect x="6" y="13" width="2" height="3" fill="#fef08a" />
      <rect x="10" y="13" width="2" height="4" fill="#ca8a04" />
      <!-- Right golden-green reed marsh -->
      <rect x="17" y="18" width="11" height="6" fill="#ca8a04" />
      <rect x="19" y="15" width="8" height="4" fill="#facc15" />
      <rect x="21" y="14" width="3" height="2" fill="#4ade80" />
      <!-- Wooden eco-boardwalk bridge -->
      <rect x="7" y="20" width="16" height="3" fill="#152347" />
      <rect x="8" y="21" width="14" height="2" fill="#b45309" />
      <rect x="9" y="21" width="12" height="1" fill="#f59e0b" />
      <!-- Tiny flying migratory crane pixels -->
      <rect x="7" y="8" width="3" height="1" fill="#152347" />
      <rect x="8" y="9" width="1" height="1" fill="#152347" />
      <rect x="12" y="6" width="3" height="1" fill="#152347" />
    </svg>

    <!-- 9. 경북 · 경주 첨성대 -->
    <svg v-else-if="id === 'cheomseongdae'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Twinkling starlight pixel above ancient observatory -->
      <rect x="22" y="4" width="2" height="2" fill="#fde047" />
      <rect x="21" y="5" width="4" height="1" fill="#fef08a" />
      <rect x="8" y="6" width="2" height="2" fill="#93c5fd" />
      <!-- Lush Gyeongju lawn base -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#4ade80" />
      <rect x="5" y="27" width="22" height="2" fill="#16a34a" />
      <!-- Square stone plinth -->
      <rect x="8" y="23" width="16" height="3" fill="#152347" />
      <rect x="9" y="24" width="14" height="2" fill="#cbd5e1" />
      <!-- Curved bottle-shaped granite observatory body -->
      <rect x="9" y="18" width="14" height="6" fill="#152347" />
      <rect x="10" y="12" width="12" height="7" fill="#152347" />
      <rect x="11" y="8" width="10" height="5" fill="#152347" />
      <rect x="10" y="19" width="6" height="4" fill="#f1f5f9" />
      <rect x="16" y="19" width="6" height="4" fill="#94a3b8" />
      <rect x="11" y="13" width="5" height="6" fill="#e2e8f0" />
      <rect x="16" y="13" width="5" height="6" fill="#94a3b8" />
      <rect x="12" y="9" width="4" height="4" fill="#f1f5f9" />
      <rect x="16" y="9" width="4" height="4" fill="#94a3b8" />
      <!-- Stone course lines -->
      <rect x="11" y="17" width="10" height="1" fill="#64748b" />
      <rect x="12" y="11" width="8" height="1" fill="#64748b" />
      <!-- Signature central square dark window -->
      <rect x="14" y="14" width="4" height="4" fill="#1e293b" />
      <!-- Iconic # shaped stone top cornice -->
      <rect x="9" y="5" width="14" height="4" fill="#152347" />
      <rect x="10" y="6" width="12" height="2" fill="#e2e8f0" />
      <rect x="12" y="6" width="2" height="2" fill="#94a3b8" />
      <rect x="18" y="6" width="2" height="2" fill="#94a3b8" />
      <!-- Cherry blossom accent -->
      <rect x="4" y="21" width="4" height="4" fill="#152347" />
      <rect x="5" y="22" width="2" height="2" fill="#f472b6" />
    </svg>

    <!-- 10. 부산 · 광안대교 -->
    <svg v-else-if="id === 'gwangan'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Sparkling Busan night-sea pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="8" y="25" width="5" height="1" fill="#f472b6" />
      <rect x="18" y="26" width="6" height="1" fill="#e9ff6e" />
      <rect x="5" y="27" width="22" height="2" fill="#1d4ed8" />
      <!-- Twin luminous white-cyan suspension towers -->
      <rect x="7" y="6" width="4" height="20" fill="#152347" />
      <rect x="8" y="7" width="2" height="18" fill="#ffffff" />
      <rect x="9" y="7" width="1" height="18" fill="#93c5fd" />
      <rect x="21" y="6" width="4" height="20" fill="#152347" />
      <rect x="22" y="7" width="2" height="18" fill="#ffffff" />
      <rect x="23" y="7" width="1" height="18" fill="#93c5fd" />
      <!-- Sweeping suspension main cables -->
      <rect x="4" y="13" width="3" height="2" fill="#7dd3fc" />
      <rect x="11" y="9" width="2" height="2" fill="#7dd3fc" />
      <rect x="13" y="11" width="6" height="2" fill="#bae6fd" />
      <rect x="19" y="9" width="2" height="2" fill="#7dd3fc" />
      <rect x="25" y="13" width="3" height="2" fill="#7dd3fc" />
      <!-- Vertical suspender cables -->
      <rect x="13" y="13" width="1" height="5" fill="#cbd5e1" />
      <rect x="16" y="13" width="1" height="5" fill="#cbd5e1" />
      <rect x="19" y="13" width="1" height="5" fill="#cbd5e1" />
      <!-- Double-deck illuminated bridge span -->
      <rect x="2" y="17" width="28" height="5" fill="#152347" />
      <rect x="3" y="18" width="26" height="3" fill="#1e3a8a" />
      <rect x="3" y="18" width="26" height="1" fill="#e2e8f0" />
      <!-- Signature Gwangan colorful night lights -->
      <rect x="5" y="20" width="3" height="1" fill="#f472b6" />
      <rect x="10" y="20" width="3" height="1" fill="#38bdf8" />
      <rect x="15" y="20" width="3" height="1" fill="#e9ff6e" />
      <rect x="20" y="20" width="3" height="1" fill="#a78bfa" />
      <rect x="25" y="20" width="2" height="1" fill="#f472b6" />
    </svg>

    <!-- 11. 제주 · 한라산 (백록담) -->
    <svg v-else-if="id === 'hallasan'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <!-- Jeju coastal emerald & ocean pedestal -->
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="5" y="27" width="22" height="2" fill="#1d4ed8" />
      <!-- Broad majestic volcanic shield silhouette -->
      <rect x="3" y="18" width="26" height="8" fill="#152347" />
      <rect x="6" y="13" width="20" height="6" fill="#152347" />
      <rect x="9" y="9" width="14" height="5" fill="#152347" />
      <rect x="4" y="19" width="24" height="6" fill="#22c55e" />
      <rect x="18" y="19" width="10" height="6" fill="#16a34a" />
      <rect x="7" y="14" width="18" height="5" fill="#4ade80" />
      <rect x="18" y="14" width="7" height="5" fill="#22c55e" />
      <!-- Snowy/volcanic upper summit ridge -->
      <rect x="10" y="10" width="12" height="4" fill="#e2e8f0" />
      <rect x="10" y="10" width="5" height="2" fill="#ffffff" />
      <rect x="17" y="11" width="5" height="3" fill="#94a3b8" />
      <!-- Iconic Baengnokdam sapphire crater lake -->
      <rect x="12" y="10" width="8" height="3" fill="#0284c7" />
      <rect x="13" y="10" width="6" height="2" fill="#38bdf8" />
      <rect x="14" y="10" width="3" height="1" fill="#bae6fd" />
      <!-- Jeju tangerine pixel accents -->
      <rect x="6" y="21" width="2" height="2" fill="#fb923c" />
      <rect x="23" y="22" width="2" height="2" fill="#f97316" />
      <rect x="11" y="22" width="2" height="2" fill="#facc15" />
    </svg>

    <!-- 12. 대전 · 한빛탑 -->
    <svg v-else-if="id === 'expo'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="6" y="27" width="20" height="3" fill="#152347" />
      <rect x="4" y="25" width="24" height="3" fill="#152347" />
      <rect x="5" y="25" width="22" height="2" fill="#3b82f6" />
      <rect x="7" y="25" width="14" height="1" fill="#93c5fd" />
      <rect x="7" y="27" width="18" height="2" fill="#1d4ed8" />
      <rect x="10" y="16" width="12" height="10" fill="#152347" />
      <rect x="11" y="16" width="5" height="9" fill="#ffffff" />
      <rect x="16" y="16" width="5" height="9" fill="#bfdbfe" />
      <rect x="19" y="17" width="2" height="8" fill="#60a5fa" />
      <rect x="5" y="13" width="22" height="4" fill="#152347" />
      <rect x="6" y="14" width="20" height="2" fill="#2563eb" />
      <rect x="8" y="14" width="12" height="1" fill="#7dd3fc" />
      <rect x="11" y="15" width="10" height="1" fill="#e9ff6e" />
      <rect x="13" y="6" width="6" height="8" fill="#152347" />
      <rect x="14" y="7" width="2" height="7" fill="#ffffff" />
      <rect x="16" y="7" width="2" height="7" fill="#93c5fd" />
      <rect x="15" y="2" width="2" height="4" fill="#152347" />
      <rect x="14" y="2" width="4" height="3" fill="#152347" />
      <rect x="15" y="2" width="2" height="2" fill="#fbbf24" />
      <rect x="15" y="2" width="1" height="1" fill="#fef08a" />
    </svg>

    <!-- 13. 광주 · 무등산 주상절리대 -->
    <svg v-else-if="id === 'mudeung'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="5" y="27" width="22" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="3" fill="#152347" />
      <rect x="4" y="25" width="24" height="2" fill="#4ade80" />
      <rect x="6" y="25" width="14" height="1" fill="#bbf7d0" />
      <rect x="6" y="27" width="20" height="2" fill="#16a34a" />
      <rect x="6" y="12" width="6" height="14" fill="#152347" />
      <rect x="7" y="13" width="2" height="12" fill="#cbd5e1" />
      <rect x="9" y="13" width="2" height="12" fill="#64748b" />
      <rect x="7" y="12" width="4" height="1" fill="#f8fafc" />
      <rect x="12" y="5" width="8" height="21" fill="#152347" />
      <rect x="13" y="6" width="3" height="19" fill="#e2e8f0" />
      <rect x="16" y="6" width="3" height="19" fill="#64748b" />
      <rect x="18" y="7" width="1" height="18" fill="#475569" />
      <rect x="13" y="5" width="6" height="2" fill="#ffffff" />
      <rect x="14" y="8" width="1" height="15" fill="#94a3b8" />
      <rect x="20" y="10" width="6" height="16" fill="#152347" />
      <rect x="21" y="11" width="2" height="14" fill="#dbeafe" />
      <rect x="23" y="11" width="2" height="14" fill="#475569" />
      <rect x="21" y="10" width="4" height="1" fill="#f8fafc" />
      <rect x="3" y="21" width="5" height="5" fill="#152347" />
      <rect x="4" y="22" width="3" height="3" fill="#22c55e" />
      <rect x="4" y="22" width="2" height="1" fill="#bef264" />
      <rect x="24" y="20" width="5" height="6" fill="#152347" />
      <rect x="25" y="21" width="3" height="4" fill="#16a34a" />
      <rect x="25" y="21" width="2" height="1" fill="#86efac" />
    </svg>

    <!-- 14. 대구 · 83타워 -->
    <svg v-else-if="id === 'tower83'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="6" y="27" width="20" height="3" fill="#152347" />
      <rect x="4" y="25" width="24" height="3" fill="#152347" />
      <rect x="5" y="25" width="22" height="2" fill="#86efac" />
      <rect x="7" y="27" width="18" height="2" fill="#22c55e" />
      <rect x="13" y="13" width="6" height="13" fill="#152347" />
      <rect x="14" y="14" width="2" height="11" fill="#ffffff" />
      <rect x="16" y="14" width="2" height="11" fill="#cbd5e1" />
      <rect x="9" y="8" width="14" height="6" fill="#152347" />
      <rect x="10" y="9" width="12" height="4" fill="#7c3aed" />
      <rect x="10" y="9" width="6" height="2" fill="#a78bfa" />
      <rect x="10" y="11" width="12" height="1" fill="#e9ff6e" />
      <rect x="15" y="2" width="2" height="6" fill="#152347" />
      <rect x="15" y="3" width="1" height="5" fill="#e2e8f0" />
      <rect x="14" y="1" width="4" height="2" fill="#f43f5e" />
      <rect x="15" y="1" width="1" height="1" fill="#fda4af" />
      <rect x="5" y="20" width="6" height="5" fill="#152347" />
      <rect x="6" y="21" width="4" height="3" fill="#f472b6" />
      <rect x="6" y="21" width="2" height="1" fill="#fbcfe8" />
      <rect x="21" y="19" width="6" height="6" fill="#152347" />
      <rect x="22" y="20" width="4" height="4" fill="#f472b6" />
      <rect x="22" y="20" width="2" height="2" fill="#fbcfe8" />
    </svg>

    <!-- 15. 경남 · 통영 거북선 -->
    <svg v-else-if="id === 'turtle-ship'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="6" y="25" width="8" height="1" fill="#e0f2fe" />
      <rect x="19" y="26" width="6" height="1" fill="#e0f2fe" />
      <rect x="5" y="27" width="22" height="2" fill="#1d4ed8" />
      <rect x="15" y="4" width="2" height="10" fill="#152347" />
      <rect x="11" y="5" width="11" height="8" fill="#152347" />
      <rect x="12" y="6" width="9" height="6" fill="#ef4444" />
      <rect x="12" y="6" width="4" height="5" fill="#f87171" />
      <rect x="14" y="8" width="5" height="1" fill="#fef08a" />
      <rect x="8" y="13" width="18" height="6" fill="#152347" />
      <rect x="9" y="14" width="16" height="4" fill="#16a34a" />
      <rect x="10" y="14" width="10" height="2" fill="#4ade80" />
      <rect x="11" y="15" width="1" height="1" fill="#fde047" />
      <rect x="15" y="14" width="1" height="1" fill="#fde047" />
      <rect x="19" y="15" width="1" height="1" fill="#fde047" />
      <rect x="22" y="16" width="1" height="1" fill="#fde047" />
      <rect x="6" y="19" width="22" height="6" fill="#152347" />
      <rect x="7" y="20" width="20" height="4" fill="#d97706" />
      <rect x="8" y="20" width="16" height="2" fill="#fbbf24" />
      <rect x="2" y="15" width="6" height="6" fill="#152347" />
      <rect x="3" y="16" width="4" height="4" fill="#facc15" />
      <rect x="3" y="16" width="2" height="1" fill="#fef08a" />
      <rect x="4" y="17" width="1" height="1" fill="#ef4444" />
    </svg>

    <!-- 16. 울산 · 간절곶 소망우체통 -->
    <svg v-else-if="id === 'postbox'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="21" y="4" width="7" height="7" fill="#fef08a" />
      <rect x="22" y="5" width="5" height="5" fill="#fbbf24" />
      <rect x="23" y="6" width="3" height="3" fill="#f97316" />
      <rect x="5" y="27" width="22" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="3" fill="#152347" />
      <rect x="4" y="25" width="24" height="2" fill="#4ade80" />
      <rect x="6" y="27" width="20" height="2" fill="#16a34a" />
      <rect x="8" y="6" width="14" height="20" fill="#152347" />
      <rect x="7" y="9" width="16" height="3" fill="#152347" />
      <rect x="9" y="7" width="12" height="3" fill="#ef4444" />
      <rect x="10" y="7" width="5" height="2" fill="#f87171" />
      <rect x="8" y="10" width="14" height="1" fill="#fca5a5" />
      <rect x="9" y="12" width="12" height="13" fill="#dc2626" />
      <rect x="9" y="12" width="6" height="13" fill="#ef4444" />
      <rect x="11" y="14" width="8" height="2" fill="#152347" />
      <rect x="12" y="12" width="6" height="3" fill="#ffffff" />
      <rect x="13" y="13" width="4" height="1" fill="#93c5fd" />
      <rect x="11" y="19" width="8" height="4" fill="#ffffff" />
      <rect x="13" y="20" width="4" height="2" fill="#ef4444" />
      <rect x="14" y="20" width="2" height="1" fill="#fde047" />
    </svg>

    <!-- 17. 세종 · 정부세종청사 -->
    <svg v-else-if="id === 'sejong-gov'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#4ade80" />
      <rect x="5" y="27" width="22" height="2" fill="#15803d" />
      <rect x="4" y="14" width="11" height="12" fill="#152347" />
      <rect x="5" y="15" width="9" height="10" fill="#ffffff" />
      <rect x="11" y="15" width="3" height="10" fill="#bfdbfe" />
      <rect x="16" y="10" width="12" height="16" fill="#152347" />
      <rect x="17" y="11" width="10" height="14" fill="#f0f9ff" />
      <rect x="23" y="11" width="4" height="14" fill="#93c5fd" />
      <rect x="12" y="16" width="8" height="4" fill="#152347" />
      <rect x="13" y="17" width="6" height="2" fill="#38bdf8" />
      <rect x="4" y="12" width="11" height="3" fill="#152347" />
      <rect x="5" y="13" width="9" height="2" fill="#22c55e" />
      <rect x="6" y="13" width="5" height="1" fill="#bef264" />
      <rect x="16" y="8" width="12" height="3" fill="#152347" />
      <rect x="17" y="9" width="10" height="2" fill="#22c55e" />
      <rect x="18" y="9" width="6" height="1" fill="#bef264" />
      <rect x="6" y="18" width="2" height="2" fill="#3b82f6" />
      <rect x="9" y="18" width="2" height="2" fill="#60a5fa" />
      <rect x="6" y="21" width="2" height="2" fill="#60a5fa" />
      <rect x="19" y="14" width="3" height="2" fill="#3b82f6" />
      <rect x="23" y="14" width="3" height="2" fill="#2563eb" />
      <rect x="19" y="18" width="3" height="2" fill="#38bdf8" />
      <rect x="23" y="18" width="3" height="2" fill="#3b82f6" />
      <rect x="19" y="22" width="3" height="2" fill="#60a5fa" />
    </svg>

    <!-- 18. 세종 · 세종호수공원 -->
    <svg v-else-if="id === 'sejong-lake'" viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="7" y="25" width="12" height="1" fill="#bae6fd" />
      <rect x="5" y="27" width="22" height="2" fill="#0284c7" />
      <rect x="7" y="15" width="18" height="9" fill="#152347" />
      <rect x="10" y="11" width="12" height="5" fill="#152347" />
      <rect x="13" y="9" width="6" height="3" fill="#152347" />
      <rect x="8" y="16" width="16" height="7" fill="#ffffff" />
      <rect x="11" y="12" width="10" height="4" fill="#f0f9ff" />
      <rect x="14" y="10" width="4" height="2" fill="#ffffff" />
      <rect x="11" y="17" width="10" height="6" fill="#2563eb" />
      <rect x="13" y="15" width="6" height="2" fill="#38bdf8" />
      <rect x="12" y="18" width="4" height="4" fill="#7dd3fc" />
      <rect x="4" y="20" width="4" height="5" fill="#152347" />
      <rect x="5" y="21" width="2" height="3" fill="#4ade80" />
      <rect x="24" y="20" width="4" height="5" fill="#152347" />
      <rect x="25" y="21" width="2" height="3" fill="#22c55e" />
    </svg>

    <!-- 19. 울릉도 / 독도 등대 -->
    <svg v-else viewBox="0 0 32 32" class="figurine-svg" shape-rendering="crispEdges" aria-hidden="true">
      <rect x="19" y="4" width="11" height="5" fill="#fef08a" fill-opacity="0.72" />
      <rect x="2" y="4" width="11" height="5" fill="#fef08a" fill-opacity="0.72" />
      <rect x="4" y="27" width="24" height="3" fill="#152347" />
      <rect x="2" y="25" width="28" height="3" fill="#152347" />
      <rect x="3" y="25" width="26" height="2" fill="#38bdf8" />
      <rect x="6" y="25" width="10" height="1" fill="#e0f2fe" />
      <rect x="5" y="27" width="22" height="2" fill="#1d4ed8" />
      <rect x="4" y="18" width="8" height="8" fill="#152347" />
      <rect x="5" y="19" width="6" height="6" fill="#64748b" />
      <rect x="5" y="19" width="3" height="4" fill="#94a3b8" />
      <rect x="12" y="16" width="15" height="10" fill="#152347" />
      <rect x="13" y="17" width="13" height="8" fill="#475569" />
      <rect x="13" y="17" width="7" height="7" fill="#94a3b8" />
      <rect x="15" y="16" width="6" height="2" fill="#4ade80" />
      <rect x="14" y="7" width="7" height="10" fill="#152347" />
      <rect x="15" y="8" width="3" height="9" fill="#ffffff" />
      <rect x="18" y="8" width="2" height="9" fill="#cbd5e1" />
      <rect x="13" y="7" width="9" height="2" fill="#ef4444" />
      <rect x="14" y="3" width="7" height="4" fill="#152347" />
      <rect x="15" y="4" width="5" height="3" fill="#fbbf24" />
      <rect x="16" y="4" width="2" height="2" fill="#fef9c3" />
      <rect x="15" y="2" width="5" height="2" fill="#ef4444" />
      <rect x="16" y="12" width="2" height="3" fill="#1d4ed8" />
    </svg>
  </span>
</template>

<style scoped>
.figurine-root {
  display: inline-grid;
  place-items: center;
  width: 100%;
  height: 100%;
}

.figurine-svg {
  display: block;
  width: 100%;
  height: 100%;
  image-rendering: pixelated;
  filter: drop-shadow(0 3px 0 rgba(21, 35, 71, 0.16));
}
</style>
