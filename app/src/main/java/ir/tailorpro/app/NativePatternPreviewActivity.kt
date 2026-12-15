package ir.tailorpro.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Read-only preview/export surface for native centimetre-based draft documents. */
class NativePatternPreviewActivity : ComponentActivity() {
    private var pendingSvg: String? = null
    private var preview: WebView? = null

    private val saveSvg = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        val svg = pendingSvg
        pendingSvg = null
        if (uri == null || svg == null) return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(svg.toByteArray(Charsets.UTF_8)) }
                ?: error("فایل ذخیره نشد")
        }.onSuccess {
            Toast.makeText(this, "فایل SVG الگو ذخیره شد.", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "ذخیره فایل انجام نشد.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "پیش‌نمایش الگوی پایه" }
        val svg = intent.getStringExtra(EXTRA_SVG).orEmpty()
        if (!svg.startsWith("<svg")) {
            Toast.makeText(this, "اطلاعات الگو معتبر نیست.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
        }
        root.addView(TextView(this).apply {
            text = "$title\nپیش‌نویس آزمایشی — واحد سانتی‌متر\nخطوط فعلی مرز دوخت‌اند؛ زاپاس به‌صورت کانتور برش رسم نشده و این خروجی آماده برش نیست."
            textSize = 16f
            setPadding(8, 8, 8, 12)
        })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Button(this).apply {
            text = "ذخیره SVG"
            setOnClickListener {
                pendingSvg = svg
                saveSvg.launch("tailorpro-pattern.svg")
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(Button(this).apply {
            text = "چاپ"
            setOnClickListener {
                val view = preview ?: return@setOnClickListener
                val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                manager.print("TailorPro-Native-Pattern", view.createPrintDocumentAdapter("TailorPro-Native-Pattern"), attributes)
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = false
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            loadDataWithBaseURL(
                null,
                "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>" +
                    "<style>html,body{margin:0;padding:0;background:#fff}svg{display:block;width:100%;height:auto}</style>" +
                    "</head><body>$svg</body></html>",
                "text/html",
                "UTF-8",
                null
            )
        }
        preview = webView
        root.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onDestroy() {
        preview?.apply { stopLoading(); destroy() }
        preview = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_TITLE = "tailorpro.native_pattern.title"
        private const val EXTRA_SVG = "tailorpro.native_pattern.svg"

        fun intent(context: Context, title: String, svg: String): Intent =
            Intent(context, NativePatternPreviewActivity::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SVG, svg)
    }
}
