package io.github.jasonsimpart.compat.mbd2;

import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.api.recipe.MBDRecipeBuilder;
import com.lowdragmc.mbd2.api.registry.MBDRegistries;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTrait;
import com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import io.github.jasonsimpart.util.ModIds;

/** Integration checks against a fixture exported independently from the old editor grid. */
@PrefixGameTestTemplate(false)
public final class MbdMachineTests {
    // GameTest's origin is the structure block, one block below the template.
    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 0);

    // Registration moved to io.github.jasonsimpart.test.GametestBootstrap so test classes
    // can be excluded from the published jar without a production code reference.

    @GameTest(template = "mbd_alloy", templateNamespace = "createdelightcore", timeoutTicks = 500)
    public static void alloyStructureAndProcessing(GameTestHelper helper) {
        checkAlloy(helper, false);
    }

    @GameTest(template = "mbd_alloy_double", templateNamespace = "createdelightcore", timeoutTicks = 500)
    public static void alloyDoubleCoilAndPorts(GameTestHelper helper) {
        checkAlloy(helper, true);
    }

    @GameTest(template = "mbd_alloy", templateNamespace = "createdelightcore", rotationSteps = 1, timeoutTicks = 500)
    public static void alloyRotatedStructure(GameTestHelper helper) {
        checkAlloy(helper, false);
    }

    /** 九期 P1-B：输入槽独占容量（a 槽 58 铁，Shift/AutoIO 补 64 只进 6，b 槽保持空；不同物品可占 b 槽）。 */
    @GameTest(template = "mbd_alloy", templateNamespace = "createdelightcore", timeoutTicks = 500)
    public static void alloyInputDistinctCapacity(GameTestHelper helper) {
        preloadPatternChunks(helper, CONTROLLER);
        whenFormed(helper, CONTROLLER, () -> {
            var machine = (MBDMultiblockMachine) ((IMachineBlockEntity) helper.getBlockEntity(CONTROLLER)).getMetaMachine();
            var input = (ItemSlotCapabilityTrait) machine.getTraitByName("forged_steel_import_item_slot");
            var storage = input.storage;
            storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 58));
            storage.setStackInSlot(1, ItemStack.EMPTY);

            // AutoIO / insertItemStacked：只把 a 槽补到 64，剩 58 退回，b 槽不动
            var leftover = ItemHandlerHelper.insertItemStacked(storage, new ItemStack(Items.IRON_INGOT, 64), false);
            helper.assertTrue(leftover.getCount() == 58, "insertItemStacked must insert only 6, leftover=" + leftover.getCount());
            helper.assertTrue(storage.getStackInSlot(0).getCount() == 64, "a slot must top up to 64");
            helper.assertTrue(storage.getStackInSlot(1).isEmpty(), "b slot must stay empty for the same item");

            // 独占：同物品不能另起 b 槽，不同物品可以
            var rejected = storage.insertItem(1, new ItemStack(Items.IRON_INGOT, 1), false);
            helper.assertTrue(rejected.getCount() == 1 && storage.getStackInSlot(1).isEmpty(), "same item must not start a second slot");
            var copper = storage.insertItem(1, new ItemStack(Items.COPPER_INGOT, 64), false);
            helper.assertTrue(copper.isEmpty() && storage.getStackInSlot(1).is(Items.COPPER_INGOT), "different item must occupy b slot");

            // GUI 槽位（ItemHandlerSlot 绑原始 storage）：Shift 快速移动与放置上限
            storage.setStackInSlot(1, ItemStack.EMPTY);
            var slotA = new com.lowdragmc.lowdraglib2.gui.slot.ItemHandlerSlot(storage, 0);
            var slotB = new com.lowdragmc.lowdraglib2.gui.slot.ItemHandlerSlot(storage, 1);
            var iron = new ItemStack(Items.IRON_INGOT, 64);
            helper.assertTrue(slotB.safeInsert(iron, 64).getCount() == 64 && storage.getStackInSlot(1).isEmpty(),
                    "Shift into empty b slot must be rejected while a slot holds iron");
            helper.assertTrue(slotA.safeInsert(iron, 64).getCount() == 58 && storage.getStackInSlot(0).getCount() == 64,
                    "Shift into a slot must top up 6 and leave 58");
            storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
            helper.assertTrue(slotB.getMaxStackSize(new ItemStack(Items.IRON_INGOT)) == 0, "b slot has zero room for duplicate iron");
            helper.assertTrue(slotB.mayPlace(new ItemStack(Items.COPPER_INGOT)), "b slot accepts a different item");

            // 对称：b 槽 58 铁，补 64 也只进 6（AutoIO / Shift 两者）
            storage.setStackInSlot(0, ItemStack.EMPTY);
            storage.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 58));
            var leftoverB = ItemHandlerHelper.insertItemStacked(storage, new ItemStack(Items.IRON_INGOT, 64), false);
            helper.assertTrue(leftoverB.getCount() == 58 && storage.getStackInSlot(1).getCount() == 64 && storage.getStackInSlot(0).isEmpty(),
                    "b slot 58 + 64 must insert only 6");
            // 满槽：a 槽 64 铁后再插 1 个铁仍被拒
            storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
            var full = storage.insertItem(0, new ItemStack(Items.IRON_INGOT, 1), false);
            helper.assertTrue(full.getCount() == 1 && storage.getStackInSlot(0).getCount() == 64, "full slot must reject extra items");
            helper.succeed();
        });
    }

    static void preloadPatternChunks(GameTestHelper helper, BlockPos center) {
        // MBD2's snapshot search covers possible repeated-pattern extents, beyond fixture bounds.
        for (int x = -32; x <= 32; x += 16) for (int z = -32; z <= 32; z += 16)
            helper.getLevel().getChunkAt(helper.absolutePos(center.offset(x, 0, z)));
    }

    static void whenFormed(GameTestHelper helper, BlockPos controller, Runnable check) {
        helper.startSequence().thenWaitUntil(() -> {
            var machine = (MBDMultiblockMachine) ((IMachineBlockEntity) helper.getBlockEntity(controller)).getMetaMachine();
            helper.assertTrue(machine.isFormed(), "Multiblock must form automatically before testing processing");
        }).thenExecute(check);
    }

    private static void checkAlloy(GameTestHelper helper, boolean doubled) {
        var port = new BlockPos(1, 2, 0);
        preloadPatternChunks(helper, CONTROLLER);
        if (doubled) {
            helper.setBlock(port, MBDRegistries.MACHINE_DEFINITIONS.get(MbdCompat.id("forged_steel_import_bus")).block());
            helper.setBlock(new BlockPos(3, 2, 0), MBDRegistries.MACHINE_DEFINITIONS.get(MbdCompat.id("forged_steel_export_bus")).block());
        }
        whenFormed(helper, CONTROLLER, () -> {
            helper.assertTrue(helper.getBlockState(CONTROLLER).is(MBDRegistries.MACHINE_DEFINITIONS.get(MbdCompat.id("alloy_electric_furnace")).block()),
                    "Controller fixture block: " + helper.getBlockState(CONTROLLER));
            var machine = (MBDMultiblockMachine) ((IMachineBlockEntity) helper.getBlockEntity(CONTROLLER)).getMetaMachine();
            helper.assertTrue(machine.checkPattern(), "Original alloy structure must form");
            helper.assertTrue(machine.isFormed(), "Original alloy structure must form automatically after placement");
            var input = (ItemSlotCapabilityTrait) machine.getTraitByName("forged_steel_import_item_slot");
            var output = (ItemSlotCapabilityTrait) machine.getTraitByName("forged_steel_export_item_slot");
            var energy = (ForgeEnergyCapabilityTrait) machine.getTraitByName("forged_steel_import_forge_energy_storage");
            helper.assertTrue(input.storage.getSlots() == 2, "Preserve two input slots");
            helper.assertTrue(output.storage.getSlots() == 2, "Preserve two output slots");
            helper.assertTrue(energy.storage.getMaxEnergyStored() == 800000, "Preserve 800k FE capacity");
            if (doubled) {
                var level = helper.getLevel();
                var position = helper.absolutePos(port);
                var items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, position, net.minecraft.core.Direction.NORTH);
                helper.assertTrue(items != null && items.getSlots() == 2, "Input bus must proxy controller inventory");
                helper.assertTrue(items.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "Input bus must accept input");
                helper.assertTrue(input.storage.getStackInSlot(0).is(Items.IRON_INGOT), "Proxy must use controller storage");
                helper.assertTrue(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, position, net.minecraft.core.Direction.SOUTH) == null,
                        "Input bus back face must stay closed");
            }
            input.storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
            helper.assertTrue(!input.storage.insertItem(1, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "Full duplicate input must be rejected");
            input.storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
            energy.storage.receiveEnergy(10000, false);
            int before = energy.storage.getEnergyStored();
            var type = MBDRegistries.RECIPE_TYPES.get(MbdCompat.id("alloy_electric_furnace"));
            var recipe = MBDRecipeBuilder.of(MbdCompat.id("test/alloy"), type)
                    .inputItems(Items.IRON_INGOT).outputItems(Items.GOLD_INGOT)
                    .input(ForgeEnergyRecipeCapability.CAP, 1000).duration(20).buildRawRecipe();
            var modifiers = machine.getDefinition().recipeLogicSettings().recipeModifiers();
            helper.assertTrue(modifiers.applyModifiers(machine.getRecipeLogic(), recipe).duration == (doubled ? 10 : 20), "Two coils halve duration; one does not");
            helper.assertTrue(modifiers.getMaxParallel(machine.getRecipeLogic(), recipe).apply(1).intValue() == (doubled ? 32 : 8), "Preserve coil-dependent parallel limits");
            machine.getRecipeLogic().setupRecipe(recipe);
            helper.assertTrue(input.storage.getStackInSlot(0).isEmpty(), "Recipe must consume input");
            helper.assertTrue(energy.storage.getEnergyStored() == before - 1000, "Recipe must consume exact FE");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(output.storage.getStackInSlot(0).is(Items.GOLD_INGOT), "Recipe must finish into output slot; status="
                        + machine.getRecipeLogic().getStatus() + ", progress=" + machine.getRecipeLogic().getProgress()
                        + ", valid=" + machine.getRecipeLogic().isValid() + ", run=" + machine.runRecipeLogic()
                        + ", formed=" + machine.isFormed());
                var casing = helper.getBlockState(new BlockPos(0, 1, 1));
                helper.setBlock(new BlockPos(0, 1, 1), Blocks.AIR);
                helper.assertTrue(!machine.checkPattern(), "Missing casing must invalidate structure");
                machine.onStructureInvalid(false);
                helper.setBlock(new BlockPos(0, 1, 1), casing);
                helper.assertTrue(machine.checkPattern(), "Restored casing must permit reforming");
                machine.onStructureFormed();
                var saved = helper.getBlockEntity(CONTROLLER).saveWithoutMetadata(helper.getLevel().registryAccess());
                var state = helper.getBlockState(CONTROLLER);
                helper.setBlock(CONTROLLER, Blocks.AIR);
                helper.setBlock(CONTROLLER, state);
                helper.getBlockEntity(CONTROLLER).loadWithComponents(saved, helper.getLevel().registryAccess());
                var restored = (MBDMultiblockMachine) ((IMachineBlockEntity) helper.getBlockEntity(CONTROLLER)).getMetaMachine();
                helper.assertTrue(((ItemSlotCapabilityTrait) restored.getTraitByName("forged_steel_export_item_slot")).storage.getStackInSlot(0).is(Items.GOLD_INGOT), "Output must survive save/load");
                helper.assertTrue(((ForgeEnergyCapabilityTrait) restored.getTraitByName("forged_steel_import_forge_energy_storage")).storage.getEnergyStored() == before - 1000, "FE must survive save/load");
                helper.succeed();
            });
        });
    }
}
