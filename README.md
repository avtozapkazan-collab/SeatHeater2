# SeatHeater • Changan UNI-S

Android-приложение для управления подогревом передних сидений Changan UNI-S через `android.car.Car` API с плавающей кнопкой поверх экрана и автозапуском по температуре на улице.

## Как собрать APK на GitHub (без Android Studio)

1. Загрузите все файлы из этого архива в корень нового репозитория на GitHub (включая скрытую папку `.github/workflows/build.yml`).
2. Откройте вкладку **Actions** в репозитории — сборка **Build SeatHeater APK** запустится автоматически при push в `main` или `master` (также можно запустить вручную кнопкой **Run workflow**).
3. После завершения сборки откройте последний запуск и скачайте архив **SeatHeater-APK** из раздела **Artifacts** — внутри будет готовый `app-debug.apk`.

## Что было исправлено перед публикацией

- Исправлен XML namespace `http://schemas.android.com/apk/res/android` в `AndroidManifest.xml`, layout и drawable-ресурсах.
- Добавлен `gradle.properties` со строкой `android.useAndroidX=true`.
- Добавлены `.gitignore`, `res/values/strings.xml` и безопасное освобождение ресурсов в `onDestroy()`.
