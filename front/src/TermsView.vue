<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import OsIcon from './os/OsIcon.vue'

const props = defineProps({
  modal: { type: Boolean, default: false },
  embedded: { type: Boolean, default: false },
  initialTab: { type: String, default: '' },
})
const emit = defineEmits(['close', 'agree', 'update:allAgreed'])
const route = useRoute()

const tab = ref(props.initialTab || (route.query.tab === 'privacy' ? 'privacy' : 'terms'))
const termsChecked = ref(false)
const privacyChecked = ref(false)

const checkedCount = computed(() => Number(termsChecked.value) + Number(privacyChecked.value))
const allAgreed = computed(() => termsChecked.value && privacyChecked.value)

watch(allAgreed, value => {
  emit('update:allAgreed', value)
}, { immediate: true })

watch(() => props.initialTab, value => {
  if (value === 'terms' || value === 'privacy') tab.value = value
})

watch(() => route.query.tab, value => {
  if (!props.modal && (value === 'terms' || value === 'privacy')) tab.value = value
})
</script>

<template>
  <div class="os-app terms-app" :class="{ 'is-modal': modal, 'is-embedded': embedded }">
    <div class="os-tabs terms-tabs" role="tablist" aria-label="필수 약관 선택">
      <button
        type="button"
        role="tab"
        class="os-tab"
        :class="{ 'is-active': tab === 'terms' }"
        :aria-selected="tab === 'terms'"
        @click="tab = 'terms'"
      >
        <OsIcon name="documents" :size="13" />
        <span>서비스 이용약관 (필수)</span>
        <span v-if="termsChecked" class="terms-tab-check" aria-label="동의됨">✓</span>
      </button>
      <button
        type="button"
        role="tab"
        class="os-tab"
        :class="{ 'is-active': tab === 'privacy' }"
        :aria-selected="tab === 'privacy'"
        @click="tab = 'privacy'"
      >
        <OsIcon name="lock" :size="13" />
        <span>개인정보 처리방침 (필수)</span>
        <span v-if="privacyChecked" class="terms-tab-check" aria-label="동의됨">✓</span>
      </button>
    </div>

    <div class="os-content terms-body">
      <article v-if="tab === 'terms'" class="os-panel terms-doc">
        <header class="terms-doc__head">
          <span class="os-kicker">TRIPBIT TERMS OF SERVICE</span>
          <h1>TRIPBIT 서비스 이용약관</h1>
          <p class="os-meta os-mono">시행일자: 2026-01-01 · 버전 v1.0</p>
        </header>

        <section class="terms-section">
          <h2>제1조 (목적)</h2>
          <p>
            본 약관은 TRIPBIT(이하 "서비스")이 제공하는 국내 관광지 탐색, AI 여행 일정 설계, 위치 기반 방문 인증 및
            랜드마크 수집, 여행 기록 및 커뮤니티 서비스의 이용 조건과 절차, 회원과 서비스 간의 권리·의무 및 책임 사항을
            규정함을 목적으로 합니다.
          </p>
        </section>

        <section class="terms-section">
          <h2>제2조 (회원가입 및 계정 관리)</h2>
          <ol>
            <li>회원은 본 약관과 개인정보 처리방침에 동의하고, 아이디·이메일·닉네임 등 필수 정보를 정확하게 입력하여 가입을 신청합니다.</li>
            <li>아이디, 이메일, 닉네임은 중복 사용할 수 없으며, 타인의 정보를 도용하거나 허위 정보를 입력해서는 안 됩니다.</li>
            <li>회원은 자신의 계정 정보와 비밀번호를 안전하게 관리할 책임이 있으며, 제3자에게 양도하거나 대여할 수 없습니다.</li>
          </ol>
        </section>

        <section class="terms-section">
          <h2>제3조 (제공 서비스의 내용)</h2>
          <ol>
            <li><strong>관광지 탐색 및 찜하기:</strong> 공공 관광 데이터(한국관광공사 TourAPI 등)를 기반으로 지역·유형별 관광지 정보, 지도 위치, 찜 목록을 제공합니다.</li>
            <li><strong>AI 여행 플래너:</strong> 회원이 입력한 여행 조건과 취향을 바탕으로 AI가 일정 제안을 생성하며, 회원의 승인 시 개인 여행 일정으로 저장됩니다.</li>
            <li><strong>방문 인증 및 수집품 보관함:</strong> 회원의 위치 확인을 통해 관광지 방문을 인증하고, 대표 랜드마크 수집품을 보관함에 모아 확인할 수 있습니다.</li>
            <li><strong>커뮤니티 및 여행 기록:</strong> 여행 일지, 사진, 후기, 코스 추천, 핫플레이스 정보를 작성·공유할 수 있습니다.</li>
          </ol>
        </section>

        <section class="terms-section">
          <h2>제4조 (회원의 의무 및 게시물 관리)</h2>
          <ol>
            <li>회원은 관계 법령, 본 약관, 서비스 이용 안내 및 공지사항을 준수해야 합니다.</li>
            <li>타인의 명예를 훼손하거나 저작권을 침해하는 게시물, 허위 방문 인증 시도, 광고·스팸성 게시물 또는 서비스 운영을 방해하는 행위는 금지됩니다.</li>
            <li>운영 정책을 위반한 게시물은 사전 통지 없이 숨김 처리되거나 삭제될 수 있습니다.</li>
          </ol>
        </section>

        <section class="terms-section">
          <h2>제5조 (AI 생성 정보 및 외부 데이터에 대한 안내)</h2>
          <p>
            AI 여행 플래너 및 챗봇이 제안하는 일정, 이동 동선, 날씨·관광 정보는 참고용으로 제공됩니다. 실제 운영 시간,
            휴무일, 요금 및 기상 상황은 현지 사정에 따라 달라질 수 있으므로 방문 전 공식 안내를 확인해 주세요.
          </p>
        </section>

        <section class="terms-section">
          <h2>제6조 (회원 탈퇴 및 서비스 이용 제한)</h2>
          <p>
            회원은 언제든지 [제어판 · 내 계정] 메뉴에서 회원 탈퇴를 요청할 수 있으며, 서비스는 관련 법령 및 개인정보
            처리방침에 따라 회원 정보를 지체 없이 처리합니다.
          </p>
        </section>

        <div class="terms-agree-box" :class="{ 'is-checked': termsChecked }">
          <label class="os-check terms-agree-check">
            <input v-model="termsChecked" type="checkbox">
            <span>[필수] 서비스 이용약관 내용을 확인했으며 이에 동의합니다.</span>
          </label>
          <button
            v-if="termsChecked && !privacyChecked"
            type="button"
            class="os-btn os-btn--sm"
            @click="tab = 'privacy'"
          >
            개인정보 처리방침 보기 →
          </button>
        </div>
      </article>

      <article v-else class="os-panel terms-doc">
        <header class="terms-doc__head">
          <span class="os-kicker">TRIPBIT PRIVACY POLICY</span>
          <h1>TRIPBIT 개인정보 처리방침</h1>
          <p class="os-meta os-mono">시행일자: 2026-01-01 · 버전 v1.0</p>
        </header>

        <section class="terms-section">
          <h2>1. 수집하는 개인정보 항목</h2>
          <ul>
            <li><strong>회원가입(필수):</strong> 아이디, 비밀번호(암호화 저장), 이메일 주소, 닉네임</li>
            <li><strong>소셜 로그인 연동 시:</strong> 소셜 제공자 식별자, 이메일, 닉네임(동의 범위 내)</li>
            <li><strong>서비스 이용 과정에서 생성·수집되는 정보:</strong> 여행 취향 설정, 저장한 여행 일정·경비, 북마크, 커뮤니티 게시글·댓글, 방문 인증 시 일회성 위치 좌표(위도·경도·정확도)</li>
          </ul>
        </section>

        <section class="terms-section">
          <h2>2. 개인정보의 수집 및 이용 목적</h2>
          <ol>
            <li>회원 식별, 중복 가입 방지, 본인 확인 및 비밀번호 재설정 등 계정 관리</li>
            <li>맞춤형 관광지 추천 및 AI 여행 일정 생성·수정 기능 제공</li>
            <li>관광지 방문 인증 확인 및 랜드마크 수집 보상 지급</li>
            <li>공지사항 전달, 서비스 알림 발송, 부정 이용 방지 및 서비스 품질 개선</li>
          </ol>
        </section>

        <section class="terms-section">
          <h2>3. 개인정보의 보유 및 이용 기간</h2>
          <p>
            원칙적으로 개인정보 수집 및 이용 목적이 달성되거나 회원이 탈퇴를 요청한 경우 지체 없이 해당 정보를 파기합니다.
            단, 관계 법령에 따라 보존이 필요한 경우 해당 법령에서 정한 기간 동안 안전하게 보관합니다.
          </p>
        </section>

        <section class="terms-section">
          <h2>4. 개인정보의 제3자 제공 및 처리 위탁</h2>
          <p>
            서비스는 회원의 동의 없이 개인정보를 외부에 제공하지 않습니다. 지도 표시(카카오맵), 관광·날씨 정보 조회 및
            이메일 발송 등 기능 수행을 위해 필요한 최소한의 정보만 안전한 암호화 통신으로 처리합니다.
          </p>
        </section>

        <section class="terms-section">
          <h2>5. 이용자의 권리와 행사 방법</h2>
          <p>
            회원은 언제든지 [제어판 · 내 계정]에서 자신의 개인정보(닉네임, 프로필, 여행 취향 등)를 열람·수정하거나
            회원 탈퇴를 통해 개인정보 처리 정지 및 삭제를 요청할 수 있습니다.
          </p>
        </section>

        <div class="terms-agree-box" :class="{ 'is-checked': privacyChecked }">
          <label class="os-check terms-agree-check">
            <input v-model="privacyChecked" type="checkbox">
            <span>[필수] 개인정보 처리방침 내용을 확인했으며 이에 동의합니다.</span>
          </label>
          <button
            v-if="privacyChecked && !termsChecked"
            type="button"
            class="os-btn os-btn--sm"
            @click="tab = 'terms'"
          >
            서비스 이용약관 보기 →
          </button>
        </div>
      </article>
    </div>

    <footer v-if="!embedded" class="os-statusbar terms-footer">
      <span class="os-meta">
        {{ allAgreed ? '필수 약관 2건 모두 동의 완료 (2/2)' : `각 약관 하단에서 모두 동의해 주세요 (${checkedCount}/2)` }}
      </span>
      <div class="terms-footer__actions">
        <button
          v-if="modal"
          type="button"
          class="os-btn os-btn--primary os-btn--sm"
          :disabled="!allAgreed"
          @click="emit('agree')"
        >
          <OsIcon name="check" :size="13" />
          <span>동의합니다</span>
        </button>
        <button v-if="modal" type="button" class="os-btn os-btn--sm" @click="emit('close')">닫기</button>
        <RouterLink v-else class="os-btn os-btn--sm" to="/signup">회원가입으로 돌아가기</RouterLink>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.terms-app {
  background: var(--os-paper);
}

.terms-app.is-modal {
  max-height: min(82vh, 660px);
}

.terms-app.is-embedded {
  max-height: min(44vh, 320px);
  border: 1px solid var(--os-line);
  border-radius: var(--os-radius);
  overflow: hidden;
}

.terms-app.is-embedded .terms-body {
  padding: 10px 12px;
}

.terms-app.is-embedded .terms-doc {
  padding: 12px 14px;
  gap: 10px;
}

.terms-app.is-embedded .terms-doc__head h1 {
  font-size: var(--os-text-md);
}

.terms-tabs {
  padding-top: 8px;
  background: var(--os-sky-50);
  flex: none;
}

.terms-body {
  display: grid;
  gap: 12px;
  padding: 14px 16px;
  overflow: auto;
}

.terms-doc {
  display: grid;
  gap: 14px;
  padding: 16px 18px;
}

.terms-doc__head {
  display: grid;
  gap: 4px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--os-line);
}

.terms-doc__head h1 {
  font-size: var(--os-text-xl);
  color: var(--os-ink);
}

.terms-section {
  display: grid;
  gap: 6px;
}

.terms-section h2 {
  font-size: var(--os-text-md);
  color: var(--os-blue-700);
}

.terms-section p,
.terms-section li {
  font-size: var(--os-text-sm);
  color: var(--os-ink-2);
  line-height: 1.65;
}

.terms-section ol,
.terms-section ul {
  padding-left: 18px;
  display: grid;
  gap: 4px;
}

.terms-footer {
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.terms-footer__actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.terms-tab-check {
  display: inline-grid;
  place-items: center;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #22a055;
  color: #ffffff;
  font-size: 10px;
  font-weight: 800;
  line-height: 1;
}

.terms-agree-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 6px;
  padding: 12px 14px;
  border: 1.5px solid var(--os-line-strong);
  border-radius: var(--os-radius);
  background: var(--os-sky-50);
  transition: background var(--os-fast), border-color var(--os-fast);
}

.terms-agree-box.is-checked {
  border-color: #6cc485;
  background: var(--os-grass-soft);
}

.terms-agree-check {
  font-weight: 700;
  color: var(--os-ink);
}
</style>
