import groovy.json.JsonSlurper
import java.io.File

data class DesignTokens(
    val themes: List<ThemeTokens>,
    val space: List<DimensionToken>,
    val radius: List<DimensionToken>,
    val control: List<DimensionToken>,
    val typography: List<TypeToken>,
    val avatars: List<GradientToken>,
) {
    val colorNames: List<String> get() = themes.first().colors.map { it.name }
}

data class ThemeTokens(val theme: String, val mode: String, val colors: List<ColorToken>)

data class ColorToken(val name: String, val red: Int, val green: Int, val blue: Int, val alpha: Int)

data class GradientToken(val name: String, val colors: List<ColorToken>)

data class DimensionToken(val name: String, val value: Double)

data class TypeToken(val name: String, val fontFamily: String, val fontWeight: Int, val fontSize: Double, val lineHeight: Double)

@Suppress("UNCHECKED_CAST")
fun readDesignTokens(file: File): DesignTokens {
    val root = JsonSlurper().parse(file) as Map<String, Any>
    return DesignTokens(
        themes = readThemes(root.group("color")),
        space = readDimensions(root.group("space")),
        radius = readDimensions(root.group("radius")),
        control = readDimensions(root.group("control")),
        typography = readTypography(root.group("typography")),
        avatars = readGradients(root.group("avatar")),
    ).also(::requireSameColorNames)
}

private fun readThemes(colors: Map<String, Any>): List<ThemeTokens> =
    colors.tokenGroups().flatMap { (theme, modes) ->
        modes.group().tokenGroups().map { (mode, values) ->
            ThemeTokens(theme, mode, values.group().tokenGroups().map { (name, token) -> parseColor(name, token.value()) })
        }
    }

@Suppress("UNCHECKED_CAST")
private fun readGradients(group: Map<String, Any>): List<GradientToken> =
    group.tokenGroups().map { (name, token) ->
        val stops = (token as Map<String, Any>)["\$value"] as List<String>
        GradientToken(name, stops.mapIndexed { index, hex -> parseColor("$name-$index", hex) })
    }

private fun readDimensions(group: Map<String, Any>): List<DimensionToken> =
    group.tokenGroups().map { (name, token) -> DimensionToken(name, parsePixels(token.value())) }

@Suppress("UNCHECKED_CAST")
private fun readTypography(group: Map<String, Any>): List<TypeToken> =
    group.tokenGroups().map { (name, token) ->
        val value = (token as Map<String, Any>)["\$value"] as Map<String, Any>
        TypeToken(
            name = name,
            fontFamily = value["fontFamily"] as String,
            fontWeight = (value["fontWeight"] as Number).toInt(),
            fontSize = parsePixels(value["fontSize"] as String),
            lineHeight = (value["lineHeight"] as Number).toDouble(),
        )
    }

private fun parseColor(name: String, hex: String): ColorToken {
    val digits = hex.removePrefix("#")
    require(digits.length == 6 || digits.length == 8) { "Colour $name must be #rrggbb or #rrggbbaa, was $hex" }
    fun channel(index: Int) = digits.substring(index * 2, index * 2 + 2).toInt(16)
    return ColorToken(name, channel(0), channel(1), channel(2), if (digits.length == 8) channel(3) else 255)
}

private fun parsePixels(value: String): Double = value.removeSuffix("px").toDouble()

private fun requireSameColorNames(tokens: DesignTokens) {
    val expected = tokens.colorNames
    tokens.themes.forEach { theme ->
        require(theme.colors.map { it.name } == expected) { "${theme.theme} ${theme.mode} must define the same colours, in the same order, as the first theme" }
    }
}

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any>.group(name: String): Map<String, Any> = this[name] as Map<String, Any>

@Suppress("UNCHECKED_CAST")
private fun Any.group(): Map<String, Any> = this as Map<String, Any>

private fun Map<String, Any>.tokenGroups(): List<Pair<String, Any>> =
    entries.filterNot { it.key.startsWith("$") }.map { it.key to it.value }

@Suppress("UNCHECKED_CAST")
private fun Any.value(): String = (this as Map<String, Any>)["\$value"] as String
