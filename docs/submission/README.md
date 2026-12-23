# TRIPBIT 제출 산출물

[메인 README](../../README.md) · [실행 서비스](https://tripbit.duckdns.org)

평가 항목 순서대로 아래 문서를 확인할 수 있습니다. 요구사항 ID, 기능·화면 흐름, DB 관계, 작업 일정과 시각 설계를 구분했습니다.

| 순서 | 제출 항목 | 문서·원본 | 현재 자료 |
|---|---|---|---|
| 01 | 요구사항 정의서 | **[Excel 제출 파일](01_REQUIREMENTS.xlsx)** · [명세 원본](01_REQUIREMENTS.md) | 3개 시트 · 요구사항 ID 443개 일치·누락/중복 없음 |
| 02 | Use-Case Diagram | [02_USE_CASE_DIAGRAM.md](02_USE_CASE_DIAGRAM.md) | 전체 기능 관계 요약·영역별 다이어그램·정상/예외 흐름 |
| 03 | ER Diagram | [03_ER_DIAGRAM.md](03_ER_DIAGRAM.md) · [ERDCloud](https://www.erdcloud.com/d/E7kjWHZt7FMqMMwXk) | 공유 ERD와 원본 SQL 연결 |
| 04 | WBS | [04_WBS.md](04_WBS.md) | 작업·담당 역할·기간·선행 작업·완료 기준 |
| 05 | 간트 차트 | [05_GANTT_CHART.md](05_GANTT_CHART.md) | WBS 일정 시각화 |
| 06 | 화면설계서 | [06_SCREEN_DESIGN.md](06_SCREEN_DESIGN.md) | 코드 기준 화면 정의 초안 · Figma/캡처 링크는 빈칸 |

## 외부 제출 자료

| 항목 | 주소 |
|---|---|
| 요구사항 Google Sheets | |
| 요구사항 Excel | [01_REQUIREMENTS.xlsx](01_REQUIREMENTS.xlsx) |
| ER Diagram | https://www.erdcloud.com/d/E7kjWHZt7FMqMMwXk |
| 화면설계 Figma | |
| 화면설계 PDF·캡처 | |

빈칸은 아직 제공되지 않은 자료입니다. 별도 파일을 완성한 것으로 표시하지 않습니다. 요구사항·설계 문서의 존재와 실제 기능 검증 완료는 구분하며 검증 범위는 [테스트 문서](../TESTING.md)를 참고합니다.

요구사항 Excel의 현황 수식은 최종 제출 전에 Excel 또는 Google Sheets에서 재계산·저장해 확인합니다. 현재 파일의 수식 캐시에는 계산 결과가 저장되어 있지 않습니다.

## 개발 참고 문서

| 문서 | 용도 |
|---|---|
| [기능 명세서](../functional-spec.md) | 입력·처리·결과·정책 |
| [시스템 설계](../ARCHITECTURE.md) | 시스템 아키텍처·인증·AI·보안 |
| [API 명세](../api/API_SPEC.md) | 경로·요청·응답·연동 |
| [개발 환경](../DEVELOPMENT.md) | 로컬 실행·데이터 수집 |
| [배포·운영](../DEPLOYMENT.md) | AWS·Nginx·HTTPS·환경변수 |
| [DB 스키마](../database/schema.sql) | 테이블·키·제약 원본 |

```
docs/submission/
├── README.md
├── 01_REQUIREMENTS.md
├── 01_REQUIREMENTS.xlsx
├── 02_USE_CASE_DIAGRAM.md
├── 03_ER_DIAGRAM.md
├── 04_WBS.md
├── 05_GANTT_CHART.md
└── 06_SCREEN_DESIGN.md
```
