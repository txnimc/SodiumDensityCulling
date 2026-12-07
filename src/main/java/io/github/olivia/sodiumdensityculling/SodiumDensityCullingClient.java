package io.github.olivia.sodiumdensityculling;

import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import io.github.olivia.sodiumdensityculling.platform.Platform;
import io.github.olivia.sodiumdensityculling.playtest.Playtest;
import io.github.olivia.sodiumdensityculling.playtest.PlaytestChecks;
import java.util.Arrays;

/**
 * Client-only setup, called by each loader's client entry after {@link SodiumDensityCulling#init}. Never runs on a
 * dedicated server: the mod only changes what the client draws, so it does nothing on a server.
 */
public final class SodiumDensityCullingClient {
    private static int[] snapshot;

    private SodiumDensityCullingClient() {
    }

    public static void init() {
        DensityCuller.init();
        registerPlaytestChecks();
        SodiumDensityCulling.LOG.info("{} client ready", SodiumDensityCulling.NAME);
    }

    /** Checks for dev/playtest/client scripts (`java <name> [argument]`). They do nothing outside a playtest. */
    private static void registerPlaytestChecks() {
        if (Playtest.ACTIVE) DensityCuller.setCounting(true);

        PlaytestChecks.register("mod_loaded", () -> PlaytestChecks.result(Platform.get() != null,
            "platform " + (Platform.get() == null ? "missing" : Platform.get().loader())));

        // java rendered minecraft:sheep 10  -> the last frame drew exactly 10 sheep (after culling, frustum and distance)
        PlaytestChecks.registerWithArgument("rendered", arg -> {
            String[] w = arg.trim().split("\\s+");
            if (w.length != 2) return PlaytestChecks.result(false, "usage: java rendered <entity id> <count>");
            String id = w[0].contains(":") ? w[0] : "minecraft:" + w[0];
            int want = Integer.parseInt(w[1]);
            int got = DensityCuller.drawnLastFrame(id);
            return PlaytestChecks.result(got == want, "drew " + got + " " + id + ", expected " + want
                + " (hidden in total: " + DensityCuller.hiddenIds().length + ")");
        });

        // java hidden_snapshot ... java hidden_unchanged  -> the same entities stayed hidden in between (no flicker)
        PlaytestChecks.register("hidden_snapshot", () -> {
            snapshot = DensityCuller.hiddenIds();
            return PlaytestChecks.result(true, snapshot.length + " entities hidden: " + Arrays.toString(snapshot));
        });
        PlaytestChecks.register("hidden_unchanged", () -> {
            int[] now = DensityCuller.hiddenIds();
            if (snapshot == null) return PlaytestChecks.result(false, "run java hidden_snapshot first");
            return PlaytestChecks.result(Arrays.equals(snapshot, now), Arrays.equals(snapshot, now)
                ? "same " + now.length + " entities hidden" : "was " + Arrays.toString(snapshot) + ", now " + Arrays.toString(now));
        });

        // java config_is tiers 16:6, 32:2, 64:1  -> a setting's current value, as the file writes it
        PlaytestChecks.registerWithArgument("config_is", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            String got = DensityCuller.config().toValues().get(w[0]);
            String want = w.length > 1 ? w[1] : "";
            return PlaytestChecks.result(want.equals(got), w[0] + " is '" + got + "', expected '" + want + "'");
        });

        // java config_set tiers 24:8  -> write a setting into the file, like a player editing it
        PlaytestChecks.registerWithArgument("config_set", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            DensityCuller.save(java.util.Map.of(w[0], w.length > 1 ? w[1] : ""));
            return PlaytestChecks.result(true, "now " + DensityCuller.config().toValues());
        });

        // the Sodium settings page (compat/sodium/SodiumPlaytest), by name: that class needs Sodium, and 1.20.1 has none
        if (Playtest.ACTIVE && Platform.get().isModLoaded("sodium")) {
            try {
                Class.forName("io.github.olivia.sodiumdensityculling.compat.sodium.SodiumPlaytest").getMethod("register").invoke(null);
            } catch (ReflectiveOperationException | LinkageError e) {
                SodiumDensityCulling.LOG.warn("[playtest] no Sodium page checks: {}", e.toString());
            }
        }

        // java culling off / java culling on  -> for comparison screenshots (until the config file is next changed)
        PlaytestChecks.registerWithArgument("culling", arg -> {
            boolean on = !"off".equalsIgnoreCase(arg.trim());
            DensityCuller.setEnabled(on);
            return PlaytestChecks.result(true, "culling " + (on ? "on" : "off") + ", tiers " + DensityCuller.config().tiers());
        });
    }
}
