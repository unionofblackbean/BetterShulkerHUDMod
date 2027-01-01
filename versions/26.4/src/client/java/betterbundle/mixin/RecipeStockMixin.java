package bettershulkerhud.mixin;

import bettershulkerhud.gui.BundlePanelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import java.util.ArrayList;
import java.util.List;

@Mixin(RecipeButton.class)
public abstract class RecipeStockMixin {
    // Keep vanilla's item tooltip, recipe hints and narration; extend only the displayed lines.
    @ModifyArg(method = "createTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/Tooltip;createForItem(Ljava/util/List;Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/gui/components/Tooltip;"),
            index = 0)
    private List<Component> betterHud$stock(List<Component> original) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof AbstractCraftingMenu menu)
                || !BundlePanelRenderer.isEffectivelyVisible()) return original;
        var button = (RecipeButton)(Object)this;
        var id = button.getCurrentRecipe();
        for (var entry : button.getCollection().getRecipes()) {
            if (!entry.id().equals(id) || entry.craftingRequirements().isEmpty()
                    || !(entry.display() instanceof ShapedCraftingRecipeDisplay
                    || entry.display() instanceof ShapelessCraftingRecipeDisplay)) continue;
            var lines = new ArrayList<>(original);
            bettershulkerhud.gui.RecipeStock.append(lines, entry.craftingRequirements().get(), menu, player);
            return lines;
        }
        return original;
    }
}
