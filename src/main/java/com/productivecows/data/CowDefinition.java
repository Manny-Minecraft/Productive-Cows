package com.productivecows.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.Optional;

public record CowDefinition(
        Identifier id,
        String name,
        int tier,
        int hexColor,
        Identifier fluidId,
        Identifier parent1,
        Identifier parent2,
        double breedChance,
        int baseYield,
        Identifier coolingResult,
        String coolingResultTag
) {
    // Codec used to parse fields from a JSON file.
    // The 'id' is omitted here as it will be mapped from the file location itself.
    public static final Codec<CowDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(CowDefinition::name),
            Codec.INT.fieldOf("tier").forGetter(CowDefinition::tier),
            Codec.STRING.fieldOf("hex_color").xmap(
                    hex -> {
                        try {
                            if (hex.startsWith("#")) {
                                return Integer.parseInt(hex.substring(1), 16);
                            }
                            return Integer.parseInt(hex, 16);
                        } catch (NumberFormatException e) {
                            return 0xFFFFFF; // Fallback to white on error
                        }
                    },
                    color -> String.format("#%06X", color & 0xFFFFFF)
            ).forGetter(CowDefinition::hexColor),
            Identifier.CODEC.fieldOf("fluid").forGetter(CowDefinition::fluidId),
            Identifier.CODEC.optionalFieldOf("parent1").forGetter(def -> Optional.ofNullable(def.parent1())),
            Identifier.CODEC.optionalFieldOf("parent2").forGetter(def -> Optional.ofNullable(def.parent2())),
            Codec.DOUBLE.optionalFieldOf("breed_chance", 1.0).forGetter(CowDefinition::breedChance),
            Codec.INT.optionalFieldOf("base_yield", 100).forGetter(CowDefinition::baseYield),
            Identifier.CODEC.optionalFieldOf("cooling_result").forGetter(def -> Optional.ofNullable(def.coolingResult())),
            Codec.STRING.optionalFieldOf("cooling_result_tag").forGetter(def -> Optional.ofNullable(def.coolingResultTag()))
    ).apply(instance, (name, tier, hexColor, fluidId, p1Opt, p2Opt, breedChance, baseYield, coolingResultOpt, coolingTagOpt) -> new CowDefinition(
            null, name, tier, hexColor, fluidId, p1Opt.orElse(null), p2Opt.orElse(null), breedChance, baseYield, coolingResultOpt.orElse(null), coolingTagOpt.orElse(null)
    )));

    /**
     * KubeJS cows created without a namespace used to be registered as minecraft:<path> and are now
     * kubejs:<path>. Returns the id to look up in {@code definitions}, so cows saved with the old id keep working.
     */
    public static Identifier resolveLegacyId(Identifier id, java.util.Map<Identifier, ?> definitions) {
        if (id == null || definitions.containsKey(id) || !"minecraft".equals(id.getNamespace())) {
            return id;
        }
        Identifier alias = Identifier.fromNamespaceAndPath("kubejs", id.getPath());
        return definitions.containsKey(alias) ? alias : id;
    }

    // Convenience method to attach the ID after reading from a JSON pack
    public CowDefinition withId(Identifier id) {
        return new CowDefinition(id, this.name, this.tier, this.hexColor, this.fluidId, this.parent1, this.parent2, this.breedChance, this.baseYield, this.coolingResult, this.coolingResultTag);
    }

    // Modern NeoForge 1.21.1 StreamCodec for synchronization over the network, written manually to bypass the 9-argument limit of StreamCodec.composite
    public static final StreamCodec<FriendlyByteBuf, CowDefinition> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CowDefinition decode(FriendlyByteBuf buffer) {
            Identifier id = Identifier.STREAM_CODEC.decode(buffer);
            String name = ByteBufCodecs.STRING_UTF8.decode(buffer);
            int tier = ByteBufCodecs.VAR_INT.decode(buffer);
            int hexColor = ByteBufCodecs.VAR_INT.decode(buffer);
            Identifier fluidId = Identifier.STREAM_CODEC.decode(buffer);
            Identifier parent1 = buffer.readBoolean() ? Identifier.STREAM_CODEC.decode(buffer) : null;
            Identifier parent2 = buffer.readBoolean() ? Identifier.STREAM_CODEC.decode(buffer) : null;
            double breedChance = buffer.readDouble();
            int baseYield = ByteBufCodecs.VAR_INT.decode(buffer);
            Identifier coolingResult = buffer.readBoolean() ? Identifier.STREAM_CODEC.decode(buffer) : null;
            String coolingResultTag = buffer.readBoolean() ? ByteBufCodecs.STRING_UTF8.decode(buffer) : null;
            return new CowDefinition(id, name, tier, hexColor, fluidId, parent1, parent2, breedChance, baseYield, coolingResult, coolingResultTag);
        }

        @Override
        public void encode(FriendlyByteBuf buffer, CowDefinition val) {
            Identifier.STREAM_CODEC.encode(buffer, val.id());
            ByteBufCodecs.STRING_UTF8.encode(buffer, val.name());
            ByteBufCodecs.VAR_INT.encode(buffer, val.tier());
            ByteBufCodecs.VAR_INT.encode(buffer, val.hexColor());
            Identifier.STREAM_CODEC.encode(buffer, val.fluidId());
            
            if (val.parent1() != null) {
                buffer.writeBoolean(true);
                Identifier.STREAM_CODEC.encode(buffer, val.parent1());
            } else {
                buffer.writeBoolean(false);
            }
            
            if (val.parent2() != null) {
                buffer.writeBoolean(true);
                Identifier.STREAM_CODEC.encode(buffer, val.parent2());
            } else {
                buffer.writeBoolean(false);
            }

            buffer.writeDouble(val.breedChance());
            ByteBufCodecs.VAR_INT.encode(buffer, val.baseYield());

            if (val.coolingResult() != null) {
                buffer.writeBoolean(true);
                Identifier.STREAM_CODEC.encode(buffer, val.coolingResult());
            } else {
                buffer.writeBoolean(false);
            }

            if (val.coolingResultTag() != null) {
                buffer.writeBoolean(true);
                ByteBufCodecs.STRING_UTF8.encode(buffer, val.coolingResultTag());
            } else {
                buffer.writeBoolean(false);
            }
        }
    };
}
