package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.CurrencyOption
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsGoal
import com.example.data.UserProfile
import com.example.data.totalsByCurrency
import com.example.ui.screens.GoalsScreen
import com.example.ui.sheets.GoalFormScreen
import com.example.ui.theme.MotoMetaTheme
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream

/** Renders Mis metas, the goal form and the calendar at 360 dp; PNGs go to build/goals-screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1700dp-xxhdpi")
class GoalsScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val uid = "test_user"
    private val moto = Motorcycle(userId = uid, name = "CF MOTO 675 SR", year = 2026, targetPrice = 31_900.0, color = "Blanco")

    private fun fakePhoto(file: File, w: Int, h: Int, bg: Int) {
        file.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg)
        val p = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        c.drawCircle(w * 0.22f, h * 0.70f, minOf(w, h) * 0.18f, p)
        c.drawCircle(w * 0.78f, h * 0.70f, minOf(w, h) * 0.18f, p)
        p.color = Color.rgb(255, 138, 61)
        c.drawRect(0f, 0f, w.toFloat(), h * 0.06f, p)
        c.drawRect(0f, h * 0.94f, w.toFloat(), h.toFloat(), p)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun snapshot(goals: List<SavingsGoal>) = MotoMetaDashboardSnapshot(
        userId = uid,
        profile = UserProfile(userId = uid, monthlyTarget = 2500.0, currencyCode = CurrencyOption.PEN.code),
        motorcycle = moto, goals = goals, deposits = emptyList(),
        selectedYear = 2026, selectedMonth = 12, currentYear = 2026, currentMonth = 12,
        totalSaved = 0.0, totalGoalsTarget = 0.0, primaryTargetPrice = 0.0, thisMonthSaved = 0.0,
        monthlySeries = emptyList(), averageMonthlyPace = 0.0, estimatedMonthsLeft = null, activeMonthsCount = 0,
        recentDeposits = emptyList(), selectedMonthDeposits = emptyList(),
        goalTotals = totalsByCurrency(goals, CurrencyOption.PEN.code)
    )

    private fun settle() {
        // Coil decodes on a background thread: give it several rounds to deliver every photo.
        repeat(6) {
            compose.waitForIdle()
            Thread.sleep(500)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeBy(1_000)
        }
        compose.waitForIdle()
    }

    private fun save(name: String, view: View) {
        val out = File("build/goals-screenshots").apply { mkdirs() }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shootActivity(name: String) { settle(); save(name, compose.activity.window.decorView) }
    private fun shootDialog(name: String) { settle(); save(name, ShadowDialog.getLatestDialog().window!!.decorView) }

    private fun goalsScreen(goals: List<SavingsGoal>) {
        compose.setContent {
            MotoMetaTheme {
                GoalsScreen(
                    snapshot = snapshot(goals), onCreateGoal = {}, onOpenGoalDetail = {}, onEditGoal = {},
                    onDepositToGoal = {}, onSetGoalPhoto = { _, _ -> }, onEditMotorcycle = {}
                )
            }
        }
    }

    private fun form(existing: SavingsGoal?) {
        compose.setContent {
            MotoMetaTheme {
                GoalFormScreen(
                    existing = existing, defaultCurrencyCode = "PEN", userId = uid, motorcycle = moto, isSaving = false,
                    existingDepositsCount = 0, existingDepositsTotal = null,
                    onDismiss = {}, onSave = {}, onDelete = if (existing != null) ({}) else null, onEditMotoPhoto = {}
                )
            }
        }
    }

    @Test fun metas_normal() {
        fakePhoto(PhotoStorage.getLocalPhotoFile(context, uid), 1600, 900, Color.rgb(15, 15, 15))
        goalsScreen(
            listOf(
                SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = "CF MOTO 675 SR", targetAmount = 31_900.0, savedAmount = 32.75),
                SavingsGoal(id = "casco", title = "Casco AGV", targetAmount = 1_650.0, createdAt = null)
            )
        )
        shootActivity("01_metas_normal")
        compose.onNodeWithText("Todas 2").assertExists()
        compose.onNodeWithText("Agregar foto").assertExists()
    }

    @Test fun metas_mixed_currencies_completed_vertical_long() {
        fakePhoto(PhotoStorage.getLocalPhotoFile(context, uid), 900, 1600, Color.rgb(25, 25, 25))
        fakePhoto(PhotoStorage.getGoalPhotoFile(context, "chaqueta"), 1000, 1000, Color.rgb(40, 60, 90))
        goalsScreen(
            listOf(
                SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = "CF MOTO 675 SR", targetAmount = 31_900.0, savedAmount = 12_345.5),
                SavingsGoal(id = "chaqueta", title = "Chaqueta Alpinestars T-GP Plus R v4 Air", targetAmount = 123_456_789.99, savedAmount = 50.0),
                SavingsGoal(id = "intercom", title = "Intercomunicador", targetAmount = 300.0, savedAmount = 300.0, currencyCode = "USD"),
                SavingsGoal(id = "viaje", title = "Viaje a Bolivia", targetAmount = 2_000.0, savedAmount = 150.0, currencyCode = CUSTOM_CURRENCY_CODE, currencySymbol = "Bs")
            )
        )
        shootActivity("02_metas_mixed")
        compose.onNodeWithText("¡Meta cumplida!").assertExists()
        compose.onNodeWithTag("filter_DONE").performClick()
        shootActivity("03_metas_filter_done")
    }

    @Test fun metas_no_completed_and_empty() {
        goalsScreen(listOf(SavingsGoal(id = "casco", title = "Casco AGV", targetAmount = 1_650.0, savedAmount = 700.0)))
        compose.onNodeWithTag("filter_DONE").performClick()
        settle()
        compose.onNodeWithText("Aún no completas una meta").assertIsDisplayed()
        shootActivity("04_metas_none_completed")
    }

    @Test fun metas_empty() {
        goalsScreen(emptyList())
        shootActivity("05_metas_empty")
        compose.onNodeWithText("Crea tu primera meta").assertExists()
    }

    @Test fun form_new_then_filled() {
        form(null)
        shootDialog("06_form_new_empty")
        compose.onNodeWithText("Escribe el nombre de tu meta").assertExists()
        compose.onNodeWithTag("goal_title_input").performTextInput("Casco AGV K6")
        compose.onNodeWithTag("goal_amount_input").performTextInput("1650")
        settle()
        compose.onNodeWithText("Crear meta de S/ 1,650").assertExists()
        shootDialog("07_form_new_filled")
    }

    @Test fun form_edit_custom_currency_long_amount() {
        form(
            SavingsGoal(
                id = "viaje", title = "Viaje largo por la costa y la sierra", targetAmount = 123_456_789.99,
                targetDate = "2028-02-29", notes = "Con mi pata", currencyCode = CUSTOM_CURRENCY_CODE, currencySymbol = "Bs"
            )
        )
        shootDialog("08_form_edit_custom")
        compose.onNodeWithText("Guardar cambios").assertExists()
        compose.onNodeWithText("29 de febrero de 2028").assertExists()
        compose.onNodeWithTag("goal_date_button").performClick()
        shootDialog("09_calendar_feb_2028")
        compose.onNodeWithText("Usar 29 feb 2028").assertExists()
        compose.onNodeWithTag("calendar_title").performClick()
        shootDialog("10_calendar_months")
    }
}
