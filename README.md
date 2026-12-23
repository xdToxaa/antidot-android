# Antidot

100% офлайн Android-аналог **One Sec** для осознанных пауз перед открытием отвлекающих приложений — без разрешения `INTERNET`, без рекламы, трекеров и аккаунтов.

- **Стек:** `Kotlin · Jetpack Compose (Material 3) · SQLite (WAL) · AccessibilityService`
- **Package ID:** `app.antidot` (`minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`, версия `1.0.1`)
- **Дизайн:** Industrial OLED Monochrome (`#000000` / `#111111` / `#F5F5F5` / `#E5382B`, шрифты `Onest` + `Martian Mono`)
- **Сторонние зависимости:** отсутствуют (только стандартные AndroidX / Jetpack Compose библиотеки)

## Скачать v1.0.1

**[Скачать `Antidot-v1.0.1.apk` (1,47 МБ)](https://github.com/xdToxaa/antidot-android/releases/download/v1.0.1/Antidot-v1.0.1.apk)** · [Страница релиза v1.0.1](https://github.com/xdToxaa/antidot-android/releases/tag/v1.0.1)

- **SHA-256:** `27ffa25b356a6bbe2bd7580d6ec7c619ca71965833503b1a68f1c3ba84c2c015`

## Скриншоты

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-home.png" width="200" alt="Главный экран" /><br /><sub>Главный экран</sub></td>
    <td align="center"><img src="docs/screenshots/02-breathing.png" width="200" alt="Дыхательная шторка" /><br /><sub>Дыхательная шторка</sub></td>
    <td align="center"><img src="docs/screenshots/03-choice.png" width="200" alt="Осознанный выбор" /><br /><sub>Осознанный выбор</sub></td>
    <td align="center"><img src="docs/screenshots/04-analytics.png" width="200" alt="Локальная аналитика" /><br /><sub>Локальная аналитика</sub></td>
  </tr>
</table>

## Основные возможности

- **Перехват запуска выбранных приложений:** `AccessibilityService` отслеживает смену окон, фильтрует системные слои (`TYPE_APPLICATION` vs `TYPE_SYSTEM`) и защищён от ложных срабатываний на скриншоты, шторку уведомлений, клавиатуры и шеринг.
- **Анти-цикл кулдаун (`CooldownManager`):** повторное срабатывание происходит только после реального выхода из приложения (`>= 400 мс`) или истечения заданного лимита времени.
- **Настраиваемый стоп-кран (`5 / 10 / 15 с`):** плавная дыхательная шторка (вдох / выдох с мягким виброоткликом) без кнопки пропуска.
- **Экран осознанного выбора:** счётчик попыток за последние 24 часа, вопросы под естественный ответ **«Нет, закрыть»**, а при нажатии «Всё равно открыть» — выбор лимита сессии (`5 мин` / `15 мин` / `Без лимита`) с автоматическим прерыванием по таймеру.
- **Локальная статистика и аналитика:** карточка `СЕГОДНЯ` на главном экране и отдельный экран аналитики поверх SQLite (`pause_attempts.db`) — 7-дневная динамика, `%` удержаний, оценка сэкономленного времени (`~10 мин` за отказ), стрик дней подряд, 24-часовая гистограмма пиков автопилота, топ-5 приложений и кнопка отправки анонимной текстовой сводки (без названий приложений).

## Приватность

Все настройки, список выбранных приложений и история попыток хранятся **только локально на устройстве** (`SharedPreferences` + SQLite `pause_attempts.db`). В `AndroidManifest.xml` отсутствует разрешение `INTERNET` — приложение физически не может передавать данные в сеть, не читает пароли и переписки.

## Структура проекта

```text
app/src/main/java/com/example/pauseapp/
├── MainActivity.kt
├── data/          # SettingsStore, AttemptStore (SQLite), InstalledAppsLoader, AnalyticsModels, AnalyticsCalculator
├── permissions/   # PermissionUtils (проверка и переход в системные настройки)
├── service/       # AppInterceptService, CooldownManager
└── ui/            # MainScreen, TodayStatsCard, PermissionsSection, InterventionActivity, BreathingCurtain, AnalyticsScreen, Prompts, theme/

app/src/test/java/com/example/pauseapp/
├── data/AnalyticsMetricsTest.kt
└── service/CooldownManagerTest.kt
```

## Сборка и тесты

Проект можно открыть и запустить напрямую в **Android Studio** либо через Gradle Wrapper:

```powershell
# Юнит-тесты и debug-сборка
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Для подписанной релизной сборки (R8 оптимизация включена, итоговый APK ~1,5 МБ):
1. Скопируйте `keystore.properties.example` в `keystore.properties`.
2. Укажите путь и пароли к вашему `.jks`-ключу (`keystore.properties` и `*.jks` исключены в `.gitignore`).
3. Запустите:

```powershell
.\gradlew.bat :app:assembleRelease
```

Готовый файл появится в `app/build/outputs/apk/release/app-release.apk`.

## Установка на Android 13+

После установки APK включите два системных разрешения (приложение само откроет нужные разделы):
1. **Поверх других окон** (`SYSTEM_ALERT_WINDOW`).
2. **Спецвозможности → Antidot** (`AccessibilityService`).

> **Restricted settings (Android 13+):** если тумблер в «Спецвозможностях» серый, откройте **О приложении Antidot** (прямо из подсказки внутри приложения) → меню `⋮` (или пролистайте вниз) → **«Разрешить ограниченные настройки»**, подтвердите и вернитесь включить сервис.
>
> **Оптимизация батареи:** на прошивках MIUI / HyperOS / One UI / ColorOS рекомендуется выставить для Antidot режим **«Без ограничений»**, чтобы система не выгружала `AccessibilityService` из памяти.

## План на v1.1

- Компактный индикатор стрика на главном экране.
- Пользовательские вопросы-триггеры и гибкое расписание.
