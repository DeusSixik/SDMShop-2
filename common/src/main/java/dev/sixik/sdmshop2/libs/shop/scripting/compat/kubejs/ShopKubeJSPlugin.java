package dev.sixik.sdmshop2.libs.shop.scripting.compat.kubejs;

import dev.sixik.sdmshop2.libs.shop.SDMShopPlatform;
import dev.sixik.sdmshop2.libs.shop.scripting.ShopScriptApi;
//? if >=1.21 {
/*import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
*///?} else {
import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
//?}

/**
 * Плагин KubeJS (подключается через {@code kubejs.plugins.txt}): событие {@code SDMShop.register}
 * и глобальный объект {@code SDMShopAPI} (статические методы {@link ShopScriptApi}).
 */
//? if >=1.21 {
/*public class ShopKubeJSPlugin implements KubeJSPlugin {

    @Override
    public void init() {
        SDMShopPlatform.invokeKubeJSEvent = () -> JSShopEvents.REGISTER.post(ScriptType.SERVER, new ShopScriptKubeEvent());
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(JSShopEvents.GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add(BINDING, ShopScriptApi.class);
    }

    private static final String BINDING = "SDMShopAPI";
}
*///?} else {
public class ShopKubeJSPlugin extends KubeJSPlugin {

    private static final String BINDING = "SDMShopAPI";

    @Override
    public void init() {
        SDMShopPlatform.invokeKubeJSEvent = () -> JSShopEvents.REGISTER.post(new ShopScriptKubeEvent());
    }

    @Override
    public void registerEvents() {
        JSShopEvents.GROUP.register();
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        event.add(BINDING, ShopScriptApi.class);
    }
}
//?}
