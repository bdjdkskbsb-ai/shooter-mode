package dev.shootermode.survival.npc;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;

final class SurvivorMagazines {
    static final int MAX_CAPACITY = 64;
    static final int MAX_TOTAL_PER_SLOT = 256;
    static final int DEFAULT_RELOAD_TICKS = 36;
    static final int MAX_RELOAD_TICKS = 200;
    static final long NO_RELOAD = -1L;
    private static final int VERSION = 1;

    static SurvivorMagazines.Step step(SurvivorMagazines.State state, long l, boolean bl, boolean bl1, boolean bl2, int i) {
        Objects.requireNonNull(state, "state");
        if (l >= 0L && l != Long.MAX_VALUE) {
            if (state.readyAt() > l && state.readyAt() - l > 200L) {
                state = new SurvivorMagazines.State(state.primary(), state.backup(), state.selected(), 0L);
            }

            if (l < state.readyAt()) {
                return new SurvivorMagazines.Step(state, SurvivorMagazines.Action.HOLD);
            } else if (bl2) {
                return new SurvivorMagazines.Step(state, bl1 && state.canFire(l) ? SurvivorMagazines.Action.READY : SurvivorMagazines.Action.HOLD);
            } else if (state.depleted()) {
                return new SurvivorMagazines.Step(state, SurvivorMagazines.Action.DEPLETED);
            } else {
                boolean bl3 = bl && bl1;
                SurvivorMagazines.Feed feed = state.primary();
                SurvivorMagazines.Feed feed1 = state.backup();
                if (state.selected() == SurvivorMagazines.Slot.PRIMARY) {
                    if (!feed.usable() && feed1.usable() || bl3 && !feed.hasRounds() && feed1.hasRounds()) {
                        return new SurvivorMagazines.Step(state.switchTo(SurvivorMagazines.Slot.BACKUP, addTicks(l, 1)), SurvivorMagazines.Action.SWITCH_BACKUP);
                    }
                } else if (feed.usable() && (!bl3 || !feed1.usable() || !feed1.hasRounds() && feed.hasRounds())) {
                    return new SurvivorMagazines.Step(state.switchTo(SurvivorMagazines.Slot.PRIMARY, addTicks(l, 1)), SurvivorMagazines.Action.SWITCH_PRIMARY);
                }

                SurvivorMagazines.Feed feed2 = state.current();
                int j = Math.max(1, Math.min(i, 200));
                if (feed2.reloading()) {
                    if (l >= feed2.reloadAt()) {
                        return new SurvivorMagazines.Step(state.replaceCurrent(feed2.finish(), addTicks(l, 1)), SurvivorMagazines.Action.RELOAD_FINISHED);
                    } else {
                        return feed2.reloadAt() - l > 200L
                            ? new SurvivorMagazines.Step(
                                state.replaceCurrent(feed2.begin(addTicks(l, j)), addTicks(l, 1)), SurvivorMagazines.Action.START_RELOAD
                            )
                            : new SurvivorMagazines.Step(state, SurvivorMagazines.Action.RELOAD_WAIT);
                    }
                } else if (feed2.hasRounds()) {
                    return new SurvivorMagazines.Step(state, bl1 ? SurvivorMagazines.Action.READY : SurvivorMagazines.Action.HOLD);
                } else {
                    return feed2.usable()
                        ? new SurvivorMagazines.Step(state.replaceCurrent(feed2.begin(addTicks(l, j)), addTicks(l, 1)), SurvivorMagazines.Action.START_RELOAD)
                        : new SurvivorMagazines.Step(state, SurvivorMagazines.Action.HOLD);
                }
            }
        } else {
            return new SurvivorMagazines.Step(state, SurvivorMagazines.Action.HOLD);
        }
    }

    static SurvivorMagazines.State consumeShot(SurvivorMagazines.State state, SurvivorMagazines.Slot slot, long l) {
        return state != null && slot == state.selected() && state.canFire(l) ? state.replaceCurrent(state.current().consume(), state.readyAt()) : state;
    }

    static SurvivorMagazines.State consumeShot(SurvivorMagazines.State state, SurvivorMagazines.Slot slot) {
        return state == null ? null : consumeShot(state, slot, state.readyAt());
    }

    private static long addTicks(long l, int i) {
        return l > Long.MAX_VALUE - i ? Long.MAX_VALUE : l + i;
    }

    static CompoundTag save(SurvivorMagazines.State state) {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.m_128405_("version", 1);
        compoundTag.m_128365_("primary", writeFeed(state.primary()));
        compoundTag.m_128365_("backup", writeFeed(state.backup()));
        compoundTag.m_128405_("selected", state.selected().ordinal());
        compoundTag.m_128356_("readyAt", state.readyAt());
        return compoundTag;
    }

    static Optional<SurvivorMagazines.State> load(CompoundTag compoundTag) {
        if (compoundTag != null
            && compoundTag.m_128425_("version", 3)
            && compoundTag.m_128451_("version") == 1
            && compoundTag.m_128425_("primary", 10)
            && compoundTag.m_128425_("backup", 10)
            && compoundTag.m_128425_("selected", 3)
            && compoundTag.m_128425_("readyAt", 4)) {
            int i = compoundTag.m_128451_("selected");
            if (i >= 0 && i < SurvivorMagazines.Slot.values().length) {
                try {
                    return Optional.of(
                        new SurvivorMagazines.State(
                            readFeed(compoundTag.m_128469_("primary")),
                            readFeed(compoundTag.m_128469_("backup")),
                            SurvivorMagazines.Slot.values()[i],
                            compoundTag.m_128454_("readyAt")
                        )
                    );
                } catch (IllegalArgumentException illegalArgumentException) {
                    return Optional.empty();
                }
            } else {
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
    }

    private static CompoundTag writeFeed(SurvivorMagazines.Feed feed) {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.m_128405_("capacity", feed.capacity());
        compoundTag.m_128405_("loaded", feed.loaded());
        compoundTag.m_128405_("reserve", feed.reserve());
        compoundTag.m_128356_("reloadAt", feed.reloadAt());
        return compoundTag;
    }

    private static SurvivorMagazines.Feed readFeed(CompoundTag compoundTag) {
        if (compoundTag.m_128425_("capacity", 3)
            && compoundTag.m_128425_("loaded", 3)
            && compoundTag.m_128425_("reserve", 3)
            && compoundTag.m_128425_("reloadAt", 4)) {
            return new SurvivorMagazines.Feed(
                compoundTag.m_128451_("capacity"), compoundTag.m_128451_("loaded"), compoundTag.m_128451_("reserve"), compoundTag.m_128454_("reloadAt")
            );
        } else {
            throw new IllegalArgumentException("Incomplete virtual magazine");
        }
    }

    static enum Action {
        HOLD,
        READY,
        SWITCH_PRIMARY,
        SWITCH_BACKUP,
        START_RELOAD,
        RELOAD_WAIT,
        RELOAD_FINISHED,
        DEPLETED;
    }

    record Feed(int capacity, int loaded, int reserve, long reloadAt) {
        Feed(int capacity, int loaded, int reserve, long reloadAt) {
            if (capacity >= 0
                && capacity <= 64
                && loaded >= 0
                && loaded <= capacity
                && reserve >= 0
                && reserve <= 256 - loaded
                && reloadAt >= -1L
                && (capacity != 0 || reserve == 0 && reloadAt == -1L)
                && (reloadAt < 0L || loaded == 0 && reserve != 0)) {
                this.capacity = capacity;
                this.loaded = loaded;
                this.reserve = reserve;
                this.reloadAt = reloadAt;
            } else {
                throw new IllegalArgumentException("Invalid virtual magazine");
            }
        }

        static SurvivorMagazines.Feed empty() {
            return new SurvivorMagazines.Feed(0, 0, 0, -1L);
        }

        static SurvivorMagazines.Feed fromTotal(int i, int j) {
            if (i <= 0) {
                return empty();
            } else {
                int k = Math.min(i, 64);
                int l = Math.max(0, Math.min(j, 256));
                int m = Math.min(k, l);
                return new SurvivorMagazines.Feed(k, m, l - m, -1L);
            }
        }

        boolean reloading() {
            return this.reloadAt >= 0L;
        }

        boolean hasRounds() {
            return this.loaded > 0 && !this.reloading();
        }

        boolean usable() {
            return this.capacity > 0 && (this.loaded > 0 || this.reserve > 0);
        }

        int total() {
            return this.loaded + this.reserve;
        }

        private SurvivorMagazines.Feed cancelReload() {
            return this.reloading() ? new SurvivorMagazines.Feed(this.capacity, this.loaded, this.reserve, -1L) : this;
        }

        private SurvivorMagazines.Feed begin(long l) {
            return new SurvivorMagazines.Feed(this.capacity, this.loaded, this.reserve, l);
        }

        private SurvivorMagazines.Feed finish() {
            int i = Math.min(this.capacity - this.loaded, this.reserve);
            return new SurvivorMagazines.Feed(this.capacity, this.loaded + i, this.reserve - i, -1L);
        }

        private SurvivorMagazines.Feed consume() {
            return new SurvivorMagazines.Feed(this.capacity, this.loaded - 1, this.reserve, -1L);
        }
    }

    static enum Slot {
        PRIMARY,
        BACKUP;
    }

    record State(SurvivorMagazines.Feed primary, SurvivorMagazines.Feed backup, SurvivorMagazines.Slot selected, long readyAt) {
        State(SurvivorMagazines.Feed feed, SurvivorMagazines.Feed feed1, SurvivorMagazines.Slot slot) {
            this(feed, feed1, slot, 0L);
        }

        State(SurvivorMagazines.Feed primary, SurvivorMagazines.Feed backup, SurvivorMagazines.Slot selected, long readyAt) {
            Objects.requireNonNull(primary, "primary");
            Objects.requireNonNull(backup, "backup");
            Objects.requireNonNull(selected, "selected");
            if (readyAt >= 0L && (selected == SurvivorMagazines.Slot.PRIMARY ? !backup.reloading() : !primary.reloading())) {
                this.primary = primary;
                this.backup = backup;
                this.selected = selected;
                this.readyAt = readyAt;
            } else {
                throw new IllegalArgumentException("Invalid virtual magazine transition");
            }
        }

        SurvivorMagazines.Feed current() {
            return this.feed(this.selected);
        }

        SurvivorMagazines.Feed feed(SurvivorMagazines.Slot slot) {
            return slot == SurvivorMagazines.Slot.PRIMARY ? this.primary : this.backup;
        }

        boolean depleted() {
            return !this.primary.usable() && !this.backup.usable();
        }

        boolean canFire(long l) {
            return l >= 0L && l >= this.readyAt && this.current().hasRounds();
        }

        private SurvivorMagazines.State replaceCurrent(SurvivorMagazines.Feed feed, long l) {
            return this.selected == SurvivorMagazines.Slot.PRIMARY
                ? new SurvivorMagazines.State(feed, this.backup, this.selected, l)
                : new SurvivorMagazines.State(this.primary, feed, this.selected, l);
        }

        private SurvivorMagazines.State switchTo(SurvivorMagazines.Slot slot, long l) {
            return new SurvivorMagazines.State(this.primary.cancelReload(), this.backup.cancelReload(), slot, l);
        }
    }

    record Step(SurvivorMagazines.State state, SurvivorMagazines.Action action) {
    }
}
