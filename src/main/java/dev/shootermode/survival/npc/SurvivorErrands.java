package dev.shootermode.survival.npc;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.shootermode.survival.FieldIncome;
import dev.shootermode.survival.PeacefulRewardPlan;
import dev.shootermode.survival.SurvivalEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", bus = Bus.FORGE)
public final class SurvivorErrands {
    private static final String KEY = "shootermode_errands";
    private static final long OFFER = 1200L;
    private static final long TASK = 18000L;
    private static final long COOLDOWN = 24000L;

    private SurvivorErrands() {
    }

    static String variant(SurvivorNpcTypes.Faction faction, boolean bl, boolean bl1) {
        return switch (faction) {
            case MILITARY -> bl ? "patrol" : "coal";
            case MERCENARY -> bl ? "camp" : "leather";
            default -> bl1 ? "night" : "wheat";
        };
    }

    private static void offer(CompoundTag compoundTag, SurvivorNpc survivorNpc, long l) {
        if (!compoundTag.m_128403_("offer") || !survivorNpc.m_20148_().equals(compoundTag.m_128342_("offer")) || compoundTag.m_128454_("offerUntil") <= l) {
            compoundTag.m_128362_("offer", survivorNpc.m_20148_());
            compoundTag.m_128356_("offerUntil", l + 1200L);
            long m = survivorNpc.m_9236_().m_46468_() % 24000L;
            compoundTag.m_128359_("offerKind", variant(survivorNpc.faction(), survivorNpc.currentPartySize() > 1, m >= 13000L && m < 23000L));
        }
    }

    private static SurvivorErrands.Request request(SurvivorNpc survivorNpc, String string) {
        String string1 = string.isEmpty() ? variant(survivorNpc.faction(), false, false) : string;

        return switch (string1) {
            case "patrol" -> new Request(Items.f_42406_, 3, "3 хлеба для группы", ErrandSupply.patrol());
            case "coal" -> new Request(Items.f_42413_, 4, "4 угля для лагеря", ErrandSupply.coal());
            case "camp" -> new Request(Items.f_42413_, 3, "3 угля для стоянки группы", ErrandSupply.camp());
            case "leather" -> new Request(Items.f_42454_, 2, "2 кожи для починки снаряжения", ErrandSupply.leather());
            case "night" -> new Request(Items.f_42620_, 5, "5 картофелин к ночному ужину", ErrandSupply.night());
            default -> new Request(Items.f_42405_, 6, "6 пшеницы для запасов", ErrandSupply.wheat());
        };
    }

    private static CompoundTag data(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        CompoundTag compoundTag1 = compoundTag.m_128469_("PlayerPersisted");
        CompoundTag compoundTag2 = compoundTag1.m_128469_("shootermode_errands");
        compoundTag1.m_128365_("shootermode_errands", compoundTag2);
        compoundTag.m_128365_("PlayerPersisted", compoundTag1);
        return compoundTag2;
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
            && !survivorNpc.hostile()
            && !survivorNpc.mayAttackPlayer(serverPlayer)
            && survivorNpc.m_5448_() == null;
    }

    public static boolean interact(ServerPlayer serverPlayer, SurvivorNpc survivorNpc) {
        if (!eligible(serverPlayer, survivorNpc)) {
            return false;
        } else {
            CompoundTag compoundTag = data(serverPlayer);
            long l = serverPlayer.m_9236_().m_46467_();
            compoundTag.m_128362_("speaker", survivorNpc.m_20148_());
            compoundTag.m_128356_("talkUntil", l + 1200L);
            if ((!compoundTag.m_128403_("giver") || compoundTag.m_128454_("due") <= l) && compoundTag.m_128454_("cooldown") <= l) {
                offer(compoundTag, survivorNpc, l);
            }

            menu(serverPlayer, survivorNpc, null);
            return true;
        }
    }

    private static SurvivorDialogue.Choice choice(String string, String string1) {
        return new SurvivorDialogue.Choice(string, string1);
    }

    private static void menu(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, String string) {
        CompoundTag compoundTag = data(serverPlayer);
        long l = serverPlayer.m_9236_().m_46467_();
        if (compoundTag.m_128454_("due") <= l) {
            compoundTag.m_128473_("giver");
        }
        String string1 = switch (survivorNpc.faction()) {
            case MILITARY -> "Привет. Если есть минутка, у лагеря найдётся дело.";
            case MERCENARY -> "Ты по делу? Тогда говори.";
            default -> "Привет. Не часто тут увидишь мирного путника.";
        };
        ArrayList<SurvivorDialogue.Choice> arrayList = new ArrayList<>();
        arrayList.add(choice("talk", "Что слышно в округе?"));
        if (compoundTag.m_128403_("giver") && survivorNpc.m_20148_().equals(compoundTag.m_128342_("giver"))) {
            arrayList.add(choice("work", "О моём поручении…"));
        } else if (!compoundTag.m_128403_("giver") && compoundTag.m_128454_("cooldown") <= l) {
            arrayList.add(choice("work", "Есть работа?"));
        } else if (compoundTag.m_128403_("giver")) {
            arrayList.add(choice("work", "О текущем поручении…"));
        }

        SurvivorDialogue.show(serverPlayer, survivorNpc, "errand", string == null ? string1 : string, "", arrayList.toArray(SurvivorDialogue.Choice[]::new));
    }

    static void chooseDialog(ServerPlayer serverPlayer, SurvivorNpc survivorNpc, String string) {
        if (eligible(serverPlayer, survivorNpc)) {
            CompoundTag compoundTag = data(serverPlayer);
            UUID uUID = survivorNpc.m_20148_();
            long l = serverPlayer.m_9236_().m_46467_();
            if (string.equals("back")) {
                menu(serverPlayer, survivorNpc, null);
            } else if (string.equals("work")) {
                boolean bl = canDeliver(compoundTag, uUID, l);
                if (!bl && (!compoundTag.m_128403_("giver") || compoundTag.m_128454_("due") <= l) && compoundTag.m_128454_("cooldown") <= l) {
                    offer(compoundTag, survivorNpc, l);
                }

                SurvivorErrands.Request request = request(survivorNpc, compoundTag.m_128461_(bl ? "requestKind" : "offerKind"));
                String string1 = request.summary() + "\nНаграда: " + (request.reward().available() ? FieldIncome.offer(request.reward().text(), serverPlayer) : request.reward().text()) + ".";
                if (canDeliver(compoundTag, uUID, l)) {
                    long m = (compoundTag.m_128454_("due") - l + 19L) / 20L;
                    SurvivorDialogue.show(
                        serverPlayer,
                        survivorNpc,
                        "errand",
                        "Принёс припасы?",
                        string1 + "\nОсталось: " + m / 60L + " мин " + m % 60L + " сек.",
                        choice("deliver", "Сдать припасы"),
                        choice("cancel", "Отказаться от поручения"),
                        choice("back", "Назад")
                    );
                } else if (compoundTag.m_128403_("giver") && compoundTag.m_128454_("due") > l) {
                    SurvivorDialogue.show(serverPlayer, survivorNpc, "errand", "У тебя уже есть поручение от другого НПС.", "", choice("back", "Назад"));
                } else if (compoundTag.m_128454_("cooldown") <= l) {
                    SurvivorDialogue.show(
                        serverPlayer,
                        survivorNpc,
                        "errand",
                        "Если будешь поблизости, принеси кое-что. Не бесплатно.",
                        string1 + "\nСрок после принятия: 15 минут.",
                        choice("accept", "Беру"),
                        choice("back", "Назад")
                    );
                } else {
                    menu(serverPlayer, survivorNpc, "Пока помощь не нужна.");
                }
            } else if (string.equals("cancel")) {
                if (!canDeliver(compoundTag, uUID, l)) {
                    menu(serverPlayer, survivorNpc, "Это поручение уже не активно.");
                    return;
                }

                cancel(compoundTag);
                menu(serverPlayer, survivorNpc, "Поручение отменено.");
            } else if (string.equals("talk") || string.equals("accept") || string.equals("deliver")) {
                if (string.equals("talk")) {
                    compoundTag.m_128362_("speaker", uUID);
                    compoundTag.m_128356_("talkUntil", l + 1200L);
                }

                ArrayList arrayList = new ArrayList();
                act(serverPlayer, string, uUID.toString(), arrayList::add);
                menu(serverPlayer, survivorNpc, String.join(" ", arrayList));
            }
        }
    }

    public static String activeTask(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData().m_128469_("PlayerPersisted").m_128469_("shootermode_errands");
        long l = serverPlayer.m_9236_().m_46467_();
        if (compoundTag.m_128403_("giver") && compoundTag.m_128454_("due") > l) {
            String string = compoundTag.m_128461_("summary");
            if (string.isEmpty() && serverPlayer.m_284548_().m_8791_(compoundTag.m_128342_("giver")) instanceof SurvivorNpc survivorNpc) {
                string = request(survivorNpc, compoundTag.m_128461_("requestKind")).summary();
            }

            long m = (compoundTag.m_128454_("due") - l + 19L) / 20L;
            return (string.isEmpty() ? "Вернуться к выдавшему поручение" : string) + " • " + m / 60L + " мин " + m % 60L + " сек";
        } else {
            return null;
        }
    }

    private static void cancel(CompoundTag compoundTag) {
        compoundTag.m_128473_("giver");
        compoundTag.m_128473_("offer");
        compoundTag.m_128473_("summary");
        compoundTag.m_128473_("requestKind");
        compoundTag.m_128473_("offerKind");
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent registerCommandsEvent) {
        LiteralArgumentBuilder literalArgumentBuilder = Commands.m_82127_("shootererrand");

        for (String string : new String[]{"accept", "deliver", "talk"}) {
            literalArgumentBuilder.then(
                Commands.m_82127_(string)
                    .then(
                        Commands.m_82129_("npc", StringArgumentType.word())
                            .executes(commandContext -> act(commandContext.getSource().m_81375_(), string, StringArgumentType.getString(commandContext, "npc")))
                    )
            );
        }

        literalArgumentBuilder.then(Commands.m_82127_("cancel").executes(commandContext -> {
            ServerPlayer serverPlayer = commandContext.getSource().m_81375_();
            CompoundTag compoundTag = data(serverPlayer);
            if (!compoundTag.m_128403_("giver")) {
                return 0;
            } else {
                cancel(compoundTag);
                say(serverPlayer, "Поручение отменено.");
                return 1;
            }
        }));
        registerCommandsEvent.getDispatcher().register(literalArgumentBuilder);
    }

    static boolean canAccept(CompoundTag compoundTag, UUID uUID, long l) {
        return compoundTag.m_128403_("offer")
            && uUID.equals(compoundTag.m_128342_("offer"))
            && compoundTag.m_128454_("offerUntil") > l
            && (!compoundTag.m_128403_("giver") || compoundTag.m_128454_("due") <= l)
            && compoundTag.m_128454_("cooldown") <= l;
    }

    static boolean canDeliver(CompoundTag compoundTag, UUID uUID, long l) {
        return compoundTag.m_128403_("giver") && uUID.equals(compoundTag.m_128342_("giver")) && compoundTag.m_128454_("due") > l;
    }

    private static int act(ServerPlayer serverPlayer, String string, String string1) {
        return act(serverPlayer, string, string1, string2 -> say(serverPlayer, string2));
    }

    private static int act(ServerPlayer serverPlayer, String string, String string1, Consumer<String> consumer) {
        UUID uUID;
        try {
            uUID = UUID.fromString(string1);
        } catch (IllegalArgumentException illegalArgumentException) {
            return 0;
        }

        if (serverPlayer.m_284548_().m_8791_(uUID) instanceof SurvivorNpc survivorNpc && eligible(serverPlayer, survivorNpc)) {
            CompoundTag compoundTag = data(serverPlayer);
            long l = serverPlayer.m_9236_().m_46467_();
            if (string.equals("talk")) {
                if (compoundTag.m_128403_("speaker") && uUID.equals(compoundTag.m_128342_("speaker")) && compoundTag.m_128454_("talkUntil") > l) {
                    compoundTag.m_128473_("speaker");
                    consumer.accept(survivorNpc.agenda().report());
                    if (survivorNpc.currentPartySize() > 1) {
                        consumer.accept(switch (survivorNpc.faction()) {
                            case MILITARY -> "Обходим окрестности, затем возвращаемся.";
                            case MERCENARY -> "Держусь рядом с теми, кто меня нанял.";
                            default -> "Осматриваем окрестности и держимся поближе друг к другу.";
                        });
                    }
                    consumer.accept(survivorNpc.faction().label() + ": " + switch (survivorNpc.faction()) {
                        case MILITARY -> "Если передадут предупреждение о волне, проверь события в КПК. Выжившим лучше не задерживаться в отмеченном районе.";
                        case MERCENARY -> "Мы работаем по договору. Смотри, с кем идёт наёмник, прежде чем подходить.";
                        default -> "Если в эфире слышны обрывки, подстрой частоту. Чем чище сигнал, тем точнее будет область поиска на КПК.";
                    });
                    return 1;
                } else {
                    consumer.accept("Поговори с этим НПС ещё раз.");
                    return 0;
                }
            } else if (string.equals("accept")) {
                if (!canAccept(compoundTag, uUID, l)) {
                    consumer.accept("Предложение уже не действует. Поговори с НПС ещё раз.");
                    return 0;
                } else {
                    String string2 = compoundTag.m_128461_("offerKind");
                    SurvivorErrands.Request request1 = request(survivorNpc, string2);
                    compoundTag.m_128473_("offer");
                    compoundTag.m_128473_("offerKind");
                    compoundTag.m_128362_("giver", uUID);
                    compoundTag.m_128359_("requestKind", string2);
                    compoundTag.m_128356_("due", l + 18000L);
                    compoundTag.m_128359_("summary", request1.summary());
                    consumer.accept("Поручение принято: " + request1.summary() + ". Вернись к этому НПС в течение 15 минут.");
                    return 1;
                }
            } else if (!canDeliver(compoundTag, uUID, l)) {
                consumer.accept("Это поручение не активно.");
                return 0;
            } else {
                SurvivorErrands.Request request = request(survivorNpc, compoundTag.m_128461_("requestKind"));
                int i = 0;

                for (ItemStack itemStack : serverPlayer.m_150109_().f_35974_) {
                    if (itemStack.m_150930_(request.item())) {
                        i += itemStack.m_41613_();
                    }
                }

                if (i < request.count()) {
                    consumer.accept("Пока не хватает припасов: " + request.summary() + ".");
                    return 0;
                } else {
                    if (!request.reward().available()) {
                        consumer.accept("Награда временно недоступна. Припасы остаются у тебя.");
                        return 0;
                    }
                    if (!PeacefulRewardPlan.allowed(serverPlayer)) {
                        consumer.accept("Сдать поручение сейчас нельзя. Припасы остаются у тебя.");
                        return 0;
                    }
                    PeacefulRewardPlan plan = PeacefulRewardPlan.prepare(serverPlayer, request.item(), request.count(), request.reward().items());
                    if (plan == null) {
                        consumer.accept("Недостаточно места для награды или припасы изменились. Поручение можно сдать позже.");
                        return 0;
                    }
                    SurvivorAgenda agenda = survivorNpc.agenda();
                    CompoundTag satchelBefore = agenda.pack.save();
                    SurvivorSatchel simulated = new SurvivorSatchel();
                    simulated.read(satchelBefore);
                    if (!simulated.save().equals(satchelBefore)) {
                        consumer.accept("Припасы НПС изменились. Поручение можно сдать позже.");
                        return 0;
                    }
                    Map<CompoundTag, Integer> expectedSatchel = satchelContents(satchelBefore);
                    for (ItemStack delivered : plan.submitted()) {
                        countStack(expectedSatchel, delivered);
                        int count = delivered.m_41613_();
                        if (simulated.accept(delivered, count) != count || !delivered.m_41619_()) {
                            consumer.accept("У НПС нет места для всех припасов. Поручение можно сдать позже.");
                            return 0;
                        }
                    }
                    CompoundTag satchelAfter = simulated.save();
                    if (!expectedSatchel.equals(satchelContents(satchelAfter))) {
                        consumer.accept("Не удалось сохранить точное содержимое припасов НПС. Попробуй позже.");
                        return 0;
                    }
                    CompoundTag taskBefore = compoundTag.m_6426_();
                    int deliveriesBefore = agenda.deliveries;
                    int experienceBefore = agenda.experience;
                    boolean paid = plan.commit(() -> {
                        if (!compoundTag.equals(taskBefore) || !canDeliver(compoundTag, uUID, serverPlayer.m_9236_().m_46467_())
                            || !agenda.pack.save().equals(satchelBefore) || !eligible(serverPlayer, survivorNpc)) return false;
                        boolean committed = false;
                        try {
                            agenda.pack.read(satchelAfter);
                            if (!agenda.pack.save().equals(satchelAfter)) return false;
                            agenda.deliveries++;
                            agenda.reward(2);
                            cancel(compoundTag);
                            compoundTag.m_128356_("cooldown", l + COOLDOWN);
                            committed = true;
                            return true;
                        } finally {
                            if (!committed) {
                                agenda.pack.read(satchelBefore);
                                agenda.deliveries = deliveriesBefore;
                                agenda.experience = experienceBefore;
                                CompoundTag persisted = serverPlayer.getPersistentData().m_128469_("PlayerPersisted");
                                persisted.m_128365_(KEY, taskBefore);
                                serverPlayer.getPersistentData().m_128365_("PlayerPersisted", persisted);
                            }
                        }
                    });
                    if (!paid) {
                        consumer.accept("Не удалось сдать поручение. Припасы остаются у тебя, попробуй снова.");
                        return 0;
                    }
                    consumer.accept(survivorNpc.faction().label() + ": Спасибо. Вот твоя награда: " + FieldIncome.offer(request.reward().text(), serverPlayer) + ".");
                    return 1;
                }
            }
        } else {
            consumer.accept("Подойди к этому НПС, когда он не занят боем.");
            return 0;
        }
    }

    private static Map<CompoundTag, Integer> satchelContents(CompoundTag saved) {
        Map<CompoundTag, Integer> contents = new HashMap<>();
        for (int i = 0; i < SurvivorSatchel.SLOTS; i++) {
            if (saved.m_128425_("s" + i, 10)) countStack(contents, ItemStack.m_41712_(saved.m_128469_("s" + i)));
        }
        return contents;
    }

    private static void countStack(Map<CompoundTag, Integer> contents, ItemStack stack) {
        if (!stack.m_41619_()) {
            CompoundTag identity = stack.m_255036_(1).m_41739_(new CompoundTag());
            contents.merge(identity, stack.m_41613_(), Integer::sum);
        }
    }

    private static void say(ServerPlayer serverPlayer, String string) {
        serverPlayer.m_213846_(Component.m_237113_(string));
    }

    private record Request(Item item, int count, String summary, ErrandSupply.Reward reward) {
    }
}
