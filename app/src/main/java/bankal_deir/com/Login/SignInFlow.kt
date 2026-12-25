package bankal_deir.com.Login

import android.app.Activity
import android.content.Intent
import android.util.Log
import android.util.Patterns
import bankal_deir.com.pinPage.PinPage
import bankal_deir.com.pinPage.createPinCode
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.database.FirebaseDatabase

/**
 * Where a signed-in person goes next: their PIN, choosing one, or (after signing in by phone
 * for the first time) telling the bank who they are.
 */
fun Activity.openAfterSignIn(newPhone: String? = null, onFailed: (String) -> Unit) {
    val uid = FirebaseAuth.getInstance().uid ?: return onFailed("Couldn't log you in. Try again.")
    FirebaseDatabase.getInstance().getReference("users").child(uid).get()
        .addOnSuccessListener { user ->
            if (isDestroyed) return@addOnSuccessListener
            val next = when {
                user.child("pin").exists() -> Intent(this, PinPage::class.java)
                newPhone != null && !user.exists() ->
                    Intent(this, RegisterUserDetails::class.java).putExtra("phoneNumber", newPhone)
                else -> Intent(this, createPinCode::class.java)
            }
            startActivity(next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
        .addOnFailureListener {
            Log.e("SignIn", "Could not read the account", it)
            if (!isDestroyed) onFailed(signInProblem(it))
        }
}

/** What went wrong, in words that say what to do about it. */
fun signInProblem(error: Throwable): String = when (error) {
    is FirebaseNetworkException -> "You're offline. Check your connection and try again."
    is FirebaseTooManyRequestsException -> "Too many tries. Wait a few minutes, then try again."
    is FirebaseAuthWeakPasswordException -> "Choose a password with at least 6 characters."
    is FirebaseAuthUserCollisionException -> "There's already an account with this email. Log in instead."
    is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException ->
        "That doesn't match an account. Check it and try again."
    else -> "That didn't work. Try again in a moment."
}

fun looksLikeEmail(text: String) = Patterns.EMAIL_ADDRESS.matcher(text).matches()
