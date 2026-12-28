package cv.rootsunnylab.rsclient;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** 3D beam and floating name tag for each waypoint. */
public final class WaypointRenderer {
    private static final double MAX_DRAW = 48;

    private WaypointRenderer() {}

    public static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!RSClient.config.waypoints || mc.world == null || mc.player == null || mc.options.hudHidden) return;

        Vec3d cam = context.camera().getPos();
        MatrixStack matrices = context.matrixStack() != null ? context.matrixStack() : new MatrixStack();
        VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        String dimension = Waypoints.dimension(mc);

        for (Waypoints.Point p : Waypoints.current(mc)) {
            if (!p.visible || !dimension.equals(p.dimension)) continue;
            double dx = p.x - cam.x;
            double dy = p.y - cam.y;
            double dz = p.z - cam.z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // far points are drawn closer, in the same direction
            double beamScale = flat > MAX_DRAW ? MAX_DRAW / flat : 1;

            if (flat > 2) {
                matrices.push();
                matrices.translate(dx * beamScale, dy, dz * beamScale);
                beam(matrices.peek().getPositionMatrix(), buffers.getBuffer(RenderLayer.getDebugQuads()), p.color);
                matrices.pop();
            }

            double labelScale = distance > MAX_DRAW ? MAX_DRAW / distance : 1;
            double shown = Math.min(distance, MAX_DRAW);
            matrices.push();
            matrices.translate(dx * labelScale, (dy + 2.2) * labelScale, dz * labelScale);
            matrices.multiply(context.camera().getRotation());
            float size = (float) (0.045 * Math.max(1, shown / 10));
            matrices.scale(size, -size, size);
            label(mc.textRenderer, matrices.peek().getPositionMatrix(), buffers,
                    p.name, (int) Math.round(distance) + "m", p.color);
            matrices.pop();
        }
        buffers.draw();
    }

    private static void label(TextRenderer font, Matrix4f matrix, VertexConsumerProvider buffers,
                              String name, String distance, int color) {
        font.draw(name, -font.getWidth(name) / 2f, -10, 0xFF000000 | color, false, matrix, buffers,
                TextRenderer.TextLayerType.SEE_THROUGH, 0x90000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        font.draw(distance, -font.getWidth(distance) / 2f, 1, 0xFFFFFFFF, false, matrix, buffers,
                TextRenderer.TextLayerType.SEE_THROUGH, 0x90000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }

    /** Two thin translucent walls crossing each other. */
    private static void beam(Matrix4f m, VertexConsumer buffer, int rgb) {
        int color = 0x70000000 | rgb;
        float r = 0.15f;
        float low = -2f;
        float high = 200f;
        buffer.vertex(m, -r, low, 0).color(color);
        buffer.vertex(m, r, low, 0).color(color);
        buffer.vertex(m, r, high, 0).color(color);
        buffer.vertex(m, -r, high, 0).color(color);
        buffer.vertex(m, 0, low, -r).color(color);
        buffer.vertex(m, 0, low, r).color(color);
        buffer.vertex(m, 0, high, r).color(color);
        buffer.vertex(m, 0, high, -r).color(color);
    }
}
