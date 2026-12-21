package dev.shootermode.survival.npc;

import java.util.function.IntUnaryOperator;

final class SurvivorBurstClock {
    private static final long MAX_GAP = 1200L;
    private SurvivorBurstClock.Plan plan;
    private int remaining;
    private int size;
    private long emittedAt = -1L;
    private double due;

    static int upgradeLegacyCharges(int i) {
        return Math.max(0, Math.min(8, i)) * 4;
    }

    boolean active() {
        return this.remaining > 0;
    }

    boolean uses(SurvivorBurstClock.Plan plan) {
        return plan != null && plan.equals(this.plan);
    }

    int remaining() {
        return this.remaining;
    }

    int shotIndex() {
        return this.size - this.remaining;
    }

    long nextEligibleTick() {
        return (long)Math.ceil(this.due - 1.0E-8);
    }

    boolean start(SurvivorBurstClock.Plan plan, int i, long l, long m, long n) {
        return this.start(plan, i, l, m, n, j -> 0);
    }

    boolean start(SurvivorBurstClock.Plan plan, int i, long l, long m, long n, IntUnaryOperator intUnaryOperator) {
        if (!this.active() && plan != null && i >= 1 && i <= 64 && l >= 0L && this.emittedAt != l && m != l) {
            boolean bl = this.emittedAt >= 0L && this.emittedAt == m && plan.equals(this.plan);
            if (!bl) {
                double d = m >= 0L && m < l ? m + plan.interval() : l;
                long o = n >= l && n - l <= 1200L ? n : l;
                this.due = Math.max(d, (double)o);
            }

            if (l < this.nextEligibleTick()) {
                return false;
            } else {
                int j = plan.group(i, intUnaryOperator);
                if (j >= 1 && j <= i && j <= 64) {
                    if (l - this.due >= 1.0) {
                        this.due = l;
                    }

                    this.remaining = this.size = j;
                    this.plan = plan;
                    return true;
                } else {
                    return false;
                }
            }
        } else {
            return false;
        }
    }

    boolean ready(long l) {
        return this.active() && l != this.emittedAt && l >= this.nextEligibleTick();
    }

    void fired(long l) {
        if (this.ready(l)) {
            this.remaining--;
            this.emittedAt = l;
            double d = l - this.due >= 1.0 ? l : this.due;
            this.due = d + this.plan.interval();
            if (!this.active()) {
                if (this.plan.mode() == SurvivorBurstClock.Mode.BURST) {
                    this.due = Math.max(this.due, (double)l + this.plan.groupCooldown());
                } else if (this.plan.spray() != SurvivorBurstClock.Spray.NONE) {
                    this.due = Math.max(this.due, (double)l + this.plan.sprayPause());
                }
            }
        }
    }

    void cancel() {
        this.remaining = 0;
    }

    void reset() {
        this.cancel();
        this.plan = null;
        this.emittedAt = -1L;
        this.due = 0.0;
    }

    static enum Mode {
        SEMI,
        BURST,
        AUTO;
    }

    record Plan(
        SurvivorBurstClock.Mode mode, int rpm, int burstCount, int groupCooldown, int boltTicks, int startTicks, SurvivorBurstClock.Spray spray, int sprayPause
    ) {
        Plan(SurvivorBurstClock.Mode mode, int i, int j, int k, int l, int m) {
            this(mode, i, j, k, l, m, SurvivorBurstClock.Spray.NONE, 0);
        }

        Plan(SurvivorBurstClock.Mode mode, int i, int j, int k, int l) {
            this(mode, i, j, k, l, 0);
        }

        Plan(SurvivorBurstClock.Mode mode, int rpm, int burstCount, int groupCooldown, int boltTicks, int startTicks, SurvivorBurstClock.Spray spray, int sprayPause) {
            if (mode != null
                && rpm >= 1
                && rpm <= 20000
                && burstCount >= 1
                && burstCount <= 64
                && groupCooldown >= 0
                && groupCooldown <= 1200L
                && boltTicks >= 0
                && boltTicks <= 1200L
                && startTicks >= 0
                && startTicks <= 1200L
                && spray != null
                && sprayPause >= 0
                && sprayPause <= 1200L
                && (mode == SurvivorBurstClock.Mode.AUTO || spray == SurvivorBurstClock.Spray.NONE)) {
                this.mode = mode;
                this.rpm = rpm;
                this.burstCount = burstCount;
                this.groupCooldown = groupCooldown;
                this.boltTicks = boltTicks;
                this.startTicks = startTicks;
                this.spray = spray;
                this.sprayPause = sprayPause;
            } else {
                throw new IllegalArgumentException("Invalid virtual game cadence");
            }
        }

        double interval() {
            return Math.max(Math.max(1.0, 1200.0 / this.rpm), (double)this.boltTicks);
        }

        int group(int i) {
            return this.group(i, j -> 0);
        }

        int group(int i, IntUnaryOperator intUnaryOperator) {
            return switch (this.mode) {
                case SEMI -> Math.min(1, i);
                case BURST -> Math.min(this.burstCount, i);
                case AUTO -> this.spray == SurvivorBurstClock.Spray.NONE
                    ? i
                    : Math.min(i, this.spray.min + intUnaryOperator.applyAsInt(this.spray.max - this.spray.min + 1));
            };
        }

        int legacyPrimaryFloor() {
            return this.mode == SurvivorBurstClock.Mode.BURST ? this.burstCount : 1;
        }
    }

    static enum Spray {
        NONE(0, 0),
        RIFLE(5, 10),
        SMG(10, 15);

        final int min;
        final int max;

        private Spray(int j, int k) {
            this.min = j;
            this.max = k;
        }
    }
}
