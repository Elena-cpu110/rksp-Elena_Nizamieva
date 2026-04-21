# Экзаменационная работа — Низамиева Елена Альбертовна

Проект состоит из **двух сервисов** на Spring Boot (Java 17), которые обрабатывают события **проверки пропусков**.

## Сервис №1 — `ingest-service` (порт 8080)

### Сценарий 1
1) Получает запрос `POST /api/v1/events`  
2) Отправляет полученные данные в RabbitMQ в очередь `events.raw`

Особенности:
- Swagger
- Взаимодействие с RabbitMQ

## Сервис №2 — `processor-service` (порт 8081)

### Сценарий 1
1) Слушает очередь `events.raw`  
2) Записывает события из `events.raw` в PostgreSQL

### Сценарий 2
1) Получает запрос `POST /api/v1/events/count`  
2) Получает количество записей в таблице PostgreSQL  
3) Записывает данные о количестве записей в ClickHouse

Особенности:
- Swagger
- Взаимодействие с RabbitMQ, PostgreSQL, ClickHouse
- `docker-compose.yml` поднимает контейнеры: postgres, clickhouse, rabbitmq
- SQL-скрипты создания таблиц в PostgreSQL и ClickHouse

## Структура данных (по заданию)

### RabbitMQ
- очередь: `events.raw`

### PostgreSQL
Таблица **`сырые_события_пропусков`**:
- `идентификатор`
- `фио_сотрудника`
- `номер_пропуска`
- `результат_проверки`
- `дата_события`

### ClickHouse
Таблица **`агрегаты_событий_пропусков`**:
- `дата_и_время_записи`
- `количество_записей`

---

## Запуск

### 1) Поднять инфраструктуру (PostgreSQL + ClickHouse + RabbitMQ)

```powershell
cd processor-service
docker compose up -d
```

Если контейнеры поднимались раньше с другой схемой/пользователями, пересоздайте volume (иначе SQL-инициализация не выполнится повторно):

```powershell
docker compose down -v
docker compose up -d
```

Важно (Windows): если у вас установлен **RabbitMQ как сервис в системе**, он может занимать порт `5672`, и тогда сервисы будут подключаться к локальному RabbitMQ, а не к Docker-контейнеру (в UI Docker-версии очередь не появится).  
Проверка:

```powershell
netstat -ano | findstr ":5672"
```

Если видите процесс `erl.exe`/`RabbitMQ` — остановите Windows-сервис RabbitMQ или поменяйте порты в `docker-compose.yml`.

### 2) Запустить сервисы

**ingest-service:**

```powershell
cd ingest-service
mvn spring-boot:run
```

Swagger UI: `http://localhost:8080/swagger-ui.html`

**processor-service:**

```powershell
cd processor-service
mvn spring-boot:run
```

Swagger UI: `http://localhost:8081/swagger-ui.html`

---

## Проверка работоспособности

### Шаг 1. Отправить событие в ingest-service

```powershell
curl -X POST "http://localhost:8080/api/v1/events" ^
  -H "Content-Type: application/json" ^
  -d "{\"идентификатор\":\"test-001\",\"фио_сотрудника\":\"Иванов Иван Иванович\",\"номер_пропуска\":\"P-123\",\"результат_проверки\":\"OK\",\"датаСобытия\":\"2026-02-24T12:00:00\"}"
```

Должен вернуться ответ: `Event sent to RabbitMQ`

### Шаг 2. Убедиться, что processor-service сохранил событие в PostgreSQL

Проверка SQL (например, в DBeaver):

```sql
SELECT * FROM сырые_события_пропусков;
```

### Шаг 3. Вызвать подсчёт и запись агрегата в ClickHouse

```powershell
curl -X POST "http://localhost:8081/api/v1/events/count"
```

### Шаг 4. Проверить ClickHouse

В ClickHouse Play (`http://localhost:8123/play`) выполните:

```sql
SELECT *
FROM `агрегаты_событий_пропусков`
ORDER BY `дата_и_время_записи` DESC;
```

