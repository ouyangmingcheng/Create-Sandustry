package com.minechai.create_sandustry.infrastructure;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinErrorHandler;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/** Optional integration checks must not load game or optional-mod classes during bootstrap. */
public final class SandustryMixinPlugin implements IMixinConfigPlugin, IMixinErrorHandler {
    private static final String CONFIG_NAME = "createsandustry.mixins.json";
    private static final String COMPAT_PACKAGE = "com.minechai.create_sandustry.mixin.compat.";
    private static final String SABLE_PACKAGE = COMPAT_PACKAGE + "sable.";
    private static final String DRONE_PACKAGE = COMPAT_PACKAGE + "createstuffadditions.drone.";

    private boolean sablePresent;

    @Override
    public void onLoad(String mixinPackage) {
        Mixins.registerErrorHandlerClass(SandustryMixinPlugin.class.getName());
        // One Sable mixin targets vanilla Entity, so checking its target alone is insufficient.
        sablePresent = isClassPresent("dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision");
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".CrushingTagJeiMixin")) {
            return isClassPresent("mezz.jei.api.gui.builder.IRecipeLayoutBuilder");
        }
        if (mixinClassName.endsWith(".GoldAssemblyJeiMixin")) {
            return isClassPresent("mezz.jei.api.gui.widgets.IRecipeExtrasBuilder")
                    && !isClassPresent("com.starion.createjeicompat.SequencedAssemblyPageManager");
        }
        if (mixinClassName.startsWith(DRONE_PACKAGE)) {
            return DroneShaftSupport.isAvailable() && isClassPresent(targetClassName);
        }
        if (mixinClassName.startsWith(SABLE_PACKAGE)) {
            return sablePresent;
        }
        return !mixinClassName.startsWith(COMPAT_PACKAGE) || isClassPresent(targetClassName);
    }

    private static boolean isClassPresent(String className) {
        try {
            // ModLauncher only supports its transformed bytecode provider; this does not define the class.
            return MixinService.getService().getBytecodeProvider().getClassNode(className) != null;
        } catch (ClassNotFoundException | IOException absent) {
            return false;
        }
    }

    @Override
    public ErrorAction onPrepareError(IMixinConfig config, Throwable error, IMixinInfo mixin, ErrorAction action) {
        return errorAction(config, mixin, action);
    }

    @Override
    public ErrorAction onApplyError(String targetClassName, Throwable error, IMixinInfo mixin, ErrorAction action) {
        return errorAction(mixin == null ? null : mixin.getConfig(), mixin, action);
    }

    private static ErrorAction errorAction(IMixinConfig config, IMixinInfo mixin, ErrorAction action) {
        // These integrations previously used required:false configs; core and Sable remain required.
        // Scope the global error handler to our config so other mods retain their own error policies.
        if (config != null && CONFIG_NAME.equals(config.getName()) && mixin != null
                && mixin.getClassName().startsWith(COMPAT_PACKAGE)
                && !mixin.getClassName().startsWith(SABLE_PACKAGE)
                && !mixin.getClassName().startsWith(DRONE_PACKAGE)
                && action == ErrorAction.ERROR) {
            return ErrorAction.WARN;
        }
        return action;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
