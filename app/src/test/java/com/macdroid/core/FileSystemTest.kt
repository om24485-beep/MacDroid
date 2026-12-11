package com.macdroid.core

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class FileSystemTest {
    private lateinit var fs: FileSystem
    private lateinit var root: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        Mac.init(ctx)
        fs = Mac.files
        root = File(ctx.cacheDir, "fs-test").apply { deleteRecursively(); mkdirs() }
    }

    @Test fun uniqueNames() {
        File(root, "a.txt").writeText("1")
        assertEquals("a 2.txt", fs.uniqueName(root, "a.txt").name)
        assertEquals("b.txt", fs.uniqueName(root, "b.txt").name)
    }

    @Test fun duplicateAndRename() {
        val f = File(root, "notes.md").apply { writeText("hi") }
        val copy = fs.duplicate(f)
        assertEquals("notes copy.md", copy.name)
        val renamed = fs.rename(copy, "other.md")
        assertTrue(renamed.exists())
        assertThrows(IllegalStateException::class.java) { fs.rename(renamed, "notes.md") }
    }

    @Test fun moveIntoSiblingWithSimilarName() {
        val foo = File(root, "foo").apply { mkdirs() }
        File(foo, "x.txt").writeText("x")
        val foo2 = File(root, "foo2").apply { mkdirs() }
        val moved = fs.move(foo, foo2)
        assertTrue(File(moved, "x.txt").exists())
        assertThrows(IllegalStateException::class.java) { fs.move(foo2, File(moved, "inner").apply { mkdirs() }) }
    }

    @Test fun trashAndPutBack() {
        val dir = File(root, "docs").apply { mkdirs() }
        val f = File(dir, "report.txt").apply { writeText("data") }
        fs.moveToTrash(f)
        assertFalse(f.exists())
        val trashed = fs.trashItems().first { it.name == "report.txt" }
        assertEquals(f.absolutePath, fs.originalPath(trashed))
        val restored = fs.putBack(trashed)
        assertEquals(f.absolutePath, restored.absolutePath)
        assertEquals("data", restored.readText())
    }

    @Test fun zipRoundTrip() {
        val dir = File(root, "proj").apply { mkdirs() }
        File(dir, "a.txt").writeText("A")
        File(dir, "sub").mkdirs(); File(dir, "sub/b.txt").writeText("B")
        val zip = fs.zip(listOf(dir))
        dir.deleteRecursively()
        val out = fs.unzip(zip)
        assertEquals("A", File(out, "proj/a.txt").readText())
        assertEquals("B", File(out, "proj/sub/b.txt").readText())
    }

    @Test fun zipSlipIsRejected() {
        val evil = File(root, "evil.zip")
        ZipOutputStream(evil.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("../../escape.txt")); z.write("x".toByteArray()); z.closeEntry()
        }
        assertThrows(SecurityException::class.java) { fs.unzip(evil) }
        assertFalse(File(root.parentFile, "escape.txt").exists())
    }
}
