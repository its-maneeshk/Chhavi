package com.chhavi.core.gl

import android.content.Context
import java.io.File

class LutRepository(private val context: Context) {
    fun loadBundled(preset: LutPreset): LutData =
        context.assets.open(preset.assetPath).use { LutParser.parse(it, preset.name) }

    fun importCustom(file: File, title: String = file.name): LutData =
        file.inputStream().buffered().use { LutParser.parse(it, title) }

    fun importCustom(uriStream: java.io.InputStream, title: String): LutData =
        uriStream.buffered().use { LutParser.parse(it, title) }
}
