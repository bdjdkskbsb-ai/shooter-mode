package dev.shootermode.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class SurvivalWorldData extends SavedData {
    private static final String FILE = "shootermode_survival_alpha";
    final NightWaveSchedule schedule = new NightWaveSchedule(11800, 13500, 25);
    boolean enabled;
    boolean demoSeeded;
    boolean terrainCacheSeeded;
    boolean terrainVehicleSeeded;
    boolean breachEnabled;
    boolean wavesEnabled = true;
    long session = 1L;
    long waveNumber;
    long waveEndsAt;
    long waveWarningUntil;
    BlockPos waveCenter;
    long nextReinforcement;
    boolean manualWave;
    boolean bootstrapRelay;
    long waveRetryDay = Long.MIN_VALUE;
    long waveRetryNotBefore;
    int waveRetries;
    String waveResult = "ожидание сумерек";
    long shopSession;

    static SurvivalWorldData get(ServerLevel serverLevel) {
        return serverLevel.m_8895_().m_164861_(SurvivalWorldData::load, SurvivalWorldData::new, "shootermode_survival_alpha");
    }

    private static SurvivalWorldData load(CompoundTag compoundTag) {
        SurvivalWorldData survivalWorldData = new SurvivalWorldData();
        survivalWorldData.enabled = compoundTag.m_128471_("enabled");
        survivalWorldData.demoSeeded = compoundTag.m_128471_("demo_seeded");
        survivalWorldData.terrainCacheSeeded = compoundTag.m_128471_("terrain_cache_seeded");
        survivalWorldData.terrainVehicleSeeded = compoundTag.m_128471_("terrain_vehicle_seeded");
        survivalWorldData.breachEnabled = compoundTag.m_128471_("breach_enabled");
        survivalWorldData.wavesEnabled = !compoundTag.m_128441_("waves_enabled") || compoundTag.m_128471_("waves_enabled");
        survivalWorldData.session = Math.max(1L, compoundTag.m_128454_("session"));
        survivalWorldData.waveNumber = Math.max(0L, compoundTag.m_128454_("wave_number"));
        survivalWorldData.waveWarningUntil = Math.max(0L, compoundTag.m_128454_("wave_warning_until"));
        if (compoundTag.m_128425_("wave_center", 4)) {
            survivalWorldData.waveCenter = BlockPos.m_122022_(compoundTag.m_128454_("wave_center"));
        }

        survivalWorldData.waveEndsAt = Math.max(0L, compoundTag.m_128454_("wave_ends_at"));
        survivalWorldData.nextReinforcement = Math.max(0L, compoundTag.m_128454_("wave_next_reinforcement"));
        survivalWorldData.manualWave = compoundTag.m_128471_("wave_manual");
        survivalWorldData.bootstrapRelay = compoundTag.m_128471_("bootstrap_relay");
        if (compoundTag.m_128441_("wave_retry_day")) {
            survivalWorldData.waveRetryDay = compoundTag.m_128454_("wave_retry_day");
            survivalWorldData.waveRetryNotBefore = Math.max(0L, compoundTag.m_128454_("wave_retry_after"));
            survivalWorldData.waveRetries = Math.max(0, Math.min(5, compoundTag.m_128451_("wave_retries")));
            String string = compoundTag.m_128461_("wave_result");
            if (!string.isEmpty() && string.length() <= 120) {
                survivalWorldData.waveResult = string;
            }
        }

        if (compoundTag.m_128441_("last_roll_day")) {
            int i = compoundTag.m_128451_("scheduled_tick");
            if (i >= -2 && i < 24000) {
                survivalWorldData.schedule.restore(new NightWaveSchedule.Snapshot(compoundTag.m_128454_("last_roll_day"), i));
            }
        }

        survivalWorldData.shopSession = compoundTag.m_128454_("shop_session");
        return survivalWorldData;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        compoundTag.m_128379_("enabled", this.enabled);
        compoundTag.m_128379_("demo_seeded", this.demoSeeded);
        compoundTag.m_128379_("terrain_cache_seeded", this.terrainCacheSeeded);
        compoundTag.m_128379_("terrain_vehicle_seeded", this.terrainVehicleSeeded);
        compoundTag.m_128379_("breach_enabled", this.breachEnabled);
        compoundTag.m_128379_("waves_enabled", this.wavesEnabled);
        compoundTag.m_128356_("session", this.session);
        compoundTag.m_128356_("wave_number", this.waveNumber);
        compoundTag.m_128356_("wave_ends_at", this.waveEndsAt);
        compoundTag.m_128356_("wave_warning_until", this.waveWarningUntil);
        if (this.waveCenter != null) {
            compoundTag.m_128356_("wave_center", this.waveCenter.m_121878_());
        }

        compoundTag.m_128356_("wave_next_reinforcement", this.nextReinforcement);
        compoundTag.m_128379_("wave_manual", this.manualWave);
        compoundTag.m_128379_("bootstrap_relay", this.bootstrapRelay);
        compoundTag.m_128356_("wave_retry_day", this.waveRetryDay);
        compoundTag.m_128356_("wave_retry_after", this.waveRetryNotBefore);
        compoundTag.m_128405_("wave_retries", this.waveRetries);
        compoundTag.m_128359_("wave_result", this.waveResult);
        NightWaveSchedule.Snapshot snapshot = this.schedule.snapshot();
        compoundTag.m_128356_("last_roll_day", snapshot.lastDay());
        compoundTag.m_128405_("scheduled_tick", snapshot.scheduledTick());
        compoundTag.m_128356_("shop_session", this.shopSession);
        return compoundTag;
    }

    boolean shopActive() {
        return this.enabled && this.session == this.shopSession;
    }
}
