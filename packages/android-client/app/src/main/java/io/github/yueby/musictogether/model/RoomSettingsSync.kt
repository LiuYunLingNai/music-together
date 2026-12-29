package io.github.yueby.musictogether.model

import androidx.compose.runtime.Immutable

object RoomSettingFields {
    const val AUDIO_QUALITY = "audioQuality"
    const val HIDDEN = "hidden"
    const val PERMANENT = "permanent"
    const val TEMP_ADMIN_TRACK_REMOVAL = "allowTemporaryAdminTrackRemoval"
    const val TEMP_ADMIN_QUEUE_CLEAR = "allowTemporaryAdminQueueClear"
    const val ROAMING_ENABLED = "roamingEnabled"
    const val ROAMING_SOURCE = "roamingSource"
    const val ROAMING_MODE = "roamingMode"

    val roaming: Set<String> = setOf(ROAMING_ENABLED, ROAMING_SOURCE, ROAMING_MODE)
}

@Immutable
data class RoomSettingsSyncState(
    val pending: Map<String, String> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
) {
    fun isPending(field: String): Boolean = field in pending

    fun errorFor(field: String): String? = errors[field]
}

internal fun RoomSettingsSyncState.begin(field: String, expectedValue: String): RoomSettingsSyncState =
    copy(pending = pending + (field to expectedValue), errors = errors - field)

internal fun RoomSettingsSyncState.reconcile(room: RoomState): RoomSettingsSyncState {
    if (pending.isEmpty()) return this
    val matched = pending.keys.filter { room.settingValue(it) == pending[it] }
    if (matched.isEmpty()) return this
    return copy(pending = pending - matched.toSet(), errors = errors - matched.toSet())
}

internal fun RoomSettingsSyncState.fail(fields: Set<String>, message: String): RoomSettingsSyncState {
    if (fields.isEmpty()) return this
    return copy(
        pending = pending - fields,
        errors = errors + fields.associateWith { message },
    )
}

internal fun RoomState.settingValue(field: String): String? = when (field) {
    RoomSettingFields.AUDIO_QUALITY -> audioQuality
    RoomSettingFields.HIDDEN -> hidden.toString()
    RoomSettingFields.PERMANENT -> permanent.toString()
    RoomSettingFields.TEMP_ADMIN_TRACK_REMOVAL -> allowTemporaryAdminTrackRemoval.toString()
    RoomSettingFields.TEMP_ADMIN_QUEUE_CLEAR -> allowTemporaryAdminQueueClear.toString()
    RoomSettingFields.ROAMING_ENABLED -> roamingEnabled.toString()
    RoomSettingFields.ROAMING_SOURCE -> roamingSource
    RoomSettingFields.ROAMING_MODE -> roamingMode
    else -> null
}
