package multicommand.mixin;

import multicommand.MultiCommand;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @ModifyVariable(method = "insertText", at = @At("HEAD"), argsOnly = true)
    private String multicommand$keepNewlines(String text) {
        if ((Object) this != MultiCommand.chatBox) return text;
        return text.replace("\r\n", "\n").replace("\r", "\n").replace("\n", MultiCommand.BREAK);
    }
}
