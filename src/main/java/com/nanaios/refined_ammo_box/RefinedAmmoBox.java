package com.nanaios.refined_ammo_box;

import com.nanaios.refined_ammo_box.config.RefinedAmmoBoxConfig;
import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxCreativeTabs;
import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxDataComponents;
import com.nanaios.refined_ammo_box.registries.RefinedAmmoBoxItems;
import com.nanaios.refined_ammo_box.util.RSEnergyHelper;
import com.tacz.guns.GunMod;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(RefinedAmmoBox.MODID)
@EventBusSubscriber(modid = RefinedAmmoBox.MODID)
public class RefinedAmmoBox {
    public static final String MODID = "refined_ammo_box";
    public static final Logger LOGGER = LogManager.getLogger();

    public RefinedAmmoBox(IEventBus modEventBus, ModContainer modContainer) {
        // データコンポーネントの登録
        LOGGER.info("Registering Refined Ammo Box data components...");
        RefinedAmmoBoxDataComponents.DATA_COMPONENTS.register(modEventBus);

        // アイテムの登録
        LOGGER.info("Registering Refined Ammo Box items...");
        RefinedAmmoBoxItems.WIRELESS_ITEMS.register(modEventBus);
        RefinedAmmoBoxItems.FAKE_ITEMS.register(modEventBus);

        // クリエイティブタブの登録
        LOGGER.info("Registering Refined Ammo Box creative tabs...");
        RefinedAmmoBoxCreativeTabs.TABS.register(modEventBus);

        // コンフィグの登録
        LOGGER.info("Registering Refined Ammo Box config...");
        modContainer.registerConfig(ModConfig.Type.COMMON, RefinedAmmoBoxConfig.SPEC);
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // 無線弾薬箱にエネルギーを持たせる (Refined Storage の無線グリッドと同じ仕組み)
        // クリエイティブ無線弾薬箱はエネルギーを使わないので登録しない
        event.registerItem(
                Capabilities.EnergyStorage.ITEM,
                (stack, context) -> RSEnergyHelper.createEnergyCapability(stack),
                RefinedAmmoBoxItems.AMMO_BOX.get()
        );
    }

    @SubscribeEvent
    public static void buildContents(BuildCreativeModeTabContentsEvent event) {
        ResourceLocation targetTabLocation = ResourceLocation.fromNamespaceAndPath(GunMod.MOD_ID, "other");
        if (!event.getTabKey().location().equals(targetTabLocation)) return;

        LOGGER.info("Registering Refined Ammo Box items to other creative tab...");
        RefinedAmmoBoxItems.registerCreativeTab(event);
    }
}
