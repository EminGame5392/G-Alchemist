// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

/** Источник цены в {@code cost.sources}. */
public enum CostSourceType {
    FREE("free"),
    EXPERIENCE("experience"),
    ITEMS("items"),
    VAULT("vault");

    private final String configKey;

    CostSourceType(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }
}
