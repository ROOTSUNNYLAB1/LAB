package cv.rootsunnylab.rsclient.hud;

import cv.rootsunnylab.rsclient.ArmorCheck;
import cv.rootsunnylab.rsclient.RSClient;
import cv.rootsunnylab.rsclient.gui.Anim;
import cv.rootsunnylab.rsclient.gui.HudEditorScreen;
import cv.rootsunnylab.rsclient.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public final class Hud {
    private Hud() {}

    private static long shownAt;
    private static Object world;

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("hh:mm a");

    public static final List<HudElement> ELEMENTS = List.of(
            chip("fps", () -> RSClient.config.fpsHud, 6, mc -> mc.getCurrentFps() + " FPS"),
            chip("cps", () -> RSClient.config.cpsHud, 24, mc -> Cps.LEFT.get() + " | " + Cps.RIGHT.get() + " CPS"),
            chip("coords", () -> RSClient.config.coordsHud, 42, Hud::coords),
            chip("ping", () -> RSClient.config.pingHud, 60, Hud::ping),
            new Keystrokes(),
            new Armor(),
            right("clock", () -> RSClient.config.clockHud, 42, mc -> LocalTime.now().format(CLOCK)),
            right("ram", () -> RSClient.config.ramHud, 60, mc -> ram()),
            right("server", () -> RSClient.config.serverHud, 78, mc -> mc.getCurrentServerEntry() != null
                    ? mc.getCurrentServerEntry().address : "Singleplayer"),
            new Effects(),
            new ArmorAlert(),
            new NowPlaying());


    private static String ram() {
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / 1048576;
        return "RAM " + used + " / " + rt.maxMemory() / 1048576 + " MB";
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()
                || mc.currentScreen instanceof HudEditorScreen) return;
        if (mc.world != world) {
            world = mc.world;
            shownAt = Util.getMeasuringTimeMs();
        }
        int width = ctx.getScaledWindowWidth();
        int index = 0;
        for (HudElement element : ELEMENTS) {
            if (!element.enabled()) continue;
            int x = element.x(mc, width);
            float in = Anim.intro(shownAt, 300 + index++ * 70, 450);
            if (in <= 0f) continue;
            int hidden = x < width / 2 ? -(x + element.boxWidth(mc)) : width - x;
            element.render(ctx, mc, x + Math.round((1f - in) * hidden), element.y(mc, ctx.getScaledWindowHeight()));
        }
    }

    private static String coords(MinecraftClient mc) {
        if (mc.player == null) return "XYZ 0 64 0  NORTH";
        return String.format("XYZ %d %d %d  %s", mc.player.getBlockX(), mc.player.getBlockY(),
                mc.player.getBlockZ(), mc.player.getHorizontalFacing().asString().toUpperCase());
    }

    private static String ping(MinecraftClient mc) {
        if (mc.player == null || mc.getNetworkHandler() == null) return "0 ms";
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? "0 ms" : entry.getLatency() + " ms";
    }

    private static HudElement chip(String id, BooleanSupplier enabled, int defaultY,
                                   Function<MinecraftClient, String> text) {
        return new HudElement(id) {
            @Override
            public boolean enabled() {
                return enabled.getAsBoolean();
            }

            @Override
            public int width(MinecraftClient mc) {
                return mc.textRenderer.getWidth(text.apply(mc)) + 12;
            }

            @Override
            public int height(MinecraftClient mc) {
                return 15;
            }

            @Override
            public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
                ctx.fill(x, y, x + width(mc), y + 15, Theme.PANEL);
                ctx.drawTextWithShadow(mc.textRenderer, text.apply(mc), x + 6, y + 4, Theme.TEXT);
            }

            @Override
            protected int defaultX(MinecraftClient mc, int screenWidth) {
                return 6;
            }

            @Override
            protected int defaultY(MinecraftClient mc, int screenHeight) {
                return defaultY;
            }
        };
    }

    /** Same as a chip, but starts on the right edge. */
    private static HudElement right(String id, BooleanSupplier enabled, int defaultY,
                                    Function<MinecraftClient, String> text) {
        HudElement base = chip(id, enabled, defaultY, text);
        return new HudElement(id) {
            @Override
            public boolean enabled() {
                return base.enabled();
            }

            @Override
            public int width(MinecraftClient mc) {
                return base.width(mc);
            }

            @Override
            public int height(MinecraftClient mc) {
                return base.height(mc);
            }

            @Override
            public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
                base.draw(ctx, mc, x, y);
            }

            @Override
            protected int defaultX(MinecraftClient mc, int screenWidth) {
                return screenWidth - boxWidth(mc) - 6;
            }

            @Override
            protected int defaultY(MinecraftClient mc, int screenHeight) {
                return defaultY;
            }
        };
    }

    private static final class Effects extends HudElement {
        Effects() {
            super("effects");
        }

        private static List<String> lines(MinecraftClient mc) {
            List<String> lines = new ArrayList<>();
            if (mc.player != null) {
                for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
                    int level = effect.getAmplifier() + 1;
                    int seconds = effect.getDuration() / 20;
                    String time = effect.isInfinite() ? "inf"
                            : String.format("%d:%02d", seconds / 60, seconds % 60);
                    lines.add(effect.getEffectType().value().getName().getString()
                            + (level > 1 ? " " + level : "") + "  " + time);
                }
            }
            if (lines.isEmpty() && mc.currentScreen instanceof HudEditorScreen) lines.add("Effects  0:00");
            return lines;
        }

        @Override
        public boolean enabled() {
            return RSClient.config.effectsHud;
        }

        @Override
        public int width(MinecraftClient mc) {
            return lines(mc).stream().mapToInt(l -> mc.textRenderer.getWidth(l)).max().orElse(60) + 12;
        }

        @Override
        public int height(MinecraftClient mc) {
            return Math.max(1, lines(mc).size()) * 15;
        }

        @Override
        public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
            int row = y;
            int w = width(mc);
            for (String line : lines(mc)) {
                ctx.fill(x, row, x + w, row + 14, Theme.PANEL);
                ctx.drawTextWithShadow(mc.textRenderer, line, x + 6, row + 3, Theme.TEXT);
                row += 15;
            }
        }

        @Override
        protected int defaultX(MinecraftClient mc, int screenWidth) {
            return screenWidth - boxWidth(mc) - 6;
        }

        @Override
        protected int defaultY(MinecraftClient mc, int screenHeight) {
            return screenHeight / 2 + 40;
        }
    }

    private static final class ArmorAlert extends HudElement {
        private static final String TEXT = "Armor about to break!";

        ArmorAlert() {
            super("alert");
        }

        @Override
        public boolean enabled() {
            return RSClient.config.armorAlert;
        }

        @Override
        public int width(MinecraftClient mc) {
            return mc.textRenderer.getWidth(TEXT) + 32;
        }

        @Override
        public int height(MinecraftClient mc) {
            return 20;
        }

        @Override
        public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
            ItemStack worst = mc.player == null ? null : ArmorCheck.lowest(mc.player);
            if (worst == null && !(mc.currentScreen instanceof HudEditorScreen)) return;
            ctx.fill(x, y, x + width(mc), y + 20, 0xE0401818);
            if (worst != null) ctx.drawItem(worst, x + 3, y + 2);
            ctx.drawTextWithShadow(mc.textRenderer, TEXT, x + 25, y + 6, 0xFFFFD0D0);
        }

        @Override
        protected int defaultX(MinecraftClient mc, int screenWidth) {
            return (screenWidth - boxWidth(mc)) / 2;
        }

        @Override
        protected int defaultY(MinecraftClient mc, int screenHeight) {
            return screenHeight - 82;
        }
    }

    private static final class Keystrokes extends HudElement {
        private static final Map<String, Anim.Smooth> PRESS = new HashMap<>();

        Keystrokes() {
            super("keys");
        }

        @Override
        public boolean enabled() {
            return RSClient.config.keystrokes;
        }

        @Override
        public int width(MinecraftClient mc) {
            return 58;
        }

        @Override
        public int height(MinecraftClient mc) {
            return 58;
        }

        @Override
        public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
            key(ctx, mc, mc.options.forwardKey, "W", x + 20, y, 18);
            key(ctx, mc, mc.options.leftKey, "A", x, y + 20, 18);
            key(ctx, mc, mc.options.backKey, "S", x + 20, y + 20, 18);
            key(ctx, mc, mc.options.rightKey, "D", x + 40, y + 20, 18);
            key(ctx, mc, mc.options.attackKey, "LMB", x, y + 40, 28);
            key(ctx, mc, mc.options.useKey, "RMB", x + 30, y + 40, 28);
        }

        private static void key(DrawContext ctx, MinecraftClient mc, KeyBinding bind, String label,
                                int x, int y, int w) {
            boolean down = bind.isPressed();
            float press = PRESS.computeIfAbsent(label, k -> new Anim.Smooth()).to(down ? 1f : 0f);
            ctx.fill(x, y, x + w, y + 18, Theme.PANEL);
            ctx.fill(x, y, x + w, y + 18, Anim.fade(Theme.ACCENT, press));
            ctx.drawText(mc.textRenderer, label, x + (w - mc.textRenderer.getWidth(label)) / 2, y + 5,
                    press > 0.5f ? 0xFF000000 : Theme.TEXT, false);
        }

        @Override
        protected int defaultX(MinecraftClient mc, int screenWidth) {
            return 6;
        }

        @Override
        protected int defaultY(MinecraftClient mc, int screenHeight) {
            return 82;
        }
    }

    private static final class Armor extends HudElement {
        Armor() {
            super("armor");
        }

        @Override
        public boolean enabled() {
            return RSClient.config.armorHud;
        }

        @Override
        public int width(MinecraftClient mc) {
            return 18;
        }

        @Override
        public int height(MinecraftClient mc) {
            return 72;
        }

        @Override
        public void draw(DrawContext ctx, MinecraftClient mc, int x, int y) {
            if (mc.player == null) return;
            int row = y;
            for (int slot = 3; slot >= 0; slot--) {
                ItemStack stack = mc.player.getInventory().armor.get(slot);
                if (stack.isEmpty()) continue;
                ctx.drawItem(stack, x + 1, row + 1);
                ctx.drawItemInSlot(mc.textRenderer, stack, x + 1, row + 1);
                row += 18;
            }
        }

        @Override
        protected int defaultX(MinecraftClient mc, int screenWidth) {
            return screenWidth - 24;
        }

        @Override
        protected int defaultY(MinecraftClient mc, int screenHeight) {
            return screenHeight / 2 - 36;
        }
    }
}
