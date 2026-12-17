package com.nanaios.refined_ammo_box.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class RefinedAmmoBoxConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.push("power");
    }

    public static final ModConfigSpec.IntValue AMMO_BOX_USE_POWER_PER_AMMO = BUILDER
            .comment("Energy consumed per round of ammo retrieved from an ammo box, default: 2",
                    "The ammo box holds as much energy as Refined Storage's Wireless Grid (wirelessGrid.energyCapacity in Refined Storage's config)")
            .defineInRange("AmmoBoxUsePowerPerAmmo", 2, 0, Integer.MAX_VALUE);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();
}
