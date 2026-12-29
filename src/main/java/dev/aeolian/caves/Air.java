package dev.aeolian.caves;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.body.Weight;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianServer;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Deep down, the air in dead ends is bad. It is fresh wherever a large space or the world above is near enough, on the way the air takes
 * through open blocks. So a shaft clears a tunnel, and a wall across it makes it worse.
 */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Air {
    private static final int TICKS = 20;
    /** Candles looked at per second. */
    private static final int CANDLES = 4;
    /** They flicker from this part of the way on. */
    private static final double FLICKER = 0.75;
    static final int FAR = Integer.MAX_VALUE;
    /** The debug command looks this many times farther than the air gets. */
    private static final int LOOK = 4;
    /** From this far away, a player notices that a bird passes out. */
    private static final double HEARD = 16;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aeolian.MOD_ID);
    private static final String SAVED = "exposure";
    /** What bad air has done to a player or an animal: 0 is nothing, at 1 it hurts. Only players get that far. */
    static final Supplier<AttachmentType<Double>> EXPOSURE = ATTACHMENTS.register("bad_air",
            () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE.fieldOf(SAVED)).sync((holder, to) -> holder == to, ByteBufCodecs.DOUBLE).build());
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aeolian.id("bad_air"));
    private static final Identifier SLOW = Aeolian.id("bad_air");

    private record Breath(UUID who) {}

    private Air() {}

    static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static double exposure(LivingEntity who) {
        Double value = who.getExistingDataOrNull(EXPOSURE);
        return value == null ? 0 : value;
    }

    /** One second later. */
    private static double after(double exposure, boolean bad, double most) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        return Math.clamp(exposure + (bad ? 1 / (60 * preset.airMinutes.get()) : -1 / preset.airRecoverSeconds.get()), 0, most);
    }

    /** How dark it gets, from 0 to 1. */
    public static double dimness(Player player) {
        double from = AeolianConfig.preset().airDims.get();
        return from >= 1 ? 0 : Math.clamp((exposure(player) - from) / (1 - from), 0, 1);
    }

    // --- the way of the air

    /**
     * Blocks from here to fresh air: to the height where all air is good, or to where the open space reached is large enough. More than
     * the limit means {@link #FAR}. Water and rock have no air of their own, other things harm you there.
     *
     * @param candles gets the lit candles on the way, if it isn't null
     */
    static int distance(ServerLevel level, BlockPos from, int limit, @Nullable List<BlockPos> candles) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int top = preset.airBelow.get();
        int enough = preset.airSpace.get();
        if (from.getY() >= top || !isAir(level, from, level.getBlockState(from))) return 0;
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue open = new LongArrayFIFOQueue();
        seen.add(from.asLong());
        open.enqueue(from.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        int space = 1;
        for (int steps = 1; steps <= limit && !open.isEmpty(); steps++) {
            for (int i = open.size(); i > 0; i--) {
                long pos = open.dequeueLong();
                for (Direction side : Direction.values()) {
                    long beside = BlockPos.offset(pos, side);
                    if (!seen.add(beside)) continue;
                    next.set(beside);
                    // Nobody knows what is out there. The game would stop to load it.
                    if (!level.isLoaded(next)) return steps;
                    BlockState state = level.getBlockState(next);
                    if (!isAir(level, next, state)) continue;
                    if (next.getY() >= top || ++space >= enough) return steps;
                    if (candles != null && AbstractCandleBlock.isLit(state)) candles.add(next.immutable());
                    open.enqueue(beside);
                }
            }
        }
        return FAR;
    }

    static boolean isAir(ServerLevel level, BlockPos pos, BlockState state) {
        return state.isAir() || state.getFluidState().isEmpty() && !state.isCollisionShapeFullBlock(level, pos);
    }

    static boolean isBad(ServerLevel level, BlockPos pos) {
        return Caves.isOn(level) && distance(level, pos, AeolianConfig.preset().airReach.get(), null) == FAR;
    }

    /** For /aeolian debug air. */
    public static String describe(ServerLevel level, BlockPos pos) {
        if (!Caves.isOn(level)) return "The air is always fresh here.";
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int reach = preset.airReach.get();
        int distance = distance(level, pos, LOOK * reach, null);
        if (distance == 0) return "The air is fresh here: only dead ends below height " + preset.airBelow.get() + " go bad, and only where there is air at all.";
        String way = distance == FAR ? "There is no way to fresh air within " + LOOK * reach + " blocks" : "Fresh air is " + distance + " blocks away";
        return "The air is " + (distance > reach ? "bad" : "good") + " here. " + way + ", up to " + reach + " are fine.";
    }

    // --- players

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS != 0 || !player.isAlive()) return;
        if (Caves.isOn(player.level()) && !player.hasInfiniteMaterials() && !player.isSpectator()) {
            AeolianServer.scheduler().submitUrgent(new Breath(player.getUUID()), () -> {
                breathe(player);
                return true;
            });
        } else if (exposure(player) > 0) {
            player.setData(EXPOSURE, 0.0);
            Weight.slow(player, SLOW, false, 1);
        }
    }

    /** One second. */
    static void breathe(ServerPlayer player) {
        ServerLevel level = player.level();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        List<BlockPos> candles = new ArrayList<>();
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        boolean smoke = Smoke.fills(level, eyes);
        boolean bad = distance(level, eyes, preset.airReach.get(), candles) == FAR || smoke;
        for (BlockPos candle : candles.subList(0, Math.min(CANDLES, candles.size()))) burn(level, candle);

        double before = exposure(player);
        if (level.getDifficulty() == Difficulty.PEACEFUL) bad = false;
        if (!bad && before == 0) {
            for (CompoundTag bird : List.of(player.getShoulderEntityLeft(), player.getShoulderEntityRight())) saved(bird).putDouble(SAVED, 0);
            return;
        }
        double now = after(before, bad, 1);
        if (now != before) player.setData(EXPOSURE, now);
        if (bad && now >= preset.airBird.get()) warnByBird(player, before < preset.airBird.get());
        if (before < preset.airDims.get() && now >= preset.airDims.get()) player.sendOverlayMessage(Component.translatable(smoke ? "aeolian.air.smoke" : "aeolian.air.bad"));
        Weight.slow(player, SLOW, now >= preset.airSlows.get(), preset.airSpeed.get());
        if (now >= 1 && player.tickCount / TICKS % preset.airDamageSeconds.get() == 0) player.hurtServer(level, level.damageSources().source(DAMAGE), preset.airDamage.get().floatValue());
    }

    // shortcut: a candle only burns down while a player is near enough to have its air looked at, scheduled ticks need a mixin into the game's candles
    private static void burn(ServerLevel level, BlockPos candle) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int distance = distance(level, candle, preset.airReach.get(), null);
        if (distance <= FLICKER * preset.airReach.get()) return;
        if (distance == FAR && level.getRandom().nextInt(preset.candleSeconds.get()) == 0) {
            AbstractCandleBlock.extinguish(null, level.getBlockState(candle), level, candle);
            return;
        }
        level.sendParticles(ParticleTypes.SMOKE, candle.getX() + 0.5, candle.getY() + 0.6, candle.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
        level.playSound(null, candle, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    // --- animals

    @SubscribeEvent
    static void onMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AgeableMob mob) || mob.level().isClientSide()) return;
        // Also right away, so nobody gets up for a moment when the chunk loads or when they fall off a shoulder.
        if (mob.tickCount != 1 && (mob.tickCount + mob.getId()) % TICKS != 0) return;
        if (mob.is(EntityTypeTags.UNDEAD) || mob.isNoAi() || exposure(mob) == 0 && !isOut(mob) && mob.getY() >= AeolianConfig.preset().airBelow.get()) return;
        AeolianServer.scheduler().submitUrgent(new Breath(mob.getUUID()), () -> {
            if (mob.isAlive()) breathe(mob);
            return true;
        });
    }

    /** One second. A bird passes out first, other animals when a player would get slower. It never kills them. */
    private static void breathe(AgeableMob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        boolean bad = level.getDifficulty() != Difficulty.PEACEFUL && isBad(level, BlockPos.containing(mob.getEyePosition()));
        double limit = (mob.is(Caves.CAGE_BIRDS) ? preset.airBird : preset.airSlows).get();
        double before = exposure(mob);
        double now = after(before, bad, limit);
        if (now != before) mob.setData(EXPOSURE, now);
        if (bad && now >= limit) faint(mob);
        else if (now == 0 && isOut(mob)) mob.setPose(Pose.STANDING);
    }

    /** Has this animal passed out? It lies like a sleeper, but not in a bed. */
    public static boolean isOut(Entity entity) {
        return entity instanceof AgeableMob mob && mob.hasPose(Pose.SLEEPING) && mob.getSleepingPos().isEmpty();
    }

    /** Called every second for as long as it lasts. */
    private static void faint(AgeableMob mob) {
        if (!isOut(mob) && mob.is(Caves.CAGE_BIRDS)) warn((ServerLevel) mob.level(), mob.blockPosition());
        mob.setPose(Pose.SLEEPING);
        // Only their own will would end these: running, and staying in the air.
        mob.setSprinting(false);
        mob.setNoGravity(false);
        mob.setYya(0);
        mob.ejectPassengers();
        mob.ambientSoundTime = -mob.getAmbientSoundInterval();
    }

    /** The game makes every sleeper 0.2 blocks small, too small to click or to put a lead on. */
    @SubscribeEvent
    static void onSize(EntityEvent.Size event) {
        if (event.getPose() != Pose.SLEEPING || !(event.getEntity() instanceof Animal animal)) return;
        EntityDimensions standing = animal.getDimensions(Pose.STANDING);
        float height = Math.min(standing.width(), standing.height());
        event.setNewSize(EntityDimensions.scalable(standing.width(), height).withEyeHeight(height / 2));
    }

    /** Everyone near hears and reads that a bird has passed out. */
    static void warn(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.PARROT_HURT, SoundSource.NEUTRAL, 1, 0.7F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.01);
        for (ServerPlayer player : level.players()) if (pos.closerToCenterThan(player.position(), HEARD)) player.sendOverlayMessage(Component.translatable("aeolian.air.bird"));
    }

    /** A parrot falls off the shoulder, unless it is already out and being carried. One in a cage in the hand falls silent, once. */
    private static void warnByBird(ServerPlayer player, boolean first) {
        if (isAwake(player.getShoulderEntityLeft()) || isAwake(player.getShoulderEntityRight())) {
            // The game lets go of them when their player falls, and offers no other way.
            double fallen = player.fallDistance;
            player.fallDistance = 1;
            player.handleShoulderEntities();
            player.fallDistance = fallen;
            for (Parrot parrot : player.level().getEntitiesOfClass(Parrot.class, player.getBoundingBox().inflate(1), parrot -> parrot.isOwnedBy(player) && !isOut(parrot))) {
                parrot.setData(EXPOSURE, AeolianConfig.preset().airBird.get());
                faint(parrot);
            }
        } else if (first && (isCagedBird(player.getMainHandItem()) || isCagedBird(player.getOffhandItem()))) {
            warn(player.level(), player.blockPosition());
        }
    }

    private static boolean isAwake(CompoundTag bird) {
        return !bird.isEmpty() && saved(bird).getDoubleOr(SAVED, 0) < AeolianConfig.preset().airBird.get();
    }

    /** A bird on a shoulder is only what the game saved of it. This is where it keeps the exposure. */
    private static CompoundTag saved(CompoundTag bird) {
        return bird.getCompoundOrEmpty(AttachmentHolder.ATTACHMENTS_NBT_KEY).getCompoundOrEmpty(Aeolian.id("bad_air").toString());
    }

    static boolean isCagedBird(ItemStack stack) {
        return stack.is(Caves.CAGE_ITEM) && stack.has(DataComponents.ENTITY_DATA);
    }
}
