package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Season;
import dev.aeolian.core.WorldState;
import dev.aeolian.mixin.CreeperAccessor;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Monsters are stronger, hear people work, smell blood, and don't stop at a wooden wall. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Monsters {
    private static final Identifier REASON = Aeolian.id("misery");
    private static final int LOOK = 100;
    /** A person can work for this long before the noise counts again. */
    private static final int NOISE_TICKS = 40;
    /** Monsters that come to one noise. Finding a way takes time. */
    private static final int MOST = 6;
    /** From this far away a zombie smells people through walls. */
    private static final double SMELLS = 10;

    private static final Map<Player, Long> LAST_NOISE = new WeakHashMap<>();

    private Monsters() {}

    static boolean enabled() {
        return AeolianConfig.enabled(Part.MONSTERS);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOOK != 1 || !enabled()) return;
        Difficulty now = server.getWorldData().getDifficulty();
        if (now != Difficulty.PEACEFUL && now != Difficulty.HARD) server.setDifficulty(Difficulty.HARD, true);
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof Monster monster) arm(monster, !event.loadedFromDisk());
        else if (event.getEntity() instanceof Wolf wolf) wolf.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(wolf, Player.class, 10, true, false, (target, level) -> hunts(wolf, target, level)));
    }

    static void arm(Monster monster, boolean isNew) {
        Hardship numbers = Misery.numbers();
        boolean on = enabled();
        add(monster, Attributes.MAX_HEALTH, on ? numbers.monsterHealth.get() : 0);
        add(monster, Attributes.MOVEMENT_SPEED, on ? numbers.monsterSpeed.get() : 0);
        add(monster, Attributes.ATTACK_DAMAGE, on ? numbers.monsterDamage.get() : 0);
        add(monster, Attributes.FOLLOW_RANGE, on ? numbers.monsterSight.get() : 0);
        if (!on) return;
        if (isNew) monster.setHealth(monster.getMaxHealth());
        if (monster instanceof Creeper creeper) ((CreeperAccessor) creeper).aeolian$setMaxSwell(numbers.creeperFuse.get());
        if (!(monster instanceof Zombie zombie) || monster instanceof NeutralMob) return;
        zombie.setCanBreakDoors(true);
        zombie.goalSelector.addGoal(1, new DigGoal(zombie));
        zombie.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(zombie, Player.class, 10, false, false, (target, level) -> enabled() && target.closerThan(zombie, SMELLS)));
    }

    private static void add(Monster monster, Holder<Attribute> what, double more) {
        AttributeInstance attribute = monster.getAttribute(what);
        if (attribute == null) return;
        if (more == 0) attribute.removeModifier(REASON);
        else attribute.addOrReplacePermanentModifier(new AttributeModifier(REASON, more, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Hungry packs hunt people in winter. */
    static boolean hunts(Wolf wolf, LivingEntity target, ServerLevel level) {
        return enabled() && !wolf.isTame() && !wolf.isBaby() && AeolianConfig.simulates(level) && target.closerThan(wolf, Misery.numbers().wolfHunt.get())
                && WorldState.get(level.getServer()).season() == Season.WINTER;
    }

    // --- noise and blood

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        Player player = event.getPlayer();
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) || !Misery.isOn(player, Part.MONSTERS)) return;
        Long last = LAST_NOISE.get(player);
        long now = level.getGameTime();
        if (last != null && now >= last && now - last < NOISE_TICKS) return;
        LAST_NOISE.put(player, now);
        BlockState state = event.getState();
        boolean loud = state.requiresCorrectToolForDrops() || state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS);
        noise(level, event.getPos(), (loud ? Misery.numbers().noiseHard : Misery.numbers().noiseSoft).get());
    }

    /** A tree hits the ground. */
    public static void treeFalls(ServerLevel level, BlockPos pos) {
        if (enabled()) noise(level, pos, Misery.numbers().noiseTree.get());
    }

    /** The nearest monsters that have nothing better to do come and look. Returns how many. */
    static int noise(ServerLevel level, BlockPos pos, int reach) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return 0;
        var idle = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(reach), monster -> monster.getTarget() == null && !(monster instanceof NeutralMob) && !monster.isNoAi());
        idle.sort(Comparator.comparingDouble(monster -> monster.distanceToSqr(pos.getCenter())));
        var coming = idle.subList(0, Math.min(MOST, idle.size()));
        for (Monster monster : coming) monster.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1);
        return coming.size();
    }

    @SubscribeEvent
    static void onLook(LivingEvent.LivingVisibilityEvent event) {
        if (event.getLookingEntity() instanceof Monster && event.getEntity() instanceof Player player && Misery.isOn(player, Part.MONSTERS) && Wounds.bleeds(player)) {
            event.modifyVisibility(Misery.numbers().bloodSight.get());
        }
    }
}
