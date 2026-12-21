package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalAuthRepository
import com.example.data.MotoMetaDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalAuthPersistenceTest {

    private lateinit var context: Context
    private lateinit var db: MotoMetaDatabase
    private lateinit var repo: LocalAuthRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MotoMetaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = LocalAuthRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `register persists account and active session`() = runBlocking {
        val result = repo.register(
            displayName = "Piloto Test",
            email = "Piloto@Moto.com",
            password = "Password123!",
            confirmPassword = "Password123!",
            keepSignedIn = true
        )
        assertTrue("Register should succeed: ${result.exceptionOrNull()}", result.isSuccess)
        val user = result.getOrThrow()
        assertEquals("piloto@moto.com", user.email)

        val persisted = repo.getPersistedSessionUser()
        assertNotNull("Session user must persist", persisted)
        assertEquals(user.id, persisted?.id)

        repo.signOut()
        assertNull("Session cleared on signOut", repo.getPersistedSessionUser())

        val loginResult = repo.login("piloto@moto.com", "Password123!", keepSignedIn = true)
        assertTrue("Login should succeed: ${loginResult.exceptionOrNull()}", loginResult.isSuccess)
        assertNotNull(repo.getPersistedSessionUser())

        val wrongPwd = repo.login("piloto@moto.com", "WrongPass1!")
        assertTrue("Wrong password must fail", wrongPwd.isFailure)
    }
}
