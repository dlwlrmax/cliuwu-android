package com.cliuwu.app.player

import `is`.xyz.mpv.MPV
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale

data class MpvCustomizationFiles(
    val config: File? = null,
    val input: File? = null,
    val scripts: List<File> = emptyList(),
    val shaders: List<File> = emptyList(),
)

object MpvCustomization {
    const val MAX_TEXT_CONFIG_BYTES = 128 * 1024
    const val MAX_SCRIPT_BYTES = 512 * 1024
    const val MAX_SHADER_BYTES = 512 * 1024
    const val MAX_SCRIPTS = 16
    const val MAX_SHADERS = 8

    private const val CONFIG_DIR = "mpv"
    private const val SCRIPTS_DIR = "scripts"
    private const val SHADERS_DIR = "shaders"

    fun configDir(filesDir: File): File = File(filesDir, CONFIG_DIR)

    fun scriptsDir(filesDir: File): File = File(configDir(filesDir), SCRIPTS_DIR)

    fun shadersDir(filesDir: File): File = File(configDir(filesDir), SHADERS_DIR)

    internal fun managedDir(
        filesDir: File,
        create: Boolean,
        vararg segments: String,
    ): File? {
        val base = runCatching { filesDir.canonicalFile }.getOrNull() ?: return null
        if (!base.isDirectory) {
            if (!create || !base.mkdirs()) return null
        }
        var current = base
        for (segment in segments) {
            val expected = File(current, segment)
            if (!expected.exists()) {
                if (!create) return null
                if (!expected.mkdirs() && !expected.isDirectory) return null
            }
            val canonical = runCatching { expected.canonicalFile }.getOrNull() ?: return null
            // Every managed directory must be a real directory below filesDir;
            // a symlink could redirect reads/writes outside app-private storage.
            if (canonical != expected.absoluteFile.normalize()) return null
            if (!canonical.isDirectory) return null
            if (!inside(base, canonical)) return null
            current = canonical
        }
        return current
    }

    fun discover(filesDir: File): MpvCustomizationFiles {
        val root = managedDir(filesDir, create = false, CONFIG_DIR)
            ?: return MpvCustomizationFiles()
        val scriptsRoot = managedDir(filesDir, create = false, CONFIG_DIR, SCRIPTS_DIR)
        val shadersRoot = managedDir(filesDir, create = false, CONFIG_DIR, SHADERS_DIR)

        return MpvCustomizationFiles(
            config = safeFile(root, File(root, "mpv.conf"), MAX_TEXT_CONFIG_BYTES),
            input = safeFile(root, File(root, "input.conf"), MAX_TEXT_CONFIG_BYTES),
            scripts = scriptsRoot?.let { listFiles(it, root, ".lua", MAX_SCRIPT_BYTES) }
                .orEmpty()
                .take(MAX_SCRIPTS),
            shaders = shadersRoot?.let { listFiles(it, root, ".glsl", MAX_SHADER_BYTES) }
                .orEmpty()
                .take(MAX_SHADERS),
        )
    }

    fun commands(files: MpvCustomizationFiles): List<List<String>> = buildList {
        files.config?.let { add(listOf("load-config-file", it.absolutePath)) }
        files.input?.let { add(listOf("load-input-conf", it.absolutePath)) }
        files.scripts.forEach { add(listOf("load-script", it.absolutePath)) }
        files.shaders.forEach {
            add(listOf("change-list", "glsl-shaders", "append", it.absolutePath))
        }
    }

    fun apply(
        files: MpvCustomizationFiles,
        execute: (Array<String>) -> Int,
    ): List<String> {
        val failures = mutableListOf<String>()
        for (args in commands(files)) {
            if (execute(args.toTypedArray()) < 0) {
                failures += File(args.last()).name
            }
        }
        return failures
    }

    fun loadInto(player: MPV, filesDir: File): List<String> =
        apply(discover(filesDir)) { args -> player.command(*args) }

    private fun listFiles(
        dir: File,
        root: File,
        extension: String,
        maxBytes: Int,
    ): List<File> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.name.lowercase(Locale.ROOT).endsWith(extension) }
            .mapNotNull { safeFile(root, it, maxBytes) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .toList()
    }

    private fun safeFile(root: File, file: File, maxBytes: Int): File? {
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
        if (canonical != file.absoluteFile.normalize()) return null
        if (!canonical.isFile) return null
        if (!inside(root, canonical)) return null
        if (canonical.length() <= 0L || canonical.length() > maxBytes) return null
        return canonical
    }

    internal fun inside(root: File, target: File): Boolean =
        target.path == root.path || target.path.startsWith(root.path + File.separator)
}

class MpvCustomizationStore(private val filesDir: File) {
    fun readMpvConf(): String = readTextFile("mpv.conf")

    fun writeMpvConf(content: String) {
        writeTextFile("mpv.conf", content, MpvCustomization.MAX_TEXT_CONFIG_BYTES)
    }

    fun writeConfigs(mpvConf: String, inputConf: String) {
        val mpvBytes = mpvConf.toByteArray(Charsets.UTF_8)
        val inputBytes = inputConf.toByteArray(Charsets.UTF_8)
        require(mpvBytes.size <= MpvCustomization.MAX_TEXT_CONFIG_BYTES) {
            "mpv.conf quá lớn (tối đa ${MpvCustomization.MAX_TEXT_CONFIG_BYTES / 1024} KB)"
        }
        require(inputBytes.size <= MpvCustomization.MAX_TEXT_CONFIG_BYTES) {
            "input.conf quá lớn (tối đa ${MpvCustomization.MAX_TEXT_CONFIG_BYTES / 1024} KB)"
        }
        writeTextFile("mpv.conf", mpvConf, MpvCustomization.MAX_TEXT_CONFIG_BYTES)
        writeTextFile("input.conf", inputConf, MpvCustomization.MAX_TEXT_CONFIG_BYTES)
    }

    fun readInputConf(): String = readTextFile("input.conf")

    fun writeInputConf(content: String) {
        writeTextFile("input.conf", content, MpvCustomization.MAX_TEXT_CONFIG_BYTES)
    }

    fun importScript(rawName: String, input: InputStream): File =
        importFile(
            segments = arrayOf("mpv", "scripts"),
            rawName = rawName,
            extension = ".lua",
            maxBytes = MpvCustomization.MAX_SCRIPT_BYTES,
            maxCount = MpvCustomization.MAX_SCRIPTS,
            input = input,
        )

    fun importShader(rawName: String, input: InputStream): File =
        importFile(
            segments = arrayOf("mpv", "shaders"),
            rawName = rawName,
            extension = ".glsl",
            maxBytes = MpvCustomization.MAX_SHADER_BYTES,
            maxCount = MpvCustomization.MAX_SHADERS,
            input = input,
        )

    fun listScripts(): List<String> = MpvCustomization.discover(filesDir).scripts.map { it.name }

    fun listShaders(): List<String> = MpvCustomization.discover(filesDir).shaders.map { it.name }

    fun deleteScript(name: String) {
        deleteFile(arrayOf("mpv", "scripts"), name, ".lua")
    }

    fun deleteShader(name: String) {
        deleteFile(arrayOf("mpv", "shaders"), name, ".glsl")
    }

    private fun managedConfigDir(create: Boolean): File? =
        MpvCustomization.managedDir(filesDir, create, "mpv")

    private fun readTextFile(name: String): String {
        val dir = managedConfigDir(create = false) ?: return ""
        val expected = File(dir, name)
        val canonical = runCatching { expected.canonicalFile }.getOrNull() ?: return ""
        if (canonical != expected.absoluteFile.normalize()) return ""
        if (!canonical.isFile || canonical.length() > MpvCustomization.MAX_TEXT_CONFIG_BYTES) return ""
        return runCatching { canonical.readText() }.getOrDefault("")
    }

    private fun writeTextFile(name: String, content: String, maxBytes: Int) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes) { "Config quá lớn (tối đa ${maxBytes / 1024} KB)" }
        val dir = managedConfigDir(create = true)
            ?: throw IllegalStateException("Thư mục cấu hình mpv không hợp lệ")
        val expected = File(dir, name)
        val canonical = runCatching { expected.canonicalFile }.getOrNull()
            ?: throw IllegalStateException("Không ghi được cấu hình mpv")
        if (canonical != expected.absoluteFile.normalize()) {
            throw IllegalStateException("Đường dẫn cấu hình mpv không hợp lệ")
        }
        writeAtomically(expected, bytes)
    }

    private fun importFile(
        segments: Array<String>,
        rawName: String,
        extension: String,
        maxBytes: Int,
        maxCount: Int,
        input: InputStream,
    ): File {
        val dir = MpvCustomization.managedDir(filesDir, create = true, *segments)
            ?: throw IllegalStateException("Thư mục mpv không hợp lệ")
        val name = sanitizeName(rawName, extension)
        val target = File(dir, name)
        val canonical = runCatching { target.canonicalFile }.getOrNull()
            ?: throw IllegalStateException("Không nhập được tệp")
        if (canonical != target.absoluteFile.normalize()) {
            throw IllegalStateException("Đường dẫn tệp không hợp lệ")
        }
        val existing = dir.listFiles().orEmpty().count {
            it.isFile && it.name.lowercase(Locale.ROOT).endsWith(extension)
        }
        require(target.isFile || existing < maxCount) {
            "Đã đạt giới hạn $maxCount tệp $extension"
        }
        val bytes = input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                require(total <= maxBytes) { "Tệp quá lớn (tối đa ${maxBytes / 1024} KB)" }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        writeAtomically(target, bytes)
        return target
    }

    private fun sanitizeName(rawName: String, extension: String): String {
        val leaf = rawName.substringAfterLast('/').substringAfterLast('\\')
        val stem = if (leaf.contains('.')) leaf.substringBeforeLast('.') else leaf
        val safeStem = stem.map { character ->
            if (character.isLetterOrDigit() || character == '-' || character == '_') character else '_'
        }.joinToString("").trim('_', '.').take(64).ifEmpty { "custom" }
        return "$safeStem$extension"
    }

    private fun deleteFile(segments: Array<String>, name: String, extension: String) {
        if (!name.endsWith(extension, ignoreCase = true) || name.contains('/') || name.contains('\\')) return
        val dir = MpvCustomization.managedDir(filesDir, create = false, *segments) ?: return
        val expected = File(dir, name)
        val target = runCatching { expected.canonicalFile }.getOrNull() ?: return
        if (target != expected.absoluteFile.normalize()) return
        if (target.parentFile != dir) return
        runCatching { target.delete() }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, ".${target.name}.tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }
}
