package com.nanaios.refined_ammo_box.util;

import com.nanaios.refined_ammo_box.item.WirelessAmmoBoxItem;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// Create: Sentry Mechanical Arm との連携用の処理
public class SentryMechanicalArmUtil {

    /// セントリーアームに設置されているワイヤレス弾薬箱の情報を更新する
    ///
    /// @param level             レベル
    /// @param attachedAmmoBoxes 設置されている弾薬箱のリスト
    public static void updateAttachedAmmoBoxes(@NotNull Level level, NonNullList<ItemStack> attachedAmmoBoxes) {
        // サーバーサイドでのみ処理を行う
        if (level.isClientSide) return;

        for (ItemStack itemStack : attachedAmmoBoxes) {
            if (itemStack.isEmpty()) continue;
            if (!(itemStack.getItem() instanceof WirelessAmmoBoxItem wirelessAmmoBoxItem)) continue;

            // エネルギーが無い場合は、プレイヤーが持っているときと同じく弾薬箱として使えないようにする
            // (セントリーアームでは inventoryTick が呼ばれないため、ここで確かめる)
            if (wirelessAmmoBoxItem.clearAmmoDataIfOutOfEnergy(itemStack)) continue;

            if (!wirelessAmmoBoxItem.isWantUpdate(itemStack)) continue;

            // 設置されたタイムスタンプを更新する
            wirelessAmmoBoxItem.setTimeStamp(itemStack, System.currentTimeMillis());

            wirelessAmmoBoxItem.updateAmmoCount(itemStack);
        }
    }
}
