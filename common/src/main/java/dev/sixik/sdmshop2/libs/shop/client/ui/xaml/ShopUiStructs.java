package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.unigui.xaml.struct.StructType;
import dev.sixik.unigui.xaml.struct.Structs;

import java.util.List;

/**
 * Структуры, которые магазин отдаёт графам UI Editor. Каждая запись регистрируется как структура
 * {@code SdmShop*}: граф разбирает её нодой {@code Struct.Break} и передаёт между нодами {@code SdmShop.*}.
 *
 * <p>Поля — только факты: что спишут, активна ли акция, сколько осталось по лимиту. Как это показать, решает пак.
 * Иконки и виджеты компонентов передаются строковыми ключами ({@link ShopUiIcons}), их рисуют виджеты
 * {@code SdmShopIcon} и {@code SdmShopVisual}.</p>
 */
public final class ShopUiStructs {

    /**
     * Категория каталога.
     *
     * @param id    идентификатор; {@code ALL} — псевдокатегория «все товары»
     * @param title подпись
     * @param count число товаров в категории
     * @param icon  ключ иконки или пустая строка
     */
    public record Category(String id, String title, int count, String icon) {
    }

    /**
     * Товар магазина. Остальные данные товара отдают ноды по этой записи.
     *
     * @param id         UUID товара
     * @param categoryId категория
     * @param title      название
     * @param favorite   в избранном у игрока
     * @param icon       ключ иконки (первая награда-предмет)
     */
    public record Offer(String id, String categoryId, String title, boolean favorite, String icon) {
    }

    /**
     * Награда товара.
     *
     * @param kind   тип компонента, например {@code sdm:item_reward}
     * @param title  подпись
     * @param amount количество за одну покупку; 0, если у награды нет числа
     * @param icon   ключ иконки
     * @param visual ключ родного виджета компонента для {@code SdmShopVisual}
     */
    public record Reward(String kind, String title, double amount, String icon, String visual) {
    }

    /**
     * Группа оплаты: товар покупается одной из групп целиком.
     *
     * @param id    идентификатор группы; пустая строка — группа по умолчанию
     * @param index номер группы с нуля
     * @param title описание состава группы
     */
    public record PaymentGroup(String id, int index, String title) {
    }

    /**
     * Одна цена в группе оплаты с учётом акций и количества.
     *
     * @param groupId    группа оплаты
     * @param kind       тип компонента цены
     * @param title      название валюты или предмета
     * @param baseAmount цена без акций за всё количество
     * @param amount     итоговая цена за всё количество
     * @param balance    сколько этого у игрока
     * @param enough     хватает ли игроку
     * @param standard   встроенная числовая цена (у аддонов может быть свой вид)
     * @param icon       ключ иконки
     * @param visual     ключ родного виджета компонента
     */
    public record Cost(String groupId, String kind, String title, double baseAmount, double amount, double balance,
                       boolean enough, boolean standard, String icon, String visual) {
    }

    /**
     * Итог группы оплаты.
     *
     * @param groupId       группа оплаты
     * @param quantity      количество
     * @param baseTotal     сумма без акций
     * @param total         сумма с акциями
     * @param changePercent насколько изменилась цена, в процентах (всегда положительное)
     * @param discounted    цена снижена
     * @param surcharged    цена повышена
     * @param fromServer    цены подтверждены сервером, а не посчитаны клиентом
     */
    public record Price(String groupId, int quantity, double baseTotal, double total, double changePercent,
                        boolean discounted, boolean surcharged, boolean fromServer) {
    }

    /**
     * Условие акции (когда акция действует).
     *
     * @param id          идентификатор акции, на который ссылаются эффекты
     * @param kind        тип компонента: время, неделя, кулдаун, триггер
     * @param scope       {@code GLOBAL} или личная акция
     * @param active      действует ли сейчас (по данным клиента)
     * @param description описание условия
     * @param startsAt    начало, мс эпохи; 0 — неизвестно
     * @param endsAt      конец, мс эпохи; 0 — неизвестно
     * @param remainingMs сколько осталось до конца; 0 — неизвестно или закончилась
     */
    public record Promo(String id, String kind, String scope, boolean active, String description, long startsAt,
                        long endsAt, long remainingMs) {
    }

    /**
     * Эффект акции на цену.
     *
     * @param promoId     акция, при которой эффект действует; пусто — всегда
     * @param kind        тип компонента: скидка или модификатор цены
     * @param operation   {@code DISCOUNT_PERCENT}, {@code ADD_PERCENT}, {@code ADD_FLAT}, {@code MULTIPLY},
     *                    {@code SET}, {@code MIN}, {@code MAX}
     * @param amount      значение операции (процент скидки, множитель, прибавка); не {@code value}: так называется
     *                    вход ноды Break
     * @param priority    порядок применения (меньше — раньше)
     * @param groups      группы оплаты через запятую; пусто — все группы
     * @param active      применяется ли сейчас к выбранной группе
     * @param lowersPrice снижает ли цену
     * @param description готовая подпись
     */
    public record PromoEffect(String promoId, String kind, String operation, double amount, int priority,
                              String groups, boolean active, boolean lowersPrice, String description) {
    }

    /**
     * Лимит покупок.
     *
     * @param limited   есть ли лимит
     * @param type      {@code World}, {@code Player} или пусто
     * @param capacity  сколько можно купить за период
     * @param available сколько осталось
     * @param used      сколько уже куплено
     * @param resetsAt  когда лимит обновится, мс эпохи; 0 — неизвестно или не обновляется
     * @param resetInMs сколько осталось до обновления
     */
    public record Limit(boolean limited, String type, int capacity, int available, int used, long resetsAt,
                        long resetInMs) {
    }

    /**
     * Условие покупки.
     *
     * @param kind            тип компонента
     * @param title           подпись
     * @param met             выполнено ли (для серверных условий — {@code true}, пока сервер не откажет)
     * @param checkedOnServer проверяется только сервером
     * @param remainingMs     для кулдаунов — сколько осталось ждать, иначе 0
     */
    public record Condition(String kind, String title, boolean met, boolean checkedOnServer, long remainingMs) {
    }

    /**
     * Валюта и баланс игрока.
     *
     * @param id        идентификатор валюты
     * @param title     название
     * @param balance   баланс
     * @param formatted баланс в формате валюты
     * @param icon      ключ иконки
     */
    public record Currency(String id, String title, double balance, String formatted, String icon) {
    }

    /**
     * Строка расчёта в окне покупки: одна цена выбранной группы при выбранном количестве.
     *
     * @param index      номер цены в группе (для {@code SdmShopCosts index})
     * @param title      название цены
     * @param multiplier «× 3 = 96»
     * @param enough     хватает ли баланса
     * @param status     «✓ Хватает» / «✗ Не хватает: 5» или «✓» / «✗» для нестандартных цен
     * @param badge      показывать ли статус плашкой (предметы, теги, деньги)
     * @param balance    «Баланс: 100 → 4»; пусто без игрока
     */
    public record CostLine(int index, String title, String multiplier, boolean enough, String status, boolean badge,
                           String balance) {
    }

    /**
     * Строка списка акций в окне покупки.
     *
     * @param label    описание
     * @param active   действует ли сейчас
     * @param discount снижает ли цену (иначе повышает)
     */
    public record PromoLine(String label, boolean active, boolean discount) {
    }

    /**
     * Способ оплаты в окне покупки.
     *
     * @param id         группа оплаты
     * @param index      номер группы
     * @param selected   выбрана ли
     * @param affordable хватает ли баланса при текущем количестве
     * @param checked    известен ли баланс (есть игрок)
     */
    public record PaymentOption(String id, int index, boolean selected, boolean affordable, boolean checked) {
    }

    /**
     * Имена структур в графах.
     */
    public static final String CATEGORY = "SdmShopCategory";
    public static final String OFFER = "SdmShopOffer";
    public static final String REWARD = "SdmShopReward";
    public static final String PAYMENT_GROUP = "SdmShopPaymentGroup";
    public static final String COST = "SdmShopCost";
    public static final String PRICE = "SdmShopPrice";
    public static final String PROMO = "SdmShopPromo";
    public static final String PROMO_EFFECT = "SdmShopPromoEffect";
    public static final String LIMIT = "SdmShopLimit";
    public static final String CONDITION = "SdmShopCondition";
    public static final String CURRENCY = "SdmShopCurrency";
    public static final String COST_LINE = "SdmShopCostLine";
    public static final String PROMO_LINE = "SdmShopPromoLine";
    public static final String PAYMENT_OPTION = "SdmShopPaymentOption";

    private static boolean registered;

    private ShopUiStructs() {
    }

    /**
     * Регистрирует структуры; повторный вызов ничего не делает. Структуры нужны раньше нод и контракта.
     */
    public static synchronized void register() {
        if (registered) return;
        for (StructType type : types()) Structs.register(type);
        registered = true;
    }

    /**
     * @return все структуры магазина
     */
    public static List<StructType> types() {
        return List.of(
                StructType.ofRecord(CATEGORY, Category.class),
                StructType.ofRecord(OFFER, Offer.class),
                StructType.ofRecord(REWARD, Reward.class),
                StructType.ofRecord(PAYMENT_GROUP, PaymentGroup.class),
                StructType.ofRecord(COST, Cost.class),
                StructType.ofRecord(PRICE, Price.class),
                StructType.ofRecord(PROMO, Promo.class),
                StructType.ofRecord(PROMO_EFFECT, PromoEffect.class),
                StructType.ofRecord(LIMIT, Limit.class),
                StructType.ofRecord(CONDITION, Condition.class),
                StructType.ofRecord(CURRENCY, Currency.class),
                StructType.ofRecord(COST_LINE, CostLine.class),
                StructType.ofRecord(PROMO_LINE, PromoLine.class),
                StructType.ofRecord(PAYMENT_OPTION, PaymentOption.class));
    }

    /**
     * @param struct имя структуры
     * @return тип пина {@code struct:Имя}
     */
    static String struct(String struct) {
        return "struct:" + struct;
    }

    /**
     * @param struct имя структуры
     * @return тип пина {@code list:struct:Имя}
     */
    static String list(String struct) {
        return "list:struct:" + struct;
    }
}
