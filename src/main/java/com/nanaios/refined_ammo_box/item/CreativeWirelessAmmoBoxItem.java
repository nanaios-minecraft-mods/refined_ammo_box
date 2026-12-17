package com.nanaios.refined_ammo_box.item;

import com.nanaios.refined_ammo_box.RefinedAmmoBoxLang;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/// エネルギーを使わない無線弾薬箱 (エネルギーの capability も持たない)
public class CreativeWirelessAmmoBoxItem extends WirelessAmmoBoxItem {
    @Override
    public boolean hasEnergy(ItemStack stack) {
        return true;
    }

    @Override
    protected void drainEnergy(ItemStack stack, long amount) {
        // エネルギーを使わない
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        RefinedStorageApi.INSTANCE.getNetworkItemHelper().addTooltip(stack, tooltip);
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return RefinedAmmoBoxLang.CREATIVE_WIRELESS_AMMO_BOX_NAME.get().withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return true;
    }
}
