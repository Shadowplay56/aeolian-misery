package dev.aeolian.body;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Climate;
import dev.aeolian.earlygame.EarlyGame;
import io.netty.buffer.ByteBuf;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** The water bar: 20 points that run out slowly, faster in the heat. Works in every dimension. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Thirst {
    public static final int FULL = 20;
    private static final int TICKS_PER_DAY = 24000;
    private static final int SIP_TICKS = 20;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aeolian.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Aeolian.MOD_ID);

    private static final Supplier<AttachmentType<Integer>> WATER = ATTACHMENTS.register("water", () -> AttachmentType.builder(() -> FULL)
            .serialize(Codec.intRange(0, FULL).fieldOf("points")).sync((holder, to) -> holder == to, ByteBufCodecs.VAR_INT).build());
    /** The part of the next point that is already used up. */
    private static final Supplier<AttachmentType<Double>> USED = ATTACHMENTS.register("water_used",
            () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE.fieldOf("part")).build());
    private static final Supplier<AttachmentType<Long>> LAST_SIP = ATTACHMENTS.register("last_sip", () -> AttachmentType.builder(() -> Long.MIN_VALUE / 2).build());

    public static final DeferredHolder<MobEffect, StomachIllness> STOMACH_ILLNESS = EFFECTS.register("stomach_illness", StomachIllness::new);
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aeolian.id("thirst"));
    /** Food and drinks that also quench thirst a little. */
    static final TagKey<Item> QUENCHING = TagKey.create(Registries.ITEM, Aeolian.id("quenching"));

    /** Uses up food; {@link Thirst#tick} makes the water go faster. */
    static final class StomachIllness extends MobEffect {
        StomachIllness() {
            super(MobEffectCategory.HARMFUL, 0x7A8F3C);
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (entity instanceof Player player) player.causeFoodExhaustion(0.02F);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int ticks, int amplifier) {
            return true;
        }
    }

    /** The player clicks on water with an empty hand. Vanilla tells the server nothing about that. */
    public record Sip() implements CustomPacketPayload {
        static final Type<Sip> TYPE = new Type<>(Aeolian.id("sip"));
        static final StreamCodec<ByteBuf, Sip> CODEC = StreamCodec.unit(new Sip());

        @Override
        public Type<Sip> type() {
            return TYPE;
        }
    }

    private Thirst() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToServer(Sip.TYPE, Sip.CODEC, (sip, context) -> {
            if (context.player() instanceof ServerPlayer player) sip(player);
        }));
    }

    public static boolean isOn(Player player) {
        return AeolianConfig.enabled(Part.BODY) && !player.hasInfiniteMaterials() && !player.isSpectator();
    }

    public static int water(Player player) {
        return player.getData(WATER);
    }

    public static void setWater(ServerPlayer player, int points) {
        player.setData(WATER, Math.clamp(points, 0, FULL));
        player.setData(USED, 0.0);
    }

    public static boolean isThirsty(Player player) {
        return isOn(player) && water(player) < FULL;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && player.isAlive() && isOn(player)) tick(player, 20);
    }

    static void tick(ServerPlayer player, int ticks) {
        ServerLevel level = player.level();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            if (water(player) < FULL) setWater(player, water(player) + 1);
            return;
        }
        double used = player.getData(USED) + ticks * FULL / (preset.daysPerWaterBar.get() * TICKS_PER_DAY) * drain(player);
        int points = Math.min((int) used, water(player));
        if (points > 0) player.setData(WATER, water(player) - points);
        player.setData(USED, used - (int) used);
        int seconds = preset.thirstDamageSeconds.get();
        if (water(player) == 0 && player.tickCount / 20 % seconds == 0) player.hurtServer(level, level.damageSources().source(DAMAGE), preset.thirstDamage.get().floatValue());
    }

    /** How many times faster than usual the bar empties here and now. */
    static double drain(ServerPlayer player) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double degrees = Climate.temperature(player.level(), player.blockPosition()).total();
        double heat = 1 + Math.max(0, degrees - preset.heatStart.get()) * preset.drainPerDegree.get();
        return player.hasEffect(STOMACH_ILLNESS) ? heat * preset.illnessDrain.get() : heat;
    }

    /** Returns false if the player isn't thirsty, and then nothing was drunk. */
    public static boolean drink(ServerPlayer player, int drinks, boolean clean) {
        if (!isThirsty(player)) return false;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        setWater(player, water(player) + drinks * preset.waterPerDrink.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.6F, 1);
        if (!clean) {
            boolean ill = player.getRandom().nextDouble() < preset.illnessChance.get();
            if (ill) player.addEffect(new MobEffectInstance(STOMACH_ILLNESS, preset.illnessSeconds.get() * 20));
            player.sendOverlayMessage(Component.translatable(ill ? "aeolian.water.ill" : "aeolian.water.lucky"));
        }
        return true;
    }

    /** Gulping while somebody drinks. The game only does this for items with a consumable component. */
    public static void gulp(LivingEntity user, ItemStack stack, int ticksRemaining) {
        if (Consumables.DEFAULT_DRINK.shouldEmitParticlesAndSounds(ticksRemaining)) Consumables.DEFAULT_DRINK.emitParticlesAndSounds(user.getRandom(), user, stack, 0);
    }

    /** The water the player is looking at, or null. A diver looks through it, and wants to open that chest. */
    public static @Nullable BlockPos lookedAt(Player player) {
        if (player.isEyeInFluid(FluidTags.WATER)) return null;
        HitResult hit = player.pick(player.blockInteractionRange(), 1, true);
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && player.level().getFluidState(block.getBlockPos()).is(FluidTags.WATER)
                ? block.getBlockPos() : null;
    }

    /** Drinks straight from a river, a lake or the sea. */
    static void sip(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now - player.getData(LAST_SIP) < SIP_TICKS || !player.getMainHandItem().isEmpty() || lookedAt(player) == null) return;
        if (drink(player, 1, false)) player.setData(LAST_SIP, now);
    }

    @SubscribeEvent
    static void onConsume(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isThirsty(player)) return;
        ItemStack stack = event.getItem();
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null) drink(player, 1, !potion.is(Potions.WATER) || stack.has(EarlyGame.CLEAN_WATER.get()));
        else if (stack.is(QUENCHING)) setWater(player, water(player) + AeolianConfig.preset().waterFromFood.get());
    }
}
