package dev.aeolian.body;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.caves.Air;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.Climate;
import dev.aeolian.mixin.FoodDataAccessor;
import dev.aeolian.seasons.Seasons;
import dev.aeolian.snow.Blizzard;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Cold creeps up slowly and shows as the game's own frost at the edge of the screen. Clothing, shelter and fires keep it away. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Warmth {
    /** One less than the game needs to hurt the player itself, which it wouldn't do to anyone in leather. */
    public static final int FROST_TICKS = 139;
    private static final int TICKS = 20;
    /** Where it is just warm enough, it takes this many times longer than at a fire. */
    private static final int SLOW_WARMING = 3;
    private static final double FIRST_CHILL = 0.1;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aeolian.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Aeolian.MOD_ID);

    /** 0 is warm, 1 is frozen. */
    private static final Supplier<AttachmentType<Double>> CHILL = ATTACHMENTS.register("chill",
            () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE.fieldOf("chill")).build());
    /** How exhausted the player was a second ago. */
    private static final Supplier<AttachmentType<Float>> EXHAUSTION = ATTACHMENTS.register("exhaustion", () -> AttachmentType.builder(() -> 0F).build());
    /** On clothing with wool inside. */
    public static final Supplier<DataComponentType<Unit>> LINED = COMPONENTS.register("lined",
            () -> DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());

    public static final TagKey<Item> WARM_CLOTHING = TagKey.create(Registries.ITEM, Aeolian.id("warm_clothing"));
    /** Fires to warm yourself at. A torch is too small. */
    private static final TagKey<Block> WARMING = TagKey.create(Registries.BLOCK, Aeolian.id("warming"));

    private Warmth() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
    }

    public static double chill(ServerPlayer player) {
        return player.getData(CHILL);
    }

    /** Nobody heals on their own while they freeze, suffocate in bad air or have no water left. Potions and golden apples still work. */
    public static boolean canHeal(ServerPlayer player) {
        if (Air.exposure(player) >= 1) return false;
        return !Thirst.isOn(player) || chill(player) < 1 && Thirst.water(player) > 0;
    }

    /** The temperature as this player feels it. */
    public static double felt(ServerPlayer player) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double felt = Climate.temperature(player.level(), player.blockPosition()).total() + clothing(player);
        int daylight = player.level().getBrightness(LightLayer.SKY, BlockPos.containing(player.getEyePosition()));
        felt += preset.shelterWarmth.get() * (15 - daylight) / 15;
        return player.isInWaterOrRain() ? felt - preset.wetCold.get() : felt;
    }

    public static double clothing(ServerPlayer player) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double degrees = 0;
        for (EquipmentSlot slot : EquipmentSlotGroup.ARMOR) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.is(WARM_CLOTHING)) degrees += preset.clothingWarmth.get() + (stack.has(LINED.get()) ? preset.liningWarmth.get() : 0);
        }
        return degrees;
    }

    public static boolean isNearFire(ServerPlayer player) {
        int reach = AeolianConfig.preset().fireReach.get();
        for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), reach, reach, reach)) if (Seasons.isBurning(player.level().getBlockState(pos), WARMING)) return true;
        return false;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        if (!Thirst.isOn(player)) {
            if (chill(player) > 0) player.setData(CHILL, 0.0);
            return;
        }
        if (player.tickCount % TICKS == 0) tick(player);
        int frost = (int) (chill(player) * FROST_TICKS);
        if (player.getTicksFrozen() < frost) player.setTicksFrozen(frost);
    }

    /** How fast somebody freezes without a fire, or warms up again, at the temperature they feel. */
    public static double chillPerSecond(double felt) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double tooCold = preset.coldStart.get() - felt;
        return tooCold > 0 ? tooCold / 10 / (preset.coldMinutes.get() * 60) : -1 / (SLOW_WARMING * preset.warmUpSeconds.get());
    }

    /** What somebody who is frozen loses, without a blizzard. */
    public static double damagePerSecond() {
        return AeolianConfig.preset().coldDamage.get() / AeolianConfig.preset().coldDamageSeconds.get();
    }

    /** One second. */
    static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        boolean blizzard = Blizzard.isAt(level, BlockPos.containing(player.getEyePosition()));
        tire(player, blizzard);

        double before = chill(player);
        double tooCold = level.getDifficulty() == Difficulty.PEACEFUL ? 0 : preset.coldStart.get() - felt(player);
        double change;
        if (tooCold <= 0 && before == 0) return;
        if (isNearFire(player)) change = -1 / preset.warmUpSeconds.get();
        else change = chillPerSecond(preset.coldStart.get() - tooCold) * (tooCold > 0 && blizzard ? preset.blizzardCold.get() : 1);
        double chill = Math.clamp(before + change, 0, 1);
        if (chill != before) player.setData(CHILL, chill);
        if (before < FIRST_CHILL && chill >= FIRST_CHILL) player.sendOverlayMessage(Component.translatable("aeolian.cold.starts"));
        if (chill < 1) return;
        int seconds = Math.max(1, (int) (preset.coldDamageSeconds.get() / (blizzard ? preset.blizzardCold.get() : 1)));
        if (player.tickCount / TICKS % seconds == 0) player.hurtServer(level, level.damageSources().freeze(), preset.coldDamage.get().floatValue());
    }

    /** Whatever makes hungry does so even more in a blizzard. */
    private static void tire(ServerPlayer player, boolean blizzard) {
        float now = ((FoodDataAccessor) player.getFoodData()).aeolian$exhaustion();
        float more = now - player.getData(EXHAUSTION);
        // Every 4 points use up some food and start again.
        if (more < 0) more += 4;
        if (blizzard && more > 0) player.causeFoodExhaustion((float) (more * (AeolianConfig.preset().blizzardHunger.get() - 1)));
        float after = ((FoodDataAccessor) player.getFoodData()).aeolian$exhaustion();
        if (after != player.getData(EXHAUSTION)) player.setData(EXHAUSTION, after);
    }
}
