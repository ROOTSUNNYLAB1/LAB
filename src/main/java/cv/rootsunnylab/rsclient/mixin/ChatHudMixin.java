package cv.rootsunnylab.rsclient.mixin;

import cv.rootsunnylab.rsclient.ChatHeads;
import cv.rootsunnylab.rsclient.RSClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), argsOnly = true)
    private Text rsclient$time(Text message) {
        if (RSClient.config == null || !RSClient.config.chatTime) return message;
        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        return Text.empty().append(Text.literal("[" + now + "] ").formatted(Formatting.GRAY)).append(message);
    }

    @ModifyConstant(method = {
            "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V",
            "addVisibleMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V"},
            constant = @org.spongepowered.asm.mixin.injection.Constant(intValue = 100))
    private int rsclient$history(int limit) {
        return RSClient.config != null && RSClient.config.chatHistory ? 2000 : limit;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)I"))
    private int rsclient$head(DrawContext ctx, TextRenderer font, OrderedText line, int x, int y, int color) {
        return ChatHeads.draw(ctx, font, line, x, y, color);
    }
}
