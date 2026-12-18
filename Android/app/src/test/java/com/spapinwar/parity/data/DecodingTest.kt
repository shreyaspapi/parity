package com.spapinwar.parity.data

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DecodingTest {
    @Test
    fun dashboardAcceptsStringCapacitiesAndFlagLists() {
        val json = """
            {
              "info": {
                "os": { "hostname": "tower", "uptime": "2025-01-01T00:00:00.000Z" },
                "cpu": { "brand": "Ryzen", "cores": 8, "threads": 16, "flags": ["fpu", "vme"] },
                "baseboard": { "memMax": 137438953472, "memSlots": 4.0 },
                "devices": { "network": [{ "iface": "eth0", "speed": 1000 }] }
              },
              "metrics": { "memory": { "total": "68719476736", "used": 26113401159, "percentTotal": 38.5 } },
              "array": {
                "state": "STARTED",
                "capacity": { "kilobytes": { "total": "1000", "used": "400", "free": "600" } },
                "disks": [{ "name": "disk1", "temp": 34, "fsSize": "1000", "fsUsed": 400, "status": "DISK_OK", "unknownField": true }]
              },
              "docker": { "containers": [{ "id": "abc", "names": ["/plex"], "state": "RUNNING", "created": 1700000000 }] },
              "shares": [{ "name": "media", "used": "26400000000", "free": 9870000000 }]
            }
        """.trimIndent()
        val data = ParityJson.decodeFromString(DashboardData.serializer(), json)
        assertEquals(1000.0, data.array?.capacity?.kilobytes?.total)
        assertEquals(1000.0, data.array?.disks?.first()?.fsSize)
        assertEquals(16, data.info?.cpu?.threads)
        assertEquals("1000", data.info?.devices?.network?.first()?.speed)
        assertEquals(68_719_476_736.0, data.metrics?.memory?.total?.doubleValue)
        assertEquals(FlexibleString.Text("2025-01-01T00:00:00.000Z"), data.info?.os?.uptime)
        assertEquals("plex", data.docker?.containers?.first()?.displayName)
        assertTrue(data.docker?.containers?.first()?.isRunning == true)
        assertEquals(26_400_000_000.0, data.shares?.first()?.used)
    }

    @Test
    fun dashboardRoundTripsForTheOfflineCache() {
        val demo = DemoData.dashboard
        val encoded = ParityJson.encodeToString(DashboardData.serializer(), demo)
        assertEquals(demo, ParityJson.decodeFromString(DashboardData.serializer(), encoded))
    }

    @Test
    fun unparseableNumbersBecomeNull() {
        val disk = ParityJson.decodeFromString(Disk.serializer(), """{ "name": "disk1", "temp": "n/a", "fsSize": null }""")
        assertNull(disk.temp)
        assertNull(disk.fsSize)
    }

    @Test
    fun virtualMachinesFromObjectAndListShapes() {
        val objectShape = ParityJson.parseToJsonElement(
            """{ "vms": { "domain": [{ "id": "1", "name": "Win", "state": "RUNNING" }, { "id": "2", "state": "SHUTOFF" }] } }""",
        ) as JsonObject
        val vms = GraphQLClient.parseVirtualMachines(objectShape)
        assertEquals(listOf("Win", "2"), vms.map { it.displayName })
        assertTrue(vms.first().isRunning)

        val listShape = ParityJson.parseToJsonElement(
            """{ "vms": [{ "domain": { "id": "3", "name": "Ubuntu", "state": "RUNNING" } }] }""",
        ) as JsonObject
        assertEquals(listOf("Ubuntu"), GraphQLClient.parseVirtualMachines(listShape).map { it.displayName })
    }

    @Test
    fun graphQLDocumentsMatchTheIOSApp() {
        val swift = File("../../Parity/Parity/GraphQLOperations.swift")
        if (!swift.exists()) return // Only checked inside the full repository.
        val text = swift.readText().replace("\r\n", "\n")
        val documents = Regex("static let (\\w+) = \"\"\"\\n(.*?)\\n    \"\"\"", RegexOption.DOT_MATCHES_ALL)
            .findAll(text)
            .associate { match -> match.groupValues[1] to match.groupValues[2].lines().joinToString("\n") { it.removePrefix("    ") } }
        val kotlin = mapOf(
            "healthCheck" to GraphQLOperations.healthCheck,
            "dashboard" to GraphQLOperations.dashboard,
            "dockerContainers" to GraphQLOperations.dockerContainers,
            "vms" to GraphQLOperations.vms,
            "notifications" to GraphQLOperations.notifications,
            "startArray" to GraphQLOperations.startArray,
            "stopArray" to GraphQLOperations.stopArray,
            "startContainer" to GraphQLOperations.startContainer,
            "stopContainer" to GraphQLOperations.stopContainer,
            "startVM" to GraphQLOperations.startVM,
            "stopVM" to GraphQLOperations.stopVM,
        )
        assertEquals(documents.keys, kotlin.keys)
        kotlin.forEach { (name, document) -> assertEquals(name, documents[name], document) }
    }

    @Test
    fun localeBestMatch() {
        assertEquals(AppLocale.DE, AppLocale.bestMatch(listOf("de-AT")))
        assertEquals(AppLocale.ZH_HANS, AppLocale.bestMatch(listOf("zh-TW")))
        assertEquals(AppLocale.EN, AppLocale.bestMatch(listOf("xx")))
        assertEquals(AppLocale.PT, AppLocale.bestMatch(listOf("fi", "pt-BR")))
    }
}

class PoolOnlyDashboardTest {
    @org.junit.Test
    fun decodesAPoolOnlyServer() {
        val json = javaClass.classLoader!!.getResource("pool_only_dashboard.json")!!.readText()
        val data = ParityJson.decodeFromString(DashboardData.serializer(), json)
        // The client decodes from a parsed tree, which takes a different path through the serializers.
        val tree = ParityJson.decodeFromJsonElement(DashboardData.serializer(), ParityJson.parseToJsonElement(json))
        org.junit.Assert.assertEquals(data, tree)
        org.junit.Assert.assertEquals("NAS", data.vars?.name)
        org.junit.Assert.assertEquals(2, data.array?.caches?.size)
    }
}
