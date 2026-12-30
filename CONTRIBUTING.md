# Contributing to WarStuff

[По-русски](#ru) · [Roadmap (RU)](ROADMAP.md) · [3.8.1 release notes](docs/3.8.1.md#english)

WarStuff targets Minecraft Java 1.21.1 and NeoForge 21.1.268. Use JDK 21.
Start a topic branch from the latest `master`. The next milestone is the
[first abandoned truck and its buried cache](ROADMAP.md#prototype).

Collaborators can push a topic branch to this repository. If you work from a
fork, branch from the project's latest `master` and push to your fork instead.
Open a pull request against `daniil308zuev-dev/warstuff:master`. Include what
changed and how you tested it. The repository owner reviews and merges changes.

<a id="ru"></a>

## Как начать

Основная ветка проекта называется `master`. Для совместной работы примите
[приглашение GitHub](https://github.com/daniil308zuev-dev/warstuff/invitations)
под тем аккаунтом, которому оно адресовано. Для работы через форк приглашение не требуется.

Если локальной копии ещё нет, выполните в терминале

```sh
git clone https://github.com/daniil308zuev-dev/warstuff.git
cd warstuff
```

В каталоге проекта проверьте состояние файлов. Если есть несохранённые в Git
правки, сначала сохраните их в своей ветке. Для новой задачи создайте ветку
от актуального состояния на GitHub. Например, для [первого прототипа 3.9.0](ROADMAP.md#prototype)

```sh
git status
git fetch origin
git switch -c feat/convoy-truck origin/master
```

## Проверки и отправка

Для сборки нужен JDK 21. Для тестов нужен Python 3 и доступные из терминала
`java` и `javac`. Команды для PowerShell из корня проекта

```powershell
.\gradlew.bat build
python -m unittest discover -s tools -p "test_*.py"
```

В Linux и macOS используйте `./gradlew build` и `python3`. Игровой клиент
запускается задачей `runClient`. Для изменений генерации пригодятся
[маршруты проверки](docs/3.8.1.md) и [правила размещения](docs/worldgen/spacing.md).

Добавьте в коммит файлы своей задачи и проверьте их через `git diff --cached`.
После коммита выполните `git push -u origin HEAD` из своей ветки.
Откройте [сравнение веток](https://github.com/daniil308zuev-dev/warstuff/compare),
выберите базовую ветку `master` и свою ветку с изменениями. Нажмите **Create pull request**.

Опишите, что изменилось и как это проверить. Для генерации укажите сид,
координаты и порядок загрузки чанков. Для визуальных правок приложите
игровые кадры. Владелец проекта проверяет и объединяет изменения.
