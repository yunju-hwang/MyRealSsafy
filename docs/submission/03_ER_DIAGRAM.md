# 03. TRIPBIT ER Diagram

[제출 문서 목록](README.md) · [메인 README](../../README.md)

## ER Diagram 열기

**[TRIPBIT ERDCloud 다이어그램](https://www.erdcloud.com/d/E7kjWHZt7FMqMMwXk)**

| 항목 | 내용 |
|---|---|
| 설계 도구 | ERDCloud |
| DBMS | MySQL |
| 원본 스키마 기준 | 테이블 42개 · 컬럼 327개 · 외래키 67개 |
| 전체 스키마 | [schema.sql](../database/schema.sql) |
| ERDCloud 가져오기 | [tripbit-erdcloud.sql](../database/tripbit-erdcloud.sql) |
| ERD 이미지·PDF 내보내기 링크 | |

## 확인 순서

1. ERDCloud 링크에서 전체 테이블 배치와 관계를 확인합니다.
2. 회원·관광지·여행 계획·AI·수집품·커뮤니티 영역으로 나누어 확인합니다.
3. 타입·복합키·외래키·제약조건은 원본 스키마와 비교합니다.

외래키가 선언되지 않은 논리 연결을 DB 관계로 임의 추가하지 않습니다. Redis의 로그인 세션·임시 인증 상태는 관계형 테이블이 아니므로 ERD에서 제외합니다.

## 재가져오기

프로젝트 루트의 Windows PowerShell에서 실행하면 가져오기 SQL 전체가 클립보드에 복사됩니다.

```powershell
Get-Content -Raw -Encoding UTF8 .\docs\database\tripbit-erdcloud.sql | Set-Clipboard
```

ERDCloud의 MySQL SQL/DDL 가져오기에 붙여 넣습니다. 가져오기용 파일은 데이터 INSERT 없이 테이블·키 관계만 포함하고, 실제 DB 초기화에는 schema.sql을 사용합니다.
