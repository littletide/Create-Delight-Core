package io.github.jasonsimpart.mixin.ratatouille;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mezz.jei.api.recipe.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 兼容 Create 6.0.10 的 JEI 注册格式：CreateRecipeCategory.registerRecipes 注册的是
 * {@code List<RecipeHolder<T>>}，而 Ratatouille 1.4.0 的 CategoryBuilder.build 用
 * {@code new RecipeType(uid, recipeClass)} 构造 JEI 配方类型，JEI 校验时会把
 * {@code RecipeHolder} 判为不符合 {@code ThreshingRecipe} 等原始类，导致
 * {@code ratatouille:jei_plugin} 整个配方注册中断。
 * <p>
 * 这里把 build 中的 new RecipeType(uid, recipeClass) 换成
 * {@link RecipeType#createRecipeHolderType(net.minecraft.resources.ResourceLocation)}，
 * 让 7 个 Ratatouille 自定义分类（threshing / squeezing / demolding / baking /
 * bakesmoking / freezing / composting）的 RecipeType 期望 RecipeHolder，与 Create 注册的数据一致。
 */
@Pseudo
@Mixin(targets = "org.forsteri.ratatouille.compat.jei.RatatouilleJei$CategoryBuilder", remap = false)
public abstract class RatatouilleJeiRecipeTypeMixin {
    @ModifyExpressionValue(
            method = "build(Ljava/lang/String;Lcom/simibubi/create/compat/jei/category/CreateRecipeCategory$Factory;)Lcom/simibubi/create/compat/jei/category/CreateRecipeCategory;",
            at = @At(value = "NEW", target = "(Lnet/minecraft/resources/ResourceLocation;Ljava/lang/Class;)Lmezz/jei/api/recipe/RecipeType;")
    )
    private RecipeType<?> createdelightcore$useRecipeHolderType(RecipeType<?> original) {
        return RecipeType.createRecipeHolderType(original.getUid());
    }
}