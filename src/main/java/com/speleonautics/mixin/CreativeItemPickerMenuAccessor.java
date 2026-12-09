package com.speleonautics.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = CreativeModeInventoryScreen.ItemPickerMenu.class, remap = false)
public interface CreativeItemPickerMenuAccessor {
    @Invoker("getRowIndexForScroll")
    int speleonautics$getRowIndexForScroll(float scrollOffset);
}
