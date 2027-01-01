package dev.aeolian.animals;

import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.earlygame.EarlyGame;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** Several drinks in one place in the inventory. Fill it at open water, or with treated water from a clay pot. */
public final class WaterskinItem extends Item {
    private static final int SIP_TICKS = 32;

    WaterskinItem(Properties properties) {
        super(properties);
    }

    public static int drinks(ItemStack skin) {
        return skin.getOrDefault(Animals.DRINKS.get(), 0);
    }

    public static int room(ItemStack skin) {
        return AeolianConfig.preset().waterskinDrinks.get() - drinks(skin);
    }

    /** One dirty drink spoils all of it. */
    public static void fill(ItemStack skin, int drinks, boolean clean) {
        boolean staysClean = clean && (drinks(skin) == 0 || skin.has(EarlyGame.CLEAN_WATER.get()));
        set(skin, drinks(skin) + drinks, staysClean);
    }

    private static void set(ItemStack skin, int drinks, boolean clean) {
        if (drinks > 0) skin.set(Animals.DRINKS.get(), drinks);
        else skin.remove(Animals.DRINKS.get());
        if (drinks > 0 && clean) skin.set(EarlyGame.CLEAN_WATER.get(), Unit.INSTANCE);
        else skin.remove(EarlyGame.CLEAN_WATER.get());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack skin = player.getItemInHand(hand);
        if (room(skin) > 0 && Thirst.lookedAt(player) != null) {
            if (!level.isClientSide()) fill(skin, room(skin), false);
            player.playSound(SoundEvents.BOTTLE_FILL, 1, 0.8F);
            return InteractionResult.SUCCESS;
        }
        if (drinks(skin) == 0) {
            Animals.say(player, "aeolian.waterskin.empty");
            return InteractionResult.FAIL;
        }
        if (!Thirst.isThirsty(player)) return InteractionResult.PASS;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack skin, LivingEntity user) {
        return SIP_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack skin) {
        return ItemUseAnimation.DRINK;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack skin, int ticksRemaining) {
        Thirst.gulp(user, skin, ticksRemaining);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack skin, Level level, LivingEntity user) {
        boolean clean = skin.has(EarlyGame.CLEAN_WATER.get());
        if (user instanceof ServerPlayer player && drinks(skin) > 0 && Thirst.drink(player, 1, clean)) set(skin, drinks(skin) - 1, clean);
        return skin;
    }

    @Override
    public boolean isBarVisible(ItemStack skin) {
        return drinks(skin) > 0;
    }

    @Override
    public int getBarWidth(ItemStack skin) {
        return Math.min(13, 13 * drinks(skin) / AeolianConfig.preset().waterskinDrinks.get());
    }

    @Override
    public int getBarColor(ItemStack skin) {
        return skin.has(EarlyGame.CLEAN_WATER.get()) ? 0xFF3C8CDC : 0xFF7E8F5A;
    }
}
