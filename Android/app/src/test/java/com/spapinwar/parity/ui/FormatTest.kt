package com.spapinwar.parity.ui

import com.spapinwar.parity.data.ArrayCapacity
import com.spapinwar.parity.data.ArrayInfo
import com.spapinwar.parity.data.DemoData
import com.spapinwar.parity.data.Disk
import com.spapinwar.parity.data.DiskCapacity
import com.spapinwar.parity.data.FlexibleString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class FormatTest {
    @Test
    fun sizesAreDecimalWithThreeSignificantDigits() {
        assertEquals("1.02 kB", UnraidFormat.size(1024.0, Locale.US))
        assertEquals("412 GB", UnraidFormat.size(412_000_000_000.0, Locale.US))
        assertEquals("26.4 TB", UnraidFormat.size(26_400_000_000_000.0, Locale.US))
        assertEquals("9,87 TB", UnraidFormat.size(9_870_000_000_000.0, Locale.GERMANY))
    }

    @Test
    fun kilobytesOrBytesHeuristic() {
        assertEquals(1024.0, UnraidFormat.bytesFromKilobytesOrBytes(1.0), 0.0)
        assertEquals(2e12, UnraidFormat.bytesFromKilobytesOrBytes(2e12), 0.0)
        assertNull(UnraidFormat.sizeKilobytes(0.0))
        assertEquals("not a number", UnraidFormat.size(FlexibleString.of("not a number")))
    }

    @Test
    fun uptime() {
        val seconds = (23 * 86_400 + 4 * 3_600 + 720).toLong()
        assertEquals(seconds, UnraidFormat.uptimeSeconds(FlexibleString.of(seconds.toDouble())))
        val now = Instant.parse("2025-01-02T03:00:00Z")
        assertEquals(97_200L, UnraidFormat.uptimeSeconds(FlexibleString.of("2025-01-01T00:00:00.000Z"), now))
        val (first, second) = UnraidFormat.uptimeParts(seconds)
        assertEquals(23L to UnraidFormat.UptimeUnit.DAY, first)
        assertEquals(4L to UnraidFormat.UptimeUnit.HOUR, second)
        assertEquals((1L to UnraidFormat.UptimeUnit.HOUR) to (5L to UnraidFormat.UptimeUnit.MINUTE), UnraidFormat.uptimeParts(3_900))
        assertNull(UnraidFormat.uptimeSeconds(FlexibleString.of("garbage")))
    }

    @Test
    fun namesAndSubjects() {
        assertEquals("Disk 1", UnraidFormat.diskName("disk1"))
        assertEquals("Parity 2", UnraidFormat.diskName("parity2"))
        assertEquals("Cache", UnraidFormat.diskName("cache"))
        assertEquals("Started", UnraidFormat.capitalized("STARTED"))
        assertEquals("Disk 4 is running warm", UnraidFormat.notificationSubject("Warning [TOWER] - disk 4 is running warm"))
        assertEquals("Array health report", UnraidFormat.notificationSubject("Notice [TOWER] - array health report [PASS]"))
        assertEquals("Plain subject", UnraidFormat.notificationSubject("Plain subject"))
        assertEquals("38%", UnraidFormat.percent(37.6))
    }

    @Test
    fun thresholds() {
        assertEquals(Level.GOOD, temperatureLevel(44.9))
        assertEquals(Level.WARN, temperatureLevel(45.0))
        assertEquals(Level.BAD, temperatureLevel(55.0))
        assertEquals(Level.GOOD, usageLevel(0.84))
        assertEquals(Level.WARN, usageLevel(0.9))
        assertEquals(Level.BAD, usageLevel(0.97))
    }

    @Test
    fun tileIndexMatchesTheIOSHash() {
        // Swift: sum = (sum &* 31 &+ scalar) & 0xFFFF over unicode scalars, then sum % count.
        var sum = 0
        "plex".forEach { sum = (sum * 31 + it.code) and 0xFFFF }
        assertEquals(sum % 12, tileIndex("plex", 12))
        assertEquals(tileIndex("immich", 12), tileIndex("immich", 12))
    }

    @Test
    fun arrayHealthFromDemoData() {
        val array = DemoData.dashboard.array
        assertTrue(ArrayHealth.isStarted(array))
        assertTrue(ArrayHealth.isHealthy(array))
        assertEquals(46.0, ArrayHealth.hottest(array))
        assertEquals("disk4", ArrayHealth.hottestDiskName(array))
    }

    @Test
    fun poolOnlyServersUseCombinedPoolCapacity() {
        val array = ArrayInfo(
            state = "STARTED",
            capacity = ArrayCapacity(kilobytes = DiskCapacity(total = 0.0, used = 0.0, free = 0.0)),
            caches = listOf(
                Disk(name = "zfs", fsSize = 1000.0, fsUsed = 250.0, fsFree = 750.0),
                Disk(name = "nvme", fsSize = 500.0, fsUsed = 100.0),
            ),
        )
        assertEquals(DiskCapacity(total = 1500.0, used = 350.0, free = 1150.0), ArrayHealth.capacity(array))
        assertNull(ArrayHealth.capacity(ArrayInfo()))
    }

    @Test
    fun diskHealthChips() {
        assertTrue(diskHealth("DISK_OK")!!.ok)
        val disabled = diskHealth("DISK_DSBL")!!
        assertFalse(disabled.ok)
        assertEquals("Dsbl", disabled.text)
        assertTrue(diskHealth("DISK_NP")!!.notPresent)
        assertNull(diskHealth(null))
        assertFalse(ArrayHealth.isHealthy(ArrayInfo(disks = listOf(Disk(name = "disk1", status = "DISK_INVALID")))))
    }
}
