package cv.rootsunnylab.rsclient.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Right click a chat message to copy it. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void rsclient$copy(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 1) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        ChatHudAccessor chat = (ChatHudAccessor) mc.inGameHud.getChatHud();
        int index = chat.rsclient$lineIndex(chat.rsclient$lineX(mouseX), chat.rsclient$lineY(mouseY));
        List<ChatHudLine.Visible> lines = chat.rsclient$lines();
        if (index < 0 || index >= lines.size()) return;

        // newest line is first; a message ends on its "end of entry" line
        int last = index;
        while (last > 0 && !lines.get(last).endOfEntry()) last--;
        int first = last;
        while (first + 1 < lines.size() && !lines.get(first + 1).endOfEntry()) first++;

        StringBuilder text = new StringBuilder();
        for (int i = first; i >= last; i--) {
            if (i != first) text.append(' ');
            lines.get(i).content().accept((at, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
        }
        mc.keyboard.setClipboard(text.toString());
        SystemToast.show(mc.getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION,
                Text.literal("RS Client"), Text.literal("Message copied"));
        cir.setReturnValue(true);
    }
}
