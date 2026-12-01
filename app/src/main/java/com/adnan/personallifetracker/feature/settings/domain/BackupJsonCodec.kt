package com.adnan.personallifetracker.feature.settings.domain

sealed interface BackupCodecResult {
    data class Success(val payload: BackupPayload) : BackupCodecResult
    data class Failure(val reason: String) : BackupCodecResult
}

/**
 * Pure Kotlin JSON encoder and strict recursive-descent parser for [BackupPayload].
 *
 * Uses zero external serialization dependencies and zero `org.json` Android stub classes,
 * so full round-trip encoding, malformed-JSON rejection, and schema validation run identically
 * in JVM unit tests and on Android devices. Never echoes raw user text into error messages.
 */
object BackupJsonCodec {

    /** Maximum accepted backup file size in bytes (16 MiB) to prevent out-of-memory reads. */
    const val MAX_BACKUP_BYTES: Int = 16 * 1024 * 1024

    fun encode(payload: BackupPayload): String {
        val sb = StringBuilder(4096)
        sb.append("{\n")
        sb.append("  \"formatId\": "); appendJsonString(sb, payload.formatId); sb.append(",\n")
        sb.append("  \"backupFormatVersion\": ").append(payload.backupFormatVersion).append(",\n")
        sb.append("  \"roomSchemaVersion\": ").append(payload.roomSchemaVersion).append(",\n")
        sb.append("  \"appVersionName\": "); appendJsonString(sb, payload.appVersionName); sb.append(",\n")
        sb.append("  \"exportedAtEpochMillis\": ").append(payload.exportedAtEpochMillis).append(",\n")

        sb.append("  \"categories\": [")
        payload.categories.forEachIndexed { idx, c ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"id\":"); appendJsonString(sb, c.id)
            sb.append(",\"name\":"); appendJsonString(sb, c.name)
            sb.append(",\"activeName\":"); appendNullableString(sb, c.activeName)
            sb.append(",\"createdAt\":").append(c.createdAt)
            sb.append(",\"updatedAt\":").append(c.updatedAt)
            sb.append(",\"archivedAt\":"); appendNullableLong(sb, c.archivedAt)
            sb.append("}")
        }
        if (payload.categories.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"tasks\": [")
        payload.tasks.forEachIndexed { idx, t ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"id\":"); appendJsonString(sb, t.id)
            sb.append(",\"title\":"); appendJsonString(sb, t.title)
            sb.append(",\"notes\":"); appendNullableString(sb, t.notes)
            sb.append(",\"categoryId\":"); appendNullableString(sb, t.categoryId)
            sb.append(",\"date\":"); appendJsonString(sb, t.date)
            sb.append(",\"startAt\":"); appendNullableLong(sb, t.startAt)
            sb.append(",\"deadlineAt\":"); appendNullableLong(sb, t.deadlineAt)
            sb.append(",\"priority\":"); appendJsonString(sb, t.priority)
            sb.append(",\"estimatedDurationMinutes\":"); appendNullableInt(sb, t.estimatedDurationMinutes)
            sb.append(",\"status\":"); appendJsonString(sb, t.status)
            sb.append(",\"completionTiming\":"); appendNullableString(sb, t.completionTiming)
            sb.append(",\"completedAt\":"); appendNullableLong(sb, t.completedAt)
            sb.append(",\"createdAt\":").append(t.createdAt)
            sb.append(",\"updatedAt\":").append(t.updatedAt)
            sb.append(",\"deletedAt\":"); appendNullableLong(sb, t.deletedAt)
            sb.append("}")
        }
        if (payload.tasks.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"habits\": [")
        payload.habits.forEachIndexed { idx, h ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"id\":"); appendJsonString(sb, h.id)
            sb.append(",\"name\":"); appendJsonString(sb, h.name)
            sb.append(",\"notes\":"); appendNullableString(sb, h.notes)
            sb.append(",\"frequency\":"); appendJsonString(sb, h.frequency)
            sb.append(",\"targetPerWeek\":").append(h.targetPerWeek)
            sb.append(",\"expectedTime\":"); appendNullableString(sb, h.expectedTime)
            sb.append(",\"reminderEnabled\":").append(h.reminderEnabled)
            sb.append(",\"createdAt\":").append(h.createdAt)
            sb.append(",\"updatedAt\":").append(h.updatedAt)
            sb.append(",\"archivedAt\":"); appendNullableLong(sb, h.archivedAt)
            sb.append("}")
        }
        if (payload.habits.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"habitCompletions\": [")
        payload.habitCompletions.forEachIndexed { idx, hc ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"habitId\":"); appendJsonString(sb, hc.habitId)
            sb.append(",\"date\":"); appendJsonString(sb, hc.date)
            sb.append(",\"completedAt\":").append(hc.completedAt)
            sb.append("}")
        }
        if (payload.habitCompletions.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"goals\": [")
        payload.goals.forEachIndexed { idx, g ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"id\":"); appendJsonString(sb, g.id)
            sb.append(",\"title\":"); appendJsonString(sb, g.title)
            sb.append(",\"notes\":"); appendNullableString(sb, g.notes)
            sb.append(",\"progress\":").append(g.progress)
            sb.append(",\"status\":"); appendJsonString(sb, g.status)
            sb.append(",\"targetDate\":"); appendNullableString(sb, g.targetDate)
            sb.append(",\"createdAt\":").append(g.createdAt)
            sb.append(",\"updatedAt\":").append(g.updatedAt)
            sb.append(",\"completedAt\":"); appendNullableLong(sb, g.completedAt)
            sb.append(",\"archivedAt\":"); appendNullableLong(sb, g.archivedAt)
            sb.append("}")
        }
        if (payload.goals.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"reminders\": [")
        payload.reminders.forEachIndexed { idx, r ->
            if (idx > 0) sb.append(",")
            sb.append("\n    {")
            sb.append("\"id\":"); appendJsonString(sb, r.id)
            sb.append(",\"targetType\":"); appendJsonString(sb, r.targetType)
            sb.append(",\"targetId\":"); appendJsonString(sb, r.targetId)
            sb.append(",\"enabled\":").append(r.enabled)
            sb.append(",\"scheduledDate\":"); appendJsonString(sb, r.scheduledDate)
            sb.append(",\"scheduledTime\":"); appendJsonString(sb, r.scheduledTime)
            sb.append(",\"repeatRule\":"); appendJsonString(sb, r.repeatRule)
            sb.append(",\"createdAt\":").append(r.createdAt)
            sb.append(",\"updatedAt\":").append(r.updatedAt)
            sb.append(",\"lastFiredAt\":"); appendNullableLong(sb, r.lastFiredAt)
            sb.append("}")
        }
        if (payload.reminders.isNotEmpty()) sb.append("\n  ")
        sb.append("]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun decodeAndValidate(rawJson: String): BackupCodecResult {
        if (rawJson.isBlank()) {
            return BackupCodecResult.Failure("Selected backup file is empty.")
        }
        val parsedRoot = try {
            val parser = SimpleJsonParser(rawJson)
            val value = parser.parseRoot()
            value as? JsonObj
                ?: return BackupCodecResult.Failure("Backup file root must be a JSON object.")
        } catch (e: JsonSyntaxException) {
            return BackupCodecResult.Failure(e.safeReason)
        }

        val payload = try {
            extractPayload(parsedRoot)
        } catch (e: JsonSchemaException) {
            return BackupCodecResult.Failure(e.safeReason)
        }

        return when (val validation = BackupValidator.validate(payload)) {
            is BackupValidationResult.Valid -> BackupCodecResult.Success(validation.payload)
            is BackupValidationResult.Invalid -> BackupCodecResult.Failure(validation.reason)
        }
    }

    private fun extractPayload(root: JsonObj): BackupPayload {
        val formatId = root.requireString("formatId")
        val backupFormatVersion = root.requireInt("backupFormatVersion")
        val roomSchemaVersion = root.requireInt("roomSchemaVersion")
        val appVersionName = root.optionalString("appVersionName") ?: "unknown"
        val exportedAt = root.requireLong("exportedAtEpochMillis")

        val categories = root.optionalArray("categories").map { node ->
            val obj = node.asObj("categories")
            BackupCategoryRecord(
                id = obj.requireString("id"),
                name = obj.requireString("name"),
                activeName = obj.optionalString("activeName"),
                createdAt = obj.requireLong("createdAt"),
                updatedAt = obj.requireLong("updatedAt"),
                archivedAt = obj.optionalLong("archivedAt"),
            )
        }

        val tasks = root.optionalArray("tasks").map { node ->
            val obj = node.asObj("tasks")
            BackupTaskRecord(
                id = obj.requireString("id"),
                title = obj.requireString("title"),
                notes = obj.optionalString("notes"),
                categoryId = obj.optionalString("categoryId"),
                date = obj.requireString("date"),
                startAt = obj.optionalLong("startAt"),
                deadlineAt = obj.optionalLong("deadlineAt"),
                priority = obj.requireString("priority"),
                estimatedDurationMinutes = obj.optionalInt("estimatedDurationMinutes"),
                status = obj.requireString("status"),
                completionTiming = obj.optionalString("completionTiming"),
                completedAt = obj.optionalLong("completedAt"),
                createdAt = obj.requireLong("createdAt"),
                updatedAt = obj.requireLong("updatedAt"),
                deletedAt = obj.optionalLong("deletedAt"),
            )
        }

        val habits = root.optionalArray("habits").map { node ->
            val obj = node.asObj("habits")
            BackupHabitRecord(
                id = obj.requireString("id"),
                name = obj.requireString("name"),
                notes = obj.optionalString("notes"),
                frequency = obj.requireString("frequency"),
                targetPerWeek = obj.requireInt("targetPerWeek"),
                expectedTime = obj.optionalString("expectedTime"),
                reminderEnabled = obj.requireBoolean("reminderEnabled"),
                createdAt = obj.requireLong("createdAt"),
                updatedAt = obj.requireLong("updatedAt"),
                archivedAt = obj.optionalLong("archivedAt"),
            )
        }

        val completions = root.optionalArray("habitCompletions").map { node ->
            val obj = node.asObj("habitCompletions")
            BackupHabitCompletionRecord(
                habitId = obj.requireString("habitId"),
                date = obj.requireString("date"),
                completedAt = obj.requireLong("completedAt"),
            )
        }

        val goals = root.optionalArray("goals").map { node ->
            val obj = node.asObj("goals")
            BackupGoalRecord(
                id = obj.requireString("id"),
                title = obj.requireString("title"),
                notes = obj.optionalString("notes"),
                progress = obj.requireInt("progress"),
                status = obj.requireString("status"),
                targetDate = obj.optionalString("targetDate"),
                createdAt = obj.requireLong("createdAt"),
                updatedAt = obj.requireLong("updatedAt"),
                completedAt = obj.optionalLong("completedAt"),
                archivedAt = obj.optionalLong("archivedAt"),
            )
        }

        val reminders = root.optionalArray("reminders").map { node ->
            val obj = node.asObj("reminders")
            BackupReminderRecord(
                id = obj.requireString("id"),
                targetType = obj.requireString("targetType"),
                targetId = obj.requireString("targetId"),
                enabled = obj.requireBoolean("enabled"),
                scheduledDate = obj.requireString("scheduledDate"),
                scheduledTime = obj.requireString("scheduledTime"),
                repeatRule = obj.requireString("repeatRule"),
                createdAt = obj.requireLong("createdAt"),
                updatedAt = obj.requireLong("updatedAt"),
                lastFiredAt = obj.optionalLong("lastFiredAt"),
            )
        }

        return BackupPayload(
            formatId = formatId,
            backupFormatVersion = backupFormatVersion,
            roomSchemaVersion = roomSchemaVersion,
            appVersionName = appVersionName,
            exportedAtEpochMillis = exportedAt,
            categories = categories,
            tasks = tasks,
            habits = habits,
            habitCompletions = completions,
            goals = goals,
            reminders = reminders,
        )
    }

    // ── JSON String Escaping ────────────────────────────────────────────────

    private fun appendNullableString(sb: StringBuilder, value: String?) {
        if (value == null) sb.append("null") else appendJsonString(sb, value)
    }

    private fun appendNullableLong(sb: StringBuilder, value: Long?) {
        if (value == null) sb.append("null") else sb.append(value)
    }

    private fun appendNullableInt(sb: StringBuilder, value: Int?) {
        if (value == null) sb.append("null") else sb.append(value)
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    // ── Strict Minimal JSON AST & Parser ────────────────────────────────────

    private sealed interface JsonVal
    private data object JsonNull : JsonVal
    private data class JsonBool(val value: Boolean) : JsonVal
    private data class JsonNum(val raw: String) : JsonVal
    private data class JsonStr(val value: String) : JsonVal
    private data class JsonArr(val items: List<JsonVal>) : JsonVal
    private data class JsonObj(val fields: Map<String, JsonVal>) : JsonVal

    private class JsonSyntaxException(val safeReason: String) : Exception(safeReason)
    private class JsonSchemaException(val safeReason: String) : Exception(safeReason)

    private fun JsonVal.asObj(section: String): JsonObj =
        this as? JsonObj ?: throw JsonSchemaException("Invalid entry in '$section': expected object.")

    private fun JsonObj.requireString(key: String): String {
        val v = fields[key] ?: throw JsonSchemaException("Missing required field '$key'.")
        return (v as? JsonStr)?.value
            ?: throw JsonSchemaException("Field '$key' must be a string.")
    }

    private fun JsonObj.optionalString(key: String): String? {
        val v = fields[key] ?: return null
        if (v is JsonNull) return null
        return (v as? JsonStr)?.value
            ?: throw JsonSchemaException("Field '$key' must be a string or null.")
    }

    private fun JsonObj.requireLong(key: String): Long {
        val v = fields[key] ?: throw JsonSchemaException("Missing required field '$key'.")
        val raw = (v as? JsonNum)?.raw
            ?: throw JsonSchemaException("Field '$key' must be an integer.")
        return raw.toLongOrNull()
            ?: throw JsonSchemaException("Field '$key' is out of integer range.")
    }

    private fun JsonObj.optionalLong(key: String): Long? {
        val v = fields[key] ?: return null
        if (v is JsonNull) return null
        val raw = (v as? JsonNum)?.raw
            ?: throw JsonSchemaException("Field '$key' must be an integer or null.")
        return raw.toLongOrNull()
            ?: throw JsonSchemaException("Field '$key' is out of integer range.")
    }

    private fun JsonObj.requireInt(key: String): Int {
        val v = fields[key] ?: throw JsonSchemaException("Missing required field '$key'.")
        val raw = (v as? JsonNum)?.raw
            ?: throw JsonSchemaException("Field '$key' must be an integer.")
        return raw.toIntOrNull()
            ?: throw JsonSchemaException("Field '$key' is out of integer range.")
    }

    private fun JsonObj.optionalInt(key: String): Int? {
        val v = fields[key] ?: return null
        if (v is JsonNull) return null
        val raw = (v as? JsonNum)?.raw
            ?: throw JsonSchemaException("Field '$key' must be an integer or null.")
        return raw.toIntOrNull()
            ?: throw JsonSchemaException("Field '$key' is out of integer range.")
    }

    private fun JsonObj.requireBoolean(key: String): Boolean {
        val v = fields[key] ?: throw JsonSchemaException("Missing required field '$key'.")
        return (v as? JsonBool)?.value
            ?: throw JsonSchemaException("Field '$key' must be a boolean.")
    }

    private fun JsonObj.optionalArray(key: String): List<JsonVal> {
        val v = fields[key] ?: return emptyList()
        if (v is JsonNull) return emptyList()
        return (v as? JsonArr)?.items
            ?: throw JsonSchemaException("Field '$key' must be an array.")
    }

    private class SimpleJsonParser(private val src: String) {
        private var pos: Int = 0
        private var depth: Int = 0

        fun parseRoot(): JsonVal {
            // Strip optional UTF-8 BOM
            if (pos < src.length && src[pos] == '\uFEFF') pos++
            skipWhitespace()
            val root = parseValue()
            skipWhitespace()
            if (pos != src.length) {
                throw JsonSyntaxException("Malformed JSON backup file (unexpected trailing data).")
            }
            return root
        }

        private fun parseValue(): JsonVal {
            skipWhitespace()
            if (pos >= src.length) {
                throw JsonSyntaxException("Malformed JSON backup file (unexpected end of file).")
            }
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonStr(parseString())
                't' -> {
                    expectLiteral("true")
                    JsonBool(true)
                }
                'f' -> {
                    expectLiteral("false")
                    JsonBool(false)
                }
                'n' -> {
                    expectLiteral("null")
                    JsonNull
                }
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonSyntaxException("Malformed JSON backup file (unexpected token).")
            }
        }

        private fun parseObject(): JsonObj {
            enterDepth()
            pos++ // consume '{'
            skipWhitespace()
            val map = LinkedHashMap<String, JsonVal>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                exitDepth()
                return JsonObj(map)
            }
            while (true) {
                skipWhitespace()
                if (pos >= src.length || src[pos] != '"') {
                    throw JsonSyntaxException("Malformed JSON backup file (expected object key).")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') {
                    throw JsonSyntaxException("Malformed JSON backup file (expected ':').")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos >= src.length) {
                    throw JsonSyntaxException("Malformed JSON backup file (unclosed object).")
                }
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        exitDepth()
                        return JsonObj(map)
                    }
                    else -> throw JsonSyntaxException("Malformed JSON backup file (expected ',' or '}').")
                }
            }
        }

        private fun parseArray(): JsonArr {
            enterDepth()
            pos++ // consume '['
            skipWhitespace()
            val list = ArrayList<JsonVal>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                exitDepth()
                return JsonArr(list)
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= src.length) {
                    throw JsonSyntaxException("Malformed JSON backup file (unclosed array).")
                }
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        exitDepth()
                        return JsonArr(list)
                    }
                    else -> throw JsonSyntaxException("Malformed JSON backup file (expected ',' or ']').")
                }
            }
        }

        private fun parseString(): String {
            pos++ // consume opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (pos >= src.length) {
                            throw JsonSyntaxException("Malformed JSON backup file (incomplete escape).")
                        }
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw JsonSyntaxException("Malformed JSON backup file (invalid unicode escape).")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonSyntaxException("Malformed JSON backup file (invalid unicode escape).")
                                pos += 4
                                sb.append(code.toChar())
                            }
                            else -> throw JsonSyntaxException("Malformed JSON backup file (invalid escape sequence).")
                        }
                    }
                    ch.code < 0x20 -> {
                        throw JsonSyntaxException("Malformed JSON backup file (unescaped control character).")
                    }
                    else -> sb.append(ch)
                }
            }
            throw JsonSyntaxException("Malformed JSON backup file (unterminated string).")
        }

        private fun parseNumber(): JsonNum {
            val start = pos
            if (src[pos] == '-') pos++
            if (pos >= src.length || src[pos] !in '0'..'9') {
                throw JsonSyntaxException("Malformed JSON backup file (invalid number).")
            }
            if (src[pos] == '0') {
                pos++
            } else {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && src[pos] == '.') {
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonSyntaxException("Malformed JSON backup file (invalid decimal number).")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonSyntaxException("Malformed JSON backup file (invalid exponent).")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            return JsonNum(src.substring(start, pos))
        }

        private fun expectLiteral(literal: String) {
            if (!src.startsWith(literal, pos)) {
                throw JsonSyntaxException("Malformed JSON backup file (unexpected literal).")
            }
            pos += literal.length
        }

        private fun skipWhitespace() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        private fun enterDepth() {
            depth++
            if (depth > 16) {
                throw JsonSyntaxException("Backup file exceeds maximum allowed nesting depth.")
            }
        }

        private fun exitDepth() {
            depth--
        }
    }
}
