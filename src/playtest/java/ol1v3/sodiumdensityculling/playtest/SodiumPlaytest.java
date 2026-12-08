package ol1v3.sodiumdensityculling.playtest;

//? if >=1.21 {
import ol1v3.sodiumdensityculling.compat.sodium.*;
import ol1v3.sodiumdensityculling.SodiumDensityCulling;
import ol1v3.sodiumdensityculling.cull.CullConfig;
import ol1v3.sodiumdensityculling.cull.DensityCuller;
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
 * by Checks, only with Sodium loaded. Uses Sodium internals, which is
 * fine for a test (a Sodium update that breaks them fails the playtest, not the game).
 */
public final class SodiumPlaytest {
    private SodiumPlaytest() {
    }

    public static void register() {
        // java sodium_page  -> Sodium registered our page, with these options
        ol1v3.comparator.api.Checks.register("sodium_page", () -> {
            OptionPage page = page();
            if (page == null) return ol1v3.comparator.api.Checks.result(false, "no " + SodiumDensityCulling.MOD_ID + " page in Sodium's settings");
            List<String> names = new ArrayList<>();
            for (OptionGroup g : page.groups()) for (Option o : g.options()) names.add(o.getName().getString());
            return ol1v3.comparator.api.Checks.result(true, "page '" + page.name().getString() + "': " + names);
        });

        // java sodium_open  -> Sodium's settings screen on our page (for a screenshot); checks it shows the live mode
        ol1v3.comparator.api.Checks.register("sodium_open", () -> {
            OptionPage page = page();
            if (page == null) return ol1v3.comparator.api.Checks.result(false, "no page");
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            SodiumConfigPage.show(VideoSettingsScreen.createScreen(null, page));
            Object shown = ((StatefulOption<?>) option("mode")).getValidatedValue();
            CullConfig.Mode live = DensityCuller.config().mode();
            return ol1v3.comparator.api.Checks.result(shown == live, "Mode shows " + shown + ", the settings are " + live);
        });

        // java sodium_excluded  -> the excluded entities screen, from the button on our page
        ol1v3.comparator.api.Checks.register("sodium_excluded", () -> {
            SodiumConfigPage.show(new ExcludedEntitiesScreen(Minecraft.getInstance().gui.screen()));
            return ol1v3.comparator.api.Checks.result(true, "opened");
        });

        // java sodium_set mode LOW  -> change an option the way the screen does, then Apply
        ol1v3.comparator.api.Checks.registerWithArgument("sodium_set", arg -> {
            String[] w = arg.trim().split("\\s+", 2);
            if (w.length != 2) return ol1v3.comparator.api.Checks.result(false, "usage: java sodium_set <option> <value>");
            Option o = option(w[0]);
            if (o == null) return ol1v3.comparator.api.Checks.result(false, "no option " + w[0]);
            if (!o.isEnabled()) return ol1v3.comparator.api.Checks.result(false, w[0] + " is disabled (greyed out)");
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            if (o instanceof EnumOption<?> e) setEnum(e, w[1]);
            else if (o instanceof BooleanOption b) b.modifyValue(Boolean.parseBoolean(w[1]));
            else if (o instanceof IntegerOption i) i.modifyValue(Integer.parseInt(w[1]));
            else return ol1v3.comparator.api.Checks.result(false, w[0] + " is a " + o.getClass().getSimpleName());
            boolean changed = o.hasChanged();
            ConfigManager.CONFIG.applyAllOptions();
            return ol1v3.comparator.api.Checks.result(true, w[0] + " = " + w[1] + (changed ? "" : " (unchanged)") + ", now " + DensityCuller.config().toValues());
        });

        // java sodium_enabled per_type false  -> whether an option is greyed out
        ol1v3.comparator.api.Checks.registerWithArgument("sodium_enabled", arg -> {
            String[] w = arg.trim().split("\\s+");
            Option o = option(w[0]);
            if (o == null) return ol1v3.comparator.api.Checks.result(false, "no option " + w[0]);
            boolean want = w.length < 2 || Boolean.parseBoolean(w[1]);
            return ol1v3.comparator.api.Checks.result(o.isEnabled() == want, w[0] + (o.isEnabled() ? " is enabled" : " is disabled"));
        });

        // java sodium_modes OFF LOW HIGH  -> exactly these Mode values can be picked
        ol1v3.comparator.api.Checks.registerWithArgument("sodium_modes", arg -> {
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            ConfigManager.CONFIG.invalidateGlobalRebuildDependents();
            @SuppressWarnings("unchecked") EnumOption<CullConfig.Mode> e = (EnumOption<CullConfig.Mode>) option("mode");
            List<String> allowed = new ArrayList<>();
            for (CullConfig.Mode m : CullConfig.Mode.values()) if (e.isValueAllowed(m)) allowed.add(m.name());
            String want = String.join(" ", arg.trim().toUpperCase(Locale.ROOT).split("\\s+"));
            return ol1v3.comparator.api.Checks.result(String.join(" ", allowed).equals(want), "allowed: " + allowed);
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
