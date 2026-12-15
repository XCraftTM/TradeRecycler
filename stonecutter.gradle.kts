plugins {
    id("dev.kikugie.stonecutter")
}

// Aktive Entwicklungsversion. Wechseln mit: ./gradlew "Set active project to <version>"
stonecutter.active("26.2")

stonecutter.parameters {
    // Konstanten fuer bedingte Kompilierung in Quelldateien:
    //   //? if >=26.2 {  ...  //? }
    constants["fabric"] = true
}
