package dev.shootermode.survival.npc;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.shootermode.survival.SurvivalEvents;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivorOutpost extends SavedData {
    private static final String KEY = "shootermode_survival_outpost";
    private static final String OFFER = "shootermode_survival_outpost_dialogue";
    private static final String FREQUENCY_HINT = "Ищи нас на пятом канале, ближе к верхним частотам.";
    private static final ResourceLocation BATTERY = new ResourceLocation("superbwarfare", "battery");
    private static final long OFFER_TICKS = 1200L;
    private static final long BACKUP_DELAY = 6000L;
    private OutpostProgress progress = new OutpostProgress();
    private BlockPos anchor;
    private OutpostAftermath aftermath = new OutpostAftermath();

    private static SurvivorOutpost load(CompoundTag compoundTag) {
        SurvivorOutpost survivorOutpost = new SurvivorOutpost();
        if (compoundTag.m_128425_("anchor", 4)) {
            survivorOutpost.anchor = BlockPos.m_122022_(compoundTag.m_128454_("anchor"));
            survivorOutpost.progress = OutpostProgress.load(compoundTag.m_128469_("progress"));
            survivorOutpost.aftermath = OutpostAftermath.load(compoundTag.m_128469_("aftermath"));
        }

        return survivorOutpost;
    }

    @Override
    public CompoundTag m_7176_(CompoundTag compoundTag) {
        if (this.anchor != null) {
            compoundTag.m_128356_("anchor", this.anchor.m_121878_());
        }

        compoundTag.m_128365_("progress", this.progress.save(new CompoundTag()));
        compoundTag.m_128365_("aftermath", this.aftermath.save(new CompoundTag()));
        return compoundTag;
    }

    private static SurvivorOutpost data(ServerLevel serverLevel) {
        SurvivorOutpost survivorOutpost = serverLevel.m_8895_().m_164861_(SurvivorOutpost::load, SurvivorOutpost::new, "shootermode_survival_outpost");
        if (survivorOutpost.progress.advance(serverLevel.m_46467_())) {
            survivorOutpost.m_77762_();
        }

        return survivorOutpost;
    }

    public static void onWaveEnded(ServerLevel serverLevel, BlockPos blockPos, long l) {
        if (SurvivalEvents.activeIn(serverLevel) && blockPos != null) {
            SurvivorOutpost survivorOutpost = data(serverLevel);
            if (survivorOutpost.anchor != null
                && OutpostAftermath.affected(blockPos.m_123331_(survivorOutpost.anchor))
                && survivorOutpost.aftermath.ended(l, serverLevel.m_46467_())) {
                survivorOutpost.m_77762_();
            }
        }
    }

    private static Item supply() {
        Item item = ForgeRegistries.ITEMS.getValue(BATTERY);
        return item != null && item != Items.f_41852_ ? item : Items.f_42451_;
    }

    private static boolean eligible(ServerPlayer serverPlayer, SurvivorNpc survivorNpc) {
        return serverPlayer.m_6084_()
            && !serverPlayer.m_7500_()
            && !serverPlayer.m_5833_()
            && survivorNpc.m_6084_()
            && serverPlayer.m_9236_() == survivorNpc.m_9236_()
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && serverPlayer.m_20280_(survivorNpc) <= 25.0
            && serverPlayer.m_142582_(survivorNpc)
            && survivorNpc.faction() == SurvivorNpcTypes.Faction.MILITARY
            && !survivorNpc.hostile()
            && !survivorNpc.mayAttackPlayer(serverPlayer)
            && survivorNpc.m_5448_() == null;
    }

    static void offerAtVillage(ServerLevel serverLevel, SurvivorNpc survivorNpc) {
        if (SurvivalEvents.activeIn(serverLevel)
            && survivorNpc.m_6084_()
            && !survivorNpc.m_20159_()
            && survivorNpc.m_5448_() == null
            && survivorNpc.faction() == SurvivorNpcTypes.Faction.MILITARY
            && !survivorNpc.hostile()) {
            BlockPos blockPos = survivorNpc.m_20183_();
            if (serverLevel.m_46805_(blockPos) && OutpostLocation.allowed(serverLevel, blockPos, survivorNpc)) {
                SurvivorOutpost survivorOutpost = data(serverLevel);
                if (survivorOutpost.claim(serverLevel, survivorNpc)) {
                    ;
                }
            }
        }
    }

    private boolean claim(ServerLevel serverLevel, SurvivorNpc survivorNpc) {
        if (!this.progress.offer(survivorNpc.m_20148_(), serverLevel.m_46467_(), 6000L)) {
            return false;
        } else {
            this.anchor = survivorNpc.m_20183_().m_7949_();
            this.m_77762_();
            return true;
        }
    }

    public static boolean interact(ServerPlayer serverPlayer, SurvivorNpc survivorNpc) {
        if (!eligible(serverPlayer, survivorNpc)) {
            return false;
        } else {
            ServerLevel serverLevel = serverPlayer.m_284548_();
            SurvivorOutpost survivorOutpost = data(serverLevel);
            if (survivorOutpost.progress.phase() == OutpostProgress.Phase.UNASSIGNED) {
                offerAtVillage(serverLevel, survivorNpc);
            }

            if (!survivorNpc.m_20148_().equals(survivorOutpost.progress.leader())) {
                return false;
            } else {
                openDialog(serverPlayer, survivorNpc, survivorOutpost, "", false);
                return true;
            }
        }
    }

    private static void openDialog(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, SurvivorOutpost survivorOutpost, String string, boolean bl) {
        long l = serverPlayer.m_284548_().m_46467_();
        SurvivorDialogue.Choice choice = new SurvivorDialogue.Choice("errands", "Есть другие поручения?");
        if (survivorOutpost.aftermath.paused(l)) {
            serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
            SurvivorDialogue.show(
                serverPlayer,
                survivorNpc,
                "outpost",
                string.isEmpty() ? "Пережидаем после волны. Поговорим, когда будет тише." : string,
                "Погасший пост: приём припасов временно приостановлен.",
                choice
            );
        } else if (survivorOutpost.progress.phase() != OutpostProgress.Phase.OFFERED) {
            serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
            SurvivorDialogue.show(
                serverPlayer,
                survivorNpc,
                "outpost",
                string.isEmpty() ? status(survivorOutpost, serverPlayer) : string,
                "Ищи нас на пятом канале, ближе к верхним частотам.",
                choice
            );
        } else if (bl) {
            SurvivorDialogue.show(serverPlayer, survivorNpc, "outpost", string, "", choice);
        } else {
            CompoundTag compoundTag = new CompoundTag();
            compoundTag.m_128362_("nonce", UUID.randomUUID());
            compoundTag.m_128356_("until", l + 1200L);
            serverPlayer.getPersistentData().m_128365_("shootermode_survival_outpost_dialogue", compoundTag);
            boolean bl1 = supply() == Items.f_42451_;
            SurvivorDialogue.show(
                serverPlayer,
                survivorNpc,
                "outpost",
                string.isEmpty() ? "Рация обесточена. Если есть чем помочь, снова выйдем в эфир. Если нет, поищем резерв сами." : string,
                bl1 ? "Погасший пост: нужна 1 красная пыль." : "Погасший пост: нужна 1 батарейка.",
                new SurvivorDialogue.Choice("help", bl1 ? "Отдать красную пыль" : "Отдать батарейку"),
                new SurvivorDialogue.Choice("decline", "Не сейчас"),
                choice
            );
        }
    }

    static void chooseDialog(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, String string) {
        if (eligible(serverPlayer, survivorNpc)) {
            SurvivorOutpost survivorOutpost = data(serverPlayer.m_284548_());
            if (survivorNpc.m_20148_().equals(survivorOutpost.progress.leader())) {
                if ("errands".equals(string)) {
                    serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
                    SurvivorErrands.interact(serverPlayer, survivorNpc);
                } else if ("help".equals(string) || "decline".equals(string)) {
                    CompoundTag compoundTag = serverPlayer.getPersistentData().m_128469_("shootermode_survival_outpost_dialogue");
                    if (compoundTag.m_128403_("nonce") && compoundTag.m_128454_("until") > serverPlayer.m_284548_().m_46467_()) {
                        StringBuilder stringBuilder = new StringBuilder();
                        int i = respond(serverPlayer, string, compoundTag.m_128342_("nonce").toString(), stringBuilder::append);
                        String string1 = stringBuilder.toString();
                        if (string1.endsWith(" Ищи нас на пятом канале, ближе к верхним частотам.")) {
                            string1 = string1.substring(0, string1.length() - "Ищи нас на пятом канале, ближе к верхним частотам.".length() - 1);
                        }

                        openDialog(serverPlayer, survivorNpc, survivorOutpost, string1, i == 1 && "decline".equals(string));
                    } else {
                        SurvivorDialogue.show(serverPlayer, survivorNpc, "outpost", "Предложение истекло. Начни разговор заново.", "");
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent registerCommandsEvent) {
        LiteralArgumentBuilder literalArgumentBuilder = Commands.m_82127_("shooteroutpost");

        for (String string : new String[]{"help", "decline"}) {
            literalArgumentBuilder.then(
                Commands.m_82127_(string)
                    .then(
                        Commands.m_82129_("ticket", StringArgumentType.word())
                            .executes(
                                commandContext -> respond(commandContext.getSource().m_81375_(), string, StringArgumentType.getString(commandContext, "ticket"))
                            )
                    )
            );
        }

        literalArgumentBuilder.then(
            Commands.m_82127_("bind")
                .requires(commandSourceStack -> commandSourceStack.m_6761_(2))
                .executes(commandContext -> bindHere(commandContext.getSource().m_81375_()))
        );
        registerCommandsEvent.getDispatcher().register(literalArgumentBuilder);
    }

    private static int bindHere(ServerPlayer serverPlayer) {
        ServerLevel serverLevel = serverPlayer.m_284548_();
        if (!SurvivalEvents.activeIn(serverLevel)) {
            return 0;
        } else {
            SurvivorOutpost survivorOutpost = data(serverLevel);
            if (survivorOutpost.progress.phase() != OutpostProgress.Phase.UNASSIGNED) {
                say(serverPlayer, "В этом мире уже есть «Погасший пост».");
                return 0;
            } else {
                List list = serverLevel.m_6443_(
                    SurvivorNpc.class,
                    serverPlayer.m_20191_().m_82400_(5.0),
                    survivorNpc -> survivorNpc.m_6084_()
                        && !survivorNpc.m_20159_()
                        && survivorNpc.m_5448_() == null
                        && survivorNpc.faction() == SurvivorNpcTypes.Faction.MILITARY
                        && !survivorNpc.hostile()
                        && serverPlayer.m_20280_(survivorNpc) <= 25.0
                        && serverPlayer.m_142582_(survivorNpc)
                );
                Optional optional = list.stream().min(Comparator.comparingDouble(serverPlayer::m_20280_));
                if (!optional.isEmpty() && survivorOutpost.claim(serverLevel, (SurvivorNpc)optional.get())) {
                    say(serverPlayer, "Пост назначен. Поговори с военным в выживании.");
                    return 1;
                } else {
                    say(serverPlayer, "Подойди к мирному военному НПС, который не занят боем.");
                    return 0;
                }
            }
        }
    }

    private static int respond(ServerPlayer serverPlayer, String string, String string1) {
        return respond(serverPlayer, string, string1, string2 -> say(serverPlayer, string2));
    }

    private static int respond(ServerPlayer serverPlayer, String string, String string1, Consumer<String> consumer) {
        UUID uUID;
        try {
            uUID = UUID.fromString(string1);
        } catch (IllegalArgumentException illegalArgumentException) {
            return 0;
        }

        ServerLevel serverLevel = serverPlayer.m_284548_();
        if (!SurvivalEvents.activeIn(serverLevel)) {
            return 0;
        } else {
            CompoundTag compoundTag = serverPlayer.getPersistentData().m_128469_("shootermode_survival_outpost_dialogue");
            if (compoundTag.m_128403_("nonce") && uUID.equals(compoundTag.m_128342_("nonce")) && compoundTag.m_128454_("until") > serverLevel.m_46467_()) {
                SurvivorOutpost survivorOutpost = data(serverLevel);
                UUID uUID1 = survivorOutpost.progress.leader();
                if (uUID1 == null || !(serverLevel.m_8791_(uUID1) instanceof SurvivorNpc survivorNpc && eligible(serverPlayer, survivorNpc))) {
                    consumer.accept("Подойди к военному, когда он не занят боем.");
                    return 0;
                } else if (survivorOutpost.aftermath.paused(serverLevel.m_46467_())) {
                    serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
                    consumer.accept("Пост ещё закрыт после волны. Припасы остались у тебя.");
                    return 0;
                } else if (survivorOutpost.progress.phase() != OutpostProgress.Phase.OFFERED) {
                    serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
                    consumer.accept(status(survivorOutpost, serverPlayer) + " Ищи нас на пятом канале, ближе к верхним частотам.");
                    return 0;
                } else if (string.equals("decline")) {
                    serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
                    consumer.accept("Понял. Попробуем найти резерв сами.");
                    return 1;
                } else {
                    Item item = supply();

                    for (ItemStack itemStack : serverPlayer.m_150109_().f_35974_) {
                        if (itemStack.m_150930_(item) && !itemStack.m_41619_()) {
                            if (!survivorOutpost.progress.restore(serverPlayer.m_20148_(), serverLevel.m_46467_())) {
                                return 0;
                            }

                            itemStack.m_41774_(1);
                            serverPlayer.m_150109_().m_6596_();
                            serverPlayer.getPersistentData().m_128473_("shootermode_survival_outpost_dialogue");
                            survivorOutpost.m_77762_();
                            consumer.accept(status(survivorOutpost, serverPlayer) + " Ищи нас на пятом канале, ближе к верхним частотам.");
                            return 1;
                        }
                    }

                    consumer.accept(item == Items.f_42451_ ? "Нужна одна красная пыль в инвентаре." : "Нужна батарейка в инвентаре.");
                    return 0;
                }
            } else {
                return 0;
            }
        }
    }

    public static BlockPos restoredRadioAnchor(ServerLevel serverLevel) {
        if (!SurvivalEvents.activeIn(serverLevel)) {
            return null;
        } else {
            SurvivorOutpost survivorOutpost = data(serverLevel);

            return switch (survivorOutpost.progress.phase()) {
                case RESTORED, SELF_RESOLVED -> survivorOutpost.anchor;
                default -> null;
            };
        }
    }

    public static String radioReply(ServerPlayer serverPlayer) {
        if (restoredRadioAnchor(serverPlayer.m_284548_()) == null) {
            return "";
        } else {
            SurvivorOutpost survivorOutpost = data(serverPlayer.m_284548_());
            Entity entity = serverPlayer.m_284548_().m_8791_(survivorOutpost.progress.leader());
            long l = serverPlayer.m_284548_().m_46467_();
            String string = status(survivorOutpost, serverPlayer);
            if (survivorOutpost.aftermath.paused(l)) {
                string = string + " Волна прошла рядом. До конца передышки пост не принимает припасы.";
            } else if (survivorOutpost.aftermath.hasRecentNews(l)) {
                string = string + " Недавняя волна прошла рядом. Мы снова на связи.";
            }

            return entity instanceof SurvivorNpc survivorNpc && survivorNpc.m_6084_() ? string : "Последняя передача. " + string;
        }
    }

    private static String status(SurvivorOutpost survivorOutpost, ServerPlayer serverPlayer) {
        return switch (survivorOutpost.progress.phase()) {
            case RESTORED -> survivorOutpost.progress.helpedBy(serverPlayer.m_20148_())
                ? "Военный пост: связь восстановлена. Спасибо за помощь."
                : "Военный пост: нам уже помогли восстановить связь. Повторно припасы не нужны.";
            case SELF_RESOLVED -> "Военный пост: нашли резервное питание. Связь снова работает.";
            default -> "Военный пост: связи пока нет.";
        };
    }

    private static void say(ServerPlayer serverPlayer, String string) {
        serverPlayer.m_213846_(Component.m_237113_(string));
    }
}
