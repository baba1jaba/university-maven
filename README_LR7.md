# ЛР № 7 — управление конфигурацией (вариант 6, Университет)

Обновление основано на university-lab6.zip. Сохраняет HTTP endpoints `/enroll`, `/metrics`, все пять метрик, существующие тесты и этапы Jenkins. Порт приложения по умолчанию теперь 8081, чтобы совпадать с существующим prometheus.yml. `prometheus.yml` не изменяется.

## 1. Запуск готового проекта

Распакуйте архив в отдельную папку. В VS Code откройте папку university-lab7, в которой находятся pom.xml, Jenkinsfile и config/. Git-история и настройка origin сохранены из ЛР6. Если старое Java-приложение запущено, остановите его (Ctrl+C), чтобы освободить порт 8081. Prometheus и Grafana могут продолжать работать. Prometheus должен использовать конфигурацию с target localhost:8081 и metrics_path /metrics.

В терминале VS Code из корня проекта:

```powershell
mvn clean test
mvn checkstyle:check
mvn package -DskipTests
```

Появится `target/university-enrollment-1.0-SNAPSHOT-all.jar` — один исполняемый JAR с зависимостями. Обычный JAR также сохраняется. Внешние config/*.properties не входят в JAR.

## 2. Что изменилось

| Файл | Назначение |
|---|---|
| `config/dev.properties`, `config/test.properties` | Два внешних файла настроек |
| `ApplicationConfig.java` | Загрузка и обязательная проверка конфигурации |
| `Main.java` | Выбор файла через -Dapp.config; передача конфигурации сервису; режим проверки без HTTP-сервера |
| `EnrollmentService.java` | Ограничения на группу и дисциплины, защищённое изменение учебной записи |
| `CourseRepository.java`, `InMemoryCourseRepository.java` | Подсчёт записей и замена существующей записи |
| `UniversityHttpServer.java` | Новый POST /enroll/change, старые endpoints сохранены |
| `pom.xml` | Maven Shade для одного исполняемого JAR |
| `src/main/resources/logback.xml` | Правильное расположение настроек Logback для Maven |
| `ApplicationConfigTest.java`, `EnrollmentConfigurationTest.java` | Тесты ошибок конфигурации, ограничений и ключа |
| `EnrollmentServiceTest.java` | Старые тесты адаптированы к передаче конфигурации |
| `Jenkinsfile` | Выбор dev/test, проверка config и секрета |
| `.gitignore` | Исключает локальные секреты и временные файлы экспериментов |

## 3. Сравнение DEV и TEST

Один раз соберите JAR командами из шага 1. Зафиксируйте его хеш:

```powershell
$jar = 'target/university-enrollment-1.0-SNAPSHOT-all.jar'
Get-FileHash $jar
java "-Dapp.config=config/dev.properties" -jar $jar
```

Второй терминал (первый оставить открытым):

```powershell
curl.exe -i "http://localhost:8081/enroll?studentId=1&courseId=1"
curl.exe -i "http://localhost:8081/enroll?studentId=2&courseId=1"
curl.exe -i "http://localhost:8081/enroll?studentId=1&courseId=2"
```

DEV: первая операция — 200, вторая — 409 (лимит группы), третья — 409 (лимит дисциплин). Повтор первой ссылки тоже даёт 409, но по причине дубликата, как в ЛР6. В Grafana продолжают изменяться все исходные метрики.

Остановите приложение Ctrl+C. Не выполняйте Maven повторно.

```powershell
java "-Dapp.config=config/test.properties" -jar $jar
```

Повторите три команды curl. TEST: все три операции — 200. При каждом перезапуске данные in-memory и счётчики приложения сбрасываются. В Grafana может сохраняться история.

## 4. Эксперимент с тем же JAR

Остановите приложение. Скопируйте dev.properties и измените только один параметр, например max.group.students с 1 на 2, оставив max.student.courses=1. Файл local-experiment.properties исключён из Git.

```powershell
Copy-Item config/dev.properties config/local-experiment.properties
code config/local-experiment.properties
```

После сохранения:

```powershell
Get-FileHash $jar
java "-Dapp.config=config/local-experiment.properties" -jar $jar
```

Выполните первые две команды curl из шага 3: обе записи на Java должны быть успешными. При попытке записать Анну на вторую дисциплину — отказ. Хеш JAR тот же; изменился только внешний файл.

## 5. Неправильная конфигурация

Выполните в терминале проекта (в режиме --check-config HTTP-сервер не запускается):

```powershell
@('app.environment=dev','max.group.students=0','max.student.courses=1') | Set-Content -Encoding ascii config/local-invalid.properties
java "-Dapp.config=config/local-invalid.properties" -jar $jar --check-config
$LASTEXITCODE
```

Ожидаемая ошибка: `max.group.students must be greater than zero`, код завершения 1. Повторите с отрицательным лимитом, текстом вместо числа и отсутствующим параметром. Неподдерживаемое окружение и отсутствующий файл также отклоняются. Обычные конфигурации dev/test не портим. Соответствующие сценарии проверяются тестами.

## 6. Защищённое изменение учебной записи

Используйте только фиктивный учебный ключ, не настоящий пароль. Остановите приложение, в том же терминале запустите:

```powershell
$env:APP_ADMIN_TOKEN = Read-Host 'Введите фиктивный учебный ключ'
java "-Dapp.config=config/dev.properties" -jar $jar
```

Во втором терминале сначала запишите Анну на Java (запись №1), затем проверьте изменение записи без ключа:

```powershell
curl.exe -i "http://localhost:8081/enroll?studentId=1&courseId=1"
curl.exe -i -X POST "http://localhost:8081/enroll/change?enrollmentId=1&courseId=2"
```

Ответ 403. Затем передайте тот же фиктивный ключ в заголовке (не в URL):

```powershell
$key = Read-Host 'Введите тот же фиктивный учебный ключ'
Invoke-WebRequest -UseBasicParsing -Method Post -Uri 'http://localhost:8081/enroll/change?enrollmentId=1&courseId=2' -Headers @{'X-Admin-Token'=$key}
Remove-Variable key
```

Ответ 200, Анна переведена на математику с сохранением номера записи. При отсутствующем/неверном ключе операция запрещена. Обычная запись не требует ключа. Административное изменение не создаёт новое зачисление, поэтому не увеличивает счётчик новых записей. После проверки остановите Java и удалите переменную из его терминала: `Remove-Item Env:APP_ADMIN_TOKEN -ErrorAction SilentlyContinue`.

## 7. Jenkins Credentials и Pipeline

1. Откройте Jenkins по прежнему адресу.
2. Manage Jenkins → Credentials → System → Global credentials → Add Credentials.
3. Kind: Secret text. Scope: Global. Secret: произвольный фиктивный учебный ключ. ID: `university-admin-token`. Description: `University LR7 demo key`. Нажмите Create.
4. Сохраните изменения в Git: `git status`, `git add pom.xml Jenkinsfile .gitignore config/dev.properties config/test.properties src README_LR7.md`, `git commit -m "Add LR7 configuration management"`, `git push`.
5. Откройте прежний Jenkins Pipeline (он должен использовать Jenkinsfile из Git). Если нового параметра пока нет, запустите Build Now один раз для загрузки обновлённого Jenkinsfile.
6. Выберите Build with Parameters, APP_ENV=dev. Затем повторите APP_ENV=test.
7. В каждом запуске проверяются Build, Static Analysis, Test, Package, Configuration Check. Последний этап получает ключ через Credentials Binding и запускает JAR в конечном режиме --check-config-and-admin (без HTTP-сервера и без занятия порта 8081).
8. В Console Output ищите Environment: dev / test, Group limit, Student course limit, Configuration check successful; protected enrollment change verified. Значение ключа не должно выводиться и не хранится в Git. Проверка сначала отклоняет административную операцию без ключа, затем реально изменяет запись с ключом, полученным из Jenkins Credentials.

## 8. Что показать на защите

- DEV и TEST во внешних properties и ApplicationConfig.java.
- EnrollmentService.java: два ограничения и защищённая операция изменения записи.
- Одинаковый JAR с разными конфигурациями (хеш до и после).
- Неправильную конфигурацию и сообщение об ошибке.
- Два успешных Jenkins Pipeline, соответствующие параметрам APP_ENV, Credentials ID и Console Output без ключа.
- ЛР6: /metrics, Prometheus Targets UP и Grafana; успешная первая запись и её повтор дают 2 попытки, 1 успех, 1 ошибку, 1 запись и 1 повтор.
