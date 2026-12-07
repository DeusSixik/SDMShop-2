package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;

/**
 * Серверные операции с балансом игрока для любой валюты SDM Economy — хранимой ({@link IStoredCurrency},
 * баланс в {@link BankAccount}) или внешней ({@link IExternalCurrency}, баланс ведёт другой мод).
 * <p>
 * Общая точка для интеграций (FTB Quests, скрипты KubeJS/CraftTweaker): методы не бросают исключений
 * на некорректном вводе, а возвращают {@code false}/ноль.
 */
public final class SDMEconomyTransactions {

    private SDMEconomyTransactions() {
    }

    /**
     * Ищет валюту по id. Базовая монета доступна всегда, даже если реестр ещё не заполнен.
     *
     * @param currencyId id валюты; {@code null} — базовая монета
     * @return валюта или {@code null}, если такой нет
     */
    @Nullable
    public static ICurrency getCurrency(@Nullable ResourceLocation currencyId) {
        ResourceLocation id = currencyId == null ? BasicCoinCurrency.ID : currencyId;
        ICurrency currency = SDMEconomyCurrencyRegistry.getAnyCurrency(id);
        return currency == null && BasicCoinCurrency.ID.equals(id) ? BasicCoinCurrency.CURRENCY : currency;
    }

    /**
     * Начисляет игроку {@code amount} валюты.
     *
     * @return {@code true}, если начисление прошло; {@code false} при неположительной сумме,
     *         неизвестной валюте или отказе внешней валюты
     */
    public static boolean deposit(@Nullable ServerPlayer player, @Nullable ResourceLocation currencyId, @Nullable BigDecimal amount) {
        if (player == null || amount == null || amount.signum() <= 0) {
            return false;
        }

        ICurrency currency = getCurrency(currencyId);
        if (currency instanceof IStoredCurrency storedCurrency) {
            BankAccount account = SDMEconomyService.getInstance().getAccount(player.getUUID());
            account.modify(storedCurrency, amount);
            SDMEconomyPlatform.syncPlayerAccount(player);
            return true;
        }

        if (currency instanceof IExternalCurrency externalCurrency) {
            return externalCurrency.deposit(player, amount, false);
        }

        return false;
    }

    /**
     * Списывает у игрока {@code amount} валюты, только если хватает баланса.
     *
     * @return {@code true}, если списание прошло целиком; иначе баланс не меняется
     */
    public static boolean withdraw(@Nullable ServerPlayer player, @Nullable ResourceLocation currencyId, @Nullable BigDecimal amount) {
        if (player == null || amount == null || amount.signum() <= 0) {
            return false;
        }

        ICurrency currency = getCurrency(currencyId);
        if (currency instanceof IStoredCurrency storedCurrency) {
            BankAccount account = SDMEconomyService.getInstance().getAccount(player.getUUID());
            if (!account.tryWithdraw(storedCurrency, amount)) {
                return false;
            }

            SDMEconomyPlatform.syncPlayerAccount(player);
            return true;
        }

        if (currency instanceof IExternalCurrency externalCurrency) {
            return externalCurrency.withdraw(player, amount, false);
        }

        return false;
    }

    /**
     * @return баланс игрока в валюте; ноль для неизвестной валюты или отсутствующего игрока
     */
    public static BigDecimal getBalance(@Nullable ServerPlayer player, @Nullable ResourceLocation currencyId) {
        if (player == null) {
            return BigDecimal.ZERO;
        }

        ICurrency currency = getCurrency(currencyId);
        if (currency instanceof IStoredCurrency storedCurrency) {
            return SDMEconomyService.getInstance().getAccount(player.getUUID()).getBalance(storedCurrency);
        }

        if (currency instanceof IExternalCurrency externalCurrency) {
            BigDecimal balance = externalCurrency.getBalance(player);
            return balance == null ? BigDecimal.ZERO : balance;
        }

        return BigDecimal.ZERO;
    }

    /**
     * @return сумма в формате валюты (например, «12 ◎»); для неизвестной валюты — «сумма id»
     */
    public static String format(@Nullable ResourceLocation currencyId, BigDecimal amount) {
        ICurrency currency = getCurrency(currencyId);
        if (currency == null) {
            return amount.toPlainString() + " " + (currencyId == null ? BasicCoinCurrency.ID : currencyId);
        }

        return currency.format(amount);
    }
}
