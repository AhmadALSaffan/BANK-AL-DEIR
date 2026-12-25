package bankal_deir.com.Login

import android.app.Activity
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

/** Texts a code to a phone. Kept outside the screens because two of them share one code. */
object PhoneSignIn {
    const val WAIT_SECONDS = 60L

    var verificationId: String? = null
        private set
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    /** [onRecognised] is called when Android reads the text by itself and no typing is needed. */
    fun textCode(
        activity: Activity,
        phone: String,
        again: Boolean = false,
        onSent: () -> Unit,
        onRecognised: (PhoneAuthCredential) -> Unit,
        onFailed: (String) -> Unit
    ) {
        val options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
            .setPhoneNumber(phone)
            .setTimeout(WAIT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                    verificationId = id
                    resendToken = token
                    onSent()
                }

                override fun onVerificationCompleted(credential: PhoneAuthCredential) = onRecognised(credential)

                override fun onVerificationFailed(error: FirebaseException) {
                    Log.e("PhoneSignIn", "Code was not sent", error)
                    onFailed(
                        if (error is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException)
                            "That phone number doesn't look right."
                        else signInProblem(error)
                    )
                }
            })
        if (again) resendToken?.let { options.setForceResendingToken(it) }
        PhoneAuthProvider.verifyPhoneNumber(options.build())
    }
}
