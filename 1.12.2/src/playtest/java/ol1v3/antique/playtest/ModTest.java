package ol1v3.antique.playtest;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import ol1v3.sodiumdensityculling.cull.DensityCuller;

/**
 * 20 sheep in a pen inside one 16x16x16 section (x 0), a cow among them, seen from the west at every tier of the
 * default settings (16:8, 32:4, 64:2). Counts the sheep that really get drawn.
 */
final class ModTest {
    private static final Drawn DRAWN = new Drawn();
    private static int[] before;

    public static final class Drawn {
        final Set<Integer> sheep = new HashSet<>(), cows = new HashSet<>();

        @SubscribeEvent
        public void onDraw(RenderLivingEvent.Pre event) {
            if (event.getEntity() instanceof EntitySheep) sheep.add(event.getEntity().getEntityId());
            if (event.getEntity() instanceof EntityCow) cows.add(event.getEntity().getEntityId());
        }
    }

    static void client(Playtest t) {
        t.modLoaded("sodium_density_culling");
        t.onServer("a pen with 20 sheep and a cow", () -> {
            MinecraftForge.EVENT_BUS.register(DRAWN);
            World world = player().world;
            world.setWorldTime(6000);
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            for (int x = 0; x < 8; x++)
                for (int z = 0; z < 8; z++)
                    if (x == 0 || x == 7 || z == 0 || z == 7) world.setBlockState(new BlockPos(x, 4, z), Blocks.OAK_FENCE.getDefaultState());
            for (int i = 0; i < 20; i++) spawn(new EntitySheep(world), 1.5 + i % 5, 1.5 + i / 5);
            spawn(new EntityCow(world), 6.5, 6.5);
            return null;
        });
        view(t, "1_near_all", -12, 20);
        view(t, "2_tier16_eight", -24, 8);
        t.step("remember the hidden ones", () -> {
            before = DensityCuller.hiddenIds();
            return Arrays.toString(before);
        }).pause(100).step("the same ones after 5 seconds of wandering", () -> {
            Playtest.same(Arrays.toString(before), Arrays.toString(DensityCuller.hiddenIds()), "hidden");
            return null;
        });
        view(t, "3_tier32_four", -40, 4);
        t.step("culling off", () -> {
            DensityCuller.setEnabled(false);
            return null;
        });
        view(t, "4_culling_off", -40, 20);
        t.step("culling on", () -> {
            DensityCuller.setEnabled(true);
            return null;
        });
        view(t, "5_tier32_again", -40, 4);
        t.onServer("a named sheep", () -> {
            EntitySheep sheep = new EntitySheep(player().world);
            sheep.setCustomNameTag("Dolly");
            spawn(sheep, 3.5, 6);
            return null;
        });
        view(t, "6_named_sheep_too", -40, 5);
    }

    private static void spawn(EntityLiving animal, double x, double z) {
        animal.setPosition(x, 4, z);
        animal.enablePersistence();
        animal.world.spawnEntity(animal);
    }

    private static void view(Playtest t, String name, double x, int sheep) {
        t.onServer("go to x " + x, () -> {
            player().capabilities.isFlying = true;
            player().sendPlayerAbilities();
            player().connection.setPlayerLocation(x, 6, 4, -90, 5);
            return null;
        }).pause(30).step("reset", () -> {
            DRAWN.sheep.clear();
            DRAWN.cows.clear();
            return null;
        }).pause(10).step(name, () -> {
            Playtest.same(sheep + " sheep, 1 cow", DRAWN.sheep.size() + " sheep, " + DRAWN.cows.size() + " cow", "drawn");
            return DRAWN.sheep.size() + " sheep drawn, " + DensityCuller.hiddenIds().length + " hidden";
        }).shot(name);
    }

    private static EntityPlayerMP player() {
        return Playtest.server().getPlayerList().getPlayers().get(0);
    }
}
