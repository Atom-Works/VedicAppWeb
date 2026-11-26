package com.telugupanchangam.web.pages

import com.telugupanchangam.engine.core.Language

/** Page labels in both languages, worded as in the Android app's AppStrings. */
class Labels(private val lang: Language) {
    private fun t(en: String, te: String) = if (lang == Language.TELUGU) te else en

    val today get() = t("Today", "ఈరోజు")
    val calendar get() = t("Calendar", "క్యాలెండర్")
    val festivals get() = t("Festivals", "పండుగలు")
    val goodTimes get() = t("Good times", "శుభ సమయాలు")
    val settings get() = t("Settings", "సెట్టింగ్‌లు")
    val location get() = t("Location", "స్థానం")
    val change get() = t("Change", "మార్చండి")
    val tithi get() = t("Tithi", "తిథి")
    val nakshatra get() = t("Nakshatra", "నక్షత్రం")
    val yoga get() = t("Yoga", "యోగం")
    val karana get() = t("Karana", "కరణం")
    val sunrise get() = t("Sunrise", "సూర్యోదయం")
    val sunset get() = t("Sunset", "సూర్యాస్తమయం")
    val moonrise get() = t("Moonrise", "చంద్రోదయం")
    val moonset get() = t("Moonset", "చంద్రాస్తమయం")
    val skyTimes get() = t("Sun & Moon", "ఉదయాస్తమయాలు")
    val dayDetails get() = t("Day details", "రోజు వివరాలు")
    val panchangam get() = t("Panchangam", "పంచాంగం")
    val timings get() = t("Auspicious & inauspicious times", "శుభాశుభ సమయాలు")
    val rahuKalam get() = t("Rahu Kalam", "రాహుకాలం")
    val yamagandam get() = t("Yamagandam", "యమగండం")
    val gulikaKalam get() = t("Gulika Kalam", "గుళిక కాలం")
    val abhijit get() = t("Abhijit Muhurtham", "అభిజిత్ ముహూర్తం")
    val durmuhurtham get() = t("Durmuhurtham", "దుర్ముహూర్తం")
    val varjyam get() = t("Varjyam", "వర్జ్యం")
    val amrutaKalam get() = t("Amrutakalam", "అమృతకాలం")
    val none get() = t("None", "లేదు")
    val date get() = t("Date", "తేదీ")
    val vara get() = t("Vara", "వారం")
    val samvatsara get() = t("Samvatsara", "సంవత్సరం")
    val ayana get() = t("Ayana", "అయనం")
    val ritu get() = t("Ritu", "ఋతువు")
    val masa get() = t("Masa (month)", "మాసం")
    val paksha get() = t("Paksha", "పక్షం")
    val suryaRashi get() = t("Surya Rashi", "సూర్య రాశి")
    val chandraRashi get() = t("Chandra Rashi", "చంద్ర రాశి")
    val from get() = t("from", "నుండి")
    val element get() = t("Element", "అంశం")
    val name get() = t("Name", "పేరు")
    val starts get() = t("Starts", "ప్రారంభం")
    val ends get() = t("Ends", "ముగింపు")
    val time get() = t("Time", "సమయం")
    val festivalsOfDay get() = t("Festivals today", "ఈ రోజు పండుగలు")
    val noFestivals get() = t("No festivals", "పండుగలు లేవు")
    val specialTitle get() = t("Today's special", "ఈరోజు ప్రత్యేకం")
    val deity get() = t("Deity of the day", "ఈరోజు దేవత")
    val vratam get() = t("Vratam / tithi observance", "వ్రతం / తిథి విశేషం")
    val noVratam get() = t("No special vratam today", "ఈరోజు ప్రత్యేక వ్రతం లేదు")
    val avoid get() = t("Avoid starting new work during", "ఈ సమయాల్లో కొత్త పనులు మొదలుపెట్టవద్దు")
    val daan get() = t("Charity (daan) for today", "ఈరోజు దానం")
    val nextSpecial get() = t("Next special days", "రాబోయే ప్రత్యేక రోజులు")
    val inDays get() = t("days", "రోజులు")
    val previousDay get() = t("Previous day", "ముందు రోజు")
    val nextDay get() = t("Next day", "తరువాత రోజు")
    val previousMonth get() = t("Previous month", "ముందు నెల")
    val nextMonth get() = t("Next month", "తరువాత నెల")
    val previousYear get() = t("Previous year", "ముందు సంవత్సరం")
    val nextYear get() = t("Next year", "తరువాత సంవత్సరం")
    val goToToday get() = t("Go to today", "ఈరోజుకు వెళ్ళండి")
    val show get() = t("Show", "చూపించు")
    val dayLabel get() = t("Day (sunrise to sunset)", "పగలు (సూర్యోదయం–సూర్యాస్తమయం)")
    val nightLabel get() = t("Night (sunset to sunrise)", "రాత్రి (సూర్యాస్తమయం–సూర్యోదయం)")
    val gowri get() = t("Gowri", "గౌరీ")
    val choghadiya get() = t("Choghadiya", "చౌఘడియ")
    val hora get() = t("Hora", "హోర")
    val good get() = t("Good", "శుభం")
    val bad get() = t("Avoid", "అశుభం")
    val neutral get() = t("Neutral", "సామాన్యం")
    val now get() = t("Now", "ఇప్పుడు")
    val timingsNote get() = t(
        "Traditional calculations; for important ceremonies consult your priest.",
        "సంప్రదాయ గణనలు; ముఖ్య కార్యాలకు పురోహితుని సలహా తీసుకోండి."
    )
    val searchCity get() = t("Search city", "నగరం వెతకండి")
    val useMyLocation get() = t("Use my current location", "నా ప్రస్తుత స్థానం వాడండి")
    val locationDenied get() = t(
        "Location permission was not granted. Search for a city instead.",
        "స్థాన అనుమతి లభించలేదు. నగరం వెతికి ఎంచుకోండి."
    )
    val noResults get() = t("No results", "ఫలితాలు లేవు")
    val currentLocation get() = t("Current location", "ప్రస్తుత స్థానం")
    val language get() = t("Language", "భాష")
    val method get() = t("Calculation method", "గణన పద్ధతి")
    val suryaSiddhanta get() = t("Surya Siddhanta (traditional, default)", "సూర్య సిద్ధాంతం (సాంప్రదాయ, డిఫాల్ట్)")
    val lahiri get() = t("Drik – Lahiri", "దృక్ – లాహిరి")
    val raman get() = t("Drik – Raman", "దృక్ – రామన్")
    val dayPartsTitle get() = t("Rahu Kalam timing", "రాహుకాల గణన")
    val dayPartsFixed get() = t("Fixed 6 AM – 6 PM clock (as printed calendars)", "స్థిర ఉ.6 – సా.6 గడియారం (ముద్రిత పంచాంగాల్లా)")
    val dayPartsSunrise get() = t("By actual sunrise", "అసలు సూర్యోదయం ఆధారంగా")
    val save get() = t("Save", "భద్రపరచు")
    val saved get() = t("Saved", "భద్రపరచబడింది")
    val polarNote get() = t(
        "The Sun does not rise/set here; 06:00–18:00 is used.",
        "ఈ ప్రాంతంలో సూర్యోదయ/అస్తమయాలు లేవు; 6:00–18:00 ఉపయోగించబడింది."
    )
    val disclaimer get() = t(
        "This app provides traditional calendar information only. It makes no predictions and gives no guarantees. For important ceremonies, please consult your priest.",
        "ఈ యాప్ సంప్రదాయ క్యాలెండర్ సమాచారాన్ని మాత్రమే అందిస్తుంది. ఇది ఎలాంటి జోస్యం, అంచనాలు లేదా హామీలను ఇవ్వదు. ముఖ్యమైన కార్యక్రమాలకు మీ పురోహితుని సలహా తీసుకోండి."
    )
    val dataCredits get() = t(
        "City list: GeoNames (CC BY 4.0). Font: Noto Sans Telugu (SIL OFL).",
        "నగరాల జాబితా: GeoNames (CC BY 4.0). ఫాంట్: Noto Sans Telugu (SIL OFL)."
    )
    val weekdaysShort: List<String>
        get() = if (lang == Language.TELUGU) listOf("ఆది", "సోమ", "మంగళ", "బుధ", "గురు", "శుక్ర", "శని")
        else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
}
