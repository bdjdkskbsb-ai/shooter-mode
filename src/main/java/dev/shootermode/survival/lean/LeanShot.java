package dev.shootermode.survival.lean;

import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class LeanShot {
    private LeanShot() {
    }

    public static ShootParameters adapt(ShootParameters shootParameters) {
        if (shootParameters.shooter() instanceof ServerPlayer serverPlayer
            && shootParameters.ammoSupplier() == serverPlayer
            && shootParameters.level() == serverPlayer.m_284548_()) {
            Vec3 vec3 = LeanServer.shot(serverPlayer, shootParameters.shootPosition());
            return vec3 == shootParameters.shootPosition()
                ? shootParameters
                : new ShootParameters(
                    shootParameters.ammoSupplier(),
                    serverPlayer,
                    shootParameters.level(),
                    vec3,
                    shootParameters.shootDirection(),
                    shootParameters.data(),
                    shootParameters.spread(),
                    shootParameters.zoom(),
                    shootParameters.targetEntityUUID(),
                    shootParameters.targetPos()
                );
        } else {
            return shootParameters;
        }
    }
}
