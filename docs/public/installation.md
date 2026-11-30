<!-- Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins -->
<!-- SPDX-License-Identifier: GPL-3.0-only -->
<!-- gortex | https://g-world.fun -->

# Установка G-Alchemist

> Статус: MVP `1.0.0-SNAPSHOT`, релиза и опубликованных JAR нет. Описание соответствует
> локальной сборке 8 ноября 2026.

## Совместимость

| Компонент | Состояние |
| --- | --- |
| Purpur `1.16.5-1171` | проверен smoke-сценарием на одном стенде за Velocity `4.3.1-45`, JDK 16 |
| Paper 1.16.5 | целевая платформа линии `legacy`, отдельно не проверялся |
| Spigot без Paper, Folia, Minecraft 1.17+ | не поддерживаются |
| Клиенты новее 1.16.5 через ViaVersion | не проверялись |
| G-Core | обязателен: `G-Core-1.0.0-SNAPSHOT-legacy.jar` из той же линии `legacy` |
| Vault `1.7.3` и плагин экономики | нужны только для цены `vault` |
| LuckPerms | не требуется; права работают через любой менеджер прав, проверены только default из `plugin.yml` |

G-Core и G-Alchemist пока собираются локально, API G-Core не опубликован. Версии ядра и плагина
должны быть из одной сборки.

## Установка

1. Остановите сервер.
2. Положите в `plugins/`:
   - `G-Core-<version>-legacy.jar`;
   - `G-Alchemist-<version>-legacy.jar`;
   - при цене `vault` — `Vault.jar` и плагин экономики.
3. Запустите сервер. G-Alchemist создаст файлы по умолчанию:
   - `plugins/G-Core/configs/galchemist/settings.yml`;
   - `plugins/G-Core/locales/galchemist/ru_RU.yml`.
4. Настройте цену и пределы ([настройка](configuration.md)) и выполните `/alchemist reload`.

Отдельной папки `plugins/G-Alchemist/` плагин не использует: файлы лежат в каталоге G-Core.
Постоянных данных игроков нет. Единственные сохраняемые данные — маркер `galchemist:mix`
в предметах-результатах.

По умолчанию смешивание стоит 3 уровня опыта, доступно всем игрокам, а зелья с мгновенным уроном
и отравлением не смешиваются.

## Сборка из исходников

Нужны JDK 17 (Gradle), JDK 8 (тесты) и соседний каталог `../G-Core` с веткой
`feat/phase-5-messaging`. Подробности — в [README](../../README.md#сборка).

```bash
./gradlew clean check
```

Серверный JAR: `distributions/legacy/build/libs/G-Alchemist-<version>-legacy.jar`.

## Обновление

- Файлы настроек и локали не перезаписываются. Новые ключи переносите вручную, сверяясь
  с файлами в JAR (`galchemist/settings.yml`, `galchemist/ru_RU.yml`).
- Неизвестный ключ в `settings.yml` — ошибка: после обновления, удалившего ключ, плагин
  откажется загрузить конфиг до исправления.
- Предметы с маркером любой версии остаются смесями и не смешиваются повторно без `allow-remix`.

## Удаление

Удалите JAR и, при желании, каталоги `galchemist` в `plugins/G-Core/configs/` и
`plugins/G-Core/locales/`. Уже выданные смеси остаются обычными зельями с custom effects.
