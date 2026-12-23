package dev.shootermode.survival.pack;

import java.util.HashMap;
import java.util.Objects;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Only compile into a disposable test copy, never into a release.
 * Uses real registries on the integrated server and detached inventories.
 */
@Mod.EventBusSubscriber(modid = "shootermode")
public final class ServerChecks {
    private static final String CONTENTS = "ShooterFieldPackItems";
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError("IQA " + label + " at " + checks);
        checks++;
    }

    private static ItemStack item(String id) {
        var key = new ResourceLocation(id);
        var item = Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(key));
        check(key.equals(ForgeRegistries.ITEMS.getKey(item)), "registry " + id);
        return item.m_7968_();
    }

    private static PackGridSession open(ItemStack pack, int rows) {
        return PackGridSession.open(pack, rows, () -> true, () -> {}, GridPackMenu::size).orElseThrow();
    }

    private static void cells(ServerPlayer owner) {
        var inventory = new Inventory(owner);
        var shortItem = item("superbwarfare:glock_17");
        var longItem = item("superbwarfare:awm");
        var med = item("superbwarfare:medical_kit");
        var bread = item("minecraft:bread");
        check(FieldGrid.width(longItem, false) == 5 && FieldGrid.height(longItem, false) == 2, "long size");
        check(FieldGrid.width(shortItem, true) == 1 && FieldGrid.height(shortItem, true) == 2, "rotation");
        check(!FieldLoadout.accepts(2, longItem) && FieldLoadout.accepts(2, shortItem), "third slot");
        check(!FieldLoadout.accepts(0, med) && !FieldLoadout.accepts(1, bread), "typed weapon slots");
        for (int i = 3; i <= 8; i++) {
            check(FieldLoadout.accepts(i, med) && !FieldLoadout.accepts(i, bread)
                && !FieldLoadout.accepts(i, shortItem), "supply slot " + i);
        }
        inventory.m_6836_(21, longItem);
        for (int i = 21; i < 31; i++) {
            check(FieldGrid.owner(inventory, i) == 21, "shared anchor " + i);
            check(!FieldGrid.fits(inventory, bread, i, false, -1), "occupied " + i);
        }
        check(!FieldGrid.fits(inventory, longItem, 13, false, 21), "four-column rig");
        check(!FieldGrid.fits(inventory, longItem, 21, true, 21), "rotation outside");
        check(FieldGrid.fits(inventory, longItem, 26, false, 21), "self overlap");
        inventory.m_6836_(23, bread);
        check(FieldGrid.isOverflow(inventory, 21) && FieldGrid.owner(inventory, 23) == 23, "legacy anchor visible");
        inventory.m_6836_(23, ItemStack.f_41583_);
        check(!FieldGrid.isOverflow(inventory, 21) && FieldGrid.owner(inventory, 23) == 21, "automatic expansion");
        var source = new Slot(inventory, 21, 0, 0);
        var refused = new Slot(inventory, 31, 0, 0) {
            @Override public void m_269060_(ItemStack stack) {
                if (!stack.m_41619_()) throw new IllegalArgumentException("simulated rejection");
                super.m_269060_(stack);
            }
        };
        check(!BoardTransfer.transfer(source, ItemStack.f_41583_, refused, longItem), "refused");
        check(ItemStack.m_41728_(longItem, inventory.m_8020_(21)) && inventory.m_8020_(31).m_41619_(), "rollback");
    }

    private static void transfers(ServerPlayer owner, int rows) {
        var inv = new Inventory(owner);
        var bag = item(rows == 3 ? "shootermode:field_pack" : "shootermode:expedition_pack");
        var first = open(bag, rows);
        var stale = open(bag, rows);
        var longItem = item("superbwarfare:awm");
        longItem.m_41784_().m_128405_("inventory_qa", 77);
        var expected = longItem.m_41777_();
        inv.m_6836_(21, longItem);
        inv.m_6836_(1, item("superbwarfare:glock_17"));
        check(!first.deposit(inv, 21, 5, 0, false), "outside deposit");
        check(first.deposit(inv, 21, 4, 0, false) && inv.m_8020_(21).m_41619_(), "long deposit");
        var before = bag.m_41777_();
        check(!stale.deposit(inv, 1, 0, 0, false) && !stale.live(), "stale revision");
        check(!first.deposit(inv, 1, 3, 1, false) && !first.move(0, 0, 0, true), "collision and rotation");
        check(!first.withdraw(inv, 0, 1) && ItemStack.m_41728_(bag, before), "unchanged on rejection");
        check(first.deposit(inv, 1, 0, 0, false) && first.move(1, 1, 0, true), "rotation accepted");
        check(!first.move(1, 4, 0, true), "rotated collision");
        check(first.withdraw(inv, 1, 13, true) && FieldGrid.turned(inv.m_8020_(13)), "rotated withdrawal");
        first.close();
        check(!first.withdraw(inv, 0, 21), "closed session");
        var reopened = open(bag, rows);
        check(reopened.withdraw(inv, 0, 21) && ItemStack.m_41728_(expected, inv.m_8020_(21)), "NBT round trip");
        check(!reopened.withdraw(inv, 0, 22) && reopened.entries().isEmpty(), "no replay");
        inv.m_6836_(10, item("shootermode:field_pack"));
        check(!reopened.deposit(inv, 10, 0, 0, false), "no nesting");
    }

    private static void legacy(ServerPlayer owner, int rows) {
        var inv = new Inventory(owner);
        var pack = item(rows == 3 ? "shootermode:field_pack" : "shootermode:expedition_pack");
        var contents = NonNullList.m_122780_(rows * 9, ItemStack.f_41583_);
        var old = new HashMap<Integer, PackGridRules.Size>();
        for (int i = 0; i < contents.size(); i++) {
            var stack = item(i == 0 ? "superbwarfare:awm" : "minecraft:bread");
            stack.m_41784_().m_128405_("inventory_qa", i + 100);
            contents.set(i, stack);
            old.put(i, GridPackMenu.legacySize(stack));
        }
        var data = ContainerHelper.m_18976_(new CompoundTag(), contents, true);
        var layout = PackGridLayout.migrate(rows, old).orElseThrow();
        pack.m_41700_(CONTENTS, PackGridLayout.write(rows, data, old, layout).orElseThrow());
        var initial = pack.m_41777_();
        var session = open(pack, rows);
        check(session.entries().size() == contents.size() && !session.move(0, 1, 0, false), "read only");
        inv.m_6836_(0, item("minecraft:bread"));
        check(!session.deposit(inv, 0, 0, 0, false) && ItemStack.m_41728_(pack, initial), "no rewrite on open");
        for (int i = 1; i <= 9; i++) {
            check(session.withdraw(inv, i, i), "release old cell");
            check(ItemStack.m_41728_(inv.m_8020_(i), contents.get(i)), "legacy tag");
            session.close();
            session = open(pack, rows);
            int width = session.entries().stream().filter(e -> e.id().equals(PackGridLayout.id(0)))
                .findFirst().orElseThrow().footprint().width();
            check(width == (i == 9 ? 5 : 1), "upgrade only with enough space");
        }
        for (int i = 10; i < contents.size(); i++) {
            check(session.withdraw(inv, i, i) && ItemStack.m_41728_(inv.m_8020_(i), contents.get(i)), "remaining tag");
        }
        inv.m_6836_(0, ItemStack.f_41583_);
        check(session.withdraw(inv, 0, 0) && ItemStack.m_41728_(inv.m_8020_(0), contents.get(0)), "last item");
        check(session.entries().isEmpty() && open(pack, rows).entries().isEmpty(), "empty after reload");
        var corrupt = initial.m_41777_();
        var duplicate = corrupt.m_41737_(CONTENTS).m_128437_("Items", 10);
        ((CompoundTag)duplicate.get(1)).m_128344_("Slot", (byte)0);
        check(PackGridSession.open(corrupt, rows, () -> true, () -> {}, GridPackMenu::size).isEmpty(), "duplicate slot");
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!Boolean.getBoolean("shootermode.inventoryQA") || !(e.getEntity() instanceof ServerPlayer owner)
                || !"InventoryQA".equals(owner.m_36316_().getName())) return;
        checks = 0;
        for (String id : new String[]{"wrap", "light", "knife"})
            check(!dev.shootermode.survival.StarterShop.purchasable(id), "warehouse only " + id);
        for (String id : new String[]{"field-r","field-s","side","ammo-r","ammo-s","pro-head","pro-torso",
                "pro-legs","pro-feet","med","bread","ration","pack","pda","radio"})
            check(dev.shootermode.survival.StarterShop.purchasable(id), "retained offer " + id);
        cells(owner);
        for (int rows : new int[]{3, 4}) {
            transfers(owner, rows);
            legacy(owner, rows);
        }
        System.out.println("IQA ServerChecks PASS " + checks);
    }
}
