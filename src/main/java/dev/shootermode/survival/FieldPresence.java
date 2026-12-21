package dev.shootermode.survival;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

final class FieldPresence {
    private static final WeakHashMap<ServerLevel, Boolean> last = new WeakHashMap<>();

    private FieldPresence() {
    }

    static boolean due(ServerLevel serverLevel, long l, boolean bl) {
        Boolean boolean1 = last.put(serverLevel, bl);
        return boolean1 == null || boolean1 != bl || l % 20L == 0L;
    }
}
