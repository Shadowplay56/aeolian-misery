package dev.aeolian.body;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.misery.Burden;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Heavy armour sinks. The weights are a data map, so other mods and data packs can add theirs. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Weight {
    private static final DataMapType<Item, Double> WEIGHT = DataMapType.builder(Aeolian.id("weight"), Registries.ITEM, Codec.DOUBLE).synced(Codec.DOUBLE, false).build();
    /** In water that reaches no higher than this, everybody can stand. */
    private static final double SHALLOW = 1;
    private static final double FASTEST = -0.15;
    /** A normal jump, so nobody is caught on the bottom: there is always a way to walk out. */
    private static final double JUMP = 0.42;
    private static final int HINT_AIR = 10;

    private Weight() {}

    @SubscribeEvent
    static void onDataMaps(RegisterDataMapTypesEvent event) {
        event.register(WEIGHT);
    }

    public static double of(ItemStack stack) {
        Double weight = stack.typeHolder().getData(WEIGHT);
        return weight == null ? 0 : weight;
    }

    static double worn(Player player) {
        double sum = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) sum += of(player.getItemBySlot(slot));
        return sum;
    }

    /** Whether this player is in deep water and too heavy to swim. */
    public static boolean sinks(Player player) {
        return Thirst.isOn(player) && !player.getAbilities().flying && !player.isPassenger() && isDeep(player)
                && (worn(player) > AeolianConfig.preset().sinkWeight.get() || Burden.sinks(player));
    }

    /** Somebody who swims at the surface has little water above their feet, but more below. */
    private static boolean isDeep(Player player) {
        double height = player.getFluidHeight(FluidTags.WATER);
        return height > SHALLOW || height > 0 && player.level().getFluidState(player.blockPosition().below()).is(FluidTags.WATER);
    }

    /** Makes a player walk slower, at this part of their speed, or stops doing so. */
    public static void slow(ServerPlayer player, Identifier reason, boolean on, double factor) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed.hasModifier(reason) == on) return;
        if (on) speed.addTransientModifier(new AttributeModifier(reason, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(reason);
    }

    /** Runs on both sides, because players move on their own client. */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!sinks(player)) return;
        Vec3 motion = player.getDeltaMovement();
        if (!player.onGround()) player.setDeltaMovement(motion.x, Math.max(Math.min(motion.y, FASTEST), motion.y - AeolianConfig.preset().sinkPull.get()), motion.z);
        else if (player.isJumping()) player.setDeltaMovement(motion.x, JUMP, motion.z);
        if (player instanceof ServerPlayer && player.getAirSupply() == player.getMaxAirSupply() - HINT_AIR) player.sendOverlayMessage(Component.translatable("aeolian.weight.sinking"));
    }
}
