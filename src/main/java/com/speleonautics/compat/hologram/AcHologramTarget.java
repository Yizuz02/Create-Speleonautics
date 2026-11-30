package com.speleonautics.compat.hologram;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.speleonautics.Speleonautics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Binds Alex's Caves' hologram framebuffer so geometry we draw is post-processed by the same effect the
 * projector uses (hue 0.55, VHS wobble, scan lines and blur).
 *
 * <p>Alex's Caves reaches that buffer through Citadel's {@code PostEffectRegistry}, which we cannot
 * reference at compile time without depending on both mods. The lookup is therefore reflective, resolved
 * once, and every failure path falls back to drawing into the main framebuffer.
 */
final class AcHologramTarget {
    private static final String CLIENT_PROXY = "com.github.alexmodguy.alexscaves.client.ClientProxy";
    private static final String POST_EFFECT_REGISTRY = "com.github.alexthe666.citadel.client.shader.PostEffectRegistry";

    /** Mirrors the output state of Alex's Caves' own hologram render type. */
    static final RenderStateShard.OutputStateShard OUTPUT =
            new RenderStateShard.OutputStateShard("speleonautics_hologram_target", AcHologramTarget::bind, AcHologramTarget::unbind);

    private static boolean resolved;
    @Nullable
    private static Method getRenderTargetFor;
    @Nullable
    private static Object shaderId;
    private static boolean warned;

    private AcHologramTarget() {
    }

    private static void bind() {
        final RenderTarget target = target();
        if (target == null) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            return;
        }

        target.copyDepthFrom(Minecraft.getInstance().getMainRenderTarget());
        target.bindWrite(false);
    }

    private static void unbind() {
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }

    private static @Nullable RenderTarget target() {
        resolve();
        if (getRenderTargetFor == null || shaderId == null) {
            return null;
        }

        try {
            return (RenderTarget) getRenderTargetFor.invoke(null, shaderId);
        } catch (ReflectiveOperationException exception) {
            if (!warned) {
                warned = true;
                Speleonautics.LOGGER.warn(
                        "Could not resolve Alex's Caves' hologram render target; block entity holograms will not use its post effect",
                        exception);
            }
            return null;
        }
    }

    private static void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;

        try {
            final Field shaderField = Class.forName(CLIENT_PROXY).getField("HOLOGRAM_SHADER");
            shaderId = shaderField.get(null);
            getRenderTargetFor = Class.forName(POST_EFFECT_REGISTRY)
                    .getMethod("getRenderTargetFor", ResourceLocation.class);
        } catch (ReflectiveOperationException exception) {
            warned = true;
            Speleonautics.LOGGER.warn(
                    "Could not hook Alex's Caves' hologram render target; block entity holograms will not use its post effect",
                    exception);
        }
    }
}
