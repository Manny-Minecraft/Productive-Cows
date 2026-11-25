package com.productivecows.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The cow saved in an item (captured cows, spawn eggs). The item keeps the entity type apart from the entity's
 * data, so the returned tags never contain "id": ask {@link #type} for it.
 */
public final class CowEntityData {
    private CowEntityData() {}

    public static boolean has(ItemStack stack) {
        return stack.has(DataComponents.ENTITY_DATA);
    }

    /** A copy of the saved entity data, or an empty tag. */
    public static CompoundTag read(ItemStack stack) {
        TypedEntityData<EntityType<?>> data = stack.get(DataComponents.ENTITY_DATA);
        return data != null ? data.copyTagWithoutId() : new CompoundTag();
    }

    @Nullable
    public static EntityType<?> type(ItemStack stack) {
        TypedEntityData<EntityType<?>> data = stack.get(DataComponents.ENTITY_DATA);
        return data != null ? data.type() : null;
    }

    public static void write(ItemStack stack, EntityType<?> type, CompoundTag tag) {
        stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(type, tag));
    }

    /** Changes the saved data in place, keeping the entity type ({@code fallbackType} when nothing was saved yet). */
    public static void update(ItemStack stack, EntityType<?> fallbackType, Consumer<CompoundTag> change) {
        EntityType<?> type = type(stack);
        CompoundTag tag = read(stack);
        change.accept(tag);
        write(stack, type != null ? type : fallbackType, tag);
    }
}
