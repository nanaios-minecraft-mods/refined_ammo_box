package com.nanaios.refined_ammo_box.registries;

import com.mojang.serialization.Codec;
import com.nanaios.refined_ammo_box.RefinedAmmoBox;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/// 無線弾薬箱が ItemStack に持つデータ (1.20.1 版では NBT に入れていたもの)
public class RefinedAmmoBoxDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RefinedAmmoBox.MODID);

    /// 弾薬箱を最後に持っていたプレイヤーの位置 (ディメンションと座標)
    /// 銃のリロードなど、プレイヤーを受け取らない処理からネットワークの範囲を判定するために使う
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> AMMO_BOX_POSITION =
            DATA_COMPONENTS.registerComponentType(
                    "ammo_box_position",
                    builder -> builder
                            .persistent(GlobalPos.CODEC)
                            .networkSynchronized(GlobalPos.STREAM_CODEC)
            );

    /// リンク先のネットワークを使える状態かどうか (アイテムのモデルの切り替えに使う)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> AMMO_BOX_LINKED =
            DATA_COMPONENTS.registerComponentType(
                    "ammo_box_linked",
                    builder -> builder
                            .persistent(Codec.BOOL)
                            .networkSynchronized(ByteBufCodecs.BOOL)
            );

    /// 弾薬数を最後に更新した時刻 (ミリ秒)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> AMMO_BOX_REFRESH =
            DATA_COMPONENTS.registerComponentType(
                    "ammo_box_refresh",
                    builder -> builder
                            .persistent(Codec.LONG)
                            .networkSynchronized(ByteBufCodecs.VAR_LONG)
            );
}
