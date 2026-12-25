package bankal_deir.com.common
import bankal_deir.com.R
import bankal_deir.com.databinding.SheetOtpBinding
import androidx.core.widget.doAfterTextChanged

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Shared 4-digit confirmation step. Sends the code as a notification, then asks the
 * user to type it back. [onVerified] only runs once the correct code is entered, so
 * callers can wrap any money-moving action with it.
 */
object OtpGate {

    private const val NOTIF_ID = 4202
    private const val CHANNEL_ID = "otp_channel"

    fun require(
        activity: Activity,
        confirmText: String = "Confirm payment",
        onCancelled: () -> Unit = {},
        onVerified: () -> Unit
    ) {
        var code = randomCode()
        postCode(activity, code)

        val view = SheetOtpBinding.inflate(activity.layoutInflater)
        val sheet = activity.openSheet(view.root, view.codeField)
        var verified = false
        view.otpBody.text = "We sent 4 digits to your notifications."
        view.btnVerifyOtp.text = confirmText

        fun check() {
            when (view.codeField.text.toString()) {
                code -> {
                    verified = true
                    sheet.dismiss()
                }
                "" -> view.otpError.say("Type the 4 digits first.", view.codeField)
                else -> {
                    view.otpError.say("That isn't the code.", view.codeField)
                    view.codeField.text = null
                }
            }
        }
        view.codeField.doAfterTextChanged { if (!it.isNullOrEmpty()) view.otpError.say(null) }
        view.btnVerifyOtp.setOnClickListener { check() }
        view.btnResendOtp.setOnClickListener {
            code = randomCode()
            postCode(activity, code)
            view.codeField.text = null
            view.otpBody.text = "A new code is in your notifications."
            Motion.rise(view.otpBody, distanceDp = 6f)
        }
        view.btnCancelOtp.setOnClickListener { sheet.dismiss() }
        sheet.setOnDismissListener {
            NotificationManagerCompat.from(activity).cancel(NOTIF_ID)
            if (verified) onVerified() else onCancelled()
        }
    }

    private fun randomCode() = (1000..9999).random().toString()

    private fun postCode(activity: Activity, code: String) {
        val nm = activity.getSystemService(Activity.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Verification codes", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val notif = NotificationCompat.Builder(activity, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lock)
            .setColor(0xFF7A1B2E.toInt()) // enamel oxblood accent
            .setContentTitle("Bank Al-Deir code")
            .setContentText("Your code is $code. Do not share it with anyone.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                activity, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            NotificationManagerCompat.from(activity).notify(NOTIF_ID, notif)
        } else {
            // Notifications are off — show the code so the user isn't locked out.
            Toast.makeText(activity, "Your code: $code", Toast.LENGTH_LONG).show()
        }
    }

    /** Asks for notification permission if we don't have it yet. */
    fun ensurePermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                activity, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 991)
        }
    }
}
