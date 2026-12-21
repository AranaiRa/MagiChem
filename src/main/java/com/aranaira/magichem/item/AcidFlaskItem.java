package com.aranaira.magichem.item;

import com.aranaira.magichem.entities.ThrownAcidFlaskEntity;
import com.aranaira.magichem.entities.ThrownThunderstoneEntity;
import com.aranaira.magichem.registry.EntitiesRegistry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class AcidFlaskItem extends TooltipLoreItem {
    private final int acidStrength;

    public AcidFlaskItem(Properties pProperties, int pAcidStrength) {
        super(pProperties);
        acidStrength = pAcidStrength;
    }

    public int getAcidStrength() {
        return acidStrength;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
        pLevel.playSound((Player)null, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (pLevel.getRandom().nextFloat() * 0.4F + 0.8F));ItemStack itemstack = pPlayer.getItemInHand(pHand);
        if (!pLevel.isClientSide) {
            ThrownAcidFlaskEntity afe = new ThrownAcidFlaskEntity(EntitiesRegistry.THROWN_ACID_FLASK_ENTITY.get(), pLevel);
            afe.setItem(itemstack);
            afe.shootFromRotation(pPlayer, pPlayer.getXRot(), pPlayer.getYRot(), 0.0F, 1.5F, 1.0F);
            afe.setPos(pPlayer.getX(), pPlayer.getEyeY(), pPlayer.getZ());
            afe.configure(pPlayer, acidStrength);
            pLevel.addFreshEntity(afe);
        }

        pPlayer.awardStat(Stats.ITEM_USED.get(this));
        if (!pPlayer.getAbilities().instabuild) {
            itemstack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(itemstack, pLevel.isClientSide());
    }
}
