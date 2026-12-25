package bankal_deir.com.Login.repository

import androidx.lifecycle.liveData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AuthRepository {

    private val firebaseAuth = FirebaseAuth.getInstance()
    private val firebaseDb = FirebaseDatabase.getInstance().reference
    fun login(email: String, password: String) = liveData(Dispatchers.IO) {
        try {
            firebaseAuth.signInWithEmailAndPassword(email, password).await()
            emit(Result.success(true))
        } catch (e: Exception) {
            emit(Result.failure(e))
        }
    }

    fun saveUserProfile(userId: String, firstName: String, lastName: String, email: String) = liveData(Dispatchers.IO) {
        try {
            val iban = generateIBAN(userId)
            val accountNumber = generateAccountNumber()
            val walletId = generateWalletId()
            val userMap = mapOf(
                "userId" to userId,
                "firstName" to firstName,
                "lastName" to lastName,
                "email" to email,
                "accountNumber" to accountNumber,
                "iban" to iban,
                "walletId" to walletId
            )
            val walletMap = mapOf(
                "userId" to userId,
                "walletNumber" to walletId,
                "Balance" to 0
            )
            firebaseDb.child("wallets").child(walletId).setValue(walletMap).await()


            firebaseDb.child("users").child(userId).setValue(userMap).await()
            emit(Result.success(true))

        } catch (e: Exception) {
            emit(Result.failure(e))
        }
    }

    private fun generateIBAN(userId: String): String {
        return "SYR${System.currentTimeMillis()}${userId.take(5)}"
    }

    private fun generateAccountNumber(): String {
        return "ACC" + (1000000000..9999999999).random().toString()
    }

    private fun generateWalletId(): String {
        return "WAL" + UUID.randomUUID().toString().replace("-", "").take(12)
    }


    fun resetPassword(email: String) = liveData(Dispatchers.IO) {
        try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            emit(Result.success(true))
        } catch (e: Exception) {
            emit(Result.failure(e))
        }
    }
}
