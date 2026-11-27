package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ColorCodeCatalog
import com.example.domain.model.ColorCodeItem

@Entity(tableName = "favorite_colors")
data class FavoriteColorEntity(
  @PrimaryKey val colorId: String,
  val code: String,
  val name: String,
  val hex: String,
  val colorArgb: Long,
  val category: String,
  val savedAt: Long = System.currentTimeMillis(),
) {
  fun toColorCodeItem(): ColorCodeItem =
    ColorCodeCatalog.findById(colorId)
      ?: ColorCodeItem(
        id = colorId,
        code = code,
        name = name,
        hex = hex,
        colorArgb = colorArgb,
        category = category,
        usageNote = "Color guardado en tu lista local de Guía Genio.",
      )
}
