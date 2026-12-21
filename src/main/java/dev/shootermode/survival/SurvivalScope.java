package dev.shootermode.survival;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class SurvivalScope {
    public static final String WORLD_ONLY = "Выживание Shooter Mode доступно только в обычном мире.";

    private SurvivalScope() {
    }

    public static boolean overworld(ResourceKey<Level> resourceKey) {
        return resourceKey != null && isOverworldId(resourceKey.m_135782_());
    }

    static boolean isOverworldId(ResourceLocation resourceLocation) {
        return resourceLocation != null && "minecraft".equals(resourceLocation.m_135827_()) && "overworld".equals(resourceLocation.m_135815_());
    }

    static boolean active(boolean bl, boolean bl1, boolean bl2) {
        return bl && bl1 && !bl2;
    }

    static boolean denyNpcJoin(boolean bl, boolean bl1, boolean bl2) {
        return bl && !bl1 && !bl2;
    }
}
