package dev.aeolian.core;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Mods that do the job of a part of this one. While one is installed that part rests, or there would be two winters or two thirst bars. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class OtherMods {
    private static final Set<Part> SEASONS = EnumSet.of(Part.SEASONS, Part.SNOW);
    private static final Set<Part> BODY = EnumSet.of(Part.BODY, Part.HEAT);
    private static final Map<String, Set<Part>> INSTALLED = new TreeMap<>(Map.of(
            "sereneseasons", SEASONS, "eclipticseasons", SEASONS, "toughasnails", BODY, "homeostatic", BODY));
    private static final Set<Part> RESTING = EnumSet.noneOf(Part.class);

    static {
        INSTALLED.keySet().removeIf(mod -> !ModList.get().isLoaded(mod));
        INSTALLED.values().forEach(RESTING::addAll);
        INSTALLED.forEach((mod, parts) -> Aeolian.LOGGER.info("{} is installed, so these parts rest: {}", mod, parts));
    }

    private OtherMods() {}

    static boolean replace(Part part) {
        return RESTING.contains(part);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        INSTALLED.forEach((mod, parts) -> event.getEntity().sendSystemMessage(Component.translatable("aeolian.other_mod",
                ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getDisplayName(),
                parts.stream().map(part -> part.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", ")))));
    }
}
