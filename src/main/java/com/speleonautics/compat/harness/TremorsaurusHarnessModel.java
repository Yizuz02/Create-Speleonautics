package com.speleonautics.compat.harness;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class TremorsaurusHarnessModel {
    private static final float TEXTURE_WIDTH = 256;
    private static final float TEXTURE_HEIGHT = 128;
    // The adult Tremorsaurus body pivot in the Blockbench project, measured from the floor.
    private static final float BODY_PIVOT_Y = 41;
    private static final List<Quad> QUADS = bakeModel();

    private TremorsaurusHarnessModel() {
    }

    static void render(PoseStack.Pose pose, VertexConsumer consumer, int light) {
        Vector3f normal = new Vector3f();
        for (Quad quad : QUADS) {
            pose.transformNormal(quad.normal, normal);
            for (Vertex vertex : quad.vertices) {
                consumer.addVertex(pose, vertex.position)
                        .setColor(-1)
                        .setUv(vertex.u, vertex.v)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(normal.x, normal.y, normal.z);
            }
        }
    }

    private static List<Quad> bakeModel() {
        List<Quad> quads = new ArrayList<>();
        // Dimensions and six face UVs from the editable harness group in tremorsaurus_harness.bbmodel.
        // The faces below are east, west, up, down, south, north.
        box(quads, -24, 56.5F, -19, 24, 60.5F, 24,
                uv(192, 48, 144, 52), uv(192, 48, 240, 52), uv(240, 43, 192, 0),
                uv(192, 0, 144, 43), uv(192, 48, 240, 52), uv(144, 48, 192, 52));
        box(quads, 7, 56.5F, -24, 24, 60.5F, -19,
                uv(169, 48, 174, 52), uv(192, 48, 197, 52), uv(209, 48, 192, 43),
                uv(161, 43, 144, 48), uv(48, 48, 65, 52), uv(144, 48, 161, 52));
        box(quads, -24, 56.5F, -24, -7, 60.5F, -19,
                uv(198, 48, 203, 52), uv(192, 48, 197, 52), uv(240, 48, 223, 43),
                uv(192, 43, 175, 48), uv(48, 48, 65, 52), uv(175, 48, 192, 52));

        for (float z : new float[]{-19.14645F, -6.14645F, 15.85355F}) {
            support(quads, 14.35355F, z, 45);
            support(quads, 14.64645F, z, -45);
            support(quads, -14.35355F, z, -45);
            support(quads, -14.64645F, z, 45);
        }

        Uv[] strap = {uv(148, 92, 150, 94), uv(148, 92, 150, 94), uv(182, 92, 150, 89),
                uv(214, 89, 182, 92), uv(182, 92, 214, 94), uv(150, 92, 182, 94)};
        box(quads, -16, 24.5F, -19.2F, 16, 26.5F, -16.2F, strap);
        box(quads, -16, 24.5F, -6.2F, 16, 26.5F, -3.2F, strap);
        box(quads, -16, 24.5F, 15.8F, 16, 26.5F, 18.8F, strap);
        box(quads, -16, 54.5F, -19.2F, 16, 56.5F, -16.2F, strap);
        return List.copyOf(quads);
    }

    private static void support(List<Quad> quads, float x, float z, float angle) {
        int u = angle > 0 ? 221 : 218;
        Uv side = uv(u, 52, u + 3, 84);
        // Match Blockbench's thin preview geometry for zero-width cubes.
        Vector3f pivot = new Vector3f(x, 41.5F, z + 1.5F);
        bakeBox(quads, new Vector3f(x, 25.5F, z), new Vector3f(x + 0.001F, 57.5F, z + 3),
                pivot, new Quaternionf().rotationY((float) Math.toRadians(angle)),
                side, side, null, null, uv(226, 68, 228, 97), uv(237, 69, 239, 98));
    }

    private static void box(List<Quad> quads, float x0, float y0, float z0, float x1, float y1, float z1, Uv... faces) {
        bakeBox(quads, new Vector3f(x0, y0, z0), new Vector3f(x1, y1, z1),
                new Vector3f(), new Quaternionf(), faces);
    }

    private static void bakeBox(List<Quad> quads, Vector3f from, Vector3f to, Vector3f pivot, Quaternionf rotation,
            Uv... faces) {
        Vector3f[] corners = new Vector3f[8];
        for (int i = 0; i < corners.length; i++) {
            Vector3f position = new Vector3f((i & 1) == 0 ? from.x : to.x,
                    (i & 2) == 0 ? from.y : to.y, (i & 4) == 0 ? from.z : to.z);
            position.sub(pivot).rotate(rotation).add(pivot);
            corners[i] = new Vector3f(-position.x, BODY_PIVOT_Y - position.y, position.z).div(16);
        }

        // Blockbench's corners in clockwise UV order, indexed by whether X, Y and Z use their maximum.
        int[][] faceCorners = {{7, 5, 1, 3}, {2, 0, 4, 6}, {2, 6, 7, 3},
                {4, 0, 1, 5}, {6, 4, 5, 7}, {3, 1, 0, 2}};
        for (int face = 0; face < faces.length; face++) {
            Uv uv = faces[face];
            if (uv == null) {
                continue;
            }
            int[] indices = faceCorners[face];
            Vector3f a = corners[indices[0]];
            Vector3f b = corners[indices[1]];
            Vector3f c = corners[indices[2]];
            Vector3f d = corners[indices[3]];
            Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
            quads.add(new Quad(new Vertex[]{
                    new Vertex(a, uv.left, uv.top), new Vertex(b, uv.left, uv.bottom),
                    new Vertex(c, uv.right, uv.bottom), new Vertex(d, uv.right, uv.top)
            }, normal));
        }
    }

    private static Uv uv(int left, int top, int right, int bottom) {
        return new Uv(left / TEXTURE_WIDTH, top / TEXTURE_HEIGHT, right / TEXTURE_WIDTH, bottom / TEXTURE_HEIGHT);
    }

    private record Uv(float left, float top, float right, float bottom) {}
    private record Vertex(Vector3f position, float u, float v) {}
    private record Quad(Vertex[] vertices, Vector3f normal) {}
}
