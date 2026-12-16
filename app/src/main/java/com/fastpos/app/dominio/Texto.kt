package com.fastpos.app.dominio

import java.text.Normalizer

private val MARCAS = Regex("\\p{M}+")

/** Minúsculas y sin tildes, para comparar lo que escribe la gente. */
fun normalizar(t: String): String = Normalizer.normalize(t, Normalizer.Form.NFD).replace(MARCAS, "").lowercase()
