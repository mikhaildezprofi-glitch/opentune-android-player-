# OpenTune

Самостоятельный Android-плеер без рекламных SDK, рекламных идентификаторов и зависимости от Spotify.

## Что уже заложено
- Audius: официальный REST-поиск треков и потоковый endpoint.
- Локальная библиотека: MediaStore, поиск по названию и исполнителю.
- Единая модель Track и общий список результатов.
- Media3 ExoPlayer + MediaSessionService для фонового воспроизведения.
- Ссылка на оригинальную запись Audius для атрибуции.
- SoundCloud connector placeholder и план backend-интеграции после получения собственных credentials.
- GitHub Actions workflow для сборки debug APK после публикации репозитория.

## Что ещё не готово
- SoundCloud API пока не активирован.
- Поиск Audius пока ограничен треками; артисты, плейлисты, альбомы и пагинация — следующие этапы.
- Интерфейс и воспроизведение ещё не прошли Android-сборку и тест на устройстве.
- Изображения обложек пока не выводятся в списке.
- Избранное, очередь, эквалайзер и полноценный экран Now Playing пока не реализованы.

## Сборка
Нужны JDK 17+, Gradle 9.6+, Android SDK Platform 36 и Build Tools 36.0.0.
На телефоне сейчас JDK 21 и Gradle 9.9.3 есть, но Android SDK не установлен.
После установки SDK: ./build.sh
Для GitHub Actions добавлен workflow .github/workflows/android-build.yml.

## Безопасность
Не помещать Audius API Secret, SoundCloud Client Secret, OAuth refresh tokens или пароли в APK, исходный код или Git.
SoundCloud Client Secret должен храниться только в Cloudflare Worker Secrets.