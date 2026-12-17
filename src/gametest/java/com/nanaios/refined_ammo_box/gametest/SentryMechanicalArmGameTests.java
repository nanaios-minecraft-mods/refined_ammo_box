package com.nanaios.refined_ammo_box.gametest;

import com.nanaios.refined_ammo_box.RefinedAmmoBox;
import com.nanaios.refined_ammo_box.config.RefinedAmmoBoxConfig;
import com.nanaios.refined_ammo_box.item.WirelessAmmoBoxItem;
import com.nanaios.refined_ammo_box.util.RSLinkHelper;
import com.nanaios.refined_ammo_box.util.SentryMechanicalArmUtil;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.apiimpl.API;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import euphy.upo.sentrymechanicalarm.content.SentryArmBlockEntity;
import euphy.upo.sentrymechanicalarm.content.VirtualSentryArmBlockEntity;
import euphy.upo.sentrymechanicalarm.registry.SentryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;

/// Create: Sentry Mechanical Arm との連携をゲーム内で確かめる GameTest
///
/// `./gradlew runGameTestServer` で実行する。描画やクライアントの操作が要る部分は対象外。
@GameTestHolder(RefinedAmmoBox.MODID)
@PrefixGameTestTemplate(false)
public class SentryMechanicalArmGameTests {
    /// 中身が空の 28x4x6 のストラクチャー
    private static final String TEMPLATE = "empty_28x4x6";

    private static final ResourceLocation GUN_ID = ResourceLocation.fromNamespaceAndPath("tacz", "glock_17");
    private static final ResourceLocation AMMO_ID = ResourceLocation.fromNamespaceAndPath("tacz", "9mm");
    private static final int STORED_AMMO = 100;

    // RS ネットワーク: クリエイティブコントローラーの上にワイヤレストランスミッター、横にクリエイティブストレージ
    private static final BlockPos CONTROLLER = new BlockPos(1, 0, 1);
    private static final BlockPos TRANSMITTER = new BlockPos(1, 1, 1);
    private static final BlockPos STORAGE = new BlockPos(1, 0, 2);
    // トランスミッターの範囲 (初期値 16 ブロック) の内と外
    private static final BlockPos ARM_IN_RANGE = new BlockPos(4, 0, 1);
    private static final BlockPos ARM_OUT_OF_RANGE = new BlockPos(26, 0, 1);

    // ---- テスト ----

    /// アームに取り付けた弾薬箱が、アームの位置で RS ネットワークから弾薬数を取得し、
    /// 弾薬を使うと RS ネットワークから取り出されエネルギーが減る
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void armSuppliesAmmoFromNetwork(GameTestHelper helper) {
        placeNetwork(helper);
        SentryArmBlockEntity arm = placeArm(helper, ARM_IN_RANGE);
        int[] energyBefore = new int[1];

        helper.startSequence()
                .thenWaitUntil(() -> assertNetworkReady(helper, ARM_IN_RANGE))
                .thenExecute(() -> storeAmmo(helper))
                .thenExecute(() -> {
                    helper.assertTrue(arm.addAmmoBox(newBox(helper, true)), "addAmmoBox returned false");

                    ItemStack attached = arm.attachedAmmoBoxes.get(0);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) attached.getItem();
                    assertEquals(helper, helper.absolutePos(ARM_IN_RANGE), item.getPos(attached), "box position");
                    assertEquals(helper, helper.getLevel(), item.getLevel(attached), "box level");
                    assertEquals(helper, AMMO_ID, item.getAmmoId(attached), "box ammo id");
                })
                .thenWaitUntil(() -> {
                    ItemStack attached = arm.attachedAmmoBoxes.get(0);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) attached.getItem();
                    assertEquals(helper, STORED_AMMO, item.getAmmoCount(attached), "box ammo count");
                    helper.assertTrue(item.isLinked(attached), "box is not linked");
                })
                .thenExecute(() -> {
                    // アームが撃つときと同じく、弾薬箱の setAmmoCount で弾薬を使う
                    ItemStack attached = arm.attachedAmmoBoxes.get(0);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) attached.getItem();
                    energyBefore[0] = item.getEnergyStored(attached);
                    ((IAmmoBox) item).setAmmoCount(attached, STORED_AMMO - 5);

                    assertEquals(helper, STORED_AMMO - 5, ammoInNetwork(helper), "ammo left in the network");
                    assertEquals(helper, STORED_AMMO - 5, item.getAmmoCount(attached), "box ammo count after use");
                    int cost = RefinedAmmoBoxConfig.AMMO_BOX_USE_POWER_PER_AMMO.get() * 5;
                    assertEquals(helper, energyBefore[0] - cost, item.getEnergyStored(attached), "box energy after use");
                })
                .thenSucceed();
    }

    /// エネルギーが無い弾薬箱をアームに取り付けても弾薬を出さず、RS ネットワークの弾薬も減らない
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void armOutOfEnergyBoxSuppliesNothing(GameTestHelper helper) {
        placeNetwork(helper);
        SentryArmBlockEntity arm = placeArm(helper, ARM_IN_RANGE);

        helper.startSequence()
                .thenWaitUntil(() -> assertNetworkReady(helper, ARM_IN_RANGE))
                .thenExecute(() -> storeAmmo(helper))
                .thenExecute(() -> helper.assertTrue(arm.addAmmoBox(newBox(helper, false)), "addAmmoBox returned false"))
                // 1 秒に 1 回の更新を 2 回分待つ
                .thenIdle(45)
                .thenExecute(() -> {
                    ItemStack attached = arm.attachedAmmoBoxes.get(0);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) attached.getItem();
                    assertEquals(helper, 0, item.getAmmoCount(attached), "box ammo count");
                    assertEquals(helper, DefaultAssets.EMPTY_AMMO_ID, item.getAmmoId(attached), "box ammo id");
                    helper.assertFalse(item.isAmmoBoxOfGun(arm.getHeldItem(), attached), "box still accepted as ammo for the gun");
                    assertEquals(helper, STORED_AMMO, ammoInNetwork(helper), "ammo left in the network");
                })
                .thenSucceed();
    }

    /// ワイヤレストランスミッターの範囲外のアームでは弾薬を出さない (範囲はアームの位置で判定する)
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void armOutOfRangeIsNotLinked(GameTestHelper helper) {
        placeNetwork(helper);
        SentryArmBlockEntity arm = placeArm(helper, ARM_OUT_OF_RANGE);

        helper.startSequence()
                .thenWaitUntil(() -> assertNetworkReady(helper, ARM_IN_RANGE))
                .thenExecute(() -> storeAmmo(helper))
                .thenExecute(() -> helper.assertTrue(arm.addAmmoBox(newBox(helper, true)), "addAmmoBox returned false"))
                .thenIdle(45)
                .thenExecute(() -> {
                    ItemStack attached = arm.attachedAmmoBoxes.get(0);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) attached.getItem();
                    assertEquals(helper, helper.absolutePos(ARM_OUT_OF_RANGE), item.getPos(attached), "box position");
                    assertEquals(helper, 0, item.getAmmoCount(attached), "box ammo count");
                    helper.assertFalse(item.isLinked(attached), "box is linked out of range");
                    assertEquals(helper, STORED_AMMO, ammoInNetwork(helper), "ammo left in the network");
                })
                .thenSucceed();
    }

    /// からくりに載ったアーム (VirtualSentryArmBlockEntity) が動くと、弾薬箱の位置情報が追従する
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void virtualArmMovesBoxPosition(GameTestHelper helper) {
        placeNetwork(helper);

        helper.startSequence()
                .thenWaitUntil(() -> assertNetworkReady(helper, ARM_IN_RANGE))
                .thenExecute(() -> storeAmmo(helper))
                .thenExecute(() -> {
                    VirtualSentryArmBlockEntity arm = new VirtualSentryArmBlockEntity(
                            SentryRegistry.SENTRY_ARM_BE.get(),
                            helper.absolutePos(ARM_OUT_OF_RANGE),
                            SentryRegistry.SENTRY_ARM_BLOCK.get().defaultBlockState()
                    );
                    ItemStack box = newBox(helper, true);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) box.getItem();
                    item.updateAmmoId(box, newGun(helper));
                    arm.attachedAmmoBoxes.set(0, box);

                    arm.setVirtualLevel(helper.getLevel());
                    assertEquals(helper, helper.getLevel(), item.getLevel(box), "box level after setVirtualLevel");

                    // 範囲内へ移動
                    arm.setVirtualPos(helper.absolutePos(ARM_IN_RANGE));
                    assertEquals(helper, helper.absolutePos(ARM_IN_RANGE), item.getPos(box), "box position after moving in range");
                    item.setTimeStamp(box, 0);
                    SentryMechanicalArmUtil.updateAttachedAmmoBoxes(helper.getLevel(), arm.attachedAmmoBoxes);
                    assertEquals(helper, STORED_AMMO, item.getAmmoCount(box), "box ammo count in range");

                    // 範囲外へ移動
                    arm.setVirtualPos(helper.absolutePos(ARM_OUT_OF_RANGE));
                    assertEquals(helper, helper.absolutePos(ARM_OUT_OF_RANGE), item.getPos(box), "box position after moving out of range");
                    item.setTimeStamp(box, 0);
                    SentryMechanicalArmUtil.updateAttachedAmmoBoxes(helper.getLevel(), arm.attachedAmmoBoxes);
                    assertEquals(helper, 0, item.getAmmoCount(box), "box ammo count out of range");
                })
                .thenSucceed();
    }

    /// プレイヤーが持っているときの動作 (inventoryTick) が変わっていない
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void playerCarriedBoxStillWorks(GameTestHelper helper) {
        placeNetwork(helper);

        helper.startSequence()
                .thenWaitUntil(() -> assertNetworkReady(helper, ARM_IN_RANGE))
                .thenExecute(() -> storeAmmo(helper))
                .thenExecute(() -> {
                    Player player = helper.makeMockPlayer();
                    BlockPos pos = helper.absolutePos(ARM_IN_RANGE);
                    player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                    player.setItemInHand(InteractionHand.MAIN_HAND, newGun(helper));

                    ItemStack charged = newBox(helper, true);
                    WirelessAmmoBoxItem item = (WirelessAmmoBoxItem) charged.getItem();
                    item.inventoryTick(charged, helper.getLevel(), player, 9, false);
                    assertEquals(helper, AMMO_ID, item.getAmmoId(charged), "charged box ammo id");
                    assertEquals(helper, STORED_AMMO, item.getAmmoCount(charged), "charged box ammo count");

                    ItemStack empty = newBox(helper, false);
                    item.inventoryTick(empty, helper.getLevel(), player, 10, false);
                    assertEquals(helper, DefaultAssets.EMPTY_AMMO_ID, item.getAmmoId(empty), "empty box ammo id");
                    assertEquals(helper, 0, item.getAmmoCount(empty), "empty box ammo count");
                })
                .thenSucceed();
    }

    // ---- 準備 ----

    private static Block block(String id) {
        Block block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.parse(id));
        if (block == null || block == Blocks.AIR) throw new GameTestAssertException("Block not found: " + id);
        return block;
    }

    private static void placeNetwork(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, block("refinedstorage:creative_controller"));
        helper.setBlock(STORAGE, block("refinedstorage:creative_storage_block"));

        // トランスミッターは下のブロックとつながる
        BlockState transmitter = block("refinedstorage:wireless_transmitter").defaultBlockState();
        Property<?> direction = transmitter.getBlock().getStateDefinition().getProperty("direction");
        if (direction instanceof DirectionProperty property && property.getPossibleValues().contains(Direction.DOWN)) {
            transmitter = transmitter.setValue(property, Direction.DOWN);
        }
        helper.setBlock(TRANSMITTER, transmitter);
    }

    private static INetwork network(GameTestHelper helper) {
        return API.instance().getNetworkManager(helper.getLevel()).getNetwork(helper.absolutePos(CONTROLLER));
    }

    private static void assertNetworkReady(GameTestHelper helper, BlockPos inRange) {
        INetwork network = network(helper);
        helper.assertTrue(network != null, "RS network does not exist");
        helper.assertTrue(network.canRun(), "RS network is not running");
        helper.assertTrue(RSLinkHelper.isInnerRange(network, helper.getLevel(), helper.absolutePos(inRange)),
                "wireless transmitter is not connected");
    }

    private static ItemStack ammo() {
        return AmmoItemBuilder.create().setId(AMMO_ID).setCount(1).build();
    }

    private static void storeAmmo(GameTestHelper helper) {
        ItemStack remainder = network(helper).insertItem(ammo(), STORED_AMMO, Action.PERFORM);
        helper.assertTrue(remainder.isEmpty(), "could not store ammo in the network: " + remainder.getCount() + " left");
        assertEquals(helper, STORED_AMMO, ammoInNetwork(helper), "ammo stored in the network");
    }

    private static int ammoInNetwork(GameTestHelper helper) {
        return network(helper).extractItem(ammo(), Integer.MAX_VALUE, Action.SIMULATE).getCount();
    }

    private static ItemStack newGun(GameTestHelper helper) {
        ItemStack gun = GunItemBuilder.create().setId(GUN_ID).setFireMode(FireMode.SEMI).build();
        helper.assertFalse(gun.isEmpty(), "could not create gun " + GUN_ID);
        return gun;
    }

    private static SentryArmBlockEntity placeArm(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, SentryRegistry.SENTRY_ARM_BLOCK.get());
        if (!(helper.getBlockEntity(pos) instanceof SentryArmBlockEntity arm)) throw new GameTestAssertException("Sentry Mechanical Arm block entity not found");
        arm.setHeldItem(newGun(helper));
        return arm;
    }

    /// RS ネットワークにつないだワイヤレス弾薬箱を作る
    private static ItemStack newBox(GameTestHelper helper, boolean charged) {
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(RefinedAmmoBox.MODID, "ammo_box"));
        if (!(item instanceof WirelessAmmoBoxItem wirelessAmmoBoxItem)) throw new GameTestAssertException("Wireless Ammo Box item not found");

        ItemStack box = new ItemStack(item);
        BlockPos controller = helper.absolutePos(CONTROLLER);
        RSLinkHelper.putNode(box, controller.getX(), controller.getY(), controller.getZ(), helper.getLevel().dimension().location().toString());
        if (charged) {
            wirelessAmmoBoxItem.receiveEnergy(box, Integer.MAX_VALUE, false);
            helper.assertTrue(wirelessAmmoBoxItem.getEnergyStored(box) > 0, "could not charge the box");
        }
        return box;
    }

    private static void assertEquals(GameTestHelper helper, Object expected, Object actual, String what) {
        helper.assertTrue(Objects.equals(expected, actual), what + ": expected " + expected + " but was " + actual);
    }
}
