package dev.shootermode.leanmixin;

import net.minecraft.world.entity.Interaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's width/height data are synced and saved. Call only on a positively
 * identified recovery-body instance, never on all interactions. */
@Mixin(value=Interaction.class,remap=false)
public interface RecoveryBodyDimensions {
    @Invoker(value="m_272058_",remap=false)
    void shootermode$width(float width);
    @Invoker(value="m_271774_",remap=false)
    void shootermode$height(float height);
}
