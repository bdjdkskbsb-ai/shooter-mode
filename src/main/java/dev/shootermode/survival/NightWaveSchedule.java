package dev.shootermode.survival;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

public final class NightWaveSchedule {
    public static final int TICKS_PER_DAY = 24000;
    public static final int DEFAULT_DUSK_START = 11800;
    public static final int DEFAULT_DUSK_END = 13500;
    public static final int DEFAULT_CHANCE_PERCENT = 25;
    private static final int SKIP = -1;
    private static final int DISPATCHED = -2;
    private final int duskStart;
    private final int duskEnd;
    private final int chancePercent;
    private long lastDay = Long.MIN_VALUE;
    private int scheduledTick = -1;

    public NightWaveSchedule(int i, int j, int k) {
        if (i >= 0 && j < 24000 && i <= j && k >= 0 && k <= 100) {
            this.duskStart = i;
            this.duskEnd = j;
            this.chancePercent = k;
        } else {
            throw new IllegalArgumentException("Invalid wave window or chance");
        }
    }

    public NightWaveSchedule.Snapshot snapshot() {
        return new NightWaveSchedule.Snapshot(this.lastDay, this.scheduledTick);
    }

    public void restore(NightWaveSchedule.Snapshot snapshot) {
        Objects.requireNonNull(snapshot);
        if (snapshot.scheduledTick() >= -2 && snapshot.scheduledTick() < 24000) {
            this.lastDay = snapshot.lastDay();
            this.scheduledTick = snapshot.scheduledTick() > this.duskEnd ? -1 : snapshot.scheduledTick();
        } else {
            throw new IllegalArgumentException("Invalid stored wave tick");
        }
    }

    public NightWaveSchedule.Decision tick(long l, boolean bl, IntUnaryOperator intUnaryOperator) {
        if (bl && l >= 0L) {
            long m = l / 24000L;
            int i = (int)(l % 24000L);
            if (m >= this.lastDay && i >= this.duskStart && i <= this.duskEnd) {
                if (m > this.lastDay) {
                    int j = this.chancePercent > 0 && intUnaryOperator.applyAsInt(100) < this.chancePercent
                        ? i + intUnaryOperator.applyAsInt(this.duskEnd - i + 1)
                        : -1;
                    this.lastDay = m;
                    this.scheduledTick = j;
                }

                return this.scheduledTick >= 0 && i >= this.scheduledTick ? NightWaveSchedule.Decision.WAVE_DUE : NightWaveSchedule.Decision.WAIT;
            } else {
                return NightWaveSchedule.Decision.WAIT;
            }
        } else {
            return NightWaveSchedule.Decision.WAIT;
        }
    }

    public void finishAttempt() {
        if (this.scheduledTick >= 0) {
            this.scheduledTick = -2;
        }
    }

    public static enum Decision {
        WAIT,
        WAVE_DUE;
    }

    public record Snapshot(long lastDay, int scheduledTick) {
    }
}
