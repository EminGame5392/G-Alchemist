<!-- Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins -->
<!-- SPDX-License-Identifier: GPL-3.0-only -->
<!-- gortex | https://g-world.fun -->

# G-Alchemist

Бесплатный плагин семейства GMCPlugins: смешивание двух зелий в одно по настраиваемым правилам
и за настраиваемую плату. Лицензия — GPL-3.0-only.

## Возможности MVP

- `/alchemist` открывает меню из девяти ячеек. Игрок кладёт по одному зелью в два входных слота,
  видит цену на кнопке «Смешать» и получает смесь в инвентарь.
- Оформление и режим задаются отдельно в `menu.yml`. В режиме DeluxeMenus внешнее меню открывает
  рабочее окно через `/alchemist mix`.
- Профили слияния `classic`, `max`, `sum-duration`; пределы уровня, длительности и числа эффектов;
  запрещённые эффекты и несовместимые пары; формы `potion`, `splash_potion`, `lingering_potion`.
- Цена: бесплатно, опыт (уровни или очки), предметы, деньги через Vault — по отдельности или вместе,
  `base + per-effect × число эффектов`. При неудачной оплате выполняется возврат списанного; отказ возврата Vault записывается в SEVERE и требует ручной компенсации.
- События `AlchemistMixPrepareEvent`, `AlchemistMixSuccessEvent`, `AlchemistMixFailEvent` для других плагинов.
- Конфиг `settings.yml` с проверкой и `/alchemist reload`, тексты в `ru_RU.yml` (MiniMessage).

Если списание предметной цены остановилось посередине, плагин возвращает
уже списанные предметы вместе с другими подтверждёнными платежами. При
сбое записи результата возврат оплаты и восстановление каждого входного
слота выполняются отдельно. Детали неудачного возврата доступны оператору
в журнале сервера.

## Состояние

MVP `1.0.0-SNAPSHOT` проверен на локальном стенде. Предвыпуск доступен на GitHub.
Целевая платформа — Paper/Purpur 1.16.5 поверх G-Core (линия `legacy`). Другие платформы не заявлены.

Код проверен тестами с фейками Bukkit и G-Core и smoke-сценарием на одном стенде Purpur 1.16.5
за Velocity с пробным клиентом.
Настоящий клиент Minecraft, LuckPerms и ViaVersion не проверялись.
См. [известные ограничения](docs/public/known-limitations.md).

## Модули

- `common` — модель зелий, таблица ванильных зелий Java 1.16, профили, пределы, формула цены; без Bukkit;
- `api` — публичные события и `MixPrice`, `MixFailReason` (API-снимок в `check`);
- `platforms/paper` — плагин: кодек зелий, маркер `galchemist:mix`, оплата, операция смешивания,
  меню на G-Core GUI, команды, конфиг и локаль;
- `integrations/vault` — необязательные деньги через Vault Economy (VaultAPI только при компиляции);
- `distributions/legacy` — серверный `G-Alchemist-<version>-legacy.jar` без сторонних библиотек;
- `integration-tests/test-economy` — плагин только для тестового стенда.

## Сборка

Нужны JDK 17 для Gradle и JDK 8 (не JRE) для тестов, а также `sh` из Git for Windows в `PATH`.
G-Core подключается composite build из соседнего клона публичного репозитория G-Core.

```bash
./gradlew clean check
./gradlew --offline clean check
```

Серверный JAR появляется в `distributions/legacy/build/libs/` после `assemble`. Стендовый плагин
собирается отдельно: `./gradlew :integration-tests:test-economy:jar`.

## Документы

Для операторов и разработчиков плагинов:

- [Установка и совместимость](docs/public/installation.md)
- [Настройка: файлы, ключи, цена, команды, права](docs/public/configuration.md)
- [События API](docs/public/api.md)
- [Известные ограничения](docs/public/known-limitations.md)

[Руководство проекта](docs/wiki/Home.md).
