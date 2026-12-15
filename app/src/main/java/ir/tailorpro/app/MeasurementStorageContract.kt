package ir.tailorpro.app

/**
 * تبدیل مقدار enum ذخیره‌شده با خطای روشن؛ مقدار ناشناخته نباید به مقدار پیش‌فرض
 * یا اندازه دیگری تبدیل شود، چون این کار معنای سابقه اندازه‌گیری را عوض می‌کند.
 */
internal inline fun <reified T : Enum<T>> readStoredMeasurementEnum(
    rawValue: String,
    fieldName: String
): T = enumValues<T>().firstOrNull { it.name == rawValue }
    ?: throw IllegalStateException(
        "مقدار «$rawValue» برای فیلد «$fieldName» در سابقه اندازه‌گیری ناشناخته است؛ داده نیازمند بررسی است."
    )
