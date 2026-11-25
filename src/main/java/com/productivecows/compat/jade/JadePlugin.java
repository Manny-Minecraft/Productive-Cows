package com.productivecows.compat.jade;

import com.productivecows.ProductiveCows;
import com.productivecows.block.AdvancedCoolerBlock;
import com.productivecows.block.LiquidCoolerBlock;
import com.productivecows.block.entity.AdvancedCoolerBlockEntity;
import com.productivecows.block.entity.LiquidCoolerBlockEntity;
import com.productivecows.entity.MaterialCowEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin(ProductiveCows.MODID)
public class JadePlugin implements IWailaPlugin {
    // One instance per id: Jade warns when the same id comes with different provider objects
    private static final ServerData<snownee.jade.api.BlockAccessor> COOLER_DATA =
            new ServerData<>(CoolerComponentProvider.INSTANCE.getUid(), CoolerComponentProvider.INSTANCE::appendServerData);
    private static final ServerData<snownee.jade.api.EntityAccessor> COW_DATA =
            new ServerData<>(CowComponentProvider.INSTANCE.getUid(), CowComponentProvider.INSTANCE::appendServerData);
    private static final ServerData<snownee.jade.api.BlockAccessor> TOWER_DATA =
            new ServerData<>(CoolerTowerProvider.INSTANCE.getUid(), CoolerTowerProvider.INSTANCE::appendServerData);

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(COOLER_DATA, LiquidCoolerBlockEntity.class);
        registration.registerBlockDataProvider(COOLER_DATA, AdvancedCoolerBlockEntity.class);
        registration.registerEntityDataProvider(COW_DATA, MaterialCowEntity.class);
        registration.registerBlockDataProvider(TOWER_DATA, com.productivecows.block.entity.CoolerControllerBlockEntity.class);
        registration.registerBlockDataProvider(TOWER_DATA, com.productivecows.block.entity.CoolerPortBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(CoolerComponentProvider.INSTANCE, LiquidCoolerBlock.class);
        registration.registerBlockComponent(CoolerComponentProvider.INSTANCE, AdvancedCoolerBlock.class);
        registration.registerEntityComponent(CowComponentProvider.INSTANCE, MaterialCowEntity.class);
        registration.registerBlockComponent(CoolerTowerProvider.INSTANCE, com.productivecows.block.cooler.CoolerControllerBlock.class);
        registration.registerBlockComponent(CoolerTowerProvider.INSTANCE, com.productivecows.block.cooler.CoolerPortBlock.class);
    }
}
