package com.leyendas.mod;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Villain extends Monster {
    private final VillainType type;
    private final net.minecraft.server.level.ServerBossEvent bossBar;
    private int cooldown = 60;
    private int windup = 0;
    private int attack = 0;

    public Villain(EntityType<? extends Villain> entityType, Level level, VillainType type) {
        super(entityType, level);
        this.type = type;
        this.bossBar = new net.minecraft.server.level.ServerBossEvent(
                getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        this.xpReward = type.health / 3;
        setPersistenceRequired();
    }

    public VillainType villainType() {
        return type;
    }

    public static AttributeSupplier.Builder attributes(VillainType type) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, type.health)
                .add(Attributes.ATTACK_DAMAGE, type.damage)
                .add(Attributes.MOVEMENT_SPEED, type.speed)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Segunda fase: menos de la mitad de la vida. */
    private boolean enraged() {
        return getHealth() < getMaxHealth() / 2;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (enraged() && tickCount % 20 == 0) {
            addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0));
            particles(ParticleTypes.ANGRY_VILLAGER, position().add(0, 2, 0), 3);
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            windup = 0;
            return;
        }
        if (windup > 0) {
            particles(warning(), position().add(0, 1, 0), 4);
            if (--windup == 0) strike(target);
        } else if (--cooldown <= 0 && distanceToSqr(target) < 400 && getSensing().hasLineOfSight(target)) {
            attack = random.nextInt(2);
            windup = 20;
            cooldown = enraged() ? 60 : 110;
            sound(SoundEvents.EVOKER_PREPARE_ATTACK);
        }
    }

    private ParticleOptions warning() {
        return switch (type) {
            case ESCARCHA -> ParticleTypes.SNOWFLAKE;
            case COLOSO_ROCA -> ParticleTypes.LAVA;
            case TOXINA -> ParticleTypes.HAPPY_VILLAGER;
            case ECLIPSE -> ParticleTypes.PORTAL;
        };
    }

    private void strike(LivingEntity target) {
        switch (type) {
            case ESCARCHA -> {
                if (attack == 0) { // lanza de hielo
                    if (!hasLineOfSight(target)) return;
                    line(getEyePosition(), target.getEyePosition(), ParticleTypes.SNOWFLAKE);
                    hit(target, 8F);
                    give(target, MobEffects.MOVEMENT_SLOWDOWN, 80, 2);
                    target.setTicksFrozen(200);
                    sound(SoundEvents.GLASS_BREAK);
                } else { // ventisca
                    for (Player p : playersWithin(7)) {
                        hit(p, 6F);
                        give(p, MobEffects.MOVEMENT_SLOWDOWN, 100, 3);
                        p.setTicksFrozen(300);
                    }
                    particles(ParticleTypes.SNOWFLAKE, position().add(0, 1, 0), 300, 3.5);
                    sound(SoundEvents.PLAYER_HURT_FREEZE);
                }
            }
            case COLOSO_ROCA -> {
                if (attack == 0) { // embestida
                    Vec3 way = target.position().subtract(position()).normalize();
                    setDeltaMovement(way.x * 1.8, 0.35, way.z * 1.8);
                    hasImpulse = true;
                    sound(SoundEvents.RAVAGER_ROAR);
                } else { // terremoto: se esquiva saltando
                    for (Player p : playersWithin(9)) {
                        if (!p.onGround()) continue;
                        hit(p, 10F);
                        p.setDeltaMovement(p.getDeltaMovement().add(0, 0.9, 0));
                        p.hurtMarked = true;
                    }
                    particles(ParticleTypes.EXPLOSION, position(), 20, 4);
                    sound(SoundEvents.GENERIC_EXPLODE);
                }
            }
            case TOXINA -> {
                if (attack == 0) { // nube venenosa
                    AreaEffectCloud cloud = new AreaEffectCloud(level(), target.getX(), target.getY(), target.getZ());
                    cloud.setOwner(this);
                    cloud.setRadius(3.5F);
                    cloud.setDuration(160);
                    cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                    level().addFreshEntity(cloud);
                    sound(SoundEvents.SPLASH_POTION_BREAK);
                } else { // antidoto: se cura y debilita
                    heal(20F);
                    for (Player p : playersWithin(10)) {
                        give(p, MobEffects.WEAKNESS, 160, 1);
                        give(p, MobEffects.CONFUSION, 120, 0);
                    }
                    particles(ParticleTypes.HEART, position().add(0, 2, 0), 12);
                    sound(SoundEvents.BREWING_STAND_BREW);
                }
            }
            case ECLIPSE -> {
                if (attack == 0) { // golpe desde las sombras
                    Vec3 behind = target.position().subtract(target.getLookAngle().multiply(2, 0, 2));
                    if (randomTeleport(behind.x, behind.y, behind.z, true)) sound(SoundEvents.ENDERMAN_TELEPORT);
                    for (Player p : playersWithin(5)) {
                        hit(p, 9F);
                        give(p, MobEffects.DARKNESS, 100, 0);
                    }
                } else { // llama a sus siervos (maximo 6 cerca)
                    ServerLevel server = (ServerLevel) level();
                    int near = level().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,
                            getBoundingBox().inflate(20)).size();
                    for (int i = 0; i < 3 && near + i < 6; i++) {
                        EntityType.HUSK.spawn(server, blockPosition().offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2),
                                MobSpawnType.MOB_SUMMONED);
                    }
                    sound(SoundEvents.WITHER_AMBIENT);
                }
            }
        }
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (type == VillainType.TOXINA && effect.getEffect() == MobEffects.POISON) return false;
        return super.canBeAffected(effect);
    }

    @Override
    public boolean canFreeze() {
        return type != VillainType.ESCARCHA && super.canFreeze();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(new ItemStack(Items.DIAMOND, type == VillainType.ECLIPSE ? 8 : 3));
        if (type == VillainType.ECLIPSE) spawnAtLocation(new ItemStack(Items.NETHERITE_SCRAP, 2));
    }

    private java.util.List<Player> playersWithin(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
    }

    private void hit(LivingEntity target, float amount) {
        target.hurt(damageSources().indirectMagic(this, this), amount);
    }

    private static void give(LivingEntity target, MobEffect effect, int ticks, int level) {
        target.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    private void particles(ParticleOptions p, Vec3 at, int count) {
        particles(p, at, count, 0.5);
    }

    private void particles(ParticleOptions p, Vec3 at, int count, double spread) {
        ((ServerLevel) level()).sendParticles(p, at.x, at.y, at.z, count, spread, 0.5, spread, 0.02);
    }

    private void line(Vec3 from, Vec3 to, ParticleOptions p) {
        Vec3 way = to.subtract(from);
        int steps = (int) (way.length() * 3);
        for (int i = 1; i < steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            ((ServerLevel) level()).sendParticles(p, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    private void sound(SoundEvent event) {
        playSound(event, 1.2F, 1F);
    }
}
