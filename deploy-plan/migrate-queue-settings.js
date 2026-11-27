// Міграція налаштувань черги для бази Чернівців (mednean_cv).
// Запуск (спершу ОБОВ'ЯЗКОВО пробний):
//   mongosh mednean_cv --eval "var DRY_RUN=true"  --file migrate-queue-settings.js
//   mongosh mednean_cv --eval "var DRY_RUN=false" --file migrate-queue-settings.js
// Скрипт ідемпотентний: повторний запуск нічого не змінює. Процедури шукаються за номером (_id)
// і перевіряються за назвою; якщо назва не збігається — процедура пропускається.
//
// ПОРІВНЯННЯ «СТАРА / НОВА» (рішення 27.11): скрипт не змінює нічого, що читає оригінальна (стара) логіка.
// Тому за замовчуванням PLACES=false і ZONED=false, а лікарям нові процедури пишуться в окреме поле
// newQueueProcedureIds, яке бачить лише нова логіка. Решта полів (час, правила, обладнання, статус,
// «Автоматичний диспетчер») діє тільки коли в налаштуваннях обрано «Логіка черги: Нова».

var CFG = {
  DRY_RUN:        (typeof DRY_RUN === 'undefined') ? true : DRY_RUN,  // true = лише показати, що зміниться
  TIMING:         true,   // хвилини на ділянку / тривалість / підготовка (нові поля)
  RULES:          true,   // правила черговості в картці процедури (нові поля + інтервал днів)
  EQUIPMENT:      true,   // спільні апарати, УЗ біля електро, двоканальний електро (нові поля)
  PLACES:         (typeof PLACES === 'undefined') ? false : PLACES,   // кількість місць (number) за таблицею клініки — ВИМКНЕНО: стара логіка теж рахує місця за number
  ZONED:          (typeof ZONED === 'undefined') ? false : ZONED,     // ВИМКНЕНО на час порівняння (впливає на ціну і в старій логіці). «Зональна» за рішенням клініки 20.11: Мануальна, Ручна розробка, Текар, HiTop, Пресотерапія — НЕ зональні (ціна за сеанс)
  CABINET:        (typeof CABINET === 'undefined') ? false : CABINET, // номер кабінету
  PRICES:         (typeof PRICES === 'undefined') ? false : PRICES,   // ціни з прайсу — вимкнено, на сервері вже є реальні
  AUTO_DISPATCH:  (typeof AUTO_DISPATCH === 'undefined') ? true : AUTO_DISPATCH, // увімкнути «Автоматичний диспетчер»
  INDEX:          true,   // індекс talon{patientId,date} для швидкого диспетчера
  STATUS:         true,   // статус «Активна / Неактивна» (8 процедур — неактивні, Лазер і Магнітотерапія — активні)
  DOCTORS:        (typeof DOCTORS === 'undefined') ? true : DOCTORS   // рішення 27.11: Лазер (46) і Магнітотерапію (8) — усім лікарям, які роблять Електро (19), ВІМ (53) або Млс (62); лише для нової логіки (поле newQueueProcedureIds)
};

var DATA = [
 {
  "id": 2,
  "name": "Консультація лікаря",
  "zoned": false,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 5,
  "duration": 5,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 3,
  "name": "Мануальна терапія",
  "zoned": false,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 5,
  "duration": 5,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": true,
  "oneOfGroup": null,
  "price": 1000
 },
 {
  "id": 4,
  "name": "Кріотерапія",
  "zoned": true,
  "number": 3,
  "cabinet": 1,
  "minutesPerZone": 2,
  "duration": 2,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 3,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 200
 },
 {
  "id": 6,
  "name": "Ручна розробка",
  "zoned": false,
  "number": 2,
  "cabinet": 0,
  "minutesPerZone": 15,
  "duration": 15,
  "prepTime": 5,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   9
  ],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 500
 },
 {
  "id": 7,
  "name": "Ультразвук",
  "zoned": true,
  "number": 2,
  "cabinet": 1,
  "minutesPerZone": 6,
  "duration": 6,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 19,
  "capacityLinkThreshold": 2,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": "hilt-млс-узт",
  "price": 200
 },
 {
  "id": 8,
  "name": "Магнітотерапія",
  "zoned": false,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 30,
  "duration": 30,
  "prepTime": 5,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 200
 },
 {
  "id": 9,
  "name": "Ударно-хвильова терапія",
  "zoned": true,
  "number": 3,
  "cabinet": 1,
  "minutesPerZone": 8,
  "duration": 8,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   4
  ],
  "notSameDay": [],
  "days": 3,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 400
 },
 {
  "id": 19,
  "name": "Електро-терапія",
  "zoned": true,
  "number": 4,
  "cabinet": 1,
  "minutesPerZone": 7,
  "duration": 7,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 1,
  "smallUnitMaxZones": 2,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [
   53
  ],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 200
 },
 {
  "id": 26,
  "name": "Пасивна кінезотерапія",
  "zoned": true,
  "number": 2,
  "cabinet": 0,
  "minutesPerZone": 7,
  "duration": 7,
  "prepTime": 5,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   9
  ],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 250
 },
 {
  "id": 31,
  "name": "Механотерапія кульшового суглобу",
  "zoned": true,
  "number": 2,
  "cabinet": 0,
  "minutesPerZone": 25,
  "duration": 25,
  "prepTime": 2,
  "equipmentGroup": "механотерапія-кульш-колін",
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 300
 },
 {
  "id": 32,
  "name": "Механотерапія колінного суглобу",
  "zoned": true,
  "number": 2,
  "cabinet": 0,
  "minutesPerZone": 25,
  "duration": 25,
  "prepTime": 2,
  "equipmentGroup": "механотерапія-кульш-колін",
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 300
 },
 {
  "id": 37,
  "name": "Механізована пасивна кінезотерапія",
  "zoned": true,
  "number": 2,
  "cabinet": 1,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 45,
  "name": "Тапочки",
  "zoned": true,
  "number": 0,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 46,
  "name": "Лазер",
  "zoned": true,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 5,
  "duration": 5,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 200
 },
 {
  "id": 47,
  "name": "Механічний масаж",
  "zoned": false,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 48,
  "name": "Текар терапія",
  "zoned": false,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 40,
  "duration": 40,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 350
 },
 {
  "id": 49,
  "name": "Hilt-лазер",
  "zoned": true,
  "number": 2,
  "cabinet": 1,
  "minutesPerZone": 5,
  "duration": 5,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": "hilt-млс-узт",
  "price": 250
 },
 {
  "id": 53,
  "name": "Високоіндукційний магніт",
  "zoned": true,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 10,
  "duration": 10,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [
   19
  ],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 350
 },
 {
  "id": 55,
  "name": "Витяжка Тритон",
  "zoned": true,
  "number": 2,
  "cabinet": 1,
  "minutesPerZone": 19,
  "duration": 19,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   58,
   59
  ],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 400
 },
 {
  "id": 56,
  "name": "Клітка",
  "zoned": false,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 58,
  "name": "Редкорд",
  "zoned": false,
  "number": 3,
  "cabinet": 0,
  "minutesPerZone": 33,
  "duration": 33,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   9
  ],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 450
 },
 {
  "id": 59,
  "name": "Віброплатформа",
  "zoned": false,
  "number": 3,
  "cabinet": 0,
  "minutesPerZone": 10,
  "duration": 10,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [
   9
  ],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 150
 },
 {
  "id": 60,
  "name": "Механотерапія гомілостопу",
  "zoned": true,
  "number": 1,
  "cabinet": 0,
  "minutesPerZone": 25,
  "duration": 25,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 300
 },
 {
  "id": 61,
  "name": "ПНФ",
  "zoned": false,
  "number": 1,
  "cabinet": 0,
  "minutesPerZone": 45,
  "duration": 45,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 500
 },
 {
  "id": 62,
  "name": "Млс",
  "zoned": true,
  "number": 3,
  "cabinet": 1,
  "minutesPerZone": 10,
  "duration": 10,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": "hilt-млс-узт",
  "price": 200
 },
 {
  "id": 63,
  "name": "Пресотерапія",
  "zoned": false,
  "number": 1,
  "cabinet": 0,
  "minutesPerZone": 25,
  "duration": 25,
  "prepTime": 5,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 300
 },
 {
  "id": 64,
  "name": "HiTop",
  "zoned": false,
  "number": 1,
  "cabinet": 1,
  "minutesPerZone": 26,
  "duration": 26,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 350
 },
 {
  "id": 65,
  "name": "Дрібна моторика",
  "zoned": true,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 66,
  "name": "Механотерапія плеча",
  "zoned": true,
  "number": 1,
  "cabinet": 0,
  "minutesPerZone": 25,
  "duration": 25,
  "prepTime": 2,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": true,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 300
 },
 {
  "id": 67,
  "name": "Механотерапія ліктя",
  "zoned": true,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 68,
  "name": "Вертикалізатор",
  "zoned": true,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 0
 },
 {
  "id": 69,
  "name": "Інструментальна мобілізація",
  "zoned": true,
  "number": 1,
  "cabinet": 3,
  "minutesPerZone": 0,
  "duration": 0,
  "prepTime": 0,
  "equipmentGroup": null,
  "capacityLinkProcedureId": 0,
  "capacityLinkThreshold": 0,
  "smallUnits": 0,
  "smallUnitMaxZones": 0,
  "active": false,
  "mustBeDoneBefore": [],
  "notSameDay": [],
  "days": 0,
  "alwaysLast": false,
  "oneOfGroup": null,
  "price": 200
 }
];

function norm(s) { return String(s || '').toLowerCase().replace(/i/g, 'і').replace('механотерарія', 'механотерапія').replace(/\s+/g, ' ').trim(); }
function same(a, b) { return JSON.stringify(a) === JSON.stringify(b); }

var changed = 0, skipped = 0, diffs = [];
DATA.forEach(function (d) {
  var p = db.procedure.findOne({_id: d.id});
  if (!p) { print('ПРОПУЩЕНО: немає процедури №' + d.id + ' (' + d.name + ')'); skipped++; return; }
  if (norm(p.name) !== norm(d.name)) { print('ПРОПУЩЕНО: №' + d.id + ' називається «' + p.name + '», очікувалось «' + d.name + '»'); skipped++; return; }
  var set = {};
  function want(field, value) { var cur = field.split('.').reduce(function (o, k) { return o == null ? undefined : o[k]; }, p);
    if (!same(cur === undefined ? null : cur, value === undefined ? null : value)) { set[field] = value; diffs.push('  №' + d.id + ' ' + d.name + ': ' + field + ' ' + JSON.stringify(cur) + ' → ' + JSON.stringify(value)); } }
  if (CFG.TIMING) { want('minutesPerZone', d.minutesPerZone); want('duration', d.duration); want('prepTime', d.prepTime); }
  if (CFG.RULES) { want('card.mustBeDoneBefore', d.mustBeDoneBefore); want('card.notSameDay', d.notSameDay); want('card.alwaysLast', d.alwaysLast); want('card.oneOfGroup', d.oneOfGroup); if (d.days > 1) want('card.days', d.days); }
  if (CFG.EQUIPMENT) { want('equipmentGroup', d.equipmentGroup); want('capacityLinkProcedureId', d.capacityLinkProcedureId); want('capacityLinkThreshold', d.capacityLinkThreshold); want('smallUnits', d.smallUnits); want('smallUnitMaxZones', d.smallUnitMaxZones); }
  if (CFG.STATUS) want('active', d.active);
  if (CFG.PLACES) want('number', d.number);
  if (CFG.ZONED) want('zoned', d.zoned);
  if (CFG.CABINET) want('cabinet', d.cabinet);
  if (CFG.PRICES) ['SOCIAL', 'BUSINESS', 'VIP', 'ALL_INCLUSIVE', 'FOREIGN'].forEach(function (k) { want(k, d.price); });
  if (Object.keys(set).length) { changed++; if (!CFG.DRY_RUN) db.procedure.updateOne({_id: d.id}, {$set: set}); }
});

// інформаційно: де значення на сервері відрізняються від таблиці, але вимкнено прапорцями
var info = [];
DATA.forEach(function (d) { var p = db.procedure.findOne({_id: d.id}); if (!p || norm(p.name) !== norm(d.name)) return;
  if (!CFG.ZONED && !!p.zoned !== d.zoned) info.push('  №' + d.id + ' ' + d.name + ': «Зональна» на сервері ' + !!p.zoned + ', у таблиці ' + d.zoned + ' (ціна × ділянки!)');
  if (!CFG.PLACES && p.number !== d.number) info.push('  №' + d.id + ' ' + d.name + ': місць на сервері ' + p.number + ', у таблиці ' + d.number);
  if (!CFG.CABINET && p.cabinet !== d.cabinet) info.push('  №' + d.id + ' ' + d.name + ': кабінет на сервері ' + p.cabinet + ', у таблиці ' + d.cabinet); });

// налаштування «Автоматичний диспетчер»
var s = db.settings.findOne();
if (CFG.AUTO_DISPATCH) {
  if (!s) { diffs.push('  settings: створити запис з autoDispatch=true'); if (!CFG.DRY_RUN) db.settings.insertOne({tax: 0, canteen: 0, extractionItemId: null, salaryItemId: null, autoDispatch: true, _class: 'com.med.model.Settings'}); changed++; }
  else if (s.autoDispatch !== true) { diffs.push('  settings: autoDispatch ' + JSON.stringify(s.autoDispatch) + ' → true'); if (!CFG.DRY_RUN) db.settings.updateOne({_id: s._id}, {$set: {autoDispatch: true}}); changed++; }
}

if (CFG.INDEX) {
  var has = db.talon.getIndexes().some(function (i) { return JSON.stringify(i.key) === JSON.stringify({patientId: 1, date: 1}); });
  if (!has) { diffs.push('  talon: створити індекс {patientId:1, date:1}'); if (!CFG.DRY_RUN) db.talon.createIndex({patientId: 1, date: 1}); changed++; }
}

// лікарі: Лазер і Магнітотерапія — тим, хто робить Електро / ВІМ / Млс (будь-хто вільний з них).
// Пишеться в newQueueProcedureIds: працює лише в новій логіці, процедури лікаря в старій (procedureIds) не змінюються.
if (CFG.DOCTORS) {
  var ADD = [8, 46], FROM = [19, 53, 62];
  var procOk = ADD.every(function (id) { return db.procedure.countDocuments({_id: id}) === 1; });
  if (!procOk) { print('ПРОПУЩЕНО: лікарі — немає процедури №8 або №46'); skipped++; }
  else db.doctor.find({procedureIds: {$in: FROM}}).forEach(function (d) {
    var extra = d.newQueueProcedureIds || [];
    var missing = ADD.filter(function (id) { return d.procedureIds.indexOf(id) < 0 && extra.indexOf(id) < 0; });
    if (!missing.length) return;
    diffs.push('  лікар №' + d._id + ' ' + d.fullName + ': у новій логіці додати процедури ' + missing.join(', '));
    if (!CFG.DRY_RUN) db.doctor.updateOne({_id: d._id}, {$addToSet: {newQueueProcedureIds: {$each: missing}}});
    changed++;
  });
}

print((CFG.DRY_RUN ? 'ПРОБНИЙ ЗАПУСК (нічого не змінено). ' : 'ЗАСТОСОВАНО. ') + 'Записів зі змінами: ' + changed + ', пропущено: ' + skipped);
diffs.forEach(function (x) { print(x); });
if (info.length) { print('Не змінювалось (вимкнено прапорцями), але відрізняється від таблиці:'); info.forEach(function (x) { print(x); }); }
