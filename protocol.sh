# Build a local copy, preserving the pinned upstream sources unchanged.
revision=e0cd61255a368c6bd3c85012c381530c9484aa60
ref=$cache/reference/Apple-tv-remote-$revision
protocol=com/jrs8205/appletvremote/protocol
src="$ref/app/src/main/java/$protocol"
fixtures="$ref/app/src/test/java/$protocol"
jars=("$cache/deps/bcprov-jdk18on-1.86.jar" "$cache/deps/dd-plist-1.30.jar" "$lib/kotlinx-coroutines-core-jvm-1.8.0.jar")
deps=$(IFS=:; echo "${jars[*]}")
mkdir -p build/protocol-src
cp -R "$src/." build/protocol-src/
# Local change 2026-12-19. Expose the existing request channel for app listing and launch.
sed '/^    private suspend fun connected(): CompanionConnection/i\
    // TapRemote modification 2026-12-19: expose the connected channel for app listing and launch.
s/^    private suspend fun connected(): CompanionConnection/    public suspend fun connected(): CompanionConnection/' "$src/companion/CompanionClient.kt" > build/protocol-src/companion/CompanionClient.kt
# TapRemote 2026-12-20: reuse verified HAP key agreement with AirPlay channel labels.
sed '/^    fun finish(m4:/i\
    // TapRemote 2026-12-20: optional AirPlay labels, unchanged Companion defaults.
s/finish(m4: Map<\*, \*>)/finish(m4: Map<*, *>, salt:String="", output:String="ClientEncrypt-main", input:String="ServerEncrypt-main")/
s/sharedSecret, "", "ClientEncrypt-main"/sharedSecret, salt, output/
s/sharedSecret, "", "ServerEncrypt-main"/sharedSecret, salt, input/' "$src/pairing/PairVerify.kt" > build/protocol-src/pairing/PairVerify.kt
compile -opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi -classpath "$std:$deps" build/protocol-src -d build/protocol.jar
