package com.example.weather

import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/**
 * App-wide language preferences and translations.
 *
 * The Persian phrases are stable source keys so dynamic messages can be
 * translated as well as fixed labels. Digits remain controlled separately
 * by NumberDisplay.
 */
internal object AppLanguage {
    @Volatile
    var currentLanguage: String = "fa"

    private data class Translation(
        val en: String,
        val ar: String,
        val ckb: String
    ) {
        fun value(language: String): String = when (language) {
            "en" -> en
            "ar" -> ar
            "ckb" -> ckb
            else -> ""
        }
    }

    private val terms = mapOf(
        "تنظیمات واقعی نمایش، واحدها و رفتار برنامه" to Translation(
            "Display, units and app behaviour",
            "إعدادات العرض والوحدات وسلوك التطبيق",
            "ڕێکخستنی پیشاندان، یەکەکان و ڕەفتاری بەرنامە"
        ),
        "مدیریت شهرها" to Translation("Manage cities", "إدارة المدن", "بەڕێوەبردنی شارەکان"),
        "تنظیمات قندیل" to Translation("Qandil settings", "إعدادات قنديل", "ڕێکخستنەکانی قەندیل"),
        "تنظیمات" to Translation("Settings", "الإعدادات", "ڕێکخستنەکان"),
        "بازگشت" to Translation("Back", "رجوع", "گەڕانەوە"),
        "ظاهر و نمایش" to Translation("Appearance & display", "المظهر والعرض", "ڕووکار و پیشاندان"),
        "رنگ‌بندی برنامه" to Translation("App theme", "سمة التطبيق", "ڕەنگی بەرنامە"),
        "آب‌وهوا" to Translation("Weather", "حسب الطقس", "بەپێی کەشوهەوا"),
        "آبی تیره" to Translation("Deep blue", "أزرق داكن", "شینی تاریک"),
        "بنفش" to Translation("Violet", "بنفسجي", "مۆر"),
        "اندازه نوشته‌ها" to Translation("Text size", "حجم النص", "قەبارەی نووسین"),
        "کوچک" to Translation("Small", "صغير", "بچووک"),
        "معمولی" to Translation("Normal", "عادي", "ئاسایی"),
        "بزرگ" to Translation("Large", "كبير", "گەورە"),
        "نمایش اعداد" to Translation("Number style", "شكل الأرقام", "شێوازی ژمارە"),
        "۹۰٪" to Translation("90%", "٩٠٪", "٩٠٪"),
        "۸۰٪" to Translation("80%", "٨٠٪", "٨٠٪"),
        "۷۰٪" to Translation("70%", "٧٠٪", "٧٠٪"),
        "۶۰٪" to Translation("60%", "٦٠٪", "٦٠٪"),
        "۵۰٪" to Translation("50%", "٥٠٪", "٥٠٪"),
        "۴۰٪" to Translation("40%", "٤٠٪", "٤٠٪"),
        "۳۰٪" to Translation("30%", "٣٠٪", "٣٠٪"),
        "فارسی ۱۲۳" to Translation("Persian ۱۲۳", "فارسي ۱۲۳", "فارسی ۱۲۳"),
        "لاتین 123" to Translation("Latin 123", "لاتينية 123", "لاتینی 123"),
        "قالب ساعت" to Translation("Clock format", "تنسيق الساعة", "شێوازی کاتژمێر"),
        "۲۴ ساعته" to Translation("24-hour", "24 ساعة", "٢٤ کاتژمێری"),
        "۱۲ ساعته" to Translation("12-hour", "12 ساعة", "١٢ کاتژمێری"),
        "زبان برنامه" to Translation("App language", "لغة التطبيق", "زمانی بەرنامە"),
        "فارسی" to Translation("Persian", "الفارسية", "فارسی"),
        "کوردی سورانی" to Translation("Sorani Kurdish", "الكردية السورانية", "کوردیی سۆرانی"),
        "English" to Translation("English", "الإنجليزية", "ئینگلیزی"),
        "العربية" to Translation("Arabic", "العربية", "عەرەبی"),
        "واحدهای اندازه‌گیری" to Translation("Measurement units", "وحدات القياس", "یەکەکانی پێوانە"),
        "دما" to Translation("Temperature", "درجة الحرارة", "پلەی گەرمی"),
        "سرعت باد" to Translation("Wind speed", "سرعة الرياح", "خێرایی با"),
        "بارش" to Translation("Precipitation", "الهطول", "بارانبارین"),
        "میلی‌متر" to Translation("Millimetres", "ملليمتر", "مللیمەتر"),
        "اینچ" to Translation("Inches", "بوصة", "ئینچ"),
        "فشار هوا" to Translation("Air pressure", "ضغط الهواء", "فشاری هەوا"),
        "تازه‌سازی اطلاعات" to Translation("Data refresh", "تحديث البيانات", "نوێکردنەوەی زانیاری"),
        "فاصله بررسی خودکار اطلاعات وقتی برنامه باز است" to Translation(
            "Automatic refresh interval while the app is open",
            "الفاصل الزمني للتحديث التلقائي أثناء فتح التطبيق",
            "ماوەی نوێکردنەوەی خۆکار کاتێک بەرنامە کراوەیە"
        ),
        "بازه تازه‌سازی" to Translation("Refresh interval", "فاصل التحديث", "ماوەی نوێکردنەوە"),
        "۵ دقیقه" to Translation("5 minutes", "٥ دقائق", "٥ خولەک"),
        "۱۰ دقیقه" to Translation("10 minutes", "١٠ دقائق", "١٠ خولەک"),
        "۱۵ دقیقه" to Translation("15 minutes", "١٥ دقيقة", "١٥ خولەک"),
        "۳۰ دقیقه" to Translation("30 minutes", "٣٠ دقيقة", "٣٠ خولەک"),
        "تازه‌سازی همین حالا" to Translation("Refresh now", "تحديث الآن", "ئێستا نوێی بکەرەوە"),
        "بارش زنده و پیش‌بینی ۲۴ ساعت" to Translation("Live precipitation · next 24 hours", "الهطول المباشر · الساعات الـ24 القادمة", "بارانبارینی زیندوو · ٢٤ کاتژمێری داهاتوو"),
        "مقدار و احتمال بارش برای ساعت‌های آینده" to Translation("Hourly precipitation amount and probability", "كمية الهطول واحتماله كل ساعة", "بڕ و ئەگەری بارانبارین بۆ کاتژمێرەکانی داهاتوو"),
        "بارش در بازه اخیر" to Translation("Recent interval", "الهطول في الفترة الأخيرة", "بارانبارینی ماوەی دوایی"),
        "بازه اخیر · " to Translation("Recent interval · ", "الفترة الأخيرة · ", "ماوەی دوایی · "),
        "مدت بازه در داده موجود نیست" to Translation("Interval duration unavailable", "مدة الفترة غير متاحة", "ماوەی کاتەکە بەردەست نییە"),
        "مجموع پیش‌بینی ۲۴ ساعت" to Translation("Next 24-hour total", "الإجمالي المتوقع خلال 24 ساعة", "کۆی پێشبینیکراوی ٢٤ کاتژمێر"),
        "مقدار بارش" to Translation("Amount", "كمية الهطول", "بڕی بارانبارین"),
        "احتمال بارش" to Translation("Precipitation chance", "احتمال الهطول", "ئەگەری بارانبارین"),
        "داده‌ها به‌روز هستند" to Translation("Weather data is up to date", "بيانات الطقس محدّثة", "زانیاریی کەشوهەوا نوێیە"),
        "در حال تازه‌سازی اطلاعات…" to Translation("Refreshing weather data…", "جارٍ تحديث بيانات الطقس…", "زانیاریی کەشوهەوا نوێ دەکرێتەوە…"),
        "در حال همگام‌سازی داده‌ها" to Translation("Syncing weather data", "جارٍ مزامنة بيانات الطقس", "زانیاریی کەشوهەوا هاوکات دەکرێتەوە"),
        "داده تازه دریافت نشد؛ نمایش آخرین اطلاعات ذخیره‌شده" to Translation("Couldn't fetch fresh data; showing the latest saved data", "تعذر جلب بيانات جديدة؛ يتم عرض أحدث البيانات المحفوظة", "زانیاریی نوێ وەرنەگیرا؛ دوا زانیاریی پاشەکەوتکراو پیشان دەدرێت"),
        "اتصال برقرار شد؛ در حال دریافت داده‌های تازه…" to Translation("Connection restored; fetching fresh data…", "تم استعادة الاتصال؛ جارٍ جلب بيانات جديدة…", "پەیوەندی گەڕایەوە؛ زانیاریی نوێ وەردەگیرێت…"),
        "هنوز اطلاعاتی دریافت نشده" to Translation("No weather data received yet", "لم يتم استلام بيانات الطقس بعد", "هێشتا هیچ زانیارییەکی کەشوهەوا وەرنەگیراوە"),
        "آفلاین · دریافت داده ممکن نیست" to Translation("Offline · unable to fetch weather", "دون اتصال · تعذر جلب بيانات الطقس", "ئۆفلاین · نەکرا زانیاریی کەشوهەوا وەربگیرێت"),
        "هشدار بارش" to Translation("Rain alerts", "تنبيهات المطر", "ئاگادارکردنەوەی باران"),
        "اعلان بارش" to Translation("Rain notifications", "إشعارات المطر", "ئاگادارکردنەوەی باران"),
        "وقتی احتمال بارش از حد انتخاب‌شده بیشتر شود اعلان دریافت کن" to Translation(
            "Notify me when rain probability exceeds the selected threshold",
            "أرسل إشعاراً عندما يتجاوز احتمال المطر الحد المحدد",
            "کاتێک ئەگەری باران لە سنووری دیاریکراو زیاتر بوو ئاگادارم بکەرەوە"
        ),
        "حداقل احتمال بارش" to Translation("Minimum rain probability", "الحد الأدنى لاحتمال المطر", "کەمترین ئەگەری باران"),
        "اعلان‌های پس‌زمینه ممکن است به‌دلیل محدودیت‌های باتری اندروید با کمی تأخیر ارسال شوند." to Translation(
            "Background alerts may be delayed by Android battery restrictions.",
            "قد تتأخر إشعارات الخلفية بسبب قيود البطارية في Android.",
            "ئاگادارکردنەوەکانی پاشبنەما لەوانەیە بەهۆی سنووردارکردنی باتریی ئەندرۆید دوا بکەون"
        ),
        "چیدمان صفحه اصلی" to Translation("Home screen layout", "تخطيط الشاشة الرئيسية", "ڕێکخستنی شاشەی سەرەکی"),
        "فقط بخش‌های اصلی موردنیازت را فعال نگه دار." to Translation(
            "Keep only the sections you need enabled.",
            "أبقِ الأقسام التي تحتاجها فقط مفعّلة.",
            "تەنها ئەو بەشانە چالاک بهێڵەوە کە پێویستتن"
        ),
        "پیش‌بینی روزهای آینده" to Translation("Upcoming days", "توقعات الأيام القادمة", "پێشبینی ڕۆژانی داهاتوو"),
        "نمایش پیش‌بینی هفتگی" to Translation("Show weekly forecast", "عرض التوقعات الأسبوعية", "پێشبینی هەفتانە پیشان بدە"),
        "اطلاعات تکمیلی هوا" to Translation("Weather details", "تفاصيل الطقس", "وردەکارییەکانی کەشوهەوا"),
        "نمایش رطوبت، باد، فشار و شاخص‌های هوا" to Translation(
            "Show humidity, wind, pressure and air indicators",
            "عرض الرطوبة والرياح والضغط ومؤشرات الهواء",
            "شێ و با و فشار و پێوەرەکانی هەوا پیشان بدە"
        ),
        "پیش‌بینی ساعتی" to Translation("Hourly forecast", "التوقعات بالساعة", "پێشبینی کاتژمێری"),
        "نمایش نوار ۲۴ ساعت آینده" to Translation("Show the next 24 hours", "عرض الساعات الـ24 القادمة", "٢٤ کاتژمێری داهاتوو پیشان بدە"),
        "نمودار دمای ۲۴ ساعت" to Translation("24-hour temperature chart", "مخطط الحرارة لـ24 ساعة", "هێڵکاری پلەی گەرمیی ٢٤ کاتژمێر"),
        "نمایش روند تغییرات دما" to Translation("Show temperature trend", "عرض تغيرات الحرارة", "گۆڕانی پلەی گەرمی پیشان بدە"),
        "نمودار بارش ۲۴ ساعت" to Translation("24-hour precipitation chart", "مخطط الهطول لـ24 ساعة", "هێڵکاری بارانبارینی ٢٤ کاتژمێر"),
        "نمایش مقدار بارش در ساعت‌های آینده" to Translation("Show upcoming hourly precipitation", "عرض الهطول المتوقع كل ساعة", "بڕی بارانبارینی کاتژمێری پیشان بدە"),
        "مسیر طلوع و غروب" to Translation("Sun path", "مسار الشمس", "ڕێڕەوی خۆر"),
        "نمایش جایگاه فعلی خورشید روی مسیر روز" to Translation("Show the sun's current position along its daily path", "عرض موقع الشمس الحالي على مسارها اليومي", "شوێنی ئێستای خۆر لەسەر ڕێڕەوی ڕۆژانە پیشان بدە"),
        "برنامه و مدیریت تنظیمات" to Translation("App & settings", "التطبيق وإدارة الإعدادات", "بەرنامە و بەڕێوەبردنی ڕێکخستنەکان"),
        "به‌روزرسانی برنامه" to Translation("App update", "تحديث التطبيق", "نوێکردنەوەی بەرنامە"),
        "نسخه نصب‌شده: " to Translation("Installed version: ", "الإصدار المثبت: ", "وەشانی دامەزراو: "),
        "بازگردانی تنظیمات به حالت اولیه" to Translation("Restore default settings", "استعادة الإعدادات الافتراضية", "گەڕاندنەوەی ڕێکخستنەکان بۆ بنەڕەت"),
        "انتخاب‌ها به‌صورت خودکار ذخیره می‌شوند." to Translation("Your choices are saved automatically.", "يتم حفظ اختياراتك تلقائياً.", "هەڵبژاردەکانت بە شێوەی خۆکار پاشەکەوت دەکرێن"),
        "بازگردانی تنظیمات؟" to Translation("Restore settings?", "استعادة الإعدادات؟", "ڕێکخستنەکان بگەڕێنرێنەوە؟"),
        "واحدها، ظاهر، بازه تازه‌سازی، هشدارها و چیدمان به حالت اولیه برمی‌گردند. شهرهای ذخیره‌شده حفظ می‌شوند." to Translation(
            "Units, appearance, refresh interval, alerts and layout will return to defaults. Saved cities will be kept.",
            "ستعود الوحدات والمظهر وفاصل التحديث والتنبيهات والتخطيط إلى الافتراضي. ستبقى المدن المحفوظة.",
            "یەکەکان و ڕووکار و ماوەی نوێکردنەوە و ئاگادارکردنەوەکان و ڕێکخستن دەگەڕێنەوە بۆ بنەڕەت؛ شارە پاشەکەوتکراوەکان دەمێننەوە"
        ),
        "بازگردانی" to Translation("Restore", "استعادة", "گەڕاندنەوە"),
        "انصراف" to Translation("Cancel", "إلغاء", "پاشگەزبوونەوە"),
        "شهرهایی را که می‌خواهی آب‌وهوایشان را ببینی اضافه کن." to Translation(
            "Add the cities whose weather you want to see.",
            "أضف المدن التي تريد متابعة طقسها.",
            "ئەو شارانە زیاد بکە کە دەتەوێت کەشوهەوایان ببینیت"
        ),
        "افزودن شهر" to Translation("Add a city", "إضافة مدينة", "زیادکردنی شار"),
        "نام شهر را جستجو کن" to Translation("Search for a city", "ابحث عن مدينة", "بەدوای شارێکدا بگەڕێ"),
        "＋ افزودن" to Translation("＋ Add", "＋ إضافة", "＋ زیاد بکە"),
        "افزودن موقعیت فعلی" to Translation("Add current location", "إضافة موقعي الحالي", "شوێنی ئێستا زیاد بکە"),
        "تا ۱۲ شهر را می‌توانی ذخیره کنی." to Translation("You can save up to 12 cities.", "يمكنك حفظ ما يصل إلى 12 مدينة.", "دەتوانیت تا ١٢ شار پاشەکەوت بکەیت"),
        "شهرهای ذخیره‌شده" to Translation("Saved cities", "المدن المحفوظة", "شارە پاشەکەوتکراوەکان"),
        "اکنون" to Translation("Current", "الحالية", "ئێستا"),
        "حذف" to Translation("Remove", "حذف", "سڕینەوە"),
        "برای نمایش آب‌وهوای هر شهر، نام آن را انتخاب کن." to Translation(
            "Select a city to view its weather.",
            "اختر مدينة لعرض طقسها.",
            "شارێک هەڵبژێرە بۆ بینینی کەشوهەواکەی"
        ),
        "این شهر قبلاً به فهرست اضافه شده است." to Translation("This city is already in your list.", "هذه المدينة موجودة بالفعل في قائمتك.", "ئەم شارە پێشتر لە لیستەکەتدا هەیە"),
        "حداکثر ۱۲ شهر قابل ذخیره است." to Translation("You can save at most 12 cities.", "يمكنك حفظ 12 مدينة كحد أقصى.", "زۆرترین ژمارەی شارە پاشەکەوتکراوەکان ١٢ ـە"),
        "در حال دریافت اطلاعات…" to Translation("Loading weather…", "جارٍ تحميل الطقس…", "کەشوهەوا بار دەکرێت…"),
        "دریافت اطلاعات آب‌وهوا ممکن نشد" to Translation("Couldn't load weather", "تعذر تحميل الطقس", "نەتوانرا زانیاریی کەشوهەوا وەربگیرێت"),
        "اتصال اینترنت را بررسی کن" to Translation("Check your internet connection", "تحقق من اتصال الإنترنت", "پەیوەندی ئینتەرنێتەکەت بپشکنە"),
        "تلاش دوباره" to Translation("Try again", "حاول مجدداً", "دووبارە هەوڵ بدەوە"),
        "اتصال برقرار نشد" to Translation("Connection failed", "فشل الاتصال", "پەیوەندی سەرکەوتوو نەبوو"),
        "نمایش اطلاعات ذخیره‌شده · آفلاین" to Translation("Showing cached data · Offline", "عرض البيانات المحفوظة · دون اتصال", "زانیاریی پاشەکەوتکراو پیشان دەدرێت · ئۆفلاین"),
        "نمایش آخرین اطلاعات ذخیره‌شده" to Translation("Showing the latest saved data", "عرض أحدث البيانات المحفوظة", "نوێترین زانیاریی پاشەکەوتکراو پیشان دەدرێت"),
        "آخرین دریافت: " to Translation("Last updated: ", "آخر تحديث: ", "دوایین نوێکردنەوە: "),
        "متصل · " to Translation("Online · ", "متصل · ", "پەیوەست · "),
        "آفلاین · " to Translation("Offline · ", "دون اتصال · ", "ئۆفلاین · "),
        "دریافت: " to Translation("Updated: ", "تم التحديث: ", "نوێکراوەتەوە: "),
        "  ·  تازه‌سازی بعدی: " to Translation("  ·  Next refresh: ", "  ·  التحديث التالي: ", "  ·  نوێکردنەوەی داهاتوو: "),
        "احتمال بارش تا ساعت " to Translation("Rain chance until ", "احتمال المطر حتى الساعة ", "ئەگەری باران تا کاتژمێری "),
        "احتمال بارش " to Translation("rain chance ", "احتمال المطر ", "ئەگەری باران "),
        "بارش در " to Translation("Rain in ", "مطر في ", "باران لە "),
        "امروز در " to Translation("Today in ", "اليوم في ", "ئەمڕۆ لە "),
        "امروز بارانی است" to Translation("Rain is expected today", "من المتوقع هطول المطر اليوم", "ئەمڕۆ چاوەڕوانی باران دەکرێت"),
        "امروز" to Translation("Today", "اليوم", "ئەمڕۆ"),
        "احتمال بارش امروز تا " to Translation("Today's rain chance reaches ", "يصل احتمال المطر اليوم إلى ", "ئەگەری بارانی ئەمڕۆ دەگاتە "),
        "٪ پیش‌بینی شده است. ☔" to Translation("% is forecast. ☔", "٪ متوقعة. ☔", "٪ پێشبینی کراوە. ☔"),
        "٪ پیش‌بینی شده است. چتر را فراموش نکنید!" to Translation("% is forecast. Don't forget your umbrella!", "٪ متوقعة. لا تنسَ المظلة!", "٪ پێشبینی کراوە. چەتری خۆت لەبیر مەکە!"),
        "٪ می‌رسد. آماده باشید." to Translation("% is expected. Be prepared.", "٪ متوقعة. كن مستعداً.", "٪ دەگات. ئامادە بە."),
        "٪ تا ساعت " to Translation("% by ", "٪ حتى الساعة ", "٪ تا کاتژمێری "),
        "بارش تجمعی" to Translation("Total precipitation", "إجمالي الهطول", "کۆی بارانبارین"),
        "بیشترین در یک ساعت" to Translation("Peak in one hour", "أعلى كمية خلال ساعة", "زۆرترین بڕ لە یەک کاتژمێر"),
        "مجموع ۲۴ ساعت" to Translation("24-hour total", "إجمالي 24 ساعة", "کۆی ٢٤ کاتژمێر"),
        "مقدار بارش در هر ساعت · اینچ" to Translation("Hourly precipitation · inches", "الهطول كل ساعة · بوصة", "بارانبارینی کاتژمێری · ئینچ"),
        "مقدار بارش در هر ساعت · میلی‌متر" to Translation("Hourly precipitation · mm", "الهطول كل ساعة · ملليمتر", "بارانبارینی کاتژمێری · مللیمەتر"),
        "مقدار بارش پیش‌بینی‌شده برای هر ساعت" to Translation("Forecast precipitation for each hour", "الهطول المتوقع لكل ساعة", "بڕی پێشبینیکراوی بارانبارین بۆ هەر کاتژمێرێک"),
        "پیش‌بینی روزانه در دسترس نیست" to Translation("Daily forecast unavailable", "التوقعات اليومية غير متاحة", "پێشبینی ڕۆژانە بەردەست نییە"),
        "پیش‌بینی دمایی در دسترس نیست" to Translation("Temperature forecast unavailable", "توقعات الحرارة غير متاحة", "پێشبینی پلەی گەرمی بەردەست نییە"),
        "اطلاعات مقدار بارش در دسترس نیست" to Translation("Precipitation data unavailable", "بيانات الهطول غير متاحة", "زانیاریی بڕی بارانبارین بەردەست نییە"),
        "اطلاعات طلوع و غروب در دسترس نیست" to Translation("Sunrise and sunset data unavailable", "بيانات الشروق والغروب غير متاحة", "زانیاریی هەڵاتن و ئاوابوونی خۆر بەردەست نییە"),
        "طلوع خورشید" to Translation("Sunrise", "شروق الشمس", "هەڵاتنی خۆر"),
        "غروب خورشید" to Translation("Sunset", "غروب الشمس", "ئاوابوونی خۆر"),
        "🌡️ روند دمای ۲۴ ساعت" to Translation("🌡️ 24-hour temperature trend", "🌡️ تغير الحرارة خلال 24 ساعة", "🌡️ گۆڕانی پلەی گەرمی لە ٢٤ کاتژمێردا"),
        "🌧️ بارش در ۲۴ ساعت آینده" to Translation("🌧️ Rain in the next 24 hours", "🌧️ المطر خلال 24 ساعة القادمة", "🌧️ باران لە ٢٤ کاتژمێری داهاتوودا"),
        "🕐 پیش‌بینی ساعتی" to Translation("🕐 Hourly forecast", "🕐 التوقعات بالساعة", "🕐 پێشبینی کاتژمێری"),
        "☀️ طلوع و غروب خورشید" to Translation("☀️ Sunrise & sunset", "☀️ الشروق والغروب", "☀️ هەڵاتن و ئاوابوونی خۆر"),
        "اطلاعات مفید" to Translation("Useful information", "معلومات مفيدة", "زانیاریی بەسوود"),
        "رطوبت" to Translation("Humidity", "الرطوبة", "شێ"),
        "شاخص UV" to Translation("UV index", "مؤشر الأشعة فوق البنفسجية", "پێوەری UV"),
        "کیفیت هوا" to Translation("Air quality", "جودة الهواء", "کوالێتی هەوا"),
        "کم" to Translation("Low", "منخفض", "کەم"),
        "متوسط" to Translation("Moderate", "متوسط", "مامناوەند"),
        "زیاد" to Translation("High", "مرتفع", "زۆر"),
        "خیلی زیاد" to Translation("Very high", "مرتفع جداً", "زۆر زۆر"),
        "شدید" to Translation("Extreme", "شديد", "توند"),
        "خوب" to Translation("Good", "جيد", "باش"),
        "قابل قبول" to Translation("Fair", "مقبول", "قبوڵکراو"),
        "ناسالم" to Translation("Unhealthy", "غير صحي", "ناتەندروست"),
        "بسیار ناسالم" to Translation("Very unhealthy", "غير صحي جداً", "زۆر ناتەندروست"),
        "داده موجود نیست" to Translation("No data", "لا توجد بيانات", "زانیاری نییە"),
        "کم‌فشار" to Translation("Low pressure", "ضغط منخفض", "فشاری نزم"),
        "پرفشار" to Translation("High pressure", "ضغط مرتفع", "فشاری بەرز"),
        "نرمال" to Translation("Normal", "طبيعي", "ئاسایی"),
        "هوای خشک" to Translation("Dry air", "هواء جاف", "هەوای وشک"),
        "رطوبت مطلوب" to Translation("Comfortable humidity", "رطوبة مريحة", "شێی گونجاو"),
        "هوای مرطوب" to Translation("Humid air", "هواء رطب", "هەوای شێدار"),
        "نسیم ملایم" to Translation("Light breeze", "نسيم خفيف", "بایەکی نەرم"),
        "باد متوسط" to Translation("Moderate wind", "رياح معتدلة", "بای مامناوەند"),
        "باد قوی" to Translation("Strong wind", "رياح قوية", "بای بەهێز"),
        "گرم‌تر از دمای هوا" to Translation("Warmer than air temperature", "أدفأ من درجة حرارة الهواء", "گەرمترە لە پلەی گەرمی هەوا"),
        "سردتر از دمای هوا" to Translation("Colder than air temperature", "أبرد من درجة حرارة الهواء", "ساردترە لە پلەی گەرمی هەوا"),
        "نزدیک به دمای واقعی" to Translation("Close to actual temperature", "قريب من درجة الحرارة الفعلية", "نزیکە لە پلەی گەرمی ڕاستەقینە"),
        "حس واقعی " to Translation("Feels like ", "المحسوسة ", "هەستپێکراو "),
        "بیشینه  " to Translation("High  ", "العظمى  ", "زۆرترین  "),
        "کمینه  " to Translation("Low  ", "الصغرى  ", "کەمترین  "),
        "بیشینه" to Translation("High", "العظمى", "زۆرترین"),
        "کمینه" to Translation("Low", "الصغرى", "کەمترین"),
        "بیشترین دما" to Translation("Highest temperature", "أعلى درجة حرارة", "بەرزترین پلەی گەرمی"),
        "کمترین دما" to Translation("Lowest temperature", "أقل درجة حرارة", "نزمترین پلەی گەرمی"),
        "آسمان صاف" to Translation("Clear sky", "سماء صافية", "ئاسمانی ڕوون"),
        "کم‌ابر" to Translation("Mostly clear", "غائم جزئياً", "کەم هەور"),
        "نیمه‌ابری" to Translation("Partly cloudy", "غائم جزئياً", "نیوە هەور"),
        "ابری" to Translation("Cloudy", "غائم", "هەوراو"),
        "مه‌آلود" to Translation("Foggy", "ضبابي", "تەماوی"),
        "مه یخی" to Translation("Freezing fog", "ضباب متجمد", "تەمای بەستوو"),
        "نم‌نم باران" to Translation("Drizzle", "رذاذ", "بارانی ورد"),
        "نم‌نم یخ‌زده" to Translation("Freezing drizzle", "رذاذ متجمد", "بارانی وردی بەستوو"),
        "باران ملایم" to Translation("Light rain", "مطر خفيف", "بارانی سووک"),
        "باران" to Translation("Rain", "مطر", "باران"),
        "باران شدید" to Translation("Heavy rain", "مطر غزير", "بارانی توند"),
        "باران یخ‌زده" to Translation("Freezing rain", "مطر متجمد", "بارانی بەستوو"),
        "برف ملایم" to Translation("Light snow", "ثلوج خفيفة", "بەفرێکی سووک"),
        "برف" to Translation("Snow", "ثلج", "بەفر"),
        "برف سنگین" to Translation("Heavy snow", "ثلوج كثيفة", "بەفری زۆر"),
        "دانه‌برف" to Translation("Snow grains", "حبيبات ثلجية", "دەنکە بەفر"),
        "رگبار شدید" to Translation("Heavy showers", "زخات غزيرة", "بارانی پڕ"),
        "رگبار برف" to Translation("Snow showers", "زخات ثلجية", "بارانی بەفر"),
        "رعدوبرق و تگرگ" to Translation("Thunderstorm with hail", "عاصفة رعدية مع بَرَد", "ڕەعد و بروسکە و تەرزە"),
        "رعدوبرق" to Translation("Thunderstorm", "عاصفة رعدية", "ڕەعد و بروسکە"),
        "رگبار" to Translation("Showers", "زخات", "ڕژانی باران"),
        "نامشخص" to Translation("Unknown", "غير معروف", "نەزانراو"),
        "منبع داده: Open-Meteo" to Translation("Data source: Open-Meteo", "مصدر البيانات: Open-Meteo", "سەرچاوەی زانیاری: Open-Meteo"),
        "ساخته شده توسط mobin" to Translation("Made by mobin", "صنع بواسطة mobin", "دروستکراوی mobin"),
        "نسخه برنامه: " to Translation("App version: ", "إصدار التطبيق: ", "وەشانی بەرنامە: "),
        "شهر «" to Translation("City “", "مدينة «", "شاری «"),
        "» به فهرست اضافه شد." to Translation("” has been added to your list.", "» أُضيفت إلى قائمتك.", "» زیادکرا بۆ لیستەکەت."),
        "بارش پیش‌بینی‌شده · احتمال " to Translation("Forecast rain · probability ", "مطر متوقع · الاحتمال ", "بارانی پێشبینیکراو · ئەگەری "),
        "امروز بارانی است · احتمال " to Translation("Rain expected today · probability ", "مطر متوقع اليوم · الاحتمال ", "ئەمڕۆ چاوەڕوانی باران دەکرێت · ئەگەری "),
        "در حال پایش · بیشینه احتمال بارش " to Translation("Monitoring · peak rain chance ", "تجري المراقبة · أعلى احتمال للمطر ", "چاودێری دەکرێت · زۆرترین ئەگەری باران "),
        " ساعت آینده: " to Translation(" hours ahead: ", " ساعات قادمة: ", "کاتژمێری داهاتوو: "),
        "هشدار بارش · " to Translation("Rain alert · ", "تنبيه المطر · ", "ئاگادارکردنەوەی باران · "),
        "تا ساعت " to Translation("Until ", "حتى الساعة ", "تا کاتژمێری "),
        " به " to Translation(" at ", " إلى ", " لە "),
        "احتمال بارش " to Translation("Rain probability ", "احتمال المطر ", "ئەگەری باران "),
        "بارانی است" to Translation("rainy", "ممطر", "باراناویە"),
        "بدون بارش" to Translation("No precipitation", "لا يوجد هطول", "بارانبارین نییە"),
        "در ۲۴ ساعت آینده بارش قابل‌توجهی پیش‌بینی نمی‌شود" to Translation(
            "No significant precipitation is expected in the next 24 hours",
            "لا يُتوقع هطول أمطار ملحوظة خلال الـ24 ساعة القادمة",
            "لە ٢٤ کاتژمێری داهاتوودا بارانبارینی بەرچاو پێشبینی ناکرێت"
        ),
        "جستجوی شهرها در دسترس نیست" to Translation("City search is unavailable", "البحث عن المدن غير متاح", "گەڕانی شارەکان بەردەست نییە"),
        "دادهٔ پیش‌بینی ناقص است" to Translation("Forecast data is incomplete", "بيانات التوقعات غير مكتملة", "زانیاریی پێشبینی تەواو نییە"),
        "پاسخ خالی از سرور دریافت شد" to Translation("The server returned an empty response", "أعاد الخادم استجابة فارغة", "وەڵامی بەتاڵ لە ڕاژەوە هات"),
        "پاسخ سرور بیش از حد بزرگ است" to Translation("The server response is too large", "استجابة الخادم كبيرة جداً", "وەڵامی ڕاژە زۆر گەورەیە"),
        "رکورد دانلود پیدا نشد" to Translation("Download record was not found", "لم يتم العثور على سجل التنزيل", "تۆماری داگرتن نەدۆزرایەوە"),
        "وضعیت دانلود قابل خواندن نیست" to Translation("Download status is unreadable", "تعذر قراءة حالة التنزيل", "دۆخی داگرتن نەخوێندرایەوە"),
        "فایل دانلودشده در دسترس نیست" to Translation("Downloaded file is unavailable", "الملف الذي تم تنزيله غير متاح", "فایلی داگیراو بەردەست نییە"),
        "نمی‌توان فایل دانلودشده را خواند" to Translation("The downloaded file could not be read", "تعذرت قراءة الملف الذي تم تنزيله", "نەکرا فایلی داگیراو بخوێندرێتەوە"),
        "نشانی دانلود معتبر نیست" to Translation("Invalid download URL", "رابط التنزيل غير صالح", "بەستەری داگرتن دروست نییە"),
        "فایل نصب در انتشار پیدا نشد" to Translation("Installer was not found in the release", "لم يتم العثور على ملف التثبيت في الإصدار", "فایلی دامەزراندن لە بڵاوکراوەکەدا نەدۆزرایەوە"),
        "نام فایل APK در اطلاعات انتشار مشخص نیست" to Translation("APK filename is missing from release metadata", "اسم ملف APK غير موجود في بيانات الإصدار", "ناوی فایلی APK لە زانیاریی بڵاوکردنەوەدا نییە"),
        "امضای محتوایی APK در اطلاعات انتشار موجود نیست" to Translation("APK content digest is missing from release metadata", "بصمة APK غير موجودة في بيانات الإصدار", "پەسەندی ناوەڕۆکی APK لە زانیاریی بڵاوکردنەوەدا نییە"),
        "امضای نهایی APK" to Translation("Final APK signature", "التوقيع النهائي لملف APK", "واژۆی کۆتایی APK"),
        "این به‌روزرسانی برای این برنامه ساخته نشده است" to Translation("This update was not built for this app", "لم يتم إنشاء هذا التحديث لهذا التطبيق", "ئەم نوێکردنەوەیە بۆ ئەم بەرنامەیە دروست نەکراوە"),
        "شمارهٔ نسخه در اطلاعات انتشار پیدا نشد" to Translation("Version number was not found in release metadata", "لم يتم العثور على رقم الإصدار في بيانات النشر", "ژمارەی وەشان لە زانیاریی بڵاوکردنەوەدا نەدۆزرایەوە"),
        "شناسهٔ برنامه در اطلاعات انتشار پیدا نشد" to Translation("App ID was not found in release metadata", "لم يتم العثور على معرّف التطبيق في بيانات النشر", "ناسنامەی بەرنامە لە زانیاریی بڵاوکردنەوەدا نەدۆزرایەوە"),
        "برنامه به‌روز است و نسخهٔ جدیدتری پیدا نشد." to Translation("The app is up to date.", "التطبيق محدّث ولا توجد نسخة أحدث.", "بەرنامەکە نوێیە و وەشانی نوێتر نەدۆزرایەوە."),
        "بررسی به‌روزرسانی ناموفق بود؛ اتصال اینترنت را بررسی کن." to Translation("Update check failed; check your internet connection.", "فشل التحقق من التحديث؛ تحقق من اتصال الإنترنت.", "پشکنینی نوێکردنەوە سەرکەوتوو نەبوو؛ پەیوەندی ئینتەرنێت بپشکنە."),
        "بررسی سلامت APK ناموفق بود؛ فایل نصب رد شد" to Translation("APK verification failed; the installer was rejected", "فشل التحقق من APK؛ تم رفض ملف التثبيت", "پشکنینی APK سەرکەوتوو نەبوو؛ فایلی دامەزراندن ڕەتکرایەوە"),
        "دانلود بیش از حد طول کشید؛ دوباره تلاش کن" to Translation("Download timed out; try again", "انتهت مهلة التنزيل؛ حاول مجدداً", "کاتی داگرتن تەواو بوو؛ دووبارە هەوڵ بدەوە"),
        "بهبود عملکرد و رفع اشکال‌های برنامه." to Translation("Performance improvements and bug fixes.", "تحسينات في الأداء وإصلاحات للأخطاء.", "باشترکردنی کارایی و چارەسەری هەڵەکان."),
        "اروميه" to Translation("Urmia", "أورمية", "ورمێ"),
        "اورميه" to Translation("Urmia", "أورمية", "ورمێ"),
        "اورمیه" to Translation("Urmia", "أورمية", "ورمێ"),
        "اشنويە" to Translation("Oshnavieh", "أشنوية", "شنۆ"),
        "اوشنویه" to Translation("Oshnavieh", "أشنوية", "شنۆ"),
        "شنۆ" to Translation("Shino", "شنو", "شنۆ"),
        "شینو" to Translation("Shino", "شنو", "شنۆ"),
        "آذربایجان غربی" to Translation("West Azerbaijan", "أذربيجان الغربية", "ئازەربایجانی ڕۆژئاوا"),
        "ارومیه" to Translation("Urmia", "أورمية", "ورمێ"),
        "اشنویه" to Translation("Oshnavieh", "أشنوية", "شنۆ"),
        "پیرانشهر" to Translation("Piranshahr", "پيرانشهر", "پیرانشار"),
        "٪" to Translation("%", "٪", "٪"),
        "بررسی به‌روزرسانی برنامه" to Translation("Check for app updates", "التحقق من تحديث التطبيق", "پشکنینی نوێکردنەوەی بەرنامە"),
        "دریافت به‌روزرسانی برنامه" to Translation("Download app update", "تنزيل تحديث التطبيق", "نوێکردنەوەی بەرنامە دابگرە"),
        "مدیر دانلود اندروید در دسترس نیست" to Translation("Android Download Manager is unavailable", "مدير التنزيل في Android غير متاح", "بەڕێوەبەری داگرتنی ئەندرۆید بەردەست نییە"),
        "دانلود APK ناموفق بود (کد " to Translation("APK download failed (code ", "فشل تنزيل APK (الرمز ", "داگرتنی APK سەرکەوتوو نەبوو (کۆد "),
        "روند دمای ۲۴ ساعت" to Translation("24-hour temperature trend", "اتجاه الحرارة خلال 24 ساعة", "ڕەوتی پلەی گەرمی لە ٢٤ کاتژمێردا"),
        "هشدار بارش قندیل" to Translation("Qandil rain alert", "تنبيه المطر من قنديل", "ئاگادارکردنەوەی بارانی قەندیل"),
        "اعلان بارش فعال شد" to Translation("Rain alerts enabled", "تم تفعيل تنبيهات المطر", "ئاگادارکردنەوەی باران چالاک کرا"),
        "اعلان‌ها خاموش شد" to Translation("Notifications turned off", "تم إيقاف الإشعارات", "ئاگادارکردنەوەکان کوژانەوە"),
        "مجوز اعلان داده نشد" to Translation("Notification permission was denied", "لم يتم منح إذن الإشعارات", "مۆڵەتی ئاگادارکردنەوە نەدرا"),
        "مجوز موقعیت مکانی داده نشد" to Translation("Location permission was denied", "لم يتم منح إذن الموقع", "مۆڵەتی شوێن نەدرا"),
        "در حال تشخیص شهر…" to Translation("Finding city…", "جارٍ تحديد المدينة…", "شار دەدۆزرێتەوە…"),
        "شهر پیدا شد؛ دریافت نام آن ممکن نشد" to Translation("Location found, but its city name couldn't be resolved", "تم العثور على الموقع، لكن تعذر تحديد اسم المدينة", "شوێن دۆزرایەوە، بەڵام نەکرا ناوی شارەکە دیاری بکرێت"),
        "نام شهر از موقعیت پیدا نشد" to Translation("Couldn't identify a city at this location", "تعذر تحديد مدينة في هذا الموقع", "نەکرا شارێک لەم شوێنەدا بناسرێتەوە"),
        "موقعیت GPS در دسترس نیست؛ دوباره تلاش کن" to Translation("GPS location unavailable; try again", "موقع GPS غير متاح؛ حاول مجدداً", "شوێنی GPS بەردەست نییە؛ دووبارە هەوڵ بدەوە"),
        "موقعیت GPS در دسترس نیست" to Translation("GPS location unavailable", "موقع GPS غير متاح", "شوێنی GPS بەردەست نییە"),
        "موقعیت" to Translation("Location", "الموقع", "شوێن"),
        "موقعیت من" to Translation("My location", "موقعي", "شوێنی من"),
        "در حال آماده‌سازی" to Translation("Preparing…", "جارٍ التحضير…", "ئامادەکاری…"),
        "دریافت اطلاعات آب‌وهوا ناموفق بود" to Translation("Weather data request failed", "فشل طلب بيانات الطقس", "داواکاریی زانیاریی کەشوهەوا سەرکەوتوو نەبوو"),
        "دریافت اطلاعات نسخه با کد " to Translation("Version request failed with code ", "فشل طلب الإصدار بالرمز ", "داواکاریی وەشان سەرکەوتوو نەبوو بە کۆدی "),
        "در حال دانلود..." to Translation("Downloading…", "جارٍ التنزيل…", "داگرتن…"),
        "در حال دریافت فایل نصب..." to Translation("Downloading installer…", "جارٍ تنزيل ملف التثبيت…", "فایلی دامەزراندن دادەگیرێت…"),
        "دانلود و نصب" to Translation("Download and install", "تنزيل وتثبيت", "دابەزاندن و دامەزراندن"),
        "بعداً" to Translation("Later", "لاحقاً", "دواتر"),
        "باشه" to Translation("OK", "حسناً", "باشە"),
        "تغییرات نسخهٔ جدید" to Translation("What's new", "ما الجديد", "گۆڕانکارییە نوێیەکان"),
        "نسخهٔ فعلی: " to Translation("Current version: ", "الإصدار الحالي: ", "وەشانی ئێستا: "),
        "نسخهٔ جدید: " to Translation("New version: ", "الإصدار الجديد: ", "وەشانی نوێ: "),
        "مجوز نصب برنامه‌های ناشناس را فعال کن و دوباره روی دانلود و نصب بزن." to Translation(
            "Allow installation from unknown sources, then tap Download and install again.",
            "فعّل السماح بتثبيت التطبيقات من مصادر غير معروفة، ثم اضغط تنزيل وتثبيت مرة أخرى.",
            "ڕێگە بە دامەزراندنی بەرنامەی نەناسراو بدە، پاشان دووبارە کرتە لە دابەزاندن و دامەزراندن بکە"
        ),
        "دانلود کامل شد؛ تأیید نصب را در پنجرهٔ اندروید انجام بده." to Translation(
            "Download complete; confirm installation in the Android dialog.",
            "اكتمل التنزيل؛ أكّد التثبيت في نافذة Android.",
            "داگرتن تەواو بوو؛ دامەزراندن لە پەنجەرەی ئەندرۆید پشتڕاست بکەرەوە"
        ),
        "مدیر دانلود اندروید در دسترس نیست" to Translation("Android download manager is unavailable", "مدير التنزيل في Android غير متاح", "بەڕێوەبەری داگرتنی ئەندرۆید بەردەست نییە"),
        "بررسی به‌روزرسانی برنامه" to Translation("Check for app updates", "التحقق من تحديث التطبيق", "پشکنینی نوێکردنەوەی بەرنامە"),
        "وضعیت داده‌ها و به‌روزرسانی" to Translation("Data and update status", "حالة البيانات والتحديث", "دۆخی زانیاری و نوێکردنەوە"),
        "هواشناسی" to Translation("Weather", "الطقس", "کەشوهەوا"),
        "منبع داده" to Translation("Data source", "مصدر البيانات", "سەرچاوەی زانیاری"),
        "اشنویه" to Translation("Oshnavieh", "أشنوية", "شنۆ"),
        "ارومیه" to Translation("Urmia", "أورمية", "ورمێ"),
        "پیرانشهر" to Translation("Piranshahr", "پيرانشهر", "پیرانشار"),
        "آذربایجان غربی" to Translation("West Azerbaijan", "أذربيجان الغربية", "ئازەربایجانی ڕۆژئاوا"),
        "ایران" to Translation("Iran", "إيران", "ئێران")
    )

    fun text(value: String, language: String = currentLanguage): String {
        if (language == "fa" || value.isEmpty()) return value
        terms[value]?.let { return it.value(language).ifBlank { value } }

        var result = value
        terms.entries.sortedByDescending { it.key.length }.forEach { (source, translation) ->
            val replacement = translation.value(language)
            if (replacement.isNotBlank() && result.contains(source)) {
                result = result.replace(source, replacement)
            }
        }
        return result
    }

    fun layoutDirection(language: String = currentLanguage): LayoutDirection =
        if (language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl

    fun locale(language: String = currentLanguage): Locale = when (language) {
        "en" -> Locale.ENGLISH
        "ar" -> Locale("ar")
        "ckb" -> Locale.forLanguageTag("ckb-IQ")
        else -> Locale("fa", "IR")
    }

    fun apiLanguage(language: String = currentLanguage): String =
        if (language == "ckb") "fa" else language

    fun weatherDescription(code: Int, language: String = currentLanguage): String {
        val persian = when (code) {
            0 -> "آسمان صاف"
            1 -> "کم‌ابر"
            2 -> "نیمه‌ابری"
            3 -> "ابری"
            45 -> "مه‌آلود"
            48 -> "مه یخی"
            51, 53, 55 -> "نم‌نم باران"
            56, 57 -> "نم‌نم یخ‌زده"
            61 -> "باران ملایم"
            63 -> "باران"
            65 -> "باران شدید"
            66, 67 -> "باران یخ‌زده"
            71 -> "برف ملایم"
            73 -> "برف"
            75 -> "برف سنگین"
            77 -> "دانه‌برف"
            80, 81 -> "رگبار"
            82 -> "رگبار شدید"
            85, 86 -> "رگبار برف"
            95 -> "رعدوبرق"
            96, 99 -> "رعدوبرق و تگرگ"
            else -> "نامشخص"
        }
        return text(persian, language)
    }
}
