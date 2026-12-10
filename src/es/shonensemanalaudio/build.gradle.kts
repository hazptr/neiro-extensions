import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    // Own package and name, so it installs alongside keiyoushi's Shonen Semanal and its source ID differs.
    name = "Shonen Semanal Audio"
    pkgName = "es.shonensemanalaudio"
    versionCode = 2
    contentWarning = ContentWarning.SAFE
    libVersion = "1.6"

    source {
        // The source ID hashes this name, so it must differ from keiyoushi's "El Shonen Semanal".
        name = "El Shonen Semanal Audio"
        baseUrl = "https://mangas.shonensemanal.cc"
        lang = "es"
    }

    deeplink {
        path("/manga/..*")
    }
}
