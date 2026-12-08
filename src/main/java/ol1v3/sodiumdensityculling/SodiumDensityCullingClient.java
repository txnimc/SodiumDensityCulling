package ol1v3.sodiumdensityculling;

import ol1v3.sodiumdensityculling.cull.DensityCuller;

/**
 * Client-only setup, called by each loader's client entry after {@link SodiumDensityCulling#init}. Never runs on a
 * dedicated server: the mod only changes what the client draws, so it does nothing on a server.
 */
public final class SodiumDensityCullingClient {
    private SodiumDensityCullingClient() {
    }

    public static void init() {
        DensityCuller.init();
        SodiumDensityCulling.LOG.info("{} client ready", SodiumDensityCulling.NAME);
    }
}
