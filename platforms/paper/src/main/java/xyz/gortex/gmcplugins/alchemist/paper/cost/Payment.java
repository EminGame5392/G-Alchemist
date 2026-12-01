// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.bukkit.entity.Player;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;

/**
 * Составная оплата {@link MixPrice}: проверка всех источников, списание по очереди и возврат
 * в обратном порядке. Одноразовый объект одной операции.
 */
public final class Payment {
    private final List<CostSource> sources;
    private final List<CostSource> charged = new ArrayList<>();

    private Payment(List<CostSource> sources) {
        this.sources = Collections.unmodifiableList(sources);
    }

    /**
     * Строит оплату. Пусто с причиной {@link MixFailReason#ECONOMY_UNAVAILABLE}, если цена содержит
     * деньги, а провайдер отсутствует или не готов.
     */
    public static Plan plan(MixPrice price, MoneyProvider money) {
        List<CostSource> sources = new ArrayList<>();
        if (price.getMoney().signum() > 0) {
            if (money == null || !money.available()) {
                return new Plan(null, MixFailReason.ECONOMY_UNAVAILABLE);
            }
            sources.add(new MoneyCost(price.getMoney(), money));
        }
        if (price.getExperienceLevels() > 0) {
            sources.add(new LevelCost(price.getExperienceLevels()));
        }
        if (price.getExperiencePoints() > 0) {
            sources.add(new PointCost(price.getExperiencePoints()));
        }
        if (!price.getItems().isEmpty()) {
            sources.add(new ItemCost(price.getItems()));
        }
        return new Plan(new Payment(sources), null);
    }

    public boolean canPay(Player player) {
        for (CostSource source : sources) {
            if (!source.canPay(player)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Списывает источники по очереди до первого отказа. После отказа вызывающий код обязан
     * вызвать {@link #refund}, чтобы вернуть уже списанное и записать сбои возврата.
     *
     * @return пусто при успехе, иначе {@link MixFailReason#PAYMENT_FAILED}
     */
    public Optional<MixFailReason> charge(Player player) {
        for (CostSource source : sources) {
            boolean ok;
            try {
                ok = source.charge(player);
            } catch (RuntimeException failure) {
                ok = false;
            }
            if (!ok) {
                if (source.hasPartialCharge()) {
                    charged.add(source);
                }
                return Optional.of(MixFailReason.PAYMENT_FAILED);
            }
            charged.add(source);
        }
        return Optional.empty();
    }

    /**
     * Возвращает списанное в обратном порядке.
     *
     * @return описания источников, которые вернуть не удалось
     */
    public List<String> refund(Player player) {
        List<String> failed = new ArrayList<>();
        for (int i = charged.size() - 1; i >= 0; i--) {
            CostSource source = charged.get(i);
            boolean ok;
            try {
                ok = source.refund(player);
            } catch (RuntimeException failure) {
                ok = false;
            }
            if (!ok) {
                failed.add(source.describe());
            }
        }
        charged.clear();
        return failed;
    }

    List<CostSource> sources() {
        return sources;
    }

    /** Результат построения оплаты. */
    public static final class Plan {
        private final Payment payment;
        private final MixFailReason failure;

        private Plan(Payment payment, MixFailReason failure) {
            this.payment = payment;
            this.failure = failure;
        }

        public Optional<Payment> payment() {
            return Optional.ofNullable(payment);
        }

        public Optional<MixFailReason> failure() {
            return Optional.ofNullable(failure);
        }
    }
}
