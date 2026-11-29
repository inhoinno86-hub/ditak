package com.marksnd.foldstandby.ui

import com.marksnd.foldstandby.data.ScreenProtection

internal const val PROTECTION_OFF_AFTER_MS = 15 * 60_000L

internal enum class ProtectionStage { Full, Rest, End }

internal fun protectionStage(mode: ScreenProtection, restDelayMinutes: Int, idleMs: Long): ProtectionStage = when {
    mode == ScreenProtection.Off -> ProtectionStage.Full
    mode == ScreenProtection.AutoOff && idleMs >= PROTECTION_OFF_AFTER_MS -> ProtectionStage.End
    idleMs < restDelayMinutes * 60_000L -> ProtectionStage.Full
    else -> ProtectionStage.Rest
}
