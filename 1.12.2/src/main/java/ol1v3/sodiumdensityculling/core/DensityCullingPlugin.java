package ol1v3.sodiumdensityculling.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import java.util.Map;

/**
 * Forge has no event for "draw this entity?", so one method of the game is changed while its class loads. Sorted after
 * Forge's own renaming, so names are the same in every environment.
 */
@IFMLLoadingPlugin.Name("Sodium Density Culling")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("ol1v3.sodiumdensityculling.core.")
public final class DensityCullingPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[] {"ol1v3.sodiumdensityculling.core.RenderManagerTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
