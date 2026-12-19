package dev.sixik.sdmshop2.libs.shop.client.ui.root;

import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.CurrencyIcon;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorState;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.render.SimpleTextureHandle;
import dev.sixik.unigui.api.text.TextOverflowMode;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * Reusable player-balance view, including unsaved editor currency previews.
 */
public final class ShopCurrencyPanel extends LinearBox {
    /**
     * Creates a vertical currency balance panel.
     */
    public ShopCurrencyPanel() {
        super(Orientation.VERTICAL);
    }

    private static String formatCompactBalance(BigDecimal balance) {
        double val = balance.doubleValue();
        if (Math.abs(val) >= 1_000_000.0) {
            return ShopOfferPresentation.formatAmount(val / 1_000_000.0) + "M";
        }
        return ShopOfferPresentation.formatAmount(val);
    }

    private static Widget itemIcon(ItemStack stack) {
        ShopItemWidget itemWidget = new ShopItemWidget(stack, 13.0f);
        itemWidget.decorations(false);
        itemWidget.layout(s -> s.fixed(14.0f, 14.0f).flexNone());
        return itemWidget;
    }

    private static Widget textureIcon(String tex) {
        ImageView img = new ImageView(new SimpleTextureHandle(tex, 14, 14, tex));
        img.layout(s -> s.size(14.0f, 14.0f).flexNone());
        return img;
    }

    public void refreshCurrencies() {
        this.clearChildren();
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        if (player == null) return;

        boolean isEditor = ShopEditorState.get().isEditorMode();
        Set<ResourceLocation> processedIds = new HashSet<>();
        if (isEditor) {
            for (CurrencyDraft draft : ShopEditorState.get().getCurrencyDrafts()) {
                if (draft.kind() == CurrencyDraft.Kind.DELETE) continue;
                processedIds.add(draft.id());
                ICurrency liveCur = SDMEconomyServiceClient.getCurrency(draft.id());
                addCurrencyRow(player, draft.id(), draft.displayName(), draft, liveCur);
            }
        }
        for (ICurrency currency : SDMEconomyServiceClient.getAllCurrencies().values()) {
            if (currency == null) continue;
            ResourceLocation id = currency.getId();
            if (isEditor) {
                if (processedIds.contains(id)) continue;
                if (ShopEditorState.get().isCurrencyDeleted(id)) continue;
            }
            addCurrencyRow(player, id, currency.getDisplayName().getString(), null, currency);
        }
    }

    private void addCurrencyRow(
            Player player,
            ResourceLocation currencyId,
            String displayName,
            @Nullable CurrencyDraft draft,
            @Nullable ICurrency currency) {
        HBox row = new HBox();
        ShopStyles.surface(row, ShopTheme.BG_CARD, ShopTheme.BORDER_SEPARATOR, ShopTheme.RADIUS_BUTTON);
        row.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .height(22.0f)
                                .padding(6.0f, 0.0f)
                                .gap(4.0f)
                                .widthPercent(100.0f)
                                .minWidth(0.0f)
                                .overflow(Overflow.HIDDEN)
                                .flexNone());

        HBox leftPart = new HBox();
        leftPart.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .gap(5.0f)
                                .minWidth(0.0f)
                                .overflow(Overflow.HIDDEN)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f));
        Widget iconWidget = buildCurrencyIconWidget(draft, currency);
        if (iconWidget != null) {
            leftPart.addChild(iconWidget);
        }
        Label nameLabel = new Label(displayName);
        nameLabel.overflowMode(TextOverflowMode.ELLIPSIS);
        nameLabel.color().setArgb(ShopTheme.TEXT_SECONDARY);
        nameLabel.layout(style -> style.minWidth(0.0f).flexShrink(1.0f));
        leftPart.addChild(nameLabel);

        BigDecimal balance = BigDecimal.ZERO;
        if (currency != null) {
            BigDecimal b = SDMEconomyServiceClient.getBalance(currency, player);
            if (b != null) balance = b;
        }
        String balanceStr = formatCompactBalance(balance);
        Label balanceLabel = new Label(balanceStr);
        balanceLabel.color().setArgb(
                balance.signum() == 0 ? ShopTheme.TEXT_MUTED : ShopTheme.TEXT_GOLD);
        balanceLabel.layout(style -> style.flexNone());

        row.addChild(leftPart);
        row.addChild(balanceLabel);
        this.addChild(row);
    }

    /**
     * Creates the icon of a live currency as shown in the wallet panel.
     *
     * @param currency currency to draw, or null for the fallback coin.
     * @return fresh 14x14 icon widget.
     */
    public static Widget currencyIcon(@Nullable ICurrency currency) {
        return buildCurrencyIconWidget(null, currency);
    }

    private static Widget buildCurrencyIconWidget(
            @Nullable CurrencyDraft draft, @Nullable ICurrency currency) {
        if (draft != null) {
            if (draft.kind() == CurrencyDraft.Kind.ITEM
                    && draft.itemStack() != null
                    && !draft.itemStack().isEmpty()) {
                return itemIcon(draft.itemStack());
            } else if (draft.kind() == CurrencyDraft.Kind.TEXTURE && draft.iconTexture() != null) {
                return textureIcon(draft.iconTexture().toString());
            } else if (draft.kind() == CurrencyDraft.Kind.TEXT) {
                String sym = draft.iconText();
                if (sym == null || sym.isBlank()) sym = "$";
                return createTextIconBadge(sym);
            }
        }
        if (currency instanceof ExternalItemCurrency eic && !eic.getItemType().isEmpty()) {
            return itemIcon(eic.getItemType());
        }
        if (currency != null) {
            CurrencyIcon curIcon = currency.getIcon();
            if (curIcon != null) {
                if (curIcon.type() == IconType.ITEM) {
                    ItemStack iconStack =
                            curIcon.icon() instanceof ItemStack s
                                    ? s
                                    : (curIcon.icon() instanceof Item it
                                    ? it.getDefaultInstance()
                                    : null);
                    if (iconStack != null && !iconStack.isEmpty()) {
                        return itemIcon(iconStack);
                    }
                } else if (curIcon.type() == IconType.TEXTURE) {
                    if (curIcon.icon() instanceof ResourceLocation loc) {
                        return textureIcon(loc.toString());
                    } else if (curIcon.icon() instanceof String str) {
                        if (str.contains(":") || str.contains("/") || str.endsWith(".png")) {
                            return textureIcon(str);
                        } else {
                            return createTextIconBadge(str);
                        }
                    }
                } else if (curIcon.type() == IconType.TEXT) {
                    String sym = curIcon.icon() instanceof String str ? str : "$";
                    return createTextIconBadge(sym);
                }
            }
            String sym = "$";
            try {
                sym = currency.format(BigDecimal.ONE).replaceAll("[0-9.,\\s]", "");
                if (sym.isBlank()) sym = "$";
            } catch (Exception ignored) {
            }
            return createTextIconBadge(sym);
        }
        return itemIcon(new ItemStack(Items.GOLD_NUGGET));
    }

    private static HBox createTextIconBadge(String symbol) {
        HBox badge = new HBox();
        ShopStyles.surface(badge, ShopTheme.GOLD_SUBTLE_BG, ShopTheme.GOLD_SOFT_BORDER, ShopTheme.RADIUS_BADGE);
        badge.layout(
                s ->
                        s.fixed(14.0f, 14.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        Label iconLbl = new Label(symbol);
        iconLbl.color().setArgb(ShopTheme.TEXT_GOLD);
        badge.addChild(iconLbl);
        return badge;
    }
}
