package cv.rootsunnylab.rsclient;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Draws the sender's face right before their name in a chat line. */
public final class ChatHeads {
    private record Glyph(Style style, int codePoint) {}

    private record Head(OrderedText before, OrderedText after, SkinTextures skin) {}

    private static final Map<OrderedText, Optional<Head>> CACHE = new WeakHashMap<>();

    private ChatHeads() {}

    public static int draw(DrawContext ctx, TextRenderer font, OrderedText line, int x, int y, int color) {
        Head head = RSClient.config != null && RSClient.config.chatHeads
                ? CACHE.computeIfAbsent(line, ChatHeads::find).orElse(null) : null;
        if (head == null) return ctx.drawTextWithShadow(font, line, x, y, color);

        int at = x + font.getWidth(head.before());
        ctx.drawTextWithShadow(font, head.before(), x, y, color);
        float alpha = (color >>> 24) / 255f;
        RenderSystem.enableBlend();
        ctx.setShaderColor(1f, 1f, 1f, alpha);
        PlayerSkinDrawer.draw(ctx, head.skin(), at, y, 8);
        ctx.setShaderColor(1f, 1f, 1f, 1f);
        return ctx.drawTextWithShadow(font, head.after(), at + 10, y, color);
    }

    private static Optional<Head> find(OrderedText line) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return Optional.empty();
        List<Glyph> glyphs = new ArrayList<>();
        StringBuilder plain = new StringBuilder();
        line.accept((index, style, codePoint) -> {
            glyphs.add(new Glyph(style, codePoint));
            plain.append(codePoint < 0x10000 ? (char) codePoint : '?');
            return true;
        });

        // the name sits near the start: "<name> hi", "[Rank] name: hi", "name joined"
        int best = Integer.MAX_VALUE;
        PlayerListEntry sender = null;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().getName();
            if (name.isEmpty()) continue;
            for (int i = plain.indexOf(name); i >= 0 && i < 48; i = plain.indexOf(name, i + 1)) {
                if (isWord(plain, i - 1) || isWord(plain, i + name.length())) continue;
                if (i < best) {
                    best = i;
                    sender = entry;
                }
                break;
            }
        }
        if (sender == null) return Optional.empty();

        SkinTextures skin = sender.getSkinTextures();
        if (mc.player != null && sender.getProfile().getId().equals(mc.player.getUuid())) {
            skin = mc.player.getSkinTextures();
        }
        // keep an opening bracket together with the name: head, then <name>
        int split = best > 0 && plain.charAt(best - 1) == '<' ? best - 1 : best;
        return Optional.of(new Head(slice(glyphs, 0, split), slice(glyphs, split, glyphs.size()), skin));
    }

    private static boolean isWord(CharSequence text, int i) {
        if (i < 0 || i >= text.length()) return false;
        char c = text.charAt(i);
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static OrderedText slice(List<Glyph> glyphs, int from, int to) {
        return visitor -> {
            for (int i = from; i < to; i++) {
                if (!visitor.accept(i - from, glyphs.get(i).style(), glyphs.get(i).codePoint())) return false;
            }
            return true;
        };
    }
}
