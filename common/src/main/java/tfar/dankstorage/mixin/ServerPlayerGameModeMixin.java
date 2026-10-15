package tfar.dankstorage.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import tfar.dankstorage.inventory.DankInventory;
import tfar.dankstorage.item.DankItem;
import tfar.dankstorage.utils.TopStack;

@Mixin(ServerPlayerGameMode.class)
public class ServerPlayerGameModeMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Redirect(method = "useItem",at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void dontDeleteDank(ServerPlayer instance, InteractionHand interactionHand, ItemStack stack) {
        ItemStack heldStack = instance.getItemInHand(interactionHand);
        if (heldStack.getItem() instanceof DankItem && !ItemStack.isSameItemSameComponents(stack, heldStack)
                && DankItem.isConstruction(heldStack)) {
            TopStack topStack = DankItem.getTopStack(heldStack);
            if (topStack != null) {
                DankInventory dankInventory = DankItem.getInventoryFrom(heldStack,instance.level().getServer());
                if (dankInventory != null) {
                    dankInventory.setTopStack(stack);
                }
                return;
            }
        }
        instance.setItemInHand(interactionHand, stack);
    }
}
