package io.github.jasonsimpart.mixin.lightmanscurrency;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.jasonsimpart.util.CoinTradeOffer;
import io.github.jasonsimpart.util.TradeCoins;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(MerchantOffer.class)
public abstract class MerchantOfferMixin implements CoinTradeOffer {
    @Shadow @Final private ItemCost baseCostA;
    @Shadow @Final private Optional<ItemCost> costB;
    @Shadow @Final private ItemStack result;
    @Shadow public abstract ItemStack getCostA();
    @Shadow public abstract ItemStack getCostB();

    @Unique private TradeCoins createdelightcore$coins;
    @Unique private ItemStack createdelightcore$change = ItemStack.EMPTY;
    @Unique private ItemStack createdelightcore$second;
    @Unique private ItemStack createdelightcore$payout;

    @Unique
    private ItemStack createdelightcore$rawSecond() {
        return costB.map(ItemCost::itemStack).orElse(ItemStack.EMPTY);
    }

    @Override
    public void createdelightcore$enableCoins(TradeCoins coins) {
        ItemStack baseA = baseCostA.itemStack();
        ItemStack rawB = createdelightcore$rawSecond();
        ItemStack rawResult = result;
        createdelightcore$coins = coins.canPromote(baseA) ? coins : null;
        ItemStack second = coins.single(rawB);
        ItemStack payout = coins.single(rawResult);
        createdelightcore$second = ItemStack.matches(second, rawB) ? null : second;
        createdelightcore$payout = ItemStack.matches(payout, rawResult) ? null : payout;
        createdelightcore$change = ItemStack.EMPTY;
    }

    @ModifyReturnValue(method = "getCostA", at = @At("RETURN"), require = 1)
    private ItemStack createdelightcore$afterDiscount(ItemStack actual) {
        if (createdelightcore$coins == null) {
            return actual;
        }
        TradeCoins.Price price = createdelightcore$coins.payment(actual, createdelightcore$rawSecond());
        createdelightcore$change = price.second();
        return price.first();
    }

    @ModifyReturnValue(method = "getCostB", at = @At("RETURN"), require = 1)
    private ItemStack createdelightcore$secondPrice(ItemStack original) {
        if (createdelightcore$coins != null && original.isEmpty()) {
            // Re-evaluate the first price even when the wallet requests slot B before slot A.
            getCostA();
            return createdelightcore$change;
        }
        return createdelightcore$second == null ? original : createdelightcore$second;
    }

    @ModifyReturnValue(method = "getResult", at = @At("RETURN"), require = 1)
    private ItemStack createdelightcore$showPayout(ItemStack original) {
        return createdelightcore$payout == null ? original : createdelightcore$payout;
    }

    @ModifyReturnValue(method = "assemble", at = @At("RETURN"), require = 1)
    private ItemStack createdelightcore$payCoins(ItemStack original) {
        return createdelightcore$payout == null ? original : createdelightcore$payout.copy();
    }

    // Vanilla 1.21.1 checks the raw ItemCost fields, which still hold the pre-promotion copper price.
    @Inject(method = "satisfiedBy", at = @At("HEAD"), cancellable = true, require = 1)
    private void createdelightcore$checkPromotedPayment(ItemStack offeredA, ItemStack offeredB,
                                                        CallbackInfoReturnable<Boolean> cir) {
        if (createdelightcore$coins == null) return;
        ItemStack priceA = getCostA();
        ItemStack priceB = getCostB();
        boolean ok = !priceA.isEmpty() && priceA.getCount() <= offeredA.getCount()
                && ItemStack.isSameItemSameComponents(priceA, offeredA)
                && (priceB.isEmpty() || priceB.getCount() <= offeredB.getCount()
                        && ItemStack.isSameItemSameComponents(priceB, offeredB));
        cir.setReturnValue(ok);
    }
}