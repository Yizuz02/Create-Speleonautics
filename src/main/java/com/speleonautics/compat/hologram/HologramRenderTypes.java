package com.speleonautics.compat.hologram;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Rebuilds Alex's Caves' hologram render type for block entity geometry.
 *
 * <p>Their {@code getHologram(texture)} is a vanilla entity-translucent render type pointed at a
 * dedicated framebuffer, which a post effect then recolours. Block entity renderers each pick their own
 * render type (and therefore their own texture), so we intercept every request, recover the texture it
 * wanted, and hand back the same recipe pointed at the same framebuffer. The colour, VHS wobble, scan
 * lines and blur then come from Alex's Caves' own post effect, so the result matches exactly.
 *
 * <p>Recovering the texture needs two private fields. They are located by their declared type rather than
 * by name, so a rename upstream (or an obfuscation mapping change) cannot break the lookup.
 */
public final class HologramRenderTypes {
    private static final int BUFFER_SIZE = 1536;
    private static final ResourceLocation FALLBACK_TEXTURE = TextureAtlas.LOCATION_BLOCKS;

    private static final Map<ResourceLocation, RenderType> BY_TEXTURE = new HashMap<>();
    private static final Map<RenderType, ResourceLocation> BY_REQUESTED = new IdentityHashMap<>();
    private static final Map<Class<?>, Field> STATE_FIELDS = new HashMap<>();

    private static boolean fieldsResolved;
    @Nullable
    private static Field textureStateField;
    @Nullable
    private static Field textureField;

    private HologramRenderTypes() {
    }

    /**
     * Routes everything a block entity renderer draws into one hologram render type per texture, so the
     * block entity keeps its shape but is recoloured by the projector's post effect.
     */
    public static MultiBufferSource bufferSource() {
        final MultiBufferSource.BufferSource delegate = Minecraft.getInstance().renderBuffers().bufferSource();
        return renderType -> delegate.getBuffer(hologramFor(renderType));
    }

    private static RenderType hologramFor(RenderType requested) {
        // Render types are normally memoized upstream, but guard against a renderer that builds a fresh
        // one per frame so the identity map cannot grow without bound.
        if (BY_REQUESTED.size() > 512) {
            BY_REQUESTED.clear();
        }

        final ResourceLocation texture = BY_REQUESTED.computeIfAbsent(requested, type -> {
            final ResourceLocation found = textureOf(type);
            return found == null ? FALLBACK_TEXTURE : found;
        });

        return BY_TEXTURE.computeIfAbsent(texture, HologramRenderTypes::create);
    }

    private static RenderType create(ResourceLocation texture) {
        return RenderType.create(
                "speleonautics_hologram",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                BUFFER_SIZE,
                true,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setCullState(RenderStateShard.NO_CULL)
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(RenderStateShard.OVERLAY)
                        .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .setOutputState(AcHologramTarget.OUTPUT)
                        .createCompositeState(true));
    }

    private static @Nullable ResourceLocation textureOf(RenderType type) {
        try {
            resolveFields();
            if (textureStateField == null || textureField == null) {
                return null;
            }

            final Field stateField = STATE_FIELDS.computeIfAbsent(
                    type.getClass(),
                    concrete -> findField(concrete, RenderType.CompositeState.class));
            if (stateField == null) {
                return null;
            }

            final Object state = stateField.get(type);
            if (state == null) {
                return null;
            }

            final Object textureState = textureStateField.get(state);
            if (!(textureState instanceof RenderStateShard.TextureStateShard)) {
                return null;
            }

            return textureField.get(textureState) instanceof Optional<?> texture && texture.isPresent()
                    ? (ResourceLocation) texture.get()
                    : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static void resolveFields() {
        if (fieldsResolved) {
            return;
        }
        fieldsResolved = true;

        try {
            textureStateField = findField(RenderType.CompositeState.class, RenderStateShard.EmptyTextureStateShard.class);
            textureField = findField(RenderStateShard.TextureStateShard.class, Optional.class);
        } catch (RuntimeException ignored) {
            textureStateField = null;
            textureField = null;
        }
    }

    private static @Nullable Field findField(Class<?> owner, Class<?> fieldType) {
        for (Class<?> current = owner; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (field.getType() == fieldType) {
                    try {
                        field.setAccessible(true);
                        return field;
                    } catch (RuntimeException ignored) {
                        return null;
                    }
                }
            }
        }

        return null;
    }
}
