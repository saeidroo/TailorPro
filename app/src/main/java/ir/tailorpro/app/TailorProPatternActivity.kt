package ir.tailorpro.app
import android.content.Context
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

/** موتور الگوسازی محلی؛ فایل‌ها از assets خوانده می‌شوند و هیچ درخواست شبکه‌ای مجاز نیست. */
class TailorProPatternActivity : ComponentActivity() {
    private var webView: WebView? = null
    private var pendingText: String? = null
    private var pageConfigured = false
    @Volatile private var savedDraftId: String? = null
    private val patternDatabase by lazy { TailorDatabase(this) }
    private val documentSaver = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val content = pendingText
        pendingText = null
        if (uri == null || content == null) return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                ?: error("فایل ذخیره نشد")
        }.onSuccess { Toast.makeText(this, "فایل ذخیره شد", Toast.LENGTH_SHORT).show() }
            .onFailure { Toast.makeText(this, "ذخیره فایل انجام نشد", Toast.LENGTH_LONG).show() }
    }
    inner class AndroidBridge {
        @JavascriptInterface fun saveText(name: String, content: String) {
            runOnUiThread {
                pendingText = content
                documentSaver.launch(name.substringAfterLast('/').ifBlank { "tailorpro-pattern.txt" })
            }
        }
        @JavascriptInterface fun savePatternDraft(sourceJson: String): String {
            return runCatching {
                val customerId = intent.getLongExtra(EXTRA_CUSTOMER_ID, -1L)
                val garmentId = intent.getStringExtra(EXTRA_GARMENT_ID).orEmpty()
                val category = intent.getStringExtra(EXTRA_GARMENT_CATEGORY).orEmpty()
                val garmentName = intent.getStringExtra(EXTRA_GARMENT_NAME).orEmpty()
                require(customerId > 0L) { "پرونده مشتری مشخص نیست." }
                patternDatabase.savePatternDraft(customerId, garmentId, category, garmentName, sourceJson)
            }.onSuccess { id ->
                savedDraftId = id
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, "پیش‌نویس الگو در پرونده مشتری ذخیره شد.", Toast.LENGTH_LONG).show() }
            }.onFailure { error ->
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, error.message ?: "ذخیره پیش‌نویس ناموفق بود.", Toast.LENGTH_LONG).show() }
            }.getOrDefault("")
        }
        @JavascriptInterface fun updatePatternDraft(id: String, sourceJson: String): String {
            return runCatching {
                require(id.isNotBlank() && id == savedDraftId) { "پیش‌نویس فعال پیدا نشد." }
                patternDatabase.updatePatternDraft(id, sourceJson).toString()
            }.onSuccess {
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, "نسخه جدید پیش‌نویس ذخیره شد.", Toast.LENGTH_SHORT).show() }
            }.onFailure { error ->
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, error.message ?: "به‌روزرسانی پیش‌نویس ناموفق بود.", Toast.LENGTH_LONG).show() }
            }.getOrDefault("")
        }
        @JavascriptInterface fun finalizePatternDraft(id: String): String {
            return runCatching {
                require(id.isNotBlank() && id == savedDraftId) { "ابتدا همین نسخه را ذخیره کنید." }
                patternDatabase.finalizePatternDraft(id).status.name
            }.onSuccess {
                savedDraftId = null
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, "الگو به‌عنوان نسخه نهایی تأیید شد.", Toast.LENGTH_LONG).show() }
            }.onFailure { error ->
                runOnUiThread { Toast.makeText(this@TailorProPatternActivity, error.message ?: "تأیید نهایی انجام نشد.", Toast.LENGTH_LONG).show() }
            }.getOrDefault("")
        }
        @JavascriptInterface fun printPage() {
            runOnUiThread {
                val view = webView ?: return@runOnUiThread
                val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                val attrs = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS).build()
                manager.print("TailorPro-Pattern", view.createPrintDocumentAdapter("TailorPro-Pattern"), attrs)
            }
        }
        @JavascriptInterface fun close() = runOnUiThread { finish() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pageConfigured = false
        val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        val model = intent.getStringExtra(EXTRA_MODEL)
        val measurements = intent.getStringExtra(EXTRA_MEASUREMENTS)
        val addon = runCatching { assets.open("tailorpro/addon.js").bufferedReader().use { it.readText() } }.getOrNull()
        val view = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(AndroidBridge(), "Android")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    if (request.url.host == ASSET_HOST) loader.shouldInterceptRequest(request.url)
                    else WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.host != ASSET_HOST
                override fun onPageFinished(view: WebView, url: String?) {
                    if (pageConfigured) return
                    pageConfigured = true
                    addon?.let { view.evaluateJavascript(it, null) }
                    if (!model.isNullOrBlank() && !measurements.isNullOrBlank()) {
                        runCatching {
                            org.json.JSONObject()
                                .put("model", model)
                                .put("measurements", org.json.JSONObject(measurements))
                        }.onSuccess { config ->
                            view.evaluateJavascript("window.tpConfigure && window.tpConfigure($config)") { result ->
                                if (result == null || result == "null" || result.contains("\"ok\":false")) {
                                    runOnUiThread {
                                        Toast.makeText(this@TailorProPatternActivity, "اتصال مدل و اندازه‌ها به موتور الگو ناموفق بود.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }.onFailure {
                            view.evaluateJavascript("window.tpConfigure && window.tpConfigure(null)", null)
                            Toast.makeText(this@TailorProPatternActivity, "اطلاعات ورودی الگو قابل خواندن نیست.", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        view.evaluateJavascript("window.tpConfigure && window.tpConfigure(null)", null)
                        Toast.makeText(this@TailorProPatternActivity, "مدل یا اندازه‌های الگو ارسال نشده‌اند.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        webView = view
        setContentView(view)
        view.loadUrl("https://$ASSET_HOST/assets/tailorpro/index.html")
    }
    override fun onDestroy() {
        webView?.apply { stopLoading(); removeJavascriptInterface("Android"); destroy() }
        webView = null
        super.onDestroy()
    }
    companion object {
        private const val ASSET_HOST = "appassets.androidplatform.net"
        private const val EXTRA_MODEL = "tailorpro.pattern.model"
        private const val EXTRA_MEASUREMENTS = "tailorpro.pattern.measurements"
        private const val EXTRA_CUSTOMER_ID = "tailorpro.pattern.customer_id"
        private const val EXTRA_GARMENT_ID = "tailorpro.pattern.garment_id"
        private const val EXTRA_GARMENT_CATEGORY = "tailorpro.pattern.garment_category"
        private const val EXTRA_GARMENT_NAME = "tailorpro.pattern.garment_name"
        fun intent(
            context: Context,
            customerId: Long,
            garmentId: String,
            garmentCategory: String,
            garmentName: String,
            measurementsJson: String,
            model: String? = null
        ) = android.content.Intent(context, TailorProPatternActivity::class.java)
            .putExtra(EXTRA_MODEL, model)
            .putExtra(EXTRA_MEASUREMENTS, measurementsJson)
            .putExtra(EXTRA_CUSTOMER_ID, customerId)
            .putExtra(EXTRA_GARMENT_ID, garmentId)
            .putExtra(EXTRA_GARMENT_CATEGORY, garmentCategory)
            .putExtra(EXTRA_GARMENT_NAME, garmentName)
    }
}