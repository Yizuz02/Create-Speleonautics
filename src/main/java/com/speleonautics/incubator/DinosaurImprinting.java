package com.speleonautics.incubator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModAttachments;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class DinosaurImprinting {
    public record Bond(boolean available, int progress, Optional<UUID> candidate, boolean domesticated,
                       Optional<GlobalPos> chamber) {
        public static final Bond EMPTY = new Bond(false, 0, Optional.empty(), false, Optional.empty());
        public static final Codec<Bond> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("available").forGetter(Bond::available),
                Codec.INT.fieldOf("progress").forGetter(Bond::progress),
                UUIDUtil.CODEC.optionalFieldOf("candidate").forGetter(Bond::candidate),
                Codec.BOOL.fieldOf("domesticated").forGetter(Bond::domesticated),
                GlobalPos.CODEC.optionalFieldOf("chamber").forGetter(Bond::chamber)
        ).apply(instance, Bond::new));

        Bond end(boolean tamed) {
            return new Bond(false, 0, Optional.empty(), tamed || domesticated, chamber);
        }

        Bond leave() {
            return new Bond(available, progress, candidate, domesticated, Optional.empty());
        }
    }

    static void markHatched(TamableAnimal baby, GlobalPos chamber) {
        baby.setData(ModAttachments.DINOSAUR_IMPRINTING, new Bond(true, 0, Optional.empty(), false, Optional.ofNullable(chamber)));
        baby.addEffect(new MobEffectInstance(IncubatorContent.IMPRINTABLE, IncubatorConfig.IMPRINTABLE_TICKS.get()));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof TamableAnimal dinosaur) || dinosaur.level().isClientSide) return;
        Bond bond = dinosaur.getExistingDataOrNull(ModAttachments.DINOSAUR_IMPRINTING);
        if (bond == null) return;
        Species species = Species.ofEntity(dinosaur);
        if (species == null) return;
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (bond.available && dinosaur.isBaby() && !dinosaur.isTame() && dinosaur.hasEffect(IncubatorContent.IMPRINTABLE)) {
            ResourceLocation food = BuiltInRegistries.ITEM.getKey(stack.getItem());
            boolean validFood = IncubatorConfig.foods(species).contains(food.toString());
            boolean nativeTamingFood = switch (species) {
                case TREMORSAURUS, VALLUMRAPTOR -> food.equals(Species.alex("serene_salad"));
                case SUBTERRANODON -> food.equals(Species.alex("trilocaris_tail")) || food.equals(Species.alex("cooked_trilocaris_tail"));
                default -> false;
            };
            if (!validFood && !nativeTamingFood) return;
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            if (!validFood) {
                message(player, "imprint_food");
                return;
            }
            if (bond.candidate.isPresent() && !bond.candidate.get().equals(player.getUUID())) {
                message(player, "imprint_claimed");
                return;
            }
            int progress = bond.progress + 1;
            int required = IncubatorConfig.foodCount(species);
            if (progress >= required && net.neoforged.neoforge.event.EventHooks.onAnimalTame(dinosaur, player)) return;
            if (!player.getAbilities().instabuild) {
                ItemStack remainder = stack.getCraftingRemainingItem();
                stack.shrink(1);
                if (!remainder.isEmpty() && !player.getInventory().add(remainder)) player.drop(remainder, false);
            }
            if (progress < required) {
                dinosaur.setData(ModAttachments.DINOSAUR_IMPRINTING,
                        new Bond(true, progress, Optional.of(player.getUUID()), false, bond.chamber));
                message(player, "imprint_progress", progress, required);
                return;
            }
            dinosaur.tame(player);
            dinosaur.setTarget(null);
            dinosaur.getNavigation().stop();
            dinosaur.setData(ModAttachments.DINOSAUR_IMPRINTING, bond.end(true));
            dinosaur.removeEffect(IncubatorContent.IMPRINTABLE);
            dinosaur.level().broadcastEntityEvent(dinosaur, (byte) 7);
            dinosaur.level().playSound(null, dinosaur.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.NEUTRAL, 0.6F, 1);
            if (!species.nativeCommands()) addBasicGoals(dinosaur);
            message(player, "imprint_success", dinosaur.getDisplayName());
        } else if (bond.domesticated && !species.nativeCommands() && dinosaur.isOwnedBy(player)
                && player.isShiftKeyDown() && stack.isEmpty()) {
            boolean stay = !dinosaur.isOrderedToSit();
            dinosaur.setOrderedToSit(stay);
            dinosaur.setInSittingPose(stay);
            dinosaur.getNavigation().stop();
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            message(player, stay ? "imprint_stay" : "imprint_follow", dinosaur.getDisplayName());
        }
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof TamableAnimal dinosaur)) return;
        Bond bond = dinosaur.getExistingDataOrNull(ModAttachments.DINOSAUR_IMPRINTING);
        if (bond == null || !bond.domesticated) return;
        Species species = Species.ofEntity(dinosaur);
        if (species != null && !species.nativeCommands()) addBasicGoals(dinosaur);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof TamableAnimal dinosaur
                && event.getNewAboutToBeSetTarget() != null && dinosaur.isOwnedBy(event.getNewAboutToBeSetTarget())
                && dinosaur.hasData(ModAttachments.DINOSAUR_IMPRINTING)) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    @SubscribeEvent
    public static void protectOwner(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof TamableAnimal dinosaur && dinosaur.isOwnedBy(event.getEntity())) {
            Bond bond = dinosaur.getExistingDataOrNull(ModAttachments.DINOSAUR_IMPRINTING);
            if (bond != null && bond.domesticated) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof TamableAnimal dinosaur) || !(dinosaur.level() instanceof ServerLevel level)) return;
        Bond bond = dinosaur.getExistingDataOrNull(ModAttachments.DINOSAUR_IMPRINTING);
        if (bond == null) return;
        if (bond.available && (!dinosaur.isBaby() || dinosaur.isTame() || !dinosaur.hasEffect(IncubatorContent.IMPRINTABLE))) {
            bond = bond.end(false);
            dinosaur.setData(ModAttachments.DINOSAUR_IMPRINTING, bond);
            dinosaur.removeEffect(IncubatorContent.IMPRINTABLE);
        }
        if (bond.chamber.isEmpty()) return;
        GlobalPos home = bond.chamber.get();
        if (!home.dimension().equals(level.dimension())
                || !DinosaurHatching.chamber(home.pos()).intersects(dinosaur.getBoundingBox())) {
            dinosaur.setData(ModAttachments.DINOSAUR_IMPRINTING, bond.leave());
            return;
        }
        if (dinosaur.getAge() < -40
                || (dinosaur.getType().getHeight() <= DinosaurHatching.CHAMBER_HEIGHT && dinosaur.getType().getWidth() <= 2.5F)) return;
        if (dinosaur.tickCount % 10 == 0) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (DinosaurHatching.positionOutside(level, home.pos(), dinosaur, dir, true)) {
                    dinosaur.setData(ModAttachments.DINOSAUR_IMPRINTING, bond.leave());
                    return;
                }
            }
        }
        // If the last juvenile tick would expand through a solid wall or roof, defer
        // that transition until the owner clears a route or a landing space is available.
        if (dinosaur.getAge() == -1
                && !level.noCollision(dinosaur, dinosaur.getType().getDimensions().makeBoundingBox(dinosaur.position()))) {
            dinosaur.setAge(-2);
        }
    }

    private static void addBasicGoals(TamableAnimal dinosaur) {
        if (dinosaur.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof BasicFollow)) return;
        dinosaur.goalSelector.addGoal(1, new BasicFollow(dinosaur));
    }

    private static void message(Player player, String key, Object... arguments) {
        player.displayClientMessage(Component.translatable("incubator.speleonautics." + key, arguments), true);
    }

    private static final class BasicFollow extends Goal {
        private final TamableAnimal dinosaur;
        private int repath;

        BasicFollow(TamableAnimal dinosaur) {
            this.dinosaur = dinosaur;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = dinosaur.getOwner();
            return dinosaur.isTame() && !dinosaur.isLeashed() && !dinosaur.isPassenger()
                    && (dinosaur.isOrderedToSit() || (owner != null && !owner.isSpectator()
                    && dinosaur.distanceToSqr(owner) > 25 && dinosaur.distanceToSqr(owner) < 1024));
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            if (dinosaur.isOrderedToSit()) {
                dinosaur.getNavigation().stop();
                return;
            }
            LivingEntity owner = dinosaur.getOwner();
            if (owner != null && --repath <= 0) {
                repath = adjustedTickDelay(10);
                dinosaur.getNavigation().moveTo(owner, 1.05);
            }
        }

        @Override
        public void stop() {
            dinosaur.getNavigation().stop();
        }
    }

    private DinosaurImprinting() {}
}
