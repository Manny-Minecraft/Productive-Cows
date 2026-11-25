package com.productivecows.compat.kubejs;

import com.productivecows.data.CowDefinition;
import net.minecraft.resources.Identifier;
import java.util.Map;

public class KubeJSCompat {
    public static void fireRegisterCowsEvent(Map<Identifier, CowDefinition> registry) {
        RegisterCowsEventKJS event = new RegisterCowsEventKJS(registry);
        ProductiveCowsEvents.REGISTER_COWS.post(event);
        event.registerAll();
    }
}
