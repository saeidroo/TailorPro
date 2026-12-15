package ir.tailorpro.app

enum class MeasurementSection(val title: String) {
    GENERAL("اندازه‌های عمومی"),
    UPPER_BODY("بالاتنه"),
    LOWER_BODY("پایین‌تنه"),
    CHILD("اندازه‌های کودک"),
    SPECIAL("اندازه‌های اختصاصی")
}

enum class MeasurementValueKind {
    BODY,
    GARMENT,
    LEGACY
}

data class MeasurementFieldDefinition(
    val key: GarmentMeasurementKey,
    val section: MeasurementSection,
    val instruction: String,
    val kind: MeasurementValueKind = MeasurementValueKind.BODY
)

/** راهنمای واحد اندازه‌ها؛ ورودی‌ها بر حسب سانتی‌متر هستند. */
object MeasurementCatalog {
    val fields: List<MeasurementFieldDefinition> = listOf(
        MeasurementFieldDefinition(GarmentMeasurementKey.HEIGHT, MeasurementSection.GENERAL, "قد از بالای سر تا زمین، بدون کفش."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BUST, MeasurementSection.UPPER_BODY, "دور برجسته‌ترین قسمت سینه، متر افقی و بدون فشار."),
        MeasurementFieldDefinition(GarmentMeasurementKey.WAIST, MeasurementSection.GENERAL, "دور طبیعی کمر در باریک‌ترین قسمت."),
        MeasurementFieldDefinition(GarmentMeasurementKey.HIP, MeasurementSection.LOWER_BODY, "دور برجسته‌ترین قسمت باسن."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SHOULDER, MeasurementSection.UPPER_BODY, "عرض کامل دو سرشانه از نوک تا نوک، از پشت. این فقط عرض دوطرفهٔ سرشانه در قرارداد فعلی برنامه است؛ با اندازه‌های مستقل Across Shoulder جلو و پشت آرمسترانگ (هرکدام از نوک سرشانه تا مرکز گردن همان سمت) یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.NECK, MeasurementSection.UPPER_BODY, "دور بالای گردن را در محل اتصال گردن و سرشانه اندازه بگیرید؛ این اندازه عمومی است و جایگزین عرض مستقل گردن پشت (#12) نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_NECK_WIDTH, MeasurementSection.UPPER_BODY, "عرض گردن پشت (#12): از خط مرکزی پشت در محل گردن تا نقطه اتصال گردن و سرشانه در یک سمت، افقی اندازه بگیرید. این اندازه یک‌طرفه است؛ دور کامل گردن را تقسیم بر ۵ نکنید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_BODICE_LENGTH, MeasurementSection.UPPER_BODY, "طول مرکزی جلو (#5 / Center length): از نقطه گردن تا خط کمر جلو، با عبور متر از روی برجستگی سینه (over bridge) اندازه بگیرید. این اندازه کانتوری است و با Full length شماره ۶ که موازی خط مرکزی بدن اندازه‌گیری می‌شود تفاوت دارد."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_BODICE_LENGTH, MeasurementSection.UPPER_BODY, "طول مرکزی پشت (#5 / Center length): از نقطه گردن پشت تا خط کمر پشت، در امتداد سطح بدن و با عبور متر از روی برجستگی‌های پشت (over bridge) اندازه بگیرید. این اندازه با Full length شماره ۶ تفاوت دارد."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_FULL_LENGTH, MeasurementSection.UPPER_BODY, "قد کامل جلو (#6 / Full length): از خط کمر جلو تا نقطه گردن در محل اتصال گردن و سرشانه، موازی خط مرکزی جلو اندازه بگیرید. این اندازه مستقل، مرجع طول عمودی در ساخت پایه است و جایگزین طول مرکزی جلو (#5) نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_FULL_LENGTH, MeasurementSection.UPPER_BODY, "قد کامل پشت (#6 / Full length): از خط کمر پشت تا نقطه گردن در محل اتصال گردن و سرشانه، موازی خط مرکزی پشت اندازه بگیرید. این اندازه مستقل، مرجع طول عمودی در ساخت پایه است و جایگزین طول مرکزی پشت (#5) نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER, MeasurementSection.UPPER_BODY, "عرض سرشانه جلو (#14): از نقطه گردن جلو تا نوک سرشانه همان سمت، روی خط اندازه‌گیری جلو. این مقدار یک‌طرفه است؛ با عرض کامل دو سرشانه یا کارور جلو یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_ACROSS_SHOULDER, MeasurementSection.UPPER_BODY, "عرض سرشانه پشت (#14): از نقطه گردن پشت تا نوک سرشانه همان سمت. این مقدار مستقل از عرض سرشانه جلو است و با عرض کامل دو سرشانه یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE, MeasurementSection.UPPER_BODY, "شیب سرشانه جلو (#7): از خط مرکزی کمر جلو تا علامت نوک سرشانه، روی مسیر مورب اندازه بگیرید. منبع راست و چپ را جداگانه مقایسه می‌کند؛ اگر اختلاف بیش از ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) باشد، شانه نامتقارن است. نسخه فعلی فقط یک مقدار جلو می‌گیرد و اختلاف دو سمت را وارد هندسه نمی‌کند؛ یادداشت به‌تنهایی اصلاح الگو نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_SHOULDER_SLOPE, MeasurementSection.UPPER_BODY, "شیب سرشانه پشت (#7): از خط مرکزی کمر پشت تا علامت نوک سرشانه، روی مسیر مورب اندازه بگیرید. منبع راست و چپ را جداگانه مقایسه می‌کند؛ اگر اختلاف بیش از ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) باشد، شانه نامتقارن است. نسخه فعلی فقط یک مقدار پشت می‌گیرد و اختلاف دو سمت را وارد هندسه نمی‌کند؛ یادداشت به‌تنهایی اصلاح الگو نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SHOULDER_LENGTH, MeasurementSection.UPPER_BODY, "طول سرشانه (#13): از محل اتصال گردن و سرشانه تا نوک سرشانه اندازه بگیرید؛ با عرض سرشانه (#14) یا شیب سرشانه (#7) یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_BUST_ARC, MeasurementSection.UPPER_BODY, "قوس سینه جلو (#17): از خط مرکزی جلوی بدن، روی برجستگی سینه عبور کنید و تا نقطه‌ای در ۵٫۰۸ سانتی‌متر پایین‌تر از زیر صفحه بازو در درز پهلو ادامه دهید. این اندازه قوسی است، نه دور کامل سینه و نه کارور جلو."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_ARC, MeasurementSection.UPPER_BODY, "قوس پشت (#18): از خط مرکزی پشت تا پایین صفحه بازو در پهلو، روی مسیر قوسی بدن اندازه بگیرید. این اندازه با کارور پشت و دور کامل سینه متفاوت است."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_BUST_DEPTH, MeasurementSection.UPPER_BODY, "عمق سینه جلو (#9): از نوک سرشانه تا برجسته‌ترین نقطه همان سینه، در مسیر مستقیم و مورب روی بدن اندازه بگیرید. متر باید از روی سطح بدن عبور کند؛ این اندازه از کنار گردن شروع نمی‌شود."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_BUST_SPAN, MeasurementSection.UPPER_BODY, "نیم‌فاصله سینه جلو (#10): متر را از روی دو نوک سینه عبور دهید و فاصله کامل دو نقطه را اندازه بگیرید؛ سپس عدد را بر ۲ تقسیم و همین نیم‌فاصله را ثبت کنید. در الگو، یک‌چهارم اینچ (۰٫۶۳۵ سانتی‌متر) به آن افزوده می‌شود. این مقدار با فاصله کامل قدیمی بین دو نوک سینه یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_WAIST_ARC, MeasurementSection.UPPER_BODY, "قوس کمر جلو (#19): از خط مرکزی جلوی بدن روی خط طبیعی کمر تا درز پهلوی جلو، روی مسیر بدن اندازه بگیرید. متر را صاف و بدون کشیدن روی بدن نگه دارید؛ این اندازه یک‌طرفه است و دور کامل کمر نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_WAIST_ARC, MeasurementSection.UPPER_BODY, "قوس کمر پشت (#19): از خط مرکزی پشت روی خط طبیعی کمر تا درز پهلوی پشت، روی مسیر بدن اندازه بگیرید. این اندازه مستقل از قوس کمر جلو است و دور کامل کمر نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_DART_PLACEMENT, MeasurementSection.UPPER_BODY, "محل پنس جلو (#20): از خط مرکزی جلو در محل کمر تا خط پهلوی جلو/خط پرنسسی که محل پنس یا برش عمودی را مشخص می‌کند اندازه بگیرید. اندازه را افقی و روی خط کمر ثبت کنید؛ با فاصله نوک سینه یا مرکز پنس دلخواه یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_DART_PLACEMENT, MeasurementSection.UPPER_BODY, "محل پنس کمر پشت (#20): از خط مرکزی پشت در محل کمر تا محل پنس کمر پشت، افقی اندازه بگیرید. این ورودی فقط جای پنس کمر را مشخص می‌کند؛ جای پنس سرشانه پشت اندازه‌ای جداگانه است و در نسخه فعلی موتور دریافت یا ترسیم نمی‌شود."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_STRAP, MeasurementSection.UPPER_BODY, "بند جدید جلو (#8): فرد ایستاده و نوار کمر در جای طبیعی خود بسته باشد. نوک فلزی متر را در گوشه اتصال گردن و سرشانه قرار دهید و تا پایین نوار کمر در درز پهلو اندازه بگیرید؛ متر روی سطح بدن و بدون کشش قرار گیرد. در منبع، راست و چپ جداگانه کنترل می‌شوند؛ نسخه فعلی برنامه فقط یک مقدار می‌گیرد، پس سمت مرجع را ثابت انتخاب و اختلاف سمت دیگر را در یادداشت ثبت کنید. اندازه واقعی بدن را ثبت کنید؛ موتور الگو ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) آزادی ساخت اضافه می‌کند."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SIDE_LENGTH, MeasurementSection.UPPER_BODY, "طول پهلو (#11): فرد ایستاده و در وضعیت طبیعی باشد. از علامت زیر صفحه بازو در درز پهلو تا نقطه کمر پهلو، روی خط پهلوی همان سمت بدن اندازه بگیرید. متر را بدون کشیدن روی بدن نگه دارید. این اندازه طول مسیر پهلو است، نه قد مرکزی جلو یا پشت. در نسخه فعلی یک سمت ثابت را برای ثبت انتخاب کنید و اگر اختلاف راست و چپ دیده می‌شود، آن را در یادداشت مشتری بنویسید؛ ثبت جداگانه دو سمت هنوز پشتیبانی نمی‌شود."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BUST_POINT_DISTANCE, MeasurementSection.UPPER_BODY, "فاصله کامل بین دو نوک سینه؛ این مقدار با نیم‌فاصله سینه (#10) در روش آرمسترانگ یکی نیست و تا زمان ثبت قرارداد دقیق نقاط ابتدا و انتها، جایگزین آن نمی‌شود."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BUST_HEIGHT, MeasurementSection.UPPER_BODY, "اندازه ثبت‌شده قدیمی از کنار گردن تا نوک سینه؛ با عمق سینه (#9) آرمسترانگ که از نوک سرشانه تا نوک سینه است تفاوت دارد و جایگزین آن نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_CROSS_BACK, MeasurementSection.UPPER_BODY, "کارور جلو و پشت؛ فقط برای خواندن سوابق قدیمی حفظ شده است.", MeasurementValueKind.LEGACY),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_CROSS, MeasurementSection.UPPER_BODY, "عرض سینه جلو (#15): نقطه راهنمای منبع، ۲٫۵۴ سانتی‌متر بالاتر از وسط حلقه آستین جلو است؛ اندازه از خط مرکزی جلوی بدن تا این نقطه تعریف می‌شود. برای ورود در نسخه فعلی، فاصله دو نقطه متناظر دو سوی بدن را افقی و کامل اندازه بگیرید؛ موتور آن را بر ۲ تقسیم می‌کند. روش جایگزین منبع، اندازه‌گیری از خط مرکزی تا نقطه راهنما و ثبت نصف عرض است، اما این ورودی فعلاً نصف‌عرض را نمی‌پذیرد. عدد کامل دوطرفه را ثبت کنید و خودتان بر ۲ تقسیم نکنید؛ موتور این تبدیل را انجام می‌دهد. این تبدیل فقط وقتی معتبر است که خط مرکزی جلو دقیقاً وسط بدن باشد و اندازه‌گیری دو سمت متقارن انجام شده باشد."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_CROSS, MeasurementSection.UPPER_BODY, "عرض پشت (#16): نقطه راهنمای منبع، ۲٫۵۴ سانتی‌متر بالاتر از وسط حلقه آستین پشت و روی خط نشانه/برجستگی است؛ اندازه از خط مرکزی پشت تا این نقطه تعریف می‌شود. برای ورود در نسخه فعلی، فاصله دو نقطه متناظر دو سوی بدن را افقی و کامل اندازه بگیرید؛ موتور آن را بر ۲ تقسیم می‌کند. روش جایگزین منبع، اندازه‌گیری از خط مرکزی تا نقطه راهنما و ثبت نصف عرض است، اما این ورودی فعلاً نصف‌عرض را نمی‌پذیرد. عدد کامل دوطرفه را ثبت کنید و خودتان بر ۲ تقسیم نکنید؛ موتور این تبدیل را انجام می‌دهد. این تبدیل فقط وقتی معتبر است که خط مرکزی پشت دقیقاً وسط بدن باشد و اندازه‌گیری دو سمت متقارن انجام شده باشد."),
        MeasurementFieldDefinition(GarmentMeasurementKey.NECK_TO_WAIST, MeasurementSection.UPPER_BODY, "اندازه عمومی از کنار گردن تا خط طبیعی کمر؛ یک مقدار مشترک است و بدون تطبیق دقیق نقاط ابتدا/انتها جایگزین Full Length (#6) مستقل جلو و پشت آرمسترانگ نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.WAIST_TO_HIP, MeasurementSection.LOWER_BODY, "فاصله عمودی خط کمر تا خط برجسته باسن."),
        MeasurementFieldDefinition(GarmentMeasurementKey.WAIST_TO_FLOOR, MeasurementSection.SPECIAL, "از خط طبیعی کمر تا زمین، بدون کفش."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SEAT, MeasurementSection.LOWER_BODY, "دور برجسته‌ترین بخش نشیمنگاه در حالت ایستاده."),
        MeasurementFieldDefinition(GarmentMeasurementKey.ANKLE, MeasurementSection.LOWER_BODY, "دور مچ پا در محل لبه موردنظر شلوار."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SLEEVE_LENGTH, MeasurementSection.UPPER_BODY, "از سرشانه تا مچ با خمیدگی طبیعی آرنج."),
        MeasurementFieldDefinition(GarmentMeasurementKey.UPPER_ARM, MeasurementSection.UPPER_BODY, "دور پرترین قسمت بازو."),
        MeasurementFieldDefinition(GarmentMeasurementKey.WRIST, MeasurementSection.UPPER_BODY, "دور مچ دست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.ARMHOLE, MeasurementSection.UPPER_BODY, "دور حلقه آستین روی خط اتصال تنه و آستین."),
        MeasurementFieldDefinition(GarmentMeasurementKey.ARMHOLE_DEPTH, MeasurementSection.CHILD, "عمق حلقه آستین کودک: از کنار گردن اندازه نگیرید. در فرم، فاصله عمودی از صفحه حلقه تا نقطه عمقِ تعیین‌شده برای سایز را طبق جدول ثبت کنید. روی بدن، نقطه زیر بغل را در پهلو و محل اتصال عضله پشت بازو و بازو علامت بزنید؛ مقدار جدول فقط پیشنهاد اولیه است و باید با آستین پرو شود. این اندازه با وسط حلقه، کارور و طول قوس حلقه یکی نیست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.TROUSER_OUTSEAM, MeasurementSection.LOWER_BODY, "از خط کمر تا لبه پایین شلوار از پهلو."),
        MeasurementFieldDefinition(GarmentMeasurementKey.TROUSER_INSEAM, MeasurementSection.LOWER_BODY, "از فاق تا لبه پایین شلوار از داخل پا."),
        MeasurementFieldDefinition(GarmentMeasurementKey.CROTCH_DEPTH, MeasurementSection.LOWER_BODY, "فاصله خط کمر تا سطح نشیمن در حالت نشسته."),
        MeasurementFieldDefinition(GarmentMeasurementKey.THIGH, MeasurementSection.LOWER_BODY, "دور پرترین قسمت ران."),
        MeasurementFieldDefinition(GarmentMeasurementKey.KNEE, MeasurementSection.LOWER_BODY, "دور زانو در حالت کمی خم."),
        MeasurementFieldDefinition(GarmentMeasurementKey.HEM, MeasurementSection.LOWER_BODY, "دور موردنظر دمپای شلوار طبق مدل.", MeasurementValueKind.GARMENT),
        MeasurementFieldDefinition(GarmentMeasurementKey.SKIRT_LENGTH, MeasurementSection.LOWER_BODY, "از خط کمر تا قد نهایی دامن.", MeasurementValueKind.GARMENT),
        MeasurementFieldDefinition(GarmentMeasurementKey.DRESS_LENGTH, MeasurementSection.GENERAL, "از نقطه شروع یقه تا قد نهایی لباس طبق مدل.", MeasurementValueKind.GARMENT),
        MeasurementFieldDefinition(GarmentMeasurementKey.TRAIN_LENGTH, MeasurementSection.SPECIAL, "طول دنباله از انتهای لباس تا نقطه نهایی روی زمین.", MeasurementValueKind.GARMENT),
        MeasurementFieldDefinition(GarmentMeasurementKey.HEAD_CIRCUMFERENCE, MeasurementSection.CHILD, "دور سر از پیشانی و برجسته‌ترین قسمت پشت سر."),
        MeasurementFieldDefinition(GarmentMeasurementKey.PALM_CIRCUMFERENCE, MeasurementSection.CHILD, "دور پهن‌ترین قسمت کف دست، بدون انگشت شست؛ بر حسب سانتی‌متر."),
        MeasurementFieldDefinition(GarmentMeasurementKey.CHILD_HEIGHT, MeasurementSection.CHILD, "قد کودک بدون کفش."),
        // ثبت دو سمت مستقل است؛ این مقادیر با هم میانگین‌گیری یا جایگزین کلیدهای قدیمی نمی‌شوند.
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_LEFT, MeasurementSection.UPPER_BODY, "شیب سرشانه جلو در سمت چپ بدن؛ همان نقاط مرجع دستورالعمل شیب جلو را در این سمت اندازه بگیرید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_RIGHT, MeasurementSection.UPPER_BODY, "شیب سرشانه جلو در سمت راست بدن؛ با مقدار سمت چپ مقایسه شود، اما دو مقدار با هم ادغام نشوند."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_SHOULDER_SLOPE_LEFT, MeasurementSection.UPPER_BODY, "شیب سرشانه پشت در سمت چپ بدن؛ همان نقاط مرجع دستورالعمل شیب پشت را در این سمت اندازه بگیرید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_SHOULDER_SLOPE_RIGHT, MeasurementSection.UPPER_BODY, "شیب سرشانه پشت در سمت راست بدن؛ با مقدار سمت چپ مقایسه شود، اما دو مقدار با هم ادغام نشوند."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_STRAP_LEFT, MeasurementSection.UPPER_BODY, "طول مسیر بند جلو در سمت چپ؛ از نقطه اتصال گردن و سرشانه تا پایین نوار کمر در درز پهلو، روی سطح بدن و بدون کشش."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_STRAP_RIGHT, MeasurementSection.UPPER_BODY, "طول مسیر بند جلو در سمت راست؛ نقاط ابتدا و انتها باید دقیقاً با سمت چپ یکسان باشند."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SIDE_LENGTH_LEFT, MeasurementSection.UPPER_BODY, "طول پهلو در سمت چپ؛ از علامت زیر صفحه بازو تا نقطه کمر پهلو روی خط پهلو اندازه بگیرید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SIDE_LENGTH_RIGHT, MeasurementSection.UPPER_BODY, "طول پهلو در سمت راست؛ با همان نقاط مرجع سمت چپ اندازه بگیرید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_LEFT, MeasurementSection.UPPER_BODY, "عرض سرشانه جلو در سمت چپ؛ از نقطه گردن جلو تا نوک سرشانه چپ، با همان مسیر مرجع اندازه بگیرید."),
        MeasurementFieldDefinition(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT, MeasurementSection.UPPER_BODY, "عرض سرشانه جلو در سمت راست؛ از نقطه گردن جلو تا نوک سرشانه راست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT, MeasurementSection.UPPER_BODY, "عرض سرشانه پشت در سمت چپ؛ از نقطه گردن پشت تا نوک سرشانه چپ."),
        MeasurementFieldDefinition(GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT, MeasurementSection.UPPER_BODY, "عرض سرشانه پشت در سمت راست؛ از نقطه گردن پشت تا نوک سرشانه راست."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SHOULDER_LENGTH_LEFT, MeasurementSection.UPPER_BODY, "طول سرشانه چپ؛ از محل اتصال گردن و سرشانه تا نوک سرشانه چپ."),
        MeasurementFieldDefinition(GarmentMeasurementKey.SHOULDER_LENGTH_RIGHT, MeasurementSection.UPPER_BODY, "طول سرشانه راست؛ از محل اتصال گردن و سرشانه تا نوک سرشانه راست.")
    )

    /** فقط اندازه‌های بدن در دفتر مشتری ثبت می‌شوند؛ ابعاد لباس و کلیدهای قدیمی جدا هستند. */
    val entryFields: List<MeasurementFieldDefinition> =
        fields.filter { it.kind == MeasurementValueKind.BODY }

    private val byKey = fields.associateBy { it.key }

    fun definition(key: GarmentMeasurementKey): MeasurementFieldDefinition =
        byKey[key] ?: MeasurementFieldDefinition(
            key, MeasurementSection.SPECIAL, "اندازه را بر حسب سانتی‌متر وارد کنید.",
            MeasurementValueKind.LEGACY
        )

    /** فقط کلیدهای صریحاً تعریف‌شده به‌عنوان اندازه بدن پذیرفته می‌شوند. */
    fun isBodyMeasurement(key: GarmentMeasurementKey): Boolean =
        byKey[key]?.kind == MeasurementValueKind.BODY

    fun fieldsFor(garment: GarmentDefinition): List<MeasurementFieldDefinition> =
        garment.measurementKeys.map(::definition).sortedWith(
            compareBy<MeasurementFieldDefinition> { it.section.ordinal }
                .thenBy { fields.indexOf(it) }
        )

    /**
     * Existing customer values are prefilled for drafting, but only explicitly edited
     * body measurements belong in a newly timestamped measurement-history record.
     * Garment dimensions and untouched historical values must never be re-stamped.
     */
    fun bodyValuesChangedForSave(
        editedKeys: Set<GarmentMeasurementKey>,
        values: Map<GarmentMeasurementKey, Double>
    ): Map<GarmentMeasurementKey, Double> = values.filter { (key, value) ->
        key in editedKeys &&
            definition(key).kind == MeasurementValueKind.BODY &&
            value.isFinite() && value > 0.0 && value <= 500.0
    }

    fun validate(garment: GarmentDefinition, values: Map<GarmentMeasurementKey, Double>): List<String> =
        garment.measurementKeys.mapNotNull { key ->
            val value = values[key]
            when {
                value == null -> "اندازه «${key.label}» ثبت نشده است."
                !value.isFinite() || value <= 0.0 || value > 500.0 ->
                    "مقدار «${key.label}» باید عدد معتبر بر حسب سانتی‌متر باشد."
                else -> null
            }
        }
}
