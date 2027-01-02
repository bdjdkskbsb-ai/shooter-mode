package dev.shootermode.survival.pack;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Disposable integrated-server fixture: compile separately, never into a published JAR. */
@Mod.EventBusSubscriber(modid = "shootermode")
public final class PackStackMergeChecks {
    private static int checks;
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError("PackStackMerge: " + label);
        checks++;
    }

    private static ItemStack item(String id, int count, int tag) {
        ItemStack s = Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))).m_7968_();
        s.m_41764_(count);
        s.m_41784_().m_128405_("qa_marker", tag);
        return s;
    }

    private static boolean exact(ItemStack left, ItemStack right) {
        return left.m_41739_(new CompoundTag()).equals(right.m_41739_(new CompoundTag()));
    }

    private static PackGridSession open(ItemStack bag, int rows) {
        return PackGridSession.open(bag, rows, () -> true, () -> {}, GridPackMenu::size).orElseThrow();
    }

    private static void exercise(ServerPlayer owner, int rows) {
        Inventory inv = new Inventory(owner);
        ItemStack bag = item(rows == 3 ? "shootermode:field_pack" : "shootermode:expedition_pack", 1, 99);
        PackGridSession session = open(bag, rows);
        inv.m_6836_(9, item("minecraft:bread", 10, 5));
        inv.m_6836_(10, item("minecraft:paper", 7, 8));
        check(session.deposit(inv, 9, 3, 1, true), "bread fixture");
        check(session.deposit(inv, 10, 4, 1, false), "paper fixture");
        List<PackGridRules.Entry> anchors = session.entries();
        ItemStack paper = session.item(1);
        inv.m_6836_(3, item("minecraft:bread", 60, 5));
        Slot pocket = new Slot(inv, 3, 0, 0);
        PackGridSession stale = open(bag, rows);
        check(session.mergeInto(inv, 0, pocket), "merge into pocket with remainder");
        check(exact(inv.m_8020_(3), item("minecraft:bread", 64, 5)), "exact capped target");
        check(exact(session.item(0), item("minecraft:bread", 6, 5)), "exact remainder");
        check(session.entries().equals(anchors) && exact(session.item(1), paper), "unchanged anchors and other stack");
        ItemStack snapshot = bag.m_41777_();
        check(!session.mergeInto(inv, 0, pocket) && exact(bag, snapshot), "full target unchanged");
        inv.m_6836_(4, item("minecraft:bread", 6, 6));
        Slot second = new Slot(inv, 4, 0, 0);
        check(!session.mergeInto(inv, 0, second) && exact(bag, snapshot), "different NBT refused");
        check(exact(inv.m_8020_(4), item("minecraft:bread", 6, 6)), "other tag unchanged");
        inv.m_6836_(4, item("minecraft:paper", 6, 5));
        check(!session.mergeInto(inv, 0, second) && exact(bag, snapshot), "different item refused");
        inv.m_6836_(4, item("minecraft:bread", 6, 5));
        check(!stale.mergeInto(inv, 0, second) && exact(bag, snapshot), "stale session refused");
        session.close();
        session = open(bag, rows);
        check(session.entries().equals(anchors) && exact(session.item(0), item("minecraft:bread", 6, 5)), "reopened partial anchor and NBT");
        check(session.mergeInto(inv, 0, second), "merge complete");
        check(exact(inv.m_8020_(4), item("minecraft:bread", 12, 5)), "complete count and NBT");
        check(session.item(0).m_41619_() && session.entries().equals(List.of(anchors.get(1))) && exact(session.item(1), paper), "remove only consumed source");
        inv.m_6836_(21, item("minecraft:paper", 4, 8));
        Slot cargo = new Slot(inv, 21, 0, 0);
        snapshot = bag.m_41777_();
        Slot refused = new Slot(inv, 21, 0, 0) {
            @Override public void m_269060_(ItemStack stack) {
                super.m_269060_(stack);
                throw new IllegalStateException("simulated refusal after write");
            }
        };
        check(!session.mergeInto(inv, 1, refused) && exact(bag, snapshot), "failed slot write restores bag");
        check(exact(inv.m_8020_(21), item("minecraft:paper", 4, 8)), "failed slot write restores target");
        AtomicBoolean active = new AtomicBoolean(true);
        PackGridSession lost = PackGridSession.open(bag, rows, active::get, () -> {}, GridPackMenu::size).orElseThrow();
        Slot invalidating = new Slot(inv, 21, 0, 0) {
            @Override public void m_269060_(ItemStack stack) {
                super.m_269060_(stack);
                active.set(false);
            }
        };
        check(!lost.mergeInto(inv, 1, invalidating) && exact(bag, snapshot), "lost session rollback");
        check(exact(inv.m_8020_(21), item("minecraft:paper", 4, 8)), "lost session target restored");
        check(session.mergeInto(inv, 1, cargo), "existing cargo anchor accepts paper");
        check(exact(inv.m_8020_(21), item("minecraft:paper", 11, 8)), "paper exact merged count and NBT");
        check(!session.mergeInto(inv, 1, cargo), "repeat cannot consume empty source");
        session.close();
        check(open(bag, rows).entries().isEmpty(), "empty on reopen");
        check(PackGridSession.mergeAmount(item("minecraft:bread", 10, 5), item("minecraft:bread", 6, 5), 8) == 2, "slot cap respected");
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Boolean.getBoolean("shootermode.packStackQA") || !(event.getEntity() instanceof ServerPlayer owner)
                || !"InventoryQA".equals(owner.m_36316_().getName())) return;
        checks = 0;
        for (int rows : new int[]{3, 4}) exercise(owner, rows);
        System.out.println("PackStackMergeChecks PASS " + checks);
    }
}
