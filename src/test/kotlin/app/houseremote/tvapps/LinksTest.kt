package app.houseremote.tvapps

import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.toByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

private const val KEY = "yMnKy8zNzs_Q0dLT1NXW19jZ2tvc3d7f4OHi4-Tl5uc"
private const val NONCE = "000102030405060708090a0b"
private const val ANSWER =
    "000102030405060708090a0bd20575f860f429e2b39a57d42b86b5a7b3d367a09fe3b10d64576f6465fd3e001bbbb934e286" +
        "b893cbaa71f22b50221a339f48804cb8c407b58f2b4627adbbc9bfa251d029d41243baeef45070618ec581f44c55da1cadb7" +
        "39e6ac92a4e63c56f3cd10c2fc4d584258940a6b"

class LinksTest {

    private val listApps =
        ListApps(61001, "c8c9cacbcccdcecfd0d1d2d3d4d5d6d7d8d9dadbdcdddedfe0e1e2e3e4e5e6e7".decodeHex())

    /** DEVELOPERS.md prints these, for others to test their remotes with. They were made with Python's cryptography. */
    @Test
    fun `the links and the answer stay as they were published`() {
        assertEquals(OpenApp("com.example.films"), readLink("housetvapps://open/com.example.films"))
        assertEquals(OpenPictureSettings, readLink("housetvapps://settings/picture"))
        assertEquals(listApps, readLink("housetvapps://list?port=61001&key=$KEY"))
        val apps =
            listOf(
                ListedApp("com.example.films", "Películas", "010203".decodeHex()),
                ListedApp("com.example.news", "News"),
                ListedApp("com.example.home", "Home", is_home_screen = true),
            )
        assertEquals(ANSWER, listApps.answer(apps, NONCE.decodeHex().toByteArray()).toByteString().hex())
    }

    @Test
    fun `unknown parts of a link are ignored`() {
        assertEquals(OpenApp("com.example.films"), readLink("housetvapps://open/com.example.films/later?later=1#later"))
        assertEquals(OpenPictureSettings, readLink("housetvapps://settings/picture/later?later=1#later"))
        assertEquals(listApps, readLink("housetvapps://list/later?later=1&port=61001&later&key=$KEY&=#later"))
    }

    @Test
    fun `broken and unknown links are refused`() {
        fun list(port: String = "port=1", key: String = "key=$KEY") = "housetvapps://list?$port&$key"
        assertNotNull(readLink(list()))
        val links =
            listOf(
                "",
                "housetvapps:list",
                "housetvapps://list",
                "housetvapps://list?",
                "housetvapps://open",
                "housetvapps://open/",
                "housetvapps://open//com.example.films",
                "housetvapps://settings",
                "housetvapps://settings/later",
                "housetvapps://later/thing",
                "https://open/com.example.films",
                list(port = "port"),
                list(port = "port=%zz"),
                list(port = "port=0"),
                list(port = "port=65536"),
                list(key = "key="),
                list(key = "key=${KEY.dropLast(2)}"),
                list(key = "key=${KEY}AA"),
                list(key = "key=${KEY.dropLast(1)}!"),
            )
        assertEquals(emptyList<String>(), links.filter { readLink(it) != null })
    }
}
