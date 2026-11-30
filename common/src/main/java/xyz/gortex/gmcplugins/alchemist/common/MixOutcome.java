// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Результат правил: смесь или отказ с причиной и затронутыми эффектами. */
public final class MixOutcome {
    private final PotionSnapshot result;
    private final RejectReason reason;
    private final List<EffectKey> effects;

    private MixOutcome(PotionSnapshot result, RejectReason reason, List<EffectKey> effects) {
        this.result = result;
        this.reason = reason;
        this.effects = Collections.unmodifiableList(effects);
    }

    static MixOutcome mixed(PotionSnapshot result) {
        return new MixOutcome(Objects.requireNonNull(result, "result"), null, Collections.<EffectKey>emptyList());
    }

    static MixOutcome rejected(RejectReason reason, List<EffectKey> effects) {
        return new MixOutcome(null, Objects.requireNonNull(reason, "reason"), effects);
    }

    public boolean isMixed() {
        return result != null;
    }

    public Optional<PotionSnapshot> result() {
        return Optional.ofNullable(result);
    }

    public Optional<RejectReason> reason() {
        return Optional.ofNullable(reason);
    }

    /** Эффекты, из-за которых отказ (запрещённые или несовместимая пара); иначе пусто. */
    public List<EffectKey> effects() {
        return effects;
    }

    @Override
    public String toString() {
        return isMixed() ? "Mixed" + result : "Rejected[" + reason + effects + "]";
    }
}
