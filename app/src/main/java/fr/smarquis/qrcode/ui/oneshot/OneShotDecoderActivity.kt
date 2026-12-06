package fr.smarquis.qrcode.ui.oneshot

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import fr.smarquis.qrcode.R
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.model.Mode.AUTO
import fr.smarquis.qrcode.model.Mode.MANUAL
import fr.smarquis.qrcode.ui.DecoderActivity
import fr.smarquis.qrcode.ui.oneshot.OneShotResult.Found
import fr.smarquis.qrcode.ui.oneshot.OneShotResult.NotFound
import fr.smarquis.qrcode.ui.theme.QrCodeTheme
import fr.smarquis.qrcode.utils.copyToClipboard
import fr.smarquis.qrcode.utils.safeStartIntent
import javax.inject.Inject

@AndroidEntryPoint
class OneShotDecoderActivity : DecoderActivity() {

    private var barcode by mutableStateOf<Barcode?>(null)

    @Inject
    lateinit var factory: OneShotDecoderViewModel.Factory

    private val viewModel: OneShotDecoderViewModel by viewModels {
        OneShotDecoderViewModel.provideFactory(factory, intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QrCodeTheme {
                OneShotScreen(
                    barcode = barcode,
                    onRootClick = { finish() },
                    onCollapsed = { finish() },
                    onOpen = { if (!safeStartIntent(this, it.intent)) copyToClipboard(this, it.value) },
                    onCopy = { copyToClipboard(this, it.value) },
                )
            }
        }
        viewModel.result.observe(this, ::onOneShotResult)
    }

    private fun onOneShotResult(result: OneShotResult) = when (result) {
        is Found -> onOneShotResultFound(result)
        NotFound -> onOneShotResultNotFound()
    }

    private fun onOneShotResultFound(found: Found) {
        val (barcode, mode) = found
        this.barcode = barcode
        when (mode) {
            AUTO -> {
                if (!safeStartIntent(this, barcode.intent)) {
                    copyToClipboard(this, barcode.value)
                }
                finish()
            }

            MANUAL -> Unit
        }
    }

    private fun onOneShotResultNotFound() {
        Toast.makeText(this, R.string.toast_decoder_did_not_find_anything, Toast.LENGTH_LONG).show()
        finish()
    }

}
