package io.github.jasonsimpart.compat.jei.anvil;

import mezz.jei.gui.recipes.IRecipeLayoutWithButtons;
import mezz.jei.gui.recipes.layouts.IRecipeLayoutList;
import mezz.jei.gui.recipes.lookups.IFocusedRecipes;
import mezz.jei.gui.recipes.lookups.StaticFocusedRecipes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Let JEI measure the first layout and build only the currently requested range. */
public final class AnvilLayouts implements IRecipeLayoutList {
    private final int count;
    private final Function<Integer, IRecipeLayoutWithButtons<?>> factory;
    private final Map<Integer, IRecipeLayoutWithButtons<?>> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, IRecipeLayoutWithButtons<?>> eldest) {
            return size() > 12;
        }
    };

    public <T> AnvilLayouts(IFocusedRecipes<T> focused,
            Function<IFocusedRecipes<?>, IRecipeLayoutList> build) {
        var recipes = focused.getRecipes();
        count = recipes.size();
        var original = focused.getRecipeCategory();
        var grid = new AnvilGrid(original);
        factory = index -> {
            T recipe = recipes.get(index);
            IFocusedRecipes<?> single = recipe instanceof GridPage page
                    ? new StaticFocusedRecipes<>(grid, List.of(page))
                    : new StaticFocusedRecipes<>(original, List.of(recipe));
            return build.apply(single).findFirst().orElseThrow();
        };
    }

    private IRecipeLayoutWithButtons<?> get(int index) {
        return cache.computeIfAbsent(index, factory);
    }

    @Override public int size() { return count; }

    @Override
    public Optional<IRecipeLayoutWithButtons<?>> findFirst() {
        return count == 0 ? Optional.empty() : Optional.of(get(0));
    }

    @Override
    public List<IRecipeLayoutWithButtons<?>> subList(int from, int to) {
        List<IRecipeLayoutWithButtons<?>> visible = new ArrayList<>(to - from);
        for (int i = from; i < to; i++) visible.add(get(i));
        return visible;
    }

    @Override public void tick() {
        // JEI ticks visible buttons separately. The index keeps its registration order.
    }
}