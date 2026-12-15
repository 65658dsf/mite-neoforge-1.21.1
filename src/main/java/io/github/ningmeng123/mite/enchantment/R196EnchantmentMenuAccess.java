package io.github.ningmeng123.mite.enchantment;

/** Server quotes are synchronized separately from vanilla offer levels. @author NingMeng123 */
public interface R196EnchantmentMenuAccess {
    int REFRESH_BUTTON = 3;

    boolean mite$usesSourceEnchanting();
    boolean mite$canRefresh();
    int mite$experienceCost(int slot);
}
