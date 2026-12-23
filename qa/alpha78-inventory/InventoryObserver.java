package dev.shootermodeqa;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Standalone development observer for an offline disposable profile. Never package with Shooter Mode. */
@Mod("inventoryqa")
public final class InventoryObserver {
    private String previous = "";
    private String screen = "";
    private String bindings = "";

    public InventoryObserver() {
        if (!Boolean.getBoolean("shootermode.inventoryQA")) return;
        MinecraftForge.EVENT_BUS.addListener(this::player);
        MinecraftForge.EVENT_BUS.addListener(this::client);
    }

    private void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.m_91087_();
        String next = mc.f_91080_ == null ? "world" : mc.f_91080_.getClass().getSimpleName();
        if (!next.equals(screen)) {
            System.out.println("IQA screen=" + next);
            screen = next;
            StringBuilder inventoryKeys = new StringBuilder();
            int actions = 0, conflicts = 0;
            for (var key : mc.f_91066_.f_92059_) {
                String name = key.m_90860_();
                if (!name.startsWith("key.shootermode.pocket_") && !name.startsWith("key.shootermode.weapon_")) continue;
                actions++;
                inventoryKeys.append(' ').append(name.substring(16)).append('=').append(key.getKey().m_84874_());
                for (var other : mc.f_91066_.f_92059_) {
                    if (key != other && key.getKey().equals(other.getKey()) && !key.m_90862_()
                            && key.getKeyModifier() == other.getKeyModifier()) {
                        conflicts++;
                        inventoryKeys.append("~").append(other.m_90860_());
                    }
                }
            }
            String record = "IQA bindings=" + actions + " conflicts=" + conflicts + inventoryKeys;
            if (!record.equals(bindings)) {
                System.out.println(record);
                bindings = record;
            }
        }
    }

    private static String show(ItemStack stack) {
        if (stack.m_41619_()) return "-";
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.m_41720_()));
        CompoundTag tag = stack.m_41783_();
        return id + "*" + stack.m_41613_() + (tag != null && tag.m_128471_("ShooterModeFieldTurnV1") ? "/R" : "");
    }

    private void player(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
            || !"InventoryQA".equals(player.m_36316_().getName())) return;
        var inv = player.m_150109_();
        var menu = player.f_36096_;
        StringBuilder text = new StringBuilder("IQA server alive=").append(player.m_6084_())
            .append(" menu=").append(menu.getClass().getSimpleName()).append('#').append(menu.f_38840_)
            .append(" hand=").append(inv.f_35977_).append(" cursor=").append(show(menu.m_142621_()));
        for (int i = 0; i < 41; i++) {
            var stack = inv.m_8020_(i);
            if (!stack.m_41619_()) text.append(' ').append(i).append('=').append(show(stack));
        }
        if (menu != player.f_36095_) {
            for (int i = 0; i < menu.f_38839_.size(); i++) {
                var slot = menu.m_38853_(i);
                if (slot.f_40218_ != inv && !slot.m_7993_().m_41619_())
                    text.append(" ext").append(i).append('=').append(show(slot.m_7993_()));
            }
        }
        var state = player.getPersistentData().m_128469_("PlayerPersisted");
        text.append(" credit=").append(state.m_128451_("shootermode_survival_credit_v2"));
        text.append(" stock=").append(state.m_128469_("shootermode_survival_warehouse_v1"));
        text.append(" grid=").append(state.m_128469_("shootermode_survival_warehouse_grid_v1"));
        var pack = state.m_128469_("ShooterModeWornPack");
        text.append(" bag=").append(pack.m_128461_("id"));
        var items = pack.m_128469_("tag").m_128469_("ShooterFieldPackItems");
        for (var entry : items.m_128437_("Items", 10)) {
            var item = (CompoundTag)entry;
            text.append(" bag").append(item.m_128445_("Slot")).append('=')
                .append(item.m_128461_("id")).append('*').append(item.m_128445_("Count"));
        }
        text.append(" layout=").append(items.m_128437_("GridLayoutV1",10));
        String next = text.toString();
        if (!next.equals(previous)) {
            System.out.println(next);
            previous = next;
        }
    }
}
