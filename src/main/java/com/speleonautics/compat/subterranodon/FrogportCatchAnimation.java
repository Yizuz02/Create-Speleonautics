package com.speleonautics.compat.subterranodon;

import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record FrogportCatchAnimation(long startedAt, ItemStack box, Vec3 catchPoint) {
    public static final int EXTEND_TICKS = 5;
    public static final int DURATION = 15;

    static void play(FrogportBlockEntity frogport, long gameTime, ItemStack box, Vec3 worldReleasePoint) {
        var subLevel = Sable.HELPER.getContaining(frogport);
        Vec3 catchPoint = subLevel == null ? worldReleasePoint
                : subLevel.logicalPose().transformPositionInverse(worldReleasePoint);
        ((Access) frogport).speleonautics$setCatch(new FrogportCatchAnimation(gameTime, box, catchPoint));
        frogport.sendData();
        Speleonautics.LOGGER.debug("[Subterranodon] Started Frogport tongue catch at {} from {}",
                frogport.getBlockPos(), worldReleasePoint);
    }

    public boolean active(Level level) {
        long elapsed = level.getGameTime() - this.startedAt;
        return elapsed >= 0 && elapsed < DURATION;
    }

    public interface Access {
        @Nullable FrogportCatchAnimation speleonautics$getCatch();

        void speleonautics$setCatch(@Nullable FrogportCatchAnimation animation);
    }
}
