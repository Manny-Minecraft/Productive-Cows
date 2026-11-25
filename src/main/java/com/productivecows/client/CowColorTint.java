package com.productivecows.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.item.CowEntityData;
import com.productivecows.network.ClientCowData;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Item tint "productivecows:cow_color": the colour of the cow saved in the item (spawn eggs, captured cows),
 * or {@code default} when the item holds no known material cow.
 */
public record CowColorTint(int defaultColor) implements ItemTintSource {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ProductiveCows.MODID, "cow_color");
    public static final MapCodec<CowColorTint> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.RGB_COLOR_CODEC.optionalFieldOf("default", 0xFFFFFF).forGetter(CowColorTint::defaultColor)
    ).apply(instance, CowColorTint::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        Identifier defId = Identifier.tryParse(CowEntityData.read(stack).getStringOr("CowDefinitionId", ""));
        CowDefinition def = defId == null ? null : ClientCowData.getDefinition(defId);
        return 0xFF000000 | (def != null ? def.hexColor() : defaultColor);
    }

    @Override
    public MapCodec<CowColorTint> type() {
        return MAP_CODEC;
    }
}
