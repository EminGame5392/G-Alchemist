// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.List;
import java.util.Locale;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.RejectReason;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;

/** Ключи локали причин отказа: {@code reason.<имя-через-дефис>}, аргумент {@code effects}. */
final class Reasons {
    static final String UNSUPPORTED = "reason.unsupported";

    private Reasons() {
    }

    static String key(Enum<?> reason) {
        return "reason." + reason.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    static LocalizedMessage message(MixFailReason reason, List<EffectKey> effects, Texts texts) {
        return Texts.message(key(reason), "effects", texts.effectNames(effects));
    }

    static LocalizedMessage message(MixOutcome rejected, Texts texts) {
        RejectReason reason = rejected.reason().orElseThrow(() -> new IllegalArgumentException("outcome is mixed"));
        return Texts.message(key(reason), "effects", texts.effectNames(rejected.effects()));
    }
}
