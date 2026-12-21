package dev.shootermode.survival.device;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SurvivalDevices {
    public static final String MOD_ID = "shootermode";
    private static final String DATA = "ShooterSurvivalDevice";
    private static final int MAX_CLUES = 12;
    private static final int MAX_TITLE = 72;
    private static final int MAX_BODY = 768;
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "shootermode");
    public static final RegistryObject<Item> PDA = ITEMS.register("pda", SurvivalDevices.DeviceItem::new);
    public static final RegistryObject<Item> CIVILIAN_TABLET = ITEMS.register("civilian_tablet", SurvivalDevices.DeviceItem::new);
    public static final RegistryObject<Item> RADIO = ITEMS.register("radio", SurvivalDevices.DeviceItem::new);

    private SurvivalDevices() {
    }

    public static void register(IEventBus iEventBus) {
        ITEMS.register(iEventBus);
    }

    public static ItemStack cluePda(List<SurvivalDevices.Clue> list) {
        Objects.requireNonNull(list, "clues");
        ItemStack itemStack = new ItemStack(PDA.get());
        ListTag listTag = new ListTag();

        for (SurvivalDevices.Clue clue : list) {
            if (listTag.size() >= 12) {
                break;
            }

            if (clue != null && (!clue.title().isBlank() || !clue.body().isBlank())) {
                CompoundTag compoundTag = new CompoundTag();
                compoundTag.m_128359_("Title", clue.title());
                compoundTag.m_128359_("Body", clue.body());
                listTag.add(compoundTag);
            }
        }

        itemStack.m_41698_("ShooterSurvivalDevice").m_128365_("Messages", listTag);
        return itemStack;
    }

    public static ItemStack tunedRadio(int i, int j, String string) {
        RadioTuning.Signal signal = new RadioTuning.Signal(i, j, limit(string, 768));
        if (signal.transcript().isBlank()) {
            throw new IllegalArgumentException("Empty radio transcript");
        } else {
            ItemStack itemStack = new ItemStack(RADIO.get());
            CompoundTag compoundTag = itemStack.m_41698_("ShooterSurvivalDevice");
            compoundTag.m_128405_("Center", signal.centerTenths());
            compoundTag.m_128405_("Tolerance", signal.toleranceTenths());
            compoundTag.m_128359_("Transcript", signal.transcript());
            return itemStack;
        }
    }

    public static boolean isAtlas(ItemStack itemStack) {
        return !itemStack.m_41619_() && (itemStack.m_150930_(PDA.get()) || itemStack.m_150930_(CIVILIAN_TABLET.get()));
    }

    public static List<SurvivalDevices.Clue> readPda(ItemStack itemStack) {
        CompoundTag compoundTag = itemStack.m_41737_("ShooterSurvivalDevice");
        if (isAtlas(itemStack) && compoundTag != null) {
            ListTag listTag = compoundTag.m_128437_("Messages", 10);
            ArrayList arrayList = new ArrayList();

            for (int i = 0; i < Math.min(12, listTag.size()); i++) {
                CompoundTag compoundTag1 = listTag.m_128728_(i);
                SurvivalDevices.Clue clue = new SurvivalDevices.Clue(compoundTag1.m_128461_("Title"), compoundTag1.m_128461_("Body"));
                if (!clue.title().isBlank() || !clue.body().isBlank()) {
                    arrayList.add(clue);
                }
            }

            return List.copyOf(arrayList);
        } else {
            return List.of();
        }
    }

    public static RadioTuning.Signal readRadio(ItemStack itemStack) {
        CompoundTag compoundTag = itemStack.m_41737_("ShooterSurvivalDevice");
        if (itemStack.m_150930_(RADIO.get()) && compoundTag != null && compoundTag.m_128425_("Center", 3) && compoundTag.m_128425_("Tolerance", 3)) {
            String string = limit(compoundTag.m_128461_("Transcript"), 768);
            if (string.isBlank()) {
                return null;
            } else {
                try {
                    return new RadioTuning.Signal(compoundTag.m_128451_("Center"), compoundTag.m_128451_("Tolerance"), string);
                } catch (IllegalArgumentException illegalArgumentException) {
                    return null;
                }
            }
        } else {
            return null;
        }
    }

    private static String limit(String string, int i) {
        if (string == null) {
            return "";
        } else if (string.length() <= i) {
            return string;
        } else {
            int j = Character.isHighSurrogate(string.charAt(i - 1)) ? i - 1 : i;
            return string.substring(0, j);
        }
    }

    public record Clue(String title, String body) {
        public Clue(String title, String body) {
            title = SurvivalDevices.limit(title, 72);
            body = SurvivalDevices.limit(body, 768);
            this.title = title;
            this.body = body;
        }
    }

    private static final class DeviceItem extends Item {
        DeviceItem() {
            super(new Properties().m_41487_(1));
        }

        @Override
        public InteractionResultHolder<ItemStack> m_7203_(Level level, Player player, InteractionHand interactionHand) {
            return InteractionResultHolder.m_19092_(player.m_21120_(interactionHand), level.f_46443_);
        }
    }
}
