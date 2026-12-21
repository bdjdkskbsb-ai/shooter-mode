package dev.shootermode.survival;

import net.minecraft.core.BlockPos;

final class WaveDistrict {
    static final int WARNING_TICKS = 200;
    static final int SPAWN_RADIUS = 32;
    static final int WITNESS_RADIUS = 40;

    private WaveDistrict() {
    }

    static boolean spawnInside(BlockPos blockPos, BlockPos blockPos1) {
        return blockPos != null && blockPos1 != null && blockPos.m_123331_(blockPos1) <= 1024.0;
    }

    static boolean canWitness(BlockPos blockPos, double d, double e, double f) {
        return blockPos != null && blockPos.m_203198_(d, e, f) <= 1600.0;
    }

    static boolean warningDue(long l, long m) {
        return m > 0L && l >= m;
    }
}
