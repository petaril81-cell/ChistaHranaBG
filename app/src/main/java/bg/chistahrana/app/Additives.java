package bg.chistahrana.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Оценка за всяка добавка: r рискова (добавя поне 10 точки вредност), y съмнителна, g без известен проблем при обичайна употреба.
 * Подредбата е на приложението, по становищата на EFSA и IARC и наблюдението NutriNet-Santé; не е официален списък.
 */
final class Additives {
    static final class Entry {
        final String code;
        /** r, y, g или ?, ако добавката не е в списъка. */
        final char level;
        final String name;

        Entry(String code, char level, String name) {
            this.code = code;
            this.level = level;
            this.name = name;
        }
    }

    private static final String[] TABLE = {
            "100 g Куркумин|Curcumin", "101 g Рибофлавин|Riboflavin", "102 r Тартразин|Tartrazine", "104 r Хинолиново жълто|Quinoline yellow",
            "110 r Сънсет жълто|Sunset yellow", "120 y Кармин|Carmine", "122 r Азорубин|Azorubine", "123 y Амарант|Amaranth", "124 r Понсо 4R|Ponceau 4R",
            "127 y Еритрозин|Erythrosine", "129 r Алура червено|Allura red", "131 y Патентно синьо|Patent blue", "132 y Индиготин|Indigotine",
            "133 y Брилянтно синьо|Brilliant blue", "140 g Хлорофили|Chlorophylls", "141 g Медни хлорофили|Copper chlorophylls", "142 y Зелено S|Green S",
            "150a g Обикновен карамел|Plain caramel", "150b y Карамел|Caramel", "150c y Амониев карамел|Ammonia caramel",
            "150d y Сулфитно-амониев карамел|Sulphite ammonia caramel", "150 y Карамел|Caramel", "151 y Брилянтно черно|Brilliant black", "155 y Кафяво HT|Brown HT",
            "160a g Каротини|Carotenes", "160b y Анато|Annatto", "160c g Екстракт от пипер|Paprika extract", "160d g Ликопен|Lycopene", "160 g Каротеноиди|Carotenoids",
            "161b g Лутеин|Lutein", "162 g Червено цвекло|Beetroot red", "163 g Антоциани|Anthocyanins", "170 g Калциев карбонат|Calcium carbonate",
            "171 r Титанов диоксид|Titanium dioxide", "172 y Железни оксиди|Iron oxides", "173 y Алуминий|Aluminium",
            "200 y Сорбинова киселина|Sorbic acid", "202 y Калиев сорбат|Potassium sorbate", "210 y Бензоена киселина|Benzoic acid",
            "211 y Натриев бензоат|Sodium benzoate", "212 y Калиев бензоат|Potassium benzoate", "220 r Серен диоксид|Sulphur dioxide", "221 r Натриев сулфит|Sodium sulphite",
            "222 r Натриев бисулфит|Sodium bisulphite", "223 r Натриев метабисулфит|Sodium metabisulphite", "224 r Калиев метабисулфит|Potassium metabisulphite",
            "226 r Калциев сулфит|Calcium sulphite", "227 r Калциев бисулфит|Calcium bisulphite", "228 r Калиев бисулфит|Potassium bisulphite",
            "249 r Калиев нитрит|Potassium nitrite", "250 r Натриев нитрит|Sodium nitrite", "251 r Натриев нитрат|Sodium nitrate", "252 r Калиев нитрат|Potassium nitrate",
            "260 g Оцетна киселина|Acetic acid", "261 g Калиеви ацетати|Potassium acetates", "262 g Натриеви ацетати|Sodium acetates", "263 g Калциев ацетат|Calcium acetate",
            "270 g Млечна киселина|Lactic acid", "280 g Пропионова киселина|Propionic acid", "281 g Натриев пропионат|Sodium propionate",
            "282 g Калциев пропионат|Calcium propionate", "290 g Въглероден диоксид|Carbon dioxide", "296 g Ябълчена киселина|Malic acid",
            "300 g Аскорбинова киселина (витамин C)|Ascorbic acid (vitamin C)", "301 g Натриев аскорбат|Sodium ascorbate", "304 g Аскорбилпалмитат|Ascorbyl palmitate",
            "306 g Токофероли (витамин E)|Tocopherols (vitamin E)", "307 g Алфа-токоферол|Alpha-tocopherol", "310 y Пропилгалат|Propyl gallate",
            "316 g Натриев ериторбат|Sodium erythorbate", "319 y TBHQ|TBHQ", "320 y BHA|BHA", "321 y BHT|BHT", "322 g Лецитини|Lecithins",
            "325 g Натриев лактат|Sodium lactate", "326 g Калиев лактат|Potassium lactate", "327 g Калциев лактат|Calcium lactate", "330 g Лимонена киселина|Citric acid",
            "331 g Натриеви цитрати|Sodium citrates", "332 g Калиеви цитрати|Potassium citrates", "333 g Калциеви цитрати|Calcium citrates", "334 g Винена киселина|Tartaric acid",
            "338 y Фосфорна киселина|Phosphoric acid", "339 y Натриеви фосфати|Sodium phosphates", "340 y Калиеви фосфати|Potassium phosphates",
            "341 y Калциеви фосфати|Calcium phosphates", "343 y Магнезиеви фосфати|Magnesium phosphates", "385 y ЕДТА|EDTA",
            "400 g Алгинова киселина|Alginic acid", "401 g Натриев алгинат|Sodium alginate", "406 g Агар|Agar", "407 y Карагенан|Carrageenan", "410 g Гума от рожков|Locust bean gum",
            "412 g Гума гуар|Guar gum", "414 g Гума арабика|Gum arabic", "415 g Ксантанова гума|Xanthan gum", "418 g Гелан|Gellan gum",
            "420 y Сорбитол|Sorbitol", "421 y Манитол|Mannitol", "422 g Глицерол|Glycerol", "433 y Полисорбат 80|Polysorbate 80", "435 y Полисорбат 60|Polysorbate 60",
            "440 g Пектини|Pectins", "450 y Дифосфати|Diphosphates", "451 y Трифосфати|Triphosphates", "452 y Полифосфати|Polyphosphates", "460 g Целулоза|Cellulose",
            "461 g Метилцелулоза|Methyl cellulose", "464 g Хидроксипропилметилцелулоза|HPMC", "466 y Карбоксиметилцелулоза|Carboxymethyl cellulose",
            "470 g Соли на мастни киселини|Fatty acid salts", "471 y Моно- и диглицериди|Mono- and diglycerides", "472 y Естери на моноглицериди|Monoglyceride esters",
            "475 y Полиглицеролови естери|Polyglycerol esters", "476 y Полиглицерол полирицинолеат|PGPR", "481 y Натриев стеароиллактилат|Sodium stearoyl lactylate",
            "500 g Натриеви карбонати (сода)|Sodium carbonates", "501 g Калиеви карбонати|Potassium carbonates", "503 g Амониеви карбонати|Ammonium carbonates",
            "504 g Магнезиеви карбонати|Magnesium carbonates", "508 g Калиев хлорид|Potassium chloride", "509 g Калциев хлорид|Calcium chloride",
            "516 g Калциев сулфат|Calcium sulphate", "524 g Натриев хидроксид|Sodium hydroxide", "535 g Натриев фероцианид|Sodium ferrocyanide",
            "536 g Калиев фероцианид|Potassium ferrocyanide", "551 y Силициев диоксид|Silicon dioxide", "575 g Глюконо-делта-лактон|Glucono delta-lactone",
            "620 y Глутаминова киселина|Glutamic acid", "621 y Мононатриев глутамат|Monosodium glutamate", "627 g Динатриев гуанилат|Disodium guanylate",
            "631 g Динатриев инозинат|Disodium inosinate", "635 g Динатриеви рибонуклеотиди|Disodium ribonucleotides", "901 g Пчелен восък|Beeswax",
            "903 g Карнаубски восък|Carnauba wax", "904 g Шеллак|Shellac", "920 g L-цистеин|L-cysteine", "938 g Аргон|Argon", "941 g Азот|Nitrogen",
            "950 y Ацесулфам K|Acesulfame K", "951 y Аспартам|Aspartame", "952 y Цикламати|Cyclamates", "953 y Изомалт|Isomalt", "954 y Захарин|Saccharin",
            "955 y Сукралоза|Sucralose", "960 y Стевиолови гликозиди|Steviol glycosides", "962 y Аспартам-ацесулфам|Aspartame-acesulfame", "965 y Малтитол|Maltitol",
            "966 y Лактитол|Lactitol", "967 y Ксилитол|Xylitol", "968 y Еритритол|Erythritol", "153 y Растителен въглен|Vegetable carbon", "160e g Бета-апо-8'-каротенал|Beta-apo-8'-carotenal", "161g y Кантаксантин|Canthaxanthin",
            "174 y Сребро|Silver", "175 g Злато|Gold", "180 y Литолрубин BK|Litholrubine BK", "213 y Калциев бензоат|Calcium benzoate",
            "214 y Етил-p-хидроксибензоат|Ethyl p-hydroxybenzoate", "215 y Натриев етил-p-хидроксибензоат|Sodium ethyl p-hydroxybenzoate",
            "218 y Метил-p-хидроксибензоат|Methyl p-hydroxybenzoate", "219 y Натриев метил-p-хидроксибензоат|Sodium methyl p-hydroxybenzoate",
            "234 g Низин|Nisin", "235 y Натамицин|Natamycin", "239 y Хексаметилентетрамин|Hexamethylene tetramine", "242 y Диметилдикарбонат|Dimethyl dicarbonate",
            "243 y Етил лауроил аргинат|Ethyl lauroyl arginate", "283 g Калиев пропионат|Potassium propionate", "284 y Борна киселина|Boric acid",
            "285 y Натриев тетраборат|Sodium tetraborate", "297 g Фумарова киселина|Fumaric acid", "302 g Калциев аскорбат|Calcium ascorbate",
            "308 g Гама-токоферол|Gamma-tocopherol", "309 g Делта-токоферол|Delta-tocopherol", "315 g Ериторбинова киселина|Erythorbic acid",
            "335 g Натриеви тартарати|Sodium tartrates", "336 g Калиеви тартарати|Potassium tartrates", "337 g Натриево-калиев тартарат|Sodium potassium tartrate",
            "350 g Натриеви малати|Sodium malates", "351 g Калиев малат|Potassium malate", "352 g Калциеви малати|Calcium malates",
            "353 g Метавинена киселина|Metatartaric acid", "354 g Калциев тартарат|Calcium tartrate", "355 g Адипинова киселина|Adipic acid",
            "356 g Натриеви адипати|Sodium adipates", "357 g Калиеви адипати|Potassium adipates", "363 g Янтарна киселина|Succinic acid",
            "380 g Триамониев цитрат|Triammonium citrate", "392 g Екстракти от розмарин|Rosemary extracts", "402 g Калиев алгинат|Potassium alginate",
            "403 g Амониев алгинат|Ammonium alginate", "404 g Калциев алгинат|Calcium alginate", "405 g Пропиленгликол алгинат|Propylene glycol alginate",
            "413 g Трагакант|Tragacanth", "416 g Гума карая|Karaya gum", "417 g Гума тара|Tara gum", "423 g Модифицирана гума арабика|Octenyl succinic acid modified gum arabic",
            "425 g Конжак|Konjac", "426 g Соева хемицелулоза|Soybean hemicellulose", "427 g Гума касия|Cassia gum", "428 g Желатин|Gelatine",
            "441 g Желатин|Gelatine", "431 y Полиоксиетилен стеарат|Polyoxyethylene stearate", "432 y Полисорбат 20|Polysorbate 20",
            "434 y Полисорбат 40|Polysorbate 40", "436 y Полисорбат 65|Polysorbate 65", "442 g Амониеви фосфатиди|Ammonium phosphatides",
            "444 y Захарозен ацетат изобутират|Sucrose acetate isobutyrate", "445 y Глицеролови естери на смоли|Glycerol esters of wood rosins",
            "459 g Бета-циклодекстрин|Beta-cyclodextrin", "462 g Етилцелулоза|Ethyl cellulose", "463 g Хидроксипропилцелулоза|Hydroxypropyl cellulose",
            "465 g Етилметилцелулоза|Ethyl methyl cellulose", "468 y Кроскармелоза|Croscarmellose", "469 y Хидролизирана карбоксиметилцелулоза|Hydrolysed carboxymethyl cellulose",
            "473 y Захарозни естери на мастни киселини|Sucrose esters of fatty acids", "474 y Захароглицериди|Sucroglycerides",
            "477 y Пропиленгликолови естери|Propylene glycol esters", "482 y Калциев стеароиллактилат|Calcium stearoyl lactylate",
            "483 y Стеарилтартарат|Stearyl tartrate", "491 y Сорбитан моностеарат|Sorbitan monostearate", "492 y Сорбитан тристеарат|Sorbitan tristearate",
            "493 y Сорбитан монолаурат|Sorbitan monolaurate", "494 y Сорбитан моноолеат|Sorbitan monooleate", "495 y Сорбитан монопалмитат|Sorbitan monopalmitate",
            "507 g Солна киселина|Hydrochloric acid", "511 g Магнезиев хлорид|Magnesium chloride", "512 y Калаен хлорид|Stannous chloride",
            "513 g Сярна киселина|Sulphuric acid", "514 g Натриеви сулфати|Sodium sulphates", "515 g Калиеви сулфати|Potassium sulphates",
            "517 g Амониев сулфат|Ammonium sulphate", "520 y Алуминиев сулфат|Aluminium sulphate", "521 y Алуминиево-натриев сулфат|Aluminium sodium sulphate",
            "522 y Алуминиево-калиев сулфат|Aluminium potassium sulphate", "523 y Алуминиево-амониев сулфат|Aluminium ammonium sulphate",
            "525 g Калиев хидроксид|Potassium hydroxide", "526 g Калциев хидроксид|Calcium hydroxide", "527 g Амониев хидроксид|Ammonium hydroxide",
            "528 g Магнезиев хидроксид|Magnesium hydroxide", "529 g Калциев оксид|Calcium oxide", "530 g Магнезиев оксид|Magnesium oxide",
            "538 g Калциев фероцианид|Calcium ferrocyanide", "541 y Натриево-алуминиев фосфат|Sodium aluminium phosphate", "552 y Калциев силикат|Calcium silicate",
            "553 y Магнезиеви силикати, талк|Magnesium silicates, talc", "554 y Натриево-алуминиев силикат|Sodium aluminium silicate",
            "555 y Калиево-алуминиев силикат|Potassium aluminium silicate", "556 y Калциево-алуминиев силикат|Calcium aluminium silicate",
            "558 y Бентонит|Bentonite", "559 y Каолин|Aluminium silicate (kaolin)", "570 g Мастни киселини|Fatty acids", "574 g Глюконова киселина|Gluconic acid",
            "576 g Натриев глюконат|Sodium gluconate", "577 g Калиев глюконат|Potassium gluconate", "578 g Калциев глюконат|Calcium gluconate",
            "579 g Железен глюконат|Ferrous gluconate", "585 g Железен лактат|Ferrous lactate", "586 y 4-хексилрезорцинол|4-Hexylresorcinol",
            "622 y Калиев глутамат|Monopotassium glutamate", "623 y Калциев диглутамат|Calcium diglutamate", "624 y Амониев глутамат|Monoammonium glutamate",
            "625 y Магнезиев диглутамат|Magnesium diglutamate", "626 g Гуанилова киселина|Guanylic acid", "628 g Дикалиев гуанилат|Dipotassium guanylate",
            "629 g Калциев гуанилат|Calcium guanylate", "630 g Инозинова киселина|Inosinic acid", "632 g Дикалиев инозинат|Dipotassium inosinate",
            "633 g Калциев инозинат|Calcium inosinate", "634 g Калциеви рибонуклеотиди|Calcium ribonucleotides", "640 g Глицин|Glycine",
            "650 g Цинков ацетат|Zinc acetate", "900 y Диметилполисилоксан|Dimethyl polysiloxane", "902 g Канделилов восък|Candelilla wax",
            "905 y Микрокристален восък|Microcrystalline wax", "907 y Хидрогениран поли-1-децен|Hydrogenated poly-1-decene",
            "914 y Окислен полиетиленов восък|Oxidised polyethylene wax", "927 g Карбамид|Carbamide", "939 g Хелий|Helium", "942 g Двуазотен оксид|Nitrous oxide",
            "943 g Бутан, изобутан|Butane, isobutane", "944 g Пропан|Propane", "948 g Кислород|Oxygen", "949 g Водород|Hydrogen",
            "957 g Тауматин|Thaumatin", "959 y Неохесперидин DC|Neohesperidine DC", "961 y Неотам|Neotame", "964 y Полиглицитолов сироп|Polyglycitol syrup",
            "969 y Адвантам|Advantame", "999 y Екстракт от квилая|Quillaia extract", "1100 g Амилаза|Amylase", "1101 g Протеази|Proteases",
            "1102 g Глюкозооксидаза|Glucose oxidase", "1103 g Инвертаза|Invertase", "1104 g Липази|Lipases", "1105 g Лизозим|Lysozyme",
            "1200 g Полидекстроза|Polydextrose", "1201 y Поливинилпиролидон|Polyvinylpyrrolidone", "1202 y Поливинилполипиролидон|Polyvinylpolypyrrolidone",
            "1203 y Поливинилов алкохол|Polyvinyl alcohol", "1204 g Пулулан|Pullulan", "1205 y Метакрилатен кополимер|Basic methacrylate copolymer",
            "1206 y Неутрален метакрилатен кополимер|Neutral methacrylate copolymer", "1207 y Анионен метакрилатен кополимер|Anionic methacrylate copolymer",
            "1208 y Поливинилпиролидон-винилацетат кополимер|PVP-vinyl acetate copolymer", "1209 y Поливинилов алкохол-полиетиленгликол кополимер|PVA-PEG graft copolymer",
            "1410 g Модифицирано нишесте|Modified starch", "1413 g Модифицирано нишесте|Modified starch", "1440 g Модифицирано нишесте|Modified starch",
            "1451 g Модифицирано нишесте|Modified starch", "1452 g Модифицирано нишесте|Modified starch", "1505 g Триетилцитрат|Triethyl citrate",
            "1517 g Глицерилдиацетат|Glyceryl diacetate", "1518 g Глицерилтриацетат|Glyceryl triacetate", "1519 y Бензилов алкохол|Benzyl alcohol",
            "1520 y Пропиленгликол|Propylene glycol", "1521 y Полиетиленгликол|Polyethylene glycol",
            "103 y Алканет|Alkanet", "105 y Бързо жълто AB|Fast yellow AB", "107 y Жълто 2G|Yellow 2G", "111 y Оранжево GGN|Orange GGN",
            "121 y Цитрусово червено 2|Citrus red 2", "125 y Понсо SX|Ponceau SX", "128 y Червено 2G|Red 2G", "143 y Бързо зелено FCF|Fast green FCF",
            "152 y Черно 7984|Black 7984", "154 y Кафяво FK|Brown FK", "161a y Флавоксантин|Flavoxanthin", "161c g Криптоксантин|Cryptoxanthin",
            "161d g Рубиксантин|Rubixanthin", "161e g Виолаксантин|Violaxanthin", "161f g Родоксантин|Rhodoxanthin", "164 g Шафран|Saffron",
            "165 g Синьо от гардения|Gardenia blue", "166 g Сандалово дърво|Sandalwood", "181 g Танини|Tannins", "182 y Орсеин|Orchil",
            "209 y Хептилпарабен|Heptyl p-hydroxybenzoate", "216 y Пропилпарабен|Propyl p-hydroxybenzoate", "217 y Натриев пропилпарабен|Sodium propyl p-hydroxybenzoate",
            "225 r Калиев сулфит|Potassium sulphite", "230 y Бифенил|Biphenyl", "231 y Ортофенилфенол|Orthophenyl phenol", "232 y Натриев ортофенилфенол|Sodium orthophenyl phenol",
            "233 y Тиабендазол|Thiabendazole", "236 y Мравчена киселина|Formic acid", "237 y Натриев формиат|Sodium formate",
            "238 y Калциев формиат|Calcium formate", "240 y Формалдехид|Formaldehyde", "241 g Гваякова смола|Gum guaiac", "264 g Амониев ацетат|Ammonium acetate",
            "265 y Дехидрооцетна киселина|Dehydroacetic acid", "266 y Натриев дехидроацетат|Sodium dehydroacetate", "303 g Калиев аскорбат|Potassium ascorbate",
            "305 g Аскорбилстеарат|Ascorbyl stearate", "311 y Октилгалат|Octyl gallate", "312 y Додецилгалат|Dodecyl gallate",
            "314 g Гваякова смола|Guaiac resin", "317 g Калиев ериторбат|Potassium erythorbate", "318 g Калциев ериторбат|Calcium erythorbate",
            "323 y Аноксомер|Anoxomer", "324 y Етоксихин|Ethoxyquin", "328 g Амониев лактат|Ammonium lactate", "329 g Магнезиев лактат|Magnesium lactate",
            "342 y Амониеви фосфати|Ammonium phosphates", "344 g Лецитин цитрат|Lecithin citrate", "345 g Магнезиев цитрат|Magnesium citrate",
            "349 g Амониев малат|Ammonium malate", "359 g Амониев адипат|Ammonium adipate", "365 g Натриев фумарат|Sodium fumarate",
            "366 g Калиев фумарат|Potassium fumarate", "367 g Калциев фумарат|Calcium fumarate", "368 g Амониев фумарат|Ammonium fumarate",
            "370 g Хептонолактон|Heptonolactone", "375 g Ниацин|Niacin", "381 g Железно-амониев цитрат|Ferric ammonium citrate",
            "383 g Калциев глицерофосфат|Calcium glycerophosphate", "384 y Изопропилцитрати|Isopropyl citrates", "386 y Динатриев ЕДТА|Disodium EDTA",
            "387 y Оксистеарин|Oxystearin", "388 y Тиодипропионова киселина|Thiodipropionic acid", "389 y Дилаурилтиодипропионат|Dilauryl thiodipropionate",
            "390 y Дистеарилтиодипропионат|Distearyl thiodipropionate", "391 g Фитинова киселина|Phytic acid", "399 g Калциев лактобионат|Calcium lactobionate",
            "408 g Глюкан от мая|Yeast glycan", "409 g Арабиногалактан|Arabinogalactan", "411 g Овесена гума|Oat gum", "419 g Гума гати|Gum ghatti",
            "424 g Кърдлан|Curdlan", "429 g Пептони|Peptones", "430 y Полиоксиетилен (8) стеарат|Polyoxyethylene (8) stearate",
            "443 y Бромирано растително масло|Brominated vegetable oil", "446 y Сукцистеарин|Succistearin", "457 g Алфа-циклодекстрин|Alpha-cyclodextrin",
            "458 g Гама-циклодекстрин|Gamma-cyclodextrin", "467 g Етилхидроксиетилцелулоза|Ethyl hydroxyethyl cellulose", "478 y Лактилирани естери на мастни киселини|Lactylated fatty acid esters",
            "479 y Термично окислено соево масло|Thermally oxidised soya bean oil", "480 y Диоктил натриев сулфосукцинат|Dioctyl sodium sulphosuccinate",
            "484 y Стеарилцитрат|Stearyl citrate", "485 y Натриев стеароилфумарат|Sodium stearoyl fumarate", "486 y Калциев стеароилфумарат|Calcium stearoyl fumarate",
            "487 y Натриев лаурилсулфат|Sodium lauryl sulphate", "488 y Етоксилирани моно- и диглицериди|Ethoxylated mono- and diglycerides",
            "489 y Естер на метилглюкозид и кокосово масло|Methyl glucoside-coconut oil ester", "496 y Сорбитан триолеат|Sorbitan trioleate",
            "505 g Железен карбонат|Ferrous carbonate", "510 g Амониев хлорид|Ammonium chloride", "518 g Магнезиев сулфат|Magnesium sulphate",
            "519 y Меден сулфат|Cupric sulphate", "537 y Железен хексацианоманганат|Ferrous hexacyanomanganate", "539 g Натриев тиосулфат|Sodium thiosulphate",
            "540 y Дикалциев дифосфат|Dicalcium diphosphate", "542 y Костен фосфат|Bone phosphate", "543 y Калциево-натриев полифосфат|Calcium sodium polyphosphate",
            "544 y Калциеви полифосфати|Calcium polyphosphates", "545 y Амониеви полифосфати|Ammonium polyphosphates", "550 y Натриев силикат|Sodium silicate",
            "557 y Цинков силикат|Zinc silicate", "560 y Калиев силикат|Potassium silicate", "580 g Магнезиев глюконат|Magnesium gluconate",
            "636 g Малтол|Maltol", "637 g Етилмалтол|Ethyl maltol", "641 g L-левцин|L-leucine", "642 g Лизин хидрохлорид|Lysine hydrochloride",
            "906 g Бензоинова смола|Gum benzoin", "908 g Восък от оризови трици|Rice bran wax", "910 g Восъчни естери|Wax esters",
            "911 g Метилови естери на мастни киселини|Methyl esters of fatty acids", "913 g Ланолин|Lanolin", "915 y Естери на колофон|Esters of colophony",
            "916 g Калциев йодат|Calcium iodate", "917 g Калиев йодат|Potassium iodate", "918 y Азотни оксиди|Nitrogen oxides",
            "919 y Нитрозилхлорид|Nitrosyl chloride", "922 y Калиев персулфат|Potassium persulphate", "923 y Амониев персулфат|Ammonium persulphate",
            "924 y Калиев бромат|Potassium bromate", "925 y Хлор|Chlorine", "926 y Хлорен диоксид|Chlorine dioxide", "928 y Бензоил пероксид|Benzoyl peroxide",
            "929 y Ацетон пероксид|Acetone peroxide", "930 y Калциев пероксид|Calcium peroxide", "940 y Дихлордифлуорометан|Dichlorodifluoromethane",
            "946 y Октафлуороциклобутан|Octafluorocyclobutane", "956 y Алитам|Alitame", "958 g Глициризин|Glycyrrhizin", "1000 g Холева киселина|Cholic acid",
            "1001 g Холинови соли|Choline salts", "1400 g Декстрини|Dextrins", "1401 g Модифицирано нишесте|Modified starch",
            "1402 g Модифицирано нишесте|Modified starch", "1403 g Избелено нишесте|Bleached starch", "1405 g Модифицирано нишесте|Modified starch",
            "1411 g Модифицирано нишесте|Modified starch", "1421 g Модифицирано нишесте|Modified starch", "1423 g Модифицирано нишесте|Modified starch",
            "1443 g Модифицирано нишесте|Modified starch", "1503 y Рициново масло|Castor oil", "1504 g Етилацетат|Ethyl acetate",
            "1510 g Етанол|Ethanol", "1516 g Глицерилмоноацетат|Glyceryl monoacetate", "1522 y Калциев лигносулфонат|Calcium lignosulphonate",
            "1442 g Модифицирано нишесте|Modified starch",
            "1404 g Модифицирано нишесте|Modified starch", "1412 g Модифицирано нишесте|Modified starch", "1414 g Модифицирано нишесте|Modified starch",
            "1420 g Модифицирано нишесте|Modified starch", "1422 g Модифицирано нишесте|Modified starch", "1450 g Модифицирано нишесте|Modified starch"};
    private static final Map<String, String> BY_CODE = new HashMap<>();
    static {
        for (String line : TABLE) BY_CODE.put(line.substring(0, line.indexOf(' ')), line.substring(line.indexOf(' ') + 1));
    }
    /** Е-номер с буква накрая, напр. E150d или Е472е. */
    private static final Pattern LETTER = Pattern.compile("(?<![\\p{L}\\d])[eе]\\s?-?\\s?(\\d{3,4})\\s?([a-eавсде])(?![\\p{L}\\d])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private Additives() { }

    /** Добавките в продукта: първо рисковите, после съмнителните и останалите. */
    static List<Entry> find(List<String> tags, String ingredients) {
        TreeSet<Integer> numbers = LabelText.codes(ingredients);
        Map<Integer, String> letters = new HashMap<>();
        Matcher tag = Pattern.compile("en:e(\\d{3,4})([a-e]?)").matcher(tags.toString());
        while (tag.find()) {
            numbers.add(Integer.parseInt(tag.group(1)));
            if (!tag.group(2).isEmpty()) letters.put(Integer.parseInt(tag.group(1)), tag.group(2));
        }
        Matcher letter = LETTER.matcher(LabelText.positive(ingredients));
        while (letter.find()) {
            int i = "авсде".indexOf(letter.group(2).toLowerCase(Locale.ROOT));
            letters.put(Integer.parseInt(letter.group(1)), i < 0 ? letter.group(2).toLowerCase(Locale.ROOT) : "abcde".substring(i, i + 1));
        }
        Map<String, Entry> sorted = new TreeMap<>();
        for (int number : numbers) {
            String code = letters.containsKey(number) ? number + letters.get(number) : String.valueOf(number);
            String line = BY_CODE.containsKey(code) ? BY_CODE.get(code) : BY_CODE.get(String.valueOf(number));
            char level = line == null ? '?' : line.charAt(0);
            String name = line == null ? "" : line.substring(2).split("\\|")[Lang.bulgarian() ? 0 : 1];
            sorted.put("ryg?".indexOf(level) + String.format(Locale.ROOT, "%04d", number), new Entry("E" + code, level, name));
        }
        return new ArrayList<>(sorted.values());
    }
}
