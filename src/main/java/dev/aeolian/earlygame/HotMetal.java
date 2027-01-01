package dev.aeolian.earlygame;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.steel.Steel;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** What is softened in the primitive furnace and then hammered, and what differs between the two. */
enum HotMetal {
    IRON, STEEL;

    /** What goes into the furnace. */
    Item cold() {
        return this == IRON ? Iron.LUMP.get() : Steel.RAW_STEEL.get();
    }

    /** What is left of a piece that went cold outside of the furnace. */
    ItemStack remains() {
        return this == IRON ? Iron.LUMP.toStack() : Steel.remains();
    }

    Item glowing() {
        return this == IRON ? Iron.GLOWING_CLUMP.get() : Iron.GLOWING_STEEL.get();
    }

    Block clump() {
        return this == IRON ? Iron.CLUMP.get() : Iron.STEEL_CLUMP.get();
    }

    /** What it can be hammered on. */
    TagKey<Block> rests() {
        return this == IRON ? EarlyGame.KNAPPING_STONES : BlockTags.ANVIL;
    }

    /** How many fit into the furnace. */
    int fits() {
        return this == IRON ? 3 : 1;
    }

    int hits() {
        return (this == IRON ? AeolianConfig.preset().hammerHits : AeolianConfig.preset().steelHits).get();
    }

    int glowSeconds() {
        return (this == IRON ? AeolianConfig.preset().glowSeconds : AeolianConfig.preset().steelGlowSeconds).get();
    }

    String wrongPlace() {
        return this == IRON ? "aeolian.iron.on_rock" : "aeolian.steel.on_anvil";
    }

    Component goneCold() {
        return this == IRON ? Component.translatable("aeolian.iron.cold") : Steel.ruined("cold");
    }
}
