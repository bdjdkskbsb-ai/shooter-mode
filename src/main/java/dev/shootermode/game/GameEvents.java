package dev.shootermode.game;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.shootermode.ShooterMod;
import dev.shootermode.data.Settings;
import dev.shootermode.net.Net;
import java.util.ArrayList;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.level.BlockEvent.BreakEvent;
import net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent;
import net.minecraftforge.event.level.ExplosionEvent.Detonate;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class GameEvents {
    private GameEvents() {
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent serverStartingEvent) {
        GameManager.server = serverStartingEvent.getServer();
        ShooterMod.loadServerData(serverStartingEvent.getServer());
        GameManager.recoverBorder();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent serverStoppingEvent) {
        GameManager.shutdown();
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent serverTickEvent) {
        if (serverTickEvent.phase == Phase.END) {
            GameManager.tick();
            SelfTest.tick();
            MapMarkers.tick(serverTickEvent.getServer().m_129921_());
            MapRestore.tick();
            if (serverTickEvent.getServer().m_129921_() % 40 == 0) {
                for (ServerPlayer serverPlayer : serverTickEvent.getServer().m_6846_().m_11314_()) {
                    GameManager.scanBanned(serverPlayer);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent registerCommandsEvent) {
        CommandDispatcher commandDispatcher = registerCommandsEvent.getDispatcher();
        commandDispatcher.register(Commands.m_82127_("shooter").requires(commandSourceStack -> commandSourceStack.m_6761_(2)).executes(commandContext -> {
            ServerPlayer serverPlayer = commandContext.getSource().m_81375_();
            AdminActions.sendSnapshot(serverPlayer, true);
            return 1;
        }).then(Commands.m_82127_("start").then(Commands.m_82129_("mode", StringArgumentType.word()).suggests((commandContext, suggestionsBuilder) -> {
            for (GameManager.Mode mode : GameManager.Mode.values()) {
                suggestionsBuilder.suggest(mode.id);
            }

            return suggestionsBuilder.buildFuture();
        }).executes(commandContext -> {
            GameManager.Mode mode = GameManager.Mode.byId(StringArgumentType.getString(commandContext, "mode"));
            if (mode == null) {
                commandContext.getSource().m_81352_(Component.m_237113_("Режимы: tdm, capture, br"));
                return 0;
            } else {
                String string = GameManager.start(mode);
                if (string != null) {
                    commandContext.getSource().m_81352_(Component.m_237113_(string));
                    return 0;
                } else {
                    return 1;
                }
            }
        }))).then(Commands.m_82127_("release").executes(commandContext -> {
            int i = GameManager.releaseHeld();
            commandContext.getSource().m_288197_(() -> Component.m_237113_("Возвращено в игру: " + i), true);
            return 1;
        })).then(Commands.m_82127_("stop").executes(commandContext -> {
            GameManager.stop();
            return 1;
        })).then(Commands.m_82127_("selftest").requires(commandSourceStack -> commandSourceStack.m_6761_(4)).executes(commandContext -> {
            String string = SelfTest.start(commandContext.getSource().m_81377_());
            if (string != null) {
                commandContext.getSource().m_81352_(Component.m_237113_(string));
                return 0;
            } else {
                commandContext.getSource().m_288197_(() -> Component.m_237113_("Самотест запущен, результат — в логе сервера ([SELFTEST]) и в чате."), false);
                return 1;
            }
        })).then(Commands.m_82127_("status").executes(commandContext -> {
            String string = MapRestore.status();
            commandContext.getSource().m_288197_(() -> Component.m_237113_(GameManager.statusLine() + (string.isEmpty() ? "" : " · " + string)), false);
            return 1;
        })));
    }

    @SubscribeEvent
    public static void onLogin(PlayerLoggedInEvent playerLoggedInEvent) {
        if (playerLoggedInEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            Net.toPlayer(serverPlayer, "settings", Settings.toJson());
            GameManager.onLogin(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent playerLoggedOutEvent) {
        if (playerLoggedOutEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            MapMarkers.forget(serverPlayer);
            GameManager.onLogout(serverPlayer);
        }
    }

    private static boolean bypass(DamageSource damageSource) {
        return damageSource.m_269533_(DamageTypeTags.f_268738_);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent livingAttackEvent) {
        if (livingAttackEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerData playerData1 = GameManager.data(serverPlayer);
            if (playerData1 != null) {
                DamageSource damageSource = livingAttackEvent.getSource();
                if (!bypass(damageSource)) {
                    GameManager.State state = GameManager.state;
                    if (state != GameManager.State.RUNNING
                        || playerData1.status == PlayerData.Status.CHOOSING
                        || playerData1.status == PlayerData.Status.SPECTATOR
                        || playerData1.status == PlayerData.Status.DEAD
                        || playerData1.status == PlayerData.Status.OUT) {
                        livingAttackEvent.setCanceled(true);
                    } else if (playerData1.invuln > 0) {
                        livingAttackEvent.setCanceled(true);
                    } else if (GameManager.inSpawnProtection(serverPlayer, playerData1)) {
                        livingAttackEvent.setCanceled(true);
                    } else {
                        Entity entity = damageSource.m_7639_();
                        if (entity instanceof ServerPlayer serverPlayer1 && serverPlayer1 != serverPlayer) {
                            PlayerData playerData = GameManager.data(serverPlayer1);
                            if (playerData != null) {
                                if (playerData.status != PlayerData.Status.ALIVE) {
                                    livingAttackEvent.setCanceled(true);
                                    return;
                                }

                                if (!GameManager.isEnemy(playerData, playerData1) && !Settings.bool("friendlyFire")) {
                                    livingAttackEvent.setCanceled(true);
                                    return;
                                }
                            }
                        } else if (entity instanceof Mob && Settings.bool("noMobDamage")) {
                            livingAttackEvent.setCanceled(true);
                            return;
                        }

                        if (playerData1.status == PlayerData.Status.DOWNED) {
                            if (Settings.bool("downedFinishOff") && entity instanceof ServerPlayer serverPlayer2) {
                                PlayerData playerData2 = GameManager.data(serverPlayer2);
                                if (playerData2 != null && GameManager.isEnemy(playerData2, playerData1)) {
                                    livingAttackEvent.setCanceled(true);
                                    GameManager.realDeath(serverPlayer, playerData1, damageSource);
                                    return;
                                }
                            }

                            livingAttackEvent.setCanceled(true);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingDamageEvent livingDamageEvent) {
        if (livingDamageEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerData playerData = GameManager.data(serverPlayer);
            if (playerData != null && playerData.status == PlayerData.Status.ALIVE && GameManager.state == GameManager.State.RUNNING) {
                if (!(livingDamageEvent.getAmount() < serverPlayer.m_21223_())) {
                    livingDamageEvent.setCanceled(true);
                    if (GameManager.downedAllowed() && !bypass(livingDamageEvent.getSource())) {
                        GameManager.goDown(serverPlayer, playerData, livingDamageEvent.getSource());
                    } else {
                        GameManager.realDeath(serverPlayer, playerData, livingDamageEvent.getSource());
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent livingDeathEvent) {
        if (livingDeathEvent.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerData playerData = GameManager.data(serverPlayer);
            if (playerData != null) {
                if (playerData.status != PlayerData.Status.ALIVE
                    && playerData.status != PlayerData.Status.DOWNED
                    && playerData.status != PlayerData.Status.CHOOSING) {
                    livingDeathEvent.setCanceled(true);
                    serverPlayer.m_21153_(serverPlayer.m_21233_());
                } else {
                    livingDeathEvent.setCanceled(true);
                    serverPlayer.m_21153_(serverPlayer.m_21233_());
                    if (playerData.status == PlayerData.Status.CHOOSING || GameManager.state != GameManager.State.RUNNING) {
                        return;
                    }

                    GameManager.realDeath(serverPlayer, playerData, livingDeathEvent.getSource());
                }
            }
        }
    }

    private static boolean rulesApply(Entity entity) {
        return GameManager.active() && !(entity instanceof ServerPlayer serverPlayer && serverPlayer.m_7500_());
    }

    @SubscribeEvent
    public static void onBreak(BreakEvent breakEvent) {
        if (rulesApply(breakEvent.getPlayer()) && !Settings.bool("breakBlocks")) {
            breakEvent.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(BreakSpeed breakSpeed) {
        if (rulesApply(breakSpeed.getEntity())) {
            breakSpeed.setNewSpeed(breakSpeed.getNewSpeed() * (float)(Settings.get("breakSpeed") / 100.0));
        }
    }

    @SubscribeEvent
    public static void onPlace(EntityPlaceEvent entityPlaceEvent) {
        if (rulesApply(entityPlaceEvent.getEntity()) && Settings.bool("noPlace")) {
            ResourceLocation resourceLocation = ForgeRegistries.BLOCKS.getKey(entityPlaceEvent.getPlacedBlock().m_60734_());
            if (resourceLocation == null || !Settings.placeAllowed.contains(resourceLocation.toString())) {
                entityPlaceEvent.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent fillBucketEvent) {
        if (rulesApply(fillBucketEvent.getEntity()) && Settings.bool("noPlace")) {
            fillBucketEvent.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosion(Detonate detonate) {
        if (GameManager.active() && !detonate.getLevel().f_46443_) {
            if (!Settings.bool("explosionBreak")) {
                detonate.getAffectedBlocks().clear();
            } else {
                if (Settings.bool("explosionNoDrops")) {
                    Level level = detonate.getLevel();
                    var arrayList = new ArrayList<>(detonate.getAffectedBlocks());
                    detonate.getAffectedBlocks().clear();

                    for (BlockPos blockPos : arrayList) {
                        BlockState blockState = level.m_8055_(blockPos);
                        if (!blockState.m_60795_()) {
                            blockState.onBlockExploded(level, blockPos, detonate.getExplosion());
                        }
                    }
                }
            }
        }
    }
}
