package io.github.olivia.sodiumdensityculling.platform.fabric;

//? fabric {
import io.github.olivia.sodiumdensityculling.SodiumDensityCullingClient;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SodiumDensityCullingClient.init();
    }
}
//?}
