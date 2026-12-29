package multicommand.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import multicommand.MultiCommand;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Shadow protected EditBox input;

    @Inject(method = "init", at = @At("TAIL"))
    private void multicommand$longInput(CallbackInfo ci) {
        MultiCommand.chatBox = input;
        input.setMaxLength(100_000);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void multicommand$shiftEnter(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (event.key() == InputConstants.KEY_RETURN && event.hasShiftDown()) {
            input.insertText("\n");
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
    private void multicommand$submit(String text, boolean addToHistory, CallbackInfo ci) {
        if (MultiCommand.submit(text)) ci.cancel();
    }
}
