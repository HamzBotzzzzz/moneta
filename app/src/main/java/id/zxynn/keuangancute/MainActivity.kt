package id.zxynn.keuangancute

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * MONETA — Your Personal Money Space.
 * Native Kotlin, UI programmatic, tanpa AndroidX/Compose.
 * Storage transaksi memakai file & key lama ("dompet_cute" / "transactions")
 * supaya upgrade dari versi sebelumnya tidak kehilangan data.
 */
class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("dompet_cute", Context.MODE_PRIVATE) }
    private var transactions: MutableList<Transaction> = mutableListOf()

    private lateinit var theme: MonetaTheme
    private var profileName: String = ""
    private var profileStatus: String = ""
    private var onboardingDone: Boolean = false
    private var animationsPref: Boolean = true
    private var currencyStyle: CurrencyStyle = CurrencyStyle.RP

    private enum class Tab { HOME, ANALYTICS, SETTINGS }
    private enum class Period { DAYS_7, DAYS_30, MONTHS_12 }

    private var currentTab: Tab = Tab.HOME
    private var period: Period = Period.DAYS_7
    private var showAllTransactions: Boolean = false

    private lateinit var root: FrameLayout
    private var contentScroll: ScrollView? = null
    private var contentColumn: LinearLayout? = null

    companion object {
        private const val KEY_TRANSACTIONS = "transactions"
        private const val KEY_THEME = "moneta_theme"
        private const val KEY_NAME = "moneta_profile_name"
        private const val KEY_STATUS = "moneta_profile_status"
        private const val KEY_ONBOARDING = "moneta_onboarding_done"
        private const val KEY_ANIMATIONS = "moneta_animations"
        private const val KEY_CURRENCY = "moneta_currency_style"

        private val CATEGORY_ICONS = mapOf(
            "Makan" to R.drawable.ic_utensils,
            "Transport" to R.drawable.ic_car,
            "Belanja" to R.drawable.ic_bag,
            "Tagihan" to R.drawable.ic_receipt,
            "Hiburan" to R.drawable.ic_music,
            "Kesehatan" to R.drawable.ic_heart,
            "Gaji" to R.drawable.ic_briefcase,
            "Lainnya" to R.drawable.ic_grid
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSettings()
        loadTransactions()
        root = FrameLayout(this)
        setContentView(root)
        applySystemBars()
        showSplash()
    }

    // ---------- settings & persistence ----------

    private fun loadSettings() {
        theme = MonetaThemes.byId(prefs.getString(KEY_THEME, null))
        profileName = prefs.getString(KEY_NAME, "") ?: ""
        profileStatus = prefs.getString(KEY_STATUS, "") ?: ""
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING, false)
        animationsPref = prefs.getBoolean(KEY_ANIMATIONS, true)
        currencyStyle = if (prefs.getString(KEY_CURRENCY, "RP") == "IDR") {
            CurrencyStyle.IDR
        } else CurrencyStyle.RP
    }

    private fun loadTransactions() {
        val raw = prefs.getString(KEY_TRANSACTIONS, null)
        if (raw == null) {
            transactions = seedTransactions().toMutableList()
            saveTransactions()
            return
        }
        transactions = mutableListOf()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                transactions.add(
                    Transaction(
                        id = obj.getLong("id"),
                        title = obj.getString("title"),
                        amount = obj.getLong("amount"),
                        type = if (obj.getString("type") == "INCOME") TxType.INCOME
                        else TxType.EXPENSE,
                        category = obj.getString("category"),
                        timestamp = obj.getLong("timestamp")
                    )
                )
            }
        } catch (e: Exception) {
            transactions = mutableListOf()
        }
    }

    private fun saveTransactions() {
        val array = JSONArray()
        for (tx in transactions) {
            array.put(
                JSONObject()
                    .put("id", tx.id)
                    .put("title", tx.title)
                    .put("amount", tx.amount)
                    .put("type", tx.type.name)
                    .put("category", tx.category)
                    .put("timestamp", tx.timestamp)
            )
        }
        prefs.edit().putString(KEY_TRANSACTIONS, array.toString()).apply()
    }

    private fun seedTransactions(): List<Transaction> {
        val now = System.currentTimeMillis()
        fun daysAgo(days: Int, hour: Int): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, -days)
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, 15)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        var nextId = 1L
        fun tx(title: String, amount: Long, type: TxType, category: String, days: Int, hour: Int) =
            Transaction(nextId++, title, amount, type, category, daysAgo(days, hour))

        return listOf(
            tx("Gaji bulanan", 3_500_000, TxType.INCOME, "Gaji", 6, 9),
            tx("Belanja mingguan", 285_000, TxType.EXPENSE, "Belanja", 5, 16),
            tx("Kopi & roti", 38_000, TxType.EXPENSE, "Makan", 4, 10),
            tx("Bensin motor", 50_000, TxType.EXPENSE, "Transport", 3, 8),
            tx("Freelance desain", 750_000, TxType.INCOME, "Lainnya", 2, 14),
            tx("Makan siang", 32_000, TxType.EXPENSE, "Makan", 2, 12),
            tx("Streaming musik", 54_900, TxType.EXPENSE, "Hiburan", 1, 20),
            tx("Nasi ayam geprek", 18_000, TxType.EXPENSE, "Makan", 0, 12),
            tx("Ojek online", 16_500, TxType.EXPENSE, "Transport", 0, 17)
        )
    }

    private fun animationsEnabled(): Boolean {
        if (!animationsPref) return false
        val scale = try {
            Settings.Global.getFloat(
                contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            )
        } catch (e: Exception) {
            1f
        }
        return scale != 0f
    }

    private fun money(amount: Long): String = FinanceLogic.formatMoney(amount, currencyStyle)

    private fun applySystemBars() {
        window.statusBarColor = theme.bg
        window.navigationBarColor = theme.bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (theme.isDark) 0
        else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    // ---------- UI helpers ----------

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun oval(color: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }

    private fun text(
        value: String,
        sizeSp: Float,
        color: Int = theme.ink,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        else Typeface.SANS_SERIF
        includeFontPadding = false
    }

    private fun icon(resId: Int, color: Int, sizeDp: Int = 22): ImageView =
        ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(color)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

    private fun card(paddingDp: Int = 18): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(theme.surface, 24, theme.border)
        elevation = dp(1).toFloat()
        setPadding(dp(paddingDp), dp(paddingDp), dp(paddingDp), dp(paddingDp))
    }

    private fun LinearLayout.addSpaced(view: View, topDp: Int) {
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(topDp)
        addView(view, params)
    }

    private fun sectionTitle(title: String, subtitle: String? = null): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 17f, theme.ink, bold = true))
            if (subtitle != null) {
                val sub = text(subtitle, 12.5f, theme.muted)
                val p = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                p.topMargin = dp(3)
                addView(sub, p)
            }
        }

    private fun pressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            if (animationsEnabled()) {
                when (event.action) {
                    MotionEvent.ACTION_DOWN ->
                        v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
                }
            }
            false
        }
    }

    private fun animateIn(view: View, delayMs: Long = 0) {
        if (!animationsEnabled()) return
        view.alpha = 0f
        view.translationY = dp(14).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delayMs)
            .setDuration(380)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun staggerChildren(container: LinearLayout) {
        if (!animationsEnabled()) return
        for (i in 0 until container.childCount) {
            animateIn(container.getChildAt(i), minOf(i, 8) * 55L)
        }
    }

    /** Tombol utama full-width dengan ikon opsional. */
    private fun primaryButton(
        label: String,
        iconRes: Int? = null,
        backgroundColor: Int = theme.primary,
        textColor: Int = theme.onPrimary,
        onClick: () -> Unit
    ): LinearLayout {
        val button = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(backgroundColor, 18)
            elevation = dp(2).toFloat()
            minimumHeight = dp(54)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            isClickable = true
            isFocusable = true
            contentDescription = label
            setOnClickListener { onClick() }
        }
        if (iconRes != null) {
            button.addView(icon(iconRes, textColor, 20))
            button.addView(View(this), LinearLayout.LayoutParams(dp(8), 1))
        }
        button.addView(text(label, 15.5f, textColor, bold = true))
        pressFeedback(button)
        return button
    }

    private fun ghostButton(
        label: String,
        textColor: Int = theme.muted,
        backgroundColor: Int = theme.surfaceAlt,
        onClick: () -> Unit
    ): TextView = text(label, 14f, textColor, bold = true).apply {
        gravity = Gravity.CENTER
        background = rounded(backgroundColor, 16)
        minimumHeight = dp(50)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        isClickable = true
        isFocusable = true
        contentDescription = label
        setOnClickListener { onClick() }
        pressFeedback(this)
    }

    private fun chip(
        label: String,
        selected: Boolean,
        onClick: () -> Unit
    ): TextView = text(
        label, 13f,
        if (selected) theme.onPrimary else theme.muted,
        bold = true
    ).apply {
        gravity = Gravity.CENTER
        background = rounded(
            if (selected) theme.primary else theme.surfaceAlt, 999,
            if (selected) null else theme.border
        )
        minimumHeight = dp(44)
        setPadding(dp(12), dp(11), dp(12), dp(11))
        isClickable = true
        isFocusable = true
        contentDescription = label
        setOnClickListener { onClick() }
        pressFeedback(this)
    }

    private fun fieldLabel(label: String): TextView =
        text(label.uppercase(Locale.ROOT), 11.5f, theme.muted, bold = true).apply {
            letterSpacing = 0.08f
        }

    private fun inputField(
        hintText: String,
        numeric: Boolean = false,
        initial: String = ""
    ): EditText = EditText(this).apply {
        hint = hintText
        setText(initial)
        textSize = 15f
        setTextColor(theme.ink)
        setHintTextColor(theme.faint)
        background = rounded(theme.inputBg, 14, theme.border)
        setPadding(dp(14), dp(13), dp(14), dp(13))
        minimumHeight = dp(52)
        isSingleLine = true
        inputType = if (numeric) InputType.TYPE_CLASS_NUMBER
        else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }

    private fun emptyState(iconRes: Int, title: String, description: String): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(16), dp(12), dp(16))
        }
        val iconBox = FrameLayout(this).apply {
            background = oval(theme.primarySoft)
        }
        val iconView = icon(iconRes, theme.primary, 26)
        iconBox.addView(
            iconView,
            FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
        )
        wrap.addView(iconBox, LinearLayout.LayoutParams(dp(56), dp(56)))
        val titleView = text(title, 15.5f, theme.ink, bold = true)
        titleView.gravity = Gravity.CENTER
        wrap.addSpaced(titleView, 12)
        val desc = text(description, 13f, theme.muted)
        desc.gravity = Gravity.CENTER
        desc.setLineSpacing(0f, 1.3f)
        wrap.addSpaced(desc, 5)
        return wrap
    }

    private fun logoMark(sizeDp: Int = 64, radiusDp: Int = 18): FrameLayout {
        val box = FrameLayout(this).apply {
            background = rounded(theme.balanceBg, radiusDp)
            elevation = dp(3).toFloat()
        }
        val letter = text("M", sizeDp * 0.44f, theme.balanceInk, bold = true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.02f
        }
        box.addView(
            letter,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val dot = View(this).apply { background = oval(theme.accent) }
        val dotParams = FrameLayout.LayoutParams(dp(7), dp(7))
        dotParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        dotParams.bottomMargin = dp(sizeDp / 7)
        box.addView(dot, dotParams)
        box.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        return box
    }

    // ---------- splash & onboarding ----------

    private fun showSplash() {
        root.removeAllViews()
        root.setBackgroundColor(theme.bg)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        val logo = logoMark(76, 22)
        column.addView(logo)
        val wordmark = text("MONETA", 30f, theme.ink, bold = true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.32f
        }
        column.addSpaced(wordmark, 22)
        val tagline = text("Your Personal Money Space.", 14f, theme.muted).apply {
            gravity = Gravity.CENTER
        }
        column.addSpaced(tagline, 8)
        root.addView(
            column,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        if (animationsEnabled()) {
            column.alpha = 0f
            logo.scaleX = 0.88f
            logo.scaleY = 0.88f
            column.animate().alpha(1f).setDuration(420).start()
            logo.animate().scaleX(1f).scaleY(1f).setDuration(520)
                .setInterpolator(DecelerateInterpolator()).start()
        }
        root.postDelayed({
            if (animationsEnabled()) {
                column.animate().alpha(0f).setDuration(220).withEndAction {
                    routeAfterSplash()
                }.start()
            } else {
                routeAfterSplash()
            }
        }, if (animationsEnabled()) 900 else 450)
    }

    private fun routeAfterSplash() {
        if (onboardingDone) showMain(Tab.HOME) else showOnboarding()
    }

    private fun showOnboarding() {
        var step = 1
        var draftName = profileName
        var draftStatus = if (profileStatus in FinanceLogic.STATUS_OPTIONS) profileStatus
        else if (profileStatus.isNotEmpty()) "Lainnya" else ""
        var draftCustom = if (profileStatus.isNotEmpty() &&
            profileStatus !in FinanceLogic.STATUS_OPTIONS
        ) profileStatus else ""

        fun renderStep() {
            root.removeAllViews()
            root.setBackgroundColor(theme.bg)
            val scroll = ScrollView(this).apply {
                isFillViewport = true
                setBackgroundColor(theme.bg)
            }
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), dp(28), dp(24), dp(28))
            }
            scroll.addView(
                column,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            root.addView(
                scroll,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            // Indikator langkah
            val dots = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (i in 1..3) {
                val dot = View(this).apply {
                    background = rounded(
                        if (i == step) theme.primary else theme.border, 999
                    )
                }
                val params = LinearLayout.LayoutParams(
                    dp(if (i == step) 26 else 8), dp(8)
                )
                if (i > 1) params.marginStart = dp(6)
                dots.addView(dot, params)
            }
            column.addView(dots)

            when (step) {
                1 -> {
                    val logoWrap = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    logoWrap.addView(logoMark(72, 20))
                    column.addSpaced(logoWrap, 44)
                    val title = text("Welcome to Moneta", 27f, theme.ink, bold = true)
                    title.gravity = Gravity.CENTER
                    column.addSpaced(title, 26)
                    val desc = text(
                        "Manage your money, understand your habits, and take " +
                            "control of your finances.",
                        15f, theme.muted
                    )
                    desc.gravity = Gravity.CENTER
                    desc.setLineSpacing(0f, 1.4f)
                    column.addSpaced(desc, 12)
                    val tagline = text(
                        "MONETA — Your Personal Money Space.", 12.5f, theme.primary,
                        bold = true
                    )
                    tagline.gravity = Gravity.CENTER
                    tagline.letterSpacing = 0.06f
                    column.addSpaced(tagline, 18)
                    column.addSpaced(
                        primaryButton("Mulai", R.drawable.ic_chevron) {
                            step = 2
                            renderStep()
                        }, 40
                    )
                }
                2 -> {
                    column.addSpaced(
                        sectionTitle(
                            "Kenalan dulu, yuk",
                            "Biar Moneta bisa menyapamu dengan personal."
                        ), 36
                    )
                    column.addSpaced(fieldLabel("Nama tampilan"), 26)
                    val nameInput = inputField("cth. Zxynn", initial = draftName)
                    column.addSpaced(nameInput, 8)

                    column.addSpaced(fieldLabel("Status / kesibukan"), 22)
                    val customInput = inputField(
                        "Tulis statusmu", initial = draftCustom
                    )
                    val customWrap = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }
                    customWrap.addSpaced(customInput, 10)
                    customWrap.visibility =
                        if (draftStatus == "Lainnya") View.VISIBLE else View.GONE

                    val statusButtons = mutableListOf<Pair<String, TextView>>()
                    fun styleStatus() {
                        for ((status, button) in statusButtons) {
                            val selected = status == draftStatus
                            button.background = rounded(
                                if (selected) theme.primary else theme.surfaceAlt, 999,
                                if (selected) null else theme.border
                            )
                            button.setTextColor(
                                if (selected) theme.onPrimary else theme.muted
                            )
                        }
                        customWrap.visibility =
                            if (draftStatus == "Lainnya") View.VISIBLE else View.GONE
                    }
                    val options = FinanceLogic.STATUS_OPTIONS
                    for (rowStart in options.indices step 3) {
                        val chipRow = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                        }
                        for (i in rowStart until minOf(rowStart + 3, options.size)) {
                            val status = options[i]
                            val button = chip(status, status == draftStatus) {
                                draftStatus = status
                                styleStatus()
                            }
                            statusButtons.add(status to button)
                            val params = LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                            )
                            if (i > rowStart) params.marginStart = dp(8)
                            chipRow.addView(button, params)
                        }
                        column.addSpaced(chipRow, if (rowStart == 0) 10 else 8)
                    }
                    column.addView(customWrap)

                    val errorText = text("", 13f, theme.expense)
                    column.addSpaced(errorText, 14)

                    val actions = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    actions.addView(
                        ghostButton("Kembali") {
                            draftName = nameInput.text.toString()
                            draftCustom = customInput.text.toString()
                            step = 1
                            renderStep()
                        },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    actions.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
                    actions.addView(
                        primaryButton("Lanjut", R.drawable.ic_chevron) {
                            draftName = nameInput.text.toString()
                            draftCustom = customInput.text.toString()
                            val error = FinanceLogic.validateProfile(
                                draftName, draftStatus, draftCustom
                            )
                            if (error != null) {
                                errorText.text = error
                            } else {
                                step = 3
                                renderStep()
                            }
                        },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
                    )
                    column.addSpaced(actions, 18)
                }
                else -> {
                    val logoWrap = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    logoWrap.addView(logoMark(72, 20))
                    column.addSpaced(logoWrap, 44)
                    val title = text(
                        "Halo, ${draftName.trim()}.", 27f, theme.ink, bold = true
                    )
                    title.gravity = Gravity.CENTER
                    column.addSpaced(title, 26)
                    val resolved = FinanceLogic.resolveStatus(draftStatus, draftCustom)
                    val desc = text(
                        "Sebagai $resolved, ruang uang personalmu sudah siap. " +
                            "Catat transaksi, pantau grafik, dan atur temanya " +
                            "sesuai seleramu di Pengaturan.",
                        15f, theme.muted
                    )
                    desc.gravity = Gravity.CENTER
                    desc.setLineSpacing(0f, 1.4f)
                    column.addSpaced(desc, 12)
                    column.addSpaced(
                        primaryButton("Masuk ke Moneta", R.drawable.ic_check) {
                            profileName = draftName.trim()
                            profileStatus = resolved
                            onboardingDone = true
                            prefs.edit()
                                .putString(KEY_NAME, profileName)
                                .putString(KEY_STATUS, profileStatus)
                                .putBoolean(KEY_ONBOARDING, true)
                                .apply()
                            showMain(Tab.HOME)
                        }, 40
                    )
                    column.addSpaced(
                        ghostButton("Kembali") {
                            step = 2
                            renderStep()
                        }, 12
                    )
                }
            }
            animateIn(column)
        }
        renderStep()
    }

    // ---------- main scaffold & bottom navigation ----------

    private fun showMain(tab: Tab) {
        currentTab = tab
        applySystemBars()
        root.removeAllViews()
        root.setBackgroundColor(theme.bg)

        val scaffold = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(theme.bg)
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        scroll.addView(
            column,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        contentScroll = scroll
        contentColumn = column
        scaffold.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        scaffold.addView(bottomNavigation())
        root.addView(
            scaffold,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        renderTab()
    }

    private fun renderTab() {
        val column = contentColumn ?: return
        column.removeAllViews()
        when (currentTab) {
            Tab.HOME -> buildDashboard(column)
            Tab.ANALYTICS -> buildAnalytics(column)
            Tab.SETTINGS -> buildSettings(column)
        }
        contentScroll?.scrollTo(0, 0)
        staggerChildren(column)
    }

    private fun refreshKeepingTab() {
        // Render ulang tab aktif (setelah tambah/edit/hapus/ganti tema).
        val scrollY = contentScroll?.scrollY ?: 0
        renderTab()
        contentScroll?.post { contentScroll?.scrollTo(0, scrollY) }
    }

    private fun bottomNavigation(): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.surface)
        }
        val border = View(this).apply { setBackgroundColor(theme.border) }
        wrap.addView(
            border,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        )
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(10))
        }
        val items = listOf(
            Triple(Tab.HOME, R.drawable.ic_home, "Beranda"),
            Triple(Tab.ANALYTICS, R.drawable.ic_chart, "Analitik"),
            Triple(Tab.SETTINGS, R.drawable.ic_settings, "Pengaturan")
        )
        for ((tab, iconRes, label) in items) {
            val selected = tab == currentTab
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (selected) rounded(theme.primarySoft, 16) else null
                minimumHeight = dp(56)
                setPadding(dp(6), dp(7), dp(6), dp(7))
                isClickable = true
                isFocusable = true
                contentDescription = label
                setOnClickListener {
                    if (currentTab != tab) showMain(tab)
                }
            }
            item.addView(
                icon(iconRes, if (selected) theme.primary else theme.muted, 23)
            )
            val labelView = text(
                label, 11.5f,
                if (selected) theme.primary else theme.muted,
                bold = selected
            )
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.topMargin = dp(3)
            item.addView(labelView, params)
            pressFeedback(item)
            bar.addView(
                item,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        wrap.addView(bar)
        return wrap
    }

    // ---------- dashboard ----------

    private fun buildDashboard(column: LinearLayout) {
        column.addView(dashboardHeader())
        column.addSpaced(balanceCard(), 18)
        column.addSpaced(
            primaryButton("Tambah transaksi", R.drawable.ic_plus) {
                showTransactionDialog(null)
            }, 16
        )
        column.addSpaced(categoryBreakdownCard(), 22)
        column.addSpaced(transactionSection(), 22)
        val footer = text(
            "MONETA — Your Personal Money Space. Data tersimpan lokal di HP kamu.",
            11.5f, theme.muted
        )
        footer.gravity = Gravity.CENTER
        column.addSpaced(footer, 18)
    }

    private fun dashboardHeader(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(text("MONETA", 11f, theme.primary, bold = true).apply {
            letterSpacing = 0.24f
        })
        val greeting = if (profileName.isNotBlank()) "Halo, $profileName" else "Halo"
        val hello = text(greeting, 26f, theme.ink, bold = true)
        val hp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        hp.topMargin = dp(4)
        titles.addView(hello, hp)
        val sub = text("Berikut ringkasan keuanganmu.", 13.5f, theme.muted)
        val sp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        sp.topMargin = dp(4)
        titles.addView(sub, sp)
        row.addView(
            titles,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val initial = profileName.trim().firstOrNull()?.uppercase() ?: "M"
        val avatar = text(initial, 19f, theme.primary, bold = true).apply {
            gravity = Gravity.CENTER
            background = oval(theme.primarySoft)
            contentDescription = "Profil dan pengaturan"
            isClickable = true
            isFocusable = true
            setOnClickListener { showMain(Tab.SETTINGS) }
        }
        pressFeedback(avatar)
        row.addView(avatar, LinearLayout.LayoutParams(dp(52), dp(52)))
        return row
    }

    private fun balanceCard(): View {
        val frame = FrameLayout(this).apply {
            background = rounded(theme.balanceBg, 28)
            elevation = dp(3).toFloat()
            clipToOutline = true
        }
        val circle1 = View(this).apply { background = oval(theme.balancePill) }
        val p1 = FrameLayout.LayoutParams(dp(150), dp(150))
        p1.gravity = Gravity.TOP or Gravity.END
        p1.topMargin = -dp(70)
        p1.marginEnd = -dp(45)
        frame.addView(circle1, p1)
        val circle2 = View(this).apply { background = oval(theme.balanceDecor) }
        val p2 = FrameLayout.LayoutParams(dp(84), dp(84))
        p2.gravity = Gravity.TOP or Gravity.END
        p2.topMargin = -dp(28)
        p2.marginEnd = dp(38)
        frame.addView(circle2, p2)

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        inner.addView(text("Saldo total", 13f, theme.balanceMuted))
        val balanceValue = FinanceLogic.balance(transactions)
        val balanceText = text(money(balanceValue), 33f, theme.balanceInk, bold = true)
        val bp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        bp.topMargin = dp(6)
        inner.addView(balanceText, bp)
        if (animationsEnabled() && balanceValue != 0L) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 750
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    val fraction = it.animatedValue as Float
                    balanceText.text = money((balanceValue * fraction).toLong())
                }
                start()
            }
        }

        val pills = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pills.addView(
            summaryPill(
                R.drawable.ic_arrow_down, "Masuk",
                FinanceLogic.totalIncome(transactions)
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        pills.addView(View(this), LinearLayout.LayoutParams(dp(12), 1))
        pills.addView(
            summaryPill(
                R.drawable.ic_arrow_up, "Keluar",
                FinanceLogic.totalExpense(transactions)
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val pp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        pp.topMargin = dp(18)
        inner.addView(pills, pp)
        frame.addView(
            inner,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        return frame
    }

    private fun summaryPill(iconRes: Int, label: String, amount: Long): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(theme.balancePill, 16)
            setPadding(dp(14), dp(11), dp(14), dp(11))
        }
        val labelRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        labelRow.addView(icon(iconRes, theme.balanceMuted, 15))
        val labelView = text(label, 12f, theme.balanceMuted)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.marginStart = dp(5)
        labelRow.addView(labelView, lp)
        box.addView(labelRow)
        val value = text(money(amount), 15f, theme.balanceInk, bold = true)
        val vp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        vp.topMargin = dp(4)
        box.addView(value, vp)
        return box
    }

    private fun categoryBreakdownCard(): View {
        val card = card()
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(
            sectionTitle(
                "Pengeluaran per kategori",
                "Biar kelihatan uangmu lari ke mana."
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val seeAnalytics = text("Analitik", 13f, theme.primary, bold = true).apply {
            setPadding(dp(10), dp(10), dp(2), dp(10))
            isClickable = true
            isFocusable = true
            contentDescription = "Lihat analitik"
            setOnClickListener { showMain(Tab.ANALYTICS) }
        }
        headerRow.addView(seeAnalytics)
        card.addView(headerRow)

        val byCategory = FinanceLogic.expenseByCategory(transactions)
        val totalExpense = FinanceLogic.totalExpense(transactions)
        if (byCategory.isEmpty()) {
            card.addSpaced(
                emptyState(
                    R.drawable.ic_chart,
                    "Belum ada pengeluaran",
                    "Kategori pengeluaranmu akan muncul di sini setelah " +
                        "kamu mencatat transaksi keluar."
                ), 8
            )
            return card
        }
        for ((category, amount) in byCategory) {
            val percent = if (totalExpense > 0) {
                (amount * 100 / totalExpense).toInt()
            } else 0
            val rowWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val dot = View(this).apply {
                background = oval(theme.categoryColor(category))
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(10), dp(10)))
            val name = text(category, 13.5f, theme.ink, bold = true)
            val np = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
            np.marginStart = dp(9)
            row.addView(name, np)
            row.addView(text("$percent%", 12.5f, theme.muted, bold = true))
            val amountView = text(money(amount), 13.5f, theme.ink, bold = true)
            val ap = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            ap.marginStart = dp(12)
            row.addView(amountView, ap)
            rowWrap.addView(row)

            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = rounded(theme.surfaceAlt, 999)
            }
            val fill = View(this).apply {
                background = rounded(theme.categoryColor(category), 999)
            }
            track.addView(
                fill,
                LinearLayout.LayoutParams(0, dp(7), percent.coerceAtLeast(2).toFloat())
            )
            track.addView(
                View(this),
                LinearLayout.LayoutParams(0, dp(7), (100 - percent).coerceAtLeast(0).toFloat())
            )
            val tp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(7)
            )
            tp.topMargin = dp(7)
            tp.marginStart = dp(19)
            rowWrap.addView(track, tp)
            card.addSpaced(rowWrap, 15)
        }
        return card
    }

    private fun transactionSection(): View {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wrap.addView(
            sectionTitle(
                "Transaksi terbaru",
                "Ketuk transaksi untuk mengedit, ikon tempat sampah untuk menghapus."
            )
        )
        if (transactions.isEmpty()) {
            val emptyCard = card()
            emptyCard.addView(
                emptyState(
                    R.drawable.ic_wallet,
                    "Masih kosong",
                    "Belum ada transaksi yang dicatat. Mulai dari tombol " +
                        "\"Tambah transaksi\" di atas."
                )
            )
            wrap.addSpaced(emptyCard, 12)
            return wrap
        }
        val sorted = transactions.sortedByDescending { it.timestamp }
        val visible = if (showAllTransactions) sorted else sorted.take(8)
        val listCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(theme.surface, 24, theme.border)
            elevation = dp(1).toFloat()
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        visible.forEachIndexed { index, tx ->
            if (index > 0) {
                val divider = View(this).apply { setBackgroundColor(theme.border) }
                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                )
                params.marginStart = dp(66)
                params.marginEnd = dp(10)
                listCard.addView(divider, params)
            }
            val row = transactionRow(tx)
            listCard.addView(row)
            if (animationsEnabled()) {
                animateIn(row, minOf(index, 8) * 45L)
            }
        }
        wrap.addSpaced(listCard, 12)
        if (sorted.size > 8) {
            wrap.addSpaced(
                ghostButton(
                    if (showAllTransactions) "Tampilkan lebih sedikit"
                    else "Lihat semua (${sorted.size} transaksi)"
                ) {
                    showAllTransactions = !showAllTransactions
                    refreshKeepingTab()
                }, 12
            )
        }
        return wrap
    }

    private fun transactionRow(tx: Transaction): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(11), dp(4), dp(11))
            isClickable = true
            isFocusable = true
            contentDescription = "Edit transaksi ${tx.title}"
            setOnClickListener { showTransactionDialog(tx) }
        }
        val isIncome = tx.type == TxType.INCOME
        val iconBox = FrameLayout(this).apply {
            background = oval(if (isIncome) theme.incomeSoft else theme.expenseSoft)
        }
        iconBox.addView(
            icon(
                CATEGORY_ICONS[tx.category] ?: R.drawable.ic_grid,
                if (isIncome) theme.income else theme.expense, 21
            ),
            FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER)
        )
        row.addView(iconBox, LinearLayout.LayoutParams(dp(46), dp(46)))

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(tx.title, 15f, theme.ink, bold = true))
        val meta = text("${tx.category}  •  ${formatDate(tx.timestamp)}", 12f, theme.muted)
        val mp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        mp.topMargin = dp(3)
        texts.addView(meta, mp)
        val tp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        tp.marginStart = dp(12)
        row.addView(texts, tp)

        val sign = if (isIncome) "+" else "−"
        row.addView(
            text(
                "$sign${money(tx.amount)}", 14.5f,
                if (isIncome) theme.income else theme.expense,
                bold = true
            )
        )
        val editHint = icon(R.drawable.ic_pencil, theme.faint, 15)
        val editParams = LinearLayout.LayoutParams(dp(15), dp(15))
        editParams.marginStart = dp(8)
        row.addView(editHint, editParams)
        val deleteBox = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "Hapus transaksi ${tx.title}"
            setOnClickListener { confirmDelete(tx, row) }
        }
        deleteBox.addView(
            icon(R.drawable.ic_trash, theme.muted, 19),
            FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        )
        pressFeedback(deleteBox)
        val delParams = LinearLayout.LayoutParams(dp(44), dp(48))
        delParams.marginStart = dp(2)
        row.addView(deleteBox, delParams)
        pressFeedback(row)
        return row
    }

    private fun formatDate(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val today = FinanceLogic.startOfDay(now)
        val yesterday = FinanceLogic.addDays(today, -1)
        val locale = Locale("id", "ID")
        val time = SimpleDateFormat("HH:mm", locale).format(timestamp)
        return when {
            timestamp >= today -> "Hari ini, $time"
            timestamp >= yesterday -> "Kemarin, $time"
            else -> SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(timestamp)
        }
    }

    // ---------- analytics ----------

    private data class PeriodData(
        val buckets: List<PeriodBucket>,
        val chartBuckets: List<ChartBucket>,
        val rangeStart: Long,
        val rangeEnd: Long,
        val periodLabel: String
    )

    private fun periodData(): PeriodData {
        val now = System.currentTimeMillis()
        val locale = Locale("id", "ID")
        return when (period) {
            Period.DAYS_7, Period.DAYS_30 -> {
                val days = if (period == Period.DAYS_7) 7 else 30
                val buckets = FinanceLogic.dailyBuckets(transactions, now, days)
                val dayNames = arrayOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
                val cal = Calendar.getInstance()
                val chartBuckets = buckets.map { bucket ->
                    cal.timeInMillis = bucket.startMillis
                    ChartBucket(
                        label = if (days == 7) {
                            dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]
                        } else {
                            cal.get(Calendar.DAY_OF_MONTH).toString()
                        },
                        detailLabel = SimpleDateFormat("EEE, d MMM yyyy", locale)
                            .format(bucket.startMillis),
                        income = bucket.income,
                        expense = bucket.expense
                    )
                }
                PeriodData(
                    buckets, chartBuckets,
                    buckets.first().startMillis,
                    FinanceLogic.addDays(buckets.last().startMillis, 1),
                    if (days == 7) "7 hari terakhir" else "30 hari terakhir"
                )
            }
            Period.MONTHS_12 -> {
                val buckets = FinanceLogic.lastMonthsTotals(transactions, now, 12)
                val chartBuckets = buckets.map { bucket ->
                    ChartBucket(
                        label = SimpleDateFormat("MMM", locale)
                            .format(bucket.startMillis),
                        detailLabel = SimpleDateFormat("MMMM yyyy", locale)
                            .format(bucket.startMillis),
                        income = bucket.income,
                        expense = bucket.expense
                    )
                }
                PeriodData(
                    buckets, chartBuckets,
                    buckets.first().startMillis,
                    FinanceLogic.addMonths(buckets.last().startMillis, 1),
                    "12 bulan terakhir"
                )
            }
        }
    }

    private fun buildAnalytics(column: LinearLayout) {
        column.addView(
            sectionTitle(
                "Analitik",
                "Grafik dari data transaksimu yang sebenarnya. Ketuk grafik untuk detail."
            )
        )

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val filters = listOf(
            Period.DAYS_7 to "7 hari",
            Period.DAYS_30 to "30 hari",
            Period.MONTHS_12 to "12 bulan"
        )
        filters.forEachIndexed { index, (value, label) ->
            val params = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
            if (index > 0) params.marginStart = dp(8)
            filterRow.addView(
                chip(label, period == value) {
                    if (period != value) {
                        period = value
                        refreshKeepingTab()
                    }
                }, params
            )
        }
        column.addSpaced(filterRow, 16)

        val data = periodData()
        val periodIncome = data.buckets.sumOf { it.income }
        val periodExpense = data.buckets.sumOf { it.expense }
        val hasPeriodData = periodIncome > 0 || periodExpense > 0

        // Ringkasan periode
        val summaryCard = card()
        summaryCard.addView(
            sectionTitle("Ringkasan ${data.periodLabel}", null)
        )
        val summaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        summaryRow.addView(
            periodStat("Masuk", periodIncome, theme.income),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        summaryRow.addView(
            periodStat("Keluar", periodExpense, theme.expense),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        summaryRow.addView(
            periodStat(
                "Selisih", periodIncome - periodExpense,
                if (periodIncome >= periodExpense) theme.income else theme.expense
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        summaryCard.addSpaced(summaryRow, 14)
        column.addSpaced(summaryCard, 16)

        // Chart A: bar masuk vs keluar
        val barCard = card()
        val barHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        barHeader.addView(
            sectionTitle("Masuk vs keluar", data.periodLabel),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        barHeader.addView(legendChip(theme.income, "Masuk"))
        val keluarChip = legendChip(theme.expense, "Keluar")
        val kp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        kp.marginStart = dp(12)
        barHeader.addView(keluarChip, kp)
        barCard.addView(barHeader)
        if (!hasPeriodData) {
            barCard.addSpaced(
                emptyState(
                    R.drawable.ic_chart,
                    "Belum ada data di periode ini",
                    "Tambahkan transaksi supaya grafik masuk vs keluar muncul."
                ), 8
            )
        } else {
            val chart = IncomeExpenseBarChartView(
                this, theme, animationsEnabled(),
                formatMoney = { money(it) },
                formatAxis = { FinanceLogic.formatCompact(it, currencyStyle) }
            ).apply {
                contentDescription =
                    "Grafik batang pemasukan dan pengeluaran ${data.periodLabel}"
            }
            chart.setData(data.chartBuckets)
            val cp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190)
            )
            cp.topMargin = dp(12)
            barCard.addView(chart, cp)
        }
        column.addSpaced(barCard, 16)

        // Chart B: donut distribusi pengeluaran
        val donutCard = card()
        donutCard.addView(
            sectionTitle("Distribusi pengeluaran", data.periodLabel)
        )
        val byCategory = FinanceLogic.expenseByCategoryInRange(
            transactions, data.rangeStart, data.rangeEnd
        )
        if (byCategory.isEmpty()) {
            donutCard.addSpaced(
                emptyState(
                    R.drawable.ic_chart,
                    "Belum ada pengeluaran",
                    "Distribusi per kategori akan muncul setelah ada " +
                        "transaksi keluar di periode ini."
                ), 8
            )
        } else {
            val selectedInfo = text(
                "Ketuk bagian donut untuk melihat detail kategori.",
                12.5f, theme.muted
            )
            selectedInfo.gravity = Gravity.CENTER
            val donut = DonutChartView(this, theme, animationsEnabled()).apply {
                contentDescription =
                    "Grafik donut distribusi pengeluaran, total ${money(periodExpense)}"
            }
            donut.onSliceSelected = { slice, percent ->
                selectedInfo.text =
                    "${slice.label}  •  ${money(slice.value)}  •  $percent% dari pengeluaran"
            }
            donut.setData(
                byCategory.map { (category, amount) ->
                    DonutChartView.Slice(category, amount, theme.categoryColor(category))
                },
                money(periodExpense),
                "total keluar"
            )
            val donutWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            donutWrap.addView(donut, LinearLayout.LayoutParams(dp(190), dp(190)))
            donutCard.addSpaced(donutWrap, 10)
            donutCard.addSpaced(selectedInfo, 4)
            for ((category, amount) in byCategory) {
                val percent = if (periodExpense > 0) {
                    (amount * 100 / periodExpense).toInt()
                } else 0
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(6), dp(2), dp(6))
                }
                val dot = View(this).apply {
                    background = oval(theme.categoryColor(category))
                }
                row.addView(dot, LinearLayout.LayoutParams(dp(10), dp(10)))
                val name = text(category, 13.5f, theme.ink)
                val np = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
                np.marginStart = dp(9)
                row.addView(name, np)
                row.addView(text("$percent%", 12.5f, theme.muted, bold = true))
                val amountView = text(money(amount), 13.5f, theme.ink, bold = true)
                val ap = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                ap.marginStart = dp(12)
                row.addView(amountView, ap)
                donutCard.addView(row)
            }
        }
        column.addSpaced(donutCard, 16)

        // Chart C: tren saldo (cash flow)
        val lineCard = card()
        lineCard.addView(
            sectionTitle(
                "Tren saldo",
                "Saldo kumulatif di akhir tiap ${if (period == Period.MONTHS_12) "bulan" else "hari"}."
            )
        )
        if (transactions.isEmpty()) {
            lineCard.addSpaced(
                emptyState(
                    R.drawable.ic_chart,
                    "Belum ada transaksi",
                    "Tren saldomu akan tergambar setelah kamu mencatat transaksi."
                ), 8
            )
        } else {
            val points = FinanceLogic.cashFlowSeries(transactions, data.buckets)
            val chart = CashFlowLineChartView(
                this, theme, animationsEnabled(),
                formatMoney = { money(it) },
                formatAxis = { FinanceLogic.formatCompact(it, currencyStyle) }
            ).apply {
                contentDescription = "Grafik garis tren saldo ${data.periodLabel}"
            }
            chart.setData(
                points,
                data.chartBuckets.map { it.label },
                data.chartBuckets.map { it.detailLabel }
            )
            val cp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190)
            )
            cp.topMargin = dp(12)
            lineCard.addView(chart, cp)
            val endBalance = points.lastOrNull() ?: 0L
            val caption = text(
                "Saldo akhir periode: ${money(endBalance)}",
                12.5f, theme.muted, bold = true
            )
            lineCard.addSpaced(caption, 8)
        }
        column.addSpaced(lineCard, 16)
    }

    private fun periodStat(label: String, amount: Long, color: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(theme.surfaceAlt, 16)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        box.addView(text(label, 11.5f, theme.muted, bold = true))
        val value = text(money(amount), 13.5f, color, bold = true)
        val vp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        vp.topMargin = dp(4)
        box.addView(value, vp)
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
        }
        wrap.addView(box)
        return wrap
    }

    private fun legendChip(color: Int, label: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(this).apply { background = oval(color) }
        row.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)))
        val name = text(label, 12f, theme.muted)
        val np = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        np.marginStart = dp(5)
        row.addView(name, np)
        return row
    }

    // ---------- settings ----------

    private fun settingsSectionHeader(iconRes: Int, title: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconBox = FrameLayout(this).apply {
            background = oval(theme.primarySoft)
        }
        iconBox.addView(
            icon(iconRes, theme.primary, 18),
            FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        )
        row.addView(iconBox, LinearLayout.LayoutParams(dp(36), dp(36)))
        val titleView = text(title, 16f, theme.ink, bold = true)
        val tp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        tp.marginStart = dp(11)
        row.addView(titleView, tp)
        return row
    }

    private fun buildSettings(column: LinearLayout) {
        column.addView(
            sectionTitle(
                "Pengaturan",
                "Profil, tampilan, preferensi, dan data Moneta-mu."
            )
        )

        // Profil
        val profileCard = card()
        profileCard.addView(settingsSectionHeader(R.drawable.ic_user, "Profil"))
        profileCard.addSpaced(fieldLabel("Nama tampilan"), 18)
        val nameInput = inputField("cth. Zxynn", initial = profileName)
        profileCard.addSpaced(nameInput, 8)
        profileCard.addSpaced(fieldLabel("Status / kesibukan"), 18)

        var draftStatus = if (profileStatus in FinanceLogic.STATUS_OPTIONS) {
            profileStatus
        } else if (profileStatus.isNotEmpty()) "Lainnya" else ""
        val customInput = inputField(
            "Tulis statusmu",
            initial = if (profileStatus.isNotEmpty() &&
                profileStatus !in FinanceLogic.STATUS_OPTIONS
            ) profileStatus else ""
        )
        val customWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        customWrap.addSpaced(customInput, 10)
        customWrap.visibility =
            if (draftStatus == "Lainnya") View.VISIBLE else View.GONE

        val statusButtons = mutableListOf<Pair<String, TextView>>()
        fun styleStatus() {
            for ((status, button) in statusButtons) {
                val selected = status == draftStatus
                button.background = rounded(
                    if (selected) theme.primary else theme.surfaceAlt, 999,
                    if (selected) null else theme.border
                )
                button.setTextColor(if (selected) theme.onPrimary else theme.muted)
            }
            customWrap.visibility =
                if (draftStatus == "Lainnya") View.VISIBLE else View.GONE
        }
        val options = FinanceLogic.STATUS_OPTIONS
        for (rowStart in options.indices step 3) {
            val chipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (i in rowStart until minOf(rowStart + 3, options.size)) {
                val status = options[i]
                val button = chip(status, status == draftStatus) {
                    draftStatus = status
                    styleStatus()
                }
                statusButtons.add(status to button)
                val params = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
                if (i > rowStart) params.marginStart = dp(8)
                chipRow.addView(button, params)
            }
            profileCard.addSpaced(chipRow, if (rowStart == 0) 10 else 8)
        }
        profileCard.addView(customWrap)
        val profileError = text("", 13f, theme.expense)
        profileCard.addSpaced(profileError, 12)
        profileCard.addSpaced(
            primaryButton("Simpan profil", R.drawable.ic_check) {
                val name = nameInput.text.toString()
                val custom = customInput.text.toString()
                val error = FinanceLogic.validateProfile(name, draftStatus, custom)
                if (error != null) {
                    profileError.text = error
                } else {
                    profileName = name.trim()
                    profileStatus = FinanceLogic.resolveStatus(draftStatus, custom)
                    prefs.edit()
                        .putString(KEY_NAME, profileName)
                        .putString(KEY_STATUS, profileStatus)
                        .apply()
                    Toast.makeText(
                        this, "Profil tersimpan.", Toast.LENGTH_SHORT
                    ).show()
                    refreshKeepingTab()
                }
            }, 6
        )
        column.addSpaced(profileCard, 18)

        // Tampilan / tema
        val appearanceCard = card()
        appearanceCard.addView(
            settingsSectionHeader(R.drawable.ic_palette, "Tampilan")
        )
        val themeHint = text(
            "Pilih tema. Pilihanmu tersimpan dan langsung berlaku di seluruh aplikasi.",
            12.5f, theme.muted
        )
        themeHint.setLineSpacing(0f, 1.3f)
        appearanceCard.addSpaced(themeHint, 10)
        val themes = MonetaThemes.ALL
        for (rowStart in themes.indices step 2) {
            val themeRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (i in rowStart until minOf(rowStart + 2, themes.size)) {
                val candidate = themes[i]
                val params = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
                if (i > rowStart) params.marginStart = dp(10)
                themeRow.addView(themePreviewCard(candidate), params)
            }
            if (rowStart + 1 >= themes.size) {
                themeRow.addView(
                    View(this),
                    LinearLayout.LayoutParams(0, 1, 1f)
                )
            }
            appearanceCard.addSpaced(themeRow, if (rowStart == 0) 14 else 10)
        }

        // Toggle animasi
        val animationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val animationTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        animationTexts.addView(
            text("Animasi antarmuka", 14.5f, theme.ink, bold = true)
        )
        val animationDesc = text(
            "Transisi halus & grafik beranimasi. Tetap menghormati " +
                "pengaturan animasi sistem.",
            12f, theme.muted
        )
        animationDesc.setLineSpacing(0f, 1.3f)
        val adp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        adp.topMargin = dp(3)
        animationTexts.addView(animationDesc, adp)
        animationRow.addView(
            animationTexts,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val animationSwitch = Switch(this).apply {
            isChecked = animationsPref
            contentDescription = "Animasi antarmuka"
            thumbTintList = ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf()
                ),
                intArrayOf(theme.primary, theme.faint)
            )
            trackTintList = ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf()
                ),
                intArrayOf(theme.primarySoft, theme.surfaceAlt)
            )
            setOnCheckedChangeListener { _, checked ->
                animationsPref = checked
                prefs.edit().putBoolean(KEY_ANIMATIONS, checked).apply()
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Animasi dinyalakan." else "Animasi dimatikan.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        animationRow.addView(animationSwitch)
        appearanceCard.addSpaced(animationRow, 14)
        column.addSpaced(appearanceCard, 16)

        // Preferensi mata uang
        val preferenceCard = card()
        preferenceCard.addView(
            settingsSectionHeader(R.drawable.ic_type, "Preferensi")
        )
        preferenceCard.addSpaced(fieldLabel("Format mata uang"), 18)
        val currencyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        currencyRow.addView(
            chip("Rp1.500.000", currencyStyle == CurrencyStyle.RP) {
                if (currencyStyle != CurrencyStyle.RP) {
                    currencyStyle = CurrencyStyle.RP
                    prefs.edit().putString(KEY_CURRENCY, "RP").apply()
                    refreshKeepingTab()
                }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val idrParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        idrParams.marginStart = dp(10)
        currencyRow.addView(
            chip("IDR 1.500.000", currencyStyle == CurrencyStyle.IDR) {
                if (currencyStyle != CurrencyStyle.IDR) {
                    currencyStyle = CurrencyStyle.IDR
                    prefs.edit().putString(KEY_CURRENCY, "IDR").apply()
                    refreshKeepingTab()
                }
            }, idrParams
        )
        preferenceCard.addSpaced(currencyRow, 10)
        val currencyHint = text(
            "Berlaku untuk semua nominal, termasuk grafik dan tooltip.",
            12f, theme.muted
        )
        preferenceCard.addSpaced(currencyHint, 10)
        column.addSpaced(preferenceCard, 16)

        // Data
        val dataCard = card()
        dataCard.addView(settingsSectionHeader(R.drawable.ic_database, "Data"))
        val dataHint = text(
            "${transactions.size} transaksi tersimpan lokal di HP ini. " +
                "Tidak ada data yang dikirim ke mana pun.",
            12.5f, theme.muted
        )
        dataHint.setLineSpacing(0f, 1.3f)
        dataCard.addSpaced(dataHint, 10)
        dataCard.addSpaced(
            ghostButton("Isi ulang data contoh") {
                confirmAction(
                    title = "Isi ulang data contoh?",
                    message = "Transaksi yang ada sekarang akan diganti dengan " +
                        "9 transaksi contoh. Tindakan ini tidak bisa dibatalkan.",
                    confirmLabel = "Ganti dengan contoh",
                    destructive = true
                ) {
                    transactions = seedTransactions().toMutableList()
                    saveTransactions()
                    showAllTransactions = false
                    refreshKeepingTab()
                    Toast.makeText(
                        this, "Data contoh dimuat.", Toast.LENGTH_SHORT
                    ).show()
                }
            }, 14
        )
        dataCard.addSpaced(
            ghostButton(
                "Hapus semua data",
                textColor = theme.expense,
                backgroundColor = theme.expenseSoft
            ) {
                confirmAction(
                    title = "Hapus semua data?",
                    message = "Semua ${transactions.size} transaksi akan dihapus " +
                        "permanen dari HP ini. Profil dan tema tidak ikut terhapus. " +
                        "Tindakan ini tidak bisa dibatalkan.",
                    confirmLabel = "Ya, hapus semua",
                    destructive = true
                ) {
                    transactions = mutableListOf()
                    saveTransactions()
                    showAllTransactions = false
                    refreshKeepingTab()
                    Toast.makeText(
                        this, "Semua transaksi dihapus.", Toast.LENGTH_SHORT
                    ).show()
                }
            }, 10
        )
        column.addSpaced(dataCard, 16)

        // Tentang
        val aboutCard = card()
        aboutCard.addView(settingsSectionHeader(R.drawable.ic_info, "Tentang"))
        val aboutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        aboutRow.addView(logoMark(48, 14))
        val aboutTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        aboutTexts.addView(text("MONETA", 17f, theme.ink, bold = true).apply {
            letterSpacing = 0.18f
        })
        val tagline = text("Your Personal Money Space.", 12.5f, theme.muted)
        val tp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        tp.topMargin = dp(3)
        aboutTexts.addView(tagline, tp)
        val version = text("Versi 2.0", 12.5f, theme.muted)
        val vp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        vp.topMargin = dp(2)
        aboutTexts.addView(version, vp)
        val atp = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        atp.marginStart = dp(14)
        aboutRow.addView(aboutTexts, atp)
        aboutCard.addSpaced(aboutRow, 16)
        column.addSpaced(aboutCard, 16)
    }

    private fun themePreviewCard(candidate: MonetaTheme): View {
        val selected = candidate.id == theme.id
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(
                theme.surface, 18,
                if (selected) theme.primary else theme.border
            )
            if (selected) elevation = dp(2).toFloat()
            setPadding(dp(10), dp(10), dp(10), dp(12))
            isClickable = true
            isFocusable = true
            contentDescription = "Tema ${candidate.name}" +
                if (selected) " (aktif)" else ""
            setOnClickListener {
                if (candidate.id != theme.id) {
                    theme = candidate
                    prefs.edit().putString(KEY_THEME, candidate.id).apply()
                    applySystemBars()
                    // Transisi halus: fade keluar sebentar, render ulang, fade masuk.
                    if (animationsEnabled()) {
                        root.animate().alpha(0.25f).setDuration(140)
                            .withEndAction {
                                showMain(Tab.SETTINGS)
                                root.alpha = 0.25f
                                root.animate().alpha(1f).setDuration(260).start()
                            }.start()
                    } else {
                        showMain(Tab.SETTINGS)
                    }
                    Toast.makeText(
                        this@MainActivity,
                        "Tema ${candidate.name} aktif.", Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        // Mini mockup: latar tema + kartu + bar aksen
        val mock = FrameLayout(this).apply {
            background = rounded(candidate.bg, 12, candidate.border)
            clipToOutline = true
        }
        val mockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(candidate.surface, 10, candidate.border)
            setPadding(dp(9), dp(8), dp(9), dp(8))
        }
        val balanceBar = View(this).apply {
            background = rounded(candidate.balanceBg, 6)
        }
        mockCard.addView(
            balanceBar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(20))
        )
        val line1 = View(this).apply {
            background = rounded(candidate.primary, 999)
        }
        val l1p = LinearLayout.LayoutParams(dp(44), dp(6))
        l1p.topMargin = dp(8)
        mockCard.addView(line1, l1p)
        val line2 = View(this).apply {
            background = rounded(candidate.border, 999)
        }
        val l2p = LinearLayout.LayoutParams(dp(64), dp(6))
        l2p.topMargin = dp(5)
        mockCard.addView(line2, l2p)
        val mockParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        mockParams.setMargins(dp(10), dp(10), dp(10), dp(10))
        mock.addView(mockCard, mockParams)
        wrap.addView(
            mock,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(86)
            )
        )

        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val nameView = text(candidate.name, 13.5f, theme.ink, bold = true)
        nameRow.addView(
            nameView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        if (selected) {
            nameRow.addView(icon(R.drawable.ic_check, theme.primary, 18))
        }
        val nrp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        nrp.topMargin = dp(10)
        wrap.addView(nameRow, nrp)

        val paletteRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        candidate.preview.forEachIndexed { index, color ->
            val dot = View(this).apply {
                background = oval(color)
            }
            val params = LinearLayout.LayoutParams(dp(14), dp(14))
            if (index > 0) params.marginStart = dp(5)
            paletteRow.addView(dot, params)
        }
        val prp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        prp.topMargin = dp(8)
        wrap.addView(paletteRow, prp)
        pressFeedback(wrap)
        return wrap
    }

    // ---------- dialogs ----------

    private fun themedDialog(content: View): Dialog {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val outer = FrameLayout(this).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        outer.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        dialog.setContentView(outer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return dialog
    }

    private fun confirmAction(
        title: String,
        message: String,
        confirmLabel: String,
        destructive: Boolean,
        onConfirm: () -> Unit
    ) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(theme.surface, 26, theme.border)
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        val iconBox = FrameLayout(this).apply {
            background = oval(if (destructive) theme.expenseSoft else theme.primarySoft)
        }
        iconBox.addView(
            icon(
                R.drawable.ic_trash,
                if (destructive) theme.expense else theme.primary, 22
            ),
            FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
        )
        form.addView(iconBox, LinearLayout.LayoutParams(dp(48), dp(48)))
        form.addSpaced(text(title, 18f, theme.ink, bold = true), 16)
        val messageView = text(message, 13.5f, theme.muted)
        messageView.setLineSpacing(0f, 1.35f)
        form.addSpaced(messageView, 8)

        val dialog = themedDialog(form)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        actions.addView(
            ghostButton("Batal") { dialog.dismiss() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        actions.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        actions.addView(
            primaryButton(
                confirmLabel,
                backgroundColor = if (destructive) theme.expense else theme.primary,
                textColor = Color.WHITE
            ) {
                dialog.dismiss()
                onConfirm()
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
        )
        form.addSpaced(actions, 20)
        dialog.show()
        animateIn(form)
    }

    private fun confirmDelete(tx: Transaction, row: View) {
        confirmAction(
            title = "Hapus transaksi?",
            message = "\"${tx.title}\" (${money(tx.amount)}) akan dihapus " +
                "dari catatanmu. Saldo dan grafik akan langsung diperbarui.",
            confirmLabel = "Hapus",
            destructive = true
        ) {
            fun performDelete() {
                transactions.removeAll { it.id == tx.id }
                saveTransactions()
                refreshKeepingTab()
                Toast.makeText(this, "Transaksi dihapus.", Toast.LENGTH_SHORT).show()
            }
            if (animationsEnabled()) {
                row.animate()
                    .alpha(0f)
                    .translationX(dp(28).toFloat())
                    .setDuration(200)
                    .withEndAction { performDelete() }
                    .start()
            } else {
                performDelete()
            }
        }
    }

    /** Form tambah transaksi; bila [existing] tidak null, mode edit (tanggal asli dipertahankan). */
    private fun showTransactionDialog(existing: Transaction?) {
        var selectedType = existing?.type ?: TxType.EXPENSE
        var selectedCategory = existing?.category ?: "Makan"

        val scroll = ScrollView(this)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(theme.bg, 26, theme.border)
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        scroll.addView(
            form,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        form.addView(
            text(
                if (existing == null) "Tambah transaksi" else "Edit transaksi",
                19f, theme.ink, bold = true
            )
        )
        if (existing != null) {
            val note = text(
                "Tanggal asli (${formatDate(existing.timestamp)}) tetap dipertahankan.",
                12f, theme.muted
            )
            form.addSpaced(note, 5)
        }

        // Toggle masuk / keluar
        val toggle = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        lateinit var incomeBtn: TextView
        lateinit var expenseBtn: TextView
        fun styleToggle() {
            incomeBtn.background = rounded(
                if (selectedType == TxType.INCOME) theme.incomeSoft
                else theme.surfaceAlt, 14,
                if (selectedType == TxType.INCOME) null else theme.border
            )
            incomeBtn.setTextColor(
                if (selectedType == TxType.INCOME) theme.income else theme.muted
            )
            expenseBtn.background = rounded(
                if (selectedType == TxType.EXPENSE) theme.expenseSoft
                else theme.surfaceAlt, 14,
                if (selectedType == TxType.EXPENSE) null else theme.border
            )
            expenseBtn.setTextColor(
                if (selectedType == TxType.EXPENSE) theme.expense else theme.muted
            )
        }
        fun toggleButton(label: String, type: TxType): TextView =
            text(label, 14f, theme.muted, bold = true).apply {
                gravity = Gravity.CENTER
                minimumHeight = dp(50)
                setPadding(dp(12), dp(13), dp(12), dp(13))
                isClickable = true
                isFocusable = true
                contentDescription = label
                setOnClickListener {
                    selectedType = type
                    styleToggle()
                }
                pressFeedback(this)
            }
        expenseBtn = toggleButton("Uang keluar", TxType.EXPENSE)
        incomeBtn = toggleButton("Uang masuk", TxType.INCOME)
        toggle.addView(
            expenseBtn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        toggle.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        toggle.addView(
            incomeBtn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        form.addSpaced(toggle, 18)
        styleToggle()

        form.addSpaced(fieldLabel("Judul"), 20)
        val titleInput = inputField(
            "cth. Nasi ayam geprek",
            initial = existing?.title ?: ""
        )
        form.addSpaced(titleInput, 8)

        form.addSpaced(fieldLabel("Nominal"), 18)
        val amountInput = inputField(
            "cth. 25000",
            numeric = true,
            initial = existing?.amount?.toString() ?: ""
        )
        form.addSpaced(amountInput, 8)

        form.addSpaced(fieldLabel("Kategori"), 18)
        val chipButtons = mutableListOf<Pair<String, LinearLayout>>()
        fun styleChips() {
            for ((category, button) in chipButtons) {
                val active = category == selectedCategory
                button.background = rounded(
                    if (active) theme.primarySoft else theme.surfaceAlt, 999,
                    if (active) theme.primary else theme.border
                )
                val label = button.getChildAt(1) as TextView
                label.setTextColor(if (active) theme.primary else theme.muted)
                val iconView = button.getChildAt(0) as ImageView
                iconView.setColorFilter(
                    if (active) theme.primary else theme.muted
                )
            }
        }
        val categories = FinanceLogic.CATEGORIES
        for (rowStart in categories.indices step 2) {
            val chipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (i in rowStart until minOf(rowStart + 2, categories.size)) {
                val category = categories[i]
                val chipView = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    minimumHeight = dp(46)
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Kategori $category"
                    setOnClickListener {
                        selectedCategory = category
                        styleChips()
                    }
                }
                chipView.addView(
                    icon(
                        CATEGORY_ICONS[category] ?: R.drawable.ic_grid,
                        theme.muted, 17
                    )
                )
                val label = text(category, 13f, theme.muted, bold = true)
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                lp.marginStart = dp(7)
                chipView.addView(label, lp)
                pressFeedback(chipView)
                chipButtons.add(category to chipView)
                val params = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
                if (i > rowStart) params.marginStart = dp(8)
                chipRow.addView(chipView, params)
            }
            form.addSpaced(chipRow, if (rowStart == 0) 10 else 8)
        }
        styleChips()

        val errorText = text("", 13f, theme.expense)
        form.addSpaced(errorText, 14)

        val dialog = themedDialog(scroll)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        actions.addView(
            ghostButton("Batal") { dialog.dismiss() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        actions.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        actions.addView(
            primaryButton(
                if (existing == null) "Simpan" else "Simpan perubahan",
                R.drawable.ic_check
            ) {
                val title = titleInput.text.toString().trim()
                val amount = FinanceLogic.parseNominal(amountInput.text.toString())
                when {
                    title.isEmpty() -> errorText.text = "Judulnya diisi dulu ya."
                    amount == null -> errorText.text =
                        "Nominalnya belum valid, isi angka lebih dari 0 ya."
                    else -> {
                        if (existing == null) {
                            transactions.add(
                                Transaction(
                                    id = System.currentTimeMillis(),
                                    title = title,
                                    amount = amount,
                                    type = selectedType,
                                    category = selectedCategory,
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        } else {
                            val edited = existing.copy(
                                title = title,
                                amount = amount,
                                type = selectedType,
                                category = selectedCategory
                            )
                            transactions = FinanceLogic.applyEdit(
                                transactions, edited
                            ).toMutableList()
                        }
                        saveTransactions()
                        dialog.dismiss()
                        refreshKeepingTab()
                        Toast.makeText(
                            this,
                            if (existing == null) {
                                "Tersimpan: $title ${money(amount)}"
                            } else {
                                "Perubahan tersimpan: $title ${money(amount)}"
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
        )
        form.addSpaced(actions, 8)
        dialog.show()
        animateIn(form)
    }
}
