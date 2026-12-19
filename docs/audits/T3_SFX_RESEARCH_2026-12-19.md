# T3 SFX 조사 (2026-12-19)

> **상태:** 조사 자료이며 **설계 권위가 아닙니다.** 이 문서는 아무것도 결정하지 않습니다. 무기 동작과 수치는 `docs/design/T3_WEAPONS_DESIGN_2026-12-13.md`를 따르고, VFX/SFX는 그 문서 머리말에 따라 `[PROVISIONAL]`입니다.
> **오너 결정(설계서 §1.5, 2026-12-16):** T3 소리도 VFX 큐처럼 최종 소리로 갈아끼울 수 있는 연결점(SFX swap hook)을 둡니다. 스킬 판정과 타이밍은 바꾸지 않습니다. 연결점은 **아직 구현되지 않았고**, 이 문서도 구현하지 않습니다.
> **근거:** `main` `0911addd`(PR #391 병합 시점)의 `special/t3/*.java`를 직접 읽었습니다. 바닐라 동작은 MC 26.3 `SoundEvent`·`ServerLevel` 바이트코드(`javap`)로 확인했습니다.
> **짝 VFX 문서:** `docs/audits/T3_VFX_PRE_INSERTION_RESEARCH_2026-12-16.md`.

## 1. 현재 소리 목록 (코드에서 직접 읽음)

- 모든 T3 소리는 서버에서 `level.playSound(null, x, y, z, SoundEvent, SoundSource.PLAYERS, 음량, 음높이)`로 냅니다. 첫 인자가 `null`이라 **시전자를 포함해 근처 모든 플레이어에게** 갑니다.
- 배치 1·2(화염 도끼, 뇌신의 도끼, 솔라리스, 타나토스, 월야잔광)는 스킬 메서드 안에서 직접 부릅니다. 배치 3(포세이돈의 창, 빙결검)은 무기별 내부 클래스 `Sounds`에 모아 두고 스킬 코드가 그 메서드를 부릅니다.
- 쓰는 소리는 모두 바닐라 `SoundEvents`입니다. 모드 전용 `SoundEvent`, `sounds.json`, `.ogg`, 자막 키는 저장소에 **하나도 없습니다**.
- 커스텀 반복음(루프)은 없습니다. 모든 소리는 한 번 재생입니다. 매 틱 반복하는 소리도 없습니다(월야 강하 참격은 참격 수만큼, 뇌신 전선은 단계마다 한 번).
- GameTest와 클라이언트 캡처(`T3ClientInGameTest`, `capture.sh`)는 소리를 확인하지 않습니다(`src/gametest`에 `playSound`·`SoundEvents` 참조 없음). 캡처 영상에는 소리가 녹음되지 않습니다(ffmpeg `x11grab`, 오디오 입력 없음).

표의 "코드 위치"는 `playSound`가 있는 줄입니다. 배치 3은 `Sounds` 메서드 정의 줄과 호출 줄을 함께 적었습니다. 경로 접두사 `src/main/java/dev/itzgamesgd/moreminecrafts/special/t3/`는 생략했습니다. 한 순간에 소리가 두 개 겹치면 두 행으로 적었습니다.

### 1.1 화염 도끼 (5건)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `지각 분쇄` | 점프 크리티컬 착탄 | `ANVIL_LAND` | 1.2 / 0.5 | `FlameAxeItem.java:126` | `T3_FLAME_AXE_GROUND_SPLIT` |
| 패시브 `지각 분쇄` | 같은 순간(겹침) | `GENERIC_EXPLODE` | 0.8 / 0.6 | `FlameAxeItem.java:127` | `T3_FLAME_AXE_GROUND_SPLIT` |
| 우클릭 `화염 파도` | 차징 해제, 파도 출발 | `FIRECHARGE_USE` | 1.2 / 0.6 | `FlameAxeItem.java:145` | `T3_FLAME_AXE_WAVE_FRONT`, `_WAVE_EMBERS` |
| F `분출하는 불기둥` | 시전(예고 시작) | `BLAZE_SHOOT` | 1.0 / 0.6 | `FlameAxeItem.java:203` | `T3_FLAME_AXE_PILLAR_TELEGRAPH` |
| F `분출하는 불기둥` | 불기둥 하나 분출(대상마다) | `FIRECHARGE_USE` | 1.0 / 0.8 | `FlameAxeItem.java:234` | `T3_FLAME_AXE_PILLAR` |

### 1.2 뇌신의 도끼 (4건)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `체인 라이트닝` | 체인 전파 | `LIGHTNING_BOLT_IMPACT` | 0.6 / 1.6 | `ThunderGodsAxeItem.java:121` | `T3_THUNDER_CHAIN` |
| 우클릭 `뇌신격` | 차징 해제, 전선 출발 | `TRIDENT_THUNDER` | 1.0 / 1.2 | `ThunderGodsAxeItem.java:167` | `T3_THUNDER_STRIKE_FRONT` |
| 우클릭 `뇌신격` | 전선 단계마다 낙뢰 | `LIGHTNING_BOLT_IMPACT` | 0.8 / 1.0 + 단계×0.1 | `ThunderGodsAxeItem.java:192` | `T3_THUNDER_STRIKE_BOLT` |
| F `천뢰폭발` | 시전 | `TRIDENT_THUNDER` | 1.1 / 0.85 | `ThunderGodsAxeItem.java:218` | `T3_THUNDER_BURST_CAST`, `_BURST_BOLT` |

### 1.3 성검 · 솔라리스 (5건)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `빛의 강타` | 빛기둥 솟음 | `AMETHYST_BLOCK_CHIME` | 1.0 / 1.7 | `SolarisItem.java:109` | `T3_SOLARIS_LIGHT_PILLAR` |
| 우클릭 `일점` | 시전(대상 위 예고) | `BEACON_ACTIVATE` | 0.8 / 1.6 | `SolarisItem.java:127` | `T3_SOLARIS_ONE_POINT_TELEGRAPH` |
| 우클릭 `일점` | 성검 착탄 | `ANVIL_LAND` | 1.0 / 1.5 | `SolarisItem.java:145` | `T3_SOLARIS_ONE_POINT_SWORD`, `_IMPACT` |
| F `성역 & 심판` | 시전(태양·성역 시작) | `BEACON_POWER_SELECT` | 1.2 / 0.8 | `SolarisItem.java:172` | `T3_SOLARIS_SUN`, `_SANCTUARY` |
| F `성역 & 심판` | 유성 하나 착탄 | `GENERIC_EXPLODE` | 0.7 / 0.8 | `SolarisItem.java:233` | `T3_SOLARIS_METEOR`, `_METEOR_IMPACT` |

### 1.4 타나토스의 철퇴 (8건)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `Mortal` | 영혼 검 착탄 | `ANVIL_LAND` | 0.9 / 0.55 | `ThanatosMaceItem.java:213` | `T3_THANATOS_MORTAL_SWORD`, `_MORTAL_IMPACT` |
| 패시브 `Mortal` | 평타 적중(영혼 균열) | `HEAVY_CORE_PLACE` | 0.65 / 0.65 | `ThanatosMaceItem.java:236` | `T3_THANATOS_SOUL_RIFT` |
| 패시브 `Death's Oppression` | 낙하 스매시 적중 | `MACE_SMASH_GROUND_HEAVY` | 1.2 / 0.6 | `ThanatosMaceItem.java:262` | `T3_THANATOS_OPPRESSION` |
| 우클릭 모드 1 | 강화 발동 | `SOUL_ESCAPE` | 1.0 / 0.7 | `ThanatosMaceItem.java:290` | `T3_THANATOS_EMPOWER` |
| 우클릭 모드 2 `최종 판결` | 압축 도약 시작 | `WARDEN_SONIC_CHARGE` | 1.0 / 0.8 | `ThanatosMaceItem.java:297` | `T3_THANATOS_JUDGMENT_CHARGE` |
| 우클릭 모드 2 `최종 판결` | 광역 착지 | `MACE_SMASH_GROUND_HEAVY` | 2.0 / 0.45 | `ThanatosMaceItem.java:333` | `T3_THANATOS_JUDGMENT_IMPACT` |
| F `Death Sentence` | 영혼모래 영역 전개 | `SOUL_SAND_BREAK` | 1.5 / 0.5 | `ThanatosMaceItem.java:364` | `T3_THANATOS_SENTENCE_FIELD` |
| F `Death Sentence` | 거대 철퇴 착지 | `HEAVY_CORE_PLACE` | 2.0 / 0.45 | `ThanatosMaceItem.java:386` | `T3_THANATOS_SENTENCE_MACE`, `_SENTENCE_IMPACT` |

`T3_THANATOS_MORTAL_MARK`(표식 대기)에는 소리가 없습니다.

### 1.5 월야잔광 (5건)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `여광 & 잔광` | 잔상 추가 베기 | `PLAYER_ATTACK_SWEEP` | 0.6 / 1.6 | `MoonlitAfterglowItem.java:155` | `T3_MOONLIT_AFTERGLOW_SLASH` |
| `쉬프트+점프` 월야 강하 | 떠오름 | `BREEZE_JUMP` | 1.0 / 1.2 | `MoonlitAfterglowItem.java:251` | `T3_MOONLIT_DESCENT_RISE` (+ 시전자 전용 밤하늘) |
| 월야 강하 | 내리찍기 착지 | `MACE_SMASH_GROUND` | 1.0 / 1.4 | `MoonlitAfterglowItem.java:292` | `T3_MOONLIT_DESCENT_LANDING` |
| 월야 강하 | 1초 뒤 달빛 참격(참격마다) | `PLAYER_ATTACK_SWEEP` | 1.2 / 0.8 | `MoonlitAfterglowItem.java:334` | `T3_MOONLIT_DESCENT_SLASH` |
| F `만월의 부메랑 참격` | 발사 | `TRIDENT_RIPTIDE_3` | 1.0 / 1.5 | `MoonlitAfterglowItem.java:359` | `T3_MOONLIT_BOOMERANG` |

소리가 없는 큐: `T3_MOONLIT_STEP`(단거리 이동), `T3_MOONLIT_DESCENT_DIVE`, `T3_MOONLIT_BOOMERANG_HIT`, `T3_MOONLIT_BOOMERANG_ABSORB`.

### 1.6 포세이돈의 창 (14건, `PoseidonSpearItem.Sounds`)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 (정의 · 호출) | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 1 `수압 찌르기` | 3연속 타격 수압 파열 | `PLAYER_SPLASH_HIGH_SPEED` | 1.1 / 1.3 | `PoseidonSpearItem.java:140` · `:455` | `T3_POSEIDON_PRESSURE_BURST` |
| 패시브 1 `수압 찌르기` | 같은 순간(겹침) | `TRIDENT_THUNDER` | 0.5 / 1.6 | `PoseidonSpearItem.java:141` · `:455` | `T3_POSEIDON_PRESSURE_BURST` |
| 우클릭 투척 | 창 투척 | `TRIDENT_THROW` | 1.0 / 1.0 | `PoseidonSpearItem.java:145` · `:625` | `T3_POSEIDON_SPEAR_TRAIL` (차징 중 `T3_POSEIDON_CHARGE`) |
| 우클릭 투척 | 창이 적 관통 적중(투척·결계 볼리 공용) | `TRIDENT_HIT` | 1.0 / 1.05 | `PoseidonSpearItem.java:149` · `PoseidonSpearProjectile.java:181`, `:286` | `T3_POSEIDON_SPEAR_HIT`, `T3_POSEIDON_VOLLEY_HIT` |
| 우클릭 투척 | 창이 지면에 박힘 | `TRIDENT_HIT_GROUND` | 1.0 / 1.0 | `PoseidonSpearItem.java:153` · `PoseidonSpearProjectile.java:193` | `T3_POSEIDON_SPEAR_TRAIL` |
| 우클릭 투척 | 창 귀환 완료(손에 돌아옴 / 비행 중 붙잡음) | `TRIDENT_RETURN` | 1.0 / 1.15 | `PoseidonSpearItem.java:157` · `PoseidonSpearProjectile.java:208`, `PoseidonSpearItem.java:703` | `T3_POSEIDON_SPEAR_RETURN` |
| 우클릭 재입력 | 창을 향한 비행 시작 | `TRIDENT_RIPTIDE_2` | 1.0 / 1.15 | `PoseidonSpearItem.java:161` · `:643` | `T3_POSEIDON_FLIGHT_STREAM` |
| 비행 중 우클릭 | 튀어오름 + 즉시 귀환 | `BREEZE_JUMP` | 1.0 / 1.3 | `PoseidonSpearItem.java:165` · `:672` | `T3_POSEIDON_FLIGHT_VAULT`, `T3_POSEIDON_SPEAR_RETURN` |
| 비행 중 우클릭 | 같은 순간(겹침) | `TRIDENT_RETURN` | 1.0 / 1.35 | `PoseidonSpearItem.java:166` · `:672` | 위와 같음 |
| F `대해의 결계` | F 사용(결계 준비) | `CONDUIT_ACTIVATE` | 0.9 / 1.35 | `PoseidonSpearItem.java:170` · `:774` | `T3_POSEIDON_DOMAIN_ARM` |
| F `대해의 결계` | 적 적중으로 결계 생성 | `CONDUIT_ACTIVATE` | 1.5 / 0.75 | `PoseidonSpearItem.java:174` · `:822` | `T3_POSEIDON_DOMAIN_FIELD` |
| F `대해의 결계` | 도입 끝, 초거대 물기둥 | `TRIDENT_RIPTIDE_3` | 1.6 / 0.75 | `PoseidonSpearItem.java:178` · `:865` | `T3_POSEIDON_DOMAIN_MEGA_PILLAR` |
| 결계 내 좌클릭 | 급류 돌진 | `TRIDENT_RIPTIDE_1` | 1.0 / 1.25 | `PoseidonSpearItem.java:182` · `:932` | `T3_POSEIDON_DOMAIN_DASH` |
| 결계 내 우클릭 | 8방향 발사 | `TRIDENT_THROW` | 1.2 / 1.25 | `PoseidonSpearItem.java:186` · `:979` | `T3_POSEIDON_VOLLEY_TRAIL` |

소리가 없는 큐: `T3_POSEIDON_MIGHT_AURA`(해신의 권능, 10틱마다), `T3_POSEIDON_DOMAIN_DRAGON_SPIRAL`, `T3_POSEIDON_DOMAIN_WATER_PILLARS`(도입 중 해룡·물기둥 상승).

### 1.7 빙결검 (6건, `FrozenSwordItem.Sounds`)

| 스킬 | 순간 | SoundEvent | 음량 / 음높이 | 코드 위치 (정의 · 호출) | 짝 VFX 큐 |
|---|---|---|---|---|---|
| 패시브 `빙결 스택` | 적중(스택 누적) | `PLAYER_HURT_FREEZE` | 0.7 / 1.35 | `FrozenSwordItem.java:113` · `:389`(평타), `:405`(`/mmt3` 강제 패시브) | `T3_FROST_HIT` |
| 우클릭 `빙하 쇄도` | 얼음 송곳 융기(송곳마다) | `GLASS_BREAK` | 0.75 / 1.45 | `FrozenSwordItem.java:117` · `:480` | `T3_FROST_SPIKE` |
| 우클릭 `서리 장막` | 장막 형성 | `AMETHYST_BLOCK_CHIME` | 1.0 / 1.6 | `FrozenSwordItem.java:121` · `:501` | `T3_FROST_WALL` |
| 우클릭 `서리 장막` | 투사체 막음(투사체마다) | `GLASS_HIT` | 0.9 / 1.8 | `FrozenSwordItem.java:125` · `:521` | `T3_FROST_WALL_BLOCK` |
| F `절대영도` | 결계 전개 | `GLASS_BREAK` | 1.6 / 0.6 | `FrozenSwordItem.java:129` · `:583` | `T3_FROST_DOMAIN_CAST` |
| F `절대영도` | 같은 순간(겹침) | `PLAYER_HURT_FREEZE` | 1.4 / 0.75 | `FrozenSwordItem.java:130` · `:583` | `T3_FROST_DOMAIN_CAST` |

소리가 없는 큐: `T3_FROST_DOMAIN_FIELD`(결계 유지, `FrostDomainManager.java:231`). 결계 종료·블록 복구에도 소리가 없습니다.

**합계:** `playSound` 호출 47건(화염 5, 뇌신 4, 솔라리스 5, 타나토스 8, 월야 5, 포세이돈 14, 빙결 6). 같은 순간에 두 소리가 겹쳐 나는 곳이 4곳 있습니다(화염 지각 분쇄, 포세이돈 수압 파열, 포세이돈 비행 튀어오름, 빙결 절대영도 전개).

## 2. 설계서가 소리를 직접 말하는 부분

설계서에서 소리를 직접 말하는 곳은 아래뿐입니다.

- 머리말: "정확한 공격력·공격속도·세부 배율·**VFX/SFX**·레시피 재료 수량은 별도 명시되지 않는 한 **`[PROVISIONAL]`**".
- §1.5: "**SFX 교체 연결점 (owner 2026-12-16):** T3 소리도 VFX 큐와 같은 방식으로 최종 소리를 교체할 수 있는 연결점을 둡니다. 스킬 판정과 타이밍은 바꾸지 않습니다."
- §2.3 화염 도끼 `지각 분쇄`: "10초 이내 타격한 몹이 없고 점프 크리티컬을 가할 경우, **매우 묵직한 타격음**과 함께 지면이 갈라지고 용암이 쩍쩍 갈라진 듯한 효과". 지금은 `ANVIL_LAND`(0.5)와 `GENERIC_EXPLODE`(0.6)를 겹쳐 냅니다(§1.1).

나머지 무기와 스킬은 소리를 말하지 않습니다. 지금 소리는 모두 구현이 고른 임시값입니다. 연출 문구(예: 타나토스 "거대 철퇴가 낙하", 포세이돈 "해룡이 원을 그리며 올라가고")에서 소리를 짐작할 수는 있지만, 그것은 설계가 아닙니다.

## 3. 교체 연결점 선택지 (구현하지 않음)

| 방식 | 내용 | 장점 | 단점 | 기존 GameTest · 캡처 영향 |
|---|---|---|---|---|
| A. 소리 큐(`SfxCues`) 하나로 묶기 | `VfxCues`처럼 `enum SfxCue { T3_FLAME_AXE_GROUND_SPLIT, … }` + `SfxCues.play(level, cue, at)`. 각 큐는 임시 바닐라 소리 목록(이벤트·음량·음높이)을 갖고, `SfxCues.replace(cue, …)`로 갈아끼움 | VFX와 같은 모양이라 배우기 쉬움. 7종 소리 표가 한 파일에 모여 오너·사운드 제작자가 보기 쉬움. 교체가 스킬 코드를 안 건드림 | 큐 47개 안팎을 한 번에 옮기는 작업. 배치 3의 `Sounds` 클래스도 다시 옮겨야 함 | 판정·타이밍 불변이므로 GameTest 결과 불변. 캡처는 소리를 녹음하지 않아 영향 없음 |
| B. VFX 큐에 소리를 붙이기 | `VfxCues.play`가 큐마다 정해진 소리도 함께 냄 | 호출 줄이 줄어듦. VFX와 소리가 항상 같은 순간 | 큐 하나에 소리가 여러 번 나는 경우(매 틱 큐 `FLIGHT_STREAM`, `SENTENCE_FIELD` 등)는 분리 규칙이 필요. 소리 없는 큐·큐 없는 소리가 섞여 있어 1:1이 아님(§1 "소리가 없는 큐"). VFX `Replacement`가 소리까지 막을지 규칙 필요 | 불변. 다만 VFX를 대체할 때 소리가 같이 빠지는 실수가 생기기 쉬움 |
| C. 무기별 `Sounds` 클래스를 7종으로 넓히기 | 배치 3 방식(`PoseidonSpearItem.Sounds`, `FrozenSwordItem.Sounds`)을 배치 1·2에도 적용. 교체는 각 클래스 안에서 | 변경이 가장 작고, 배치 3은 이미 완료. 무기 하나씩 옮길 수 있음 | "교체 연결점"이 7곳에 흩어짐. 최종 소리를 넣을 때 무기마다 코드를 고쳐야 하고, VFX의 `replace`처럼 바깥에서 등록하는 방식이 아님 | 불변 |
| D. C + 공용 등록부 | C처럼 무기별 메서드를 두되, 각 메서드가 공용 `T3Sounds.play(id, level, at)`를 부르고 id별 교체를 등록 | C의 작은 변경 + A의 바깥 교체. 배치 3 코드 구조를 거의 유지 | 무기 클래스와 공용 등록부 두 곳을 오가야 함 | 불변 |

조사 메모:
- §1.5는 "VFX 큐와 **같은 방식**"이라고 적었습니다. A와 D가 그 문구에 가장 가깝습니다. C만으로는 "갈아끼울 수 있는 연결점"이 무기 코드 안에 남습니다. 어느 쪽을 "같은 방식"으로 볼지는 오너 확인이 필요합니다(§5 질문 1).
- 어느 방식이든 소리를 내는 **순간과 위치는 지금 코드 줄 그대로** 두면 §1.5의 "판정과 타이밍은 바꾸지 않습니다"를 지킵니다.
- 소리 검증을 자동화하려면 GameTest에서 호출 기록을 받는 테스트 전용 훅이 필요합니다(지금은 없음). 캡처에 소리를 넣으려면 Xvfb 환경에 가상 오디오(PulseAudio null sink)와 ffmpeg 오디오 입력을 더해야 합니다. 둘 다 이번 범위가 아닙니다.

## 4. 최종 에셋 형식 (MC 26.3 · Fabric 기준)

- **SoundEvent 등록:** `SoundEvent.createVariableRangeEvent(Identifier)`(거리 가변) 또는 `createFixedRangeEvent(Identifier, float)`(고정 거리)로 만들고 `Registry.register(BuiltInRegistries.SOUND_EVENT, id, event)`로 등록합니다. id 예: `moreminecrafts:t3.flame_axe.ground_split`(이름은 미정, 예시일 뿐).
- **`sounds.json`:** `assets/moreminecrafts/sounds.json`에 id마다 `{"sounds": ["moreminecrafts:t3/flame_axe/ground_split_1", …], "subtitle": "subtitles.moreminecrafts.t3.flame_axe.ground_split"}`처럼 적습니다. 파일 여러 개를 넣으면 재생할 때 하나를 무작위로 고릅니다. 항목마다 `volume`, `pitch`, `weight`, `stream`(긴 소리), `attenuation_distance`를 줄 수 있습니다.
- **`.ogg` 규격:** `assets/moreminecrafts/sounds/t3/...ogg`, Ogg Vorbis. 위치가 있는 소리(거리에 따라 작아지는 소리)는 **모노**여야 합니다. 스테레오는 위치 감쇠가 적용되지 않습니다. 샘플레이트는 44.1/48 kHz가 일반적입니다. 지금 저장소에는 `.ogg`도 `sounds.json`도 없으니 새로 만듭니다.
- **자막 번역 키:** `subtitle` 키를 `assets/moreminecrafts/lang/en_us.json`, `ko_kr.json`에 넣습니다(예: `"subtitles.moreminecrafts.t3.flame_axe.ground_split": "지면이 갈라짐"`). 지금 바닐라 소리는 바닐라 자막이 뜹니다(예: 모루 착지 소리면 "모루가 떨어짐"). 무기와 맞지 않는 자막이 지금도 뜨고 있다는 뜻입니다.
- **들리는 범위:** `ServerLevel.playSeededSound`는 `SoundEvent.getRange(음량)` 안의 같은 차원 플레이어에게 소리 패킷을 보냅니다. 거리 가변 이벤트의 범위는 음량 1 이하면 16블록, 1보다 크면 `16 × 음량`블록입니다(바이트코드 확인). 지금 값 기준으로 타나토스 판결 착지·사형선고 착지(2.0)는 32블록, 포세이돈 초거대 물기둥(1.6)·빙결 결계 전개(1.6)는 25.6블록, 나머지 대부분은 16~24블록입니다. 첫 인자가 `null`이라 시전자도 같은 패킷을 받습니다. 소리 분류는 모두 `SoundSource.PLAYERS`(설정의 "플레이어" 음량 슬라이더)입니다.
- 커스텀 이벤트로 바꾸면 클라이언트가 리소스를 가져야 합니다. 이 모드는 클라이언트·서버 양쪽 설치이므로 별도 리소스 팩은 필요 없습니다.

## 5. 오너가 정할 것 (질문만, 결정하지 않음)

> **갱신 2026-12-19 (오너 답변, 설계서 §1.5에 기록):** 아래 7개 질문은 모두 답이 나왔습니다. 1 → **A(공용 `SfxCues`)**, 배치 3 `Sounds` 클래스도 옮김, 순간·위치·음량·음높이 그대로. 2 → 당분간 **바닐라 조합 유지**, 최종 `.ogg`는 나중에 무기 상징 소리부터 `SfxCues.replace`로. 3 → **F급 순간만** 새 소리(포세이돈 해룡·물기둥 상승, 빙결 결계 종료·복구), 나머지는 비워 둠. 4 → 들리는 범위 **지금대로**, 시전자 전용 소리 **없음**. 5 → 자막은 **무기 전용 문구**, 한국어·영어 초안을 구현 PR 표로 올려 오너가 검토. 6 → **라이브 확인으로 충분**. 7 → **보류**, VFX 팔레트 정할 때 함께.

1. §1.5 "VFX 큐와 같은 방식"을 어떻게 볼까요? §3의 A(공용 소리 큐), B(VFX 큐에 붙이기), C(무기별 `Sounds` 7종), D(C + 공용 등록부) 중 무엇이 그 뜻에 맞나요?
2. 최종 소리 에셋은 어떤 형태로 받나요? 직접 만든 `.ogg`, 외부 소리 소스(라이선스 확인 필요), 바닐라 소리 조합 유지 중 무엇인가요?
3. 지금 소리가 없는 순간(월야 단거리 이동·부메랑 적중·흡수, 포세이돈 해룡·물기둥 상승·권능, 빙결 결계 유지·종료·복구, 타나토스 표식 대기)에 최종 소리를 넣을까요, 지금처럼 비워 둘까요?
4. 들리는 범위를 지금처럼 음량에 따라 16~32블록으로 둘까요, 궁극기(F)만 더 멀리 들리게 할까요? 시전자에게만 들리는 소리(예: 월야 밤하늘과 짝)를 둘까요?
5. 자막을 무기 전용 문구로 바꿀까요? 바꾼다면 한국어·영어 문구는 누가 정하나요?
6. 화염 도끼 `지각 분쇄`의 "매우 묵직한 타격음"을 최종 소리에서 어떻게 확인할까요(라이브 확인만으로 충분한가요)?
7. 무기별 소리 "색"(VFX 팔레트처럼 무기마다 소리 계열을 묶을지)을 정할까요? VFX §5의 팔레트 질문과 함께 정할 수 있습니다.
