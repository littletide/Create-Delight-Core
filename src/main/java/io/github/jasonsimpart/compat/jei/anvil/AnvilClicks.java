package io.github.jasonsimpart.compat.jei.anvil;

import io.github.jasonsimpart.compat.jei.CreateDelightJeiPlugin;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.gui.recipes.RecipesGui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class AnvilClicks {
    private AnvilClicks() {}

    // JEI processes ordinary ingredient clicks before the screen's own widget handlers.
    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, AnvilClicks::onClick);
    }

    private static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof RecipesGui gui) || CreateDelightJeiPlugin.runtime() == null
                || !AnvilGrid.detailClick(event.getButton(), Screen.hasShiftDown(), Screen.hasControlDown(), Screen.hasAltDown())) return;
        for (var layout : gui.getRecipeLayouts().getVisibleRecipeLayouts()) {
            if (!(layout.getRecipe() instanceof GridPage page)
                    || !(layout.getRecipeCategory() instanceof AnvilGrid grid)) continue;
            var hit = layout.getSlotUnderMouse(event.getMouseX(), event.getMouseY());
            if (hit.isEmpty()) continue;
            var slot = hit.get().slot();
            var name = slot.getSlotName().orElse("");
            if (!name.startsWith("entry.")) continue;
            int index = Integer.parseInt(name.substring("entry.".length()));
            ItemStack displayed = slot.getDisplayedItemStack().orElse(ItemStack.EMPTY);
            ItemStack subject = layout.getRecipeSlotsView().findSlotByName("subject")
                    .flatMap(IRecipeSlotView::getDisplayedItemStack).orElse(page.header().get(0));
            if (page.open(index, displayed, subject, grid.original())) event.setCanceled(true);
            return;
        }
    }
}