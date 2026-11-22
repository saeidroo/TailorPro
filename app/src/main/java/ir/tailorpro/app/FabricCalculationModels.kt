package ir.tailorpro.app

/**
 * مدل‌های دامنه‌ای محاسبه متراژ.
 *
 * این مدل‌ها مستقل از Compose هستند تا UI، اسکن تصویر و موتور الگو
 * همگی از یک قرارداد داده‌ای استفاده کنند.
 */

enum class FabricLayer {
    MAIN,
    LINING,
    INTERFACING,
    FUSING,
    DECORATIVE
}

enum class FabricGrainRule {
    /** قطعه باید در راستای خواب پارچه قرار بگیرد. */
    WITH_GRAIN,
    /** چرخش ۹۰ درجه مجاز است. */
    ROTATABLE,
    /** جهت قطعه آزاد است؛ فقط در صورت تأیید الگو. */
    FREE
}

enum class PatternValidationStatus {
    DRAFT,
    TECHNICALLY_REVIEWED,
    SEW_TESTED
}

enum class FabricResultAccuracy {
    /** چیدمان واقعی قطعات الگو محاسبه شده و با نمونه‌دوزی تأیید شده است. */
    VALIDATED,
    /** الگو یا چیدمان هنوز تأیید فیزیکی نشده است. */
    ESTIMATE,
    /** داده کافی برای ارائه عدد قابل اتکا وجود ندارد. */
    INSUFFICIENT_DATA
}

data class FabricMaterialSpec(
    val name: String,
    val widthCm: Double,
    val shrinkagePercent: Double = 0.0,
    val patternRepeatLengthCm: Double = 0.0,
    val hasNap: Boolean = false,
    val hasDirectionalPrint: Boolean = false,
    val stripeOrCheckMatching: Boolean = false
) {
    fun validate(): List<String> = buildList {
        if (name.isBlank()) add("نام پارچه مشخص نشده است.")
        if (!widthCm.isFinite() || widthCm <= 0.0) add("عرض پارچه باید عددی بزرگ‌تر از صفر باشد.")
        if (!shrinkagePercent.isFinite() || shrinkagePercent !in 0.0..30.0) {
            add("درصد آب‌رفت باید بین صفر تا ۳۰ باشد.")
        }
        if (!patternRepeatLengthCm.isFinite() || patternRepeatLengthCm < 0.0) {
            add("تکرار طرح نمی‌تواند منفی باشد.")
        }
    }
}

data class GarmentSizeQuantity(
    val sizeLabel: String,
    val quantity: Int
)

data class GarmentMeasurementValues(
    /** همه اندازه‌ها بر حسب سانتی‌متر هستند. */
    val centimeters: Map<GarmentMeasurementKey, Double>
) {
    fun missing(required: Set<GarmentMeasurementKey>): Set<GarmentMeasurementKey> =
        required.filterTo(linkedSetOf()) { key ->
            val value = centimeters[key]
            value == null || !value.isFinite() || value <= 0.0 || value > 500.0
        }
}

data class PhotoScanReference(
    val imageUri: String,
    val detectedGarmentId: String? = null,
    val confidence: Double? = null,
    val requiresTailorConfirmation: Boolean = true
) {
    fun validate(): List<String> = buildList {
        if (imageUri.isBlank()) add("نشانی تصویر لباس معتبر نیست.")
        if (detectedGarmentId != null && detectedGarmentId.isBlank()) add("شناسه مدل تشخیص‌داده‌شده معتبر نیست.")
        if (confidence != null && (!confidence.isFinite() || confidence !in 0.0..1.0)) {
            add("میزان اطمینان تشخیص تصویر باید بین صفر و یک باشد.")
        }
    }
}

data class FabricCalculationRequest(
    val garmentId: String,
    val inputMode: GarmentInputMode,
    val measurements: GarmentMeasurementValues,
    val sizeQuantities: List<GarmentSizeQuantity>,
    val mainFabric: FabricMaterialSpec,
    val liningFabric: FabricMaterialSpec? = null,
    val cuttingAllowancePercent: Double = 0.0,
    val photoScan: PhotoScanReference? = null
) {
    fun validate(garment: GarmentDefinition): List<String> = buildList {
        if (garmentId != garment.id) add("مدل انتخاب‌شده با اطلاعات لباس مطابقت ندارد.")
        if (sizeQuantities.isEmpty()) add("حداقل یک سایز و تعداد لباس باید ثبت شود.")
        if (sizeQuantities.any { it.sizeLabel.isBlank() || it.quantity <= 0 }) {
            add("سایز هر ردیف و تعداد آن باید معتبر باشد.")
        }
        if (cuttingAllowancePercent !in 0.0..50.0) {
            add("درصد اضافه برش باید بین صفر تا ۵۰ باشد.")
        }
        addAll(mainFabric.validate())
        liningFabric?.let { addAll(it.validate()) }
        val missing = measurements.missing(garment.measurementKeys)
        if (missing.isNotEmpty()) {
            add("اندازه‌های لازم ثبت نشده‌اند: " + missing.joinToString("، ") { it.label })
        }
        if (inputMode == GarmentInputMode.PHOTO_SCAN && photoScan == null) {
            add("برای روش اسکن، تصویر لباس باید انتخاب شود.")
        }
        photoScan?.let {
            addAll(it.validate())
            if (!it.detectedGarmentId.isNullOrBlank() && it.detectedGarmentId != garmentId) {
                add("مدل تشخیص‌داده‌شده از تصویر با مدل انتخاب‌شده مطابقت ندارد.")
            }
        }
    }
}

/** قطعه الگو؛ ابعاد باید پس از اعمال آزادی و مقدار درز تعریف‌شده در الگو ثبت شوند. */
data class PatternPieceDefinition(
    val id: String,
    val title: String,
    val layer: FabricLayer,
    val quantityPerGarment: Int,
    val widthCm: Double,
    val heightCm: Double,
    val grainRule: FabricGrainRule = FabricGrainRule.WITH_GRAIN,
    val canNestInsideAnotherPiece: Boolean = false
) {
    fun validate(): List<String> = buildList {
        if (id.isBlank() || title.isBlank()) add("شناسه و نام قطعه الگو الزامی است.")
        if (quantityPerGarment <= 0) add("تعداد قطعه باید بیشتر از صفر باشد.")
        if (!widthCm.isFinite() || widthCm <= 0.0 || !heightCm.isFinite() || heightCm <= 0.0) {
            add("ابعاد قطعه الگو باید معتبر و بر حسب سانتی‌متر باشند.")
        }
    }
}

data class PatternProfile(
    val id: String,
    val garmentId: String,
    val methodName: String,
    val revision: Int,
    val validationStatus: PatternValidationStatus,
    val pieces: List<PatternPieceDefinition>
) {
    val isSewTested: Boolean get() = validationStatus == PatternValidationStatus.SEW_TESTED

    fun validate(): List<String> = buildList {
        if (id.isBlank() || garmentId.isBlank() || methodName.isBlank()) {
            add("شناسه الگو، مدل لباس و نام متد الزامی است.")
        }
        if (revision <= 0) add("نسخه الگو باید بزرگ‌تر از صفر باشد.")
        if (pieces.isEmpty()) add("الگو هنوز قطعه‌ای ندارد.")
        pieces.forEach { addAll(it.validate()) }
        if (pieces.map { it.id }.distinct().size != pieces.size) {
            add("شناسه قطعات الگو باید یکتا باشد.")
        }
    }
}

/** خروجی چیدمان؛ این داده باید توسط موتور چیدمان قطعات تولید شود، نه ضریب تخمینی. */
data class FabricLayerLayout(
    val layer: FabricLayer,
    val fabricWidthCm: Double,
    val usedLengthCm: Double,
    val placedPieceIds: List<String>,
    val layoutNotes: List<String> = emptyList()
) {
    fun validate(): List<String> = buildList {
        if (!fabricWidthCm.isFinite() || fabricWidthCm <= 0.0) add("عرض پارچه در چیدمان نامعتبر است.")
        if (!usedLengthCm.isFinite() || usedLengthCm < 0.0) add("طول مصرفی چیدمان نامعتبر است.")
        if (placedPieceIds.isEmpty()) add("چیدمان باید دست‌کم یک قطعه الگو داشته باشد.")
        if (placedPieceIds.any { it.isBlank() }) add("شناسه قطعات چیدمان نباید خالی باشد.")
        if (placedPieceIds.distinct().size != placedPieceIds.size) add("شناسه قطعات در یک چیدمان نباید تکراری باشد.")
    }
}

data class FabricLayerTotal(
    val layer: FabricLayer,
    val baseMeters: Double,
    val shrinkageMeters: Double,
    val cuttingAllowanceMeters: Double,
    val finalMeters: Double,
    val layout: FabricLayerLayout? = null
) {
    fun validate(): List<String> = buildList {
        val values = listOf(baseMeters, shrinkageMeters, cuttingAllowanceMeters, finalMeters)
        if (values.any { !it.isFinite() || it < 0.0 }) {
            add("مقادیر متراژ هر لایه باید عددی معتبر و غیرمنفی باشند.")
        } else if (kotlin.math.abs(finalMeters - (baseMeters + shrinkageMeters + cuttingAllowanceMeters)) > 0.01) {
            add("جمع متراژ نهایی لایه با اجزای آن مطابقت ندارد.")
        }
        layout?.let {
            if (it.layer != layer) add("نوع لایه چیدمان با لایه محاسبه‌شده مطابقت ندارد.")
            addAll(it.validate())
            if (it.usedLengthCm.isFinite() && kotlin.math.abs(it.usedLengthCm / 100.0 - baseMeters) > 0.01) {
                add("طول چیدمان با متراژ پایه لایه مطابقت ندارد.")
            }
        }
    }
}

data class FabricCalculationResult(
    val garmentId: String,
    val layerTotals: List<FabricLayerTotal>,
    val totalMeters: Double,
    val accuracy: FabricResultAccuracy,
    val warnings: List<String>,
    val patternProfileId: String? = null,
    val patternRevision: Int? = null,
    val patternValidationStatus: PatternValidationStatus? = null
) {
    fun validate(): List<String> = buildList {
        if (garmentId.isBlank()) add("مدل لباس در نتیجه محاسبه مشخص نیست.")
        if (layerTotals.isEmpty()) add("هیچ لایه پارچه‌ای در نتیجه ثبت نشده است.")
        if (layerTotals.map { it.layer }.distinct().size != layerTotals.size) {
            add("هر لایه پارچه باید فقط یک بار در نتیجه ثبت شود.")
        }
        layerTotals.forEach { addAll(it.validate()) }
        if (accuracy == FabricResultAccuracy.VALIDATED) {
            if (patternProfileId.isNullOrBlank() || patternRevision == null || patternRevision <= 0 ||
                patternValidationStatus != PatternValidationStatus.SEW_TESTED) {
                add("نتیجه قطعی فقط با نسخه الگوی ثبت‌شده و نمونه‌دوزی‌شده مجاز است.")
            }
            if (layerTotals.any { it.layout == null || it.layout.validate().isNotEmpty() }) {
                add("برای نتیجه قطعی، چیدمان معتبر تمام لایه‌های پارچه لازم است.")
            }
        }
        if (!totalMeters.isFinite() || totalMeters < 0.0) {
            add("متراژ کل باید عددی معتبر و غیرمنفی باشد.")
        } else if (kotlin.math.abs(totalMeters - layerTotals.sumOf { it.finalMeters }) > 0.01) {
            add("متراژ کل با مجموع لایه‌های پارچه مطابقت ندارد.")
        }
        if (accuracy == FabricResultAccuracy.INSUFFICIENT_DATA && totalMeters > 0.0) {
            add("وقتی داده کافی وجود ندارد نباید متراژ قطعی نمایش داده شود.")
        }
    }
}
