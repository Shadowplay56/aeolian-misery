package dev.aeolian.misery;

import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** Bandage, dressing or splint: takes a moment to put on. */
final class RemedyItem extends Item {
    enum Kind { BANDAGE, DRESSING, SPLINT }

    private static final int TICKS = 50;

    private final Kind kind;

    RemedyItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!Wounds.needs(player, kind)) {
            Misery.say(player, "aeolian.remedy.no_use." + kind.name().toLowerCase(Locale.ROOT));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksLeft) {
        if (!level.isClientSide() && ticksLeft % 10 == 0) level.playSound(null, user.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof ServerPlayer player) || !Wounds.needs(player, kind)) return stack;
        Wounds.treat(player, kind);
        stack.consume(1, player);
        return stack;
    }
}
