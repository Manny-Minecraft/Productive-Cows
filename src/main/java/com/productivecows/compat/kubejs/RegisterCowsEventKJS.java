package com.productivecows.compat.kubejs;

import com.productivecows.data.CowDefinition;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.Identifier;

import java.util.Map;

public class RegisterCowsEventKJS implements KubeEvent {
    private final Map<Identifier, CowDefinition> registry;
    private final java.util.List<CowBuilder> builders = new java.util.ArrayList<>();

    public RegisterCowsEventKJS(Map<Identifier, CowDefinition> registry) {
        this.registry = registry;
    }

    /** Cow ids without a namespace belong to kubejs, like other KubeJS content: 'vibranium' is kubejs:vibranium. */
    public static Identifier parseCowId(String id) {
        return id.contains(":") ? Identifier.parse(id) : Identifier.fromNamespaceAndPath("kubejs", id);
    }

    public CowBuilder create(String id) {
        Identifier location = parseCowId(id);
        CowBuilder builder = new CowBuilder(location, this);
        builders.add(builder);
        return builder;
    }

    public void register(Identifier id, CowDefinition definition) {
        registry.put(id, definition);
    }
    
    public void registerAll() {
        for (CowBuilder builder : builders) {
            builder.register();
        }
    }
}
