package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val QUIET_SHARE = 0.055f
private val QrPaper = Color(0xFFF6EDDF)
private val QrInk = Color(0xFF17130F)

@Composable
fun TvQrCode(text: String, size: Dp, modifier: Modifier = Modifier) {
    val code = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }
    Canvas(modifier.size(size).background(QrPaper, RoundedCornerShape(size * QUIET_SHARE)).padding(size * QUIET_SHARE).semantics { contentDescription = "QR code" }) {
        val cell = this.size.width / code.width
        repeat(code.height) { y ->
            repeat(code.width) { x ->
                if (code[x, y]) drawRect(QrInk, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

@Composable
fun TvQrPanel(title: String, url: String, onClose: () -> Unit) {
    val entry = rememberEntry()
    TvPanel(title, entry, onClose, "Scan this with your phone's camera to open the page there.") {
        TvQrCode(url, TvPanelContentWidth, Modifier.padding(vertical = 18.dp))
        Text(url.substringAfter("://"), style = TvText.detail, color = ArclightTheme.colors.muted)
        TvButton("Done", onClose, Modifier.padding(top = 18.dp).entersAt(entry))
    }
}
