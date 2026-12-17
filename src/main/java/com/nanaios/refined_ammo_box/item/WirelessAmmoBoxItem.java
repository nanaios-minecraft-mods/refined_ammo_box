package com.nanaios.refined_ammo_box.item;

import com.nanaios.refined_ammo_box.RefinedAmmoBoxLang;
import com.nanaios.refined_ammo_box.config.RefinedAmmoBoxConfig;
import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxDataComponents;
import com.nanaios.refined_ammo_box.util.RSEnergyHelper;
import com.nanaios.refined_ammo_box.util.RSLinkHelper;
import com.nanaios.refined_ammo_box.util.RSLinkHelper.ActionResult;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.nbt.AmmoBoxItemDataAccessor;
import com.tacz.guns.item.AmmoBoxItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class WirelessAmmoBoxItem extends AmmoBoxItem implements ILinkableItem, ITimeStamp {
    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        // 手に持っているアイテムを取得
        ItemStack stack = player.getItemInHand(hand);

        // スニーク状態で使用した時に弾薬のデータをリセットする
        if (player.isCrouching()) {
            if (!level.isClientSide) {
                clearAmmoData(stack);
                player.displayClientMessage(RefinedAmmoBoxLang.CLEAR_AMMO_DATA.get(), true);
            }

            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);

        // エネルギーが無い場合は弾薬のデータをリセットし、弾薬箱として使えないようにする
        // (オーバーライドした setAmmoCount を呼ぶと RS ネットワークから弾薬が抜き取られてしまうので super を呼ぶ)
        if (!hasEnergy(stack)) {
            super.setAmmoCount(stack, 0);
            setAmmoId(stack, DefaultAssets.EMPTY_AMMO_ID);
            return;
        }

        // サーバーサイドでのみ動作させる
        if (level.isClientSide()) return;

        // プレイヤーでなければ処理を中断
        if (!(entity instanceof Player player)) return;

        // 弾薬のIDを取得
        ItemStack iGunStack = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean isUpdate = updateAmmoId(stack, iGunStack);

        // 負荷軽減のため1秒に1回更新する
        if (isWantUpdate(stack) || isUpdate) {
            // 弾薬箱の位置を記録する
            setPosition(stack, GlobalPos.of(level.dimension(), player.blockPosition()));

            // タイムスタンプを更新
            setTimeStamp(stack, System.currentTimeMillis());

            // 弾薬数を更新
            ActionResult result = updateAmmoCount(stack);

            switch (result.status()) {
                case NOT_LINKED -> player.displayClientMessage(RefinedAmmoBoxLang.NOT_LINKED.get(), true);
                case LINKED_NETWORK_NOT_FOUND -> player.displayClientMessage(RefinedAmmoBoxLang.NETWORK_NOT_FOUND.get(), true);
                default -> {
                }
            }
        }
    }

    /// 弾薬箱を使えるだけのエネルギーがあるか
    /// (Refined Storage がエネルギーを必要としない設定なら常に使える)
    ///
    /// @param stack 弾薬箱のItemStack
    public boolean hasEnergy(ItemStack stack) {
        return !RSEnergyHelper.isEnergyRequired() || RSEnergyHelper.getStored(stack) > 0;
    }

    /// 弾薬箱のエネルギーを消費する
    ///
    /// @param stack  弾薬箱のItemStack
    /// @param amount 消費するエネルギー
    protected void drainEnergy(ItemStack stack, long amount) {
        RSEnergyHelper.drain(stack, amount);
    }

    /// 弾薬数あたりの消費エネルギー
    private static long energyFor(int ammoCount) {
        return (long) RefinedAmmoBoxConfig.AMMO_BOX_USE_POWER_PER_AMMO.get() * ammoCount;
    }

    /// 弾薬箱が存在する位置 (ディメンションと座標) を設定する
    ///
    /// @param stack    弾薬箱のItemStack
    /// @param position 位置
    public void setPosition(ItemStack stack, GlobalPos position) {
        stack.set(RefinedAmmoBoxDataComponents.AMMO_BOX_POSITION, position);
    }

    /// 弾薬箱が存在する位置 (ディメンションと座標) を取得する
    ///
    /// @param stack 弾薬箱のItemStack
    @Nullable
    public GlobalPos getPosition(ItemStack stack) {
        return stack.get(RefinedAmmoBoxDataComponents.AMMO_BOX_POSITION);
    }

    /// 弾薬箱の情報を更新する必要があるかどうかを返す
    ///
    /// @param stack 弾薬箱のItemStack
    public boolean isWantUpdate(ItemStack stack) {
        return (System.currentTimeMillis() - getTimeStamp(stack)) > 1000;
    }

    /// 弾薬IDを銃から取得し更新する
    /// 更新が発生した場合はtrueを返す
    ///
    /// @param ammoBox  弾薬箱のItemStack
    /// @param gunStack 銃のItemStack
    public boolean updateAmmoId(ItemStack ammoBox, ItemStack gunStack) {
        // 銃でなければ処理を中断
        if (!(gunStack.getItem() instanceof IGun gun)) return false;

        // 弾薬のIDを取得
        ResourceLocation ammoId = TimelessAPI.getCommonGunIndex(gun.getGunId(gunStack))
                .map(commonGunIndex -> commonGunIndex.getGunData().getAmmoId())
                .orElse(DefaultAssets.EMPTY_AMMO_ID);

        // 弾薬IDが同じなら処理を中断
        if (ammoId.equals(getAmmoId(ammoBox))) return false;

        // 弾薬IDを更新
        setAmmoId(ammoBox, ammoId);
        return true;
    }

    /// 弾薬数をRSネットワークから取得し更新する
    ///
    /// @param stack 弾薬箱のItemStack
    public ActionResult updateAmmoCount(ItemStack stack) {
        // 弾薬の情報を取得
        ItemStack ammo = AmmoItemBuilder.create().setId(getAmmoId(stack)).setCount(1).build();

        // 弾薬数を更新 (実際には取り出さずに、取り出せる数を数える)
        ActionResult result = RSLinkHelper.extractAmmo(stack, getPosition(stack), ammo, Integer.MAX_VALUE, Action.SIMULATE);
        // 弾薬箱の弾薬数を直接更新
        super.setAmmoCount(stack, result.count());
        // リンク状態を更新
        this.setLinked(stack, result.status() == ActionResult.Status.SUCCESS);

        return result;
    }

    @Override
    public boolean isAmmoBoxOfGun(ItemStack gun, ItemStack ammoBox) {
        if (getAmmoCount(ammoBox) <= 0) return false;
        return super.isAmmoBoxOfGun(gun, ammoBox);
    }

    @Override
    public void setAmmoCount(ItemStack ammoBox, int count) {
        //弾薬が減少している個数を計算
        int oldCount = this.getAmmoCount(ammoBox);
        int diff = oldCount - count;
        if (diff == 0) return;

        // 弾薬箱が存在する位置を取得
        GlobalPos position = getPosition(ammoBox);
        if (position == null) return;

        ItemStack ammo = AmmoItemBuilder.create().setId(getAmmoId(ammoBox)).setCount(1).build();

        // 弾薬数が増加している場合 (TACZ 1.2.0 以降の弾薬の取り出しや弾薬保管ブロックからの補充で弾薬箱へ弾薬が戻される場合など)
        if (diff < 0) {
            returnAmmo(position, ammoBox, ammo, -diff);
            return;
        }

        // 弾薬をRSネットワークから取り出す
        int extracted = RSLinkHelper.extractAmmo(ammoBox, position, ammo, diff, Action.EXECUTE).count();

        // エネルギーを消費
        if (extracted > 0) {
            drainEnergy(ammoBox, energyFor(extracted));
        }

        // 弾薬数を再取得して設定
        updateAmmoCount(ammoBox);
    }

    /// 弾薬箱へ戻された弾薬をRSネットワークへ搬入する
    /// 搬入しきれなかった弾薬は消失しないよう弾薬箱の座標にドロップする
    ///
    /// @param position 弾薬箱の位置
    /// @param ammoBox  弾薬箱のItemStack
    /// @param ammo     弾薬のItemStack
    /// @param count    戻された弾薬数
    private void returnAmmo(GlobalPos position, ItemStack ammoBox, ItemStack ammo, int count) {
        // 弾薬をRSネットワークへ搬入する
        int inserted = RSLinkHelper.insertAmmo(ammoBox, position, ammo, count, Action.EXECUTE).count();

        // エネルギーを消費
        if (inserted > 0) {
            drainEnergy(ammoBox, energyFor(inserted));
        }

        // 搬入しきれなかった弾薬をドロップする
        int remaining = count - inserted;
        ServerLevel level = getServerLevel(position);
        if (level != null) {
            BlockPos pos = position.pos();
            int maxStackSize = Math.max(1, ammo.getMaxStackSize());
            while (remaining > 0) {
                int dropCount = Math.min(remaining, maxStackSize);
                ItemStack drop = ammo.copyWithCount(dropCount);
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                entity.setNoPickUpDelay();
                level.addFreshEntity(entity);
                remaining -= dropCount;
            }
        }

        // 弾薬数を再取得して設定
        updateAmmoCount(ammoBox);
    }

    /// 弾薬箱が存在するレベルを取得する
    @Nullable
    private static ServerLevel getServerLevel(GlobalPos position) {
        // クライアント側 (専用サーバー接続時) ではサーバーが存在しない
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        return server.getLevel(position.dimension());
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return RefinedAmmoBoxLang.AMMO_BOX_NAME.get();
    }

    @Override
    public boolean overrideOtherStackedOnMe(@NotNull ItemStack stack, @NotNull ItemStack other, @NotNull Slot slot, @NotNull ClickAction action, @NotNull Player player, @NotNull SlotAccess access) {
        return false;
    }

    @Override
    public boolean overrideStackedOnOther(@NotNull ItemStack ammoBox, @NotNull Slot slot, @NotNull ClickAction action, @NotNull Player player) {
        return false;
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        return RefinedStorageApi.INSTANCE.getEnergyItemHelper().isBarVisible(stack);
    }

    @Override
    public int getBarWidth(@NotNull ItemStack stack) {
        return RefinedStorageApi.INSTANCE.getEnergyItemHelper().getBarWidth(stack);
    }

    @Override
    public int getBarColor(@NotNull ItemStack stack) {
        return RefinedStorageApi.INSTANCE.getEnergyItemHelper().getBarColor(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(@NotNull ItemStack oldStack, @NotNull ItemStack newStack, boolean slotChanged) {
        return false;
    }

    /// ストレージネットワークの機器 (コントローラーやケーブルなど) に使うと、そのネットワークにリンクする
    /// (GUI を持つ機器はスニークしながら使う。Refined Storage の無線グリッドと同じ)
    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext ctx) {
        return RefinedStorageApi.INSTANCE.getNetworkItemHelper().bind(ctx);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        RefinedStorageApi.INSTANCE.getEnergyItemHelper().addTooltip(stack, tooltip);
        RefinedStorageApi.INSTANCE.getNetworkItemHelper().addTooltip(stack, tooltip);
    }

    /// 弾薬IDと弾薬数を削除する
    public void clearAmmoData(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(AmmoBoxItemDataAccessor.AMMO_ID_TAG);
            tag.remove(AmmoBoxItemDataAccessor.AMMO_COUNT_TAG);
        });
    }
}
