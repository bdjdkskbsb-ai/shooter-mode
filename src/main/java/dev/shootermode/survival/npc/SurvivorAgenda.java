package dev.shootermode.survival.npc;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** One instance per server entity. Durations count active seconds, never wall time. */
final class SurvivorAgenda {
    static final String KEY = "ShooterNpcLifeV1";
    static final int HUNGRY = 560;
    static final int TIRED = 720;
    static final int RANGE = 80;
    private static final int RECENT = 5;

    enum Purpose {
        EXPLORE("Осматриваю окрестности."), PROVISION("Ищу еду для привала."),
        GATHER("Собираю припасы для лагеря."), SALVAGE("Заметил кое-что ценное."),
        RECOVER("Мне нужно восстановиться."),
        ASSIST("Несу припасы товарищу."), PARTY("Иду вместе с группой."),
        DROP("Иду проверить ящик с парашютом."),
        ALERT("Получил предупреждение о волне."), RETURN("Возвращаюсь в лагерь.");

        final String line;

        Purpose(String line) {
            this.line = line;
        }
    }

    enum Activity { PAUSE, WALK, LOOK, SEARCH, COLLECT, EAT, HEAL, HOME, REST, CAMP, HELP, FOLLOW, WAVE }

    final SurvivorSatchel pack = new SurvivorSatchel();
    private final ArrayDeque<BlockPos> recent = new ArrayDeque<>();
    private final LinkedHashMap<BlockPos, Integer> retries = new LinkedHashMap<>();
    int hunger, fatigue, experience, visits, meals, treatments, assists, deliveries, alerts, failures;
    int seconds, delay, medicineDelay, offset;
    boolean heardWave;
    long lastWave;
    Purpose purpose = Purpose.EXPLORE;
    Activity activity = Activity.PAUSE;
    BlockPos target, camp;
    UUID subject, lastDrop;

    SurvivorAgenda(UUID id) {
        int seed = id.hashCode();
        hunger = 150 + Math.floorMod(seed, 280);
        fatigue = 120 + Math.floorMod(seed >>> 10, 340);
        offset = Math.floorMod(seed >>> 20, 16);
    }

    void advance() {
        hunger = Math.min(1000, hunger + 2);
        fatigue = Math.min(1000, fatigue + 3);
        if (medicineDelay > 0) medicineDelay--;
        if (delay > 0) delay--;
        if (!retries.isEmpty()) {
            retries.replaceAll((point, seconds) -> seconds - 1);
            retries.values().removeIf(seconds -> seconds <= 0);
        }
    }

    void plan(Purpose why, Activity what, BlockPos where, UUID who, int duration) {
        purpose = why;
        activity = what;
        target = where;
        subject = who;
        seconds = duration;
    }

    void pause(int duration) {
        plan(purpose, Activity.PAUSE, null, null, duration);
    }

    void fail() {
        if (target != null) {
            defer(target, 60);
            remember(target);
        }
        failures = Math.min(1000000, failures + 1);
        pause(4 + Math.floorMod(offset++, 5));
    }

    private void defer(BlockPos pos, int seconds) {
        if (pos == null || seconds <= 0) return;
        retries.remove(pos);
        retries.put(pos.m_7949_(), seconds);
        if (retries.size() > RECENT) retries.remove(retries.keySet().iterator().next());
    }

    boolean avoids(BlockPos pos) {
        return pos != null && retries.containsKey(pos);
    }

    boolean mayCamp() {
        return fatigue >= 480 && (activity == Activity.WALK || activity == Activity.LOOK
            || activity == Activity.HOME || activity == Activity.PAUSE);
    }

    void remember(BlockPos pos) {
        recent.remove(pos);
        recent.addLast(pos);
        if (recent.size() > RECENT) recent.removeFirst();
    }

    boolean visited(BlockPos pos) {
        return recent.stream().anyMatch(old -> old.m_123331_(pos) < 9);
    }

    void reward(int amount) {
        experience = Math.min(10000, experience + amount);
    }

    void rest() {
        fatigue = Math.max(0, fatigue - 48);
        if (hunger >= HUNGRY && pack.count(SurvivorSatchel.Kind.FOOD) == 0) pack.bake();
    }

    String report() {
        if (activity == Activity.CAMP || activity == Activity.REST) return "Остановились на привал.";
        if (activity == Activity.EAT) return "Перекушу перед дорогой.";
        if (activity == Activity.HEAL) return "Сейчас подлечусь.";
        if (activity == Activity.SEARCH) return "Проверяю, что осталось в тайнике.";
        return purpose.line;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.m_128365_("pack", pack.save());
        tag.m_128359_("purpose", purpose.name());
        tag.m_128359_("activity", activity.name());
        tag.m_128405_("hunger", hunger);
        tag.m_128405_("fatigue", fatigue);
        tag.m_128405_("experience", experience);
        tag.m_128405_("visits", visits);
        tag.m_128405_("meals", meals);
        tag.m_128405_("treatments", treatments);
        tag.m_128405_("assists", assists);
        tag.m_128405_("deliveries", deliveries);
        tag.m_128405_("alerts", alerts);
        tag.m_128405_("failures", failures);
        tag.m_128405_("seconds", seconds);
        tag.m_128405_("delay", delay);
        tag.m_128405_("medicineDelay", medicineDelay);
        tag.m_128405_("offset", Math.floorMod(offset, 16));
        tag.m_128379_("heardWave", heardWave);
        int index = 0;
        for (var entry : retries.entrySet()) {
            tag.m_128356_("blocked" + index, entry.getKey().m_121878_());
            tag.m_128405_("retry" + index++, entry.getValue());
        }
        tag.m_128356_("lastWave", lastWave);
        tag.m_128388_("recent", recent.stream().mapToLong(BlockPos::m_121878_).toArray());
        if (target != null) tag.m_128356_("target", target.m_121878_());
        if (camp != null) tag.m_128356_("camp", camp.m_121878_());
        if (subject != null) tag.m_128362_("subject", subject);
        if (lastDrop != null) tag.m_128362_("lastDrop", lastDrop);
        return tag;
    }

    static SurvivorAgenda read(CompoundTag tag, UUID id) {
        SurvivorAgenda state = new SurvivorAgenda(id);
        state.pack.read(tag.m_128469_("pack"));
        state.hunger = bounded(tag, "hunger", 1000);
        state.fatigue = bounded(tag, "fatigue", 1000);
        state.experience = bounded(tag, "experience", 10000);
        state.visits = bounded(tag, "visits", 1000000);
        state.meals = bounded(tag, "meals", 1000000);
        state.treatments = bounded(tag, "treatments", 1000000);
        state.assists = bounded(tag, "assists", 1000000);
        state.deliveries = bounded(tag, "deliveries", 1000000);
        state.alerts = bounded(tag, "alerts", 1000000);
        state.failures = bounded(tag, "failures", 1000000);
        state.seconds = bounded(tag, "seconds", 60);
        state.delay = bounded(tag, "delay", 60);
        state.medicineDelay = bounded(tag, "medicineDelay", 60);
        state.offset = bounded(tag, "offset", 15);
        state.heardWave = tag.m_128471_("heardWave");
        state.defer(pos(tag, "blocked"), bounded(tag, "blockedFor", 60));
        for (int i = 0; i < RECENT; i++) state.defer(pos(tag, "blocked" + i), bounded(tag, "retry" + i, 60));
        state.lastWave = Math.max(0L, tag.m_128454_("lastWave"));
        state.target = pos(tag, "target");
        state.camp = pos(tag, "camp");
        state.subject = tag.m_128403_("subject") ? tag.m_128342_("subject") : null;
        state.lastDrop = tag.m_128403_("lastDrop") ? tag.m_128342_("lastDrop") : null;
        long[] recent = tag.m_128467_("recent");
        for (int i = Math.max(0, recent.length - RECENT); i < recent.length; i++) state.remember(BlockPos.m_122022_(recent[i]));
        try {
            state.purpose = Purpose.valueOf(tag.m_128461_("purpose"));
            state.activity = Activity.valueOf(tag.m_128461_("activity"));
        } catch (IllegalArgumentException unknown) {
            state.pause(0);
        }
        return state;
    }

    private static BlockPos pos(CompoundTag tag, String key) {
        return tag.m_128425_(key, 4) ? BlockPos.m_122022_(tag.m_128454_(key)) : null;
    }

    private static int bounded(CompoundTag tag, String key, int max) {
        return Math.max(0, Math.min(max, tag.m_128451_(key)));
    }
}
