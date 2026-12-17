package com.nanaios.refined_ammo_box.util;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.energy.EnergyStorage;
import com.refinedmods.refinedstorage.api.network.impl.energy.EnergyStorageImpl;
import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.neoforge.support.energy.EnergyStorageAdapter;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.Optional;

/// 無線弾薬箱のエネルギーを Refined Storage 2 の仕組みで扱うためのヘルパー
///
/// エネルギーは Refined Storage の無線グリッドと同じく、ItemStack のデータコンポーネント (refinedstorage:energy) に保存される。
/// RS の EnergyStorageAdapter で包んで登録しておくと、RS の API (RefinedStorageApi#getEnergyStorage) と
/// 他の Mod の充電器 (NeoForge の IEnergyStorage) の両方から扱える。
public final class RSEnergyHelper {
    private RSEnergyHelper() {
    }

    /// 弾薬箱の ItemStack に付けるエネルギーの capability を作る
    /// 容量は Refined Storage の無線グリッドの設定 (wirelessGrid.energyCapacity) に合わせる
    ///
    /// @param stack 弾薬箱の ItemStack
    public static IEnergyStorage createEnergyCapability(ItemStack stack) {
        long capacity = Math.clamp(Platform.INSTANCE.getConfig().getWirelessGrid().getEnergyCapacity(), 1, Long.MAX_VALUE);
        EnergyStorage energyStorage = RefinedStorageApi.INSTANCE.asItemEnergyStorage(new EnergyStorageImpl(capacity), stack);
        return new EnergyStorageAdapter(energyStorage);
    }

    /// 弾薬箱のエネルギーを取得する (エネルギーを持たないアイテムなら空)
    public static Optional<EnergyStorage> getEnergyStorage(ItemStack stack) {
        return RefinedStorageApi.INSTANCE.getEnergyStorage(stack);
    }

    /// 弾薬箱に蓄えられているエネルギー
    public static long getStored(ItemStack stack) {
        return getEnergyStorage(stack).map(EnergyStorage::getStored).orElse(0L);
    }

    /// Refined Storage がエネルギーを必要とする設定かどうか (RS の設定 requireEnergy)
    public static boolean isEnergyRequired() {
        return RefinedStorageApi.INSTANCE.isEnergyRequired();
    }

    /// 弾薬箱のエネルギーを消費する
    ///
    /// @param stack  弾薬箱の ItemStack
    /// @param amount 消費するエネルギー
    public static void drain(ItemStack stack, long amount) {
        if (amount <= 0 || !isEnergyRequired()) return;
        getEnergyStorage(stack).ifPresent(energy -> energy.extract(amount, Action.EXECUTE));
    }

    /// 弾薬箱を満充電にする
    public static void fill(ItemStack stack) {
        getEnergyStorage(stack).ifPresent(energy -> energy.receive(energy.getCapacity(), Action.EXECUTE));
    }
}
