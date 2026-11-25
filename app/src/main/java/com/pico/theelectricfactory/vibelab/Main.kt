package com.pico.theelectricfactory.vibelab

import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.theelectricfactory.vibelab.content.MeditationStage
import com.pico.theelectricfactory.vibelab.content.rememberLanguageSetting
import com.pico.theelectricfactory.vibelab.theme.VibeLabTheme

// The Stage is the app's default container: it opens at launch, straight into full space. Its
// properties (id, style) live in AndroidManifest.xml. See MeditationStage.kt. The language wraps everything, so
// choosing another one rewrites every text at once.
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultStage {
            val language = rememberLanguageSetting()
            VibeLabTheme(language.language) { MeditationStage(language) }
        }
    }
