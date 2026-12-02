# Как встроить AdLog, когда будет можно трогать app/src

Этот модуль нарочно **не подключён** к корневому `settings.gradle` и
**не указан** в `app/build.gradle`, чтобы параллельная работа над UI
(иконки, сад, каталог) и сборка APK не ломались.

Сборку APK и правку `app/src` этим комплектом делать не нужно.
Патч `0001-adlog-hooks.patch` **не применяйте автоматически**: сверяйте
контекст, строки могли уехать.

## 1. Подключить Java-модуль

В корневом `settings.gradle`:

```
include ':adlog'
```

В `app/build.gradle` в `dependencies`:

```
implementation project(':adlog')
```

Модуль — Java 11 + `org.json`. Android-классы лежат в
`adlog/src/android/java/` и в автономный `java`-плагин не входят.
Их нужно:

- либо скопировать в `app/src/main/java/ru/evgeniy/multiki/adlog/`,
- либо добавить в `app` отдельный `sourceSets.main.java.srcDirs`.

Проверка модуля без APK:

```
/workspace/kids_cartoons/gradlew -p /workspace/kids_cartoons/adlog test
```

## 2. Хуки

См. патч. Кратко:

1. В iframe embed: `&getPlayOptions=advert` (официальный параметр;
   в этом исследовании не прогонялся живым WebView).
2. `AdLogController.onPlayerEvent(type, data)` из `handleEvent` /
   `JsBridge` — для `adRequest`, `adStart`, `adEnd`, `adError`,
   `adSkippableStateChange`, `rollState`, `noad`, `playOptionsLoaded`.
3. `setShow(...)` в `loadCurrent` (шоу, серия, rutube id, возраст).
4. Ряд в `ParentHubActivity` (кабинет уже за ParentGate) +
   `FileProvider` путь `adlog/exports/`.
5. Не менять политику оверлеев и флаг `advertising`: журнал только пишет.

## 3. Чего не делать

- Не проксировать и не скачивать HLS.
- Не вызывать Impression / Tracking / ClickTracking / MediaFile / VPAID.
- Не скрывать и не модифицировать рекламу.
- Не отправлять журнал в ФАС, на Госуслуги и на почту автоматически.
- Не перехватывать `shouldInterceptRequest` ради тела VAST.

## 4. Поведение после встройки

Пока ребёнок смотрит серию, события плеера пишутся в
`filesDir/adlog/impressions.jsonl`, VAST (если `axurl` уже с
подставленными макросами и политика разрешает GET описания) —
в `filesDir/adlog/vast/`. Родитель в кабинете собирает ZIP/JSON/CSV
и черновик `.md`/`.docx` и сам выбирает, куда сохранить share-листом.
