# Тести Dormitory Management System (ЛР6)

| Рівень | Де лежить | Інструмент | Що перевіряє | Команда |
| --- | --- | --- | --- | --- |
| Юніт | `backend/src/test/java/**/*Test.java` | JUnit 5, Mockito | логіку окремих класів: статуси кімнат, генерація фонду, переходи ремонтних заявок, JWT, права доступу, дати договору, звіти, обробка помилок, тип квитанції | `cd backend && mvn test` |
| Компонентний (інтеграційний) | `backend/src/test/java/**/SettlementFlowIT.java` | Spring MockMvc + Testcontainers (PostgreSQL) | наскрізний сценарій через REST на справжній БД | `cd backend && mvn verify` (потрібен Docker) |
| Компонентний (API) | `tests/postman/` | Postman / Newman | 94 запити: коди HTTP, формат і вміст JSON, ролі, коди помилок, час відповіді GET < 300 мс | див. нижче |
| Системний (UI) | `tests/ui/` | pytest + Selenium (Chrome) | вхід за ролями, меню, вихід, обов'язкові поля, карта ≤ 2 с, верстка 360 px | див. нижче |
| Системний (smoke) | `scripts/smoke_test.py` | Python (стандартна бібліотека) | основні функції після розгортання | `python scripts/smoke_test.py` |

## Покриття коду

`mvn test` формує звіт JaCoCo в `backend/target/site/jacoco/index.html`, `mvn verify` — ще й
`backend/target/site/jacoco-it/index.html` (покриття інтеграційним тестом).

## Postman / Newman

Система має бути запущена (`docker compose up -d --build`). У `tests/postman/local.postman_environment.json`
вкажіть `adminPassword` з `.env` (файл із паролем не комітьте). Запуск із кореня репозиторію:

```bash
npm install -g newman newman-reporter-htmlextra
newman run tests/postman/dms-api.postman_collection.json \
  -e tests/postman/local.postman_environment.json --working-dir . \
  -r cli,htmlextra --reporter-htmlextra-export tests/postman/report.html
```

Колекцію можна також імпортувати в Postman і запустити через Collection Runner. Вона створює
власні дані з унікальним суфіксом, тому її можна запускати повторно.

## Selenium

```bash
pip install -r tests/ui/requirements.txt
# Windows (cmd): set ADMIN_USERNAME=admin
export ADMIN_USERNAME=admin ADMIN_PASSWORD=... \
       MANAGER_USERNAME=... MANAGER_PASSWORD=... \
       RESIDENT_USERNAME=... RESIDENT_PASSWORD=...
pytest tests/ui -v
```

Для завідуючої й мешканця можна взяти акаунти, які створила колекція Newman (`mgr<суфікс>` /
`Manager-pass-1`, `res2<суфікс>` / `Resident-pass-2` — мешканець 2 після прогону має активний договір).
`HEADLESS=0` показує вікно браузера.
