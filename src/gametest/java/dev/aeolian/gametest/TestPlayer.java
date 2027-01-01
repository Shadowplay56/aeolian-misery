package dev.aeolian.gametest;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jspecify.annotations.Nullable;

/** A survival player who goes through the same code as a real one, but only notes damage and messages. */
public final class TestPlayer extends FakePlayer {
    public float damage;
    /** The translation keys of all messages so far. */
    public final List<String> messages = new ArrayList<>();

    /** How often the player made a drinking sound. */
    public int gulps;

    /** How many screens blocks wanted to open. */
    public int screens;

    public TestPlayer(GameTestHelper helper) {
        super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        setGameMode(GameType.SURVIVAL);
        snapTo(helper.absolutePos(new BlockPos(2, 2, 2)).getCenter());
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (sound == SoundEvents.GENERIC_DRINK.value()) gulps++;
    }

    @Override
    public OptionalInt openMenu(@Nullable MenuProvider menu, @Nullable Consumer<RegistryFriendlyByteBuf> extra) {
        screens++;
        return OptionalInt.empty();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        damage += amount;
        return true;
    }

    @Override
    public void sendSystemMessage(Component message, boolean overlay) {
        if (message.getContents() instanceof TranslatableContents text) messages.add(text.getKey());
    }

    /** How much an injured, well-fed player heals on their own in 10 seconds. */
    public float heals() {
        setHealth(5);
        getFoodData().setFoodLevel(20);
        getFoodData().setSaturation(5);
        for (int tick = 0; tick < 200; tick++) getFoodData().tick(this);
        return getHealth() - 5;
    }

    public void punch(BlockPos pos) {
        gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.NORTH, 300, 0);
    }

    public TestPlayer hold(ItemLike item, int count) {
        getInventory().clearContent();
        setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
        return this;
    }

    public TestPlayer hold(ItemLike item) {
        return hold(item, 1);
    }

    public InteractionResult click(BlockPos pos, Direction side) {
        return click(pos, side, InteractionHand.MAIN_HAND);
    }

    private InteractionResult click(BlockPos pos, Direction side, InteractionHand hand) {
        return gameMode.useItemOn(this, level(), getItemInHand(hand), hand, new BlockHitResult(pos.getCenter().relative(side, 0.5), side, pos, false));
    }

    /** Like in the game, the off hand has its turn when the main hand did nothing. */
    public void clickWithBothHands(BlockPos pos) {
        if (click(pos) == InteractionResult.PASS) click(pos, Direction.UP, InteractionHand.OFF_HAND);
    }

    public InteractionResult click(BlockPos pos) {
        return click(pos, Direction.UP);
    }

    public int count(ItemLike item) {
        return getInventory().countItem(item.asItem());
    }

    public boolean has(Item item) {
        return count(item) > 0;
    }
}
