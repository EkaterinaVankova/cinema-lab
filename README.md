# Лабораторная работа № 7. Вариант 2 — кинотеатр

Java 17 или новее, Maven и Git. Команды ниже рассчитаны на Windows PowerShell. Откройте PowerShell в папке `cinema-lab`, где лежит `pom.xml`.

## Локальная сборка и запуск

```powershell
java -version
mvn -version
mvn clean verify
java "-Dapp.config=config/dev.properties" -jar target/cinema-system-1.0-SNAPSHOT.jar --demo
java "-Dapp.config=config/test.properties" -jar target/cinema-system-1.0-SNAPSHOT.jar --demo
```

Команда `mvn clean verify` выполняет Checkstyle и JUnit-тесты и собирает исполняемый JAR. В `target` также создаётся JAR с исходниками от предыдущей лабораторной. Для запуска используется `cinema-system-1.0-SNAPSHOT.jar`.

| Параметр | dev | test |
|---|---:|---:|
| Вместимость зала (`cinema.hall.capacity`) | 3 | 6 |
| Удержание места (`cinema.booking.hold.minutes`) | 2 минуты | 5 минут |
| Повторная бронь места 1 | Отклонена | Отклонена |
| Бронь места 4 | Отклонена | Принята |
| Бронь места 7 | Отклонена | Отклонена |

При бронировании выводится время окончания удержания в UTC. По истечении времени место автоматически становится доступным при следующей проверке. Тест `BookingServiceTest.releasesSeatAtConfiguredExpiry` проверяет границу срока без ожидания пяти минут.

В режиме `--check-config` приложение проверяет настройки и завершает работу. Режим `--demo` выполняет бронирование и завершает работу. Если убрать `--demo`, приложение после примера продолжит отдавать метрики по адресу [http://localhost:8081/metrics](http://localhost:8081/metrics). Остановить его можно через Ctrl+C.

Путь к файлу задаётся через `-Dapp.config=...` или через переменную `APP_CONFIG`. Свойство Java имеет приоритет. Если отсутствует путь, файл или обязательное значение, либо значение недопустимо, приложение пишет `Configuration error` и возвращает код 2.

## Один JAR и изменённая конфигурация

Соберите проект один раз, как показано выше. Запустите команды из корня проекта без повторной сборки.

```powershell
$jar = "target/cinema-system-1.0-SNAPSHOT.jar"
$before = (Get-FileHash $jar -Algorithm SHA256).Hash
java "-Dapp.config=config/dev.properties" -jar $jar --demo

(Get-Content config/dev.properties) -replace '^cinema.hall.capacity=3$', 'cinema.hall.capacity=4' |
    Set-Content target/dev-demo.properties -Encoding ascii
java "-Dapp.config=target/dev-demo.properties" -jar $jar --demo

$after = (Get-FileHash $jar -Algorithm SHA256).Hash
$before
$after
$before -eq $after
```

Место 4 сначала отклоняется, затем бронируется. Одинаковые хеши и результат `True` подтверждают использование того же JAR. Копия файла создаётся в `target`, поэтому рабочий `config/dev.properties` сохраняет значение 3.

## Ошибочная конфигурация и отмена брони

```powershell
$jar = "target/cinema-system-1.0-SNAPSHOT.jar"
(Get-Content config/dev.properties) -replace '^cinema.hall.capacity=3$', 'cinema.hall.capacity=0' |
    Set-Content target/invalid-demo.properties -Encoding ascii
java "-Dapp.config=target/invalid-demo.properties" -jar $jar --check-config
$LASTEXITCODE
```

Ожидается `cinema.hall.capacity must be greater than zero` и код выхода 2. JUnit также проверяет отрицательную вместимость, неверный тип, отсутствующий параметр, неизвестное окружение, отсутствующий путь и файл.

Для локальной демонстрации отмены можно сгенерировать одноразовое фиктивное значение в переменной процесса PowerShell.

```powershell
$env:CINEMA_CANCEL_KEY = [guid]::NewGuid().ToString()
java "-Dapp.config=config/dev.properties" -jar target/cinema-system-1.0-SNAPSHOT.jar --demo-admin
Remove-Item Env:CINEMA_CANCEL_KEY
```

В логе сначала будет отказ в отмене без ключа, затем успешная отмена и `Seat available: true`.

## Запуск в Jenkins

1. В PowerShell выполните `git status`, `git log -1 --oneline` и `git remote -v`. Изменения сохранены в локальном коммите ветки `main`. Если `origin` указывает на ваш репозиторий и у вас есть доступ на запись, выполните `git push origin main`. Для нового репозитория создайте пустой репозиторий, выполните `git remote set-url origin ВАШ_URL`, затем `git push -u origin main`.
2. В Jenkins откройте **Manage Jenkins → Credentials → System → Global credentials → Add Credentials**. Выберите **Secret text**, введите любое придуманное учебное значение в **Secret**, а в **ID** укажите `cinema-cancel-key`.
3. Откройте существующую Pipeline Job или создайте Job типа **Pipeline**. В **Configure → Pipeline** выберите **Pipeline script from SCM**, SCM **Git**, укажите URL репозитория, ветку `*/main` и **Script Path** `Jenkinsfile`. Для закрытого репозитория укажите отдельные учётные данные Git. На агенте Jenkins команды `java`, `mvn` и `git` должны быть в PATH.
4. Если кнопки **Build with Parameters** ещё нет, нажмите **Build Now** один раз, чтобы Jenkins прочитал параметры из Jenkinsfile. Затем в **Build with Parameters** выберите `APP_ENV=dev`. После завершения запустите ещё раз с `APP_ENV=test`.
5. В **Console Output** покажите успешные стадии **Checkout**, **Build**, **Static Analysis**, **Test**, **Package**, **Configuration Check**, **Application Demo**. Сравните строки `Configuration loaded` и реакцию на бронь места 4. Для проверки ключа покажите отказ без него и строку `Booking cancelled`. Чтобы показать, что локальные секреты исключены из Git, выполните `git check-ignore .env config/secrets.properties` и откройте версионируемые `config/dev.properties`, `config/test.properties` и `Jenkinsfile`.

## Что показать в коде

- `ApplicationConfig.java` загружает `.properties`, определяет приоритет источников и проверяет обязательные поля до запуска бизнес-логики.
- `Session.java` проверяет вместимость, отслеживает удержание и определяет, когда место снова доступно. `BookingService.java` получает длительность удержания через конструктор и проверяет ключ отмены.
- `Jenkinsfile` превращает выбранное окружение в `APP_CONFIG`. `CINEMA_CANCEL_KEY` передаётся только в этапе **Application Demo**. В консоли выводится результат операции.
