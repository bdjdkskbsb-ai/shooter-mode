package dev.shootermode.survival.npc;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

public final class OutpostProgress {
    private OutpostProgress.Phase phase = OutpostProgress.Phase.UNASSIGNED;
    private UUID leader;
    private UUID contributor;
    private long deadline;

    public OutpostProgress.Phase phase() {
        return this.phase;
    }

    public UUID leader() {
        return this.leader;
    }

    public UUID contributor() {
        return this.contributor;
    }

    public long deadline() {
        return this.deadline;
    }

    public boolean offer(UUID uUID, long l, long m) {
        if (this.phase == OutpostProgress.Phase.UNASSIGNED && uUID != null && l >= 0L && m > 0L && l <= Long.MAX_VALUE - m) {
            this.leader = uUID;
            this.deadline = l + m;
            this.phase = OutpostProgress.Phase.OFFERED;
            return true;
        } else {
            return false;
        }
    }

    public boolean advance(long l) {
        if (this.phase == OutpostProgress.Phase.OFFERED && l >= this.deadline) {
            this.phase = OutpostProgress.Phase.SELF_RESOLVED;
            return true;
        } else {
            return false;
        }
    }

    public boolean restore(UUID uUID, long l) {
        if (uUID != null && this.phase == OutpostProgress.Phase.OFFERED && l >= 0L && l < this.deadline) {
            this.contributor = uUID;
            this.phase = OutpostProgress.Phase.RESTORED;
            return true;
        } else {
            return false;
        }
    }

    public boolean helpedBy(UUID uUID) {
        return this.phase == OutpostProgress.Phase.RESTORED && this.contributor != null && this.contributor.equals(uUID);
    }

    public CompoundTag save(CompoundTag compoundTag) {
        compoundTag.m_128359_("phase", this.phase.name());
        if (this.leader != null) {
            compoundTag.m_128362_("leader", this.leader);
        } else {
            compoundTag.m_128473_("leader");
        }

        if (this.contributor != null) {
            compoundTag.m_128362_("contributor", this.contributor);
        } else {
            compoundTag.m_128473_("contributor");
        }

        if (this.deadline > 0L) {
            compoundTag.m_128356_("deadline", this.deadline);
        } else {
            compoundTag.m_128473_("deadline");
        }

        return compoundTag;
    }

    public static OutpostProgress load(CompoundTag compoundTag) {
        OutpostProgress outpostProgress = new OutpostProgress();
        if (!compoundTag.m_128425_("phase", 8)) {
            return outpostProgress;
        } else {
            OutpostProgress.Phase phasex;
            try {
                phasex = OutpostProgress.Phase.valueOf(compoundTag.m_128461_("phase"));
            } catch (IllegalArgumentException illegalArgumentException) {
                return outpostProgress;
            }

            if (phasex != OutpostProgress.Phase.UNASSIGNED && compoundTag.m_128403_("leader")) {
                outpostProgress.leader = compoundTag.m_128342_("leader");
                outpostProgress.deadline = Math.max(0L, compoundTag.m_128454_("deadline"));
                outpostProgress.phase = phasex == OutpostProgress.Phase.OFFERED && outpostProgress.deadline == 0L
                    ? OutpostProgress.Phase.SELF_RESOLVED
                    : phasex;
                if (outpostProgress.phase == OutpostProgress.Phase.RESTORED) {
                    if (compoundTag.m_128403_("contributor")) {
                        outpostProgress.contributor = compoundTag.m_128342_("contributor");
                    } else {
                        outpostProgress.phase = OutpostProgress.Phase.SELF_RESOLVED;
                    }
                }

                return outpostProgress;
            } else {
                return outpostProgress;
            }
        }
    }

    public static enum Phase {
        UNASSIGNED,
        OFFERED,
        RESTORED,
        SELF_RESOLVED;
    }
}
