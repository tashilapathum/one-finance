package com.tantalum.onefinance.data.legacy

import java.io.File

/** Copies a fixture scenario captured from a real 1.x install into [target]. */
object Fixtures {
    fun dir(scenario: String): File {
        val url = javaClass.classLoader!!.getResource("legacy/$scenario/shared_prefs/myPref.xml")
            ?: error("missing fixture $scenario")
        return File(url.toURI()).parentFile!!.parentFile!!
    }

    fun copyTo(scenario: String, databasesDir: File, sharedPrefsDir: File) {
        val src = dir(scenario)
        databasesDir.mkdirs(); sharedPrefsDir.mkdirs()
        File(src, "databases").listFiles()!!.forEach { it.copyTo(File(databasesDir, it.name), overwrite = true) }
        File(src, "shared_prefs").listFiles()!!.forEach { it.copyTo(File(sharedPrefsDir, it.name), overwrite = true) }
    }
}
