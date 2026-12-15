package com.happypuppy.chromacrucible.platform

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences

interface PreferencesStore {
    fun getString(key: String, defaultValue: String): String
    fun putString(key: String, value: String)
    fun flush()
}

class InMemoryPreferencesStore : PreferencesStore {
    private val map = LinkedHashMap<String, String>()
    override fun getString(key: String, defaultValue: String): String = map[key] ?: defaultValue
    override fun putString(key: String, value: String) {
        map[key] = value
    }
    override fun flush() = Unit
}

class GdxPreferencesStore(
    prefName: String = "chroma_crucible_prefs",
) : PreferencesStore {
    private val prefs: Preferences = Gdx.app.getPreferences(prefName)

    override fun getString(key: String, defaultValue: String): String =
        prefs.getString(key, defaultValue) ?: defaultValue

    override fun putString(key: String, value: String) {
        prefs.putString(key, value)
    }

    override fun flush() {
        prefs.flush()
    }
}
