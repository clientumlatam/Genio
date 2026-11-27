package com.example.domain.model

import java.text.Normalizer

data class ColorCodeItem(
  val id: String,
  val code: String,
  val name: String,
  val hex: String,
  val colorArgb: Long,
  val category: String,
  val usageNote: String,
)

object ColorCodeCatalog {
  private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

  val categories: List<String> =
    listOf(
      "Identidad Guía Genio",
      "Seguridad Industrial (RAL)",
      "Pinturería y Obra",
      "HEX Estándar",
    )

  val items: List<ColorCodeItem> =
    listOf(
      // Identidad Guía Genio
      ColorCodeItem(
        id = "gg_101",
        code = "GG-101",
        name = "Azul Genio Patagonia",
        hex = "#1546A6",
        colorArgb = 0xFF1546A6,
        category = "Identidad Guía Genio",
        usageNote = "Color institucional principal para señalética y encabezados.",
      ),
      ColorCodeItem(
        id = "gg_102",
        code = "GG-102",
        name = "Azul Profundo Limay",
        hex = "#0E3B8C",
        colorArgb = 0xFF0E3B8C,
        category = "Identidad Guía Genio",
        usageNote = "Gradientes oscuros, fondos de contraste y tipografía destacada.",
      ),
      ColorCodeItem(
        id = "gg_103",
        code = "GG-103",
        name = "Ámbar Vaca Muerta",
        hex = "#F59E0B",
        colorArgb = 0xFFF59E0B,
        category = "Identidad Guía Genio",
        usageNote = "Acento energético para alertas, insignias y promociones.",
      ),
      ColorCodeItem(
        id = "gg_104",
        code = "GG-104",
        name = "Verde Esmeralda Valle",
        hex = "#059669",
        colorArgb = 0xFF059669,
        category = "Identidad Guía Genio",
        usageNote = "Indicadores de local abierto, WhatsApp y estado verificado.",
      ),
      ColorCodeItem(
        id = "gg_105",
        code = "GG-105",
        name = "Coral Alerta",
        hex = "#DC2626",
        colorArgb = 0xFFDC2626,
        category = "Identidad Guía Genio",
        usageNote = "Marcadores de urgencia, favoritos activos y avisos críticos.",
      ),
      ColorCodeItem(
        id = "gg_106",
        code = "GG-106",
        name = "Celeste Neuquén",
        hex = "#0284C7",
        colorArgb = 0xFF0284C7,
        category = "Identidad Guía Genio",
        usageNote = "Botones secundarios, rutas en mapa y enlaces informativos.",
      ),

      // Seguridad Industrial (RAL)
      ColorCodeItem(
        id = "ral_1003",
        code = "RAL 1003",
        name = "Amarillo Señal",
        hex = "#F9A800",
        colorArgb = 0xFFF9A800,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Advertencia de peligro, maquinaria pesada y zonas de precaución.",
      ),
      ColorCodeItem(
        id = "ral_1021",
        code = "RAL 1021",
        name = "Amarillo Colza",
        hex = "#EEC900",
        colorArgb = 0xFFEEC900,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Señalización vial, ductos de gas y demarcación de pisos.",
      ),
      ColorCodeItem(
        id = "ral_2004",
        code = "RAL 2004",
        name = "Naranja Puro",
        hex = "#E25303",
        colorArgb = 0xFFE25303,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Resguardos móviles, equipos de izaje y alta visibilidad.",
      ),
      ColorCodeItem(
        id = "ral_3020",
        code = "RAL 3020",
        name = "Rojo Tráfico",
        hex = "#BB1E10",
        colorArgb = 0xFFBB1E10,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Equipos contra incendios, paradas de emergencia y prohibición.",
      ),
      ColorCodeItem(
        id = "ral_5005",
        code = "RAL 5005",
        name = "Azul Señal",
        hex = "#005387",
        colorArgb = 0xFF005387,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Cartelería de uso obligatorio de EPP y normativa en planta.",
      ),
      ColorCodeItem(
        id = "ral_5015",
        code = "RAL 5015",
        name = "Azul Celeste Industrial",
        hex = "#007CB0",
        colorArgb = 0xFF007CB0,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Tuberías de aire comprimido y estructura metálica liviana.",
      ),
      ColorCodeItem(
        id = "ral_6032",
        code = "RAL 6032",
        name = "Verde Señal",
        hex = "#237F52",
        colorArgb = 0xFF237F52,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Salidas de emergencia, botiquines y puntos de encuentro.",
      ),
      ColorCodeItem(
        id = "ral_7016",
        code = "RAL 7016",
        name = "Gris Antracita",
        hex = "#383E42",
        colorArgb = 0xFF383E42,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Estructuras metálicas, portones y cerramientos modernos.",
      ),
      ColorCodeItem(
        id = "ral_7035",
        code = "RAL 7035",
        name = "Gris Luminoso",
        hex = "#C5C7C4",
        colorArgb = 0xFFC5C7C4,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Tableros eléctricos, gabinetes técnicos y pisos epoxi.",
      ),
      ColorCodeItem(
        id = "ral_9003",
        code = "RAL 9003",
        name = "Blanco Señal",
        hex = "#ECECE7",
        colorArgb = 0xFFECECE7,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Fondos de cartelería y demarcación de carriles.",
      ),
      ColorCodeItem(
        id = "ral_9005",
        code = "RAL 9005",
        name = "Negro Intenso",
        hex = "#0E0E10",
        colorArgb = 0xFF0E0E10,
        category = "Seguridad Industrial (RAL)",
        usageNote = "Pictogramas, franjas de contraste y herrajes exteriores.",
      ),

      // Pinturería y Obra
      ColorCodeItem(
        id = "pint_01",
        code = "PINT-01",
        name = "Arena Neuquén",
        hex = "#D6C3A5",
        colorArgb = 0xFFD6C3A5,
        category = "Pinturería y Obra",
        usageNote = "Tono cálido neutro ideal para frentes y muros exteriores.",
      ),
      ColorCodeItem(
        id = "pint_02",
        code = "PINT-02",
        name = "Terracota Bardas",
        hex = "#B85A3A",
        colorArgb = 0xFFB85A3A,
        category = "Pinturería y Obra",
        usageNote = "Inspirado en las bardas patagónicas para detalles arquitectónicos.",
      ),
      ColorCodeItem(
        id = "pint_03",
        code = "PINT-03",
        name = "Gris Basalto",
        hex = "#4B5563",
        colorArgb = 0xFF4B5563,
        category = "Pinturería y Obra",
        usageNote = "Revestimientos texturados, zócalos y aberturas de aluminio.",
      ),
      ColorCodeItem(
        id = "pint_04",
        code = "PINT-04",
        name = "Celeste Glaciar",
        hex = "#0EA5E9",
        colorArgb = 0xFF0EA5E9,
        category = "Pinturería y Obra",
        usageNote = "Pintura para piletas, locales comerciales y señalización.",
      ),
      ColorCodeItem(
        id = "pint_05",
        code = "PINT-05",
        name = "Ocre Estepa",
        hex = "#C98A2C",
        colorArgb = 0xFFC98A2C,
        category = "Pinturería y Obra",
        usageNote = "Madera, pérgolas y acabados rústicos del Alto Valle.",
      ),
      ColorCodeItem(
        id = "pint_06",
        code = "PINT-06",
        name = "Verde Ciprés",
        hex = "#1E6B52",
        colorArgb = 0xFF1E6B52,
        category = "Pinturería y Obra",
        usageNote = "Carpintería exterior, rejas y equipamiento de parques.",
      ),
      ColorCodeItem(
        id = "pint_07",
        code = "PINT-07",
        name = "Blanco Cal",
        hex = "#F8FAFC",
        colorArgb = 0xFFF8FAFC,
        category = "Pinturería y Obra",
        usageNote = "Cielorrasos, interiores luminosos y alta reflectancia.",
      ),
      ColorCodeItem(
        id = "pint_08",
        code = "PINT-08",
        name = "Grafito Industrial",
        hex = "#1F2937",
        colorArgb = 0xFF1F2937,
        category = "Pinturería y Obra",
        usageNote = "Esmalte sintético para herrería y naves logísticas.",
      ),

      // HEX Estándar
      ColorCodeItem(
        id = "hex_01",
        code = "HEX-01",
        name = "Índigo Eléctrico",
        hex = "#4F46E5",
        colorArgb = 0xFF4F46E5,
        category = "HEX Estándar",
        usageNote = "Interfaces digitales, tarjetas destacadas y diseño gráfico.",
      ),
      ColorCodeItem(
        id = "hex_02",
        code = "HEX-02",
        name = "Turquesa Cian",
        hex = "#06B6D4",
        colorArgb = 0xFF06B6D4,
        category = "HEX Estándar",
        usageNote = "Etiquetas tecnológicas, gráficos y acentos frescos.",
      ),
      ColorCodeItem(
        id = "hex_03",
        code = "HEX-03",
        name = "Magenta Vivo",
        hex = "#DB2777",
        colorArgb = 0xFFDB2777,
        category = "HEX Estándar",
        usageNote = "Cartelería promocional, gastronomía y vidrieras.",
      ),
      ColorCodeItem(
        id = "hex_04",
        code = "HEX-04",
        name = "Violeta Real",
        hex = "#7C3AED",
        colorArgb = 0xFF7C3AED,
        category = "HEX Estándar",
        usageNote = "Identidad creativa, eventos y servicios profesionales.",
      ),
      ColorCodeItem(
        id = "hex_05",
        code = "HEX-05",
        name = "Verde Lima",
        hex = "#65A30D",
        colorArgb = 0xFF65A30D,
        category = "HEX Estándar",
        usageNote = "Sustentabilidad, viveros, agroindustria y economía circular.",
      ),
      ColorCodeItem(
        id = "hex_06",
        code = "HEX-06",
        name = "Carmesí Intenso",
        hex = "#E11D48",
        colorArgb = 0xFFE11D48,
        category = "HEX Estándar",
        usageNote = "Botones de favoritos, ofertas y llamadas a la acción.",
      ),
      ColorCodeItem(
        id = "hex_07",
        code = "HEX-07",
        name = "Dorado Solar",
        hex = "#EAB308",
        colorArgb = 0xFFEAB308,
        category = "HEX Estándar",
        usageNote = "Calificaciones por estrellas, medallas y distintivos.",
      ),
    )

  fun findById(id: String): ColorCodeItem? = items.firstOrNull { it.id == id }

  internal fun normalizeText(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposed, "").lowercase()
  }

  private fun compactToken(raw: String): String =
    normalizeText(raw).replace("#", "").replace("-", "").replace(" ", "")

  /**
   * Búsqueda predictiva en tiempo real sobre códigos y colores.
   * Prioriza coincidencias exactas y por prefijo en códigos (`code`, `hex`) y nombres (`name`)
   * por encima de coincidencias parciales o de categoría/descripción.
   */
  fun searchPredictive(
    query: String,
    source: List<ColorCodeItem> = items,
  ): List<ColorCodeItem> {
    val normalizedQuery = normalizeText(query)
    if (normalizedQuery.isEmpty()) return source

    val compactQuery = compactToken(query)
    val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }

    data class ScoredItem(val item: ColorCodeItem, val rank: Int)

    return source
      .mapNotNull { item ->
        val normName = normalizeText(item.name)
        val normCode = normalizeText(item.code)
        val normHex = normalizeText(item.hex)
        val normCategory = normalizeText(item.category)
        val normNote = normalizeText(item.usageNote)

        val compactCode = compactToken(item.code)
        val compactHex = compactToken(item.hex)

        val matchesAllTokens =
          tokens.all { token ->
            val tokenCompact = compactToken(token)
            normName.contains(token) ||
              normCode.contains(token) ||
              normHex.contains(token) ||
              (tokenCompact.isNotEmpty() &&
                (compactCode.contains(tokenCompact) || compactHex.contains(tokenCompact))) ||
              normCategory.contains(token) ||
              normNote.contains(token)
          }

        if (!matchesAllTokens) return@mapNotNull null

        val nameWords = normName.split(Regex("\\s+"))
        val rank =
          when {
            // Prioridad 0: coincidencia exacta en código, HEX o nombre
            normCode == normalizedQuery ||
              compactCode == compactQuery ||
              normHex == normalizedQuery ||
              compactHex == compactQuery ||
              normName == normalizedQuery -> 0
            // Prioridad 1: prefijo en código o HEX
            normCode.startsWith(normalizedQuery) ||
              (compactQuery.isNotEmpty() && compactCode.startsWith(compactQuery)) ||
              normHex.startsWith(normalizedQuery) ||
              (compactQuery.isNotEmpty() && compactHex.startsWith(compactQuery)) -> 1
            // Prioridad 2: prefijo en nombre o inicio de palabra en nombre
            normName.startsWith(normalizedQuery) ||
              nameWords.any { it.startsWith(normalizedQuery) } -> 2
            // Prioridad 3: coincidencia contenida en código o HEX
            normCode.contains(normalizedQuery) ||
              (compactQuery.isNotEmpty() && compactCode.contains(compactQuery)) ||
              normHex.contains(normalizedQuery) ||
              (compactQuery.isNotEmpty() && compactHex.contains(compactQuery)) -> 3
            // Prioridad 4: coincidencia contenida en nombre
            normName.contains(normalizedQuery) -> 4
            // Prioridad 5: coincidencia en categoría o uso
            else -> 5
          }

        ScoredItem(item, rank)
      }
      .sortedWith(
        compareBy<ScoredItem> { it.rank }
          .thenBy { normalizeText(it.item.name) }
          .thenBy { normalizeText(it.item.code) }
      )
      .map { it.item }
  }
}
