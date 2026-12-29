package com.cxanswer

import android.content.Context
import android.view.WindowManager
import com.cxanswer.db.AppDatabase
import com.cxanswer.model.Question
import com.cxanswer.ui.AppSettings
import com.cxanswer.ui.MainActivity
import com.cxanswer.ui.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpgradeTest {
    @Test fun upgradeDiscardsLegacyCredentialsAndStartsOffline() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = "cx_settings"
        ctx.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit()
            .putString("api_key", "example").putString("tk_token", "example")
            .putString("tk_token_url", "example").putBoolean("auto_answer", true).commit()
        AppSettings.start(ctx)
        assertTrue(ctx.getSharedPreferences(prefs, Context.MODE_PRIVATE).all.isEmpty())
        val state = AppSettings.session.value
        assertFalse(state.enabled || state.online || state.auto)
        AppSettings.apply(Session("example", "example", enabled = true, auto = true))
        AppSettings.pause()
        assertFalse(AppSettings.session.value.online)
        assertFalse(AppSettings.session.value.auto)
    }

    @Test fun oldDatabaseIsPreservedButNotActionableUntilConfirmed() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.openOrCreateDatabase("cx_answer.db", Context.MODE_PRIVATE, null).use {
            it.execSQL("CREATE TABLE answer_cache (questionHash TEXT NOT NULL PRIMARY KEY, stem TEXT NOT NULL, optionsJson TEXT NOT NULL, answerIndex INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            it.execSQL("""INSERT INTO answer_cache VALUES ('legacy','选择水果','["A. 苹果","B. 石头"]',1,1)""")
            it.version = 1
        }
        val dao = AppDatabase.get(ctx).answerDao()
        val q = Question("选择水果", listOf("A. 苹果", "B. 石头"))
        runBlocking(Dispatchers.IO) {
            val old = requireNotNull(dao.find("legacy"))
            assertEquals(q, old.question())
            assertNull(old.verifiedIndex(q))
            dao.confirm(q, 0, "手动纠错", old.questionHash)
            assertNull(dao.find("legacy"))
            val updated = requireNotNull(dao.find(q.fingerprint()))
            assertEquals(0, updated.verifiedIndex(q))
            assertNull(updated.verifiedIndex(q.copy(options = q.options.reversed())))
            dao.clear()
            assertNull(dao.find(q.fingerprint()))
        }
    }

    @Test fun mainScreenStartsWithSecureWindow() {
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            val activity = controller.setup().get()
            assertTrue(activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            assertTrue(activity.window.decorView.isAttachedToWindow)
        }
    }
}
