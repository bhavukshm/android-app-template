package com.example.template.core.ui.dynamic

/**
 * Local, Kotlin-driven UI schema: describe a screen as DATA, render it with `DynamicScreen`.
 *
 * Zero network/JSON dependency — schemas are built in Kotlin (see `uiSchema {}` DSL below), so they
 * are type-checked. If you later want server-driven UI, add `@Serializable` to these classes.
 *
 * Legacy mapping: similar in spirit to inflating different XML layouts at runtime, or a
 * RecyclerView with multiple view types — each [UiNode] subtype is a "view type".
 */
sealed interface UiNode {
    /** Stable unique id; used as the LazyColumn item key (like RecyclerView stable ids). */
    val id: String
}

/** Vertical scroller. At the root it becomes a `LazyColumn` (~RecyclerView vertical); nested -> Column. */
data class VerticalList(
    override val id: String,
    val children: List<UiNode>,
    val spacingDp: Int = 12,
) : UiNode

/** Horizontal scroller -> `LazyRow` (~RecyclerView with a horizontal LinearLayoutManager). */
data class HorizontalList(
    override val id: String,
    val children: List<UiNode>,
    val spacingDp: Int = 12,
    /** Fixed width for each child so cards line up in a carousel. */
    val itemWidthDp: Int = 200,
) : UiNode

/** Material card grouping children vertically (~CardView + LinearLayout). */
data class CardNode(
    override val id: String,
    val title: String? = null,
    val subtitle: String? = null,
    val children: List<UiNode> = emptyList(),
    /** If set, tapping the card fires this action id. */
    val actionId: String? = null,
) : UiNode

enum class TextStyleToken { HEADLINE, TITLE, BODY, CAPTION }

data class TextNode(
    override val id: String,
    val text: String,
    val style: TextStyleToken = TextStyleToken.BODY,
) : UiNode

enum class ButtonStyle { FILLED, OUTLINED, TEXT }

/**
 * Button that fires `onAction(actionId, formValues)`.
 * @param submitsForm when true, all inputs are validated first and the action only fires if valid.
 */
data class ButtonNode(
    override val id: String,
    val label: String,
    val actionId: String,
    val style: ButtonStyle = ButtonStyle.FILLED,
    val submitsForm: Boolean = false,
) : UiNode

/** On/off switch whose value is stored under [key] in the form state (~SwitchCompat). */
data class ToggleNode(
    override val id: String,
    val key: String,
    val label: String,
    val description: String? = null,
    val default: Boolean = false,
) : UiNode

enum class InputKind { TEXT, NUMBER, EMAIL, PASSWORD, URI }

/** Validated `OutlinedTextField` (~TextInputLayout + TextInputEditText with setError()). */
data class TextInputNode(
    override val id: String,
    val key: String,
    val label: String,
    val placeholder: String = "",
    val kind: InputKind = InputKind.TEXT,
    val validators: List<Validator> = emptyList(),
    val default: String = "",
) : UiNode

data class SpacerNode(override val id: String, val heightDp: Int = 8) : UiNode

data class DividerNode(override val id: String) : UiNode

// ---------------------------------------------------------------------------------------------
// Validation
// ---------------------------------------------------------------------------------------------

/** A validation rule: returns an error message, or null when [value] is valid. Pure -> unit-testable. */
sealed interface Validator {
    fun validate(value: String): String?

    data class Required(val message: String = "Required") : Validator {
        override fun validate(value: String) = if (value.isBlank()) message else null
    }

    data class MinLength(val min: Int, val message: String = "At least $min characters") : Validator {
        override fun validate(value: String) = if (value.isNotEmpty() && value.length < min) message else null
    }

    data class MaxLength(val max: Int, val message: String = "At most $max characters") : Validator {
        override fun validate(value: String) = if (value.length > max) message else null
    }

    /** Matches the whole string against [pattern]. Empty strings pass (combine with Required). */
    data class Pattern(val pattern: String, val message: String) : Validator {
        private val regex = Regex(pattern)
        override fun validate(value: String) = if (value.isNotEmpty() && !regex.matches(value)) message else null
    }

    data class NumberRange(val min: Int, val max: Int, val message: String = "Enter a number from $min to $max") : Validator {
        override fun validate(value: String): String? {
            if (value.isEmpty()) return null
            val n = value.toIntOrNull() ?: return message
            return if (n in min..max) null else message
        }
    }

    companion object {
        val Email = Pattern("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", "Invalid email")
        val Ipv4 = Pattern(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$",
            "Invalid IPv4 address",
        )
        val MacAddress = Pattern("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$", "Invalid MAC (AA:BB:CC:DD:EE:FF)")
    }
}

// ---------------------------------------------------------------------------------------------
// Tree helpers (pure functions; used by the renderer and unit tests)
// ---------------------------------------------------------------------------------------------

/** Depth-first list of every node in the tree (root included). */
fun UiNode.flatten(): List<UiNode> = listOf(this) + when (this) {
    is VerticalList -> children.flatMap { it.flatten() }
    is HorizontalList -> children.flatMap { it.flatten() }
    is CardNode -> children.flatMap { it.flatten() }
    else -> emptyList()
}

/** Validates [values] against every TextInputNode in the tree. Returns key -> error (only failures). */
fun UiNode.validate(values: Map<String, String>): Map<String, String> =
    flatten().filterIsInstance<TextInputNode>().mapNotNull { input ->
        val value = values[input.key].orEmpty()
        input.validators.firstNotNullOfOrNull { it.validate(value) }?.let { input.key to it }
    }.toMap()

// ---------------------------------------------------------------------------------------------
// Tiny DSL so schemas read like layouts:  uiSchema("root") { text("Hello"); button("Go", "go") }
// ---------------------------------------------------------------------------------------------

/** Builder collecting child nodes. Ids are auto-generated from a counter if you don't pass one. */
class UiSchemaBuilder(private val prefix: String) {
    private val nodes = mutableListOf<UiNode>()
    private var counter = 0
    private fun nextId(kind: String) = "$prefix/$kind${counter++}"

    fun text(text: String, style: TextStyleToken = TextStyleToken.BODY) {
        nodes += TextNode(nextId("text"), text, style)
    }

    fun button(label: String, actionId: String, style: ButtonStyle = ButtonStyle.FILLED, submitsForm: Boolean = false) {
        nodes += ButtonNode(nextId("button"), label, actionId, style, submitsForm)
    }

    fun toggle(key: String, label: String, description: String? = null, default: Boolean = false) {
        nodes += ToggleNode(nextId("toggle"), key, label, description, default)
    }

    fun input(
        key: String,
        label: String,
        placeholder: String = "",
        kind: InputKind = InputKind.TEXT,
        validators: List<Validator> = emptyList(),
        default: String = "",
    ) {
        nodes += TextInputNode(nextId("input"), key, label, placeholder, kind, validators, default)
    }

    fun spacer(heightDp: Int = 8) { nodes += SpacerNode(nextId("spacer"), heightDp) }

    fun divider() { nodes += DividerNode(nextId("divider")) }

    fun card(title: String? = null, subtitle: String? = null, actionId: String? = null, block: UiSchemaBuilder.() -> Unit = {}) {
        val id = nextId("card")
        nodes += CardNode(id, title, subtitle, UiSchemaBuilder(id).apply(block).build(), actionId)
    }

    fun row(itemWidthDp: Int = 200, block: UiSchemaBuilder.() -> Unit) {
        val id = nextId("row")
        nodes += HorizontalList(id, UiSchemaBuilder(id).apply(block).build(), itemWidthDp = itemWidthDp)
    }

    fun column(block: UiSchemaBuilder.() -> Unit) {
        val id = nextId("column")
        nodes += VerticalList(id, UiSchemaBuilder(id).apply(block).build())
    }

    fun build(): List<UiNode> = nodes.toList()
}

/** Entry point for the DSL. Returns a root [VerticalList]. */
fun uiSchema(id: String = "root", block: UiSchemaBuilder.() -> Unit): VerticalList =
    VerticalList(id, UiSchemaBuilder(id).apply(block).build())
