package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Target
import com.composables.icons.lucide.TrendingUp
import com.example.data.CurrencyOption
import com.example.data.MotoMetaRepository
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.UserProfile
import com.example.data.totalsByCurrency
import com.example.ui.components.FloatingDockItem
import com.example.ui.components.FloatingNavDock
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.MotoMetaTheme
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders Progreso at 360 dp; PNGs go to build/progress-screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h2000dp-xxhdpi")
class ProgressScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val uid = "test_user"
    private val moto = Motorcycle(userId = uid, name = "CF MOTO 675 SR", year = 2026, targetPrice = 31_900.0)
    private val motoGoal = SavingsGoal(id = MotoMetaRepository.PRIMARY_MOTO_GOAL_ID, title = "CF MOTO 675 SR", targetAmount = 31_900.0, savedAmount = 32.75)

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

    private fun dep(id: String, goal: SavingsGoal, amount: Double, m: Int, d: Int, y: Int = 2026) = SavingsDeposit(
        id = id, userId = uid, goalId = goal.id, goalTitle = goal.title, amount = amount,
        year = y.toLong(), month = m.toLong(), day = d.toLong()
    )

    private fun snapshot(goals: List<SavingsGoal>, deposits: List<SavingsDeposit>, year: Int, month: Int) = MotoMetaDashboardSnapshot(
        userId = uid,
        profile = UserProfile(userId = uid, monthlyTarget = 2500.0, currencyCode = CurrencyOption.PEN.code),
        motorcycle = moto, goals = goals, deposits = deposits,
        selectedYear = year, selectedMonth = month, currentYear = 2026, currentMonth = 12,
        totalSaved = 0.0, totalGoalsTarget = 0.0, primaryTargetPrice = 0.0, thisMonthSaved = 0.0,
        monthlySeries = emptyList(), averageMonthlyPace = 0.0, estimatedMonthsLeft = null, activeMonthsCount = 0,
        recentDeposits = emptyList(), selectedMonthDeposits = emptyList(),
        goalTotals = totalsByCurrency(goals, CurrencyOption.PEN.code)
    )

    private var deleted: SavingsDeposit? = null

    private fun show(goals: List<SavingsGoal>, deposits: List<SavingsDeposit>, startYear: Int = 2026, snackbar: String? = null) {
        compose.setContent {
            var year by remember { mutableIntStateOf(startYear) }
            var month by remember { mutableIntStateOf(12) }
            var list by remember { mutableStateOf(deposits) }
            MotoMetaTheme {
                Box(Modifier.fillMaxSize().background(HomeBackground)) {
                    ProgressScreen(
                        snapshot = snapshot(goals, list, year, month),
                        onSelectYear = { year = it.coerceAtMost(2026) },
                        onSelectMonth = { month = it },
                        onEditMonthlyTarget = {},
                        onAddDeposit = {},
                        onDeleteDeposit = { d -> deleted = d; list = list - d }
                    )
                    if (snackbar != null) {
                        Snackbar(
                            action = { TextButton(onClick = {}) { Text("Deshacer", color = androidx.compose.ui.graphics.Color(0xFF7CC4F0)) } },
                            containerColor = androidx.compose.ui.graphics.Color(0xFF0F1B2A),
                            contentColor = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
                        ) { Text(snackbar) }
                    }
                    FloatingNavDock(
                        items = listOf(
                            FloatingDockItem("h", "Inicio", Lucide.House, Lucide.House, "nav_home"),
                            FloatingDockItem("g", "Metas", Lucide.Target, Lucide.Target, "nav_goals"),
                            FloatingDockItem("p", "Progreso", Lucide.TrendingUp, Lucide.TrendingUp, "nav_progress")
                        ),
                        selectedIndex = 2, onSelect = {}, onQuickAction = {},
                        quickActionContentDescription = "Ahorrar",
                        backgroundColor = HomeBackground,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    private fun settle() {
        repeat(5) { compose.waitForIdle(); Thread.sleep(300); compose.mainClock.advanceTimeBy(1_000) }
        compose.waitForIdle()
    }

    private fun shoot(name: String) {
        settle()
        val view = compose.activity.window.decorView
        val out = File("build/progress-screenshots").apply { mkdirs() }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val designDeposits get() = listOf(
        dep("a", motoGoal, 20.0, 12, 21), dep("b", motoGoal, 1.13, 12, 21), dep("c", motoGoal, 11.62, 12, 21)
    )

    @Test fun normal_like_design() {
        fakeMotoPhoto()
        show(listOf(motoGoal), designDeposits)
        shoot("01_progreso_normal")
        compose.onNodeWithTag("year_total").assertExists()
        compose.onNodeWithText("S/\u00A032.75", substring = false, useUnmergedTree = true)
        compose.onNodeWithText("No hay aportes en este mes.").assertDoesNotExist()
        // Tapping an empty column (not a bar) selects that month
        compose.onNodeWithTag("month_3").performClick()
        settle()
        compose.onNodeWithText("Marzo 2026").assertExists()
        compose.onNodeWithText("No hay aportes en este mes.").assertExists()
        shoot("02_progreso_marzo_vacio")
    }

    @Test fun delete_then_snackbar() {
        fakeMotoPhoto()
        show(listOf(motoGoal), designDeposits.filter { it.id != "b" }, snackbar = "Aporte de S/ 1.13 borrado")
        shoot("03_progreso_borrar")
    }

    @Test fun delete_calls_back_with_the_deposit() {
        show(listOf(motoGoal), designDeposits)
        compose.onNodeWithTag("delete_deposit_b").performClick()
        settle()
        assertEquals("b", deleted?.id)
    }

    @Test fun no_deposits() {
        show(listOf(motoGoal), emptyList())
        shoot("04_progreso_sin_aportes")
        compose.onNodeWithTag("growth_chart").assertDoesNotExist()
    }

    @Test fun one_deposit() {
        show(listOf(motoGoal), listOf(dep("x", motoGoal, 45.5, 12, 1)))
        shoot("05_progreso_un_aporte")
        compose.onNodeWithTag("growth_chart").assertExists()
    }

    @Test fun many_deposits_target_met_and_exceeded_long_name_two_currencies() {
        val longGoal = SavingsGoal(id = "casco", title = "Casco integral Shoei GT-Air 3 con intercomunicador", targetAmount = 9_000.0, savedAmount = 8_000.0)
        val usdGoal = SavingsGoal(id = "usd", title = "Intercom", targetAmount = 300.0, savedAmount = 100.0, currencyCode = "USD")
        val deps = mutableListOf<SavingsDeposit>()
        deps += dep("j1", longGoal, 2_500.0, 1, 15)          // January meets the target exactly
        deps += dep("f1", longGoal, 1_700.0, 2, 3)
        deps += dep("f2", longGoal, 1_500.0, 2, 20)          // February exceeds it (3,200)
        (3..11).forEach { m -> deps += dep("m$m", longGoal, 150.0 + m * 40, m, 10) }
        deps += dep("d1", longGoal, 12.5, 12, 5)             // tiny bar still visible
        deps += dep("d2", motoGoal, 3.0, 12, 21)
        deps += dep("u1", usdGoal, 100.0, 12, 21)
        show(listOf(motoGoal, longGoal, usdGoal), deps)
        shoot("06_progreso_muchos")
        compose.onNodeWithTag("currency_USD").assertExists()
        compose.onNodeWithTag("month_2").performClick()
        settle()
        compose.onNodeWithText("✓ Meta cumplida, +S/\u00A0700").assertExists()
        shoot("07_progreso_febrero_superado")
        compose.onNodeWithTag("currency_USD").performClick()
        shoot("08_progreso_en_dolares")
    }

    @Test fun year_without_deposits() {
        show(listOf(motoGoal), designDeposits, startYear = 2026)
        compose.onNodeWithContentDescription("Año anterior").performClick()
        settle()
        compose.onNodeWithText("2025").assertExists()
        compose.onNodeWithText("0 de 12").assertExists()
        shoot("09_progreso_2025_vacio")
    }
}
