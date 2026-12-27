package com.abody.ps4transfer

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class UsageGuideActivity : Activity() {
    companion object {
        const val EXTRA_LANGUAGE = "usage_language"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val language = intent.getStringExtra(EXTRA_LANGUAGE) ?: "system"
        val localeLanguage = if (language == "system") java.util.Locale.getDefault().language else language
        val isArabic = localeLanguage == "ar"
        val isSpanish = localeLanguage == "es"
        val backgroundColor = Color.rgb(11, 18, 32)
        val cardColor = Color.rgb(22, 33, 58)
        val muted = Color.rgb(168, 182, 200)
        val accent = Color.rgb(47, 128, 237)

        fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
        fun label(value: String, size: Float, color: Int, bold: Boolean): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                if (bold) typeface = Typeface.DEFAULT_BOLD
                gravity = if (isArabic) Gravity.RIGHT else Gravity.LEFT
                textDirection = if (isArabic) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
                setPadding(dp(2), dp(3), dp(2), dp(3))
            }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
            layoutDirection = if (isArabic) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val back = Button(this).apply {
            text = when {
                isArabic -> "رجوع"
                isSpanish -> "Volver"
                else -> "Back"
            }
            isAllCaps = false
            setTextColor(Color.WHITE)
            this.background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { finish() }
        }
        header.addView(back, LinearLayout.LayoutParams(dp(104), dp(48)))
        val heading = label(
            when {
                isArabic -> "طريقة الاستخدام"
                isSpanish -> "Guía de uso"
                else -> "How to use"
            }, 20f, Color.WHITE, true
        ).apply { gravity = Gravity.CENTER }
        header.addView(heading, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(header)

        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(28))
        }
        val sections = when {
            isArabic -> listOf(
                "🏠 الرئيسية ومركز النقل" to "اختر الملفات أولاً لإضافتها إلى قائمة الانتظار. لن يبدأ الإرسال حتى تضغط «بدء النقل». راقب التقدم والسرعة والبيانات المنقولة والوقت المتبقي.",
                "🔌 الاتصال بجهاز PS4" to "أدخل عنوان IP لجهاز PS4 ومنفذ FTP الذي يعمل على الجهاز (غالباً 2121)، ثم اضغط اختبار الاتصال. يجب أن يكون الهاتف وPS4 على الشبكة نفسها وأن يكون خادم FTP مفعّلاً.",
                "📁 ملفات الهاتف وPS4" to "اختر تبويب الهاتف أو PS4. اضغط مطولاً على الملف لعرض الخيارات. استخدم نسخ ثم انتقل إلى المجلد المطلوب واضغط لصق. زر الرجوع بجانب مسار المجلد يصعد إلى المجلد السابق.",
                "🎮 تطبيقات PS4" to "ابحث باسم التطبيق أو اختر الفئة. قائمة ⋮ تتيح تغيير طريقة العرض والترتيب والتصفية. اقرأ المتطلبات والتوافق قبل التثبيت؛ بعض التطبيقات تتطلب GoldHEN أو إصدار نظام محدداً.",
                "⬇️ التنزيل والتثبيت المباشر" to "التنزيل إلى الهاتف يُضاف إلى المهام ولا يبدأ إلا عند الضغط على «بدء النقل». التثبيت المباشر من قائمة التطبيقات يرسل ملف PKG إلى خادم Remote Package Installer على PS4، ويتطلب تشغيل الخادم على الجهاز.",
                "⏸️ الإيقاف والاستئناف والإلغاء" to "يمكن إيقاف النقل مؤقتاً واستئنافه أو إلغاؤه من واجهة التطبيق أو إشعار النقل. بعد الإلغاء، افحص مجلد الوجهة واحذف أي ملف جزئي قبل إعادة المحاولة.",
                "⚡ تحسين سرعة النقل" to "استخدم شبكة Wi‑Fi بتردد 5 GHz إن توفر، وقرّب الهاتف وPS4 من الراوتر، وأوقف التنزيلات الأخرى. السرعة الفعلية تعتمد على الهاتف والراوتر وخادم FTP وقرص PS4؛ لا توجد سرعة مضمونة.",
                "🛡️ حل المشكلات" to "عند فشل الاتصال تحقق من IP والمنفذ وتشغيل FTP. عند فشل التثبيت تحقق من تشغيل Remote Package Installer وصحة ملف PKG والمساحة المتاحة. احتفظ برسالة الخطأ عند إرسال بلاغ."
            )
            isSpanish -> listOf(
                "🏠 Inicio y transferencias" to "Selecciona archivos para añadirlos a la cola. La transferencia no comienza hasta pulsar «Iniciar transferencia». Comprueba el progreso, la velocidad, los datos enviados y el tiempo restante.",
                "🔌 Conectar con PS4" to "Introduce la dirección IP de la PS4 y el puerto FTP activo (normalmente 2121), y pulsa Probar conexión. El teléfono y la consola deben estar en la misma red y el servidor FTP debe estar activo.",
                "📁 Archivos del teléfono y PS4" to "Elige la pestaña Teléfono o PS4. Mantén pulsado un archivo para ver sus acciones. Usa Copiar, abre la carpeta de destino y pulsa Pegar. El botón Volver, junto a la ruta, sube a la carpeta anterior.",
                "🎮 Aplicaciones PS4" to "Busca una aplicación o elige una categoría. El menú ⋮ permite cambiar la vista, ordenar y filtrar. Lee los requisitos y la compatibilidad antes de instalar; algunas aplicaciones necesitan GoldHEN o un firmware concreto.",
                "⬇️ Descarga e instalación directa" to "Las descargas al teléfono se añaden a las tareas y solo empiezan al pulsar «Iniciar transferencia». La instalación directa envía el PKG al servidor Remote Package Installer de la PS4, que debe estar activo.",
                "⏸️ Pausar, reanudar y cancelar" to "Puedes pausar, reanudar o cancelar desde la aplicación o la notificación. Después de cancelar, revisa la carpeta de destino y elimina cualquier archivo parcial antes de volver a intentarlo.",
                "⚡ Mejorar la velocidad" to "Usa Wi‑Fi de 5 GHz si está disponible, acerca ambos dispositivos al router y detén otras descargas. La velocidad depende del teléfono, el router, el servidor FTP y el disco de la PS4; no se garantiza una velocidad concreta.",
                "🛡️ Solución de problemas" to "Si falla la conexión, comprueba la IP, el puerto y el servidor FTP. Si falla la instalación, comprueba Remote Package Installer, el archivo PKG y el espacio disponible. Conserva el mensaje de error para informar del problema."
            )
            else -> listOf(
                "🏠 Home and transfer center" to "Select files to add them to the queue. Sending does not begin until you press Start transfer. Monitor progress, speed, transferred data and estimated time remaining.",
                "🔌 Connect to PS4" to "Enter the PS4 IP address and the active FTP port (usually 2121), then tap Test connection. The phone and PS4 must be on the same network and the FTP server must be running.",
                "📁 Phone and PS4 files" to "Choose the Phone or PS4 tab. Long-press a file to view its actions. Choose Copy, open the destination folder and tap Paste. The Back button beside the path moves to the parent folder.",
                "🎮 PS4 applications" to "Search by application name or choose a category. The ⋮ menu changes the view, sorting and filters. Read requirements and compatibility notes before installing; some apps require GoldHEN or a specific firmware.",
                "⬇️ Download and direct install" to "Downloads to the phone are queued and start only after you press Start transfer. Direct install sends a PKG to the PS4 Remote Package Installer server, which must be running on the console.",
                "⏸️ Pause, resume and cancel" to "Pause, resume or cancel from the app or transfer notification. After cancelling, check the destination folder and remove any partial file before retrying.",
                "⚡ Improve transfer speed" to "Use 5 GHz Wi‑Fi if available, keep the phone and PS4 close to the router, and stop other downloads. Actual speed depends on the phone, router, FTP server and PS4 drive; no speed is guaranteed.",
                "🛡️ Troubleshooting" to "If connection fails, check the IP, port and FTP server. If installation fails, check Remote Package Installer, the PKG file and available storage. Keep the error message when submitting a report."
            )
        }

        for ((title, description) in sections) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(cardColor)
                    cornerRadius = dp(16).toFloat()
                }
            }
            card.addView(label(title, 16f, Color.WHITE, true))
            val detail = label(description, 14f, muted, false)
            detail.setLineSpacing(dp(3).toFloat(), 1f)
            val detailParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            detailParams.topMargin = dp(7)
            card.addView(detail, detailParams)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(12)
            body.addView(card, params)
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }
}
