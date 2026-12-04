package com.devforge.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devforge.app.ui.theme.AmberDim
import com.devforge.app.ui.theme.AmberMetric
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.JetBrainsMonoFamily
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import com.devforge.app.ui.theme.VioletAccent
import kotlinx.coroutines.delay

enum class CodeLanguage(val label: String) {
    JSON("JSON/YAML"),
    KOTLIN("CODE"),
    SQL("SQL"),
    REGEX("REGEX"),
    MARKDOWN("MARKDOWN"),
    PLAIN("TEXT")
}

@Composable
fun DevCodeEditor(
    value: String,
    onValueChange: (String) -> Unit,
    language: CodeLanguage,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String = "",
    readOnly: Boolean = false,
    minHeight: Dp = 140.dp,
    maxHeight: Dp = 320.dp,
    fieldTestTag: String? = null
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var softWrap by remember { mutableStateOf(language == CodeLanguage.MARKDOWN || language == CodeLanguage.REGEX) }

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    if (textFieldValue.text != value) {
        val clampedCursor = textFieldValue.selection.start.coerceIn(0, value.length)
        textFieldValue = textFieldValue.copy(
            text = value,
            selection = TextRange(clampedCursor)
        )
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }
    val haptic = LocalHapticFeedback.current

    val bracketMatch = remember(value, textFieldValue.selection) {
        findMatchingBracket(value, textFieldValue.selection.start)
    }

    val visualTransformation = remember(language, bracketMatch) {
        SyntaxVisualTransformation(language, bracketMatch)
    }

    val lines = remember(value) { value.split('\n') }
    val lineCount = lines.size.coerceAtLeast(1)
    val gutterWidth = remember(lineCount) {
        val digits = lineCount.toString().length.coerceAtLeast(2)
        (digits * 9 + 14).dp
    }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    Surface(
        color = AmoledBlack,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        text = language.label,
                        color = CyanElectric,
                        containerColor = CyanDim.copy(alpha = 0.55f)
                    )
                    if (label.isNotBlank()) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "$lineCount L • ${value.length} C",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    if (bracketMatch != null) {
                        StatusPill(
                            text = if (bracketMatch.second != null) "MATCH" else "UNMATCHED",
                            color = if (bracketMatch.second != null) EmeraldTerminal else CoralError,
                            containerColor = if (bracketMatch.second != null) EmeraldDim else CoralDim
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            softWrap = !softWrap
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.WrapText,
                            contentDescription = "Toggle line wrap",
                            tint = if (softWrap) CyanElectric else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(value))
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copied = true
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy editor contents",
                            tint = if (copied) EmeraldTerminal else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = maxHeight)
                    .verticalScroll(verticalScroll)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .width(gutterWidth)
                            .background(SurfaceObsidian)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (i in 1..lineCount) {
                            Text(
                                text = i.toString(),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 20.sp,
                                    color = TextMuted,
                                    textAlign = TextAlign.End
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    VerticalDivider(color = BorderHairline, modifier = Modifier.width(1.dp))

                    val fieldBoxModifier = if (softWrap) {
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    } else {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                            .widthIn(min = 320.dp)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    }

                    Box(modifier = fieldBoxModifier) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = TextMuted
                                )
                            )
                        }

                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { updated ->
                                textFieldValue = updated
                                if (!readOnly && updated.text != value) {
                                    onValueChange(updated.text)
                                }
                            },
                            readOnly = readOnly,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = TextPrimary
                            ),
                            cursorBrush = SolidColor(CyanElectric),
                            visualTransformation = visualTransformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { base ->
                                    if (fieldTestTag != null) base.testTag(fieldTestTag) else base
                                }
                        )
                    }
                }
            }
        }
    }
}

private class SyntaxVisualTransformation(
    private val language: CodeLanguage,
    private val bracketMatch: Pair<Int, Int?>?
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = highlightCode(text.text, language, bracketMatch)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

private fun findMatchingBracket(text: String, cursor: Int): Pair<Int, Int?>? {
    if (text.isEmpty()) return null
    val openChars = charArrayOf('(', '[', '{')
    val closeChars = charArrayOf(')', ']', '}')

    val candidateIndices = listOf(cursor - 1, cursor).filter { it in text.indices }
    for (idx in candidateIndices) {
        val ch = text[idx]
        val openIdx = openChars.indexOf(ch)
        if (openIdx >= 0) {
            val targetClose = closeChars[openIdx]
            var depth = 0
            for (j in idx until text.length) {
                when (text[j]) {
                    ch -> depth++
                    targetClose -> {
                        depth--
                        if (depth == 0) return idx to j
                    }
                }
            }
            return idx to null
        }

        val closeIdx = closeChars.indexOf(ch)
        if (closeIdx >= 0) {
            val targetOpen = openChars[closeIdx]
            var depth = 0
            for (j in idx downTo 0) {
                when (text[j]) {
                    ch -> depth++
                    targetOpen -> {
                        depth--
                        if (depth == 0) return idx to j
                    }
                }
            }
            return idx to null
        }
    }
    return null
}

private val KOTLIN_KEYWORDS = setOf(
    "package", "import", "data", "class", "interface", "object", "enum", "sealed",
    "val", "var", "fun", "return", "if", "else", "when", "for", "while", "null",
    "true", "false", "private", "public", "override", "struct", "impl", "pub",
    "let", "const", "export", "type", "extends", "final", "lateinit", "suspend"
)

private val SQL_KEYWORDS = setOf(
    "SELECT", "FROM", "WHERE", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "ON",
    "GROUP", "BY", "ORDER", "ASC", "DESC", "LIMIT", "OFFSET", "AS", "AND", "OR",
    "NOT", "IN", "IS", "NULL", "LIKE", "DISTINCT", "COUNT", "SUM", "AVG", "MIN",
    "MAX", "HAVING", "UNION", "PRAGMA", "EXPLAIN", "CASE", "WHEN", "THEN", "ELSE", "END"
)

private fun highlightCode(
    text: String,
    language: CodeLanguage,
    bracketMatch: Pair<Int, Int?>?
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    val limit = text.length.coerceAtMost(24_000)

    return buildAnnotatedString {
        append(text)

        when (language) {
            CodeLanguage.JSON -> highlightJsonYaml(text, limit)
            CodeLanguage.KOTLIN -> highlightCodeTokens(text, limit)
            CodeLanguage.SQL -> highlightSql(text, limit)
            CodeLanguage.REGEX -> highlightRegex(text, limit)
            CodeLanguage.MARKDOWN -> highlightMarkdown(text, limit)
            CodeLanguage.PLAIN -> Unit
        }

        bracketMatch?.let { (first, second) ->
            val style = if (second != null) {
                SpanStyle(background = CyanDim, color = CyanElectric, fontWeight = FontWeight.Bold)
            } else {
                SpanStyle(background = CoralDim, color = CoralError, fontWeight = FontWeight.Bold)
            }
            if (first in text.indices) addStyle(style, first, first + 1)
            if (second != null && second in text.indices) addStyle(style, second, second + 1)
        }
    }
}

private fun AnnotatedString.Builder.highlightJsonYaml(text: String, limit: Int) {
    var i = 0
    while (i < limit) {
        val c = text[i]
        when {
            c == '#' -> {
                val end = text.indexOf('\n', i).let { if (it == -1 || it > limit) limit else it }
                addStyle(SpanStyle(color = TextMuted, fontStyle = FontStyle.Italic), i, end)
                i = end
            }
            c == '"' -> {
                var end = i + 1
                while (end < limit) {
                    if (text[end] == '\\') {
                        end += 2
                    } else if (text[end] == '"') {
                        end++
                        break
                    } else {
                        end++
                    }
                }
                end = end.coerceAtMost(limit)
                var lookahead = end
                while (lookahead < limit && text[lookahead].isWhitespace()) lookahead++
                val isKey = lookahead < limit && text[lookahead] == ':'
                addStyle(
                    SpanStyle(color = if (isKey) CyanElectric else EmeraldTerminal),
                    i,
                    end
                )
                i = end
            }
            c == '{' || c == '}' || c == '[' || c == ']' || c == ':' || c == ',' -> {
                addStyle(SpanStyle(color = TextSecondary), i, i + 1)
                i++
            }
            c == '-' || c.isDigit() -> {
                val start = i
                i++
                while (i < limit && (text[i].isDigit() || text[i] in ".eE+-")) i++
                if (i > start + if (c == '-') 1 else 0) {
                    addStyle(SpanStyle(color = AmberMetric), start, i)
                }
            }
            c.isLetter() -> {
                val start = i
                while (i < limit && (text[i].isLetterOrDigit() || text[i] == '_' || text[i] == '-')) i++
                val word = text.substring(start, i)
                var lookahead = i
                while (lookahead < limit && text[lookahead] == ' ') lookahead++
                when {
                    lookahead < limit && text[lookahead] == ':' ->
                        addStyle(SpanStyle(color = CyanElectric), start, i)
                    word == "true" || word == "false" || word == "null" ->
                        addStyle(SpanStyle(color = VioletAccent, fontWeight = FontWeight.SemiBold), start, i)
                }
            }
            else -> i++
        }
    }
}

private fun AnnotatedString.Builder.highlightCodeTokens(text: String, limit: Int) {
    var i = 0
    while (i < limit) {
        val c = text[i]
        when {
            c == '/' && i + 1 < limit && text[i + 1] == '/' -> {
                val end = text.indexOf('\n', i).let { if (it == -1 || it > limit) limit else it }
                addStyle(SpanStyle(color = TextMuted, fontStyle = FontStyle.Italic), i, end)
                i = end
            }
            c == '/' && i + 1 < limit && text[i + 1] == '*' -> {
                val end = text.indexOf("*/", i + 2).let { if (it == -1) limit else (it + 2).coerceAtMost(limit) }
                addStyle(SpanStyle(color = TextMuted, fontStyle = FontStyle.Italic), i, end)
                i = end
            }
            c == '"' || c == '\'' -> {
                val quote = c
                var end = i + 1
                while (end < limit) {
                    if (text[end] == '\\') end += 2
                    else if (text[end] == quote) { end++; break }
                    else end++
                }
                addStyle(SpanStyle(color = EmeraldTerminal), i, end.coerceAtMost(limit))
                i = end.coerceAtMost(limit)
            }
            c == '@' -> {
                val start = i
                i++
                while (i < limit && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                addStyle(SpanStyle(color = AmberMetric), start, i)
            }
            c.isDigit() -> {
                val start = i
                while (i < limit && (text[i].isLetterOrDigit() || text[i] == '.' || text[i] == '_')) i++
                addStyle(SpanStyle(color = AmberMetric), start, i)
            }
            c.isLetter() || c == '_' -> {
                val start = i
                while (i < limit && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                val word = text.substring(start, i)
                when {
                    word in KOTLIN_KEYWORDS ->
                        addStyle(SpanStyle(color = VioletAccent, fontWeight = FontWeight.SemiBold), start, i)
                    word.first().isUpperCase() ->
                        addStyle(SpanStyle(color = CyanElectric), start, i)
                }
            }
            else -> i++
        }
    }
}

private fun AnnotatedString.Builder.highlightSql(text: String, limit: Int) {
    var i = 0
    while (i < limit) {
        val c = text[i]
        when {
            c == '-' && i + 1 < limit && text[i + 1] == '-' -> {
                val end = text.indexOf('\n', i).let { if (it == -1 || it > limit) limit else it }
                addStyle(SpanStyle(color = TextMuted, fontStyle = FontStyle.Italic), i, end)
                i = end
            }
            c == '\'' || c == '"' -> {
                val quote = c
                var end = i + 1
                while (end < limit && text[end] != quote) end++
                if (end < limit) end++
                addStyle(SpanStyle(color = EmeraldTerminal), i, end)
                i = end
            }
            c.isDigit() -> {
                val start = i
                while (i < limit && (text[i].isDigit() || text[i] == '.')) i++
                addStyle(SpanStyle(color = AmberMetric), start, i)
            }
            c.isLetter() || c == '_' -> {
                val start = i
                while (i < limit && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                val word = text.substring(start, i).uppercase()
                if (word in SQL_KEYWORDS) {
                    addStyle(SpanStyle(color = CyanElectric, fontWeight = FontWeight.Bold), start, i)
                }
            }
            c in "=<>!*" -> {
                addStyle(SpanStyle(color = AmberMetric), i, i + 1)
                i++
            }
            else -> i++
        }
    }
}

private fun AnnotatedString.Builder.highlightRegex(text: String, limit: Int) {
    var i = 0
    while (i < limit) {
        val c = text[i]
        when {
            c == '\\' && i + 1 < limit -> {
                addStyle(SpanStyle(color = EmeraldTerminal, fontWeight = FontWeight.Bold), i, i + 2)
                i += 2
            }
            c == '[' -> {
                var end = i + 1
                while (end < limit && text[end] != ']') {
                    if (text[end] == '\\') end += 2 else end++
                }
                if (end < limit) end++
                addStyle(SpanStyle(color = AmberMetric, background = AmberDim.copy(alpha = 0.45f)), i, end.coerceAtMost(limit))
                i = end.coerceAtMost(limit)
            }
            c == '(' || c == ')' -> {
                addStyle(SpanStyle(color = CyanElectric, fontWeight = FontWeight.Bold), i, i + 1)
                i++
            }
            c == '*' || c == '+' || c == '?' || c == '{' || c == '}' -> {
                addStyle(SpanStyle(color = VioletAccent, fontWeight = FontWeight.Bold), i, i + 1)
                i++
            }
            c == '^' || c == '$' || c == '|' -> {
                addStyle(SpanStyle(color = CoralError, fontWeight = FontWeight.Bold), i, i + 1)
                i++
            }
            else -> i++
        }
    }
}

private fun AnnotatedString.Builder.highlightMarkdown(text: String, limit: Int) {
    var i = 0
    while (i < limit) {
        val lineStart = i
        val lineEnd = text.indexOf('\n', i).let { if (it == -1 || it > limit) limit else it }
        val line = text.substring(lineStart, lineEnd)
        val trimmed = line.trimStart()

        when {
            trimmed.startsWith("#") -> {
                addStyle(SpanStyle(color = CyanElectric, fontWeight = FontWeight.Bold), lineStart, lineEnd)
            }
            trimmed.startsWith("```") -> {
                addStyle(SpanStyle(color = VioletAccent, fontWeight = FontWeight.Bold), lineStart, lineEnd)
            }
            trimmed.startsWith("> ") -> {
                addStyle(SpanStyle(color = TextSecondary, fontStyle = FontStyle.Italic), lineStart, lineEnd)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                val bulletPos = line.indexOfFirst { it == '-' || it == '*' }
                if (bulletPos >= 0) {
                    addStyle(SpanStyle(color = CyanElectric, fontWeight = FontWeight.Bold), lineStart + bulletPos, lineStart + bulletPos + 1)
                }
            }
            trimmed.startsWith("|") -> {
                for (j in lineStart until lineEnd) {
                    if (text[j] == '|') {
                        addStyle(SpanStyle(color = CyanElectric), j, j + 1)
                    }
                }
            }
        }

        var k = lineStart
        while (k < lineEnd) {
            when {
                text[k] == '`' -> {
                    val close = text.indexOf('`', k + 1)
                    if (close in (k + 1) until lineEnd) {
                        addStyle(SpanStyle(color = EmeraldTerminal, background = SurfaceElevated), k, close + 1)
                        k = close + 1
                    } else k++
                }
                text.startsWith("**", k) -> {
                    val close = text.indexOf("**", k + 2)
                    if (close in (k + 2) until lineEnd) {
                        addStyle(SpanStyle(color = AmberMetric, fontWeight = FontWeight.Bold), k, close + 2)
                        k = close + 2
                    } else k++
                }
                else -> k++
            }
        }

        i = lineEnd + 1
    }
}
