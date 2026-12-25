package bankal_deir.com.recive

import android.graphics.Bitmap
import android.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReciveViewModel : ViewModel() {
    private val repo = ReciveRepository()

    val userData = MutableStateFlow<Map<String, Any?>?>(null)
    val qrBitmap = MutableStateFlow<Bitmap?>(null)
    val failed = MutableStateFlow(false)

    fun loadUserData() {
        val uid = repo.getCurrentUserId() ?: return
        failed.value = false
        repo.getUserData(uid) { data ->
            userData.value = data
            failed.value = data == null
            val accountNumber = data?.get("accountNumber")?.toString() ?: ""
            if (accountNumber.isNotEmpty()) {
                viewModelScope.launch {
                    qrBitmap.value = withContext(Dispatchers.Default) { qrFor(accountNumber) }
                }
            }
        }
    }

    /** Black modules on transparent, large enough to stay crisp on the ticket. */
    private fun qrFor(text: String): Bitmap? = try {
        val size = 800
        val hints = mapOf(EncodeHintType.MARGIN to 0)
        val matrix = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size) { i ->
            if (matrix.get(i % size, i / size)) Color.BLACK else Color.TRANSPARENT
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    } catch (e: WriterException) {
        null
    }
}
