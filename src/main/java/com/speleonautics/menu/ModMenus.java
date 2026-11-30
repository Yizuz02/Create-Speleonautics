package com.speleonautics.menu;

import com.speleonautics.Speleonautics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Speleonautics.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<TremorsaurusMenu>> TREMORSAURUS_EQUIPMENT = MENUS.register(
            "tremorsaurus_equipment", () -> IMenuTypeExtension.create(TremorsaurusMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<SubterranodonBarrelMenu>> SUBTERRANODON_BARREL =
            MENUS.register("subterranodon_barrel", () -> new MenuType<>(SubterranodonBarrelMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<PrimordialFilterMenu>> PRIMORDIAL_FILTER =
            MENUS.register("primordial_filter", () -> IMenuTypeExtension.create(PrimordialFilterMenu::new));

    private ModMenus() {
    }
}
