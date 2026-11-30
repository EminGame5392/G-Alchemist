// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api;

/** Причина, по которой смешивание не состоялось. Предметы и цена в этом случае не изменены. */
public enum MixFailReason {
    /** Форма зелья не разрешена конфигом. */
    FORM_NOT_ALLOWED,
    /** Зелья разной формы. */
    FORM_MISMATCH,
    /** Одно из зелий уже смешано, а повтор запрещён. */
    ALREADY_MIXED,
    /** У зелья нет эффектов. */
    NO_EFFECTS,
    /** Есть запрещённый эффект. */
    BLOCKED_EFFECT,
    /** Результат содержал бы несовместимые эффекты. */
    INCOMPATIBLE_EFFECTS,
    /** Результат содержал бы больше эффектов, чем разрешено. */
    TOO_MANY_EFFECTS,
    /** Выбранное зелье изменилось или исчезло из инвентаря до подтверждения. */
    INPUT_CHANGED,
    /** Нет места для результата. */
    NO_SPACE,
    /** Игроку не хватает опыта, предметов или денег. */
    CANNOT_PAY,
    /** Источник оплаты отказал при списании. */
    PAYMENT_FAILED,
    /** Конфиг требует Vault, но Vault или economy-провайдер недоступен. */
    ECONOMY_UNAVAILABLE,
    /** Смешивание отменено обработчиком {@link xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixPrepareEvent}. */
    CANCELLED,
    /** Внутренняя ошибка; изменения откатаны. */
    INTERNAL_ERROR
}
