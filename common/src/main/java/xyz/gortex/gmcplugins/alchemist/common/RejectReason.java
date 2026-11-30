// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

/** Причина отказа правил смешивания. Каждой причине соответствует ключ локали. */
public enum RejectReason {
    FORM_NOT_ALLOWED,
    FORM_MISMATCH,
    ALREADY_MIXED,
    NO_EFFECTS,
    BLOCKED_EFFECT,
    INCOMPATIBLE_EFFECTS,
    TOO_MANY_EFFECTS
}
