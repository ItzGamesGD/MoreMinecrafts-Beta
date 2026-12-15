# 흑요석 천궁 — 엔드 시티: 입력 분석 및 변환 계획 (2026-12-07)

**상태: 분석 자료 전용 (INPUT ANALYSIS ONLY).** 이 문서는 설계 권위(authority)가 아니며 아무것도 승인하지 않는다. 이 구조물이 어느 ST(ST-06~10 후보)에 속하는지, 어디에 배치되는지, 전리품·보스·스포너·몹이 무엇인지는 **오너 미결정**이며, 별도 'ST-06~10 질문' 세션에서 다룬다. 게임 코드, 월드젠 JSON, `src/` 리소스는 변경하지 않았다.

- 입력: `inputs/end_structure_obsidian_sky_palace/` (커밋 `220be3f`)
- 분석·변환 도구: `tools/end-sky-palace/sky_palace_tool.py` (Python 표준 라이브러리만 사용, `src/` 쓰기 거부)
- 권위 경로: `docs/CONTENT_AUTHORITY_INDEX.md` → `docs/STRUCTURE_AUTHORITY_INDEX.md` → 후보 등록부 `docs/STRUCTURE_CANDIDATE_AUTHORITY_2026-10-25.md` (ST-06~10 모두 "Concept only")

재현:

```
python3 -I tools/end-sky-palace/sky_palace_tool.py analyze --json build/end-sky-palace/report.json
python3 -I tools/end-sky-palace/sky_palace_tool.py export --out build/end-sky-palace/tile64 --tile 64
python3 -I tools/end-sky-palace/sky_palace_tool.py verify --out build/end-sky-palace/tile64
```

---

## 1. 두 입력 파일 대조 결과

| 항목 | `.schem` (Sponge v3) | `.structure.json.gz` (schema 1) | 판정 |
|---|---|---|---|
| SHA-256 | `2e9e2f21…a8acf368` | `baef8641…be052e82` | — |
| 이름 | 흑요석 천궁 — 엔드 시티 | 흑요석 천궁 — 엔드 시티 | 동일 |
| 버전 | DataVersion 4671 (1.21.11) | target/edition `java 1.21.11` | 동일 |
| 크기 | 125 × 134 × 114 (W×H×L) = 1,909,500 셀 | 경계 x −62..62, y −46..87, z −57..56 | 동일 |
| Offset | **(−62, −46, −57)** | 최소 모서리 (−62, −46, −57) | 동일 (README의 "−61"은 오타) |
| 비공기 블록 | 162,197 | 162,197 | **위치·상태 완전 일치 (불일치 0)** |
| 공기 | 나머지 전체 (1,747,303) | **명시적 공기 35,174개** (팔레트 8번) | JSON 공기는 모두 schem에서도 공기 |
| 팔레트 | 30개 (air 포함) | 30개 (air 포함) | 동일 집합 |
| 블록 엔티티 | 194개, 전부 `minecraft:banner`, `Data` 비어 있음 | 없음 | 배너 블록 194개와 위치 정확히 일치 |
| 엔티티 | 0 | — | 셜커·엔드 수정·아이템 액자 없음 |

**결론:** 두 파일은 같은 구조물이다. JSON의 블록 수 197,371 = 비공기 162,197 + 명시적 공기 35,174. 명시적 공기는 y −6..69, x −52..53, z −46..56 범위의 **건물 내부 공간**이며, 구조물 내부를 비우는 "carve 목록"으로 쓸 수 있다. JSON에는 배너 블록 엔티티가 없으므로 블록 엔티티는 schem에서 가져와야 한다.

## 2. 팔레트 전체 (블록 상태 포함)

| # | 블록 상태 | 수 |
|---|---|---:|
| 1 | `minecraft:end_stone` | 115,386 |
| 2 | `minecraft:end_stone_bricks` | 16,171 |
| 3 | `minecraft:purpur_block` | 15,898 |
| 4 | `minecraft:obsidian` | 4,678 |
| 5 | `minecraft:purpur_slab[type=bottom,waterlogged=false]` | 1,867 |
| 6 | `minecraft:purple_stained_glass` | 1,351 |
| 7 | `minecraft:purpur_pillar[axis=y]` | 897 |
| 8 | `minecraft:iron_chain[axis=y,waterlogged=false]` | 884 |
| 9 | `minecraft:purpur_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]` | 838 |
| 10 | `minecraft:purpur_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]` | 826 |
| 11 | `minecraft:purpur_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]` | 629 |
| 12 | `minecraft:purpur_pillar[axis=x]` | 623 |
| 13 | `minecraft:purpur_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]` | 591 |
| 14 | `minecraft:lantern[hanging=false,waterlogged=false]` | 422 |
| 15 | `minecraft:lantern[hanging=true,waterlogged=false]` | 382 |
| 16 | `minecraft:end_rod[facing=up]` | 254 |
| 17 | `minecraft:purpur_pillar[axis=z]` | 242 |
| 18 | `minecraft:black_wall_banner[facing=west]` | 26 |
| 19 | `minecraft:purple_wall_banner[facing=west]` | 26 |
| 20 | `minecraft:purple_wall_banner[facing=north]` | 25 |
| 21 | `minecraft:black_wall_banner[facing=north]` | 25 |
| 22 | `minecraft:purple_wall_banner[facing=east]` | 23 |
| 23 | `minecraft:black_wall_banner[facing=east]` | 23 |
| 24 | `minecraft:black_wall_banner[facing=south]` | 23 |
| 25 | `minecraft:purple_wall_banner[facing=south]` | 23 |
| 26 | `minecraft:purpur_stairs[facing=south,half=bottom,shape=outer_left,waterlogged=false]` | 16 |
| 27 | `minecraft:purpur_stairs[facing=south,half=bottom,shape=outer_right,waterlogged=false]` | 16 |
| 28 | `minecraft:purpur_stairs[facing=north,half=bottom,shape=outer_right,waterlogged=false]` | 16 |
| 29 | `minecraft:purpur_stairs[facing=north,half=bottom,shape=outer_left,waterlogged=false]` | 16 |
| 30 | `minecraft:air` | (JSON 명시 35,174) |

계단 모양: straight 2,884 / outer_left 32 / outer_right 32 (inner 없음). 모든 계단·슬래브는 `half/type=bottom`.

범주 합계: 엔드 스톤 115,386 (71%) · 퍼퍼 계열 24,417 · 엔드 스톤 벽돌 16,171 · 흑요석 4,678 · 유리 1,351 · 배너 194.

## 3. 높이별 층 구조 요약 (저작 좌표, y=0은 export 원점)

| 높이 구간 | 블록 | 구성 | 해석 (형태 기반 추정, 설계 아님) |
|---|---:|---|---|
| y −46 … −15 | 62,769 | 엔드 스톤 100% | **부유 섬 하부(역원뿔 뿌리)**. 아래로 갈수록 좁아짐 (최하단 y −46..−39 구간 22×17) |
| y −14 … +1 | 37,332 | 엔드 스톤 대부분, 건축 시작 | 섬 상부 몸체. 건축물 최저점 y −11 (지하/기초부) |
| y +2 … +17 | 24,652 | 엔드 스톤 15,083 + 벽돌·퍼퍼 | 섬 표면(섬 최상단 중앙값 y −6) 및 **1층·기단** |
| y +18 … +41 | 22,010 | 퍼퍼·벽돌·흑요석, 유리, 배너 | **본관 몸체·다리 층** |
| y +42 … +73 | 15,021 | 퍼퍼·벽돌·흑요석 | **탑 상층부** |
| y +74 … +87 | 413 | 퍼퍼 | 첨탑 꼭대기 (x −9..9, z 0 부근) |

평면 구역 (높이 ≥ y 50까지 올라가는 기둥 클러스터, 저작 좌표):

| 구역 | x 범위 | z 범위 | 최고 y | 해석 |
|---|---|---|---:|---|
| 중앙 | −17 … 17 | −14 … 14 | 87 | **본관(천궁 중앙 탑)** |
| 서쪽 | −61 … −31 | −25 … −1 | 73 | 서탑 |
| 동쪽 | 33 … 59 | 1 … 29 | 80 | 동탑 |
| 남쪽 | −23 … 25 | 27 … 33 | 64 | 남측 성벽/회랑 |

공허 위로 돌출된 건축 열(그 열에 엔드 스톤이 전혀 없음) 696개. 큰 묶음은 **다리/돌출부**로 보인다: x 44..54 z −43..−3 y 24..41 (북동), x −49..−38 z 4..32 y −1..43 (서), x −5..16 z 40..44 y 15..27 (남).

## 4. 공기·지지 구조

- 6방향 연결 성분 263개: 본체 160,782 블록 + 작은 분리 묶음 262개 (그중 170개는 대각선으로 본체에 닿음, 92개는 완전히 떠 있음). 대표 유형: 계단 3개 묶음 72개, `end_rod+obsidian×2+slab` 53개, `벽돌+체인+랜턴` 39개, 단일 엔드 스톤 21개.
- 엔드에는 중력 블록이 없어(엔드 스톤·퍼퍼·흑요석 모두 비중력) 떠 있는 묶음이 무너지지는 않는다. 시각적 의도인지는 오너 확인 사항(질문 7).
- **상태 의존 블록 지지 검사: 문제 0건.** 벽 배너 194개 모두 뒤쪽 블록 있음, 매달린 랜턴 382개 모두 위에 블록(체인) 있음, 서 있는 랜턴 422개 모두 아래 블록 있음. 체인 884개(축 y)·엔드 막대 254개(facing up)는 지지 불필요.
- 계단 모양은 저작값 그대로 고정되도록 배치 시 `knownShape=true`가 필요 (ST-01/ST-03 piece와 동일 관례). 아니면 청크 경계에서 이웃 기준으로 재계산된다.
- 침수 가능 블록(랜턴·체인·계단·슬래브)은 모두 `waterlogged=false`. 엔드에 물은 없지만 기존 관례대로 `LiquidSettings.IGNORE_WATERLOGGING` 권장.

## 5. 블록 엔티티

| 종류 | 수 | 내용 |
|---|---:|---|
| 배너 (`minecraft:banner`) | 194 | 패턴·이름 없음 (보라/검정 단색 배너) |
| 상자/통/셜커 상자 | **0** | 전리품 컨테이너 없음 |
| 스포너/시련 스포너 | **0** | 없음 |
| 간판 | **0** | 없음 |
| 엔티티(셜커, 아이템 액자, 엔드 수정 등) | **0** | 없음 |

즉 이 입력은 **순수 건축물**이다. 전리품·보스·스포너·몹은 오너 결정 후 별도로 추가해야 한다.

## 6. 1.21.11 → 26.3 호환성

| 항목 | 판정 | 근거 |
|---|---|---|
| `iron_chain` | 호환 | 1.21.9+의 체인 개명 이후 이름. 저장소의 26.3 템플릿(ST-03 다수)이 이미 `minecraft:iron_chain` 사용 |
| `lantern`, 벽 배너 | 호환 | ST-03 템플릿에 동일 상태(`hanging`, `waterlogged`, `facing`) 존재 |
| 퍼퍼/엔드 스톤/흑요석/유리/엔드 막대 | 위험 낮음 | 오래된 안정 블록; 26.3 실제 레지스트리 확인은 **NOT RUN** (로컬 JDK 25 없음) |
| 템플릿 포맷 | 저장소 관례 사용 | 기존 87개 템플릿 전부 DataVersion 5023, 팔레트 `{id, properties}`, 블록 `{pos, state, nbt}`. 도구는 이 형식으로 출력 |
| 배너 블록 엔티티 | 관례 사용 | ST-03 템플릿과 같은 `nbt: {id: "minecraft:banner"}` (패턴 없음) |
| 게임 로드 검증 | **NOT RUN** | 실제 로드·배치는 GitHub Actions 게임 테스트로만 가능 |

## 7. 저장소 구조물 파이프라인 조사

| 사례 | 방식 | 참고점 |
|---|---|---|
| ST-01 피라미드 | Java `Structure` + `St01AssemblyPiece extends TemplateStructurePiece`, 81×72×81 단일 템플릿 + 보정 piece, `tools/st01-p8c2a/export_assembly.py`로 결정적 NBT 생성 | `knownShape=true`, `IGNORE_WATERLOGGING`, 회전 pivot, 결정적 바이트, `--check` 모드 |
| ST-03 본부 | Java `Structure` + 34개 모듈 `St03AssemblyPiece`, 배치 매니페스트, 지형 보정·기초 채움 | 공기 포함/제외 프로세서 선택, 모듈별 회전 |
| 하늘섬/하늘탑 | **데이터 전용** `minecraft:jigsaw` + `single_pool_element` (`project_start_to_heightmap`, `max_distance_from_center: 80`) + 등록 후처리 | 코드 없이 큰 단일 템플릿 배치 가능 |
| `MoreMinecrafts-Structure-Generator` | 별도 저장소 | 이번 세션 접근 범위 밖이라 **조사 NOT RUN** |

## 8. 변환 경로 제안

### 8.1 .schem/JSON → 바닐라 structure template .nbt

1. 비공기 셀은 schem(=JSON, 동일 검증됨)에서, 블록 엔티티(배너 194)는 schem에서 가져온다.
2. **JSON의 명시적 공기 35,174개만 공기로 기록**하고 나머지 공기는 생략(= structure void). 이렇게 하면 건물 내부는 비워지고, 구조물 바깥 지형은 건드리지 않는다.
3. DataVersion 5023, 저장소 템플릿 형식으로 결정적(gzip mtime 0) 출력, 매니페스트에 SHA-256 기록.
4. `verify`가 다시 읽어 셀 집합·상태·블록 엔티티가 원본과 1:1인지 확인.

로컬 실행 결과 (2026-12-07):

| 분할 | 조각 | 셀 | 블록 엔티티 | 크기(gz) | verify |
|---|---:|---:|---:|---|---|
| 64-타일 (`--tile 64`) | 4 (64/61 × 134 × 64/50) | 197,371 | 194 | 109–165 KB/조각 | **통과 (오류 0)** |
| 단일 (`--tile 128`) | 1 (125 × 134 × 114) | 197,371 | 194 | 573 KB | **통과 (오류 0)** |

출력은 `build/`(git 무시) 아래에만 생성했고 `src/`에는 추가하지 않았다.

### 8.2 크기 한계

- **높이 134:** 엔드 차원 높이 범위는 y 0..255. 저작 y=0을 월드 Y₀에 놓으면 바닥 Y₀−46 ≥ 0, 꼭대기 Y₀+87 ≤ 255 → **Y₀ ∈ [46, 168]**. 외곽 섬 표면(대략 y 50~70대)에 맞추거나 공중에 띄워도 범위 안이다.
- **청크 걸침:** 125 × 114 → 최소 8 × 8 청크, 정렬이 나쁘면 9 × 9 청크. 회전 시 x/z가 바뀐다.
- **구조물 참조 반경:** 시작 청크에서 가장 먼 블록이 약 63 블록(4청크)로, 바닐라 구조물 참조 범위(8청크)와 jigsaw `max_distance_from_center` 상한(128) 안이다.
- **구조 블록 48 제한:** 인게임 구조 블록 저장/불러오기에만 해당. 코드/jigsaw로 로드하는 템플릿에는 해당 없음 (ST-01 81×72×81 선례).

### 8.3 piece 분할 필요성

- 기능상 단일 템플릿으로도 배치 가능 (ST-01 선례).
- 다만 `TemplateStructurePiece`는 청크마다 템플릿 전체 블록 목록을 훑은 뒤 그 청크 상자로 자른다. 단일 조각이면 64~81개 청크 × 197k 셀 처리가 된다. **4~16개 타일로 나누면 청크당 처리량이 크게 줄어든다** (추정; CI 측정 필요). 도구는 `--tile 32/48/64`를 지원한다.
- 의미 단위 분할(본관/서탑/동탑/다리/섬)은 변형·부분 교체 같은 설계 결정이 필요할 때만 의미가 있다 (옵션 C).

### 8.4 배치 후보 (기술적 성질만, 결정 아님)

| 후보 | 기술적 성질 |
|---|---|
| (a) 엔드 외곽 섬 지형 위에 얹기 | 자체 섬(엔드 스톤 11.5만)이 외곽 섬 지형과 겹침 → 지형 높이 검사·겹침 처리 필요. 바닐라 엔드 시티와 같은 바이옴(end_highlands/midlands) 사용 가능 |
| (b) 외곽 공허 영역에 자체 섬째로 띄우기 | 지형 검사 거의 불필요, 결정적 배치 쉬움. 접근 경로(관문·다리·엘리트라)는 설계 사항 |
| (c) 바닐라 엔드 시티 대체/확률 교체 (ST-06 성격) | 바닐라 `end_cities` 구조물 세트 덮어쓰기 또는 혼합 필요, 바닐라 함선·셜커·엘리트라 경로에 영향 |
| (d) 중앙 섬/관문 근처 고정 1개 | 고정 좌표 배치. 월드당 1개 보스장 성격이면 적합 |

### 8.5 월드젠 방식 3안

| 안 | 비용 | 내용 | 장점 | 한계 |
|---|---|---|---|---|
| **A** | 작음 | 데이터 전용 `minecraft:jigsaw` 구조물 + `single_pool_element` 1개(또는 타일 4개를 고정 오프셋 jigsaw로), `structure_set` random_spread, `biomes` 태그, `start_height` 고정 또는 heightmap 투영. Java 코드 없음 | 하늘섬과 같은 방식, 빠름 | 지형 적합성 검사·회전 pivot·`knownShape` 제어 불가(계단 모양 재계산 가능), 전리품·보스 연동은 나중에 코드 필요 |
| **B** | 중간 | ST-01/ST-03형 Java `Structure` + 타일 `TemplateStructurePiece`(knownShape, IGNORE_WATERLOGGING, 결정적 회전), 엔드 전용 적격성 검사(거리·높이·겹침), 결정적 export 스크립트 `--check`, GameTest + CI 배치 프로브 워크플로 | 저장소 기존 파이프라인과 동일, 나중에 상자·보스·스포너 연동 지점 확보 | 코드·CI 작업량 중간 |
| **C** | 큼 | 의미 단위 모듈(본관/탑/다리/섬) 분해 + 매니페스트 기반 변형, 바닐라 엔드 시티/함선과 통합 또는 대체, 지형 융합, 완료 상태 저장(SavedData), 보스 무대·전리품 런타임 | 최대 자유도, ST-06 개편형에 맞음 | 설계 결정이 많이 필요, 장기 작업 |

## 9. 오너 결정 (2026-12-07 갱신)

결정 기록의 권위 위치: [STRUCTURE_AUTHORITY_INDEX — ST-06 Obsidian Sky Palace owner decisions](../STRUCTURE_AUTHORITY_INDEX.md#st-06-obsidian-sky-palace-owner-decisions-2026-12-07). 아래는 요약이다.

| 항목 | 결정 |
|---|---|
| 소속 ST | **ST-06** |
| 바닐라 엔드 시티와의 관계 | **공존** |
| 배치 | **외곽 섬 지형 위**. 작업 범위가 커지면 공허 배치로 축소 (적용 전 오너에게 보고) |
| 희귀도 | **배치 간격 0.65배** → spacing 13 / separation 7 (바닐라 20 / 11) |
| 회전 | **랜덤 (4방향)** |
| 원본 수정 | **원본 유지** (떠 있는 92개 묶음·단색 배너 포함 그대로) |
| 전리품·보스·스포너·몹 | **나중에 추가** (보류). 추가 시 멀티플레이어 인원 비례 보너스 스탯 금지 |
| 월드젠 방식 | **B** (배치 테스트에 클라이언트 시각 캡처 포함) |

## 10. 검증 상태

| 검증 | 결과 |
|---|---|
| 두 입력 대조(블록 수·팔레트·경계·블록 엔티티) | 통과 (로컬 Python) |
| 지지 검사(배너·랜턴) | 통과, 문제 0건 |
| 변환 → 재읽기 1:1 검증 (4조각, 1조각) | 통과 |
| 26.3 게임 로드·배치 | **NOT RUN** — JDK 25 없음, 게임 코드 변경 전이라 CI 대상 없음 |
| 인게임 외형·조명·접근성 | LIVE VALIDATION PENDING |
| `MoreMinecrafts-Structure-Generator` 조사 | NOT RUN — 이번 세션 저장소 범위 밖 |
