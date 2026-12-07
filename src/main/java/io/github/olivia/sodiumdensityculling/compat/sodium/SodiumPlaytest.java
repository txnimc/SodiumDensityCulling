package io.github.olivia.sodiumdensityculling.compat.sodium;

//? if >=1.21 {
import io.github.olivia.sodiumdensityculling.SodiumDensityCulling;
import io.github.olivia.sodiumdensityculling.cull.CullConfig;
import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import io.github.olivia.sodiumdensityculling.playtest.PlaytestChecks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.config.structure.OptionGroup;
import net.caffeinemc.mods.sodium.client.config.structure.OptionPage;
import net.caffeinemc.mods.sodium.client.config.structure.Page;
import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
import net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Playtest checks for the Sodium settings page (dev/playtest/client/sodium.txt). They go through Sodium's own option
 * objects, the way its screen does: change an option's value, then apply all options (the Apply button). Registered
 * by reflection from SodiumDensityCullingClient, only in a playtest with Sodium loaded. Uses Sodium internals, which is
 * fine for a test (a Sodium update that breaks them fails the playtest, not the game).
 */
public final class SodiumPlaytest {
    private SodiumPlaytest() {
    }

    public static void register() {
        // java sodium_page  -> Sodium registered our page, with these options
        PlaytestChecks.register("sodium_page", () -> {
            OptionPage page = page();
            if (page == null) return PlaytestChecks.result(false, "no " + SodiumDensityCulling.MOD_ID + " page in Sodium's settings");
            List<String> names = new ArrayList<>();
            for (OptionGroup g : page.groups()) for (Option o : g.options()) names.add(o.getName().getString());
            return PlaytestChecks.result(true, "page '" + page.name().getString() + "': " + names);
        });

        // java sodium_open  -> Sodium's settings screen on our page (for a screenshot); checks it shows the live mode
        PlaytestChecks.register("sodium_open", () -> {
            OptionPage page = page();
            if (page == null) return PlaytestChecks.result(false, "no page");
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            SodiumConfigPage.show(VideoSettingsScreen.createScreen(null, page));
            Object shown = ((StatefulOption<?>) option("mode")).getValidatedValue();
            CullConfig.Mode live = DensityCuller.config().mode();
            return PlaytestChecks.result(shown == live, "Mode shows " + shown + ", the settings are " + live);
        });

        // java sodium_excluded  -> the excluded entities screen, from the button on our page
        PlaytestChecks.register("sodium_excluded", () -> {
            SodiumConfigPage.show(new ExcludedEntitiesScreen(Minecraft.getInstance().gui.screen()));
            return PlaytestChecks.result(true, "opened");
        });

        // java sodium_set mode LOW  -> change an option the way the screen does, then Apply
        PlaytestChecks.registerWithArgument("sodium_set", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            if (w.length != 2) return PlaytestChecks.result(false, "usage: java sodium_set <option> <value>");
            Option o = option(w[0]);
            if (o == null) return PlaytestChecks.result(false, "no option " + w[0]);
            if (!o.isEnabled()) return PlaytestChecks.result(false, w[0] + " is disabled (greyed out)");
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            if (o instanceof EnumOption<?> e) setEnum(e, w[1]);
            else if (o instanceof BooleanOption b) b.modifyValue(Boolean.parseBoolean(w[1]));
            else if (o instanceof IntegerOption i) i.modifyValue(Integer.parseInt(w[1]));
            else return PlaytestChecks.result(false, w[0] + " is a " + o.getClass().getSimpleName());
            boolean changed = o.hasChanged();
            ConfigManager.CONFIG.applyAllOptions();
            return PlaytestChecks.result(true, w[0] + " = " + w[1] + (changed ? "" : " (unchanged)") + ", now " + DensityCuller.config().toValues());
        });

        // java sodium_enabled per_type false  -> whether an option is greyed out
        PlaytestChecks.registerWithArgument("sodium_enabled", arg -> {
            String[] w = arg.trim().split("\\s+");
            Option o = option(w[0]);
            if (o == null) return PlaytestChecks.result(false, "no option " + w[0]);
            boolean want = w.length < 2 || Boolean.parseBoolean(w[1]);
            return PlaytestChecks.result(o.isEnabled() == want, w[0] + (o.isEnabled() ? " is enabled" : " is disabled"));
        });

        // java sodium_modes OFF LOW HIGH  -> exactly these Mode values can be picked
        PlaytestChecks.registerWithArgument("sodium_modes", arg -> {
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            ConfigManager.CONFIG.invalidateGlobalRebuildDependents();
            @SuppressWarnings("unchecked") EnumOption<CullConfig.Mode> e = (EnumOption<CullConfig.Mode>) option("mode");
            List<String> allowed = new ArrayList<>();
            for (CullConfig.Mode m : CullConfig.Mode.values()) if (e.isValueAllowed(m)) allowed.add(m.name());
            String want = String.join(" ", arg.trim().toUpperCase(Locale.ROOT).split("\\s+"));
            return PlaytestChecks.result(String.join(" ", allowed).equals(want), "allowed: " + allowed);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setEnum(EnumOption e, String value) {
        e.modifyValue(Enum.valueOf(e.enumClass, value.toUpperCase(Locale.ROOT)));
    }

    private static OptionPage page() {
        for (ModOptions m : ConfigManager.CONFIG.getModOptions()) {
            if (!m.configId().equals(SodiumDensityCulling.MOD_ID)) continue;
            for (Page p : m.pages()) if (p instanceof OptionPage op) return op;
        }
        return null;
    }

    private static Option option(String name) {
        return ConfigManager.CONFIG.getOption(Identifier.fromNamespaceAndPath(SodiumDensityCulling.MOD_ID, name));
    }
}
//?}
