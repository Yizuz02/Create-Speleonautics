package com.speleonautics;

import com.mojang.logging.LogUtils;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.blocks.ThrusterHarnessBlock;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.entities.ModEntities;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.items.ModCreativeTabs;
import com.speleonautics.items.ModItems;
import com.speleonautics.items.ThrusterHarnessItem;
import com.speleonautics.menu.ModMenus;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Speleonautics.MOD_ID)
public class Speleonautics {
    public static final String MOD_ID = "speleonautics";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    public Speleonautics(IEventBus modEventBus, ModContainer container) {
        ReinforcedBeltConfig.register(container);
        IncubatorContent.register(modEventBus, container);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ThrusterHarnessItem.COMPONENTS.register(modEventBus);
        modEventBus.addListener(ThrusterHarnessBlock::registerCapabilities);
        ModCreativeTabs.TABS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
