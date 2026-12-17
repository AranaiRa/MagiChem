package com.aranaira.magichem.entities;

import com.aranaira.magichem.MagiChemMod;
import com.aranaira.magichem.data.MagiChemDamageTypes;
import com.mna.api.capabilities.IPlayerProgression;
import com.mna.api.entities.DamageHelper;
import com.mna.api.particles.MAParticleType;
import com.mna.api.particles.ParticleInit;
import com.mna.api.tools.MATags;
import com.mna.capabilities.playerdata.progression.PlayerProgressionProvider;
import com.mna.spells.components.ComponentMagicDamage;
import com.mna.tools.BlockUtils;
import com.mna.tools.SummonUtils;
import com.mna.tools.math.Vector3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.data.ForgeEntityTypeTagsProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.network.NetworkHooks;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import vectorwing.farmersdelight.common.tag.ForgeTags;

import java.util.*;

public class TreasureBombExplosionEntity extends Entity implements IEntityAdditionalSpawnData {
    public TreasureBombExplosionEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    private static final Random r = new Random();
    private BlockPos targetPos = null;
    private final ArrayList<BlockPos> scannedBlocks = new ArrayList<>();
    private final ArrayList<LivingEntity> scannedMobs = new ArrayList<>();
    private UUID initiatingPlayer = null;
    private Player initiatingPlayerResolved = null;
    private LazyOptional<ICuriosItemHandler> curiosInventory = null;

    public void setTargetPos(BlockPos pTargetPos) {
        targetPos = pTargetPos;
    }

    @Override
    protected void defineSynchedData() {

    }

    @Override
    protected void readAdditionalSaveData(CompoundTag pCompound) {
        if(pCompound.contains("targetPos"))
            targetPos = BlockPos.of(pCompound.getLong("targetPos"));
        if(pCompound.contains("initiatingPlayer"))
            initiatingPlayer = pCompound.getUUID("initiatingPlayer");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag pCompound) {
        if(targetPos != null)
            pCompound.putLong("targetPos", targetPos.asLong());
        if(initiatingPlayer != null)
            pCompound.putUUID("initiatingPlayer", initiatingPlayer);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        buffer.writeLong(targetPos != null ? targetPos.asLong() : 0);
        buffer.writeUUID(initiatingPlayer);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf additionalData) {
        long pos = additionalData.readLong();
        targetPos = BlockPos.of(pos);
        initiatingPlayer = additionalData.readUUID();
    }

    public void setInitiatingPlayer(Player pPlayer){
        initiatingPlayer = pPlayer.getUUID();
        initiatingPlayerResolved = pPlayer;
    }

    @Override
    public void tick() {
        super.tick();

        //particles
        if(level().isClientSide()) {
            Vector3 center = new Vector3(targetPos.getX(), targetPos.getY(), targetPos.getZ());
            int ts = (level().getDayTime() < 12000 || level().getDayTime() > 23000) ? 3 : 1;

            for (int i = 0; i < 70; i++) {
                double x = (r.nextDouble() - 0.5) * 4;
                double y = (r.nextDouble() - 0.5) * 4;
                double z = (r.nextDouble() - 0.5) * 4;
                Vector3 speed = new Vector3(x, y, z).normalize().scale(2.0f + r.nextFloat());

                int c = r.nextInt(20) - 10;
                level().addParticle(new MAParticleType(ParticleInit.SPARKLE_LERP_POINT.get())
                                .setColor(228 + c, 139 + c, Math.max(0,c), 255)
                                .setScale(0.12f).setMaxAge(100 + r.nextInt(60)),
                        center.x + speed.x, center.y + speed.y, center.z + speed.z,
                        center.x + speed.x, center.y + speed.y - r.nextFloat(), center.z + speed.z);
                if(i % 3 == 0) {
                    level().addParticle(new MAParticleType(ParticleInit.DUST_LERP.get())
                                    .setColor(22, 14, 0, 128)
                                    .setScale(1.0f).setMaxAge(100 + r.nextInt(60) * 2),
                            center.x + speed.x, center.y + speed.y, center.z + speed.z,
                            center.x + speed.x, center.y + speed.y + r.nextFloat(2.0f), center.z + speed.z);
                }
            }

            level().addParticle(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1.0D, 0.0D, 0.0D);
            level().addParticle(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1.0D, 0.0D, 0.0D);
        }
        //execution
        else {
            int tier = 0;
            if (initiatingPlayer != null && initiatingPlayerResolved == null) {
                initiatingPlayerResolved = level().getPlayerByUUID(initiatingPlayer);
            }
            if(initiatingPlayerResolved != null) {
                final LazyOptional<IPlayerProgression> capability = initiatingPlayerResolved.getCapability(PlayerProgressionProvider.PROGRESSION);
                if(capability.isPresent() && capability.resolve().isPresent()) {
                    tier = capability.resolve().get().getTier();
                }
            }
            if (initiatingPlayerResolved != null && curiosInventory == null) {
                curiosInventory = CuriosApi.getCuriosInventory(initiatingPlayerResolved);
            }

            scanBlocksAroundTarget();

            for (BlockPos pos : scannedBlocks) {
                BlockUtils.destroyBlock(initiatingPlayerResolved, level(), pos, true, false, 3 + tier, BlockUtils.tierFromHarvestLevel(3));
            }

            scanAndKillMobs(tier);

            float f = 0.2f + r.nextFloat() * 0.1f;
            level().playSound((Player) null, targetPos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 4.0F, f);

            level().playSound((Player) null, targetPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, f);
            level().playSound((Player) null, targetPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, f * 0.5f);
            level().playSound((Player) null, targetPos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, f * 0.25f);
        }

        kill();
    }

    private void scanBlocksAroundTarget() {
        int tX = targetPos.getX();
        int tY = targetPos.getY();
        int tZ = targetPos.getZ();

        for(int y=tY-2;y<=tY+2;y++) {
            for(int z=tZ-2;z<=tZ+2;z++) {
                for (int x=tX-2;x<=tX+2;x++) {
                    boolean bT = y == tY + 2;
                    boolean bB = y == tY - 2;
                    boolean bL = z == tZ + 2;
                    boolean bR = z == tZ - 2;
                    boolean bF = x == tX + 2;
                    boolean bK = x == tX - 2;

                    //Skip the border BlockPos to make this look a bit more spherical
                    if((bT && bF) || (bT && bK) || (bT && bL) || (bT && bR) ||
                       (bB && bF) || (bB && bK) || (bB && bL) || (bB && bR) ||
                       (bF && bL) || (bF && bR) || (bK && bL) || (bK && bR))
                        continue;

                    BlockPos posQuery = new BlockPos(x,y,z);
                    BlockState stateQuery = level().getBlockState(posQuery);
                    if(!stateQuery.isAir()) {
                        scannedBlocks.add(posQuery);
                    }
                }
            }
        }
    }

    private void scanAndKillMobs(int pTier) {
        int tX = targetPos.getX();
        int tY = targetPos.getY();
        int tZ = targetPos.getZ();

        final List<LivingEntity> entities = level().getEntitiesOfClass(LivingEntity.class, new AABB(tX - 4, tY - 4, tZ - 4, tX + 4, tY + 4, tZ + 4));

        for(LivingEntity e : entities) {
            if(!(e instanceof Player)) {
                boolean isSummon = SummonUtils.isSummon(e);
                boolean isBoss = e.getType().is(Tags.EntityTypes.BOSSES);
                DamageSource ds = DamageHelper.createSourcedType(MagiChemDamageTypes.TREASURE_BOMB, level().registryAccess(), initiatingPlayerResolved);
                int baseLoops = (3+pTier)*2;

                if(!isSummon && !isBoss) {
                    float playerLootingLevel = net.minecraftforge.common.ForgeHooks.getLootingLevel(e, initiatingPlayerResolved, ds);
                    int loops = Math.round(baseLoops * (1f / Math.min(4f, playerLootingLevel + 1f)));
                    e.hurt(ds, 70);
                    if(e.isDeadOrDying()) {
                        for(int i=0; i<loops; i++) {
                            e.dropFromLootTable(ds, true);
                        }
                        e.dropCustomDeathLoot(ds, 3 + pTier, true);
                    }
                }
            }
        }
    }
}
