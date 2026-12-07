package io.github.olivia.sodiumdensityculling.compat.sodium;

//? if >=1.21 {
import io.github.olivia.sodiumdensityculling.cull.CullConfig;
import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The excluded_entities setting as a text field (Sodium's config API has no text option): opened from the button on
 * the Sodium settings page, saved to the properties file on Done. Only reached through {@link SodiumConfigPage}.
 */
final class ExcludedEntitiesScreen extends Screen {
    private final Screen parent;
    private EditBox field;

    ExcludedEntitiesScreen(Screen parent) {
        super(SodiumConfigPage.text("excluded_entities.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(400, width - 40), x = (width - w) / 2, y = height / 2 - 40;
        addRenderableWidget(new StringWidget(x, y - 30, w, 9, title, font));
        addRenderableWidget(new StringWidget(x, y - 15, w, 9, SodiumConfigPage.text("excluded_entities.hint"), font));
        String text = field != null ? field.getValue() : CullConfig.formatIds(DensityCuller.config().excluded());
        field = new EditBox(font, x, y, w, 20, title);
        field.setMaxLength(4096);
        field.setValue(text);
        addRenderableWidget(field);
        setInitialFocus(field);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 154, y + 40, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> SodiumConfigPage.show(parent))
            .bounds(width / 2 + 4, y + 40, 150, 20).build());
    }

    /** Done and Escape save. */
    @Override
    public void onClose() {
        Set<String> ids = CullConfig.parseIds(field.getValue());
        if (!ids.equals(DensityCuller.config().excluded())) DensityCuller.save(Map.of("excluded_entities", CullConfig.formatIds(ids)));
        SodiumConfigPage.show(parent);
    }
}
//?}
