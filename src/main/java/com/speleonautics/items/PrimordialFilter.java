package com.speleonautics.items;

import com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity;
import com.speleonautics.compat.subterranodon.PackagePortDestination;
import com.speleonautics.menu.PrimordialFilterMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class PrimordialFilter extends Item {
    public enum Mode {
        ENTITY, ADDRESS, PLAYER, COORDINATE;

        public Component label() {
            return Component.translatable("gui.speleonautics.primordial_filter." + name().toLowerCase(Locale.ROOT));
        }
    }

    public enum Trait {
        SPECIES, CATEGORY, HOSTILE, BABY, ADULT, TAMED;

        public int bit() {
            return 1 << ordinal();
        }

        public Component label(CompoundTag sample) {
            String key = "gui.speleonautics.primordial_filter.trait." + name().toLowerCase(Locale.ROOT);
            return switch (this) {
                case SPECIES -> Component.translatable(key, Component.translatable(sample.getString("species_name")));
                case CATEGORY -> Component.translatable(key, sample.getString("category"));
                default -> Component.translatable(key);
            };
        }

        boolean matches(LivingEntity entity, CompoundTag sample) {
            return switch (this) {
                case SPECIES -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(sample.getString("species"));
                case CATEGORY -> entity.getType().getCategory().getName().equals(sample.getString("category"));
                case HOSTILE -> entity instanceof Enemy;
                case BABY -> entity instanceof AgeableMob ageable && ageable.isBaby();
                case ADULT -> entity instanceof AgeableMob ageable && !ageable.isBaby();
                case TAMED -> entity instanceof TamableAnimal animal && animal.isTame();
            };
        }
    }

    public PrimordialFilter(Properties properties) {
        super(properties);
    }

    public static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static void write(ItemStack stack, CompoundTag data) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static Mode mode(CompoundTag sample) {
        int index = sample.getInt("mode");
        return index >= 0 && index < Mode.values().length ? Mode.values()[index] : Mode.ENTITY;
    }

    public static boolean isSampled(CompoundTag sample) {
        return switch (mode(sample)) {
            case ENTITY -> sample.getInt("selected") != 0;
            case PLAYER -> sample.hasUUID("player");
            case ADDRESS -> sample.contains("position") && sample.contains("address", Tag.TAG_STRING);
            case COORDINATE -> sample.contains("position");
        };
    }

    public static CompoundTag blank(Mode mode) {
        CompoundTag data = new CompoundTag();
        data.putInt("mode", mode.ordinal());
        return data;
    }

    public static boolean matches(LivingEntity entity, CompoundTag sample) {
        int selected = sample.getInt("selected") & sample.getInt("traits");
        if (selected == 0) {
            return false;
        }
        boolean any = sample.getBoolean("any");
        for (Trait trait : Trait.values()) {
            if ((selected & trait.bit()) != 0 && trait.matches(entity, sample) == any) {
                return any;
            }
        }
        return !any;
    }

    public static void captureEntity(ItemStack stack, LivingEntity entity) {
        CompoundTag data = blank(Mode.ENTITY);
        data.putString("species", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        data.putString("species_name", entity.getType().getDescriptionId());
        data.putString("category", entity.getType().getCategory().getName());
        int traits = 0;
        for (Trait trait : Trait.values()) {
            if (trait.matches(entity, data)) {
                traits |= trait.bit();
            }
        }
        data.putInt("traits", traits);
        data.putInt("selected", Trait.SPECIES.bit());
        write(stack, data);
    }

    public static void capturePlayer(ItemStack stack, Player target) {
        CompoundTag data = blank(Mode.PLAYER);
        data.putUUID("player", target.getUUID());
        data.putString("name", target.getGameProfile().getName());
        write(stack, data);
    }

    public static List<Component> details(CompoundTag data) {
        List<Component> lines = new ArrayList<>();
        if (!isSampled(data)) {
            lines.add(Component.translatable("gui.speleonautics.primordial_filter.sample_hint."
                    + mode(data).name().toLowerCase(Locale.ROOT)));
        } else {
            switch (mode(data)) {
                case ENTITY -> {
                    for (Trait trait : Trait.values()) {
                        if ((data.getInt("selected") & trait.bit()) != 0) {
                            lines.add(trait.label(data));
                        }
                    }
                }
                case ADDRESS -> {
                    String address = data.getString("address");
                    lines.add(address.isBlank() ? Component.translatable("gui.speleonautics.primordial_filter.unaddressed")
                            : Component.literal(address));
                }
                case PLAYER -> lines.add(Component.literal(data.getString("name")));
                case COORDINATE -> lines.add(Component.literal(BlockPos.of(data.getLong("position")).toShortString()
                        + " · " + data.getString("dimension")));
            }
        }
        return lines;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            open(serverPlayer, hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    public static void open(ServerPlayer player, InteractionHand hand) {
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new PrimordialFilterMenu(id, inventory, slot),
                Component.translatable("item.speleonautics.primordial_filter")), buffer -> buffer.writeVarInt(slot));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Mode mode = mode(read(stack));
        if (mode != Mode.ADDRESS && mode != Mode.COORDINATE) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            CompoundTag data = blank(mode);
            if (mode == Mode.ADDRESS) {
                if (!(level.getBlockEntity(pos) instanceof PackagePortBlockEntity port) || port.getFilterString() == null) {
                    player.displayClientMessage(Component.translatable("gui.speleonautics.primordial_filter.no_address"), true);
                    return InteractionResult.CONSUME;
                }
                data.putString("address", port.getFilterString());
                PackagePortDestination.capture(player.serverLevel(), pos, context.getClickedFace(), data);
            } else if (dev.ryanhcode.sable.Sable.HELPER.getContaining(level, pos) != null) {
                player.displayClientMessage(Component.translatable("gui.speleonautics.primordial_filter.world_block"), true);
                return InteractionResult.CONSUME;
            }
            data.putLong("position", pos.asLong());
            data.putString("dimension", level.dimension().location().toString());
            write(stack, data);
            player.displayClientMessage(details(data).getFirst(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag data = read(stack);
        tooltip.add(mode(data).label().copy().withStyle(ChatFormatting.GOLD));
        details(data).forEach(line -> tooltip.add(line.copy().withStyle(ChatFormatting.GRAY)));
    }
}
