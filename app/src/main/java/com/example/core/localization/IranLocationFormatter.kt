package com.example.core.localization

import java.util.Locale

/**
 * Resolves WooCommerce & Persian-WooCommerce abbreviated province/state codes
 * (e.g. "ISF", "ESF", "THR", "IR-FRS"), English Iranian city names, and ISO country codes
 * into full readable Persian or English names.
 */
object IranLocationFormatter {
    private data class LocalizedPlace(val fa: String, val en: String)

    // All 31 Iranian provinces mapped from WooCommerce Core, ISO 3166-2:IR,
    // and common Persian WooCommerce plugin abbreviations.
    private val provinceByCode: Map<String, LocalizedPlace> = mapOf(
        // Tehran
        "THR" to LocalizedPlace("تهران", "Tehran"),
        "TEH" to LocalizedPlace("تهران", "Tehran"),
        "TH" to LocalizedPlace("تهران", "Tehran"),
        "23" to LocalizedPlace("تهران", "Tehran"),
        "07" to LocalizedPlace("تهران", "Tehran"),
        // Isfahan
        "ISF" to LocalizedPlace("اصفهان", "Isfahan"),
        "ESF" to LocalizedPlace("اصفهان", "Isfahan"),
        "IS" to LocalizedPlace("اصفهان", "Isfahan"),
        "ES" to LocalizedPlace("اصفهان", "Isfahan"),
        "10" to LocalizedPlace("اصفهان", "Isfahan"),
        "04" to LocalizedPlace("اصفهان", "Isfahan"),
        // Khuzestan
        "KHZ" to LocalizedPlace("خوزستان", "Khuzestan"),
        "KHU" to LocalizedPlace("خوزستان", "Khuzestan"),
        "KZ" to LocalizedPlace("خوزستان", "Khuzestan"),
        "06" to LocalizedPlace("خوزستان", "Khuzestan"),
        // Fars
        "FRS" to LocalizedPlace("فارس", "Fars"),
        "FAR" to LocalizedPlace("فارس", "Fars"),
        "FR" to LocalizedPlace("فارس", "Fars"),
        "07F" to LocalizedPlace("فارس", "Fars"),
        "14" to LocalizedPlace("فارس", "Fars"),
        // Razavi Khorasan
        "RKH" to LocalizedPlace("خراسان رضوی", "Razavi Khorasan"),
        "KHOR" to LocalizedPlace("خراسان رضوی", "Razavi Khorasan"),
        "KHR" to LocalizedPlace("خراسان رضوی", "Razavi Khorasan"),
        "KH" to LocalizedPlace("خراسان رضوی", "Razavi Khorasan"),
        "09" to LocalizedPlace("خراسان رضوی", "Razavi Khorasan"),
        // North Khorasan
        "NKH" to LocalizedPlace("خراسان شمالی", "North Khorasan"),
        "KHN" to LocalizedPlace("خراسان شمالی", "North Khorasan"),
        "28" to LocalizedPlace("خراسان شمالی", "North Khorasan"),
        // South Khorasan
        "SKH" to LocalizedPlace("خراسان جنوبی", "South Khorasan"),
        "KHJ" to LocalizedPlace("خراسان جنوبی", "South Khorasan"),
        "29" to LocalizedPlace("خراسان جنوبی", "South Khorasan"),
        // East Azerbaijan
        "EAZ" to LocalizedPlace("آذربایجان شرقی", "East Azerbaijan"),
        "AZE" to LocalizedPlace("آذربایجان شرقی", "East Azerbaijan"),
        "EA" to LocalizedPlace("آذربایجان شرقی", "East Azerbaijan"),
        "03" to LocalizedPlace("آذربایجان شرقی", "East Azerbaijan"),
        // West Azerbaijan
        "WAZ" to LocalizedPlace("آذربایجان غربی", "West Azerbaijan"),
        "AZW" to LocalizedPlace("آذربایجان غربی", "West Azerbaijan"),
        "WA" to LocalizedPlace("آذربایجان غربی", "West Azerbaijan"),
        "02" to LocalizedPlace("آذربایجان غربی", "West Azerbaijan"),
        // Ardabil
        "ARD" to LocalizedPlace("اردبیل", "Ardabil"),
        "ADL" to LocalizedPlace("اردبیل", "Ardabil"),
        "24" to LocalizedPlace("اردبیل", "Ardabil"),
        // Alborz
        "ABZ" to LocalizedPlace("البرز", "Alborz"),
        "ALB" to LocalizedPlace("البرز", "Alborz"),
        "30" to LocalizedPlace("البرز", "Alborz"),
        // Ilam
        "ILM" to LocalizedPlace("ایلام", "Ilam"),
        "ILA" to LocalizedPlace("ایلام", "Ilam"),
        "16" to LocalizedPlace("ایلام", "Ilam"),
        // Bushehr
        "BHR" to LocalizedPlace("بوشهر", "Bushehr"),
        "BSH" to LocalizedPlace("بوشهر", "Bushehr"),
        "BUS" to LocalizedPlace("بوشهر", "Bushehr"),
        "18" to LocalizedPlace("بوشهر", "Bushehr"),
        // Chaharmahal and Bakhtiari
        "CHB" to LocalizedPlace("چهارمحال و بختیاری", "Chaharmahal and Bakhtiari"),
        "CHM" to LocalizedPlace("چهارمحال و بختیاری", "Chaharmahal and Bakhtiari"),
        "CMB" to LocalizedPlace("چهارمحال و بختیاری", "Chaharmahal and Bakhtiari"),
        "14C" to LocalizedPlace("چهارمحال و بختیاری", "Chaharmahal and Bakhtiari"),
        // Zanjan
        "ZJN" to LocalizedPlace("زنجان", "Zanjan"),
        "ZAN" to LocalizedPlace("زنجان", "Zanjan"),
        "19" to LocalizedPlace("زنجان", "Zanjan"),
        // Semnan
        "SMN" to LocalizedPlace("سمنان", "Semnan"),
        "SEM" to LocalizedPlace("سمنان", "Semnan"),
        "20" to LocalizedPlace("سمنان", "Semnan"),
        // Sistan and Baluchestan
        "SBN" to LocalizedPlace("سیستان و بلوچستان", "Sistan and Baluchestan"),
        "SIB" to LocalizedPlace("سیستان و بلوچستان", "Sistan and Baluchestan"),
        "SB" to LocalizedPlace("سیستان و بلوچستان", "Sistan and Baluchestan"),
        "11" to LocalizedPlace("سیستان و بلوچستان", "Sistan and Baluchestan"),
        // Qazvin
        "QZM" to LocalizedPlace("قزوین", "Qazvin"),
        "QAZ" to LocalizedPlace("قزوین", "Qazvin"),
        "GZN" to LocalizedPlace("قزوین", "Qazvin"),
        "26" to LocalizedPlace("قزوین", "Qazvin"),
        // Qom
        "QHM" to LocalizedPlace("قم", "Qom"),
        "QOM" to LocalizedPlace("قم", "Qom"),
        "25" to LocalizedPlace("قم", "Qom"),
        // Kurdistan
        "KRD" to LocalizedPlace("کردستان", "Kurdistan"),
        "KUR" to LocalizedPlace("کردستان", "Kurdistan"),
        "12" to LocalizedPlace("کردستان", "Kurdistan"),
        // Kerman
        "KRM" to LocalizedPlace("کرمان", "Kerman"),
        "KER" to LocalizedPlace("کرمان", "Kerman"),
        "08" to LocalizedPlace("کرمان", "Kerman"),
        // Kermanshah
        "KRH" to LocalizedPlace("کرمانشاه", "Kermanshah"),
        "KSH" to LocalizedPlace("کرمانشاه", "Kermanshah"),
        "KRS" to LocalizedPlace("کرمانشاه", "Kermanshah"),
        "05" to LocalizedPlace("کرمانشاه", "Kermanshah"),
        // Kohgiluyeh and Boyer-Ahmad
        "KBD" to LocalizedPlace("کهگیلویه و بویراحمد", "Kohgiluyeh and Boyer-Ahmad"),
        "KBG" to LocalizedPlace("کهگیلویه و بویراحمد", "Kohgiluyeh and Boyer-Ahmad"),
        "KB" to LocalizedPlace("کهگیلویه و بویراحمد", "Kohgiluyeh and Boyer-Ahmad"),
        "17" to LocalizedPlace("کهگیلویه و بویراحمد", "Kohgiluyeh and Boyer-Ahmad"),
        // Golestan
        "GLS" to LocalizedPlace("گلستان", "Golestan"),
        "GOL" to LocalizedPlace("گلستان", "Golestan"),
        "27" to LocalizedPlace("گلستان", "Golestan"),
        // Gilan
        "GIL" to LocalizedPlace("گیلان", "Gilan"),
        "GUL" to LocalizedPlace("گیلان", "Gilan"),
        "01" to LocalizedPlace("گیلان", "Gilan"),
        // Lorestan
        "LRS" to LocalizedPlace("لرستان", "Lorestan"),
        "LOR" to LocalizedPlace("لرستان", "Lorestan"),
        "15" to LocalizedPlace("لرستان", "Lorestan"),
        // Mazandaran
        "MZN" to LocalizedPlace("مازندران", "Mazandaran"),
        "MAZ" to LocalizedPlace("مازندران", "Mazandaran"),
        "21" to LocalizedPlace("مازندران", "Mazandaran"),
        // Markazi
        "MKZ" to LocalizedPlace("مرکزی", "Markazi"),
        "MRK" to LocalizedPlace("مرکزی", "Markazi"),
        "MAR" to LocalizedPlace("مرکزی", "Markazi"),
        // Hormozgan
        "HRZ" to LocalizedPlace("هرمزگان", "Hormozgan"),
        "HRM" to LocalizedPlace("هرمزگان", "Hormozgan"),
        "HOR" to LocalizedPlace("هرمزگان", "Hormozgan"),
        "22" to LocalizedPlace("هرمزگان", "Hormozgan"),
        // Hamadan
        "HDN" to LocalizedPlace("همدان", "Hamadan"),
        "HAM" to LocalizedPlace("همدان", "Hamadan"),
        "HMD" to LocalizedPlace("همدان", "Hamadan"),
        "13" to LocalizedPlace("همدان", "Hamadan"),
        // Yazd
        "YZD" to LocalizedPlace("یزد", "Yazd"),
        "YAZ" to LocalizedPlace("یزد", "Yazd"),
    )

    // English full names -> Persian (lowercase keys)
    private val placeNameToFa: Map<String, String> = mapOf(
        "tehran" to "تهران",
        "isfahan" to "اصفهان",
        "esfahan" to "اصفهان",
        "khuzestan" to "خوزستان",
        "fars" to "فارس",
        "razavi khorasan" to "خراسان رضوی",
        "khorasan razavi" to "خراسان رضوی",
        "north khorasan" to "خراسان شمالی",
        "south khorasan" to "خراسان جنوبی",
        "east azerbaijan" to "آذربایجان شرقی",
        "west azerbaijan" to "آذربایجان غربی",
        "ardabil" to "اردبیل",
        "alborz" to "البرز",
        "ilam" to "ایلام",
        "bushehr" to "بوشهر",
        "chaharmahal and bakhtiari" to "چهارمحال و بختیاری",
        "zanjan" to "زنجان",
        "semnan" to "سمنان",
        "sistan and baluchestan" to "سیستان و بلوچستان",
        "qazvin" to "قزوین",
        "qom" to "قم",
        "kurdistan" to "کردستان",
        "kordestan" to "کردستان",
        "kerman" to "کرمان",
        "kermanshah" to "کرمانشاه",
        "kohgiluyeh and boyer-ahmad" to "کهگیلویه و بویراحمد",
        "golestan" to "گلستان",
        "gilan" to "گیلان",
        "guilan" to "گیلان",
        "lorestan" to "لرستان",
        "mazandaran" to "مازندران",
        "markazi" to "مرکزی",
        "hormozgan" to "هرمزگان",
        "hamadan" to "همدان",
        "hamedan" to "همدان",
        "yazd" to "یزد",
        // Major Iranian cities
        "mashhad" to "مشهد",
        "shiraz" to "شیراز",
        "tabriz" to "تبریز",
        "karaj" to "کرج",
        "ahvaz" to "اهواز",
        "ahwaz" to "اهواز",
        "urmia" to "ارومیه",
        "oroumieh" to "ارومیه",
        "rasht" to "رشت",
        "zahedan" to "زاهدان",
        "bandar abbas" to "بندرعباس",
        "bandarabbas" to "بندرعباس",
        "arak" to "اراک",
        "sanandaj" to "سنندج",
        "khorramabad" to "خرم‌آباد",
        "gorgan" to "گرگان",
        "sari" to "ساری",
        "bojnurd" to "بجنورد",
        "bojnourd" to "بجنورد",
        "birjand" to "بیرجند",
        "shahrekord" to "شهرکرد",
        "shahr-e-kord" to "شهرکرد",
        "yasuj" to "یاسوج",
        "yasouj" to "یاسوج",
        "kashan" to "کاشان",
        "najafabad" to "نجف‌آباد",
        "shahin shahr" to "شاهین‌شهر",
        "khomeini shahr" to "خمینی‌شهر",
        "neyshabur" to "نیشابور",
        "nishapur" to "نیشابور",
        "sabzevar" to "سبزوار",
        "babol" to "بابل",
        "babolsar" to "بابلسر",
        "amol" to "آمل",
        "qaem shahr" to "قائم‌شهر",
        "dezful" to "دزفول",
        "abadan" to "آبادان",
        "khorramshahr" to "خرمشهر",
        "maragheh" to "مراغه",
        "khoy" to "خوی",
        "saveh" to "ساوه",
        "malayer" to "ملایر",
        "sirjan" to "سیرجان",
        "rafsanjan" to "رفسنجان",
        "borujerd" to "بروجرد",
        "gonbad" to "گنبد کاووس",
        "gonbad-e kavus" to "گنبد کاووس",
        "eslamshahr" to "اسلامشهر",
        "shahriar" to "شهریار",
        "varamin" to "ورامین",
        "qods" to "قدس",
        "malard" to "ملارد",
        "pakdasht" to "پاکدشت",
        "damavand" to "دماوند",
        "kish" to "کیش",
        "qeshm" to "قشم",
        "chabahar" to "چابهار",
        "mahshahr" to "ماهشهر",
        "shushtar" to "شوشتر",
        "anzali" to "بندر انزلی",
        "bandar anzali" to "بندر انزلی",
        "lahijan" to "لاهیجان",
        "tonekabon" to "تنکابن",
        "chalus" to "چالوس",
        "ramsar" to "رامسر",
        "nowshahr" to "نوشهر",
        "garmsar" to "گرمسار",
        "shahrud" to "شاهرود",
        "damghan" to "دامغان",
        "marvdasht" to "مرودشت",
        "jahrom" to "جهرم",
        "fasa" to "فسا",
        "kazerun" to "کازرون",
        "minab" to "میناب",
        "zabol" to "زابل",
        "miandoab" to "میاندوآب",
        "mahabad" to "مهاباد",
        "bukan" to "بوکان",
        "saqqez" to "سقز",
        "marivan" to "مریوان",
        "baneh" to "بانه",
    )

    private val countryByCode: Map<String, LocalizedPlace> = mapOf(
        "IR" to LocalizedPlace("ایران", "Iran"),
        "IRN" to LocalizedPlace("ایران", "Iran"),
        "IRAN" to LocalizedPlace("ایران", "Iran"),
        "TR" to LocalizedPlace("ترکیه", "Turkey"),
        "AE" to LocalizedPlace("امارات متحده عربی", "United Arab Emirates"),
        "IQ" to LocalizedPlace("عراق", "Iraq"),
        "OM" to LocalizedPlace("عمان", "Oman"),
        "DE" to LocalizedPlace("آلمان", "Germany"),
        "GB" to LocalizedPlace("انگلستان", "United Kingdom"),
        "UK" to LocalizedPlace("انگلستان", "United Kingdom"),
        "US" to LocalizedPlace("ایالات متحده آمریکا", "United States"),
        "CA" to LocalizedPlace("کانادا", "Canada"),
        "FR" to LocalizedPlace("فرانسه", "France"),
        "NL" to LocalizedPlace("هلند", "Netherlands"),
    )

    /**
     * Converts a WooCommerce province/state code (e.g. "ISF", "IR-THR") or English name
     * to a full Persian or English label. Returns the trimmed original value if unknown.
     */
    fun formatState(rawState: String, isFa: Boolean): String {
        val trimmed = rawState.trim()
        if (trimmed.isEmpty()) return ""
        val normalizedCode = trimmed.uppercase(Locale.US)
            .removePrefix("IR-")
            .removePrefix("IR_")
            .trim()
        provinceByCode[normalizedCode]?.let { return if (isFa) it.fa else it.en }
        if (isFa) {
            placeNameToFa[trimmed.lowercase(Locale.US)]?.let { return it }
        }
        return trimmed
    }

    /**
     * Converts an abbreviated city code or English Iranian city name into Persian when [isFa] is true.
     */
    fun formatCity(rawCity: String, isFa: Boolean): String {
        val trimmed = rawCity.trim()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase(Locale.US).removePrefix("IR-").trim()
        if (isFa) {
            placeNameToFa[trimmed.lowercase(Locale.US)]?.let { return it }
            provinceByCode[upper]?.let { return it.fa }
        } else {
            provinceByCode[upper]?.let { return it.en }
        }
        return trimmed
    }

    /**
     * Converts ISO country codes (e.g. "IR") into full localized country names.
     */
    fun formatCountry(rawCountry: String, isFa: Boolean): String {
        val trimmed = rawCountry.trim()
        if (trimmed.isEmpty()) return ""
        val code = trimmed.uppercase(Locale.US)
        countryByCode[code]?.let { return if (isFa) it.fa else it.en }
        return trimmed
    }
}
