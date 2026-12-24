package id.zxynn.keuangancute

import java.util.Calendar

enum class TxType { INCOME, EXPENSE }

data class Transaction(
    val id: Long,
    val title: String,
    val amount: Long,
    val type: TxType,
    val category: String,
    val timestamp: Long
)

data class DayTotal(
    val dayStartMillis: Long,
    val income: Long,
    val expense: Long
)

/** Satu bucket periode (hari atau bulan) untuk chart analitik. */
data class PeriodBucket(
    val startMillis: Long,
    val income: Long,
    val expense: Long
)

enum class CurrencyStyle { RP, IDR }

object FinanceLogic {

    val CATEGORIES = listOf(
        "Makan", "Transport", "Belanja", "Tagihan",
        "Hiburan", "Kesehatan", "Gaji", "Lainnya"
    )

    fun totalIncome(transactions: List<Transaction>): Long =
        transactions.filter { it.type == TxType.INCOME }.sumOf { it.amount }

    fun totalExpense(transactions: List<Transaction>): Long =
        transactions.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }

    fun balance(transactions: List<Transaction>): Long =
        totalIncome(transactions) - totalExpense(transactions)

    /** Pengeluaran per kategori, urut dari yang terbesar. Kategori tanpa pengeluaran tidak ikut. */
    fun expenseByCategory(transactions: List<Transaction>): List<Pair<String, Long>> =
        transactions
            .filter { it.type == TxType.EXPENSE }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

    /**
     * Total masuk/keluar untuk [days] hari terakhir, termasuk hari ini ([nowMillis]).
     * Hasil urut dari hari paling lama ke hari ini, hari kosong tetap muncul dengan nilai 0.
     */
    fun lastDaysTotals(
        transactions: List<Transaction>,
        nowMillis: Long,
        days: Int = 7
    ): List<DayTotal> {
        val todayStart = startOfDay(nowMillis)
        return (days - 1 downTo 0).map { offset ->
            val dayStart = addDays(todayStart, -offset)
            val dayEnd = addDays(dayStart, 1)
            val inDay = transactions.filter { it.timestamp in dayStart until dayEnd }
            DayTotal(
                dayStartMillis = dayStart,
                income = totalIncome(inDay),
                expense = totalExpense(inDay)
            )
        }
    }

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun addDays(millis: Long, days: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.add(Calendar.DAY_OF_YEAR, days)
        return cal.timeInMillis
    }

    /** 1500000 -> "Rp1.500.000", -25000 -> "-Rp25.000", 0 -> "Rp0" */
    fun formatRupiah(amount: Long): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        val grouped = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            grouped.append(digits[i])
            count++
            if (count == 3 && i > 0) {
                grouped.append('.')
                count = 0
            }
        }
        return (if (negative) "-Rp" else "Rp") + grouped.reverse().toString()
    }

    /**
     * Parse input nominal user: terima digit dengan pemisah ribuan titik/koma/spasi
     * dan awalan "Rp". Kembalikan null kalau tidak valid atau <= 0.
     */
    fun parseNominal(input: String): Long? {
        val cleaned = input.trim()
            .removePrefix("Rp")
            .removePrefix("rp")
            .removePrefix("IDR")
            .removePrefix("idr")
            .trim()
            .replace(".", "")
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() }) return null
        val value = cleaned.toLongOrNull() ?: return null
        return if (value > 0) value else null
    }

    // ---------- MONETA: periode, cash flow, edit, profil, mata uang ----------

    val STATUS_OPTIONS = listOf(
        "Pelajar", "Mahasiswa", "Pekerja", "Freelancer", "Wirausaha", "Lainnya"
    )

    /** Bucket harian dari [lastDaysTotals] sebagai [PeriodBucket]. */
    fun dailyBuckets(
        transactions: List<Transaction>,
        nowMillis: Long,
        days: Int
    ): List<PeriodBucket> =
        lastDaysTotals(transactions, nowMillis, days)
            .map { PeriodBucket(it.dayStartMillis, it.income, it.expense) }

    fun startOfMonth(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun addMonths(millis: Long, months: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.add(Calendar.MONTH, months)
        return cal.timeInMillis
    }

    /**
     * Total masuk/keluar untuk [months] bulan terakhir, termasuk bulan ini.
     * Urut dari bulan paling lama, bulan kosong tetap muncul dengan 0.
     */
    fun lastMonthsTotals(
        transactions: List<Transaction>,
        nowMillis: Long,
        months: Int = 12
    ): List<PeriodBucket> {
        val thisMonth = startOfMonth(nowMillis)
        return (months - 1 downTo 0).map { offset ->
            val start = addMonths(thisMonth, -offset)
            val end = addMonths(start, 1)
            val inMonth = transactions.filter { it.timestamp in start until end }
            PeriodBucket(start, totalIncome(inMonth), totalExpense(inMonth))
        }
    }

    /**
     * Seri saldo kumulatif di akhir tiap bucket. Saldo pembuka dihitung dari
     * semua transaksi sebelum bucket pertama, jadi garisnya nyambung dengan
     * saldo total sebenarnya, bukan mulai dari nol secara menyesatkan.
     */
    fun cashFlowSeries(
        transactions: List<Transaction>,
        buckets: List<PeriodBucket>
    ): List<Long> {
        if (buckets.isEmpty()) return emptyList()
        var running = balance(transactions.filter { it.timestamp < buckets.first().startMillis })
        return buckets.map { bucket ->
            running += bucket.income - bucket.expense
            running
        }
    }

    /** Pengeluaran per kategori hanya dalam rentang [fromMillis, toMillis). */
    fun expenseByCategoryInRange(
        transactions: List<Transaction>,
        fromMillis: Long,
        toMillis: Long
    ): List<Pair<String, Long>> =
        expenseByCategory(transactions.filter { it.timestamp in fromMillis until toMillis })

    /**
     * Terapkan edit transaksi: id & tanggal asli dipertahankan apa pun isi
     * [edited], urutan list tidak berubah, transaksi lain tidak disentuh.
     */
    fun applyEdit(
        transactions: List<Transaction>,
        edited: Transaction
    ): List<Transaction> = transactions.map { original ->
        if (original.id == edited.id) {
            edited.copy(id = original.id, timestamp = original.timestamp)
        } else original
    }

    /** Status final yang disimpan: teks custom dipakai bila memilih "Lainnya". */
    fun resolveStatus(status: String, customStatus: String): String =
        if (status == "Lainnya") customStatus.trim() else status.trim()

    /**
     * Validasi profil onboarding/settings. Mengembalikan pesan error Bahasa
     * Indonesia, atau null kalau valid.
     */
    fun validateProfile(name: String, status: String, customStatus: String): String? = when {
        name.trim().isEmpty() -> "Nama tampilannya diisi dulu ya."
        status.trim().isEmpty() -> "Pilih status/kesibukanmu dulu ya."
        status == "Lainnya" && customStatus.trim().isEmpty() ->
            "Tulis statusmu di kolom yang muncul ya."
        else -> null
    }

    /** Format mata uang sesuai preferensi: "Rp1.500.000" atau "IDR 1.500.000". */
    fun formatMoney(amount: Long, style: CurrencyStyle): String = when (style) {
        CurrencyStyle.RP -> formatRupiah(amount)
        CurrencyStyle.IDR -> {
            val negative = amount < 0
            val grouped = formatRupiah(kotlin.math.abs(amount)).removePrefix("Rp")
            (if (negative) "-IDR " else "IDR ") + grouped
        }
    }

    /** Format ringkas untuk sumbu chart: Rp500, Rp18 rb, Rp3,5 jt, Rp1,2 M. */
    fun formatCompact(amount: Long, style: CurrencyStyle = CurrencyStyle.RP): String {
        val prefix = if (style == CurrencyStyle.RP) "Rp" else "IDR "
        val negative = amount < 0
        val abs = kotlin.math.abs(amount)
        fun scaled(divisor: Long, suffix: String): String {
            val whole = abs / divisor
            val tenth = (abs % divisor) * 10 / divisor
            val number = if (tenth == 0L) whole.toString() else "$whole,$tenth"
            return number + suffix
        }
        val body = when {
            abs >= 1_000_000_000L -> scaled(1_000_000_000L, " M")
            abs >= 1_000_000L -> scaled(1_000_000L, " jt")
            abs >= 1_000L -> scaled(1_000L, " rb")
            else -> abs.toString()
        }
        return (if (negative) "-" else "") + prefix + body
    }
}
