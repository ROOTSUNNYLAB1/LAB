package cv.rootsunnylab.rsclient.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(ChatHud.class)
public interface ChatHudAccessor {
    @Accessor("visibleMessages")
    List<ChatHudLine.Visible> rsclient$lines();

    @Invoker("toChatLineX")
    double rsclient$lineX(double x);

    @Invoker("toChatLineY")
    double rsclient$lineY(double y);

    @Invoker("getMessageLineIndex")
    int rsclient$lineIndex(double x, double y);
}
