<!-- Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins -->
<!-- SPDX-License-Identifier: GPL-3.0-only -->
<!-- gortex | https://g-world.fun -->

# События G-Alchemist для других плагинов

> Статус: сигнатуры MVP зафиксированы снимком `config/api/g-alchemist-api-1.0.0-mvp.txt`.
> Модуль `api` не опубликован; до выпуска 1.0.0 сигнатуры меняются только с утверждением.

Модуль `api` (пакет `xyz.gortex.gmcplugins.alchemist.api`) — Java 8, зависит только от Paper API.
Подключайте его `compileOnly`, а в `plugin.yml` своего плагина укажите `depend` или
`softdepend: [G-Alchemist]`. Классы `api` входят в серверный JAR G-Alchemist.

Все события вызываются в главном потоке, внутри одной операции смешивания.

## Порядок

1. Проверка, что выбранные зелья не изменились, и правил смешивания.
   Отказ → `AlchemistMixFailEvent`.
2. Проверка места для результата. Отказ → `AlchemistMixFailEvent` (`NO_SPACE`).
3. `AlchemistMixPrepareEvent` — до оплаты. Отмена → `AlchemistMixFailEvent` (`CANCELLED`).
4. Оплата по цене из события. Отказ → `AlchemistMixFailEvent`.
5. Замена зелий результатом → `AlchemistMixSuccessEvent`.

Меню проверяет правила и при выборе зелий, для предпросмотра. Такие проверки событий не вызывают.

## `AlchemistMixPrepareEvent`

`PlayerEvent`, `Cancellable`.

| Метод | Описание |
| --- | --- |
| `getFirstInput()`, `getSecondInput()` | копии выбранных зелий |
| `getResult()` | копия будущего результата |
| `getPrice()` / `setPrice(MixPrice)` | цена; `MixPrice.FREE` делает смешивание бесплатным |
| `setCancelled(true)` | отменить смешивание без изменений |

Изменение копий не влияет на инвентарь и результат. Если у игрока право
`galchemist.bypass.cost`, событие приходит с ценой `MixPrice.FREE`. Цена с деньгами при
отсутствии экономики Vault даёт отказ `ECONOMY_UNAVAILABLE`.

## `AlchemistMixSuccessEvent`

`PlayerEvent`. `getResult()` — копия выданного предмета, `getCharged()` — фактически
списанная цена.

## `AlchemistMixFailEvent`

`PlayerEvent`. `getReason()` возвращает `MixFailReason`:

| Значение | Причина |
| --- | --- |
| `FORM_NOT_ALLOWED`, `FORM_MISMATCH` | форма не разрешена; формы зелий разные |
| `ALREADY_MIXED` | смесь при `allow-remix: false` |
| `NO_EFFECTS` | у зелья нет эффектов |
| `BLOCKED_EFFECT`, `INCOMPATIBLE_EFFECTS`, `TOO_MANY_EFFECTS` | запрет, несовместимость, предел числа эффектов |
| `INPUT_CHANGED` | зелье в слоте изменилось после выбора |
| `NO_SPACE` | некуда положить результат |
| `CANNOT_PAY` | игроку не хватает опыта, предметов или денег |
| `PAYMENT_FAILED` | источник цены отказал при списании |
| `ECONOMY_UNAVAILABLE` | в цене есть деньги, а экономики нет |
| `CANCELLED` | `AlchemistMixPrepareEvent` отменён |
| `INTERNAL_ERROR` | сбой после проверки; оплата возвращена, подробности в журнале |

## `MixPrice`

Неизменяемое значение: уровни опыта, очки опыта, предметы (`Map<Material, Integer>`)
и деньги (`BigDecimal`). Создаётся через `MixPrice.of(levels, points, items, money)`.

## Маркер смеси

Результат хранит в `PersistentDataContainer` ключ `galchemist:mix` типа `INTEGER`, значение `1`.
Маркер любой версии означает смесь. Lore для распознавания не используется.
