package io.github.jasonsimpart.content.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import vectorwing.farmersdelight.common.utility.ItemUtils;

import java.util.function.Supplier;

/**
 * 可切披萨方块（1.21.1 回补）：4 块切片（slice 0..3），只能持刀右键切开并产出对应切片物品。
 * 对应的 1.20.1 Bakeries PizzaBlock 在 1.21.1 的 bakeries-1.21.1-1.0.4 中已不存在，故由 CDC 本体承载。
 */
public class PizzaBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty SLICE = IntegerProperty.create("slice", 0, 3);
    private static final VoxelShape BOX = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 2.0D, 15.0D);
    private static final int MAX_SLICES = 4;

    private final Supplier<? extends Item> sliceItem;

    public PizzaBlock(Properties properties, Supplier<? extends Item> sliceItem) {
        super(properties);
        this.sliceItem = sliceItem;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SLICE, 0));
    }

    public Item getSliceItem() {
        return sliceItem.get();
    }

    public int getSlice() {
        return MAX_SLICES;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BOX;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!ItemUtils.isKnife(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            int slice = state.getValue(SLICE);
            if (slice < getSlice() - 1) {
                level.setBlock(pos, state.setValue(SLICE, slice + 1), 3);
            } else {
                level.removeBlock(pos, false);
            }
            Direction direction = player.getDirection().getOpposite();
            ItemStack sliceStack = new ItemStack(sliceItem.get());
            ItemUtils.spawnItemEntity(level, sliceStack, pos.getX() + 0.5D, pos.getY() + 0.3D, pos.getZ() + 0.5D,
                    direction.getStepX() * 0.15D, 0.05D, direction.getStepZ() * 0.15D);
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.8F, 0.8F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SLICE);
    }
}