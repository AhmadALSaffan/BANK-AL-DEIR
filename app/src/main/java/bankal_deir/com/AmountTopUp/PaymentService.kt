package bankal_deir.com.AmountTopUp

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** Talks to the bank's payment server. Every call blocks, so call it off the main thread. */
object PaymentService {
    private const val BASE = "https://us-central1-bank-al-deir.cloudfunctions.net"

    /** A token to start a card payment with. Throws when the server cannot give one. */
    fun clientToken(context: Context): String {
        val conn = URL("$BASE/getBraintreeToken").openConnection() as HttpsURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        val raw = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getString("token")
        // The SDK refuses URLs that spell out port 443. A plain text replace keeps the rest of
        // the token untouched; rebuilding the JSON would escape its slashes and break it.
        val decoded = String(Base64.decode(raw, Base64.DEFAULT)).replace(":443", "")
        cacheConfiguration(context, JSONObject(decoded))
        return Base64.encodeToString(decoded.toByteArray(), Base64.NO_WRAP)
    }

    /** Saves the SDK's settings where it looks first, because its own download fails here. */
    private fun cacheConfiguration(context: Context, token: JSONObject) = try {
        val url = Uri.parse(token.getString("configUrl"))
            .buildUpon().appendQueryParameter("configVersion", "3").build().toString()
        val conn = URL(url).openConnection() as HttpsURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Authorization", "Bearer ${token.getString("authorizationFingerprint")}")
        if (conn.responseCode == 200) {
            val key = Base64.encodeToString(url.toByteArray(), Base64.DEFAULT)
            context.getSharedPreferences("BraintreeApi", Context.MODE_PRIVATE).edit()
                .putString(key, conn.inputStream.bufferedReader().use { it.readText() }).commit()
        }
        Unit
    } catch (e: Exception) {
        Log.w("PaymentService", "Settings were not cached: ${e.message}")
        Unit
    }

    /** Takes the payment. Null when it went through, otherwise the reason it did not. */
    fun charge(nonce: String, amount: Double): String? = try {
        val conn = URL("$BASE/processPayment").openConnection() as HttpsURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Content-Type", "application/json")
        val body = JSONObject().put("nonce", nonce).put("amount", String.format(Locale.US, "%.2f", amount))
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        if (conn.responseCode == 200) null
        else runCatching {
            JSONObject(conn.errorStream.bufferedReader().readText()).optString("error", "declined")
        }.getOrDefault("HTTP ${conn.responseCode}")
    } catch (e: Exception) {
        e.message ?: "network error"
    }
}
