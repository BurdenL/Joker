package com.jerryteam.intentlab

import com.jerryteam.intentlab.engine.ExtraType
import com.jerryteam.intentlab.engine.IntentExtra
import com.jerryteam.intentlab.engine.IntentLabEngine
import com.jerryteam.intentlab.engine.IntentRecordJsonCodec
import com.jerryteam.intentlab.engine.IntentSpec
import com.jerryteam.intentlab.engine.ParsedExtraValue
import com.jerryteam.intentlab.engine.SavedIntentRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentLabEngineTest {

    @Test
    fun parseExtraValue_handlesStringIntBooleanAndInvalidInputs() {
        assertEquals(
            ParsedExtraValue.StringVal("hello world"),
            IntentLabEngine.parseExtraValue(IntentExtra("msg", ExtraType.STRING, "hello world"))
        )
        assertEquals(
            ParsedExtraValue.IntVal(42),
            IntentLabEngine.parseExtraValue(IntentExtra("count", ExtraType.INT, " 42 "))
        )
        assertEquals(
            ParsedExtraValue.IntVal(-7),
            IntentLabEngine.parseExtraValue(IntentExtra("offset", ExtraType.INT, "-7"))
        )
        assertTrue(
            IntentLabEngine.parseExtraValue(IntentExtra("badInt", ExtraType.INT, "abc")) is ParsedExtraValue.Invalid
        )
        assertEquals(
            ParsedExtraValue.BoolVal(true),
            IntentLabEngine.parseExtraValue(IntentExtra("flag", ExtraType.BOOLEAN, "TRUE"))
        )
        assertEquals(
            ParsedExtraValue.BoolVal(false),
            IntentLabEngine.parseExtraValue(IntentExtra("flag", ExtraType.BOOLEAN, "0"))
        )
        assertTrue(
            IntentLabEngine.parseExtraValue(IntentExtra("badBool", ExtraType.BOOLEAN, "yes")) is ParsedExtraValue.Invalid
        )
    }

    @Test
    fun buildAdbCommand_formatsFullIntentWithExtrasAndShellQuoting() {
        val spec = IntentSpec(
            action = "android.intent.action.VIEW",
            dataUri = "https://example.com/item?a=1&b=2",
            mimeType = "text/plain",
            packageName = "com.example.demo",
            className = ".DetailActivity",
            extras = listOf(
                IntentExtra("title", ExtraType.STRING, "Hello 'Android' World"),
                IntentExtra("page", ExtraType.INT, "3"),
                IntentExtra("debug", ExtraType.BOOLEAN, "true"),
                IntentExtra("brokenInt", ExtraType.INT, "not-a-number"),
                IntentExtra("   ", ExtraType.STRING, "ignored")
            )
        )

        val expected = "adb shell am start " +
            "-a android.intent.action.VIEW " +
            "-d 'https://example.com/item?a=1&b=2' " +
            "-t text/plain " +
            "-n com.example.demo/.DetailActivity " +
            "--es title 'Hello '\\''Android'\\'' World' " +
            "--ei page 3 " +
            "--ez debug true"

        assertEquals(expected, IntentLabEngine.buildAdbCommand(spec))
    }

    @Test
    fun buildAdbCommand_usesPackageFlagWhenClassNameOmitted() {
        val spec = IntentSpec(
            action = "android.intent.action.VIEW",
            dataUri = "myapp://home",
            packageName = "com.example.demo"
        )
        assertEquals(
            "adb shell am start -a android.intent.action.VIEW -d myapp://home -p com.example.demo",
            IntentLabEngine.buildAdbCommand(spec)
        )
    }

    @Test
    fun jsonCodec_roundTripsSavedIntentRecordsWithSpecialCharacters() {
        val original = listOf(
            SavedIntentRecord(
                id = "rec-1",
                label = "Open \"Quoted\" \\ DeepLink 测试",
                timestampMillis = 1735430400000L,
                isFavorite = true,
                spec = IntentSpec(
                    action = "android.intent.action.SEND",
                    dataUri = "myapp://detail?id=99&ref=share",
                    mimeType = "text/plain",
                    packageName = "com.jerryteam.sample",
                    className = ".ShareActivity",
                    extras = listOf(
                        IntentExtra("text", ExtraType.STRING, "Line 1\nLine \"2\" \\ end"),
                        IntentExtra("retry", ExtraType.INT, "5"),
                        IntentExtra("silent", ExtraType.BOOLEAN, "false")
                    )
                )
            ),
            SavedIntentRecord(
                id = "rec-2",
                label = "System Settings",
                timestampMillis = 1735430500000L,
                isFavorite = false,
                spec = IntentSpec(action = "android.settings.SETTINGS")
            )
        )

        val serialized = IntentRecordJsonCodec.serialize(original)
        val deserialized = IntentRecordJsonCodec.deserialize(serialized)

        assertEquals(original, deserialized)
        assertEquals(emptyList<SavedIntentRecord>(), IntentRecordJsonCodec.deserialize(""))
        assertEquals(emptyList<SavedIntentRecord>(), IntentRecordJsonCodec.deserialize("{not valid json"))
    }
}
