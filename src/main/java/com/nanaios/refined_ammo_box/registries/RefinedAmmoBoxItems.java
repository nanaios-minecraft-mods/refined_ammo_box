package com.nanaios.refined_ammo_box.registries;

import com.nanaios.refined_ammo_box.RefinedAmmoBox;
import com.nanaios.refined_ammo_box.item.CreativeWirelessAmmoBoxItem;
import com.nanaios.refined_ammo_box.item.TabIconItem;
import com.nanaios.refined_ammo_box.item.WirelessAmmoBoxItem;
import com.nanaios.refined_ammo_box.util.RSEnergyHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RefinedAmmoBoxItems {
    public static final DeferredRegister.Items WIRELESS_ITEMS = DeferredRegister.createItems(RefinedAmmoBox.MODID);
    public static final DeferredRegister.Items FAKE_ITEMS = DeferredRegister.createItems(RefinedAmmoBox.MODID);

    /// タブのアイコンアイテム
    public static final DeferredItem<TabIconItem> ICON = FAKE_ITEMS.register("tab_icon", TabIconItem::new);

    /// アイテムの登録
    public static final DeferredItem<WirelessAmmoBoxItem> AMMO_BOX = WIRELESS_ITEMS.register("ammo_box", WirelessAmmoBoxItem::new);
    public static final DeferredItem<CreativeWirelessAmmoBoxItem> CREATIVE_AMMO_BOX = WIRELESS_ITEMS.register("creative_ammo_box", CreativeWirelessAmmoBoxItem::new);

    public static void registerCreativeTab(CreativeModeTab.Output output) {
        for (DeferredHolder<Item, ? extends Item> registry : WIRELESS_ITEMS.getEntries()) {
            Item item = registry.get();
            output.accept(item);

            // 満充電のアイテムも追加する (エネルギーを持つアイテムで、RS がエネルギーを必要とする設定のときだけ)
            ItemStack fullEnergyStack = new ItemStack(item);
            if (RSEnergyHelper.isEnergyRequired() && RSEnergyHelper.getEnergyStorage(fullEnergyStack).isPresent()) {
                RSEnergyHelper.fill(fullEnergyStack);
                output.accept(fullEnergyStack);
            }
        }
    }
}
