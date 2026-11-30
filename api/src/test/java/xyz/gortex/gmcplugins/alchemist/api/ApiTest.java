// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixFailEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixPrepareEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixSuccessEvent;

class ApiTest {
    private static final Player PLAYER = (Player) Proxy.newProxyInstance(ApiTest.class.getClassLoader(),
            new Class<?>[] {Player.class}, (proxy, method, args) -> {
                if (method.getName().equals("hashCode")) {
                    return 1;
                }
                if (method.getName().equals("equals")) {
                    return proxy == args[0];
                }
                throw new UnsupportedOperationException(method.getName());
            });

    @Test
    void priceValuesAndEquality() {
        Map<Material, Integer> items = new HashMap<>();
        items.put(Material.GLOWSTONE_DUST, 2);
        MixPrice price = MixPrice.of(3, 10, items, new BigDecimal("12.50"));
        items.put(Material.REDSTONE, 1);
        assertEquals(Collections.singletonMap(Material.GLOWSTONE_DUST, 2), price.getItems());
        assertThrows(UnsupportedOperationException.class, () -> price.getItems().clear());
        assertEquals(3, price.getExperienceLevels());
        assertEquals(10, price.getExperiencePoints());
        assertFalse(price.isFree());
        MixPrice same = MixPrice.of(3, 10, Collections.singletonMap(Material.GLOWSTONE_DUST, 2),
                new BigDecimal("12.5"));
        assertEquals(price, same);
        assertEquals(price.hashCode(), same.hashCode());
        assertNotEquals(price, MixPrice.FREE);
        assertNotEquals(price, "x");
        assertTrue(price.toString().contains("money=12.50"));
        assertTrue(MixPrice.FREE.isFree());
        assertEquals(MixPrice.FREE, MixPrice.of(0, 0, Collections.<Material, Integer>emptyMap(), BigDecimal.ZERO));
    }

    @Test
    void priceFieldsDistinguishEquality() {
        Map<Material, Integer> none = Collections.emptyMap();
        assertFalse(MixPrice.of(1, 0, none, BigDecimal.ZERO).isFree());
        assertFalse(MixPrice.of(0, 1, none, BigDecimal.ZERO).isFree());
        assertFalse(MixPrice.of(0, 0, none, BigDecimal.ONE).isFree());
        assertNotEquals(MixPrice.of(1, 0, none, BigDecimal.ZERO), MixPrice.of(0, 1, none, BigDecimal.ZERO));
        assertNotEquals(MixPrice.of(0, 1, none, BigDecimal.ZERO), MixPrice.of(0, 2, none, BigDecimal.ZERO));
        assertNotEquals(MixPrice.of(0, 0, Collections.singletonMap(Material.STONE, 1), BigDecimal.ZERO),
                MixPrice.FREE);
        assertNotEquals(MixPrice.of(0, 0, none, BigDecimal.ONE), MixPrice.FREE);
    }

    @Test
    void priceValidation() {
        Map<Material, Integer> none = Collections.emptyMap();
        assertThrows(IllegalArgumentException.class, () -> MixPrice.of(-1, 0, none, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> MixPrice.of(0, -1, none, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> MixPrice.of(0, 0, none, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class,
                () -> MixPrice.of(0, 0, Collections.singletonMap(Material.STONE, 0), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> MixPrice.of(0, 0, Collections.<Material, Integer>singletonMap(Material.STONE, null),
                        BigDecimal.ZERO));
        assertThrows(NullPointerException.class, () -> MixPrice.of(0, 0, null, BigDecimal.ZERO));
        assertThrows(NullPointerException.class, () -> MixPrice.of(0, 0, none, null));
    }

    @Test
    void prepareEventCopiesItemsAndAllowsPriceChange() {
        ItemStack first = new ItemStack(Material.POTION);
        ItemStack second = new ItemStack(Material.POTION);
        ItemStack result = new ItemStack(Material.POTION);
        AlchemistMixPrepareEvent event = new AlchemistMixPrepareEvent(PLAYER, first, second, result, MixPrice.FREE);
        first.setType(Material.STONE);
        assertEquals(Material.POTION, event.getFirstInput().getType());
        ItemStack copy = event.getResult();
        copy.setType(Material.STONE);
        assertEquals(Material.POTION, event.getResult().getType());
        assertNotSame(event.getSecondInput(), event.getSecondInput());
        assertSame(PLAYER, event.getPlayer());
        assertSame(MixPrice.FREE, event.getPrice());
        MixPrice paid = MixPrice.of(1, 0, Collections.<Material, Integer>emptyMap(), BigDecimal.ZERO);
        event.setPrice(paid);
        assertSame(paid, event.getPrice());
        assertThrows(NullPointerException.class, () -> event.setPrice(null));
        assertFalse(event.isCancelled());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertSame(AlchemistMixPrepareEvent.getHandlerList(), event.getHandlers());
        assertThrows(NullPointerException.class,
                () -> new AlchemistMixPrepareEvent(PLAYER, first, second, result, null));
    }

    @Test
    void successAndFailEvents() {
        ItemStack result = new ItemStack(Material.SPLASH_POTION);
        AlchemistMixSuccessEvent success = new AlchemistMixSuccessEvent(PLAYER, result, MixPrice.FREE);
        result.setAmount(5);
        assertEquals(1, success.getResult().getAmount());
        assertSame(MixPrice.FREE, success.getCharged());
        assertSame(AlchemistMixSuccessEvent.getHandlerList(), success.getHandlers());
        AlchemistMixFailEvent fail = new AlchemistMixFailEvent(PLAYER, MixFailReason.CANNOT_PAY);
        assertEquals(MixFailReason.CANNOT_PAY, fail.getReason());
        assertSame(AlchemistMixFailEvent.getHandlerList(), fail.getHandlers());
        assertThrows(NullPointerException.class, () -> new AlchemistMixFailEvent(PLAYER, null));
        assertThrows(NullPointerException.class, () -> new AlchemistMixFailEvent(null, MixFailReason.CANCELLED));
    }
}
