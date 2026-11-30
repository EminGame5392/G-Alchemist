// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.mix;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;

/** Итог операции смешивания для меню и сообщений игроку. */
public final class MixResult {
    private final ItemStack result;
    private final MixPrice charged;
    private final MixFailReason reason;
    private final List<EffectKey> effects;

    private MixResult(ItemStack result, MixPrice charged, MixFailReason reason, List<EffectKey> effects) {
        this.result = result;
        this.charged = charged;
        this.reason = reason;
        this.effects = Collections.unmodifiableList(effects);
    }

    static MixResult success(ItemStack result, MixPrice charged) {
        return new MixResult(Objects.requireNonNull(result), Objects.requireNonNull(charged), null,
                Collections.<EffectKey>emptyList());
    }

    static MixResult failure(MixFailReason reason, List<EffectKey> effects) {
        return new MixResult(null, null, Objects.requireNonNull(reason), effects);
    }

    public boolean succeeded() {
        return reason == null;
    }

    public Optional<ItemStack> result() {
        return Optional.ofNullable(result);
    }

    public Optional<MixPrice> charged() {
        return Optional.ofNullable(charged);
    }

    public Optional<MixFailReason> reason() {
        return Optional.ofNullable(reason);
    }

    /** Эффекты, вызвавшие отказ правил (запрещённые или несовместимые). */
    public List<EffectKey> effects() {
        return effects;
    }
}
