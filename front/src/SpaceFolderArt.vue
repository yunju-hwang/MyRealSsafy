<script setup>
import { useId } from 'vue'

defineProps({
  motif: { type: String, required: true },
  theme: { type: String, default: 'desktop' },
})

const uid = useId()
const clipId = `folder-clip-${uid}`
const backGradId = `folder-back-${uid}`
const rimGradId = `folder-rim-${uid}`
</script>

<template>
  <span class="desktop-folder-art" :class="['has-' + motif, 'theme-' + theme]" aria-hidden="true">
    <svg class="desktop-folder-back" viewBox="0 0 168 144" fill="none" aria-hidden="true">
      <defs>
        <clipPath :id="clipId">
          <path d="M18 6H58C64.5 6 68.5 9.5 72.5 14.8C76.2 19.6 79.6 22 86 22H150C158.8 22 166 29.2 166 38V124C166 132.8 158.8 140 150 140H18C9.2 140 2 132.8 2 124V22C2 13.2 9.2 6 18 6Z"/>
        </clipPath>
        <linearGradient :id="backGradId" x1="12" y1="6" x2="156" y2="140" gradientUnits="userSpaceOnUse">
          <template v-if="theme === 'desktop'">
            <stop offset="0" stop-color="var(--or-top)"/>
            <stop offset="0.52" stop-color="var(--or-mid)"/>
            <stop offset="1" stop-color="var(--or-deep)"/>
          </template>
          <template v-else>
            <stop offset="0" stop-color="var(--bb-top)"/>
            <stop offset="0.52" stop-color="var(--bb-mid)"/>
            <stop offset="1" stop-color="var(--bb-deep)"/>
          </template>
        </linearGradient>
        <linearGradient :id="rimGradId" x1="2" y1="6" x2="166" y2="140" gradientUnits="userSpaceOnUse">
          <template v-if="theme === 'desktop'">
            <stop offset="0" stop-color="#dce8f8" stop-opacity="0.85"/>
            <stop offset="0.52" stop-color="#9ad0ff" stop-opacity="0.64"/>
            <stop offset="1" stop-color="#3b82f6" stop-opacity="0.55"/>
          </template>
          <template v-else>
            <stop offset="0" stop-color="#dfece9" stop-opacity="0.82"/>
            <stop offset="0.52" stop-color="#8be1cd" stop-opacity="0.66"/>
            <stop offset="1" stop-color="#14b89c" stop-opacity="0.55"/>
          </template>
        </linearGradient>
      </defs>

      <g :clip-path="`url(#${clipId})`">
        <rect x="0" y="0" width="168" height="144" :fill="`url(#${backGradId})`"/>
        <rect x="13" y="25" width="142" height="22" rx="7" fill="#ffffff" fill-opacity="0.58"/>
        <ellipse cx="128" cy="112" rx="84" ry="54" fill="#ffffff" fill-opacity="0.18"/>
      </g>

      <path
        d="M18 6H58C64.5 6 68.5 9.5 72.5 14.8C76.2 19.6 79.6 22 86 22H150C158.8 22 166 29.2 166 38V124C166 132.8 158.8 140 150 140H18C9.2 140 2 132.8 2 124V22C2 13.2 9.2 6 18 6Z"
        :stroke="`url(#${rimGradId})`"
        stroke-width="1.3"
      />
    </svg>

    <span class="desktop-folder-pocket"></span>
  </span>
</template>

<style scoped>
.desktop-folder-art {
  --or-top: rgba(255, 255, 255, 0.94);
  --or-mid: rgba(255, 240, 222, 0.78);
  --or-deep: rgba(255, 206, 158, 0.72);
  --pocket-top: rgba(255, 255, 255, 0.9);
  --pocket-mid: rgba(255, 238, 218, 0.72);
  --pocket-bottom: rgba(255, 202, 152, 0.74);
  --pocket-border: rgba(255, 255, 255, 0.85);
  position: relative;
  isolation: isolate;
  display: block;
  width: min(100%, 162px);
  aspect-ratio: 168 / 144;
  filter: none;
  transition: transform 0.26s cubic-bezier(0.22, 1, 0.36, 1);
}

.desktop-folder-back {
  display: block;
  width: 100%;
  height: 100%;
}

.desktop-folder-pocket {
  position: absolute;
  left: 1.2%;
  right: 1.2%;
  top: 24%;
  bottom: 2.8%;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 14px 14px 16px 16px;
  border: 1px solid var(--pocket-border);
  border-top-color: rgba(255, 255, 255, 0.78);
  background: linear-gradient(
    158deg,
    var(--pocket-top) 0%,
    var(--pocket-mid) 46%,
    var(--pocket-bottom) 100%
  );
  backdrop-filter: blur(10px) saturate(145%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.65),
    inset 0 -10px 20px rgba(24, 42, 88, 0.14);
}

.desktop-folder-pocket::before {
  content: '';
  position: absolute;
  top: 12px;
  left: 16%;
  right: 16%;
  height: 2px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.46);
}

.desktop-folder-pocket::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: linear-gradient(
    130deg,
    rgba(255, 255, 255, 0.28) 0%,
    rgba(255, 255, 255, 0.04) 44%,
    rgba(255, 240, 224, 0.14) 100%
  );
}

/* My desktop Outer Folders: Crisp White -> Progressive Baby Blue Gradient */
.has-planet {
  --or-top: #ffffff;
  --or-mid: #e6f4ff;
  --or-deep: #bce0ff;
  --pocket-top: rgba(255, 255, 255, 0.94);
  --pocket-mid: rgba(234, 246, 255, 0.84);
  --pocket-bottom: rgba(190, 226, 255, 0.84);
  --pocket-border: rgba(162, 210, 250, 0.82);
}

.has-star {
  --or-top: #d4ecff;
  --or-mid: #a4d5ff;
  --or-deep: #76bafa;
  --pocket-top: rgba(224, 243, 255, 0.86);
  --pocket-mid: rgba(168, 216, 255, 0.78);
  --pocket-bottom: rgba(122, 188, 250, 0.82);
  --pocket-border: rgba(186, 224, 255, 0.86);
}

.has-orbit {
  --or-top: #c6e4ff;
  --or-mid: #8ac4fc;
  --or-deep: #4e98ea;
  --pocket-top: rgba(206, 234, 255, 0.88);
  --pocket-mid: rgba(136, 198, 252, 0.8);
  --pocket-bottom: rgba(82, 154, 236, 0.84);
  --pocket-border: rgba(176, 218, 255, 0.84);
}

.has-constellation {
  --or-top: #a6d5ff;
  --or-mid: #5ca5ef;
  --or-deep: #2a71ce;
  --pocket-top: rgba(182, 224, 255, 0.88);
  --pocket-mid: rgba(96, 168, 242, 0.82);
  --pocket-bottom: rgba(44, 114, 208, 0.88);
  --pocket-border: rgba(154, 208, 255, 0.84);
}

/* Inside '내 여행' Subfolders: Pure White -> Progressive Mint Gradient */
.theme-all {
  --bb-top: #ffffff;
  --bb-mid: #e6faf5;
  --bb-deep: #bdf2e4;
  --pocket-top: rgba(255, 255, 255, 0.96);
  --pocket-mid: rgba(232, 250, 245, 0.88);
  --pocket-bottom: rgba(190, 242, 228, 0.86);
  --pocket-border: rgba(134, 224, 202, 0.74);
}

.theme-upcoming {
  --bb-top: #e8fbf6;
  --bb-mid: #b4efe0;
  --bb-deep: #74e0c6;
  --pocket-top: rgba(234, 251, 247, 0.92);
  --pocket-mid: rgba(180, 239, 224, 0.86);
  --pocket-bottom: rgba(116, 224, 198, 0.88);
  --pocket-border: rgba(146, 232, 210, 0.88);
}

.theme-undated {
  --bb-top: #c8f5ea;
  --bb-mid: #7ee3ca;
  --bb-deep: #39cbb0;
  --pocket-top: rgba(202, 245, 234, 0.92);
  --pocket-mid: rgba(126, 227, 202, 0.86);
  --pocket-bottom: rgba(58, 203, 176, 0.88);
  --pocket-border: rgba(118, 224, 198, 0.88);
}

.theme-complete {
  --bb-top: #9decdb;
  --bb-mid: #4cd3b7;
  --bb-deep: #14b89c;
  --pocket-top: rgba(162, 236, 220, 0.92);
  --pocket-mid: rgba(76, 211, 183, 0.88);
  --pocket-bottom: rgba(20, 184, 156, 0.92);
  --pocket-border: rgba(102, 220, 196, 0.88);
}
</style>
