package bettershulkerhud.mixin;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class LocalPlayerDropMixin {
    // In 26.3 the game mode swings only after removeFromSelected returned a non-empty stack.
    @Inject(method = "dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
    private void betterShulkerHud$afterDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
        QuickShulkerExtractionController.onManualDrop(player.getInventory().getSelectedSlot());
    }
}
