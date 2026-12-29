package dev.aeolian.earlygame;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Steps 1 to 3: what bare hands, flint and a knife can get, and what they can't. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Gathering {
    static final ResourceKey<DamageType> PUNCHED_LOG = ResourceKey.create(Registries.DAMAGE_TYPE, Aeolian.id("punched_log"));

    private Gathering() {}

    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (!EarlyGame.enabled() || !(event.getBreaker() instanceof Player)) return;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        BlockState state = event.getState();
        ItemStack tool = event.getTool();
        if (state.is(Blocks.GRAVEL) && !tool.is(ItemTags.SHOVELS)) {
            for (ItemEntity drop : event.getDrops()) drop.setItem(new ItemStack(chance(event.getLevel(), preset.flintFromGravel.get()) ? Items.FLINT : Items.GRAVEL));
        }
        if (state.is(Tags.Blocks.ORES_IRON) && tool.is(Iron.CRUMBLES_IRON)) {
            event.getDrops().clear();
            add(event, Iron.CRUMB.toStack(preset.crumbsPerOre.get()));
        }
        if (state.is(BlockTags.LEAVES) && !tool.is(Tags.Items.TOOLS_SHEAR) && chance(event.getLevel(), preset.sticksFromLeaves.get())) add(event, new ItemStack(Items.STICK));
        if (state.is(EarlyGame.FIBRE_PLANTS) && tool.is(EarlyGame.KNIVES) && chance(event.getLevel(), preset.fibreFromPlants.get())) add(event, EarlyGame.PLANT_FIBRE.toStack());
    }

    private static boolean chance(ServerLevel level, double chance) {
        return level.getRandom().nextDouble() < chance;
    }

    private static void add(BlockDropsEvent event, ItemStack stack) {
        BlockPos pos = event.getPos();
        event.getDrops().add(new ItemEntity(event.getLevel(), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, stack));
    }

    /** Flint on rock gives blades. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack flint = event.getItemStack();
        if (!EarlyGame.enabled() || !flint.is(Items.FLINT) || !event.getLevel().getBlockState(event.getPos()).is(EarlyGame.KNAPPING_STONES)) return;
        if (event.getLevel() instanceof ServerLevel level) {
            Player player = event.getEntity();
            level.playSound(null, event.getPos(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.8F, 1.6F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    event.getHitVec().getLocation().x, event.getHitVec().getLocation().y, event.getHitVec().getLocation().z, 8, 0.1, 0.1, 0.1, 0);
            flint.consume(1, player);
            player.getInventory().placeItemBackInInventory(EarlyGame.FLINT_BLADE.toStack(AeolianConfig.preset().bladesPerFlint.get()));
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static boolean isTooHard(Player player, BlockState state) {
        return EarlyGame.enabled() && state.is(BlockTags.LOGS) && !player.getMainHandItem().is(ItemTags.AXES);
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isTooHard(event.getEntity(), event.getState())) event.setNewSpeed(0);
    }

    @SubscribeEvent
    static void onPunch(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getLevel() instanceof ServerLevel level)
                || player.hasInfiniteMaterials() || !isTooHard(player, level.getBlockState(event.getPos()))) return;
        player.hurtServer(level, level.damageSources().source(PUNCHED_LOG), AeolianConfig.preset().punchDamage.get().floatValue());
        hintOnSecondTry(player, player.getMainHandItem().isEmpty() ? "punched_log" : "log_needs_axe");
    }

    /** Whoever hits rock and has no pickaxe is probably looking for a way to get one. */
    @SubscribeEvent
    static void onHitRock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getLevel() instanceof ServerLevel level && EarlyGame.enabled()
                && !player.hasInfiniteMaterials() && !player.getInventory().contains(ItemTags.PICKAXES) && level.getBlockState(event.getPos()).is(EarlyGame.CRACKS_WHEN_HOT)) {
            hintOnSecondTry(player, "rock");
        }
    }

    private static void hintOnSecondTry(Player player, String hint) {
        CompoundTag data = player.getPersistentData();
        String key = Aeolian.MOD_ID + ":tries_" + hint;
        int tries = data.getIntOr(key, 0) + 1;
        data.putInt(key, tries);
        if (tries == 2) player.sendSystemMessage(Component.translatable("aeolian.hint." + hint));
    }

    /** The wooden pickaxe is a joke: it breaks on the first stone, and the stone doesn't. */
    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        Player player = event.getPlayer();
        ItemStack pickaxe = player.getMainHandItem();
        if (!EarlyGame.enabled() || player.hasInfiniteMaterials() || !pickaxe.is(Items.WOODEN_PICKAXE) || !event.getState().is(BlockTags.MINEABLE_WITH_PICKAXE)) return;
        event.setCanceled(true);
        player.onEquippedItemBroken(pickaxe.getItem(), EquipmentSlot.MAINHAND);
        pickaxe.shrink(1);
        player.sendSystemMessage(Component.translatable("aeolian.hint.rock"));
    }
}
