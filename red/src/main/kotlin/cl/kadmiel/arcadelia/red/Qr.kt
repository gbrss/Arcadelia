package cl.kadmiel.arcadelia.red

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** El código QR como cuadrícula: true es un cuadro oscuro. */
fun cuadriculaQr(texto: String): Array<BooleanArray> {
    val m = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    return Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y) } }
}
