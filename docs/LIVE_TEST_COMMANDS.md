# Cumulative live test command

Operator-only helper command for cumulative live validation. It deliberately calls the existing gameplay identities rather than implementing parallel test-only mob/equipment behavior.

## Give kits

- `/mmtest give enhancement` - 64 Enhancement Stones, Iron Sword, Iron Pickaxe, Iron Chestplate.
- `/mmtest give equipment` - Flame Sword and Wind Sword.
- `/mmtest give fishing` - vanilla Fishing Rod plus Reel, Crankbait and Minnow grades 1-5.
- `/mmtest give materials` - Stage 6 processed/raw custom materials.
- `/mmtest give shock` - three Thick Potions, Copper Ingots, and one ready-made Shock Potion; use
  the supplies to validate the actual Brewing Stand recipe separately from direct effect testing.
- `/mmtest give all` - all kits above.

Worldgen itself must still be tested in newly generated chunks; the materials kit does not validate ore placement.

## Spawn helpers

- `/mmtest spawn bomb`
- `/mmtest spawn leap`
- `/mmtest spawn mining_giant`
- `/mmtest spawn skeleton_king`

Zombie helpers create a normal Minecraft Zombie and assign the existing MoreMinecrafts variant state. Skeleton King uses the same existing Skeleton King state used by the legacy `/summonskeletonking` command. These commands therefore bypass natural spawn probability only, not the actual combat implementation.

## Permissions

All `/mmtest` commands require game-master/operator permission.

## Scope

This is validation infrastructure only. It does not alter natural spawn probabilities, progression, recipes, balance, or ordinary player access.

## Grand Unified 2026-11-12 helpers (existing commands; no code change)

Used by the ACT-03 / ACT-04 / ACT-05 checklist at the end of [`LIVE_VALIDATION_BACKLOG.md`](LIVE_VALIDATION_BACKLOG.md). All require operator permission. They exist in the baseline; this section only documents them.

### `/mmtomb` — Tomb Guardian encounter (royal chest PRIMARY)

- `/mmtomb status <x y z>` - prints `DORMANT`, `ACTIVE guardian=… presence=…` or `DEFEATED`, plus `sealed=true|false`, for the tomb whose anchor is the PRIMARY chest's **left half** position.
- `/mmtomb end <x y z>` - removes the bound guardian without a kill and releases the binding (retry allowed). Not a defeat.
- `/mmtomb start <anchor> [spawn]` - stands in for the royal-chest interaction (spawns the guardian) without needing a registered chest; does not exercise chest registration.
- `/mmtomb spawn` - an unbound guardian for combat checks (no tomb, completes nothing). `/mmtomb attack melee|slam|statue` forces an attack from the nearest idle guardian.

### `/mmskytower` — Sky Tower registry

- `/mmskytower register <x> <y> <z> <rotation 0-3>` - registers an already placed `moreminecrafts:sky_tower/full_01` (absolute integer origin; `~` is not accepted) and configures its 8 normal vaults and the rooftop vault. Fails unless all 16 trial spawners and 8 vaults are present and loaded.
- `/mmskytower status` - lists registered tower ids (`dimension|x,y,z|rotation`) with spawner completion masks.
- Controlled placement: `/place template moreminecrafts:sky_tower/full_01 <x> <y> <z> [none|clockwise_90|180|counterclockwise_90]`, then register with rotation `0|1|2|3` respectively.

### Vanilla commands the checklist relies on

`/locate structure moreminecrafts:st01_pyramid` (and `moreminecrafts:sky_island_*`), `/forceload add`, `/loot give @s loot <table>` (T2 chest accessory pools), `/damage @s <n>` (HP thresholds), `/effect give`, `/gamerule keep_inventory`, `/gamerule natural_health_regeneration` (use tab-completion if the 26.x spelling differs).

## `/mmt3` — T3 Special weapons (batch 1, 2026-12-15; batch 2, 2026-12-16; batch 3, 2026-12-18)

Operator only. Batch 1 weapons: `flame_axe`, `thunder_gods_axe`, `holy_sword_solaris`. Batch 2 weapons: `thanatos_mace`, `moonlit_afterglow`. Batch 3 weapons: `poseidon_spear`, `frozen_sword`. There is no survival acquisition yet (recipes, signature materials and boss drops are not decided); the weapons are only in this command and the Combat creative tab.

Automated real-client run: the `T3 client in-game test` workflow (`.github/workflows/t3-client-ingame.yml`, local: `bash scripts/t3-client-ingame/capture.sh`) starts every skill of all seven weapons through real input (mouse, F, jump, Shift+Jump), checks the server and client state, and uploads screenshots plus one video clip per weapon. It does not replace the checklist below: feel and visual quality stay LIVE VALIDATION PENDING.

- `/mmt3 give <weapon|all>` - gives the implemented T3 weapons.
- `/mmt3 skill <weapon> <passive|right|charge|f|special> [x y z]` - puts the weapon in your main hand and runs the skill through the same code the real input reaches once its input condition is met (cooldowns still apply). For `passive` the condition (jump critical, 10 s idle, …) is skipped and the passive effect fires on the enemy nearest the point (default: you). Weapons only accept their own skills: Flame Axe and Thunder God's Axe `passive|charge|f`, Solaris `passive|right|f`, Thanatos Mace `passive|right|f` (`passive` = put a Mortal mark on the enemy nearest the point; `right` picks mode 1 or 2 from your marks within 10), Moonlit Afterglow `passive|special|f` (`special` = Shift+Jump: the first call rises, a second call while rising is the re-jump dive), Poseidon Spear `passive|right|charge|f|special` (`passive` = Pressure Thrust burst; `charge` = throw spear; `right` = throw / re-input flight / mid-flight vault+recall, or inside Ocean Domain 8-way homing volley; `f` = arm Ocean Domain, or immediately create it on the enemy nearest `[x y z]`; `special` = in-domain left-click dash toward the nearest enemy), Frozen Sword `passive|right|f` (`passive` = chill + stack + bonus hit on chilled; `right` = Glacier Surge + Frost Wall; `f` = Absolute Zero glacier domain when at max stacks).
- `/mmt3 cooldown reset` - clears your T3 skill cooldowns (other ability cooldowns stay).
- `/mmt3 frost restore` - emergency operator command: immediately expires and restores all loaded Frozen Sword glacier domain blocks in your current dimension.
- `/mmt3 state` - per weapon: remaining cooldowns, running skill parts, Poseidon throw/domain state, and active Frozen Sword glacier domains / remaining restore cells (`*` marks the held weapon).

Batch 2 real inputs: Thanatos' Death's Oppression is a vanilla falling mace smash (fall more than 1.5 blocks and hit); Moonlit Afterglow's 월야 강하 is **Sneak + Jump** with it in the main hand, then **Jump again** while rising to dive where you look (other jumps keep going to research movement, accessories and enchantments). The night sky is shown only on the caster's client; server time does not change.

Batch 3 real inputs: Poseidon Spear draw-and-release right-click throws a piercing spear (item stays in inventory); right-click again before impact to fly toward it (slightly prone pose, no vanilla Riptide spin); right-click once more while flying to vault up and immediately recall the spear. Press **F** to arm `대해의 결계`, then hit an enemy (melee or thrown spear) to create a fixed radius-10 Ocean Domain for 20 s; inside your own Ocean Domain, air left-click toward an enemy dashes to it and right-click launches 8 homing tridents (2 hits each). Frozen Sword builds frost stacks on melee hits, kills and right-click spikes (`빙하 쇄도` + `서리 장막`); at max stacks press **F** for `절대영도: 빙하 결계` (temporary ice + glacier spikes with automatic SavedData restoration).

Real inputs: left-click hits (passives), right-click or hold-and-release right-click (charge), and **F = whatever key is bound to vanilla "Swap Item With Offhand"**; with a T3 weapon in the main hand the server takes that key for the F skill instead of swapping hands. Spawn targets with `/summon minecraft:husk ~ ~ ~5 {NoAI:1b}` or `/summon minecraft:iron_golem ~ ~ ~6 {NoAI:1b}`.
