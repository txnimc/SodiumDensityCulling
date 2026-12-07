package io.github.olivia.sodiumdensityculling;

import io.github.olivia.sodiumdensityculling.platform.Platform;
import io.github.olivia.sodiumdensityculling.playtest.PlaytestBoot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entry point. Every loader's entry class (platform/<loader>) calls {@link #init} first, on the client and on
 * a dedicated server. Keep loader-specific code out of here: ask {@link Platform#get()} for what differs.
 */
public final class SodiumDensityCulling {
    public static final String MOD_ID = "sodium_density_culling";
    public static final String NAME = "Sodium Density Culling";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);

    private SodiumDensityCulling() {
    }

    public static void init(Platform platform) {
        Platform.set(platform);
        PlaytestBoot.init();
        LOG.info("{} loaded on {}", NAME, platform.loader());
    }
}
