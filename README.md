# Antidot

100% офлайн Android-аналог **One Sec** для осознанных пауз перед открытием отвлекающих приложений — без разрешения `INTERNET`, без рекламы, трекеров и аккаунтов.

- **Стек:** `Kotlin · Jetpack Compose (Material 3) · SQLite (WAL) · AccessibilityService`
- **Package ID:** `app.antidot` (`minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`, версия `1.1.0`)
- **Дизайн:** Industrial OLED Monochrome (`#000000` / `#111111` / `#F5F5F5` / `#E5382B`, шрифты `Onest` + `Martian Mono`)
- **Сторонние зависимости:** отсутствуют (только стандартные AndroidX / Jetpack Compose библиотеки)

## Скачать v1.1.0

**[Скачать `Antidot-v1.1.0.apk` (1,50 МБ)](https://github.com/xdToxaa/antidot-android/releases/download/v1.1.0/Antidot-v1.1.0.apk)** · [Страница релиза v1.1.0](https://github.com/xdToxaa/antidot-android/releases/tag/v1.1.0)

- **SHA-256:** `0b91b03028b66c12d7d2c6417a24e27c15001bf415ec2657b0562f601528809b`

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
- **Адаптивный стоп-кран (включён по умолчанию):** базовая пауза `5 / 10 / 15 с`, нарастание `+5 с` каждые 2 захода за 24 ч (потолок `60 с`) и бонус `+10 с` в пиковые часы автопилота (`>= 60%` от макс. за 7 дней, до 6 слотов). Многоцикловая дыхательная шторка (~8–10 с на цикл) с мягким одиночным виброоткликом.
- **Экран осознанного выбора:** счётчик попыток за 24 часа, вопросы под естественный ответ **«Нет, закрыть»**, **удержание `3 с`** для открытия и выбор лимита сессии (`5 / 10 / 20 мин`) с автоматическим прерыванием и обрезкой по началу Ночного замка.
- **Ночной замок и защита от обхода:** настраиваемые границы `С / ДО` (по умолчанию `23:00–08:00`, выключен по умолчанию) с мгновенной жёсткой блокировкой без кнопки «Открыть». В настройках — защита удержанием от импульсивного отключения (`3 с` для снятия защиты с приложения, `5 с` для отключения или изменения активного Ночного замка).
- **Индикатор стрика и локальная аналитика:** пилюля с огоньком в шапке (окно статуса серии по тапу), карточка `СЕГОДНЯ` и экран аналитики поверх SQLite (`pause_attempts.db`) — 7-дневная динамика, `%` удержаний, оценка сэкономленного времени (`~10 мин` за отказ), 24-часовая гистограмма, топ-5 приложений и расширенная анонимная текстовая сводка (дни недели, время суток, пиковые часы, концентрация топ-3 без названий приложений).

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
├── data/PauseDurationTest.kt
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

## План на v1.2

- Проверка оптимизации батареи в онбординге (MIUI / HyperOS / One UI / ColorOS).
- Синхронизация таймера сессии после сна экрана (`ACTION_USER_PRESENT`).
- Quick Settings Tile (плитка статуса в шторке Android).
- Фильтр периода в аналитике (`7Д / 30Д / ВСЁ`).
