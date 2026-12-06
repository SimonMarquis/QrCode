package fr.smarquis.qrcode.ui.multi

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import fr.smarquis.qrcode.model.Barcode
import fr.smarquis.qrcode.model.Decoder
import fr.smarquis.qrcode.model.Decoder.MLKit
import fr.smarquis.qrcode.model.Mode
import fr.smarquis.qrcode.model.Mode.AUTO
import fr.smarquis.qrcode.model.Mode.MANUAL
import fr.smarquis.qrcode.model.Theme
import fr.smarquis.qrcode.model.Theme.DARK
import fr.smarquis.qrcode.model.Theme.SYSTEM
import fr.smarquis.qrcode.settings.SettingsRepository
import fr.smarquis.qrcode.ui.multi.MultiResult.Empty
import fr.smarquis.qrcode.ui.multi.MultiResult.Found
import fr.smarquis.qrcode.utils.DecoderDispatcher
import fr.smarquis.qrcode.utils.MainCoroutineRule
import fr.smarquis.qrcode.utils.getOrAwaitValue
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@ExperimentalCoroutinesApi
class MultiDecoderViewModelTest {

    @get:Rule
    var instantExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    var mainCoroutineRule = MainCoroutineRule(UnconfinedTestDispatcher())

    private fun viewModel(
        decoder: DecoderDispatcher = decoder(),
        settings: SettingsRepository = settings(),
    ) = MultiDecoderViewModel(
        decoder = decoder,
        settings = settings,
    )

    private fun decoder(barcode: Barcode? = mockk(relaxed = true)) = mockk<DecoderDispatcher> {
        coEvery { this@mockk.decode(any()) } returns barcode
    }

    private fun settings(mode: Mode = AUTO, theme: Theme = SYSTEM, decoder: Decoder = MLKit) = mockk<SettingsRepository>(relaxed = true) {
        every { this@mockk.mode } returns flowOf(mode)
        every { this@mockk.theme } returns flowOf(theme)
        every { this@mockk.decoder } returns flowOf(decoder)
    }

    @Test
    fun `MultiResult Found`() = runTest {
        val barcode = mockk<Barcode>(relaxed = true)
        val mode = Mode.entries.random()
        val viewModel = viewModel(decoder = decoder(barcode), settings = settings(mode))
        viewModel.processImage(mockk())
        assertEquals(
            expected = Found(barcode, mode),
            actual = viewModel.results.getOrAwaitValue(),
        )
    }

    @Test
    fun `MultiResult Empty after reset`() = runTest {
        val viewModel = viewModel()
        viewModel.reset()
        assertEquals(Empty, viewModel.results.getOrAwaitValue())
    }

    @Test
    fun `no MultiResult when no barcode`() = runTest {
        val viewModel = viewModel(decoder = decoder(null))
        viewModel.processImage(mockk())
        assertNull(viewModel.results.value)
    }

    @Test
    fun `onBackPressed trigger Finish in Mode AUTO`() = runTest {
        val viewModel = viewModel(settings = settings(AUTO))
        viewModel.onBackPressed()
        assertEquals(true, viewModel.finish.value)
    }

    @Test
    fun `onBackPressed trigger Empty in Mode MANUAL with no result`() = runTest {
        val viewModel = viewModel(settings = settings(MANUAL))
        viewModel.processImage(mockk())
        viewModel.onBackPressed()
        assertEquals(Empty, viewModel.results.getOrAwaitValue())
    }

    @Test
    fun `onBackPressed trigger Finish in Mode MANUAL when no result`() = runTest {
        val viewModel = viewModel(settings = settings(MANUAL))
        viewModel.onBackPressed()
        assertEquals(true, viewModel.finish.value)
    }

    //region Settings
    @Test
    fun `Updating Mode trigger Reset`() = runTest {
        val viewModel = viewModel(settings = settings(mode = AUTO))
        viewModel.mode(MANUAL)
        assertEquals(Empty, viewModel.results.getOrAwaitValue())
    }

    @Test
    fun `Updating Decoder trigger Reset`() = runTest {
        val viewModel = viewModel(settings = settings(decoder = MLKit))
        viewModel.decoder(Decoder.ZXing)
        assertEquals(Empty, viewModel.results.getOrAwaitValue())
    }

    @Test
    fun `Updating Theme trigger Recreate`() = runTest {
        val viewModel = viewModel(settings = settings(theme = SYSTEM))
        viewModel.theme(DARK)
        assertEquals(true, viewModel.recreate.value)
    }
    //endregion

    @Test
    fun `requestShowMore sets menu state and dismissMenu clears it`() = runTest {
        val viewModel = viewModel(settings = settings(mode = MANUAL, theme = DARK, decoder = Decoder.ZXing))
        viewModel.requestShowMore()
        assertEquals(MenuState(decoder = Decoder.ZXing, mode = MANUAL, theme = DARK), viewModel.menu.value)
        viewModel.dismissMenu()
        assertNull(viewModel.menu.value)
    }

}
