package com.tapremote.android

private val TEST_ENDPOINT = AppleTvEndpoint(
    deviceId = "atv-living-room-01",
    name = "Living Room Apple TV",
    host = "192.168.1.20",
    port = 49152,
)

fun main() {
    val tests: List<Pair<String, () -> Unit>> = listOf(
        "dialFinishIsStableAndDithered" to ::testDialFinish,
        "buttonsAndDial" to ::testTouchMotion,
        "seekUndoMarksAndFineDrag" to ::testSeekSession,
        "playbackCapabilities" to ::testPlaybackCapabilities,
        "widgetAirPlayAndPlaybackFallback" to ::testWidgetPlayback,
        "rejectsKeyCommandsBeforeConnect" to ::testRejectsKeyCommandsBeforeConnect,
        "rejectsKeyCommandsAfterUnexpectedDisconnect" to ::testRejectsKeyCommandsAfterUnexpectedDisconnect,
        "rejectsKeyCommandsAfterUserDisconnect" to ::testRejectsKeyCommandsAfterUserDisconnect,
        "reconnectRestoresControlAndTracksAttempts" to ::testReconnectRestoresControlAndTracksAttempts,
        "keyPressAndReleaseLifecycle" to ::testKeyPressAndReleaseLifecycle,
        "tapKeySendsPressThenRelease" to ::testTapKeySendsPressThenRelease,
        "userDisconnectAutoReleasesHeldKeys" to ::testUserDisconnectAutoReleasesHeldKeys,
        "unexpectedDisconnectClearsHeldKeysBeforeReconnect" to ::testUnexpectedDisconnectClearsHeldKeysBeforeReconnect,
        "releaseAllKeysReleasesEveryHeldKey" to ::testReleaseAllKeysReleasesEveryHeldKey,
        "transportWriteFailureTransitionsToDisconnected" to ::testTransportWriteFailureTransitionsToDisconnected,
        "pairingPinIsWipedAndNeverRetained" to ::testPairingPinIsWipedAndNeverRetained,
    )

    for ((name, testBlock) in tests) {
        testBlock()
        println("[PASS] $name")
    }
    println("All ${tests.size} AppleTvRemote tests passed.")
}

private fun testRejectsKeyCommandsBeforeConnect() {
    val transport = FakeAppleTvTransport()
    val remote: AppleTvRemote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)

    check(remote.state == ConnectionState.Disconnected(null)) {
        "Initial state must be Disconnected(null), got ${remote.state}"
    }
    check(remote.pressKey(RemoteKey.SELECT) is RemoteCommandResult.Rejected.NotConnected) {
        "pressKey must be rejected before connect"
    }
    check(remote.releaseKey(RemoteKey.SELECT) is RemoteCommandResult.Rejected.NotConnected) {
        "releaseKey must be rejected before connect"
    }
    check(remote.tapKey(RemoteKey.MENU) is RemoteCommandResult.Rejected.NotConnected) {
        "tapKey must be rejected before connect"
    }
    check(transport.sentEvents.isEmpty()) {
        "No key events may be sent while disconnected"
    }
}

private fun testRejectsKeyCommandsAfterUnexpectedDisconnect() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-1")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)

    check(remote.connect() == ConnectionState.Connected(TEST_ENDPOINT, "session-1"))
    check(remote.tapKey(RemoteKey.HOME) == RemoteCommandResult.Accepted)
    check(transport.sentEvents.size == 2)

    transport.simulateUnexpectedDisconnect(DisconnectReason.CONNECTION_LOST)

    check(remote.state == ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST)) {
        "State must become Disconnected(CONNECTION_LOST), got ${remote.state}"
    }
    val pressResult = remote.pressKey(RemoteKey.UP)
    check(pressResult == RemoteCommandResult.Rejected.NotConnected(remote.state)) {
        "pressKey after unexpected disconnect must be rejected, got $pressResult"
    }
    val tapResult = remote.tapKey(RemoteKey.SELECT)
    check(tapResult == RemoteCommandResult.Rejected.NotConnected(remote.state)) {
        "tapKey after unexpected disconnect must be rejected, got $tapResult"
    }
    check(transport.sentEvents.size == 2) {
        "No new key events may be sent after disconnect"
    }
}

private fun testRejectsKeyCommandsAfterUserDisconnect() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-user-dc")),
    ).apply {
        emitDisconnectCallbackOnDisconnect = true
    }
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    val states = mutableListOf<ConnectionState>()
    remote.addStateListener { states.add(it) }

    remote.connect()
    val disconnected = remote.disconnect()

    check(disconnected == ConnectionState.Disconnected(DisconnectReason.USER_REQUESTED)) {
        "User disconnect must preserve USER_REQUESTED reason, got $disconnected"
    }
    check(states.last() == ConnectionState.Disconnected(DisconnectReason.USER_REQUESTED)) {
        "Listener must receive USER_REQUESTED without duplicate CONNECTION_LOST"
    }
    check(remote.pressKey(RemoteKey.PLAY_PAUSE) is RemoteCommandResult.Rejected.NotConnected) {
        "Key press must be rejected after user disconnect"
    }
    check(transport.sentEvents.isEmpty())
}

private fun testReconnectRestoresControlAndTracksAttempts() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(
            TransportConnectOutcome.Connected("session-initial"),
            TransportConnectOutcome.Failed(DisconnectReason.CONNECTION_LOST),
            TransportConnectOutcome.Connected("session-reconnected"),
        ),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    val observedStates = mutableListOf<ConnectionState>()
    remote.addStateListener { observedStates.add(it) }

    check(remote.connect() == ConnectionState.Connected(TEST_ENDPOINT, "session-initial"))
    transport.simulateUnexpectedDisconnect(DisconnectReason.CONNECTION_LOST)

    val firstRetry = remote.reconnect()
    check(firstRetry == ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST)) {
        "First reconnect attempt should fail and remain Disconnected"
    }
    check(remote.tapKey(RemoteKey.DOWN) is RemoteCommandResult.Rejected.NotConnected) {
        "Keys must remain blocked after failed reconnect"
    }

    val secondRetry = remote.reconnect()
    check(secondRetry == ConnectionState.Connected(TEST_ENDPOINT, "session-reconnected")) {
        "Second reconnect attempt should succeed, got $secondRetry"
    }
    check(remote.tapKey(RemoteKey.DOWN) == RemoteCommandResult.Accepted) {
        "Keys must work again after reconnect succeeds"
    }

    val expectedStates = listOf(
        ConnectionState.Connecting(TEST_ENDPOINT),
        ConnectionState.Connected(TEST_ENDPOINT, "session-initial"),
        ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST),
        ConnectionState.Reconnecting(TEST_ENDPOINT, attempt = 1, reason = DisconnectReason.CONNECTION_LOST),
        ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST),
        ConnectionState.Reconnecting(TEST_ENDPOINT, attempt = 2, reason = DisconnectReason.CONNECTION_LOST),
        ConnectionState.Connected(TEST_ENDPOINT, "session-reconnected"),
    )
    check(observedStates == expectedStates) {
        "Unexpected state transitions: $observedStates"
    }
    check(
        transport.sentEvents == listOf(
            RecordedKeyEvent(RemoteKey.DOWN, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.DOWN, KeyAction.RELEASE),
        ),
    )
}

private fun testKeyPressAndReleaseLifecycle() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-keys")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.pressKey(RemoteKey.RIGHT) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys == setOf(RemoteKey.RIGHT))

    check(remote.pressKey(RemoteKey.RIGHT) == RemoteCommandResult.Rejected.KeyAlreadyPressed(RemoteKey.RIGHT)) {
        "Duplicate press of an already held key must be rejected"
    }
    check(remote.releaseKey(RemoteKey.LEFT) == RemoteCommandResult.Rejected.KeyNotPressed(RemoteKey.LEFT)) {
        "Releasing a key that is not pressed must be rejected"
    }

    check(remote.releaseKey(RemoteKey.RIGHT) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys.isEmpty())

    check(
        transport.sentEvents == listOf(
            RecordedKeyEvent(RemoteKey.RIGHT, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.RIGHT, KeyAction.RELEASE),
        ),
    ) {
        "Expected exact PRESS then RELEASE sequence, got ${transport.sentEvents}"
    }
}

private fun testTapKeySendsPressThenRelease() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-tap")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.tapKey(RemoteKey.SELECT) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys.isEmpty()) {
        "tapKey must not leave any key pressed"
    }
    check(
        transport.sentEvents == listOf(
            RecordedKeyEvent(RemoteKey.SELECT, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.SELECT, KeyAction.RELEASE),
        ),
    )
}

private fun testUserDisconnectAutoReleasesHeldKeys() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-held")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.pressKey(RemoteKey.VOLUME_UP) == RemoteCommandResult.Accepted)
    check(remote.pressKey(RemoteKey.DOWN) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys == setOf(RemoteKey.VOLUME_UP, RemoteKey.DOWN))

    remote.disconnect()

    check(remote.pressedKeys.isEmpty()) {
        "Held keys must be cleared after disconnect"
    }
    check(
        transport.sentEvents == listOf(
            RecordedKeyEvent(RemoteKey.VOLUME_UP, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.DOWN, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.VOLUME_UP, KeyAction.RELEASE),
            RecordedKeyEvent(RemoteKey.DOWN, KeyAction.RELEASE),
        ),
    ) {
        "User disconnect must release held keys before closing transport, got ${transport.sentEvents}"
    }
    check(transport.disconnectCallCount == 1)
}

private fun testUnexpectedDisconnectClearsHeldKeysBeforeReconnect() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(
            TransportConnectOutcome.Connected("session-1"),
            TransportConnectOutcome.Connected("session-2"),
        ),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.pressKey(RemoteKey.UP) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys == setOf(RemoteKey.UP))

    transport.simulateUnexpectedDisconnect(DisconnectReason.CONNECTION_LOST)
    check(remote.pressedKeys.isEmpty()) {
        "Unexpected disconnect must clear held keys to avoid stuck state"
    }
    check(remote.releaseKey(RemoteKey.UP) is RemoteCommandResult.Rejected.NotConnected)

    check(remote.reconnect() == ConnectionState.Connected(TEST_ENDPOINT, "session-2"))
    check(remote.pressKey(RemoteKey.UP) == RemoteCommandResult.Accepted) {
        "Pressing previously held key after reconnect must succeed without KeyAlreadyPressed"
    }
    check(remote.releaseKey(RemoteKey.UP) == RemoteCommandResult.Accepted)
    check(remote.pressedKeys.isEmpty())
}

private fun testReleaseAllKeysReleasesEveryHeldKey() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-release-all")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.pressKey(RemoteKey.LEFT) == RemoteCommandResult.Accepted)
    check(remote.pressKey(RemoteKey.VOLUME_DOWN) == RemoteCommandResult.Accepted)

    val released = remote.releaseAllKeys()
    check(released == 2) {
        "Expected 2 released keys, got $released"
    }
    check(remote.pressedKeys.isEmpty())
    check(
        transport.sentEvents == listOf(
            RecordedKeyEvent(RemoteKey.LEFT, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.VOLUME_DOWN, KeyAction.PRESS),
            RecordedKeyEvent(RemoteKey.LEFT, KeyAction.RELEASE),
            RecordedKeyEvent(RemoteKey.VOLUME_DOWN, KeyAction.RELEASE),
        ),
    )
}

private fun testTransportWriteFailureTransitionsToDisconnected() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.Connected("session-write-fail")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)
    remote.connect()

    check(remote.pressKey(RemoteKey.MENU) == RemoteCommandResult.Accepted)
    transport.failNextKeySend = true

    val releaseResult = remote.releaseKey(RemoteKey.MENU)
    check(releaseResult == RemoteCommandResult.Rejected.TransportFailed(DisconnectReason.CONNECTION_LOST)) {
        "Transport send failure must return TransportFailed, got $releaseResult"
    }
    check(remote.state == ConnectionState.Disconnected(DisconnectReason.CONNECTION_LOST)) {
        "Transport send failure must transition state to Disconnected(CONNECTION_LOST)"
    }
    check(remote.pressedKeys.isEmpty()) {
        "Pressed keys must be cleared after transport failure"
    }
    check(remote.pressKey(RemoteKey.SELECT) is RemoteCommandResult.Rejected.NotConnected) {
        "Subsequent key presses must be blocked after transport failure"
    }
}

private fun testPairingPinIsWipedAndNeverRetained() {
    val transport = FakeAppleTvTransport(
        initialConnectOutcomes = listOf(TransportConnectOutcome.PinRequired),
        initialPinOutcomes = listOf(TransportConnectOutcome.Connected("session-paired")),
    )
    val remote = SingleAppleTvRemoteController(TEST_ENDPOINT, transport)

    val wrongStatePin = charArrayOf('9', '8', '7', '6')
    check(remote.submitPin(wrongStatePin) == PinSubmitResult.InvalidState)
    check(wrongStatePin.all { it == '\u0000' }) {
        "PIN buffer must be wiped even when rejected for invalid state"
    }

    val connectState = remote.connect()
    check(connectState == ConnectionState.AwaitingPin(TEST_ENDPOINT)) {
        "Expected AwaitingPin state, got $connectState"
    }
    check(remote.pressKey(RemoteKey.SELECT) is RemoteCommandResult.Rejected.NotConnected) {
        "Key press must be blocked while awaiting PIN"
    }

    val invalidFormatPin = charArrayOf('1', '2', 'a', '4')
    check(remote.submitPin(invalidFormatPin) == PinSubmitResult.InvalidFormat)
    check(invalidFormatPin.all { it == '\u0000' }) {
        "PIN buffer must be wiped even when format is invalid"
    }
    check(transport.pinSubmitCallCount == 0)

    val validPin = charArrayOf('4', '8', '2', '9')
    check(remote.submitPin(validPin) == PinSubmitResult.Verified)
    check(validPin.all { it == '\u0000' }) {
        "PIN buffer must be wiped immediately after submitPin"
    }
    check(transport.pinSubmitCallCount == 1)
    check(remote.state == ConnectionState.Connected(TEST_ENDPOINT, "session-paired"))
    check(!remote.state.toString().contains("4829")) {
        "Connection state must never contain PIN digits"
    }
    check(remote.tapKey(RemoteKey.SELECT) == RemoteCommandResult.Accepted)
}
