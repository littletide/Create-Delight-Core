package io.github.jasonsimpart.mixin.iceandfire;

import com.iafenvoy.iceandfire.world.structure.DragonCaveStructure;
import com.iafenvoy.iceandfire.world.structure.IceDragonCaveStructure;
import io.github.jasonsimpart.CreateDelightCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * 让 IceAndFireCE 的地下冰龙穴避开木卫二的地下海与渊海陷窟（移植 1.20.1 CDC #184 的避海思路）。
 *
 * <p>判定放在结构起点（{@link DragonCaveStructure#findGenerationPoint}），只读取生成器自己的群系源
 * （{@code BiomeSource#getNoiseBiome}，输入仅为世界种子和坐标），同一个龙穴在任何区块、任何生成顺序下答案一致；
 * 命中时直接不产生结构起点，不会出现被后续区块调用截断的半截龙穴。
 *
 * <p>不能读取区块里已写入的群系：Alex's Caves 的海沟结构会在各区块自己的结构放置阶段才把
 * {@code abyssal_chasm} 写进区块群系，同一坐标的读数会随生成进度变化。海沟范围由生成器群系源的
 * 渊海陷窟范围外扩约 32 格得到，所以这里在中心周围按 {@link #CDC$XZ_OFFSETS} × 海平面相对
 * {@link #CDC$Y_OFFSETS} 的三维网格采样生成器群系，任一点命中
 * {@code #createdelightcore:blocks_ice_dragon_caves} 就放弃这个龙穴。
 * Y 必须相对 {@code ChunkGenerator#getSeaLevel}：木卫二海平面约 96、冰壳 24–160；若采绝对 Y -32~32，
 * 会打进冰壳下的海水腔，把盖在海上的冰原穴整座取消。
 * 只对 {@link IceDragonCaveStructure} 生效；火星冰龙穴（不在该标签群系附近）、火/雷龙穴与所有龙巢不受影响。
 */
@Mixin(value = DragonCaveStructure.class, remap = false)
public abstract class IceDragonCaveStructureMixin {
    @Unique
    private static final TagKey<Biome> CDC$BLOCKS_ICE_DRAGON_CAVES =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("createdelightcore", "blocks_ice_dragon_caves"));
    @Unique
    private static final int[] CDC$XZ_OFFSETS = {-32, -16, 0, 16, 32};
    @Unique
    private static final int[] CDC$Y_OFFSETS = {-32, -16, 0, 16, 32};

    @Inject(method = "findGenerationPoint", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void cdc$skipIceCaveNearBlockedBiome(Structure.GenerationContext context,
                                                 CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if (!((Object) this instanceof IceDragonCaveStructure)) {
            return;
        }
        BlockPos pos = context.chunkPos().getMiddleBlockPosition(0);
        BiomeSource biomeSource = context.biomeSource();
        Climate.Sampler sampler = context.randomState().sampler();
        int seaLevel = context.chunkGenerator().getSeaLevel();
        for (int yOffset : CDC$Y_OFFSETS) {
            int y = seaLevel + yOffset;
            for (int dx : CDC$XZ_OFFSETS) {
                for (int dz : CDC$XZ_OFFSETS) {
                    Holder<Biome> biome = biomeSource.getNoiseBiome(
                            QuartPos.fromBlock(pos.getX() + dx), QuartPos.fromBlock(y), QuartPos.fromBlock(pos.getZ() + dz), sampler);
                    if (biome.is(CDC$BLOCKS_ICE_DRAGON_CAVES)) {
                        CreateDelightCore.LOGGER.info("[CDC] skip ice dragon cave at chunk {}: blocked biome {} at {}, {}, {} (seaLevel {})",
                                context.chunkPos(), biome.unwrapKey().map(k -> k.location().toString()).orElse("?"),
                                pos.getX() + dx, y, pos.getZ() + dz, seaLevel);
                        cir.setReturnValue(Optional.empty());
                        return;
                    }
                }
            }
        }
    }
}