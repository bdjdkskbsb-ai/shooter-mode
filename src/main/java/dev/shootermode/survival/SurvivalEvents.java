package dev.shootermode.survival;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.shootermode.game.GameManager;
import dev.shootermode.game.MapRestore;
import dev.shootermode.net.Net;
import dev.shootermode.survival.device.SurvivalDevices;
import dev.shootermode.survival.journal.ExplorationJournal;
import dev.shootermode.survival.npc.CampRecovery;
import dev.shootermode.survival.npc.SurvivorNpc;
import dev.shootermode.survival.npc.SurvivorNpcTypes;
import dev.shootermode.survival.npc.SurvivorOutpost;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivalEvents {
    private static final String AMBIENT = "shootermode_survival_roamer";
    private static final String WAVE = "shootermode_survival_wave";
    private static final String KIT = "shootermode_survival_starter";
    private static final String KIT_PDA = "shootermode_survival_given_pda";
    private static final String KIT_RADIO = "shootermode_survival_given_radio";
    private static final String LAST_BREACH = "shootermode_survival_last_breach";
    private static final int TTL = 3600;
    private static final int SOLO_ZOMBIES = 18;
    private static final int EXTRA_ZOMBIES_PER_PLAYER = 5;
    private static final int MAX_ZOMBIES = 32;
    private static final int WAVE_MAX_ATTEMPTS = 5;
    private static final Map<ServerLevel, TerrainSurvey> SURVEYS = new WeakHashMap<>();

    private SurvivalEvents() {
    }

    public static boolean isWaveMob(Mob mob) {
        return SurvivalScope.overworld(mob.m_9236_().m_46472_()) && mob.getPersistentData().m_128454_("shootermode_survival_wave") > 0L;
    }

    public static boolean enabled(MinecraftServer minecraftServer) {
        return SurvivalWorldData.get(minecraftServer.m_129783_()).enabled;
    }

    public static boolean activeIn(ServerLevel serverLevel) {
        return SurvivalScope.overworld(serverLevel.m_46472_()) && SurvivalScope.active(true, enabled(serverLevel.m_7654_()), GameManager.active());
    }

    public static long activeWaveSerial(ServerLevel serverLevel) {
        if (activeIn(serverLevel) && serverLevel.m_46791_() != Difficulty.PEACEFUL) {
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
            return survivalWorldData.wavesEnabled && survivalWorldData.waveCenter != null && survivalWorldData.waveEndsAt > serverLevel.m_46467_()
                ? survivalWorldData.waveNumber
                : 0L;
        } else {
            return 0L;
        }
    }

    public static boolean waveThreatAt(ServerLevel serverLevel, BlockPos blockPos) {
        if (activeIn(serverLevel) && serverLevel.m_46791_() != Difficulty.PEACEFUL) {
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
            return localWaveThreat(
                survivalWorldData.wavesEnabled,
                survivalWorldData.waveCenter,
                blockPos,
                serverLevel.m_46467_(),
                survivalWorldData.waveWarningUntil,
                survivalWorldData.waveEndsAt
            );
        } else {
            return false;
        }
    }

    public static long naturalCampWave(ServerLevel serverLevel, BlockPos blockPos, boolean bl) {
        if (activeIn(serverLevel) && serverLevel.m_46791_() != Difficulty.PEACEFUL) {
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
            if (survivalWorldData.manualWave
                || !survivalWorldData.wavesEnabled
                || blockPos == null
                || !WaveDistrict.canWitness(survivalWorldData.waveCenter, blockPos.m_123341_() + 0.5, blockPos.m_123342_() + 0.5, blockPos.m_123343_() + 0.5)) {
                return 0L;
            } else if (survivalWorldData.waveEndsAt > serverLevel.m_46467_()) {
                return survivalWorldData.waveNumber;
            } else {
                return bl && survivalWorldData.waveWarningUntil > 0L ? survivalWorldData.waveNumber + 1L : 0L;
            }
        } else {
            return 0L;
        }
    }

    static boolean localWaveThreat(boolean bl, BlockPos blockPos, BlockPos blockPos1, long l, long m, long n) {
        return bl
            && blockPos1 != null
            && (m > 0L || n > l)
            && WaveDistrict.canWitness(blockPos, blockPos1.m_123341_() + 0.5, blockPos1.m_123342_() + 0.5, blockPos1.m_123343_() + 0.5);
    }

    private static boolean requireOverworld(CommandSourceStack commandSourceStack) {
        if (SurvivalScope.overworld(commandSourceStack.m_81372_().m_46472_())) {
            return true;
        } else {
            commandSourceStack.m_81352_(Component.m_237113_("Выживание Shooter Mode доступно только в обычном мире."));
            return false;
        }
    }

    public static SurvivalEvents.Options options(MinecraftServer minecraftServer) {
        SurvivalWorldData survivalWorldData = SurvivalWorldData.get(minecraftServer.m_129783_());
        return new SurvivalEvents.Options(survivalWorldData.breachEnabled, survivalWorldData.wavesEnabled);
    }

    static String menuStartProblem(ServerPlayer serverPlayer) {
        ServerLevel serverLevel = serverPlayer.m_284548_().m_7654_().m_129783_();
        if (serverPlayer.m_284548_() != serverLevel) {
            return "Выживание Shooter Mode доступно только в обычном мире.";
        } else {
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
            if (GameManager.active()) {
                return "Сначала завершите PvP-матч.";
            } else if (MapRestore.restoring()) {
                return "Дождитесь восстановления карты после матча.";
            } else if (survivalWorldData.enabled) {
                return "Выживание уже включено.";
            } else {
                return !serverPlayer.m_6084_() ? "Сначала возродитесь." : null;
            }
        }
    }

    static String commitMenuStart(ServerPlayer serverPlayer, SurvivalEvents.Options options) {
        String string = menuStartProblem(serverPlayer);
        if (string != null) {
            return string;
        } else {
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverPlayer.m_284548_());
            if (!enterSurvival(serverPlayer)) {
                return "Мир не разрешил переключить игрока в Выживание.";
            } else {
                GameManager.releaseForSurvival(serverPlayer);
                survivalWorldData.breachEnabled = options.breach();
                survivalWorldData.wavesEnabled = options.waves();
                survivalWorldData.session++;
                survivalWorldData.shopSession = survivalWorldData.session;
                survivalWorldData.enabled = true;
                survivalWorldData.m_77762_();
                return null;
            }
        }
    }

    public static void moveToStart(ServerLevel serverLevel, ServerPlayer serverPlayer, BlockPos blockPos) {
        if (SurvivalScope.overworld(serverLevel.m_46472_()) && serverPlayer.m_284548_() == serverLevel) {
            serverPlayer.m_8999_(serverLevel, blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5, serverPlayer.m_146908_(), 0.0F);
            serverPlayer.m_20256_(Vec3.f_82478_);
            serverPlayer.f_19789_ = 0.0F;
            giveStarter(serverPlayer);
        }
    }

    private static boolean enterSurvival(ServerPlayer serverPlayer) {
        GameType gameType = GameType.SURVIVAL;
        if (serverPlayer.f_8941_.m_9290_() != gameType) {
            serverPlayer.m_143403_(gameType);
        }

        return serverPlayer.f_8941_.m_9290_() == gameType;
    }

    public static String start(MinecraftServer minecraftServer, ServerPlayer serverPlayer) {
        if (GameManager.active()) {
            return "Сначала завершите PvP-матч.";
        } else {
            ServerLevel serverLevel = minecraftServer.m_129783_();
            if (serverPlayer != null && serverPlayer.m_284548_() != serverLevel) {
                return "Выживание Shooter Mode доступно только в обычном мире.";
            } else {
                SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
                if (survivalWorldData.enabled) {
                    return null;
                } else if (MapRestore.restoring()) {
                    return "Дождитесь восстановления карты после матча.";
                } else {
                    if (serverPlayer != null) {
                        Optional optional = SurvivalEntry.choose(serverLevel, serverPlayer);
                        if (optional.isEmpty()) {
                            return "В загруженной части мира не нашлось безопасной точки в радиусе 500 блоков от спауна. Режим не запущен.";
                        }

                        if (!enterSurvival(serverPlayer)) {
                            return "Мир не разрешил переключить игрока в Выживание.";
                        }

                        moveToStart(serverLevel, serverPlayer, (BlockPos)optional.get());
                    }

                    GameManager.releaseForSurvival(serverPlayer);
                    survivalWorldData.session++;
                    survivalWorldData.enabled = true;
                    survivalWorldData.m_77762_();
                    return null;
                }
            }
        }
    }

    public static void stop(MinecraftServer minecraftServer) {
        ServerLevel serverLevel = minecraftServer.m_129783_();
        SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
        if (survivalWorldData.enabled) {
            survivalWorldData.enabled = false;
            end(serverLevel, survivalWorldData, false);
            ArrayList<Entity> arrayList = new ArrayList<>();

            for (Entity entity : serverLevel.m_8583_()) {
                if (entity.getPersistentData().m_128441_("shootermode_survival_roamer")) {
                    arrayList.add(entity);
                }
            }

            arrayList.forEach(Entity::m_146870_);
            SURVEYS.remove(serverLevel);
            SurvivalLaunch.cancelAll(minecraftServer);
        }
    }

    @SubscribeEvent
    public static void playerChangedWorld(PlayerChangedDimensionEvent playerChangedDimensionEvent) {
        if (playerChangedDimensionEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            boolean bl = SurvivalScope.overworld(playerChangedDimensionEvent.getTo());
            if (!bl) {
                SurvivalLaunch.cancel(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void playerJoined(PlayerLoggedInEvent playerLoggedInEvent) {
        if (playerLoggedInEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            if (!SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_())) {
                SurvivalLaunch.cancel(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void playerRespawned(PlayerRespawnEvent playerRespawnEvent) {
        if (playerRespawnEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            if (!SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_())) {
                SurvivalLaunch.cancel(serverPlayer);
            }
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent registerCommandsEvent) {
        SurvivalPlacement.register(registerCommandsEvent.getDispatcher());
        registerCommandsEvent.getDispatcher().register(Commands.m_82127_("shootersurvivalenter").executes(commandContext -> {
            ServerPlayer serverPlayer = commandContext.getSource().m_81375_();
            String string = SurvivalLaunch.join(serverPlayer);
            if (string != null) {
                commandContext.getSource().m_81352_(Component.m_237113_(string));
                return 0;
            } else {
                return 1;
            }
        }));
        registerCommandsEvent.getDispatcher()
            .register(
                Commands.m_82127_("shootersurvival")
                    .requires(commandSourceStack -> commandSourceStack.m_6761_(2))
                    .then(
                        Commands.m_82127_("start")
                            .executes(
                                commandContext -> {
                                    CommandSourceStack commandSourceStack = commandContext.getSource();
                                    if (!requireOverworld(commandSourceStack)) {
                                        return 0;
                                    } else {
                                        String string = start(
                                            commandSourceStack.m_81377_(),
                                            commandSourceStack.m_81373_() instanceof ServerPlayer serverPlayer ? serverPlayer : null
                                        );
                                        if (string != null) {
                                            commandSourceStack.m_81352_(Component.m_237113_(string));
                                            return 0;
                                        } else {
                                            commandSourceStack.m_288197_(
                                                () -> Component.m_237113_("Survival включён. Ищите припасы; волны могут прийти в сумерках."), false
                                            );
                                            return 1;
                                        }
                                    }
                                }
                            )
                    )
                    .then(Commands.m_82127_("stop").executes(commandContext -> {
                        CommandSourceStack commandSourceStack = commandContext.getSource();
                        stop(commandSourceStack.m_81377_());
                        commandSourceStack.m_288197_(() -> Component.m_237113_("Survival остановлен; прогресс мира сохранён."), false);
                        return 1;
                    }))
                    .then(
                        Commands.m_82127_("status")
                            .executes(
                                commandContext -> {
                                    CommandSourceStack commandSourceStack = commandContext.getSource();
                                    SurvivalWorldData survivalWorldData = SurvivalWorldData.get(commandSourceStack.m_81377_().m_129783_());
                                    SurvivalSites.Totals totals = SurvivalSites.totals(commandSourceStack.m_81377_().m_129783_());
                                    SurvivalSites.VehicleDiagnostic vehicleDiagnostic = SurvivalSites.vehicleDiagnostic(
                                        commandSourceStack.m_81377_().m_129783_()
                                    );
                                    long l = Math.max(0L, survivalWorldData.nextReinforcement - commandSourceStack.m_81377_().m_129783_().m_46467_());
                                    commandSourceStack.m_288197_(
                                        () -> Component.m_237113_(
                                            "Survival: "
                                                + (survivalWorldData.enabled ? "включён" : "выключен")
                                                + ", волны: "
                                                + (
                                                    !survivalWorldData.wavesEnabled
                                                        ? "выключены"
                                                        : (
                                                            survivalWorldData.waveEndsAt > 0L
                                                                ? "активна"
                                                                : (survivalWorldData.waveWarningUntil > 0L ? "предупреждение" : "ожидание")
                                                        )
                                                )
                                                + (
                                                    survivalWorldData.waveEndsAt > 0L && survivalWorldData.nextReinforcement < survivalWorldData.waveEndsAt
                                                        ? ", подкрепление через " + (l + 19L) / 20L + " с"
                                                        : ""
                                                )
                                                + ", время суток: "
                                                + Math.floorMod(commandSourceStack.m_81377_().m_129783_().m_46468_(), 24000L)
                                                + ", последний результат: "
                                                + survivalWorldData.waveResult
                                                + ", новые тайники: "
                                                + totals.caches()
                                                + ", новые стоянки: "
                                                + totals.vehicles()
                                                + "; поиск техники: "
                                                + vehicleDiagnostic.outcome()
                                                + " (дорога "
                                                + vehicleDiagnostic.markedPads()
                                                + ", ровные места "
                                                + vehicleDiagnostic.fallbackPads()
                                                + ", проверено "
                                                + vehicleDiagnostic.checkedPads()
                                                + ", занято "
                                                + vehicleDiagnostic.blocked()
                                                + ", незагружено "
                                                + vehicleDiagnostic.unloaded()
                                                + ", тип недоступен "
                                                + vehicleDiagnostic.missingTypes()
                                                + "), встречи: "
                                                + SurvivalEncounters.count(commandSourceStack.m_81377_().m_129783_())
                                                + ", двери и стекло: "
                                                + (survivalWorldData.breachEnabled ? "могут ломаться" : "защищены")
                                        ),
                                        false
                                    );
                                    return 1;
                                }
                            )
                    )
                    .then(
                        Commands.m_82127_("breach")
                            .then(
                                Commands.m_82129_("enabled", BoolArgumentType.bool())
                                    .executes(
                                        commandContext -> {
                                            CommandSourceStack commandSourceStack = commandContext.getSource();
                                            if (!requireOverworld(commandSourceStack)) {
                                                return 0;
                                            } else {
                                                SurvivalWorldData survivalWorldData = SurvivalWorldData.get(commandSourceStack.m_81377_().m_129783_());
                                                survivalWorldData.breachEnabled = BoolArgumentType.getBool(commandContext, "enabled");
                                                survivalWorldData.m_77762_();
                                                commandSourceStack.m_288197_(
                                                    () -> Component.m_237113_(
                                                        "Пролом дверей и простого стекла: " + (survivalWorldData.breachEnabled ? "да" : "нет")
                                                    ),
                                                    false
                                                );
                                                return 1;
                                            }
                                        }
                                    )
                            )
                    )
                    .then(
                        Commands.m_82127_("burststatus")
                            .executes(
                                commandContext -> {
                                    CommandSourceStack commandSourceStack = commandContext.getSource();
                                    if (!requireOverworld(commandSourceStack)) {
                                        return 0;
                                    } else {
                                        Vec3 vec3 = commandSourceStack.m_81371_();
                                        Optional optional = commandSourceStack.m_81372_()
                                            .m_6443_(
                                                SurvivorNpc.class,
                                                new AABB(vec3, vec3).m_82400_(48.0),
                                                survivorNpc1 -> survivorNpc1.m_6084_() && survivorNpc1.m_20238_(vec3) <= 2304.0
                                            )
                                            .stream()
                                            .min(Comparator.comparingDouble(survivorNpc1 -> survivorNpc1.m_20238_(vec3)));
                                        if (optional.isEmpty()) {
                                            commandSourceStack.m_81352_(Component.m_237113_("Нет живого выжившего в пределах 48 блоков."));
                                            return 0;
                                        } else {
                                            SurvivorNpc survivorNpc = (SurvivorNpc)optional.get();
                                            commandSourceStack.m_288197_(
                                                () -> survivorNpc.m_5446_().m_6881_().m_130946_(": ").m_130946_(survivorNpc.burstStatus()), false
                                            );
                                            return 1;
                                        }
                                    }
                                }
                            )
                    )
                    .then(
                        Commands.m_82127_("demo")
                            .executes(commandContext -> requireOverworld(commandContext.getSource()) ? FieldCache.seed(commandContext.getSource()) : 0)
                    )
                    .then(
                        Commands.m_82127_("survivor")
                            .then(
                                Commands.m_82129_("hostile", BoolArgumentType.bool())
                                    .then(Commands.m_82129_("position", BlockPosArgument.m_118239_()).executes(commandContext -> {
                                        CommandSourceStack commandSourceStack = commandContext.getSource();
                                        ServerLevel serverLevel = commandSourceStack.m_81372_();
                                        if (requireOverworld(commandSourceStack) && activeIn(serverLevel)) {
                                            boolean bl = BoolArgumentType.getBool(commandContext, "hostile");
                                            BlockPos blockPos = BlockPosArgument.m_264582_(commandContext, "position");
                                            List list = SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_);
                                            if (SurvivorNpcTypes.spawn(serverLevel, blockPos, bl, list).isEmpty()) {
                                                commandSourceStack.m_81352_(Component.m_237113_("Не удалось разместить выжившего на выбранной точке."));
                                                return 0;
                                            } else {
                                                return 1;
                                            }
                                        } else {
                                            return 0;
                                        }
                                    }))
                            )
                    )
                    .then(
                        Commands.m_82127_("npc")
                            .then(
                                Commands.m_82129_("faction", StringArgumentType.word())
                                    .suggests((commandContext, suggestionsBuilder) -> {
                                        for (SurvivorNpcTypes.Faction faction : SurvivorNpcTypes.Faction.values()) {
                                            String string = faction.name().toLowerCase(Locale.ROOT);
                                            if (string.startsWith(suggestionsBuilder.getRemainingLowerCase())) {
                                                suggestionsBuilder.suggest(string);
                                            }
                                        }

                                        return suggestionsBuilder.buildFuture();
                                    })
                                    .then(
                                        Commands.m_82129_("position", BlockPosArgument.m_118239_())
                                            .executes(commandContext -> spawnNpcTest(commandContext, null))
                                            .then(
                                                Commands.m_82129_("class", StringArgumentType.string())
                                                    .executes(
                                                        commandContext -> spawnNpcTest(commandContext, StringArgumentType.getString(commandContext, "class"))
                                                    )
                                            )
                                    )
                            )
                    )
                    .then(
                        Commands.m_82127_("testwave")
                            .executes(
                                commandContext -> {
                                    CommandSourceStack commandSourceStack = commandContext.getSource();
                                    if (!requireOverworld(commandSourceStack)) {
                                        return 0;
                                    } else {
                                        ServerLevel serverLevel = commandSourceStack.m_81372_();
                                        SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
                                        String string = !survivalWorldData.enabled
                                            ? "Сначала запустите Выживание."
                                            : (
                                                !survivalWorldData.wavesEnabled
                                                    ? "Волны отключены при запуске Выживания."
                                                    : (
                                                        GameManager.active()
                                                            ? "PvP-матч ещё не завершён."
                                                            : (
                                                                survivalWorldData.waveEndsAt <= 0L && survivalWorldData.waveWarningUntil <= 0L
                                                                    ? (
                                                                        serverLevel.m_46791_() == Difficulty.PEACEFUL
                                                                            ? "В мирном режиме волны не появляются."
                                                                            : null
                                                                    )
                                                                    : "Волна уже идёт или объявлена."
                                                            )
                                                    )
                                            );
                                        if (string != null) {
                                            commandSourceStack.m_81352_(Component.m_237113_(string));
                                            return 0;
                                        } else {
                                            var list = players(serverLevel);
                                            if (commandSourceStack.m_81373_() instanceof ServerPlayer serverPlayer) {
                                                list = list.contains(serverPlayer) ? List.of(serverPlayer) : List.of();
                                            }

                                            if (!begin(serverLevel, survivalWorldData, list, true)) {
                                                commandSourceStack.m_81352_(
                                                    Component.m_237113_("Нет игроков в обычном мире или нет свободного места для волны.")
                                                );
                                                return 0;
                                            } else {
                                                return 1;
                                            }
                                        }
                                    }
                                }
                            )
                    )
            );
    }

    private static int spawnNpcTest(CommandContext<CommandSourceStack> commandContext, String string) {
        CommandSourceStack commandSourceStack = (CommandSourceStack)commandContext.getSource();
        ServerLevel serverLevel = commandSourceStack.m_81372_();
        if (!requireOverworld(commandSourceStack)) {
            return 0;
        } else if (!activeIn(serverLevel)) {
            commandSourceStack.m_81352_(Component.m_237113_("NPC доступны для проверки только в активном Выживании."));
            return 0;
        } else {
            String string1 = StringArgumentType.getString(commandContext, "faction");

            SurvivorNpcTypes.Faction faction;
            try {
                faction = SurvivorNpcTypes.Faction.valueOf(string1.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException illegalArgumentException) {
                commandSourceStack.m_81352_(Component.m_237113_("Доступны: survivor, military, marauder, mercenary."));
                return 0;
            }

            BlockPos blockPos = BlockPosArgument.m_264582_(commandContext, "position");
            Optional optional = SurvivorNpcTypes.spawnForFaction(
                serverLevel, blockPos, faction, SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_), string
            );
            if (optional.isEmpty()) {
                commandSourceStack.m_81352_(Component.m_237113_("Не удалось разместить NPC. Проверьте класс, сложность и свободное место."));
                return 0;
            } else {
                commandSourceStack.m_288197_(() -> Component.m_237113_("Появился: ").m_7220_(((SurvivorNpc)optional.get()).m_5446_()), false);
                return 1;
            }
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END) {
            ServerLevel serverLevel = serverTickEvent.getServer().m_129783_();
            long l = serverLevel.m_46467_();
            SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
            boolean bl = survivalWorldData.enabled && !GameManager.active();
            SurvivalEventStatus.scope(serverLevel, survivalWorldData, l, bl);
            if (FieldPresence.due(serverLevel, l, bl)) {
                for (ServerPlayer serverPlayer : serverTickEvent.getServer().m_6846_().m_11314_()) {
                    boolean bl1 = bl && SurvivalScope.overworld(serverPlayer.m_9236_().m_46472_());
                    int i = bl1 ? FieldPacks.wornCapacity(serverPlayer) : 0;
                    Net.toPlayer(serverPlayer, "survivalFieldUi", "{\"active\":" + bl1 + ",\"packSlots\":" + i + "}");
                }
            }

            if (bl) {
                var list = players(serverLevel);
                SurvivalEventStatus.cacheEligibility(serverLevel, !list.isEmpty());
                if (l % 5L == 0L) {
                    TerrainSurvey terrainSurvey = SURVEYS.computeIfAbsent(serverLevel, serverLevel1 -> new TerrainSurvey());
                    terrainSurvey.tick(serverLevel, list);
                    if (l % 40L == 0L && !list.isEmpty()) {
                        seedSurveyed(serverLevel, survivalWorldData, terrainSurvey, list);
                    }

                    if (l % 80L == 0L) {
                        SurvivalEncounters.tryAmbient(serverLevel, terrainSurvey, list);
                    }

                    if (l % 400L == 0L) {
                        tryRoamers(serverLevel, survivalWorldData, terrainSurvey, list);
                    }

                    if (l % 20L == 0L) {
                        for (ServerPlayer serverPlayer1 : list) {
                            giveStarter(serverPlayer1);
                        }
                    }
                }

                if (survivalWorldData.waveWarningUntil > 0L) {
                    if (!survivalWorldData.wavesEnabled || survivalWorldData.waveCenter == null || serverLevel.m_46791_() == Difficulty.PEACEFUL) {
                        end(serverLevel, survivalWorldData, false);
                    } else if (WaveDistrict.warningDue(l, survivalWorldData.waveWarningUntil) && !activate(serverLevel, survivalWorldData, list)) {
                        if (++survivalWorldData.waveRetries >= 5) {
                            BlockPos blockPos1 = survivalWorldData.waveCenter;
                            survivalWorldData.waveResult = "волна не подтверждена";
                            end(serverLevel, survivalWorldData, false);
                            noticeNear(serverLevel, blockPos1, "Предупреждение снято: волна не подтверждена.");
                        } else {
                            survivalWorldData.waveWarningUntil = l + 20L;
                            survivalWorldData.m_77762_();
                        }
                    }
                } else if (survivalWorldData.waveEndsAt > 0L) {
                    if (survivalWorldData.waveCenter == null || !survivalWorldData.wavesEnabled || serverLevel.m_46791_() == Difficulty.PEACEFUL) {
                        end(serverLevel, survivalWorldData, false);
                    } else if (l >= survivalWorldData.waveEndsAt) {
                        BlockPos blockPos = survivalWorldData.waveCenter;
                        long o = survivalWorldData.waveNumber;
                        boolean bl2 = !survivalWorldData.manualWave;
                        end(serverLevel, survivalWorldData, true);
                        if (bl2) {
                            SurvivorOutpost.onWaveEnded(serverLevel, blockPos, o);
                            CampRecovery.waveEnded(serverLevel, o);
                        }
                    } else {
                        if (survivalWorldData.nextReinforcement == 0L) {
                            survivalWorldData.nextReinforcement = WaveReinforcementClock.next(l);
                            survivalWorldData.m_77762_();
                        }

                        if (WaveReinforcementClock.due(l, survivalWorldData.nextReinforcement, survivalWorldData.waveEndsAt)) {
                            survivalWorldData.nextReinforcement = WaveReinforcementClock.next(l);
                            survivalWorldData.m_77762_();
                            reinforce(serverLevel, survivalWorldData, list, l);
                        }

                        if (l % 20L == 0L && survivalWorldData.breachEnabled && serverLevel.m_46469_().m_46207_(GameRules.f_46132_)) {
                            breach(serverLevel, survivalWorldData.waveNumber, nearWave(list, survivalWorldData.waveCenter));
                        }
                    }
                } else if (survivalWorldData.wavesEnabled) {
                    long n = serverLevel.m_46468_();
                    NightWaveSchedule.Snapshot snapshot = survivalWorldData.schedule.snapshot();
                    NightWaveSchedule.Decision decision = survivalWorldData.schedule
                        .tick(n, !list.isEmpty() && serverLevel.m_46791_() != Difficulty.PEACEFUL, serverLevel.f_46441_::m_188503_);
                    if (decision == NightWaveSchedule.Decision.WAVE_DUE) {
                        long m = Math.floorDiv(n, 24000);
                        if (survivalWorldData.waveRetryDay != m) {
                            survivalWorldData.waveRetryDay = m;
                            survivalWorldData.waveRetries = 0;
                            survivalWorldData.waveRetryNotBefore = l;
                        }

                        if (l >= survivalWorldData.waveRetryNotBefore) {
                            if (begin(serverLevel, survivalWorldData, list, false)) {
                                survivalWorldData.schedule.finishAttempt();
                            } else if (++survivalWorldData.waveRetries >= 5) {
                                survivalWorldData.waveResult = "не нашлось места после " + survivalWorldData.waveRetries + " попыток";
                                survivalWorldData.schedule.finishAttempt();
                            } else {
                                survivalWorldData.waveResult = "нет места, ждём повторной попытки";
                                survivalWorldData.waveRetryNotBefore = l + 20L;
                            }

                            survivalWorldData.m_77762_();
                        }
                    }

                    if (!snapshot.equals(survivalWorldData.schedule.snapshot())) {
                        survivalWorldData.m_77762_();
                    }
                }
            }
        }
    }

    private static void seedSurveyed(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, TerrainSurvey terrainSurvey, List<ServerPlayer> list) {
        SurvivalSites.tick(serverLevel, terrainSurvey, list);
    }

    private static void tryRoamers(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, TerrainSurvey terrainSurvey, List<ServerPlayer> list) {
        if (!list.isEmpty()
            && survivalWorldData.waveEndsAt <= 0L
            && survivalWorldData.waveWarningUntil <= 0L
            && serverLevel.f_46441_.m_188503_(3) == 0
            && serverLevel.m_46791_() != Difficulty.PEACEFUL
            && serverLevel.m_46469_().m_46207_(GameRules.f_46134_)) {
            ServerPlayer serverPlayer = (ServerPlayer)list.get(serverLevel.f_46441_.m_188503_(list.size()));
            AABB aABB = new AABB(serverPlayer.m_20183_()).m_82377_(68.0, 20.0, 68.0);
            int i = serverLevel.m_6443_(Zombie.class, aABB, zombie1 -> zombie1.getPersistentData().m_128441_("shootermode_survival_roamer")).size();
            if (i < 5) {
                int j = Math.min(5 - i, 1 + serverLevel.f_46441_.m_188503_(3));

                for (BlockPos blockPos : terrainSurvey.outdoorMobSpots(serverLevel, serverPlayer.m_20183_(), 64, 16)) {
                    if (!(Math.abs(blockPos.m_123342_() - serverPlayer.m_20186_()) > 8.0)
                        && serverLevel.m_46803_(blockPos) <= 5
                        && !list.stream().anyMatch(serverPlayer1 -> blockPos.m_203193_(serverPlayer1.m_20182_()) < 576.0)) {
                        Zombie zombie = EntityType.f_20501_.m_20615_(serverLevel);
                        if (zombie == null) {
                            return;
                        }

                        zombie.m_7678_(
                            blockPos.m_123341_() + 0.5, blockPos.m_123342_(), blockPos.m_123343_() + 0.5, serverLevel.f_46441_.m_188501_() * 360.0F, 0.0F
                        );
                        if (serverLevel.m_45786_(zombie) && serverLevel.m_45784_(zombie)) {
                            ZombieClassGear.apply(serverLevel, zombie);
                            if (serverLevel.m_7967_(zombie)) {
                                zombie.getPersistentData().m_128356_("shootermode_survival_roamer", survivalWorldData.session);
                                if (--j == 0) {
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static List<ServerPlayer> players(ServerLevel serverLevel) {
        return serverLevel.m_6907_()
            .stream()
            .filter(serverPlayer -> serverPlayer.m_6084_() && !serverPlayer.m_7500_() && !serverPlayer.m_5833_() && !SurvivalLaunch.pending(serverPlayer))
            .toList();
    }

    private static void giveStarter(ServerPlayer serverPlayer) {
        if (!SurvivalWorldData.get(serverPlayer.m_284548_()).shopActive()) {
            CompoundTag compoundTag = serverPlayer.getPersistentData();
            CompoundTag compoundTag1 = compoundTag.m_128469_("PlayerPersisted");
            boolean bl = false;
            if (!compoundTag1.m_128471_("shootermode_survival_starter")) {
                compoundTag1.m_128379_("shootermode_survival_starter", true);
                serverPlayer.m_36356_(new ItemStack(Items.f_42406_, 3));
                serverPlayer.m_36356_(new ItemStack(Items.f_42000_, 4));
                bl = true;
            }

            Item item = SurvivalDevices.PDA.get();
            Item item1 = SurvivalDevices.RADIO.get();
            if (!compoundTag1.m_128471_("shootermode_survival_given_pda") && deliverDevice(serverPlayer, item)) {
                compoundTag1.m_128379_("shootermode_survival_given_pda", true);
                bl = true;
            }

            if (!compoundTag1.m_128471_("shootermode_survival_given_radio") && deliverDevice(serverPlayer, item1)) {
                compoundTag1.m_128379_("shootermode_survival_given_radio", true);
                bl = true;
            }

            if (bl) {
                compoundTag.m_128365_("PlayerPersisted", compoundTag1);
            }
        }
    }

    private static boolean deliverDevice(ServerPlayer serverPlayer, Item item) {
        Inventory inventory = serverPlayer.m_150109_();

        for (int i = 0; i < inventory.m_6643_(); i++) {
            if (inventory.m_8020_(i).m_150930_(item)) {
                return true;
            }
        }

        return inventory.m_36054_(new ItemStack(item));
    }

    private static boolean begin(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, List<ServerPlayer> list, boolean bl) {
        if (!list.isEmpty() && serverLevel.m_46791_() != Difficulty.PEACEFUL) {
            survivalWorldData.waveCenter = ((ServerPlayer)list.get(serverLevel.f_46441_.m_188503_(list.size()))).m_20183_().m_7949_();
            survivalWorldData.manualWave = bl;
            survivalWorldData.waveRetries = 0;
            survivalWorldData.waveWarningUntil = serverLevel.m_46467_() + 200L;
            survivalWorldData.waveResult = "предупреждение";
            survivalWorldData.m_77762_();
            noticeNear(serverLevel, survivalWorldData.waveCenter, "Замечено движение заражённых. Ожидается волна; проверь ближайшее укрытие.");
            return true;
        } else {
            return false;
        }
    }

    private static List<ServerPlayer> nearWave(List<ServerPlayer> list, BlockPos blockPos) {
        return list.stream()
            .filter(serverPlayer -> WaveDistrict.canWitness(blockPos, serverPlayer.m_20185_(), serverPlayer.m_20186_(), serverPlayer.m_20189_()))
            .toList();
    }

    private static boolean activate(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, List<ServerPlayer> list) {
        var list1 = nearWave(list, survivalWorldData.waveCenter);
        if (list1.isEmpty()) {
            return false;
        } else {
            int i = Math.min(32, 18 + (list1.size() - 1) * 5);
            long l = survivalWorldData.waveNumber + 1L;
            SurvivalEvents.WaveBatch waveBatch = spawnBatch(serverLevel, survivalWorldData.waveCenter, list1, i, l, survivalWorldData.manualWave ? 3600 : 0);
            int j = waveBatch.count();
            if (j == 0) {
                return false;
            } else {
                survivalWorldData.waveResult = "заспаунилось " + j + " из " + i;
                survivalWorldData.waveNumber = l;
                survivalWorldData.waveEndsAt = serverLevel.m_46467_() + 3600L;
                survivalWorldData.nextReinforcement = WaveReinforcementClock.next(serverLevel.m_46467_());
                survivalWorldData.waveWarningUntil = 0L;
                survivalWorldData.m_77762_();
                announceWave(serverLevel, survivalWorldData.waveCenter, l, waveBatch, "Началась волна заражённых.");
                return true;
            }
        }
    }

    private static void reinforce(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, List<ServerPlayer> list, long l) {
        list = nearWave(list, survivalWorldData.waveCenter);
        if (!list.isEmpty()) {
            int i = 0;

            for (Entity entity : serverLevel.m_8583_()) {
                if (entity instanceof Zombie
                    && entity.m_6084_()
                    && entity.getPersistentData().m_128454_("shootermode_survival_wave") == survivalWorldData.waveNumber) {
                    i++;
                }
            }

            int j = WaveReinforcementClock.budget(list.size(), i);
            if (j != 0) {
                SurvivalEvents.WaveBatch waveBatch = spawnBatch(
                    serverLevel,
                    survivalWorldData.waveCenter,
                    list,
                    j,
                    survivalWorldData.waveNumber,
                    survivalWorldData.manualWave ? (int)Math.min(3600L, survivalWorldData.waveEndsAt - l) : 0
                );
                survivalWorldData.waveResult = waveBatch.count() > 0 ? "подкрепление: " + waveBatch.count() : "для подкрепления нет места";
                if (waveBatch.count() > 0) {
                    announceWave(serverLevel, survivalWorldData.waveCenter, survivalWorldData.waveNumber, waveBatch, "Пришло подкрепление волны заражённых.");
                }
            }
        }
    }

    private static void announceWave(ServerLevel serverLevel, BlockPos blockPos, long l, SurvivalEvents.WaveBatch waveBatch, String string) {
        MutableComponent mutableComponent = Component.m_237113_(string + " Если снаряжения мало, лучше покинуть район.").m_130940_(ChatFormatting.GOLD);
        publishWave(waveBatch.count(), () -> {
            for (ServerPlayer serverPlayer : nearWave(serverLevel.m_6907_(), blockPos)) {
                serverPlayer.m_213846_(mutableComponent);
            }
        }, () -> waveBatch.witnessed().forEach((serverPlayer, blockPos1) -> ExplorationJournal.waveAnnouncedNearby(serverPlayer, l, blockPos1)));
    }

    static void publishWave(int i, Runnable runnable, Runnable runnable1) {
        if (i > 0) {
            runnable.run();
            runnable1.run();
        }
    }

    private static SurvivalEvents.WaveBatch spawnBatch(ServerLevel serverLevel, BlockPos blockPos, List<ServerPlayer> list, int i, long l, int j) {
        int k = 0;
        TerrainSurvey terrainSurvey = SURVEYS.get(serverLevel);
        var list1 = players(serverLevel);
        List list2 = terrainSurvey == null ? List.of() : terrainSurvey.outdoorMobSpots(serverLevel, blockPos, 26, 12);
        HashSet hashSet = new HashSet();
        LinkedHashMap linkedHashMap = new LinkedHashMap();

        for (int m = 0; m < i * 7 && k < i; m++) {
            BlockPos blockPos1;
            if (m < list2.size()) {
                blockPos1 = (BlockPos)list2.get(m);
                if (serverLevel.m_7726_().m_7131_(blockPos1.m_123341_() >> 4, blockPos1.m_123343_() >> 4) == null) {
                    continue;
                }
            } else {
                double d = serverLevel.f_46441_.m_188500_() * Math.PI * 2.0;
                int n = 14 + serverLevel.f_46441_.m_188503_(11);
                BlockPos blockPos2 = blockPos.m_7918_((int)Math.round(Math.cos(d) * n), 0, (int)Math.round(Math.sin(d) * n));
                LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos2.m_123341_() >> 4, blockPos2.m_123343_() >> 4);
                if (levelChunk == null) {
                    continue;
                }

                int o = levelChunk.m_5885_(Types.MOTION_BLOCKING_NO_LEAVES, blockPos2.m_123341_() & 15, blockPos2.m_123343_() & 15);
                blockPos1 = new BlockPos(blockPos2.m_123341_(), o + 1, blockPos2.m_123343_());
            }

            if (WaveDistrict.spawnInside(blockPos, blockPos1) && serverLevel.m_143340_(blockPos1)) {
                ServerPlayer serverPlayer = list.stream()
                    .min(Comparator.comparingDouble(serverPlayer2 -> blockPos1.m_203193_(serverPlayer2.m_20182_())))
                    .orElseThrow();
                if (hashSet.add(blockPos1)
                    && serverLevel.m_6857_().m_61937_(blockPos1)
                    && Math.abs(blockPos1.m_123342_() - blockPos.m_123342_()) <= 8
                    && serverLevel.m_8055_(blockPos1.m_7495_()).m_60783_(serverLevel, blockPos1.m_7495_(), Direction.UP)
                    && serverLevel.m_6425_(blockPos1).m_76178_()
                    && !list1.stream()
                        .anyMatch(
                            serverPlayer2 -> serverPlayer2.m_20275_(blockPos1.m_123341_() + 0.5, blockPos1.m_123342_(), blockPos1.m_123343_() + 0.5) < 169.0
                        )) {
                    Zombie zombie = EntityType.f_20501_.m_20615_(serverLevel);
                    if (zombie != null) {
                        zombie.m_7678_(
                            blockPos1.m_123341_() + 0.5, blockPos1.m_123342_(), blockPos1.m_123343_() + 0.5, serverLevel.f_46441_.m_188501_() * 360.0F, 0.0F
                        );
                        if (serverLevel.m_45786_(zombie)) {
                            zombie.m_6710_(serverPlayer);
                            zombie.m_21530_();
                            if (j > 0) {
                                zombie.m_7292_(new MobEffectInstance(MobEffects.f_19607_, j, 0, false, false));
                            }

                            ZombieClassGear.apply(serverLevel, zombie);
                            if (serverLevel.m_7967_(zombie)) {
                                zombie.getPersistentData().m_128356_("shootermode_survival_wave", l);
                                k++;

                                for (ServerPlayer serverPlayer1 : list) {
                                    if (blockPos1.m_203193_(serverPlayer1.m_20182_()) <= 1600.0) {
                                        linkedHashMap.putIfAbsent(serverPlayer1, blockPos);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return new SurvivalEvents.WaveBatch(k, linkedHashMap);
    }

    private static void noticeNear(ServerLevel serverLevel, BlockPos blockPos, String string) {
        if (blockPos != null) {
            for (ServerPlayer serverPlayer : nearWave(serverLevel.m_6907_(), blockPos)) {
                serverPlayer.m_213846_(Component.m_237113_(string));
            }
        }
    }

    private static void end(ServerLevel serverLevel, SurvivalWorldData survivalWorldData, boolean bl) {
        BlockPos blockPos = survivalWorldData.waveCenter;
        ArrayList<Entity> arrayList = new ArrayList<>();

        for (Entity entity : serverLevel.m_8583_()) {
            if (entity.getPersistentData().m_128441_("shootermode_survival_wave")) {
                arrayList.add(entity);
            }
        }

        arrayList.forEach(Entity::m_146870_);
        survivalWorldData.waveWarningUntil = 0L;
        survivalWorldData.waveCenter = null;
        survivalWorldData.waveEndsAt = 0L;
        survivalWorldData.nextReinforcement = 0L;
        survivalWorldData.manualWave = false;
        survivalWorldData.m_77762_();
        if (bl) {
            survivalWorldData.waveResult = "волна рассеялась";
            noticeNear(serverLevel, blockPos, "Волна рассеялась.");
        }
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (entityJoinLevelEvent.getLevel() instanceof ServerLevel serverLevel) {
            boolean bl = SurvivalScope.overworld(serverLevel.m_46472_());
            if (SurvivalScope.denyNpcJoin(entityJoinLevelEvent.getEntity() instanceof SurvivorNpc, bl, entityJoinLevelEvent.loadedFromDisk())) {
                entityJoinLevelEvent.setCanceled(true);
            } else if (bl) {
                CompoundTag compoundTag = entityJoinLevelEvent.getEntity().getPersistentData();
                if (compoundTag.m_128441_("shootermode_survival_wave") || compoundTag.m_128441_("shootermode_survival_roamer")) {
                    SurvivalWorldData survivalWorldData = SurvivalWorldData.get(serverLevel);
                    if (compoundTag.m_128441_("shootermode_survival_roamer")) {
                        if (!survivalWorldData.enabled || compoundTag.m_128454_("shootermode_survival_roamer") != survivalWorldData.session) {
                            entityJoinLevelEvent.setCanceled(true);
                        }
                    } else {
                        if (!survivalWorldData.enabled
                            || survivalWorldData.waveEndsAt <= serverLevel.m_46467_()
                            || compoundTag.m_128454_("shootermode_survival_wave") != survivalWorldData.waveNumber) {
                            entityJoinLevelEvent.setCanceled(true);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void npcTravels(EntityTravelToDimensionEvent entityTravelToDimensionEvent) {
        if (entityTravelToDimensionEvent.getEntity() instanceof SurvivorNpc && !SurvivalScope.overworld(entityTravelToDimensionEvent.getDimension())) {
            entityTravelToDimensionEvent.setCanceled(true);
        }
    }

    private static void breach(ServerLevel serverLevel, long l, List<ServerPlayer> list) {
        int i = 2;

        for (Entity entity : serverLevel.m_8583_()) {
            if (i == 0) {
                break;
            }

            if (entity instanceof Zombie zombie
                && zombie.getPersistentData().m_128454_("shootermode_survival_wave") == l
                && (
                    !zombie.getPersistentData().m_128441_("shootermode_survival_last_breach")
                        || serverLevel.m_46467_() - zombie.getPersistentData().m_128454_("shootermode_survival_last_breach") >= 100L
                )
                && ForgeEventFactory.getMobGriefingEvent(serverLevel, zombie)) {
                net.minecraft.world.entity.LivingEntity object = zombie.m_5448_();
                if (object == null || !object.m_6084_() || zombie.m_20280_((Entity)object) > 144.0) {
                    object = null;
                    double d = 144.0;

                    for (ServerPlayer serverPlayer : list) {
                        double e = zombie.m_20280_(serverPlayer);
                        if (e < d) {
                            object = serverPlayer;
                            d = e;
                        }
                    }
                }

                if (object != null) {
                    for (Direction direction : Plane.HORIZONTAL) {
                        if (!(object.m_20182_().m_82546_(zombie.m_20182_()).m_82526_(new Vec3(direction.m_122429_(), 0.0, direction.m_122431_())) < 0.6)) {
                            BlockPos blockPos1 = zombie.m_20183_().m_121945_(direction);
                            if (serverLevel.m_7726_().m_7131_(blockPos1.m_123341_() >> 4, blockPos1.m_123343_() >> 4) != null) {
                                boolean bl2 = false;

                                for (BlockPos blockPos : List.of(blockPos1, blockPos1.m_7494_())) {
                                    if (serverLevel.m_6857_().m_61937_(blockPos)
                                        && !(zombie.m_20182_().m_82531_(blockPos.m_123341_() + 0.5, zombie.m_20186_(), blockPos.m_123343_() + 0.5) > 2.25)) {
                                        BlockState blockState = serverLevel.m_8055_(blockPos);
                                        boolean bl = blockState.m_204336_(BlockTags.f_13095_)
                                            && blockState.m_60734_() instanceof DoorBlock
                                            && !blockState.m_61143_(DoorBlock.f_52727_);
                                        boolean bl1 = blockState.m_60713_(Blocks.f_50058_) || blockState.m_60713_(Blocks.f_50185_);
                                        if (bl ? serverLevel.f_46441_.m_188503_(4) == 0 : bl1 && serverLevel.f_46441_.m_188503_(12) == 0) {
                                            if (bl
                                                && blockState.m_61143_(DoorBlock.f_52730_) == DoubleBlockHalf.UPPER
                                                && serverLevel.m_8055_(blockPos.m_7495_()).m_60713_(blockState.m_60734_())) {
                                                blockPos = blockPos.m_7495_();
                                            }

                                            if (serverLevel.m_46953_(blockPos, false, zombie)) {
                                                zombie.getPersistentData().m_128356_("shootermode_survival_last_breach", serverLevel.m_46467_());
                                                i--;
                                                bl2 = true;
                                                break;
                                            }
                                        }
                                    }
                                }

                                if (bl2) {
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public record Options(boolean breach, boolean waves) {
    }

    private record WaveBatch(int count, Map<ServerPlayer, BlockPos> witnessed) {
    }
}
