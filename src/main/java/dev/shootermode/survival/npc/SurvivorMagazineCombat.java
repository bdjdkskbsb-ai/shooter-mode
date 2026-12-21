package dev.shootermode.survival.npc;

import java.util.function.IntUnaryOperator;

final class SurvivorMagazineCombat {
    private static final long CONTACT_GRACE_TICKS = 6L;

    private SurvivorMagazineCombat() {
    }

    static int legacyBackupBudget(int i, int j, int k) {
        return i > 0 && j > 0 && k > 0 ? Math.max(0, Math.min(Math.min(i / 3, k), i - j)) : 0;
    }

    static SurvivorMagazineCombat.Result fire(
        SurvivorVolley survivorVolley,
        SurvivorMagazines.State state,
        SurvivorMagazines.Action action,
        long l,
        SurvivorBurstClock.Plan plan,
        long m,
        long n,
        SurvivorVolley.Emitter emitter
    ) {
        return fire(survivorVolley, state, action, l, plan, m, n, i -> 0, emitter);
    }

    static SurvivorMagazineCombat.Result fire(
        SurvivorVolley survivorVolley,
        SurvivorMagazines.State state,
        SurvivorMagazines.Action action,
        long l,
        SurvivorBurstClock.Plan plan,
        long m,
        long n,
        IntUnaryOperator intUnaryOperator,
        SurvivorVolley.Emitter emitter
    ) {
        if (action == SurvivorMagazines.Action.READY && state.current().loaded() > 0 && state.current().reloadAt() < 0L) {
            boolean bl = survivorVolley.tick(l, plan, state.current().loaded(), m, n, null, intUnaryOperator, emitter);
            return new SurvivorMagazineCombat.Result(bl ? SurvivorMagazines.consumeShot(state, state.selected(), l) : state, bl);
        } else {
            return new SurvivorMagazineCombat.Result(state, false);
        }
    }

    static final class ContactMemory {
        private long observed = -1L;

        boolean close(long l, boolean bl) {
            if (bl) {
                this.observed = l;
            }

            return this.observed >= 0L && l >= this.observed && l - this.observed <= 6L;
        }
    }

    record Result(SurvivorMagazines.State state, boolean emitted) {
    }
}
