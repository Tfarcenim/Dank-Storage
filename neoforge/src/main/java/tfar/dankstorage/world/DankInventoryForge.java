package tfar.dankstorage.world;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;
import tfar.dankstorage.inventory.DankInventory;
import tfar.dankstorage.inventory.SortingType;
import tfar.dankstorage.transferapi.IItemResource;
import tfar.dankstorage.utils.DankStats;

public class DankInventoryForge extends ItemStacksResourceHandler implements DankInventory {

    private SortingType sortingType = SortingType.descending;

    private NonNullList<ItemStack> ghostItems;
    private final DankSavedData data;
    private boolean frequencyLocked = true;
    private int textColor = -1;
    private boolean autoSort = true;
    protected boolean needsSort;
    private int capacity;

    public DankInventoryForge(DankStats stats, DankSavedData data) {
        super(NonNullList.withSize(stats.slots, ItemStack.EMPTY));
        this.ghostItems = NonNullList.withSize(stats.slots, ItemStack.EMPTY);
        capacity = stats.stacklimit;
        this.data = data;
    }

    @Override
    public boolean isAutoSort() {
        return autoSort;
    }

    @Override
    public void setAutoSort(boolean autoSort) {
        this.autoSort = autoSort;
    }

    @Override
    public boolean frequencyLocked() {
        return frequencyLocked;
    }

    @Override
    public void setFrequencyLocked(boolean frequencyLocked) {
        this.frequencyLocked = frequencyLocked;
    }

    @Override
    public void toggleFrequencyLock() {
        frequencyLocked = !frequencyLocked;
    }

    @Override
    public NonNullList<ItemStack> getStacks() {
        return stacks;
    }

    @Override
    public NonNullList<ItemStack> getGhostItems() {
        return ghostItems;
    }

    @Override
    public void setDankStacks(NonNullList<ItemStack> stacks) {
        setStacks(stacks);
    }

    @Override
    public void setGhostStacks(NonNullList<ItemStack> ghostItems) {
        this.ghostItems = ghostItems;
    }

    @Override
    public int getTextColor() {
        return textColor;
    }

    @Override
    public void setTextColor(int textColor) {
        this.textColor = textColor;
    }

    @Override
    public void setSortingType(SortingType sortingType) {
        this.sortingType = sortingType;
    }

    @Override
    public SortingType getSortingType() {
        return sortingType;
    }

    @Override
    public int getMaxStackSizeDank() {
        return capacity;
    }

    @Override
    public void setMaxStackSizeDank(int capacity) {
        this.capacity = capacity;
    }

    @Override
    public DankSavedData getData() {
        return data;
    }

    public static IItemResource convertToCommon(ItemResource resource) {
        return new IItemResource(resource.toStack());
    }

    ////////////neoforge

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        return getMaxStackSizeSensitive(convertToCommon(resource));
    }

    @Override
    public boolean isValid(int i, ItemResource itemResource) {
        return canPlaceResource(i, convertToCommon(itemResource));
    }

    @Override
    public Slot createSlot(int index, int xPosition, int yPosition) {
        return new ResourceHandlerSlot(this,this::set,index,xPosition,yPosition);
    }
}
