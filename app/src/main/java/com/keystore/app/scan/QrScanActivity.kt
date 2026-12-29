package com.keystore.app.scan

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import com.journeyapps.barcodescanner.CaptureManager
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.Size
import com.keystore.app.R

/**
 * A QR-only capture screen.
 *
 * The library's default [com.journeyapps.barcodescanner.CaptureActivity] draws a
 * wide, laser-across-the-middle viewfinder that looks like a 1D *barcode*
 * scanner. For 2FA we only ever read QR codes, so this activity forces a
 * **square** framing box that reads as a QR scanner. Everything else (decoding,
 * result plumbing, permission handling) is delegated to [CaptureManager] so the
 * ScanContract/ScanOptions flow keeps working unchanged.
 */
class QrScanActivity : Activity() {

    private lateinit var capture: CaptureManager
    private lateinit var barcodeScannerView: DecoratedBarcodeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_qr_scan)

        barcodeScannerView = findViewById(R.id.zxing_barcode_scanner)
        applySquareFrame()

        capture = CaptureManager(this, barcodeScannerView)
        capture.initializeFromIntent(intent, savedInstanceState)
        capture.decode()
    }

    /** Make the scanning window a centred square instead of a wide rectangle. */
    private fun applySquareFrame() {
        val metrics = resources.displayMetrics
        val shorter = minOf(metrics.widthPixels, metrics.heightPixels)
        // ~70% of the shorter screen edge, so the box is comfortably square.
        val side = (shorter * 0.7f).toInt()
        barcodeScannerView.barcodeView.setFramingRectSize(Size(side, side))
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

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySquareFrame()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        capture.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return barcodeScannerView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }
}
