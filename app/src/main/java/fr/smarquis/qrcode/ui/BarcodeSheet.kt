package fr.smarquis.qrcode.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.smarquis.qrcode.R
import fr.smarquis.qrcode.model.Barcode
import kotlinx.coroutines.launch

/**
 * Always-visible barcode sheet: it peeks with a scanning header while no barcode is around, and
 * expands as soon as one is detected. Tapping the header toggles peek/expanded, and settling back
 * to the peek state after being expanded notifies [onCollapsed].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeSheet(
    barcode: Barcode?,
    onMore: (() -> Unit)?,
    onOpen: (Barcode) -> Unit,
    onCopy: (Barcode) -> Unit,
    onCollapsed: () -> Unit,
    modifier: Modifier = Modifier,
    moreMenu: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scaffoldState = rememberBottomSheetScaffoldState()
    val sheetState = scaffoldState.bottomSheetState
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(barcode) {
        if (barcode != null) sheetState.expand() else sheetState.partialExpand()
    }

    // The first emission is skipped: the scaffold starts in the peek state, and notifying there
    // would reset (multi) / finish (one-shot) the screen as soon as it is drawn.
    LaunchedEffect(sheetState) {
        var first = true
        snapshotFlow { sheetState.currentValue }.collect { current ->
            if (first) {
                first = false
                return@collect
            }
            if (current == SheetValue.PartiallyExpanded) onCollapsed()
        }
    }

    val navigationBarsPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val peekHeight = dimensionResource(id = R.dimen.bottom_sheet_peek_height) + navigationBarsPadding

    BottomSheetScaffold(
        modifier = modifier,
        scaffoldState = scaffoldState,
        // Transparent scaffold background: on the translucent one-shot window the dimmed content
        // behind must show through.
        containerColor = Color.Transparent,
        sheetPeekHeight = peekHeight,
        sheetMaxWidth = with(LocalConfiguration.current) {
            if (screenWidthDp >= 600) dimensionResource(id = R.dimen.bottom_sheet_width) else Dp.Unspecified
        },
        sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        sheetContainerColor = MaterialTheme.colorScheme.background,
        sheetContentColor = MaterialTheme.colorScheme.onBackground,
        sheetDragHandle = null,
        sheetContent = {
            BarcodeSheetHeader(
                barcode = barcode,
                onMore = onMore,
                onOpen = onOpen,
                onCopy = onCopy,
                moreMenu = moreMenu,
                onHeaderClick = {
                    if (barcode != null) coroutineScope.launch {
                        when (sheetState.currentValue) {
                            SheetValue.Expanded -> sheetState.partialExpand()
                            SheetValue.PartiallyExpanded -> sheetState.expand()
                            SheetValue.Hidden -> Unit
                        }
                    }
                },
            )
            barcode?.let { BarcodeSheetBody(it) }
            Box(Modifier.height(navigationBarsPadding))
        },
    ) {
        content()
    }
}

@Composable
private fun BarcodeSheetHeader(
    barcode: Barcode?,
    onMore: (() -> Unit)?,
    onOpen: (Barcode) -> Unit,
    onCopy: (Barcode) -> Unit,
    moreMenu: @Composable () -> Unit,
    onHeaderClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.bottom_sheet_peek_height))
            .clickable(onClick = onHeaderClick)
            .padding(horizontal = dimensionResource(id = R.dimen.bottom_sheet_horizontal_padding)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (barcode == null) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(40.dp)
                    .padding(8.dp),
            )
        } else {
            Icon(
                painter = painterResource(id = barcode.icon),
                contentDescription = stringResource(id = R.string.content_description_icon),
                modifier = Modifier.padding(8.dp),
            )
        }
        Text(
            text = barcode?.title?.toAnnotatedString(MaterialTheme.typography.titleLarge.fontSize)
                ?: AnnotatedString(stringResource(id = R.string.status_scanning)),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (barcode != null) {
            IconButton(onClick = { onCopy(barcode) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_content_copy_black_24dp),
                    contentDescription = stringResource(id = R.string.content_description_copy),
                )
            }
            if (barcode.intent != null) {
                IconButton(onClick = { onOpen(barcode) }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_open_in_new_black_24dp),
                        contentDescription = stringResource(id = R.string.content_description_open),
                    )
                }
            }
        }
        if (onMore != null) {
            Box {
                IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_more_vert_black_24dp),
                        contentDescription = stringResource(id = R.string.content_description_more),
                    )
                }
                moreMenu()
            }
        }
    }
}

@Composable
private fun BarcodeSheetBody(barcode: Barcode) {
    val horizontal = dimensionResource(id = R.dimen.bottom_sheet_horizontal_padding)
    barcode.value.takeIf { it.isNotBlank() }?.let { raw ->
        Text(
            text = raw,
            modifier = Modifier.padding(horizontal = horizontal),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    barcode.details?.takeIf { it.isNotBlank() }?.let { details ->
        Text(
            text = details.toAnnotatedString(MaterialTheme.typography.bodyMedium.fontSize),
            modifier = Modifier.padding(horizontal = horizontal),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
