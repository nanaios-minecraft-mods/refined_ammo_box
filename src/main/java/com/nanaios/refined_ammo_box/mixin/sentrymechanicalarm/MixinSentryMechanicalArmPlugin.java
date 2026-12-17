package com.nanaios.refined_ammo_box.mixin.sentrymechanicalarm;

import com.nanaios.refined_ammo_box.RefinedAmmoBox;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/// Create: Sentry Mechanical Arm が導入されているときだけ連携用の Mixin を適用する
public class MixinSentryMechanicalArmPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String s) {

    }

    @Override
    public String getRefMapperConfig() {
        return "";
    }

    @Override
    public boolean shouldApplyMixin(String s, String s1) {
        boolean canApply = LoadingModList.get().getModFileById("sentrymechanicalarm") != null;
        if (canApply) {
            RefinedAmmoBox.LOGGER.info("Applying Mixin to Sentry Mechanical Arm");
        } else {
            RefinedAmmoBox.LOGGER.info("Sentry Mechanical Arm is not loaded, skipping Mixin");
        }
        return canApply;
    }

    @Override
    public void acceptTargets(Set<String> set, Set<String> set1) {

    }

    @Override
    public List<String> getMixins() {
        return List.of();
    }

    @Override
    public void preApply(String s, ClassNode classNode, String s1, IMixinInfo iMixinInfo) {

    }

    @Override
    public void postApply(String s, ClassNode classNode, String s1, IMixinInfo iMixinInfo) {

    }
}
