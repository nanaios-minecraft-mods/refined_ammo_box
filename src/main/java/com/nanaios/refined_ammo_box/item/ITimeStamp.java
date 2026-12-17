package com.nanaios.refined_ammo_box.item;

import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxDataComponents;
import net.minecraft.world.item.ItemStack;

/// タイムスタンプを管理するためのインターフェース
public interface ITimeStamp {
    /// タイムスタンプを取得する
    /// @param stack 対象のItemStack
    default long getTimeStamp(ItemStack stack) {
        return stack.getOrDefault(RefinedAmmoBoxDataComponents.AMMO_BOX_REFRESH, 0L);
    }

    /// タイムスタンプを設定する
    /// @param stack 対象のItemStack
    /// @param value 設定するタイムスタンプの値
    default void setTimeStamp(ItemStack stack, long value) {
        stack.set(RefinedAmmoBoxDataComponents.AMMO_BOX_REFRESH, value);
    }
}
