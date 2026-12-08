package ol1v3.sodiumdensityculling.platform.fabric;

//? fabric {
import ol1v3.sodiumdensityculling.SodiumDensityCullingClient;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SodiumDensityCullingClient.init();
    }
}
//?}
