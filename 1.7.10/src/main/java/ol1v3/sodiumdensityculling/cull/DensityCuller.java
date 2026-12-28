package ol1v3.sodiumdensityculling.cull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import ol1v3.sodiumdensityculling.SodiumDensityCulling;

/**
 * The client side of the culling: every few ticks it collects the entities that may be hidden and asks
 * {@link DensityPlan} which ones to hide; the game's entity renderer (core/RenderManagerTransformer) then skips those.
 * Everything runs on the client thread.
 */
public final class DensityCuller {
    public static final String CONFIG_FILE = SodiumDensityCulling.MOD_ID + ".properties";

    private static final DensityPlan PLAN = new DensityPlan();
    private static final Map<Class<?>, String> TYPE_IDS = new HashMap<>();
    private static IntHashSet hidden = new IntHashSet();
    private static CullConfig config = CullConfig.DEFAULTS;
    private static Path configPath;
    private static long configStamp = Long.MIN_VALUE;
    private static int ticks;

    private DensityCuller() {
    }

    public static void init(Path configFolder) {
        configPath = configFolder.resolve(CONFIG_FILE);
        reloadIfChanged(true, "loaded");
    }

    /** Every client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        ticks++;
        if (ticks % 20 == 0) reloadIfChanged(false, "reloaded");
        Entity camera = mc.renderViewEntity;
        if (mc.theWorld == null || camera == null) {
            hidden = new IntHashSet();
            return;
        }
        if (ticks % config.updateTicks() != 0) return;

        List<DensityPlan.Candidate> candidates = new ArrayList<>();
        for (Object o : mc.theWorld.loadedEntityList) {
            Entity e = (Entity) o;
            if (!eligible(e, camera)) continue;
            UUID u = e.getUniqueID();
            candidates.add(new DensityPlan.Candidate(e.getEntityId(), e.posX, e.posY, e.posZ, config.perType() ? typeId(e) : "",
                DensityPlan.rank(u.getMostSignificantBits(), u.getLeastSignificantBits())));
        }
        hidden = PLAN.compute(candidates, camera.posX, camera.posY, camera.posZ, config);
        if (config.debug() && ticks % 100 == 0) {
            SodiumDensityCulling.LOG.info("hiding {} of {} cullable entities ({} crowded groups of {})", hidden.size(), candidates.size(),
                PLAN.lastCrowdedGroups(), PLAN.lastGroups());
        }
    }

    /** Once per entity per frame, from the game's entity renderer. */
    public static boolean isHidden(Entity entity) {
        return hidden.contains(entity.getEntityId());
    }

    private static boolean eligible(Entity e, Entity camera) {
        if (e == camera || e instanceof EntityPlayer || e.isDead) return false;
        if (config.onlyLiving() && !(e instanceof EntityLivingBase)) return false;
        if (config.keepNamed() && e instanceof EntityLiving && ((EntityLiving) e).hasCustomNameTag()) return false;
        // a rider or its mount alone would look broken
        if (e.ridingEntity != null || e.riddenByEntity != null) return false;
        return !config.excluded().contains(typeId(e));
    }

    /** 1.7.10 has names, not ids: "Sheep" is minecraft:sheep here, and "mymod.Thing" is mymod:thing. */
    private static String typeId(Entity entity) {
        return TYPE_IDS.computeIfAbsent(entity.getClass(), type -> {
            String name = EntityList.getEntityString(entity);
            if (name == null) return type.getName();
            name = name.toLowerCase(Locale.ROOT);
            return name.contains(".") ? name.replaceFirst("\\.", ":") : "minecraft:" + name;
        });
    }

    private static void reloadIfChanged(boolean force, String what) {
        if (configPath == null) return;
        try {
            long stamp = stamp();
            if (!force && stamp == configStamp) return;
            CullConfig.Parsed parsed = CullConfig.load(configPath);
            for (String problem : parsed.problems()) SodiumDensityCulling.LOG.warn("{}: {}", CONFIG_FILE, problem);
            config = parsed.config();
            configStamp = stamp();
            SodiumDensityCulling.LOG.info("{} {}: tiers {}, per type {}", CONFIG_FILE, what, config.tiers(), config.perType());
            ticks = -1; // recompute on the next tick
        } catch (IOException | RuntimeException e) {
            SodiumDensityCulling.LOG.warn("{}: cannot read ({}), keeping the current settings", CONFIG_FILE, e.toString());
        }
    }

    private static long stamp() throws IOException {
        return Files.exists(configPath) ? Files.getLastModifiedTime(configPath).toMillis() : Long.MIN_VALUE + 1;
    }

    // --- used by the playtests ---

    /** Turns the culling on or off until the config file is next reloaded. */
    public static void setEnabled(boolean on) {
        config = config.withEnabled(on);
        ticks = -1; // recompute on the next tick
    }

    public static int[] hiddenIds() {
        return hidden.sorted();
    }
}
