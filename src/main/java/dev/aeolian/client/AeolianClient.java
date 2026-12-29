package dev.aeolian.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.aeolian.Aeolian;
import dev.aeolian.animals.Animals;
import dev.aeolian.animals.Carcass;
import dev.aeolian.animals.WaterskinItem;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.body.Weight;
import dev.aeolian.caves.Air;
import dev.aeolian.caves.Caves;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.Guide;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.food.Food;
import dev.aeolian.misery.Burden;
import dev.aeolian.misery.Fatigue;
import dev.aeolian.misery.Hardship;
import dev.aeolian.misery.Misery;
import dev.aeolian.misery.Start;
import dev.aeolian.misery.Vigour;
import dev.aeolian.seasons.Seasons;
import dev.aeolian.water.Puddles;
import dev.aeolian.water.WetWood;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.TypedEntityData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.PlayerHeartTypeEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Everything only the client does: draw, and tell the server about a sip of water. */
@EventBusSubscriber(modid = Aeolian.MOD_ID, value = Dist.CLIENT)
final class AeolianClient {
    private static final int BAR_WIDTH = 81;
    private static final int HALF_BAR = 40;
    private static final double DARKEST = 0.75;

    private AeolianClient() {}

    @SubscribeEvent
    static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EarlyGame.FALLING_TREE.get(), FallingTreeRenderer::new);
        event.registerEntityRenderer(Animals.CARCASS.get(), CarcassRenderer::new);
        event.registerBlockEntityRenderer(Food.DRYING_RACK_ENTITY.get(), DryingRackRenderer::new);
        event.registerBlockEntityRenderer(Caves.CAGE_ENTITY.get(), CageRenderer::new);
    }

    @SubscribeEvent
    static void onTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(BlockTintSources.water()), Puddles.PUDDLE.get());
        event.register(List.of(state -> ClientConfig.gore() ? 0xFF7E1414 : 0xFF5E4A34), Animals.STAIN.get());
    }

    @SubscribeEvent
    static void onConfig(ModConfigEvent.Reloading event) {
        Minecraft minecraft = Minecraft.getInstance();
        // Stains are part of the terrain, so it has to be drawn again.
        if (event.getConfig().getModId().equals(Aeolian.MOD_ID) && event.getConfig().getType() == ModConfig.Type.CLIENT) minecraft.execute(() -> minecraft.levelRenderer.allChanged());
    }

    @SubscribeEvent
    static void onMessages(RegisterClientPayloadHandlersEvent event) {
        event.register(Start.Doomed.TYPE, (doomed, context) -> letChoose(doomed.minutes()));
        event.register(Guide.Open.TYPE, (open, context) -> Minecraft.getInstance().setScreen(new GuideScreen(open.recipes())));
    }

    /** Stay where nobody can live, or leave. The world they leave is kept. */
    private static void letChoose(int minutes) {
        Minecraft game = Minecraft.getInstance();
        boolean own = game.hasSingleplayerServer();
        game.setScreen(new ConfirmScreen(leaves -> {
            game.setScreen(null);
            if (!leaves) return;
            game.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            if (own) CreateWorldScreen.openFresh(game, () -> game.setScreen(new TitleScreen()));
        }, Component.translatable("aeolian.start.doomed"), Component.translatable("aeolian.start.doomed.why", minutes),
                Component.translatable(own ? "aeolian.start.new_world" : "aeolian.start.leave"), Component.translatable("aeolian.start.try")));
    }

    /** Nobody runs with a cow on their back or a broken leg, or swims in iron. */
    @SubscribeEvent
    static void onInput(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (!Carcass.isCarrying(player) && !Weight.sinks(player) && Vigour.canRun(player)) return;
        Input keys = event.getInput().keyPresses;
        event.getInput().keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), keys.jump(), keys.shift(), false);
        player.setSprinting(false);
    }

    @SubscribeEvent
    static void onLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, Aeolian.id("water"), AeolianClient::drawWater);
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, Aeolian.id("body"), AeolianClient::drawBody);
        event.registerBelowAll(Aeolian.id("bad_air"), AeolianClient::dimView);
    }

    /**
     * The game lays sleepers on their back in a bed. A cow would point its nose at the sky, half in the ground and beside the place where it can
     * be clicked. So this turns it onto its side.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void beforeMob(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        if (!isOut(state)) return;
        EntityDimensions size = state.entityType.getDimensions().scale(state.scale * state.ageScale);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.bodyRot));
        pose.translate(size.height() / 2, Math.max(0.25F, 0.35F * size.width()), 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
    }

    @SubscribeEvent
    static void afterMob(RenderLivingEvent.Post<?, ?, ?> event) {
        if (isOut(event.getRenderState())) event.getPoseStack().popPose();
    }

    private static boolean isOut(LivingEntityRenderState state) {
        return state.hasPose(Pose.SLEEPING) && state.bedOrientation == null && !(state instanceof AvatarRenderState);
    }

    /** Bad air makes everything darker, but never quite black. Tired eyes fall shut. */
    private static void dimView(GuiGraphicsExtractor graphics, DeltaTracker time) {
        Player player = Minecraft.getInstance().player;
        double dim = player == null ? 0 : Air.dimness(player);
        if (dim > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (int) (DARKEST * dim * 255) << 24);
        double shut = player == null || player.isSleeping() ? 0 : Fatigue.eyelids(player, time.getGameTimeDeltaPartialTick(false));
        if (shut <= 0) return;
        int lid = (int) Math.ceil(shut * graphics.guiHeight() / 2);
        graphics.fill(0, 0, graphics.guiWidth(), lid, 0xFF000000);
        graphics.fill(0, graphics.guiHeight() - lid, graphics.guiWidth(), graphics.guiHeight(), 0xFF000000);
    }

    /** Two short bars above the hearts: how tired you are, and how heavy your load is. Red is where it stops you from running. */
    private static void drawBody(GuiGraphicsExtractor graphics, DeltaTracker time) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui) return;
        boolean tires = Misery.isOn(player, Part.FATIGUE);
        boolean carries = Burden.isOn(player);
        if (!tires && !carries) return;
        Hardship numbers = AeolianConfig.preset().hardship;
        int left = graphics.guiWidth() / 2 - 91;
        int top = graphics.guiHeight() - minecraft.gui.leftHeight + 4;
        double tired = Fatigue.tiredness(player);
        double load = carries ? Burden.load(player) : 0;
        if (tires) drawBar(graphics, left, top, tired, tired >= numbers.tiredAt.get() ? 0xFFD0483C : 0xFF8C78C8);
        if (carries) drawBar(graphics, left + HALF_BAR + 1, top, load / numbers.loadMost.get(), load > numbers.loadRun.get() ? 0xFFD0483C : load > numbers.loadFree.get() ? 0xFFD8963C : 0xFFA07848);
        minecraft.gui.leftHeight += 7;
    }

    private static void drawBar(GuiGraphicsExtractor graphics, int left, int top, double part, int color) {
        graphics.fill(left, top, left + HALF_BAR, top + 5, 0xFF000000);
        graphics.fill(left + 1, top + 1, left + HALF_BAR - 1, top + 4, 0xFF3A3A3A);
        graphics.fill(left + 1, top + 1, left + 1 + (int) Math.round((HALF_BAR - 2) * Math.clamp(part, 0, 1)), top + 4, color);
    }

    /** One slim bar above the food. It turns green while you are ill and red when it is almost empty. */
    private static void drawWater(GuiGraphicsExtractor graphics, DeltaTracker time) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || !Thirst.isOn(player)) return;
        int right = graphics.guiWidth() / 2 + 91;
        int left = right - BAR_WIDTH;
        int top = graphics.guiHeight() - minecraft.gui.rightHeight + 4;
        int water = Thirst.water(player);
        int filled = (BAR_WIDTH - 2) * water / Thirst.FULL;
        int color = player.hasEffect(Thirst.STOMACH_ILLNESS) ? 0xFF8FA83C : water <= 4 ? 0xFFD0483C : 0xFF3C8CDC;
        graphics.fill(left, top, right, top + 5, 0xFF000000);
        graphics.fill(left + 1, top + 1, right - 1, top + 4, 0xFF3A3A3A);
        graphics.fill(right - 1 - filled, top + 1, right - 1, top + 4, color);
        minecraft.gui.rightHeight += 7;
    }

    @SubscribeEvent
    static void onClickAir(PlayerInteractEvent.RightClickEmpty event) {
        trySip(event);
    }

    @SubscribeEvent
    static void onClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide() || !trySip(event)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static boolean trySip(PlayerInteractEvent event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || !Thirst.isThirsty(player) || Thirst.lookedAt(player) == null) return false;
        ClientPacketDistributor.sendToServer(new Thirst.Sip());
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    /** Blue hearts once the cold does damage, sick ones with a fever. */
    @SubscribeEvent
    static void onHearts(PlayerHeartTypeEvent event) {
        if (event.getType() != Gui.HeartType.NORMAL) return;
        if (event.getEntity().getTicksFrozen() >= Warmth.FROST_TICKS) event.setType(Gui.HeartType.FROZEN);
        else if (event.getEntity().hasEffect(Misery.FEVER)) event.setType(Gui.HeartType.POISIONED);
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && potion.is(Potions.WATER)) {
            event.getToolTip().add(Component.translatable(stack.has(EarlyGame.CLEAN_WATER.get()) ? "aeolian.water.clean" : "aeolian.water.dirty"));
        }
        if (stack.is(Animals.WATERSKIN)) {
            int drinks = WaterskinItem.drinks(stack);
            event.getToolTip().add(Component.translatable("aeolian.waterskin.drinks", drinks, drinks + WaterskinItem.room(stack)).withStyle(ChatFormatting.GRAY));
            if (drinks > 0) event.getToolTip().add(Component.translatable(stack.has(EarlyGame.CLEAN_WATER.get()) ? "aeolian.water.clean" : "aeolian.water.dirty"));
        }
        TypedEntityData<EntityType<?>> caged = stack.is(Caves.CAGE_ITEM) ? stack.get(DataComponents.ENTITY_DATA) : null;
        if (caged != null) event.getToolTip().add(caged.type().getDescription().copy().withStyle(ChatFormatting.GRAY));
        double weight = AeolianConfig.enabled(Part.BODY) ? Weight.of(stack) : 0;
        if (weight > 0) event.getToolTip().add(Component.translatable("aeolian.weight.tooltip", (int) weight, AeolianConfig.preset().sinkWeight.get().intValue()).withStyle(ChatFormatting.GRAY));
        if (event.getEntity() != null && Burden.isOn(event.getEntity())) {
            event.getToolTip().add(Component.translatable("aeolian.load.tooltip", String.format(Locale.ROOT, "%.1f", Burden.of(stack))).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.is(Warmth.WARM_CLOTHING)) event.getToolTip().add(Component.translatable(stack.has(Warmth.LINED.get()) ? "aeolian.clothing.lined" : "aeolian.clothing.warm").withStyle(ChatFormatting.GRAY));
        Double day = event.getEntity() == null ? null : Seasons.calendarDay(event.getEntity().level());
        int wet = day == null ? 0 : WetWood.minutesLeft(stack, day);
        if (wet > 0) event.getToolTip().add(Component.translatable("aeolian.water.wet", wet).withStyle(ChatFormatting.BLUE));
        int days = day == null ? -1 : Food.daysLeft(stack, day);
        if (days >= 0) event.getToolTip().add(Component.translatable("aeolian.food.days", days).withStyle(days <= 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }
}
