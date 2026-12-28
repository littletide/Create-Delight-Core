package io.github.jasonsimpart.client;

import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import com.simibubi.create.foundation.data.CreateRegistrate;
import io.github.jasonsimpart.CreateDelightCore;
import io.github.jasonsimpart.client.entity.PhantomArrowRenderer;
import io.github.jasonsimpart.client.tetra.TetraEnergyBarRenderer;
import io.github.jasonsimpart.client.tetra.TetraBlackKnightStatsBars;
import io.github.jasonsimpart.registry.ModBlocks;
import io.github.jasonsimpart.registry.ModEntities;
import io.github.jasonsimpart.registry.ModFluids;
import io.github.jasonsimpart.registry.ModItems;
import io.github.jasonsimpart.registry.ModSpriteShifts;
import io.github.jasonsimpart.util.ModIds;
import io.github.jasonsimpart.util.OptionalMods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientModEvents {
    private static final int LUSH_CONFITURE_COLOR = 0xF0612E;

    private ClientModEvents() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ClientModEvents::clientSetup);
        modEventBus.addListener(ClientModEvents::registerClientExtensions);
        modEventBus.addListener(ClientModEvents::registerBlockColors);
        modEventBus.addListener(ClientModEvents::registerItemColors);
        modEventBus.addListener(ClientModEvents::registerItemDecorations);
        modEventBus.addListener(ClientModEvents::registerEntityRenderers);
        modEventBus.addListener(ClientModEvents::registerBlockEntityRenderers);
        modEventBus.addListener(ClientModEvents::registerMenuScreens);
        modEventBus.addListener(ClientModEvents::registerGuiLayers);
        modEventBus.addListener(ClientModEvents::registerClientReloadListeners);
        NeoForge.EVENT_BUS.addListener(QuickReloadKeyHandler::onKeyInput);
        DisabledCreativeTabsClient.register();
        ItemUnificationClient.register();
        ChainCasingInput.register();
        NeoForge.EVENT_BUS.addListener(MigrationTooltips::append);
        NeoForge.EVENT_BUS.addListener(PackItemTooltips::append);
        NeoForge.EVENT_BUS.addListener(io.github.jasonsimpart.client.order.OrderClientTooltips::append);
        // 原 client_scripts/tooltip/tavern_base_colors.js：酒馆调酒原料的颜色/品质 tooltip
        if (OptionalMods.allLoaded(ModIds.KALEIDOSCOPE_TAVERN, ModIds.QUALITY_FOOD)) {
            NeoForge.EVENT_BUS.addListener(
                    io.github.jasonsimpart.client.kaleidoscopetavern.TavernIngredientTooltips::append);
        }
        NeoForge.EVENT_BUS.addListener(PackInputHints::tick);
        NeoForge.EVENT_BUS.addListener(ConfigurationModuleClientEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) ->
                io.github.jasonsimpart.network.SyncFoodValuesPayload.clearClientValues());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) -> {
            io.github.jasonsimpart.network.SyncFoodValuesPayload.clearClientValues();
            io.github.jasonsimpart.network.ClientDifficultyCache.clear();
            // 1.20.1 的 FuelCacheClientEvents：退出时清掉燃料缓存与护目镜倒计时，避免换服后显示旧数据。
            io.github.jasonsimpart.network.ClientOrderMarketCache.clear();
            io.github.jasonsimpart.network.ClientFuelCache.COOLER_MAP.clear();
            io.github.jasonsimpart.compat.unification.ClientItemUnificationCache.clear();
            io.github.jasonsimpart.network.ClientFuelCache.BURNER_MAP.clear();
            io.github.jasonsimpart.util.GoggleBurnTimeTicker.clear();
            if (io.github.jasonsimpart.network.ClientFuelCache.onUpdate != null) {
                io.github.jasonsimpart.network.ClientFuelCache.onUpdate.run();
            }
        });
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            registerConnectedTextures(ModBlocks.STEEL_CASING.get(), ModSpriteShifts.STEEL_CASING);
            registerConnectedTextures(ModBlocks.FORGE_STEEL_CASING.get(), ModSpriteShifts.FORGE_STEEL_CASING);
            registerConnectedTextures(ModBlocks.STEEL_GLASS_CASING.get(), ModSpriteShifts.STEEL_GLASS_CASING);
            registerConnectedTextures(ModBlocks.STEEL_CLEAR_GLASS_CASING.get(), ModSpriteShifts.STEEL_CLEAR_GLASS_CASING);
            ModFluids.SIMPLE_FLUIDS.forEach(fluid -> {
                // 1.20.1 给黏液流体单独设了 translucent，其余用 solid。
                RenderType layer = fluid.name().contains("slime") ? RenderType.translucent() : RenderType.solid();
                ItemBlockRenderTypes.setRenderLayer(fluid.source().get(), layer);
                ItemBlockRenderTypes.setRenderLayer(fluid.flowing().get(), layer);
            });
            registerWaystonesMoneyRenderer();
            registerEclipticSeasonsGrowthDetectorParticles();
            TetraBlackKnightStatsBars.register();
        });
    }

    private static void registerClientReloadListeners(
            net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
        // 订单数据原本只在服务端 AddReloadListenerEvent 注册；远程客户端 tooltip 需要本地也加载一份。
        event.registerReloadListener(io.github.jasonsimpart.content.order.data.OrderDataManager.INSTANCE);
    }

    /** 1.20.1 用 MenuScreens#register；1.21.1 该方法私有，改走 RegisterMenuScreensEvent。 */
    private static void registerMenuScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(io.github.jasonsimpart.registry.ModMenus.ORDER_REQUESTER.get(),
                io.github.jasonsimpart.content.order.machine.OrderRequesterScreen::new);
        event.register(io.github.jasonsimpart.registry.ModMenus.ORDER_BOARD.get(),
                io.github.jasonsimpart.content.order.board.OrderBoardScreen::new);
        event.register(io.github.jasonsimpart.registry.ModMenus.SUPPLY_COMMISSION_TABLE.get(),
                io.github.jasonsimpart.content.order.supply.SupplyCommissionScreen::new);
    }

    private static void registerGuiLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR,
                CreateDelightCore.id("difficulty_hud"), DifficultyHud::render);
    }

    private static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PHANTOM_ARROW.get(), PhantomArrowRenderer::new);
    }

    /** 方块实体渲染器：1.20.1 用 Registrate 的 renderer/visual 声明，1.21.1 在这里集中注册。 */
    private static void registerBlockEntityRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                io.github.jasonsimpart.registry.ModBlockEntities.SNOWMAN_COOLER.get(),
                io.github.jasonsimpart.content.cooler.SnowmanCoolerRenderer::new);
        event.registerBlockEntityRenderer(
                io.github.jasonsimpart.registry.ModBlockEntities.HUMIDITY_MACHINE.get(),
                io.github.jasonsimpart.content.humidity.HumidityMachineRenderer::new);
        event.registerBlockEntityRenderer(
                io.github.jasonsimpart.registry.ModBlockEntities.SMART_HUMIDITY_REGULATOR.get(),
                io.github.jasonsimpart.content.humidity.SmartHumidityRegulatorRenderer::new);
    }

    private static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        TetraEnergyBarRenderer.register(event);

        // 原 client_scripts/render/herbal_cookie.js：用 DataComponents 读取 Cosmopolitan 草本曲奇效果图标
        var herbalCookieDecorator = new io.github.jasonsimpart.client.cosmopolitan.HerbalCookieEffectDecorator();
        net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getOptional(ResourceLocation.fromNamespaceAndPath("cosmopolitan", "herbal_cookie"))
                .ifPresent(item -> event.register(item, herbalCookieDecorator));
        net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getOptional(ResourceLocation.fromNamespaceAndPath("createdelightcore", "herbal_cookie_dough"))
                .ifPresent(item -> event.register(item, herbalCookieDecorator));

        // 构形模块右上角的目标方块预览（1.20.1 由 ClientModEventHandler 注册）。
        var moduleDecorator = new io.github.jasonsimpart.content.configuration.ConfigurationModuleItemDecorator();
        event.register(ModItems.KINETIC_CONFIGURATION_MODULE.get(), moduleDecorator);
        event.register(ModItems.STRUCTURAL_CONFIGURATION_MODULE.get(), moduleDecorator);
        event.register(ModItems.FLUID_CONFIGURATION_MODULE.get(), moduleDecorator);
        event.register(ModItems.CONTROL_CONFIGURATION_MODULE.get(), moduleDecorator);
        event.register(ModItems.LOGISTICS_CONFIGURATION_MODULE.get(), moduleDecorator);

        if (OptionalMods.allLoaded(ModIds.EXTENDED_AE, ModIds.AE2)) {
            OptionalMods.invokeSoft(
                    "io.github.jasonsimpart.client.extendedae.ExtendedAeInfinityCellRenderer",
                    "register", new Class<?>[]{RegisterItemDecorationsEvent.class}, event);
        }
    }

    private static void registerWaystonesMoneyRenderer() {
        if (OptionalMods.allLoaded(ModIds.WAYSTONES, ModIds.LIGHTMANS_CURRENCY)) {
            OptionalMods.invokeRegister("io.github.jasonsimpart.client.waystones.WaystoneMoneyRequirementRenderer");
        }
    }

    private static void registerEclipticSeasonsGrowthDetectorParticles() {
        if (OptionalMods.isLoaded(ModIds.ECLIPTIC_SEASONS)) {
            OptionalMods.invokeRegisterSoft("io.github.jasonsimpart.client.eclipticseasons.EclipticSeasonsGrowthDetectorParticles");
        }
    }

    private static void registerConnectedTextures(net.minecraft.world.level.block.Block block, com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry shift) {
        CreateRegistrate.connectedTextures(() -> new SimpleCTBehaviour(shift)).accept(block);
    }

    private static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> LUSH_CONFITURE_COLOR, ModBlocks.LUSH_CONFITURE_JELLY.get(), ModBlocks.LUSH_CONFITURE_JELLO.get());
    }

    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 0 ? -1 : LUSH_CONFITURE_COLOR, ModBlocks.LUSH_CONFITURE_JELLY_BOTTLE.asItem());
        event.register((stack, tintIndex) -> LUSH_CONFITURE_COLOR, ModBlocks.LUSH_CONFITURE_JELLY.asItem(), ModBlocks.LUSH_CONFITURE_JELLO.asItem());
        event.register((stack, tintIndex) -> 0x808080, ModItems.UNACTIVATED_CRYSTALLINE_FLOWER.get());
        ModFluids.SIMPLE_FLUIDS.stream()
                .filter(ModFluids.SimpleFluid::hasBucket)
                .forEach(fluid -> event.register((stack, tintIndex) -> tintIndex == 1 ? fluid.tintColor() : -1, fluid.bucket().get()));
    }

    private static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        // Create 的 TintedFluidType 和我们自己的 SyrupFluidType 都会通过 FluidType#initializeClient 自行登记扩展，
        // 再登记一次就会撞 "Duplicate client extensions registration"（黏液、糖浆都踩过）。
        // 这里逐个 try：没有自带扩展的普通 FluidType 用我们的贴图实现，自带的就跳过。
        ModFluids.SIMPLE_FLUIDS.forEach(fluid -> {
            try {
                event.registerFluidType(new SimpleFluidClientExtensions(fluid), fluid.fluidType());
            } catch (IllegalStateException alreadyRegistered) {
                // 该流体类型自带客户端扩展，保留它自己的实现
            }
        });
    }

    private record SimpleFluidClientExtensions(ModFluids.SimpleFluid fluid) implements IClientFluidTypeExtensions {
        @Override
        public ResourceLocation getStillTexture() {
            return fluid.stillTexture();
        }

        @Override
        public ResourceLocation getFlowingTexture() {
            return fluid.flowingTexture();
        }

        @Override
        public ResourceLocation getOverlayTexture() {
            return fluid.overlayTexture();
        }

        @Override
        public ResourceLocation getRenderOverlayTexture(Minecraft mc) {
            return ModFluids.UNDERWATER_OVERLAY;
        }

        @Override
        public int getTintColor() {
            return fluid.tintColor();
        }

        @Override
        public int getTintColor(FluidState state, BlockAndTintGetter getter, net.minecraft.core.BlockPos pos) {
            return fluid.tintColor();
        }
    }
}
