package com.aranaira.magichem.entities;

import com.aranaira.magichem.registry.EntitiesRegistry;
import com.aranaira.magichem.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

public class ThrownTreasureBombEntity extends ThrowableItemProjectile {
    public static final ItemStack DISPLAY_STACK = new ItemStack(ItemRegistry.TREASURE_BOMB.get());
    private Player sourcePlayer = null;

    public ThrownTreasureBombEntity(EntityType<? extends ThrowableItemProjectile> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    public void setSourcePlayer(Player pPlayer) {
        sourcePlayer = pPlayer;
    }

    @Override
    public void tick() {
        super.tick();
    }

    @Override
    protected void onHit(HitResult pResult) {
        super.onHit(pResult);
        kill();
    }

    @Override
    protected void onHitEntity(EntityHitResult pResult) {
        if(!level().isClientSide()) {
            TreasureBombExplosionEntity tbee = new TreasureBombExplosionEntity(EntitiesRegistry.TREASURE_BOMB_EXPLOSION_ENTITY.get(), level());
            tbee.setInitiatingPlayer(sourcePlayer);
            tbee.setTargetPos(new BlockPos(pResult.getEntity().getBlockX(), pResult.getEntity().getBlockY(), pResult.getEntity().getBlockZ()));
            tbee.setPos(pResult.getLocation().x(), pResult.getLocation().y(), pResult.getLocation().z());
            level().addFreshEntity(tbee);
        }

        super.onHitEntity(pResult);
    }

    @Override
    protected void onHitBlock(BlockHitResult pResult) {
        if(!level().isClientSide()){
            TreasureBombExplosionEntity tbee = new TreasureBombExplosionEntity(EntitiesRegistry.TREASURE_BOMB_EXPLOSION_ENTITY.get(), level());
            tbee.setInitiatingPlayer(sourcePlayer);
            tbee.setTargetPos(new BlockPos((int)Math.round(pResult.getLocation().x()), (int)Math.round(pResult.getLocation().y()), (int)Math.round(pResult.getLocation().z())));
            tbee.setPos(pResult.getLocation().x(), pResult.getLocation().y(), pResult.getLocation().z());
            level().addFreshEntity(tbee);
        }

        super.onHitBlock(pResult);
    }

    @Override
    public ItemStack getItem() {
        return DISPLAY_STACK;
    }

    @Override
    protected ItemStack getItemRaw() {
        return DISPLAY_STACK;
    }

    @Override
    protected Item getDefaultItem() {
        return DISPLAY_STACK.getItem();
    }

    @Override
    public boolean hurt(DamageSource pSource, float pAmount) {
        if(pSource.typeHolder().is(DamageTypes.FELL_OUT_OF_WORLD))
            return super.hurt(pSource, pAmount);
        return false;
    }
}
