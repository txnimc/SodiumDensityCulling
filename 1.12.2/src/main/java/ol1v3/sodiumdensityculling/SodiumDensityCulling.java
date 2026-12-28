package ol1v3.sodiumdensityculling;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import ol1v3.sodiumdensityculling.cull.DensityCuller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Caps how many entities of a crowd are drawn at a distance. Client-only: it changes nothing but what is drawn. */
@Mod(modid = SodiumDensityCulling.MOD_ID, useMetadata = true, clientSideOnly = true, acceptableRemoteVersions = "*")
public final class SodiumDensityCulling {
    public static final String MOD_ID = "sodium_density_culling";
    public static final Logger LOG = LogManager.getLogger("Sodium Density Culling");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        DensityCuller.init(event.getModConfigurationDirectory().toPath());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) DensityCuller.tick();
    }
}
