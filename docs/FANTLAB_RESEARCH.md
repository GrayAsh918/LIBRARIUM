# FantLab API: исследование и интеграция

Дата: 2026-11-28. Проверка выполнена с Windows-ПК, без Android-устройства. Использованы
**официальные** материалы репозитория <https://github.com/FantLab/FantLab-API> и реальные
HTTP-запросы к `https://api.fantlab.ru`; моки не использовались.

## 1. Как устроен API

- База: `https://api.fantlab.ru`.
- Версия: **v0.9.\***, API работает в тестовом режиме; до v1.0 возможны изменения выдач.
- Официально заявленные коды: 200 (успех), 404 (ошибка запроса). На практике встречаются
  обычные HTTP-ошибки, которые приложение обрабатывает отдельно.
- Поля могут приходить строками вместо чисел (`"work_id":"1"`), поэтому DTO используют
  `JsonElement` и безопасное приведение.
- Тексты могут содержать HTML/bb-теги (`[pub=...]`, `<a href=...>`); приложение их очищает,
  но не извлекает данные из HTML-страниц.
- Для чтения поиска и карточек **авторизация не требуется**. `POST /login` и `X-Session`
  предназначены для действий пользователя (оценки, полки, подписки и т. п.), а не для поиска.
- API-ключ не требуется. Секреты в проект не добавлены.

## 2. Использованные endpoints

```text
GET /search-works?q={query}&page={page}&onlymatches=0
GET /work/{id}/extended
```

`/search-works` возвращает `matches` (произведения), `total`, `total_found`, `time`,
`attrs`, `fields`. Поддерживается пагинация по 25 результатов; максимум 1000.
`onlymatches=0` выбран, чтобы получить `total` и служебные поля.

`/work/{id}/extended` содержит:

- `work_name`, `work_name_orig`, `work_name_alts`;
- `authors[]` с `name`/`name_orig`;
- `work_year`, `work_description`, `work_type`, `work_type_name`, `lang_code`;
- `image` / `image_preview`;
- `editions_blocks` — издания, сгруппированные по типам, с `edition_id`, `isbn`, `publisher`,
  `year`, `pages`, `lang_code`, `series`, `pic_num`;
- `parents.cycles` — цикл(ы), в которые входит произведение;
- `children` — дерево произведений для цикла.

Издания берутся из `editions_blocks`; отдельный `/edition/{id}` не вызывался, чтобы не делать
массовые запросы. Это не позволяет получить URL обложки каждого издания, поэтому используется
обложка произведения (`image`), а не выдуманная ссылка.

## 3. Авторизация, лимиты, лицензия

- Авторизация: для использованных read-only endpoints **не нужна**.
- API-ключ: **не нужен**.
- Документированного числового rate limit в официальном README/документации не найдено.
  Поэтому интеграция консервативна: один поисковый запрос + не более 4 расширенных карточек
  на страницу, из них не более 2 дочерних карточек для цикла; результаты кэшируются на 7 дней.
  При 429/5xx приложение показывает статус провайдера и не запускает бесконечные повторы.
- Репозиторий документации: MIT. Это лицензия репозитория, а не автоматическая лицензия на
  библиографическую базу; в интерфейсе указывается источник «FantLab». Коммерческое
  переиспользование данных требует отдельной проверки условий портала.
- HTML-страницы FantLab не парсятся, ограничения не обходятся.

## 4. Контрольные запросы (реальные ответы)

Время: поиск ~50–350 мс, extended ~55–370 мс; обложки отдавали HTTP 200.

| Запрос | total | Найденное произведение | Изданий | Русских | С ISBN | Обложка |
|---|---:|---|---:|---:|---:|---|
| Страж Пехов | 3 | id 197819 «Страж» | 7 | 6 | 5 | да |
| Хроники Амбера | 3 | id 72 цикл «Хроники Амбера» | 224 | 156 | 121 | нет у цикла |
| Девять принцев Амбера | 3 | id 18 | 56 | 45 | 37 | да |
| Лабиринт отражений | 9 | id 1242 | 24 | 16 | 12 | да |
| Понедельник начинается в субботу | 21 | id 560 | 139 | 95 | 68 | да |
| Пикник на обочине | 38 | id 569 | 189 | 82 | 61 | да |
| Трудно быть богом | 61 | id 552 | 163 | 91 | 71 | да |
| Мастер и Маргарита | 159 | id 9164 | 455 | 408 | 339 | да |
| Dune Frank Herbert | 46 | id 4325 «Дюна» / Dune | 68 | 38 | 30 | да |
| The Stand Stephen King | 8 | id 293 «Противостояние» | 38 | 30 | 28 | да |
| The Name of the Wind Patrick Rothfuss | 2 | id 188170 «Имя ветра» | 14 | 8 | 6 | да |
| The Lord of the Rings Tolkien | 43 | id 1693 «Властелин Колец» | 304 | 241 | 208 | нет в проверенной карточке |
| The Left Hand of Darkness Le Guin | 11 | id 2051 «Левая рука Тьмы» | 36 | 20 | 17 | да |

Примеры конкретных русских изданий:

- «Страж», 2010, ISBN `978-5-9922-0591-6`, «Альфа-книга», 416 с.;
- «Девять принцев Амбера», 1991, ISBN `5-7507-0638-9`, издательство Ростовского университета;
- «Понедельник начинается в субботу», АСТ, ISBN `978-5-17-094071-4`, 336 с.;
- «Дюна», 1992, ISBN `5-86047-012-6`, «Парус-М», 592 с.;
- «Противостояние», 2022, ISBN `978-5-17-134655-3`, АСТ.

## 5. Результаты Kotlin-провайдера

После реализации `FantLabProvider` повторные реальные запросы дали:

- **«Страж Пехов»** — 1 карточка: «Страж», 7 изданий, ISBN `9785992205916`, обложка;
- **«Хроники Амбера»** — 9 отдельных романов, `series = Хроники Амбера`; у первых двух
  подтянуты издания и обложки (ограничение запросов, см. ниже);
- **«Девять принцев Амбера»** — 1 карточка, 12 изданий, ISBN, обложка, серия;
- **«Лабиринт отражений»** — 1 основная карточка, 11 изданий, ISBN, обложка, серия «Диптаун»;
- **«Понедельник начинается в субботу»** — оригинальная повесть первой, 8 изданий, ISBN,
  обложка, серия «НИИЧАВО»;
- **«Мастер и Маргарита»**, **«Пикник на обочине»**, **«Трудно быть богом»** — найдены с
  русскими изданиями;
- **Dune**, **The Stand**, **The Name of the Wind**, **The Lord of the Rings**,
  **The Left Hand of Darkness** — найдены с русскими названиями и изданиями.

## 6. Ограничения интеграции

- FantLab API v0.9 тестовый; структура ответов может измениться.
- У цикла «Хроники Амбера» дочерние издания подтягиваются только для первых двух романов,
  остальные импортируются как Work без Edition — это осознанное ограничение числа запросов.
  Пользователь может найти конкретный роман отдельным запросом и получить все издания.
- Показывается не более 12 изданий на произведение (сначала русские с ISBN).
- FantLab не всегда отдаёт обложку произведения; тогда показывается локальный placeholder.
- Оригинальное название отображается и участвует в дедупликации; в текущей схеме Work
  отдельного поля `originalTitle` нет, поэтому после импорта оно не сохраняется отдельной
  колонкой. Это зафиксировано как ограничение, а не скрывается.
- Числовой rate limit официально не документирован; приложение не делает массовых запросов.
- Проверка выполнена с ПК; Android-устройство не подключено, поэтому device-проверка не
  выдаётся за выполненную.


## 7. Cycle composition: real checks (2026-11-28)

Endpoint added to the integration:

```text
GET /search-ids?w={comma-separated work ids}
```

It returns mini-cards (up to 200 IDs per request) with `name`, `name_orig`, `year`, `creators.authors`,
`image`, `image_preview`. This is an official API endpoint and is used instead of HTML scraping.

Real result for cycle `72` «Хроники Амбера»:

- `children`: 32 nodes (3 cycles, 2 epics, 16 novels, 7 short stories, 1 poem, 1 microstory,
  2 encyclopedia entries).
- 25 literary items are stored after excluding containers/encyclopedias.
- Source order is preserved, including prequels first, then the Corwin and Merlin cycles, then stories.
- `search-ids` returned cards for all 25 items; 14 had usable cover previews. Missing covers are
  stored as items with `imageUrl = null` and a local placeholder.
- Example first items: `work:208239` «Заря Амбера», `work:208240` «Хаос и Амбер», `work:18`
  «Девять принцев Амбера», `work:22` «Ружья Авалона».

Real search checks (Kotlin provider):

| Query | Work ID | Cycle links |
|---|---|---|
| Девять принцев Амбера | `work:18` | `series:72`, `series:7057` |
| Ружья Авалона | `work:22` | `series:72`, `series:7057` |
| Хроники Амбера | first child `work:18` | `series:72` |
| Страж Алексей Пехов | `work:197819` | `series:204782` |
| Понедельник начинается в субботу | `work:560` | `series:38045` |
| Дюна | `work:4325` | `series:17877`, `series:4324` |

All six queries returned `SUCCESS`. A cycle query is expanded into child works by the search
provider; importing the first child creates the full cycle composition, so the user still gets the
whole cycle without adding every child to the library. A dedicated “import cycle card” screen is not
part of v1; this is recorded as a UI limitation rather than hidden.

`children` is returned as a flat tree with `deep` levels; no documented pagination exists. The
integration validates the depth indirectly and does not invent missing elements. Requests are
bounded: one cycle card, chunked mini-cards (≤200), and covers downloaded with concurrency 3.

Remaining limitation: `originalTitle` is stored on catalogue items, but the `Work` table still does
not have a separate `originalTitle` column. This is unchanged from the previous iteration and is
documented rather than masked.

