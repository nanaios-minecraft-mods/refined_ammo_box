package com.nanaios.refined_ammo_box.gametest;

import com.nanaios.refined_ammo_box.RefinedAmmoBox;
import com.nanaios.refined_ammo_box.item.WirelessAmmoBoxItem;
import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxItems;
import com.nanaios.refined_ammo_box.util.RSEnergyHelper;
import com.nanaios.refined_ammo_box.util.RSLinkHelper;
import com.nanaios.refined_ammo_box.util.RSLinkHelper.ActionResult;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemTargetBlockEntity;
import com.refinedmods.refinedstorage.common.content.Blocks;
import com.refinedmods.refinedstorage.common.networking.WirelessTransmitterBlockEntity;
import com.refinedmods.refinedstorage.common.storage.ItemStorageVariant;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

/// 無線弾薬箱と Refined Storage 2 のネットワークのやり取りを確かめる
///
/// 盤面: クリエイティブコントローラーの上に 1k ストレージブロック、その上に無線トランスミッター (下向き) を置く。
/// プレイヤーは偽物 (makeMockPlayer) で、メインハンドに glock_17 (弾は tacz:9mm) を持たせる。
@GameTestHolder(RefinedAmmoBox.MODID)
@PrefixGameTestTemplate(false)
public final class WirelessAmmoBoxTest {
    private static final ResourceLocation GLOCK_17 = ResourceLocation.fromNamespaceAndPath("tacz", "glock_17");
    private static final ResourceLocation AMMO_9MM = ResourceLocation.fromNamespaceAndPath("tacz", "9mm");
    private static final BlockPos CONTROLLER = new BlockPos(1, 1, 1);
    private static final BlockPos STORAGE = CONTROLLER.above();
    private static final BlockPos TRANSMITTER = STORAGE.above();
    /// プレイヤー (弾薬箱) を置く位置。トランスミッターの基本範囲 (16) の中
    private static final Vec3 PLAYER_POS = new Vec3(3.5, 1, 3.5);
    /// オフハンドのスロット番号 (Inventory の 40 番)
    private static final int OFFHAND_SLOT = 40;

    private WirelessAmmoBoxTest() {
    }

    @GameTest(template = "empty")
    public static void countsExtractsAndReturnsNetworkAmmo(GameTestHelper helper) {
        prepareNetwork(helper, network -> {
            insertAmmo(helper, network, 100);

            Player player = preparePlayer(helper);
            ItemStack ammoBox = new ItemStack(RefinedAmmoBoxItems.AMMO_BOX.get());
            RSEnergyHelper.fill(ammoBox);
            long capacity = RSEnergyHelper.getStored(ammoBox);
            helper.assertTrue(capacity == 1000, "満充電のエネルギーが RS の無線グリッドの既定値 (1000) と違う: " + capacity);

            bind(helper, player, ammoBox);
            WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) ammoBox.getItem();

            // インベントリにある間の更新で、銃の弾薬 ID とネットワークの弾薬数が入る
            item.inventoryTick(ammoBox, helper.getLevel(), player, OFFHAND_SLOT, false);
            helper.assertTrue(AMMO_9MM.equals(item.getAmmoId(ammoBox)), "弾薬 ID が銃の弾薬になっていない: " + item.getAmmoId(ammoBox));
            helper.assertTrue(item.getAmmoCount(ammoBox) == 100, "弾薬数がネットワークの数 (100) になっていない: " + item.getAmmoCount(ammoBox));
            helper.assertTrue(item.isLinked(ammoBox), "リンク状態になっていない");

            // 30 発使う (リロード) と、ネットワークから 30 発減り、1 発 2 のエネルギーを使う
            item.setAmmoCount(ammoBox, 70);
            helper.assertTrue(networkAmmo(network) == 70, "ネットワークの弾薬が 70 になっていない: " + networkAmmo(network));
            helper.assertTrue(item.getAmmoCount(ammoBox) == 70, "弾薬箱の弾薬数が 70 になっていない: " + item.getAmmoCount(ammoBox));
            helper.assertTrue(RSEnergyHelper.getStored(ammoBox) == capacity - 60, "エネルギーが 60 減っていない: " + RSEnergyHelper.getStored(ammoBox));

            // 10 発戻す (弾を抜く) と、ネットワークへ搬入される
            item.setAmmoCount(ammoBox, 80);
            helper.assertTrue(networkAmmo(network) == 80, "戻した弾薬がネットワークに入っていない: " + networkAmmo(network));
            helper.assertTrue(item.getAmmoCount(ammoBox) == 80, "弾薬箱の弾薬数が 80 になっていない: " + item.getAmmoCount(ammoBox));
            helper.assertTrue(RSEnergyHelper.getStored(ammoBox) == capacity - 80, "エネルギーが 80 減っていない: " + RSEnergyHelper.getStored(ammoBox));

            // 無線トランスミッターの範囲外では使えない
            GlobalPos far = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(CONTROLLER).offset(500, 0, 0));
            item.setPosition(ammoBox, far);
            ActionResult outOfRange = item.updateAmmoCount(ammoBox);
            helper.assertTrue(outOfRange.status() == ActionResult.Status.LINKED_NETWORK_NOT_FOUND, "範囲外なのに見つかった: " + outOfRange.status());
            helper.assertTrue(item.getAmmoCount(ammoBox) == 0, "範囲外なのに弾薬数が 0 でない: " + item.getAmmoCount(ammoBox));
            helper.assertFalse(item.isLinked(ammoBox), "範囲外なのにリンク状態のまま");
            helper.assertTrue(networkAmmo(network) == 80, "範囲外で弾薬が動いた: " + networkAmmo(network));

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void unboundOrEmptyBoxSuppliesNothing(GameTestHelper helper) {
        prepareNetwork(helper, network -> {
            insertAmmo(helper, network, 100);
            Player player = preparePlayer(helper);

            // リンクしていない弾薬箱
            ItemStack unbound = new ItemStack(RefinedAmmoBoxItems.AMMO_BOX.get());
            RSEnergyHelper.fill(unbound);
            WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) unbound.getItem();
            item.inventoryTick(unbound, helper.getLevel(), player, OFFHAND_SLOT, false);
            ActionResult result = item.updateAmmoCount(unbound);
            helper.assertTrue(result.status() == ActionResult.Status.NOT_LINKED, "リンクしていないのに " + result.status());
            helper.assertTrue(item.getAmmoCount(unbound) == 0, "リンクしていないのに弾薬数が 0 でない");

            // エネルギーが無い弾薬箱
            ItemStack empty = new ItemStack(RefinedAmmoBoxItems.AMMO_BOX.get());
            bind(helper, player, empty);
            item.inventoryTick(empty, helper.getLevel(), player, OFFHAND_SLOT, false);
            helper.assertTrue(item.getAmmoCount(empty) == 0, "エネルギーが無いのに弾薬数が 0 でない: " + item.getAmmoCount(empty));
            helper.assertTrue(DefaultAssets.EMPTY_AMMO_ID.equals(item.getAmmoId(empty)), "エネルギーが無いのに弾薬 ID が残っている");
            helper.assertTrue(networkAmmo(network) == 100, "ネットワークの弾薬が減った: " + networkAmmo(network));

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void creativeBoxNeedsNoEnergy(GameTestHelper helper) {
        prepareNetwork(helper, network -> {
            insertAmmo(helper, network, 100);
            Player player = preparePlayer(helper);

            ItemStack ammoBox = new ItemStack(RefinedAmmoBoxItems.CREATIVE_AMMO_BOX.get());
            helper.assertTrue(RSEnergyHelper.getEnergyStorage(ammoBox).isEmpty(), "クリエイティブ無線弾薬箱がエネルギーを持っている");
            bind(helper, player, ammoBox);
            WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) ammoBox.getItem();

            item.inventoryTick(ammoBox, helper.getLevel(), player, OFFHAND_SLOT, false);
            helper.assertTrue(item.getAmmoCount(ammoBox) == 100, "弾薬数が 100 になっていない: " + item.getAmmoCount(ammoBox));
            item.setAmmoCount(ammoBox, 40);
            helper.assertTrue(networkAmmo(network) == 40, "ネットワークの弾薬が 40 になっていない: " + networkAmmo(network));

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void rsInfinityBoosterCardsExtendRange(GameTestHelper helper) {
        // RS Infinity Booster のカードは RS の無線トランスミッターの範囲判定を書き換えるので、弾薬箱もそのまま対応する
        prepareNetwork(helper, network -> {
            insertAmmo(helper, network, 10);
            Player player = preparePlayer(helper);
            ItemStack ammoBox = new ItemStack(RefinedAmmoBoxItems.CREATIVE_AMMO_BOX.get());
            bind(helper, player, ammoBox);
            WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) ammoBox.getItem();
            // 銃の弾薬 ID を入れる
            item.inventoryTick(ammoBox, helper.getLevel(), player, OFFHAND_SLOT, false);
            helper.assertTrue(item.getAmmoCount(ammoBox) == 10, "範囲内で弾薬数が 10 になっていない: " + item.getAmmoCount(ammoBox));

            GlobalPos far = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(CONTROLLER).offset(5000, 0, 0));
            GlobalPos nether = GlobalPos.of(Level.NETHER, helper.absolutePos(CONTROLLER));
            assertStatus(helper, item, ammoBox, far, ActionResult.Status.LINKED_NETWORK_NOT_FOUND);
            assertStatus(helper, item, ammoBox, nether, ActionResult.Status.LINKED_NETWORK_NOT_FOUND);

            WirelessTransmitterBlockEntity transmitter = helper.getBlockEntity(TRANSMITTER);
            helper.assertTrue(transmitter.addUpgrade(new ItemStack(boosterCard("infinity_card"))), "無限範囲カードを付けられない");
            assertStatus(helper, item, ammoBox, far, ActionResult.Status.SUCCESS);
            helper.assertTrue(item.getAmmoCount(ammoBox) == 10, "無限範囲カードで遠くから弾薬を数えられない: " + item.getAmmoCount(ammoBox));
            assertStatus(helper, item, ammoBox, nether, ActionResult.Status.LINKED_NETWORK_NOT_FOUND);

            helper.assertTrue(transmitter.addUpgrade(new ItemStack(boosterCard("dimension_card"))), "ディメンションカードを付けられない");
            assertStatus(helper, item, ammoBox, nether, ActionResult.Status.SUCCESS);
            helper.assertTrue(item.getAmmoCount(ammoBox) == 10, "ディメンションカードで別のディメンションから弾薬を数えられない: " + item.getAmmoCount(ammoBox));

            helper.succeed();
        });
    }

    private static Item boosterCard(String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("rsinfinitybooster", path);
        return BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new IllegalStateException(id + " が登録されていない"));
    }

    private static void assertStatus(GameTestHelper helper, WirelessAmmoBoxItem item, ItemStack ammoBox, GlobalPos position, ActionResult.Status expected) {
        item.setPosition(ammoBox, position);
        ActionResult.Status actual = item.updateAmmoCount(ammoBox).status();
        helper.assertTrue(actual == expected, position + " で " + expected + " のはずが " + actual);
    }

    @GameTest(template = "empty")
    public static void recipeIsLoaded(GameTestHelper helper) {
        // tacz:nbt の材料と RS のタグ (refinedstorage:controllers など) を読み込めているか
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RefinedAmmoBox.MODID, "wireless_ammo_box");
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent(), "レシピ " + id + " が読み込まれていない");
        helper.succeed();
    }

    /// ネットワークを組み、無線トランスミッターが動き出してから処理を始める
    private static void prepareNetwork(GameTestHelper helper, Consumer<Network> test) {
        helper.setBlock(CONTROLLER, Blocks.INSTANCE.getCreativeController().getDefault());
        helper.setBlock(STORAGE, Blocks.INSTANCE.getItemStorageBlock(ItemStorageVariant.ONE_K));
        helper.setBlock(TRANSMITTER, Blocks.INSTANCE.getWirelessTransmitter().getDefault().rotated(Direction.DOWN));

        GlobalPos near = GlobalPos.of(helper.getLevel().dimension(), BlockPos.containing(helper.absoluteVec(PLAYER_POS)));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    Network network = getNetwork(helper);
                    helper.assertTrue(network != null, "ネットワークができていない");
                    // 弾薬箱ではなく、範囲の判定 (無線トランスミッターが動いているか) だけを確かめる
                    ItemStack probe = new ItemStack(RefinedAmmoBoxItems.CREATIVE_AMMO_BOX.get());
                    probe.set(com.refinedmods.refinedstorage.common.content.DataComponents.INSTANCE.getNetworkLocation(),
                            GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(CONTROLLER)));
                    helper.assertTrue(RSLinkHelper.resolveNetwork(probe, near).network() != null, "無線トランスミッターが動いていない");
                })
                .thenExecute(() -> test.accept(getNetwork(helper)));
    }

    private static Network getNetwork(GameTestHelper helper) {
        if (helper.getBlockEntity(CONTROLLER) instanceof NetworkItemTargetBlockEntity target) {
            return target.getNetworkForItem();
        }
        return null;
    }

    /// 偽物のプレイヤー (サーバーのプレイヤー一覧には入らない)
    /// makeMockServerPlayerInLevel はログイン時に TaCZ が銃パックの同期パケットを送ろうとして落ちるので使わない
    private static Player preparePlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(PLAYER_POS);
        player.setPos(pos.x, pos.y, pos.z);
        ItemStack gun = GunItemBuilder.create().setId(GLOCK_17).setFireMode(FireMode.SEMI).build();
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        return player;
    }

    /// プレイヤーのオフハンドに弾薬箱を持たせ、コントローラーに使ってリンクする
    private static void bind(GameTestHelper helper, Player player, ItemStack ammoBox) {
        player.setItemInHand(InteractionHand.OFF_HAND, ammoBox);
        BlockPos controller = helper.absolutePos(CONTROLLER);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(controller), Direction.UP, controller, false);
        InteractionResult result = ammoBox.getItem().useOn(new UseOnContext(player, InteractionHand.OFF_HAND, hit));
        helper.assertTrue(result.consumesAction(), "コントローラーに使ってもリンクできなかった: " + result);
        helper.assertTrue(RSLinkHelper.isBound(ammoBox), "リンク先が保存されていない");
    }

    private static ResourceKey ammoResource() {
        ItemStack ammo = AmmoItemBuilder.create().setId(AMMO_9MM).setCount(1).build();
        return RSLinkHelper.toResource(ammo).orElseThrow();
    }

    private static void insertAmmo(GameTestHelper helper, Network network, int count) {
        long inserted = network.getComponent(StorageNetworkComponent.class).insert(ammoResource(), count, Action.EXECUTE, Actor.EMPTY);
        helper.assertTrue(inserted == count, "ネットワークに弾薬を入れられなかった: " + inserted);
    }

    private static long networkAmmo(Network network) {
        return network.getComponent(StorageNetworkComponent.class).get(ammoResource());
    }
}
