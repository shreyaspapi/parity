package com.spapinwar.parity.data

import java.net.URI

/**
 * Accepts what people actually type for a server address.
 * "192.168.1.20" -> "http://192.168.1.20/graphql", "tower.myunraid.net" -> "https://tower.myunraid.net/graphql".
 * Full URLs with a scheme and a path are left alone.
 */
object ServerAddress {
    fun normalize(raw: String): String {
        var text = raw.trim()
        if (text.isEmpty()) return text
        if (!text.contains("://")) {
            val host = text.substringBefore('/').substringBefore(':').lowercase()
            val secure = host.endsWith("unraid.net")
            text = (if (secure) "https://" else "http://") + text
        }
        val uri = runCatching { URI(text) }.getOrNull() ?: return text
        val authority = uri.rawAuthority ?: return text
        val path = uri.rawPath
        if (!path.isNullOrEmpty() && path != "/") return text
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        val fragment = uri.rawFragment?.let { "#$it" } ?: ""
        return "${uri.scheme}://$authority/graphql$query$fragment"
    }

    /** Host of a normalized address, used as the default server name. */
    fun host(url: String): String? = runCatching { URI(normalize(url)).host }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** "scheme://host:port" of the server, for resolving relative notification links. */
    fun origin(url: String): String? = runCatching {
        val uri = URI(normalize(url))
        uri.rawAuthority?.let { "${uri.scheme}://$it" }
    }.getOrNull()
}
