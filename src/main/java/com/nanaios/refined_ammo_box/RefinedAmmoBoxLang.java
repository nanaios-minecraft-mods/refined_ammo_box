package com.nanaios.refined_ammo_box;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public enum RefinedAmmoBoxLang {
    CREATIVE_TAB_NAME("itemGroup.refined_ammo_box.creative_tab"),
    AMMO_BOX_NAME("item.refined_ammo_box.ammo_box"),
    CLEAR_AMMO_DATA("chat.refined_ammo_box.cleared_ammo_data"),
    NOT_LINKED("chat.refined_ammo_box.not_linked"),
    NETWORK_NOT_FOUND("chat.refined_ammo_box.network_not_found"),
    CREATIVE_WIRELESS_AMMO_BOX_NAME("item.refined_ammo_box.creative_ammo_box");

    private final String key;
    RefinedAmmoBoxLang(String key) {
        this.key = key;
    }

    public MutableComponent get(Object... args) {
        return Component.translatable(this.key, args);
    }
}
