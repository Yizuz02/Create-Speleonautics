package com.speleonautics.compat;

import com.speleonautics.Speleonautics;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class RedstoneMagnetRecipeHandler {
    private static final ResourceLocation MAGNET_RECIPE =
            ResourceLocation.fromNamespaceAndPath("simulated", "redstone_magnet");
    private static final ResourceLocation SCARLET_NEODYMIUM =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "scarlet_neodymium_ingot");
    private static final ResourceLocation AZURE_NEODYMIUM =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "azure_neodymium_ingot");
    private static final ResourceLocation INDUSTRIAL_IRON_BLOCK =
            ResourceLocation.fromNamespaceAndPath("create", "industrial_iron_block");

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new MagnetRecipeReplacer(event.getServerResources()));
    }

    private static final class MagnetRecipeReplacer extends SimplePreparableReloadListener<Void> {
        private final ReloadableServerResources serverResources;

        private MagnetRecipeReplacer(ReloadableServerResources serverResources) {
            this.serverResources = serverResources;
        }

        @Override
        protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
            return null;
        }

        @Override
        protected void apply(Void unused, ResourceManager resourceManager, ProfilerFiller profiler) {
            try {
                replaceRecipe(this.serverResources);
            } catch (Exception exception) {
                Speleonautics.LOGGER.error("Failed to replace the redstone magnet recipe", exception);
            }
        }

        private static void replaceRecipe(ReloadableServerResources serverResources) {
            RecipeManager recipeManager = serverResources.getRecipeManager();
            RecipeHolder<?> holder = recipeManager.byKey(MAGNET_RECIPE).orElse(null);
            if (holder == null || !(holder.value() instanceof ShapelessRecipe original)) {
                return;
            }

            Item scarlet = BuiltInRegistries.ITEM.get(SCARLET_NEODYMIUM);
            Item azure = BuiltInRegistries.ITEM.get(AZURE_NEODYMIUM);
            if (scarlet == Items.AIR || azure == Items.AIR) {
                return;
            }
            Item industrialIron = BuiltInRegistries.ITEM.get(INDUSTRIAL_IRON_BLOCK);

            NonNullList<Ingredient> ingredients = NonNullList.create();
            ingredients.addAll(original.getIngredients());

            int plateSlot = -1;
            for (int i = 0; i < ingredients.size(); i++) {
                Ingredient ingredient = ingredients.get(i);
                boolean matchesIron = industrialIron != Items.AIR && ingredient.test(new ItemStack(industrialIron));
                boolean matchesRedstone = ingredient.test(new ItemStack(Items.REDSTONE));
                if (!matchesIron && !matchesRedstone) {
                    plateSlot = i;
                    break;
                }
            }
            if (plateSlot < 0) {
                Speleonautics.LOGGER.warn("Could not find the copper plate ingredient in the redstone magnet recipe; leaving it unchanged");
                return;
            }

            ingredients.set(plateSlot, Ingredient.of(scarlet, azure));

            ShapelessRecipe replacement = new ShapelessRecipe(
                    original.getGroup(),
                    original.category(),
                    original.getResultItem(serverResources.getRegistryLookup()),
                    ingredients);

            List<RecipeHolder<?>> recipes = new ArrayList<>(recipeManager.getRecipes());
            recipes.removeIf(recipe -> recipe.id().equals(MAGNET_RECIPE));
            recipes.add(new RecipeHolder<>(MAGNET_RECIPE, replacement));
            recipeManager.replaceRecipes(recipes);

            Speleonautics.LOGGER.info("Redstone magnet recipe now requires scarlet or azure neodymium");
        }
    }
}
