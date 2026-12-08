# ساختار استاندارد اندروید و آماده‌سازی انتشار TailorPro

## نتیجه ممیزی ساختار

ساختار فایل‌های Android در نسخه کامل پروژه، از نظر مسیرهای مورد انتظار Android Gradle Plugin درست است؛ بنابراین فایل‌های Kotlin را صرفاً برای ایجاد پوشه‌های ظاهری جابه‌جا نکردیم. مسیرهای فعلی از این الگو پیروی می‌کنند:

```text
TailorPro/
├── .github/
│   └── workflows/
│       └── android-build.yml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/ir/tailorpro/app/
│       │   ├── assets/
│       │   │   └── tailorpro/
│       │   └── res/
│       │       ├── drawable/
│       │       ├── drawable-nodpi/
│       │       └── values/
│       ├── test/java/ir/tailorpro/app/
│       └── androidTest/java/   (برای تست‌های واقعی دستگاه؛ هنوز تستی در این source set تعریف نشده)
├── assets/brand/              (فایل‌های اصلی طراحی و خروجی‌های برند)
├── docs/                      (مستندات پروژه؛ منبع build اندروید نیست)
├── external/SewFormer/        (Git submodule تحقیقاتی؛ وابستگی runtime اندروید نیست)
├── gradle/wrapper/
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── gradlew
├── gradlew.bat
└── .gitignore
```

### مرزهای مهم پوشه‌ها

- کد اجرایی Kotlin فقط در `app/src/main/java` قرار می‌گیرد.
- فایل‌های HTML/JavaScript که داخل اپ باز می‌شوند در `app/src/main/assets/tailorpro` نگهداری می‌شوند.
- آیکون، splash و theme در `app/src/main/res` قرار می‌گیرند.
- تست‌های JVM در `app/src/test` اجرا می‌شوند؛ تست‌های نیازمند گوشی یا emulator باید در `app/src/androidTest` قرار بگیرند.
- فایل SVG اصلی برند در ریشه `assets/brand` باقی می‌ماند؛ SVG منبع طراحی است و مستقیماً resource قابل‌استفاده Android نیست.
- SewFormer در `external/SewFormer` به‌عنوان submodule مستقل باقی می‌ماند و نباید به‌طور خودکار داخل APK کپی شود.
- `docs`، `scripts`، wrapper و فایل‌های Gradle در ریشه پروژه می‌مانند؛ این‌ها فایل‌های منبع اپ نیستند.

## اصلاحات انجام‌شده برای Build و انتشار

1. فایل‌های کامل پروژه Android به شاخه کاری برگردانده شدند؛ شاخه پیش‌فرض `main` در وضعیت ممیزی فقط ۱۰ فایل قابل‌ردیابی داشت و فایل‌های اصلی Gradle، Manifest، تست‌ها و بخش عمده کد اپ در آن موجود نبودند.
2. `.gitignore` اضافه شد تا `local.properties`، پوشه‌های build، فایل‌های IDE و کلیدهای امضای انتشار وارد Git نشوند.
3. تنظیم Gradle به نسخه‌های سازگار تغییر کرد: Android Gradle Plugin برابر 8.13.2، Kotlin برابر 2.3.21 و Gradle Wrapper برابر 8.13.
4. `compileSdk` و `targetSdk` روی API 36 تنظیم شدند. حداقل نسخه Android همچنان API 24 است.
5. نام اپ و theme به منابع Android منتقل شدند.
6. `release` build type و فایل R8/ProGuard اضافه شدند. Minification فعلاً خاموش است تا پس از تست نسخه minified روی دستگاه فعال شود.
7. GitHub Actions اکنون تست JVM را اجرا می‌کند و حتی در صورت شکست تست‌ها، تلاش می‌کند APK آزمایشی و AAB انتشار را بسازد تا وضعیت کد و بسته‌بندی جداگانه دیده شوند.
8. امضای AAB در CI اختیاری و مبتنی بر GitHub Secrets است؛ هیچ keystore یا رمز عبوری در مخزن قرار نمی‌گیرد.

## دستورات ساخت محلی

در ریشه مخزن و با JDK 17:

```bash
./gradlew --version
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:bundleRelease
```

در Windows:

```bat
gradlew.bat --version
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:assembleDebug
gradlew.bat :app:bundleRelease
```

خروجی‌ها:

- APK آزمایشی: `app/build/outputs/apk/debug/app-debug.apk`
- Android App Bundle: `app/build/outputs/bundle/release/app-release.aab`

## امضای نسخه انتشار

برای امضای AAB در GitHub Actions، این Secrets باید در تنظیمات مخزن تعریف شوند:

- `TAILORPRO_UPLOAD_KEYSTORE_BASE64`
- `TAILORPRO_UPLOAD_STORE_PASSWORD`
- `TAILORPRO_UPLOAD_KEY_ALIAS`
- `TAILORPRO_UPLOAD_KEY_PASSWORD`

Workflow فایل keystore را فقط در فضای موقت Runner بازسازی می‌کند. در نبود این Secrets، `bundleRelease` برای اعتبارسنجی بسته ساخته می‌شود اما AAB امضا نشده است و مستقیماً قابل بارگذاری در Google Play نیست.

## مواردی که عمداً هنوز انجام نشده‌اند

- کلید واقعی امضای انتشار ساخته یا ذخیره نشده است؛ ساخت کلید و پیکربندی Secrets باید با مالک حساب انتشار انجام شود.
- Minification/R8 روشن نشده است؛ باید پس از آزمون SQLCipher، ذخیره‌سازی، WebView و مسیرهای reflection روی یک release build بررسی شود.
- تست‌های UI و دستگاه هنوز در `androidTest` اضافه نشده‌اند.
- کلاس‌های Kotlin فعلاً در package اصلی `ir.tailorpro.app` قرار دارند. این برای Gradle و Android معتبر است؛ تفکیک آن‌ها به packageهای `ui`، `data`، `measurement`، `catalog`، `pattern` و `fabric` یک refactor معماری جداگانه است و برای جلوگیری از تغییر هم‌زمان منطق برنامه به این مرحله تحمیل نشده است.

## معیار پذیرش نهایی

انتشار فقط پس از این مراحل مجاز است:

1. همه تست‌های JVM سبز شوند.
2. APK روی حداقل یک emulator و یک گوشی واقعی نصب و smoke-test شود.
3. AAB با کلید upload واقعی امضا شود.
4. بازکردن پایگاه داده SQLCipher، WebView الگو، notification permission و چرخه عمر اپ روی Android 7 تا نسخه هدف بررسی شود.
5. خروجی AAB و نسخه آن در Play Console اعتبارسنجی شود.
