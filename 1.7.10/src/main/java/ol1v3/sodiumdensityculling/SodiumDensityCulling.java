package ol1v3.sodiumdensityculling;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import ol1v3.sodiumdensityculling.cull.DensityCuller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Caps how many entities of a crowd are drawn at a distance. Client-only: it changes nothing but what is drawn. */
@Mod(modid = SodiumDensityCulling.MOD_ID, useMetadata = true, acceptableRemoteVersions = "*")
public final class SodiumDensityCulling {
    public static final String MOD_ID = "sodium_density_culling";
    public static final Logger LOG = LogManager.getLogger("Sodium Density Culling");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide().isServer()) return;
        FMLCommonHandler.instance().bus().register(this);
        DensityCuller.init(event.getModConfigurationDirectory().toPath());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) DensityCuller.tick();
    }
}
