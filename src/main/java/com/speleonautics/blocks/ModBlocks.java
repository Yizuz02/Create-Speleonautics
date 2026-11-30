package com.speleonautics.blocks;

import com.speleonautics.Speleonautics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, Speleonautics.MOD_ID);
    public static final DeferredHolder<Block, Block> HARNESS_PANEL =
            BLOCKS.register("harness_panel", HarnessPanelBlock::new);

    private ModBlocks() {
    }
}
