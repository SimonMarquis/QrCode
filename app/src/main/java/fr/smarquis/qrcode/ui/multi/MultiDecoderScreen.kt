package fr.smarquis.qrcode.ui.multi

import androidx.activity.compose.BackHandler
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import fr.smarquis.qrcode.R
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.model.Decoder
import fr.smarquis.qrcode.model.Mode
import fr.smarquis.qrcode.model.Theme
import fr.smarquis.qrcode.ui.BarcodeSheet

data class MenuState(
    val decoder: Decoder,
    val mode: Mode,
    val theme: Theme,
)

@Composable
fun MultiDecoderScreen(
    barcode: Barcode?,
    menu: MenuState?,
    onMore: () -> Unit,
    onDismissMenu: () -> Unit,
    onSelectDecoder: (Decoder) -> Unit,
    onSelectMode: (Mode) -> Unit,
    onSelectTheme: (Theme) -> Unit,
    onGenerator: () -> Unit,
    onCopy: (Barcode) -> Unit,
    onOpen: (Barcode) -> Unit,
    onCollapsed: () -> Unit,
    onBack: () -> Unit,
    onPreviewView: (PreviewView) -> Unit,
) {
    BackHandler(onBack = onBack)
    BarcodeSheet(
        barcode = barcode,
        onMore = onMore,
        onOpen = onOpen,
        onCopy = onCopy,
        onCollapsed = onCollapsed,
        moreMenu = { menu?.let { DecoderMenu(it, onSelectDecoder, onSelectMode, onSelectTheme, onGenerator, onDismissMenu) } },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context -> PreviewView(context).apply { keepScreenOn = true }.also(onPreviewView) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DecoderMenu(
    menu: MenuState,
    onSelectDecoder: (Decoder) -> Unit,
    onSelectMode: (Mode) -> Unit,
    onSelectTheme: (Theme) -> Unit,
    onGenerator: () -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenuPopup(
        expanded = true,
        onDismissRequest = onDismiss,
        popupPositionProvider = AboveAnchorPositionProvider,
    ) {
        // DropdownMenuPopup provides the popup window but not the menu surface; the public
        // DropdownMenu draws one internally, so draw an equivalent one here.
        Surface(
            shape = MenuDefaults.shape,
            color = MenuDefaults.containerColor,
            tonalElevation = MenuDefaults.TonalElevation,
            shadowElevation = MenuDefaults.ShadowElevation,
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                MenuSection(stringResource(id = R.string.menu_item_scanner))
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_scanner_mlkit),
                    checked = menu.decoder == Decoder.MLKit,
                    enabled = Decoder.MLKit.isAvailable,
                    onClick = { onSelectDecoder(Decoder.MLKit); onDismiss() },
                )
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_scanner_zxing),
                    checked = menu.decoder == Decoder.ZXing,
                    onClick = { onSelectDecoder(Decoder.ZXing); onDismiss() },
                )
                MenuSection(stringResource(id = R.string.menu_item_mode))
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_mode_manual),
                    checked = menu.mode == Mode.MANUAL,
                    onClick = { onSelectMode(Mode.MANUAL); onDismiss() },
                )
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_mode_auto),
                    checked = menu.mode == Mode.AUTO,
                    onClick = { onSelectMode(Mode.AUTO); onDismiss() },
                )
                MenuSection(stringResource(id = R.string.menu_item_theme))
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_theme_system),
                    checked = menu.theme == Theme.SYSTEM,
                    onClick = { onSelectTheme(Theme.SYSTEM); onDismiss() },
                )
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_theme_dark),
                    checked = menu.theme == Theme.DARK,
                    onClick = { onSelectTheme(Theme.DARK); onDismiss() },
                )
                MenuCheckItem(
                    text = stringResource(id = R.string.menu_item_theme_light),
                    checked = menu.theme == Theme.LIGHT,
                    onClick = { onSelectTheme(Theme.LIGHT); onDismiss() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.menu_item_generator)) },
                    onClick = { onGenerator(); onDismiss() },
                )
            }
        }
    }
}

/**
 * Anchors the menu snug above its trigger, end edge aligned — like the legacy framework
 * PopupMenu. M3's default below-the-anchor positioning falls back to window-margin
 * clamping when the anchor sits near the bottom edge of the screen, leaving the menu
 * floating away from the icon.
 */
private object AboveAnchorPositionProvider : DropdownMenuPopupPositionProvider {

    override var transformOrigin: TransformOrigin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset(
        x = (anchorBounds.right - popupContentSize.width).coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0),
        y = (anchorBounds.top - popupContentSize.height).coerceAtLeast(0),
    )
}

@Composable
private fun MenuSection(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun MenuCheckItem(
    text: String,
    checked: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = {
            Box(modifier = Modifier.size(24.dp)) {
                if (checked) {
                    Icon(painter = painterResource(id = R.drawable.ic_check_24dp), contentDescription = null)
                }
            }
        },
    )
}
