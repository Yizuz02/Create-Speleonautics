package com.speleonautics.incubator;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import java.util.Locale;
import net.minecraft.network.chat.MutableComponent;

final class IncubatorDisplaySource extends SingleLineDisplaySource {
    enum Reading {
        PROGRESS, TEMPERATURE, HUMIDITY, SPECIES, COUNT, REMAINING, STATUS, COOKING;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Reading reading;

    IncubatorDisplaySource(Reading reading) {
        this.reading = reading;
    }

    @Override
    protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
        if (context.getSourceBlockEntity() instanceof RotatingNestBlockEntity nest) return nest.display(reading);
        var pos = context.getSourcePos();
        var level = context.level();
        var nest = IncubatorStructure.panelController(level, pos, level.getBlockState(pos));
        return nest == null ? EMPTY_LINE : nest.display(reading);
    }

    @Override
    protected boolean allowsLabeling(DisplayLinkContext context) {
        return true;
    }
}
