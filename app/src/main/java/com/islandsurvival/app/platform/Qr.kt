package com.islandsurvival.app.platform

import android.content.Context
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** 1.0.0: QR codes for 讀書室 and adding friends ([com.islandsurvival.app.domain.JoinLink]). */
object QrCode {
    /** [text] as a QR code, one pixel per module plus a 2-module margin (scale it up without smoothing). */
    fun bitmap(text: String, dark: Int = 0xFF1B1B1B.toInt(), light: Int = 0xFFFFFFFF.toInt()): Bitmap {
        val m = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, 0, 0,
            mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.CHARACTER_SET to "UTF-8"),
        )
        val px = IntArray(m.width * m.height) { i -> if (m[i % m.width, i / m.width]) dark else light }
        return Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
    }
}

/** Reads a QR code with Google Play services' scanner (it asks for nothing: it shows its own camera). */
object QrScanner {
    /** Tests: stands in for the camera. */
    @Volatile
    var fake: (() -> String?)? = null

    /** [onResult] gets the text read, or null (cancelled, or the scanner isn't available). */
    fun scan(context: Context, onResult: (String?) -> Unit) {
        fake?.let { onResult(it()); return }
        val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
            .build()
        runCatching {
            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, options).startScan()
                .addOnSuccessListener { onResult(it.rawValue) }
                .addOnCanceledListener { onResult(null) }
                .addOnFailureListener { onResult(null) }
        }.onFailure { onResult(null) }
    }
}
