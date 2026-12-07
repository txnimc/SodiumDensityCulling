package io.github.olivia.sodiumdensityculling.compat.sodium;

//? if >=1.21 {
import io.github.olivia.sodiumdensityculling.SodiumDensityCulling;
import io.github.olivia.sodiumdensityculling.cull.CullConfig;
import io.github.olivia.sodiumdensityculling.cull.CullConfig.Mode;
import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigState;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The settings page on Sodium's video settings screen (Sodium 0.8+, its config API). Sodium finds this class through
 * the {@code sodium:config_api_user} entrypoint (fabric.mod.json) or mod property (neoforge.mods.toml) and is the only
 * thing that ever loads it, so nothing here runs without Sodium. 1.20.1 has no Sodium with this API: the file is empty
 * there.
 *
 * <p>Every setting but update_ticks and debug, with enabled and tiers merged into Mode (OFF, LOW, HIGH, and CUSTOM for
 * tiers from the file that match neither preset). Changes are collected until Sodium applies them, then only the
 * settings that changed are written into the properties file (DensityCuller.save), which keeps its comments.
 */
public final class SodiumConfigPage implements ConfigEntryPoint {
    private static final String MOD = SodiumDensityCulling.MOD_ID;
    private static final Identifier MODE = id("mode");

    /** The settings with the edits not yet applied, and the names of the settings those edits touched. */
    private CullConfig pending;
    private final Set<String> touched = new LinkedHashSet<>();

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        CullConfig d = CullConfig.DEFAULTS;

        OptionGroupBuilder culling = builder.createOptionGroup()
            .addOption(builder.createEnumOption(MODE, Mode.class)
                .setName(text("mode"))
                .setTooltip(m -> text("mode." + key(m) + ".tooltip"))
                .setElementNameProvider(m -> text("mode." + key(m)))
                .setAllowedValuesProvider(state -> allowedModes(), ConfigState.UPDATE_ON_REBUILD)
                .setDefaultValue(d.mode())
                .setStorageHandler(this::save)
                .setBinding(m -> edit(c -> c.withMode(m), "enabled", "tiers"), () -> current().mode()));

        OptionGroupBuilder entities = builder.createOptionGroup()
            .setName(text("group.entities"))
            .addOption(builder.createBooleanOption(id("per_type"))
                .setName(text("per_type"))
                .setTooltip(text("per_type.tooltip"))
                .setEnabledProvider(SodiumConfigPage::cullingOn, MODE)
                .setDefaultValue(d.perType())
                .setStorageHandler(this::save)
                .setBinding(v -> edit(c -> c.withPerType(v), "per_type"), () -> current().perType()))
            .addOption(builder.createBooleanOption(id("only_living"))
                .setName(text("only_living"))
                .setTooltip(text("only_living.tooltip"))
                .setEnabledProvider(SodiumConfigPage::cullingOn, MODE)
                .setDefaultValue(d.onlyLiving())
                .setStorageHandler(this::save)
                .setBinding(v -> edit(c -> c.withOnlyLiving(v), "only_living"), () -> current().onlyLiving()))
            .addOption(builder.createBooleanOption(id("keep_named"))
                .setName(text("keep_named"))
                .setTooltip(text("keep_named.tooltip"))
                .setEnabledProvider(SodiumConfigPage::cullingOn, MODE)
                .setDefaultValue(d.keepNamed())
                .setStorageHandler(this::save)
                .setBinding(v -> edit(c -> c.withKeepNamed(v), "keep_named"), () -> current().keepNamed()))
            .addOption(builder.createExternalButtonOption(id("excluded_entities"))
                .setName(text("excluded_entities"))
                .setTooltip(text("excluded_entities.tooltip"))
                .setEnabledProvider(SodiumConfigPage::cullingOn, MODE)
                .setScreenConsumer(parent -> show(new ExcludedEntitiesScreen(parent))));

        OptionGroupBuilder sections = builder.createOptionGroup()
            .setName(text("group.sections"))
            // in half blocks: 0 to 8 blocks
            .addOption(builder.createIntegerOption(id("boundary_margin"))
                .setName(text("boundary_margin"))
                .setTooltip(text("boundary_margin.tooltip"))
                .setEnabledProvider(SodiumConfigPage::cullingOn, MODE)
                .setRange(0, 16, 1)
                .setValueFormatter(v -> Component.translatable(MOD + ".options.blocks", blocksText(v)))
                .setDefaultValue(toHalves(d.boundaryMargin()))
                .setStorageHandler(this::save)
                .setBinding(v -> {
                    // a margin from the file that isn't a half block stays as it is until the slider is moved
                    if (v != toHalves(current().boundaryMargin())) edit(c -> c.withBoundaryMargin(v / 2.0), "boundary_margin");
                }, () -> toHalves(current().boundaryMargin())));

        builder.registerOwnModOptions()
            .setName("Density Culling")   // in Sodium's menu "Sodium" would be said twice
            .setNonTintedIcon(id("icon.png"))
            .setColorTheme(builder.createColorTheme().setBaseThemeRGB(0x97E060))   // the green of the mod's logo
            .addPage(builder.createOptionPage()
                .setName(Component.translatable(MOD + ".options.page"))
                .addOptionGroup(culling)
                .addOptionGroup(entities)
                .addOptionGroup(sections));
    }

    private static boolean cullingOn(ConfigState state) {
        return state.readEnumOption(MODE, Mode.class) != Mode.OFF;
    }

    /** CUSTOM only while the file has tiers that are neither preset (picking it keeps them). */
    private static Set<Mode> allowedModes() {
        CullConfig live = DensityCuller.config();
        boolean custom = !live.tiers().equals(CullConfig.HIGH_TIERS) && !live.tiers().equals(CullConfig.LOW_TIERS);
        return custom ? EnumSet.allOf(Mode.class) : EnumSet.of(Mode.OFF, Mode.LOW, Mode.HIGH);
    }

    private CullConfig current() {
        return pending != null ? pending : DensityCuller.config();
    }

    private void edit(UnaryOperator<CullConfig> change, String... settings) {
        pending = change.apply(current());
        touched.addAll(java.util.List.of(settings));
    }

    /** Sodium calls this once after applying the changed options. */
    private void save() {
        if (pending == null) return;
        Map<String, String> changes = DensityCuller.config().changesTo(pending);
        changes.keySet().retainAll(touched);
        pending = null;
        touched.clear();
        DensityCuller.save(changes);
    }

    private static int toHalves(double blocks) {
        return (int) Math.round(blocks * 2);
    }

    private static String blocksText(int halfBlocks) {
        return halfBlocks % 2 == 0 ? Integer.toString(halfBlocks / 2) : (halfBlocks / 2) + ".5";
    }

    private static String key(Mode m) {
        return m.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Opens [screen] (Minecraft.setScreen before 26.3: dev/renames.json). */
    static void show(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    static Component text(String key) {
        return Component.translatable(MOD + ".options." + key);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD, path);
    }
}
//?}
