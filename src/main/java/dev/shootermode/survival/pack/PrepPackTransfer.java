package dev.shootermode.survival.pack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Detached backpack workspace for an ordinary preparation transaction. No live items change here. */
public final class PrepPackTransfer {
    private final ItemStack replacement;
    private final PackGridSession session;

    private PrepPackTransfer(ItemStack replacement, PackGridSession session) {
        this.replacement=replacement;
        this.session=session;
    }

    public static PrepPackTransfer open(ServerPlayer player) {
        ItemStack copy=StartupPack.worn(player);
        int capacity=FieldPacks.capacity(copy);
        if(capacity!=27 && capacity!=36) return null;
        PackGridSession session=PackGridSession.open(copy,capacity/9,()->true,()->{},GridPackMenu::size).orElse(null);
        return session!=null && session.saleReady()?new PrepPackTransfer(copy,session):null;
    }

    private static CompoundTag encoded(ItemStack stack) {
        return stack.m_41619_()?new CompoundTag():stack.m_41739_(new CompoundTag());
    }
    private List<CompoundTag> contents(PackGridSession view) {
        List<CompoundTag> result=new ArrayList<>();
        for(int i=0;i<FieldPacks.capacity(replacement);i++) result.add(encoded(view.item(i)));
        return result;
    }
    private PackGridSession verify() {
        return PackGridSession.open(replacement,FieldPacks.capacity(replacement)/9,()->true,()->{},GridPackMenu::size).orElse(null);
    }
    public ItemStack item(int slot) { return session.item(slot); }
    public boolean remove(int slot,int amount) {
        ItemStack original=session.item(slot);
        if(original.m_41619_() || amount<1 || amount>original.m_41613_()) return false;
        List<CompoundTag> expected=contents(session);
        boolean full=amount==original.m_41613_();
        expected.set(slot,encoded(full?ItemStack.f_41583_:original.m_255036_(original.m_41613_()-amount)));
        var layout=full?session.entries().stream().filter(e->!e.id().equals(PackGridLayout.id(slot))).toList():List.copyOf(session.entries());
        if(!session.removeForSale(slot,amount)) return false;
        PackGridSession check=verify();
        return check!=null && check.saleReady() && expected.equals(contents(check)) && layout.equals(check.entries());
    }
    public boolean insert(ServerPlayer player,ItemStack stack,int cell,boolean turn) {
        if(cell<0 || cell>=FieldPacks.capacity(replacement)) return false;
        List<CompoundTag> expected=contents(session);
        int free=0;
        while(free<expected.size() && !expected.get(free).equals(new CompoundTag())) free++;
        if(free==expected.size()) return false;
        var layout=new ArrayList<>(session.entries());
        layout.add(new PackGridRules.Entry(PackGridLayout.id(free),cell%9,cell/9,GridPackMenu.size(stack),turn));
        expected.set(free,encoded(FieldGrid.copyTurn(stack,false)));
        Inventory detached=new Inventory(player);
        detached.m_6836_(0,stack.m_41777_());
        if(!session.deposit(detached,0,cell%9,cell/9,turn) || !detached.m_8020_(0).m_41619_()) return false;
        PackGridSession check=verify();
        // Layout serialization may order entries by slot; compare the exact unique entries as a set.
        return check!=null && check.saleReady() && expected.equals(contents(check))
            && layout.size()==check.entries().size() && layout.containsAll(check.entries());
    }
    public ItemStack replacement() { return replacement.m_41777_(); }
}
