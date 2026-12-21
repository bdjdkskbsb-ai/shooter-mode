package dev.shootermode.survival.npc;

import java.util.function.IntUnaryOperator;

final class SurvivorVolley {
    private static final long POSE_LINGER_TICKS = 8L;
    private final SurvivorBurstClock clock = new SurvivorBurstClock();
    private long started;
    private long completed;
    private long aborted;
    private long rounds;
    private long damageAccepted;
    private long blocked;
    private long masked;
    private long retryAt;
    private SurvivorBurstClock.Plan preparing;
    private long readyAfterPreparation;
    private long lastPreparationTick = -1L;
    private int lastVolleyEmitted;
    private int lastIntendedProfile;
    private long lastEmittedTick = -1L;
    private String detail = "ожидание цели";

    boolean active() {
        return this.clock.active();
    }

    boolean shouldPose(long l) {
        return this.active() || this.lastEmittedTick >= 0L && l >= this.lastEmittedTick && l - this.lastEmittedTick < 8L;
    }

    boolean tick(long l, SurvivorBurstClock.Plan plan, int i, long m, long n, String string, SurvivorVolley.Emitter emitter) {
        return this.tick(l, plan, i, m, n, string, j -> 0, emitter);
    }

    boolean tick(long l, SurvivorBurstClock.Plan plan, int i, long m, long n, String string, IntUnaryOperator intUnaryOperator, SurvivorVolley.Emitter emitter) {
        if (string != null) {
            this.interrupt(string);
            return false;
        } else if (i <= 0) {
            this.interrupt("нет зарядов");
            return false;
        } else if (this.active() && !this.clock.uses(plan)) {
            this.interrupt("режим, темп или предмет изменились");
            return false;
        } else {
            if (!this.active()) {
                if (l < this.retryAt) {
                    return false;
                }

                if (plan == null) {
                    this.detail = "режим или темп не поддерживается";
                    return false;
                }

                if (plan.startTicks() > 0) {
                    if (!plan.equals(this.preparing) || this.lastPreparationTick < 0L || l - this.lastPreparationTick > 1L) {
                        this.preparing = plan;
                        this.readyAfterPreparation = l > Long.MAX_VALUE - plan.startTicks() ? Long.MAX_VALUE : l + plan.startTicks();
                    }

                    this.lastPreparationTick = l;
                    if (l < this.readyAfterPreparation) {
                        this.detail = "подготовка к игровому выстрелу";
                        return false;
                    }
                }

                if (!this.clock.start(plan, i, l, m, n, intUnaryOperator)) {
                    return false;
                }
            }

            if (!this.clock.ready(l)) {
                return false;
            } else {
                int j = this.clock.shotIndex();
                SurvivorVolley.Round round = emitter.emit(j);
                this.detail = round.text;
                if (!round.emitted()) {
                    this.blocked++;
                    if (j > 0) {
                        this.aborted++;
                    }

                    this.clock.cancel();
                    this.retryAt = l + 4L;
                    return false;
                } else {
                    if (j == 0) {
                        this.started++;
                        this.lastVolleyEmitted = 0;
                        this.lastIntendedProfile = this.clock.remaining();
                    }

                    this.lastVolleyEmitted++;
                    this.lastEmittedTick = l;
                    this.rounds++;
                    if (round == SurvivorVolley.Round.DAMAGED) {
                        this.damageAccepted++;
                    }

                    if (round == SurvivorVolley.Round.MASKED) {
                        this.masked++;
                    }

                    this.clock.fired(l);
                    if (!this.clock.active()) {
                        this.completed++;
                        this.preparing = null;
                    }

                    return true;
                }
            }
        }
    }

    long nextEligibleTick() {
        return this.clock.nextEligibleTick();
    }

    void resetCadence() {
        this.clock.reset();
        this.preparing = null;
    }

    void interrupt(String string) {
        if (this.active() && this.clock.shotIndex() > 0) {
            this.aborted++;
        }

        this.clock.cancel();
        this.preparing = null;
        if (string != null) {
            this.detail = string;
        }
    }

    String status() {
        return "начато "
            + this.started
            + ", завершено "
            + this.completed
            + ", прервано "
            + this.aborted
            + "; выстрелов "
            + this.rounds
            + ", урон принят "
            + this.damageAccepted
            + ", без принятого урона "
            + (this.rounds - this.damageAccepted - this.masked)
            + ", мимо из-за помехи "
            + this.masked
            + ", без выстрела "
            + this.blocked
            + "; в последней очереди "
            + this.lastVolleyEmitted
            + " из "
            + this.lastIntendedProfile
            + "; "
            + this.detail;
    }

    @FunctionalInterface
    interface Emitter {
        SurvivorVolley.Round emit(int i);
    }

    static enum Round {
        DAMAGED("урон принят"),
        PROTECTED("выстрел без урона"),
        MASKED("выстрел без попадания"),
        ENTITY_BLOCKED("другое существо перекрыло цель"),
        WALL("нет открытого участка цели"),
        OUT_OF_RANGE("цель вне дистанции"),
        INVALID("цель недействительна");

        final String text;

        private Round(String string1) {
            this.text = string1;
        }

        boolean emitted() {
            return this == DAMAGED || this == PROTECTED || this == MASKED;
        }
    }
}
