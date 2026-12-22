package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.Motorcycle
import com.example.data.PaymentAccount
import com.example.data.PhotoStorage
import com.example.data.UserProfile
import com.example.ui.sheets.AccountFormScreen
import com.example.ui.sheets.AccountsScreen
import com.example.ui.sheets.ProfileScreen
import com.example.ui.theme.MotoMetaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/** Mi perfil, Mis cuentas y QR, Nueva cuenta at 360 dp; PNGs go to build/profile-screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h900dp-xxhdpi")
class ProfileScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val uid = "test_user"
    private val moto = Motorcycle(userId = uid, name = "CF MOTO 675 SR", year = 2026, engineCc = 675, targetPrice = 31_900.0)
    private val profile = UserProfile(userId = uid, monthlyTarget = 2500.0, currencyCode = "PEN")

    private fun fakeMotoPhoto() {
        val file = PhotoStorage.getLocalPhotoFile(context, uid)
        file.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(15, 15, 15))
        val p = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        c.drawCircle(360f, 620f, 160f, p); c.drawCircle(1240f, 620f, 160f, p)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** A QR-looking black and white pattern (not a real code). */
    private fun fakeQr(): String {
        val n = 29
        val bmp = Bitmap.createBitmap(n * 10, n * 10, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val p = Paint().apply { color = Color.BLACK }
        for (y in 0 until n) for (x in 0 until n) {
            val finder = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
            val on = if (finder) (x % (n - 7) in listOf(0, 6) || y % (n - 7) in listOf(0, 6) || (x % (n - 7) in 2..4 && y % (n - 7) in 2..4)) else (x * 7 + y * 13) % 3 == 0
            if (on) c.drawRect(x * 10f, y * 10f, x * 10f + 10, y * 10f + 10, p)
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** A short wait, for messages that only stay ~2 s ("Copiado", "Guardado"). */
    private fun brief(ms: Long) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }

    private fun settle() {
        repeat(5) { compose.waitForIdle(); Thread.sleep(300); compose.mainClock.advanceTimeBy(1_000) }
        compose.waitForIdle()
    }

    private fun shootDialog(name: String) {
        settle()
        val view = ShadowDialog.getLatestDialog().window!!.decorView
        val out = File("build/profile-screenshots").apply { mkdirs() }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private var savedTarget: Double? = null

    private fun profileScreen(email: String, name: String, motorcycle: Motorcycle?) {
        compose.setContent {
            MotoMetaTheme {
                ProfileScreen(
                    userId = uid, userEmail = email, userName = name, userPhotoUrl = null,
                    profile = profile, motorcycle = motorcycle,
                    remainingToGoals = 33_517.25, hasGoals = true,
                    onDismiss = {},
                    onSaveMonthlyTarget = { v, done -> savedTarget = v; done(true) },
                    onChangeCurrency = { _, _, done -> done(true) },
                    onSaveName = { _, done -> done(true) },
                    onEditMotorcycle = {}, onOpenAccounts = {}, onSignOut = {}
                )
            }
        }
    }

    private fun accounts(list: List<PaymentAccount>) {
        compose.setContent {
            MotoMetaTheme {
                AccountsScreen(
                    accounts = list, isSaving = false, defaultCurrencyCode = "PEN", defaultCurrencySymbol = "",
                    onDismiss = {}, onSaveAccount = { _, _, _ -> }, onDeleteAccount = { _, _ -> }, onNotify = {}
                )
            }
        }
    }

    @Test fun profile_normal_and_autosave() {
        fakeMotoPhoto()
        profileScreen("tucorreo@gmail.com", "Timmy", moto)
        shootDialog("01_perfil")
        compose.onNodeWithText("Si cumples este monto, llegas en ~14 meses.").assertExists()
        compose.onNodeWithTag("monthly_target_input").performTextClearance()
        settle()
        compose.onNodeWithText("Escribe tu meta mensual").assertExists()
        assertEquals(null, savedTarget) // empty is never saved
        compose.onNodeWithTag("monthly_target_input").performTextInput("3000")
        brief(400)
        assertEquals(null, savedTarget) // still typing: not saved yet
        brief(600)
        assertEquals(3000.0, savedTarget!!, 0.0)
        compose.onNodeWithTag("saved_label").assertExists()
    }

    @Test fun profile_long_email_no_moto() {
        profileScreen("alguien.con.un.correo.muy.largo.para.probar@empresa-ejemplo.com.pe", "Nombre Apellido Muy Largo", null)
        shootDialog("03_perfil_correo_largo")
    }

    @Test fun profile_currency_change_asks_first() {
        profileScreen("tucorreo@gmail.com", "Timmy", moto)
        compose.onNodeWithTag("main_currency_USD").performClick()
        settle()
        compose.onNodeWithTag("confirm_currency_change").assertExists()
        shootDialog("04_perfil_cambiar_moneda")
    }

    @Test fun accounts_empty() {
        accounts(emptyList())
        shootDialog("05_cuentas_vacio")
        compose.onNodeWithText("Aún no tienes cuentas").assertExists()
        compose.onNodeWithTag("efectibank_card").assertDoesNotExist()
    }

    @Test fun accounts_yape_has_no_efectibank_card() {
        accounts(listOf(PaymentAccount(id = "y", type = "YAPE", label = "Yape", holderName = "Timmy", accountNumber = "999999999")))
        shootDialog("06_cuentas_yape")
        compose.onNodeWithText("999 999 999").assertExists()
        compose.onNodeWithTag("efectibank_card").assertDoesNotExist()
        compose.onNodeWithTag("copy_y").performClick()
        brief(300)
        compose.onNodeWithText("Copiado").assertExists()
    }

    @Test fun accounts_efectibank_with_qr() {
        accounts(
            listOf(
                PaymentAccount(id = "e", type = "EFECTIBANK", label = "Efectibank", holderName = "Timmy", accountNumber = "000 000 000 000", qrBase64 = fakeQr()),
                PaymentAccount(id = "b", type = "BANK", label = "BCP", holderName = "Timmy", accountNumber = "191-0001234-0-55", currencyCode = "USD")
            )
        )
        shootDialog("07_cuentas_efectibank")
        compose.onNodeWithTag("efectibank_card").assertExists()
        compose.onNodeWithTag("view_qr_e").performClick()
        shootDialog("08_ver_qr")
    }

    @Test fun detection_on_without_account_warns_and_can_turn_off() {
        context.getSharedPreferences("gmail_efectibank_sync_prefs", Context.MODE_PRIVATE).edit().putBoolean("gmail_linked", true).commit()
        accounts(listOf(PaymentAccount(id = "y", type = "YAPE", accountNumber = "999999999")))
        shootDialog("09_deteccion_sin_cuenta")
        compose.onNodeWithTag("detection_turn_off").performClick()
        settle()
        compose.onNodeWithTag("efectibank_card").assertDoesNotExist()
    }

    @Test fun form_new_and_type_change() {
        compose.setContent {
            MotoMetaTheme {
                AccountFormScreen(
                    existing = null, defaultCurrencyCode = "PEN", defaultCurrencySymbol = "", isSaving = false,
                    isLastEfectibank = false, onDismiss = {}, onSave = {}, onDelete = null
                )
            }
        }
        shootDialog("10_nueva_cuenta")
        compose.onNodeWithText("Escribe tu número de celular").assertExists()
        compose.onNodeWithTag("account_number_input").performTextInput("987654321")
        compose.onNodeWithTag("account_holder_input").performTextInput("Timmy")
        settle()
        compose.onNodeWithText("987 654 321").assertExists()
        compose.onNodeWithText("Guardar cuenta").assertExists()
        compose.onNodeWithTag("type_BANK").performClick()
        settle()
        compose.onNodeWithText("Escribe el nombre del banco").assertExists()
        compose.onNodeWithText("Timmy").assertExists() // holder kept after changing type
        shootDialog("11_nueva_cuenta_banco")
    }

    @Test fun form_edit_last_efectibank_warns_on_delete() {
        compose.setContent {
            var open by remember { mutableStateOf(true) }
            MotoMetaTheme {
                if (open) AccountFormScreen(
                    existing = PaymentAccount(id = "e", type = "EFECTIBANK", label = "Efectibank", accountNumber = "000123", qrBase64 = fakeQr()),
                    defaultCurrencyCode = "PEN", defaultCurrencySymbol = "", isSaving = false,
                    isLastEfectibank = true, onDismiss = { open = false }, onSave = {}, onDelete = {}
                )
            }
        }
        shootDialog("12_editar_efectibank")
        compose.onNodeWithText("Guardar cambios").assertExists()
        compose.onNodeWithTag("delete_account_button").performScrollTo().performClick()
        settle()
        compose.onNodeWithText("Es tu última cuenta de Efectibank", substring = true).assertExists()
        shootDialog("13_eliminar_efectibank")
    }
}
