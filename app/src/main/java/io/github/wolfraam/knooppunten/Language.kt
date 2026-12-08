package io.github.wolfraam.knooppunten

import android.content.Context
import android.content.res.Resources
import java.util.Locale

/**
 * De taal van de app. Schermteksten staan in res/values (Engels) en res/values-nl; dit is voor
 * alles wat daarbuiten tekst maakt: getallen, spraak, routenamen en GPX.
 */
enum class Language(val locale: Locale) {
    DUTCH(Locale.forLanguageTag("nl-NL")),
    ENGLISH(Locale.forLanguageTag("en-GB"));

    companion object {
        /** De taal waarin de schermteksten nu getoond worden. */
        @Volatile
        var current: Language = DUTCH
            private set

        /**
         * Neemt de taal over die Android voor de schermteksten kiest, zodat alles dezelfde taal heeft:
         * met een toestel in een derde taal (Duits) is dat Engels.
         */
        fun update(context: Context) {
            current = if (context.getString(R.string.language_code) == "nl") DUTCH else ENGLISH
        }
    }
}

/** Tekst die pas op het scherm in de juiste taal wordt opgezocht, voor code zonder [Context]. */
fun interface UiText {
    fun resolve(resources: Resources): String
}
