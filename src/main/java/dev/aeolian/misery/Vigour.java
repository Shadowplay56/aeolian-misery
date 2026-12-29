package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** How fast somebody walks and works, from everything that is wrong with them. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Vigour {
    private static final int TICKS = 10;
    private static final Identifier REASON = Aeolian.id("vigour");

    private Vigour() {}

    private static boolean isHungry(Player player) {
        return Misery.isOn(player, Part.HUNGER) && player.getFoodData().getFoodLevel() <= Misery.numbers().hungryAt.get();
    }

    private static boolean limps(Player player) {
        return Misery.isOn(player, Part.HUNGER) && player.getHealth() <= Misery.numbers().hurtAt.get();
    }

    /** With a fever, or half way to a heat stroke. */
    private static double sickness(Player player) {
        Hardship numbers = Misery.numbers();
        double part = Misery.isOn(player, Part.WOUNDS) && Wounds.infection(player) >= Wounds.HIGH_FEVER ? numbers.feverSpeed.get() : 1;
        return Heat.overheating(player) >= Heat.HALF_WAY ? part * numbers.hotSpeed.get() : part;
    }

    /** Walking speed, 1 is normal. */
    static double speed(Player player) {
        Hardship numbers = Misery.numbers();
        double speed = sickness(player);
        if (Burden.isOn(player)) speed *= Burden.speed(Burden.load(player));
        if (Misery.isOn(player, Part.WOUNDS)) {
            if (player.hasEffect(Misery.BROKEN_LEG)) speed *= numbers.legSpeed.get();
            else if (player.hasEffect(Misery.SPLINTED_LEG)) speed *= numbers.splintSpeed.get();
        }
        if (isHungry(player)) speed *= numbers.hungrySpeed.get();
        if (limps(player)) speed *= numbers.hurtSpeed.get();
        return speed;
    }

    /** Working speed and the strength of a blow, compared to somebody who is well. */
    static double work(Player player) {
        double work = sickness(player);
        if (isHungry(player)) work *= Misery.numbers().hungryWork.get();
        if (Fatigue.isTired(player)) work *= Misery.numbers().tiredWork.get();
        return work;
    }

    /** For /aeolian debug body. */
    public static String describe(ServerPlayer player) {
        return String.format(Locale.ROOT, "Load %.1f, tired %.0f%%, infection %.0f%%, overheating %.0f%% (feels like %.1f degrees). You walk at %.0f%% and work at %.0f%% of the speed of somebody who is well%s. Light to see by here: %.1f",
                Burden.load(player), 100 * Fatigue.tiredness(player), 100 * Wounds.infection(player), 100 * Heat.overheating(player), Heat.felt(player), 100 * speed(player), 100 * work(player),
                canRun(player) ? "" : ", and you can't run", Darkness.seen(player.level(), BlockPos.containing(player.getEyePosition())));
    }

    /** Works on both sides, because it is the client that starts to run. */
    public static boolean canRun(Player player) {
        if (Burden.isOn(player) && Burden.load(player) > Misery.numbers().loadRun.get()) return false;
        if (Misery.isOn(player, Part.WOUNDS) && (player.hasEffect(Misery.BROKEN_LEG) || player.hasEffect(Misery.SPLINTED_LEG))) return false;
        return !limps(player) && !Fatigue.isTired(player) && Heat.overheating(player) < Heat.HALF_WAY;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS != 0) return;
        Misery.scale(player, Attributes.MOVEMENT_SPEED, REASON, speed(player));
        Misery.scale(player, Attributes.ATTACK_DAMAGE, REASON, work(player));
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        double usual = Misery.isOn(player, Part.HUNGER) ? Misery.numbers().mining.get() : 1;
        event.setNewSpeed((float) (event.getNewSpeed() * usual * work(player)));
    }
}
