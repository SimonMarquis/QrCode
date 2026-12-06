package fr.smarquis.qrcode.ui

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Converts a legacy [Spanned] (built with androidx core-text spans) to a Compose [AnnotatedString],
 * preserving the bold / color / relative-size styling used by [fr.smarquis.qrcode.model.Barcode].
 *
 * Plain [CharSequence]s are returned as-is.
 *
 * @param baseFontSize the font size of the surrounding [androidx.compose.material3.Text], used to
 * resolve [RelativeSizeSpan] into absolute sizes.
 */
fun CharSequence?.toAnnotatedString(baseFontSize: TextUnit = 16.sp): AnnotatedString {
    val spanned = this as? Spanned ?: return AnnotatedString(this?.toString().orEmpty())
    return buildAnnotatedString {
        append(spanned.toString())
        spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
            when (span) {
                is StyleSpan -> if (span.style == Typeface.BOLD) {
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), spanned.getSpanStart(span), spanned.getSpanEnd(span))
                }
                is ForegroundColorSpan -> {
                    addStyle(SpanStyle(color = Color(span.foregroundColor)), spanned.getSpanStart(span), spanned.getSpanEnd(span))
                }
                is RelativeSizeSpan -> {
                    addStyle(
                        SpanStyle(fontSize = (baseFontSize.value * span.sizeChange).sp),
                        spanned.getSpanStart(span),
                        spanned.getSpanEnd(span),
                    )
                }
            }
        }
    }
}
