package bankal_deir.com.scanner
import bankal_deir.com.R

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.journeyapps.barcodescanner.Size
import bankal_deir.com.common.padForBarsAndKeyboard
import androidx.activity.enableEdgeToEdge
import android.view.View
import android.content.pm.PackageManager
import android.view.KeyEvent
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.journeyapps.barcodescanner.CaptureManager
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.camera.CameraSettings

class CustomCaptureActivity : AppCompatActivity() {
    private lateinit var capture: CaptureManager
    private lateinit var barcodeView: DecoratedBarcodeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_custom_scanner)

        barcodeView = findViewById(R.id.barcode_scanner)
        barcodeView.cameraSettings.focusMode = CameraSettings.FocusMode.CONTINUOUS

        capture = CaptureManager(this, barcodeView)
        capture.initializeFromIntent(intent, savedInstanceState)
        capture.decode()

        // Scan exactly what the frame shows.
        val side = (resources.displayMetrics.run { minOf(widthPixels, heightPixels) } * CustomViewfinderView.SHARE).toInt()
        barcodeView.barcodeView.framingRectSize = Size(side, side)

        padForBarsAndKeyboard(findViewById(R.id.scanControls))
        findViewById<View>(R.id.btn_cancel).setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }
        val torch = findViewById<Button>(R.id.btnTorch)
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) torch.visibility = View.GONE
        var lit = false
        torch.setOnClickListener {
            lit = !lit
            if (lit) barcodeView.setTorchOn() else barcodeView.setTorchOff()
            torch.text = if (lit) "Light off" else "Light"
        }
    }

    override fun onResume() {
        super.onResume()
        capture.onResume()
    }

    override fun onPause() {
        super.onPause()
        capture.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        capture.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        capture.onSaveInstanceState(outState)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return barcodeView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }
}