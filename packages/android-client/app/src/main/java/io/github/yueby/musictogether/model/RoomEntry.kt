package io.github.yueby.musictogether.model

import androidx.compose.runtime.Immutable

@Immutable
enum class RoomEntryKind { Create, Join }

@Immutable
enum class RoomEntrySurface { Form, Lobby, Link }

@Immutable
data class RoomEntryState(
    val kind: RoomEntryKind? = null,
    val surface: RoomEntrySurface? = null,
    val serverUrl: String? = null,
    val roomId: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val errorCode: String? = null,
    val attemptId: Long = 0L,
)

internal fun roomEntryAttempt(
    kind: RoomEntryKind,
    surface: RoomEntrySurface,
    serverUrl: String?,
    roomId: String?,
    attemptId: Long,
) = RoomEntryState(
    kind = kind,
    surface = surface,
    serverUrl = serverUrl,
    roomId = roomId,
    busy = true,
    attemptId = attemptId,
)

internal fun RoomEntryState.failed(message: String, code: String? = null): RoomEntryState =
    copy(busy = false, error = message, errorCode = code)

internal fun RoomEntryState.matches(kind: RoomEntryKind, serverUrl: String?, roomId: String?): Boolean =
    this.kind == kind && this.serverUrl == serverUrl && this.roomId == roomId

internal fun RoomEntryState.isCurrentAttempt(kind: RoomEntryKind, attemptId: Long): Boolean =
    busy && this.kind == kind && this.attemptId == attemptId

internal fun RoomEntryState.shouldJoinOnConnect(server: String?, desired: String, current: String?): Boolean =
    if (busy) matches(RoomEntryKind.Join, server, desired) else desired == current
