package com.cliuwu.app.player

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MpvCustomizationTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun missingConfigDirReturnsEmptyPlan() {
        val configDir = MpvCustomization.configDir(temp.root)

        val files = MpvCustomization.discover(temp.root)
        assertNull(files.config)
        assertNull(files.input)
        assertTrue(files.scripts.isEmpty())
        assertTrue(files.shaders.isEmpty())
        assertTrue(MpvCustomization.commands(files).isEmpty())
        assertTrue(!configDir.exists())
    }

    @Test
    fun discoversConfigInputScriptsAndShadersInStableOrder() {
        val filesDir = temp.newFolder("files")
        val configDir = MpvCustomization.configDir(filesDir)
        val scripts = File(configDir, "scripts").apply { mkdirs() }
        val shaders = File(configDir, "shaders").apply { mkdirs() }
        File(configDir, "mpv.conf").writeText("hwdec=no\n")
        File(configDir, "input.conf").writeText("MBTN_LEFT cycle pause\n")
        File(scripts, "z.lua").writeText("print('z')")
        File(scripts, "a.lua").writeText("print('a')")
        File(scripts, "readme.txt").writeText("ignored")
        File(shaders, "b.glsl").writeText("// b")
        File(shaders, "a.glsl").writeText("// a")
        File(shaders, "notes.txt").writeText("ignored")

        val files = MpvCustomization.discover(filesDir)

        assertEquals(File(configDir, "mpv.conf").absolutePath, files.config?.absolutePath)
        assertEquals(File(configDir, "input.conf").absolutePath, files.input?.absolutePath)
        assertEquals(listOf("a.lua", "z.lua"), files.scripts.map { it.name })
        assertEquals(listOf("a.glsl", "b.glsl"), files.shaders.map { it.name })

        val commands = MpvCustomization.commands(files)
        assertEquals(
            listOf(
                listOf("load-config-file", File(configDir, "mpv.conf").absolutePath),
                listOf("load-input-conf", File(configDir, "input.conf").absolutePath),
                listOf("load-script", File(scripts, "a.lua").absolutePath),
                listOf("load-script", File(scripts, "z.lua").absolutePath),
                listOf("change-list", "glsl-shaders", "append", File(shaders, "a.glsl").absolutePath),
                listOf("change-list", "glsl-shaders", "append", File(shaders, "b.glsl").absolutePath),
            ),
            commands,
        )
    }

    @Test
    fun ignoresOversizedConfigAndSymlinkOutsideConfigDir() {
        val filesDir = temp.newFolder("files")
        val configDir = MpvCustomization.configDir(filesDir)
        val scripts = File(configDir, "scripts").apply { mkdirs() }
        File(configDir, "mpv.conf").writeText("x".repeat(MpvCustomization.MAX_TEXT_CONFIG_BYTES + 1))
        File(configDir, "input.conf").writeText("valid")
        val outside = temp.newFile("outside.lua").apply { writeText("print('evil')") }
        val link = File(scripts, "linked.lua").toPath()
        Files.createSymbolicLink(link, outside.toPath())

        val files = MpvCustomization.discover(filesDir)

        assertNull(files.config)
        assertTrue(files.input != null)
        assertTrue(files.scripts.isEmpty())
    }

    @Test
    fun limitsScriptAndShaderCounts() {
        val filesDir = temp.newFolder("files")
        val configDir = MpvCustomization.configDir(filesDir)
        val scripts = File(configDir, "scripts").apply { mkdirs() }
        val shaders = File(configDir, "shaders").apply { mkdirs() }
        repeat(MpvCustomization.MAX_SCRIPTS + 2) { index ->
            File(scripts, "s%02d.lua".format(index)).writeText("print($index)")
        }
        repeat(MpvCustomization.MAX_SHADERS + 2) { index ->
            File(shaders, "s%02d.glsl".format(index)).writeText("// $index")
        }

        val files = MpvCustomization.discover(filesDir)

        assertEquals(MpvCustomization.MAX_SCRIPTS, files.scripts.size)
        assertEquals(MpvCustomization.MAX_SHADERS, files.shaders.size)
    }

    @Test
    fun applyExecutesCommandsAndReportsFailedTargets() {
        val filesDir = temp.newFolder("files")
        val configDir = MpvCustomization.configDir(filesDir)
        val scripts = File(configDir, "scripts").apply { mkdirs() }
        File(configDir, "mpv.conf").writeText("hwdec=no")
        File(scripts, "bad.lua").writeText("bad")
        val files = MpvCustomization.discover(filesDir)
        val calls = mutableListOf<List<String>>()

        val failures = MpvCustomization.apply(files) { args ->
            calls += args.toList()
            if (args.lastOrNull()?.endsWith("bad.lua") == true) -1 else 0
        }

        assertEquals(2, calls.size)
        assertEquals("bad.lua", failures.single())
    }

    @Test
    fun storeReadsWritesAndImportsWithSanitizedNamesAndCaps() {
        val filesDir = temp.newFolder("files")
        val store = MpvCustomizationStore(filesDir)

        assertTrue(store.readMpvConf().isEmpty())
        store.writeMpvConf("hwdec=no\ncache=yes\n")
        store.writeInputConf("MBTN_LEFT cycle pause\n")
        assertEquals("hwdec=no\ncache=yes\n", store.readMpvConf())
        assertEquals("MBTN_LEFT cycle pause\n", store.readInputConf())

        val script = store.importScript(
            "../../My Cool Script.lua",
            ByteArrayInputStream("print('ok')".toByteArray()),
        )
        val shader = store.importShader(
            "film grain.glsl",
            ByteArrayInputStream("// shader".toByteArray()),
        )
        assertEquals("My_Cool_Script.lua", script.name)
        assertEquals("film_grain.glsl", shader.name)
        assertEquals("print('ok')", script.readText())
        assertEquals("// shader", shader.readText())
        assertEquals(listOf("My_Cool_Script.lua"), store.listScripts())
        assertEquals(listOf("film_grain.glsl"), store.listShaders())

        assertThrows(IllegalArgumentException::class.java) {
            store.writeMpvConf("x".repeat(MpvCustomization.MAX_TEXT_CONFIG_BYTES + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.importScript(
                "huge.lua",
                ByteArrayInputStream(ByteArray(MpvCustomization.MAX_SCRIPT_BYTES + 1)),
            )
        }
    }

    @Test
    fun rejectsSymlinkedConfigDirectoryForDiscoveryAndStore() {
        val filesDir = temp.newFolder("files")
        val outside = temp.newFolder("outside")
        File(outside, "mpv.conf").writeText("speed=2\n")
        Files.createSymbolicLink(MpvCustomization.configDir(filesDir).toPath(), outside.toPath())

        val discovered = MpvCustomization.discover(filesDir)
        assertNull(discovered.config)
        assertTrue(discovered.scripts.isEmpty())

        val store = MpvCustomizationStore(filesDir)
        assertTrue(store.readMpvConf().isEmpty())
        assertThrows(IllegalStateException::class.java) { store.writeMpvConf("speed=1\n") }
        assertThrows(IllegalStateException::class.java) {
            store.importScript("x.lua", ByteArrayInputStream("print(1)".toByteArray()))
        }
        assertEquals("speed=2\n", File(outside, "mpv.conf").readText())
    }

    @Test
    fun rejectsSymlinkedScriptsDirectoryAndLinkedFiles() {
        val filesDir = temp.newFolder("files")
        val configDir = MpvCustomization.configDir(filesDir).apply { mkdirs() }
        val outside = temp.newFolder("outside-scripts")
        Files.createSymbolicLink(File(configDir, "scripts").toPath(), outside.toPath())

        val discovered = MpvCustomization.discover(filesDir)
        assertTrue(discovered.scripts.isEmpty())
        assertTrue(MpvCustomizationStore(filesDir).listScripts().isEmpty())
        assertThrows(IllegalStateException::class.java) {
            MpvCustomizationStore(filesDir).importScript(
                "evil.lua",
                ByteArrayInputStream("print(1)".toByteArray()),
            )
        }

        val linkedFiles = temp.newFolder("files3")
        val scripts = MpvCustomization.scriptsDir(linkedFiles).apply { mkdirs() }
        val linked = temp.newFile("outside.lua").apply { writeText("print('outside')") }
        Files.createSymbolicLink(File(scripts, "linked.lua").toPath(), linked.toPath())
        assertTrue(MpvCustomization.discover(linkedFiles).scripts.isEmpty())
        assertTrue(MpvCustomizationStore(linkedFiles).listScripts().isEmpty())
        // deleteScript must refuse deleting a symlink that resolves outside.
        MpvCustomizationStore(linkedFiles).deleteScript("linked.lua")
        assertTrue(linked.exists())
    }

    @Test
    fun storeDeletesScriptsAndShadersAndEnforcesCaps() {
        val filesDir = temp.newFolder("files")
        val store = MpvCustomizationStore(filesDir)
        val script = store.importScript(
            "a.lua",
            ByteArrayInputStream("print('a')".toByteArray()),
        )
        val shader = store.importShader(
            "b.glsl",
            ByteArrayInputStream("// b".toByteArray()),
        )
        assertTrue(script.isFile)
        assertTrue(shader.isFile)

        store.deleteScript("a.lua")
        store.deleteShader("b.glsl")
        assertFalse(script.exists())
        assertFalse(shader.exists())
        assertTrue(store.listScripts().isEmpty())
        assertTrue(store.listShaders().isEmpty())

        assertThrows(IllegalArgumentException::class.java) {
            store.importShader(
                "huge.glsl",
                ByteArrayInputStream(ByteArray(MpvCustomization.MAX_SHADER_BYTES + 1)),
            )
        }
        repeat(MpvCustomization.MAX_SCRIPTS) { index ->
            store.importScript(
                "s$index.lua",
                ByteArrayInputStream("print($index)".toByteArray()),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.importScript(
                "overflow.lua",
                ByteArrayInputStream("print(0)".toByteArray()),
            )
        }
    }
}
