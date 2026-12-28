package app.houseremote.tvapps

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import okio.ByteString
import okio.ByteString.Companion.decodeBase64

private const val KEY_BYTES = 32
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128

/** What a link asks for. Other people's remotes send them too, so never change what one means. */
sealed interface Request

/** Open the app with the package name [id]. */
data class OpenApp(val id: String) : Request

/** Open the TV's settings for the picture, such as its brightness. */
data object OpenPictureSettings : Request

/** Send the list of apps to the first client that connects to [port], encrypted with [key]. */
data class ListApps(val port: Int, val key: ByteString) : Request {

    /** The bytes that are sent. Every answer needs a new [nonce]. */
    fun answer(apps: List<ListedApp>, nonce: ByteArray = randomBytes(NONCE_BYTES)): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(), "AES"), GCMParameterSpec(TAG_BITS, nonce))
        return nonce + cipher.doFinal(AppList(apps).encode())
    }
}

/** Null when [link] is not one of ours. Unknown parts of a link are ignored. */
fun readLink(link: String): Request? {
    val uri =
        try {
            URI(link)
        } catch (_: URISyntaxException) {
            return null
        }
    if (uri.scheme != "housetvapps") return null
    return when (uri.authority) {
        "open" -> uri.firstPart?.takeIf { it.isNotEmpty() }?.let(::OpenApp)
        "settings" -> OpenPictureSettings.takeIf { uri.firstPart == "picture" }
        "list" -> readList(uri.rawQuery.orEmpty().split('&').associate(::readParameter))
        else -> null
    }
}

private val URI.firstPart
    get() = path.split('/').getOrNull(1)

private fun readList(parameters: Map<String, String>): ListApps? {
    val port = parameters["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    val key = parameters["key"]?.decodeBase64()?.takeIf { it.size == KEY_BYTES } ?: return null
    return ListApps(port, key)
}

private fun readParameter(text: String) =
    text.substringBefore('=') to URLDecoder.decode(text.substringAfter('=', ""), "UTF-8")

private fun randomBytes(count: Int) = ByteArray(count).also { SecureRandom().nextBytes(it) }
