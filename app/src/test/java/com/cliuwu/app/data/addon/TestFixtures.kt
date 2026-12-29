package com.cliuwu.app.data.addon

internal object TestFixtures {
    fun read(name: String): String {
        val stream = checkNotNull(TestFixtures::class.java.classLoader?.getResource("fixtures/$name")) {
            "Missing test fixture: $name"
        }
        return stream.readText(Charsets.UTF_8)
    }
}
