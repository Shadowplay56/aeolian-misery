package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.WorldState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The body burns food even at rest, raw meat makes ill, and nobody lives on meat and bread alone. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Diet {
    private static final int TICKS = 20;
    private static final int SECONDS_PER_DAY = 1200;
    /** The game takes one point of food for this much exhaustion. */
    private static final int EXHAUSTION_PER_POINT = 4;
    private static final int FULL = 20;
    /** From this part of the time on, the gums hurt. */
    private static final double WARNS = 0.75;

    private static final TagKey<Item> MAKES_ILL = Misery.itemTag("makes_ill");
    private static final TagKey<Item> GREENS = Misery.itemTag("prevents_scurvy");

    private Diet() {}

    /** Called for everything that is eaten, see FoodDataMixin. The game doesn't tell it who eats. */
    public static int nutrition(int usual) {
        return AeolianConfig.enabled(Part.HUNGER) && usual > 0 ? Math.max(1, (int) Math.round(usual * Misery.numbers().foodValue.get())) : usual;
    }

    public static float saturation(float usual) {
        return AeolianConfig.enabled(Part.HUNGER) ? (float) Math.min(usual * Misery.numbers().foodValue.get(), Misery.numbers().mostSaturation.get()) : usual;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS == 0 && player.isAlive() && Misery.isOn(player, Part.HUNGER)) tick(player);
    }

    /** One second. */
    static void tick(ServerPlayer player) {
        Hardship numbers = Misery.numbers();
        player.causeFoodExhaustion((float) (EXHAUSTION_PER_POINT * FULL / (numbers.foodDays.get() * SECONDS_PER_DAY)));
        double today = WorldState.get(player.level().getServer()).elapsed();
        double days = today - player.getData(Misery.LAST_GREENS);
        if (days > 1e5 || days < 0) {
            // New here, or somebody turned back the clock.
            player.setData(Misery.LAST_GREENS, today);
            return;
        }
        double most = numbers.scurvyDays.get();
        if (days >= most && !player.hasEffect(Misery.SCURVY)) {
            Wounds.give(player, Misery.SCURVY, MobEffectInstance.INFINITE_DURATION, 0);
            Misery.say(player, "aeolian.scurvy.starts");
        } else if (days >= WARNS * most) {
            Misery.explain(player, "scurvy");
        }
    }

    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && Misery.isOn(player, Part.HUNGER)) eat(player, event.getItem());
    }

    static void eat(ServerPlayer player, ItemStack food) {
        if (food.is(GREENS)) {
            player.setData(Misery.LAST_GREENS, WorldState.get(player.level().getServer()).elapsed());
            player.removeEffect(Misery.SCURVY);
        }
        if (food.is(MAKES_ILL) && player.getRandom().nextDouble() < Misery.numbers().rawIllness.get()) {
            player.addEffect(new MobEffectInstance(Thirst.STOMACH_ILLNESS, AeolianConfig.preset().illnessSeconds.get() * TICKS));
            Misery.say(player, "aeolian.food.raw");
        }
    }
}
