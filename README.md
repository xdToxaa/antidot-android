<div align="center">
  <img src="docs/icon.svg" width="76" height="76" alt="Antidot" />
  <h1>Antidot</h1>
  <p>Бесплатное офлайн-приложение для Android, которое добавляет короткую осознанную паузу перед открытием <b>только тех</b> приложений, которые вы сами выберете в списке — мессенджеров, соцсетей, видео, браузера или игр.</p>
  <p>
    <a href="https://github.com/xdToxaa/antidot-android/releases/tag/v1.1.0"><img src="https://img.shields.io/badge/Release-v1.1.0-111111?style=flat-square" alt="Release v1.1.0" /></a>
    <a href="https://github.com/xdToxaa/antidot-android/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/xdToxaa/antidot-android/ci.yml?branch=main&style=flat-square&label=CI" alt="CI" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-111111?style=flat-square" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/INTERNET-none-E5382B?style=flat-square" alt="No INTERNET permission" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-111111?style=flat-square" alt="License MIT" /></a>
  </p>
</div>

Без подписки, аккаунтов, рекламы и доступа в интернет. Весит 1,5 МБ, весь код открыт под лицензией [MIT](LICENSE).

## Скачать v1.1.0

**[Скачать `Antidot-v1.1.0.apk` (1,50 МБ)](https://github.com/xdToxaa/antidot-android/releases/download/v1.1.0/Antidot-v1.1.0.apk)** · [Страница релиза v1.1.0](https://github.com/xdToxaa/antidot-android/releases/tag/v1.1.0)

- **SHA-256:** `0b91b03028b66c12d7d2c6417a24e27c15001bf415ec2657b0562f601528809b`

## Почему это безопасно и зачем нужны разрешения

Android показывает предупреждение при включении «Спецвозможностей» — это нормально, и этому нельзя верить на слово. Проверьте сами по коду:

- **Нет доступа в интернет:** в [AndroidManifest.xml](app/src/main/AndroidManifest.xml) отсутствует разрешение `INTERNET`. Приложение физически не может ничего отправить с телефона.
- **Не читает переписки и пароли:** в [accessibility_service_config.xml](app/src/main/res/xml/accessibility_service_config.xml) и [AppInterceptService.kt](app/src/main/java/app/antidot/service/AppInterceptService.kt) отслеживается только смена активного окна (`typeWindowStateChanged`) и сравнивается имя пакета.
- **Без сторонних SDK:** в [app/build.gradle.kts](app/build.gradle.kts) только стандартные библиотеки AndroidX / Jetpack Compose — никаких трекеров, аналитики и рекламных модулей.
- **Всё хранится локально:** настройки и статистика лежат только в памяти устройства (`SharedPreferences` + SQLite).

## Скриншоты

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-home.png" width="200" alt="Главный экран" /><br /><sub>Главный экран</sub></td>
    <td align="center"><img src="docs/screenshots/02-breathing.png" width="200" alt="Дыхательная шторка" /><br /><sub>Дыхательная шторка</sub></td>
    <td align="center"><img src="docs/screenshots/03-choice.png" width="200" alt="Осознанный выбор" /><br /><sub>Осознанный выбор</sub></td>
    <td align="center"><img src="docs/screenshots/04-analytics.png" width="200" alt="Локальная аналитика" /><br /><sub>Локальная аналитика</sub></td>
  </tr>
</table>

## Как это работает

- **Любые приложения на выбор:** отметьте Telegram, YouTube, Instagram, TikTok, браузер, маркетплейс или игры — Antidot сработает только на них.
- **Адаптивный стоп-кран:** базовая пауза `5 / 10 / 15 с` сама усиливается на `+5 с` каждые 2 захода за сутки (до `60 с`) и на `+10 с` в ваши пиковые часы автопилота (отключается в настройках).
- **Осознанное открытие:** чтобы зайти в приложение, нужно удержать кнопку `3 с` и выбрать лимит сессии (`5 / 10 / 20 мин`). По истечении времени экран паузы вернётся.
- **Ночной замок:** в выбранные часы (по умолчанию `23:00–08:00`, выключен по умолчанию) защищённые приложения закрываются сразу, без кнопки «Открыть». Отключить замок или снять защиту с приложения в 1 тап нельзя — нужно удержание `3–5 с`.
- **Серия и локальная аналитика:** огонёк стрика в шапке, статистика за 7 дней, пиковые часы автопилота и кнопка отправки **анонимной текстовой сводки** без названий приложений.

## Установка (в т.ч. Android 13+)

После установки APK включите два системных разрешения (кнопки внутри приложения откроют нужные экраны):
1. **Поверх других окон** — нужно, чтобы показать экран паузы.
2. **Спецвозможности → Antidot** — нужно, чтобы заметить запуск выбранного приложения.

> **Если тумблер в «Спецвозможностях» серый (Android 13+):** нажмите в подсказке приложения **«О приложении»** → меню `⋮` (или пролистайте вниз) → **«Разрешить ограниченные настройки»**, подтвердите и вернитесь включить сервис.
>
> **Если сервис сам отключается:** на MIUI / HyperOS / One UI / ColorOS откройте настройки батареи для Antidot и выберите **«Без ограничений»**.

## Обратная связь

Нашли баг, ложное срабатывание или есть идея? Создайте обращение в [GitHub Issues](https://github.com/xdToxaa/antidot-android/issues) — приложите модель телефона, версию Android и прошивку (MIUI / HyperOS / One UI и т.п.).

## Для разработчиков

- **Стек:** Kotlin, Jetpack Compose (Material 3), SQLite (WAL), `AccessibilityService`, R8 (`minSdk 26`, `targetSdk 37`, 0 сторонних SDK).
- **Слои (`app.antidot`):** `data/` (SQLite `AttemptStore`, `SettingsStore`, расчёт аналитики и пиковых часов), `service/` (`AppInterceptService`, `CooldownManager`), `ui/` (Compose-экраны, шторка, аналитика).

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

- [CHANGELOG.md](CHANGELOG.md) — история изменений
- [LICENSE](LICENSE) — MIT
