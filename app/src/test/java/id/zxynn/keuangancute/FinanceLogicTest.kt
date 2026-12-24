package id.zxynn.keuangancute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class FinanceLogicTest {

    private fun tx(
        id: Long,
        amount: Long,
        type: TxType,
        category: String = "Makan",
        timestamp: Long = 0L
    ) = Transaction(id, "tx$id", amount, type, category, timestamp)

    private fun millis(daysAgo: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun balance_incomeMinusExpense() {
        val list = listOf(
            tx(1, 3_500_000, TxType.INCOME, "Gaji"),
            tx(2, 750_000, TxType.INCOME, "Lainnya"),
            tx(3, 285_000, TxType.EXPENSE, "Belanja"),
            tx(4, 18_000, TxType.EXPENSE, "Makan")
        )
        assertEquals(4_250_000L, FinanceLogic.totalIncome(list))
        assertEquals(303_000L, FinanceLogic.totalExpense(list))
        assertEquals(3_947_000L, FinanceLogic.balance(list))
    }

    @Test
    fun balance_emptyAndNegative() {
        assertEquals(0L, FinanceLogic.balance(emptyList()))
        assertEquals(-50_000L, FinanceLogic.balance(listOf(tx(1, 50_000, TxType.EXPENSE))))
    }

    @Test
    fun expenseByCategory_groupsSortsAndIgnoresIncome() {
        val list = listOf(
            tx(1, 38_000, TxType.EXPENSE, "Makan"),
            tx(2, 32_000, TxType.EXPENSE, "Makan"),
            tx(3, 285_000, TxType.EXPENSE, "Belanja"),
            tx(4, 50_000, TxType.EXPENSE, "Transport"),
            tx(5, 3_500_000, TxType.INCOME, "Gaji")
        )
        assertEquals(
            listOf("Belanja" to 285_000L, "Makan" to 70_000L, "Transport" to 50_000L),
            FinanceLogic.expenseByCategory(list)
        )
        assertEquals(
            emptyList<Pair<String, Long>>(),
            FinanceLogic.expenseByCategory(listOf(tx(1, 1000, TxType.INCOME)))
        )
    }

    @Test
    fun lastDaysTotals_sevenDaysWithZerosAndBoundaries() {
        val now = millis(0, hour = 18)
        val list = listOf(
            tx(1, 100_000, TxType.INCOME, "Gaji", millis(6, hour = 9)),
            tx(2, 20_000, TxType.EXPENSE, "Makan", millis(6, hour = 23)),
            tx(3, 15_000, TxType.EXPENSE, "Makan", millis(0, hour = 1)),
            tx(4, 999_000, TxType.EXPENSE, "Makan", millis(7, hour = 12)),
            tx(5, 888_000, TxType.INCOME, "Gaji", millis(30, hour = 12))
        )
        val days = FinanceLogic.lastDaysTotals(list, now, 7)
        assertEquals(7, days.size)
        // hari paling lama dalam jendela (6 hari lalu)
        assertEquals(100_000L, days.first().income)
        assertEquals(20_000L, days.first().expense)
        // hari kosong di tengah tetap ada dengan 0
        assertEquals(0L, days[3].income)
        assertEquals(0L, days[3].expense)
        // hari ini
        assertEquals(0L, days.last().income)
        assertEquals(15_000L, days.last().expense)
        // urutan kronologis naik
        assertEquals(days.map { it.dayStartMillis }.sorted(), days.map { it.dayStartMillis })
    }

    @Test
    fun formatRupiah_grouping() {
        assertEquals("Rp0", FinanceLogic.formatRupiah(0))
        assertEquals("Rp500", FinanceLogic.formatRupiah(500))
        assertEquals("Rp18.000", FinanceLogic.formatRupiah(18_000))
        assertEquals("Rp3.500.000", FinanceLogic.formatRupiah(3_500_000))
        assertEquals("Rp1.234.567.890", FinanceLogic.formatRupiah(1_234_567_890))
        assertEquals("-Rp25.000", FinanceLogic.formatRupiah(-25_000))
    }

    @Test
    fun parseNominal_validInputs() {
        assertEquals(25_000L, FinanceLogic.parseNominal("25000"))
        assertEquals(25_000L, FinanceLogic.parseNominal("25.000"))
        assertEquals(1_500_000L, FinanceLogic.parseNominal("Rp1.500.000"))
        assertEquals(1_500_000L, FinanceLogic.parseNominal("rp 1.500.000"))
        assertEquals(50_000L, FinanceLogic.parseNominal(" 50,000 "))
    }

    @Test
    fun parseNominal_invalidInputs() {
        assertNull(FinanceLogic.parseNominal(""))
        assertNull(FinanceLogic.parseNominal("   "))
        assertNull(FinanceLogic.parseNominal("0"))
        assertNull(FinanceLogic.parseNominal("-5000"))
        assertNull(FinanceLogic.parseNominal("abc"))
        assertNull(FinanceLogic.parseNominal("25rb"))
        assertNull(FinanceLogic.parseNominal("99999999999999999999"))
    }

    // ---------- MONETA ----------

    @Test
    fun dailyBuckets_thirtyDaysWindow() {
        val now = millis(0, hour = 18)
        val list = listOf(
            tx(1, 500_000, TxType.INCOME, "Gaji", millis(29, hour = 9)),
            tx(2, 40_000, TxType.EXPENSE, "Makan", millis(29, hour = 12)),
            tx(3, 999_000, TxType.EXPENSE, "Makan", millis(30, hour = 12)),
            tx(4, 25_000, TxType.EXPENSE, "Makan", millis(0, hour = 8))
        )
        val buckets = FinanceLogic.dailyBuckets(list, now, 30)
        assertEquals(30, buckets.size)
        assertEquals(500_000L, buckets.first().income)
        assertEquals(40_000L, buckets.first().expense)
        assertEquals(25_000L, buckets.last().expense)
        assertEquals(65_000L, buckets.sumOf { it.expense })
        assertEquals(500_000L, buckets.sumOf { it.income })
    }

    private fun monthsAgoMillis(monthsAgo: Int, day: Int = 15): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -monthsAgo)
        cal.set(Calendar.DAY_OF_MONTH, day)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun lastMonthsTotals_twelveMonthsWindow() {
        val now = monthsAgoMillis(0)
        val list = listOf(
            tx(1, 3_500_000, TxType.INCOME, "Gaji", monthsAgoMillis(11)),
            tx(2, 300_000, TxType.EXPENSE, "Belanja", monthsAgoMillis(11)),
            tx(3, 999_000, TxType.EXPENSE, "Belanja", monthsAgoMillis(12)),
            tx(4, 100_000, TxType.EXPENSE, "Makan", monthsAgoMillis(0))
        )
        val buckets = FinanceLogic.lastMonthsTotals(list, now, 12)
        assertEquals(12, buckets.size)
        assertEquals(3_500_000L, buckets.first().income)
        assertEquals(300_000L, buckets.first().expense)
        assertEquals(100_000L, buckets.last().expense)
        assertEquals(400_000L, buckets.sumOf { it.expense })
        // bulan kosong di tengah tetap ada
        assertEquals(0L, buckets[5].income)
        assertEquals(0L, buckets[5].expense)
        assertEquals(
            buckets.map { it.startMillis }.sorted(),
            buckets.map { it.startMillis }
        )
    }

    @Test
    fun cashFlowSeries_cumulativeWithOpeningBalance() {
        val now = millis(0, hour = 18)
        val list = listOf(
            // sebelum jendela 7 hari: saldo pembuka 1.000.000
            tx(1, 1_000_000, TxType.INCOME, "Gaji", millis(20)),
            tx(2, 200_000, TxType.EXPENSE, "Belanja", millis(6)),
            tx(3, 50_000, TxType.INCOME, "Lainnya", millis(0))
        )
        val buckets = FinanceLogic.dailyBuckets(list, now, 7)
        val series = FinanceLogic.cashFlowSeries(list, buckets)
        assertEquals(7, series.size)
        assertEquals(800_000L, series.first())
        assertEquals(800_000L, series[5])
        assertEquals(850_000L, series.last())
        assertEquals(FinanceLogic.balance(list), series.last())
        assertEquals(emptyList<Long>(), FinanceLogic.cashFlowSeries(list, emptyList()))
    }

    @Test
    fun applyEdit_updatesCalculationsPreservesIdAndTimestamp() {
        val original = listOf(
            tx(1, 3_500_000, TxType.INCOME, "Gaji", millis(3)),
            tx(2, 50_000, TxType.EXPENSE, "Makan", millis(1))
        )
        // edit nominal + tipe + kategori; timestamp sengaja diubah di objek edit
        val edited = original[1].copy(
            title = "Refund makan",
            amount = 75_000,
            type = TxType.INCOME,
            category = "Lainnya",
            timestamp = millis(0)
        )
        val result = FinanceLogic.applyEdit(original, edited)
        assertEquals(2, result.size)
        assertEquals(2L, result[1].id)
        assertEquals(original[1].timestamp, result[1].timestamp)
        assertEquals("Refund makan", result[1].title)
        assertEquals(3_575_000L, FinanceLogic.balance(result))
        assertEquals(0L, FinanceLogic.totalExpense(result))
        // transaksi lain tidak tersentuh
        assertEquals(original[0], result[0])
    }

    @Test
    fun expenseByCategoryInRange_respectsRange() {
        val now = millis(0, hour = 18)
        val list = listOf(
            tx(1, 30_000, TxType.EXPENSE, "Makan", millis(2)),
            tx(2, 90_000, TxType.EXPENSE, "Makan", millis(40)),
            tx(3, 10_000, TxType.EXPENSE, "Transport", millis(1))
        )
        val buckets = FinanceLogic.dailyBuckets(list, now, 7)
        val result = FinanceLogic.expenseByCategoryInRange(
            list, buckets.first().startMillis,
            FinanceLogic.addDays(buckets.last().startMillis, 1)
        )
        assertEquals(
            listOf("Makan" to 30_000L, "Transport" to 10_000L), result
        )
    }

    @Test
    fun validateProfile_rules() {
        assertNotNull(FinanceLogic.validateProfile("", "Pekerja", ""))
        assertNotNull(FinanceLogic.validateProfile("   ", "Pekerja", ""))
        assertNotNull(FinanceLogic.validateProfile("Zxynn", "", ""))
        assertNotNull(FinanceLogic.validateProfile("Zxynn", "Lainnya", ""))
        assertNotNull(FinanceLogic.validateProfile("Zxynn", "Lainnya", "  "))
        assertNull(FinanceLogic.validateProfile("Zxynn", "Mahasiswa", ""))
        assertNull(FinanceLogic.validateProfile("Zxynn", "Lainnya", "Streamer"))
        assertEquals("Pekerja", FinanceLogic.resolveStatus("Pekerja", "diabaikan"))
        assertEquals("Streamer", FinanceLogic.resolveStatus("Lainnya", " Streamer "))
    }

    @Test
    fun formatMoney_rpAndIdrStyles() {
        assertEquals("Rp1.500.000", FinanceLogic.formatMoney(1_500_000, CurrencyStyle.RP))
        assertEquals("IDR 1.500.000", FinanceLogic.formatMoney(1_500_000, CurrencyStyle.IDR))
        assertEquals("Rp0", FinanceLogic.formatMoney(0, CurrencyStyle.RP))
        assertEquals("IDR 0", FinanceLogic.formatMoney(0, CurrencyStyle.IDR))
        assertEquals("-Rp25.000", FinanceLogic.formatMoney(-25_000, CurrencyStyle.RP))
        assertEquals("-IDR 25.000", FinanceLogic.formatMoney(-25_000, CurrencyStyle.IDR))
    }

    @Test
    fun formatCompact_axisLabels() {
        assertEquals("Rp0", FinanceLogic.formatCompact(0))
        assertEquals("Rp500", FinanceLogic.formatCompact(500))
        assertEquals("Rp18 rb", FinanceLogic.formatCompact(18_000))
        assertEquals("Rp3,5 jt", FinanceLogic.formatCompact(3_500_000))
        assertEquals("Rp1,2 M", FinanceLogic.formatCompact(1_200_000_000))
        assertEquals("-Rp25 rb", FinanceLogic.formatCompact(-25_000))
        assertEquals(
            "IDR 3,5 jt",
            FinanceLogic.formatCompact(3_500_000, CurrencyStyle.IDR)
        )
    }

    @Test
    fun parseNominal_acceptsIdrPrefix() {
        assertEquals(1_500_000L, FinanceLogic.parseNominal("IDR 1.500.000"))
        assertEquals(25_000L, FinanceLogic.parseNominal("idr25000"))
    }
}
