package dev.shootermode.survival.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GridPackMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "shootermode");
    public static final RegistryObject<MenuType<GridPackMenu>> TYPE = MENUS.register(
        "pack_grid",
        () -> IForgeMenuType.create((i, inventory, friendlyByteBuf) -> new GridPackMenu(i, inventory, readRows(friendlyByteBuf.readUnsignedByte()), null))
    );
    private final Inventory inventory;
    private final SimpleContainer mirror;
    private final ContainerData positions;
    private final int rows;
    private final PackGridSession session;
    private final ItemStack[] seenInventory = new ItemStack[36];

    public static void register(IEventBus iEventBus) {
        MENUS.register(iEventBus);
    }

    private static int readRows(int i) {
        if (i != 3 && i != 4) {
            throw new IllegalArgumentException("Invalid bag size");
        } else {
            return i;
        }
    }

    public static final String GROUND_TITLE="Рюкзак на земле";
    public static boolean openGround(ServerPlayer player,ItemStack stack,BooleanSupplier live){
        return open(player,stack,FieldPacks.capacity(stack)/9,live,()->{},true);
    }

    static boolean open(ServerPlayer player, ItemStack stack,int rows,BooleanSupplier active,Runnable dirty){
        return open(player,stack,rows,active,dirty,false);
    }

    private static boolean open(ServerPlayer serverPlayer, ItemStack itemStack, int i, BooleanSupplier booleanSupplier, Runnable runnable, boolean ground) {
        if (serverPlayer.f_36096_ != serverPlayer.f_36095_) {
            return false;
        } else {
            Optional optional = PackGridSession.open(itemStack, i, booleanSupplier, runnable, GridPackMenu::size);
            if (optional.isEmpty()) {
                return false;
            } else {
                NetworkHooks.openScreen(
                    serverPlayer,
                    new SimpleMenuProvider((k, inventory, player) -> new GridPackMenu(k, inventory, i, (PackGridSession)optional.get()), ground?Component.m_237113_(GROUND_TITLE):itemStack.m_41786_()),
                    friendlyByteBuf -> friendlyByteBuf.writeByte(i)
                );
                return true;
            }
        }
    }

    private GridPackMenu(int i, Inventory inventory, int j, PackGridSession packGridSession) {
        super(TYPE.get(), i);
        this.rows = j;
        this.inventory = inventory;
        this.session = packGridSession;
        this.mirror = new SimpleContainer(j * 9);
        this.positions = new SimpleContainerData(j * 9 + 1);

        for (int k = 0; k < j * 9; k++) {
            this.m_38897_(new Slot(this.mirror, k, -4096, -4096));
        }

        for (int l = 0; l < 36; l++) {
            this.m_38897_(new Slot(inventory, l, -4096, -4096));
        }

        this.m_38884_(this.positions);
        if (packGridSession != null) {
            this.refresh();
            this.snapshotInventory();
        }
    }

    static PackGridRules.Size size(ItemStack itemStack) {
        if (dev.shootermode.survival.SealedRecoveryBackpack.is(itemStack)) return new PackGridRules.Size(2, 2);
        return FieldLoadout.gun(itemStack) ? FieldLoadout.gunSize(itemStack) : legacySize(itemStack);
    }

    static PackGridRules.Size legacySize(ItemStack itemStack) {
        Item item = itemStack.m_41720_();
        if (item instanceof ArmorItem armorItem && armorItem.m_40402_() == EquipmentSlot.CHEST) {
            return new PackGridRules.Size(2, 2);
        } else {
            return !(item instanceof ArmorItem)
                    && !(item instanceof ShieldItem)
                    && !(item instanceof BowItem)
                    && !(item instanceof CrossbowItem)
                    && !(item instanceof DiggerItem)
                    && !(item instanceof SwordItem)
                ? new PackGridRules.Size(1, 1)
                : new PackGridRules.Size(1, 2);
        }
    }

    public int rows() {
        return this.rows;
    }

    public int packedCells() {
        return this.rows * 9;
    }

    public int revision() {
        return this.positions.m_6413_(this.packedCells());
    }

    public int position(int i) {
        return this.positions.m_6413_(i) - 1;
    }

    public ItemStack inPack(int i) {
        return this.m_38853_(i).m_7993_();
    }

    public ItemStack inInventory(int i) {
        return this.m_38853_(this.packedCells() + i).m_7993_();
    }

    // The existing menu word has two width bits. Only a horizontal long item can
    // exceed four. Resolve the last column from the synchronized stack, not a new packet.
    public int span(int slot) {
        int position = position(slot);
        int width = 1 + ((position >> 7) & 3);
        return width == 4 && (position & 64) == 0 ? Math.max(width, size(inPack(slot)).width()) : width;
    }

    /** Local preview and op 1 use the same existing destination rules. */
    public boolean canTakeFromPack(int src, int dst, boolean turned) {
        if (src < 0 || src >= packedCells() || dst < 0 || dst >= 36) return false;
        ItemStack stack = session == null ? inPack(src) : session.item(src);
        if (stack.m_41619_() || !FieldLoadout.accepts(dst, stack)) return false;
        Slot to = this.m_38853_(packedCells() + dst);
        ItemStack target = to.m_7993_();
        if (target.m_41619_())
            return !BoardMenu.grid(dst) || FieldGrid.fits(inventory, stack, dst, turned, -1);
        // A merge changes the count at the existing anchor, never its footprint.
        return to.m_6659_() && to.m_5857_(stack)
            && PackGridSession.mergeAmount(stack, target, to.m_5866_(stack)) > 0
            && (!BoardMenu.grid(dst) || FieldGrid.fits(inventory, stack, dst, false, dst));
    }

    private boolean take(int src, int dst, boolean turned) {
        if (!canTakeFromPack(src, dst, turned)) return false;
        Slot to = this.m_38853_(packedCells() + dst);
        if (!to.m_7993_().m_41619_()) return session.mergeInto(inventory, src, to);
        return session.withdraw(inventory, src, dst, BoardMenu.grid(dst) && turned);
    }

    /** Local preview and authoritative op 3 share the normal slot and field-footprint rules. */
    public boolean canMovePersonal(int src, int dst, boolean turned) {
        if (src < 0 || src >= 36 || dst < 0 || dst >= 36 || !this.m_142621_().m_41619_()) return false;
        Slot from = this.m_38853_(this.packedCells() + src);
        Slot to = this.m_38853_(this.packedCells() + dst);
        if (from.f_40218_ != this.inventory || to.f_40218_ != this.inventory
                || from.m_150661_() != src || to.m_150661_() != dst
                || !from.m_6659_() || !to.m_6659_() || !from.m_8010_(this.inventory.f_35978_)) return false;
        ItemStack stack = from.m_7993_(), target = to.m_7993_();
        if (stack.m_41619_() || !FieldLoadout.accepts(dst, stack) || !to.m_5857_(stack)) return false;

        if (src == dst && (!BoardMenu.grid(dst) || FieldGrid.turned(stack) == turned
                || FieldGrid.width(stack, false) == FieldGrid.height(stack, false))) return false;
        if (src != dst && !target.m_41619_()) {
            return stack.m_41741_() > 1 && ItemStack.m_150942_(stack, target)
                && target.m_41613_() < to.m_5866_(stack);
        }
        return stack.m_41613_() <= to.m_5866_(stack)
            && (!BoardMenu.grid(dst) || FieldGrid.fits(this.inventory, stack, dst, turned, src));
    }

    private boolean movePersonal(int src, int dst, boolean turned) {
        if (!canMovePersonal(src, dst, turned)) return false;
        Slot from = this.m_38853_(this.packedCells() + src);
        Slot to = this.m_38853_(this.packedCells() + dst);
        ItemStack stack = from.m_7993_(), target = to.m_7993_();
        if (src != dst && !target.m_41619_()) {
            int amount = Math.min(stack.m_41613_(), to.m_5866_(stack) - target.m_41613_());
            return BoardTransfer.transfer(from, stack.m_255036_(stack.m_41613_() - amount),
                to, target.m_255036_(target.m_41613_() + amount));
        }
        return BoardTransfer.transfer(from, ItemStack.f_41583_, to,
            FieldGrid.copyTurn(stack, BoardMenu.grid(dst) && turned));
    }

    private void refresh() {
        for (int i = 0; i < this.packedCells(); i++) {
            this.mirror.m_6836_(i, this.session.item(i));
            this.positions.m_8050_(i, 0);
        }

        for (PackGridRules.Entry entry : this.session.entries()) {
            int j = (int)entry.id().getLeastSignificantBits() - 1;
            PackGridRules.Size size = entry.footprint();
            this.positions.m_8050_(j, 1 + entry.column() + 9 * entry.row() + (entry.rotated() ? 64 : 0) + 128 * (Math.min(4, size.width()) - 1) + 512 * (size.height() - 1));
        }
    }

    private void snapshotInventory() {
        for (int i = 0; i < 36; i++) {
            this.seenInventory[i] = this.inventory.m_8020_(i).m_41777_();
        }
    }

    private boolean inventoryChanged() {
        for (int i = 0; i < 36; i++) {
            if (!ItemStack.m_41728_(this.seenInventory[i], this.inventory.m_8020_(i))) {
                return true;
            }
        }

        return false;
    }

    private void updateRevision() {
        this.positions.m_8050_(this.packedCells(), (this.revision() + 1) % 30001);
    }

    @Override
    public void m_38946_() {
        if (this.session != null && this.inventoryChanged()) {
            this.snapshotInventory();
            this.updateRevision();
        }

        super.m_38946_();
    }

    public void action(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (serverPlayer == this.inventory.f_35978_ && serverPlayer.f_36096_ == this && this.m_6875_(serverPlayer) && this.session != null) {
            if (this.inventoryChanged()) {
                this.m_38946_();
            } else {
                int i = integer(jsonObject, "id", 0, 100);
                int j = integer(jsonObject, "rev", 0, 30000);
                int k = integer(jsonObject, "op", 0, 3);
                int l = integer(jsonObject, "src", 0, 35);
                int m = integer(jsonObject, "dst", 0, 35);
                int n = integer(jsonObject, "rot", 0, 1);
                if (i == this.f_38840_ && j == this.revision() && k >= 0 && l >= 0 && m >= 0 && n >= 0) {
                    boolean bl = switch (k) {
                        case 0 -> m < this.packedCells() && this.session.deposit(this.inventory, l, m % 9, m / 9, n == 1);
                        case 1 -> this.take(l, m, n == 1);
                        case 2 -> m < this.packedCells() && this.session.move(l, m % 9, m / 9, n == 1);
                        case 3 -> this.movePersonal(l, m, n == 1);
                        default -> false;
                    };
                    if (bl) {
                        this.snapshotInventory();
                        this.updateRevision();
                        this.refresh();
                        this.m_38946_();
                    } else {
                        serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.pack.no_space"), true);
                    }
                }
            }
        }
    }

    private static int integer(JsonObject jsonObject, String string, int i, int j) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            String string1 = jsonElement.getAsString();
            if (string1.length() <= 5 && string1.matches("[0-9]+")) {
                int k = Integer.parseInt(string1);
                return k >= i && k <= j ? k : -1;
            } else {
                return -1;
            }
        } else {
            return -1;
        }
    }

    @Override
    public boolean m_6875_(Player player) {
        return player.m_6084_() && (this.session == null || this.session.live());
    }

    @Override
    public ItemStack m_7648_(Player player, int i) {
        return ItemStack.f_41583_;
    }

    @Override
    public void m_150399_(int i, int j, ClickType clickType, Player player) {
    }

    @Override
    public void m_6877_(Player player) {
        if (this.session != null) {
            this.session.close();
        }

        super.m_6877_(player);
    }
}
