package dev.sixik.sdmshop2.libs.sdmeconomy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodec;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs;
import dev.sixik.sdmshop2.utils.NbtExtern;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BankAccount {

    private static final FieldCodec<Map<ResourceLocation, BigDecimal>> BALANCES_CODEC =
            FieldCodec.<Map<ResourceLocation, BigDecimal>>builder()
                    .schema("sdmeconomy:bank_balances")
                    .json(
                            (json, key, value) -> json.add(key, writeBalances(value)),
                            (json, key, defaultValue) -> json.has(key) ? readBalances(json.get(key), defaultValue) : defaultValue
                    )
                    .jsonElement(BankAccount::writeBalances, BankAccount::readBalances)
                    .network(
                            (buf, value) -> {
                                Map<ResourceLocation, BigDecimal> safeBalances = value == null ? Map.of() : value;
                                buf.writeVarInt(safeBalances.size());
                                for (Map.Entry<ResourceLocation, BigDecimal> entry : safeBalances.entrySet()) {
                                    FieldCodecs.RESOURCE_LOCATION.toNetwork(buf, entry.getKey());
                                    FieldCodecs.BIG_DECIMAL.toNetwork(buf, entry.getValue());
                                }
                            },
                            buf -> {
                                int size = buf.readVarInt();
                                Map<ResourceLocation, BigDecimal> out = new ConcurrentHashMap<>();
                                for (int i = 0; i < size; i++) {
                                    ResourceLocation id = FieldCodecs.RESOURCE_LOCATION.fromNetwork(buf);
                                    BigDecimal value = FieldCodecs.BIG_DECIMAL.fromNetwork(buf);
                                    if (id != null && value != null) {
                                        out.put(id, value);
                                    }
                                }
                                return out;
                            }
                    )
                    .copy(value -> value == null ? null : new ConcurrentHashMap<>(value))
                    .build();

    /**
     * Владелец Аккаунта. Это всегда ID {@link GameProfile}
     */
    @Getter
    private final UUID gameProfileOwnerId;

    private final Map<ResourceLocation, BigDecimal> balances = new ConcurrentHashMap<>();

    @Getter
    private volatile boolean dirty = false;

    @Setter
    private Runnable onUpdate = () -> {};

    public BankAccount(Player player) {
        this(player.getUUID());
    }

    public BankAccount(GameProfile profile) {
        //? if >=1.21.9 {
        /*this(profile.id());
        *///?} else {
        this(profile.getId());
        //?}
    }

    public BankAccount(UUID gameProfileId) {
        this.gameProfileOwnerId = gameProfileId;
    }

    /**
     * Возвращает баланс игрока или стандартное значение валюты {@link IStoredCurrency#getDefaultBalance()} если у игрока нет этой валюты
     */
    public BigDecimal getBalance(IStoredCurrency currency) {
        return balances.getOrDefault(currency.getId(), currency.getDefaultBalance());
    }

    /**
     * Устанавливает количество конкретной валюты
     */
    public void setBalance(IStoredCurrency currency, BigDecimal amount) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(amount, "amount");
        try {
            balances.put(currency.getId(), amount);
            markDirty();
        } finally {
            onUpdate.run();
        }
    }

    /**
     * Изменяет количество конкретной валюты.
     *
     * <p>Если у игрока ещё нет записи для валюты, изменение применяется к
     * {@link IStoredCurrency#getDefaultBalance()}, чтобы результат совпадал с тем,
     * что до этого возвращал {@link #getBalance(IStoredCurrency)}. Операция атомарна
     * для одного аккаунта и одной валюты.</p>
     *
     * @param amount Сколько добавить или убавить
     */
    public void modify(IStoredCurrency currency, BigDecimal amount) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(amount, "amount");
        try {
            balances.compute(currency.getId(), (id, current) -> {
                BigDecimal base = current != null ? current : currency.getDefaultBalance();
                return (base == null ? BigDecimal.ZERO : base).add(amount);
            });
            markDirty();
        } finally {
            onUpdate.run();
        }
    }

    /**
     * Атомарно списывает сумму, только если на балансе достаточно средств.
     *
     * <p>Проверка и списание выполняются одной операцией над записью валюты, поэтому два
     * параллельных списания не могут вместе увести баланс в минус (в отличие от
     * {@code getBalance(...)} + {@code modify(...)}).</p>
     *
     * @param amount положительная сумма списания
     * @return {@code true}, если средства списаны; {@code false}, если их не хватило
     * @throws IllegalArgumentException если {@code amount} отрицательна
     */
    public boolean tryWithdraw(IStoredCurrency currency, BigDecimal amount) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Withdraw amount must not be negative: " + amount);
        }

        final boolean[] withdrawn = {false};
        balances.compute(currency.getId(), (id, current) -> {
            BigDecimal base = current != null ? current : currency.getDefaultBalance();
            if (base == null) {
                base = BigDecimal.ZERO;
            }
            if (base.compareTo(amount) < 0) {
                return current;
            }
            withdrawn[0] = true;
            return base.subtract(amount);
        });

        if (withdrawn[0]) {
            markDirty();
            onUpdate.run();
        }
        return withdrawn[0];
    }

    /**
     * Заменяет балансы данными из другого экземпляра того же аккаунта (например, пришедшими
     * из MongoDB с другого сервера). Объект остаётся тем же, поэтому ссылки на него в игровом
     * коде не устаревают. Аккаунт помечается чистым, сохранение не запускается.
     */
    public void replaceBalancesFrom(BankAccount other) {
        Objects.requireNonNull(other, "other");
        Map<ResourceLocation, BigDecimal> snapshot = new HashMap<>(other.balances);
        balances.keySet().retainAll(snapshot.keySet());
        balances.putAll(snapshot);
        markClean();
    }

    public boolean hasMoney(ResourceLocation moneyId) {
        return balances.containsKey(moneyId);
    }

    public boolean hasMoney(IStoredCurrency currency) {
        return hasMoney(currency.getId());
    }

    @Nullable
    public BigDecimal removeBalance(IStoredCurrency currency) {
        try {
            BigDecimal removed = balances.remove(currency.getId());
            if (removed != null) {
                markDirty();
            }
            return removed;
        } finally {
            onUpdate.run();
        }
    }

    public List<ResourceLocation> getCurrenciesIds() {
        return new ArrayList<>(balances.keySet());
    }

    /**
     * Помечает то что данные изменились и их нужно сохранить
     */
    public void markDirty() {
        this.dirty = true;
    }

    /**
     * Помечает то что данные сохранять не нужно
     */
    public void markClean() {
        this.dirty = false;
    }

    public CompoundTag serializeNbt() {
        final CompoundTag nbt = new CompoundTag();
        final ListTag list = new ListTag();
        balances.forEach((id, val) -> {
            final CompoundTag entry = new CompoundTag();
            entry.putString("id", id.toString());
            entry.putString("val", val.toString());
            list.add(entry);
        });
        nbt.put("balances", list);
        return nbt;
    }

    public void deserializeNbt(final CompoundTag nbt) {
        final ListTag list = NbtExtern.getOrThrow(nbt, "balances");
        final Map<ResourceLocation, BigDecimal> parsed = new HashMap<>();

        for (int i = 0; i < list.size(); i++) {
            final CompoundTag entry = NbtExtern.getCompound(list, i);
            final ResourceLocation id = ResourceLocation.tryParse(NbtExtern.getString(entry, "id"));
            if (id == null) {
                SDMEconomyService.LOGGER.error("Skipping balance with invalid currency id '{}'", NbtExtern.getString(entry, "id"));
                continue;
            }

            try {
                parsed.put(id, new BigDecimal(NbtExtern.getString(entry, "val")));
            } catch (NumberFormatException exception) {
                SDMEconomyService.LOGGER.error("Skipping invalid balance '{}' for currency {}", NbtExtern.getString(entry, "val"), id);
            }
        }

        balances.keySet().retainAll(parsed.keySet());
        balances.putAll(parsed);
    }

    public JsonObject serializeJson() {
        final JsonObject json = new JsonObject();

        json.addProperty("owner", this.gameProfileOwnerId.toString());
        BALANCES_CODEC.toJson(json, "balances", balances);

        return json;
    }

    public static BankAccount deserializeJson(JsonObject json) {
        UUID ownerId = UUID.fromString(json.get("owner").getAsString());
        BankAccount account = new BankAccount(ownerId);

        account.balances.putAll(BALANCES_CODEC.fromJson(json, "balances", Map.of()));
        return account;
    }

    private static JsonObject writeBalances(Map<ResourceLocation, BigDecimal> balances) {
        JsonObject object = new JsonObject();
        if (balances == null) {
            return object;
        }

        for (Map.Entry<ResourceLocation, BigDecimal> entry : balances.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }

            object.add(entry.getKey().toString(), FieldCodecs.BIG_DECIMAL.toJsonElement(entry.getValue()));
        }

        return object;
    }

    private static Map<ResourceLocation, BigDecimal> readBalances(JsonElement element, Map<ResourceLocation, BigDecimal> defaultValue) {
        if (element == null || !element.isJsonObject()) {
            return defaultValue;
        }

        Map<ResourceLocation, BigDecimal> out = new ConcurrentHashMap<>();
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
            if (id == null) {
                continue;
            }

            try {
                BigDecimal value = FieldCodecs.BIG_DECIMAL.fromJsonElement(entry.getValue(), BigDecimal.ZERO);
                out.put(id, value);
            } catch (RuntimeException exception) {
                SDMEconomyService.LOGGER.error("Failed to parse balance for currency {}", id, exception);
            }
        }

        return out;
    }
}
