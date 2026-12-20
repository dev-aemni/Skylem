package com.example.core

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxColors
import java.util.Locale

enum class CodeLanguage(
    val displayName: String,
    val showLineNumbersByDefault: Boolean,
    val extensions: Set<String>,
) {
    JAVA("Java", true, setOf("java")),
    KOTLIN("Kotlin", true, setOf("kt", "kts")),
    C("C", true, setOf("c")),
    CPP("C++", true, setOf("cpp", "cxx", "cc", "c++", "ccx")),
    C_HEADER("C/C++ Header", true, setOf("h", "hpp", "hxx", "hh", "h++")),
    CSHARP("C#", true, setOf("cs")),
    PYTHON("Python", true, setOf("py", "pyw", "pyi")),
    JAVASCRIPT("JavaScript", true, setOf("js", "mjs", "cjs", "jsx")),
    TYPESCRIPT("TypeScript", true, setOf("ts", "tsx", "mts", "cts")),
    HTML("HTML", true, setOf("html", "htm", "xhtml")),
    CSS("CSS", true, setOf("css", "scss", "sass", "less")),
    JSON("JSON", true, setOf("json", "jsonc", "geojson", "arb")),
    XML("XML", true, setOf("xml", "svg", "xaml", "plist", "csproj", "pom")),
    GO("Go", true, setOf("go")),
    RUST("Rust", true, setOf("rs")),
    SWIFT("Swift", true, setOf("swift")),
    DART("Dart", true, setOf("dart")),
    SCALA("Scala", true, setOf("scala", "sc")),
    RUBY("Ruby", true, setOf("rb", "rake", "gemspec")),
    PHP("PHP", true, setOf("php", "phtml")),
    SQL("SQL", true, setOf("sql")),
    SHELL("Shell", true, setOf("sh", "bash", "zsh", "fish")),
    YAML("YAML", true, setOf("yaml", "yml")),
    TOML("TOML", true, setOf("toml")),
    INI("Config / INI", true, setOf("ini", "cfg", "conf", "properties", "env")),
    GRADLE("Gradle", true, setOf("gradle")),
    MAKEFILE("Makefile / Docker", true, setOf("makefile", "dockerfile", "cmakelists.txt")),
    PLAIN("Plain Text", false, emptySet()),
}

object LanguageRegistry {

    private val extensionMap: Map<String, CodeLanguage> = buildMap {
        CodeLanguage.entries.forEach { lang ->
            lang.extensions.forEach { ext -> put(ext, lang) }
        }
    }

    fun detect(fileName: String): CodeLanguage {
        val ext = FormatUtils.fileExtension(fileName).lowercase(Locale.ROOT)
        return extensionMap[ext] ?: CodeLanguage.PLAIN
    }

    fun isKnownCodeOrStructuredExt(ext: String): Boolean {
        return extensionMap.containsKey(ext.lowercase(Locale.ROOT))
    }

    fun defaultLineNumbersForFile(fileName: String): Boolean {
        return detect(fileName).showLineNumbersByDefault
    }

    fun supportedLanguagesList(): List<CodeLanguage> =
        CodeLanguage.entries.filter { it != CodeLanguage.PLAIN }
}

/**
 * High-speed single-pass syntax highlighter that operates exclusively on the active
 * viewport window (+ 500 extra buffer chars), keeping frame times under 2ms even for 50MB+ files.
 */
object SyntaxHighlighter {

    private val styleKeyword = SpanStyle(color = SyntaxColors.Keyword, fontWeight = FontWeight.SemiBold)
    private val styleType = SpanStyle(color = SyntaxColors.Type, fontWeight = FontWeight.Medium)
    private val styleFunction = SpanStyle(color = SyntaxColors.Function)
    private val styleString = SpanStyle(color = SyntaxColors.StringLiteral)
    private val styleNumber = SpanStyle(color = SyntaxColors.Number)
    private val styleComment = SpanStyle(color = SyntaxColors.Comment, fontStyle = FontStyle.Italic)
    private val styleAnnotation = SpanStyle(color = SyntaxColors.Annotation)
    private val styleOperator = SpanStyle(color = SyntaxColors.Operator)
    private val styleTag = SpanStyle(color = SyntaxColors.Tag, fontWeight = FontWeight.SemiBold)
    private val styleAttr = SpanStyle(color = SyntaxColors.Attribute)
    private val styleJsonKey = SpanStyle(color = SyntaxColors.JsonKey, fontWeight = FontWeight.Medium)
    private val styleConstant = SpanStyle(color = SyntaxColors.Constant, fontWeight = FontWeight.Medium)
    private val styleSearchHit = SpanStyle(
        background = SyntaxColors.SearchHitBg,
        color = SyntaxColors.SearchHitFg,
        fontWeight = FontWeight.SemiBold,
    )
    private val styleSearchActive = SpanStyle(
        background = SyntaxColors.SearchActiveBg,
        color = SyntaxColors.SearchActiveFg,
        fontWeight = FontWeight.Bold,
    )

    private val cStyleKeywords = setOf(
        "if", "else", "for", "while", "do", "switch", "case", "default", "break", "continue",
        "return", "try", "catch", "finally", "throw", "throws", "new", "delete", "this", "super",
        "class", "struct", "interface", "enum", "extends", "implements", "public", "private",
        "protected", "internal", "static", "final", "const", "volatile", "synchronized",
        "abstract", "override", "virtual", "inline", "extern", "typedef", "using", "namespace",
        "package", "import", "export", "include", "define", "sizeof", "template", "typename",
        "operator", "noexcept", "constexpr", "explicit", "friend", "mutable", "register",
        "fun", "val", "var", "object", "companion", "data", "sealed", "open", "suspend",
        "when", "is", "in", "as", "by", "init", "lateinit", "reified", "where", "out",
        "func", "defer", "go", "chan", "select", "range", "fallthrough", "map",
        "fn", "let", "mut", "pub", "impl", "trait", "mod", "match", "loop", "unsafe", "ref",
        "async", "await", "yield", "from", "function", "typeof", "instanceof", "void",
        "with", "debugger", "readonly", "declare", "type", "keyof", "infer", "satisfies",
        "guard", "protocol", "extension", "associatedtype", "fileprivate", "inout",
        "echo", "foreach", "elseif", "endif", "endforeach", "require", "require_once",
    )

    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "break", "continue", "return",
        "yield", "import", "from", "as", "try", "except", "finally", "raise", "with", "pass",
        "lambda", "global", "nonlocal", "assert", "del", "and", "or", "not", "in", "is",
        "async", "await", "match", "case", "self", "cls",
    )

    private val rubyKeywords = setOf(
        "def", "end", "class", "module", "if", "elsif", "else", "unless", "case", "when",
        "while", "until", "for", "do", "begin", "rescue", "ensure", "raise", "return",
        "yield", "break", "next", "require", "include", "extend", "attr_accessor",
        "attr_reader", "attr_writer", "self", "super", "and", "or", "not", "then",
    )

    private val shellKeywords = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case",
        "esac", "in", "function", "return", "exit", "export", "local", "readonly", "unset",
        "echo", "printf", "cd", "ls", "grep", "awk", "sed", "cat", "chmod", "chown", "mkdir",
        "rm", "cp", "mv", "find", "source", "set", "shift", "trap",
    )

    private val sqlKeywords = setOf(
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
        "create", "table", "drop", "alter", "index", "view", "join", "inner", "left", "right",
        "full", "outer", "cross", "on", "as", "and", "or", "not", "in", "is", "null", "like",
        "between", "exists", "group", "by", "having", "order", "asc", "desc", "limit", "offset",
        "distinct", "union", "all", "case", "when", "then", "else", "end", "primary", "key",
        "foreign", "references", "unique", "constraint", "default", "begin", "commit",
        "rollback", "transaction", "count", "sum", "avg", "min", "max", "coalesce",
    )

    private val constants = setOf(
        "true", "false", "null", "nullptr", "nil", "none", "undefined", "nan", "infinity",
        "True", "False", "None", "NULL", "TRUE", "FALSE",
    )

    private val builtinTypes = setOf(
        "int", "long", "short", "byte", "char", "float", "double", "boolean", "bool",
        "void", "auto", "signed", "unsigned", "size_t", "uint8_t", "uint16_t", "uint32_t",
        "uint64_t", "int8_t", "int16_t", "int32_t", "int64_t", "string", "str", "dict",
        "list", "tuple", "set", "bytes", "any", "never", "unknown", "number", "bigint",
        "symbol", "i8", "i16", "i32", "i64", "u8", "u16", "u32", "u64", "f32", "f64",
        "String", "Int", "Long", "Double", "Float", "Boolean", "Char", "Byte", "Unit",
        "Any", "Nothing", "List", "MutableList", "Map", "MutableMap", "Set", "Array",
        "Object", "Integer", "Number", "Promise", "ArrayBuffer", "Vector", "Option", "Result",
        "varchar", "text", "integer", "bigint", "decimal", "timestamp", "date", "blob",
    )

    fun highlight(
        text: String,
        language: CodeLanguage,
        searchQuery: String = "",
        searchCaseSensitive: Boolean = false,
        activeMatchRange: IntRange? = null,
    ): AnnotatedString {
        val builder = AnnotatedString.Builder(text)

        when (language) {
            CodeLanguage.PLAIN -> { /* keep plain crisp ink */ }
            CodeLanguage.HTML, CodeLanguage.XML -> highlightMarkup(text, builder)
            CodeLanguage.CSS -> highlightCss(text, builder)
            CodeLanguage.JSON -> highlightJson(text, builder)
            CodeLanguage.YAML, CodeLanguage.TOML, CodeLanguage.INI, CodeLanguage.MAKEFILE ->
                highlightConfig(text, builder)
            CodeLanguage.SQL -> highlightCodeGeneric(
                text = text,
                builder = builder,
                keywords = sqlKeywords,
                hashComments = false,
                dashComments = true,
                slashComments = true,
                caseInsensitiveKeywords = true,
            )
            CodeLanguage.PYTHON -> highlightCodeGeneric(
                text = text,
                builder = builder,
                keywords = pythonKeywords,
                hashComments = true,
                dashComments = false,
                slashComments = false,
                tripleQuotes = true,
            )
            CodeLanguage.RUBY -> highlightCodeGeneric(
                text = text,
                builder = builder,
                keywords = rubyKeywords,
                hashComments = true,
                dashComments = false,
                slashComments = false,
            )
            CodeLanguage.SHELL -> highlightCodeGeneric(
                text = text,
                builder = builder,
                keywords = shellKeywords,
                hashComments = true,
                dashComments = false,
                slashComments = false,
            )
            else -> highlightCodeGeneric(
                text = text,
                builder = builder,
                keywords = cStyleKeywords,
                hashComments = language == CodeLanguage.C || language == CodeLanguage.CPP ||
                    language == CodeLanguage.C_HEADER || language == CodeLanguage.PHP,
                dashComments = false,
                slashComments = true,
                preprocessorHash = language == CodeLanguage.C || language == CodeLanguage.CPP ||
                    language == CodeLanguage.C_HEADER,
                dollarVars = language == CodeLanguage.PHP,
            )
        }

        // Overlay search highlights cleanly on top of syntax spans
        if (searchQuery.isNotEmpty()) {
            val haystack = if (searchCaseSensitive) text else text.lowercase(Locale.ROOT)
            val needle = if (searchCaseSensitive) searchQuery else searchQuery.lowercase(Locale.ROOT)
            var index = 0
            while (index <= haystack.length - needle.length) {
                val found = haystack.indexOf(needle, startIndex = index)
                if (found < 0) break
                val end = found + needle.length
                val isActive = activeMatchRange != null && found == activeMatchRange.first
                builder.addStyle(
                    style = if (isActive) styleSearchActive else styleSearchHit,
                    start = found,
                    end = end,
                )
                index = found + needle.length.coerceAtLeast(1)
            }
        }

        return builder.toAnnotatedString()
    }

    private fun highlightCodeGeneric(
        text: String,
        builder: AnnotatedString.Builder,
        keywords: Set<String>,
        hashComments: Boolean,
        dashComments: Boolean,
        slashComments: Boolean,
        tripleQuotes: Boolean = false,
        preprocessorHash: Boolean = false,
        dollarVars: Boolean = false,
        caseInsensitiveKeywords: Boolean = false,
    ) {
        val len = text.length
        var i = 0
        while (i < len) {
            val c = text[i]

            // Slash line comment //
            if (slashComments && c == '/' && i + 1 < len && text[i + 1] == '/') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }

            // Block comment /* ... */
            if (slashComments && c == '/' && i + 1 < len && text[i + 1] == '*') {
                val close = text.indexOf("*/", i + 2)
                val end = if (close < 0) len else (close + 2)
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }

            // SQL -- comment
            if (dashComments && c == '-' && i + 1 < len && text[i + 1] == '-') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }

            // C/C++ preprocessor directive (#include, #define, etc.)
            if (preprocessorHash && c == '#') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(styleAnnotation, i, end)
                i = end
                continue
            }

            // # comment (Python, Ruby, Shell, PHP)
            if (hashComments && c == '#') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }

            // Triple-quoted strings (Python)
            if (tripleQuotes && (c == '"' || c == '\'') && i + 2 < len &&
                text[i + 1] == c && text[i + 2] == c
            ) {
                val delim = "$c$c$c"
                val close = text.indexOf(delim, i + 3)
                val end = if (close < 0) len else (close + 3)
                builder.addStyle(styleString, i, end)
                i = end
                continue
            }

            // Single/double/backtick strings
            if (c == '"' || c == '\'' || c == '`') {
                val start = i
                i++
                while (i < len) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (ch == c) {
                        i++
                        break
                    }
                    if (ch == '\n' && c != '`') break
                    i++
                }
                builder.addStyle(styleString, start, i)
                continue
            }

            // Annotations / Decorators @Something
            if (c == '@' && i + 1 < len && (text[i + 1].isLetter() || text[i + 1] == '_')) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                builder.addStyle(styleAnnotation, start, i)
                continue
            }

            // PHP / shell $variable
            if (dollarVars && c == '$' && i + 1 < len && (text[i + 1].isLetter() || text[i + 1] == '_')) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                builder.addStyle(styleConstant, start, i)
                continue
            }

            // Numbers (hex, binary, float, int)
            if (c.isDigit()) {
                val start = i
                if (c == '0' && i + 1 < len && (text[i + 1] == 'x' || text[i + 1] == 'X' || text[i + 1] == 'b' || text[i + 1] == 'B')) {
                    i += 2
                    while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                } else {
                    while (i < len && (text[i].isDigit() || text[i] == '.' || text[i] == '_' ||
                            text[i] == 'e' || text[i] == 'E' || text[i] == 'f' || text[i] == 'L')
                    ) {
                        i++
                    }
                }
                builder.addStyle(styleNumber, start, i)
                continue
            }

            // Identifiers
            if (c.isLetter() || c == '_') {
                val start = i
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                val word = text.substring(start, i)
                val lookup = if (caseInsensitiveKeywords) word.lowercase(Locale.ROOT) else word

                val nextNonSpace = skipInlineSpaces(text, i)
                when {
                    lookup in keywords -> builder.addStyle(styleKeyword, start, i)
                    word in constants || lookup in constants -> builder.addStyle(styleConstant, start, i)
                    word in builtinTypes || lookup in builtinTypes -> builder.addStyle(styleType, start, i)
                    nextNonSpace < len && text[nextNonSpace] == '(' ->
                        builder.addStyle(styleFunction, start, i)
                    word.length > 1 && word[0].isUpperCase() && word.any { it.isLowerCase() } ->
                        builder.addStyle(styleType, start, i)
                }
                continue
            }

            // Notable operators
            if (c in "{}[]()<>:=+-*/%&|!?^~") {
                builder.addStyle(styleOperator, i, i + 1)
            }
            i++
        }
    }

    private fun highlightJson(text: String, builder: AnnotatedString.Builder) {
        val len = text.length
        var i = 0
        while (i < len) {
            val c = text[i]
            if (c == '/' && i + 1 < len && text[i + 1] == '/') {
                val end = text.indexOf('\n', i).let { if (it < 0) len else it }
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }
            if (c == '"') {
                val start = i
                i++
                while (i < len) {
                    if (text[i] == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (text[i] == '"') {
                        i++
                        break
                    }
                    i++
                }
                val after = skipInlineSpaces(text, i)
                val isKey = after < len && text[after] == ':'
                builder.addStyle(if (isKey) styleJsonKey else styleString, start, i)
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < len && text[i + 1].isDigit())) {
                val start = i
                i++
                while (i < len && (text[i].isDigit() || text[i] in ".eE+-")) i++
                builder.addStyle(styleNumber, start, i)
                continue
            }
            if (c.isLetter()) {
                val start = i
                while (i < len && text[i].isLetter()) i++
                val word = text.substring(start, i)
                if (word in constants) builder.addStyle(styleConstant, start, i)
                continue
            }
            if (c in "{}[]:,") {
                builder.addStyle(styleOperator, i, i + 1)
            }
            i++
        }
    }

    private fun highlightMarkup(text: String, builder: AnnotatedString.Builder) {
        val len = text.length
        var i = 0
        while (i < len) {
            if (text.startsWith("<!--", i)) {
                val close = text.indexOf("-->", i + 4)
                val end = if (close < 0) len else close + 3
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }
            if (text[i] == '<') {
                val tagClose = text.indexOf('>', i + 1)
                val end = if (tagClose < 0) len else tagClose + 1
                var j = i + 1
                // Highlight < or </
                builder.addStyle(styleOperator, i, (i + if (j < len && (text[j] == '/' || text[j] == '!' || text[j] == '?')) 2 else 1).coerceAtMost(end))
                if (j < end && (text[j] == '/' || text[j] == '!' || text[j] == '?')) j++
                // Tag name
                val nameStart = j
                while (j < end && (text[j].isLetterOrDigit() || text[j] in ":_-")) j++
                if (j > nameStart) builder.addStyle(styleTag, nameStart, j)

                // Attributes inside tag
                while (j < end) {
                    val ch = text[j]
                    if (ch == '"' || ch == '\'') {
                        val s = j
                        j++
                        while (j < end && text[j] != ch) j++
                        if (j < end) j++
                        builder.addStyle(styleString, s, j)
                    } else if (ch.isLetter() || ch == '_' || ch == ':' || ch == '-') {
                        val aStart = j
                        while (j < end && (text[j].isLetterOrDigit() || text[j] in "_:-.")) j++
                        builder.addStyle(styleAttr, aStart, j)
                    } else {
                        if (ch == '>' || ch == '/' || ch == '=') {
                            builder.addStyle(styleOperator, j, j + 1)
                        }
                        j++
                    }
                }
                i = end
                continue
            }
            if (text[i] == '&') {
                val semi = text.indexOf(';', i + 1)
                if (semi in (i + 2)..(i + 10)) {
                    builder.addStyle(styleConstant, i, semi + 1)
                    i = semi + 1
                    continue
                }
            }
            i++
        }
    }

    private fun highlightCss(text: String, builder: AnnotatedString.Builder) {
        val len = text.length
        var i = 0
        var inBlock = false
        while (i < len) {
            val c = text[i]
            if (c == '/' && i + 1 < len && text[i + 1] == '*') {
                val close = text.indexOf("*/", i + 2)
                val end = if (close < 0) len else close + 2
                builder.addStyle(styleComment, i, end)
                i = end
                continue
            }
            if (c == '{') {
                inBlock = true
                builder.addStyle(styleOperator, i, i + 1)
                i++
                continue
            }
            if (c == '}') {
                inBlock = false
                builder.addStyle(styleOperator, i, i + 1)
                i++
                continue
            }
            if (c == '@' && !inBlock) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '-')) i++
                builder.addStyle(styleAnnotation, start, i)
                continue
            }
            if (c == '"' || c == '\'') {
                val start = i
                i++
                while (i < len && text[i] != c && text[i] != '\n') i++
                if (i < len && text[i] == c) i++
                builder.addStyle(styleString, start, i)
                continue
            }
            if (inBlock && c == '#' && i + 1 < len && text[i + 1].isLetterOrDigit()) {
                val start = i
                i++
                while (i < len && text[i].isLetterOrDigit()) i++
                builder.addStyle(styleConstant, start, i)
                continue
            }
            if (inBlock && c.isDigit()) {
                val start = i
                while (i < len && (text[i].isDigit() || text[i] == '.' || text[i].isLetter() || text[i] == '%')) i++
                builder.addStyle(styleNumber, start, i)
                continue
            }
            if (c.isLetter() || c == '-' || (!inBlock && (c == '.' || c == '#'))) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] in "-_")) i++
                val after = skipInlineSpaces(text, i)
                if (inBlock && after < len && text[after] == ':') {
                    builder.addStyle(styleJsonKey, start, i)
                } else if (!inBlock) {
                    builder.addStyle(styleTag, start, i)
                }
                continue
            }
            i++
        }
    }

    private fun highlightConfig(text: String, builder: AnnotatedString.Builder) {
        val len = text.length
        var i = 0
        while (i < len) {
            val lineEnd = text.indexOf('\n', i).let { if (it < 0) len else it }
            val trimmedStart = skipInlineSpaces(text, i, lineEnd)
            if (trimmedStart < lineEnd) {
                val first = text[trimmedStart]
                if (first == '#' || first == ';') {
                    builder.addStyle(styleComment, trimmedStart, lineEnd)
                } else if (first == '[') {
                    builder.addStyle(styleAnnotation, trimmedStart, lineEnd)
                } else {
                    val eqIdx = text.indexOf('=', trimmedStart).takeIf { it in trimmedStart until lineEnd }
                    val colonIdx = text.indexOf(':', trimmedStart).takeIf { it in trimmedStart until lineEnd }
                    val sepIdx = listOfNotNull(eqIdx, colonIdx).minOrNull()
                    if (sepIdx != null) {
                        builder.addStyle(styleJsonKey, trimmedStart, sepIdx)
                        builder.addStyle(styleOperator, sepIdx, sepIdx + 1)
                        val valStart = skipInlineSpaces(text, sepIdx + 1, lineEnd)
                        if (valStart < lineEnd) {
                            val valText = text.substring(valStart, lineEnd).trim()
                            when {
                                valText.startsWith("\"") || valText.startsWith("'") ->
                                    builder.addStyle(styleString, valStart, lineEnd)
                                valText.lowercase(Locale.ROOT) in setOf("true", "false", "null", "yes", "no") ->
                                    builder.addStyle(styleConstant, valStart, lineEnd)
                                valText.toDoubleOrNull() != null ->
                                    builder.addStyle(styleNumber, valStart, lineEnd)
                            }
                        }
                    }
                }
            }
            i = if (lineEnd < len) lineEnd + 1 else len
        }
    }

    private fun skipInlineSpaces(text: String, start: Int, limit: Int = text.length): Int {
        var i = start
        while (i < limit && (text[i] == ' ' || text[i] == '\t')) i++
        return i
    }
}
