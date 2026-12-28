package ol1v3.sodiumdensityculling.cull;

import ol1v3.sodiumdensityculling.SodiumDensityCulling;
import ol1v3.sodiumdensityculling.platform.Platform;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The client side of the culling: every few ticks it collects the entities that may be hidden and asks
 * {@link DensityPlan} which ones to hide; the render mixin (EntityRenderDispatcherMixin) then skips those.
 * Everything runs on the client (render) thread.
 */
public final class DensityCuller {
    public static final String CONFIG_FILE = SodiumDensityCulling.MOD_ID + ".properties";

    private static final DensityPlan PLAN = new DensityPlan();
    private static final Map<EntityType<?>, String> TYPE_IDS = new HashMap<>();
    private static volatile IntHashSet hidden = new IntHashSet();
    private static CullConfig config = CullConfig.DEFAULTS;
    private static Path configPath;
    private static long configStamp = Long.MIN_VALUE;
    private static int ticks, lastCandidates;

    /** Per-type counts of entities the game actually decided to draw (playtests only; see {@link #counting}). */
    private static volatile boolean counting;
    private static Map<String, Integer> drawing = new HashMap<>(), drawn = Map.of();

    private DensityCuller() {
    }

    public static void init() {
        configPath = Platform.get().configDir().resolve(CONFIG_FILE);
        reloadIfChanged(true, "loaded");
    }

    /** Client tick (MinecraftMixin). */
    public static void tick(Minecraft mc) {
        ticks++;
        if (ticks % 20 == 0) reloadIfChanged(false, "reloaded");
        if (mc.level == null || mc.getCameraEntity() == null) {
            hidden = new IntHashSet();
            return;
        }
        if (ticks % config.updateTicks() != 0) return;

        Entity camera = mc.getCameraEntity();
        List<DensityPlan.Candidate> candidates = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!eligible(e, camera)) continue;
            UUID u = e.getUUID();
            String group = config.perType() ? typeId(e.getType()) : "";
            candidates.add(new DensityPlan.Candidate(e.getId(), e.getX(), e.getY(), e.getZ(), group,
                DensityPlan.rank(u.getMostSignificantBits(), u.getLeastSignificantBits())));
        }
        lastCandidates = candidates.size();
        hidden = PLAN.compute(candidates, camera.getX(), camera.getY(), camera.getZ(), config);
        if (config.debug() && ticks % 100 == 0) {
            SodiumDensityCulling.LOG.info("hiding {} of {} cullable entities ({} crowded groups of {})", hidden.size(), lastCandidates,
                PLAN.lastCrowdedGroups(), PLAN.lastGroups());
        }
    }

    /** Render thread, once per entity per frame (EntityRenderDispatcherMixin). */
    public static boolean isHidden(Entity entity) {
        return hidden.contains(entity.getId());
    }

    private static boolean eligible(Entity e, Entity camera) {
        if (e == camera || e instanceof Player) return false;
        //? if >=1.17 {
        if (e.isRemoved()) return false;
        //?} else {
        /*if (e.removed) return false;
        *///?}
        if (config.onlyLiving() && !(e instanceof LivingEntity)) return false;
        if (config.keepNamed() && e.hasCustomName()) return false;
        // a rider or its mount alone would look broken
        if (e.isPassenger() || e.isVehicle()) return false;
        return !config.excluded().contains(typeId(e.getType()));
    }

    private static String typeId(EntityType<?> type) {
        return TYPE_IDS.computeIfAbsent(type, t -> EntityType.getKey(t).toString());
    }

    private static void reloadIfChanged(boolean force, String what) {
        if (configPath == null) return;
        try {
            long stamp = Files.exists(configPath) ? Files.getLastModifiedTime(configPath).toMillis() : Long.MIN_VALUE + 1;
            if (!force && stamp == configStamp) return;
            boolean wasEnabled = config.enabled();
            CullConfig.Parsed parsed = CullConfig.load(configPath);
            for (String problem : parsed.problems()) SodiumDensityCulling.LOG.warn("{}: {}", CONFIG_FILE, problem);
            config = parsed.config();
            configStamp = Files.exists(configPath) ? Files.getLastModifiedTime(configPath).toMillis() : stamp;
            SodiumDensityCulling.LOG.info("{} {}: tiers {}, per type {}", CONFIG_FILE, what, config.tiers(), config.perType());
            if (wasEnabled != config.enabled()) hidden = new IntHashSet();
            ticks = -1; // recompute on the next tick
        } catch (Exception e) {
            SodiumDensityCulling.LOG.warn("{}: cannot read ({}), keeping the current settings", CONFIG_FILE, e.toString());
        }
    }

    /**
     * Writes [values] (setting name to value, as in the file) into the settings file, keeping its comments and other
     * lines, and applies the result right away. For settings screens (compat/sodium).
     */
    public static void save(Map<String, String> values) {
        if (configPath == null || values.isEmpty()) return;
        try {
            String text = Files.exists(configPath) ? Files.readString(configPath, StandardCharsets.UTF_8) : CullConfig.defaultFile();
            Files.writeString(configPath, CullConfig.withValues(text, values), StandardCharsets.UTF_8);
        } catch (Exception e) {
            SodiumDensityCulling.LOG.warn("{}: cannot save ({}), keeping the current settings", CONFIG_FILE, e.toString());
            return;
        }
        reloadIfChanged(true, "saved");
    }

    // --- used by the playtests ---

    public static CullConfig config() {
        return config;
    }

    /** Turns the culling on or off until the config file is next reloaded. */
    public static void setEnabled(boolean on) {
        config = config.withEnabled(on);
        if (!on) hidden = new IntHashSet();
        ticks = -1; // recompute on the next tick
    }

    public static int[] hiddenIds() {
        return hidden.sorted();
    }

    public static void setCounting(boolean on) {
        counting = on;
    }

    public static boolean counting() {
        return counting;
    }

    /** The render gate said yes to [entity] (counted only while {@link #counting}). */
    public static void countDrawn(Entity entity) {
        drawing.merge(typeId(entity.getType()), 1, Integer::sum);
    }

    /** End of a frame: the finished frame's counts become readable. */
    public static void endFrame() {
        if (!counting) return;
        drawn = drawing;
        drawing = new HashMap<>();
    }

    /** How many entities of [typeId] the last whole frame drew. */
    public static int drawnLastFrame(String typeId) {
        return drawn.getOrDefault(typeId, 0);
    }
}
