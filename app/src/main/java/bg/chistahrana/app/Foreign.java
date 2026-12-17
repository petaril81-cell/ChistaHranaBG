package bg.chistahrana.app;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Имената на рисковите съставки на езиците, които приложението чете от етикет, за да не зависи оценката от превода:
 * испански, португалски, френски, италиански, румънски, немски, нидерландски, шведски, полски, чешки, словашки,
 * хърватски, словенски, унгарски, турски, македонски и украински. Руските са в Russian.
 */
final class Foreign {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final String SODIUM = "(?: de| di)? (?:s[oó]d\\p{L}+|натрію)";
    private static final String POTASSIUM = "(?: de| di)? (?:pot[aá]s\\p{L}+|draseln\\p{L}*|калію)";
    private static final String CALCIUM = "(?: de| di)? (?:c[aá]lci[oc]o?|calcium|calciu|wapnia|v[aá]penat\\p{L}*|кальцію)";
    private static final String PHOSPHATE = "(?:phosph|fosf|foszf)(?:[aá][at]?[tțţ]|or(?:e[cč]nan|an))\\p{L}*";
    private static final int[] CODES = {249, 250, 252, 251, 171, 102, 104, 110, 122, 124, 129, 220, 223, 951, 338, 450, 451, 452, 339, 340, 341, 200, 202, 211, 322};
    private static final Pattern[] NAMES = compile(
            "(?:nitritos?|nitriti?|nitrites?|azotyn|azotit|dusitan|нітрит)" + POTASSIUM + "|kalium-?nitriet|kalium-?nitrit|k[aá]lium-nitrit|kalijev nitrit|potasyum nitrit|калиум нитрит",
            // Нитрит без посочена сол е почти винаги натриевият.
            "(?<!\\p{L})(?<!(?:potassium|kalijev|potasyum|калиум|kalium|k[aá]lium)[ -])(?:nitritos?|nitriti?|nitrites?|azotyny?|azotit|dusitan\\p{L}*|нітрит\\p{L}*|натриум нитрит)(?!\\p{L}|" + POTASSIUM + ")|natrium-?nitriet|natrium-?nitrit|n[aá]trium-nitrit|natrijev nitrit|sodyum nitrit|nitritp[öo]kelsalz|sel nitrit[ée]|nitritsalt",
            "(?:nitratos?|nitrati?|nitrates?|azotan|azotat|dusi[cč]nan|нітрат)" + POTASSIUM + "|kalium-?nitra[at]t?|k[aá]lium-nitr[aá]t|kalijev nitrat|potasyum nitrat|калиум нитрат|salitre|salpeter|salnitro|salp[êe]tre|saletra",
            "(?:nitratos?|nitrati?|nitrates?|azotan|azotat|dusi[cč]nan|нітрат)" + SODIUM + "|natrium-?nitra[at]t?|n[aá]trium-nitr[aá]t|natrijev nitrat|sodyum nitrat|натриум нитрат",
            "(?:di[oó]xido|dioxyde|bioxyde|dioxid|biossido|diossido|dwutlenek|діоксид)(?: de| di)? (?:titan\\p{L}*|tit[aâ]ni?o|tytanu|титану)|titaa?ndioxid|tit[aá]n-dioxid|oxid titani[cč]it\\p{L}*|titan\\p{L}*v dioksid|titanyum dioksit|титаниум диоксид",
            "tart[ra]{1,2}[zc][iíy]n|tartracin|tartrazyn|yellow 5(?!\\d)",
            "(?:amarillo|amarelo|jaune|giallo|galben)(?: de| di)? (?:quinol|chinolin)\\p{L}*|chinolingelb|chinolinegeel|kinolingult|kinolins[aá]rga|[zżž][oóuł][lłt]\\p{L}* chinolin\\p{L}*|chinolinov\\p{L}* [zž]l\\p{L}*|kinolinsk\\p{L}* (?:[zž]ut|rumen)\\p{L}*|хинолинско жолт\\p{L}*|хіноліновий жовтий|жовтий хіноліновий",
            "amarillo (?:ocaso|anaranjado)|amarelo[- ](?:sol|crep[uú]sculo|p[oô]r do sol)|jaune (?:orang[ée]|soleil)|giallo (?:tramonto|arancio)|galben (?:amurg|apus)|gelborange|zonnegeel|para ?orange|para ?oranje|[zż][oó][lł]\\p{L}* pomara[nń]czow\\p{L}*|[zž]lu[tť] (?:sy|fcf)|жовтий [«\"„]?сонячний захід",
            "[ck]armo[iy]?[sz][iíy]n|karmoazyn|azorr?ub[iíy]n|кармуазин|кармоазин",
            "ponceau|ponso|rojo cochinilla a|cochenillerot a|czerwie[nń] koszenilow\\p{L}* a|rouge cochenille a|rosso cocciniglia a|vermelho (?:de )?cochonilha a|ko[sš]enilov\\p{L}* [cč]erven\\p{L}* a|пунцов",
            "(?<!\\p{L})all?ura(?!\\p{L})|алюра|(?:rojo|rouge|rosso|vermelho|ro[sș]u) allura",
            "(?:di[oó]xido|dioxyde|dioxid|dwutlenek|діоксид)(?: de| di)? (?:azufre|enxofre|soufre|sulf|siarki|сірки)|anh?[iíy]dri\\p{L}* (?:sulf|solf)\\p{L}*|schwefeldioxid|zwaveldioxide|svaveldioxid|oxid si[rř]i[cč]it\\p{L}*|k[eé]n-dioxid|sumporov dioksid|[zž]veplov dioksid|k[uü]k[uü]rt dioksit|сулфур диоксид"
                    + "|(?<!\\p{L}|m[eé]ta|di|pyro|piro|bi)(?:sulfit|sulphit|solfit|szulfit|s[uü]lfit|sulfiet|siarczyn|si[rř]i[cč]itan|сульфіт|сулфит)(?!\\p{L}*[ -](?:ammoni|d['’]ammoni|de amoni|amoni|am[oó]n|амон))",
            "(?:m[eé]ta|di|pyro|piro)(?:bi)?(?:sulfit|sulphit|solfit|szulfit|s[uü]lfit|sulfiet|siarczyn|si[rř]i[cč]itan|сульфіт)|m[eé]tabisulf",
            "as[pz]+a?rt[aá]a?m|aszpart[aá]m",
            "(?:orto|ortho)?(?:phosphors[äa]ure|phosphorique|fosforzuur|fosforsyra|foszforsav)|(?:[aá]cido?|kwas|kyselina|acide) (?:orto|ortho)?(?:fosf[oó]ric|fosforow|fosfore[cč]n|phosphor)\\p{L}*|fosforn\\p{L}* kis\\p{L}*|fosforik asit|фосфорна кислота|ортофосфорна кислота",
            "(?:di|pyro|piro)" + PHOSPHATE + "|дифосфат|пірофосфат",
            "tri(?:pol[yi])?" + PHOSPHATE + "|трифосфат",
            "(?<!tri)pol[yi]" + PHOSPHATE + "|поліфосфат",
            "(?<!\\p{L})" + PHOSPHATE + SODIUM + "|natrium-?" + PHOSPHATE + "|n[aá]trium-" + PHOSPHATE + "|natrijev\\p{L}? " + PHOSPHATE + "|sodyum " + PHOSPHATE + "|фосфат\\p{L}* натрію|натриум фосфат",
            "(?<!\\p{L})" + PHOSPHATE + POTASSIUM + "|kalium-?" + PHOSPHATE + "|k[aá]lium-" + PHOSPHATE + "|kalijev\\p{L}? " + PHOSPHATE + "|potasyum " + PHOSPHATE + "|фосфат\\p{L}* калію|калиум фосфат",
            "(?<!\\p{L})" + PHOSPHATE + CALCIUM + "|[ck]al[cz]ium-?" + PHOSPHATE + "|kalcijev\\p{L}? " + PHOSPHATE + "|kalsiyum " + PHOSPHATE + "|фосфат\\p{L}* кальцію|калциум фосфат",
            "(?:[aá]cido?|kwas|kyselina|acide) (?:s[oó]rb[iío]\\p{L}*)|sorbins[äa]ure|szorbinsav|sorbinsk\\p{L}* kis\\p{L}*|sorbinezuur|sorbinsyra|sorbik asit|сорбінова кислота|сорбинска киселина",
            "(?:sorbatos?|sorbati?|sorbates?|sorbinian|sorban|сорбат)" + POTASSIUM + "|kalium-?sorba[at]t?|k[aá]lium-szorb[aá]t|kalijev sorbat|potasyum sorbat|калиум сорбат",
            "(?:benzoatos?|benzoati?|benzoates?|benzoesan|benzoan|бензоат)" + SODIUM + "|natrium-?benzoa[at]t?|n[aá]trium-benzo[aá]t|natrijev benzoat|sodyum benzoat|натриум бензоат",
            "le[ck][iíy]t[iíy]n|lecyt[iy]n|lezithin|лецитин|лецитін");

    private static final Pattern PALM = Pattern.compile("p[aá]lma(?:\\p{L}*olaj|mag|zs[ií]r)|(?<!\\p{L})palmin[oea]\\p{L}* (?:ulj|mast)\\p{L}*|palmvet|palmolj\\p{L}*|palmiye|палмин\\p{L}* (?:масл|маст)\\p{L}*|пал[ьъ]мов|пал[ьъ]моядр|dend[êe](?!\\p{L})", FLAGS);
    private static final Pattern TRANS = Pattern.compile("parcialmente hidrogenad|teilweise (?:geh[äa]rtet|hydriert)|teilgeh[äa]rtet|cz[eę][sś]ciowo (?:utwardz|uwodorn)|partiellement hydrog[eé]n|parzialmente idrogenat"
            + "|par[tțţ]ial hidrogenat|[cč][aá]ste[cč]n[eě] (?:ztu[zž]|hydrogen)|[cč]iasto[cč]ne (?:stu[zž]|hydrogen)|r[eé]szben hidrog[eé]nezett|djelomi[cč]no hidrogen|delno hidrogen|gedeeltelijk (?:gehard|gehydrogeneerd)"
            + "|delvis h[äa]rda|delvis hydrogener|k[ıi]smen hidrojen|делумно хидроген|частково (?:гідрогеніз|гідрован)", FLAGS);
    private static final Pattern MEAT = Pattern.compile("(?<!\\p{L})(?:carnes?|cerdo|vacuno|ternera|pollo|pavo|tocino|panceta|porco|su[ií]n[oa]s?|frango|bovin[oa]?|toucinho|viandes?|porc|b[oœ]e?uf|veau|poulet|dinde|volaille|lard(?:ons)?"
            + "|maiale|suino|manzo|vitello|tacchino|lardo|vit[aă]|curcan|sl[aă]nin[aă]|speck|rind|pute|huhn|wo[lł]owin\\p{L}*|boczek|kurcz\\p{L}*|indyk\\p{L}*|mi[eę]s[oa]|maso|m[äa]so|slanina|meso|puran\\p{L}*|kalkoen|kipfilet|spek|domuz|dana|s[ıi][gğ][ıi]r|tavuk|hindi|м['’]ясо|шпик|сало)(?!\\p{L})"
            + "|fleisch|wieprz|vep[rř]ov|hov[eě]z|brav[cč]ov|hov[äa]dz|ku[rř]ac|sert[eé]s|marhah[uú]s|csirke|pulyka|svinj(?:sk|etin)|gove[dđj]|pile[cć]|pi[sš][cč]an|varkens|rundvlees|vlees|fl[äa]sk|n[öo]tk[öo]tt|kyckling|k[öo]tt(?!\\p{L})|свинин|ялович|курят|курк(?!ум)|индич|телятин|пилешк", FLAGS);

    private Foreign() { }

    private static Pattern[] compile(String... names) {
        Pattern[] patterns = new Pattern[names.length];
        for (int i = 0; i < names.length; i++) patterns[i] = Pattern.compile(names[i], FLAGS);
        return patterns;
    }

    static void codes(String text, Set<Integer> codes) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].matcher(text).find()) codes.add(CODES[i]);
    }

    static boolean palm(String text) {
        return PALM.matcher(text).find();
    }

    static boolean trans(String text) {
        return TRANS.matcher(text).find();
    }

    static boolean meat(String text) {
        return MEAT.matcher(text).find();
    }
}
