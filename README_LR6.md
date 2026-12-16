# Лабораторная работа №6 — Monitoring (вариант 6, Университет)

## Что добавлено

- `MetricsConfiguration.java` — создаёт Prometheus registry и счётчики.
- `UniversityHttpServer.java` — предоставляет `/metrics` и тестовый `/enroll`.
- `EnrollmentService.java` — увеличивает метрики при каждой попытке записи.
- `prometheus.yml` — настраивает Prometheus на опрос приложения.

## Запуск Java-приложения

В корне проекта выполните:

```powershell
mvn clean compile
mvn test
mvn exec:java
```

Приложение остаётся запущенным. Остановка — `Ctrl+C`.

## Проверка HTTP endpoint

Откройте в браузере:

- Метрики: `http://localhost:8080/metrics`
- Успешная запись: `http://localhost:8080/enroll?studentId=1&courseId=1`
- Повтор той же записи: откройте успешную ссылку второй раз — сервер вернёт HTTP 409.
- Другая успешная запись: `http://localhost:8080/enroll?studentId=2&courseId=1`
- Ошибка входных данных: `http://localhost:8080/enroll?studentId=1&courseId=999`

Доступные студенты: 1 — Анна Смирнова, 2 — Борис Козлов.
Доступные дисциплины: 1 — Программирование на Java, 2 — Математика.

## Метрики Prometheus

- `application_operations_total` — все попытки записи.
- `application_operations_success_total` — успешные операции.
- `application_operations_error_total` — ошибки.
- `university_enrollments_total` — успешные записи на дисциплины.
- `university_duplicate_enrollment_attempts_total` — повторные попытки записи.

## Запуск Prometheus

Распакуйте Prometheus, положите `prometheus.yml` рядом с `prometheus.exe` либо
укажите полный путь к конфигурации и выполните:

```powershell
.\prometheus.exe --config.file=prometheus.yml
```

Если файл конфигурации находится в папке проекта, укажите путь к нему, например:

```powershell
.\prometheus.exe --config.file="C:\путь\к\проекту\prometheus.yml"
```

Откройте `http://localhost:9090/targets`. Target `university-application`
должен иметь статус `UP`.

Если Prometheus запущен в Docker, замените в `prometheus.yml` target
`localhost:8080` на `host.docker.internal:8080`.

## Запросы PromQL

```promql
application_operations_total
application_operations_success_total
application_operations_error_total
university_enrollments_total
university_duplicate_enrollment_attempts_total
increase(application_operations_total[5m])
```

## Grafana

1. Откройте `http://localhost:3000`.
2. Добавьте Data Source типа Prometheus.
3. Для локально запущенного Prometheus укажите URL `http://localhost:9090`.
4. Нажмите Save & test.
5. Создайте Dashboard и добавьте Panels с запросами PromQL выше.
6. Для количества используйте визуализацию Stat, для динамики — Time series.

Если Grafana работает в Docker, адрес Data Source зависит от сети контейнеров;
при совместном Docker Compose обычно используется `http://prometheus:9090`.

## Git и Jenkins

`Jenkinsfile` сохраняет этапы Build → Static Analysis → Test → Package.
После успешной локальной проверки сохраните изменения:

```powershell
git status
git add pom.xml src/main/java/university/Main.java src/main/java/university/service/EnrollmentService.java src/main/java/university/monitoring prometheus.yml README_LR6.md .gitignore
git commit -m "Add Prometheus monitoring"
git push
```

Затем проверьте новую сборку Jenkins. Monitoring не заменяет Logging:
Logback пишет текстовые события, Micrometer считает числовые показатели.
