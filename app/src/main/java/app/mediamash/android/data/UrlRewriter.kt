package app.mediamash.android.data

import java.net.URI

/**
 * Backend often mints absolute proxy URLs with PUBLIC_URL=http://localhost:3000.
 * On a phone/emulator that host is wrong — rewrite to the configured API base.
 */
object UrlRewriter {
    private val localHostPattern = Regex(
        """^https?://(localhost|127\.0\.0\.1|0\.0\.0\.0|\[::1\])(:\d+)?(?=/|$)""",
        RegexOption.IGNORE_CASE,
    )

    fun rewrite(raw: String?, apiBaseUrl: String): String? {
        if (raw.isNullOrBlank()) return raw
        val base = apiBaseUrl.trim().trimEnd('/')
        if (base.isEmpty()) return raw

        val trimmed = raw.trim()

        // Relative proxy / API path
        if (trimmed.startsWith("/")) {
            return "$base$trimmed"
        }

        // Absolute localhost (any port) → configured API origin
        if (localHostPattern.containsMatchIn(trimmed)) {
            return localHostPattern.replaceFirst(trimmed, base)
        }

        // Same path on a different loopback form already covered; also map
        // http://localhost:3000/... when base includes path (rare).
        return try {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase() ?: return trimmed
            if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "::1") {
                val baseUri = URI(base)
                URI(
                    baseUri.scheme,
                    baseUri.authority,
                    uri.path,
                    uri.query,
                    uri.fragment,
                ).toString()
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    fun rewriteSources(response: SourcesResponse, apiBaseUrl: String): SourcesResponse {
        return response.copy(
            sources = response.sources.map { src ->
                src.copy(url = rewrite(src.url, apiBaseUrl) ?: src.url)
            },
            subtitles = response.subtitles.map { sub ->
                sub.copy(url = rewrite(sub.url, apiBaseUrl) ?: sub.url)
            },
        )
    }
}
