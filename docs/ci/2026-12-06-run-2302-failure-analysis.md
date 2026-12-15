# تحلیل شکست CI شماره 2302 — 2026-12-06

## وضعیت اجرای واقعی
- شاخه: `work/pattern-engine-completion`
- commit اجراشده: `5846ec2650b43f8833187039364fa5b1dc346b11`
- workflow run: [47695831085](https://github.com/saeidroo/TailorPro/actions/runs/47695831085)
- فرمان: `./gradlew --no-daemon testDebugUnitTest`
- نتیجه: 834 تست اجرا شد؛ 200 تست شکست خورد.
- کامپایل Kotlin و بررسی تطبیق پروفایل‌های Kotlin/JavaScript موفق بود.
- گزارش JUnit با موفقیت در artifact با نام `tailorpro-junit-reports` ذخیره شد.
- APK ساخته نشد، چون مرحله ساخت به شکست تست‌ها وابسته و skip شد.

## توزیع شکست‌ها
| مجموعه تست | شکست |
|---|---:|
| PatternSubdivisionGraphTest | 65 |
| PatternDraftingEngineTest | 51 |
| PatternMixedBoundaryOffsetTest | 20 |
| PatternGeometryTest | 14 |
| PatternCurveSamplerTest | 13 |
| CustomerPatternDraftAdapterTest | 5 |
| BasicTopPatternDraftingTest | 4 |
| PatternDocumentJsonCodecTest | 4 |
| PatternGeometryMetricsTest | 4 |
| PatternVariableEdgeOffsetTest | 4 |
| PatternWalkingContactSolverTest | 4 |
| MeasurementSessionValidatorTest | 3 |
| PatternEngineCatalogTest | 3 |
| CatalogValidationTest | 2 |
| PatternCurveSamplerTestKt | 1 |
| PatternWalkingPathLocationResolverTest | 1 |
| StandardSizingPatternInputMapperTest | 1 |
| StandardSizingProfileTest | 1 |

## علت‌های قابل مشاهده در XML
1. **مسیر اصلی رسم بالاتنه/آستین:** 95 شکست با پیام
   `Armhole length cannot be matched by the supported sleeve-cap curve family`
   و stack trace به `PatternDraftingEngine.fitSleeveCapHalf` در خط 849 می‌رسد. این خطا مانع ساخت سند الگو می‌شود و باعث شکست آبشاری تست‌هایی شده که برای ساخت fixture از موتور native استفاده می‌کنند؛ بنابراین همه 65 شکست گراف را نباید به‌عنوان 65 عیب مستقل گراف تفسیر کرد.
2. **تقاطع و طبقه‌بندی منحنی‌ها:** چند تست `PatternCurveSampler` به‌جای تماس گسسته، نتیجه `AMBIGUOUS` گرفته‌اند؛ همچنین آزمون‌های ریشه‌های نزدیک، مختصات بزرگ و همگرایی طول قوس شکست دارند.
3. **آفست مرزهای مختلط:** 17 شکست با پیام «هیچ ترکیب اتصال Offset، مرز ساده و با جهت معتبر تولید نکرد.» دیده می‌شود؛ این خانواده باید جداگانه با fixture مستقل بررسی شود.
4. **اعتبارسنجی مرز و توپولوژی:** پیام‌هایی دربارهٔ خودتقاطع، تماس اضافی منحنی‌های Bézier مجاور، چرخهٔ دارای یال ناموجود و مالکیت face ثبت شده‌اند. پس از رفع مانع fixture بالاتنه باید با تست‌های مستقل و داده‌های مصنوعیِ صریح (صرفاً تست، نه دادهٔ آموزشی/تولیدی) بازآزمایی شوند.
5. **قرارداد اندازه‌گیری/کاتالوگ:** تعدادی تست مستقل دربارهٔ fallback ستون‌های قدیمی مشتری، تعداد خطاهای اعتبارسنجی، و نگاشت پروفایل مدل‌ها شکست خورده‌اند. این‌ها نباید با اصلاح هندسه پوشانده شوند.
6. **JSON سند الگو:** چهار تست round-trip و رد ورودی‌های عددی نامعتبر شکست دارند و باید با diff دقیق سند بررسی شوند.

## محدودیت انتساب
این اجرا به‌تنهایی ثابت نمی‌کند که تمام 200 شکست توسط commit اخیر ایجاد شده‌اند. برای تعیین regression باید همان suite روی والد شاخه یا commit پایهٔ قابل‌مقایسه اجرا شود و نتیجه‌ها به‌صورت test-id به test-id مقایسه شوند. تا قبل از این مقایسه، تغییرات هندسه/توپولوژی نباید به‌صورت حدسی اعمال شوند.

## ترتیب اصلاح و معیار عبور
1. تثبیت fixtureهای مستقل و اجرای baseline روی commit والد؛ استخراج تعداد شکست‌های جدید/قدیمی.
2. رفع هندسهٔ آستین با روش منبع‌محور و walking واقعی جلو/پشت؛ عدم تغییر اندازه‌های بدن یا جعل آزادی.
3. اجرای مجدد تست‌های مستقل Bézier و offset؛ رفع هر خانواده با تست کوچک و قابل بازتولید.
4. اجرای مستقل تست‌های topology/subdivision با fixtureهای هندسی مستقیم، نه وابسته به تولید بلوز.
5. رفع قراردادهای اندازه‌گیری، adapter و JSON در تغییرات مجزا.
6. اجرای کل unit tests، سپس assembleDebug و تأیید artifact APK.

## تصمیم ایمنی
هیچ تغییری در `main` انجام نشده است. این سند فقط یافته‌های تأییدشدهٔ CI را ثبت می‌کند؛ هیچ شکست یا APK موفق اعلام نشده است.


## تأیید تکرارپذیری در CI شماره 2304
اجرای CI شماره 2304 روی commit مستندات، همان نتیجهٔ عددی را تکرار کرد:
- 834 تست، 200 شکست/خطا.
- 95 مورد دقیقاً با پیام عدم امکان تطبیق طول حلقه در خانوادهٔ منحنی تاج آستین.
- 37 تست از `PatternSubdivisionGraphTest` و 4 تست از `BasicTopPatternDraftingTest` و 3 تست از `CustomerPatternDraftAdapterTest` نیز هنگام ساخت fixture بلوز/مدل native با همان خطای آستین متوقف شدند. این 44 تست downstream هستند و فعلاً شاهدی بر نقص مستقل subdivision محسوب نمی‌شوند.
- در `PatternSubdivisionGraphTest` تعداد 28 تست دیگر با خطاهای متفاوت باقی می‌مانند؛ این‌ها باید پس از جداسازی fixture و اجرای مستقل بررسی شوند.
- خانوادهٔ offset مختلط 17 مورد با پیام شکست اتصال معتبر دارد.
- منحنی‌ها: 7 مورد `DISCRETE` در برابر `AMBIGUOUS`، 2 مورد تماس چندگانه در برابر `AMBIGUOUS`، و 6 مورد برخورد/تماس اضافی Bézier مجاور.

این تکرار نشان می‌دهد commit مستندسازی، شکست‌های موجود را تغییر نداده است. هنوز مقایسهٔ کنترل‌شده با اجرای همان تست‌ها روی commit پایه انجام نشده؛ بنابراین نسبت‌دادن 200 مورد به تغییرات شاخه مجاز نیست.

لینک اجرای تکراری: https://github.com/saeidroo/TailorPro/actions/runs/47696260518
