package tfar.dankstorage.inventory;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.jetbrains.annotations.Nullable;
import tfar.dankstorage.DankStorage;
import tfar.dankstorage.ModTags;
import tfar.dankstorage.item.DankItem;
import tfar.dankstorage.platform.Services;
import tfar.dankstorage.transferapi.IItemResource;
import tfar.dankstorage.utils.CommonUtils;
import tfar.dankstorage.utils.DankStats;
import tfar.dankstorage.utils.SerializationHelper;
import tfar.dankstorage.utils.TopStack;
import tfar.dankstorage.world.DankSavedData;

import java.util.*;
import java.util.stream.IntStream;

public interface DankInventory extends ContainerData {

    String GHOST = "GhostItems";


    int TXT_COLOR = 0;
    int FREQ_LOCK = 1;
    int SORTING_TYPE = 2;
    int AUTO_SORT = 3;
    int DATA_SLOTS = 4;

    static DankInventory createDummy(DankStats dankStats) {
        return Services.PLATFORM.createInventory(dankStats, null);
    }

    void setSortingType(SortingType sortingType);

    SortingType getSortingType();

    default ItemStack getGhostItem(int slot) {
        if (inBounds(slot)) {
            return getGhostItems().get(slot);
        } else {
            warnOutOfBounds(slot);
            return ItemStack.EMPTY;
        }
    }

    boolean frequencyLocked();

    void setFrequencyLocked(boolean frequencyLocked);

    int getTextColor();

    void setTextColor(int color);

    void toggleFrequencyLock();

    boolean isAutoSort();

    void setAutoSort(boolean autoSort);

    default void setItemDank(int slot, ItemStack stack) {
        if (inBounds(slot)) {
            getStacks().set(slot, stack);
        } else {
            warnOutOfBounds(slot);
        }
    }

    default boolean inBounds(int index) {
        return index >= 0 && index < slotCount();
    }

    default void warnOutOfBounds(int slot) {
        DankStorage.LOG.warn("Index out of bounds accessed, {} in size {}", slot, slotCount());
    }

    default ItemStack getItemDank(int slot) {
        if (inBounds(slot)) {
            return getStacks().get(slot);
        } else {
            warnOutOfBounds(slot);
            return ItemStack.EMPTY;
        }
    }

    default boolean canPlaceItem(int slot, ItemStack stack) {
        if (!inBounds(slot)) return false;
        boolean checkGhostItem = !hasGhostItem(slot) || getGhostItem(slot).getItem() == stack.getItem();
        return !stack.is(ModTags.BLACKLISTED_STORAGE)
                && checkGhostItem;
    }

    default boolean canPlaceResource(int slot, IItemResource resource) {
        return canPlaceItem(slot, resource.toStack());
    }

    default void setGhostItem(int slot, ItemStack stack) {
        if (inBounds(slot)) {
            getGhostItems().set(slot, stack);
        } else {
            warnOutOfBounds(slot);
        }
    }

    NonNullList<ItemStack> getStacks();

    NonNullList<ItemStack> getGhostItems();

    //avoid name conflict
    void setDankStacks(NonNullList<ItemStack> stacks);

    void setGhostStacks(NonNullList<ItemStack> stacks);

    @Override
    default int get(int slot) {
        return switch (slot) {
            case TXT_COLOR -> getTextColor();
            case FREQ_LOCK -> frequencyLocked() ? 1 : 0;
            case SORTING_TYPE -> getSortingType().ordinal();
            case AUTO_SORT -> isAutoSort() ? 1 : 0;
            default -> AbstractContainerMenu.SLOT_CLICKED_OUTSIDE;
        };
    }

    @Override
    default void set(int slot, int value) {
        switch (slot) {
            case TXT_COLOR -> setTextColor(value);

            case FREQ_LOCK -> setFrequencyLocked(value != 0);
            case SORTING_TYPE -> setSortingType(SortingType.values()[value]);
            case AUTO_SORT -> setAutoSort(value != 0);
        }
        setDirty(false);
    }

    //0 is the id, 1 is text color, and 2 is frequency lock
    @Override
    default int getCount() {
        return DATA_SLOTS;
    }


    default ItemStack insertStack(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        } else if (!this.canPlaceItem(slot, stack)) {
            return stack;
        } else {
            // this.validateSlotIndex(slot);
            ItemStack existing = this.getStacks().get(slot);
            int limit = this.getMaxStackSizeSensitive(stack);
            if (!existing.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(stack, existing)) {
                    return stack;
                }

                limit -= existing.getCount();
            }

            if (limit <= 0) {
                return stack;
            } else {
                boolean reachedLimit = stack.getCount() > limit;
                if (!simulate) {
                    if (existing.isEmpty()) {
                        this.getStacks().set(slot, reachedLimit ? stack.copyWithCount(limit) : stack);
                    } else {
                        existing.grow(reachedLimit ? limit : stack.getCount());
                    }
                    setDirty(true);
                    //this.onContentsChanged(slot);
                }

                return reachedLimit ? stack.copyWithCount(stack.getCount() - limit) : ItemStack.EMPTY;
            }
        }
    }

    //ItemStack extractStackTarget(int amount, boolean simulate, ItemStack target);

    default ItemStack insertStackGeneral(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = stack.copy();
        for (int i = 0; i < slotCount(); i++) {
            remainder = insertStack(i, remainder, simulate);
            if (remainder.isEmpty()) {
                break;
            }
        }
        return remainder;
    }

    default int getMaxStackSizeSensitive(ItemStack stack) {
        return stack.is(ModTags.UNSTACKABLE) ? 1 : getMaxStackSizeDank();
    }

    default int getMaxStackSizeSensitive(IItemResource resource) {
        return getMaxStackSizeSensitive(resource.toStack());
    }


    default void sort() {
        List<ItemStack> gathered = new ArrayList<>();
        Set<ItemStack> lockedItems = new HashSet<>();

        NonNullList<ItemStack> ghostItems = this.getGhostItems();
        NonNullList<ItemStack> items = this.getStacks();

        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            ItemStack ghost = ghostItems.get(i);
            if (!stack.isEmpty()) {
                CommonUtils.merge(gathered, stack.copy());
                boolean unique = true;
                for (ItemStack stack1 : lockedItems) {
                    if (ItemStack.isSameItemSameComponents(stack1, stack)) {
                        unique = false;
                        break;
                    }
                }
                if (unique && !ghost.isEmpty()) {
                    lockedItems.add(stack.copyWithCount(1));
                }
            }
        }

        gathered.sort(getSortingType().comparator);
        items.clear();
        ghostItems.clear();
        //split up the gathered and add them to the slot
        int slotId = 0;

        for (int i = 0; i < gathered.size(); i++) {
            ItemStack stack = gathered.get(i);
            int count = stack.getCount();

            int tankSize = getMaxStackSizeDank();

            if (count > tankSize) {
                int fullStacks = count / tankSize;
                int partialStack = count - fullStacks * tankSize;

                for (int j = 0; j < fullStacks; j++) {
                    items.set(slotId, stack.copyWithCount(tankSize));

                    if (anyMatch(stack, lockedItems)) {
                        ghostItems.set(slotId, stack.copyWithCount(1));
                    }

                    slotId++;
                }
                if (partialStack > 0) {
                    items.set(slotId, stack.copyWithCount(partialStack));

                    if (anyMatch(stack, lockedItems)) {
                        ghostItems.set(slotId, stack.copyWithCount(1));
                    }

                    slotId++;
                }
            } else {
                items.set(slotId, stack);
                if (anyMatch(stack, lockedItems)) {
                    ghostItems.set(slotId, stack.copyWithCount(1));
                }

                slotId++;
            }
        }
        setDirty(false);
    }

    static boolean anyMatch(ItemStack stack, Set<ItemStack> stacks) {
        for (ItemStack stack1 : stacks) {
            if (ItemStack.isSameItemSameComponents(stack1, stack)) {
                return true;
            }
        }
        return false;
    }

    default void compress(ServerLevel level, @Nullable ServerPlayer player) {
        List<ItemStack> allItems = getUniqueItems();
        List<Pair<ItemStack, ItemStack>> craftingResults = new ArrayList<>();

        for (int i = 0; i < allItems.size(); i++) {
            ItemStack stack = allItems.get(i);
            Pair<ItemStack, ItemStack> result = CommonUtils.getCompressingResult(stack, level);
            craftingResults.add(result);
        }

        for (int i = 0; i < slotCount(); i++) {
            getStacks().set(i, ItemStack.EMPTY);
            getGhostItems().set(i, ItemStack.EMPTY);
        }

        List<ItemStack> leftovers = new ArrayList<>();

        for (Pair<ItemStack, ItemStack> pair : craftingResults) {
            ItemStack stack1 = insertStackGeneral(pair.getFirst(), false);
            ItemStack stack2 = insertStackGeneral(pair.getSecond(), false);
            if (!stack1.isEmpty()) {
                leftovers.add(stack1);
            }
            if (!stack2.isEmpty()) {
                leftovers.add(stack2);
            }
        }

        for (ItemStack remainder : leftovers) {
            if (!remainder.isEmpty()) {
                if (player != null) {
                    player.addItem(remainder);
                    if (!remainder.isEmpty()) {
                        player.drop(remainder, false);
                    }
                }
            }
        }
        sort();
    }

    default CompoundTag save(TagValueOutput output) {

        SerializationHelper.saveAllItems(output, getStacks(), "Items");
        SerializationHelper.saveAllItems(output, getGhostItems(), GHOST);

        CompoundTag nbt = output.buildResult();
        nbt.putBoolean("locked", frequencyLocked());
        nbt.putString("SortingType", getSortingType().name());
        nbt.putBoolean("AutoSort", isAutoSort());
        return nbt;
    }

    default void load(ValueInput input, CompoundTag nbt) {
        SerializationHelper.loadAllItems(input, getStacks(), "Items");
        SerializationHelper.loadAllItems(input, getGhostItems(), GHOST);
        setFrequencyLocked(nbt.getBoolean("locked").orElse(true));

        try {
            if (nbt.contains("SortingType")) setSortingType(SortingType.valueOf(nbt.getString("SortingType")
                    .orElse(SortingType.descending.name())));
        } catch (Exception e) {
        }
        setAutoSort(nbt.getBoolean("AutoSort").orElse(false));
    }


    default int calcRedstone() {
        int numStacks = 0;
        float f = 0F;

        for (int slot = 0; slot < this.slotCount(); slot++) {
            ItemStack stack = this.getItemDank(slot);

            if (!stack.isEmpty()) {
                f += (float) stack.getCount() / (float) this.getMaxStackSizeDank();
                numStacks++;
            }
        }

        f /= this.slotCount();
        return (int) (Math.floor(f * 14F) + (numStacks > 0 ? 1 : 0));
    }

    default boolean noValidSlots() {
        return IntStream.range(0, slotCount())
                .mapToObj(this::getItemDank)
                .allMatch(stack -> stack.isEmpty() || stack.is(ModTags.BLACKLISTED_USAGE));
    }

    default void upgradeTo(DankStats stats) {
        if (isEmpty()) return;
        if (stats.slots > slotCount()) {
            setTo(stats);
        }
    }

    //like upgradeTo, but can go backwards, should only be used by commands
    default void setTo(DankStats stats) {
        NonNullList<ItemStack> newStacks = NonNullList.withSize(stats.slots, ItemStack.EMPTY);
        NonNullList<ItemStack> newGhostStacks = NonNullList.withSize(stats.slots, ItemStack.EMPTY);

        //don't copy nonexistent items
        int oldSlots = slotCount();
        int max = Math.min(oldSlots, stats.slots);
        for (int i = 0; i < max; i++) {
            ItemStack oldStack = getItemDank(i);
            ItemStack oldGhost = getGhostItem(i);
            newStacks.set(i, oldStack);
            newGhostStacks.set(i, oldGhost);
        }

        //caution, will void all current items
        setDankStacks(newStacks);
        setGhostStacks(newGhostStacks);

        getData().setStats(stats);
        setMaxStackSizeDank(stats.stacklimit);
    }


    default boolean hasGhostItem(int slot) {
        return !getGhostItem(slot).isEmpty();
    }

    DankSavedData getData();

    int getMaxStackSizeDank();

    void setMaxStackSizeDank(int capacity);

    default void toggleGhostItem(int slot) {
        boolean loc = hasGhostItem(slot);
        if (loc) {
            setGhostItem(slot, ItemStack.EMPTY);
        } else {
            setGhostItem(slot, getItemDank(slot).copyWithCount(1));
        }
        setDirty(false);
    }

    default int slotCount() {
        return getStacks().size();
    }

    default void setDirty(boolean needsSort) {
        DankSavedData data = getData();
        if (data != null) {
            data.setDirty();
            if (needsSort) {
                if (isAutoSort()) {
                    sort();
                }
            }
        }
    }

    default List<ItemStack> getUniqueItems() {
        List<ItemStack> gathered = new ArrayList<>();
        for (ItemStack stack : getStacks()) {
            if (!stack.isEmpty()) {
                boolean matched = false;
                for (ItemStack itemStack : gathered) {
                    if (ItemStack.isSameItemSameComponents(itemStack, stack)) {
                        itemStack.grow(stack.getCount());
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    gathered.add(stack.copy());
                }
            }
        }
        return gathered;
    }

    default long countItem(ItemStack sel) {
        if (sel.isEmpty()) return 0;
        long amount = getStacks().stream().filter(stack -> ItemStack.isSameItemSameComponents(sel, stack)).mapToLong(ItemStack::getCount).sum();
        return amount;
    }

    default void toggleAutoSort() {
        setAutoSort(!isAutoSort());
        setDirty(false);
    }

    default void clear() {
        for (int i = 0; i < slotCount(); i++) {
            getStacks().set(i, ItemStack.EMPTY);
            getGhostItems().set(i, ItemStack.EMPTY);
        }
    }

    default boolean isEmpty() {
        return getMaxStackSizeDank() == 0;
    }

    default TopStack findTopStack(ItemStack totalSelected) {
        if (totalSelected.isEmpty()) return null;

        for (int i = 0; i < slotCount(); i++) {
            ItemStack stack = getItemDank(i);

            if (ItemStack.isSameItemSameComponents(stack, totalSelected)) {
                return new TopStack(i, stack);
            }
        }
        return null;
    }

    default void setTopStack(ItemStack bag) {
        TopStack topStack = DankItem.getTopStack(bag);
        if (topStack != null) {
            setItemDank(topStack.slot(), topStack.stack());
        }
    }

     Slot createSlot(int index, int xPosition, int yPosition);
}
