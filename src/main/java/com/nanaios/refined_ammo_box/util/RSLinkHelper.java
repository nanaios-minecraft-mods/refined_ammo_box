package com.nanaios.refined_ammo_box.util;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemPlayerValidator;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemPlayerValidator.PlayerCoordinates;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemTargetBlockEntity;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/// Refined Storage 2 のネットワークとのやり取りをまとめたヘルパー
///
/// ネットワークへのリンク (バインド) は RS の無線グリッドと同じく、ItemStack のデータコンポーネント
/// (refinedstorage:network_location) にネットワーク機器の位置として保存される。
/// 範囲の判定も RS と同じく、ネットワーク内の無線トランスミッターに任せる
/// (範囲アップグレードやクリエイティブ範囲アップグレードも RS 側で反映される)。
public final class RSLinkHelper {
    private RSLinkHelper() {
    }

    /// 弾薬箱がネットワークにリンクされているか
    public static boolean isBound(ItemStack stack) {
        return RefinedStorageApi.INSTANCE.getNetworkItemHelper().isBound(stack);
    }

    /// 弾薬箱のリンク先 (ネットワーク機器の位置)
    @Nullable
    public static GlobalPos getNetworkLocation(ItemStack stack) {
        return stack.get(DataComponents.INSTANCE.getNetworkLocation());
    }

    /// 弾薬箱のリンク先のネットワークを、指定した位置から使えるかどうかも含めて取得する
    ///
    /// RS の NetworkItemContext#resolveNetwork と同じ判定をする。
    /// NetworkItemContext はプレイヤーを必要とするが、銃のリロードなどはプレイヤーを渡さずに弾薬箱を使うため、
    /// 弾薬箱を最後に持っていたプレイヤーの位置で判定できるよう自前で行う。
    ///
    /// @param ammoBox  弾薬箱の ItemStack
    /// @param position 弾薬箱の位置
    public static Result resolveNetwork(ItemStack ammoBox, @Nullable GlobalPos position) {
        GlobalPos networkLocation = getNetworkLocation(ammoBox);
        if (networkLocation == null) return Result.notLinked();
        if (position == null) return Result.notFound();

        // クライアント側 (専用サーバー接続時) ではサーバーが存在しない
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return Result.notFound();

        ServerLevel networkLevel = server.getLevel(networkLocation.dimension());
        if (networkLevel == null || !networkLevel.isLoaded(networkLocation.pos())) return Result.notFound();

        if (!(networkLevel.getBlockEntity(networkLocation.pos()) instanceof NetworkItemTargetBlockEntity target)) {
            return Result.notFound();
        }
        Network network = target.getNetworkForItem();
        if (network == null) return Result.notFound();

        // ネットワーク内の無線トランスミッターのどれかの範囲内にいるか
        PlayerCoordinates coordinates = new PlayerCoordinates(position.dimension(), Vec3.atCenterOf(position.pos()));
        boolean inRange = network.getComponent(GraphNetworkComponent.class)
                .getContainers(NetworkItemPlayerValidator.class)
                .stream()
                .anyMatch(validator -> validator.isValid(coordinates));
        if (!inRange) return Result.notFound();

        return Result.success(network);
    }

    /// 弾薬を RS の資源 (ResourceKey) に変換する
    public static Optional<ResourceKey> toResource(ItemStack ammo) {
        if (ammo.isEmpty()) return Optional.empty();
        return RefinedStorageApi.INSTANCE.getItemResourceFactory().create(ammo).map(ResourceAmount::resource);
    }

    /// 弾薬をネットワークから取り出す
    /// 返り値の弾薬数は取り出せた (SIMULATE なら取り出せる) 数
    ///
    /// @param ammoBox  弾薬箱の ItemStack
    /// @param position 弾薬箱の位置
    /// @param ammo     弾薬の ItemStack (個数は使わない)
    /// @param count    取り出す弾薬数の上限
    /// @param action   SIMULATE なら実際には取り出さない
    public static ActionResult extractAmmo(ItemStack ammoBox, @Nullable GlobalPos position, ItemStack ammo, int count, Action action) {
        Result result = resolveNetwork(ammoBox, position);
        if (result.network() == null) return new ActionResult(result.status(), 0);

        Optional<ResourceKey> resource = toResource(ammo);
        if (resource.isEmpty() || count <= 0) return new ActionResult(ActionResult.Status.SUCCESS, 0);

        StorageNetworkComponent storage = result.network().getComponent(StorageNetworkComponent.class);
        long extracted = storage.extract(resource.get(), count, action, Actor.EMPTY);
        return new ActionResult(ActionResult.Status.SUCCESS, (int) Math.clamp(extracted, 0, Integer.MAX_VALUE));
    }

    /// 弾薬をネットワークへ搬入する
    /// 返り値の弾薬数は実際に搬入できた数
    ///
    /// @param ammoBox  弾薬箱の ItemStack
    /// @param position 弾薬箱の位置
    /// @param ammo     弾薬の ItemStack (個数は使わない)
    /// @param count    搬入する弾薬数
    /// @param action   SIMULATE なら実際には搬入しない
    public static ActionResult insertAmmo(ItemStack ammoBox, @Nullable GlobalPos position, ItemStack ammo, int count, Action action) {
        Result result = resolveNetwork(ammoBox, position);
        if (result.network() == null) return new ActionResult(result.status(), 0);

        Optional<ResourceKey> resource = toResource(ammo);
        if (resource.isEmpty() || count <= 0) return new ActionResult(ActionResult.Status.SUCCESS, 0);

        StorageNetworkComponent storage = result.network().getComponent(StorageNetworkComponent.class);
        long inserted = storage.insert(resource.get(), count, action, Actor.EMPTY);
        return new ActionResult(ActionResult.Status.SUCCESS, (int) Math.clamp(inserted, 0, Integer.MAX_VALUE));
    }

    /// ネットワークの取得結果
    public record Result(ActionResult.Status status, @Nullable Network network) {
        static Result success(Network network) {
            return new Result(ActionResult.Status.SUCCESS, network);
        }

        static Result notLinked() {
            return new Result(ActionResult.Status.NOT_LINKED, null);
        }

        static Result notFound() {
            return new Result(ActionResult.Status.LINKED_NETWORK_NOT_FOUND, null);
        }
    }

    public record ActionResult(Status status, int count) {
        public enum Status {
            SUCCESS,
            /// ネットワークにリンクされていない
            NOT_LINKED,
            /// リンク先のネットワークが見つからないか、無線トランスミッターの範囲外
            LINKED_NETWORK_NOT_FOUND
        }
    }
}
