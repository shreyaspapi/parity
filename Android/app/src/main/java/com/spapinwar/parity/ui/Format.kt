package com.spapinwar.parity.ui

import com.spapinwar.parity.data.ArrayInfo
import com.spapinwar.parity.data.Disk
import com.spapinwar.parity.data.DiskCapacity
import com.spapinwar.parity.data.FlexibleString
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object UnraidFormat {
    /**
     * Unraid reports sizes in KiB, but some API versions return bytes. Values at or above
     * 10^12 are treated as bytes (a 1 TB disk is ~10^9 KiB), matching the iOS and legacy apps.
     */
    fun bytesFromKilobytesOrBytes(value: Double): Double = if (value >= 1e12) value else value * 1024

    private val units = listOf("B", "kB", "MB", "GB", "TB", "PB", "EB")

    /** Decimal (1000-based) size with about three significant digits, like the iOS file-size style. */
    fun size(bytes: Double, locale: Locale = Locale.getDefault()): String {
        var value = abs(bytes)
        var unit = 0
        while (value >= 999.5 && unit < units.lastIndex) {
            value /= 1000
            unit++
        }
        val digits = when {
            unit == 0 -> 0
            value < 10 -> 2
            value < 100 -> 1
            else -> 0
        }
        val format = NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = digits
            minimumFractionDigits = 0
        }
        return "${format.format(value)} ${units[unit]}"
    }

    fun sizeKilobytes(value: Double?): String? {
        if (value == null || value <= 0) return null
        return size(bytesFromKilobytesOrBytes(value))
    }

    fun size(value: FlexibleString?): String? = when (value) {
        is FlexibleString.Number -> sizeKilobytes(value.value)
        is FlexibleString.Text -> value.value.trim().toDoubleOrNull()?.let { sizeKilobytes(it) }
            ?: value.value.takeIf { it.isNotEmpty() }
        null -> null
    }

    fun number(value: FlexibleString?): Double? = value?.doubleValue

    /** Uptime in seconds from seconds-since-boot or an ISO-8601 boot timestamp. */
    fun uptimeSeconds(value: FlexibleString?, now: Instant = Instant.now()): Long? {
        val seconds = when (value) {
            is FlexibleString.Number -> value.value
            is FlexibleString.Text -> value.value.trim().toDoubleOrNull()
                ?: runCatching { Duration.between(OffsetDateTime.parse(value.value).toInstant(), now).seconds.toDouble() }
                    .getOrNull()
                ?: runCatching { Duration.between(Instant.parse(value.value), now).seconds.toDouble() }.getOrNull()
            null -> null
        } ?: return null
        return if (seconds > 0) seconds.toLong() else null
    }

    /** Two largest units: days and hours from a day up, hours and minutes below. */
    fun uptimeParts(seconds: Long): Pair<Pair<Long, UptimeUnit>, Pair<Long, UptimeUnit>> =
        if (seconds >= 86_400) {
            (seconds / 86_400 to UptimeUnit.DAY) to ((seconds % 86_400) / 3_600 to UptimeUnit.HOUR)
        } else {
            (seconds / 3_600 to UptimeUnit.HOUR) to ((seconds % 3_600) / 60 to UptimeUnit.MINUTE)
        }

    enum class UptimeUnit { DAY, HOUR, MINUTE }

    fun temperature(celsius: Double): String = "${celsius.roundToInt()} °C"

    fun percent(value: Double?): String = value?.let { "${it.roundToInt()}%" } ?: "-"

    /** "disk1" -> "Disk 1", "parity2" -> "Parity 2", "cache" -> "Cache". */
    fun diskName(raw: String): String {
        val letters = raw.takeWhile { it.isLetter() }
        val digits = raw.drop(letters.length)
        val word = letters.take(1).uppercase() + letters.drop(1)
        return if (digits.isEmpty()) word else "$word $digits"
    }

    /** "STARTED" -> "Started". */
    fun capitalized(raw: String): String =
        raw.lowercase().split(' ', '_').filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }

    /** "Warning [TOWER] - disk 4 is running warm" -> "Disk 4 is running warm". */
    fun notificationSubject(raw: String): String {
        val match = Regex("""^(?:Notice|Alert|Warning)\s*\[[^\]]+]\s*-\s*(.+?)\s*(?:\[[^\]]+])?$""").find(raw)
            ?: return raw
        val text = match.groupValues[1]
        return text.take(1).uppercase() + text.drop(1)
    }
}

/** Index into the tile palette for a name, stable across launches (same hash as iOS). */
fun tileIndex(name: String, count: Int): Int {
    var sum = 0
    name.codePoints().forEach { sum = (sum * 31 + it) and 0xFFFF }
    return sum % count
}

enum class Level { GOOD, WARN, BAD }

/** Green below 45 °C, orange below 55 °C, red above. */
fun temperatureLevel(celsius: Double): Level = when {
    celsius < 45 -> Level.GOOD
    celsius < 55 -> Level.WARN
    else -> Level.BAD
}

/** Blue below 85 %, orange below 95 %, red above. */
fun usageLevel(fraction: Double): Level = when {
    fraction < 0.85 -> Level.GOOD
    fraction < 0.95 -> Level.WARN
    else -> Level.BAD
}

object ArrayHealth {
    /** Array capacity, or the pools' combined capacity on servers that only run pools (for example a single ZFS pool). */
    fun capacity(array: ArrayInfo?): DiskCapacity? {
        array?.capacity?.kilobytes?.let { if ((it.total ?: 0.0) > 0) return it }
        val pools = array?.caches.orEmpty().filter { (it.fsSize ?: 0.0) > 0 }
        if (pools.isEmpty()) return null
        val total = pools.sumOf { it.fsSize ?: 0.0 }
        val used = pools.sumOf { it.fsUsed ?: 0.0 }
        val free = pools.sumOf { it.fsFree ?: maxOf(0.0, (it.fsSize ?: 0.0) - (it.fsUsed ?: 0.0)) }
        return DiskCapacity(total = total, used = used, free = free)
    }

    private fun allDisks(array: ArrayInfo?): List<Disk> = array?.disks.orEmpty() + array?.caches.orEmpty()

    fun isHealthy(array: ArrayInfo?): Boolean = allDisks(array).all { disk ->
        val status = disk.status
        status.isNullOrEmpty() || status.uppercase().contains("OK")
    }

    fun temperatures(array: ArrayInfo?): List<Double> = allDisks(array).mapNotNull { it.temp }.filter { it > 0 }

    fun hottest(array: ArrayInfo?): Double? = temperatures(array).maxOrNull()

    fun hottestDiskName(array: ArrayInfo?): String? =
        allDisks(array).filter { (it.temp ?: 0.0) > 0 }.maxByOrNull { it.temp ?: 0.0 }?.name

    fun isStarted(array: ArrayInfo?): Boolean = array?.state.equals("STARTED", ignoreCase = true)
}

/** Unraid disk status: DISK_OK is healthy; anything else (DISK_DSBL, DISK_INVALID, DISK_NP...) is shown. */
data class DiskHealth(val text: String, val ok: Boolean, val notPresent: Boolean)

fun diskHealth(status: String?): DiskHealth? {
    val upper = status?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
    if (upper.contains("OK")) return DiskHealth("OK", ok = true, notPresent = false)
    val text = UnraidFormat.capitalized(upper.replace("DISK_", "").replace('_', ' '))
    return DiskHealth(text, ok = false, notPresent = upper.endsWith("NP"))
}
