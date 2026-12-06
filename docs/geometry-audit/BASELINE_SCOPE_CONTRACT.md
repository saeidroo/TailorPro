# قرارداد محدوده Baseline هندسی TailorPro

وضعیت: **قرارداد ممیزی؛ Baseline نهایی Refactor هنوز تأیید نشده است.**

مبنای ممیزی: شاخه audit/readonly-geometry-observer و Snapshot تولیدشده در CI run 47691513932، با منبع هندسی اصلی 42b88b0757a9cac749c9419e2614f349faf337ef.

## ۱. دو لایه مستقل

### لایه A — Pre-Solver Bodice Geometry

این لایه وضعیت واقعی دو شیء PatternPieceGeometry را بلافاصله پس از ساخت frontBody و backBody و پیش از اندازه‌گیری حلقه آستین و اجرای Solver ثبت می‌کند.

دامنه:
- هر سه Fixture رسمی: w_blouse/small، w_shirt/medium، w_tunic/large
- قطعات front و back برای هر Fixture؛ در مجموع شش قطعه
- تمام فیلدهای خود PatternPieceGeometry و داده‌های تو در توی آن
- وضعیت notches دقیقاً همان‌طور که در لحظه مشاهده است؛ در Snapshot فعلی notches=[] است و باید حفظ شود.

فیلدهای PatternPieceGeometry که باید پوشش داده شوند:
- id, title
- edges به همراه id, segments, seamAllowanceCm
- darts به همراه id, apex, legStart, legEnd, attachmentLineId, foldDirection, excessSide, foldMethod, internalPathAnchors, internalLineAnchors
- internalLines و تمام نقاط مرتب آن‌ها
- notches و id, edgeId, offsetCm
- grainline شامل start و end یا مقدار null
- label شامل text, cutQuantity, cutOnFold
- internalPaths شامل شناسه و segmentهای مرتب

انواع Segment فعلی:
- Line: نقطه شروع و پایان
- CubicBezier: نقطه شروع، دو control point و نقطه پایان

**قانون ترتیب:** ترتیب pieces, edges, segments, darts, internalLines, internalPaths, notches بخشی از Snapshot است و نباید مرتب‌سازی یا نرمال‌سازی شود. شناسه‌ها جایگزین ترتیب نیستند.

### لایه B — Post-Solver Document

این لایه فقط از مقدار بازگشتی واقعی PatternDraftingEngine.draftBasicBlouse() ثبت می‌شود؛ هیچ مسیر جایگزین، بازسازی Notch، یا دور زدن Solver مجاز نیست.

فیلدهای سند:
- id, garmentId, designVersion, revision
- ترتیب و محتوای pieces
- seamPairs
- seamJoins شامل مسیرهای اول و دوم و expectedEaseCm

وضعیت مورد انتظار در اجرای فعلی:
| Fixture | Solver | Document | Final notches |
|---|---|---|---|
| w_blouse/small | EXPECTED_OUT_OF_RANGE | NOT_REACHED | NOT_REACHED |
| w_shirt/medium | EXPECTED_OUT_OF_RANGE | NOT_REACHED | NOT_REACHED |
| w_tunic/large | SUCCESS | RETURNED | از Document واقعی قابل ثبت |

در نتیجه، برای دو Fixture شکست‌خورده هیچ Final Notch یا Final Document وجود ندارد. مقدار notches=[] در لایه A فقط وضعیت واقعی قبل از Solver است و نباید به‌عنوان Notch نهایی تعبیر شود.

## ۲. محدودیت Serializer فعلی

Snapshot فعلی از PatternPieceGeometry.toString() استفاده می‌کند. این خروجی برای ثبت اولیه مفید است، اما قرارداد پایدار بین نسخه‌های Kotlin یا تغییرات Data Class محسوب نمی‌شود.

در این مرحله GeometrySnapshotSerializer V1 عمداً پیاده‌سازی نمی‌شود؛ طراحی آن پس از بسته‌شدن و تأیید دامنه Baseline انجام خواهد شد. تا آن زمان، Snapshot فعلی دست‌نخورده و به‌عنوان Artifact مشاهده‌ای نگهداری می‌شود.


## ۲-الف. دقت قرارداد Observer

امضای فعلی Observer از نوع تابعی با دو ورودی String است و محل فراخوانی آن frontBody.toString() و backBody.toString() را ارسال می‌کند؛ خود referenceهای PatternPieceGeometry به callback تحویل داده نمی‌شوند. بنابراین عبارت «دریافت مستقیم اشیای immutable» در توضیح کد دقیق نیست. Snapshot، نمایش متنی Data Classهای واقعی را ثبت می‌کند، نه یک serialization رسمی با schema مستقل.

این نکته رفتار هندسه را تغییر نمی‌دهد و در این مرحله اصلاح نمی‌شود؛ اما باید پیش از اتکا به Serializer V1 در قرارداد فنی Observer صریحاً لحاظ شود.

## ۳. یافته ممیزی درباره Baseline Guard موجود

PatternDraftingBaselineGuardTest.appendPiece() در نسخه فعلی edges, darts, internalLines, internalPaths و notches را بر اساس شناسه مرتب می‌کند. این رفتار برای fingerprint مستقل از ترتیب ممکن است مفید باشد، اما با قرارداد حفظ ترتیب واقعی سازگار نیست و به‌تنهایی نمی‌تواند مرجع برابری کامل Snapshot برای Builder Extraction باشد.

همچنین این Guard ابتدا همه Fixtureها را با فراخوانی عادی draftBasicBlouse() اجرا می‌کند؛ در نتیجه در Fixture اولی که Solver شکست می‌خورد، پیش از نوشتن Baseline متوقف می‌شود. این Guard جایگزین Observer یا Pre-Solver Snapshot نیست.

## ۴. ممنوعیت‌ها تا زمان تأیید Baseline

- شروع BodiceGeometryBuilder Extraction ممنوع است.
- اصلاح هندسه، Solver، ease، M→O، armhole یا خانواده منحنی تاج آستین در این شاخه ممنوع است.
- Notch مصنوعی یا Document بازسازی‌شده ممنوع است.
- تغییر PatternPieceGeometry یا رفتار مسیر Production ممنوع است.
- این شاخه فقط برای مستندسازی قرارداد و تست مشاهده‌پذیری است؛ main و شاخه اصلی دست‌نخورده می‌مانند.

## ۵. معیار خروج از این مرحله

1. Pre-Solver Snapshot هر شش قطعه و ورودی Fixtureها قابل بازیابی باشد.
2. Post-Solver manifest فقط خروجی واقعی Production را ثبت کند.
3. برای w_tunic، Document واقعی، ترتیب قطعات، Edgeها، Notchها و SeamJoinها ثبت شود.
4. برای دو Fixture شکست‌خورده، NOT_REACHED ثبت شود.
5. قرارداد حفظ ترتیب و تمام فیلدهای هندسی پیش از Serializer V1 تثبیت شود.
6. پس از آن Reviewer باید صریحاً تعیین کند که Baseline Refactor به‌صورت Pre-Solver-only پذیرفته می‌شود یا به جفت Pre + Post نیاز دارد.

تا تکمیل این معیارها، Baseline نهایی بسته نشده و Builder Extraction متوقف می‌ماند.
