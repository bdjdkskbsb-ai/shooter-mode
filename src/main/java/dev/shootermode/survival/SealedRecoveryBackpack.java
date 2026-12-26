package dev.shootermode.survival;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.BoardMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** One transported recovery container, not an equipable pack and not a source of
 * additional inventory space. The raw death rows remain intact in a bounded envelope. */
public final class SealedRecoveryBackpack extends Item {
    private static final String SEAL = "ShooterRecoverySealV1";
    private static final String ID = "shootermode:sealed_recovery_backpack";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "shootermode");
    public static final RegistryObject<Item> ITEM = ITEMS.register("sealed_recovery_backpack", SealedRecoveryBackpack::new);

    private SealedRecoveryBackpack() { super(new Properties().m_41487_(1)); }
    public static void register(IEventBus bus) { ITEMS.register(bus); }
    public static boolean is(ItemStack stack) {
        return !stack.m_41619_() && stack.m_41720_() instanceof SealedRecoveryBackpack;
    }

    /** Vanilla shulker / bundle and other container implementations honoring this hook. */
    @Override public boolean m_142095_() { return false; }
    @Override public void m_7373_(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.m_237115_("item.shootermode.sealed_recovery_backpack.hint"));
        lines.add(Component.m_237115_("item.shootermode.sealed_recovery_backpack.drop"));
    }

    public static boolean protectedDrop(ItemEntity item) {
        return item.m_9236_() instanceof ServerLevel && is(item.m_32055_());
    }

    @Override public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!protectedDrop(entity)) return false;
        protect(entity);
        return entity.m_9236_() instanceof ServerLevel level && SurvivalEvents.activeIn(level)
            && RecoveryLoot.convertSettled(entity);
    }

    static void protect(ItemEntity entity) {
        entity.m_32062_(); // infinite pickup delay; explicit recovery interactions only
        entity.m_149678_(); // vanilla sentinel: never age/despawn
        entity.m_20331_(true);
    }

    /** Native click paths may not move a sealed cargo item into a pocket, an
     * equipment slot, an outside menu, or a cursor that would auto-insert it.
     * A pre-existing valid cursor seal can be recovered to a legal cargo cell. */
    public static boolean rejectNativeClick(AbstractContainerMenu menu,int index,int button,ClickType kind,Player player) {
        if (!nativeSurvival(player)) return false;
        Inventory inventory=player.m_150109_();
        Slot slot=index>=0&&index<menu.f_38839_.size()?menu.m_38853_(index):null;
        ItemStack cursor=menu.m_142621_();
        if (kind==ClickType.PICKUP && slot!=null && !slot.m_7993_().m_41619_()
                && (is(slot.m_7993_()) || FieldGrid.hasSeal(inventory))
                && !RecoverySealReturns.canAcquire((ServerPlayer)player,slot.m_7993_()))return true;
        if (is(cursor)) {
            if (kind!=ClickType.PICKUP || slot==null || slot.f_40218_!=inventory
                    || !BoardMenu.grid(slot.m_150661_()) || !slot.m_7993_().m_41619_()
                    || !validTransport(cursor) || !FieldGrid.stageExact(inventory,java.util.Map.of(),cursor,slot.m_150661_()))
                return true;
            return false;
        }
        if(slot!=null && is(slot.m_7993_())) {
            // Allow an explicit single native take to cursor (not automatic
            // shift-move or swap). The next click or inventory close can only
            // return the valid seal to a legal empty cargo anchor.
            return kind!=ClickType.PICKUP || !cursor.m_41619_()
                || !validTransport(slot.m_7993_());
        }
        if(kind==ClickType.SWAP && (button>=0 && button<9 || button==40) && is(inventory.m_8020_(button))) return true;
        if(slot!=null && slot.f_40218_==inventory && kind==ClickType.SWAP && (button>=0&&button<9||button==40))
            return !FieldGrid.preservesSeals(inventory,slot.m_150661_(),inventory.m_8020_(button));
        return false;
    }

    /** Base Slot.mayPlace is used by vanilla quick-move and drag, so a native
     * operation may skip protected geometry without disabling unrelated moves. */
    public static boolean rejectNativePlacement(Slot slot,ItemStack incoming) {
        if (is(incoming)) return !(slot.f_40218_ instanceof Inventory) || !BoardMenu.grid(slot.m_150661_());
        return slot.f_40218_ instanceof Inventory inventory && nativeSurvival(inventory.f_35978_)
            && !is(slot.m_7993_()) && !FieldGrid.preservesSeals(inventory,slot.m_150661_(),incoming);
    }

    public static boolean nativeSurvival(Player player) {
        return player instanceof ServerPlayer server && server.f_8941_.m_9290_()==GameType.SURVIVAL;
    }

    static ItemStack create(UUID owner, boolean npc, UUID origin, ListTag rows, boolean previouslySealed) {
        if (!structuralRows(rows)) return ItemStack.f_41583_;
        // New seals from ordinary public bags require every item to resolve
        // exactly. An already validated transport may outlive its registry
        // dependencies; preserve its raw unavailable rows, never recreate them.
        if(!previouslySealed) for(Tag raw:rows)
            if(RecoveryLoot.decodeRow(raw).m_41619_()) return ItemStack.f_41583_;
        CompoundTag seal = new CompoundTag();
        seal.m_128405_("Version", 1);
        seal.m_128362_("Owner", owner);
        seal.m_128379_("Npc", npc);
        seal.m_128362_("Origin", origin);
        seal.m_128362_("Carry", UUID.randomUUID());
        seal.m_128365_("Rows", rows.m_6426_());
        ItemStack stack = new ItemStack(ITEM.get());
        stack.m_41784_().m_128365_(SEAL, seal);
        return read(stack) != null && RecoveryLoot.bounded(stack.m_41739_(new CompoundTag())) ? stack : ItemStack.f_41583_;
    }

    // The client uses only the opaque carry ticket. No client-provided content is trusted.
    public static UUID carryId(ItemStack stack) {
        if (!is(stack) || stack.m_41613_()!=1) return null;
        CompoundTag root=stack.m_41783_();
        if (root==null || !(root.m_128423_(SEAL) instanceof CompoundTag seal)
            || !seal.m_128403_("Carry")) return null;
        return seal.m_128342_("Carry");
    }

    public static boolean validTransport(ItemStack stack) { return read(stack)!=null; }

    static Payload read(ItemStack stack) {
        if (!is(stack) || stack.m_41613_()!=1) return null;
        try {
            CompoundTag root=stack.m_41783_();
            if (root==null || !RecoveryLoot.bounded(root)
                || !(root.m_128423_(SEAL) instanceof CompoundTag seal)
                || seal.m_128440_()!=6 || !seal.m_128425_("Version",3)
                || seal.m_128451_("Version")!=1 || !seal.m_128403_("Owner")
                || !seal.m_128425_("Npc",1) || !seal.m_128403_("Origin") || !seal.m_128403_("Carry")
                || !(seal.m_128423_("Rows") instanceof ListTag rows) || !structuralRows(rows)) return null;
            return new Payload(seal.m_128342_("Owner"),seal.m_128471_("Npc"),
                seal.m_128342_("Origin"),seal.m_128342_("Carry"),rows.m_6426_());
        } catch (RuntimeException failure) { return null; }
    }

    private static boolean structuralRows(ListTag rows) {
        if (rows==null || rows.isEmpty() || rows.size()>RecoveryLoot.MAX_MUTABLE_ROWS || !RecoveryLoot.bounded(rows)) return false;
        for (Tag raw: rows) {
            if (!(raw instanceof CompoundTag c) || hasSeal(c)
                || !c.m_128425_("id",8) || !c.m_128425_("Count",1) || c.m_128445_("Count")<=0
                || c.m_128423_("tag")!=null && !c.m_128425_("tag",10)
                || c.m_128423_("ForgeCaps")!=null && !c.m_128425_("ForgeCaps",10)) return false;
            String id=c.m_128461_("id");ResourceLocation parsed=ResourceLocation.m_135820_(id);
            if(parsed==null || !parsed.toString().equals(id))return false;
        }
        return true;
    }

    /** Reject nesting even in a tagged container already inside the source rows.
     * Call only after the entire list passes the recursive budget. */
    private static boolean hasSeal(Tag raw) {
        if (raw instanceof CompoundTag c) {
            if (ID.equals(c.m_128461_("id")) || c.m_128423_(SEAL)!=null) return true;
            for (String key:c.m_128431_()) if (hasSeal(c.m_128423_(key))) return true;
        } else if (raw instanceof ListTag list) {
            for (Tag child:list) if (hasSeal(child)) return true;
        }
        return false;
    }
    record Payload(UUID owner, boolean npc, UUID origin, UUID carry, ListTag rows) { }
}
