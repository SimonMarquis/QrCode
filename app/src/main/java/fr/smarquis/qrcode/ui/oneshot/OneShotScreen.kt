package fr.smarquis.qrcode.ui.oneshot

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.ui.BarcodeSheet

@Composable
fun OneShotScreen(
    barcode: Barcode?,
    onRootClick: () -> Unit,
    onCollapsed: () -> Unit,
    onOpen: (Barcode) -> Unit,
    onCopy: (Barcode) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    BarcodeSheet(
        barcode = barcode,
        onMore = null,
        onOpen = onOpen,
        onCopy = onCopy,
        onCollapsed = onCollapsed,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onRootClick,
                ),
        )
    }
}
