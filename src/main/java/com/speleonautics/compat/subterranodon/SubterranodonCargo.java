package com.speleonautics.compat.subterranodon;

import com.mojang.serialization.Codec;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.items.PrimordialFilter;
import java.util.stream.IntStream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SubterranodonCargo extends SimpleContainer {
    public static final int GOGGLES = 0;
    public static final int BARREL = 1;
    public static final int FIRST_PAYLOAD = 2;
    public static final int FILTER = 5;
    public static final int SIZE = 6;
    public static final int PAYLOAD_LIMIT = 10;
    public static final ResourceLocation SPECIES = id("alexscaves", "subterranodon");
    public static final ResourceLocation NUCLEAR_BOMB = id("alexscaves", "nuclear_bomb");
    private static final ResourceLocation AVIATOR_GOGGLES = id("aeronautics", "aviators_goggles");

    public static final Codec<SubterranodonCargo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf(FILTER, SIZE).fieldOf("items")
                    .forGetter(cargo -> IntStream.range(0, SIZE).mapToObj(cargo::getItem).toList()),
            Codec.BOOL.optionalFieldOf("repeat_drops", false).forGetter(SubterranodonCargo::repeats)
    ).apply(instance, (items, repeat) -> {
        SubterranodonCargo cargo = new SubterranodonCargo();
        for (int i = 0; i < items.size(); i++) {
            cargo.setItem(i, items.get(i));
        }
        cargo.repeat = repeat;
        return cargo;
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, SubterranodonCargo> APPEARANCE = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, cargo -> cargo.getItem(GOGGLES),
            ItemStack.OPTIONAL_STREAM_CODEC, cargo -> cargo.getItem(BARREL),
            (goggles, barrel) -> {
                SubterranodonCargo cargo = new SubterranodonCargo();
                cargo.setItem(GOGGLES, goggles);
                cargo.setItem(BARREL, barrel);
                return cargo;
            });

    private Entity bird;
    private boolean repeat;
    private boolean hasGoggles;
    private boolean hasBarrel;

    public SubterranodonCargo() {
        super(SIZE);
    }

    public static SubterranodonCargo of(Entity bird) {
        SubterranodonCargo cargo = bird.getData(ModAttachments.SUBTERRANODON_CARGO);
        cargo.bird = bird;
        return cargo;
    }

    public static boolean isSubterranodon(Entity entity) {
        return entity.getType().builtInRegistryHolder().key().location().equals(SPECIES);
    }

    public static boolean accepts(int slot, ItemStack stack) {
        return switch (slot) {
            case GOGGLES -> isItem(stack, AVIATOR_GOGGLES);
            case BARREL -> stack.is(Items.BARREL);
            case FILTER -> stack.getItem() instanceof PrimordialFilter;
            default -> isBomb(stack) || PackageItem.isPackage(stack);
        };
    }

    public boolean repeats() {
        return this.repeat;
    }

    public void setRepeats(boolean repeat) {
        this.repeat = repeat;
        setChanged();
    }

    public boolean ready() {
        ItemStack filter = getItem(FILTER);
        return !getItem(GOGGLES).isEmpty() && !getItem(BARREL).isEmpty() && payloadSlot() >= FIRST_PAYLOAD
                && accepts(FILTER, filter) && PrimordialFilter.isSampled(PrimordialFilter.read(filter));
    }

    public int payloadSlot() {
        for (int slot = FIRST_PAYLOAD; slot < FILTER; slot++) {
            if (accepts(slot, getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    int bombSlot() {
        for (int slot = FIRST_PAYLOAD; slot < FILTER; slot++) {
            if (isBomb(getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isBomb(ItemStack stack) {
        return stack.is(Items.TNT) || isItem(stack, NUCLEAR_BOMB) || ProjectilePayload.of(stack) != null;
    }

    public static boolean isPayload(int slot) {
        return slot >= FIRST_PAYLOAD && slot < FILTER;
    }

    public static int slotLimit(int slot) {
        return isPayload(slot) ? PAYLOAD_LIMIT : 1;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        int count = slotLimit(slot);
        super.setItem(slot, stack.getCount() > count ? stack.copyWithCount(count) : stack);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        boolean goggles = !getItem(GOGGLES).isEmpty();
        boolean barrel = !getItem(BARREL).isEmpty();
        if (this.bird != null && !this.bird.level().isClientSide
                && (goggles != this.hasGoggles || barrel != this.hasBarrel)) {
            this.bird.syncData(ModAttachments.SUBTERRANODON_CARGO);
        }
        this.hasGoggles = goggles;
        this.hasBarrel = barrel;
    }

    private static boolean isItem(ItemStack stack, ResourceLocation id) {
        return !stack.isEmpty() && stack.getItem().builtInRegistryHolder().key().location().equals(id);
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
