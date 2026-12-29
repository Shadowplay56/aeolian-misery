package dev.aeolian.misery;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/** What /aeolian debug body can do to a player, to try things out without waiting for them. */
public enum Trouble {
    BLEEDING, LEG, INFECTION, FEVER, TIRED, EXHAUSTED, SCURVY, OVERHEATED, NONE;

    public static List<String> names() {
        return Arrays.stream(values()).map(trouble -> trouble.name().toLowerCase(Locale.ROOT)).toList();
    }

    public static String cause(ServerPlayer player, String name) {
        if (!names().contains(name)) return "Unknown trouble. There are: " + String.join(", ", names());
        switch (valueOf(name.toUpperCase(Locale.ROOT))) {
            case BLEEDING -> Wounds.bleed(player);
            case LEG -> Wounds.breakLeg(player);
            case INFECTION -> Wounds.infect(player);
            case FEVER -> Misery.set(player, Misery.INFECTION, 0.9);
            case TIRED -> Misery.set(player, Misery.TIREDNESS, Misery.numbers().tiredAt.get());
            case EXHAUSTED -> Misery.set(player, Misery.TIREDNESS, 1);
            case SCURVY -> Wounds.give(player, Misery.SCURVY, MobEffectInstance.INFINITE_DURATION, 0);
            case OVERHEATED -> Misery.set(player, Misery.OVERHEATING, 0.9);
            case NONE -> {
                for (var effect : List.of(Misery.BLEEDING, Misery.BROKEN_LEG, Misery.SPLINTED_LEG, Misery.SCURVY)) player.removeEffect(effect);
                for (var part : List.of(Misery.INFECTION, Misery.TIREDNESS, Misery.OVERHEATING)) Misery.set(player, part, 0);
            }
        }
        return Vigour.describe(player);
    }
}
