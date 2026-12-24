package id.zxynn.keuangancute

import android.graphics.Color

/**
 * Sumber warna terpusat MONETA. Seluruh UI (background, card, teks, button,
 * input, border, navigasi, chart, dialog) mengambil warna dari satu
 * [MonetaTheme] aktif, jadi ganti tema konsisten di semua layar.
 */
data class MonetaTheme(
    val id: String,
    val name: String,
    val description: String,
    val bg: Int,
    val surface: Int,
    val surfaceAlt: Int,
    val ink: Int,
    val muted: Int,
    val faint: Int,
    val primary: Int,
    val onPrimary: Int,
    val primarySoft: Int,
    val accent: Int,
    val income: Int,
    val incomeSoft: Int,
    val expense: Int,
    val expenseSoft: Int,
    val border: Int,
    val inputBg: Int,
    val balanceBg: Int,
    val balanceInk: Int,
    val balanceMuted: Int,
    val balancePill: Int,
    val balanceDecor: Int,
    val chartGrid: Int,
    val isDark: Boolean,
    /** Warna kategori mengikuti urutan FinanceLogic.CATEGORIES. */
    val categoryColors: List<Int>,
    /** Warna untuk preview card di Settings. */
    val preview: List<Int>
) {
    fun categoryColor(category: String): Int {
        val index = FinanceLogic.CATEGORIES.indexOf(category)
        return if (index in categoryColors.indices) categoryColors[index]
        else categoryColors.last()
    }
}

private fun c(hex: String): Int = Color.parseColor(hex)

object MonetaThemes {

    val PURPLE = MonetaTheme(
        id = "purple", name = "Original Purple",
        description = "Lavender & ungu lembut di atas cream",
        bg = c("#FFF8F0"), surface = c("#FFFFFF"), surfaceAlt = c("#F6F1E7"),
        ink = c("#2E2A3B"), muted = c("#7A748C"), faint = c("#B4ADC4"),
        primary = c("#6C5BD2"), onPrimary = c("#FFFFFF"), primarySoft = c("#ECE8FA"),
        accent = c("#E8B84B"),
        income = c("#1E9E7E"), incomeSoft = c("#DFF6EE"),
        expense = c("#D94F7E"), expenseSoft = c("#FFE7EF"),
        border = c("#F0E7D8"), inputBg = c("#FBF3E7"),
        balanceBg = c("#574B90"), balanceInk = c("#FFFFFF"),
        balanceMuted = c("#D9D2F5"), balancePill = c("#6658A6"), balanceDecor = c("#7C6BD9"),
        chartGrid = c("#EFE6D8"), isDark = false,
        categoryColors = listOf(
            c("#F2789F"), c("#6BB8E8"), c("#FFB86B"), c("#7C6BD9"),
            c("#B388E8"), c("#2FBF9B"), c("#3FA46A"), c("#9A93AD")
        ),
        preview = listOf(c("#574B90"), c("#B9AEE8"), c("#FFF8F0"), c("#F2789F"))
    )

    val PINKY = MonetaTheme(
        id = "pinky", name = "Pinky Bloom",
        description = "Pastel pink & rose yang elegan",
        bg = c("#FFF5F7"), surface = c("#FFFFFF"), surfaceAlt = c("#FDECEF"),
        ink = c("#3B2A32"), muted = c("#96707E"), faint = c("#C9A7B2"),
        primary = c("#C94F7C"), onPrimary = c("#FFFFFF"), primarySoft = c("#FBE3EB"),
        accent = c("#E8A0B4"),
        income = c("#1E9E7E"), incomeSoft = c("#DFF6EE"),
        expense = c("#C94F7C"), expenseSoft = c("#FBE3EB"),
        border = c("#F6DCE3"), inputBg = c("#FFF0F3"),
        balanceBg = c("#8E3A5B"), balanceInk = c("#FFFFFF"),
        balanceMuted = c("#F3CBD8"), balancePill = c("#A34A6E"), balanceDecor = c("#C96B8F"),
        chartGrid = c("#F6DCE3"), isDark = false,
        categoryColors = listOf(
            c("#E87FA2"), c("#8FC1E9"), c("#F2B880"), c("#C98BC9"),
            c("#E5A3C0"), c("#5FC4A5"), c("#7FBF8E"), c("#B08A97")
        ),
        preview = listOf(c("#8E3A5B"), c("#F2B8CC"), c("#FFF5F7"), c("#E87FA2"))
    )

    val SUNNY = MonetaTheme(
        id = "sunny", name = "Sunny Yellow",
        description = "Kuning lembut, cream hangat, aksen emas",
        bg = c("#FFFAEB"), surface = c("#FFFFFF"), surfaceAlt = c("#FBF0D3"),
        ink = c("#3A3320"), muted = c("#8A7D55"), faint = c("#C2B48A"),
        primary = c("#A67C00"), onPrimary = c("#FFFFFF"), primarySoft = c("#FBEFC4"),
        accent = c("#E8B84B"),
        income = c("#2E8B57"), incomeSoft = c("#E2F3E4"),
        expense = c("#C4532E"), expenseSoft = c("#FBE7DC"),
        border = c("#F1E3BC"), inputBg = c("#FFF6DC"),
        balanceBg = c("#7A5C14"), balanceInk = c("#FFFFFF"),
        balanceMuted = c("#EBD9A0"), balancePill = c("#8F6E1D"), balanceDecor = c("#B08D2E"),
        chartGrid = c("#F1E3BC"), isDark = false,
        categoryColors = listOf(
            c("#E8A13C"), c("#7FB3D9"), c("#E87F5C"), c("#B49BD9"),
            c("#D9C25C"), c("#5CB88A"), c("#8AB85C"), c("#A89B78")
        ),
        preview = listOf(c("#7A5C14"), c("#F2D98C"), c("#FFFAEB"), c("#E8A13C"))
    )

    val MONO = MonetaTheme(
        id = "mono", name = "Monochrome",
        description = "Putih, hitam, abu — minimal & modern",
        bg = c("#FAFAFA"), surface = c("#FFFFFF"), surfaceAlt = c("#F0F0F0"),
        ink = c("#141414"), muted = c("#6E6E6E"), faint = c("#A8A8A8"),
        primary = c("#141414"), onPrimary = c("#FFFFFF"), primarySoft = c("#ECECEC"),
        accent = c("#141414"),
        income = c("#141414"), incomeSoft = c("#ECECEC"),
        expense = c("#9A9A9A"), expenseSoft = c("#F0F0F0"),
        border = c("#E4E4E4"), inputBg = c("#F5F5F5"),
        balanceBg = c("#141414"), balanceInk = c("#FFFFFF"),
        balanceMuted = c("#BDBDBD"), balancePill = c("#2A2A2A"), balanceDecor = c("#333333"),
        chartGrid = c("#E8E8E8"), isDark = false,
        categoryColors = listOf(
            c("#141414"), c("#4A4A4A"), c("#737373"), c("#9A9A9A"),
            c("#B5B5B5"), c("#5C5C5C"), c("#2E2E2E"), c("#C4C4C4")
        ),
        preview = listOf(c("#141414"), c("#9A9A9A"), c("#FFFFFF"), c("#E4E4E4"))
    )

    val MIDNIGHT = MonetaTheme(
        id = "midnight", name = "Midnight Dark",
        description = "Charcoal gelap dengan aksen violet",
        bg = c("#121218"), surface = c("#1E1E26"), surfaceAlt = c("#262633"),
        ink = c("#F4F2FA"), muted = c("#A7A3B8"), faint = c("#6E6A82"),
        primary = c("#8B7CF0"), onPrimary = c("#FFFFFF"), primarySoft = c("#2C2750"),
        accent = c("#E8B84B"),
        income = c("#3ECFA8"), incomeSoft = c("#173A31"),
        expense = c("#F2789F"), expenseSoft = c("#3D2230"),
        border = c("#2E2E3A"), inputBg = c("#262633"),
        balanceBg = c("#2A2450"), balanceInk = c("#FFFFFF"),
        balanceMuted = c("#B9AEE8"), balancePill = c("#372F63"), balanceDecor = c("#453A7A"),
        chartGrid = c("#2E2E3A"), isDark = true,
        categoryColors = listOf(
            c("#F2789F"), c("#6BB8E8"), c("#FFB86B"), c("#9B8BF0"),
            c("#C4A3F0"), c("#3ECFA8"), c("#6FCF97"), c("#8A86A0")
        ),
        preview = listOf(c("#2A2450"), c("#8B7CF0"), c("#121218"), c("#F2789F"))
    )

    val ALL: List<MonetaTheme> = listOf(PURPLE, PINKY, SUNNY, MONO, MIDNIGHT)

    fun byId(id: String?): MonetaTheme = ALL.firstOrNull { it.id == id } ?: PURPLE
}
