package com.bending.entity;

import com.bending.*;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

public class BendingProjectile extends ThrowableProjectile {
    public static final int FIRE = 0, ICE = 1, ROCK = 2;
    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(BendingProjectile.class, EntityDataSerializers.INT);
    private float power = 1;

    public BendingProjectile(EntityType<? extends BendingProjectile> type, Level level) { super(type, level); }
    public BendingProjectile(Level level, LivingEntity owner) { super(Bending.PROJECTILE.get(), owner, level); }

    public void setup(int kind, float power) { entityData.set(KIND, kind); this.power = power; }
    public int kind() { return entityData.get(KIND); }

    @Override protected void defineSynchedData() { entityData.define(KIND, FIRE); }
    @Override protected float getGravity() { return kind() == ROCK ? 0.05f : 0.005f; }

    private ParticleOptions particle() {
        return kind() == FIRE ? Bending.P_FIRE.get() : kind() == ICE ? Bending.P_ICE.get() : Bending.P_STONE.get();
    }

    private Element element() {
        return kind() == FIRE ? Element.FIRE : kind() == ICE ? Element.WATER : Element.EARTH;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++)
                level().addParticle(particle(), getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.01, 0);
        } else if (tickCount > 80 || (kind() == FIRE && isInWater())) {
            discard();
        } else if (kind() == FIRE && tickCount % 2 == 0) {
            TempBlocks.light((ServerLevel) level(), blockPosition(), 4);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        Entity owner = getOwner();
        double radius = kind() == FIRE ? 2.5 : kind() == ROCK ? 2.2 : 1.2;
        for (LivingEntity t : Abilities.around(level, owner, result.getLocation().add(0, -0.5, 0), radius)) {
            float base = kind() == FIRE ? 7 : kind() == ROCK ? 9 : 5;
            t.hurt(level.damageSources().indirectMagic(this, owner), base * power);
            if (kind() == FIRE) t.setSecondsOnFire(5);
            if (kind() == ICE) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
            if (kind() == ROCK) Abilities.push(t, getDeltaMovement().normalize().scale(1.0).add(0, 0.35, 0));
        }
        Abilities.fx(level, particle(), result.getLocation(), 60, 0.4, 0.2);
        Abilities.sound(level, result.getLocation(), element(), true);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kind", kind());
        tag.putFloat("Power", power);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setup(tag.getInt("Kind"), tag.getFloat("Power"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
