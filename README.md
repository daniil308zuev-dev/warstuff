# WarStuff 2.0.0 (Minecraft 1.21.1 / NeoForge)

Порт мода WarStuff 1.3 с Minecraft 1.7.10 Forge на Minecraft 1.21.1 + NeoForge.
Исходники 1.7.10 были утрачены: код восстановлен декомпиляцией оригинального `warstuff_mod_1.7.10.jar`
и перенесён 1:1.

Содержимое: палатки и бункеры, которые разворачиваются по клику, камуфляжные блоки и сети,
3 сета брони, ножи, аптечки, фляга, бомбы/динамит/гранаты, коктейль Молотова, дымовая граната,
углеволоконные блоки
16 цветов, баррикады и окна.

Недоделанный гарпунный M32 (ствол + патрон) из оригинала удалён как ненужный.

Новое в 2.1: **коктейль Молотова** - свой предмет, свой снаряд (разбивается о препятствие),
пятно огня, поджог и собственный эффект `warstuff:burning`.

Новое в 2.1: **дымовая граната** - не взрывается, а 12 секунд выпускает облако дыма:
своя частица `warstuff:smoke`, слепота и собственный эффект `warstuff:smoked` внутри радиуса 5.5,
своё шипение. Урона нет.

Локализация: `en_us.json` и `ru_ru.json` (103 ключа, полный русский перевод предметов,
блоков, эффектов и субтитров).

| Что | Сколько |
| --- | --- |
| Блоков | 55 |
| Предметов (включая 55 block item) | 93 |
| Рецептов | 92 |
| Текстур | 110 |

## Сборка

Нужен только JDK: остальное скачает Gradle.

```bash
./gradlew build          # jar в build/libs/warstuff-2.0.0.jar
./gradlew runClient      # клиент с модом
./gradlew runServer      # сервер (порт 25566, см. run/server.properties)
./gradlew runData        # перегенерация рецептов в src/main/generated
```

Gradle-демон запускается на JDK 17 (`org.gradle.java.home` в `gradle.properties`), потому что
Gradle 8.12 не работает на JDK 26. Компиляция и запуск игры идут на **JDK 21**, который
`foojay-resolver-convention` скачивает сам — системная установка Java 21 не нужна.

## Чистый NeoForge (проверка как у обычного игрока)

Кроме dev-прогонов есть два прогона без мода — наш jar в них подключается как обычная
установка, через папку `mods`:

```bash
./gradlew runClientClean     # клиент: run-clean/, чистый NeoForge + jar из run-clean/mods
./gradlew runServerClean     # сервер: run-clean-server/, порт 25567, полный аудит
```

Оба каталога в `.gitignore`. Чтобы проверить новой сборкой, положите
`build/libs/warstuff-2.0.0.jar` в `<каталог>/mods` и запустите прогон.

## Проверки

```bash
# реестр и рецепты в живом сервере: 55 блоков, 93 предмета, 92 рецепта
./gradlew runServer -PwarstuffAudit
python .legacy/tools/compare_registry.py run/audit.log

# ссылки моделей, текстур и полнота перевода (без запуска клиента)
python .legacy/tools/validate_assets.py
```

`-PwarstuffAudit` включает `warstuff.AuditHook`: он печатает все id мода, число рецептов и
останавливает сервер, поэтому проверка занимает секунды и не требует мира.

## Как восстановлен код

`.legacy/` — восстановленный эталон (в git не попадает):

```text
.legacy/
  warstuff_mod_1.7.10.jar   копия оригинала
  extracted/                распакованный jar: классы, текстуры, mcmod.info
  src/                      декомпиляция Vineflower, имена MCP 12 (func_*/field_*)
  resolved/                 тот же код с разрешёнными именами 1.7.10 — читать надо здесь
  mcp/                      fields.csv, methods.csv от mcp_stable-12-1.7.10
  registry.csv              93 регистрации: id, класс, аргументы, сеттеры, текстура
  recipes.csv               90 рецептов
  legacy_stacks.csv         стеки, завязанные на damage (красители)
  structures.csv            расшифровка таблиц палаток и бункеров
  tools/                    скрипты генерации и проверки
```

Все данные для порта извлечены скриптами из этого эталона, а не переписаны руками:

| Скрипт | Что даёт |
| --- | --- |
| `resolve_and_inventory.py` | `resolved/`, `registry.csv`, `recipes.csv`, `legacy_stacks.csv` |
| `extract_structures.py` | `WStructures.java` — 939 блоков палаток и бункеров |
| `extract_assets.py` | 103 текстуры, 55 blockstates, 148 моделей |
| `extract_lang.py` | `en_us.json` из `LanguageRegistry.addName` — 93 названия |
| `extract_recipes.py` | `WRecipeProvider.java` — 90 рецептов для датагена |
| `compare_registry.py` | сверка реестра с 1.7.10 |
| `validate_assets.py` | проверка моделей, текстур и перевода |

## Отличия от 1.7.10

Полный список — в [REPORT.md](REPORT.md). Кратко: текстуры и id переведены в нижний регистр
(требование 1.21.1), три одинаковых материала брони стали тремя с одинаковыми цифрами,
рецепты переехали в датапак, механика, урон, прочность и радиусы взрывов сохранены.

## Лицензия

All Rights Reserved (как указано в `neoforge.mods.toml`). Авторы оригинала: bbProgrammer, estplayer.
