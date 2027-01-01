package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

final class FieldHudClock {
    private static final FieldHudClock.WorldClock SURVIVAL = new FieldHudClock.WorldClock();
    private static final FieldHudClock.WorldClock MATCH = new FieldHudClock.WorldClock();

    private FieldHudClock() {
    }

    static void survivalSync(Minecraft minecraft) {
        // Server time packets can rewind ClientLevel by several ticks in a live session.
        // Local player ticks pause with play and are independent of world time corrections.
        var player = minecraft.f_91074_;
        SURVIVAL.set(player, minecraft.m_91403_(), player == null ? 0L : player.f_19797_);
    }

    static void matchSync(Minecraft minecraft) {
        sync(MATCH, minecraft);
    }

    static void clearSurvival() {
        SURVIVAL.reset();
    }

    static void clearMatch() {
        MATCH.reset();
    }

    static long survivalAgeNanos(Minecraft minecraft) {
        var player = minecraft.f_91074_;
        return SURVIVAL.age(player, minecraft.m_91403_(), player == null ? 0L : player.f_19797_, 50000000L);
    }

    static long matchAgeMillis(Minecraft minecraft) {
        return age(MATCH, minecraft, 50L);
    }

    private static void sync(FieldHudClock.WorldClock worldClock, Minecraft minecraft) {
        ClientLevel clientLevel = minecraft.f_91073_;
        worldClock.set(clientLevel, minecraft.m_91403_(), clientLevel == null ? 0L : clientLevel.m_46467_());
    }

    private static long age(FieldHudClock.WorldClock worldClock, Minecraft minecraft, long l) {
        ClientLevel clientLevel = minecraft.f_91073_;
        return worldClock.age(clientLevel, minecraft.m_91403_(), clientLevel == null ? 0L : clientLevel.m_46467_(), l);
    }

    static final class WorldClock {
        private Object level;
        private Object connection;
        private long tick;

        void set(Object object, Object object1, long l) {
            this.level = object;
            this.connection = object1;
            this.tick = l;
        }

        void reset() {
            this.set(null, null, 0L);
        }

        long age(Object object, Object object1, long l, long m) {
            if (this.level == null || this.level != object || this.connection == null || this.connection != object1) {
                return Long.MAX_VALUE;
            } else if (l < this.tick) {
                return Long.MAX_VALUE;
            } else {
                long n = l - this.tick;
                return n >= 0L && n <= 160L ? n * m : Long.MAX_VALUE;
            }
        }
    }
}
