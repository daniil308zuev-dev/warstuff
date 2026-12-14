# Отчёт о порте WarStuff 1.3 (1.7.10) → 2.0.0 (1.21.1 / NeoForge)

## Как восстановлен исходный код

`warstuff_mod_1.7.10.jar` содержал деобфусцированные по MCP 12 классы, поэтому порт опирается не на
догадки, а на восстановленный код:

1. распаковка jar → `.legacy/extracted`;
2. декомпиляция Vineflower 1.10.1 → `.legacy/src` (29 классов, ни одного сбоя);
3. разрешение srg-имён по официальным `mcp_stable-12-1.7.10` → `.legacy/resolved`
   (107 имён, 0 несопоставленных);
4. извлечение инвентаря скриптами: 93 регистрации, 90 рецептов, 18 стеков с damage,
   939 блоков структур, 103 текстуры, 94 строки локализации.

Повторить: см. `.legacy/README.md` и `.legacy/tools/*.py`.

## Соответствие классов

| 1.7.10 | 1.21.1 | Комментарий |
| --- | --- | --- |
| `warstuff.java` | `WarStuff` + `registry/WBlocks`, `WItems`, `WMaterials`, `WEntities`, `WCreativeTab` | регистрация разнесена по реестрам |
| `wBlock` | `Block` + `BlockBehaviour.Properties` | класс не нужен, свойства задаются в `WBlocks` |
| `wTransparent` | `Block` + `.noOcclusion()` | `isOpaqueCube=false` → `noOcclusion` |
| `wSidedBlock` | `Block` + модель `cube_bottom_top` | три иконки → три текстуры в модели |
| `wLightBlock` | `block/wLightBlock` | переключение On/Off с флагом `UPDATE_NONE`, как в оригинале |
| `wSmallTent` | `block/wSmallTent` + `WStructures.SMALL_TENT_PARTS` | 143 блока, 102 из них камуфляж |
| `wBigTent` | `block/wBigTent` + `WStructures.BIG_TENT_PARTS` | 477 блоков |
| `wBunker` | `block/wBunker` + `WStructures.BUNKER_PARTS` | 319 блоков |
| `wItem` | `Item` | класс не нужен |
| `wFood` | `Item` + `FoodProperties` | питание 8, модификатор насыщения 0.6, стак 8 |
| `wMedKit` | `item/wMedKit` | лечение и регенерация `20 × heal` тиков |
| `wWaterCanteen` | `item/wWaterCanteen` | 32 тика питья, снятие эффектов, обмен на пустую |
| `wKnife` | `SwordItem` + `WMaterials.KnifeTier` | прочность 512/1024/2048, урон 7/8/9 |
| `wBomb`, `wDynamite`, `wGrenade` | `item/wThrowable` + `entity/EntityBomb`, `EntityDynamite`, `EntityGrenade` | три одинаковых класса → один параметризованный |
| `EntityBomb`, `EntityDynamite`, `EntityGrenade` | `entity/wFuseProjectile` + три подкласса | гравитация 0.04, трение 0.98, отскок 0.7/-0.5, фитиль 50 |
| `WfArmor`, `WdArmor`, `WsArmor` | `ArmorItem` + `WMaterials.FOREST/DESERT/SNOW_ARMOR` | три материала с одинаковыми цифрами, разные слои текстуры |
| `wTab` | `registry/WCreativeTab` | иконка `wfbody`, 93 предмета в порядке оригинала |
| `weapon/EntityBullet` | `weapon/EntityBullet` | взрыв 2.0 при попадании |
| `weapon/RenderBullet` | `weapon/RenderBullet` | пустой рендерер, пуля невидима |
| `weapon/itemRifle` | `weapon/itemRifle` | тратит патрон, звук `entity.arrow.shoot`, скорость 1.5 |
| `wRecipes` | `data/WRecipeProvider` (датаген) | 90 рецептов в `src/main/generated` |
| `ClientProxy`, `CommonProxy` | `ClientSetup` | регистрация рендерера только на клиенте |
| `mcmod.info` | `META-INF/neoforge.mods.toml` | modid `warstuff`, версия 2.0.0, авторы сохранены |

## Неизбежные расхождения (полный список)

1. **Регистрационные имена и текстуры в нижнем регистре.** `ResourceLocation` в 1.21.1 запрещает
   заглавные: `WfHelmet` → `warstuff:wfhelmet`, `WfHelmet.png` → `wfhelmet.png`. Коллизий после
   приведения нет (проверено). Локализация — 1:1 из `LanguageRegistry.addName`.
2. **Три материала брони вместо одного.** В 1.7.10 все сеты делили `addArmorMaterial("WsArmor", 10, {2,4,3,2}, 15)`,
   а текстуру выбирал класс предмета. В 1.21.1 текстура живёт в `ArmorMaterial.Layer`, поэтому
   материалов три; защита (2/4/3/2), прочность (×10) и зачаровываемость (15) идентичны.
3. **Урон метательного больше не статический.** В 1.7.10 `public static float damage` был общим для
   всех бомб и гранат сразу; здесь урон хранится в сущности (иначе броски перетирали бы друг друга).
4. **Скорость атаки ножей.** В 1.7.10 задержки удара не было, поэтому модификатор скорости атаки
   нулевой (4 удара/сек), а не ванильный −2.4. Урон совпадает: 7/8/9.
5. **Регистрация сущностей.** 1.7.10 регистрировал только пулю (`registerModEntity(EntityBullet, ...)`),
   бомба/динамит/граната жили без регистрации. В 1.21.1 без `EntityType` сущность не создать,
   поэтому зарегистрированы все четыре; параметры пули взяты из оригинала (120 / 3).
6. **Craft remainder фляги не задан.** Оригинал вызывал `setContainerItem(wWaterCanteenEmpty)` до
   создания этого поля, то есть передавал `null` — поведение сохранено как было.
7. **Рецепты — датапак.** 90 рецептов генерируются в `src/main/generated/data/warstuff/recipe`.
   Категория книги рецептов подобрана (COMBAT/TOOLS/FOOD/BUILDING_BLOCKS/MISC): в 1.7.10 её не было.
8. **Звук выстрела.** `random.bow` переименован в 1.9+ → `minecraft:entity.arrow.shoot`.
   Громкость 0.5 и формула высоты сохранены.
9. **Ориентация декора внутри структур.** В 1.7.10 сундук, печь, лестница, люк и факел получали
   metadata 2; в 1.21.1 состояние — отдельные свойства. Принято: `facing=north` для сундука, печи,
   лестницы и светильника-тыквы, `facing=west` для настенного факела и люка (1.7.10: 2 = запад).
   Это единственная косметическая неточность, геометрия структур не затронута.
10. **Классы-пустышки не воспроизводились.** `wBlock`, `wItem`, `wFood`, `wKnife`, `wTransparent`,
    `WfArmor`/`WdArmor`/`WsArmor` существовали только как обёртки над свойствами — их работу
    делают `BlockBehaviour.Properties`, `FoodProperties`, `Tier` и `ArmorMaterial`. Поведение то же.

## Что проверено

| Проверка | Как | Результат |
| --- | --- | --- |
| Сборка | `./gradlew build` | `build/libs/warstuff-2.0.0.jar` |
| Реестр блоков | `runServer -PwarstuffAudit` + `compare_registry.py` | 55 из 55 |
| Реестр предметов | то же | 93 из 93 (38 + 55 block item) |
| Рецепты | то же (число рецептов мода в `RecipeManager`) | 90 из 90, всего загружено 1380 |
| Разворачивание палатки | клик по блоку в живом сервере | 102 камуфляжных блока — как в 1.7.10 |
| Переключение светильника | клик по блоку | `wcarbonlighton` → `wcarbonlightoff` |
| Взрыв гранаты | спавн сущности, 80 тиков сервера | сущность исчезла, в каменной площадке воронка |
| Ассеты | `validate_assets.py` | 55 blockstates, 55 моделей блоков, 93 item-модели, все ссылки и 94 строки перевода разрешаются |

## Что осталось за пользователем

- Визуальная проверка в клиенте (`./gradlew runClient`): логика, реестры и ссылки на модели/текстуры
  проверены автоматически, но «как это выглядит» глазами — только вручную.
- Выбор лицензии: сейчас в `neoforge.mods.toml` стоит `All Rights Reserved`.
- Публикация на CurseForge/Modrinth: не выполнялась и требует отдельного решения.
