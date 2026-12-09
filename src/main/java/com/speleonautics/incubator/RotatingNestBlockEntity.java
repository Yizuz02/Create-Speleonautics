package com.speleonautics.incubator;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

public final class RotatingNestBlockEntity extends KineticBlockEntity {
    private static final int VALIDATE_TICKS = 20;
    private static final int SYNC_TICKS = 20;
    private final IncubatorClimate climate = new IncubatorClimate();
    private IncubatorStructure.Layout layout;
    private boolean dirty = true;
    private long lastValidation = Long.MIN_VALUE;
    private Species species;
    private int eggCount;
    private boolean cooked;
    private double progress;
    private double thermalExposure;
    private boolean completed;
    private boolean occupied;
    private int lastComparator;
    private boolean lastPortOutput;

    private Status status = Status.UNFORMED;
    private double incubationFraction;
    private double cookingFraction;
    private int remainingSeconds = -1;
    private IncubatorClimate.Temperature condition = IncubatorClimate.Temperature.COLD;
    private boolean outOfWater;
    private boolean fanSlow;
    private boolean nestSlow;
    private float visualVelocity;
    private float angle;
    private float previousAngle;
    private float step;

    RotatingNestBlockEntity(BlockPos pos, BlockState state) {
        super(IncubatorContent.NEST_ENTITY.get(), pos, state);
        layout = new IncubatorStructure.Layout(IncubatorStructure.Problem.UNLOADED, pos);
    }

    void structureChanged() {
        dirty = true;
    }

    void batchChanged() {
        species = null;
        eggCount = 0;
        cooked = false;
        completed = false;
        progress = 0;
        thermalExposure = 0;
        level.blockEntityChanged(worldPosition);
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel server) {
            tickMachine(server);
        } else if (level.isClientSide) {
            tickAnimation();
            clientParticles();
        }
    }

    private void tickAnimation() {
        previousAngle = angle;
        step = visualVelocity == 0 ? 0 : Mth.lerp(0.25F, step, visualVelocity);
        angle = (angle + step) % 360;
    }

    private void tickMachine(ServerLevel server) {
        long time = server.getGameTime();
        if (dirty || lastValidation == Long.MIN_VALUE || time - lastValidation >= VALIDATE_TICKS) {
            dirty = false;
            lastValidation = time;
            layout = IncubatorStructure.validate(server, worldPosition);
            if (layout.formed()) climate.sampleHeat(server, worldPosition);
            else climate.heat = 0;
        }
        if (layout.problem() == IncubatorStructure.Problem.UNLOADED
                || layout.problem() == IncubatorStructure.Problem.MOVING_STRUCTURE) {
            climate.mist = false;
            updateReadings(server, time, null, 0, Status.UNFORMED);
            return;
        }

        BlockPos eggPos = worldPosition.above();
        BlockState egg = server.getBlockState(eggPos);
        Species present = egg.getBlock() instanceof CookedEggBlock food ? food.species : Species.ofEgg(egg);
        boolean isCooked = egg.getBlock() instanceof CookedEggBlock;
        int count = present == null ? 0 : Species.count(egg);
        if (species != present || eggCount != count || cooked != isCooked) {
            batchChanged();
            species = present;
            eggCount = count;
            cooked = isCooked;
        }
        HumidityFanBlockEntity fan = layout.formed()
                && server.getBlockEntity(layout.fan()) instanceof HumidityFanBlockEntity found ? found : null;
        if (!layout.formed()) {
            occupied = false;
        } else if (time % 10 == 0 && (present != null || completed || occupied)) {
            occupied = !server.getEntitiesOfClass(TamableAnimal.class,
                    DinosaurHatching.chamber(worldPosition), animal -> animal.isAlive() && Species.ofEntity(animal) != null).isEmpty();
        }

        climate.tick(layout.sealed(), fan);
        condition = climate.condition();
        double rate = layout.sealed() && !occupied ? climate.incubationRate(getSpeed()) : 0;
        Status next = work(server, egg, rate);
        server.blockEntityChanged(worldPosition);
        updateReadings(server, time, fan, rate, next);
    }

    private Status work(ServerLevel server, BlockState egg, double rate) {
        if (!layout.formed()) {
            recover();
            return Status.UNFORMED;
        }
        if (species == null) {
            if (occupied) return Status.OCCUPIED;
            if (completed) return Status.COMPLETED;
            return layout.sealed() ? Status.IDLE : Status.UNSEALED;
        }
        if (cooked) return Status.COOKED;
        if (occupied) {
            recover();
            return Status.OCCUPIED;
        }

        if (condition == IncubatorClimate.Temperature.EXCESSIVE) {
            thermalExposure++;
            if (thermalExposure >= (long) IncubatorConfig.GRACE.get() + IncubatorConfig.COOKING.get() && cook(server, egg)) {
                return Status.COOKED;
            }
            if (server.getGameTime() % 80 == 0) {
                server.playSound(null, worldPosition.above(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.24F, 0.85F);
            }
            return thermalExposure >= IncubatorConfig.GRACE.get() ? Status.COOKING : Status.OVERHEATING;
        }
        recover();
        double baseline = IncubatorConfig.BASE_TICKS.get();
        if (layout.sealed() && rate > 0 && progress < baseline) {
            progress = Math.min(baseline, progress + rate);
        }
        if (layout.sealed()) egg = syncStage(server, egg, baseline);
        if (progress >= baseline) {
            if (!layout.sealed() && species != Species.ATLATITAN) return Status.UNSEALED;
            if (species == Species.ATLATITAN && layout.sealed()) return Status.NEEDS_RELEASE;
            if (layout.sealed() && rate <= 0) return Status.READY;
            if (hatch(server, egg)) return Status.COMPLETED;
            return Status.HATCH_BLOCKED;
        }

        if (!layout.sealed()) return Status.UNSEALED;
        if (rate > 0) return Status.INCUBATING;
        return Status.WAITING;
    }

    private void recover() {
        if (condition != IncubatorClimate.Temperature.EXCESSIVE) {
            thermalExposure = Math.max(0, thermalExposure - IncubatorConfig.HEAT_RECOVERY.get());
        }
    }

    private boolean cook(ServerLevel server, BlockState egg) {
        if (server.getBlockState(worldPosition.above()) != egg) return false;
        Species original = species;
        int count = eggCount;
        BlockState result = IncubatorContent.cooked(original).defaultBlockState();
        if (original.multiple()) result = result.setValue(BlockStateProperties.EGGS, count);
        if (!server.setBlock(worldPosition.above(), result, Block.UPDATE_ALL)) return false;
        species = original;
        eggCount = count;
        cooked = true;
        server.playSound(null, worldPosition.above(), SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.65F);
        return true;
    }

    private boolean hatch(ServerLevel server, BlockState egg) {
        if (server.getGameTime() % 10 != 0) return false;
        if (species != Species.ATLATITAN) return hatchAt(server, egg, null);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos lower = IncubatorStructure.wallPos(worldPosition, direction, 1, 0);
            if (openDoor(server, lower, direction) && openDoor(server, lower.above(), direction)
                    && hatchAt(server, egg, direction)) return true;
        }
        return false;
    }

    private static boolean openDoor(ServerLevel level, BlockPos pos, Direction direction) {
        BlockState state = level.getBlockState(pos);
        return state.is(IncubatorContent.PANEL.get()) && state.getValue(IncubatorPanelBlock.ACCESS)
                && state.getValue(IncubatorPanelBlock.OPEN)
                && state.getValue(IncubatorPanelBlock.FACING) == direction;
    }

    private boolean hatchAt(ServerLevel server, BlockState egg, Direction release) {
        if (!DinosaurHatching.hatch(server, worldPosition, egg, species, release)) return false;
        completed = true;
        occupied = release == null;
        return true;
    }

    private BlockState syncStage(ServerLevel server, BlockState egg, double baseline) {
        int stage = Math.min(2, (int) (progress * 3 / baseline));
        int old = egg.getValue(BlockStateProperties.HATCH);
        if (stage == old) return egg;
        BlockState updated = egg.setValue(BlockStateProperties.HATCH, stage);
        if (!server.setBlock(worldPosition.above(), updated, Block.UPDATE_CLIENTS)) return egg;
        if (stage > old) {
            server.playSound(null, worldPosition.above(), SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS,
                    0.7F, 0.9F + server.random.nextFloat() * 0.2F);
            server.gameEvent(GameEvent.BLOCK_DESTROY,
                    worldPosition.above(), GameEvent.Context.of(egg));
        }
        return updated;
    }

    private void updateReadings(ServerLevel server, long time, HumidityFanBlockEntity fan, double rate, Status next) {
        int previous = lastComparator;
        float previousVelocity = visualVelocity;
        Status previousStatus = status;
        status = next;
        float rpm = getSpeed();
        nestSlow = Math.abs(rpm) < IncubatorConfig.NEST_MIN.get();
        fanSlow = fan == null || Math.abs(fan.getSpeed()) < IncubatorConfig.FAN_MIN.get();
        outOfWater = fan == null || fan.availableWater() == 0;
        incubationFraction = Mth.clamp(progress / IncubatorConfig.BASE_TICKS.get(), 0, 1);
        cookingFraction = cooked ? 1 : Mth.clamp((thermalExposure - IncubatorConfig.GRACE.get())
                / IncubatorConfig.COOKING.get(), 0, 1);
        remainingSeconds = rate > 0 && species != null && !cooked
                ? (int) Math.ceil(Math.max(0, IncubatorConfig.BASE_TICKS.get() - progress) / rate / 20) : -1;
        visualVelocity = species != null && !cooked && incubationFraction >= 1 ? 0
                : visualDegreesPerTick(rpm, IncubatorConfig.REDUCTION.get());
        lastComparator = comparator();
        if (previous != lastComparator) server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        if (lastPortOutput != layout.formed() || (layout.formed() && previous != lastComparator)) {
            updateWallComparators(server);
            lastPortOutput = layout.formed();
        }
        if (previousStatus != status || previousVelocity != visualVelocity
                || (time + worldPosition.asLong()) % SYNC_TICKS == 0) sendData();
    }

    private void updateWallComparators(ServerLevel server) {
        Block panel = IncubatorContent.PANEL.get();
        for (Direction outside : Direction.Plane.HORIZONTAL) {
            for (int y = 1; y <= 2; y++) {
                for (int column = -1; column <= 1; column++) {
                    BlockPos pos = IncubatorStructure.wallPos(worldPosition, outside, y, column);
                    if (server.hasChunkAt(pos) && server.getBlockState(pos).is(panel)) {
                        server.updateNeighbourForOutputSignal(pos, panel);
                    }
                }
            }
        }
    }

    boolean isFormed() {
        return layout.formed();
    }

    boolean controlsFan(BlockPos pos) {
        return layout.formed() && pos.equals(layout.fan());
    }

    public int comparator() {
        if (completed || cooked) return 15;
        if (species == null) return 0;
        return Math.min(14, 1 + (int) (incubationFraction * 14));
    }

    boolean hasWallAt(BlockPos pos, Direction outside) {
        return layout.formed() && IncubatorStructure.isWallPosition(worldPosition, pos, outside);
    }

    static float visualDegreesPerTick(float rpm, double reduction) {
        return (float) (rpm * 0.3 / reduction);
    }

    public void setPonderSpeed(float rpm) {
        if (isVirtual()) visualVelocity = visualDegreesPerTick(rpm, 1);
    }

    public float angle(float partialTick) {
        return previousAngle + step * partialTick;
    }

    private void clientParticles() {
        if (climate.mist && layout.fan() != null && level.random.nextInt(10) == 0) {
            BlockPos pos = layout.fan();
            BlockState state = level.getBlockState(pos);
            if (state.is(IncubatorContent.FAN.get())) {
                Direction direction = HumidityFanBlock.outlet(state);
                Vec3 outlet = Vec3.atCenterOf(pos).add(direction.getStepX() * 0.65, 0, direction.getStepZ() * 0.65);
                level.addParticle(ParticleTypes.CLOUD, outlet.x, outlet.y, outlet.z,
                        direction.getStepX() * 0.025, 0.007, direction.getStepZ() * 0.025);
            }
        }
        if ((status == Status.OVERHEATING || status == Status.COOKING)
                && level.random.nextInt(status == Status.COOKING ? 10 : 22) == 0) {
            var particle = status == Status.COOKING && level.random.nextInt(3) == 0 ? ParticleTypes.SMOKE : ParticleTypes.CLOUD;
            level.addParticle(particle, worldPosition.getX() + 0.5, worldPosition.getY() + 1.55,
                    worldPosition.getZ() + 0.5, 0, 0.02, 0);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int start = tooltip.size();
        buildGoggleTooltip(row -> CreateLang.builder().add(row).forGoggles(tooltip, tooltip.size() == start ? 0 : 1));
        return true;
    }

    void buildGoggleTooltip(Consumer<MutableComponent> rows) {
        rows.accept(text("title").withStyle(ChatFormatting.GOLD));
        if (!layout.formed()) {
            BlockPos error = layout.problemPos();
            rows.accept(text("problem", named("structure", layout.problem()), error.getX(), error.getY(), error.getZ())
                    .withStyle(ChatFormatting.RED));
            return;
        }

        ChatFormatting heatColor = switch (condition) {
            case COLD -> ChatFormatting.GRAY;
            case WARM -> ChatFormatting.YELLOW;
            case OPTIMAL -> ChatFormatting.GREEN;
            case HIGH -> ChatFormatting.GOLD;
            case EXCESSIVE -> ChatFormatting.RED;
        };
        double heatLimit = IncubatorClimate.excessiveThreshold(IncubatorConfig.safe(IncubatorConfig.THRESHOLDS));
        gaugeLine(rows, "temperature", climate.temperature / heatLimit, heatColor, named("temperature", condition));
        ChatFormatting humidityColor = climate.humidity >= IncubatorClimate.EXCESS_HUMIDITY
                ? ChatFormatting.GOLD : ChatFormatting.BLUE;
        gaugeLine(rows, "humidity", climate.humidity / 100, humidityColor,
                text("percentage", Math.round(climate.humidity)));
        if (species != null && !cooked) {
            gaugeLine(rows, "progress", incubationFraction, ChatFormatting.GREEN, text("percentage", percent(incubationFraction)));
        }
        if (status == Status.OVERHEATING || status == Status.COOKING || cooked) {
            gaugeLine(rows, "cooking", cookingFraction, cooked ? ChatFormatting.GOLD : ChatFormatting.RED,
                    text("percentage", percent(cookingFraction)));
        }

        MutableComponent warning = tooltipWarning();
        if (warning != null) {
            rows.accept(warning.withStyle(layout.sealed() && condition == IncubatorClimate.Temperature.EXCESSIVE
                    ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
    }

    private MutableComponent tooltipWarning() {
        if (!layout.sealed()) return text("goggles.door_open");
        return switch (status) {
            case OVERHEATING, COOKING -> text("goggles.overheating");
            case COOKED -> text("goggles.cooked");
            case NEEDS_RELEASE -> text("goggles.needs_release");
            case HATCH_BLOCKED -> text("goggles.hatch_blocked");
            case OCCUPIED -> text("goggles.occupied");
            case READY, WAITING, INCUBATING -> operatingWarning();
            default -> null;
        };
    }

    private MutableComponent operatingWarning() {
        if (nestSlow) return text("nest_slow");
        if (outOfWater) return text("goggles.no_water");
        if (fanSlow) return text("fan_slow");
        if (condition == IncubatorClimate.Temperature.COLD) return text("too_cold");
        if (climate.humidity < 20) return text("too_dry");
        if (climate.humidity >= IncubatorClimate.EXCESS_HUMIDITY) return text("goggles.too_humid");
        return status == Status.READY ? text("goggles.ready") : null;
    }

    MutableComponent display(IncubatorDisplaySource.Reading reading) {
        return switch (reading) {
            case PROGRESS -> text("percentage", percent(incubationFraction));
            case TEMPERATURE -> text("display_temperature", named("temperature", condition), decimals(climate.temperature));
            case HUMIDITY -> text("percentage", Math.round(climate.humidity));
            case SPECIES -> specimen();
            case COUNT -> Component.literal(Integer.toString(eggCount));
            case REMAINING -> remainingText();
            case STATUS -> named("status", status);
            case COOKING -> text("percentage", percent(cookingFraction));
        };
    }

    private MutableComponent specimen() {
        if (species == null) return text("empty");
        return cooked ? IncubatorContent.cooked(species).getName() : Component.translatable("entity.alexscaves." + species.id);
    }

    private MutableComponent remainingText() {
        return remainingSeconds < 0 ? text("empty") : text("time", remainingSeconds / 60, remainingSeconds % 60);
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("incubator.speleonautics." + key, args);
    }

    private static MutableComponent named(String key, Enum<?> value) {
        return text(key + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private static void gaugeLine(Consumer<MutableComponent> rows, String key, double fraction, ChatFormatting color,
            MutableComponent value) {
        int full = Mth.clamp((int) Math.round(fraction * 10), 0, 10);
        var row = text("goggles." + key).withStyle(ChatFormatting.GRAY)
                .append(text("goggles." + key + "_dots").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("|".repeat(full)).withStyle(color))
                .append(Component.literal("|".repeat(10 - full)).withStyle(ChatFormatting.DARK_GRAY))
                .append("  ").append(value.withStyle(color));
        rows.accept(row);
    }

    private static long percent(double fraction) {
        return Math.round(fraction * 100);
    }

    private static String decimals(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        climate.write(tag);
        if (species != null) tag.putString("Species", species.id);
        tag.putInt("EggCount", eggCount);
        tag.putBoolean("Cooked", cooked);
        tag.putBoolean("Completed", completed);
        tag.putDouble("Progress", progress);
        tag.putDouble("ThermalExposure", thermalExposure);
        if (!clientPacket) return;
        tag.putInt("Status", status.ordinal());
        tag.putInt("Problem", layout.problem().ordinal());
        tag.putLong("ProblemPos", layout.problemPos().asLong());
        if (layout.fan() != null) tag.putLong("FanPos", layout.fan().asLong());
        tag.putBoolean("Sealed", layout.sealed());
        tag.putInt("Condition", condition.ordinal());
        tag.putBoolean("Mist", climate.mist);
        tag.putDouble("Fraction", incubationFraction);
        tag.putDouble("CookingFraction", cookingFraction);
        tag.putInt("Remaining", remainingSeconds);
        tag.putBoolean("OutOfWater", outOfWater);
        tag.putBoolean("FanSlow", fanSlow);
        tag.putBoolean("NestSlow", nestSlow);
        tag.putFloat("VisualVelocity", visualVelocity);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        climate.read(tag);
        species = Species.byName(tag.getString("Species"));
        eggCount = Mth.clamp(tag.getInt("EggCount"), 0, 4);
        cooked = tag.getBoolean("Cooked");
        completed = tag.getBoolean("Completed");
        progress = Math.max(0, tag.getDouble("Progress"));
        thermalExposure = Math.max(0, tag.getDouble("ThermalExposure"));
        if (!clientPacket) {
            dirty = true;
            return;
        }
        status = Status.values()[Mth.clamp(tag.getInt("Status"), 0, Status.values().length - 1)];
        var problem = IncubatorStructure.Problem.values()[Mth.clamp(tag.getInt("Problem"), 0,
                IncubatorStructure.Problem.values().length - 1)];
        layout = new IncubatorStructure.Layout(problem, BlockPos.of(tag.getLong("ProblemPos")),
                tag.contains("FanPos") ? BlockPos.of(tag.getLong("FanPos")) : null, tag.getBoolean("Sealed"));
        condition = IncubatorClimate.Temperature.values()[Mth.clamp(tag.getInt("Condition"), 0, 4)];
        climate.mist = tag.getBoolean("Mist");
        incubationFraction = tag.getDouble("Fraction");
        cookingFraction = tag.getDouble("CookingFraction");
        remainingSeconds = tag.getInt("Remaining");
        outOfWater = tag.getBoolean("OutOfWater");
        fanSlow = tag.getBoolean("FanSlow");
        nestSlow = tag.getBoolean("NestSlow");
        visualVelocity = tag.getFloat("VisualVelocity");
    }

    private enum Status {
        UNFORMED, UNSEALED, IDLE, WAITING, INCUBATING, OVERHEATING, COOKING, COOKED,
        READY, NEEDS_RELEASE, HATCH_BLOCKED, COMPLETED, OCCUPIED
    }
}
