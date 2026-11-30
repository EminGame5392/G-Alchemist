// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;

/** Неизменяемый снимок {@code settings.yml}: правила смешивания и цена. */
public final class AlchemistSettings {
    private final MixRules rules;
    private final PriceFormula price;
    private final Set<CostSourceType> sources;

    public AlchemistSettings(MixRules rules, PriceFormula price, Set<CostSourceType> sources) {
        this.rules = Objects.requireNonNull(rules, "rules");
        this.price = Objects.requireNonNull(price, "price");
        if (Objects.requireNonNull(sources, "sources").isEmpty()) {
            throw new IllegalArgumentException("at least one cost source is required");
        }
        this.sources = Collections.unmodifiableSet(EnumSet.copyOf(sources));
    }

    public MixRules rules() {
        return rules;
    }

    public PriceFormula price() {
        return price;
    }

    public Set<CostSourceType> sources() {
        return sources;
    }

    /** Цена содержит Vault: без экономики смешивание выключается. */
    public boolean requiresEconomy() {
        return sources.contains(CostSourceType.VAULT);
    }
}
