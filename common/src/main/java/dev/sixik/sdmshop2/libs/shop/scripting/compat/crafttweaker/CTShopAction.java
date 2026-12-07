package dev.sixik.sdmshop2.libs.shop.scripting.compat.crafttweaker;

import com.blamejared.crafttweaker.api.action.base.IUndoableAction;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration;

import java.util.function.Supplier;

/**
 * Регистрация обработчика как действие CraftTweaker: при перезапуске скриптов CraftTweaker
 * вызывает {@link #undo()}, и старые обработчики не дублируются с новыми.
 */
final class CTShopAction implements IUndoableAction {

    private final String description;
    private final Supplier<ScriptRegistration> register;
    private ScriptRegistration registration = ScriptRegistration.NONE;

    CTShopAction(String description, Supplier<ScriptRegistration> register) {
        this.description = description;
        this.register = register;
    }

    @Override
    public void apply() {
        registration.remove();
        registration = register.get();
    }

    @Override
    public void undo() {
        registration.remove();
        registration = ScriptRegistration.NONE;
    }

    @Override
    public String describe() {
        return "Registering SDMShop " + description;
    }

    @Override
    public String describeUndo() {
        return "Removing SDMShop " + description;
    }

    @Override
    public String systemName() {
        return "SDMShop";
    }
}
