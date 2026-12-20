# MoreMinecrafts 0.1.0-alpha.1

첫 알파(prerelease) 배포다. 이 본문은 GitHub Release에 그대로 붙일 수 있다. 내용은 [`CHANGELOG.md`](../../CHANGELOG.md)의 `0.1.0-alpha.1` 항목과 같다.

## 필요 환경

- Minecraft 26.3
- Fabric Loader 0.19.5 이상
- Fabric API
- Java 25
- 선택: LambDynamicLights 4.13.0 이상

## 설치

1. Minecraft 26.3용 Fabric Loader를 설치한다.
2. Fabric API와 첨부한 MoreMinecrafts jar를 `.minecraft/mods` 폴더(서버는 `mods` 폴더)에 넣는다.
3. 서버와 클라이언트 모두에 설치한다.

Minecraft 26.3, Fabric. 첫 알파 배포다. 아래 내용은 저장소 문서(`docs/CONTENT_AUTHORITY_INDEX.md`, `docs/validation/PLAYLOOP_AUDIT_2026-12-20.md`, `docs/validation/RELEASE_VALIDATION_MATRIX_2026-12-20.md`)에 있는 것만 옮겼다.

## 포함된 내용

- **강화:** 모루에서 강화석과 원시 XP로 +20까지 강화한다. 비용 구간은 40 / 70 / 110 / 160 XP이며 합계 1,900이다. 강화석은 1개, +5/+10/+15/+20에서는 2개를 쓴다. 검 근접, 도구 채굴 속도(효과 블록, 레벨당 +0.10), 방어구 피해 감소(+20 부위당 2%)가 붙는다.
- **T2 무기 7종:** `flame_sword`, `flowing_water_sword`, `wind_sword`, `wind_archers_bow`, `earth_mace`, `lightning_sword`, `dark_energy_staff`. 그중 `dark_energy_staff`는 임시 등록이라 숨겼다(아래 참고). 화염 검의 우클릭 기술 화염 가르기는 사거리 7블록, 피해 10, 재사용 600틱이다.
- **T1 장신구와 T2 장신구:** 장신구 슬롯, 재사용 대기, 모루 촉매 슬롯이 있다. 장신구 획득처는 ST-01 왕실 상자, ST-03 프리미엄 전리품, 고대 도시, 난파선, Sky Tower 금고다.
- **낚시:** 12종 물고기, 릴·크랭크베이트·미노우 Tier I–III, 등급 I–V, 길이와 무게, 미니게임, 어부 판매가 있다. 낚싯대를 들고 허공을 좌클릭하면 낚시 장비 UI가 열린다.
- **광물:** 티타늄, 미스릴, 이더리움, 아다만티움이 자연 생성되고 각 블록과 주괴가 있다.
- **보스:** `tomb_guardian`(ST-01 피라미드), `immortal_gladiator`(ST-05 콜로세움), `piglin_forgemaster`(`forgemaster_summon_ember`로 소환), `hydrothermal_prismarine_sea_dragon`(`poseidon_summon_conch`로 소환, 바다), `crying_obsidian_rift_weaver`(엔드 본섬의 `rift_eye` 4개 의식).
- **몹:** 자연 스폰 몹 40종과 엘리트·로스터 몹 11종이 있다. 구조물·시련 스포너 몹(ST-01, ST-03, 하늘섬 변종, Sky Tower의 SKY-MOB 5종)과 좀비 변종(폭탄, 도약, 채굴 거인)도 있다.
- **구조물:** 현무암 균열 투기장, 하늘섬 8종, ST-01 피라미드, ST-03, ST-06, ST-05 콜로세움, Sky Tower.
- **XP 퀘스트, 연구, 지식:** 퀘스트 288개 중 284개가 등록되어 있고 연구는 70개다. 처치 XP가 있고 보스 처치 XP는 50 / 100 / 100 / 250 / 500이다.

## 미완성 · 이번 배포에서 숨김

크리에이티브 탭에서만 뺐다. 등록, 세이브 호환, 운영자 명령(`/give`, `/mmt3 give`)은 그대로다. 다시 보이게 하려면 `ReleaseVisibility.SHOW_UNFINISHED_IN_CREATIVE`를 `true`로 바꾼다.

- **T3 무기 7종:** `thanatos_mace`, `poseidon_spear`, `flame_axe`, `thunder_gods_axe`, `holy_sword_solaris`, `moonlit_afterglow`, `frozen_sword`. 제작법, 재료, 드롭이 아직 없다.
- **획득처가 없는 재료:** `abyssal_pearl_core`, `mermaid_scale`, `permafrost_crystal`, `void_star_shard`, `void_gravity_core`, `skeleton_king_chain`.
- **그 재료가 있어야 만드는 아이템:** `deep_sea_pearl`, `snow_charm`.
- **획득처가 없는 T1 장신구:** `t1_double_jump`, `t1_sprint_acceleration`, `t1_sustained_recovery`.
- **임시 등록:** `rift_core`, `void_rift_gauntlet`, `dark_energy_staff`.
- **제작법이 없는 유틸리티 아이템 6종:** `miner_lantern`, `potion_injector`, `portable_furnace`, `mining_drill`, `fish_trap`, `mob_capture_tool`. 제작법과 재료가 아직 정해지지 않았다. `captured_mob_egg`는 `mob_capture_tool`로만 만들어지므로 함께 숨겼다.

## 미완성 · 보이지만 아직 얻을 수 없음

- **보류한 퀘스트 4개(2,600 XP):** `xpq.cft.portable_furnace`(500), `xpq.fsh.fish_trap`(500), `xpq.frm.first_capture`(500), `xpq.frm.capture_10`(1,100). 유틸리티 제작법이 정해질 때까지 등록하지 않는다.
- **재료 획득처가 없는 제작법:**
  - `deep_sea_pearl`(`abyssal_pearl_core`)
  - `snow_charm`(`permafrost_crystal`)
  - `whisper_of_the_sea`(`mermaid_scale`)
  - `star_covenant`(`void_star_shard`)
  - `heart_of_gravity`(`void_gravity_core`)

  `whisper_of_the_sea`, `star_covenant`, `heart_of_gravity`는 상자 전리품으로는 얻을 수 있다.
- **명령으로만 나오는 몹:** 스켈레톤 킹(`/summonskeletonking`), `sky_wyvern`, `floating_jellyfish`(`/mmmob`). 모두 운영자 명령이다.
- `soul_lantern_ferryman`은 소환이나 구조물이 없다. `deep_sea_poseidon`은 잠겨 있다.

## 알려진 문제

- 배포 전 검증 행렬 331항목의 결과: PASS 188, PARTIAL 60, NOT RUN 32, EYES 33, DECISION 7, CLOSED 11. EYES와 PARTIAL의 남은 부분, DECISION 항목은 사람이 직접 확인해야 한다.
- 이번 배포에는 보스 도감 퀘스트가 없다. 보스 처치 XP만 있다.

## 고친 것

- 강화 방어구의 피해 감소가 플레이어에게 적용되지 않던 문제를 고쳤다(`20eaa9e`, `PlayerArmorEnhancementMixin`).
- 월드 생성 화로 저장 NPE (#402, 56ae7936 체리픽).

## 라이선스

MIT
