package com.yunxi.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Invisible launcher entry used by the themed activity-aliases. The alias only
 * exists in the launcher list; the visible task is owned by MainActivity. This
 * lets us enable/disable icon aliases later without Android removing the task
 * that is currently in the foreground.
 */
class LauncherEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Launcher tapped while our task already exists: the launcher starts
        // this entry on top of the running MainActivity. Just hand control back
        // instead of pushing a duplicate main screen onto the task.
        if (!isTaskRoot) {
            finish()
            overridePendingTransition(0, 0)
            return
        }
        // Fresh task: put MainActivity above this invisible entry and finish,
        // leaving MainActivity as the visible task root without a duplicate.
        val next = Intent(this, MainActivity::class.java)
        if (intent?.getBooleanExtra(EXTRA_REOPEN_SETTINGS, false) == true) {
            next.putExtra(EXTRA_REOPEN_SETTINGS, true)
        }
        startActivity(next)
        finish()
        overridePendingTransition(0, 0)
    }
}
