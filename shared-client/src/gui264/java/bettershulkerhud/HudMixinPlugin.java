package bettershulkerhud;

import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

/** Skip every HUD hook before loading classes that link to MaLiLib. */
public final class HudMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return HudClientSupport.enabled();
    }
}
