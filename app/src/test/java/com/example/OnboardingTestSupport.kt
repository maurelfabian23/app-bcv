package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppPreferences
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/**
 * El DataStore es un singleton del proceso y sobrevive entre tests de la misma JVM: cada test fija
 * explícitamente el estado de la guía que necesita.
 */
fun setOnboardingDone(done: Boolean) = runBlocking {
    AppPreferences(ApplicationProvider.getApplicationContext<Context>()).setOnboardingDone(done)
}

/** Marca la guía inicial como vista para que los tests de pantallas no tengan la guía encima. */
fun markOnboardingDone() = setOnboardingDone(true)

/** Regla que lo hace antes de que se lance la actividad (usar con `RuleChain`). */
class OnboardingDoneRule : ExternalResource() {
    override fun before() = markOnboardingDone()
}
