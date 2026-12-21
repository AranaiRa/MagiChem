package com.aranaira.magichem.networking;

import com.aranaira.magichem.item.MateriaItem;
import com.aranaira.magichem.registry.BlockRegistry;
import com.mna.api.particles.MAParticleType;
import com.mna.api.particles.ParticleInit;
import com.mna.particles.types.movers.ParticleVelocityMover;
import com.mna.tools.math.Vector3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkEvent;

import java.util.Random;
import java.util.function.Supplier;

public class ParticleSpawnAcidFlaskS2CPacket {
    private final double x, y, z;
    private final int acidStrength;
    private static final Random r = new Random();
    private static final int[][] PARTICLE_COLORS = {
            { 99, 131,  33},
            { 99, 109, 112},
            {113, 105,  90},
            {195,  60,  60},
            { 63,  71, 200}
    };
    private static final ItemStack GLASS_PANE = new ItemStack(Items.GLASS_PANE);
    private static final ItemStack ALCHEMICAL_GLASS_PANE = new ItemStack(BlockRegistry.ALCHEMICALLY_TREATED_GLASS_PANE.get());

    public ParticleSpawnAcidFlaskS2CPacket(double pX, double pY, double pZ, int pAcidStrength) {
        this.x = pX;
        this.y = pY;
        this.z = pZ;
        this.acidStrength = pAcidStrength;
    }

    public ParticleSpawnAcidFlaskS2CPacket(FriendlyByteBuf buf) {
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
        this.acidStrength = buf.readInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeInt(acidStrength);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();

        context.enqueueWork(() -> {
            final ClientLevel level = Minecraft.getInstance().level;

            if(level != null) {
                //glass shards
                for (int i = 0; i < 40; i++) {
                    double rx = (r.nextDouble() - 0.5) * (4 + r.nextFloat(16f));
                    double ry = (r.nextDouble()) * 4;
                    double rz = (r.nextDouble() - 0.5) * (4 + r.nextFloat(16f));
                    Vector3 speed = new Vector3(rx, ry, rz).normalize().scale(0.0625f + r.nextFloat(0.0625f));

                    level.addParticle(new MAParticleType(ParticleInit.ITEM.get())
                                    .setStack(acidStrength == 5 ? ALCHEMICAL_GLASS_PANE : GLASS_PANE)
                                    .setScale(0.125f).setMaxAge(20 + r.nextInt(60)).setGravity(0.05f)
                                    .setMover(new ParticleVelocityMover(speed.x, 0.3 + r.nextFloat(0.1f), speed.z, true)),
                            x, y + 0.0625, z,
                            0, 0, 0);
                }

                //gas
                int colorIndex = Math.min(4, Math.max(0, acidStrength - 1));
                for (int i = 0; i < 40; i++) {
                    double rx = (r.nextDouble() - 0.5) * 2.5;
                    double ry = (r.nextDouble() - 0.5) * 2.5;
                    double rz = (r.nextDouble() - 0.5) * 2.5;
                    Vector3 speed = new Vector3(rx, ry, rz).normalize().scale(1.75f + r.nextFloat());

                    level.addParticle(new MAParticleType(ParticleInit.DUST_LERP.get())
                                    .setColor(PARTICLE_COLORS[colorIndex][0], PARTICLE_COLORS[colorIndex][1], PARTICLE_COLORS[colorIndex][2], 64)
                                    .setScale(0.5f).setMaxAge(20 + r.nextInt(60)),
                            x + speed.x, y + speed.y, z + speed.z,
                            x + speed.x, y + speed.y + r.nextFloat(2.0f), z + speed.z);
                }
            }
        });

        context.setPacketHandled(true);
        return true;
    }
}
