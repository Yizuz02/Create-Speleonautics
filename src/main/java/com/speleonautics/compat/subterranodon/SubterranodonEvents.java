package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.menu.SubterranodonBarrelMenu;
import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class SubterranodonEvents {
    static final int RANGE = 64;

    private SubterranodonEvents() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof TamableAnimal bird
                && SubterranodonCargo.isSubterranodon(bird)
                && bird.goalSelector.getAvailableGoals().stream()
                        .noneMatch(goal -> goal.getGoal() instanceof SubterranodonDropGoal)) {
            bird.goalSelector.addGoal(0, new SubterranodonDropGoal(bird));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof TamableAnimal bird) || !SubterranodonCargo.isSubterranodon(bird)
                || bird.isBaby() || !bird.isOwnedBy(event.getEntity())) {
            return;
        }
        var player = event.getEntity();
        if (ThrusterHarnessInteraction.handle(event, bird)) {
            event.setCancellationResult(InteractionResult.sidedSuccess(bird.level().isClientSide));
            event.setCanceled(true);
            return;
        }
        var cargo = SubterranodonCargo.of(bird);
        ItemStack held = event.getItemStack();
        int equipSlot = SubterranodonCargo.accepts(SubterranodonCargo.GOGGLES, held) ? SubterranodonCargo.GOGGLES
                : SubterranodonCargo.accepts(SubterranodonCargo.BARREL, held) ? SubterranodonCargo.BARREL : -1;
        if (equipSlot >= 0 && cargo.getItem(equipSlot).isEmpty()) {
            event.setCancellationResult(InteractionResult.sidedSuccess(bird.level().isClientSide));
            event.setCanceled(true);
            if (player instanceof ServerPlayer) {
                cargo.setItem(equipSlot, held.copyWithCount(1));
                if (!player.hasInfiniteMaterials()) {
                    held.shrink(1);
                }
                bird.level().playSound(null, bird.blockPosition(), SoundEvents.LLAMA_SWAG.value(),
                        SoundSource.NEUTRAL, 0.8F, 1.2F);
            }
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND && (held.isEmpty() || held.getItem() instanceof PrimordialFilter)
                && player.isShiftKeyDown()
                && (!cargo.getItem(SubterranodonCargo.BARREL).isEmpty() || !ThrusterFlight.harness(bird).isEmpty())) {
            event.setCancellationResult(InteractionResult.sidedSuccess(bird.level().isClientSide));
            event.setCanceled(true);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inventory, viewer) -> new SubterranodonBarrelMenu(id, inventory, bird),
                        Component.translatable("container.speleonautics.subterranodon")));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void filterEntity(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof PrimordialFilter) || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }

        var data = PrimordialFilter.read(stack);
        Mode mode = PrimordialFilter.mode(data);
        if (event.getEntity().isShiftKeyDown() && target instanceof TamableAnimal bird
                && SubterranodonCargo.isSubterranodon(bird) && bird.isOwnedBy(event.getEntity())) {
            return;
        }
        boolean entitySample = mode == Mode.ENTITY && !(target instanceof Player);
        boolean playerSample = mode == Mode.PLAYER && target instanceof Player;
        if (!entitySample && !playerSample) {
            return;
        }

        event.setCancellationResult(InteractionResult.sidedSuccess(target.level().isClientSide));
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer owner) {
            if (entitySample) {
                PrimordialFilter.captureEntity(stack, target);
                PrimordialFilter.open(owner, event.getHand());
            } else {
                PrimordialFilter.capturePlayer(stack, (Player) target);
                owner.displayClientMessage(PrimordialFilter.details(PrimordialFilter.read(stack)).getFirst(), true);
            }
        }
    }

    public static boolean dispatch(ServerPlayer owner, TamableAnimal bird) {
        SubterranodonCargo cargo = SubterranodonCargo.of(bird);
        if (!cargo.ready()) {
            owner.displayClientMessage(Component.translatable("gui.speleonautics.primordial_filter.not_ready"), true);
            return false;
        }
        boolean assigned = bird.goalSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof SubterranodonDropGoal flight && flight.assign(owner, cargo));
        owner.displayClientMessage(Component.translatable(assigned
                ? "gui.speleonautics.primordial_filter.dispatched" : "gui.speleonautics.primordial_filter.unavailable"), true);
        return assigned;
    }

    @SubscribeEvent
    public static void filterBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof PrimordialFilter) {
            Mode mode = PrimordialFilter.mode(PrimordialFilter.read(event.getItemStack()));
            if (mode == Mode.COORDINATE || mode == Mode.ADDRESS) {
                event.setUseBlock(TriState.FALSE);
                event.setUseItem(TriState.TRUE);
            }
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        var bird = event.getEntity();
        if (!SubterranodonCargo.isSubterranodon(bird)) {
            return;
        }
        if (bird.hasData(ModAttachments.SUBTERRANODON_CARGO)) {
            for (ItemStack stack : SubterranodonCargo.of(bird).removeAllItems()) {
                event.getDrops().add(new ItemEntity(bird.level(), bird.getX(), bird.getY(), bird.getZ(), stack));
            }
        }
        ItemStack harness = ThrusterFlight.harness(bird);
        if (!harness.isEmpty()) {
            event.getDrops().add(new ItemEntity(bird.level(), bird.getX(), bird.getY(), bird.getZ(), harness.copy()));
            ThrusterFlight.setHarness(bird, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            FallingPayload.tick(level);
        }
    }
}
