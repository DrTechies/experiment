package potato.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody lifts bedrock outside creative. */
@Mixin(ItemEntity.class)
public class PickupMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void strawberry$tooHeavy(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!player.isCreative()
                && BuiltInRegistries.ITEM.getKey(self.getItem().getItem()).getPath().equals("bedrock")) ci.cancel();
    }
}
