# PulseTV — Ultra-Fast Twitch Client for Android TV

Лёгкий, максимально быстродейственный клиент Twitch для Android TV (API 26+) в стиле **Apple TV+ / Netflix**. Без чата, клипов, историй и лишнего шума — только вход в аккаунт, лента каналов и мгновенное аппаратное воспроизведение.

## Ключевые особенности

- **Максимальная лёгкость и скорость**:
  - Нет Hilt/Dagger, Room, Retrofit или тяжёлых WebView — ручной DI (`AppContainer`), прямой `OkHttp` (HTTP/2 pool) + `kotlinx.serialization` (без reflection).
  - Coil 3 с общим HTTP-пулом и точными размерами превью (`480x270` для карточек, `1280x720` для hero-экрана).
  - Видеоплеер на **Media3 ExoPlayer (HLS)** с **`SurfaceView`** (аппаратный оверлей без лишнего копирования GPU) и тюнингом буфера для быстрого старта и **Low Latency**.
  - R8 full-mode + resource shrinking в релизной сборке.
- **Визуальный стиль Apple TV+ / Netflix**:
  - Глубокая OLED-тёмная палитра (`#07080C`), плавающая верхняя капсула навигации, полноширинный Hero-превью с плавным кроссфейдом, пружинная анимация фокуса на RenderThread (`graphicsLayer`).
- **Разделы**:
  - **Главная** — Единая лента как в веб-сайдбаре Twitch: Hero-витрина, «В эфире · Отслеживаемые», «Часто смотрите и рекомендации» (локальная история просмотров + живые рекомендации по играм ваших стримеров) и оффлайн-каналы.
  - **Обзор** — Популярные категории (3:4 постеры) + фильтр топ-трансляций.
  - **Поиск** — Быстрый поиск каналов с приоритетом live-трансляций.
  - **Плеер** — Скрываемый минималистичный HUD, выбор качества прямо из HLS-дорожек (Twitch Persisted GQL + Usher v2), синхронизация с Live Edge и **быстрое переключение каналов** по кнопке «Вниз» на пульте.
- **Официальная авторизация Twitch Device Code**:
  - QR-код на экране (1 клик на телефоне) + код для `twitch.tv/activate`, автоматическое обновление токенов (`refresh_token`).
- **Обновления «по воздуху» (OTA через GitHub Releases)**:
  - Приложение само проверяет `https://api.github.com/repos/<GITHUB_REPO>/releases/latest`, скачивает свежий APK с прогресс-баром и запускает системный установщик Android TV без Google Play.

## Быстрый старт

### 1. Получите бесплатный Twitch Client ID (1 минута)
1. Откройте [dev.twitch.tv/console/apps](https://dev.twitch.tv/console/apps) и войдите в свой аккаунт Twitch.
2. Нажмите **Register Your Application**:
   - **Name**: `PulseTV` (или любое)
   - **OAuth Redirect URLs**: `http://localhost`
   - **Category**: `Application Integration`
   - **Client Type**: **Public** (важно для Device Code Flow — client secret не нужен)
3. Скопируйте полученный **Client ID**.

### 2. Настройте `local.properties`
Скопируйте `local.properties.example` в `local.properties` (или отредактируйте существующий) и укажите ваш `TWITCH_CLIENT_ID` (и опционально `GITHUB_REPO` для обновлений по воздуху):

```properties
sdk.dir=C\:\\Users\\<USER>\\AppData\\Local\\Android\\Sdk
TWITCH_CLIENT_ID=ваш_twitch_client_id
GITHUB_REPO=ваш_ник/PulseTV
```

> **Как выпускать OTA-обновления через GitHub:**
> Создайте публичный репозиторий на GitHub, укажите `GITHUB_REPO=owner/repo` в `local.properties`, поднимите `versionCode` / `versionName` в `app/build.gradle.kts`, соберите `.\gradlew.bat assembleRelease` на этой же машине (чтобы подпись APK совпадала!) и прикрепите `.apk` к новому Release с тегом `v1.2.0`. Приставка сама увидит обновление и предложит скачать его в 1 клик.

### 3. Сборка и установка на Android TV

```powershell
# Юнит-тесты и Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug

# Оптимизированный Release APK (R8 + сжатие ресурсов)
.\gradlew.bat assembleRelease

# Установка на приставку по ADB
adb connect <IP_ПРИСТАВКИ>:5555
adb install -r app\build\outputs\apk\release\app-release.apk
```

## Управление с пульта в плеере

| Кнопка пульта | Действие |
|---|---|
| `OK` / `Вверх` / `Влево` / `Вправо` | Показать панель управления |
| `Вниз` | Быстрое переключение между вашими Live-каналами |
| `Play/Pause` | Пауза / Возобновить |
| `Назад` | Закрыть подменю → Скрыть HUD → Вернуться к ленте |

## Архитектура

```
app/src/main/java/com/pulsetv/twitch/
├── di/              # AppContainer (нулевой оверхед на старте)
├── domain/model/    # @Immutable модели и форматтеры
├── data/
│   ├── auth/        # DataStore AuthStore + Twitch OAuth Device Code
│   ├── api/         # Twitch Helix API (OkHttp + kotlinx.serialization)
│   ├── stream/      # Twitch GQL PlaybackAccessToken + Usher HLS resolver
│   └── repository/  # Кэш аватаров, авто-refresh токена с Mutex
└── ui/
    ├── theme/       # Obsidian + Electric Violet + Apple TV Live Crimson
    ├── components/  # TopNavBar, HeroShowcase, StreamCard, CategoryCard, QrCodeView
    ├── auth/        # Device Code + QR экран входа
    ├── home/        # Отслеживаемые (Hero + Live + Offline)
    ├── browse/      # Обзор категорий и топ стримов
    ├── search/      # Быстрый поиск каналов
    ├── settings/    # Профиль, качество по умолчанию, Low Latency
    └── player/      # Media3 ExoPlayer (SurfaceView) + HUD + Quick Switcher
```
