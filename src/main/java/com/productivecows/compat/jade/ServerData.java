package com.productivecows.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import snownee.jade.api.Accessor;
import snownee.jade.api.IServerDataProvider;

import java.util.function.BiConsumer;

/**
 * Server side of a Jade tooltip. Since Minecraft 1.21.6 Jade wants it apart from the client component, so each
 * provider keeps its appendServerData method and is registered through this wrapper under the same id.
 */
record ServerData<A extends Accessor<?>>(Identifier uid, BiConsumer<CompoundTag, A> append) implements IServerDataProvider<A> {
    @Override
    public void appendServerData(CompoundTag data, A accessor) {
        append.accept(data, accessor);
    }

    @Override
    public Identifier getUid() {
        return uid;
    }
}
