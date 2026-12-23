# TRIPBIT 외부 데이터 및 음원 출처

[메인 README](../README.md)

관광지는 한국관광공사 TourAPI와 중심 관광지 API, 교통은 TAGO, 지도·장소 검색은 카카오, AI는 GMS 연동을 사용한다. 각 제공자의 승인·표시·활용 조건을 따른다.

## 음원 출처 기록

아래는 프로젝트에 보관하던 음원 출처·라이선스 기록이다. 정리 작업에서 에셋 파일이나 라이선스를 변경하지 않았다.

TRIPBIT OS의 배경음악(BGM)과 인터랙션 효과음(SFX)에 사용된 모든 음원은 **CC0 1.0 Universal (Public Domain Dedication)** 라이선스가 확인된 무료 음원이며, 상업적 이용, 수정 및 재배포가 허용됩니다.

모든 음원은 외부 스트리밍 링크가 아닌 로컬 정적 에셋(`front/public/audio/`)으로 직접 다운로드하여 포함하였습니다.

---

### 1. 배경음악 (BGM)

모던 레트로 데스크톱, 평화롭고 잔잔한 동물의 숲 감성(차분한 전자음·보사노바 그루브·로파이), 장시간 청취에 부담 없는 몽환적 신스 분위기에 맞춰 4곡을 선정했습니다. 기본 재생 트랙은 **Cozy Island Bossa**이며, 홈 화면의 **TRIPBIT AUDIO · PLAYER**에서 트랙을 전환하거나 정지/재생할 수 있습니다.

| 트랙명 (표시명) | 원본 제목 | 제작자 (Author) | 라이선스 | 출처 URL | 저장 경로 | 콘셉트 및 용도 |
|---|---|---|---|---|---|---|
| **Cozy Island Bossa** *(기본 BGM)* | Bossa Nova (8bit Bossa) | **Joth** | **CC0 1.0 Universal** (Public Domain) | https://opengameart.org/content/bossa-nova | `front/public/audio/bgm/cozy-bossa-loop.mp3` | 차분하면서도 전기 신스 느낌과 둠칫둠칫 경쾌한 그루브가 어우러진 평화로운 동물의 숲 감성 보사노바 루프 |
| **Peaceful Breeze Lo-Fi** | First Snow (Lo-Fi and Chill Collection) | **HoliznaCC0 (Holizna)** | **CC0 1.0 Universal** (Public Domain) | https://opengameart.org/content/lo-fi-and-chill-collection | `front/public/audio/bgm/peaceful-lofi-breeze.mp3` | 따뜻하고 잔잔한 일렉트릭 키·부드러운 리듬의 힐링 로파이 트랙 |
| **Dreamy Horizon** | Feel good slow ambient track with a beat | **annandistance** | **CC0 1.0 Universal** (Public Domain) | https://opengameart.org/content/feel-good-slow-ambient-track-with-a-beat | `front/public/audio/bgm/dreamy-ambient-beat.mp3` | 장시간 듣기 편안한 느긋한 앰비언트 신스 & 부드러운 비트 |
| **Our Expanse** | Our expanse (Loop Version) | **Bobjt** | **CC0 1.0 Universal** (Public Domain) | https://opengameart.org/content/our-expanse | `front/public/audio/bgm/our-expanse.mp3` | 우주 유영·설레는 모험 감성의 몽환적인 신스 전자음 루프 |

---

### 2. 인터랙션 효과음 (UI SFX)

버튼 클릭, 독/네비게이션 선택, 창·런처 열기/닫기, 오디오 플레이어 조작, 픽셀 펫(고양이·유령) 클릭 등에 적용된 UI 효과음입니다.

- **음원 팩:** Kenney — Interface Sounds
- **제작자 (Author):** **Kenney Vleugels (Kenney.nl)**
- **라이선스:** **CC0 1.0 Universal (Public Domain)**
- **출처 URL:**
  - 공식 페이지: https://kenney.nl/assets/interface-sounds
  - 배포 미러 (다운로드 원본): https://github.com/Calinou/kenney-interface-sounds

| 로컬 파일명 | 원본 파일명 | 적용 인터랙션 | 저장 경로 |
|---|---|---|---|
| `click.wav` | `click_002.wav` | 일반 버튼 클릭 피드백 | `front/public/audio/sfx/click.wav` |
| `select.wav` | `select_004.wav` | 상단 메뉴, 독 아이콘, 런처 앱, 폴더 선택, BGM 트랙 전환 | `front/public/audio/sfx/select.wav` |
| `open.wav` | `open_002.wav` | TRIPBIT OS 프로그램 런처 열기 | `front/public/audio/sfx/open.wav` |
| `close.wav` | `close_002.wav` | 창 닫기, 팝업 닫기, 런처 닫기 | `front/public/audio/sfx/close.wav` |
| `toggle.wav` | `toggle_002.wav` | BGM 재생/정지 토글 | `front/public/audio/sfx/toggle.wav` |
| `glass.wav` | `glass_001.wav` | 오디오 파형 바 조작 완료, 오로라/프리즘 모드 전환, 배경 테마 변경, 찜 스타 버튼 | `front/public/audio/sfx/glass.wav` |
| `pluck.wav` | `pluck_001.wav` | 데스크톱 픽셀 고양이·유령 클릭 인터랙션 | `front/public/audio/sfx/pluck.wav` |

---

### 3. 라이선스 요약 (CC0 1.0 Universal)

- **상업적 이용:** 허용
- **수정 및 2차 창작:** 허용
- **재배포:** 허용
- **저작자 표시 의무:** 법적 의무 없음 (단, 출처 및 제작자 존중을 위해 본 문서에 명시)
- **참고 링크:** https://creativecommons.org/publicdomain/zero/1.0/
