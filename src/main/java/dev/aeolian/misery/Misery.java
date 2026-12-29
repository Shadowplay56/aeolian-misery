package dev.aeolian.misery;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** What the rules of docs/MISERY.md share: their blocks, items, effects and what they remember about a player, a chunk or an animal. */
public final class Misery {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Aeolian.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Aeolian.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Aeolian.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aeolian.MOD_ID);

    /** Marked only. What an effect does is up to the rule it belongs to. */
    private static final class Mark extends MobEffect {
        Mark(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING = EFFECTS.register("bleeding", () -> new Mark(0x9C1010));
    public static final DeferredHolder<MobEffect, MobEffect> BROKEN_LEG = EFFECTS.register("broken_leg", () -> new Mark(0xD8D0BC));
    public static final DeferredHolder<MobEffect, MobEffect> SPLINTED_LEG = EFFECTS.register("splinted_leg", () -> new Mark(0x9C7A48));
    public static final DeferredHolder<MobEffect, MobEffect> FEVER = EFFECTS.register("fever", () -> new Mark(0x7C9A3C));
    public static final DeferredHolder<MobEffect, MobEffect> SCURVY = EFFECTS.register("scurvy", () -> new Mark(0xC07040));

    public static final DeferredItem<RemedyItem> BANDAGE = ITEMS.registerItem("bandage", p -> new RemedyItem(p, RemedyItem.Kind.BANDAGE), p -> p.stacksTo(16));
    public static final DeferredItem<RemedyItem> HERB_DRESSING = ITEMS.registerItem("herb_dressing", p -> new RemedyItem(p, RemedyItem.Kind.DRESSING), p -> p.stacksTo(16));
    public static final DeferredItem<RemedyItem> SPLINT = ITEMS.registerItem("splint", p -> new RemedyItem(p, RemedyItem.Kind.SPLINT), p -> p.stacksTo(16));

    /** Air that shines, around somebody who holds a torch. */
    public static final DeferredBlock<GlowBlock> GLOW = BLOCKS.registerBlock("glow", GlowBlock::new,
            () -> BlockBehaviour.Properties.of().replaceable().noCollision().noLootTable().air().lightLevel(state -> state.getValue(GlowBlock.LEVEL)));
    public static final DeferredBlock<BurntTorch.Standing> BURNT_TORCH = BLOCKS.registerBlock("burnt_torch", p -> new BurntTorch.Standing(ParticleTypes.SMOKE, p), Misery::burntTorch);
    public static final DeferredBlock<BurntTorch.OnWall> BURNT_WALL_TORCH = BLOCKS.registerBlock("burnt_wall_torch", p -> new BurntTorch.OnWall(ParticleTypes.SMOKE, p), Misery::burntTorch);
    public static final DeferredBlock<UsedUpSoilBlock> USED_UP_SOIL = BLOCKS.registerBlock("used_up_soil", UsedUpSoilBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).strength(0.5F).sound(SoundType.GRAVEL).randomTicks());
    static {
        ITEMS.registerSimpleBlockItem(USED_UP_SOIL);
    }

    /** From 0, well, to 1, dying. */
    static final Supplier<AttachmentType<Double>> INFECTION = shown("infection");
    /** From 0, rested, to 1, falling asleep on their feet. */
    static final Supplier<AttachmentType<Double>> TIREDNESS = shown("tiredness");
    /** From 0, cool, to 1, heat stroke. */
    static final Supplier<AttachmentType<Double>> OVERHEATING = shown("overheating");
    /** Seconds that the torch in the hand has burned. */
    static final Supplier<AttachmentType<Integer>> TORCH_SECONDS = ATTACHMENTS.register("torch_seconds",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("seconds")).build());
    /** The days here and below are {@link dev.aeolian.core.WorldState#elapsed()}. */
    static final Supplier<AttachmentType<Double>> LAST_GREENS = day("last_greens");
    static final Supplier<AttachmentType<Double>> LAST_MILKED = day("last_milked");
    static final Supplier<AttachmentType<Double>> LAST_YOUNG = day("last_young");
    /** An animal that somebody has fed, or that was born to such. */
    static final Supplier<AttachmentType<Boolean>> TRUSTS = ATTACHMENTS.register("trusts",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("trusts")).build());
    /** The game time at which each torch in this chunk has burned down. */
    static final Supplier<AttachmentType<Map<Long, Long>>> TORCHES = ATTACHMENTS.register("torches",
            () -> AttachmentType.<Map<Long, Long>>builder(() -> new HashMap<>()).serialize(
                    Codec.unboundedMap(Codec.STRING.xmap(Long::valueOf, String::valueOf), Codec.LONG).<Map<Long, Long>>xmap(HashMap::new, map -> map).fieldOf("until"), map -> !map.isEmpty()).build());

    static final ResourceKey<DamageType> BLED = damage("bleeding");
    static final ResourceKey<DamageType> FEVERED = damage("fever");
    static final ResourceKey<DamageType> STUMBLED = damage("stumble");
    static final ResourceKey<DamageType> HEATED = damage("heat");
    static final ResourceKey<DamageType> LIMPED = damage("broken_leg");

    private Misery() {}

    public static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, EFFECTS, ATTACHMENTS}) register.register(modBus);
        Start.register(modBus);
    }

    private static BlockBehaviour.Properties burntTorch() {
        return BlockBehaviour.Properties.of().noCollision().instabreak().sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    /** Saved, and known to the client of the player it is about. */
    private static Supplier<AttachmentType<Double>> shown(String name) {
        return ATTACHMENTS.register(name, () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE.fieldOf("part")).sync((holder, to) -> holder == to, ByteBufCodecs.DOUBLE).build());
    }

    private static Supplier<AttachmentType<Double>> day(String name) {
        return ATTACHMENTS.register(name, () -> AttachmentType.builder(() -> -1e6).serialize(Codec.DOUBLE.fieldOf("day")).build());
    }

    private static ResourceKey<DamageType> damage(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Aeolian.id(name));
    }

    static TagKey<Item> itemTag(String name) {
        return TagKey.create(Registries.ITEM, Aeolian.id(name));
    }

    static TagKey<Block> blockTag(String name) {
        return TagKey.create(Registries.BLOCK, Aeolian.id(name));
    }

    static TagKey<EntityType<?>> entityTag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, Aeolian.id(name));
    }

    static Hardship numbers() {
        return AeolianConfig.preset().hardship;
    }

    /** Whether a rule about the body counts for this player now. */
    public static boolean isOn(Player player, Part part) {
        return AeolianConfig.enabled(part) && !player.hasInfiniteMaterials() && !player.isSpectator() && player.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    /** A short line above the hotbar. */
    static void say(Player player, String message) {
        if (player instanceof ServerPlayer) player.sendOverlayMessage(Component.translatable(message));
    }

    /** Explains a rule in the chat when it hits this player for the first time. */
    static void explain(ServerPlayer player, String rule) {
        if (isFirst(player, rule)) player.sendSystemMessage(Component.translatable("aeolian.misery." + rule));
    }

    /** True once in the life of this player, also if they die. */
    static boolean isFirst(ServerPlayer player, String what) {
        CompoundTag data = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        String key = Aeolian.MOD_ID + ":told_" + what;
        if (data.getBooleanOr(key, false)) return false;
        data.putBoolean(key, true);
        // This part of the data also lives through death.
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        return true;
    }

    static void set(ServerPlayer player, Supplier<AttachmentType<Double>> what, double value) {
        double now = Math.clamp(value, 0, 1);
        if (player.getData(what) != now) player.setData(what, now);
    }

    /** Multiplies an attribute by this factor, and by nothing else for the same reason. */
    static void scale(LivingEntity who, Holder<Attribute> what, Identifier reason, double factor) {
        AttributeInstance attribute = who.getAttribute(what);
        if (attribute == null) return;
        AttributeModifier now = attribute.getModifier(reason);
        if (factor == 1) {
            if (now != null) attribute.removeModifier(reason);
        } else if (now == null || Math.abs(now.amount() - (factor - 1)) > 0.005) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(reason, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
