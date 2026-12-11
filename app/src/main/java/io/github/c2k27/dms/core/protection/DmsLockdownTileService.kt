package io.github.c2k27.dms.core.protection

import android.os.Build
import android.os.UserManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.c2k27.dms.DmsApplication
import io.github.c2k27.dms.core.policy.PolicyAction
import io.github.c2k27.dms.core.storage.RiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android Quick Settings Tile ("DMS Lockdown"):
 * One tap from the notification shade or lock screen immediately executes Level 1 Lockdown
 * (lock vault, zero RAM session keys, scrub clipboard & temporary decrypted cache) without
 * needing to open the app.
 */
class DmsLockdownTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        if (!isUserUnlocked()) {
            updateTileUi(isLocked = true, subtitleText = "LOCKED")
            return
        }
        val app = application as? DmsApplication ?: return
        tileScope.launch {
            try {
                app.protectionEngine.executeLevel1Protection(
                    actions = setOf(
                        PolicyAction.LOCK_VAULT,
                        PolicyAction.INVALIDATE_SESSIONS,
                        PolicyAction.REQUIRE_FRESH_AUTH,
                        PolicyAction.HIDE_SENSITIVE_PREVIEWS,
                        PolicyAction.CLEAR_CLIPBOARD_AND_TEMP,
                        PolicyAction.LOG_AUDIT_EVENT
                    ),
                    reason = "QUICK_TILE_LOCKDOWN",
                    riskLevel = RiskLevel.ELEVATED,
                    eventCode = "QUICK_TILE_LOCKDOWN"
                )
                updateTileUi(isLocked = true, subtitleText = "LOCKED · ZEROED")
            } catch (_: Exception) {
                updateTileUi(isLocked = true, subtitleText = "LOCKED")
            }
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTileState() {
        if (!isUserUnlocked()) {
            updateTileUi(isLocked = true, subtitleText = "LOCKED")
            return
        }
        val app = application as? DmsApplication ?: return
        val sessionActive = app.cryptoEngine.isSessionActive()
        updateTileUi(
            isLocked = !sessionActive,
            subtitleText = if (sessionActive) "TAP TO LOCK" else "LOCKED"
        )
    }

    private fun updateTileUi(isLocked: Boolean, subtitleText: String) {
        val tile = qsTile ?: return
        tile.label = "DMS Lockdown"
        tile.state = if (isLocked) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitleText
        }
        tile.updateTile()
    }

    private fun isUserUnlocked(): Boolean {
        val um = getSystemService(UserManager::class.java)
        return um?.isUserUnlocked != false
    }
}
