#!/usr/bin/env python3
"""Release validation matrix (2026-12-20) for docs/LIVE_VALIDATION_BACKLOG.md.

Parses the backlog, gives every item an id, joins the classification below and writes
docs/validation/RELEASE_VALIDATION_MATRIX_2026-12-20.md and .tsv.
Usage: build_matrix.py <new-test CI run url> <main CI run url>
Class:  AUTO / CLOSE / REWRITE / EYES / DECISION
Result: PASS / PARTIAL / NOT RUN / FAIL / BLOCKED / CLOSED / EYES / DECISION
"""
import os, re, sys, json

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
BACKLOG = os.path.join(ROOT, 'docs/LIVE_VALIDATION_BACKLOG.md')
BASE = '306d6ae8'
NEW_RUN = sys.argv[1] if len(sys.argv) > 1 else 'PR #400 Fabric CI'
MAIN_RUN = sys.argv[2] if len(sys.argv) > 2 else 'main Fabric CI'
EYES_RUN = sys.argv[3] if len(sys.argv) > 3 else 'release-validation-eyes'
RESTART_RUN = sys.argv[4] if len(sys.argv) > 4 else 'release-validation-restart'
# Rows reclassified by the 2026-12-20 owner decision (code values adopted) cite the release-prep CI run.
PREP_RUN = sys.argv[5] if len(sys.argv) > 5 else 'release-prep Fabric CI'
FURNACE_PR = sys.argv[6] if len(sys.argv) > 6 else 'a separate PR'
OWNER_ADOPTED = '2026-12-20 소유자: 코드값을 정답으로 채택'

# ---------------------------------------------------------------- test index
TESTS = {}
for base, ann in (('src/gametest/java', r'@GameTest\b'), ('src/test/java', r'@(?:Test|ParameterizedTest)\b')):
    for dp, _, fs in os.walk(os.path.join(ROOT, base)):
        for f in fs:
            if not f.endswith('.java'):
                continue
            p = os.path.join(dp, f)
            s = open(p, encoding='utf-8').read()
            for m in re.finditer(ann, s):
                mm = re.search(r'void\s+(\w+)\s*\(', s[m.end():m.end() + 600])
                if mm:
                    TESTS[f[:-5] + '#' + mm.group(1)] = os.path.relpath(p, ROOT)
CLIENT_TESTS = {}
for dp, _, fs in os.walk(os.path.join(ROOT, 'src/gametest/java')):
    for f in fs:
        if f.endswith('.java') and 'FabricClientGameTest' in open(os.path.join(dp, f), encoding='utf-8').read():
            CLIENT_TESTS[f[:-5]] = os.path.relpath(os.path.join(dp, f), ROOT)

def ref(t):
    """'Class#method' -> 'path#method'; client test classes and workflows pass through."""
    if t in TESTS:
        return TESTS[t] + '#' + t.split('#')[1]
    if t in CLIENT_TESTS:
        return CLIENT_TESTS[t]
    for k, v in TESTS.items():
        if k.split('#')[0] == t:
            return v
    if t.startswith(('.github/', 'build.gradle', 'docs/', 'src/')):
        return t
    raise SystemExit('unknown test reference: ' + t)

# ---------------------------------------------------------------- shorthands
RE, RA, RM = 'ReleaseEnhancementGameTests#', 'ReleaseAbilityGameTests#', 'ReleaseMaterialGameTests#'
RR = 'ReleaseRestartGameTests#releaseStateSurvivesProcessRestart'
RW = '.github/workflows/release-validation-restart.yml'
E_ANVIL = RE + 'anvilEnhancesIronSwordInPlaceAndKeepsUnrelatedComponents'
E_WALK = RE + 'anvilWalksASwordToPlusTwentyWithTheApprovedCostBands'
E_FAM = RE + 'everySupportedFamilyPreviewsAndUnsupportedItemsDoNot'
E_VAN = RE + 'vanillaRenameAndRepairStillWorkWithoutAStone'
E_MOVE = RE + 'containerMovementAndSaveCodecKeepTheLevelAndBonus'
E_MELEE = RE + 'enhancedMeleeDealsTheCurrentBonusOnARealSwing'
E_DUP = RE + 'repeatedEquipCyclesNeverDuplicateTheModifier'
E_TOOL = RE + 'enhancedToolsMineEffectiveBlocksFasterOnly'
E_BOW = RE + 'bowAndCrossbowArrowsCarryTheBonusExactlyOnce'
E_TRI = RE + 'thrownTridentCarriesItsWeaponLevel'
E_ARM = RE + 'enhancedArmourReducesIncomingDamageBeforeVanillaArmour'
E_PROT = RE + 'protectionAndResistanceStackWithEnhancedArmour'
E_ARROW = RE + 'firedArrowKeepsItsBonusThroughEntitySaveAndLoad'
A_PROBE = RA + 'foundationProbeCooldownIsPlayerOwnedAndServerTimed'
A_FMELEE = RA + 'flameSwordMeleeUsesItsNativeAttributes'
A_WMELEE = RA + 'windSwordMeleeUsesItsNativeAttributes'
A_CLEAVE = RA + 'flameCleaveHitsTheFrontConeOnceAndAlwaysStartsCooldown'
A_CLCD = RA + 'flameCleaveCooldownIsSharedByDuplicatesAndPerPlayer'
A_VAN = RA + 'vanillaItemsKeepVanillaRightClick'
A_SWEEP = RA + 'flameSwordSweepsOnTheTenthSuccessfulHitOnly'
A_BLADE = RA + 'windBladeHitsThePathOnceAndStopsAtWalls'
A_BLCD = RA + 'windBladeCooldownIsSixtyTicksAndPlayerOwned'
A_CONST = RA + 'currentCooldownConstants'
M_REG = RM + 'fourMineralFamiliesAreRegisteredAndTungstenIsGone'
M_HARV = RM + 'harvestNeedsAPickaxeOfTheDocumentedTier'
M_SILK = RM + 'silkTouchReturnsTheOreBlockItself'
M_FORT = RM + 'fortuneMultipliesTitaniumAndMythrilButNotAdamantium'
M_DROP = RM + 'dropsAreSingleAndMythrilEtheriumGiveDiamondLikeXp'
M_SMELT = RM + 'smeltingAndBlastingFollowTheMaterialChains'
M_STORE = RM + 'storageBlocksPackNineAndUnpackNine'
SAMPLE = 'docs/validation/evidence/release1220__1.json'
SAMPLE2 = 'docs/validation/evidence/release1220__2.json'
SMOKE = '.github/workflows/build.yml'
CLIENTACC = '.github/workflows/accessory-client-acceptance.yml'

S2 = 'docs/STAGE_2_GAMEPLAY_RECONCILIATION.md'
EN2 = 'docs/ENHANCEMENT_2_REDESIGN.md'
IDX = 'docs/CONTENT_AUTHORITY_INDEX.md'
RES = 'docs/RESOURCE_MINING_MATERIALS_FINALIZATION.md'
T2C = 'docs/design/SKY_ISLANDS_T2_CONTEXT_2026-10-27.md'
T1F = 'docs/T1_ENCHANTMENT_SKILL_TREE_FINALIZATION.md'
F3 = 'docs/STAGE_3_FISHING_RESOURCE_RECONCILIATION.md'
OCT = 'docs/CONTENT_FINALIZATION_IMPLEMENTATION_2026-10-07.md'

def C(cls, auth, existing=(), new=(), result='', note='', rewrite=''):
    return dict(cls=cls, auth=auth, existing=list(existing), new=list(new), result=result, note=note, rewrite=rewrite)

COST = S2 + ' L18-29'
CHECK = [
 # ------------------------------------------------------------ Oct 7 (13)
 C('REWRITE', T2C + ' L357 (Bastion 4% SUPERSEDED), L361 (Ancient City 3% kept)', ['T2CoreAcquisitionSourceTest#vaultAndAncientCityChancesMatchSection18', 'T2CoreAcquisitionSourceTest#supersededBastionAndMonumentCoreGrantsAreGone', 'TombGuardianGameTests#ancientCityChestKeepsItsThreePercentAncientHeartRoute'], [], 'PARTIAL',
   'Bastion 경로는 폐기됨. 고대도시 3% 고대의 심장 연결은 확인. 생성된 상자 내용이 닫기/언로드/재접속 후 유지되는지는 바닐라 상자 동작으로, 별도 테스트 없음.',
   '고대도시 상자의 고대의 심장 3% ×1 경로가 연결되어 있고, 한 번 생성된 상자 내용이 유지된다 (Bastion 경로 없음).'),
 C('REWRITE', T2C + ' L359-360 (normal 5% / ominous 5%)', ['T2CoreAcquisitionSourceTest#vaultAndAncientCityChancesMatchSection18', 'QuestVaultRewardGameTests#normalVaultRewardsOnlyTheSuccessfulKeyUser', 'QuestVaultRewardGameTests#repeatedUseOfOneVaultNeverAddsDistinctProgress', 'QuestVaultRewardGameTests#twoPlayersRewardedByTheSameVaultKeepSeparateEvidence'], [], 'PARTIAL',
   '확률 5%/5%는 소스 수준 확인. 실제 금고 보상 1회성·플레이어별 열쇠 소비는 바닐라 금고 동작이며 보상 표 롤을 끝까지 돌리는 테스트 없음.',
   '일반 금고 태풍의 눈 5%, 불길한 금고 천둥의 심장 5% (§18.4).'),
 C('CLOSE', T2C + ' L358 (Elder Guardian completion claim SUPERSEDED)', ['T2CoreAcquisitionSourceTest#supersededBastionAndMonumentCoreGrantsAreGone'], [], 'CLOSED', '해류의 심장은 신규 바다 보스 50% 드롭으로 대체.'),
 C('AUTO', IDX + ' L241', ['FishingLogicTest#multiCatchRollsTwoIndependentFishRecords', 'FishingChallengeRulesTest#multiCatchAddsOneIndependentResultOnlyAfterUnlock', 'FishingChallengeRulesTest#onlyConnectedValidSuccessfulChallengesAwardFish', 'FishingLogicTest#insufficientMinnowDoesNotBlockEncounterButDeniesCapture'], [], 'PASS', '규칙 수준(단위 테스트).'),
 C('AUTO', IDX + ' L241', ['FishingEquipmentTest#copyForUpdatePreservesOriginalAndAppliesWearExactlyOnce', 'LowerEquipmentGameTests#aSecondFishRollCannotReuseExhaustedCaptureModules', 'FishingEquipmentTest#durabilityBottomsOutAtBrokenOneAndNeverZero'], [], 'PASS', ''),
 C('AUTO', F3 + ' L10', ['FishingChallengeRulesTest#lifecycleInvalidationCoversDeathTravelHookRemovalAndRodRemoval', 'FishingChallengeRulesTest#onlyConnectedValidSuccessfulChallengesAwardFish', 'FishingTimingTest#timeoutBoundaryIsExplicit'], [], 'PARTIAL', '로그아웃·사망·훅 제거·낚싯대 제거·차원 이동·시간 초과는 확인. "이미 쓴 릴 충전은 유지"는 단언 없음.'),
 C('EYES', F3 + ' L10', ['FishingPlayLoopClientGameTest'], [], 'EYES', '실제 클라이언트 입력 루프는 Accessory Client GameTest Acceptance에서 실행. HUD 표시 품질은 사람 확인.'),
 C('AUTO', IDX + ' L241', ['LowerEquipmentGameTests#fishermanSalePricesEachFishAndPreservesVanillaInteraction', 'FishingSaleRulesTest#salePriceUsesAllFishFieldsAndHasADeclaredCap', 'XpQuestEventTrackingGameTests#fishermanSaleCountsFishAndEmeralds'], [], 'PARTIAL', '가격·바닐라 거래 유지는 확인. 인벤토리 가득 참·반복 판매·보충은 단언 없음.'),
 C('AUTO', IDX + ' L241', ['LowerEquipmentGameTests#fishermanSalePricesEachFishAndPreservesVanillaInteraction', RR], [], 'PARTIAL', '물고기 데이터의 재시작 유지는 재시작 하네스로 확인. 두 플레이어 동시 판매는 테스트 없음.'),
 C('EYES', IDX + ' L249; ' + OCT, ['src/main/resources/data/moreminecrafts/advancement/activities'], [], 'EYES', '데이터: 발전과제 5개, 보상 합계 60 XP (15+15+10+10+10) 확인. 토스트 표시와 한/영 문구는 사람 확인.'),
 C('AUTO', 'docs/VANILLA_MODEL_CUSTOM_MOB_ROSTER.md', ['CustomMobGameTests#aggressiveAnimalVariantsRetainPeacefulHostilityMetadata', 'CustomMobGameTests#customEntityTypeMetadataMatchesBaseFamilies'], [], 'PARTIAL', '분류 메타데이터는 확인. Peaceful에서 실제로 제거·차단되는지는 테스트 없음.'),
 C('EYES', IDX + ' (lower equipment)', ['LowerEquipmentGameTests#greatswordRunsBeforeArmorStandInteraction', 'LowerEquipmentRegressionGameTests#drillMovingOpenerCannotConsumeFuelIntoDetachedStack', 'LowerEquipmentRegressionGameTests#drillMovingStockedOpenerCannotDuplicateFuel', 'LowerEquipmentRegressionGameTests#portableFurnaceResolvesNormalFuelsAndReturnsLavaBucket', 'LowerEquipmentGameTests#portableFurnaceUsesVanillaFuelProvidersAndStackLimit', 'LowerEquipmentRegressionGameTests#injectorRejectsNonPotionsThroughManualAndShiftClick'], [], 'EYES', '갑옷 거치대·드릴 이동·연료 계열·필터는 자동 확인. 슬롯 배치의 눈 확인만 남음.'),
 C('EYES', 'docs/VANILLA_MODEL_CUSTOM_MOB_ROSTER.md', ['CustomMobRosterDefinitionTest#allCustomMobRendererStatesHaveDedicatedValidVanillaSizedPngs'], ['ReleaseEyesClientCapture'], 'EYES', '모든 커스텀 몹을 격자로 캡처.'),
 # ------------------------------------------------------------ Stage 3 (7)
 C('AUTO', EN2 + ' §5; T1 anvil Enhance tab', [], [E_ANVIL], 'PASS', ''),
 C('REWRITE', COST, [], [E_ANVIL], 'PASS', '', '강화석 1개와 원시 XP 40 소모 (+1–+5 구간).'),
 C('EYES', EN2 + ' §5.1', [], [E_ANVIL, 'ReleaseEyesClientCapture'], 'EYES', '+1 공격력 보너스(+0.10)는 자동 확인. 툴팁은 클라이언트 전용이라 캡처로 남김.'),
 C('AUTO', EN2, [], [E_ANVIL], 'PASS', '이름·내구도·인챈트·로어 유지.'),
 C('REWRITE', T1F + ' L491', ['T1ProgressionGameTests#anvilModesAndBookCombination'], [E_VAN], 'PASS', '', '일반 모루 탭의 이름 변경·수리는 그대로이고, 인챈트 책 합성은 책 합성 탭에서 한다 (일반 모루는 책 인챈트를 옮기지 않음).'),
 C('AUTO', EN2, [], [E_MOVE], 'PASS', ''),
 C('AUTO', EN2, [], [RR, RW], 'PASS', '재접속은 플레이어 데이터 저장→로드 경로로, 재시작 하네스가 같은 경로를 지남. 툴팁 문구는 레벨에서 그려지므로 레벨 유지로 대신함.'),
 # ------------------------------------------------------------ Stage 4A (10)
 C('AUTO', COST, ['EnhancementTransactionGameTests#costIsFixedRawXpRegardlessOfLevel'], [E_WALK], 'PASS', ''),
 C('REWRITE', COST, [], [E_WALK], 'PASS', '', '원시 XP 비용 구간 40 (+1–5) / 70 (+6–10) / 110 (+11–15) / 160 (+16–20), 합계 1,900; 강화석 1개, +5/+10/+15/+20은 2개.'),
 C('REWRITE', S2 + ' L18, L44', [], [E_WALK], 'PASS', '', '+20까지 강화되고 +21 결과는 없다 (+30/+40은 폐기).'),
 C('AUTO', EN2, ['EnhancementCatalogTest#unsupportedItemsRemainRejected'], [E_FAM], 'PASS', ''),
 C('AUTO', EN2, ['EnhancementCatalogTest#vanillaItemsRetainExplicitVanillaDefinitions'], [E_FAM], 'PASS', ''),
 C('AUTO', EN2 + ' §5.5', [], [E_FAM, E_ARM, RR], 'PASS', ''),
 C('AUTO', EN2, [], [E_ANVIL], 'PASS', '64개 묶음에서 1개만 소모.'),
 C('AUTO', T1F + ' L491', [], [E_VAN], 'PASS', ''),
 C('AUTO', EN2, ['T2EquipmentCompatibilityGameTests#anvilEnhancementKeepsEnchantmentsAndSurvivesSaveLoad'], [E_ANVIL], 'PASS', ''),
 C('AUTO', EN2, [], [RR, RW], 'PASS', ''),
 # ------------------------------------------------------------ Stage 4B-1 (12)
 C('REWRITE', EN2 + ' §5.1', ['EnhancementEffectsTest'], [E_MELEE], 'PASS', '', '검 근접 보너스는 §5.1 곡선: +5에 +0.5, +10에 +1.1, +20에 +2.6.'),
 C('REWRITE', EN2 + ' §5.2 (LOCKED)', ['MaceEnhancementTest'], [E_MELEE], 'PASS', '', '메이스는 일반 근접 보너스가 없고 내려찍기 피해에만 보너스가 붙는다.'),
 C('AUTO', EN2, [], [E_MELEE, E_TRI], 'PASS', '근접 9→9.9 (+10).'),
 C('AUTO', EN2, [], [E_MELEE], 'PASS', '9→10 (+10).'),
 C('REWRITE', EN2 + ' §5.4 (2026-12-20 소유자: 코드값을 정답으로 채택)', [], [E_TOOL], 'PASS', '2026-12-20 소유자: 코드값을 정답으로 채택 (+0.10/레벨, 백로그 +0.65). 효과 블록에서만 +10에 +1.0, +20에 +2.0을 단언.', '곡괭이는 효과 블록에서만 채굴 속도가 레벨당 +0.10 오른다. (2026-12-20 소유자: 코드값을 정답으로 채택)'),
 C('REWRITE', EN2 + ' §5.4 (2026-12-20 소유자: 코드값을 정답으로 채택)', [], [E_TOOL], 'PASS', '위와 같음 (삽).', '삽은 효과 블록에서만 채굴 속도가 레벨당 +0.10 오른다. (2026-12-20 소유자: 코드값을 정답으로 채택)'),
 C('REWRITE', EN2 + ' §5.4 (2026-12-20 소유자: 코드값을 정답으로 채택)', [], [E_TOOL], 'PASS', '위와 같음 (괭이).', '괭이는 효과 블록에서만 채굴 속도가 레벨당 +0.10 오른다. (2026-12-20 소유자: 코드값을 정답으로 채택)'),
 C('AUTO', EN2, [], [E_TOOL, E_MELEE], 'PASS', ''),
 C('AUTO', EN2, [], [E_MELEE], 'PASS', '+0 피해 = 바닐라.'),
 C('AUTO', EN2, ['EnhancementCatalogTest#unsupportedItemsRemainRejected'], [E_MELEE, E_FAM], 'PASS', ''),
 C('AUTO', EN2, [], [E_MOVE, RR, RW], 'PASS', ''),
 C('AUTO', EN2, [], [E_DUP], 'PASS', ''),
 # ------------------------------------------------------------ Stage 4B-2 (17)
 C('AUTO', EN2 + ' §5.3', [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2 + ' §5.3', [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_TRI], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_TRI], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PASS', '발사 후 +20 활로 바꿔도 화살 값 불변.'),
 C('AUTO', EN2, [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PASS', '다중 발사 3발 각각 1회.'),
 C('AUTO', EN2, [], [E_TRI], 'PASS', ''),
 C('AUTO', EN2, [], [E_MELEE], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW], 'PARTIAL', '다중 발사만 확인. 힘·관통·충성·집전·찌르기는 테스트 없음.'),
 C('AUTO', EN2, [], [E_BOW], 'PASS', ''),
 C('AUTO', EN2, [], [E_TRI], 'PASS', ''),
 C('AUTO', EN2, [], [E_ARROW], 'PARTIAL', '엔티티 저장→로드는 확인. 실제 청크 언로드는 테스트 없음.'),
 C('AUTO', EN2, [], [], 'NOT RUN', '쇠뇌 폭죽 경로 테스트 미작성.'),
 # ------------------------------------------------------------ Stage 4B-3 (16)
 C('AUTO', EN2 + ' §5.5 L130', [], [E_ARM], 'PASS', '이 항목은 수정 커밋 20eaa9e 전에는 FAIL (플레이어에 감소가 적용되지 않음).'),
 C('REWRITE', EN2 + ' §5.5 L130', [], [E_ARM], 'PASS', '수정 20eaa9e 이후 통과.', '+20 이상 한 부위는 사전 피해 2% 감소 (+30 수치는 폐기, 상한 +20).'),
 C('REWRITE', EN2 + ' §5.5 L127, L130', [], [E_ARM], 'PASS', '수정 20eaa9e 이후 통과.', '네 부위 +20은 8% 감소.'),
 C('AUTO', EN2 + ' §5.5 L130', [], [E_ARM], 'PASS', '수정 20eaa9e 이후 통과.'),
 C('AUTO', EN2 + ' §5.5', [], [E_PROT], 'PASS', ''),
 C('AUTO', EN2, [], [E_ARM], 'PASS', ''),
 C('AUTO', EN2, [], [E_ARM], 'PARTIAL', '손에 든 갑옷만 확인. 그 밖의 미지원 장비 착용은 테스트 없음.'),
 C('AUTO', EN2 + ' §5.5', [], [E_ARM], 'PASS', ''),
 C('EYES', EN2, [], [RR, 'ReleaseEyesClientCapture'], 'EYES', '레벨 유지는 자동 확인. 툴팁은 캡처.'),
 C('AUTO', EN2, [], [E_ARM], 'PASS', ''),
 C('AUTO', EN2, [], [E_ARM], 'PASS', ''),
 C('AUTO', EN2 + ' §5.5 L130', [], [E_ARM], 'PASS', ''),
 C('AUTO', EN2, [], [E_ARM], 'PASS', ''),
 C('AUTO', EN2, [], [E_MOVE, RR, RW], 'PASS', ''),
 C('AUTO', EN2, [], [E_MELEE, E_TOOL], 'PASS', ''),
 C('AUTO', EN2, [], [E_BOW, E_TRI], 'PASS', ''),
 # ------------------------------------------------------------ Stage 4C (17)
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, ['AbilityCooldownsTest#cooldownKeyContainsNoItemIdentity'], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, ['AbilityCooldownsTest#deadlineAndRemainingTicksUseExclusiveReadyAtBoundary'], [A_PROBE], 'PASS', '40틱 뒤 정확히 해제.'),
 C('AUTO', S2, ['AbilityCooldownsTest#differentAbilityIdsAreIndependent'], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [RR, RW], 'PASS', '재접속은 플레이어 데이터 저장→로드 경로.'),
 C('AUTO', S2, [], [RR, RW], 'PASS', ''),
 C('AUTO', S2, ['AbilityCooldownsTest#cooldownKeyContainsNoItemIdentity'], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', 'Item#use만 사용; T2 능력용 C2S 패킷 등록 없음 (ModNetworking).'),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [E_WALK], 'PASS', '같은 CI 실행에서 강화 테스트 통과.'),
 C('AUTO', S2, [], [E_MELEE, E_TOOL], 'PASS', ''),
 C('AUTO', S2, [], [E_BOW], 'PASS', ''),
 C('AUTO', S2, [], [E_ARM], 'PASS', ''),
 # ------------------------------------------------------------ Stage 5A (28)
 C('AUTO', S2 + ' L50', ['T2EquipmentRecipeGameTests#exactLayoutsCraftThroughTheRealMenuWithoutAnyUnlock'], [A_FMELEE], 'PASS', '제작 경로는 플레이 루프 감사(B) 참조.'),
 C('AUTO', S2 + ' L50', [], [A_FMELEE], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [A_FMELEE], 'PASS', ''),
 C('CLOSE', S2 + ' L50 (tenth-hit sweep replaces always-on splash)', [], [], 'CLOSED', ''),
 C('CLOSE', S2 + ' L50', [], [], 'CLOSED', ''),
 C('CLOSE', S2 + ' L50', [], [], 'CLOSED', ''),
 C('CLOSE', S2 + ' L50', [], [], 'CLOSED', ''),
 C('CLOSE', S2 + ' L50', [], [], 'CLOSED', ''),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', ['FlameCombatMathTest#includesTargetsInsideCone'], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', ['FlameCombatMathTest#rejectsTargetOutsideAngle'], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', ['FlameCombatMathTest#includesRangeAndAngleBoundaries'], [A_CLEAVE], 'PASS', '반각 45°.'),
 C('REWRITE', S2 + ' L50 (2026-12-20 소유자: 코드값을 정답으로 채택: range 7, damage 10)', ['FlameCombatMathTest#rejectsTargetOutsideRange'], [A_CLEAVE, A_CONST], 'PASS', '2026-12-20 소유자: 코드값을 정답으로 채택 (7블록·피해 10, 과거 문서 4블록·피해 6). 7블록 밖 미적중과 상수 7/10을 단언.', '화염 가르기는 7블록 밖의 대상을 맞히지 않는다 (피해 10). (2026-12-20 소유자: 코드값을 정답으로 채택)'),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', '불 지속 41–60틱.'),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', ''),
 C('EYES', S2 + ' L50', [], ['ReleaseEyesClientCapture'], 'EYES', '입자는 캡처, 소리는 캡처 불가 (오디오 없음).'),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [A_CLEAVE], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [A_CLCD], 'PASS', '600틱 뒤 재사용.'),
 C('AUTO', S2 + ' L50', [], [A_CLCD], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [RR, RW], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [RR, RW], 'PASS', ''),
 C('AUTO', S2 + ' L50', [], [A_CLCD], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [E_WALK, E_MELEE], 'PASS', ''),
 C('AUTO', S2, [], [A_VAN, E_MELEE], 'PASS', ''),
 C('AUTO', S2, [], [A_VAN], 'PASS', ''),
 # ------------------------------------------------------------ Stage 5B (22)
 C('CLOSE', S2 + ' L50, L52 (F / Shift+F input removed; item right-click)', [], [], 'CLOSED', ''),
 C('AUTO', S2, [], [A_VAN], 'PASS', ''),
 C('AUTO', S2, [SMOKE], [], 'PASS', 'server-smoke 작업.'),
 C('AUTO', S2, [], [A_CLEAVE, A_BLADE], 'PASS', ''),
 C('CLOSE', S2 + ' L50, L52 (no activation request packet exists)', [], [], 'CLOSED', 'T2 능력 활성화 C2S 패킷 자체가 없음.'),
 C('AUTO', S2, [], [A_CLEAVE, A_BLADE], 'PASS', '클라이언트가 보낼 패킷이 없고 서버가 모두 계산.'),
 C('REWRITE', S2 + ' L50', [], [A_CLEAVE, A_BLADE], 'PASS', '', '우클릭 한 번은 능력을 한 번만 발동한다.'),
 C('REWRITE', S2 + ' L50', ['SuccessfulHitCounterTest#triggersExactlyOnEveryTenthRecordedHit'], [A_FMELEE, A_SWEEP], 'PASS', '', '일반 근접과 10번째 성공 타격 휩쓸기가 동작한다.'),
 C('AUTO', S2 + ' L50', [], [A_CLCD], 'PASS', ''),
 C('AUTO', S2, [], [A_WMELEE], 'PASS', ''),
 C('AUTO', S2, ['WindCombatMathTest#pathIncludesForwardBoundaryButNotOffPathOrBeyondRange'], [A_BLADE], 'PASS', ''),
 C('AUTO', S2, [], [A_BLADE], 'PASS', ''),
 C('AUTO', S2, [], [A_BLADE], 'PASS', ''),
 C('AUTO', S2, [], [A_BLCD], 'PASS', ''),
 C('CLOSE', S2 + ' L52 (Wind Step removed)', [], [], 'CLOSED', ''),
 C('AUTO', S2, ['AbilityCooldownsTest#cooldownKeyContainsNoItemIdentity'], [A_BLCD], 'PASS', ''),
 C('AUTO', S2, [], [RR, RW], 'PASS', ''),
 C('AUTO', S2, [], [A_CLCD, A_BLCD], 'PASS', ''),
 C('AUTO', S2, [], [A_PROBE], 'PASS', ''),
 C('AUTO', S2, [], [E_WALK], 'PASS', ''),
 C('AUTO', S2, [], [A_VAN], 'PASS', ''),
 C('REWRITE', S2 + ' L50', [], [A_SWEEP], 'PASS', '', '불꽃검 10번째 타격 휩쓸기가 그대로 동작한다.'),
 C('AUTO', S2, [SMOKE], [], 'PASS', 'server-smoke, client-smoke 작업.'),
 # ------------------------------------------------------------ Stage 6 (33)
 C('REWRITE', IDX + ' L292 (Tungsten removed 2026-11-13)', [], [M_REG], 'PASS', '', '네 광물(티타늄·미스릴·이더리움·아다만티움)의 광석/잔해·재료·저장 블록이 존재한다.'),
 C('AUTO', 'build.gradle validateStage6Data', ['build.gradle'], ['ReleaseEyesClientCapture'], 'PARTIAL', 'validateStage6Data가 아이템 모델 참조를 확인. 텍스처·UV는 캡처로 사람 확인.'),
 C('EYES', IDX, [], [], 'EYES', '크리에이티브 탭 화면 캡처는 이번에 만들지 않음.'),
 C('DECISION', RES + ' L14-24 (Titanium -16..80, peak 32)', ['tools/etherium-sampling/run_sampling.sh'], [SAMPLE, SAMPLE2], 'DECISION', '측정: 블록 Y -19..69 / -19..79, 9블록 창 최빈 28 / 30. 범위가 광맥 시작점 기준인지 블록 기준인지, "근처"의 허용 폭이 정의되지 않음.'),
 C('CLOSE', IDX + ' L292', [], [], 'CLOSED', ''),
 C('AUTO', RES + ' L14-24', [], [SAMPLE, SAMPLE2], 'PASS', 'Y -63..0; 다이아몬드 대비 0.169 / 0.168.'),
 C('AUTO', RES + ' L14-24', [], [SAMPLE, SAMPLE2], 'PASS', 'Y -32..63 / -32..64; 다이아몬드 대비 0.239 / 0.261.'),
 C('AUTO', RES + ' (F-3)', ['AdamantiumF3WorldgenTest#adamantiumIsRegisteredOnlyForNetherBiomes', 'AdamantiumF3WorldgenTest#shippedOriginRangeConfinesEveryBlockToY8Through22', 'docs/audits/wave13b/adamantium/results'], [], 'PASS', '기존 wave13b 표본 8개: 잔해 대비 0.48–0.52.'),
 C('DECISION', RES, [], [SAMPLE, SAMPLE2], 'DECISION', '하늘이 보이는 블록: 티타늄 2 / 5, 미스릴 0 / 0, 이더리움 0 / 1. "스팸" 기준 수치 없음.'),
 C('AUTO', RES, [], [SAMPLE, SAMPLE2], 'NOT RUN', '다이아몬드 24.1 / 24.1 블록/청크는 측정했지만 모드 없는 기준 실행과 비교하지 않음.'),
 C('AUTO', RES + ' L60-90; docs/STAGE_6_MATERIALS.md', [], [M_HARV], 'PASS', '티타늄=철 도구, 미스릴·이더리움·아다만티움=다이아몬드 도구.'),
 C('AUTO', RES + ' L60-90', [], [M_HARV], 'PASS', ''),
 C('REWRITE', IDX + ' L292', [], [M_SILK], 'PASS', '', '섬세한 손길은 네 광석/잔해 블록 자체를 준다.'),
 C('REWRITE', IDX + ' L292; ' + T2C + ' (Etherium)', ['EtheriumFortuneGameTests#stoneEtheriumOreFortuneKeepsBaseDropAndThinsExtras'], [M_FORT], 'PASS', '', '행운은 티타늄·미스릴 드롭을 늘리고, 이더리움은 기본 드롭을 유지한 채 추가분만 20%로 줄인다.'),
 C('AUTO', RES, [], [M_FORT], 'PASS', ''),
 C('REWRITE', IDX + ' L292', [], [M_DROP], 'PASS', '', '티타늄 광석은 원석 티타늄을 준다 (텅스텐 없음).'),
 C('AUTO', RES, [], [M_DROP], 'PASS', ''),
 C('AUTO', RES, [], [M_DROP], 'PASS', ''),
 C('AUTO', RES, [], [M_DROP], 'PASS', '3–7 XP.'),
 C('AUTO', RES, [], [M_DROP], 'PASS', ''),
 C('AUTO', RES, [], [M_SMELT], 'PASS', ''),
 C('CLOSE', IDX + ' L292', [], [], 'CLOSED', ''),
 C('AUTO', RES, [], [M_SMELT], 'PASS', ''),
 C('REWRITE', T2C + ' §18', [], [M_SMELT], 'PASS', '', '미스릴은 제련 단계가 없고, 이더리움은 제련하면 이더리움 조각이 된다.'),
 C('REWRITE', IDX + ' L292', [], [M_STORE], 'PASS', '', '네 저장 블록 제작법이 재료 9개를 정확히 소모한다.'),
 C('REWRITE', IDX + ' L292', [], [M_STORE], 'PASS', '', '네 저장 블록은 재료 9개로 풀린다.'),
 C('AUTO', IDX, [], [E_WALK], 'PASS', ''),
 C('AUTO', IDX, [], [A_CLEAVE, A_BLADE], 'PASS', ''),
 C('AUTO', IDX, [SMOKE], [], 'PASS', 'server-smoke, client-smoke 작업.'),
 C('AUTO', IDX, [], [M_HARV], 'PARTIAL', '바닐라 채굴은 확인. 바닐라 월드 생성 비교 실행은 없음.'),
 C('REWRITE', RES + ' L14-24', [], [SAMPLE, SAMPLE2], 'DECISION', '9블록 창 최빈 Y: 미스릴 -50 / -50 (권위 -48), 이더리움 13 / 17 (16), 티타늄 28 / 30 (32). 상단 16블록 비중: 미스릴 9.1% / 8.4%. "희박한 상단 꼬리" 기준 없음.', '새 청크를 표본해 미스릴 정점 -48 부근과 상단 꼬리를 측정한다 (텅스텐 부분 삭제).'),
 C('AUTO', RES, [], [SAMPLE, SAMPLE2], 'PASS', '티타늄 돌 66,500 / 심층암 9,358; 이더리움 5,319 / 2,134; 미스릴 13 / 5,268 (범위 대부분이 심층암).'),
]

# ---------------------------------------------------------------- non-checkbox groups (classification by order within group)
P, PA, NR, EY, DE = 'PASS', 'PARTIAL', 'NOT RUN', 'EYES', 'DECISION'
G7 = [
 ('AUTO', ['FishingPlayLoopClientGameTest'], PA, '실제 클라이언트 캐스팅 (Accessory Client GameTest Acceptance).'),
 ('AUTO', ['FishingPlayLoopClientGameTest'], PA, '찌가 물에 떨어지고 입질까지 진행. 움직임 자체는 눈 확인.'),
 ('AUTO', ['FishingPlayLoopClientGameTest'], PA, ''),
 ('AUTO', [], NR, '미끼 효과 테스트 미작성.'),
 ('AUTO', [], NR, '내구도 소모 테스트 미작성.'),
 ('REWRITE', ['FishingPlayLoopClientGameTest'], P, '2026-12-20 소유자: 코드값을 정답으로 채택 (좌클릭; 백로그는 Stage 7 구현 당시의 Shift+우클릭). 클라이언트 테스트가 허공 좌클릭으로 열기와 우클릭 캐스팅을 단언.', '낚싯대를 들고 허공을 좌클릭하면 낚시 장비 UI가 열리고, 일반 우클릭은 그대로 캐스팅한다. (2026-12-20 소유자: 코드값을 정답으로 채택)'),
 ('AUTO', ['FishingPlayLoopClientGameTest'], P, '잘못된 계열 거부 포함.'),
 ('AUTO', ['FishingPlayLoopClientGameTest'], P, ''),
 ('AUTO', ['FishingRodCloseClientGameTest'], PA, '닫기 경로 일부.'),
 ('AUTO', [RR, RW], PA, '재시작 유지는 확인 (낚싯대 2개 로드아웃). 상자 이동·드롭·이동은 테스트 없음.'),
 ('AUTO', [RR], P, '두 낚싯대 독립 로드아웃.'),
 ('AUTO', ['FishingLogicTest#higherReelsIncludeLowerSpeciesWithoutChangingWeights'], PA, ''),
 ('AUTO', ['FishingLogicTest#higherReelsIncludeLowerSpeciesWithoutChangingWeights'], P, ''),
 ('AUTO', ['FishingLogicTest#insufficientMinnowDoesNotBlockEncounterButDeniesCapture'], P, ''),
 ('AUTO', ['FishingLogicTest#higherReelsIncludeLowerSpeciesWithoutChangingWeights'], PA, ''),
 ('AUTO', ['FishingLogicTest#exactCrankbaitDistributionsAreComplete'], P, ''),
 ('AUTO', ['FishingLogicTest#exactCrankbaitDistributionsAreComplete'], P, ''),
 ('EYES', ['FishingPlayLoopClientGameTest', 'FishingTimingTest#difficultyControlsOnlyDeterministicMarkerSpeed'], EY, '마커 속도 규칙은 자동, 화면은 눈 확인.'),
 ('AUTO', ['FishingPlayLoopClientGameTest', 'FishingTimingTest#zonesClassifyAndApplyCaptureProbabilities', 'FishingTimingTest#timeoutBoundaryIsExplicit'], PA, '지연 상황은 테스트 없음.'),
 ('AUTO', ['FishingChallengeRulesTest#lifecycleInvalidationCoversDeathTravelHookRemovalAndRodRemoval'], PA, 'UI가 남지 않는지는 클라이언트 확인 필요.'),
 ('REWRITE', ['FishingLogicTest#gradeMultipliersAndSizeValueRemainBounded', 'FishingLogicTest#randomSizeRollsStayBoundedAndIgnoreGradeAndModules'], PA, '현행: 길이에 따른 무게 (Stage 3). 툴팁은 눈 확인.'),
 ('AUTO', [RR, RW], P, '등급 4, 길이 523, 무게 41 유지.'),
 ('AUTO', [], NR, '서로 다른 물고기 합쳐짐 테스트 미작성.'),
 ('REWRITE', ['build.gradle'], PA, '현행 제작법 9개 (Tier I–III, Stage 3). validateFishingResources가 파일 확인; 제작대 소비는 테스트 없음.'),
 ('AUTO', [E_WALK, A_CLEAVE, M_HARV], P, ''),
 ('AUTO', [SMOKE], P, 'server-smoke, client-smoke 작업.'),
]
# Stage 8A: Bomb (7), Leap (8), Regression (5)
G8A = [
 ('DECISION', ['ZombieVariantRulesTest#customChanceHasExclusiveUpperBoundary'], DE, '확률 상수는 확인. "예상 빈도"는 관찰 기준 없음.'),
 ('EYES', ['ReleaseEyesClientCapture'], EY, 'TNT 투구 캡처. 드롭 없음은 테스트 없음.'),
 ('EYES', [], EY, ''),
 ('AUTO', ['ZombieVariantRulesTest#bombDamageFallsOffWithinRadiusAndStopsOutside'], PA, '30틱 경고 흐름 자체는 테스트 없음.'),
 ('AUTO', ['ZombieVariantRulesTest#bombDamageFallsOffWithinRadiusAndStopsOutside'], PA, '넉백은 테스트 없음.'),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, '변형 저장 테스트 미작성.'),
 ('EYES', [], EY, ''),
 ('AUTO', ['ZombieVariantRulesTest#leapRangeIncludesBothBoundaries'], PA, '경고의 "읽기 쉬움"은 눈 확인.'),
 ('EYES', [], EY, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['ZombieVariantRulesTest#leapCooldownAndDamageAreFixed'], PA, ''),
 ('AUTO', ['ZombieVariantRulesTest#leapCooldownAndDamageAreFixed'], PA, '120틱 상수 확인.'),
 ('AUTO', [], NR, ''),
 ('AUTO', ['ZombieVariantRulesTest#nonNaturalAndClassifiedZombiesStayNormal'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [SMOKE], P, ''),
 ('AUTO', [SMOKE], P, ''),
 ('AUTO', [SMOKE], P, ''),
]
G8B = [
 ('DECISION', ['MiningGiantRulesTest#naturalSpawnRequiresLowAltitudeAndExclusiveChanceBoundary'], DE, 'Y·확률 규칙은 확인. "지배하지 않음"은 기준 없음.'),
 ('EYES', ['ReleaseEyesClientCapture'], EY, ''),
 ('EYES', ['ReleaseEyesClientCapture'], EY, '손의 곡괭이는 캡처. 드롭 없음은 테스트 없음.'),
 ('AUTO', ['MiningGiantRulesTest#cooldownAndPrototypeDamageAreFixed'], PA, ''),
 ('EYES', [], EY, ''),
 ('EYES', [], EY, ''),
 ('EYES', [], EY, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['MiningGiantRulesTest#cleaveTriggerIncludesRangeAndCooldownBoundaries', 'MiningGiantRulesTest#cleaveRejectsInvalidTargetAndAirborneGiant'], P, '규칙 수준.'),
 ('EYES', [], EY, ''),
 ('AUTO', ['MiningGiantRulesTest#fixedCorridorPermitsSidewaysCounterplay'], P, '규칙 수준.'),
 ('AUTO', ['MiningGiantRulesTest#fixedCorridorPermitsSidewaysCounterplay'], PA, ''),
 ('AUTO', ['MiningGiantRulesTest#cleaveTriggerIncludesRangeAndCooldownBoundaries'], P, '규칙 수준.'),
 ('EYES', [], EY, ''),
 ('AUTO', ['MiningGiantRulesTest#warningCancelsIfTargetOrFootingBecomesInvalid'], PA, ''),
 ('AUTO', ['MiningGiantRulesTest#warningCancelsIfTargetOrFootingBecomesInvalid'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('EYES', [], EY, ''),
 ('AUTO', ['ZombieVariantRulesTest#bombDamageFallsOffWithinRadiusAndStopsOutside', 'ZombieVariantRulesTest#leapRangeIncludesBothBoundaries'], PA, ''),
 ('AUTO', ['ZombieVariantRulesTest#leapCooldownAndDamageAreFixed'], PA, ''),
 ('AUTO', ['ZombieVariantRulesTest#nonNaturalAndClassifiedZombiesStayNormal'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [SMOKE], P, ''),
 ('AUTO', [SMOKE], P, ''),
 ('AUTO', [SMOKE], P, ''),
]
G9A = [
 ('AUTO', [], NR, ''),
 ('EYES', ['ReleaseEyesClientCapture'], EY, ''),
 ('AUTO', ['SkeletonKingGameTests#kingHealthAndGuardOwnershipSurviveEntityReload'], PA, ''),
 ('AUTO', [], NR, ''),
 ('EYES', [], EY, ''),
 ('EYES', [], EY, ''),
 ('EYES', ['ReleaseEyesClientCapture'], EY, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['SkeletonKingGameTests#kingHealthAndGuardOwnershipSurviveEntityReload'], PA, '보스 바 복원은 테스트 없음.'),
 ('AUTO', ['SkeletonKingGameTests#kingHealthAndGuardOwnershipSurviveEntityReload'], PA, ''),
 ('EYES', [], EY, ''),
 ('AUTO', ['SkeletonKingRulesTest#barrageHasEightEvenlySpacedArrowsAcrossThirtyDegrees'], P, '규칙 수준.'),
 ('EYES', ['SkeletonKingRulesTest#barrageHasEightEvenlySpacedArrowsAcrossThirtyDegrees'], EY, '30도 퍼짐 상수는 자동, "느낌"은 눈 확인.'),
 ('AUTO', [], NR, ''),
 ('AUTO', ['SkeletonKingRulesTest#cooldownBoundariesAreInclusiveAndAbilitySpecific'], P, ''),
 ('AUTO', ['SkeletonKingGameTests#targetSwitchCancelsPendingBarrage'], PA, ''),
 ('AUTO', [], NR, ''),
 ('EYES', [], EY, ''),
 ('EYES', [], EY, ''),
 ('AUTO', ['SkeletonKingRulesTest#guardCapSkipsSummonButAllowsAnotherReadyAbility', 'SkeletonKingRulesTest#loadedGuardCapAndMissingOwnerGraceAreBounded'], P, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['SkeletonKingRulesTest#cleanupOnlyDestroysOwnedEncounterForTerminalRemoval', 'SkeletonKingRulesTest#loadedGuardCapAndMissingOwnerGraceAreBounded'], PA, ''),
 ('AUTO', ['SkeletonKingRulesTest#loadedGuardCapAndMissingOwnerGraceAreBounded'], PA, ''),
 ('EYES', [], EY, ''),
 ('AUTO', ['SkeletonKingRulesTest#curseEligibilityIsBoundedAndRejectsInvalidPlayers'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['SkeletonKingRulesTest#curseEligibilityIsBoundedAndRejectsInvalidPlayers'], PA, ''),
 ('AUTO', ['SkeletonKingRulesTest#cooldownBoundariesAreInclusiveAndAbilitySpecific'], P, ''),
 ('AUTO', ['SkeletonKingRulesTest#cleanupOnlyDestroysOwnedEncounterForTerminalRemoval'], PA, ''),
 ('AUTO', ['SkeletonKingRulesTest#cleanupOnlyDestroysOwnedEncounterForTerminalRemoval'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['SkeletonKingGameTests#targetSwitchCancelsPendingBarrage'], PA, '탄막만 확인.'),
 ('AUTO', ['SkeletonKingRulesTest#persistentIdentityKeysAreStableAndSeparate'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', ['ZombieVariantRulesTest#nonNaturalAndClassifiedZombiesStayNormal', 'MiningGiantRulesTest#cooldownAndPrototypeDamageAreFixed'], PA, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [], NR, ''),
 ('AUTO', [SMOKE], P, ''),
 ('AUTO', [CLIENTACC], P, '전용 서버 접속 클라이언트 테스트.'),
 ('AUTO', [SMOKE], P, ''),
]
ACT = {
 'R-01': ('AUTO', ['St01RoyalChestGameTests#actualD1NbtRegistersEveryRotationMirrorAndTranslation'], PA, '구조물 NBT·회전 등록은 확인. 자연 생성 위치 관찰은 사람.'),
 'R-02': ('AUTO', ['TombGuardianGameTests#royalChestInteractionIsIdempotentAndNeverDuplicatesTheGuardian', 'RoyalChestGameTests#bothChestsStaySealedUntilNormalDefeatThenGenerateOnFirstDirectOpen'], P, ''),
 'R-03': ('AUTO', ['TombGuardianGameTests#guardianLeavingWithoutDyingAllowsARetry', 'TombGuardianGameTests#interruptedEncounterIsResolvedOnTheNextInteraction'], P, ''),
 'R-04': ('AUTO', ['RoyalChestGameTests#hoppersCannotInsertOrExtractBeforeOrAfterDefeat', 'RoyalChestGameTests#miningAndExplosionsNeverDestroyAChestEvenWhenEmpty'], P, ''),
 'R-05': ('AUTO', ['TombGuardianGameTests#killingTheBoundGuardianDefeatsTheTombOnceAndRefusesRespawn', 'RoyalChestGameTests#bothChestsStaySealedUntilNormalDefeatThenGenerateOnFirstDirectOpen'], P, ''),
 'R-06': ('AUTO', ['RoyalChestGameTests#firstGenerationRandomlyPlacesEveryStackUsingTheChestRewardStream', 'RoyalChestGameTests#everyRewardItemIsRegisteredAndWorstCaseFitsEachChest', 'RoyalChestRuntimeTest#accessoryUnifiedOntoPrimaryAtTwentyPercentRate', 'RoyalChestRuntimeTest#catalystUnifiedOntoPrimaryAtFivePercentRate'], P, 'STAT 항목은 규칙 수준 확률로 확인.'),
 'R-07': ('AUTO', ['RoyalChestGameTests#menuIsWithdrawOnlyAcrossEveryInsertionPath'], P, ''),
 'R-08': ('AUTO', ['RoyalChestGameTests#aSecondOpeningNeverRegeneratesAndWithdrawalsPersist'], P, ''),
 'R-09': ('AUTO', ['RoyalChestGameTests#hoppersCannotInsertOrExtractBeforeOrAfterDefeat', 'RoyalChestGameTests#miningAndExplosionsNeverDestroyAChestEvenWhenEmpty'], P, ''),
 'R-10': ('AUTO', ['RoyalChestGameTests#twoPlayersOpeningInTheSameTickShareOneGeneration'], P, ''),
 'R-11': ('AUTO', ['St01RoyalChestGameTests#royalInventorySurvivesNormalServerProcessRestart', 'TombGuardianGameTests#tombEncounterStateSurvivesProcessRestart', '.github/workflows/st01-royal-chest-runtime.yml', '.github/workflows/tomb-guardian-restart.yml'], P, ''),
 'R-12': ('DECISION', ['RoyalChestRuntimeTest#singlePrimaryRegistrationHasNoSecondaryByDefault'], DE, 'RECORD ONLY [GAP]: SECONDARY·보물고 상자 규칙 없음.'),
 'A-01': ('DECISION', ['St03PremiumLootTest#optionACategoryWeightsRenormalizeWhenRunesUnavailable'], DE, 'RECORD ONLY [GAP]: T1 장신구 7종 중 4종(combo, crisis_escape, heavy_buffer, status_resilience)만 ST-03 프리미엄 전리품에 있고, double_jump·sprint_acceleration·sustained_recovery는 생존 획득처 없음 (PR #401 플레이 루프 감사 Q4).'),
 'A-02': ('AUTO', ['T2StructureChestAccessoriesTest#exactlyFourApprovedTablesAreTargeted', 'T2StructureChestAccessoriesTest#chancesAndSharedPoolItemsMatchQ01ToQ10', 'T2StructureChestAccessoriesTest#vanillaTablesNotOverriddenAndRegisteredExactlyOnce'], P, ''),
 'A-03': ('AUTO', ['T2StructureChestAccessoriesTest#sourceBuildsOneAdditivePoolPerTableWithEqualWeightsAndNoOtherTables'], PA, '실제 상자 블록 엔티티 첫 열기 경로 테스트 없음.'),
 'A-04': ('EYES', ['AccessoryVisualClientGameTest', 'AccessoryInventoryLayoutClientGameTest'], EY, 'Accessory Client GameTest Acceptance 산출물에 캡처 있음.'),
 'A-05': ('AUTO', ['AccessoryEquipmentGameTests#categoryValidationAndStackComponentsArePreserved', 'AccessoryEquipmentGameTests#shiftClickMovesAccessoriesBothDirectionsAndRejectsReplay', 'AccessoryLifecycleGameTests#categorySlotsPreventDuplicatesAndOnlyCombatCanBeActive'], P, ''),
 'A-06': ('AUTO', ['AccessoryLifecycleGameTests#accessoriesSurviveRepeatedServerRestarts', 'AccessoryLifecycleGameTests#accessoriesSurviveNetherAndEndTransfers', 'AccessoryLifecycleGameTests#accessoryDeathDropsOnceAndRespawnStartsEmpty', 'AccessoryLifecycleGameTests#keepInventoryRetainsStacksAndMetadataWithoutDrops'], P, ''),
 'A-07': ('AUTO', ['T1AccessoryGameTests#fourthChargedMeleeAddsWeaponDamage', 'T1AccessoryGameTests#absorbedFourthHitDoesNotRepeatBonusAndDragonPartsAreCombatTargets', 'T1AccessoryGameTests#invalidHitsDoNotRefreshComboTimeoutAndUnequipResetsImmediately'], P, ''),
 'A-08': ('AUTO', ['T1AccessoryGameTests#shockwaveHasStrictThresholdAndNoTargetRequirement'], PA, '회복 4·90초 쿨다운은 이 테스트 이름 범위 밖.'),
 'A-09': ('AUTO', ['T1AccessoryGameTests#bufferUsesPostArmorDamageBeforeLethalHealthLoss', 'T1AccessoryGameTests#armorPreventsBufferThresholdAndPlusZeroPassivesUseTheirOwnBounds'], PA, '60초 쿨다운은 이 테스트 이름 범위 밖.'),
 'A-10': ('AUTO', ['T1AccessoryGameTests#harmfulEffectsAreShortenedOncePerApplicationAndInputIsNotMutated'], P, ''),
 'A-11': ('AUTO', ['T1AccessoryGameTests#healingRestartsAfterDamageAndSprintMultipliesFinalSpeed'], PA, ''),
 'A-12': ('AUTO', ['T1AccessoryGameTests#healingRestartsAfterDamageAndSprintMultipliesFinalSpeed'], PA, ''),
 'A-13': ('AUTO', ['T1AccessoryGameTests#jumpChecksAirUseAndPreservesOnlineCooldownThroughReload', 'T1AccessoryClientGameTest'], P, ''),
 'A-14': ('AUTO', ['AccessoryAbilityGameTests#cooldownContinuesUnequippedAndSurvivesSaveLoad', 'AccessoryAbilityGameTests#cooldownSurvivesDeathRespawnAndDimensionTravel', 'AccessoryAbilityGameTests#ringOfLifeRequiresRecoveryAboveThresholdBeforeReactivation', 'AccessoryAbilityGameTests#armedRingActivatesOnceWhenCooldownExpiresAtLowHealth', 'AccessoryAbilityGameTests#accessoryCooldownSurvivesProcessRestart'], P, ''),
 'A-15': ('AUTO', ['AccessoryLifecycleGameTests#twoPlayersKeepIndependentLoadoutsAndCategoryRules'], PA, 'PvP 조건 충격파는 테스트 없음.'),
 'S-01': ('AUTO', ['SkyTowerGameTests#newWorldRegistrationLifecycleConfiguresAllNineVaultsIdempotently', '.github/workflows/sky-islands-validation.yml'], PA, '자연 생성 관찰은 사람.'),
 'S-02': ('AUTO', ['SkyTowerVaultRewardsTest#eachSiteHasExactlyEightNormalVaultsAcrossFourFloors', 'SkyTowerGameTests#newWorldRegistrationLifecycleConfiguresAllNineVaultsIdempotently'], P, ''),
 'S-03': ('AUTO', ['SkyTowerGameTests#fourRotationsPlaceAnchorsAndReleaseOnlyCompletedFloors', 'SkyTowerGameTests#rooftopVaultPlacementAndFacingAcrossAllRotations'], P, ''),
 'S-04': ('AUTO', ['SkyTowerGameTests#vaultUnlockNormalAndRooftopRewardIsolationAndStarCovenant'], PA, '8개 각각 열기는 테스트 없음.'),
 'S-05': ('AUTO', ['SkyTowerGameTests#vaultUnlockNormalAndRooftopRewardIsolationAndStarCovenant', 'SkyTowerGameTests#rooftopVaultEjectsStarCovenantViaVanillaVaultAndNeverInsertsIntoInventory'], P, ''),
 'S-06': ('AUTO', ['SkyTowerGameTests#realVanillaTrialCombatTwoPlayersRotatedHalfTurn', 'QuestVaultRewardGameTests#twoPlayersRewardedByTheSameVaultKeepSeparateEvidence'], PA, ''),
 'S-07': ('AUTO', ['SkyTowerVaultRewardsTest#appendRooftopStarCovenantForSiteQueuesRewardOnHitAndNeverDuplicates', 'SkyTowerGameTests#rooftopVaultEjectsStarCovenantViaVanillaVaultAndNeverInsertsIntoInventory'], P, '강제 적중 경로.'),
 'S-08': ('AUTO', ['SkyTowerGameTests#rooftopReconcileFromChunkLoadIsDeferredAndPreservesRewardState'], PA, '재접속·재시작은 테스트 없음.'),
 'S-09': ('EYES', [], EY, 'RECORD ONLY: 정상 획득 관찰.'),
 'S-10': ('AUTO', ['SkyTowerGameTests#foreignBlocksEntitiesAndReplacedBarriersAreNeverOverwrittenOrAdopted'], PA, ''),
}

# ---------------------------------------------------------------- parse
# Line numbers refer to the backlog as it was on main 306d6ae8 (before the 2026-12-20 marks); ids are the stable link.
import subprocess
lines = subprocess.run(['git', '-C', ROOT, 'show', BASE + ':docs/LIVE_VALIDATION_BACKLOG.md'], capture_output=True, text=True, check=True).stdout.split('\n')
SECTIONS = [  # (start line, prefix) for checkbox items, by heading
    ('## Oct 7', 'OCT7'), ('## Stage 3', 'S3'), ('## Stage 4A', '4A'), ('## Stage 4B-1', '4B1'), ('## Stage 4B-2', '4B2'),
    ('## Stage 4B-3', '4B3'), ('## Stage 4C', '4C'), ('## Stage 5A', '5A'), ('## Stage 5B', '5B'), ('## Stage 6', '6'),
    ('## Stage 7', '7'), ('## Stage 8A', '8A'), ('## Stage 8B', '8B'), ('## Stage 9A', '9A'),
]
rows, counters, sec = [], {}, None
ci = 0
for n, line in enumerate(lines, 1):
    for head, pre in SECTIONS:
        if line.startswith(head):
            sec = pre
    if line.startswith('# Grand Unified'):
        sec = 'ACT'
    text = None
    if re.match(r'^- \[ \] ', line):
        c = CHECK[ci]; ci += 1
        counters[sec] = counters.get(sec, 0) + 1
        rid = f'LV-{sec}-{counters[sec]:02d}'
        text = re.sub(r'^- \[ \] ', '', line)
        rows.append(dict(id=rid, line=n, group='checkbox', text=text, **c))
    elif sec == '6' and line.startswith('- LIVE PENDING: Inspect all material'):
        rows.append(dict(id='LV-6T-01', line=n, group='stage6-texture', text=line[2:], cls='EYES', auth='docs/APPROVED_MATERIAL_TEXTURES.md',
                         existing=['build.gradle'], new=['ReleaseEyesClientCapture'], result='EYES', note='블록 면·아이템 아이콘 캡처.', rewrite=''))
    elif sec in ('7', '8A', '8B', '9A') and re.match(r'^- \*\*LIVE PENDING', line):
        counters[sec] = counters.get(sec, 0) + 1
        g = {'7': G7, '8A': G8A, '8B': G8B, '9A': G9A}[sec]
        k = counters[sec] - 1
        cls, tests, res, note, *rw = g[k]
        auth = {'7': F3 + ' (Stage 7 is historical where it conflicts)', '8A': 'docs/LIVE_VALIDATION_BACKLOG.md Stage 8A (configured values)',
                '8B': 'docs/LIVE_VALIDATION_BACKLOG.md Stage 8B (configured values)', '9A': 'docs/LIVE_VALIDATION_BACKLOG.md Stage 9A (configured values)'}[sec]
        new = [t for t in tests if t.startswith(('Release', 'docs/validation'))] if False else []
        rows.append(dict(id=f'LV-{sec}-{counters[sec]:02d}', line=n, group='stage' + sec, text=line[2:], cls=cls, auth=auth,
                         existing=[t for t in tests if t != 'ReleaseEyesClientCapture' and not t.startswith(('Release', RR))],
                         new=[t for t in tests if t == 'ReleaseEyesClientCapture' or t.startswith(('Release', RR)) or t == RW],
                         result=res, note=note, rewrite=rw[0] if rw else ''))
    elif sec == 'ACT':
        m = re.match(r'^#### ([RAS]-\d\d) — (.*)$', line)
        if m:
            cls, tests, res, note = ACT[m.group(1)]
            group = {'R': 'ACT-03', 'A': 'ACT-04', 'S': 'ACT-05'}[m.group(1)[0]]
            rows.append(dict(id=f'LV-{group}-{m.group(1)}', line=n, group=group, text=m.group(2), cls=cls, auth='see item Expected line (I06 / D13Q / UI / CD / D01 / P4 / REW / STQ)',
                             existing=tests, new=[], result=res, note=note, rewrite=''))
assert ci == len(CHECK) == 175, (ci, len(CHECK))
for g, want in (('stage7', len(G7)), ('stage8A', len(G8A)), ('stage8B', len(G8B)), ('stage9A', len(G9A))):
    got = sum(1 for r in rows if r['group'] == g)
    assert got == want, (g, got, want)

def evidence(r):
    ev = []
    if any(t.startswith(('Release', RR)) or t == 'ReleaseEyesClientCapture' for t in r['new']):
        if any(t != 'ReleaseEyesClientCapture' and t.startswith(('Release',)) for t in r['new']):
            ev.append(NEW_RUN)
        if 'ReleaseEyesClientCapture' in r['new']:
            ev.append(EYES_RUN)
    if RR in r['new'] or RW in r['new'] or RR in r['existing']:
        ev.append(RESTART_RUN)
    if any(t.startswith('docs/validation/evidence') for t in r['new']):
        ev.append('ore sampling (local, 2 seeds): docs/validation/evidence/release1220__{1,2}.json')
    if r['existing']:
        ev.append(MAIN_RUN)
    if OWNER_ADOPTED in r['note'] or OWNER_ADOPTED in r['auth']:
        ev.append(PREP_RUN)
    return ' · '.join(dict.fromkeys(ev)) or '—'

def refs(ts):
    out = []
    for t in ts:
        if t.startswith('docs/validation/evidence'):
            out.append(t)
        elif t == 'tools/etherium-sampling/run_sampling.sh' or t.startswith('docs/audits') or t.startswith('src/main/resources'):
            out.append(t)
        else:
            out.append(ref(t))
    return out

for r in rows:
    r['evidence'] = evidence(r)
    r['existing_refs'] = refs(r['existing'])
    r['new_refs'] = refs(r['new'])

# ---------------------------------------------------------------- write
out_dir = os.path.join(ROOT, 'docs/validation')
os.makedirs(out_dir, exist_ok=True)
cols = ['id', 'source_line', 'original_text', 'class', 'authority', 'existing_test', 'new_test', 'evidence', 'result', 'note', 'current_design_line']
def clean(s):
    return s.replace('\t', ' ').replace('\n', ' ')
with open(os.path.join(out_dir, 'RELEASE_VALIDATION_MATRIX_2026-12-20.tsv'), 'w', encoding='utf-8') as f:
    f.write('\t'.join(cols) + '\n')
    for r in rows:
        f.write('\t'.join(clean(x) for x in [r['id'], f"docs/LIVE_VALIDATION_BACKLOG.md@306d6ae8:{r['line']}", r['text'], r['cls'], r['auth'],
                                            '; '.join(r['existing_refs']), '; '.join(r['new_refs']), r['evidence'], r['result'], r['note'], r['rewrite']]) + '\n')

def count(group_filter):
    sel = [r for r in rows if group_filter(r)]
    res = {}
    for r in sel:
        res[r['result']] = res.get(r['result'], 0) + 1
    cls = {}
    for r in sel:
        cls[r['cls']] = cls.get(r['cls'], 0) + 1
    return len(sel), res, cls

ORDER = ['PASS', 'PARTIAL', 'NOT RUN', 'FAIL', 'BLOCKED', 'CLOSED', 'EYES', 'DECISION']
CORDER = ['AUTO', 'REWRITE', 'CLOSE', 'EYES', 'DECISION']
md = []
md.append('# Release validation matrix — 2026-12-20\n')
md.append('Source: `docs/LIVE_VALIDATION_BACKLOG.md` as of `main` 306d6ae8 (line numbers refer to that version; each item is marked in the backlog with its id) (175 checkbox items, then the non-checkbox groups). Generated by '
          '`scripts/release-validation/build_matrix.py`; the `.tsv` next to this file has the same rows with full paths.\n')
md.append('- **Class** — AUTO: checked by script or server; REWRITE: the original line is outdated, restated in current design and then checked; '
          'CLOSE: superseded (reason cited); EYES: needs a person; DECISION: current authority does not decide what "correct" is.\n'
          '- **Result** — PASS: an automated test asserts the whole item; PARTIAL: tests assert only part (the rest is named); NOT RUN: no test written; '
          'FAIL / BLOCKED: see the item; CLOSED; EYES: screenshots or a human check; DECISION: owner decision needed.\n'
          '- Existing tests were mapped by what each test asserts. New tests are under `src/gametest/java/dev/itzgamesgd/moreminecrafts/release/`.\n'
          f'- Evidence: new tests — {NEW_RUN}; restart harness — {RESTART_RUN}; EYES capture — {EYES_RUN}; existing tests — {MAIN_RUN}.\n'
          '- `56ae7936` (furnace save NPE on world-generated furnaces) is not on `main` and was not recreated here; no matrix test failed because of it. '
          f'It goes to `main` first through {FURNACE_PR}.\n'
          '- 2026-12-20 owner decision: the code values are correct for Flame Cleave range/damage (7/10), tool mining speed (+0.10/level) and the Stage 7 '
          f'fishing equipment menu input (left-click). LV-4B1-05/06/07, LV-5A-13 and LV-7-06 are REWRITE rows checked against those values ({PREP_RUN}).\n')
md.append('## Counts\n')
md.append('| Group | Items | ' + ' | '.join(ORDER) + ' |')
md.append('|---|---|' + '---|' * len(ORDER))
groups = [('Checkbox items (175)', lambda r: r['group'] == 'checkbox'), ('Stage 6 texture line', lambda r: r['group'] == 'stage6-texture'),
          ('Stage 7 bullets', lambda r: r['group'] == 'stage7'), ('Stage 8A bullets', lambda r: r['group'] == 'stage8A'),
          ('Stage 8B bullets', lambda r: r['group'] == 'stage8B'), ('Stage 9A bullets', lambda r: r['group'] == 'stage9A'),
          ('ACT-03 R-01…R-12', lambda r: r['group'] == 'ACT-03'), ('ACT-04 A-01…A-15', lambda r: r['group'] == 'ACT-04'),
          ('ACT-05 S-01…S-10', lambda r: r['group'] == 'ACT-05')]
for name, flt in groups:
    n, res, _ = count(flt)
    md.append(f'| {name} | {n} | ' + ' | '.join(str(res.get(k, 0)) for k in ORDER) + ' |')
md.append('\nClass counts for the 175 checkbox items: ' + ', '.join(f'{k} {count(lambda r: r["group"] == "checkbox")[2].get(k, 0)}' for k in CORDER) + '.\n')
md.append('Defect found and fixed: enhanced-armour damage reduction was never applied to players (`Player.actuallyHurt` overrides '
          '`LivingEntity.actuallyHurt`); fixed in commit `20eaa9e` (`PlayerArmorEnhancementMixin`) with `ReleaseEnhancementGameTests#enhancedArmourReducesIncomingDamageBeforeVanillaArmour`, '
          'which failed before the fix (leather +10: 97.6 vs 97.6) and passes after.\n')
for name, flt in groups:
    md.append(f'## {name}\n')
    md.append('| id | line | original text | class | authority | existing test | new test | evidence | result | note / current design line |')
    md.append('|---|---|---|---|---|---|---|---|---|---|')
    for r in [x for x in rows if flt(x)]:
        def short(ts):
            return '<br>'.join('`' + (t.split('/')[-1] if '/' in t and '#' not in t.split('/')[-1] else t.split('/')[-1]) + '`' for t in ts) or '—'
        note = r['note']
        if r['rewrite']:
            note = ('**현행:** ' + r['rewrite'] + (' ' + note if note else ''))
        txt = re.sub(r'\*\*LIVE PENDING[^*]*\*\*:?\s*', '', r['text']).replace('|', '\\|')
        md.append(f"| {r['id']} | {r['line']} | {txt} | {r['cls']} | {r['auth'].replace('|', '/')} | {short(r['existing_refs'])} | {short(r['new_refs'])} | {r['evidence']} | **{r['result']}** | {note.replace('|', '/')} |")
    md.append('')
open(os.path.join(out_dir, 'RELEASE_VALIDATION_MATRIX_2026-12-20.md'), 'w', encoding='utf-8').write('\n'.join(md) + '\n')
json.dump([{k: r[k] for k in ('id', 'line', 'group', 'cls', 'result', 'rewrite', 'note', 'existing_refs', 'new_refs', 'evidence')} for r in rows],
          open(os.path.join(ROOT, 'build', 'release_matrix.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('rows', len(rows))
for name, flt in groups:
    n, res, cls = count(flt)
    print(name, n, res, cls)
