package com.nanaios.refined_ammo_box.item;

import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxDataComponents;
import net.minecraft.world.item.ItemStack;

public interface ILinkableItem {
    /// ItemStackにリンク状態フラグを設定する
    ///
    /// @param stack    リンク状態を設定するItemStack
    /// @param isLinked リンク状態フラグ
    default void setLinked(ItemStack stack, boolean isLinked) {
        if (isLinked) {
            stack.set(RefinedAmmoBoxDataComponents.AMMO_BOX_LINKED, true);
        } else {
            stack.remove(RefinedAmmoBoxDataComponents.AMMO_BOX_LINKED);
        }
    }

    /// ItemStackのリンク状態を取得する
    ///
    /// @param stack リンク状態を確認するItemStack
    default boolean isLinked(ItemStack stack) {
        return stack.getOrDefault(RefinedAmmoBoxDataComponents.AMMO_BOX_LINKED, false);
    }
}
