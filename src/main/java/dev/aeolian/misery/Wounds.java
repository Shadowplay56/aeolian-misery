package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.core.AeolianConfig.Part;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Cuts bleed, falls break legs, dirt gets into wounds, and health comes back slowly. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Wounds {
    private static final int TICKS = 20;
    private static final int TICKS_PER_DAY = 24000;
    /** The worst bleeding, counted from 0. */
    private static final int WORST = 2;
    /** How far an infection is when it starts, */
    private static final double FIRST_SIGNS = 0.15;
    /** when it turns into a fever, and into a high one. */
    static final double FEVER = 0.34;
    static final double HIGH_FEVER = 0.67;
    private static final int FEVER_DAMAGE_SECONDS = 4;
    private static final int POISON_TICKS = 100;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(0x8C1010, 0.8F);

    private static final TagKey<DamageType> CUTS = TagKey.create(Registries.DAMAGE_TYPE, Aeolian.id("cuts"));
    private static final TagKey<EntityType<?>> INFECTIOUS = Misery.entityTag("infectious");
    private static final TagKey<EntityType<?>> VENOMOUS = Misery.entityTag("venomous");

    private Wounds() {}

    static boolean bleeds(Player player) {
        return player.hasEffect(Misery.BLEEDING);
    }

    /** From 0, well, to 1, dying. */
    public static double infection(Player player) {
        return player.getData(Misery.INFECTION);
    }

    // --- how they happen

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && event.getHealthDamage() > 0 && Misery.isOn(player, Part.WOUNDS)) {
            hit(player, event.getSource(), event.getHealthDamage());
        }
    }

    static void hit(ServerPlayer player, DamageSource source, float damage) {
        Hardship numbers = Misery.numbers();
        if (source.is(DamageTypeTags.IS_FALL) && happens(player, damage * numbers.legPerDamage.get())) breakLeg(player);
        if (source.is(CUTS) && happens(player, damage * numbers.bleedPerDamage.get())) bleed(player);
        Entity by = source.getDirectEntity();
        if (by == null) return;
        if (by.is(INFECTIOUS) && happens(player, numbers.biteChance.get())) infect(player);
        if (by.is(VENOMOUS) && happens(player, numbers.poisonChance.get())) player.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
    }

    private static boolean happens(ServerPlayer player, double chance) {
        return player.getRandom().nextDouble() < chance;
    }

    static void give(ServerPlayer player, Holder<MobEffect> effect, int ticks, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, false, true));
    }

    static void bleed(ServerPlayer player) {
        MobEffectInstance before = player.getEffect(Misery.BLEEDING);
        int seconds = Misery.numbers().bleedSeconds.get() * (player.hasEffect(Misery.SCURVY) ? 2 : 1);
        give(player, Misery.BLEEDING, seconds * TICKS, before == null ? 0 : Math.min(WORST, before.getAmplifier() + 1));
        Misery.say(player, "aeolian.wound.bleeding");
        Misery.explain(player, "bleeding");
    }

    static void breakLeg(ServerPlayer player) {
        player.removeEffect(Misery.SPLINTED_LEG);
        give(player, Misery.BROKEN_LEG, (int) (Misery.numbers().legDays.get() * TICKS_PER_DAY), 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1, 0.6F);
        Misery.say(player, "aeolian.wound.leg");
        Misery.explain(player, "leg");
    }

    static void infect(ServerPlayer player) {
        if (infection(player) > 0) return;
        Misery.set(player, Misery.INFECTION, FIRST_SIGNS);
        Misery.say(player, "aeolian.wound.infected");
        Misery.explain(player, "infection");
    }

    // --- how they go on

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS == 0 && player.isAlive() && Misery.isOn(player, Part.WOUNDS)) tick(player);
    }

    /** One second. */
    static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        Hardship numbers = Misery.numbers();
        int second = player.tickCount / TICKS;
        MobEffectInstance bleeding = player.getEffect(Misery.BLEEDING);
        if (bleeding != null) {
            level.sendParticles(BLOOD, player.getX(), player.getY() + 0.8, player.getZ(), 3, 0.2, 0.3, 0.2, 0);
            if (second % Math.max(1, (int) (numbers.bleedEvery.get() / (bleeding.getAmplifier() + 1))) == 0) player.hurtServer(level, level.damageSources().source(Misery.BLED), 1);
        }
        fever(player, second);
        if (player.isHurt() && isWell(player) && happens(player, (Warmth.isNearFire(player) ? numbers.healAtFire.get() : 1) / numbers.healSeconds.get())) player.heal(1);
    }

    private static void fever(ServerPlayer player, int second) {
        double before = infection(player);
        if (before == 0) {
            if (player.hasEffect(Misery.FEVER)) player.removeEffect(Misery.FEVER);
            return;
        }
        Hardship numbers = Misery.numbers();
        boolean rests = isCaredFor(player) && !bleeds(player) && !player.isSprinting() && Warmth.isNearFire(player);
        Misery.set(player, Misery.INFECTION, before + (rests ? -1 / (60 * numbers.restMinutes.get()) : 1 / (60 * numbers.feverMinutes.get())));
        double now = infection(player);
        if (before < FEVER && now >= FEVER) Misery.say(player, "aeolian.wound.fever");
        if (before < HIGH_FEVER && now >= HIGH_FEVER) Misery.say(player, "aeolian.wound.high_fever");
        int stage = now >= HIGH_FEVER ? 2 : now >= FEVER ? 1 : 0;
        MobEffectInstance shown = player.getEffect(Misery.FEVER);
        if (shown == null || shown.getAmplifier() != stage) {
            player.removeEffect(Misery.FEVER);
            if (now > 0) give(player, Misery.FEVER, MobEffectInstance.INFINITE_DURATION, stage);
        }
        if (now >= 1 && second % FEVER_DAMAGE_SECONDS == 0) player.hurtServer(player.level(), player.level().damageSources().source(Misery.FEVERED), 1);
    }

    /** Fed and watered enough for the body to repair itself. */
    static boolean isCaredFor(ServerPlayer player) {
        Hardship numbers = Misery.numbers();
        return player.getFoodData().getFoodLevel() >= numbers.healFood.get() && (!Thirst.isOn(player) || Thirst.water(player) >= numbers.healWater.get());
    }

    static boolean isWell(ServerPlayer player) {
        return isCaredFor(player) && Warmth.canHeal(player) && !bleeds(player) && infection(player) == 0 && !player.hasEffect(Misery.SCURVY) && Heat.overheating(player) < 1;
    }

    /** What a night does, see {@link Fatigue}. */
    static void sleep(ServerPlayer player, boolean cared) {
        if (!Misery.isOn(player, Part.WOUNDS)) return;
        if (cared && isWell(player)) player.heal(Misery.numbers().healSleep.get().floatValue());
        // A night is about ten minutes.
        double night = 10 / (cared && Warmth.isNearFire(player) ? -Misery.numbers().restMinutes.get() : Misery.numbers().feverMinutes.get());
        if (infection(player) > 0) Misery.set(player, Misery.INFECTION, Math.min(infection(player) + night, 0.95));
    }

    /** Whoever hops on a broken leg feels it. */
    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasEffect(Misery.BROKEN_LEG) || !Misery.isOn(player, Part.WOUNDS)) return;
        player.hurtServer(player.level(), player.level().damageSources().source(Misery.LIMPED), Misery.numbers().legJumpDamage.get().floatValue());
    }

    /** A wound that nobody looked after. */
    @SubscribeEvent
    static void onExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(Misery.BLEEDING) && event.getEntity() instanceof ServerPlayer player && Misery.isOn(player, Part.WOUNDS)
                && happens(player, Misery.numbers().dirtyWound.get())) infect(player);
    }

    /** Milk is a drink. It doesn't mend a leg. */
    @SubscribeEvent
    static void onRemove(MobEffectEvent.Remove event) {
        ResourceKey<MobEffect> effect = event.getEffect().getKey();
        if (effect != null && effect.identifier().getNamespace().equals(Aeolian.MOD_ID) && event.getEntity().getUseItem().is(Items.MILK_BUCKET)
                && event.getEntity() instanceof Player player && Misery.isOn(player, Part.WOUNDS)) event.setCanceled(true);
    }

    // --- what helps

    /** Returns whether this remedy is of any use now. */
    static boolean needs(Player player, RemedyItem.Kind kind) {
        return switch (kind) {
            case BANDAGE -> bleeds(player);
            case DRESSING -> bleeds(player) || infection(player) > 0;
            case SPLINT -> player.hasEffect(Misery.BROKEN_LEG);
        };
    }

    static void treat(ServerPlayer player, RemedyItem.Kind kind) {
        Hardship numbers = Misery.numbers();
        if (kind == RemedyItem.Kind.SPLINT) {
            player.removeEffect(Misery.BROKEN_LEG);
            give(player, Misery.SPLINTED_LEG, (int) (numbers.splintDays.get() * TICKS_PER_DAY), 0);
            return;
        }
        boolean bled = player.removeEffect(Misery.BLEEDING);
        if (kind == RemedyItem.Kind.DRESSING) Misery.set(player, Misery.INFECTION, infection(player) - numbers.dressingCures.get());
        else if (bled && happens(player, numbers.dirtyBandage.get())) infect(player);
    }
}
