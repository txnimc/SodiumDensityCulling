package ol1v3.sodiumdensityculling.playtest;

import ol1v3.sodiumdensityculling.*;
import ol1v3.sodiumdensityculling.cull.DensityCuller;
import ol1v3.sodiumdensityculling.platform.Platform;
import java.util.Arrays;
import ol1v3.comparator.api.CheckSet;

/** Sodium Density Culling's playtest checks (`java <name>` in dev/playtest scripts). Only part of dev runs, never of the release jar. */
public final class Checks implements CheckSet {
    private static int[] snapshot;

    @Override
    public void register() {
        // the per-frame counts the checks read are only kept while a playtest asks for them
        DensityCuller.setCounting(true);
        // java rendered minecraft:sheep 10  -> the last frame drew exactly 10 sheep (after culling, frustum and distance)
        ol1v3.comparator.api.Checks.registerWithArgument("rendered", arg -> {
            String[] w = arg.trim().split("\\s+");
            if (w.length != 2) return ol1v3.comparator.api.Checks.result(false, "usage: java rendered <entity id> <count>");
            String id = w[0].contains(":") ? w[0] : "minecraft:" + w[0];
            int want = Integer.parseInt(w[1]);
            int got = DensityCuller.drawnLastFrame(id);
            return ol1v3.comparator.api.Checks.result(got == want, "drew " + got + " " + id + ", expected " + want
                + " (hidden in total: " + DensityCuller.hiddenIds().length + ")");
        });
        // java hidden_snapshot ... java hidden_unchanged  -> the same entities stayed hidden in between (no flicker)
        ol1v3.comparator.api.Checks.register("hidden_snapshot", () -> {
            snapshot = DensityCuller.hiddenIds();
            return ol1v3.comparator.api.Checks.result(true, snapshot.length + " entities hidden: " + Arrays.toString(snapshot));
        });
        ol1v3.comparator.api.Checks.register("hidden_unchanged", () -> {
            int[] now = DensityCuller.hiddenIds();
            if (snapshot == null) return ol1v3.comparator.api.Checks.result(false, "run java hidden_snapshot first");
            return ol1v3.comparator.api.Checks.result(Arrays.equals(snapshot, now), Arrays.equals(snapshot, now)
                ? "same " + now.length + " entities hidden" : "was " + Arrays.toString(snapshot) + ", now " + Arrays.toString(now));
        });
        // java config_is tiers 16:6, 32:2, 64:1  -> a setting's current value, as the file writes it
        ol1v3.comparator.api.Checks.registerWithArgument("config_is", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            String got = DensityCuller.config().toValues().get(w[0]);
            String want = w.length > 1 ? w[1] : "";
            return ol1v3.comparator.api.Checks.result(want.equals(got), w[0] + " is '" + got + "', expected '" + want + "'");
        });
        // java config_set tiers 24:8  -> write a setting into the file, like a player editing it
        ol1v3.comparator.api.Checks.registerWithArgument("config_set", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            DensityCuller.save(java.util.Map.of(w[0], w.length > 1 ? w[1] : ""));
            return ol1v3.comparator.api.Checks.result(true, "now " + DensityCuller.config().toValues());
        });
        // java culling off / java culling on  -> for comparison screenshots (until the config file is next changed)
        ol1v3.comparator.api.Checks.registerWithArgument("culling", arg -> {
            boolean on = !"off".equalsIgnoreCase(arg.trim());
            DensityCuller.setEnabled(on);
            return ol1v3.comparator.api.Checks.result(true, "culling " + (on ? "on" : "off") + ", tiers " + DensityCuller.config().tiers());
        });
        // the Sodium settings page: that class needs Sodium, and 1.20.1 has none
        //? if >=1.21 {
        if (Platform.get().isModLoaded("sodium")) SodiumPlaytest.register();
        //?}
    }
}
