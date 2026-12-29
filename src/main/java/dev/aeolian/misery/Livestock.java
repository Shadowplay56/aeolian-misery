package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.WorldState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Wild animals run from people until somebody feeds them. Everything they give takes time. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Livestock {
    private static final int TICKS_PER_DAY = 24000;
    /** The age of every newborn in the game. */
    private static final int NEWBORN = -24000;
    private static final double KICK_REACH = 3;
    private static final double WALKS = 1.1;
    private static final double RUNS = 1.5;
    /** An animal looks around in one of this many ticks. */
    private static final int LOOKS = 6;

    private static final TagKey<EntityType<?>> SHY = Misery.entityTag("shy");
    private static final TagKey<EntityType<?>> KICKS = Misery.entityTag("kicks");

    private Livestock() {}

    static boolean trusts(Animal animal) {
        return Boolean.TRUE.equals(animal.getExistingDataOrNull(Misery.TRUSTS));
    }

    /** Whether this animal would run from this person. */
    static boolean fears(Animal animal, LivingEntity person) {
        return Fields.enabled() && !trusts(animal) && !person.isDiscrete() && !animal.isFood(person.getMainHandItem()) && !animal.isFood(person.getOffhandItem());
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Animal animal)) return;
        if (Fields.enabled() && !event.loadedFromDisk() && animal.getAge() == NEWBORN) animal.setAge((int) (-Misery.numbers().growUpDays.get() * TICKS_PER_DAY));
        if (!animal.is(SHY)) return;
        animal.goalSelector.addGoal(1, new AvoidEntityGoal<>(animal, Player.class, person -> fears(animal, person), Misery.numbers().shyDistance.get().floatValue(), WALKS, RUNS, EntitySelector.NO_CREATIVE_OR_SPECTATOR) {
            @Override
            public boolean canUse() {
                return Fields.enabled() && !trusts(animal) && animal.getRandom().nextInt(LOOKS) == 0 && super.canUse();
            }
        });
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity animal = event.getEntity();
        if (Fields.enabled() && animal.is(KICKS) && !animal.isBaby() && animal.isAlive() && event.getSource().getDirectEntity() instanceof ServerPlayer player && animal.closerThan(player, KICK_REACH)
                && animal.getRandom().nextDouble() < Misery.numbers().kickChance.get()) kick(animal, player);
    }

    private static void kick(LivingEntity animal, ServerPlayer player) {
        player.hurtServer(player.level(), player.level().damageSources().mobAttack(animal), Misery.numbers().kickDamage.get().floatValue());
        player.knockback(0.6, animal.getX() - player.getX(), animal.getZ() - player.getZ());
    }

    private static double today(ServerLevel level) {
        return WorldState.get(level.getServer()).elapsed();
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Fields.enabled() || !(event.getTarget() instanceof Animal animal) || !(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack held = event.getItemStack();
        String refuses = null;
        if (animal.isFood(held)) {
            if (!animal.isBaby() && today(level) - animal.getData(Misery.LAST_YOUNG) < Misery.numbers().breedDays.get()) refuses = "aeolian.farming.had_young";
            animal.setData(Misery.TRUSTS, true);
        } else if (held.is(Items.BUCKET) && animal instanceof AbstractCow && !animal.isBaby()) {
            if (today(level) - animal.getData(Misery.LAST_MILKED) < Misery.numbers().milkDays.get()) refuses = "aeolian.farming.no_milk";
            else animal.setData(Misery.LAST_MILKED, today(level));
        }
        if (refuses == null) return;
        Misery.say(player, refuses);
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
        // The client has already filled the bucket.
        player.containerMenu.sendAllDataToRemote();
    }

    @SubscribeEvent
    static void onYoung(BabyEntitySpawnEvent event) {
        if (!Fields.enabled() || !(event.getParentA().level() instanceof ServerLevel level)) return;
        event.getParentA().setData(Misery.LAST_YOUNG, today(level));
        event.getParentB().setData(Misery.LAST_YOUNG, today(level));
        // It has known people from its first day.
        if (event.getChild() != null) event.getChild().setData(Misery.TRUSTS, true);
    }
}
