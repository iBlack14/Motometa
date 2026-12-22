package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.core.app.ApplicationProvider
import com.example.data.CurrencyOption
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.UserProfile
import com.example.data.computeSavingsEstimate
import com.example.data.totalsByCurrency
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.MotoMetaTheme
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

/**
 * Renders Home at 360 dp wide for the review cases and writes PNGs to build/home-screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h3000dp-xxhdpi")
class HomeScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val uid = "test_user"
    private val now = Calendar.getInstance()
    private val y = now.get(Calendar.YEAR)
    private val m = now.get(Calendar.MONTH) + 1
    private val d = now.get(Calendar.DAY_OF_MONTH)

    private fun fakePhoto(file: File, w: Int, h: Int, bg: Int) {
        file.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg)
        val p = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        // simple "bike": two wheels and a body that touch the picture edges, so cropping would be obvious
        c.drawCircle(w * 0.22f, h * 0.70f, minOf(w, h) * 0.18f, p)
        c.drawCircle(w * 0.78f, h * 0.70f, minOf(w, h) * 0.18f, p)
        p.color = Color.rgb(255, 138, 61)
        c.drawRect(w * 0.02f, h * 0.02f, w * 0.98f, h * 0.10f, p) // top edge band
        c.drawRect(w * 0.02f, h * 0.90f, w * 0.98f, h * 0.98f, p) // bottom edge band
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun snapshot(
        moto: Motorcycle,
        goals: List<SavingsGoal>,
        deposits: List<SavingsDeposit>
    ): MotoMetaDashboardSnapshot {
        val saved = goals.sumOf { it.savedAmount }
        val target = goals.sumOf { it.targetAmount }
        return MotoMetaDashboardSnapshot(
            userId = uid,
            profile = UserProfile(userId = uid, monthlyTarget = 2500.0, currencyCode = CurrencyOption.PEN.code),
            motorcycle = moto,
            goals = goals,
            deposits = deposits,
            selectedYear = y, selectedMonth = m, currentYear = y, currentMonth = m,
            totalSaved = saved, totalGoalsTarget = target, primaryTargetPrice = target,
            thisMonthSaved = deposits.filter { it.year.toInt() == y && it.month.toInt() == m }.sumOf { it.amount },
            monthlySeries = emptyList(),
            averageMonthlyPace = 0.0, estimatedMonthsLeft = null, activeMonthsCount = 0,
            recentDeposits = deposits.take(4), selectedMonthDeposits = emptyList(),
            homeSaved = saved, homeTarget = target,
            homeEstimate = computeSavingsEstimate(deposits, target, saved, y, m),
            goalTotals = totalsByCurrency(goals, CurrencyOption.PEN.code)
        )
    }

    private fun render(name: String, snap: MotoMetaDashboardSnapshot) {
        compose.setContent {
            MotoMetaTheme {
                DashboardScreen(
                    userId = uid, snapshot = snap, photoRevision = 0, isSaving = false,
                    onEditMotorcycle = {}, onQuickDeposit = { _, _ -> }, onOpenGoals = {},
                    onOpenProgress = {}, onCreateGoal = {}, onOpenGoal = {}, onEditGoal = {}
                )
            }
        }
        compose.waitForIdle()
        Thread.sleep(1500)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        Thread.sleep(500)
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        val out = File("build/home-screenshots").apply { mkdirs() }
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun withDeposits_horizontalPhoto() {
        fakePhoto(PhotoStorage.getLocalPhotoFile(context, uid), 1600, 900, Color.rgb(20, 30, 40))
        fakePhoto(PhotoStorage.getGoalPhotoFile(context, "casco"), 900, 900, Color.rgb(40, 60, 90))
        val moto = Motorcycle(userId = uid, name = "CF MOTO 675 SR", brand = "CF Moto", model = "675 SR", year = 2026, targetPrice = 31_900.0, color = "Blanco")
        val goals = listOf(
            SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = "CF MOTO 675 SR", targetAmount = 31_900.0, savedAmount = 32.75),
            SavingsGoal(id = "casco", title = "Casco integral", targetAmount = 1_650.0, savedAmount = 0.0)
        )
        val deps = listOf(
            SavingsDeposit(goalTitle = "CF MOTO 675 SR", amount = 20.0, year = y.toLong(), month = m.toLong(), day = d.toLong()),
            SavingsDeposit(goalTitle = "CF MOTO 675 SR", amount = 1.13, year = y.toLong(), month = m.toLong(), day = d.toLong()),
            SavingsDeposit(goalTitle = "CF MOTO 675 SR", amount = 11.62, year = y.toLong(), month = m.toLong(), day = d.toLong())
        )
        render("01_normal_horizontal", snapshot(moto, goals, deps))
        compose.onNodeWithText("Tu meta").assertIsDisplayed()
        compose.onNodeWithText("~1,024 meses").assertExists()
    }

    @Test
    fun noDeposits_verticalPhoto_longName_goalWithoutPhoto() {
        fakePhoto(PhotoStorage.getLocalPhotoFile(context, uid), 900, 1600, Color.rgb(30, 30, 30))
        val longName = "Kawasaki Ninja ZX-6R Edición Especial 40 Aniversario"
        val moto = Motorcycle(userId = uid, name = longName, year = 2025, targetPrice = 48_500.0, color = "Verde lima")
        val goals = listOf(
            SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = longName, targetAmount = 48_500.0),
            SavingsGoal(id = "sin_foto", title = "Chaqueta, guantes y botas para la temporada de lluvias", targetAmount = 2_467.25)
        )
        render("02_no_deposits_vertical_long", snapshot(moto, goals, emptyList()))
        compose.onNodeWithText("Haz tu primer aporte para ver tu estimado").assertExists()
        compose.onNodeWithText("Agregar foto").assertExists()
    }

    @Test
    fun goalCompleted_squarePhoto() {
        fakePhoto(PhotoStorage.getLocalPhotoFile(context, uid), 1000, 1000, Color.rgb(10, 60, 50))
        val moto = Motorcycle(userId = uid, name = "Honda CB190R", year = 2024, targetPrice = 9_000.0, color = "Rojo")
        val goals = listOf(
            SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = "Honda CB190R", targetAmount = 9_000.0, savedAmount = 9_000.0)
        )
        val deps = listOf(SavingsDeposit(goalTitle = "Honda CB190R", amount = 9_000.0, year = y.toLong(), month = m.toLong(), day = d.toLong()))
        render("03_completed_square", snapshot(moto, goals, deps))
        compose.onNodeWithText("¡Meta cumplida!").assertExists()
    }
}
