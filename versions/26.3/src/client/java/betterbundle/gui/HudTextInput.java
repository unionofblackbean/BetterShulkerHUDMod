package bettershulkerhud.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.IMEPreeditOverlay;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.PreeditEvent;

/** The HUD draws its own field, but SDL needs a real, focused text input owner. */
public final class HudTextInput implements GuiEventListener {
    private static final HudTextInput FIELD = new HudTextInput();
    private AbstractContainerScreen<?> owner;
    private IMEPreeditOverlay preedit;

    private HudTextInput() {}

    public static void focus(AbstractContainerScreen<?> screen) {
        if (FIELD.owner == screen && screen.getFocused() == FIELD) return;
        blur();
        // RecipeBookComponent.setFocused(false) does not defocus its internal EditBox.
        if (screen instanceof AbstractRecipeBookScreen<?> recipe
                && recipe.recipeBookComponent.searchBox != null
                && recipe.recipeBookComponent.searchBox.isFocused()) {
            recipe.recipeBookComponent.searchBox.setFocused(false);
        }
        FIELD.owner = screen;
        screen.setFocused(FIELD);
    }

    public static void blur() {
        var screen = FIELD.owner;
        if (screen == null) return;
        if (screen.getFocused() == FIELD) screen.setFocused(null);
        else FIELD.setFocused(false);
    }

    @Override
    public void setFocused(boolean focused) {
        if (owner == null) return;
        if (!focused) {
            owner = null;
            preedit = null;
            BundlePanelInteraction.clearQuantity();
        }
        Minecraft.getInstance().onTextInputFocusChange(this, focused);
    }

    @Override public boolean isFocused() { return owner != null; }
    @Override public boolean capturesInput() { return isFocused(); }

    public static boolean active() {
        return FIELD.owner != null;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return isFocused() && BundlePanelRenderer.onCharTyped(event.codepoint());
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        var font = Minecraft.getInstance().font;
        preedit = !isFocused() || event == null || event.fullText().isEmpty()
                ? null : new IMEPreeditOverlay(event, font, font.lineHeight + 1);
        return isFocused();
    }

    static void positionCaret(GuiGraphicsExtractor graphics, int x, int y, int height) {
        if (FIELD.preedit != null) {
            FIELD.preedit.updateInputPosition(x, y);
            graphics.setPreeditOverlay(FIELD.preedit);
        } else {
            Minecraft.getInstance().textInputManager().setTextInputArea(x, y, x + 1, y + height);
        }
    }
}
