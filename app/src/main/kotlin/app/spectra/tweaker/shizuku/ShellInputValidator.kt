// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.shizuku

/**
 * ShellInputValidator — enforces strict validation and quoting for dynamic arguments
 * passed to Shizuku/root shell execution to protect against shell injection.
 */
object ShellInputValidator {

    // Package names: standard Android package format (e.g., com.example.app, app_name)
    private val PACKAGE_REGEX = Regex("""^[a-zA-Z0-9_]+(\.[a-zA-Z0-9_]+)+$""")

    // Hostnames: standard RFC 1123 DNS hostname / FQDN (e.g., dns.google, 1dot1dot1dot1.cloudflare-dns.com)
    private val HOSTNAME_REGEX = Regex("""^([a-zA-Z0-9]|[a-zA-Z0-9][a-zA-Z0-9\-]*[a-zA-Z0-9])(\.([a-zA-Z0-9]|[a-zA-Z0-9][a-zA-Z0-9\-]*[a-zA-Z0-9]))+$""")

    // Alphanumeric + underscores/dashes (e.g., setting keys, table names, op names)
    private val SAFE_IDENTIFIER_REGEX = Regex("""^[a-zA-Z0-9_\-]+$""")

    fun isValidPackageName(pkg: String): Boolean =
        pkg.isNotBlank() && PACKAGE_REGEX.matches(pkg.trim())

    fun isValidHostname(hostname: String): Boolean =
        hostname.isNotBlank() && HOSTNAME_REGEX.matches(hostname.trim())

    fun isValidIdentifier(id: String): Boolean =
        id.isNotBlank() && SAFE_IDENTIFIER_REGEX.matches(id.trim())

    /**
     * Safely single-quotes an argument for POSIX shell execution,
     * escaping internal single quotes (e.g. 'foo'\''bar').
     */
    fun quote(arg: String): String =
        "'" + arg.replace("'", "'\\''") + "'"

    /**
     * Validates that the package name is strictly alphanumeric with dots and underscores,
     * returning the safely shell-quoted representation.
     * Throws IllegalArgumentException if invalid.
     */
    fun requireValidPackage(pkg: String): String {
        val clean = pkg.trim()
        require(isValidPackageName(clean)) { "Invalid package name: $clean" }
        return quote(clean)
    }

    /**
     * Validates that the hostname is valid RFC 1123, returning safely shell-quoted string.
     * Throws IllegalArgumentException if invalid.
     */
    fun requireValidHostname(hostname: String): String {
        val clean = hostname.trim()
        require(isValidHostname(clean)) { "Invalid hostname: $clean" }
        return quote(clean)
    }
}
