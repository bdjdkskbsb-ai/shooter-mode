package dev.shootermode.survival.npc;

import dev.shootermode.data.Settings;
import dev.shootermode.survival.CurrencyItems;
import java.util.Arrays;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-owned provisions only. Equipment worn by a mob stays in its vanilla slots. */
final class SurvivorSatchel {
    enum Kind { FOOD, MEDICINE, SUPPLY, TREASURE, ARMOR, NONE }

    static final int SLOTS = 6;
    static final int LIMIT = 8;
    private static final Set<Item> FOOD = Set.of(
        Items.f_42406_, Items.f_42410_, Items.f_42619_, Items.f_42620_, Items.f_42674_, Items.f_42677_,
        Items.f_42732_, Items.f_42486_, Items.f_42530_, Items.f_42531_, Items.f_42580_, Items.f_42582_,
        Items.f_42698_, Items.f_42659_
    );
    private static final Set<Item> SUPPLIES = Set.of(
        Items.f_42405_, Items.f_42413_, Items.f_42454_, Items.f_42000_, Items.f_42416_
    );
    private final ItemStack[] slots = new ItemStack[SLOTS];

    SurvivorSatchel() {
        Arrays.fill(slots, ItemStack.f_41583_);
    }

    static Kind kind(ItemStack stack) {
        if (stack.m_41619_()) return Kind.NONE;
        Item item = stack.m_41720_();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        if (id == null || Settings.bannedItems.contains(id.toString())) return Kind.NONE;
        if (CurrencyItems.exact(stack)) return Kind.TREASURE;
        if (!"minecraft".equals(id.m_135827_())) return Kind.NONE;
        if (item == Items.f_42436_) return Kind.MEDICINE; // golden apple
        if (item == Items.f_42589_ && stack.m_41783_() != null && !stack.m_41783_().m_128441_("CustomPotionEffects")
            && (PotionUtils.m_43579_(stack) == Potions.f_43623_ || PotionUtils.m_43579_(stack) == Potions.f_43581_)) {
            return Kind.MEDICINE;
        }
        if (FOOD.contains(item)) return Kind.FOOD;
        if (SUPPLIES.contains(item)) return Kind.SUPPLY;
        if (item == Items.f_42415_ || item == Items.f_42616_ || item == Items.f_42417_) return Kind.TREASURE;
        if (item instanceof ArmorItem && !stack.m_41793_() && stack.m_41773_() < stack.m_41776_()) return Kind.ARMOR;
        return Kind.NONE;
    }

    int count(Kind kind) {
        int count = 0;
        for (ItemStack stack : slots) if (kind(stack) == kind) count += stack.m_41613_();
        return count;
    }

    int room(ItemStack item) {
        if (kind(item) == Kind.NONE) return 0;
        int room = 0;
        int max = Math.min(LIMIT, item.m_41741_());
        for (ItemStack stack : slots) {
            if (stack.m_41619_()) room += max;
            else if (ItemStack.m_150942_(stack, item)) room += max - stack.m_41613_();
        }
        return room;
    }

    /** Move up to limit out of the source. Never retain a reference to its stack. */
    int accept(ItemStack source, int limit) {
        int amount = Math.min(source.m_41613_(), Math.min(limit, room(source)));
        if (amount <= 0) return 0;
        int remaining = amount;
        int max = Math.min(LIMIT, source.m_41741_());
        for (ItemStack stack : slots) {
            if (!stack.m_41619_() && ItemStack.m_150942_(stack, source)) {
                int moved = Math.min(remaining, max - stack.m_41613_());
                stack.m_41769_(moved);
                source.m_41774_(moved);
                remaining -= moved;
                if (remaining == 0) break;
            }
        }
        for (int i = 0; remaining > 0 && i < slots.length; i++) {
            if (slots[i].m_41619_()) {
                slots[i] = source.m_41620_(Math.min(max, remaining));
                remaining -= slots[i].m_41613_();
            }
        }
        return amount - remaining;
    }

    boolean giveOne(SurvivorSatchel other, Kind kind) {
        if (other == this || (kind != Kind.FOOD && kind != Kind.MEDICINE)) return false;
        for (ItemStack stack : slots) {
            if (kind(stack) == kind && other.accept(stack, 1) == 1) return true;
        }
        return false;
    }

    boolean consume(SurvivorNpc npc, Kind kind) {
        if (kind != Kind.FOOD && kind != Kind.MEDICINE) return false;
        for (int i = 0; i < slots.length; i++) {
            if (kind(slots[i]) != kind) continue;
            ItemStack one = slots[i].m_41620_(1);
            // Vanilla food, golden apple effects and healing potions. Potions are unstackable.
            boolean potion = one.m_150930_(Items.f_42589_);
            one.m_41671_(npc.m_9236_(), npc);
            // PotionItem only shrinks a player's stack. The unit was already removed above.
            if (potion) npc.m_19983_(new ItemStack(Items.f_42590_));
            return true;
        }
        return false;
    }

    boolean bake() {
        ItemStack bread = new ItemStack(Items.f_42406_);
        if (kind(bread) != Kind.FOOD) return false;
        for (int i = 0; i < slots.length; i++) {
            ItemStack wheat = slots[i];
            if (!wheat.m_150930_(Items.f_42405_) || wheat.m_41613_() < 3 || kind(wheat) != Kind.SUPPLY) continue;
            if (wheat.m_41613_() > 3 && room(bread) == 0) continue;
            wheat.m_41774_(3);
            accept(bread, 1);
            return true;
        }
        return false;
    }

    static boolean upgrade(SurvivorNpc npc, ItemStack candidate) {
        if (kind(candidate) != Kind.ARMOR) return false;
        ArmorItem armor = (ArmorItem)candidate.m_41720_();
        EquipmentSlot slot = armor.m_40402_();
        if (slot.m_20743_() != EquipmentSlot.Type.ARMOR) return false;
        ItemStack worn = npc.m_6844_(slot);
        if (worn.m_41619_()) return true;
        // Never replace a custom class item, an enchanted piece, or a mod's equipment.
        if (kind(worn) != Kind.ARMOR || worn.m_41788_()) return false;
        ArmorItem old = (ArmorItem)worn.m_41720_();
        return armor.m_40404_() > old.m_40404_()
            || armor.m_40404_() == old.m_40404_() && armor.m_40405_() > old.m_40405_();
    }

    boolean equipBetter(SurvivorNpc npc) {
        for (int i = 0; i < slots.length; i++) {
            ItemStack candidate = slots[i];
            if (!upgrade(npc, candidate)) continue;
            EquipmentSlot slot = ((ArmorItem)candidate.m_41720_()).m_40402_();
            slots[i] = npc.m_6844_(slot);
            npc.m_8061_(slot, candidate);
            npc.m_21508_(slot);
            return true;
        }
        return false;
    }

    void drop(SurvivorNpc npc, boolean publicBag) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i].m_41619_()) continue;
            if (publicBag) {
                if (NpcDeathLoot.emit(npc, slots[i])) slots[i] = ItemStack.f_41583_;
            } else {
                npc.m_19983_(slots[i]);
                slots[i] = ItemStack.f_41583_;
            }
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (int i = 0; i < slots.length; i++) {
            if (!slots[i].m_41619_()) tag.m_128365_("s" + i, slots[i].m_41739_(new CompoundTag()));
        }
        return tag;
    }

    void read(CompoundTag tag) {
        Arrays.fill(slots, ItemStack.f_41583_);
        for (int i = 0; i < slots.length; i++) {
            if (!tag.m_128425_("s" + i, 10)) continue;
            ItemStack stack = ItemStack.m_41712_(tag.m_128469_("s" + i));
            if (!stack.m_41619_() && stack.m_41613_() <= Math.min(stack.m_41741_(), LIMIT)) slots[i] = stack;
        }
    }
}
