package com.nuvio.tv.core.dub

/** DubPipelineRunner'─▒n ├ğa─ş─▒rd─▒─ş─▒ "js_unpack" ve "rapidrame_decode" i┼şlemleri. */
internal fun DubOps.jsUnpack(input: String): String? = DubPacked.jsUnpack(input)

internal fun DubOps.rapidrameDecode(input: String): String = DubPacked.rapidrameDecode(input)

/**
 * "xor_b64": iki base64 metni ├ğ├Âzer ve ilkini ikincinin baytlar─▒yla (anahtar d├Âng├╝l├╝) XOR'lar.
 * SetFilmIzle k├Âpr├╝ sayfas─▒ (`cerceve("b2", A, B)`) ger├ğek oynat─▒c─▒ adresini b├Âyle saklar.
 * ├ç─▒kt─▒ UTF-8 metindir; "|" ile ayr─▒lm─▒┼ş birden ├ğok de─şer i├ğerebilir.
 */
internal fun DubOps.xorBase64(first: String, second: String): String? {
    fun dec(s: String): ByteArray? = try {
        android.util.Base64.decode(s.replace("\\/", "/").trim(), android.util.Base64.DEFAULT)
    } catch (e: IllegalArgumentException) {
        null
    }
    val a = dec(first) ?: return null
    val b = dec(second) ?: return null
    if (a.isEmpty() || b.isEmpty()) return null
    return String(ByteArray(a.size) { i -> (a[i].toInt() xor b[i % b.size].toInt()).toByte() }, Charsets.UTF_8)
}

