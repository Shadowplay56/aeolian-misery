package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.animals.StrawMatBlock;
import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig.Part;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Nobody stays awake for ever, and a night's sleep uses up food and water. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Fatigue {
    private static final int TICKS = 20;
    private static final int TICKS_PER_DAY = 24000;
    /** Running tires this many times faster, and so does a load that is hard to carry. */
    private static final double EXERTION = 1.6;
    private static final int NOD_TICKS = 50;
    private static final int STAND_STILL = 6;
    /** Ticks between two times that the eyes fall shut, and how long they are. */
    private static final int BLINK_EVERY = 140;
    private static final int BLINK = 30;

    private Fatigue() {}

    /** From 0, rested, to 1, falling asleep on their feet. */
    public static double tiredness(Player player) {
        return Misery.isOn(player, Part.FATIGUE) ? player.getData(Misery.TIREDNESS) : 0;
    }

    static boolean isTired(Player player) {
        return tiredness(player) >= Misery.numbers().tiredAt.get();
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS == 0 && player.isAlive() && !player.isSleeping() && Misery.isOn(player, Part.FATIGUE)) tick(player);
    }

    /** One second. */
    static void tick(ServerPlayer player) {
        Hardship numbers = Misery.numbers();
        double before = player.getData(Misery.TIREDNESS);
        double effort = (player.isSprinting() ? EXERTION : 1) * (Burden.isOn(player) && Burden.load(player) > numbers.loadRun.get() ? EXERTION : 1);
        Misery.set(player, Misery.TIREDNESS, before + effort * TICKS / (numbers.awakeDays.get() * TICKS_PER_DAY));
        double now = player.getData(Misery.TIREDNESS);
        if (before < numbers.tiredAt.get() && now >= numbers.tiredAt.get()) {
            Misery.say(player, "aeolian.tired.starts");
            Misery.explain(player, "tired");
        }
        if (before < numbers.noddingAt.get() && now >= numbers.noddingAt.get()) Misery.say(player, "aeolian.tired.nodding");
        if (now < 1 || player.tickCount / TICKS % numbers.noddingEvery.get() != 0) return;
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, NOD_TICKS, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, NOD_TICKS, STAND_STILL, false, false, false));
        Misery.say(player, "aeolian.tired.nodded_off");
    }

    /** How far shut the eyes are right now, from 0 to 1. For the client. */
    public static double eyelids(Player player, float partialTick) {
        double from = Misery.numbers().noddingAt.get();
        double part = from >= 1 ? 0 : Math.clamp((tiredness(player) - from) / (1 - from), 0, 1);
        double at = (player.tickCount + partialTick) % BLINK_EVERY;
        return part == 0 || at > BLINK ? 0 : (0.5 + 0.5 * part) * Math.sin(Math.PI * at / BLINK);
    }

    // --- sleep

    @SubscribeEvent
    static void onLieDown(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        String problem = event.getProblem() != null || !Misery.isOn(player, Part.FATIGUE) ? null : keepsAwake(player);
        if (problem != null) event.setProblem(new Player.BedSleepingProblem(Component.translatable(problem)));
    }

    /** What keeps this player from sleeping, or null. */
    static String keepsAwake(ServerPlayer player) {
        if (Wounds.bleeds(player)) return "aeolian.sleep.bleeding";
        if (player.isFullyFrozen() || player.getPercentFrozen() > 0.6F) return "aeolian.sleep.cold";
        // Whoever has no more than the night costs would wake up starving, without a warning.
        if (player.getFoodData().getFoodLevel() <= Misery.numbers().sleepFood.get()) return "aeolian.sleep.hungry";
        if (Thirst.isOn(player) && Thirst.water(player) <= Misery.numbers().sleepWater.get()) return "aeolian.sleep.thirsty";
        return null;
    }

    @SubscribeEvent
    static void onMorning(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            if (player.isSleepingLongEnough()) slept(player, player.getSleepingPos().map(level::getBlockState).filter(state -> state.getBlock() instanceof StrawMatBlock).isPresent());
        }
    }

    static void slept(ServerPlayer player, boolean onStraw) {
        boolean cared = Wounds.isCaredFor(player);
        if (Misery.isOn(player, Part.FATIGUE)) {
            Hardship numbers = Misery.numbers();
            Misery.set(player, Misery.TIREDNESS, Math.min(player.getData(Misery.TIREDNESS), onStraw ? numbers.matRest.get() : 0));
            FoodData food = player.getFoodData();
            food.setSaturation(0);
            food.setFoodLevel(Math.max(0, food.getFoodLevel() - numbers.sleepFood.get()));
            if (Thirst.isOn(player)) Thirst.setWater(player, Thirst.water(player) - numbers.sleepWater.get());
        }
        Wounds.sleep(player, cared);
    }
}
