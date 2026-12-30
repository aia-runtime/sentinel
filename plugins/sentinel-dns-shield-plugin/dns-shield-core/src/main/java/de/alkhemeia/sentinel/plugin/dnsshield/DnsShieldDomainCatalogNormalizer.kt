package de.alkhemeia.sentinel.plugin.dnsshield

import java.util.Locale

/**
 * Normalizes common DNS domain catalog formats (plain domains, hosts files, AdGuard/uBlock `||domain^`)
 * into canonical lowercase hostnames. Rejects comments, IP addresses, wildcards, and localhost.
 */
object DnsShieldDomainCatalogNormalizer {

    private val DOMAIN_REGEX = Regex(
        "^(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}$"
    )
    private val LOCAL_NAMES = setOf(
        "localhost",
        "localhost.localdomain",
        "local",
        "broadcasthost",
        "ip6-localhost",
        "ip6-loopback",
    )

    fun normalizeLine(rawLine: String): String? {
        var line = rawLine.trim()
        if (line.isEmpty()) return null
        if (line.startsWith("#") || line.startsWith("!") || line.startsWith("@@") || line.startsWith("[")) {
            return null
        }

        // Strip inline comments
        val hashIdx = line.indexOf('#')
        if (hashIdx >= 0) line = line.substring(0, hashIdx).trim()
        if (line.isEmpty()) return null

        // AdGuard / uBlock format: ||example.com^ or ||example.com^$third-party
        if (line.startsWith("||")) {
            line = line.removePrefix("||")
            val caretIdx = line.indexOf('^')
            if (caretIdx >= 0) line = line.substring(0, caretIdx)
            val dollarIdx = line.indexOf('$')
            if (dollarIdx >= 0) line = line.substring(0, dollarIdx)
            val slashIdx = line.indexOf('/')
            if (slashIdx >= 0) line = line.substring(0, slashIdx)
        } else {
            // Hosts file format: 0.0.0.0 example.com or 127.0.0.1 example.com
            val parts = line.split(Regex("\\s+"))
            line = when {
                parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::" || parts[0] == "::1") ->
                    parts[1]
                parts.size == 1 -> parts[0]
                else -> return null
            }
        }

        val normalized = line.trim().trimEnd('.').lowercase(Locale.US)
        if (normalized.isEmpty() || normalized in LOCAL_NAMES) return null
        if (!DOMAIN_REGEX.matches(normalized)) return null
        return normalized
    }

    fun normalizeDomainInput(raw: String): String? {
        var cleaned = raw.trim().lowercase(Locale.US)
        cleaned = cleaned.removePrefix("https://").removePrefix("http://")
        val slash = cleaned.indexOf('/')
        if (slash >= 0) cleaned = cleaned.substring(0, slash)
        val colon = cleaned.indexOf(':')
        if (colon >= 0) cleaned = cleaned.substring(0, colon)
        cleaned = cleaned.trim().trimEnd('.')
        return if (cleaned.isNotEmpty() && cleaned !in LOCAL_NAMES && DOMAIN_REGEX.matches(cleaned)) {
            cleaned
        } else {
            null
        }
    }
}
