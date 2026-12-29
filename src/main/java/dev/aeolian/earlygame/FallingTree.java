package dev.aeolian.earlygame;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianServer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/**
 * A cut tree. First it takes its blocks out of the world, then it tips over, then it drops what they give. Every block is either
 * in the world or in here, so nothing gets lost or doubled when the world is saved halfway.
 */
public final class FallingTree extends Entity implements IEntityWithComplexSpawn {
    /** A block and where it stood, seen from the cut. */
    public record Part(BlockPos offset, BlockState state) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("offset").forGetter(Part::offset),
                BlockState.CODEC.fieldOf("state").forGetter(Part::state)
        ).apply(i, Part::new));
    }

    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aeolian.id("falling_tree"));
    /** How many of the parts are no longer in the world. */
    private static final EntityDataAccessor<Integer> TAKEN = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.INT);
    private static final int BLOCKS_PER_STEP = 64;
    private static final double FLAT = Math.PI / 2;
    private static final double GRAVITY = 0.02;
    private static final int DROPS_EVERY = 3;

    private List<Part> parts = new ArrayList<>();
    private boolean landed;
    /** Which way it falls, in radians from east towards south. */
    private double heading;
    /** How far it has tipped over, in radians. */
    private double angle;
    private double lastAngle;
    private double speed;
    private final Set<Entity> hit = new HashSet<>();

    public FallingTree(EntityType<? extends FallingTree> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static FallingTree of(ServerLevel level, BlockPos cut, List<BlockPos> blocks, double heading) {
        FallingTree tree = new FallingTree(EarlyGame.FALLING_TREE.get(), level);
        tree.setPos(cut.getX() + 0.5, cut.getY(), cut.getZ() + 0.5);
        tree.heading = heading;
        for (BlockPos pos : blocks) tree.parts.add(new Part(pos.subtract(cut), level.getBlockState(pos)));
        return tree;
    }

    /** The parts this entity has already taken out of the world. */
    public List<Part> takenParts() {
        return parts.subList(0, Math.min(parts.size(), entityData.get(TAKEN)));
    }

    /** Whether this block of the world belongs to this tree and only waits to be taken. */
    boolean willTake(BlockPos pos) {
        BlockPos offset = pos.subtract(blockPosition());
        return parts.stream().skip(entityData.get(TAKEN)).anyMatch(part -> part.offset.equals(offset));
    }

    private boolean isFalling() {
        return entityData.get(TAKEN) >= parts.size();
    }

    public double heading() {
        return heading;
    }

    public double angle(float partialTick) {
        return lastAngle + (angle - lastAngle) * partialTick;
    }

    @Override
    public void tick() {
        lastAngle = angle;
        if (level() instanceof ServerLevel level) {
            if (landed) AeolianServer.scheduler().submitUrgent(getUUID(), () -> dropItems(level));
            else if (!isFalling()) AeolianServer.scheduler().submitUrgent(getUUID(), () -> takeBlocks(level));
        }
        if (!isFalling() || landed) return;
        speed += GRAVITY * Math.sin(angle + 0.06);
        angle = Math.min(FLAT, angle + speed);
        if (level() instanceof ServerLevel level) fall(level);
    }

    /** Moves some blocks from the world into this entity. Giant trees take several rounds. */
    private boolean takeBlocks(ServerLevel level) {
        if (isRemoved()) return true;
        BlockPos cut = blockPosition();
        int from = entityData.get(TAKEN);
        int to = Math.min(parts.size(), from + BLOCKS_PER_STEP);
        for (int i = from; i < to; i++) {
            Part part = parts.get(i);
            BlockPos pos = cut.offset(part.offset);
            if (level.getBlockState(pos).is(part.state.getBlock())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            else parts.set(i, new Part(part.offset, Blocks.AIR.defaultBlockState())); // someone was faster
        }
        entityData.set(TAKEN, to);
        if (to < parts.size()) return false;
        level.playSound(null, cut, SoundEvents.CHERRY_WOOD_HANGING_SIGN_BREAK, SoundSource.BLOCKS, 1.5F, 0.5F);
        return true;
    }

    /** Where a point of the tree is now that it has tipped over. */
    private Vec3 position(BlockPos offset) {
        double x = Math.cos(heading);
        double z = Math.sin(heading);
        double along = offset.getX() * x + offset.getZ() * z;
        double across = offset.getZ() * x - offset.getX() * z;
        double up = offset.getY() + 0.5;
        double distance = along * Math.cos(angle) + up * Math.sin(angle);
        return position().add(distance * x - across * z, up * Math.cos(angle) - along * Math.sin(angle), distance * z + across * x);
    }

    private void fall(ServerLevel level) {
        boolean stopped = angle >= FLAT;
        for (Part part : parts) {
            if (!part.state.is(BlockTags.LOGS) || part.offset.getY() < 1) continue;
            Vec3 at = position(part.offset);
            BlockPos pos = BlockPos.containing(at);
            BlockState there = level.getBlockState(pos);
            if (!there.is(BlockTags.LEAVES) && !there.getCollisionShape(level, pos).isEmpty()) stopped = true;
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 1, 1, 1))) {
                if (hit.add(entity)) entity.hurtServer(level, level.damageSources().source(DAMAGE, this), AeolianConfig.preset().treeDamage.get().floatValue());
            }
        }
        if (!stopped) return;
        landed = true;
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_BIG_FALL, SoundSource.BLOCKS, 2, 0.6F);
        for (int i = 0; i < parts.size(); i += 1 + parts.size() / 24) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, BlockPos.containing(position(parts.get(i).offset)), Block.getId(parts.get(i).state));
        }
    }

    /** Turns some blocks into what they drop, lying where they came down. */
    private boolean dropItems(ServerLevel level) {
        if (isRemoved()) return true;
        List<ItemEntity> dropped = new ArrayList<>();
        int from = Math.max(0, parts.size() - BLOCKS_PER_STEP);
        boolean drops = level.getGameRules().get(GameRules.BLOCK_DROPS);
        for (Part part : drops ? parts.subList(from, parts.size()) : List.<Part>of()) {
            Vec3 at = position(part.offset);
            for (ItemStack stack : Block.getDrops(part.state, level, BlockPos.containing(at), null)) drop(level, dropped, at, stack);
        }
        dropped.forEach(level::addFreshEntity);
        parts = new ArrayList<>(parts.subList(0, from));
        if (from > 0) return false;
        discard();
        return true;
    }

    /** A giant tree has hundreds of blocks, so what lies close together is one item on the ground. */
    private static void drop(ServerLevel level, List<ItemEntity> dropped, Vec3 at, ItemStack stack) {
        for (ItemEntity near : dropped) {
            ItemStack pile = near.getItem();
            if (near.position().closerThan(at, DROPS_EVERY) && ItemStack.isSameItemSameComponents(pile, stack) && pile.getCount() + stack.getCount() <= pile.getMaxStackSize()) {
                pile.grow(stack.getCount());
                return;
            }
        }
        dropped.add(new ItemEntity(level, at.x, at.y + 0.3, at.z, stack));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(TAKEN, 0);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        parts = new ArrayList<>(input.read("Parts", Part.CODEC.listOf()).orElse(List.of()));
        entityData.set(TAKEN, input.getIntOr("Taken", 0));
        landed = input.getBooleanOr("Landed", false);
        heading = input.getDoubleOr("Heading", 0);
        angle = input.getDoubleOr("Angle", 0);
        speed = input.getDoubleOr("Speed", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("Parts", Part.CODEC.listOf(), parts);
        output.putInt("Taken", entityData.get(TAKEN));
        output.putBoolean("Landed", landed);
        output.putDouble("Heading", heading);
        output.putDouble("Angle", angle);
        output.putDouble("Speed", speed);
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeDouble(heading);
        buffer.writeDouble(angle);
        buffer.writeDouble(speed);
        buffer.writeVarInt(parts.size());
        for (Part part : parts) {
            buffer.writeBlockPos(part.offset);
            buffer.writeVarInt(Block.getId(part.state));
        }
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        heading = buffer.readDouble();
        angle = lastAngle = buffer.readDouble();
        speed = buffer.readDouble();
        parts = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) parts.add(new Part(buffer.readBlockPos(), Block.stateById(buffer.readVarInt())));
    }
}
