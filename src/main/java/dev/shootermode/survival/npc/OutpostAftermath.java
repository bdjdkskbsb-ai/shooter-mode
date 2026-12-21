package dev.shootermode.survival.npc;

import net.minecraft.nbt.CompoundTag;

final class OutpostAftermath {
    private static final long PAUSE = 1200L;
    private static final long NEWS = 12000L;
    private static final int IMPACT_RADIUS = 32;
    private long serial;
    private long until;
    private long newsUntil;

    static boolean affected(double d) {
        return Double.isFinite(d) && d >= 0.0 && d <= 1024.0;
    }

    boolean ended(long l, long m) {
        if (l > 0L && l > this.serial && m >= 0L && m <= 9223372036854763807L) {
            this.serial = l;
            this.until = m + 1200L;
            this.newsUntil = m + 12000L;
            return true;
        } else {
            return false;
        }
    }

    boolean paused(long l) {
        return this.serial > 0L && l >= 0L && l < this.until;
    }

    boolean hasRecentNews(long l) {
        return this.serial > 0L && l >= 0L && l < this.newsUntil;
    }

    CompoundTag save(CompoundTag compoundTag) {
        if (this.serial > 0L) {
            compoundTag.m_128356_("serial", this.serial);
            compoundTag.m_128356_("until", this.until);
            compoundTag.m_128356_("newsUntil", this.newsUntil);
        }

        return compoundTag;
    }

    static OutpostAftermath load(CompoundTag compoundTag) {
        OutpostAftermath outpostAftermath = new OutpostAftermath();
        if (compoundTag.m_128425_("serial", 4) && compoundTag.m_128425_("until", 4) && compoundTag.m_128425_("newsUntil", 4)) {
            long l = compoundTag.m_128454_("serial");
            long m = compoundTag.m_128454_("until");
            long n = compoundTag.m_128454_("newsUntil");
            if (l > 0L && m > 0L && n >= m && n - m <= 12000L) {
                outpostAftermath.serial = l;
                outpostAftermath.until = m;
                outpostAftermath.newsUntil = n;
            }
        }

        return outpostAftermath;
    }
}
