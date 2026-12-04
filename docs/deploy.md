# Развёртывание family-tree

Compose запускает PostgreSQL, Spring Boot и Caddy. Caddy отдаёт сборку Vue
и передаёт запросы `/api` бэкенду. У PostgreSQL и Spring Boot нет опубликованных
портов. Фотографии и миниатюры находятся в PostgreSQL вместе с данными деревьев.

## Локальный запуск

Из корня проекта, при запущенном Docker Engine:

```sh
docker compose up -d --build
```

Откройте [http://localhost:8081](http://localhost:8081). В чистой локальной
базе работают учётки `ivan` и `maria` с паролем `password123`. Compose
использует собственную базу в томе `family-tree-dev_postgres-data`.
Локальный PostgreSQL и процессы приложения на портах 5173/8080 можно
оставить запущенными. Если 8081 занят, задайте другой `LOCAL_PORT`.

Для просмотра запуска и остановки:

```sh
docker compose logs -f backend
docker compose stop
```

`stop` сохраняет данные. При обычной разработке с Vite можно продолжать
открывать `localhost:5173`: Vite проксирует `/api` в локальный Spring Boot
на порту 8080.

## Linux VPS

1. Установите Docker Engine с Docker Compose версии 2.24.4 или новее.
2. Направьте DNS домена на VPS. Откройте входящие TCP-порты 80 и 443 для Caddy.
3. Скопируйте `.env.production.example` в `.env.production`, ограничьте
   доступ к файлу через `chmod 600 .env.production` и заполните значения:

   | Переменная | Значение |
   |---|---|
   | `APP_DOMAIN` | Домен без схемы, порта и пути |
   | `DB_ADMIN_PASSWORD` | Случайный пароль администратора PostgreSQL |
   | `DB_PASSWORD` | Отдельный случайный пароль пользователя БД приложения |
   | `APP_JWT_SECRET` | Случайный секрет для подписи токенов, минимум 32 байта |
   | `APP_BOOTSTRAP_NICKNAME` | Логин первого пользователя |
   | `APP_BOOTSTRAP_PASSWORD` | Пароль первого пользователя, минимум 12 символов и максимум 72 байта UTF-8 |
   | `APP_BOOTSTRAP_DISPLAY_NAME` | Отображаемое имя, можно оставить пустым |

   Для паролей БД и секрета JWT можно сгенерировать три разных значения
   командой `openssl rand -hex 32`.

4. Запустите серверный комплект:

   ```sh
   docker compose --env-file .env.production -f compose.yaml -f compose.prod.yaml up -d --build
   ```

5. Проверьте вход по HTTPS. Убедившись, что первая учётка создана, очистите
   `APP_BOOTSTRAP_NICKNAME`, `APP_BOOTSTRAP_PASSWORD` и
   `APP_BOOTSTRAP_DISPLAY_NAME` в файле и обновите контейнер бэкенда:

   ```sh
   docker compose --env-file .env.production -f compose.yaml -f compose.prod.yaml up -d backend
   ```

Серверный профиль закрывает публичную регистрацию и блокирует демо-логины
`ivan` и `maria`. Flyway сохраняет историю миграций и записи demo в базе.
Если вы переносите текущий архив, в котором доступ есть только у демо-логина,
до запуска выдайте настоящему пользователю доступ к нужному дереву. Создание
первого пользователя само по себе права на существующие деревья не переносит.

Серверный Compose использует отдельный проект `family-tree-prod` и свой
том PostgreSQL. Переменные паролей БД задают учётные данные при инициализации
пустого тома. Для смены пароля уже созданной PostgreSQL-учётки сначала
обновите его в самой базе.

## Резервное копирование

На Linux VPS можно сохранить архив PostgreSQL так:

```sh
docker compose --env-file .env.production -f compose.yaml -f compose.prod.yaml \
  exec -T db pg_dump -U postgres -d family_tree -Fc > family-tree.dump
```

Храните копию вне VPS. Перед переносом проверьте восстановление дампа
через `pg_restore` в отдельную базу. При переносе старой базы с версией Flyway
до V8 понадобятся файлы из прежнего каталога фотографий для миграции.
