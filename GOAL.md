# WarStuff: порт на Minecraft 1.21.1 + NeoForge

Спецификация goal. Источник истины для всей работы; при конфликте с догадками приоритет у этого файла и у декомпилированного кода 1.7.10.

## Цель

Портировать мод WarStuff с Forge 1.7.10 на Minecraft 1.21.1 + NeoForge: восстановить утраченные исходники из собранного jar, перенести весь контент 1:1 и выпустить релиз-готовый артефакт.

## Контекст (проверено, можно доверять)

- Единственный исходник: `E:\warstuff_port\warstuff_mod_1.7.10.jar` (235 КБ, 144 записи).
- `mcmod.info`: modid=warstuff, name=WarStuff, version=1.3, авторы bbProgrammer и estplayer. Лицензии в jar нет.
- Внутри: 29 классов в пакете `warstuff` (`warstuff.*` и `warstuff.weapon.*`), ~2500 строк; 55 блоков + 38 предметов; 90 крафтов, заданных кодом; 103 PNG-текстуры; `warstuff.png` (лого/иконка вкладки).
- Классы деобфусцированы по MCP 12 stable (`net.minecraft.item.Item`, методы/поля в виде `func_*`/`field_*`). Декомпиляция Vineflower 1.10.1 проверена и дала читаемый Java-код по всем 29 классам.
- В jar НЕТ lang-файла, нет звуков, нет JSON-моделей и blockstates: всё это нужно создать.
- Все 103 текстуры содержат заглавные буквы в именах. В 1.21.1 `ResourceLocation` запрещает заглавные, поэтому переименование в нижний регистр обязательно. Проверено: после lowercasing коллизий имён нет.
- Регистрационные имена в 1.7.10 тоже с заглавными (`GameRegistry.registerItem(WfHelmet, "WfHelmet")`, `"fCamo"`). Правило id: нижний регистр исходного имени без других изменений (`warstuff:wfhelmet`, `warstuff:fcamo`, `warstuff:wcarbonglass`).

## Окружение

- Windows, Git Bash, git 2.53. Сеть есть.
- Установлены JDK 17, JDK 26, JRE 8. JDK 21 нет, а Minecraft 1.21.1 требует Java 21. Решено через Gradle toolchain 21 + плагин `org.gradle.toolchains.foojay-resolver-convention`: foojay скачал Adoptium 21 в `~/.gradle/jdks`, системная установка не понадобилась. Демон Gradle запускается на JDK 17 (`org.gradle.java.home` в `gradle.properties`), потому что Gradle 8.12 не работает на JDK 26.
- Порт 25565 занят посторонним процессом, поэтому dev-сервер поднимается на 25566 (`run/server.properties`).
- Целевые версии: NeoForge 21.1.268, плагин ModDevGradle `net.neoforged.moddev` 2.0.150, Gradle wrapper 8.12. Перед стартом сверить требования MDG 2.0.x к Gradle и Java в официальной документации и зафиксировать фактические версии в `gradle.properties`.

## Этап 0. Восстановление эталона (не коммитить)

- Создать `.legacy/`, добавить в `.gitignore`.
- Распаковать jar в `.legacy/extracted`.
- Декомпилировать `warstuff_mod_1.7.10.jar` Vineflower 1.10.1 в `.legacy/src`.
- Скачать официальные маппинги `https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_stable/12-1.7.10/mcp_stable-12-1.7.10.zip`, распаковать `fields.csv`/`methods.csv` в `.legacy/mcp` и разрешить все `func_*`/`field_*` в человекочитаемые имена 1.7.10. Не угадывать имена — брать из этих csv.
- Сгенерировать в `.legacy/` разрешённые исходники и таблицу «старое имя → новое имя» — рабочий инструмент на весь порт.

## Этап 1. Скелет проекта

- Корень репозитория `E:\warstuff_port`: `src/main/java`, `src/main/resources`, `src/main/generated`, gradle wrapper, `build.gradle`, `gradle.properties`, `settings.gradle`.
- modid `warstuff`, версия мода 2.0.0, package `warstuff`, главный класс `WarStuff`.
- Создать `META-INF/neoforge.mods.toml` (modLoader=javafml, loaderVersion="[4,)", зависимости neoforge `[21.1.0,)`, minecraft `[1.21.1]`), `pack.mcmeta` с pack_format 34 и данными 48.
- Критерий этапа: `./gradlew build` собирает пустой мод, jar появляется в `build/libs`.

## Этап 2. Регистрация

- `DeferredRegister` для Block, Item, EntityType, CreativeModeTab.
- Перенести ВСЕ 93 записи из полей класса `warstuff` в реестры, id по правилу из раздела «Контекст».
- Креативная вкладка `warstuff` со всеми предметами, иконка из `warstuff.png`.

## Этап 3. Блоки (55)

- `BlockBehaviour.Properties` вместо Material и `setHardness`; свет `wCarbonLightOn`, прозрачность `wReinforcedGlass`/`wHazardGlass`/`wCarbonGlass`, sided-блоки (бывший `wSidedBlock` с тремя иконками) — на мульти-моделях blockstates.
- Палатки и бункеры (`wSmallTent`, `wBigTent`, `wBunker`): по клику разворачивается зашитая структура из блоков камуфляжа. Перенести на `useWithoutItem`/`useItemOn` + `ServerLevel#setBlock` с `BlockPos` и `InteractionResult`; сохранить геометрию, направление и расход/возврат предмета 1:1 как в декомпилированном коде.
- `wLightBlock`: переключение On/Off по клику, поведение сохранить как есть, не «улучшать».
- Все 55 blockstates + models + ссылки на текстуры.

## Этап 4. Предметы (38)

- Еда (`wMre` и подобное) — `FoodProperties`; сохранить nutrition/saturation из кода 1.7.10.
- Броня: 3 сета, 12 предметов, `ArmorItem` + `EquipmentSlot`; старые `WdArmor_1/2.png` → `assets/warstuff/textures/models/armor/wdarmor_layer_1.png` и `_layer_2.png` (то же для Wf, Ws); значения защиты и прочности из `EnumHelper.addArmorMaterial(10, {2,4,3,2}, 15)`.
- Ножи (`wKnife`, `wKnife2`, `wKnife3`) — `SwordItem`/`ToolMaterial` с теми же характеристиками; MedKit/bandage/painkiller — расходники с тем же эффектом и временем использования; фляга (empty/full) — обмен воды 1:1.
- Метательное: `wBomb`, `wDynamite`, `wGrenade`, `wGrenadeM67`, `wGrenadeM67Gold`, `wDynamiteBundle`, `wM32`, `wM32Bullet`, `itemRifle` — заряд/бросок на `use`/`releaseUsing`.
- Все 38 item-моделей `item/generated` со ссылкой на реально существующий путь текстуры.

## Этап 5. Сущности

- `EntityBomb`, `EntityDynamite`, `EntityGrenade`, `weapon/EntityBullet`: `DeferredRegister<EntityType<?>>` + `EntityType.Builder`, вместо `dataWatcher` — `SynchedEntityData`/`defineSynchedData`, те же формулы движения и взрывов (радиус, урон, огонь) из старого кода.
- Рендереры: `weapon/RenderBullet` → `EntityRenderer` через `EntityRenderersEvent.RegisterRenderers`, регистрация только на клиенте.

## Этап 6. Рецепты (90)

- Все 90 `GameRegistry.addRecipe` перенести в датапак-JSON через `RecipeProvider` (datagen в `src/main/generated`). Формат 1.21.1: `result {id, count}`.
- Ингредиенты, заданные через метаданные 1.7.10, разложить на отдельные предметы 1.21.1 (dye с damage 0/1/2/3/4/5/6/15 → `minecraft:ink_sac`/`red_dye`/`green_dye`/`brown_dye`/`blue_dye`/`purple_dye`/`cyan_dye`/`bone_meal` и т.д.). Каждое сопоставление проверять по коду.
- Ни один рецепт нельзя потерять или «починить»: если рецепт в 1.21.1 физически невозможен, записать его в отчёт с причиной.

## Этап 7. Ассеты

- Переименовать все 103 текстуры в нижний регистр, папки `items/` → `item/`, `blocks/` → `block/`.
- 55 blockstates + block models, 38 item models, лого и иконка вкладки из `warstuff.png`.

## Этап 8. Локализация

- Создать `assets/warstuff/lang/en_us.json` из `LanguageRegistry.addName(...)` в коде 1.7.10: все 93 названия и заголовок вкладки (`itemGroup.wTab` = "WarStuff") переносятся как есть, ничего не придумывается. Скрипт: `.legacy/tools/extract_lang.py`, на выходе 93 записи без пропусков.
- Ключи переводятся в современный вид (`item.warstuff.<id>` / `block.warstuff.<id>`), тексты не меняются.

## Этап 9. Верификация (без неё результат не готов)

- `./gradlew build` без ошибок и без missing texture/model в логе.
- `./gradlew runData` отрабатывает, сгенерированные рецепты и модели закоммичены.
- `./gradlew runServer`: сервер стартует без exception и без "Failed to load"/"Missing" в `latest.log`.
- Смоук-тест командами: `/give` по каждому из 93 id, `/setblock` по каждому блоку, установка палатки и бункера, подрыв гранаты и бомбы, выстрел из винтовки/M32, надевание брони, загрузка 90 рецептов.
- `./gradlew runClient`: клиент доходит до главного меню, в логе нет missing texture/model; визуальную проверку делает пользователь, поэтому приложить путь к логу и список того, что он должен увидеть.
- Автоматическая сверка 1:1: скрипт сравнивает список id из 1.7.10 jar с зарегистрированными в 1.21.1 и требует точного совпадения 55 блоков и 93 предметов (38 + 55 block item), а также проверяет поведение: палатка 102 камуфляжных клетки, большая палатка 294, бункер 211 (в исходнике 319 записей, 6 клеток перезаписываются внутри структуры), светильник, аптечка, фляга, M32, шлем, взрывы гранаты и пули.

## Критерии готовности

- `warstuff-2.0.0.jar` в `build/libs`, внутри `neoforge.mods.toml` с корректными метаданными, лого, описание, авторство bbProgrammer и estplayer, version 2.0.0.
- 55 блоков и 38 предметов зарегистрированы с ожидаемыми id, 90 рецептов на месте, все текстуры и модели подключены.
- Сервер и клиент запускаются без ошибок, смоук-тест пройден.
- `README.md`: как собрать, как запустить, откуда взялся код (декомпиляция собственного jar), что изменилось.
- Финальный отчёт: таблица 1.7.10 → 1.21.1 по каждому классу/предмету, список неизбежных расхождений, список добавленных lang-имён, что осталось непроверенным и почему.

## Ограничения

- Строго 1:1: не добавлять контент, не удалять контент, не менять баланс, урон, прочность, радиусы взрывов, рецепты, время горения. Любое отступление — только если без него код не компилируется или механика невозможна в 1.21.1, и тогда оно попадает в отчёт с обоснованием.
- `.legacy/` (эталон jar, декомпилированный код, маппинги, тулзы) не коммитить, в git только результат.
- Никуда не публиковать: ни CurseForge, ни Modrinth, ни GitHub. Коммиты локальные, push только после явного разрешения.
- Лицензию в `neoforge.mods.toml` поставить `All Rights Reserved` и вынести вопрос о выборе лицензии в отчёт — решает пользователь.
- Работать по todo-списку этапов, после каждого этапа короткий отчёт. При блокере (не ставится toolchain 21, не собирается Gradle, неясный маппинг) — останавливаться и сообщать конкретно, что нужно от пользователя, а не обходить молча.
