package com.lobo.despacho

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val COLUMNAS = listOf("Fecha", "Placa", "Teléfono", "Servicio", "Ruta", "Descripción", "Tarifa", "Estado")
private fun fila(v: Viaje) = listOf(v.fecha, v.placa, v.telefono, v.servicio, v.ruta, v.descripcion,
    v.tarifa.toString(), if (v.anulado) "Anulado" else "Activo")

private fun xml(s: String) = s.filter { it >= ' ' && it != '\uFFFE' && it != '\uFFFF' }
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private const val CAB = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
private const val OFICINA = "application/vnd.openxmlformats-officedocument"
private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

private fun relacion(destino: String, tipo: String = "officeDocument") =
    "$CAB<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$REL/$tipo\" Target=\"$destino\"/></Relationships>"

private fun tipos(vararg partes: Pair<String, String>) =
    "$CAB<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        partes.joinToString("") { "<Override PartName=\"/${it.first}\" ContentType=\"$OFICINA.${it.second}+xml\"/>" } + "</Types>"

private fun comprimir(salida: OutputStream, partes: Map<String, String>) = ZipOutputStream(salida).use { z ->
    partes.forEach { (nombre, texto) ->
        z.putNextEntry(ZipEntry(nombre)); z.write(texto.toByteArray()); z.closeEntry()
    }
}

private fun excel(salida: OutputStream, lista: List<Viaje>) {
    val textos = mutableListOf<String>()
    val datos = listOf(COLUMNAS) + lista.map { fila(it) }
    val filas = datos.mapIndexed { f, celdas ->
        "<row r=\"${f + 1}\">" + celdas.mapIndexed { c, s ->
            val ref = "${'A' + c}${f + 1}"
            if (f > 0 && c == 6) "<c r=\"$ref\"><v>$s</v></c>"
            else {
                textos.add(s)
                "<c r=\"$ref\" t=\"s\"><v>${textos.size - 1}</v></c>"
            }
        }.joinToString("") + "</row>"
    }.joinToString("")
    val ns = "xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
    val relaciones = listOf("worksheet" to "worksheets/sheet1.xml", "sharedStrings" to "sharedStrings.xml", "styles" to "styles.xml")
        .mapIndexed { i, (tipo, destino) -> "<Relationship Id=\"rId${i + 1}\" Type=\"$REL/$tipo\" Target=\"$destino\"/>" }
        .joinToString("")
    comprimir(salida, mapOf(
        "[Content_Types].xml" to tipos("xl/workbook.xml" to "spreadsheetml.sheet.main", "xl/worksheets/sheet1.xml" to "spreadsheetml.worksheet",
            "xl/sharedStrings.xml" to "spreadsheetml.sharedStrings", "xl/styles.xml" to "spreadsheetml.styles"),
        "_rels/.rels" to relacion("xl/workbook.xml"),
        "xl/workbook.xml" to "$CAB<workbook $ns xmlns:r=\"$REL\"><sheets><sheet name=\"Matriz\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
        "xl/_rels/workbook.xml.rels" to "$CAB<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">$relaciones</Relationships>",
        "xl/styles.xml" to "$CAB<styleSheet $ns><fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts><fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills><borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf/></cellStyleXfs><cellXfs count=\"1\"><xf xfId=\"0\"/></cellXfs></styleSheet>",
        "xl/sharedStrings.xml" to "$CAB<sst $ns count=\"${textos.size}\" uniqueCount=\"${textos.size}\">" +
            textos.joinToString("") { "<si><t>${xml(it)}</t></si>" } + "</sst>",
        "xl/worksheets/sheet1.xml" to "$CAB<worksheet $ns><dimension ref=\"A1:H${datos.size}\"/><cols><col min=\"1\" max=\"8\" width=\"18\" customWidth=\"1\"/></cols><sheetData>$filas</sheetData></worksheet>"))
}

private fun word(salida: OutputStream, lista: List<Viaje>) {
    fun parrafo(s: String) = "<w:p><w:r><w:rPr><w:sz w:val=\"16\"/></w:rPr><w:t>${xml(s)}</w:t></w:r></w:p>"
    fun renglon(c: List<String>) = "<w:tr>" + c.joinToString("") { "<w:tc><w:tcPr><w:tcW w:w=\"1900\" w:type=\"dxa\"/></w:tcPr>${parrafo(it)}</w:tc>" } + "</w:tr>"
    val bordes = listOf("top", "left", "bottom", "right", "insideH", "insideV").joinToString("") { "<w:$it w:val=\"single\" w:sz=\"4\"/>" }
    val cuerpo = parrafo("Despacho - Matriz de la operación") + "<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/><w:tblBorders>$bordes</w:tblBorders></w:tblPr><w:tblGrid>" +
        "<w:gridCol w:w=\"1900\"/>".repeat(8) + "</w:tblGrid>" + renglon(COLUMNAS) + lista.joinToString("") { renglon(fila(it)) } +
        "</w:tbl><w:p/><w:sectPr><w:pgSz w:w=\"16838\" w:h=\"11906\" w:orient=\"landscape\"/><w:pgMar w:top=\"720\" w:right=\"720\" w:bottom=\"720\" w:left=\"720\"/></w:sectPr>"
    comprimir(salida, mapOf(
        "[Content_Types].xml" to tipos("word/document.xml" to "wordprocessingml.document.main"),
        "_rels/.rels" to relacion("word/document.xml"),
        "word/document.xml" to "$CAB<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>$cuerpo</w:body></w:document>"))
}

private fun pdf(salida: OutputStream, lista: List<Viaje>) {
    val anchos = listOf(58, 48, 62, 82, 180, 210, 70, 48)
    val letra = Paint().apply { textSize = 8f; isAntiAlias = true }
    val negrita = Paint(letra).apply { typeface = Typeface.DEFAULT_BOLD }
    val doc = PdfDocument()
    var numero = 0
    var pagina: PdfDocument.Page? = null
    var y = 0f
    fun partir(texto: String, ancho: Int): List<String> {
        var resto = texto.replace('\n', ' ')
        val lineas = mutableListOf<String>()
        while (resto.isNotEmpty()) {
            val n = letra.breakText(resto, true, ancho - 4f, null).coerceAtLeast(1)
            lineas.add(resto.take(n)); resto = resto.drop(n)
        }
        return lineas
    }
    fun escribir(celdas: List<List<String>>, pincel: Paint) {
        var x = 25f
        celdas.forEachIndexed { i, lineas ->
            lineas.forEachIndexed { n, t -> pagina!!.canvas.drawText(t, x, y + n * 10, pincel) }
            x += anchos[i]
        }
        y += celdas.maxOf { it.size.coerceAtLeast(1) } * 10 + 4
    }
    fun nueva() {
        pagina?.let { doc.finishPage(it) }
        pagina = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, ++numero).create())
        y = 35f
        escribir(COLUMNAS.map { listOf(it) }, negrita)
    }
    try {
        nueva()
        lista.forEach { v ->
            val celdas = fila(v).mapIndexed { i, s -> partir(s, anchos[i]) }
            if (y + celdas.maxOf { it.size } * 10 > 570) nueva()
            escribir(celdas, letra)
        }
        doc.finishPage(pagina!!)
        doc.writeTo(salida)
    } finally { doc.close() }
}

@Composable
private fun BotonArchivo(titulo: String, ext: String, mime: String, activo: Boolean, escribir: (OutputStream) -> Unit) {
    val ctx = LocalContext.current
    val guardar = rememberLauncherForActivityResult(CreateDocument(mime)) { uri ->
        if (uri != null) {
            val m = try {
                ctx.contentResolver.openOutputStream(uri)!!.use(escribir); "Archivo guardado"
            } catch (e: Exception) { "No se pudo guardar el archivo" }
            Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
        }
    }
    OutlinedButton({ guardar.launch("despacho_${System.currentTimeMillis()}.$ext") }, enabled = activo,
        shape = RoundedCornerShape(12.dp)) { Text(titulo) }
}

@Composable
fun BotonesExportar(lista: List<Viaje>) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val hay = lista.isNotEmpty()
    BotonArchivo("Excel", "xlsx", "$OFICINA.spreadsheetml.sheet", hay) { excel(it, lista) }
    BotonArchivo("Word", "docx", "$OFICINA.wordprocessingml.document", hay) { word(it, lista) }
    BotonArchivo("PDF", "pdf", "application/pdf", hay) { pdf(it, lista) }
}
