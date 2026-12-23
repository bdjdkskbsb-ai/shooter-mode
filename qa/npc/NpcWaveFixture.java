package dev.shootermode.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Feed an already-announced event to the real level for a fixed period. No extra mobs. */
public final class NpcWaveFixture {
    public static void announce(ServerLevel level, BlockPos center, int ticks) {
        SurvivalWorldData data = SurvivalWorldData.get(level);
        data.wavesEnabled = true;
        data.waveNumber++;
        data.manualWave = true;
        data.waveCenter = center;
        data.waveEndsAt = level.m_46467_() + ticks;
        data.nextReinforcement = data.waveEndsAt + 1;
        data.m_77762_();
    }
}
