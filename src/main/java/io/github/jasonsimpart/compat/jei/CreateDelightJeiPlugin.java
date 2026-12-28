package io.github.jasonsimpart.compat.jei;

import com.mrcrayfish.furniture.refurbished.compat.jei.categories.CuttingBoardCombiningCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.CuttingBoardSlicingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.FreezerSolidifyingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.FryingPanCookingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.GrillCookingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.MicrowaveHeatingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.OvenBakingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.ToasterToastingCategory;
import com.mrcrayfish.furniture.refurbished.compat.jei.categories.WorkbenchConstructingCategory;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.Create;
import com.simibubi.create.compat.jei.ConversionRecipe;
import com.simibubi.create.compat.jei.ToolboxColoringRecipeMaker;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import io.github.jasonsimpart.CreateDelightCore;
import io.github.jasonsimpart.compat.jei.category.FanFreezingCategory;
import io.github.jasonsimpart.compat.jei.category.JeiCategoryBlazeBurnerFluid;
import io.github.jasonsimpart.compat.jei.category.JeiCategorySnowmanCoolerFluid;
import io.github.jasonsimpart.compat.jei.category.PhantomCompostingCategory;
import io.github.jasonsimpart.content.recipe.FanFreezingRecipe;
import io.github.jasonsimpart.network.ClientFuelCache;
import io.github.jasonsimpart.registry.ModBlocks;
import io.github.jasonsimpart.registry.ModFluids;
import io.github.jasonsimpart.registry.ModItems;
import io.github.jasonsimpart.registry.ModRecipeTypes;
import io.github.jasonsimpart.util.ModIds;
import io.github.jasonsimpart.util.OptionalMods;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

@JeiPlugin
public final class CreateDelightJeiPlugin implements IModPlugin {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(CreateDelightCore.MODID, "jei_plugin");
    private static final String FORCE_SHOW_PROPERTY = "createdelightcore.showIntermediatesInJei";
    private static final String FORCE_HIDE_PROPERTY = "createdelightcore.hideIntermediatesInJei";
    private static final TagKey<Fluid> HIDDEN_FLUIDS = FluidTags.create(
            ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));
    private static IJeiRuntime jeiRuntime;

    public static IJeiRuntime runtime() {
        return jeiRuntime;
    }

    public CreateDelightJeiPlugin() {
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            io.github.jasonsimpart.compat.jei.anvil.AnvilClicks.register();
        }
    }
    private static List<JeiCategoryBlazeBurnerFluid.BlazeBurnerFluidRecipe> burnerRecipes = List.of();
    private static List<JeiCategorySnowmanCoolerFluid.SnowmanCoolerFluidRecipe> snowmanCoolerRecipes = List.of();
    private final List<CreateRecipeCategory<?>> createCategories = new ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
        ClientFuelCache.onUpdate = CreateDelightJeiPlugin::onFuelCacheUpdated;

        var manager = runtime.getIngredientManager();
        var hiddenCoins = List.of("gold_coinstack", "netherite_coinstack", "brass_coin", "brass_coinstack",
                "iron_coinstack", "copper_coinstack", "industrial_iron_coin", "industrial_iron_coinstack", "zinc_coin", "zinc_coinstack")
                .stream().map(path -> ResourceLocation.fromNamespaceAndPath("createdeco", path))
                .flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream())
                .map(ItemStack::new).toList();
        manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hiddenCoins);
        BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("minecraft:milk"))
                .ifPresent(fluid -> manager.addIngredientsAtRuntime(NeoForgeTypes.FLUID_STACK,
                        List.of(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000))));

        updateSnowmanCoolerRecipes();
        updateBurnerRecipes();
        hideHiddenFluidFillingRecipes();
        hideFluidLogisticsFanCoolingCategory();

        if (!shouldHideIntermediates()) {
            return;
        }

        List<ItemStack> stacks = intermediateStacks();
        runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, stacks);
        CreateDelightCore.LOGGER.debug("CDC hid {} intermediate items from JEI", stacks.size());
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
        ClientFuelCache.onUpdate = null;
        burnerRecipes = List.of();
        snowmanCoolerRecipes = List.of();
    }

    @Override
    public <T> void registerFluidSubtypes(ISubtypeRegistration registration, IPlatformFluidHelper<T> fluidHelper) {
        if (fluidHelper.getFluidIngredientType() != NeoForgeTypes.FLUID_STACK) {
            return;
        }
        GeneticCultureFluidSubtypeInterpreter geneticInterpreter = new GeneticCultureFluidSubtypeInterpreter();
        var geneticCulture = ModFluids.GENETIC_CULTURE;
        Fluid geneticSource = geneticCulture.source().get();
        Fluid geneticFlowing = geneticCulture.flowing().get();
        registration.registerSubtypeInterpreter(NeoForgeTypes.FLUID_STACK, geneticSource, geneticInterpreter);
        registration.registerSubtypeInterpreter(NeoForgeTypes.FLUID_STACK, geneticFlowing, geneticInterpreter);

        // 只为 CDC 自己的流体注册质量解释器；其他模组的流体通常已有自己的解释器，
        // 全量注册会触发 JEI 的 "An interpreter is already registered" 错误。
        BuiltInRegistries.FLUID.forEach(fluid -> {
            ResourceLocation key = BuiltInRegistries.FLUID.getKey(fluid);
            if (!CreateDelightCore.MODID.equals(key.getNamespace())) {
                return;
            }
            if (fluid == geneticSource || fluid == geneticFlowing) {
                return;
            }
            registration.registerSubtypeInterpreter(NeoForgeTypes.FLUID_STACK, fluid,
                    QualityFluidSubtypeInterpreter.INSTANCE);
        });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        loadCreateCategories();
        registration.addRecipeCategories(createCategories.toArray(IRecipeCategory[]::new));
        registration.addRecipeCategories(new JeiCategoryBlazeBurnerFluid(registration.getJeiHelpers()));
        registration.addRecipeCategories(new JeiCategorySnowmanCoolerFluid(registration.getJeiHelpers()));
        registration.addRecipeCategories(new PhantomCompostingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(ModBlocks.FRAGMENT_OF_BORDER.get().asItem().getDefaultInstance(), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.createdelightcore.fragment_of_border"));
        createCategories.forEach(category -> category.registerRecipes(registration));

        registration.addRecipes(RecipeTypes.CRAFTING, ToolboxColoringRecipeMaker.createRecipes().toList());
        registration.addRecipes(RecipeType.createRecipeHolderType(Create.asResource("mystery_conversion")),
                List.of(ConversionRecipe.create(ModBlocks.EMPTY_SNOWMAN_COOLER.get().asItem().getDefaultInstance(),
                        ModBlocks.SNOWMAN_COOLER.get().asItem().getDefaultInstance())));

        burnerRecipes = buildFluidRecipeList();
        registration.addRecipes(JeiCategoryBlazeBurnerFluid.RECIPE_TYPE, burnerRecipes);
        snowmanCoolerRecipes = buildSnowmanCoolerFluidRecipeList();
        registration.addRecipes(JeiCategorySnowmanCoolerFluid.RECIPE_TYPE, snowmanCoolerRecipes);
        registration.addRecipes(PhantomCompostingCategory.RECIPE_TYPE,
                List.of(new PhantomCompostingCategory.PhantomCompostingRecipe()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        createCategories.forEach(category -> category.registerCatalysts(registration));
        if (OptionalMods.isLoaded(ModIds.REFURBISHED_FURNITURE)) {
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.WORKBENCH.get(), WorkbenchConstructingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.FREEZER_LIGHT.get(), FreezerSolidifyingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.STOVE_LIGHT.get(), OvenBakingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.FRYING_PAN.get(), FryingPanCookingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.CUTTING_BOARD_OAK.get(),
                    CuttingBoardSlicingCategory.TYPE, CuttingBoardCombiningCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.GRILL_WHITE.get(), GrillCookingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.MICROWAVE_LIGHT.get(), MicrowaveHeatingCategory.TYPE);
            registration.addRecipeCatalyst(com.mrcrayfish.furniture.refurbished.core.ModBlocks.TOASTER_LIGHT.get(), ToasterToastingCategory.TYPE);
        }
        registration.addRecipeCatalyst(AllBlocks.BLAZE_BURNER.asStack(), JeiCategoryBlazeBurnerFluid.RECIPE_TYPE);
        if (OptionalMods.isLoaded(ModIds.CREATE_DRAGONS_PLUS)) {
            registration.addRecipeCatalyst(Items.POWDER_SNOW_BUCKET.getDefaultInstance(),
                    plus.dragons.createdragonsplus.integration.jei.category.FanFreezingCategory.TYPE);
            Item connectedFreezer = BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("create_connected", "fan_freezing_catalyst"));
            if (connectedFreezer != null && connectedFreezer != Items.AIR) {
                registration.addRecipeCatalyst(connectedFreezer.getDefaultInstance(),
                        plus.dragons.createdragonsplus.integration.jei.category.FanFreezingCategory.TYPE);
            }
            registration.addRecipeCatalyst(ModBlocks.SNOWMAN_COOLER.get().asItem().getDefaultInstance(),
                    plus.dragons.createdragonsplus.integration.jei.category.FanFreezingCategory.TYPE);
        }
        registration.addRecipeCatalyst(ModBlocks.SNOWMAN_COOLER.get().asItem().getDefaultInstance(),
                JeiCategorySnowmanCoolerFluid.RECIPE_TYPE);
        registration.addRecipeCatalyst(ModBlocks.PHANTOM_COMPOST.get().asItem().getDefaultInstance(),
                PhantomCompostingCategory.RECIPE_TYPE);
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT
                && OptionalMods.isLoaded(ModIds.IMMERSIVE_CHROMEWARE)) {
            ChromewareBlueprintJeiCompat.register(registration);
        }
    }

    private void loadCreateCategories() {
        createCategories.clear();
        createCategories.add(new CreateRecipeCategory.Builder<>(FanFreezingRecipe.class)
                .addTypedRecipes(ModRecipeTypes.FAN_FREEZING)
                .catalystStack(fanCatalyst())
                .doubleItemIcon(AllItems.PROPELLER.get(), Items.POWDER_SNOW_BUCKET)
                .emptyBackground(178, 72)
                .build(ResourceLocation.fromNamespaceAndPath(CreateDelightCore.MODID, "fan_freezing"),
                        FanFreezingCategory::new));
    }

    private static Supplier<ItemStack> fanCatalyst() {
        return () -> {
            ItemStack stack = AllBlocks.ENCASED_FAN.asStack();
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("createdelightcore.recipe.fan_freezing.fan")
                    .withStyle(style -> style.withItalic(false)));
            return stack;
        };
    }

    private static void onFuelCacheUpdated() {
        updateSnowmanCoolerRecipes();
        updateBurnerRecipes();
        hideHiddenFluidFillingRecipes();
        hideFluidLogisticsFanCoolingCategory();
    }

    private static List<JeiCategoryBlazeBurnerFluid.BlazeBurnerFluidRecipe> buildFluidRecipeList() {
        List<JeiCategoryBlazeBurnerFluid.BlazeBurnerFluidRecipe> recipes = new ArrayList<>();
        ClientFuelCache.BURNER_MAP.forEach((fluid, fuelData) -> {
            Integer burnTime = fuelData.burnTime();
            Boolean isSuperHeat = fuelData.strongHeat();
            Integer amountConsume = fuelData.amountConsumed();
            if (!fluid.is(HIDDEN_FLUIDS) && burnTime != null && burnTime > 0
                    && isSuperHeat != null && amountConsume != null && amountConsume > 0) {
                recipes.add(new JeiCategoryBlazeBurnerFluid.BlazeBurnerFluidRecipe(
                        fluid, isSuperHeat, burnTime, amountConsume));
            }
        });
        return recipes;
    }

    private static List<JeiCategorySnowmanCoolerFluid.SnowmanCoolerFluidRecipe> buildSnowmanCoolerFluidRecipeList() {
        return ClientFuelCache.COOLER_MAP.entrySet().stream()
                .filter(entry -> !entry.getKey().is(HIDDEN_FLUIDS))
                .sorted(Comparator.comparing(entry -> BuiltInRegistries.FLUID.getKey(entry.getKey())))
                .map(entry -> new JeiCategorySnowmanCoolerFluid.SnowmanCoolerFluidRecipe(entry.getKey(),
                        entry.getValue().strongHeat(), entry.getValue().burnTime(), entry.getValue().amountConsumed()))
                .toList();
    }

    private static void updateSnowmanCoolerRecipes() {
        snowmanCoolerRecipes = refreshFuelRecipes(JeiCategorySnowmanCoolerFluid.RECIPE_TYPE,
                snowmanCoolerRecipes, buildSnowmanCoolerFluidRecipeList());
    }

    private static void updateBurnerRecipes() {
        burnerRecipes = refreshFuelRecipes(JeiCategoryBlazeBurnerFluid.RECIPE_TYPE,
                burnerRecipes, buildFluidRecipeList());
    }

    private static <T> List<T> refreshFuelRecipes(RecipeType<T> type, List<T> registered, List<T> current) {
        if (jeiRuntime == null) {
            return registered;
        }
        var manager = jeiRuntime.getRecipeManager();
        var added = current.stream().filter(recipe -> !registered.contains(recipe)).toList();
        manager.hideRecipes(type, registered);
        manager.addRecipes(type, added);
        manager.unhideRecipes(type, current);
        var history = new ArrayList<>(registered);
        history.addAll(added);
        return history;
    }

    private static void hideHiddenFluidFillingRecipes() {
        if (jeiRuntime == null) {
            return;
        }
        var manager = jeiRuntime.getRecipeManager();
        manager.getRecipeType(Create.asResource("spout_filling"), FillingRecipe.class).ifPresent(type -> {
            var hiddenRecipes = manager.createRecipeLookup(type).get().filter(recipe -> {
                var fluids = recipe.getRequiredFluid().getFluids();
                return fluids.length > 0 && java.util.Arrays.stream(fluids)
                        .allMatch(stack -> stack.getFluid().is(HIDDEN_FLUIDS));
            }).toList();
            manager.hideRecipes(type, hiddenRecipes);
        });
    }

    private static void hideFluidLogisticsFanCoolingCategory() {
        if (jeiRuntime == null) {
            return;
        }
        var manager = jeiRuntime.getRecipeManager();
        manager.getRecipeType(ResourceLocation.fromNamespaceAndPath("fluidlogistics", "fan_cooling"))
                .ifPresent(manager::hideRecipeCategory);
    }

    private static boolean shouldHideIntermediates() {
        if (Boolean.getBoolean(FORCE_SHOW_PROPERTY)) {
            return false;
        }
        return FMLLoader.isProduction() || Boolean.getBoolean(FORCE_HIDE_PROPERTY);
    }

    private static List<ItemStack> intermediateStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        addAll(stacks, ModItems.UNBAKED_MUFFIN_ITEMS);
        addAll(stacks, ModItems.POPSICLE_MOLD_FILLED_ITEMS);
        addAll(stacks, ModItems.POPSICLE_MOLD_SOLID_ITEMS);
        add(stacks, ModItems.POTATO_STEW_BEEF);
        add(stacks, ModItems.OIL_DOUGH_WITH_BUTTER);
        addAll(stacks, ModItems.AE_INTERMEDIATE_ITEMS);
        addAll(stacks, ModItems.CREATE_MACHINE_TRANSITIONAL_ITEMS);
        addAll(stacks, ModItems.AMMO_TRANSITIONAL_ITEMS);
        addAll(stacks, ModItems.BURGER_SANDWICH_TRANSITIONAL_ITEMS);
        addAll(stacks, ModItems.SUSHI_TRANSITIONAL_ITEMS);
        addAll(stacks, ModItems.GENERATED_UNFINISHED_ITEMS);
        return List.copyOf(stacks);
    }

    private static void addAll(List<ItemStack> stacks, Collection<? extends DeferredItem<? extends Item>> items) {
        items.forEach(item -> add(stacks, item));
    }

    private static void add(List<ItemStack> stacks, DeferredItem<? extends Item> item) {
        stacks.add(item.get().getDefaultInstance());
    }
}