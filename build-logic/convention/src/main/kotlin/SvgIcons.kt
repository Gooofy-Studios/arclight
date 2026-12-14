import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

data class SvgIcon(val name: String, val source: File, val paths: List<IconPath>)

data class IconPath(
    val data: String,
    val filled: Boolean,
    val stroked: Boolean,
    val strokeWidth: Double,
    val lineCap: String,
    val lineJoin: String,
)

fun readSvgIcons(directory: File): List<SvgIcon> =
    directory.listFiles { file -> file.extension == "svg" }.orEmpty()
        .sortedBy { it.name }
        .map { SvgIcon(it.nameWithoutExtension, it, readPaths(it)) }

private val shapeTags = setOf("path", "rect", "circle")

private fun readPaths(file: File): List<IconPath> {
    val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    require(root.getAttribute("viewBox") == "0 0 24 24") { "${file.name} must use a 0 0 24 24 viewBox" }
    val children = root.childNodes
    return (0 until children.length).map(children::item)
        .filterIsInstance<Element>()
        .onEach { require(it.tagName in shapeTags) { "${file.name}: <${it.tagName}> is not supported, use path, rect or circle" } }
        .map { shape -> iconPath(shape, root) }
}

private fun iconPath(shape: Element, root: Element): IconPath {
    fun attribute(name: String, default: String) = shape.getAttribute(name).ifEmpty { root.getAttribute(name).ifEmpty { default } }
    return IconPath(
        data = pathData(shape),
        filled = attribute("fill", "black") != "none",
        stroked = attribute("stroke", "none") != "none",
        strokeWidth = attribute("stroke-width", "1").toDouble(),
        lineCap = attribute("stroke-linecap", "butt"),
        lineJoin = attribute("stroke-linejoin", "miter"),
    )
}

private fun pathData(shape: Element): String {
    fun number(name: String) = shape.getAttribute(name).ifEmpty { "0" }.toDouble()
    return when (shape.tagName) {
        "rect" -> roundedRect(number("x"), number("y"), number("width"), number("height"), number("rx"))
        "circle" -> circle(number("cx"), number("cy"), number("r"))
        else -> shape.getAttribute("d")
    }
}

private fun roundedRect(x: Double, y: Double, width: Double, height: Double, radius: Double): String {
    val r = radius.coerceAtMost(minOf(width, height) / 2)
    val right = x + width
    val bottom = y + height
    if (r == 0.0) return "M${n(x)} ${n(y)}H${n(right)}V${n(bottom)}H${n(x)}Z"
    return "M${n(x + r)} ${n(y)}H${n(right - r)}A${n(r)} ${n(r)} 0 0 1 ${n(right)} ${n(y + r)}" +
        "V${n(bottom - r)}A${n(r)} ${n(r)} 0 0 1 ${n(right - r)} ${n(bottom)}" +
        "H${n(x + r)}A${n(r)} ${n(r)} 0 0 1 ${n(x)} ${n(bottom - r)}" +
        "V${n(y + r)}A${n(r)} ${n(r)} 0 0 1 ${n(x + r)} ${n(y)}Z"
}

private fun circle(cx: Double, cy: Double, r: Double): String =
    "M${n(cx - r)} ${n(cy)}A${n(r)} ${n(r)} 0 1 0 ${n(cx + r)} ${n(cy)}A${n(r)} ${n(r)} 0 1 0 ${n(cx - r)} ${n(cy)}Z"

private fun n(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()
