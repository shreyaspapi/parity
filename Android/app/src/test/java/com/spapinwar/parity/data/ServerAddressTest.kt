package com.spapinwar.parity.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {
    @Test
    fun bareIpBecomesHttpGraphQL() {
        assertEquals("http://192.168.1.20/graphql", ServerAddress.normalize("192.168.1.20"))
        assertEquals("http://192.168.1.20:3001/graphql", ServerAddress.normalize(" 192.168.1.20:3001 "))
    }

    @Test
    fun unraidNetHostsUseHttps() {
        assertEquals("https://tower.myunraid.net/graphql", ServerAddress.normalize("tower.myunraid.net"))
        assertEquals("https://abc.unraid.net:443/graphql", ServerAddress.normalize("abc.unraid.net:443"))
        assertEquals("http://tower.local/graphql", ServerAddress.normalize("tower.local"))
    }

    @Test
    fun fullUrlsWithPathAreLeftAlone() {
        assertEquals("https://tower.local:3001/graphql", ServerAddress.normalize("https://tower.local:3001/graphql"))
        assertEquals("http://10.0.0.5/custom/path", ServerAddress.normalize("http://10.0.0.5/custom/path"))
    }

    @Test
    fun emptyOrRootPathGetsGraphQL() {
        assertEquals("http://10.0.0.5:8080/graphql", ServerAddress.normalize("http://10.0.0.5:8080"))
        assertEquals("http://10.0.0.5/graphql", ServerAddress.normalize("http://10.0.0.5/"))
        assertEquals("", ServerAddress.normalize("   "))
    }

    @Test
    fun hostAndOrigin() {
        assertEquals("192.168.1.20", ServerAddress.host("192.168.1.20"))
        assertEquals("https://tower.myunraid.net", ServerAddress.origin("tower.myunraid.net"))
        assertEquals("http://10.0.0.5:3001", ServerAddress.origin("http://10.0.0.5:3001/graphql"))
        assertNull(ServerAddress.host(""))
    }
}
