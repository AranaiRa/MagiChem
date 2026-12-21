package com.aranaira.magichem.entities;

import com.aranaira.magichem.registry.BlockRegistry;
import com.aranaira.magichem.registry.ItemRegistry;
import com.aranaira.magichem.registry.MobEffectsRegistry;
import com.mna.api.capabilities.IPlayerProgression;
import com.mna.api.faction.IFaction;
import com.mna.capabilities.playerdata.progression.PlayerProgressionProvider;
import com.mna.tools.math.Vector3;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.LazyOptional;

import java.util.List;

public class ThrownAcidFlaskEntity extends ThrowableItemProjectile {
    public static final ItemStack[] DISPLAY_STACKS = new ItemStack[5];
    private Player sourcePlayer = null;
    private int acidStrength = 1;

    public ThrownAcidFlaskEntity(EntityType<? extends ThrowableItemProjectile> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    public void configure(Player pPlayer, int pAcidStrength) {
        sourcePlayer = pPlayer;
        acidStrength = pAcidStrength;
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

    protected void generateParticles(Level pLevel) {

    }

    protected void pulseAcidEffect(Vec3 pEpicenter) {
        AABB targetArea = new AABB(
                pEpicenter.x - 2, pEpicenter.y - 2, pEpicenter.z - 2,
                pEpicenter.x + 2, pEpicenter.y + 2, pEpicenter.z + 2
        );

        final List<LivingEntity> allEntitiesInRange = level().getEntitiesOfClass(LivingEntity.class, targetArea);

        for(LivingEntity e : allEntitiesInRange) {
            if(e != sourcePlayer) {
                MobEffectInstance mei = new MobEffectInstance(MobEffectsRegistry.DISSOLUTION.get(), 600, acidStrength - 1, true, true);
                e.addEffect(mei);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult pResult) {
        if(!level().isClientSide()) {
            generateParticles(level());
            pulseAcidEffect(pResult.getLocation());
        }

        super.onHitEntity(pResult);
    }

    @Override
    protected void onHitBlock(BlockHitResult pResult) {
        if(!level().isClientSide()){
            generateParticles(level());
            pulseAcidEffect(pResult.getLocation());
        }

        super.onHitBlock(pResult);
    }

    @Override
    public ItemStack getItem() {
        return DISPLAY_STACKS[Math.min(4,Math.max(0,acidStrength))];
    }

    @Override
    protected ItemStack getItemRaw() {
        return DISPLAY_STACKS[Math.min(4,Math.max(0,acidStrength))];
    }

    @Override
    protected Item getDefaultItem() {
        return DISPLAY_STACKS[Math.min(4,Math.max(0,acidStrength))].getItem();
    }

    @Override
    public boolean hurt(DamageSource pSource, float pAmount) {
        if(pSource.typeHolder().is(DamageTypes.FELL_OUT_OF_WORLD))
            return super.hurt(pSource, pAmount);
        return false;
    }

    static {
        DISPLAY_STACKS[0] = new ItemStack(Items.GLASS_BOTTLE);
        DISPLAY_STACKS[1] = new ItemStack(ItemRegistry.ACID_FLASK_SIMPLE.get());
        DISPLAY_STACKS[2] = new ItemStack(ItemRegistry.ACID_FLASK_FORTIS.get());
        DISPLAY_STACKS[3] = new ItemStack(ItemRegistry.ACID_FLASK_REGIA.get());
        DISPLAY_STACKS[4] = new ItemStack(ItemRegistry.ACID_FLASK_VITRIOL.get());
    }
}
