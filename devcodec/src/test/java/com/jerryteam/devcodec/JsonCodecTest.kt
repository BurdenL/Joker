package com.jerryteam.devcodec

import com.jerryteam.devcodec.engine.JsonCodec
import com.jerryteam.devcodec.engine.JsonValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonCodecTest {

    @Test
    fun prettyPrint_formatsNestedJsonWithTwoSpaceIndentAndPreservesOrder() {
        val raw = """{"z":1,"a":[true,false,null,{"k":"v \"quote\"\nline2"}],"emptyObj":{},"emptyArr":[]}"""
        val expected = """
            {
              "z": 1,
              "a": [
                true,
                false,
                null,
                {
                  "k": "v \"quote\"\nline2"
                }
              ],
              "emptyObj": {},
              "emptyArr": []
            }
        """.trimIndent()

        assertEquals(expected, JsonCodec.prettyPrint(raw, indentSpaces = 2))
    }

    @Test
    fun minify_stripsWhitespaceOutsideStringsOnly() {
        val pretty = """
            {
              "message": "hello   world",
              "nums": [ 1, -2.5e+3, 0 ]
            }
        """.trimIndent()

        assertEquals("""{"message":"hello   world","nums":[1,-2.5e+3,0]}""", JsonCodec.minify(pretty))
    }

    @Test
    fun validate_acceptsUnicodeEscapesAndComplexNumbers() {
        val valid = """{"text":"\u4f60\u597d","neg":-0.125E-4,"ok":true,"nil":null}"""
        assertEquals(JsonValidationResult.Valid, JsonCodec.validate(valid))
    }

    @Test
    fun validate_reportsLineAndColumnOnInvalidJson() {
        val trailingComma = "{\n  \"a\": 1,\n}"
        val res1 = JsonCodec.validate(trailingComma)
        assertTrue(res1 is JsonValidationResult.Invalid)
        assertEquals(3, (res1 as JsonValidationResult.Invalid).line)

        val missingColon = """{"a" 1}"""
        val res2 = JsonCodec.validate(missingColon)
        assertTrue(res2 is JsonValidationResult.Invalid)

        val leadingZero = """{"a": 01}"""
        val res3 = JsonCodec.validate(leadingZero)
        assertTrue(res3 is JsonValidationResult.Invalid)

        val trailingGarbage = """{"a": 1} extra"""
        val res4 = JsonCodec.validate(trailingGarbage)
        assertTrue(res4 is JsonValidationResult.Invalid)
    }
}
