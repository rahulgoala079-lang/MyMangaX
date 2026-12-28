package com.mangadost.app

import android.content.Context
import android.util.Base64
import dalvik.system.PathClassLoader
import okhttp3.Request
import org.json.JSONObject
import org.koitharu.kotatsu.parsers.ParsersApi
import org.koitharu.kotatsu.parsers.ParsersBundle
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import java.io.File
import java.io.IOException
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.zip.ZipFile

/**
 * Parsers that reach the app without an app update (kotatsu-parsers-redo "parsers bundle").
 * The manifest is signed with the publisher's EC key; the zip is checked against the signed hashes and its
 * dex files are loaded with a class loader that prefers the downloaded parsers over the built-in ones.
 */
object ParsersBundleSource {
    const val BASE_URL = "https://github.com/Kotatsu-Redo/kotatsu-parsers-redo/releases/download/parsers-bundle"
    const val MANIFEST_FILE = "parsers-v1.json"
    const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEA4WroqfxGfT+ObvS1ZrFVeTv3fV5kpS6j2CofE+USn0HsGaHAe0t70RdjBlNhOEDCyF8c/49w4S2IXQYpU5paA=="
    const val ENTRY_POINT = "org.koitharu.kotatsu.parsers.core.ParsersBundleImpl"
    const val PARSERS_PACKAGE = "org.koitharu.kotatsu.parsers."
    const val MANIFEST_FILE_NAME = "manifest.json"
}

/** The parsers currently in use: the built-in ones, or a newer downloaded bundle. */
object ActiveParsers {
    @Volatile
    var bundle: ParsersBundle = ParsersBundleImpl
}

data class BundleDex(val name: String, val size: Long, val sha256: String)

data class BundleManifest(
    val api: Int,
    val version: Long,
    val revision: String,
    val file: String,
    val size: Long,
    val sha256: String,
    val dex: List<BundleDex>,
)

private fun sha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

private fun readPublicKey(): PublicKey {
    val bytes = Base64.decode(ParsersBundleSource.PUBLIC_KEY, Base64.DEFAULT)
    return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
}

/** Reads a signed manifest envelope ({payload, signature}) and verifies the signature. */
fun readBundleManifest(envelope: ByteArray): BundleManifest {
    val json = JSONObject(String(envelope, Charsets.UTF_8))
    val payload = Base64.decode(json.getString("payload"), Base64.DEFAULT)
    val signature = Base64.decode(json.getString("signature"), Base64.DEFAULT)
    val ok = try {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(readPublicKey())
            update(payload)
            verify(signature)
        }
    } catch (e: Exception) {
        false
    }
    if (!ok) throw IOException("The parsers manifest is not signed with the trusted key")
    val p = JSONObject(String(payload, Charsets.UTF_8))
    if (p.getInt("format") != 1) throw IOException("Unknown manifest format")
    val dexArr = p.getJSONArray("dex")
    val dex = ArrayList<BundleDex>()
    for (i in 0 until dexArr.length()) {
        val d = dexArr.getJSONObject(i)
        dex.add(BundleDex(d.getString("name"), d.getLong("size"), d.getString("sha256")))
    }
    return BundleManifest(
        api = p.getInt("api"),
        version = p.getLong("version"),
        revision = p.getString("revision"),
        file = p.getString("file"),
        size = p.getLong("size"),
        sha256 = p.getString("sha256"),
        dex = dex,
    )
}

class ParsersBundleStore(private val root: File) {
    fun dirOf(version: Long): File = File(root, "v$version")

    fun has(version: Long): Boolean = File(dirOf(version), ParsersBundleSource.MANIFEST_FILE_NAME).isFile

    fun install(envelope: ByteArray, archive: File): BundleManifest {
        val manifest = readBundleManifest(envelope)
        if (archive.length() != manifest.size) throw IOException("Bundle size mismatch")
        if (sha256(archive) != manifest.sha256) throw IOException("Bundle hash mismatch")
        val dir = dirOf(manifest.version)
        val staging = File(root, dir.name + ".tmp")
        staging.deleteRecursively()
        if (!staging.mkdirs()) throw IOException("Cannot create $staging")
        try {
            ZipFile(archive).use { zip ->
                for (dex in manifest.dex) {
                    val entry = zip.getEntry(dex.name) ?: throw IOException("${dex.name} is missing from the bundle")
                    val target = File(staging, dex.name)
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().use { out -> input.copyTo(out) }
                    }
                    if (target.length() != dex.size || sha256(target) != dex.sha256) {
                        throw IOException("${dex.name} is not the one the manifest was signed for")
                    }
                    target.setReadOnly()
                }
            }
            File(staging, ParsersBundleSource.MANIFEST_FILE_NAME).writeBytes(envelope)
            dir.deleteRecursively()
            if (!staging.renameTo(dir)) throw IOException("Cannot move the parsers to $dir")
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw t
        }
        return manifest
    }

    fun load(version: Long): ParsersBundle {
        val dir = dirOf(version)
        val manifest = readBundleManifest(File(dir, ParsersBundleSource.MANIFEST_FILE_NAME).readBytes())
        if (manifest.version != version) throw IOException("The parsers in $dir are of version ${manifest.version}")
        val files = manifest.dex.map { dex ->
            val file = File(dir, dex.name)
            if (!file.isFile || file.length() != dex.size) throw IOException("${dex.name} is missing or damaged")
            file
        }
        val parent = ParsersBundleStore::class.java.classLoader ?: ClassLoader.getSystemClassLoader()
        val loader = BundleClassLoader(files.joinToString(File.pathSeparator) { it.absolutePath }, parent)
        val entry = loader.loadClass(ParsersBundleSource.ENTRY_POINT)
        if (entry.classLoader !== loader) throw IOException("The parsers loaded are the app's own")
        val bundle = entry.getField("INSTANCE").get(null) as ParsersBundle
        check(bundle.apiVersion == ParsersApi.VERSION) { "The parsers are for api ${bundle.apiVersion}, the app has ${ParsersApi.VERSION}" }
        check(bundle.version == manifest.version) { "The parsers say ${bundle.version}, the manifest ${manifest.version}" }
        check(bundle.sources.isNotEmpty()) { "The parsers have no sources" }
        return bundle
    }

    fun deleteAllExcept(keep: Long?) {
        val kept = keep?.let { dirOf(it).name }
        root.listFiles()?.forEach { f -> if (f.name != kept) f.deleteRecursively() }
    }

    /** Looks in the downloaded parsers first for any class of theirs, in the app for everything else. */
    private class BundleClassLoader(dexPath: String, parent: ClassLoader) : PathClassLoader(dexPath, parent) {
        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (name.startsWith(ParsersBundleSource.PARSERS_PACKAGE)) {
                findLoadedClass(name)?.let { return it }
                try {
                    return findClass(name)
                } catch (_: ClassNotFoundException) {
                    // Part of the contract: the app's copy
                }
            }
            return super.loadClass(name, resolve)
        }
    }
}

object ParsersUpdater {
    private const val PREFS = "parsers_bundle"
    private const val KEY_ACTIVE = "active"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_LAST_ERROR = "last_error"

    private fun store(ctx: Context) = ParsersBundleStore(File(ctx.filesDir, "parsers"))
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun activeVersion(ctx: Context): Long = prefs(ctx).getLong(KEY_ACTIVE, 0L)

    fun lastCheck(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST_CHECK, 0L)

    fun lastError(ctx: Context): String = prefs(ctx).getString(KEY_LAST_ERROR, "").orEmpty()

    /** Loads a previously installed bundle into memory (no network). */
    fun loadInstalled(ctx: Context) {
        val version = activeVersion(ctx)
        if (version <= 0L) return
        try {
            val bundle = store(ctx).load(version)
            if (bundle.version > ActiveParsers.bundle.version) ActiveParsers.bundle = bundle
        } catch (t: Throwable) {
            prefs(ctx).edit().remove(KEY_ACTIVE).apply()
        }
    }

    private fun download(url: String, limit: Int): ByteArray {
        val request = Request.Builder().url(url).build()
        AppNetwork.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body?.bytes() ?: throw IOException("Empty response")
            if (body.size > limit) throw IOException("Response too large")
            return body
        }
    }

    /** Checks the published manifest and installs a newer parsers bundle when there is one. */
    fun checkAndUpdate(ctx: Context) {
        try {
            val manifestBytes = download("${ParsersBundleSource.BASE_URL}/${ParsersBundleSource.MANIFEST_FILE}", 64 * 1024)
            val manifest = readBundleManifest(manifestBytes)
            if (manifest.version > ActiveParsers.bundle.version) {
                val archive = File(ctx.cacheDir, "parsers-bundle.zip")
                archive.writeBytes(download("${ParsersBundleSource.BASE_URL}/${manifest.file}", 64 * 1024 * 1024))
                val s = store(ctx)
                s.install(manifestBytes, archive)
                val bundle = s.load(manifest.version)
                ActiveParsers.bundle = bundle
                prefs(ctx).edit().putLong(KEY_ACTIVE, manifest.version).remove(KEY_LAST_ERROR).apply()
                s.deleteAllExcept(manifest.version)
                archive.delete()
            }
        } catch (t: Throwable) {
            prefs(ctx).edit().putString(KEY_LAST_ERROR, t.message ?: t.javaClass.simpleName).apply()
        }
        prefs(ctx).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    /** Runs the check in the background (call from the main thread). */
    fun checkInBackground(ctx: Context) {
        Thread {
            try {
                loadInstalled(ctx)
                if (Prefs.bool(ctx, "auto_update_sources", true)) checkAndUpdate(ctx)
            } catch (t: Throwable) {
                // never crash the app for a bundle check
            }
        }.start()
    }
}
