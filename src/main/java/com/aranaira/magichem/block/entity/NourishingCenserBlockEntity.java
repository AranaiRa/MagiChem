package com.aranaira.magichem.block.entity;

import com.aranaira.magichem.MagiChemMod;
import com.aranaira.magichem.config.ServerConfig;
import com.aranaira.magichem.foundation.IKeepsInventoryOnBreak;
import com.aranaira.magichem.foundation.IMateriaProvisionRequester;
import com.aranaira.magichem.foundation.Triplet;
import com.aranaira.magichem.foundation.saveddata.CenserWorkingAreasSD;
import com.aranaira.magichem.gui.NourishingCenserMenu;
import com.aranaira.magichem.item.MateriaItem;
import com.aranaira.magichem.networking.ParticleSpawnAnointingS2CPacket;
import com.aranaira.magichem.registry.BlockEntitiesRegistry;
import com.aranaira.magichem.registry.BlockRegistry;
import com.aranaira.magichem.registry.ItemRegistry;
import com.aranaira.magichem.util.InventoryHelper;
import com.aranaira.magichem.util.render.ColorUtils;
import com.mna.api.particles.MAParticleType;
import com.mna.api.particles.ParticleInit;
import com.mna.items.ItemInit;
import com.mna.items.runes.RuneMarkingPair;
import com.mna.particles.types.movers.ParticleLerpMover;
import com.mna.tools.math.Vector3;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class NourishingCenserBlockEntity extends BlockEntity implements MenuProvider, IKeepsInventoryOnBreak, IMateriaProvisionRequester {
    private int droplets, index;
    private BlockPos cornerOne, cornerTwo;
    private AABB operatingArea;
    private final NonNullList<BlockPos> remainingTargets = NonNullList.create();
    public static final int
        MINIMUM_OPERATING_AREA = 9, MAXIMUM_OPERATING_AREA = 900, LIST_ITERATION_LIMIT = 20,
        SLOT_COUNT = 3,
        SLOT_MARK_PAIR = 0, SLOT_MATERIA_INPUT = 1, SLOT_MATERIA_OUTPUT = 2;
    private boolean isOverlapping = false, resetOperatingAreaToDefaultNextTick = false;
    public static final MateriaItem ESSENTIA_NOURISHING = ItemRegistry.getEssentiaMap(false, false).get("nourishing");
    private static final Random r = new Random();

    protected ItemStackHandler itemHandler = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if(slot == SLOT_MARK_PAIR) {
                final ItemStack markStack = getStackInSlot(SLOT_MARK_PAIR);
                if(markStack.isEmpty() || !markStack.hasTag()) {
                    resetOperatingAreaToDefaultNextTick = true;
                } else {
                    CompoundTag nbt = markStack.getTag();
                    if(nbt != null && nbt.contains("mark")) {
                        readAABB(nbt.getCompound("mark"));
                        resetOperatingAreaToDefaultNextTick = false;
                    } else {
                        resetOperatingAreaToDefaultNextTick = true;
                    }
                    index = -1;
                }
            }
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if(slot == SLOT_MATERIA_INPUT) {
                if(stack.getItem() == ItemRegistry.DEBUG_ORB.get())
                    return true;
                else if(stack.getItem() instanceof MateriaItem mi) {
                    return mi == ESSENTIA_NOURISHING;
                }
            }
            if(slot == SLOT_MARK_PAIR) {
                return stack.getItem() == ItemInit.RUNE_MARKING_PAIR.get();
            }
            return false;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if(slot == SLOT_MATERIA_INPUT) {
                if(InventoryHelper.hasCustomModelData(itemHandler.getStackInSlot(SLOT_MATERIA_INPUT)))
                    return ItemStack.EMPTY;
            }

            return super.extractItem(slot, amount, simulate);
        }
    };

    @NotNull
    private static void createDefaultAABB(NourishingCenserBlockEntity pEntity, BlockPos pPos) {
        pEntity.operatingArea = new AABB(pPos.offset(-8, -1, -8), pPos.offset(8, 1, 8));
        pEntity.cornerOne = new BlockPos((int)pEntity.operatingArea.minX, (int)pEntity.operatingArea.minY, (int)pEntity.operatingArea.minZ);
        pEntity.cornerTwo = new BlockPos((int)pEntity.operatingArea.maxX, (int)pEntity.operatingArea.maxY, (int)pEntity.operatingArea.maxZ);
    }

    private LazyOptional<IItemHandler> lazyItemHandler = LazyOptional.empty();

    public NourishingCenserBlockEntity(BlockPos pPos, BlockState pBlockState) {
        super(BlockEntitiesRegistry.NOURISHING_CENSER_BE.get(), pPos, pBlockState);
    }

    private boolean readAABB(CompoundTag tag) {
        if(tag.contains("minx") && tag.contains("miny") && tag.contains("minz") && tag.contains("maxx") && tag.contains("maxy") && tag.contains("maxz")) {
            double minX = tag.getDouble("minx");
            double minY = tag.getDouble("miny");
            double minZ = tag.getDouble("minz");
            double maxX = tag.getDouble("maxx");
            double maxY = tag.getDouble("maxy");
            double maxZ = tag.getDouble("maxz");

            cornerOne = new BlockPos((int)minX, (int)minY, (int)minZ);
            cornerTwo = new BlockPos((int)maxX, (int)maxY, (int)maxZ);
            operatingArea = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

            if(getLevel() != null && !getLevel().isClientSide())
                syncWithLevelData(getLevel(), getBlockPos().asLong(), this);
            return true;
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag nbt) {
        nbt.put("inventory", itemHandler.serializeNBT());
        nbt.putInt("droplets", droplets);
        nbt.putBoolean("isOverlapping", isOverlapping);
        if(cornerOne != null)
            nbt.putLong("cornerOne", cornerOne.asLong());
        if(cornerTwo != null)
            nbt.putLong("cornerTwo", cornerTwo.asLong());
        super.saveAdditional(nbt);
    }

    @Override
    public void load(CompoundTag nbt) {
        super.load(nbt);
        if(nbt.getCompound("inventory").getInt("Size") != itemHandler.getSlots()) {
            ItemStackHandler temp = new ItemStackHandler(nbt.getCompound("inventory").size());
            temp.deserializeNBT(nbt.getCompound("inventory"));
            for(int i=0; i<temp.getSlots(); i++) {
                itemHandler.setStackInSlot(i, temp.getStackInSlot(i));
            }
        } else {
            this.itemHandler.deserializeNBT(nbt.getCompound("inventory"));
        }
        this.droplets = nbt.getInt("droplets");
        if(nbt.contains("cornerOne"))
            cornerOne = BlockPos.of(nbt.getLong("cornerOne"));
        if(nbt.contains("cornerTwo"))
            cornerTwo = BlockPos.of(nbt.getLong("cornerTwo"));
        isOverlapping = nbt.getBoolean("isOverlapping");

        if(cornerOne != null && cornerTwo != null) {
            operatingArea = new AABB(cornerOne, cornerTwo);
        } else {
            createDefaultAABB(this, getBlockPos());
        }

        if(level != null && !level.isClientSide() && level.getServer() != null) {
            syncWithLevelData(level, getBlockPos().asLong(), this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        lazyItemHandler = LazyOptional.of(() -> itemHandler);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag nbt = new CompoundTag();
        nbt.put("inventory", itemHandler.serializeNBT());
        nbt.putInt("droplets", droplets);
        nbt.putBoolean("isOverlapping", isOverlapping);
        if(cornerOne != null)
            nbt.putLong("cornerOne", cornerOne.asLong());
        if(cornerTwo != null)
            nbt.putLong("cornerTwo", cornerTwo.asLong());
        return nbt;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void syncAndSave() {
        this.setChanged();
        this.level.sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), 2);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if(cap == ForgeCapabilities.ITEM_HANDLER) return lazyItemHandler.cast();

        return super.getCapability(cap, side);
    }

    public int getOperatingAreaSize() {
        int deltaX = (int) operatingArea.getXsize() + 1;
        int deltaY = (int) operatingArea.getYsize() + 1;
        int deltaZ = (int) operatingArea.getZsize() + 1;

        return deltaX * deltaY * deltaZ;
    }

    public boolean isOperatingAreaTooSmall() {
        return getOperatingAreaSize() < 9;
    }

    public boolean isOperatingAreaTooLarge() {
        return getOperatingAreaSize() > 900;
    }

    public AABB getOperatingArea() {
        return operatingArea;
    }

    public int getDroplets() {
        return droplets;
    }

    public float getDropletsPercent() {
        return (float)droplets / (float)(getDropletsMaximum());
    }

    public int getTickModulus() {
        float lerp = (getOperatingAreaSize() - MINIMUM_OPERATING_AREA) / (float)(MAXIMUM_OPERATING_AREA - MINIMUM_OPERATING_AREA);
        lerp = Math.max(0, Math.min(1, lerp * 2));
        float weightedLerp = 1f - ((1f - lerp) * (1f - lerp) * (1f - lerp));

        final int rounded = ServerConfig.nourishingCenserMinimumTickDelay + Math.round(weightedLerp * (ServerConfig.nourishingCenserMaximumTickDelay - ServerConfig.nourishingCenserMinimumTickDelay));
        return Math.max(1, rounded);
    }

    public int getMateriaCost() {
        if(operatingArea == null) {
            createDefaultAABB(this, getBlockPos());
        }

        float lerp = (getOperatingAreaSize() - MINIMUM_OPERATING_AREA) / (float)(MAXIMUM_OPERATING_AREA - MINIMUM_OPERATING_AREA);
        lerp = Math.max(0, Math.min(1, lerp * 2));
        float weightedLerp = 1f - ((1f - lerp) * (1f - lerp) * (1f - lerp));

        final int rounded = ServerConfig.nourishingCenserMinimumMateriaCost + Math.round(weightedLerp * (ServerConfig.nourishingCenserMaximumMateriaCost - ServerConfig.nourishingCenserMinimumMateriaCost));
        return Math.max(1, rounded);
    }

    public boolean isOverlapping() {
        return isOverlapping;
    }

    @Override
    public void packDataToBlockItem() {
        ItemStack stack = new ItemStack(BlockRegistry.NOURISHING_CENSER.get());

        CompoundTag nbt = new CompoundTag();
        nbt.put("inventory", itemHandler.serializeNBT());
        nbt.putInt("droplets", droplets);
        if(cornerOne != null)
            nbt.putLong("cornerOne", cornerOne.asLong());
        if(cornerTwo != null)
            nbt.putLong("cornerTwo", cornerTwo.asLong());

        stack.setTag(nbt);

        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
    }

    @Override
    public void unpackDataFromNBT(CompoundTag pNBT) {
        if(pNBT.contains("inventory")) {
            CompoundTag inventoryTag = pNBT.getCompound("inventory");
            int size = inventoryTag.getInt("Size");
            if (size == SLOT_COUNT) {
                itemHandler.deserializeNBT(inventoryTag);
            } else if (getLevel() != null && getLevel().isClientSide()) {
                final LocalPlayer player = Minecraft.getInstance().player;
                if (player != null) {
                    MutableComponent msg = Component.translatable("feedback.warning.inventory_size_mismatch.part1")
                            .append(Component.translatable("block.magichem.grand_centrifuge").withStyle(ChatFormatting.GOLD))
                            .append(Component.translatable("feedback.warning.inventory_size_mismatch.part2"));
                    player.displayClientMessage(msg, false);
                }
            }
        }
        if (pNBT.contains("droplets")) {
            droplets = pNBT.getInt("grime");
        }
        if (pNBT.contains("cornerOne") && pNBT.contains("cornerTwo")) {
            cornerOne = BlockPos.of(pNBT.getLong("cornerOne"));
            cornerTwo = BlockPos.of(pNBT.getLong("cornerTwo"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.empty();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        return new NourishingCenserMenu(pContainerId, pPlayerInventory, this, new SimpleContainerData(0));
    }

    public static <T extends BlockEntity> void tick(Level pLevel, BlockPos pPos, BlockState pState, T t) {
        if(t instanceof NourishingCenserBlockEntity entity) {
            if(pLevel.isClientSide()) {
                if(entity.droplets >= entity.getMateriaCost()) {
                    if (pLevel.getGameTime() % 8 == 0) {
                        int[] color = ColorUtils.getRGBAIntTintFromPackedInt(0x7cc55f);
                        Vector3 origin = new Vector3(pPos.getX() + 0.5, pPos.getY() + 0.375, pPos.getZ() + 0.5);

                        double spreadRadius = 0.015625d;

                        double x = r.nextDouble() * spreadRadius * 2 - spreadRadius;
                        double z = r.nextDouble() * spreadRadius * 2 - spreadRadius;

                        Vector3 pos = origin.add(new Vector3(x, 0.325, z));

                        pLevel.addParticle(new MAParticleType(ParticleInit.DUST_LERP.get())
                                        .setScale(0.0625f).setMaxAge(96)
                                        .setMover(new ParticleLerpMover(pos.x, pos.y, pos.z, pos.x, pos.y + 0.625, pos.z))
                                        .setColor(color[0], color[1], color[2], 64),
                                pos.x, pos.y, pos.z,
                                0, 0, 0);
                    }
                    if (pLevel.getGameTime() % 6 == 0) {
                        int[] color = ColorUtils.getRGBAIntTintFromPackedInt(0x7cc55f);
                        if (entity.operatingArea == null) {
                            return;
                        }
                        Vector3 origin = new Vector3(
                                entity.operatingArea.minX + (entity.operatingArea.maxX + 1 - entity.operatingArea.minX) * r.nextDouble(),
                                entity.operatingArea.minY + (entity.operatingArea.maxY - entity.operatingArea.minY) * r.nextDouble(),
                                entity.operatingArea.minZ + (entity.operatingArea.maxZ + 1 - entity.operatingArea.minZ) * r.nextDouble()
                        );

                        double spreadRadius = 0.015625d;

                        double x = r.nextDouble() * spreadRadius * 2 - spreadRadius;
                        double z = r.nextDouble() * spreadRadius * 2 - spreadRadius;

                        Vector3 pos = origin.add(new Vector3(x, 0.325, z));

                        pLevel.addParticle(new MAParticleType(ParticleInit.SPARKLE_LERP_POINT.get())
                                        .setScale(0.075f + r.nextFloat(0.075f)).setMaxAge(48 + r.nextInt(48))
                                        .setMover(new ParticleLerpMover(pos.x, pos.y + 1.125, pos.z, pos.x, pos.y + 0.375, pos.z))
                                        .setColor(color[0], color[1], color[2], 255),
                                pos.x, pos.y, pos.z,
                                0, 0, 0);
                    }
                }
            }
            else {
                boolean changed = false;

                if(entity.resetOperatingAreaToDefaultNextTick) {
                    createDefaultAABB(entity, pPos);
                    changed = true;
                    entity.resetOperatingAreaToDefaultNextTick = false;
                }

                if(pLevel.getGameTime() % 120 == 0) {
                    changed = syncWithLevelData(pLevel, pPos.asLong(), entity);
                }

                if(entity.droplets <= getDropletsMaximum() - ServerConfig.nourishingCenserMateriaUnitsPerDram) {
                    ItemStack inputQuery = entity.itemHandler.getStackInSlot(SLOT_MATERIA_INPUT);
                    if(!inputQuery.isEmpty()) {
                        if (inputQuery.getItem() == ItemRegistry.DEBUG_ORB.get()) {
                            int pre = entity.droplets;
                            entity.droplets = getDropletsMaximum();
                            if(pre != entity.droplets)
                                changed = true;
                        }
                        else {
                            ItemStack bottleQuery = entity.itemHandler.getStackInSlot(SLOT_MATERIA_OUTPUT);
                            if(bottleQuery.isEmpty()) {
                                inputQuery.shrink(1);
                                entity.itemHandler.setStackInSlot(SLOT_MATERIA_OUTPUT, new ItemStack(Items.GLASS_BOTTLE));
                                changed = true;
                            }
                            else if(bottleQuery.getCount() < bottleQuery.getMaxStackSize()) {
                                inputQuery.shrink(1);
                                bottleQuery.grow(1);
                                entity.droplets += ServerConfig.nourishingCenserMateriaUnitsPerDram;
                                changed = true;
                            }
                        }

                    }
                }

                if(entity.operatingArea == null) {
                    if(entity.cornerOne != null && entity.cornerTwo != null) {
                        entity.operatingArea = new AABB(entity.cornerOne.getX(), entity.cornerOne.getY(), entity.cornerOne.getZ(), entity.cornerTwo.getX(), entity.cornerTwo.getY(), entity.cornerTwo.getZ());
                    }
                    else {
                        createDefaultAABB(entity, entity.getBlockPos());
                    }
                    changed = true;
                }

                if (pLevel.getGameTime() % entity.getTickModulus() != 0) {
                    if(changed) entity.syncAndSave();
                    return;
                }

                if(entity.operatingArea != null && entity.droplets >= entity.getMateriaCost()){
                    //Fill the block positions list if it's empty
                    reshuffleRemainingTargets(entity);

                    //Pick a position and force a growth tick if it's the right type of block
                    boolean stillSearching = true;
                    int checkTally = 0;
                    while (stillSearching) {
                        if (entity.index < 0 || entity.index >= entity.remainingTargets.size()) {
                            entity.index = -1;
                            break;
                        }

                        final BlockPos posQuery = entity.remainingTargets.get(entity.index);
                        final BlockState stateQuery = pLevel.getBlockState(posQuery);
                        if (stateQuery.getBlock() instanceof CropBlock crop) {
                            if (crop.getAge(stateQuery) < crop.getMaxAge()) {
                                entity.droplets -= entity.getMateriaCost();
                                entity.syncAndSave();
                                crop.growCrops(pLevel, posQuery, stateQuery);
                                MagiChemMod.CHANNEL.send(
                                        PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(posQuery.getX(), posQuery.getY(), posQuery.getZ(), 12f, pLevel.dimension())),
                                        new ParticleSpawnAnointingS2CPacket(posQuery.getX(), posQuery.getY(), posQuery.getZ(), ESSENTIA_NOURISHING.getMateriaColor(), true));
                                break;
                            }
                        }

                        entity.index--;
                        if (entity.index < 0) break;

                        checkTally++;
                        if (checkTally > LIST_ITERATION_LIMIT) stillSearching = false;
                    }
                }
            }
        }
    }

    private static int getDropletsMaximum() {
        return ServerConfig.nourishingCenserMateriaUnitsPerDram * 5;
    }

    private static void reshuffleRemainingTargets(NourishingCenserBlockEntity entity) {
        entity.remainingTargets.clear();
        for (int y = (int) entity.operatingArea.minY; y <= (int) entity.operatingArea.maxY; y++) {
            for (int x = (int) entity.operatingArea.minX; x <= (int) entity.operatingArea.maxX; x++) {
                for (int z = (int) entity.operatingArea.minZ; z <= (int) entity.operatingArea.maxZ; z++) {
                    entity.remainingTargets.add(new BlockPos(x, y, z));
                }
            }
        }
        Collections.shuffle(entity.remainingTargets);
        entity.index = entity.remainingTargets.size() - 1;
    }

    private static boolean syncWithLevelData(Level pLevel, long pLongPos, NourishingCenserBlockEntity pEntity) {
        final CenserWorkingAreasSD censerData = CenserWorkingAreasSD.getCenserData(pLevel);
        boolean changed = false;
        if(censerData.hasCenserAt(pLongPos)) {
            final AABB query = censerData.getAABBForCenser(pLongPos);
            if(!query.equals(pEntity.operatingArea)) {
                if(pEntity.operatingArea == null) {
                    createDefaultAABB(pEntity, pEntity.getBlockPos());
                }
                censerData.addOrUpdateCenser(pLongPos, pEntity.operatingArea);
                changed = true;
            }

            boolean overlapQuery = censerData.checkOverlap(pLongPos);
            if(overlapQuery != pEntity.isOverlapping) {
                pEntity.isOverlapping = overlapQuery;
                changed = true;
            }
        } else {
            censerData.addOrUpdateCenser(pLongPos, pEntity.operatingArea);
            pEntity.isOverlapping = censerData.checkOverlap(pLongPos);
            changed = true;
        }

        return changed;
    }

    ////////////////////
    // MATERIA PROVISION AND SHLORPS
    ////////////////////

    private final NonNullList<MateriaItem> activeProvisionRequests = NonNullList.create();

    @Override
    public boolean allowIncreasedDeliverySize() {
        return false;
    }

    @Override
    public boolean needsProvisioning() {
        final ItemStack materia = itemHandler.getStackInSlot(SLOT_MATERIA_INPUT);
        if(materia.getItem() == ItemRegistry.DEBUG_ORB.get()) return false;
        if(materia.isEmpty()) return true;
        return materia.getCount() < 32;
    }

    @Override
    public Map<MateriaItem, Integer> getProvisioningNeeds() {
        Map<MateriaItem, Integer> result = new HashMap<>();

        //Don't report that we have a materia need if there's already a pile incoming
        if(!activeProvisionRequests.contains(ESSENTIA_NOURISHING)) {

            //Otherwise, only report that Essentia is necessary if we're below half capacity
            final ItemStack inputQuery = itemHandler.getStackInSlot(SLOT_MATERIA_INPUT);
            if (inputQuery.getCount() < inputQuery.getMaxStackSize() / 2) {
                int needed = Math.min(32, inputQuery.getMaxStackSize() - inputQuery.getCount());
                if (needed > 0)
                    result.put(ESSENTIA_NOURISHING, needed);
            }
        }

        return result;
    }

    @Override
    public void setProvisioningInProgress(MateriaItem pMateriaItem) {
        if(!activeProvisionRequests.contains(pMateriaItem))
            activeProvisionRequests.add(pMateriaItem);
    }

    @Override
    public void cancelProvisioningInProgress(MateriaItem pMateriaItem) {
        activeProvisionRequests.remove(pMateriaItem);
    }

    @Override
    public void provide(ItemStack pStack) {
        if(pStack.getItem() == ESSENTIA_NOURISHING) {
            activeProvisionRequests.remove(ESSENTIA_NOURISHING);
            ItemStack inputQuery = itemHandler.getStackInSlot(SLOT_MATERIA_INPUT);
            if(inputQuery.isEmpty()) {
                itemHandler.setStackInSlot(SLOT_MATERIA_INPUT, pStack);
            } else {
                inputQuery.grow(pStack.getCount());
            }
            syncAndSave();
        }
    }
}
