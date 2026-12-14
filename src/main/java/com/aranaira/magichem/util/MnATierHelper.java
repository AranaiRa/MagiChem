package com.aranaira.magichem.util;

import com.aranaira.magichem.MagiChemMod;
import com.aranaira.magichem.recipe.ExaltationRecipe;
import com.aranaira.magichem.recipe.SublimationRecipe;
import com.mna.api.recipes.IMARecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;

// The MnA tier shown on MagiChem items' tooltips: the lowest tier among the recipes that make the item,
// counting MnA's own recipe types plus Sublimation and Exaltation (the Nexus and Prime Aggregator hide those
// recipes above the player's MnA tier).  When MagiChem ships recipes for the item, only those count.
// Worked out once per item, and again after the client receives new recipes.
public class MnATierHelper {
    private static final HashMap<Item, Integer> cachedTiers = new HashMap<>();

    public static int getTier(Level level, Item item) {
        return cachedTiers.computeIfAbsent(item, i -> resolveTier(level, i));
    }

    public static void clearCache() {
        cachedTiers.clear();
    }

    private static boolean setsTier(Recipe<?> recipe) {
        if (recipe instanceof SublimationRecipe || recipe instanceof ExaltationRecipe) {
            return true;
        }
        ResourceLocation serializerId = ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer());
        return serializerId != null && serializerId.getNamespace().equals("mna");
    }

    private static int resolveTier(Level level, Item item) {
        RegistryAccess access = level.registryAccess();
        boolean anyOwnRecipe = false;
        int lowest = Integer.MAX_VALUE;
        int lowestOwn = Integer.MAX_VALUE;

        for (Recipe<?> recipe : level.getRecipeManager().getRecipes()) {
            ItemStack result = recipe.getResultItem(access);
            if (result == null || result.getItem() != item) {
                continue;
            }
            boolean own = recipe.getId().getNamespace().equals(MagiChemMod.MODID);
            if (own) {
                anyOwnRecipe = true;
            }
            if (recipe instanceof IMARecipe maRecipe && setsTier(recipe)) {
                lowest = Math.min(lowest, maRecipe.getTier());
                if (own) {
                    lowestOwn = Math.min(lowestOwn, maRecipe.getTier());
                }
            }
        }

        int chosen = anyOwnRecipe ? lowestOwn : lowest;
        return chosen == Integer.MAX_VALUE ? 0 : chosen;
    }

}