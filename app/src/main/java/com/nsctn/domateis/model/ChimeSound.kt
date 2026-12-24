package com.nsctn.domateis.model

import com.nsctn.domateis.R

/**
 * Harici ses dosyası gerektirmeden matematiksel olarak sentezlenen
 * huzurlu oturum bitiş zil sesleri.
 */
enum class ChimeSound(
    val id: String,
    val titleResId: Int
) {
    ZEN_CHIME("zen_chime", R.string.chime_zen),
    CRYSTAL_BELL("crystal_bell", R.string.chime_crystal),
    SINGING_BOWL("singing_bowl", R.string.chime_bowl),
    SOFT_MARIMBA("soft_marimba", R.string.chime_marimba);

    companion object {
        fun fromId(id: String?): ChimeSound =
            entries.firstOrNull { it.id == id } ?: ZEN_CHIME
    }
}
