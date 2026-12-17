package dev.itzgamesgd.moreminecrafts.special.t3;

import dev.itzgamesgd.moreminecrafts.ability.AbilityAttachments;
import dev.itzgamesgd.moreminecrafts.client.t3.MoonlitNightSkyClient;
import dev.itzgamesgd.moreminecrafts.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * In-game test of the five implemented T3 weapons through a real client (opt-in: {@code -Dmoreminecrafts.t3.client=true},
 * run by {@code .github/workflows/t3-client-ingame.yml}). Every skill is started by the real input a player uses —
 * mouse buttons, the swap-hands (F) key, jump and Shift — and travels the real network to a dedicated server; the
 * server state is then read back (cooldown started, damage dealt, mark placed, descent phase) and the client state where
 * the effect is client-side (Moonlit night sky). A screenshot is taken at each visual moment for review of the
 * placeholder {@code VfxCues}; the screenshots prove nothing about how good the visuals are (LIVE VALIDATION PENDING).
 *
 * <p>Golems are the targets: they stand still (no AI), have 100 health and are not hostile, so the world can be
 * peaceful.</p>
 */
public final class T3ClientInGameTest implements FabricClientGameTest {
    private static final int SDL_LEFT = 1;
    private static final int SDL_RIGHT = 3;
    private static final int GROUND = -60; // superflat surface (feet level)

    private record Target(int id, double x, double z) {}

    private int shot;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("moreminecrafts.t3.client")) return;
        Properties properties = new Properties();
        properties.setProperty("online-mode", "false");
        properties.setProperty("difficulty", "peaceful");
        properties.setProperty("level-type", "minecraft:flat");
        properties.setProperty("spawn-protection", "0");
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            context.waitFor(c -> c.player != null && c.level != null);
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(s.overworld(), 0.5, GROUND, 0.5, Set.of(), 0, 0, true);
            });
            context.runOnClient(c -> {
                if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
                // One fixed camera for the whole run (owner 2026-12-17): third person behind the player, so every
                // weapon is filmed the same way and the Moonlit ground slashes stay visible.
                c.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            });
            context.waitTicks(40);

            segment("flame_axe", () -> flameAxe(context, server, connection));
            segment("thunder_gods_axe", () -> thunderGodsAxe(context, server, connection));
            segment("holy_sword_solaris", () -> solaris(context, server, connection));
            segment("thanatos_mace", () -> thanatos(context, server, connection));
            segment("moonlit_afterglow", () -> moonlit(context, server, connection));
            System.out.println("T3_CLIENT_INGAME_COMPLETE");
        }
    }

    // ------------------------------------------------------------------ weapons

    private void flameAxe(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<Integer> golems = arena(context, server, connection, ModItems.FLAME_AXE, 3);
        label("화염 도끼", "패시브 지각 분쇄");
        // Passive 지각 분쇄: jump critical with no mob hit in the last 10 s (fresh player).
        jumpCritical(context, golems.getFirst(), server);
        context.waitTicks(4);
        screenshot(context, "flame-axe-passive-ground-split");
        expectCooldown(server, FlameAxeItem.ID, "ground_split", "Flame Axe passive (jump critical)");
        label("화염 도끼", "우클릭 차징 화염 파도");
        // Right-click charge 화염 파도: hold the use button past full charge, then release.
        face(context, server, golems.get(1));
        context.getInput().holdMouseFor(SDL_RIGHT, 30);
        context.waitTicks(6);
        screenshot(context, "flame-axe-charge-wave");
        expectCooldown(server, FlameAxeItem.ID, "flame_wave", "Flame Axe charged wave");
        label("화염 도끼", "F 분출하는 불기둥");
        // F 분출하는 불기둥.
        pressF(context);
        context.waitTicks(25);
        screenshot(context, "flame-axe-f-pillars");
        expectCooldown(server, FlameAxeItem.ID, "fire_pillars", "Flame Axe F");
        ok("flame_axe");
    }

    private void thunderGodsAxe(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<Integer> golems = arena(context, server, connection, ModItems.THUNDER_GODS_AXE, 3);
        label("뇌신의 도끼", "패시브 체인 라이트닝");
        // Passive chain lightning: one hit damages the other golems too.
        attack(context, server, golems.getFirst());
        context.waitTicks(6);
        screenshot(context, "thunder-passive-chain");
        expectDamaged(server, golems.get(1), "Thunder chain reached a second golem");
        label("뇌신의 도끼", "우클릭 차징 뇌신격");
        face(context, server, golems.get(1));
        context.getInput().holdMouseFor(SDL_RIGHT, 30);
        context.waitTicks(10);
        screenshot(context, "thunder-charge-strike");
        expectCooldown(server, ThunderGodsAxeItem.ID, "thunder_god_strike", "Thunder charged strike");
        label("뇌신의 도끼", "F 천뢰폭발");
        pressF(context);
        context.waitTicks(20);
        screenshot(context, "thunder-f-burst");
        expectCooldown(server, ThunderGodsAxeItem.ID, "heavenly_thunder_burst", "Thunder F");
        ok("thunder_gods_axe");
    }

    private void solaris(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<Integer> golems = arena(context, server, connection, ModItems.HOLY_SWORD_SOLARIS, 3);
        label("성검 · 솔라리스", "패시브 빛의 강타");
        float before = health(server, golems.getFirst());
        jumpCritical(context, golems.getFirst(), server);
        context.waitTicks(4);
        screenshot(context, "solaris-passive-light-pillar");
        if (health(server, golems.getFirst()) >= before) throw new AssertionError("Solaris jump critical dealt no damage");
        label("성검 · 솔라리스", "우클릭 일점");
        face(context, server, golems.get(1));
        context.getInput().pressMouse(SDL_RIGHT);
        context.waitTicks(10);
        screenshot(context, "solaris-right-one-point");
        expectCooldown(server, SolarisItem.ID, "one_point", "Solaris right-click 일점");
        label("성검 · 솔라리스", "F 솔라리스의 성역 & 심판");
        pressF(context);
        context.waitTicks(40);
        screenshot(context, "solaris-f-sanctuary");
        expectCooldown(server, SolarisItem.ID, "sanctuary_judgment", "Solaris F");
        ok("holy_sword_solaris");
    }

    private void thanatos(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<Integer> golems = arena(context, server, connection, ModItems.THANATOS_MACE, 3);
        label("타나토스의 철퇴", "우클릭 모드 1 강화");
        // Right-click with no marks: mode 1 (empower).
        face(context, server, golems.getFirst());
        context.getInput().pressMouse(SDL_RIGHT);
        context.waitTicks(5);
        screenshot(context, "thanatos-right-mode1-empower");
        expectCooldown(server, ThanatosMaceItem.ID, "empower", "Thanatos right-click mode 1");
        label("타나토스의 철퇴", "패시브 Mortal 표식과 영혼 검");
        // Passive Mortal: the hit marks the golem (soul rift), the soul sword falls 5 s later.
        attack(context, server, golems.getFirst());
        context.waitTicks(3);
        screenshot(context, "thanatos-passive-soul-rift");
        boolean marked = server.computeOnServer(s -> ThanatosMaceItem.isMarked(entity(s, golems.getFirst())));
        if (!marked) throw new AssertionError("Thanatos hit did not place a Mortal mark");
        float beforeSword = health(server, golems.getFirst());
        context.waitTicks(ThanatosMaceItem.Tuning.MORTAL_DELAY - 3 + ThanatosMaceItem.Tuning.MORTAL_FALL / 2); // mid-fall
        screenshot(context, "thanatos-passive-mortal-sword");
        context.waitTicks(ThanatosMaceItem.Tuning.MORTAL_FALL + 6);
        if (health(server, golems.getFirst()) >= beforeSword) throw new AssertionError("Mortal sword dealt no damage");
        label("타나토스의 철퇴", "낙하 스매시 Death's Oppression");
        // Death's Oppression: a falling smash marks every golem around the target.
        smash(context, server, golems.getFirst()); // the middle golem: both neighbours (3 blocks) are inside radius 5
        context.waitTicks(4);
        screenshot(context, "thanatos-smash-oppression");
        expectCooldown(server, ThanatosMaceItem.ID, "deaths_oppression", "Thanatos falling smash");
        int marks = server.computeOnServer(s -> ThanatosMaceItem.marksNear(player(s), ThanatosMaceItem.Tuning.MARK_COUNT_RADIUS));
        if (marks < ThanatosMaceItem.Tuning.JUDGMENT_MIN_MARKS) throw new AssertionError("Oppression marked only " + marks);
        label("타나토스의 철퇴", "우클릭 모드 2 최종 판결");
        // Right-click with 3+ marks: mode 2 (final judgment).
        context.waitFor(c -> c.player.onGround());
        context.getInput().pressMouse(SDL_RIGHT);
        context.waitTicks(ThanatosMaceItem.Tuning.JUDGMENT_CHARGE + 4);
        screenshot(context, "thanatos-right-mode2-judgment-air");
        expectCooldown(server, ThanatosMaceItem.ID, "final_judgment", "Thanatos right-click mode 2");
        context.waitFor(c -> c.player.onGround(), 200);
        context.waitTicks(2);
        screenshot(context, "thanatos-right-mode2-judgment-landing");
        label("타나토스의 철퇴", "F Death Sentence");
        // F Death Sentence: field, root, debuffs, then the giant mace.
        context.waitTicks(10);
        face(context, server, golems.get(2));
        pressF(context);
        context.waitTicks(8);
        screenshot(context, "thanatos-f-sentence-field");
        context.waitTicks(ThanatosMaceItem.Tuning.SENTENCE_FALL - 10);
        screenshot(context, "thanatos-f-sentence-mace");
        context.waitTicks(6);
        screenshot(context, "thanatos-f-sentence-impact");
        expectCooldown(server, ThanatosMaceItem.ID, "death_sentence", "Thanatos F");
        ok("thanatos_mace");
    }

    private void moonlit(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        List<Integer> golems = arena(context, server, connection, ModItems.MOONLIT_AFTERGLOW, 3);
        label("월야잔광", "패시브 여광 & 잔광");
        float before = health(server, golems.getFirst());
        attack(context, server, golems.getFirst());
        context.waitTicks(MoonlitAfterglowItem.Tuning.AFTERGLOW_DELAY);
        screenshot(context, "moonlit-passive-afterglow-slash");
        context.waitTicks(4);
        expectCooldown(server, MoonlitAfterglowItem.ID, "afterglow_step", "Moonlit attack-linked step");
        if (health(server, golems.getFirst()) >= before) throw new AssertionError("Moonlit hit dealt no damage");
        label("월야잔광", "Shift+점프 월야 강하");
        // Shift+Jump 월야 강하: rise, the caster's sky turns to night.
        context.waitFor(c -> c.player.onGround());
        context.getInput().holdKey((Function<Options, KeyMapping>) o -> o.keyShift);
        context.waitTicks(2);
        context.getInput().holdKeyFor((Function<Options, KeyMapping>) o -> o.keyJump, 3);
        context.waitTicks(3);
        context.getInput().releaseKey((Function<Options, KeyMapping>) o -> o.keyShift);
        server.waitFor(s -> MoonlitAfterglowItem.descentPhase(player(s)) != null, 40);
        context.waitTicks(MoonlitNightSkyClient.TRANSITION_TICKS + 2);
        float night = context.computeOnClient(c -> MoonlitNightSkyClient.factor());
        if (night < 0.99F) throw new AssertionError("caster sky is not night during the descent: " + night);
        context.runOnClient(c -> c.player.setXRot(-35F));
        context.waitTicks(1);
        screenshot(context, "moonlit-descent-rise-night-sky");
        // Re-jump looking at the ground ahead: dive, slide, moonlight slashes 1 s later.
        face(context, server, golems.get(1));
        context.getInput().holdKeyFor((Function<Options, KeyMapping>) o -> o.keyJump, 3);
        server.waitFor(s -> MoonlitAfterglowItem.descentPhase(player(s)) != MoonlitAfterglowItem.DescentPhase.RISING, 40);
        context.waitFor(c -> c.player.onGround(), 60);
        context.waitTicks(2);
        screenshot(context, "moonlit-descent-landing");
        context.waitTicks(MoonlitAfterglowItem.Tuning.SLASH_DELAY);
        screenshot(context, "moonlit-descent-slashes");
        expectCooldown(server, MoonlitAfterglowItem.ID, "moonlit_descent", "Moonlit Shift+Jump");
        context.waitTicks(30);
        float sky = context.computeOnClient(c -> MoonlitNightSkyClient.factor());
        if (sky > 0.01F) throw new AssertionError("caster sky stayed night after the descent: " + sky);
        long serverDay = server.computeOnServer(s -> s.overworld().getOverworldClockTime());
        System.out.println("T3_CLIENT_SERVER_CLOCK " + serverDay);
        label("월야잔광", "F 만월의 부메랑 참격");
        // F 만월의 부메랑 참격.
        pressF(context);
        context.waitTicks(10);
        screenshot(context, "moonlit-f-boomerang-out");
        context.waitTicks(20);
        screenshot(context, "moonlit-f-boomerang-return");
        expectCooldown(server, MoonlitAfterglowItem.ID, "full_moon_boomerang", "Moonlit F");
        ok("moonlit_afterglow");
    }

    // ------------------------------------------------------------------ fixture

    /**
     * Clears the previous weapon's golems, resets T3 cooldowns, puts {@code weapon} in the main hand and stands
     * {@code count} golems in a row 3 blocks ahead of the player (z = 3.5, x = 0.5, 3.5, -2.5 …).
     */
    private static List<Integer> arena(ClientGameTestContext context, TestDedicatedServerContext server,
                                       TestDedicatedServerConnection connection, Item weapon, int count) {
        List<Integer> ids = server.computeOnServer(s -> {
            ServerLevel level = s.overworld();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(-40, GROUND - 10, -40, 40, GROUND + 40, 40),
                    e -> !(e instanceof ServerPlayer))) e.discard();
            ServerPlayer p = player(s);
            T3Ability.resetAll(p);
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.getInventory().setSelectedSlot(0);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
            p.teleportTo(level, 0.5, GROUND, 0.5, Set.of(), 0, 0, true);
            List<Integer> spawned = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
                if (golem == null) throw new AssertionError("golem not created");
                double x = i == 0 ? 0.5 : i % 2 == 1 ? 0.5 + 3.0 * ((i + 1) / 2) : 0.5 - 3.0 * (i / 2);
                golem.snapTo(x, GROUND, 3.5, 180, 0);
                golem.setNoAi(true);
                golem.setPersistenceRequired();
                level.addFreshEntity(golem);
                spawned.add(golem.getId());
            }
            return spawned;
        });
        connection.waitForClientboundPackets();
        context.waitTicks(25); // full attack strength, held-item attributes applied, golems tracked
        return ids;
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().getFirst();
    }

    private static LivingEntity entity(MinecraftServer s, int id) {
        if (!(s.overworld().getEntity(id) instanceof LivingEntity living)) throw new AssertionError("entity " + id + " is gone");
        return living;
    }

    private static float health(TestDedicatedServerContext server, int id) {
        return server.computeOnServer(s -> entity(s, id).getHealth());
    }

    /** Turns the client camera to the middle of the entity's body (server position). */
    private static void face(ClientGameTestContext context, TestDedicatedServerContext server, int id) {
        Vec3 target = server.computeOnServer(s -> {
            LivingEntity e = entity(s, id);
            return e.position().add(0, e.getBbHeight() * 0.5, 0);
        });
        context.runOnClient(c -> {
            Vec3 eye = c.player.getEyePosition();
            Vec3 d = target.subtract(eye);
            double flat = Math.sqrt(d.x * d.x + d.z * d.z);
            c.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            c.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, flat)));
        });
        context.waitTicks(1);
    }

    private static void attack(ClientGameTestContext context, TestDedicatedServerContext server, int id) {
        face(context, server, id);
        assertCrosshairOn(context, id);
        context.getInput().pressMouse(SDL_LEFT);
    }

    /** Jumps, waits for the way down, then attacks: a vanilla jump critical. */
    private static void jumpCritical(ClientGameTestContext context, int id, TestDedicatedServerContext server) {
        context.waitFor(c -> c.player.onGround());
        context.getInput().holdKeyFor((Function<Options, KeyMapping>) o -> o.keyJump, 3);
        context.waitFor(c -> !c.player.onGround() && c.player.getDeltaMovement().y < -0.05, 40);
        attack(context, server, id);
    }

    /** Lifts the player 4 blocks above the ground just in front of the golem, then attacks while falling. */
    private static void smash(ClientGameTestContext context, TestDedicatedServerContext server, int id) {
        server.runOnServer(s -> {
            LivingEntity e = entity(s, id);
            ServerPlayer p = player(s);
            p.teleportTo(s.overworld(), e.getX(), GROUND + 4.5, e.getZ() - 1.6, Set.of(), 0, 60, true);
        });
        context.waitFor(c -> c.player.fallDistance > 2.2, 60);
        attack(context, server, id);
    }

    private static void assertCrosshairOn(ClientGameTestContext context, int id) {
        boolean on = context.computeOnClient(c -> c.crosshairPickEntity != null && c.crosshairPickEntity.getId() == id);
        if (!on) throw new AssertionError("crosshair is not on entity " + id);
    }

    private static void pressF(ClientGameTestContext context) {
        context.getInput().pressKey((Function<Options, KeyMapping>) o -> o.keySwapOffhand);
    }

    /**
     * Wall-clock marker for the caption the workflow burns into the video's top-left corner: weapon and skill name,
     * shown from this moment until the next caption or the end of the weapon's segment.
     */
    private static void label(String weapon, String skill) {
        System.out.println("T3_CLIENT_LABEL " + System.currentTimeMillis() + " " + weapon + " | " + skill);
    }

    private static void expectCooldown(TestDedicatedServerContext server, String weapon, String skill, String what) {
        String id = "moreminecrafts:" + T3Ability.ID_PREFIX + weapon + "/" + skill;
        long remaining = server.computeOnServer(s -> {
            ServerPlayer p = player(s);
            return p.getAttachedOrCreate(AbilityAttachments.COOLDOWNS).remainingTicks(id, p.level().getGameTime());
        });
        if (remaining <= 0) throw new AssertionError(what + ": no cooldown on " + id + " (skill did not run)");
        System.out.println("T3_CLIENT_SKILL_OK " + id + " remaining=" + remaining);
    }

    private static void expectDamaged(TestDedicatedServerContext server, int id, String what) {
        float hp = server.computeOnServer(s -> {
            LivingEntity e = entity(s, id);
            return e.getHealth() / e.getMaxHealth();
        });
        if (hp >= 1.0F) throw new AssertionError(what + ": entity " + id + " was not damaged");
        System.out.println("T3_CLIENT_DAMAGE_OK " + what);
    }

    private void screenshot(ClientGameTestContext context, String name) {
        context.runOnClient(c -> c.gui.toastManager().clear());
        System.out.println("T3_CLIENT_SCREENSHOT " + context.takeScreenshot("t3-%02d-%s".formatted(shot++, name)));
    }

    /** Wall-clock markers the workflow uses to cut one video clip per weapon out of the screen recording. */
    private static void segment(String weapon, Runnable body) {
        System.out.println("T3_CLIENT_SEGMENT_START " + weapon + " " + System.currentTimeMillis());
        body.run();
        System.out.println("T3_CLIENT_SEGMENT_END " + weapon + " " + System.currentTimeMillis());
    }

    private static void ok(String weapon) {
        System.out.println("T3_CLIENT_WEAPON_OK " + weapon);
    }
}
